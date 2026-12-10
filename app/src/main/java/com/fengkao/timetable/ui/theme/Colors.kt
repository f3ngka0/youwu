package com.fengkao.timetable.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * 10 套高可读 Nothing OS 风格主题（统一单色克制语义 + 自动极性联动，杜绝白底糊黑卡）。
 */
enum class BackdropTheme(
    val stored: String,
    val title: String,
    val zhTitle: String,
    val previewColors: List<Color>,
    val defaultDark: Boolean,
    val adaptivePolarity: Boolean,
    val alwaysDarkCards: Boolean,
    val skyTopIsDark: Boolean,
    val skyBottomIsDark: Boolean,
    val skyInkPrimary: Color,
    val skyInkSecondary: Color,
    val skyInkMuted: Color,
    val skyAccent: Color,
    val skyAccentGlow: Color,
    val lightAccent: Color,
    val lightAccentGlow: Color,
    val lightAccentSoft: Color,
    val lightCardTint: Color,
    val lightCardClear: Color,
    val lightInkDark: Color,
    val lightInkMid: Color,
    val lightWellBg: Color,
    val lightHairline: Color,
    val darkAccent: Color,
    val darkAccentGlow: Color,
    val darkAccentSoft: Color,
    val darkCardTint: Color,
    val darkCardClear: Color,
    val darkWellBg: Color,
    val darkHairline: Color,
) {
    StardustRim(
        stored = "stardust_rim",
        title = "Stardust Rim",
        zhTitle = "星尘微光",
        previewColors = listOf(Color(0xFF06070A), Color(0xFF3E6CA6), Color(0xFFA63E20), Color(0xFFD97246), Color(0xFF06070A)),
        defaultDark = true,
        adaptivePolarity = false,
        alwaysDarkCards = true,
        skyTopIsDark = true,
        skyBottomIsDark = true,
        skyInkPrimary = Color(0xFFF5F5F2),
        skyInkSecondary = Color(0xFFD4D7DF),
        skyInkMuted = Color(0xFF9EA2AC),
        skyAccent = Color(0xFFFF9A66),
        skyAccentGlow = Color(0xFF84BAF6),
        lightAccent = Color(0xFF141416),
        lightAccentGlow = Color(0xFF2D2E32),
        lightAccentSoft = Color(0xFFEAEAE6),
        lightCardTint = Color(0xF0FFFFFF),
        lightCardClear = Color(0xE0F7F7F5),
        lightInkDark = Color(0xFF141416),
        lightInkMid = Color(0xFF555860),
        lightWellBg = Color(0xFFE8E8E4),
        lightHairline = Color(0xFFDADAD5),
        darkAccent = Color(0xFFF2F2EE),
        darkAccentGlow = Color(0xFFFF9A66),
        darkAccentSoft = Color(0xFF23252C),
        darkCardTint = Color(0xF0111318),
        darkCardClear = Color(0xE2111318),
        darkWellBg = Color(0xFF1C1F26),
        darkHairline = Color(0xFF2B2F3A),
    ),
    SwissInstrument(
        stored = "swiss_instrument",
        title = "Swiss Instrument",
        zhTitle = "瑞士仪器",
        previewColors = listOf(Color(0xFF0D0E11), Color(0xFF14171D), Color(0xFFD71921), Color(0xFFE5E8EE), Color(0xFFEFF1F4)),
        defaultDark = false,
        adaptivePolarity = true,
        alwaysDarkCards = false,
        skyTopIsDark = true,
        skyBottomIsDark = true,
        skyInkPrimary = Color(0xFFF3F4F6),
        skyInkSecondary = Color(0xFFA6ACB8),
        skyInkMuted = Color(0xFF6D7482),
        skyAccent = Color(0xFFD71921),
        skyAccentGlow = Color(0xFFE62B33),
        lightAccent = Color(0xFFD71921),
        lightAccentGlow = Color(0xFFE62B33),
        lightAccentSoft = Color(0x1AD71921),
        lightCardTint = Color(0xF6FAFBFD),
        lightCardClear = Color(0xECFAFBFD),
        lightInkDark = Color(0xFF111317),
        lightInkMid = Color(0xFF4D535E),
        lightWellBg = Color(0xFFE2E5EC),
        lightHairline = Color(0xFFD1D5DF),
        darkAccent = Color(0xFFE62B33),
        darkAccentGlow = Color(0xFFD71921),
        darkAccentSoft = Color(0x2BD71921),
        darkCardTint = Color(0xEE17191F),
        darkCardClear = Color(0xDE191C23),
        darkWellBg = Color(0xFF21242D),
        darkHairline = Color(0xFF2F3440),
    ),
    NothingDark(
        stored = "nothing_dark",
        title = "Nothing Dark",
        zhTitle = "纯黑工业",
        previewColors = listOf(Color(0xFF000000), Color(0xFF0C0C0E), Color(0xFF1A1A1E), Color(0xFF2E2E34), Color(0xFF000000)),
        defaultDark = true,
        adaptivePolarity = false,
        alwaysDarkCards = true,
        skyTopIsDark = true,
        skyBottomIsDark = true,
        skyInkPrimary = Color(0xFFF6F6F4),
        skyInkSecondary = Color(0xFFC8C8CE),
        skyInkMuted = Color(0xFF8F9199),
        skyAccent = Color(0xFFF6F6F4),
        skyAccentGlow = Color(0xFFFFFFFF),
        lightAccent = Color(0xFF141416),
        lightAccentGlow = Color(0xFF2B2B2E),
        lightAccentSoft = Color(0xFFE8E8E5),
        lightCardTint = Color(0xF2FFFFFF),
        lightCardClear = Color(0xE4F5F5F2),
        lightInkDark = Color(0xFF141416),
        lightInkMid = Color(0xFF56585E),
        lightWellBg = Color(0xFFE8E8E4),
        lightHairline = Color(0xFFD9D9D4),
        darkAccent = Color(0xFFF4F4F1),
        darkAccentGlow = Color(0xFFFFFFFF),
        darkAccentSoft = Color(0xFF222226),
        darkCardTint = Color(0xF5111113),
        darkCardClear = Color(0xE6161619),
        darkWellBg = Color(0xFF1D1D21),
        darkHairline = Color(0xFF2C2C32),
    ),
    NothingLight(
        stored = "nothing_light",
        title = "Nothing Light",
        zhTitle = "纸白工业",
        previewColors = listOf(Color(0xFFF3F3F0), Color(0xFFEBEBE7), Color(0xFFDFDFDA), Color(0xFFD0D0CA), Color(0xFFF3F3F0)),
        defaultDark = false,
        adaptivePolarity = false,
        alwaysDarkCards = false,
        skyTopIsDark = false,
        skyBottomIsDark = false,
        skyInkPrimary = Color(0xFF141416),
        skyInkSecondary = Color(0xFF45474D),
        skyInkMuted = Color(0xFF70737B),
        skyAccent = Color(0xFF141416),
        skyAccentGlow = Color(0xFF33353A),
        lightAccent = Color(0xFF141416),
        lightAccentGlow = Color(0xFF2F3136),
        lightAccentSoft = Color(0xFFE6E6E2),
        lightCardTint = Color(0xF5FFFFFF),
        lightCardClear = Color(0xE8FAFAFA),
        lightInkDark = Color(0xFF141416),
        lightInkMid = Color(0xFF575A62),
        lightWellBg = Color(0xFFE9E9E5),
        lightHairline = Color(0xFFDDDDD8),
        darkAccent = Color(0xFFF4F4F1),
        darkAccentGlow = Color(0xFFFFFFFF),
        darkAccentSoft = Color(0xFF232327),
        darkCardTint = Color(0xF2121215),
        darkCardClear = Color(0xE418181C),
        darkWellBg = Color(0xFF1F1F24),
        darkHairline = Color(0xFF2F2F36),
    ),
    LucentMist(
        stored = "lucent_mist",
        title = "Lucent Mist",
        zhTitle = "微光磨砂",
        previewColors = listOf(Color(0xFF0E1117), Color(0xFF1E2430), Color(0xFF343D4D), Color(0xFF1B2029), Color(0xFF0B0D12)),
        defaultDark = true,
        adaptivePolarity = true,
        alwaysDarkCards = false,
        skyTopIsDark = true,
        skyBottomIsDark = true,
        skyInkPrimary = Color(0xFFF4F5F7),
        skyInkSecondary = Color(0xFFCFD4DE),
        skyInkMuted = Color(0xFF969CA8),
        skyAccent = Color(0xFFF4F5F7),
        skyAccentGlow = Color(0xFFFFFFFF),
        lightAccent = Color(0xFF16181D),
        lightAccentGlow = Color(0xFF343942),
        lightAccentSoft = Color(0xFFE5E8EE),
        lightCardTint = Color(0xEDFFFFFF),
        lightCardClear = Color(0xDFF6F8FA),
        lightInkDark = Color(0xFF14161B),
        lightInkMid = Color(0xFF535863),
        lightWellBg = Color(0xFFE7E9EE),
        lightHairline = Color(0xFFD8DCE4),
        darkAccent = Color(0xFFF2F4F7),
        darkAccentGlow = Color(0xFFFFFFFF),
        darkAccentSoft = Color(0xFF232833),
        darkCardTint = Color(0xEB13161E),
        darkCardClear = Color(0xDC191D26),
        darkWellBg = Color(0xFF1F242F),
        darkHairline = Color(0xFF2E3442),
    ),
    GraphitePlate(
        stored = "graphite_plate",
        title = "Graphite Plate",
        zhTitle = "石墨暗纹",
        previewColors = listOf(Color(0xFF0E0F12), Color(0xFF17191E), Color(0xFF23262E), Color(0xFF1A1C22), Color(0xFF0D0E11)),
        defaultDark = true,
        adaptivePolarity = false,
        alwaysDarkCards = true,
        skyTopIsDark = true,
        skyBottomIsDark = true,
        skyInkPrimary = Color(0xFFF4F5F7),
        skyInkSecondary = Color(0xFFCFD3DC),
        skyInkMuted = Color(0xFF9398A3),
        skyAccent = Color(0xFFE8EBF0),
        skyAccentGlow = Color(0xFFFFFFFF),
        lightAccent = Color(0xFF1A1C20),
        lightAccentGlow = Color(0xFF353840),
        lightAccentSoft = Color(0xFFE6E8EC),
        lightCardTint = Color(0xF0FFFFFF),
        lightCardClear = Color(0xE0F5F6F8),
        lightInkDark = Color(0xFF14161A),
        lightInkMid = Color(0xFF565A63),
        lightWellBg = Color(0xFFE8EAEE),
        lightHairline = Color(0xFFDADCE2),
        darkAccent = Color(0xFFF0F2F5),
        darkAccentGlow = Color(0xFFFFFFFF),
        darkAccentSoft = Color(0xFF24272F),
        darkCardTint = Color(0xF014161B),
        darkCardClear = Color(0xE2191C22),
        darkWellBg = Color(0xFF20232A),
        darkHairline = Color(0xFF30343E),
    ),
    NightHalftone(
        stored = "night_halftone",
        title = "Night Halftone",
        zhTitle = "夜幕电蓝",
        previewColors = listOf(Color(0xFF07080B), Color(0xFF0E121B), Color(0xFF1D3A9E), Color(0xFF3DA7DB), Color(0xFF07080B)),
        defaultDark = true,
        adaptivePolarity = false,
        alwaysDarkCards = true,
        skyTopIsDark = true,
        skyBottomIsDark = true,
        skyInkPrimary = Color(0xFFF2F7FA),
        skyInkSecondary = Color(0xFFC8D8E6),
        skyInkMuted = Color(0xFF8FA3B5),
        skyAccent = Color(0xFF69CEFF),
        skyAccentGlow = Color(0xFFBDEEFF),
        lightAccent = Color(0xFF141820),
        lightAccentGlow = Color(0xFF2B3548),
        lightAccentSoft = Color(0xFFE5ECF5),
        lightCardTint = Color(0xF0FFFFFF),
        lightCardClear = Color(0xE0F5F8FC),
        lightInkDark = Color(0xFF141820),
        lightInkMid = Color(0xFF525D6D),
        lightWellBg = Color(0xFFE6ECF4),
        lightHairline = Color(0xFFD6E0EC),
        darkAccent = Color(0xFFEAF6FF),
        darkAccentGlow = Color(0xFF69CEFF),
        darkAccentSoft = Color(0xFF172236),
        darkCardTint = Color(0xF20D1017),
        darkCardClear = Color(0xE4121722),
        darkWellBg = Color(0xFF181F2D),
        darkHairline = Color(0xFF273247),
    ),
    HalftoneForest(
        stored = "halftone_forest",
        title = "Halftone Forest",
        zhTitle = "森雾网点",
        previewColors = listOf(Color(0xFFF1F5EC), Color(0xFFE2ECDA), Color(0xFFB8E04B), Color(0xFF2F7A44), Color(0xFF16341F)),
        defaultDark = false,
        adaptivePolarity = false,
        alwaysDarkCards = false,
        skyTopIsDark = false,
        skyBottomIsDark = false,
        skyInkPrimary = Color(0xFF15291C),
        skyInkSecondary = Color(0xFF3B5744),
        skyInkMuted = Color(0xFF647B6B),
        skyAccent = Color(0xFF1F5E34),
        skyAccentGlow = Color(0xFF3D8A54),
        lightAccent = Color(0xFF1F5E34),
        lightAccentGlow = Color(0xFF357A4B),
        lightAccentSoft = Color(0xFFE3EEDB),
        lightCardTint = Color(0xF2FAFCF8),
        lightCardClear = Color(0xE6F4F8F0),
        lightInkDark = Color(0xFF15261B),
        lightInkMid = Color(0xFF4F6456),
        lightWellBg = Color(0xFFE6EEE0),
        lightHairline = Color(0xFFD6E2CE),
        darkAccent = Color(0xFFECF3E5),
        darkAccentGlow = Color(0xFFB8E04B),
        darkAccentSoft = Color(0xFF1B2E20),
        darkCardTint = Color(0xF2101A13),
        darkCardClear = Color(0xE4152219),
        darkWellBg = Color(0xFF1B2B20),
        darkHairline = Color(0xFF2A4031),
    ),
    DotScreen(
        stored = "dot_screen",
        title = "Dot Screen",
        zhTitle = "银盐网版",
        previewColors = listOf(Color(0xFFF4F1E9), Color(0xFFEAE5D9), Color(0xFF6B6964), Color(0xFF3A3A3A), Color(0xFF1A1A1A)),
        defaultDark = false,
        adaptivePolarity = false,
        alwaysDarkCards = false,
        skyTopIsDark = false,
        skyBottomIsDark = false,
        skyInkPrimary = Color(0xFF181818),
        skyInkSecondary = Color(0xFF474540),
        skyInkMuted = Color(0xFF706D66),
        skyAccent = Color(0xFF181818),
        skyAccentGlow = Color(0xFF3A3A3A),
        lightAccent = Color(0xFF1A1A1A),
        lightAccentGlow = Color(0xFF3A3A3A),
        lightAccentSoft = Color(0xFFEAE5D9),
        lightCardTint = Color(0xF4FCFBF7),
        lightCardClear = Color(0xE8F7F4EC),
        lightInkDark = Color(0xFF181818),
        lightInkMid = Color(0xFF5A5750),
        lightWellBg = Color(0xFFECE7DC),
        lightHairline = Color(0xFFDDD7C9),
        darkAccent = Color(0xFFF2EFE8),
        darkAccentGlow = Color(0xFFFFFFFF),
        darkAccentSoft = Color(0xFF282725),
        darkCardTint = Color(0xF2141414),
        darkCardClear = Color(0xE41A1A1A),
        darkWellBg = Color(0xFF222222),
        darkHairline = Color(0xFF333333),
    ),
    HalftoneCyan(
        stored = "halftone_cyan",
        title = "Halftone Cyan",
        zhTitle = "晴空网点",
        previewColors = listOf(Color(0xFFF7FBFF), Color(0xFFEAF4FD), Color(0xFF39B2DC), Color(0xFF1C58A6), Color(0xFFF7FBFF)),
        defaultDark = false,
        adaptivePolarity = false,
        alwaysDarkCards = false,
        skyTopIsDark = false,
        skyBottomIsDark = false,
        skyInkPrimary = Color(0xFF10243E),
        skyInkSecondary = Color(0xFF3D5778),
        skyInkMuted = Color(0xFF667C96),
        skyAccent = Color(0xFF0E6FA3),
        skyAccentGlow = Color(0xFF38A4D8),
        lightAccent = Color(0xFF0E6FA3),
        lightAccentGlow = Color(0xFF248AC2),
        lightAccentSoft = Color(0xFFE4F2FB),
        lightCardTint = Color(0xF4FCFEFF),
        lightCardClear = Color(0xE8F5FAFE),
        lightInkDark = Color(0xFF10223A),
        lightInkMid = Color(0xFF4E647F),
        lightWellBg = Color(0xFFE7F0F8),
        lightHairline = Color(0xFFD5E4F1),
        darkAccent = Color(0xFFEBF5FC),
        darkAccentGlow = Color(0xFF5AC7EE),
        darkAccentSoft = Color(0xFF17283F),
        darkCardTint = Color(0xF20D1521),
        darkCardClear = Color(0xE4121D2D),
        darkWellBg = Color(0xFF19263A),
        darkHairline = Color(0xFF293B57),
    ),
    RisoHalftone(
        stored = "riso_halftone",
        title = "Riso Halftone",
        zhTitle = "孔版彩印",
        previewColors = listOf(Color(0xFFF6F2E9), Color(0xFFF0E9DC), Color(0xFF4F6BFF), Color(0xFFF26C8D), Color(0xFFEAB338)),
        defaultDark = false,
        adaptivePolarity = false,
        alwaysDarkCards = false,
        skyTopIsDark = false,
        skyBottomIsDark = false,
        skyInkPrimary = Color(0xFF1A1E2E),
        skyInkSecondary = Color(0xFF474C61),
        skyInkMuted = Color(0xFF707487),
        skyAccent = Color(0xFF2F49C7),
        skyAccentGlow = Color(0xFF5670E6),
        lightAccent = Color(0xFF2F49C7),
        lightAccentGlow = Color(0xFF4E68E0),
        lightAccentSoft = Color(0xFFE8ECFA),
        lightCardTint = Color(0xF4FBF9F4),
        lightCardClear = Color(0xE8F7F3EA),
        lightInkDark = Color(0xFF1A1E2E),
        lightInkMid = Color(0xFF595D6E),
        lightWellBg = Color(0xFFEDE7DA),
        lightHairline = Color(0xFFDFD7C6),
        darkAccent = Color(0xFFF4F1EA),
        darkAccentGlow = Color(0xFFEAB338),
        darkAccentSoft = Color(0xFF21263D),
        darkCardTint = Color(0xF2121521),
        darkCardClear = Color(0xE4181C2B),
        darkWellBg = Color(0xFF1E2336),
        darkHairline = Color(0xFF2F354F),
    );

    companion object {
        const val AUTO_STORED = "auto"

        fun isAuto(stored: String?): Boolean = stored.isNullOrBlank() || stored == AUTO_STORED

        fun of(stored: String?): BackdropTheme = when (stored) {
            "kyoto_dusk", "lantern_dusk" -> StardustRim
            "fuji_morning", "snow_country" -> NothingLight
            else -> entries.firstOrNull { it.stored == stored } ?: StardustRim
        }

        fun resolve(stored: String?, isDark: Boolean): BackdropTheme = if (isAuto(stored)) {
            if (isDark) NothingDark else SwissInstrument
        } else {
            of(stored)
        }
    }
}

