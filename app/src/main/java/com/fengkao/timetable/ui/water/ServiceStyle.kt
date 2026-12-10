package com.fengkao.timetable.ui.water

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.IsDark
import com.fengkao.timetable.ui.theme.WellBg

/**
 * 校园服务单色工业语义（统一遵循 Nothing OS 黑白高对比反转，告别冰蓝/暖杏渐变割裂）。
 */
internal enum class ServiceKind {
    Drinking, Shower;

    val action: Color
        get() = InkDark

    val buttonBrush: Brush
        get() {
            val solid = if (IsDark) Color(0xFFF4F4F1) else Color(0xFF141416)
            return Brush.horizontalGradient(listOf(solid, solid))
        }

    val buttonText: Color
        get() = if (IsDark) Color(0xFF111113) else Color(0xFFFFFFFF)

    val ink: Color
        get() = InkDark

    val soft: Color
        get() = WellBg
}
