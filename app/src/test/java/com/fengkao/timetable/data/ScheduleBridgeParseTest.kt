package com.fengkao.timetable.data

import com.fengkao.timetable.data.model.CourseBlock
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ScheduleBridgeParseTest {

    @Test fun parseBridgeJsonPreservesOverlappingRetakeCoursesAndMultiSections() {
        val courses = JSONArray()
            .put(
                JSONObject()
                    .put("course", "高等数学")
                    .put("place", "A101")
                    .put("teacher", "王老师")
                    .put("campus", "主校区")
                    .put("week_day", "1")
                    .put("section", "1-2")
                    .put("weeks_text", "1-16周")
                    .put("class_name", "高数-01")
                    .put("weeks_arr", JSONArray(listOf(1, 2, 3)))
            )
            .put(
                JSONObject()
                    .put("course", "高等数学")
                    .put("place", "A101")
                    .put("teacher", "王老师")
                    .put("campus", "主校区")
                    .put("week_day", "1")
                    .put("section", "1-2")
                    .put("weeks_text", "1-16周")
                    .put("class_name", "高数-02 重修")
                    .put("weeks_arr", JSONArray(listOf(1, 2, 3)))
            )
            .put(
                JSONObject()
                    .put("course", "线性代数")
                    .put("place", "B202")
                    .put("teacher", "李老师")
                    .put("campus", "主校区")
                    .put("week_day", "1")
                    .put("section", "1-2,5-6")
                    .put("weeks_text", "1-8周")
                    .put("class_name", "线代-01")
                    .put("weeks_arr", JSONArray(listOf(1, 2)))
            )
        val payload = JSONObject()
            .put("username", "张三")
            .put("class_name", "计科2301")
            .put("courses", courses)
            .toString()

        val parsed = ScheduleRepository.parseBridgeJsonStatic(payload, "20230001", TermSpec(2026, 1))
        assertNotNull(parsed)
        val list: List<CourseBlock> = parsed!!.courses
        // 2 distinct classes of 高等数学 (normal + retake) + 2 split segments of 线性代数 = 4 blocks
        assertEquals(4, list.size)
        assertEquals(2, list.count { it.name == "高等数学" && it.startPeriod == 1 && it.endPeriod == 2 })
        assertEquals(setOf("高数-01", "高数-02 重修"), list.filter { it.name == "高等数学" }.map { it.className }.toSet())
        assertEquals(listOf(1 to 2, 5 to 6), list.filter { it.name == "线性代数" }.map { it.startPeriod to it.endPeriod })
    }
}