// ---------------- 动态主题状态（TimetableTheme 按 system / preference 更新） ----------------
private var themeDark by mutableStateOf(false)
private var activeTheme by mutableStateOf(BackdropTheme.SwissInstrument)

/** 当前卡片是否处于暗色模式（全暗主题强制暗色，其余主题跟随外观设置；自定义图片跟随外观设置） */
val IsDark: Boolean get() = themeDark || (!HasCustomBackdrop && activeTheme.alwaysDarkCards)

/** 当前激活的纹理主题 */
val CurrentTheme: BackdropTheme get() = activeTheme

fun updateThemeDark(dark: Boolean) {
    themeDark = dark
}

fun updateBackdropTheme(theme: BackdropTheme) {
    activeTheme = theme
}

/** 当前是否启用了自定义背景图片 */
val HasCustomBackdrop: Boolean get() = ThemePreference.customBackdropPath.isNotBlank()

private const val LUMA_DARK_THRESHOLD = 0.50f

/** 顶部画布区域是否为暗色：自定义图片与降级兜底均严格读取真实像素亮度，自适应主题浅色态返回浅顶 */
val EffectiveSkyTopIsDark: Boolean
    get() {
        val customPath = ThemePreference.customBackdropPath
        val runtime = runtimeBackdropLuma
        if (customPath.isNotBlank()) {
            val luma = runtime?.takeIf {
                it.requestedCustomPath == customPath || it.customImagePath == customPath
            }?.headerLuma
            return if (luma != null) luma < LUMA_DARK_THRESHOLD else IsDark
        }
        if (IsDark) return true
        if (activeTheme.adaptivePolarity) return false
        return activeTheme.skyTopIsDark
    }

