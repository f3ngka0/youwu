package com.fengkao.timetable

import com.fengkao.timetable.PropertyTestSupport.forAll
import com.fengkao.timetable.data.TermCalculator
import com.fengkao.timetable.data.model.CourseBlock
import com.fengkao.timetable.data.model.CustomCourse
import com.fengkao.timetable.data.model.defaultPeriodTimes
import com.fengkao.timetable.data.shower.ShowerApi
import com.fengkao.timetable.data.xuexitong.NoticeCategory
import com.fengkao.timetable.data.xuexitong.NoticeExtract
import com.fengkao.timetable.data.xuexitong.NoticeFormat
import com.fengkao.timetable.data.xuexitong.SubmitState
import com.fengkao.timetable.data.xuexitong.XuexitongNotice
import com.fengkao.timetable.ui.stats.StatsCalculator
import com.fengkao.timetable.ui.theme.paletteMapForCourses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Randomized property & exhaustive proof tests verifying implicit invariants across core modules.
 */
class InvariantsPropertyTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    // ------------------------------------------------------------ Xuexitong NoticeExtract invariants

    @Test
    fun noticeExtractNextWeekWeekdayProofAcrossAll49Pairs() {
        val dayChars = listOf('一', '二', '三', '四', '五', '六', '日')
        val baseMonday = LocalDate.of(2026, 10, 5) // Monday
        for (currentDay in 1..7) {
            val today = baseMonday.plusDays((currentDay - 1).toLong())
            val ref = today.atTime(10, 0).atZone(zone)
            val thisWeekMon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val nextWeekMon = thisWeekMon.plusWeeks(1)

            for (targetDay in 1..7) {
                val ch = dayChars[targetDay - 1]
                val nextRes = NoticeExtract.dateOf("调到下周$ch", ref)
                val expectedNext = nextWeekMon.plusDays((targetDay - 1).toLong())
                assertEquals(
                    "today=$today(dow=$currentDay) 下周$ch should be $expectedNext",
                    expectedNext,
                    nextRes,
                )
                assertEquals(targetDay, nextRes!!.dayOfWeek.value)

                val thisRes = NoticeExtract.dateOf("调到本周$ch", ref)
                val expectedThis = thisWeekMon.plusDays((targetDay - 1).toLong())
                assertEquals(
                    "today=$today(dow=$currentDay) 本周$ch should be $expectedThis",
                    expectedThis,
                    thisRes,
                )
            }
        }
    }

    @Test
    fun noticeExtractPeriodsHandlesEvening10_11_12AndRejectsOutOfRange() {
        assertEquals(10 to 10, NoticeExtract.periodsOf("10"))
        assertEquals(11 to 11, NoticeExtract.periodsOf("11"))
        assertEquals(12 to 12, NoticeExtract.periodsOf("12"))
        assertEquals(10 to 11, NoticeExtract.periodsOf("1011"))
        assertEquals(11 to 12, NoticeExtract.periodsOf("1112"))
        assertEquals(9 to 10, NoticeExtract.periodsOf("910"))
        assertEquals(3 to 5, NoticeExtract.periodsOf("345"))
        assertEquals(6 to 8, NoticeExtract.periodsOf("678"))
        assertNull(NoticeExtract.periodsOf("100-200"))

        forAll("NoticeExtract.periodsOf bounds", trials = 250, seed = 4201L) { rng, _ ->
            val a = rng.nextInt(1, 13)
            val b = rng.nextInt(a, 13)
            val sep = listOf("-", "、", ".", ",")[rng.nextInt(4)]
            val res = NoticeExtract.periodsOf("$a$sep$b")
            assertEquals(a to b, res)
            assertTrue(res!!.first in 1..12 && res.second in res.first..12)
        }
    }

    @Test
    fun noticeExtractSingleDigitHourLeapYearAndSubmitState() {
        // 1) Single-digit hour deadline (9:30)
        val n1 = XuexitongNotice(
            id = "h1",
            title = "作业通知",
            content = "课程名称：高数\n作业名称：一章\n截止时间：2026-10-01 9:30",
            attachmentKind = "work",
        )
        val t1 = NoticeExtract.buildTasks(listOf(n1), now = 0L).single()
        assertNotNull("Single-digit hour 9:30 must parse", t1.deadlineMillis)

        // 2) Leap year Feb 29 across year boundary (sent Dec 2027, due 02-29 12:00 -> 2028-02-29)
        val dec2027 = ZonedDateTime.of(2027, 12, 20, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val n2 = XuexitongNotice(
            id = "h2",
            title = "考试通知",
            content = "课程名称：高数\n试卷名称：补考\n考试时间：02-28 08:00 至 02-29 12:00",
            timeMillis = dec2027,
            attachmentKind = "exam",
        )
        val t2 = NoticeExtract.buildTasks(listOf(n2), now = dec2027).single()
        assertNotNull(t2.deadlineMillis)
        val parsedDate = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(t2.deadlineMillis!!), zone).toLocalDate()
        assertEquals(LocalDate.of(2028, 2, 29), parsedDate)

        // 3) Policy text "未提交者扣分" must NOT mark SubmitState.NOT_SUBMITTED
        val n3 = XuexitongNotice(
            id = "h3",
            title = "作业通知",
            content = "课程名称：高数\n作业名称：作业二\n逾期未提交者扣分",
            attachmentKind = "work",
        )
        assertEquals(SubmitState.UNKNOWN, NoticeExtract.buildTasks(listOf(n3), now = 0L).single().submitState)
    }

    // ------------------------------------------------------------ NoticeFormat invariants

    @Test
    fun noticeFormatParsesAllDateOnlyFormatsAndHandlesHtmlEntitiesSafely() {
        val now = ZonedDateTime.of(2026, 10, 15, 12, 0, 0, 0, zone)
        val formats = listOf(
            "2026-10-15 09:30:00", "2026-10-15 9:30", "2026/10/15 9:30",
            "2026-10-15", "2026/10/15", "10-15 9:30", "10/15 9:30",
            "10月15日 9:30", "10-15", "10/15", "10月15日",
        )
        for (f in formats) {
            assertTrue("parseTime failed for '$f'", NoticeFormat.parseTime(f, now) > 0L)
        }
        // Non-BMP emoji & no double-unescaping
        assertEquals("😀", NoticeFormat.stripHtml("&#128512;"))
        assertEquals("&#65;", NoticeFormat.stripHtml("&amp;#65;"))
        // fetchAge > 48h must show N days, not hardcoded "昨天抓取"
        val base = 1_800_000_000_000L
        assertEquals("3天前抓取", NoticeFormat.fetchAge(base - 3L * 86_400_000L, base))
    }

    // ------------------------------------------------------------ StatsCalculator & Period > 12

    @Test
    fun statsCalculatorPeriodOver12IsEveningNeverMorningOrEarly() {
        val pts = defaultPeriodTimes()
        val nightCourse = CourseBlock("晚间公选", "A101", "王", "", 3, 13, 14, listOf(1, 2), "1-2周")
        val bundle = StatsCalculator.compute(listOf(nightCourse), week = 1, termWeeks = 16, pts = pts)
        assertEquals(0, bundle.morningLessons)
        assertEquals(0, bundle.afternoonLessons)
        assertEquals(2, bundle.eveningLessons)
        assertEquals(0, bundle.earlyCount)
        assertEquals(1, bundle.lateCount)

        forAll("StatsCalculator conservation laws", trials = 200, seed = 5501L) { rng, _ ->
            val termWeeks = rng.nextInt(8, 22)
            val week = rng.nextInt(1, termWeeks + 1)
            val courses = (1..rng.nextInt(1, 25)).map { i ->
                val sp = rng.nextInt(1, 15)
                val ep = rng.nextInt(sp, minOf(15, sp + 2))
                val ws = (1..termWeeks).filter { rng.nextBoolean() }.ifEmpty { listOf(week) }
                CourseBlock("课$i", "R$i", "T$i", "", rng.nextInt(1, 8), sp, ep, ws, "")
            }
            val b = StatsCalculator.compute(courses, week, termWeeks, pts)
            val expectedWeekLessons = courses.filter { week in it.weeks }.sumOf { it.endPeriod - it.startPeriod + 1 }
            assertEquals(expectedWeekLessons, b.morningLessons + b.afternoonLessons + b.eveningLessons)
            assertEquals(expectedWeekLessons, b.dailyLessons.sum())

            val p = StatsCalculator.semesterProgress(courses, week, termWeeks)
            assertEquals(p.totalLessons, p.doneLessons + p.remainLessons)
            assertTrue(p.percent in 0..100)
        }
    }

    // ------------------------------------------------------------ TermCalculator & CustomCourse invariants

    @Test
    fun termCalculatorClampsWeekOfAndDistinguishesPreTerm() {
        val termStart = LocalDate.of(2026, 9, 7)
        forAll("TermCalculator week bounds", trials = 300, seed = 6601L) { rng, _ ->
            val offsetDays = rng.nextLong(-365L, 500L)
            val date = termStart.plusDays(offsetDays)
            val w = TermCalculator.weekOf(termStart, date)
            val raw = TermCalculator.rawWeekOf(termStart, date)
            assertTrue("weekOf must stay in 1..30, got $w", w in 1..30)
            assertEquals(offsetDays < 0L, raw <= 0)
        }
    }

    @Test
    fun customCourseToCourseBlockAlwaysNormalizesInvalidBounds() {
        forAll("CustomCourse sanitization", trials = 250, seed = 7703L) { rng, _ ->
            val c = CustomCourse(
                name = "自定义课",
                dayOfWeek = rng.nextInt(-3, 12),
                startPeriod = rng.nextInt(-2, 14),
                endPeriod = rng.nextInt(-2, 14),
                startWeek = rng.nextInt(-2, 22),
                endWeek = rng.nextInt(-2, 22),
                oddOnly = rng.nextBoolean(),
                evenOnly = rng.nextBoolean(),
            )
            val b = c.toCourseBlock()
            assertTrue(b.isCustom)
            assertTrue(b.dayOfWeek in 1..7)
            assertTrue(b.startPeriod >= 1 && b.startPeriod <= b.endPeriod)
            if (c.oddOnly && c.evenOnly) {
                assertTrue("oddOnly && evenOnly must yield empty weeks", b.weeks.isEmpty())
            } else if (c.oddOnly) {
                assertTrue(b.weeks.all { it % 2 == 1 })
            } else if (c.evenOnly) {
                assertTrue(b.weeks.all { it % 2 == 0 })
            }
        }
    }

    // ------------------------------------------------------------ Palette & ShowerApi invariants

    @Test
    fun paletteMapForCoursesSeparatesCoOccurringCourses() {
        forAll("paletteMapForCourses coloring", trials = 200, seed = 8801L) { rng, _ ->
            val n = rng.nextInt(1, 12)
            val courses = (1..n).map { i ->
                val ws = (1..16).filter { rng.nextBoolean() }.ifEmpty { listOf(1) }
                CourseBlock("课程$i", "R$i", "T$i", "", 1, 1, 2, ws, "")
            }
            val map = paletteMapForCourses(courses)
            assertEquals(n, map.size)
            // With <= 11 courses and 12 palettes, NO two overlapping courses may share a palette!
            for (i in courses.indices) {
                for (j in i + 1 until courses.size) {
                    if (courses[i].weeks.intersect(courses[j].weeks.toSet()).isNotEmpty()) {
                        assertTrue(
                            "Overlapping courses should get distinct palettes",
                            map[courses[i].name] != map[courses[j].name],
                        )
                    }
                }
            }
        }
    }

    @Test
    fun showerApiSessionExpiryDoesNotWipeOnUnrelatedDomainErrors() {
        assertTrue(ShowerApi.isSessionExpiredMessage("登录已失效"))
        assertTrue(ShowerApi.isSessionExpiredMessage("登录失效"))
        assertTrue(ShowerApi.isSessionExpiredMessage("Token过期"))
        assertTrue(ShowerApi.isSessionExpiredMessage("用户未登录"))
        assertFalse(ShowerApi.isSessionExpiredMessage("校园卡已过期"))
        assertFalse(ShowerApi.isSessionExpiredMessage("优惠券过期"))
        assertFalse(ShowerApi.isSessionExpiredMessage("设备不在线"))
        assertFalse(ShowerApi.isSessionExpiredMessage("余额不足"))
    }
}
