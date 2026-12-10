package com.fengkao.timetable.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.fengkao.timetable.R

/** 点阵大数字字体（已静态固化为 ROND=100, wght=900，零运行时轴实例化开销） */
val DotoFamily = FontFamily(
    Font(R.font.doto_bold, FontWeight.Bold),
)

/** 瑞士精密仪器数字字体（Barlow Semi Condensed Bold，无点阵干练工业感） */
val BarlowFamily = FontFamily(
    Font(R.font.barlow_bold, FontWeight.Bold),
)

/** 等宽工业微标签字体（Space Mono，适配点阵风格） */
val SpaceMonoFamily = FontFamily(
    Font(R.font.space_mono_regular, FontWeight.Normal),
    Font(R.font.space_mono_bold, FontWeight.Bold),
)

/** 精密等宽辅助标签字体（IBM Plex Mono，适配瑞士仪器风格） */
val PlexMonoFamily = FontFamily(
    Font(R.font.plex_mono_medium, FontWeight.Normal),
    Font(R.font.plex_mono_medium, FontWeight.Bold),
)

val MonoFamily: FontFamily
    get() = if (ThemePreference.isSwissTheme) PlexMonoFamily else SpaceMonoFamily

val MonoTabularStyle: TextStyle
    get() = TextStyle(
        fontFamily = MonoFamily,
        fontFeatureSettings = "tnum",
    )

/** Native 排版阶梯（DESIGN.md：严格 ≥ 11sp，默认支持等宽数字 tnum） */
private val AppTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

/** Native 圆角家族：8dp 进度带 / 24dp 瓷砖 / 26dp 列表面板 / 28dp 主控与 Sheet */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** 外观模式：跟随系统 / 固定浅色 / 固定深色。 */
enum class ThemeMode(val stored: String, val label: String) {
    System("system", "跟随系统"),
    Light("light", "浅色"),
    Dark("dark", "深色");

    companion object {
        fun of(stored: String?): ThemeMode = entries.firstOrNull { it.stored == stored } ?: System
    }
}

/** 数字展示字体模式：点阵工业 / 瑞士仪器（无点阵）。 */
enum class AppFontStyle(val stored: String, val label: String) {
    DotMatrix("dot", "点阵工业"),
    Normal("normal", "瑞士仪器");

    companion object {
        fun of(stored: String?): AppFontStyle = entries.firstOrNull { it.stored == stored } ?: Normal
    }
}

/** 当前外观偏好，由设置页写入，TimetableTheme 与 NativeAtmosphereBackdrop 读取。 */
object ThemePreference {
    var mode by mutableStateOf(ThemeMode.System)
    var useSystemDefaultTheme by mutableStateOf(true)
    var manualBackdropTheme by mutableStateOf(BackdropTheme.SwissInstrument)
    var textureOverlay by mutableStateOf(true)
    var fontStyle by mutableStateOf(AppFontStyle.Normal)
    var customBackdropPath by mutableStateOf("")

    val backdropTheme: BackdropTheme
        get() = if (useSystemDefaultTheme) {
            if (IsDark) BackdropTheme.NothingDark else BackdropTheme.SwissInstrument
        } else {
            manualBackdropTheme
        }

    val isSwissTheme: Boolean
        get() = fontStyle != AppFontStyle.DotMatrix
}

/** 动态展示数字字体：随用户「字体模式」偏好在点阵字体与瑞士工业数字间切换 */
val HeroDigitFamily: FontFamily
    get() = if (ThemePreference.fontStyle == AppFontStyle.DotMatrix) DotoFamily else BarlowFamily

@Composable
fun TimetableTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val useAuto = ThemePreference.useSystemDefaultTheme
    val hasCustom = ThemePreference.customBackdropPath.isNotBlank()
    val dark = when {
        hasCustom -> systemDark
        useAuto -> systemDark
        ThemePreference.mode == ThemeMode.Light -> false
        ThemePreference.mode == ThemeMode.Dark -> true
        else -> systemDark
    }
    // 同步对齐全局主题极性，避免首帧新旧极性混用与二次全树重组
    updateThemeDark(dark)
    val currentBackdrop = if (useAuto) {
        if (dark) BackdropTheme.NothingDark else BackdropTheme.SwissInstrument
    } else {
        ThemePreference.manualBackdropTheme
    }
    updateBackdropTheme(currentBackdrop)
    val customPath = ThemePreference.customBackdropPath
    val skyTopDark = EffectiveSkyTopIsDark
    val effectiveDark = IsDark
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(skyTopDark, effectiveDark, currentBackdrop, customPath) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            // 随所选纹理主题或自定义图片顶部深浅自动切换系统状态栏文字颜色（浅顶黑字 / 深顶白字）
            isAppearanceLightStatusBars = !skyTopDark
            isAppearanceLightNavigationBars = !effectiveDark
        }
    }
    val scheme = if (effectiveDark) {
        darkColorScheme(
            primary = currentBackdrop.darkAccent,
            onPrimary = AccentOnColor,
            primaryContainer = currentBackdrop.darkAccentSoft,
            onPrimaryContainer = Color(0xFFF5F5F2),
            secondary = InkMid,
            background = CanvasBg,
            onBackground = SkyInkPrimary,
            surface = currentBackdrop.darkCardTint.copy(alpha = 1f),
            onSurface = Color(0xFFF5F5F2),
            surfaceVariant = currentBackdrop.darkWellBg,
            onSurfaceVariant = InkMid,
            outlineVariant = currentBackdrop.darkHairline,
            error = SignalError,
        )
    } else {
        lightColorScheme(
            primary = currentBackdrop.lightAccent,
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = currentBackdrop.lightAccentSoft,
            onPrimaryContainer = currentBackdrop.lightInkDark,
            secondary = currentBackdrop.lightInkMid,
            background = CanvasBg,
            onBackground = SkyInkPrimary,
            surface = currentBackdrop.lightCardTint.copy(alpha = 1f),
            onSurface = currentBackdrop.lightInkDark,
            surfaceVariant = currentBackdrop.lightWellBg,
            onSurfaceVariant = currentBackdrop.lightInkMid,
            outlineVariant = currentBackdrop.lightHairline,
            error = SignalError,
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
