package com.fengkao.timetable.ui.glass

import android.graphics.BlendMode
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.effect
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * 屏幕级液态玻璃背景载体：由各屏的 NativeAtmosphereBackdrop 提供，
 * 供直接落在背景画布上的卡片与顶部圆钮实现真实光学折射（零嵌套）。
 */
val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * 移植自 concord-net/FlClash (prism_ui/lib/liquid_glass.dart) 的最高档位（Ultra）液态玻璃光学参数。
 */
data class FlClashGlassStyle(
    val tint: Color,
    val contrast: Float = 0f,
    val blurDp: Float = 2.5f,
    val haze: Float = 0f,
    val hazeBlurDp: Float = 0f,
    val refractionDp: Float = 24f,
    val bevelDp: Float = 16f,
    val saturation: Float = 1.5f,
    val brightness: Float = 1f,
    val rim: Float = 0.6f,
    val rimWidthDp: Float = 1.3f,
    val rimTail: Float = 0f,
    val rimFocus: Float = 0f,
    val rimAdded: Float = 0f,
    val endShade: Float = 0f,
    val dispersionDp: Float = 0f,
    val rimBlurDp: Float = 0f,
    val hairline: Float = 0f,
    val hairlineSide: Float = hairline,
    val sampleMarginDp: Float = 14f,
    val edgeWallTint: Float = 0f,
    val bevelChromaBoost: Float = 0.55f,
    val prismSheen: Float = 0f,
    val transparentContentMode: Boolean = false,
    val prismBgLuma: Float = 0.96f,
    val knownBehindLuma: Float = -1f,
    val shadowAlpha: Float = 0.08f,
    val shadowRadiusDp: Float = 18f,
) {
    fun scale(t: Float): FlClashGlassStyle {
        val amount = t.coerceIn(0f, 1f)
        return copy(
            tint = tint.copy(alpha = tint.alpha * amount),
            contrast = contrast * amount,
            blurDp = blurDp * amount,
            haze = haze * amount,
            refractionDp = refractionDp * amount,
            saturation = 1f + (saturation - 1f) * amount,
            brightness = 1f + (brightness - 1f) * amount,
            rim = rim * amount,
            endShade = endShade * amount,
            dispersionDp = dispersionDp * amount,
            rimBlurDp = rimBlurDp * amount,
            hairline = hairline * amount,
            hairlineSide = hairlineSide * amount,
            edgeWallTint = edgeWallTint * amount,
            bevelChromaBoost = bevelChromaBoost * amount,
            prismSheen = prismSheen * amount,
            shadowAlpha = shadowAlpha * amount,
        )
    }

    companion object {
        /** 底栏胶囊：1:1 对齐 prism_ui LiquidGlassStyle.pill（blur=0 消除散光重影，60dp/20dp 还原底栏边缘自然弯折） */
        fun dock(isDark: Boolean): FlClashGlassStyle {
            val theme = com.fengkao.timetable.ui.theme.CurrentTheme
            return if (isDark) {
                FlClashGlassStyle(
                    tint = theme.darkCardTint.copy(alpha = 0.46f),
                    contrast = -0.30f,
                    blurDp = 0f,
                    haze = 0.72f,
                    hazeBlurDp = 12.0f,
                    refractionDp = 60f,
                    bevelDp = 20f,
                    saturation = 1.65f,
                    brightness = 1.0f,
                    rim = 0.35f,
                    rimWidthDp = 1.3f,
                    rimTail = 0f,
                    rimFocus = 0f,
                    rimAdded = 0f,
                    dispersionDp = 0f,
                    rimBlurDp = 0f,
                    hairline = 0f,
                    hairlineSide = 0f,
                    sampleMarginDp = 16f,
                    edgeWallTint = 0f,
                    bevelChromaBoost = 0f,
                    prismSheen = 0f,
                    shadowAlpha = 0.24f,
                    shadowRadiusDp = 24f,
                )
            } else {
                FlClashGlassStyle(
                    tint = theme.lightCardTint.copy(alpha = 0.28f),
                    contrast = 0.14f,
                    blurDp = 0f,
                    haze = 0.68f,
                    hazeBlurDp = 12.0f,
                    refractionDp = 60f,
                    bevelDp = 20f,
                    saturation = 1.35f,
                    brightness = 1.0f,
                    rim = 0.52f,
                    rimWidthDp = 1.3f,
                    rimTail = 0f,
                    rimFocus = 0f,
                    rimAdded = 0f,
                    dispersionDp = 0f,
                    rimBlurDp = 0f,
                    hairline = 0.35f,
                    hairlineSide = 0.35f,
                    sampleMarginDp = 16f,
                    edgeWallTint = 0f,
                    bevelChromaBoost = 0f,
                    prismSheen = 0f,
                    shadowAlpha = 0.10f,
                    shadowRadiusDp = 24f,
                )
            }
        }

        /** 底栏按住/拖动时升起的清透凸透镜：1:1 对齐 prism_ui LiquidGlassStyle.lens（-4.3dp 外折 + 5.5dp 边缘 + 6.5dp 彩虹色散） */
        fun dockLens(isDark: Boolean): FlClashGlassStyle = FlClashGlassStyle(
            tint = Color.Transparent,
            contrast = 0f,
            blurDp = 0f,
            haze = 0f,
            hazeBlurDp = 0f,
            refractionDp = -4.3f,
            bevelDp = 5.5f,
            saturation = 1.0f,
            brightness = if (isDark) 1.33f else 1.0f,
            rim = if (isDark) 0.30f else 0.58f,
            rimWidthDp = 1.1f,
            rimTail = 0f,
            rimFocus = 0f,
            rimAdded = 0f,
            endShade = 0.045f,
            dispersionDp = 6.5f,
            rimBlurDp = 1.5f,
            hairline = 0.42f,
            hairlineSide = 0.42f,
            sampleMarginDp = 16f,
            edgeWallTint = 0f,
            bevelChromaBoost = 0f,
            prismSheen = 0f,
            shadowAlpha = if (isDark) 0.22f else 0.10f,
            shadowRadiusDp = 10f,
        )

        /** 悬起透镜内的图标文字层：1:1 对齐 prism_ui LiquidGlassStyle.lensContent（11.2dp 斜边渐进弯折 + 3.6dp 色散） */
        fun lensContent(isDark: Boolean): FlClashGlassStyle = FlClashGlassStyle(
            tint = Color.Transparent,
            contrast = 0f,
            blurDp = 0f,
            haze = 0f,
            hazeBlurDp = 0f,
            refractionDp = 12.0f,
            bevelDp = 11.2f,
            saturation = 1.0f,
            brightness = if (isDark) 1.33f else 1.0f,
            rim = 0f,
            rimWidthDp = 0f,
            rimTail = 0f,
            rimFocus = 0f,
            rimAdded = 0f,
            endShade = 0f,
            dispersionDp = 3.6f,
            rimBlurDp = 2.5f,
            hairline = 0f,
            hairlineSide = 0f,
            sampleMarginDp = 16f,
            edgeWallTint = 0f,
            bevelChromaBoost = 0f,
            prismSheen = 0f,
            transparentContentMode = true,
            prismBgLuma = if (isDark) 0.12f else 0.96f,
            shadowAlpha = 0f,
            shadowRadiusDp = 0f,
        )

        /** 悬浮圆形/胶囊玻璃按钮（自动适配天幕顶部明暗极性：暗顶配幽暗深蓝玻璃，亮顶配清透奶白玻璃） */
        fun button(isDark: Boolean): FlClashGlassStyle {
            val theme = com.fengkao.timetable.ui.theme.CurrentTheme
            val topDark = com.fengkao.timetable.ui.theme.EffectiveSkyTopIsDark
            return FlClashGlassStyle(
                tint = if (topDark) theme.previewColors.first().copy(alpha = 0.64f) else theme.lightCardTint.copy(alpha = 0.70f),
                contrast = if (topDark) -0.18f else 0.18f,
                blurDp = 1.6f,
                haze = 0f,
                hazeBlurDp = 0f,
                refractionDp = 24f,
                bevelDp = 12f,
                saturation = 1.14f,
                brightness = if (topDark) 1.06f else 1.0f,
                rim = 0.78f,
                rimWidthDp = 1.5f,
                rimTail = 0.20f,
                rimFocus = 1.0f,
                rimAdded = 0.44f,
                dispersionDp = 9.5f,
                rimBlurDp = 0.20f,
                hairline = if (topDark) 0.34f else 0.28f,
                hairlineSide = if (topDark) 0.52f else 0.46f,
                sampleMarginDp = 14f,
                edgeWallTint = if (topDark) 0f else 0.02f,
                bevelChromaBoost = 0.72f,
                prismSheen = 0.13f,
                shadowAlpha = if (topDark) 0.24f else 0.12f,
                shadowRadiusDp = 16f,
            )
        }

        /** 主题色填充玻璃按钮（LiquidGlassStyle.tinted） */
        fun tintedButton(isDark: Boolean, color: Color): FlClashGlassStyle = FlClashGlassStyle(
            tint = color.copy(alpha = 0.82f),
            contrast = 0f,
            blurDp = 1.6f,
            haze = 0f,
            hazeBlurDp = 0f,
            refractionDp = 22f,
            bevelDp = 14f,
            saturation = 1.25f,
            brightness = 1.0f,
            rim = if (isDark) 0.18f else 0.28f,
            rimWidthDp = 1.2f,
            rimTail = 0.17f,
            rimFocus = 1.0f,
            rimAdded = 0.38f,
            dispersionDp = 8.0f,
            rimBlurDp = 0.20f,
            hairline = if (isDark) 0.06f else 0.34f,
            hairlineSide = if (isDark) 0.73f else 0.5f,
            sampleMarginDp = 14f,
            edgeWallTint = 0f,
            bevelChromaBoost = 0.80f,
            prismSheen = 0.14f,
            shadowAlpha = if (isDark) 0.20f else 0.12f,
            shadowRadiusDp = 16f,
        )
    }
}

