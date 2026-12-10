package com.fengkao.timetable.widget

import android.content.Context
import com.fengkao.timetable.data.TermCalculator
import com.fengkao.timetable.data.TermSpec
import com.fengkao.timetable.data.local.AppSettings
import com.fengkao.timetable.data.local.ScheduleCache
import com.fengkao.timetable.data.local.SettingsStore
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

data class WidgetCourse(
    val key: String,
    val name: String,
    val nameShort: String,
    val place: String,
    val start: LocalTime,
    val end: LocalTime,
    val state: Int,
) {
    companion object {
        const val PAST = 0
        const val CURRENT = 1
        const val UPCOMING = 2
    }
}

data class WidgetStatus(
    val kind: Kind,
    val label: String,
    val title: String,
    val titleShort: String? = null,
    val bigNumber: String? = null,
    val unit: String? = null,
    val place: String? = null,
    val courseKey: String? = null,
    val refreshMinutes: Int = 30,
    val isLive: Boolean = false,
    val isFullClock: Boolean = false,
    val dayProgress: Int = 0,
) {
    enum class Kind { COUNTDOWN, IN_CLASS, DAY_OVER, NO_TODAY, VACATION, COURSE_GAP, NO_DATA }
}

data class WidgetSnapshot(
    val status: WidgetStatus,
    val today: List<WidgetCourse>,
    val tomorrow: List<WidgetCourse> = emptyList(),
    val weekLabel: String = "",
    val useDotFont: Boolean = false,
)

object WidgetData {

    suspend fun load(context: Context): WidgetSnapshot {
        val container = (context.applicationContext as? com.fengkao.timetable.TimetableApp)?.container
        val settings = runCatching { (container?.settings ?: SettingsStore(context)).first() }.getOrNull() ?: AppSettings()
        val schedule = (container?.cache ?: ScheduleCache(context)).load()
        val pts = settings.periodTimes()
        val allCourses = schedule?.courses.orEmpty() + settings.customCourses.map { it.toCourseBlock() }

        if (allCourses.isEmpty()) {
            return WidgetSnapshot(
                status = WidgetStatus(
                    kind = WidgetStatus.Kind.NO_DATA,
                    label = "SYNC",
                    title = "打开 App 同步课表",
                ),
                today = emptyList(),
                useDotFont = settings.fontStyle != "normal",
            )
        }

        val today = LocalDate.now()
        val now = LocalTime.now()
        val term = if (schedule != null && schedule.xnm > 0) TermSpec(schedule.xnm, schedule.term)
        else TermCalculator.autoTerm(today)
        val termStart = settings.termStartFor(term)
        val rawWeek = TermCalculator.rawWeekOf(termStart, today)
        val week = rawWeek.coerceIn(1, settings.termWeeks)
        val inTerm = rawWeek in 1..settings.termWeeks

        fun coursesOfDay(day: LocalDate): List<WidgetCourse> {
            val w = TermCalculator.rawWeekOf(termStart, day)
            if (w !in 1..settings.termWeeks) return emptyList()
            return allCourses.asSequence()
                .filter { it.dayOfWeek == day.dayOfWeek.value && w in it.weeks && it.stableKey !in settings.hiddenCourses }
                .mapNotNull { c ->
                    val st = pts.getOrNull(c.startPeriod - 1)?.let { LocalTime.of(it.startHour, it.startMinute) }
                        ?: return@mapNotNull null
                    val en = pts.getOrNull(c.endPeriod - 1)?.let { LocalTime.of(it.endHour, it.endMinute) }
                        ?: return@mapNotNull null
                    val state = when {
                        day != today -> WidgetCourse.UPCOMING
                        now < st -> WidgetCourse.UPCOMING
                        now.isAfter(en) -> WidgetCourse.PAST
                        else -> WidgetCourse.CURRENT
                    }
                    val nameFull = WidgetText.cleanName(c.name)
                    WidgetCourse(
                        key = c.stableKey,
                        name = nameFull,
                        nameShort = WidgetText.shortName(nameFull, settings.nameOverrides),
                        place = WidgetText.abbrRoom(c.place),
                        start = st,
                        end = en,
                        state = state,
                    )
                }
                .sortedBy { it.start }
                .toList()
        }

        val todayCourses = if (inTerm) coursesOfDay(today) else emptyList()
        var nextDay: LocalDate? = null
        var nextCourses: List<WidgetCourse> = emptyList()
        for (d in 1L..7L) {
            val day = today.plusDays(d)
            val list = coursesOfDay(day)
            if (list.isNotEmpty()) {
                nextDay = day
                nextCourses = list
                break
            }
        }

        val current = todayCourses.firstOrNull { it.state == WidgetCourse.CURRENT }
        val next = todayCourses.firstOrNull { it.state == WidgetCourse.UPCOMING }
        val dayProg = computeDayProgress(todayCourses, now)

        val baseStatus = when {
            !inTerm -> idleStatus(WidgetStatus.Kind.VACATION, nextDay, nextCourses, "VACATION", "假期中", 0)
            current != null -> inClassStatus(current, now)
            next != null -> countdownOrGap(next, now)
            todayCourses.isNotEmpty() -> idleStatus(WidgetStatus.Kind.DAY_OVER, nextDay, nextCourses, "DONE", "今天课程已结束", 100)
            else -> idleStatus(WidgetStatus.Kind.NO_TODAY, nextDay, nextCourses, "REST", "今天没有课程", 0)
        }
        val status = baseStatus.copy(
            dayProgress = if (baseStatus.kind == WidgetStatus.Kind.DAY_OVER) 100 else dayProg,
        )

        val showTomorrow = (status.kind == WidgetStatus.Kind.NO_TODAY ||
            status.kind == WidgetStatus.Kind.VACATION ||
            status.kind == WidgetStatus.Kind.DAY_OVER) && nextCourses.isNotEmpty()
        val dayChar = "一二三四五六日"[(today.dayOfWeek.value - 1).coerceIn(0, 6)]
        val weekTxt = if (inTerm) "第${week}周 周$dayChar" else "周$dayChar"
        return WidgetSnapshot(
            status = status,
            today = todayCourses,
            tomorrow = if (showTomorrow) nextCourses else emptyList(),
            weekLabel = weekTxt,
            useDotFont = settings.fontStyle != "normal",
        )
    }