// ---------------- 天幕直出文字令牌（严格跟随真实背景顶部的深浅明暗） ----------------
val SkyInkPrimary: Color
    get() = if (EffectiveSkyTopIsDark) {
        if (HasCustomBackdrop || !activeTheme.skyTopIsDark) Color(0xFFF5F5F2) else activeTheme.skyInkPrimary
    } else {
        if (HasCustomBackdrop || activeTheme.adaptivePolarity) Color(0xFF141416) else activeTheme.skyInkPrimary
    }

val SkyInkSecondary: Color
    get() = if (EffectiveSkyTopIsDark) {
        if (HasCustomBackdrop || !activeTheme.skyTopIsDark) Color(0xFFCFD3DC) else activeTheme.skyInkSecondary
    } else {
        if (HasCustomBackdrop || activeTheme.adaptivePolarity) Color(0xFF3E424A) else activeTheme.skyInkSecondary
    }

val SkyAccent: Color get() = if (EffectiveSkyTopIsDark) activeTheme.darkAccent else activeTheme.lightAccent
val SkyHairline: Color get() = if (EffectiveSkyTopIsDark) Color(0x30FFFFFF) else Color(0x22141416)
val SkyBottomInk: Color get() = if (EffectiveSkyTopIsDark || IsDark) Color(0xDCF4F4F0) else Color(0xDC141416)