private const val AGSL_SHARED_PREAMBLE = """
uniform shader content;
uniform float2 uSizePx;
uniform float uDensity;
uniform float uCornerDp;
uniform float uPaddingPx;
uniform float4 uOptics;
uniform float4 uRimExtra;
uniform float4 uPrism;

const float3 kLuma = float3(0.2126, 0.7152, 0.0722);
const float kLine = 0.67;
const float kLineCap = 0.298;
const float kEndShade = 3.0;
const float kPartReach = 10.0;
const float kPartHold = 7.0;
const float kRimTail = 4.5;

half4 sampleDp(float2 ptDp) {
    float2 px = ptDp * uDensity + uPaddingPx;
    float2 maxPx = max(uSizePx + uPaddingPx * 2.0 - float2(0.5), float2(0.5));
    return content.eval(clamp(px, float2(0.5), maxPx));
}

half4 sampleFrost(float2 ptDp, float frostDp) {
    if (frostDp <= 0.15) {
        return sampleDp(ptDp);
    }
    // 对齐 prism_ui/shaders/liquid_glass.frag 的 Vogel 黄金角圆盘 + 指数高斯权重，消除 8 采样散光重影
    float2 turn = float2(-0.73736888, 0.67549029);
    float2 ray = float2(1.0, 0.0);
    float reach = max(frostDp - 0.5 / uDensity, 0.25) * 2.07846097;
    float ratio = reach / max(frostDp, 0.1);
    float falloff = 0.5 * ratio * ratio;
    float decay = exp(-falloff / 12.0);
    float weight = sqrt(decay);
    float4 sum = float4(sampleDp(ptDp)) * 1.0;
    float total = 1.0;
    for (int i = 0; i < 12; i++) {
        float spread = sqrt((float(i) + 0.5) / 12.0);
        sum += float4(sampleDp(ptDp + ray * reach * spread)) * weight;
        total += weight;
        weight *= decay;
        ray = float2(ray.x * turn.x - ray.y * turn.y, ray.x * turn.y + ray.y * turn.x);
    }
    return half4(sum / total);
}

// 7 段连续光谱色散采样：在正常边缘色散方向抽样，透明文字层保留纯粹预乘 Alpha（不混入假白底）。
float4 sampleSpectrum(float2 centerPt, float2 part, float frostDp, float transparentMode, out float4 unshiftedCenter) {
    float4 sG = float4(sampleFrost(centerPt, frostDp));
    unshiftedCenter = sG;
    if (dot(part, part) < 0.0025) {
        return sG;
    }
    float4 sR = float4(sampleFrost(centerPt + part, frostDp));
    float4 sO = float4(sampleFrost(centerPt + part * 0.6667, frostDp));
    float4 sY = float4(sampleFrost(centerPt + part * 0.3333, frostDp));
    float4 sC = float4(sampleFrost(centerPt - part * 0.3333, frostDp));
    float4 sB = float4(sampleFrost(centerPt - part * 0.6667, frostDp));
    float4 sP = float4(sampleFrost(centerPt - part, frostDp));

    float r = (sR.r * 2.0 + sO.r * 2.0 + sY.r * 2.0 + sP.r) / 7.0;
    float g = (sO.g + sY.g * 2.0 + sG.g * 2.0 + sC.g * 2.0) / 7.0;
    float b = (sC.b + sB.b + sP.b) / 3.0;
    if (transparentMode > 0.5) {
        // 透明图文层只保留中心实像素 Alpha 及有能量通道的光谱彩边，避免橙色处 B=0 配合 max(a)=1 产生纯黑污渍
        float a = clamp(max(sG.a, max(r, max(g, b))), 0.0, 1.0);
        return float4(r, g, b, a);
    }
    float a = (sR.a + sO.a + sY.a + sG.a + sC.a + sB.a + sP.a) / 7.0;
    return float4(r, g, b, max(sG.a, a));
}

float roundedBoxDistance(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - halfSize + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

float2 roundedBoxNormal(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - halfSize + radius;
    float2 n = (q.x > 0.0 && q.y > 0.0)
        ? normalize(q)
        : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
    return n * float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
}

float2 computeRefractionShift(
    float refraction,
    float bevel,
    float halfMinor,
    float inset,
    float rise,
    float2 normal,
    float2 centered,
    bool radialBoost
) {
    if (refraction < 0.0) {
        float bevelEnd = max(halfMinor, bevel + 0.01);
        return normal * (-refraction) * smoothstep(0.0, bevel, inset)
            * (1.0 - smoothstep(bevel, bevelEnd, inset));
    }
    if (refraction > 0.0) {
        float depth = min(refraction, halfMinor) * (1.0 - sqrt(max(1.0 - rise * rise, 0.0)));
        float2 refractDir = normal;
        if (radialBoost && dot(centered, centered) > 0.01) {
            refractDir = normalize(normal + 0.25 * normalize(centered));
        }
        return -refractDir * depth;
    }
    return float2(0.0);
}

float2 computeDispersionPart(
    float inset,
    float2 normal,
    float dispersion,
    float reach,
    float hold,
    out float edgeMask
) {
    edgeMask = 0.0;
    if (dispersion <= 0.0 || inset >= reach) {
        return float2(0.0);
    }
    edgeMask = (0.60 + 0.40 * abs(normal.y) * max(1.0 - inset / hold, 0.0))
        * (1.0 - smoothstep(hold, reach, inset));
    return normal.yx * 0.5 * dispersion * edgeMask;
}
"""

