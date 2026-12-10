package com.fengkao.timetable.ui.xuexitong

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.fengkao.timetable.data.model.CourseBlock
import com.fengkao.timetable.data.xuexitong.NoticeFormat
import com.fengkao.timetable.data.xuexitong.XuexitongNotice
import com.fengkao.timetable.ui.theme.*

// 统一映射到 Native 语义 Token（Nothing 炭黑/纯白卡片 + 聚焦红）
val NoticeCardNothing: Color get() = if (IsDark) Color(0xE011141B) else Color(0xE4FFFFFF)
val NoticeCardDone: Color get() = if (IsDark) Color(0x8F181C24) else Color(0xA6F4F6FA)
val NoticeBorderNothing: Color get() = if (IsDark) Color(0x1AFFFFFF) else Color(0x180F172A)
val NoticeActionBg: Color get() = if (IsDark) Color(0xFFF4F5F7) else Color(0xFF111318)
val NoticeActionFg: Color get() = if (IsDark) Color(0xFF0F1115) else Color.White
val NoticeCapsule: Color get() = WellBg
val NoticeInk: Color get() = InkDark
val NoticeSub: Color get() = InkMid
val NoticeMeta: Color get() = InkGray
val NoticeFaint: Color get() = InkMuted

val NoticeDangerFg: Color get() = NothingRed
val NoticeDangerBg: Color get() = if (IsDark) Color(0x28D71921) else Color(0x16D71921)
val NoticeDangerBorder: Color get() = if (IsDark) Color(0x5CD71921) else Color(0x4AD71921)

data class NoticeCourseVisual(
    val courseName: String,
    val base: Color,
    val pillBg: Color,
    val pillText: Color,
)

/** 与课表保持一致的 12 色联动色。 */
fun courseBaseColor(courseName: String): Color = when {
    courseName.isBlank() -> InkMuted
    else -> paletteFor(courseName).bar
}

fun noticeCourseVisual(notice: XuexitongNotice, courseNames: List<String>, isDark: Boolean = IsDark): NoticeCourseVisual {
    val name = NoticeFormat.matchCourseName(
        notice.title,
        notice.content,
        courseNames,
    )
    val base = courseBaseColor(name)
    return NoticeCourseVisual(
        courseName = name,
        base = base,
        pillBg = if (isDark) lerp(base, Color.Black, 0.55f) else lerp(base, Color.White, 0.55f),
        pillText = if (isDark) lerp(base, Color.White, 0.40f) else lerp(base, Color.Black, 0.48f),
    )
}

fun noticeCourseVisual(notice: XuexitongNotice, courses: List<CourseBlock>): NoticeCourseVisual =
    noticeCourseVisual(notice, courses.map { it.name })