// ---------------- 卡片 / Sheet 语义色板（中性高对比，拒绝脏灰与冷蓝偏色） ----------------
val CanvasBg: Color
    get() = if (IsDark) {
        if (activeTheme.defaultDark) activeTheme.previewColors.first() else Color(0xFF0C0D10)
    } else {
        if (!activeTheme.defaultDark) activeTheme.previewColors.first() else Color(0xFFF3F3F0)
    }
val WellBg: Color get() = if (IsDark) activeTheme.darkWellBg else activeTheme.lightWellBg
val Hairline: Color get() = if (IsDark) activeTheme.darkHairline else activeTheme.lightHairline

val InkDark: Color get() = if (IsDark) Color(0xFFF5F5F2) else activeTheme.lightInkDark
val InkMid: Color get() = if (IsDark) Color(0xFFB4B7C0) else activeTheme.lightInkMid
val InkGray: Color get() = InkMid
val InkMuted: Color get() = if (IsDark) Color(0xFF878B94) else Color(0xFF6E727B)

val AccentAmber: Color get() = if (IsDark) activeTheme.darkAccent else activeTheme.lightAccent
val AccentGlow: Color get() = if (IsDark) activeTheme.darkAccentGlow else activeTheme.lightAccentGlow
val AccentAmberSoft: Color get() = if (IsDark) activeTheme.darkAccentSoft else activeTheme.lightAccentSoft
val AccentOnColor: Color
    get() {
        val c = AccentAmber
        val luma = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return if (luma >= 0.48f) Color(0xFF111317) else Color.White
    }