/**
 * 单遍完整 FlClash Ultra AGSL（用于 dockLens / lensContent / button 等组件）：
 * 支持 uPaddingPx 外延采样、7 段光谱色散、透明文字图标背景感知色散、浅色 Fresnel 玻璃壁深、
 * 斜边微光色散折射、顶底高光、0.67dp 外框暗线与触摸光斑。
 */
private const val FL_CLASH_SINGLE_PASS_AGSL = AGSL_SHARED_PREAMBLE + """
uniform float4 uTint;
uniform float4 uLight;
uniform float4 uRim;
uniform float4 uEdge;
uniform float4 uGlow;

half4 main(float2 fragCoord) {
    float d = max(uDensity, 0.5);
    float2 sizeDp = max(uSizePx / d, float2(1.0));
    float2 point = (fragCoord - uPaddingPx) / d;
    float2 halfSize = sizeDp * 0.5;
    float halfMinor = min(halfSize.x, halfSize.y);
    float2 centered = point - halfSize;

    float radius = min(uCornerDp, halfMinor);
    float inset = max(-roundedBoxDistance(centered, halfSize, radius), 0.0);
    float2 normal = roundedBoxNormal(centered, halfSize, radius);

    float refraction = uOptics.x;
    float bevel = max(min(uOptics.y, halfMinor * 0.5), 0.001);
    float rise = 1.0 - clamp(inset / bevel, 0.0, 1.0);
    bool isLens = refraction < 0.0;
    float2 shift = computeRefractionShift(refraction, bevel, halfMinor, inset, rise, normal, centered, false);

    float frost = uRimExtra.x + uEdge.z * rise * rise;
    float edgeMask = 0.0;
    float2 part = computeDispersionPart(inset, normal, uRim.w, kPartReach, kPartHold, edgeMask);

    float4 centerSample;
    float4 base = sampleSpectrum(point + shift, part, frost, uPrism.z, centerSample);

    if (uPrism.z > 0.5) {
        // 悬起透镜内的图文层：中心保持清晰不变形，外缘随圆弧斜边平滑渐进放大与干净色散，背景纯透
        float alpha = base.a;
        if (alpha <= 0.001) {
            return half4(0.0);
        }
        float3 color = base.rgb / alpha;
        float luma = dot(color, kLuma);
        float sat = mix(uOptics.z, uOptics.z + uPrism.x * 0.45, edgeMask);
        color = clamp(mix(float3(luma), color, sat) * uOptics.w, 0.0, 1.0);
        return half4(color * alpha, clamp(alpha, 0.0, 1.0));
    }

    float alpha = base.a;
    float3 color = base.rgb / max(alpha, 0.0001);
    float luma = dot(color, kLuma);
    float sat = mix(uOptics.z, uOptics.z + uPrism.x, edgeMask);
    color = mix(float3(luma), color, sat) * uOptics.w;
    color *= 1.0 - uLight.z * abs(normal.x) * exp(-inset / kEndShade);

    // 晶体斜边微小棱镜色散光晕：在弯曲倒角的高光壁上呈现物理薄膜干涉的轻微青/暖虹彩
    if (uPrism.y > 0.0 && inset < kPartReach) {
        float cornerFactor = pow(abs(normal.x * normal.y) * 2.0, 0.85) * 0.65 + 0.35;
        float lip = exp(-max(inset - kLine, 0.0) / 3.2) * (1.0 - smoothstep(kPartHold, kPartReach, inset));
        float phase = atan(normal.y, normal.x) * 2.0 + inset * 0.35;
        float3 rainbow = float3(
            0.5 + 0.5 * cos(phase),
            0.5 + 0.5 * cos(phase - 2.0944),
            0.5 + 0.5 * cos(phase - 4.1888)
        );
        color = mix(color, clamp(color * (1.0 - 0.14 * uPrism.y) + (rainbow - 0.5) * 0.36 * uPrism.y, 0.0, 1.0), lip * cornerFactor);
    }

    float contrast = uLight.w;
    float clash = 0.0;
    if (contrast != 0.0) {
        float behindLuma;
        if (uPrism.w >= 0.0) {
            behindLuma = uPrism.w;
        } else {
            float4 behind = float4(sampleDp(halfSize))
                + float4(sampleDp(halfSize * float2(0.4, 0.6)))
                + float4(sampleDp(halfSize * float2(1.6, 0.6)))
                + float4(sampleDp(halfSize * float2(0.4, 1.4)))
                + float4(sampleDp(halfSize * float2(1.6, 1.4)));
            behind *= 0.2;
            behindLuma = dot(behind.rgb / max(behind.a, 0.0001), kLuma);
        }
        float sgn = contrast > 0.0 ? 1.0 : -1.0;
        clash = clamp((sgn * (dot(uTint.rgb, kLuma) - behindLuma) - 0.3) / 0.5, 0.0, 1.0);
    }

    float cover = uTint.a + (1.0 - uTint.a) * clash * abs(contrast);
    float coverage = alpha * (1.0 - cover) + cover;
    float3 glass = color * alpha * (1.0 - cover) + uTint.rgb * cover;

    float wallTint = uRimExtra.y;
    if (wallTint > 0.0 && inset > kLine) {
        float wallBand = exp(-max(inset - kLine, 0.0) / 2.6) * (1.0 - smoothstep(bevel * 0.6, bevel, inset));
        glass *= 1.0 - wallTint * wallBand;
    }

    float within = max(inset - kLine, 0.0);
    float facing;
    if (isLens) {
        facing = smoothstep(0.65, 0.95, abs(normal.y));
    } else {
        float rise2 = normal.y * normal.y;
        float rise4 = rise2 * rise2;
        float rise16 = rise4 * rise4 * rise4 * rise4;
        facing = mix(rise2, 0.5 * rise2 * abs(normal.y) * (1.0 + rise16), uRim.y);
    }
    float band = clamp(1.0 - within / max(uLight.y, 0.001), 0.0, 1.0);
    float tail = clamp(1.0 - within / kRimTail, 0.0, 1.0);
    float shine = min(uLight.x * facing * mix(band, tail, uRim.x), 1.0);
    glass += (float3(coverage) - (1.0 - uRim.z) * glass) * shine;

    float lineAlpha = clamp((kLine - inset) * d + 0.5, 0.0, 1.0);
    float across = abs(normal.x);
    float darken = mix(uEdge.x, uEdge.y, across * across * across);
    if ((uEdge.x > 0.0 || uEdge.y > 0.0) && lineAlpha > 0.0) {
        float4 under = float4(sampleDp(point));
        float3 dark = max(under.rgb - kLineCap * under.a, 0.22 * under.rgb);
        glass = mix(glass, mix(under.rgb, dark, darken), lineAlpha);
        coverage = mix(coverage, under.a, lineAlpha);
    }

    if (uGlow.z > 0.0) {
        float2 toGlow = point - uGlow.xy;
        float reachSq = max(uGlow.w * uGlow.w, 1.0);
        glass += uGlow.z * coverage * mix(exp(-dot(toGlow, toGlow) / reachSq), 1.0, 0.25);
    }

    float3 outRgb = clamp(min(glass, float3(coverage)), 0.0, 1.0);
    return half4(outRgb, clamp(coverage, 0.0, 1.0));
}
"""