    internal fun computeDayProgress(todayCourses: List<WidgetCourse>, now: LocalTime): Int {
        val first = todayCourses.firstOrNull()?.start ?: return 0
        val last = todayCourses.lastOrNull()?.end ?: return 0
        val s = first.hour * 60 + first.minute
        val e = last.hour * 60 + last.minute
        val cur = now.hour * 60 + now.minute
        if (e <= s) return 0
        return ((cur - s) * 100f / (e - s)).toInt().coerceIn(0, 100)
    }

    private fun inClassStatus(c: WidgetCourse, now: LocalTime): WidgetStatus {
        val mins = minutesUntil(now, c.end)
        val useClock = mins >= 100L
        return WidgetStatus(
            kind = WidgetStatus.Kind.IN_CLASS,
            label = "TO END",
            bigNumber = if (useClock) c.end.toString() else "$mins",
            unit = if (useClock) null else "MIN",
            title = c.name,
            titleShort = c.nameShort,
            place = if (useClock) c.place.ifBlank { null } else listOf(c.start.toString(), c.place).filter { it.isNotBlank() }.joinToString(" "),
            refreshMinutes = 1,
            courseKey = c.key,
            isLive = true,
            isFullClock = useClock,
        )
    }

    private fun countdownOrGap(next: WidgetCourse, now: LocalTime): WidgetStatus {
        val mins = minutesUntil(now, next.start)
        val useClock = mins >= 100L
        val soon = mins <= 20L
        return WidgetStatus(
            kind = WidgetStatus.Kind.COUNTDOWN,
            label = if (soon) "SOON" else "TO CLASS",
            bigNumber = if (useClock) next.start.toString() else "$mins",
            unit = if (useClock) null else "MIN",
            title = next.name,
            titleShort = next.nameShort,
            place = if (useClock) next.place.ifBlank { null } else listOf(next.start.toString(), next.place).filter { it.isNotBlank() }.joinToString(" "),
            refreshMinutes = when {
                soon -> 1
                mins > 60L -> 15
                else -> 5
            },
            courseKey = next.key,
            isLive = true,
            isFullClock = useClock,
        )
    }

    private fun idleStatus(
        kind: WidgetStatus.Kind,
        nextDay: LocalDate?,
        nextCourses: List<WidgetCourse>,
        emptyLabel: String,
        emptyTitle: String,
        progress: Int,
    ): WidgetStatus {
        val first = nextCourses.firstOrNull()
        val label = if (first != null && nextDay != null) "TOMORROW" else emptyLabel
        return WidgetStatus(
            kind = kind,
            label = label,
            bigNumber = first?.start?.toString(),
            title = first?.name ?: emptyTitle,
            titleShort = first?.nameShort,
            place = first?.place?.ifBlank { null },
            courseKey = first?.key,
            refreshMinutes = 30,
            isLive = false,
            isFullClock = first != null,
            dayProgress = progress,
        )
    }

    private fun demoCourse(name: String, place: String, start: String, end: String, state: Int): WidgetCourse {
        val cleaned = WidgetText.cleanName(name)
        return WidgetCourse(
            key = "demo_$cleaned",
            name = cleaned,
            nameShort = WidgetText.shortName(cleaned),
            place = WidgetText.abbrRoom(place),
            start = LocalTime.parse(start),
            end = LocalTime.parse(end),
            state = state,
        )
    }