// 语义信号色
val SignalError: Color get() = if (IsDark) Color(0xFFFF6B63) else Color(0xFFC23028)
val SignalSuccess: Color get() = if (IsDark) Color(0xFF4AD97C) else Color(0xFF268A4A)
/** Nothing OS 焦点指示红：严格限定用于即时提醒、进行中、冲突或紧急信号 */
val NothingRed = Color(0xFFD71921)

// 兼容别名
val CardWhite: Color get() = if (IsDark) activeTheme.darkCardTint.copy(alpha = 1f) else activeTheme.lightCardTint.copy(alpha = 1f)
val BrandGreen: Color get() = AccentAmber
val BrandGreenSoft: Color get() = AccentAmberSoft

// ---------------- 卡片标准材质（高遮光 Nothing 哑光 / Lucent 微磨砂，杜绝背景噪点透脏） ----------------
val NativeGlassFill: Color
    get() = (if (IsDark) activeTheme.darkCardTint else activeTheme.lightCardTint).copy(alpha = 0.94f)

val NativeGlassClear: Color
    get() = (if (IsDark) activeTheme.darkCardClear else activeTheme.lightCardClear).copy(alpha = 0.88f)

val StandardCardBorder: Color
    get() = if (IsDark) Color.White.copy(alpha = 0.11f) else Color(0xFF111317).copy(alpha = 0.10f)

