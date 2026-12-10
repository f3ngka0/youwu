package com.fengkao.timetable.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.ui.glass.FlClashGlassStyle
import com.fengkao.timetable.ui.glass.LocalGlassBackdrop
import com.fengkao.timetable.ui.glass.flClashElasticPress
import com.fengkao.timetable.ui.glass.flClashLiquidGlass
import com.fengkao.timetable.ui.glass.flClashTintedRim
import com.fengkao.timetable.ui.glass.rememberFlClashTouchGlow
import kotlin.math.roundToInt

/** 等宽数字排版样式（课表时间、倒计时、余额、统计数值统一使用） */
val TabularStyle = TextStyle(fontFeatureSettings = "tnum")

enum class AtmosphereVariant {
    /** 首页 / 课表：清晨冷雾 + 右上角柔琥珀光晕 */
    Hero,
    /** 我的 / 二级列表：柔和冷雾 + 微光 */
    Calm,
    /** 服务 · 喝水：清透冰雾蓝云雾 */
    ServiceWater,
    /** 服务 · 洗澡：柔和暖杏光云雾 */
    ServiceShower,
}

/**
 * 静态纹理渐变背景 + 零离屏 FBO 的全屏壁纸折射 Backdrop：
 * 去掉原先的 `rememberLayerBackdrop()` + `.layerBackdrop()` 双重全屏离屏拷贝。
 */
@Composable
fun NativeAtmosphereBackdrop(
    variant: AtmosphereVariant = AtmosphereVariant.Hero,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val screenBackdrop = remember { HorizonImageBackdrop() }
    Box(modifier.fillMaxSize()) {
        HorizonBackdropCanvas(
            variant = variant,
            theme = ThemePreference.backdropTheme,
            showTexture = ThemePreference.textureOverlay,
            customImagePath = ThemePreference.customBackdropPath,
            backdropTarget = screenBackdrop,
            modifier = Modifier.fillMaxSize(),
        )
        CompositionLocalProvider(LocalGlassBackdrop provides screenBackdrop) {
            content()
        }
    }
}

@Composable
fun NativeOptionalAtmosphereBackdrop(
    enabled: Boolean,
    variant: AtmosphereVariant = AtmosphereVariant.Hero,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (enabled) {
        NativeAtmosphereBackdrop(variant = variant, modifier = modifier, content = content)
    } else {
        Box(modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun NativeAtmosphereBackdrop(
    variant: AtmosphereVariant = AtmosphereVariant.Hero,
    modifier: Modifier = Modifier,
) {
    HorizonBackdropCanvas(
        variant = variant,
        theme = ThemePreference.backdropTheme,
        showTexture = ThemePreference.textureOverlay,
        customImagePath = ThemePreference.customBackdropPath,
        modifier = modifier,
    )
}

/**
 * 全站一级页统一顶栏骨架（今日 / 服务 / 课表）：
 * 左上 30sp Bold 大标题 + 13sp 副标（支持可选点击箭头），右上对齐 40dp 悬浮玻璃圆钮组。
 */
@Composable
fun NativeTopBar(
    title: String,
    subtitle: String? = null,
    onSubtitleClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = title,
                fontSize = 31.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.6).sp,
                fontWeight = FontWeight.Bold,
                color = SkyInkPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                val subMod = Modifier
                    .padding(top = NativeSpace.Xxs)
                    .then(
                        if (onSubtitleClick != null) Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onSubtitleClick,
                        ) else Modifier
                    )
                Row(
                    modifier = subMod,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NativeSpace.Xxs),
                ) {
                    Text(
                        text = subtitle,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = SkyInkSecondary,
                        style = TabularStyle,
                    )
                    if (onSubtitleClick != null) {
                        Icon(
                            Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "切换",
                            tint = SkyInkSecondary,
                            modifier = Modifier.size(NativeSize.IconSm),
                        )
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(NativeSpace.Xs),
            verticalAlignment = Alignment.CenterVertically,
            content = trailing,
        )
    }
}

/**
 * 全站二级全屏页标准同行导航栏（我的 / 设置子页 / 学期概览）：
 * 左 40dp 玻璃返回圆钮 + 正居中 17sp SemiBold 标题，零冗余空行。
 */
@Composable
fun NativeSubPageTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = NativeSize.ControlMd),
        contentAlignment = Alignment.Center,
    ) {
        if (onBack != null) {
            NativeGlassCircleButton(
                icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = "返回",
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = SkyInkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = NativeSize.ControlMd + NativeSpace.Xs),
        )
        if (trailing != null) {
            Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
        }
    }
}

/** 40dp 悬浮玻璃圆形图标按钮（落在 #0A1633 午夜天幕上的幽蓝透光玻璃）。 */
@Composable
fun NativeGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeDot: Boolean = false,
    tint: Color = SkyInkPrimary,
) {
    val shape = CircleShape
    val backdrop = LocalGlassBackdrop.current
    val interactionSource = remember { MutableInteractionSource() }
    val touchGlow = rememberFlClashTouchGlow(interactionSource, peakStrength = 0.24f)
    val isDark = IsDark
    val theme = CurrentTheme
    val topDark = EffectiveSkyTopIsDark
    val knownLuma = (backdrop as? HorizonImageBackdrop)?.headerHintLuma() ?: -1f
    val buttonStyle = remember(isDark, theme, topDark, knownLuma) {
        FlClashGlassStyle.button(isDark).copy(knownBehindLuma = knownLuma)
    }
    val glowOffsetFn = remember(touchGlow) { { touchGlow.offsetState.value } }
    val glowStrengthFn = remember(touchGlow) { { touchGlow.strengthState.value } }
    val glassModifier = if (backdrop != null) {
        Modifier.flClashLiquidGlass(
            backdrop = backdrop,
            style = buttonStyle,
            glowOffsetPx = glowOffsetFn,
            glowStrength = glowStrengthFn,
            glowReachDp = 28f,
        )
    } else {
        Modifier
            .shadow(
                elevation = if (IsDark) 0.dp else 6.dp,
                shape = shape,
                ambientColor = Color(0x14111113),
                spotColor = Color(0x14111113),
            )
            .clip(shape)
            .background(GlassControlColor)
            .border(0.8.dp, SkyHairline, shape)
    }

    Box(
        modifier = modifier
            .size(NativeSize.ControlMd)
            .flClashElasticPress(interactionSource, maxScaleDelta = 0.075f)
            .then(glassModifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(NativeSize.IconMd))
        if (badgeDot) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = NativeSpace.Xs, end = NativeSpace.Xs)
                    .size(NativeSize.StatusDot)
                    .clip(CircleShape)
                    .background(SkyAccent)
            )
        }
    }
}

