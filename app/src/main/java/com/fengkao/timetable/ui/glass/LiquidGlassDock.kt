package com.fengkao.timetable.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.fengkao.timetable.ui.theme.AccentAmber
import com.fengkao.timetable.ui.theme.BarScrim
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.IsDark
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

private const val OverdragTabs = 0.35f
private const val JellyStretch = 0.22f
private const val JellySquash = 0.16f
private const val JellySpeed = 2.8f
private const val JellyBrake = 22.0f
private const val JellyAspect = 1.4f
private const val LiftSnap = 0.96f
private const val LiftRelease = 0.04f
private const val PullStretch = 0.50f

private fun saturateTanh(v: Float): Float = 1f - 2f / (exp(2f * v.coerceIn(-12f, 12f)) + 1f)

private fun rubberBand(overshoot: Float, limit: Float): Float {
    if (limit <= 0f || overshoot == 0f) return 0f
    val pull = 1f - 1f / (abs(overshoot) * 0.55f / limit + 1f)
    return limit * pull * overshoot.sign
}

/** 连续实时阻尼弹簧（复用实时位置、速度与加速度，精确驱动水滴果冻变形） */
private class DockSpring1D(initial: Float, private val rest: Float = 1e-3f) {
    var value by mutableFloatStateOf(initial)
    var velocity by mutableFloatStateOf(0f)
    var target by mutableFloatStateOf(initial)
    var stiffness by mutableFloatStateOf(380f)
    var dampingRatio by mutableFloatStateOf(0.85f)
    var active by mutableStateOf(false)

    val acceleration: Float
        get() {
            if (!active) return 0f
            val c = 2f * dampingRatio * sqrt(stiffness)
            return stiffness * (target - value) - c * velocity
        }

    fun springTo(newTarget: Float, newStiffness: Float, newRatio: Float) {
        if (target == newTarget && stiffness == newStiffness && dampingRatio == newRatio &&
            (active || (abs(value - newTarget) <= rest && abs(velocity) <= rest))
        ) {
            return
        }
        target = newTarget
        stiffness = newStiffness
        dampingRatio = newRatio
        active = true
    }

    fun step(dtSec: Float) {
        if (!active) return
        val dt = dtSec.coerceIn(0.0005f, 0.05f)
        val subSteps = (dt / 0.002f).toInt().coerceIn(1, 25)
        val h = dt / subSteps
        val k = stiffness
        val c = 2f * dampingRatio * sqrt(k)
        val velRest = rest * sqrt(k)
        var x = value
        var v = velocity
        repeat(subSteps) {
            val a = k * (target - x) - c * v
            v += a * h
            x += v * h
        }
        if (abs(x - target) <= rest && abs(v) <= velRest) {
            value = target
            velocity = 0f
            active = false
        } else {
            value = x
            velocity = v
        }
    }
}

/**
 * 复用自底栏的 FlClash Ultra 液态玻璃分段切换栏：
 * - 静止态呈现半透晶体托盘
 * - 按住/轻点/滑动时升起带果冻回弹与光学折射色散的独立凸透镜
 */