val StandardCardSpecular: Color
    get() = if (IsDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.94f)

val NativeGlassRim: Color get() = if (IsDark) Color(0x2EFFFFFF) else Color(0xE8FFFFFF)
val NativeSheetFill: Color get() = (if (IsDark) activeTheme.darkCardTint else activeTheme.lightCardTint).copy(alpha = 0.98f)

/** 运行期从实际壁纸位图采样得到的纵轴与横轴真实亮度分布（按主题、深浅模式或自定义图片自动更新） */
internal data class BackdropLumaProfile(
    val theme: BackdropTheme,
    val isDark: Boolean,
    val showTexture: Boolean,
    val leftAxisBins: FloatArray,
    val headerLuma: Float,
    val customImagePath: String = "",
    val requestedCustomPath: String = customImagePath,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BackdropLumaProfile) return false
        return theme == other.theme &&
            isDark == other.isDark &&
            showTexture == other.showTexture &&
            headerLuma == other.headerLuma &&
            customImagePath == other.customImagePath &&
            requestedCustomPath == other.requestedCustomPath &&
            leftAxisBins.contentEquals(other.leftAxisBins)
    }

    override fun hashCode(): Int {
        var result = theme.hashCode()
        result = 31 * result + isDark.hashCode()
        result = 31 * result + showTexture.hashCode()
        result = 31 * result + leftAxisBins.contentHashCode()
        result = 31 * result + headerLuma.hashCode()
        result = 31 * result + customImagePath.hashCode()
        result = 31 * result + requestedCustomPath.hashCode()
        return result
    }
}

