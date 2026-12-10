package com.fengkao.timetable.ui.xuexitong

import com.fengkao.timetable.data.xuexitong.TaskItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 待办卡片与课表异动的纯函数文案格式化。 */
object TaskFormat {

    private val ZONE: ZoneId = ZoneId.of("Asia/Shanghai")
    private val monthDay = DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA)
    private val weekdayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR

    /** 「10月25日 23:00」，估算出来的前面加「约」。 */
    fun deadlineText(task: TaskItem): String {
        val millis = task.deadlineMillis ?: return "无截止时间"
        val text = monthDay.format(Instant.ofEpochMilli(millis).atZone(ZONE))
        return if (task.deadlineEstimated) "约 $text" else text
    }

    /** 倒计时：已截止返回空串，由 UI 显示「已截止」。 */
    fun countdownText(task: TaskItem, now: Long = System.currentTimeMillis()): String {
        val millis = task.deadlineMillis ?: return ""
        val left = millis - now
        if (left <= 0L) return ""
        val days = left / DAY
        val hours = (left % DAY) / HOUR
        val minutes = (left % HOUR) / 60_000L
        val prefix = if (task.deadlineEstimated) "约" else ""
        return when {
            days >= 1L -> "${prefix}还剩 $days 天 $hours 小时"
            hours >= 1L -> "${prefix}还剩 $hours 小时 $minutes 分"
            else -> "${prefix}还剩 $minutes 分钟"
        }
    }

    /** 节次区间 → 「3-5节」；只有单节时「第3节」。 */
    fun periodText(start: Int?, end: Int?): String {
        if (start == null) return ""
        if (end == null || end == start) return "第${start}节"
        return "${start}-${end}节"
    }

    fun dateText(date: LocalDate?): String {
        if (date == null) return ""
        return "${date.monthValue}月${date.dayOfMonth}日 " + weekdayNames[date.dayOfWeek.value - 1]
    }
}