/**
 * 双分支 Haze 管线分支 Shader：
 * - sharp 分支：uEdge.w > 0 -> 保留锐利边缘折射 + 7 段 RGB 色散，在倒角边缘渐变为 92% 清晰通透
 * - haze 分支：uEdge.w == 0 -> 对系统硬件高斯模糊做同样斜边折射，与 sharp 分支互补守恒 (sharpW + hazeW == 1)
 */
private const val FL_CLASH_OPTICS_BRANCH_AGSL = AGSL_SHARED_PREAMBLE + """
uniform float4 uEdge;

half4 main(float2 fragCoord) {
    float d = max(uDensity, 0.5);
    float2 sizeDp = max(uSizePx / d, float2(1.0));
    float2 point = (fragCoord - uPaddingPx) / d;
    float2 halfSize = sizeDp * 0.5;
    float halfMinor = min(halfSize.x, halfSize.y);
    float2 centered = point - halfSize;

    float radius = min(uCornerDp, halfMinor);
    float inset = max(-roundedBoxDistance(centered, halfSize, radius), 0.0);
    float2 normal = roundedBoxNormal(centered, halfSize, radius);

    float refraction = uOptics.x;
    float bevel = max(min(uOptics.y, halfMinor * 0.5), 0.001);
    float rise = 1.0 - clamp(inset / bevel, 0.0, 1.0);
    float2 shift = computeRefractionShift(refraction, bevel, halfMinor, inset, rise, normal, centered, false);

    float frost = uRimExtra.x + uEdge.z * rise * rise;
    float branchEdgeMask = 0.0;
    float2 part = computeDispersionPart(inset, normal, uEdge.w, kPartReach, kPartHold, branchEdgeMask);

    float4 centerSample;
    float4 base = sampleSpectrum(point + shift, part, frost, 0.0, centerSample);

    float baseHaze = uRimExtra.w;
    float sharpWeight = 1.0 - baseHaze;
    float weight = (uRimExtra.z > 0.5) ? sharpWeight : (1.0 - sharpWeight);
    return half4(clamp(base * weight, 0.0, 1.0));
}
"""

