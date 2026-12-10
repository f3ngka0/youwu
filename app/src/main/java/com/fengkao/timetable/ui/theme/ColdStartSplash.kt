package com.fengkao.timetable.ui.theme

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.R
import kotlinx.coroutines.delay
import kotlin.math.abs

private val SplashCanvas: Color
    get() = if (ThemePreference.isSwissTheme) Color(0xFF0D0E11) else Color(0xFF07080C)
private const val MIN_SPLASH_HOLD_MS = 160L

/**
 * 冷启动 Nothing 风格加载遮罩：
 * 数据就绪后仅补足极短 160ms 总时长即淡出，不再人为拖延 620ms；
 * 背景点阵走 drawWithCache 零每帧重建，脉冲点阵隔离到独立 Canvas 零整树重组。
 */
@Composable
fun ColdStartSplashHost(
    ready: Boolean,
    content: @Composable () -> Unit,
) {
    var splashDismissed by rememberSaveable { mutableStateOf(false) }
    val shownAt = remember { SystemClock.elapsedRealtime() }

    LaunchedEffect(ready) {
        if (ready && !splashDismissed) {
            val elapsed = SystemClock.elapsedRealtime() - shownAt
            val remain = MIN_SPLASH_HOLD_MS - elapsed
            if (remain > 0L) delay(remain)
            splashDismissed = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SplashCanvas)
    ) {
        if (ready) {
            content()
        }
        AnimatedVisibility(
            visible = !splashDismissed,
            exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 1.02f, animationSpec = tween(180)),
        ) {
            NothingColdStartOverlay(animateDots = !ready)
        }
    }
}

@Composable
private fun NothingColdStartOverlay(animateDots: Boolean) {
    val isSwiss = ThemePreference.isSwissTheme
    val logoScale = remember { Animatable(0.92f) }
    val logoAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        logoAlpha.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        logoScale.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SplashCanvas)
            .drawWithCache {
                if (isSwiss) {
                    val step = 48.dp.toPx()
                    val lineColor = Color(0x10808896)
                    val strokeW = 0.75.dp.toPx()
                    val cols = ((size.width / step).toInt()).coerceAtLeast(0)
                    val rows = ((size.height / step).toInt()).coerceAtLeast(0)
                    onDrawBehind {
                        for (c in 1..cols) {
                            val x = c * step
                            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = strokeW)
                        }
                        for (r in 1..rows) {
                            val y = r * step
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = strokeW)
                        }
                    }
                } else {
                    val step = 18.dp.toPx()
                    val dotRadius = 0.85.dp.toPx()
                    val dotColor = Color(0x14FFFFFF)
                    val xs = FloatArray(((size.width / step).toInt()).coerceAtLeast(0)) { (it + 1) * step }
                    val ys = FloatArray(((size.height / step).toInt()).coerceAtLeast(0)) { (it + 1) * step }
                    onDrawBehind {
                        for (y in ys) {
                            for (x in xs) {
                                drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                    alpha = logoAlpha.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_app_logo),
                contentDescription = "有梧",
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(22.dp)),
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = "YOUWU",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                letterSpacing = 3.5.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "有梧",
                color = Color(0x99FFFFFF),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.5.sp,
            )
            Spacer(Modifier.height(22.dp))
            if (isSwiss) {
                SplashSwissRail(animate = animateDots)
            } else {
                SplashPulseDots(animate = animateDots)
            }
        }

        Text(
            text = "YOUWU CAMPUS",
            color = Color(0x52FFFFFF),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.5.sp,
            letterSpacing = 2.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 30.dp),
        )
    }
}

@Composable
private fun SplashPulseDots(animate: Boolean) {
    val headState = if (animate) {
        val infiniteTransition = rememberInfiniteTransition(label = "splash-dots")
        infiniteTransition.animateFloat(
            initialValue = -0.8f,
            targetValue = 8.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "splash-dot-head",
        )
    } else null
    Canvas(modifier = Modifier.width(114.dp).height(8.dp)) {
        val head = headState?.value ?: 4f
        val spacing = 13.dp.toPx()
        val startX = (size.width - spacing * 8) * 0.5f
        val cy = size.height * 0.5f
        for (i in 0 until 9) {
            val dist = abs(i - head)
            val color = when {
                dist < 0.65f -> NothingRed
                dist < 1.6f -> Color.White.copy(alpha = 0.78f)
                dist < 2.6f -> Color.White.copy(alpha = 0.34f)
                else -> Color.White.copy(alpha = 0.14f)
            }
            val radius = if (dist < 0.65f) 3.5.dp.toPx() else 3.dp.toPx()
            drawCircle(color = color, radius = radius, center = Offset(startX + i * spacing, cy))
        }
    }
}

@Composable
private fun SplashSwissRail(animate: Boolean) {
    val headState = if (animate) {
        val infiniteTransition = rememberInfiniteTransition(label = "splash-swiss")
        infiniteTransition.animateFloat(
            initialValue = 0.1f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "splash-swiss-head",
        )
    } else null
    Canvas(modifier = Modifier.width(104.dp).height(4.dp)) {
        val pos = (headState?.value ?: 0.5f) * size.width
        val trackR = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
        drawRoundRect(
            color = Color(0x26FFFFFF),
            size = size,
            cornerRadius = trackR,
        )
        val segW = size.width * 0.28f
        drawRoundRect(
            color = NothingRed,
            topLeft = Offset((pos - segW * 0.5f).coerceIn(0f, size.width - segW), 0f),
            size = androidx.compose.ui.geometry.Size(segW, size.height),
            cornerRadius = trackR,
        )
    }
}