    fun demoSnapshot(kind: String): WidgetSnapshot {
        val c1 = demoCourse("高等数学", "A栋 203", "10:25", "11:50", WidgetCourse.UPCOMING)
        val c2 = demoCourse("大学英语", "B栋 106", "13:00", "13:45", WidgetCourse.UPCOMING)
        val c3 = demoCourse("程序设计基础", "C栋 305", "15:00", "16:35", WidgetCourse.UPCOMING)
        val c4 = demoCourse("体育", "操场", "17:10", "17:50", WidgetCourse.UPCOMING)
        val week = "第7周 周四"
        return when (kind) {
            "active" -> WidgetSnapshot(
                WidgetStatus(WidgetStatus.Kind.IN_CLASS, "TO END", "高等数学", bigNumber = "18", unit = "MIN", place = "10:25 A栋 203", refreshMinutes = 1, courseKey = c1.key, isLive = true, dayProgress = 68),
                listOf(c1.copy(state = WidgetCourse.CURRENT), c2, c3, c4),
                weekLabel = week,
            )
            "soon" -> WidgetSnapshot(
                WidgetStatus(WidgetStatus.Kind.COUNTDOWN, "SOON", "高等数学", bigNumber = "8", unit = "MIN", place = "10:25 A栋 203", refreshMinutes = 1, courseKey = c1.key, isLive = true, dayProgress = 12),
                listOf(c1, c2, c3, c4),
                weekLabel = week,
            )
            "next" -> WidgetSnapshot(
                WidgetStatus(WidgetStatus.Kind.COUNTDOWN, "TO CLASS", "大学英语", bigNumber = "42", unit = "MIN", place = "13:00 B栋 106", refreshMinutes = 5, courseKey = c2.key, isLive = true, dayProgress = 45),
                listOf(c1.copy(state = WidgetCourse.PAST), c2, c3, c4),
                weekLabel = week,
            )
            "gap" -> WidgetSnapshot(
                WidgetStatus(WidgetStatus.Kind.COURSE_GAP, "GAP", "大学英语", bigNumber = "45", unit = "MIN", place = "13:00 B栋 106", refreshMinutes = 5, courseKey = c2.key, isLive = true, dayProgress = 35),
                listOf(c1.copy(state = WidgetCourse.PAST), c2, c3),
                weekLabel = week,
            )
            "over" -> WidgetSnapshot(
                WidgetStatus(WidgetStatus.Kind.DAY_OVER, "TOMORROW", "大学英语", bigNumber = "08:00", place = "B栋 106", isLive = false, isFullClock = true, dayProgress = 100),
                listOf(c1, c2, c3, c4).map { it.copy(state = WidgetCourse.PAST) },
                tomorrow = listOf(c1, c2),
                weekLabel = week,
            )
            "cases" -> {
                val rows = listOf(
                    demoCourse("离散数学（A班·张老师）", "明科楼1309", "08:00", "09:35", WidgetCourse.PAST),
                    demoCourse("铸造工艺学", "明理楼S-205", "10:10", "10:45", WidgetCourse.PAST),
                    demoCourse("程序设计基础", "C栋305", "14:00", "15:35", WidgetCourse.UPCOMING),
                    demoCourse("马克思主义基本原理", "第3教学楼301", "16:00", "16:45", WidgetCourse.UPCOMING),
                )
                WidgetSnapshot(
                    WidgetStatus(WidgetStatus.Kind.COUNTDOWN, "TO CLASS", "马克思主义基本原理", titleShort = "马原", bigNumber = "42", unit = "MIN", place = "16:00 第3教学楼301", refreshMinutes = 5, courseKey = rows[3].key, isLive = true, dayProgress = 72),
                    rows,
                    weekLabel = week,
                )
            }
            "noclass" -> WidgetSnapshot(
                WidgetStatus(WidgetStatus.Kind.NO_TODAY, "TOMORROW", "高等数学", bigNumber = "08:00", place = "A栋 203", isLive = false, isFullClock = true, dayProgress = 0),
                emptyList(),
                tomorrow = listOf(c1, c2),
                weekLabel = week,
            )
            else -> WidgetSnapshot(
                WidgetStatus(WidgetStatus.Kind.COUNTDOWN, "TO CLASS", "高等数学", bigNumber = "42", unit = "MIN", place = "10:25 A栋 203", courseKey = c1.key, isLive = true, dayProgress = 42),
                listOf(c1, c2),
                weekLabel = week,
            )
        }
    }

    private fun minutesUntil(now: LocalTime, target: LocalTime): Long =
        (Duration.between(now, target).toMillis() + 59_999) / 60_000
}