/**
 * 双分支汇总着色器（接收 BlendMode.PLUS 后的融合图像）：
 * 执行局部斜边色度增强、微光棱镜壁彩、5 点背光自适应增稠、Tint 叠色、顶底高光、0.67dp 外框暗线与触摸光斑。
 */
private const val FL_CLASH_FINISH_AGSL = AGSL_SHARED_PREAMBLE + """
uniform float4 uTint;
uniform float4 uLight;
uniform float4 uRim;
uniform float4 uEdge;
uniform float4 uGlow;

half4 main(float2 fragCoord) {
    float d = max(uDensity, 0.5);
    float2 sizeDp = max(uSizePx / d, float2(1.0));
    float2 point = (fragCoord - uPaddingPx) / d;
    float2 halfSize = sizeDp * 0.5;
    float halfMinor = min(halfSize.x, halfSize.y);
    float2 centered = point - halfSize;

    float radius = min(uCornerDp, halfMinor);
    float inset = max(-roundedBoxDistance(centered, halfSize, radius), 0.0);
    float2 normal = roundedBoxNormal(centered, halfSize, radius);
    float bevel = max(min(uOptics.y, halfMinor * 0.5), 0.001);
    float edgeMask = 1.0 - smoothstep(kPartHold, kPartReach, inset);

    float4 base = float4(sampleDp(point));
    float alpha = base.a;
    float3 color = base.rgb / max(alpha, 0.0001);
    float luma = dot(color, kLuma);
    float sat = mix(uOptics.z, uOptics.z + uPrism.x, edgeMask);
    color = mix(float3(luma), color, sat) * uOptics.w;
    color *= 1.0 - uLight.z * abs(normal.x) * exp(-inset / kEndShade);

    if (uPrism.y > 0.0 && inset < kPartReach) {
        float cornerFactor = pow(abs(normal.x * normal.y) * 2.0, 0.85) * 0.65 + 0.35;
        float lip = exp(-max(inset - kLine, 0.0) / 3.2) * edgeMask;
        float phase = atan(normal.y, normal.x) * 2.0 + inset * 0.35;
        float3 rainbow = float3(
            0.5 + 0.5 * cos(phase),
            0.5 + 0.5 * cos(phase - 2.0944),
            0.5 + 0.5 * cos(phase - 4.1888)
        );
        color = mix(color, clamp(color * (1.0 - 0.12 * uPrism.y) + (rainbow - 0.5) * 0.32 * uPrism.y, 0.0, 1.0), lip * cornerFactor);
    }

    float contrast = uLight.w;
    float clash = 0.0;
    if (contrast != 0.0) {
        float behindLuma;
        if (uPrism.w >= 0.0) {
            behindLuma = uPrism.w;
        } else {
            float4 behind = float4(sampleDp(halfSize))
                + float4(sampleDp(halfSize * float2(0.4, 0.6)))
                + float4(sampleDp(halfSize * float2(1.6, 0.6)))
                + float4(sampleDp(halfSize * float2(0.4, 1.4)))
                + float4(sampleDp(halfSize * float2(1.6, 1.4)));
            behind *= 0.2;
            behindLuma = dot(behind.rgb / max(behind.a, 0.0001), kLuma);
        }
        float sgn = contrast > 0.0 ? 1.0 : -1.0;
        clash = clamp((sgn * (dot(uTint.rgb, kLuma) - behindLuma) - 0.3) / 0.5, 0.0, 1.0);
    }

    float cover = uTint.a + (1.0 - uTint.a) * clash * abs(contrast);
    float coverage = alpha * (1.0 - cover) + cover;
    float3 glass = color * alpha * (1.0 - cover) + uTint.rgb * cover;

    float wallTint = uRimExtra.y;
    if (wallTint > 0.0 && inset > kLine) {
        float wallBand = exp(-max(inset - kLine, 0.0) / 2.6) * (1.0 - smoothstep(bevel * 0.6, bevel, inset));
        glass *= 1.0 - wallTint * wallBand;
    }

    float within = max(inset - kLine, 0.0);
    float rise2 = normal.y * normal.y;
    float rise4 = rise2 * rise2;
    float rise16 = rise4 * rise4 * rise4 * rise4;
    float facing = mix(rise2, 0.5 * rise2 * abs(normal.y) * (1.0 + rise16), uRim.y);
    float band = clamp(1.0 - within / max(uLight.y, 0.001), 0.0, 1.0);
    float tail = clamp(1.0 - within / kRimTail, 0.0, 1.0);
    float shine = min(uLight.x * facing * mix(band, tail, uRim.x), 1.0);
    glass += (float3(coverage) - (1.0 - uRim.z) * glass) * shine;

    float lineAlpha = clamp((kLine - inset) * d + 0.5, 0.0, 1.0);
    float across = abs(normal.x);
    float darken = mix(uEdge.x, uEdge.y, across * across * across);
    if ((uEdge.x > 0.0 || uEdge.y > 0.0) && lineAlpha > 0.0) {
        float3 dark = max(base.rgb - kLineCap * base.a, 0.22 * base.rgb);
        glass = mix(glass, mix(base.rgb, dark, darken), lineAlpha);
        coverage = mix(coverage, base.a, lineAlpha);
    }

    if (uGlow.z > 0.0) {
        float2 toGlow = point - uGlow.xy;
        float reachSq = max(uGlow.w * uGlow.w, 1.0);
        glass += uGlow.z * coverage * mix(exp(-dot(toGlow, toGlow) / reachSq), 1.0, 0.25);
    }

    float3 outRgb = clamp(min(glass, float3(coverage)), 0.0, 1.0);
    return half4(outRgb, clamp(coverage, 0.0, 1.0));
}
"""