@Composable
fun FlClashLiquidGlassDock(
    count: Int,
    selected: Int,
    onSelected: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    barHeight: Dp = 62.dp,
    barPadding: Dp = 4.dp,
    lensGrowth: Dp = 8.dp,
    lensOverhang: Dp = 10.dp,
    accentTint: Color = AccentAmber,
    idleTint: Color = InkDark,
    scrimBoost: () -> Float = { 0f },
    itemContent: @Composable (index: Int, tint: Color, scale: Float) -> Unit,
) {
    val safeCount = count.coerceAtLeast(1)
    val safeSelected = selected.coerceIn(0, safeCount - 1)
    val hostBackdrop = backdrop ?: rememberLayerBackdrop()
    val barBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(hostBackdrop, barBackdrop)
    val lensContentLayer = rememberGraphicsLayer()
    val latestLensLeft = remember { mutableFloatStateOf(0f) }
    val latestLensTop = remember { mutableFloatStateOf(0f) }
    val latestLensLift = remember { mutableFloatStateOf(0f) }
    val latestBarScaleX = remember { mutableFloatStateOf(1f) }
    val lensContentBackdrop = rememberCanvasBackdrop {
        @Suppress("UNUSED_EXPRESSION")
        latestLensLeft.floatValue
        @Suppress("UNUSED_EXPRESSION")
        latestLensTop.floatValue
        @Suppress("UNUSED_EXPRESSION")
        latestLensLift.floatValue
        translate(left = -latestLensLeft.floatValue, top = -latestLensTop.floatValue) {
            drawLayer(lensContentLayer)
        }
    }
    val isDark = IsDark
    val restPlatterColor = if (isDark) Color(0x367397CC) else Color(0x4AFBF7F0)
    val theme = com.fengkao.timetable.ui.theme.CurrentTheme
    val dockStyle = remember(isDark, theme) { FlClashGlassStyle.dock(isDark) }
    val barScrimColor = BarScrim
    val haptic = LocalHapticFeedback.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val density = LocalDensity.current

    val latestSelected by rememberUpdatedState(safeSelected)
    val latestOnSelected by rememberUpdatedState(onSelected)

    val lensSpring = remember { DockSpring1D(safeSelected.toFloat()) }
    val liftSpring = remember { DockSpring1D(0f) }
    val swellSpring = remember { DockSpring1D(0f) }
    val stretchSpring = remember { DockSpring1D(0f, rest = 0.05f) }
    val jellySpring = remember { DockSpring1D(0f, rest = 3e-3f) }

    var touchPoint by remember { mutableStateOf<Offset?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var dropping by remember { mutableStateOf(false) }

    LaunchedEffect(safeSelected) {
        if (!dragging && lensSpring.target != safeSelected.toFloat()) {
            lensSpring.springTo(safeSelected.toFloat(), 250f, 0.85f)
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow {
            lensSpring.active || liftSpring.active || swellSpring.active ||
                stretchSpring.active || jellySpring.active || dropping
        }
            .distinctUntilChanged()
            .collectLatest { running ->
                if (!running) return@collectLatest
                var lastNanos = 0L
                while (lensSpring.active || liftSpring.active || swellSpring.active ||
                    stretchSpring.active || jellySpring.active || dropping
                ) {
                    withFrameNanos { now ->
                        val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f)
                        lastNanos = now

                        val vel = lensSpring.velocity
                        val acc = lensSpring.acceleration
                        val braking = max(0f, -acc * vel.sign)
                        val wobbleTarget =
                            JellyStretch * saturateTanh(abs(vel) / JellySpeed) -
                                JellySquash * saturateTanh(braking / JellyBrake)
                        jellySpring.springTo(wobbleTarget, 105f, 0.38f)

                        lensSpring.step(dt)
                        liftSpring.step(dt)
                        swellSpring.step(dt)
                        stretchSpring.step(dt)
                        jellySpring.step(dt)

                        if (dropping && !dragging &&
                            liftSpring.value >= LiftSnap &&
                            abs(lensSpring.target - lensSpring.value) <= LiftRelease
                        ) {
                            dropping = false
                            liftSpring.springTo(0f, 240f, 0.96f)
                        }
                    }
                }
            }
    }

    BoxWithConstraints(
        modifier = modifier.height(barHeight + lensOverhang * 2),
        contentAlignment = Alignment.Center,
    ) {
        val barWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val overhangPx = with(density) { lensOverhang.toPx() }
        val barHeightPx = with(density) { barHeight.toPx() }
        val padPx = with(density) { barPadding.toPx() }
        val pillHeight = (barHeight - barPadding * 2).coerceAtLeast(24.dp)
        val innerWidthPx = (barWidthPx - padPx * 2f).coerceAtLeast(1f)
        val cellWidthPx = innerWidthPx / safeCount
        val slotHeightPx = with(density) { pillHeight.toPx() }
        val growthPx = with(density) { lensGrowth.toPx() }
        val pullLimitPx = with(density) { 18.dp.toPx() }

        val isLifted by remember { derivedStateOf { liftSpring.value > 0.01f } }
        val isRestPlatterVisible by remember { derivedStateOf { liftSpring.value < 0.99f } }
        val useRestingAccent by remember { derivedStateOf { liftSpring.value < 0.35f } }

        val lensPath = remember { Path() }
        val swellGrowth = min(0.014f, with(density) { 5.dp.toPx() } / barWidthPx)
        val platterWidthDp = with(density) { cellWidthPx.toDp() }
        val platterY = (overhangPx + (barHeightPx - slotHeightPx) * 0.5f).roundToInt()

        val dockGlowOffset = remember { { touchPoint } }
        val dockGlowStrength = remember(liftSpring) { { 0.06f * liftSpring.value.coerceIn(0f, 1f) } }
        val dockOnSurface: (DrawScope.() -> Unit) = remember(scrimBoost, barScrimColor) {
            {
                val sb = scrimBoost()
                if (sb > 0.01f) {
                    drawRect(barScrimColor.copy(alpha = 0.14f * sb))
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val stretchPx = stretchSpring.value
                    val swellScale = 1f + swellGrowth * swellSpring.value
                    val barScaleX = swellScale * (1f + abs(stretchPx) / barWidthPx * PullStretch)
                    latestBarScaleX.floatValue = barScaleX
                    translationX = stretchPx
                    scaleX = barScaleX
                    scaleY = swellScale
                },
            contentAlignment = Alignment.TopStart,
        ) {
            // 1) 底座胶囊（仅在悬起拖动时才录制到 barBackdrop；静止与滑屏调暗零重组零重建特效链）
            Box(
                Modifier
                    .padding(vertical = lensOverhang)
                    .fillMaxWidth()
                    .height(barHeight)
                    .then(if (isLifted) Modifier.layerBackdrop(barBackdrop) else Modifier)
                    .flClashLiquidGlass(
                        backdrop = hostBackdrop,
                        style = dockStyle,
                        glowOffsetPx = dockGlowOffset,
                        glowStrength = dockGlowStrength,
                        glowReachDp = 28f,
                        onSurface = dockOnSurface,
                    )
                    .pointerInput(cellWidthPx, padPx, isLtr, barWidthPx, pullLimitPx, safeCount) {
                        val slop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            touchPoint = down.position
                            val vt = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }

                            fun rawPosFromX(x: Float): Float {
                                val local = x - padPx
                                return (if (isLtr) local else innerWidthPx - local) / cellWidthPx - 0.5f
                            }
                            fun clampedPosFromX(x: Float): Float {
                                val raw = rawPosFromX(x)
                                return when {
                                    raw < 0f -> rubberBand(raw, OverdragTabs)
                                    raw > safeCount - 1f -> (safeCount - 1f) + rubberBand(raw - (safeCount - 1f), OverdragTabs)
                                    else -> raw
                                }
                            }
                            fun indexFromPos(p: Float) = p.fastRoundToInt().coerceIn(0, safeCount - 1)

                            var currentIdx = indexFromPos(clampedPosFromX(down.position.x))
                            var startedDrag = false
                            var commitOnExit = false
                            dragging = true
                            dropping = false
                            liftSpring.springTo(1f, 260f, 0.96f)
                            swellSpring.springTo(1f, 311f, 0.72f)
                            lensSpring.springTo(currentIdx.toFloat(), 250f, 0.88f)

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        commitOnExit = true
                                        break
                                    }
                                    change.consume()
                                    vt.addPosition(change.uptimeMillis, change.position)
                                    touchPoint = change.position
                                    val dx = change.position.x - down.position.x
                                    if (!startedDrag && abs(dx) > slop) {
                                        startedDrag = true
                                    }
                                    if (startedDrag) {
                                        val staticX = (change.position.x - barWidthPx * 0.5f) * latestBarScaleX.floatValue +
                                            barWidthPx * 0.5f + stretchSpring.value
                                        val rubberPos = clampedPosFromX(staticX)
                                        lensSpring.springTo(rubberPos, 1024f, 0.90f)

                                        val endZone = cellWidthPx * 0.22f
                                        val edgeOvershoot = staticX - staticX.coerceIn(endZone, barWidthPx - endZone)
                                        val pastBarOvershoot = staticX - staticX.coerceIn(0f, barWidthPx)
                                        val totalOvershoot = edgeOvershoot * 0.48f + pastBarOvershoot * 0.85f
                                        stretchSpring.springTo(rubberBand(totalOvershoot, pullLimitPx), 680f, 0.85f)

                                        val hovered = indexFromPos(rubberPos)
                                        if (hovered != currentIdx) {
                                            currentIdx = hovered
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            } finally {
                                dragging = false
                                val vx = vt.calculateVelocity().x
                                val finalIdx = if (commitOnExit) {
                                    if (startedDrag) {
                                        val lead = (vx / cellWidthPx) * 0.10f * (if (isLtr) 1f else -1f)
                                        (lensSpring.target + lead).fastRoundToInt()
                                            .coerceIn(currentIdx - 1, currentIdx + 1)
                                            .coerceIn(0, safeCount - 1)
                                    } else {
                                        currentIdx
                                    }
                                } else {
                                    latestSelected
                                }
                                val settleTarget = if (commitOnExit) finalIdx else latestSelected
                                if (commitOnExit && finalIdx != latestSelected) {
                                    latestOnSelected(finalIdx)
                                }
                                dropping = true
                                swellSpring.springTo(0f, 311f, 0.593f)
                                stretchSpring.springTo(0f, 311f, 0.55f)
                                lensSpring.springTo(settleTarget.toFloat(), 250f, 0.85f)
                            }
                        }
                    }
            )

            // 2) 静止态晶体托盘（弹簧位姿在 offset / graphicsLayer 阶段读取，切换 Tab 全程零重组）
            if (isRestPlatterVisible) {
                Box(
                    Modifier
                        .offset {
                            val pos = lensSpring.value.coerceIn(-OverdragTabs, safeCount - 1 + OverdragTabs)
                            val platterX = (padPx + (if (isLtr) pos else (safeCount - 1 - pos)) * cellWidthPx).roundToInt()
                            IntOffset(platterX, platterY)
                        }
                        .width(platterWidthDp)
                        .height(pillHeight)
                        .graphicsLayer { alpha = (1f - liftSpring.value.coerceIn(0f, 1f)) }
                        .clip(CircleShape)
                        .background(restPlatterColor)
                        .flClashTintedRim(
                            cornerRadius = pillHeight / 2,
                            rimAlpha = if (isDark) 0.22f else 0.52f,
                            hairlineAlpha = if (isDark) 0.14f else 0.08f,
                        )
                )
            }

            // 3) 基础选项内容层
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val lift = liftSpring.value.coerceIn(0f, 1.05f)
                        if (lift > 0.01f) {
                            val pos = lensSpring.value.coerceIn(-OverdragTabs, safeCount - 1 + OverdragTabs)
                            val jelly = jellySpring.value.coerceIn(-0.24f, 0.28f)
                            val lensWidthPx = (cellWidthPx + growthPx * 2f * lift) * (1f + jelly)
                            val lensHeightPx = (slotHeightPx + growthPx * 2f * lift) * (1f - jelly * JellyAspect)
                            val logicalCenter = (pos + 0.5f) * cellWidthPx
                            val lensCenterX = padPx + (if (isLtr) logicalCenter else innerWidthPx - logicalCenter)
                            val leftPx = (lensCenterX - lensWidthPx * 0.5f).roundToInt().toFloat()
                            val topPx = (overhangPx + (barHeightPx - lensHeightPx) * 0.5f).roundToInt().toFloat()
                            val r = min(lensWidthPx, lensHeightPx) * 0.5f
                            lensPath.rewind()
                            lensPath.addRoundRect(
                                RoundRect(
                                    left = leftPx,
                                    top = topPx,
                                    right = leftPx + lensWidthPx,
                                    bottom = topPx + lensHeightPx,
                                    cornerRadius = CornerRadius(r, r),
                                )
                            )
                            clipPath(lensPath, clipOp = ClipOp.Difference) {
                                this@drawWithContent.drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    }
            ) {
                Row(
                    Modifier
                        .padding(vertical = lensOverhang, horizontal = barPadding)
                        .fillMaxWidth()
                        .height(barHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (i in 0 until safeCount) {
                        val tint = if (i == safeSelected && useRestingAccent) accentTint else idleTint
                        Box(Modifier.weight(1f)) {
                            itemContent(i, tint, 1f)
                        }
                    }
                }
            }

            // 4) 溢出凸透镜玻璃壳 + 5) 透镜内高亮放大层（仅用户按下拖动时挂载）
            if (isLifted) {
                val lift = liftSpring.value.coerceIn(0f, 1.05f)
                val visualLift = lift.coerceIn(0f, 1f)
                val pos = lensSpring.value.coerceIn(-OverdragTabs, safeCount - 1 + OverdragTabs)
                val jelly = jellySpring.value.coerceIn(-0.24f, 0.28f)
                val lensWidthPx = (cellWidthPx + growthPx * 2f * lift) * (1f + jelly)
                val lensHeightPx = (slotHeightPx + growthPx * 2f * lift) * (1f - jelly * JellyAspect)
                val logicalCenter = (pos + 0.5f) * cellWidthPx
                val lensCenterX = padPx + (if (isLtr) logicalCenter else innerWidthPx - logicalCenter)
                val snappedLensLeft = (lensCenterX - lensWidthPx * 0.5f).roundToInt()
                val snappedLensTop = (overhangPx + (barHeightPx - lensHeightPx) * 0.5f).roundToInt()
                latestLensLeft.floatValue = snappedLensLeft.toFloat()
                latestLensTop.floatValue = snappedLensTop.toFloat()
                latestLensLift.floatValue = visualLift
                val lensWidthDp = with(density) { lensWidthPx.toDp() }
                val lensHeightDp = with(density) { lensHeightPx.toDp() }

                Box(
                    Modifier
                        .offset { IntOffset(snappedLensLeft, snappedLensTop) }
                        .requiredSize(lensWidthDp, lensHeightDp)
                        .flClashLiquidGlass(
                            backdrop = combinedBackdrop,
                            style = FlClashGlassStyle.dockLens(isDark).scale(visualLift),
                        )
                )

                val contentScale = lerp(1f, 1.035f, visualLift)
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            lensContentLayer.record {
                                this@drawWithContent.drawContent()
                            }
                        }
                ) {
                    Row(
                        Modifier
                            .padding(vertical = lensOverhang, horizontal = barPadding)
                            .fillMaxWidth()
                            .height(barHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (i in 0 until safeCount) {
                            Box(Modifier.weight(1f)) {
                                itemContent(i, accentTint, contentScale)
                            }
                        }
                    }
                }
                Box(
                    Modifier
                        .offset { IntOffset(snappedLensLeft, snappedLensTop) }
                        .requiredSize(lensWidthDp, lensHeightDp)
                        .flClashLiquidGlass(
                            backdrop = lensContentBackdrop,
                            style = FlClashGlassStyle.lensContent(isDark).scale(visualLift),
                        )
                )
            }
        }
    }
}
