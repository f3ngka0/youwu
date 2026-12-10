package com.fengkao.timetable.data

import android.content.Context
import com.fengkao.timetable.data.local.CourseChangeStore
import com.fengkao.timetable.data.local.Crypto
import com.fengkao.timetable.data.local.ScheduleCache
import com.fengkao.timetable.data.local.SettingsStore
import com.fengkao.timetable.data.model.ChangeType
import com.fengkao.timetable.data.model.CourseChange
import com.fengkao.timetable.data.model.CachedSchedule
import com.fengkao.timetable.data.model.CourseBlock
import com.fengkao.timetable.data.model.StudentInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

/**
 * 课表仓库：通过纯 Kotlin/OkHttp [JwxtClient] 完成
 * 「无验证码登录 → 拉取课表」，解析后写入本地缓存。
 */
class ScheduleRepository(
    @Suppress("UNUSED_PARAMETER") private val context: Context,
    private val settings: SettingsStore,
    private val cache: ScheduleCache,
    private val changes: CourseChangeStore,
    private val jwxtClient: JwxtClient = sharedJwxtClient,
) {
    private val fetchMutex = Mutex()

    sealed interface SyncOutcome {
        data class Success(val schedule: CachedSchedule) : SyncOutcome
        data class Failure(val message: String) : SyncOutcome
    }

    /**
     * 同步课表。onLog：阶段性进度日志（供登录后的获取进度页展示）。
     * 自动模式（requested == null）下会附带抓取教务系统校历，首次自动填入「第一周的第一天」。
     */
    suspend fun sync(
        requested: TermSpec? = null,
        passwordOverride: String? = null,
        onLog: (String) -> Unit = {},
    ): SyncOutcome = withContext(Dispatchers.IO) {
        val s = settings.first()
        if (s.account.isBlank()) return@withContext SyncOutcome.Failure("尚未绑定账号")
        val password = passwordOverride?.takeIf { it.isNotEmpty() }
            ?: runCatching { Crypto.decrypt(s.passwordEnc) }.getOrNull()
            ?: return@withContext SyncOutcome.Failure("本地密码解密失败，请重新登录")

        onLog("连接教务系统…")

        // Saved lastXnm is the last *successful* semester, not the current one. A stale
        // value must never redirect automatic sync to a previous semester.
        val calendarTerm = TermCalculator.autoTerm()
        val cachedTerm = cache.load()?.takeIf { it.courses.isNotEmpty() }?.let { TermSpec(it.xnm, it.term) }
        val automaticTerm = TermCalculator.automaticTarget(calendarTerm, cachedTerm)
        val target = requested ?: automaticTerm.also {
            onLog("当前目标为 ${it.xnm}-${it.xnm + 1} 学年第 ${it.term} 学期")
        }
        // An empty/unavailable current term is a failure. Falling back and committing an
        // older term used to replace the only cache and make the current semester blank.
        var lastError = ""
        run {
            val candidate = target
            val wantTermStart = requested == null && candidate == target && !s.hasTermStartFor(target)
            onLog("获取 ${candidate.xnm}-${candidate.xnm + 1} 学年第 ${candidate.term} 学期课表…")
            try {
                val fetched = fetchMutex.withLock {
                    jwxtClient.fetchSchedule(
                        account = s.account,
                        password = password,
                        term = candidate,
                        wantTermStart = wantTermStart,
                    )
                }
                onLog("解析课程数据…")
                val schedule = fetched.schedule
                if (schedule.courses.isEmpty()) {
                    throw IllegalStateException("该学期暂无课表数据，已保留上次成功获取的课程")
                }

                // 校历开学日期：仅自动模式 + 尚未手动设置过时自动填入「第一周的第一天」
                if (wantTermStart) {
                    val termStartText = fetched.termStart
                    // 校历文本可能为单数字月/日（如 2026-9-7），分段解析
                    val parts = termStartText.split("-").mapNotNull { it.trim().toIntOrNull() }
                    if (parts.size == 3 && parts.all { it > 0 }) {
                        val day = runCatching {
                            java.time.LocalDate.of(parts[0], parts[1], parts[2]).toEpochDay()
                        }.getOrNull()
                        if (day != null && !s.hasTermStartFor(target)) {
                            settings.setTermStartEpochDay(day, target)
                            onLog("从校历自动填入开学日期 $termStartText")
                        }
                    }
                }

                onLog("检测课程异动并写入缓存…")
                val now = System.currentTimeMillis()
                // 课程异动检测：同一学期且有旧课表时，对比新旧课表记录变化
                val oldCached = cache.load(candidate)
                val detected = if (oldCached != null &&
                    oldCached.xnm == schedule.xnm && oldCached.term == schedule.term &&
                    oldCached.courses.isNotEmpty()
                ) {
                    diffSchedule(oldCached, schedule, now)
                } else {
                    emptyList()
                }
                val isLatest = cache.save(schedule)
                if (isLatest) {
                    changes.save(detected)
                    settings.setLastSync(candidate.xnm, candidate.term, now)
                }
                onLog("完成：共 ${schedule.courses.size} 门课程")
                return@withContext SyncOutcome.Success(schedule)
            } catch (e: Exception) {
                lastError = e.message ?: e.javaClass.simpleName
                onLog("该学期获取失败：$lastError")
            }
        }
        SyncOutcome.Failure(lastError.ifBlank { "同步失败，请稍后重试" })
    }

    internal fun parseBridgeJson(raw: String, account: String, term: TermSpec): CachedSchedule? =
        parseBridgeJsonStatic(raw, account, term)

    companion object {
        private val sharedJwxtClient by lazy { JwxtClient() }

        /**
         * SDK 归一化字段：course/place/teacher/campus/weeks_text/week_day/section/weeks_arr/class_name
         */
        internal fun parseBridgeJsonStatic(raw: String, account: String, term: TermSpec): CachedSchedule? =
            parseBridgeJsonWithMeta(raw, account, term)?.first

        internal fun parseBridgeJsonWithMeta(raw: String, account: String, term: TermSpec): Pair<CachedSchedule, String>? {
            val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
            val items = root.optJSONArray("courses") ?: JSONArray()
            val merged = LinkedHashMap<String, CourseBlock>(items.length().coerceAtLeast(8))
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val name = item.optString("course").trim().ifBlank { continue }
                val day = item.optString("week_day").toIntOrNull() ?: item.optInt("week_day", -1)
                if (day !in 1..7) continue
                val weeksArr = item.optJSONArray("weeks_arr") ?: JSONArray()
                val weeks = java.util.TreeSet<Int>()
                for (w in 0 until weeksArr.length()) {
                    val v = weeksArr.optInt(w)
                    if (v > 0) weeks.add(v)
                }
                if (weeks.isEmpty()) continue
                val sortedWeeks = weeks.toList()
                val place = item.optString("place").trim()
                val teacher = item.optString("teacher").trim()
                val campus = item.optString("campus").trim()
                val weeksText = item.optString("weeks_text").trim()
                val className = item.optString("class_name").trim()
                val sections = parseSections(item.optString("section").ifBlank { "1" })
                for ((start, end) in sections) {
                    val b = CourseBlock(
                        name = name,
                        place = place,
                        teacher = teacher,
                        campus = campus,
                        dayOfWeek = day,
                        startPeriod = start,
                        endPeriod = end,
                        weeks = sortedWeeks,
                        weeksText = weeksText,
                        className = className,
                    )
                    // 同课程、同教学班、同时段条目合并周次与 weeksText；不同课程或重修不同教学班保留独立条目
                    val key = "$name|$day|$start|$end|$place|$teacher|$className"
                    val prev = merged[key]
                    merged[key] = if (prev == null) b else {
                        val combinedText = when {
                            prev.weeksText.isBlank() -> b.weeksText
                            b.weeksText.isBlank() || prev.weeksText == b.weeksText -> prev.weeksText
                            else -> "${prev.weeksText} ${b.weeksText}"
                        }
                        prev.copy(
                            weeks = (prev.weeks + b.weeks).distinct().sorted(),
                            weeksText = combinedText,
                        )
                    }
                }
            }
            val courses = merged.values.sortedWith(compareBy({ it.dayOfWeek }, { it.startPeriod }, { it.endPeriod }, { it.name }))

            val student = StudentInfo(
                name = root.optString("username"),
                studentId = account,
                className = root.optString("class_name"),
            )
            return CachedSchedule(
                xnm = term.xnm,
                term = term.term,
                fetchedAt = System.currentTimeMillis(),
                student = student,
                courses = courses,
            ) to root.optString("term_start")
        }

        /** "1-2" → [(1,2)]；"3" → [(3,3)]；"1-2,5-6" → [(1,2), (5,6)]；"1-2-3" → [(1,3)]（忽略 <=0 节次） */
        internal fun parseSections(section: String): List<Pair<Int, Int>> {
            val result = ArrayList<Pair<Int, Int>>(2)
            var idx = 0
            val len = section.length
            while (idx <= len) {
                var sep = idx
                while (sep < len && section[sep] !in charArrayOf(',', '，', ';', '；', '、')) sep++
                var lo = Int.MAX_VALUE
                var hi = Int.MIN_VALUE
                var i = idx
                while (i < sep) {
                    val ch = section[i]
                    if (ch in '0'..'9') {
                        var v = ch - '0'
                        i++
                        while (i < sep && section[i] in '0'..'9') {
                            v = v * 10 + (section[i] - '0')
                            i++
                        }
                        if (v > 0) {
                            if (v < lo) lo = v
                            if (v > hi) hi = v
                        }
                    } else {
                        i++
                    }
                }
                if (lo <= hi) result.add(lo to hi)
                idx = sep + 1
            }
            return if (result.isEmpty()) listOf(1 to 1) else result
        }
    }

    /** 课程异动对比：按课名匹配，精准定位实际变动的节次/教室 */
    internal fun diffSchedule(old: CachedSchedule, new: CachedSchedule, now: Long): List<CourseChange> {
        fun slotSig(c: CourseBlock) = "${c.dayOfWeek}|${c.startPeriod}|${c.endPeriod}|${c.place}"
        val oldByName = old.courses.groupBy { it.name }
        val newByName = new.courses.groupBy { it.name }
        val out = mutableListOf<CourseChange>()
        fun dowName(d: Int) = "周${"一二三四五六日"[(d - 1).coerceIn(0, 6)]}"
        fun CourseBlock.slotDesc() = "${dowName(dayOfWeek)} $startPeriod-${endPeriod}节 ${place.ifBlank { "待定" }}"

        for ((name, newList) in newByName) {
            val oldList = oldByName[name]
            when {
                oldList == null -> out += CourseChange(
                    type = ChangeType.ADDED, course = name,
                    detail = "新增 ${newList.minByOrNull { it.startPeriod }!!.slotDesc()}",
                    detectedAt = now,
                )
                else -> {
                    val oldSigs = oldList.associateBy(::slotSig)
                    val newSigs = newList.associateBy(::slotSig)
                    if (oldSigs.keys != newSigs.keys) {
                        val removedSlot = oldList.firstOrNull { slotSig(it) !in newSigs }
                            ?: oldList.minByOrNull { it.startPeriod }!!
                        val addedSlot = newList.firstOrNull { slotSig(it) !in oldSigs }
                            ?: newList.minByOrNull { it.startPeriod }!!
                        out += CourseChange(
                            type = ChangeType.CHANGED, course = name,
                            detail = "${removedSlot.slotDesc()} → ${addedSlot.slotDesc()}",
                            detectedAt = now,
                        )
                    }
                }
            }
        }
        for ((name, oldList) in oldByName) {
            if (name !in newByName) {
                out += CourseChange(
                    type = ChangeType.REMOVED, course = name,
                    detail = "取消 ${oldList.minByOrNull { it.startPeriod }!!.slotDesc()}",
                    detectedAt = now,
                )
            }
        }
        val order = mapOf(ChangeType.CHANGED to 0, ChangeType.ADDED to 1, ChangeType.REMOVED to 2)
        return out.sortedWith(compareBy({ order[it.type] ?: 3 }, { it.course }))
    }
}