@Volatile private var cachedReduceMotion: Boolean? = null

@Composable
internal fun rememberReduceMotion(): Boolean {
    cachedReduceMotion?.let { return it }
    val context = LocalContext.current.applicationContext
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false).also { cachedReduceMotion = it }
    }
}

private fun BackdropEffectScope.applyCommonUniforms(
    shader: RuntimeShader,
    wPx: Float,
    hPx: Float,
    densityPx: Float,
    cornerDp: Float,
    paddingPx: Float,
    style: FlClashGlassStyle,
    isSharpBranch: Float,
    blurOverride: Float = style.blurDp,
) {
    shader.setFloatUniform("uSizePx", wPx, hPx)
    shader.setFloatUniform("uDensity", densityPx)
    shader.setFloatUniform("uCornerDp", cornerDp)
    shader.setFloatUniform("uPaddingPx", paddingPx)
    shader.setFloatUniform("uOptics", style.refractionDp, style.bevelDp, style.saturation, style.brightness)
    shader.setFloatUniform("uRimExtra", blurOverride, style.edgeWallTint, isSharpBranch, style.haze)
    shader.setFloatUniform(
        "uPrism",
        style.bevelChromaBoost,
        style.prismSheen,
        if (style.transparentContentMode) 1f else 0f,
        if (style.transparentContentMode) style.prismBgLuma else style.knownBehindLuma,
    )
}

/**
 * 在 Android 13+（API 33+）直接把 FlClash Ultra 着色器接到 BackdropEffectScope 管线中；
 * 低版本平滑回退到 Kyant Backdrop 的原生 vibrancy + blur + lens 折射。
 */
