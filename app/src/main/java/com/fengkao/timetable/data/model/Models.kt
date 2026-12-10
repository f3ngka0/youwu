package com.fengkao.timetable.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * 一门课程在课表中的一个“格子”：第 dayOfWeek 天的第 startPeriod..endPeriod 节，
 * 在 weeks 中的每一周上课。字段名与 new-school-sdk 解析结果保持一致。
 */
@Serializable
data class CourseBlock(
    val name: String,
    val place: String,
    val teacher: String,
    val campus: String,
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val weeks: List<Int>,
    val weeksText: String,
    val className: String = "",
    val isCustom: Boolean = false,
) {
    fun coversWeek(week: Int): Boolean = week in weeks

    /** 本地管理（隐藏/恢复）用的稳定标识：同一门课的同一格子（区分手动课与教务课，避免互盖） */
    @Transient
    val stableKey: String = buildString(name.length + teacher.length + className.length + 20) {
        append(name).append('|')
        append(dayOfWeek).append('|')
        append(startPeriod).append('|')
        append(endPeriod).append('|')
        append(teacher).append('|')
        append(className)
        if (isCustom) append("|custom")
    }
}

@Serializable
data class StudentInfo(
    val name: String = "",
    val studentId: String = "",
    val className: String = "",
    val department: String = "",
    val major: String = "",
    val grade: String = "",
)

/**
 * 统计页「空闲时间块分析」：用户手动添加的事务占用（每周重复）。
 * startMin / endMin 为当日 0 点起的分钟数，[startMin, endMin) 视为被占用。
 */
@Serializable
data class BusyBlock(
    val id: Long,
    val title: String,
    val dayOfWeek: Int,   // 1=周一 .. 7=周日
    val startMin: Int,
    val endMin: Int,
)

@Serializable
data class CachedSchedule(
    val xnm: Int = 0,
    val term: Int = 1,
    val fetchedAt: Long = 0L,
    val student: StudentInfo = StudentInfo(),
    val courses: List<CourseBlock> = emptyList(),
) {
    fun isEmpty() = courses.isEmpty()
}

/** 单节课的作息时间（24 小时制） */
@Serializable
data class PeriodTime(
    val period: Int,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
) {
    @Transient
    private val startFormatted: String = formatHm(startHour, startMinute)
    @Transient
    private val endFormatted: String = formatHm(endHour, endMinute)

    fun startText(): String = startFormatted
    fun endText(): String = endFormatted
}

private fun formatHm(hour: Int, minute: Int): String = buildString(5) {
    if (hour in 0..9) append('0')
    append(hour)
    append(':')
    if (minute in 0..9) append('0')
    append(minute)
}

/** 用户手动添加的课程（本地，独立于教务同步数据，合并进课表显示） */
@Serializable
data class CustomCourse(
    val name: String,
    val place: String = "",
    val teacher: String = "",
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val startWeek: Int,
    val endWeek: Int,
    val oddOnly: Boolean = false,
    val evenOnly: Boolean = false,
) {
    fun toCourseBlock(): CourseBlock {
        val loP = minOf(startPeriod, endPeriod).coerceAtLeast(1)
        val hiP = maxOf(startPeriod, endPeriod).coerceAtLeast(loP)
        val loW = minOf(startWeek, endWeek).coerceAtLeast(1)
        val hiW = maxOf(startWeek, endWeek).coerceAtLeast(loW)
        val weeks = if (oddOnly && evenOnly) {
            emptyList()
        } else {
            (loW..hiW).filter {
                if (oddOnly) it % 2 == 1 else if (evenOnly) it % 2 == 0 else true
            }
        }
        return CourseBlock(
            name = name, place = place, teacher = teacher, campus = "",
            dayOfWeek = dayOfWeek.coerceIn(1, 7), startPeriod = loP, endPeriod = hiP,
            weeks = weeks, weeksText = "", isCustom = true,
        )
    }
}

/**
 * 课程笔记：一门课下用户自己记的东西。
 *
 * 三种类型（作业 / 笔记 / 考点）用同一张表，只是 kind 不同——
 * 用户心里「这门课要交什么、老师讲了什么、考什么」本来就是同一处翻。
 */
@Serializable
data class CourseNote(
    val id: String,
    /** 归属课程名，与 CourseBlock.name 对齐 */
    val course: String,
    val kind: NoteKind = NoteKind.NOTE,
    val content: String = "",
    /** 图片的本地绝对路径（复制到 files/notes 后再存，原图被删也不影响） */
    val images: List<String> = emptyList(),
    /** 可选提醒时间；null 表示不提醒 */
    val remindAt: Long? = null,
    val remindText: String = "",
    val done: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
enum class NoteKind(val label: String) {
    HOMEWORK("作业"),
    NOTE("笔记"),
    POINT("考点"),
}

private val DEFAULT_PERIOD_TIMES: List<PeriodTime> = listOf(
    PeriodTime(1, 8, 0, 8, 40),
    PeriodTime(2, 8, 45, 9, 25),
    PeriodTime(3, 9, 35, 10, 15),
    PeriodTime(4, 10, 25, 11, 5),
    PeriodTime(5, 11, 10, 11, 50),
    PeriodTime(6, 14, 30, 15, 10),
    PeriodTime(7, 15, 15, 15, 55),
    PeriodTime(8, 16, 5, 16, 45),
    PeriodTime(9, 16, 50, 17, 30),
    PeriodTime(10, 19, 30, 20, 10),
    PeriodTime(11, 20, 15, 20, 55),
    PeriodTime(12, 21, 5, 21, 45),
)

/** 学校作息时间表（默认 12 节，复用静态不可变列表避免重复分配） */
fun defaultPeriodTimes(): List<PeriodTime> = DEFAULT_PERIOD_TIMES
