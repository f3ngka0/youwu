package com.fengkao.timetable.ui.water

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import com.fengkao.timetable.ui.theme.AppIcons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.ui.glass.flClashElasticPress
import com.fengkao.timetable.ui.theme.HeroDigitFamily
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.InkMuted
import com.fengkao.timetable.ui.theme.IsDark
import com.fengkao.timetable.ui.theme.MonoTabularStyle
import com.fengkao.timetable.ui.theme.NativeGlassPanel
import com.fengkao.timetable.ui.theme.NativeRadius
import com.fengkao.timetable.ui.theme.NativeSize
import com.fengkao.timetable.ui.theme.NativeSpace
import com.fengkao.timetable.ui.theme.NativeSubPageTopBar
import com.fengkao.timetable.ui.theme.NothingRed
import com.fengkao.timetable.ui.theme.SignalError
import com.fengkao.timetable.ui.theme.SignalSuccess
import com.fengkao.timetable.ui.theme.SkyInkPrimary
import com.fengkao.timetable.ui.theme.SkyInkSecondary
import com.fengkao.timetable.ui.theme.WellBg
import kotlin.math.roundToInt

/**
 * 设备身份区（与首页 Hero 同源：左对齐基准线 + 焦点红点/状态圈 + Mono 设备编号）。
 */
