package com.fengkao.timetable.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 全站尺寸档位（少量固定档位，同类图标、按钮、头像统一使用）。
 */
object NativeSize {
    val IconSm: Dp = 16.dp
    val IconMd: Dp = 20.dp

    val ControlSm: Dp = 40.dp
    val ControlMd: Dp = 44.dp
    val ButtonHeight: Dp = 48.dp

    val AvatarMd: Dp = 48.dp
    val AvatarLg: Dp = 72.dp

    val StatusDot: Dp = 8.dp
}

/**
 * 全站间距体系（严格 4dp / 8dp 倍数，同级元素等距）。
 */
object NativeSpace {
    val Xxs: Dp = 4.dp
    val Xs: Dp = 8.dp
    val Sm: Dp = 12.dp
    val Md: Dp = 16.dp
    val Lg: Dp = 20.dp
    val Xxl: Dp = 32.dp

    /** 预留给底部悬浮液态玻璃胶囊栏的滚动安全区 */
    val BottomBarInset: Dp = 112.dp
}

/**
 * 全站圆角体系。
 */
object NativeRadius {
    val Sm: Dp = 8.dp
    val Md: Dp = 12.dp
    val Lg: Dp = 16.dp
    val Card: Dp get() = if (ThemePreference.isSwissTheme) 16.dp else 24.dp
}