/** 固定驻留在三个一级页最右上角的「我的」账户玻璃圆钮。 */
@Composable
fun NativeAccountCircleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    NativeGlassCircleButton(
        icon = Icons.Outlined.Person,
        contentDescription = "我的",
        onClick = onClick,
        modifier = modifier,
    )
}

/**
 * 标准内容卡表面（遵循 Apple HIG：内容层使用 Standard Materials 而非 Liquid Glass）。
 * 提供约 85% 实度柔和主题色底板 + 极细中性边框 + 轻漫射投影，不启用实时折射与色散。
 */
fun Modifier.standardCardSurface(
    corner: Dp = NativeRadius.Card,
    clear: Boolean = false,
    fill: Color? = null,
): Modifier {
    val shape = RoundedCornerShape(corner)
    val bgFill = fill ?: if (clear) NativeGlassClear else NativeGlassFill
    return this
        .shadow(
            elevation = if (IsDark) 0.dp else 7.dp,
            shape = shape,
            ambientColor = Color(0x16111317),
            spotColor = Color(0x1E111317),
        )
        .clip(shape)
        .background(bgFill)
        .border(
            width = 0.85.dp,
            brush = Brush.verticalGradient(listOf(StandardCardSpecular, StandardCardBorder)),
            shape = shape,
        )
}

/**
 * 标准材质内容面板（替换旧版全站卡片 Liquid Glass，与悬浮 Dock/按钮形成明确材质分层）。
 */
@Composable
fun NativeGlassPanel(
    modifier: Modifier = Modifier,
    corner: Dp = NativeRadius.Card,
    clear: Boolean = false,
    fill: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.standardCardSurface(corner = corner, clear = clear, fill = fill),
        content = content,
    )
}

/**
 * 柔和渐变光晕胶囊主按钮（DESIGN.md：浅色光晕底 + 墨黑深字，绝不在浅琥珀/冰蓝上写刺眼白字）。
 */
@Composable
fun NativeGlowButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
    brush: Brush = Brush.horizontalGradient(listOf(Color(0xFFBBD4F0), Color(0xFFA6C6EA))),
    contentColor: Color = Color(0xFF122030),
    standaloneGlass: Boolean = false,
    glassTint: Color = AccentAmber,
) {
    val shape = CircleShape
    val interactionSource = remember { MutableInteractionSource() }
    val touchGlow = rememberFlClashTouchGlow(interactionSource, peakStrength = 0.24f)
    val glowOffsetFn = remember(touchGlow) { { touchGlow.offsetState.value } }
    val glowStrengthFn = remember(touchGlow) { { touchGlow.strengthState.value } }
    val backdrop = LocalGlassBackdrop.current
    val isDark = IsDark
    val fg = if (enabled) contentColor else InkMuted
    val tintedStyle = remember(isDark, glassTint) {
        FlClashGlassStyle.tintedButton(isDark, glassTint)
    }

    val surfaceMod = if (standaloneGlass && backdrop != null && enabled) {
        Modifier.flClashLiquidGlass(
            backdrop = backdrop,
            style = tintedStyle,
            glowOffsetPx = glowOffsetFn,
            glowStrength = glowStrengthFn,
            glowReachDp = 56f,
        )
    } else {
        val bgBrush = if (enabled) brush else SolidColor(WellBg)
        Modifier
            .shadow(
                elevation = if (enabled && !isDark) 8.dp else 0.dp,
                shape = shape,
                ambientColor = Color(0x28111113),
                spotColor = Color(0x28111113),
            )
            .clip(shape)
            .background(bgBrush)
            .flClashTintedRim(
                cornerRadius = NativeSize.ButtonHeight / 2,
                rimAlpha = if (enabled) 0.36f else 0.14f,
                hairlineAlpha = if (isDark) 0.22f else 0.12f,
                touchOffset = glowOffsetFn,
                touchGlowAlpha = glowStrengthFn,
            )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(NativeSize.ButtonHeight)
            .flClashElasticPress(interactionSource, enabled = enabled && !busy, maxScaleDelta = 0.025f)
            .then(surfaceMod)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled && !busy,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NativeSpace.Xs),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(NativeSize.IconMd), strokeWidth = 2.dp, color = fg)
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(NativeSize.IconMd))
            }
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
            )
        }
    }
}

/** 0.5dp 列表缩进细分割线 */
@Composable
fun NativeInsetDivider(startPadding: Dp = NativeSpace.Lg + NativeSize.IconMd + NativeSpace.Sm) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startPadding),
        thickness = 0.5.dp,
        color = Hairline.copy(alpha = 0.72f),
    )
}

/** 极简右箭头（InkMuted） */
@Composable
fun NativeChevron(tint: Color = InkMuted) {
    Icon(
        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(NativeSize.IconSm),
    )
}