internal var runtimeBackdropLuma by mutableStateOf<BackdropLumaProfile?>(null)

data class AxisInkSet(
    val primary: Color,
    val secondary: Color,
    val halo: Color,
)

private fun sampledStopLuma(stops: List<Color>, fractionY: Float): Float {
    val t = fractionY.coerceIn(0f, 1f) * (stops.size - 1).coerceAtLeast(1)
    val i0 = t.toInt().coerceIn(0, (stops.size - 2).coerceAtLeast(0))
    val i1 = (i0 + 1).coerceAtMost(stops.lastIndex)
    val f = t - i0
    val c0 = stops[i0]
    val c1 = stops[i1]
    val r = c0.red + (c1.red - c0.red) * f
    val g = c0.green + (c1.green - c0.green) * f
    val b = c0.blue + (c1.blue - c0.blue) * f
    return 0.299f * r + 0.587f * g + 0.114f * b
}

private fun sampledLeftAxisLuma(fractionY: Float): Float {
    val runtime = runtimeBackdropLuma
    val customPath = ThemePreference.customBackdropPath
    val matches = runtime != null &&
        (if (customPath.isNotBlank()) runtime.requestedCustomPath == customPath || runtime.customImagePath == customPath
        else runtime.customImagePath.isEmpty() && runtime.theme == activeTheme && runtime.isDark == IsDark) &&
        runtime.leftAxisBins.isNotEmpty()
    if (matches) {
        val bins = runtime.leftAxisBins
        val scaled = fractionY.coerceIn(0f, 1f) * (bins.size - 1).coerceAtLeast(1)
        val i0 = scaled.toInt().coerceIn(0, (bins.size - 2).coerceAtLeast(0))
        val i1 = (i0 + 1).coerceAtMost(bins.lastIndex)
        val f = scaled - i0
        return bins[i0] + (bins[i1] - bins[i0]) * f
    }
    if (IsDark) return 0.10f
    if (activeTheme.adaptivePolarity) return 0.92f
    return sampledStopLuma(activeTheme.previewColors, fractionY)
}

private fun axisInkSetForLuma(luma: Float): AxisInkSet =
    if (luma >= LUMA_DARK_THRESHOLD) {
        val darkInk = if (HasCustomBackdrop) Color(0xFF141416) else activeTheme.lightInkDark
        AxisInkSet(
            primary = darkInk,
            secondary = darkInk.copy(alpha = 0.72f),
            halo = Color(0x66FFFFFF),
        )
    } else {
        AxisInkSet(
            primary = Color(0xFFF5F5F2),
            secondary = Color(0xFFD2D5DE),
            halo = Color(0x5A06070A),
        )
    }

/**
 * 严格根据实际背景像素亮度返回高对比度字色（消灭浅底印白字与暗底印黑字）。
 */
fun axisInkSetForScreenY(fractionY: Float): AxisInkSet =
    axisInkSetForLuma(sampledLeftAxisLuma(fractionY))

/** 快速判断该纵向位置是否为浅色背景（供滚动优化避免高频重组） */
fun isLightBackdropAtScreenY(fractionY: Float): Boolean =
    sampledLeftAxisLuma(fractionY) >= LUMA_DARK_THRESHOLD

/**
 * 课表横向周栏的真实背景自适应字色。
 */