@Composable
internal fun ServiceDeviceHero(
    deviceName: String,
    badgeText: String,
    isLive: Boolean,
    isAlert: Boolean,
    isBound: Boolean,
    onPickDevice: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text("当前设备", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = SkyInkSecondary)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onPickDevice,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NativeSpace.Xs),
        ) {
            Text(
                text = deviceName,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = SkyInkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = "切换设备",
                tint = SkyInkSecondary,
                modifier = Modifier.size(NativeSize.IconMd),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            when {
                isLive || isAlert -> Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(NothingRed)
                )
                isBound -> Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(SignalSuccess)
                )
                else -> Box(
                    Modifier
                        .size(7.dp)
                        .border(1.5.dp, SkyInkSecondary.copy(alpha = 0.72f), CircleShape)
                )
            }
            Text(
                text = badgeText,
                style = MonoTabularStyle.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = SkyInkSecondary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Nothing 硬件风格主控卡片：
 * - 右上状态微标 + 可选 Doto 点阵倒计时数字
 * - 16 格状态指示点阵条
 * - 高对比实心硬件按键（日常态黑白反转，运行中关水为警示红 #D71921）
 */
@Composable
internal fun ServiceStatusControlCard(
    statusHeading: String,
    statusHint: String,
    actionLabel: String,
    enabled: Boolean,
    busy: Boolean,
    isLive: Boolean = false,
    isAlert: Boolean = false,
    isBound: Boolean = true,
    dangerAction: Boolean = false,
    heroFigure: String? = null,
    heroUnit: String? = null,
    progressFraction: Float? = null,
    onAction: () -> Unit,
) {
    // 仅在 isLive 运行态才启动动画，并用 graphicsLayer/Canvas 绘制阶段读取，待机时零帧重组
    val pulseAlphaState = if (isLive) {
        val infinite = rememberInfiniteTransition(label = "svcPulse")
        infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "pulseAlpha",
        )
    } else null

    NativeGlassPanel(corner = NativeRadius.Card, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = NativeSpace.Lg, vertical = 18.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("设备状态", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = InkMid)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    when {
                        isLive || isAlert -> Box(
                            Modifier
                                .size(6.dp)
                                .graphicsLayer { alpha = pulseAlphaState?.value ?: 1f }
                                .clip(CircleShape)
                                .background(NothingRed)
                        )
                        isBound -> Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SignalSuccess)
                        )
                        else -> Box(
                            Modifier
                                .size(6.dp)
                                .border(1.3.dp, InkMuted, CircleShape)
                        )
                    }
                    val stateTag = when {
                        isLive -> "运行中"
                        isAlert -> "待处理"
                        isBound -> "待机"
                        else -> "未绑定"
                    }
                    Text(
                        text = stateTag,
                        style = MonoTabularStyle.copy(
                            fontSize = 11.sp,
                            color = if (isLive || isAlert) NothingRed else InkMid,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        statusHeading,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (statusHint.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            statusHint,
                            fontSize = 12.5.sp,
                            color = InkMid,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!heroFigure.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp),
                    ) {
                        Text(
                            text = heroFigure,
                            style = TextStyle(
                                fontFamily = HeroDigitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 40.sp,
                                lineHeight = 40.sp,
                                color = if (isLive) NothingRed else InkDark,
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                            ),
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                        if (!heroUnit.isNullOrBlank()) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = heroUnit,
                                style = MonoTabularStyle.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = InkMuted,
                                ),
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            val offColor = InkMuted.copy(alpha = 0.22f)
            val readyColor = InkDark.copy(alpha = 0.22f)
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            ) {
                val slots = 16
                val gap = 4.dp.toPx()
                val segW = (size.width - gap * (slots - 1)) / slots
                val r = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                val activeCount = when {
                    isLive && progressFraction != null -> (progressFraction * slots).roundToInt().coerceIn(1, slots)
                    isLive -> ((pulseAlphaState?.value ?: 0.75f) * slots).roundToInt().coerceIn(3, slots)
                    else -> 0
                }
                for (i in 0 until slots) {
                    val c = when {
                        isAlert -> if (i % 3 == 0) NothingRed.copy(alpha = 0.85f) else offColor
                        isLive -> if (i < activeCount) NothingRed else offColor
                        isBound -> if (i == 0) InkDark.copy(alpha = 0.72f) else readyColor
                        else -> offColor
                    }
                    drawRoundRect(
                        color = c,
                        topLeft = Offset(i * (segW + gap), 0f),
                        size = Size(segW, size.height),
                        cornerRadius = r,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            val btnInteraction = remember { MutableInteractionSource() }
            val btnBg = when {
                dangerAction -> NothingRed
                IsDark -> Color(0xFFF6F6F8)
                else -> Color(0xFF14181F)
            }
            val btnFg = when {
                dangerAction -> Color.White
                IsDark -> Color(0xFF0D0D0F)
                else -> Color.White
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .alpha(if (enabled || busy) 1f else 0.36f)
                    .flClashElasticPress(btnInteraction, maxScaleDelta = 0.03f)
                    .clip(CircleShape)
                    .background(btnBg)
                    .clickable(
                        interactionSource = btnInteraction,
                        indication = null,
                        enabled = enabled && !busy,
                        onClick = onAction,
                    ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        color = btnFg,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(
                        imageVector = AppIcons.Outlined.PowerSettingsNew,
                        contentDescription = null,
                        tint = btnFg,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = actionLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = btnFg,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 底部对称 Bento 双格卡（与首页「校园天气 / 待办作业」完全同构）：
 * 左格账户支持点击弹出切换（↗ 箭头）；右格展示支付方式或 Doto 点阵账户余额。
 */
@Composable
internal fun ServiceBottomTiles(
    leftTitle: String,
    leftValue: String,
    leftSubtitle: String,
    onLeftClick: () -> Unit,
    rightTitle: String,
    rightValue: String,
    rightBigFigure: String? = null,
    rightPrefix: String? = null,
    rightSubtitle: String,
    rightIcon: ImageVector,
) {
    val leftInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NativeGlassPanel(
            corner = NativeRadius.Card,
            modifier = Modifier
                .weight(1f)
                .height(126.dp)
                .clip(RoundedCornerShape(NativeRadius.Card))
                .flClashElasticPress(leftInteraction, maxScaleDelta = 0.03f)
                .clickable(
                    interactionSource = leftInteraction,
                    indication = null,
                    onClick = onLeftClick,
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(leftTitle, fontSize = 12.sp, color = InkMid)
                    Icon(
                        imageVector = AppIcons.Outlined.NorthEast,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = leftValue,
                    style = MonoTabularStyle.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkDark,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = leftSubtitle,
                    fontSize = 11.5.sp,
                    color = InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        NativeGlassPanel(
            corner = NativeRadius.Card,
            modifier = Modifier
                .weight(1f)
                .height(126.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(rightTitle, fontSize = 12.sp, color = InkMid)
                    Icon(
                        imageVector = rightIcon,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (!rightBigFigure.isNullOrBlank()) {
                    Row {
                        if (!rightPrefix.isNullOrBlank()) {
                            Text(
                                text = rightPrefix,
                                style = MonoTabularStyle.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = InkMid,
                                ),
                                modifier = Modifier
                                    .alignByBaseline()
                                    .padding(end = 3.dp),
                            )
                        }
                        Text(
                            text = rightBigFigure,
                            style = TextStyle(
                                fontFamily = HeroDigitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp,
                                lineHeight = 32.sp,
                                color = InkDark,
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                            ),
                            modifier = Modifier.alignByBaseline(),
                            maxLines = 1,
                        )
                    }
                } else {
                    Text(
                        text = rightValue,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = InkDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = rightSubtitle,
                    fontSize = 11.5.sp,
                    color = InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun DeviceManagementHeader(title: String = "设备管理", onBack: () -> Unit) {
    NativeSubPageTopBar(title = title, onBack = onBack)
}

@Composable
internal fun ServiceMessage(
    message: String?,
    error: Boolean,
    retry: Boolean = false,
    busy: Boolean = false,
    onRetry: () -> Unit = {},
) {
    if (message != null) {
        NativeGlassPanel(corner = 18.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    message,
                    color = if (error) SignalError else InkDark,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                if (retry) {
                    TextButton(onClick = onRetry, enabled = !busy) {
                        Text("重试", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