@Composable
fun Modifier.flClashLiquidGlass(
    backdrop: Backdrop,
    style: FlClashGlassStyle,
    corner: Dp? = null,
    pressProgress: (() -> Float)? = null,
    pressScaleDp: Float = 4f,
    glowOffsetPx: (() -> Offset?)? = null,
    glowStrength: (() -> Float)? = null,
    glowReachDp: Float = 42f,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    onSurface: (DrawScope.() -> Unit)? = null,
): Modifier {
    val density = LocalDensity.current
    val needsLayerBlock = pressProgress != null || layerBlock != null
    val reduceMotion = if (needsLayerBlock) rememberReduceMotion() else false
    val hazePx = with(density) { style.hazeBlurDp.dp.toPx() }
    val pressPx = if (pressProgress != null) with(density) { pressScaleDp.dp.toPx() } else 0f
    val shape: Shape = remember(corner) { corner?.let { RoundedCornerShape(it) } ?: Capsule() }
    val useAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        (abs(style.refractionDp) > 0.01f || style.hazeBlurDp > 0.5f || style.blurDp > 0.5f ||
            style.dispersionDp > 0.01f || style.rim > 0.01f || style.tint.alpha > 0.01f)

    val activeLayerBlock: (GraphicsLayerScope.() -> Unit)? = if (!needsLayerBlock) {
        null
    } else {
        remember(reduceMotion, pressProgress, pressPx, layerBlock) {
            {
                if (!reduceMotion && pressProgress != null && size.width > 0f) {
                    val p = pressProgress()
                    if (p > 0f) {
                        val s = lerp(1f, 1f + pressPx / size.width, p)
                        scaleX = s
                        scaleY = s
                    }
                }
                layerBlock?.invoke(this)
            }
        }
    }

    val shapeProvider = remember(shape) { { shape } }
    val shadowProvider = remember(style.shadowAlpha, style.shadowRadiusDp) {
        {
            if (style.shadowAlpha > 0f) {
                Shadow(radius = style.shadowRadiusDp.dp, alpha = style.shadowAlpha)
            } else null
        }
    }
    val surfaceProvider = remember(useAgsl, style.tint, onSurface) {
        val block: (DrawScope.() -> Unit) = {
            if (!useAgsl && style.tint.alpha > 0f) {
                drawRect(style.tint)
            }
            onSurface?.invoke(this)
        }
        block
    }

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = shapeProvider,
        effects = {
            val wPx = size.width.coerceAtLeast(1f)
            val hPx = size.height.coerceAtLeast(1f)
            val wDp = wPx / density.density
            val hDp = hPx / density.density
            val cornerDp = corner?.value ?: (min(wDp, hDp) * 0.5f)
            val gStrength = glowStrength?.invoke() ?: 0f
            val gPos = if (gStrength > 0.005f) glowOffsetPx?.invoke() else null
            val gxDp = if (gPos != null) gPos.x / density.density else wDp * 0.5f
            val gyDp = if (gPos != null) gPos.y / density.density else hDp * 0.5f

            if (useAgsl) {
                val marginPx = with(density) { style.sampleMarginDp.dp.toPx() }
                val useHazeBranch = style.haze > 0.01f && hazePx > 0.5f

                if (useHazeBranch) {
                    val padPx = ceil(max(marginPx, hazePx * 1.25f))
                    this.padding = padPx

                    val sharpShader = obtainRuntimeShader("flclash-optics-sharp", FL_CLASH_OPTICS_BRANCH_AGSL)
                    applyCommonUniforms(sharpShader, wPx, hPx, density.density, cornerDp, padPx, style, 1f)
                    sharpShader.setFloatUniform("uEdge", style.hairline, style.hairlineSide, style.rimBlurDp, style.dispersionDp)
                    val sharpEffect = RenderEffect.createRuntimeShaderEffect(sharpShader, "content")

                    val hazeShader = obtainRuntimeShader("flclash-optics-haze", FL_CLASH_OPTICS_BRANCH_AGSL)
                    applyCommonUniforms(hazeShader, wPx, hPx, density.density, cornerDp, padPx, style, 0f, blurOverride = 0f)
                    hazeShader.setFloatUniform("uEdge", style.hairline, style.hairlineSide, 0f, 0f)
                    val blurEffect = RenderEffect.createBlurEffect(hazePx, hazePx, Shader.TileMode.CLAMP)
                    val hazeBranch = RenderEffect.createChainEffect(
                        RenderEffect.createRuntimeShaderEffect(hazeShader, "content"),
                        blurEffect,
                    )

                    val blended = RenderEffect.createBlendModeEffect(hazeBranch, sharpEffect, BlendMode.PLUS)

                    val finishShader = obtainRuntimeShader("flclash-finish", FL_CLASH_FINISH_AGSL)
                    applyCommonUniforms(finishShader, wPx, hPx, density.density, cornerDp, padPx, style, 1f)
                    finishShader.setFloatUniform("uTint", style.tint.red, style.tint.green, style.tint.blue, style.tint.alpha)
                    finishShader.setFloatUniform("uLight", style.rim, style.rimWidthDp, style.endShade, style.contrast)
                    finishShader.setFloatUniform("uRim", style.rimTail, style.rimFocus, style.rimAdded, style.dispersionDp)
                    finishShader.setFloatUniform("uEdge", style.hairline, style.hairlineSide, style.rimBlurDp, 0f)
                    finishShader.setFloatUniform("uGlow", gxDp, gyDp, gStrength, glowReachDp)
                    val finishEffect = RenderEffect.createRuntimeShaderEffect(finishShader, "content")

                    effect(RenderEffect.createChainEffect(finishEffect, blended))
                } else {
                    // 单遍分支若带基础磨砂（如 button/tintedButton），先用系统硬件可分离高斯模糊预处理，
                    // 将着色器内 7×Vogel 圆盘采样（~153 次/px）降至 7 次/px（20×+ GPU 提速），视觉等效且消除大面积片元纹理风暴。
                    val usePreBlur = !style.transparentContentMode && style.blurDp > 0.25f
                    val preBlurPx = if (usePreBlur) with(density) { (style.blurDp + style.rimBlurDp * 0.25f).dp.toPx() } else 0f
                    val padPx = ceil(max(marginPx, preBlurPx * 1.5f))
                    this.padding = padPx

                    val shader = obtainRuntimeShader("flclash-ultra-single", FL_CLASH_SINGLE_PASS_AGSL)
                    applyCommonUniforms(
                        shader = shader,
                        wPx = wPx,
                        hPx = hPx,
                        densityPx = density.density,
                        cornerDp = cornerDp,
                        paddingPx = padPx,
                        style = style,
                        isSharpBranch = 1f,
                        blurOverride = if (usePreBlur) 0f else style.blurDp,
                    )
                    shader.setFloatUniform("uTint", style.tint.red, style.tint.green, style.tint.blue, style.tint.alpha)
                    shader.setFloatUniform("uLight", style.rim, style.rimWidthDp, style.endShade, style.contrast)
                    shader.setFloatUniform("uRim", style.rimTail, style.rimFocus, style.rimAdded, style.dispersionDp)
                    shader.setFloatUniform("uEdge", style.hairline, style.hairlineSide, if (usePreBlur) 0f else style.rimBlurDp, 0f)
                    shader.setFloatUniform("uGlow", gxDp, gyDp, gStrength, glowReachDp)
                    val shaderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
                    if (usePreBlur && preBlurPx > 0.5f) {
                        val blurEffect = RenderEffect.createBlurEffect(preBlurPx, preBlurPx, Shader.TileMode.CLAMP)
                        effect(RenderEffect.createChainEffect(shaderEffect, blurEffect))
                    } else {
                        effect(shaderEffect)
                    }
                }
            } else {
                val fallbackBlurPx = if (style.haze > 0.01f && hazePx > 0.5f) hazePx else with(density) { style.blurDp.dp.toPx() }
                if (fallbackBlurPx > 0.5f) {
                    blur(fallbackBlurPx)
                }
                vibrancy()
                val lensPx = abs(style.refractionDp).coerceIn(4f, 24f).dp.toPx()
                lens(lensPx, lensPx, chromaticAberration = style.dispersionDp > 0f)
            }
        },
        highlight = if (useAgsl) null else {
            {
                Highlight(
                    width = style.rimWidthDp.dp,
                    alpha = style.rim.coerceIn(0f, 1f),
                    style = HighlightStyle.Default(),
                )
            }
        },
        shadow = shadowProvider,
        layerBlock = activeLayerBlock,
        onDrawSurface = surfaceProvider,
    )
}