fun weekHeaderInkSet(): AxisInkSet {
    val runtime = runtimeBackdropLuma
    val customPath = ThemePreference.customBackdropPath
    val matches = runtime != null &&
        (if (customPath.isNotBlank()) runtime.requestedCustomPath == customPath || runtime.customImagePath == customPath
        else runtime.customImagePath.isEmpty() && runtime.theme == activeTheme && runtime.isDark == IsDark)
    val luma = if (matches) {
        runtime.headerLuma
    } else if (IsDark) {
        0.10f
    } else if (activeTheme.adaptivePolarity) {
        0.92f
    } else {
        sampledStopLuma(activeTheme.previewColors, 0.14f)
    }
    return axisInkSetForLuma(luma)
}

// 顶栏按钮与底栏遮罩（保持与现有液态玻璃底栏/圆钮接口兼容）
val GlassControlColor: Color
    get() = if (EffectiveSkyTopIsDark) Color(0x9914161C) else Color(0xCCFFFFFF)
val GlassEdge: Color get() = NativeGlassRim
val SheetColor: Color get() = NativeSheetFill
val BarScrim: Color get() = if (IsDark) Color(0x380A0C12) else Color(0x28F3F3F0)

fun appBackground(): Brush {
    val base = CanvasBg
    return Brush.verticalGradient(listOf(base, base))
}

// ---------------- 课程色板（浅色柔和马卡龙 + 深色低饱和暗哑卡片，告别黑屏贴荧光糖果） ----------------
data class CoursePalette(
    val container: Color,
    val title: Color,
    val body: Color,
    val dot: Color,
    val bar: Color = dot,
)

private val CourseHues = listOf(4f, 26f, 48f, 92f, 142f, 174f, 200f, 224f, 262f, 294f, 328f, 348f)

private fun lightCoursePalette(h: Float) = CoursePalette(
    container = Color.hsl(h, 0.48f, 0.92f),
    title = Color.hsl(h, 0.45f, 0.24f),
    body = Color.hsl(h, 0.34f, 0.36f),
    dot = Color.hsl(h, 0.52f, 0.38f),
    bar = Color.hsl(h, 0.56f, 0.52f),
)

private fun darkCoursePalette(h: Float) = CoursePalette(
    container = Color.hsl(h, 0.24f, 0.16f),
    title = Color.hsl(h, 0.20f, 0.92f),
    body = Color.hsl(h, 0.16f, 0.72f),
    dot = Color.hsl(h, 0.58f, 0.64f),
    bar = Color.hsl(h, 0.56f, 0.60f),
)

val LightCoursePalettes = CourseHues.map { lightCoursePalette(it) }
val DarkCoursePalettes = CourseHues.map { darkCoursePalette(it) }

val CoursePalettes: List<CoursePalette>
    get() = if (IsDark) DarkCoursePalettes else LightCoursePalettes

fun paletteMapForCourses(courses: List<com.fengkao.timetable.data.model.CourseBlock>): Map<String, CoursePalette> {
    val activePalettes = CoursePalettes
    val paletteCount = activePalettes.size
    if (courses.isEmpty()) return emptyMap()
    val masks = HashMap<String, Long>(courses.size)
    for (c in courses) {
        var m = masks[c.name] ?: 0L
        for (w in c.weeks) {
            if (w in 1..62) m = m or (1L shl w)
        }
        masks[c.name] = m
    }
    val sortedNames = masks.keys.sorted()
    val result = LinkedHashMap<String, CoursePalette>(sortedNames.size)
    val assignedNames = ArrayList<String>(sortedNames.size)
    val assignedMasks = LongArray(sortedNames.size)
    val assignedIdx = IntArray(sortedNames.size)
    var assignedCount = 0

    for (pos in sortedNames.indices) {
        val name = sortedNames[pos]
        val mask = masks[name] ?: 0L
        var usedBits = 0
        for (j in 0 until assignedCount) {
            if ((assignedMasks[j] and mask) != 0L) {
                usedBits = usedBits or (1 shl assignedIdx[j])
            }
        }
        var pick = -1
        for (i in 0 until paletteCount) {
            if ((usedBits and (1 shl i)) == 0) {
                pick = i
                break
            }
        }
        if (pick < 0) pick = pos % paletteCount
        result[name] = activePalettes[pick]
        assignedNames.add(name)
        assignedMasks[assignedCount] = mask
        assignedIdx[assignedCount] = pick
        assignedCount++
    }
    return result
}

fun paletteFor(name: String): CoursePalette {
    val activePalettes = CoursePalettes
    val idx = ((name.hashCode() % activePalettes.size) + activePalettes.size) % activePalettes.size
    return activePalettes[idx]
}
