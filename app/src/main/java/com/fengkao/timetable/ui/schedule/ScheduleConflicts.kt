package com.fengkao.timetable.ui.schedule

import com.fengkao.timetable.data.model.CourseBlock

/**
 * 同一天内相互重叠的一组课程（无冲突时 courses.size == 1）。
 * 排序规则保证教务系统课程永远排在手动课程前面，不会被手动课程挤掉。
 */
data class ScheduleSlotGroup(
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val courses: List<CourseBlock>,
) {
    val hasConflict: Boolean get() = courses.size > 1
    val primary: CourseBlock get() = courses.first()
}

/**
 * 将某一天的课程按节次重叠关系合并为若干连通分组：
 * - 完全不重叠的课程各自独立成组（hasConflict = false）
 * - 完全重叠或部分重叠（如 1-2 节与 2-3 节，或链式 1-2 / 2-4 / 3-4）归入同一冲突组
 * - 组内教务系统课程优先于手动添加课程，避免手动添加把教务课程直接覆盖挤掉
 */
fun groupDayConflicts(dayCourses: List<CourseBlock>): List<ScheduleSlotGroup> {
    if (dayCourses.isEmpty()) return emptyList()
    val sorted = dayCourses.sortedWith(
        compareBy<CourseBlock>({ it.startPeriod }, { it.endPeriod }, { it.isCustom }, { it.name }, { it.className })
    )
    val groups = mutableListOf<ScheduleSlotGroup>()
    var cluster = mutableListOf(sorted.first())
    var clusterStart = sorted.first().startPeriod
    var clusterEnd = sorted.first().endPeriod

    fun flush() {
        val ordered = cluster.sortedWith(
            compareBy<CourseBlock>({ it.isCustom }, { it.startPeriod }, { it.endPeriod }, { it.name }, { it.className })
        )
        groups += ScheduleSlotGroup(
            dayOfWeek = ordered.first().dayOfWeek,
            startPeriod = clusterStart,
            endPeriod = clusterEnd,
            courses = ordered,
        )
    }

    for (i in 1 until sorted.size) {
        val c = sorted[i]
        if (c.startPeriod <= clusterEnd) {
            cluster.add(c)
            if (c.endPeriod > clusterEnd) clusterEnd = c.endPeriod
        } else {
            flush()
            cluster = mutableListOf(c)
            clusterStart = c.startPeriod
            clusterEnd = c.endPeriod
        }
    }
    flush()
    return groups
}