/**
 * 移植自 FlClash ElasticPress：按压时以 Spring(311f, 0.593f) 向外柔和胀大，松手弹性回弹。
 */
fun Modifier.flClashElasticPress(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    maxScaleDelta: Float = 0.045f,
): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(interactionSource, enabled, reduceMotion) {
        if (!enabled || reduceMotion) {
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    scale.animateTo(
                        1f + maxScaleDelta,
                        spring(dampingRatio = 0.593f, stiffness = 311f),
                    )
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    scale.animateTo(
                        1f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 360f),
                    )
                }
            }
        }
    }
    this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

class FlClashTouchGlowState(
    val offsetState: State<Offset?>,
    val strengthState: State<Float>,
)

/**
 * 追踪按钮/面板按压局部坐标与发光强度，以 State 句柄返回以在绘制阶段读取，
 * 避免按压 120ms/360ms 渐变期间每帧触发整个按钮组合树重组。
 */
@Composable
fun rememberFlClashTouchGlow(
    interactionSource: InteractionSource,
    peakStrength: Float = 0.22f,
): FlClashTouchGlowState {
    val pressOffset = remember { mutableStateOf<Offset?>(null) }
    val pressed by interactionSource.collectIsPressedAsState()
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press) {
                pressOffset.value = interaction.pressPosition
            }
        }
    }
    val strength = animateFloatAsState(
        targetValue = if (pressed) peakStrength else 0f,
        animationSpec = tween(durationMillis = if (pressed) 120 else 360),
        label = "flClashTouchGlow",
    )
    return remember(pressOffset, strength) { FlClashTouchGlowState(pressOffset, strength) }
}

/**
 * 为已使用自定义渐变的胶囊按钮叠加 FlClash 顶底高光描边、0.67dp 微暗外线及触摸发光。
 */
fun Modifier.flClashTintedRim(
    cornerRadius: Dp,
    rimAlpha: Float = 0.34f,
    hairlineAlpha: Float = 0.14f,
    touchOffset: (() -> Offset?)? = null,
    touchGlowAlpha: () -> Float = { 0f },
): Modifier = this.drawWithContent {
    drawContent()
    val r = min(cornerRadius.toPx(), min(size.width, size.height) * 0.5f)
    val cr = CornerRadius(r, r)
    val strokePx = 1.1.dp.toPx()
    val rimBrush = Brush.verticalGradient(
        0.0f to Color.White.copy(alpha = rimAlpha),
        0.48f to Color.White.copy(alpha = rimAlpha * 0.08f),
        0.72f to Color.White.copy(alpha = rimAlpha * 0.05f),
        1.0f to Color.White.copy(alpha = rimAlpha * 0.55f),
    )
    drawRoundRect(
        brush = rimBrush,
        cornerRadius = cr,
        style = Stroke(width = strokePx),
    )
    if (hairlineAlpha > 0f) {
        drawRoundRect(
            color = Color.Black.copy(alpha = hairlineAlpha),
            cornerRadius = cr,
            style = Stroke(width = 0.67.dp.toPx()),
        )
    }
    val glowAlpha = touchGlowAlpha()
    if (glowAlpha > 0.005f) {
        val center = touchOffset?.invoke() ?: Offset(size.width * 0.5f, size.height * 0.5f)
        val radius = (size.height * 1.1f).coerceAtLeast(1f)
        drawRoundRect(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = glowAlpha),
                1f to Color.Transparent,
                center = center,
                radius = radius,
            ),
            cornerRadius = cr,
        )
    }
}
