package com.fengkao.timetable.data.xuexitong

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale

/** 学习通通知的纯函数解析：HTML 清洗、分类、截止时间与相对时间。 */
object NoticeFormat {

    private val ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

    private val brTagRe = Regex("(?i)<br\\s*/?>")
    private val endBlockTagRe = Regex("(?i)</(?:p|div)\\s*>")
    private val scriptStyleRe = Regex("(?i)<(?:script|style)[\\s\\S]*?</(?:script|style)>")
    private val anyTagRe = Regex("<[^>]+>")
    private val numericEntityRe = Regex("&#(\\d+);")
    private val multiBlankLinesRe = Regex("\n{3,}")
    private val signinRe = Regex("签到|手势签到|位置签到|签到码|扫码签到")
    private val homeworkRe = Regex("作业|测验|测试|实验报告|提交|截止|习题|考试|小组任务")
    private val announcementRe = Regex("公告|通知|调课|停课|补课|讲座|活动|课程安排|课件|资料|附件|安装方法|学习资料")
    private val yearSuffixRe = Regex("""^(.+?)[\s·]*[-—]\s*20\d{2}.*$""")
    private val whitespaceRe = Regex("\\s")
    private val startTimeLineRe = Regex("""^\s*开始时间\s*[:：]\s*(.+)$""")
    private val endTimeLineRe = Regex("""^\s*结束时间\s*[:：]\s*(.+)$""")
    private val courseNameLineRe = Regex("""^课程名称\s*[:：]""")
    private val homeworkNameLineRe = Regex("""^作业名称\s*[:：]\s*(.+)$""")

    private val fullDateTimeRe = Regex("""^(\d{4})([-/])(\d{2})\2(\d{2})(?:\s+(\d{1,2}):(\d{2})(?::(\d{2}))?)?$""")
    private val shortDateTimeRe = Regex("""^(?:(\d{2})[-/](\d{2})|(\d{1,2})月(\d{1,2})日)(?:\s+(\d{1,2}):(\d{2}))?$""")

    private val FMT_MD_HM = DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA)
    private val FMT_HM = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
    private val FMT_MD = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)

    fun stripHtml(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw.replace("\r\n", "\n").replace('\r', '\n')
        if ('<' in text) {
            text = scriptStyleRe.replace(text, " ")
            text = brTagRe.replace(text, "\n")
            text = endBlockTagRe.replace(text, "\n")
            text = anyTagRe.replace(text, " ")
        }
        if ('&' in text) {
            // 先解数值实体，最后解 &amp;，避免 &amp;#65; 被二次解码；支持非 BMP 码点（如 emoji）
            text = numericEntityRe.replace(text) { match ->
                val cp = match.groupValues[1].toIntOrNull()
                if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else match.value
            }
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&amp;", "&")
        }
        return text
            .lines()
            .joinToString("\n") { it.trim() }
            .let { multiBlankLinesRe.replace(it, "\n\n") }
            .trim()
    }

    fun classify(title: String, content: String): NoticeCategory {
        val text = "$title\n$content"
        return when {
            signinRe.containsMatchIn(text) -> NoticeCategory.SIGNIN
            homeworkRe.containsMatchIn(text) -> NoticeCategory.HOMEWORK
            announcementRe.containsMatchIn(text) -> NoticeCategory.ANNOUNCEMENT
            else -> NoticeCategory.OTHER
        }
    }

    private val deadlinePatterns = listOf(
        Regex("""(?:截止|结束)时间[：:\s]*([^\n，。；;]{1,28})"""),
        Regex("""截止(?:时间|日期)?[：:\s]*([^\n，。；;]{1,28})"""),
        Regex("""(?:请)?于\s*([^\n，。；;]{1,24}?)\s*(?:前|之前)"""),
        Regex("""([本今明后]?周[一二三四五六日天]\s*(?:\d{1,2}[:：]\d{2})?)"""),
        Regex("""(\d{1,2}月\d{1,2}日(?:\s*\d{1,2}[:：]\d{2})?)"""),
    )

    fun extractDeadline(title: String, content: String): String? {
        val text = "$title\n$content"
        for (pattern in deadlinePatterns) {
            val raw = pattern.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val cleaned = raw.trim(' ', '：', ':', '，', ',', '。', '；', ';')
            if (cleaned.isNotBlank()) return cleaned.take(28)
        }
        return null
    }

    fun parseTime(raw: String, now: ZonedDateTime = ZonedDateTime.now(ZONE)): Long {
        val text = raw.trim()
        if (text.isBlank()) return 0L
        fullDateTimeRe.matchEntire(text)?.let { m ->
            val yr = m.groupValues[1].toIntOrNull() ?: return 0L
            val mo = m.groupValues[3].toIntOrNull() ?: return 0L
            val dy = m.groupValues[4].toIntOrNull() ?: return 0L
            val hr = m.groupValues[5].ifEmpty { "0" }.toIntOrNull() ?: return 0L
            val mi = m.groupValues[6].ifEmpty { "0" }.toIntOrNull() ?: return 0L
            val sc = m.groupValues[7].ifEmpty { "0" }.toIntOrNull() ?: return 0L
            if (mo !in 1..12 || dy !in 1..31 || hr !in 0..23 || mi !in 0..59 || sc !in 0..59) return 0L
            return runCatching {
                LocalDateTime.of(yr, mo, dy, hr, mi, sc)
                    .atZone(ZONE)
                    .toInstant()
                    .toEpochMilli()
            }.getOrDefault(0L)
        }
        shortDateTimeRe.matchEntire(text)?.let { m ->
            val mo = (m.groupValues[1].ifEmpty { m.groupValues[3] }).toIntOrNull() ?: return 0L
            val dy = (m.groupValues[2].ifEmpty { m.groupValues[4] }).toIntOrNull() ?: return 0L
            val hr = m.groupValues[5].ifEmpty { "0" }.toIntOrNull() ?: return 0L
            val mi = m.groupValues[6].ifEmpty { "0" }.toIntOrNull() ?: return 0L
            if (mo !in 1..12 || dy !in 1..31 || hr !in 0..23 || mi !in 0..59) return 0L
            return runCatching {
                var zoned = LocalDateTime.of(now.year, mo, dy, hr, mi, 0).atZone(ZONE)
                if (zoned.isAfter(now.plusDays(30))) zoned = zoned.minusYears(1)
                zoned.toInstant().toEpochMilli()
            }.getOrDefault(0L)
        }
        return 0L
    }

    fun relativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
        if (millis <= 0L) return ""
        val diff = now - millis
        if (diff < 0L) return FMT_MD_HM.format(Instant.ofEpochMilli(millis).atZone(ZONE))
        val minutes = diff / 60_000L
        return when {
            minutes < 1L -> "刚刚"
            minutes < 60L -> "${minutes}分钟前"
            minutes < 24L * 60L -> "${minutes / 60L}小时前"
            minutes < 48L * 60L -> "昨天 " + FMT_HM.format(Instant.ofEpochMilli(millis).atZone(ZONE))
            minutes < 7L * 24L * 60L -> "${minutes / (24L * 60L)}天前"
            else -> FMT_MD.format(Instant.ofEpochMilli(millis).atZone(ZONE))
        }
    }

    fun fetchAge(millis: Long, now: Long = System.currentTimeMillis()): String {
        if (millis <= 0L) return "尚未抓取"
        val minutes = ((now - millis).coerceAtLeast(0L)) / 60_000L
        return when {
            minutes < 1L -> "刚刚抓取"
            minutes < 60L -> "${minutes}分钟前抓取"
            minutes < 24L * 60L -> "${minutes / 60L}小时前抓取"
            minutes < 48L * 60L -> "昨天抓取"
            else -> "${minutes / (24L * 60L)}天前抓取"
        }
    }

    private val bracketTitlePrefix = Regex("""^\s*[\[【]\s*(作业|签到|公告|通知|测验|考试)\s*[\]】]\s*[:：]?\s*""")
    private val colonTitlePrefix = Regex("""^\s*(作业|签到|公告|通知|测验|考试)\s*[:：]\s*""")

    /**
     * 类型标签已在 UI 前置渲染，标题自带的「作业:」「【作业】」前缀属于重复信息；
     * 去掉后可省下 3~4 个汉字的横向空间，也避免窄屏被截断。
     */
    fun cleanTitle(title: String, category: NoticeCategory): String {
        val text = title.trim()
        if (text.isEmpty()) return ""
        val stripped = text
            .replaceFirst(bracketTitlePrefix, "")
            .replaceFirst(colonTitlePrefix, "")
            .trim()
        return stripped.ifBlank { text }
    }

    /** 学习通的作业/签到类通知由系统账号发出，不是老师本人；这类发送者一律不展示。 */
    private val systemSenders = setOf("学习通知", "系统通知", "超星", "学习通", "通知中心", "教务通知")

    /**
     * 通知发送者 → 第三行里的「老师姓名」。
     *
     * 真实数据里作业通知的 creater 是「学习通知」这类系统账号，直接加「老师」会
     * 变成「学习通知老师」；系统账号返回空串，让调用方只保留抓取时间。
     */
    fun senderLabel(raw: String): String {
        val name = raw.trim()
        if (name.isEmpty()) return ""
        if (name in systemSenders) return ""
        if (name.any { it.isDigit() }) return ""
        if (name.endsWith("老师") || name.endsWith("助教") || name.endsWith("管理员")) return name
        // 太长的多半是课程名或通知标题，不是人名，宁可不显示。
        return if (name.length <= 6) "${name}老师" else ""
    }

    /** 「明科楼713（软件室2）」→「明科楼713」：胶囊里只保留主地点。 */
    fun shortPlace(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty()) return ""
        val cut = text.indexOfFirst { it == '（' || it == '(' || it == '【' || it == '[' }
        if (cut <= 1) return text
        val head = text.substring(0, cut).trim().trim('·', ',', '，', '、')
        return head.ifBlank { text }
    }

    /**
     * 课程名精简：`WEB应用开发技术（2026春）` → `WEB应用开发技术`。
     * 真实数据里课程名常带年级/班号后缀，胶囊里只需要能认出是哪门课。
     */
    fun shortCourse(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty()) return ""
        // 先试括号；没有括号就试「-2026」这类横杠后缀，都不命中就用原名
        val head = shortPlace(text)
        if (head != text) return head
        val m = yearSuffixRe.find(text)
        return m?.groupValues?.get(1)?.trim()?.ifBlank { text } ?: text
    }

    fun cleanContent(content: String, title: String = "", attachmentName: String = ""): String {
        if (content.isBlank()) return ""
        val titleKey = whitespaceRe.replace(title, "")
        val attachKey = whitespaceRe.replace(attachmentName, "")
        val lines = content.lines()
        var start = ""
        var end = ""
        val kept = ArrayList<String>(lines.size)
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (courseNameLineRe.containsMatchIn(line)) continue
            val job = homeworkNameLineRe.find(line)
            if (job != null) {
                val name = whitespaceRe.replace(job.groupValues[1], "")
                if (name.isNotBlank() &&
                    (titleKey.contains(name) || (attachKey.isNotBlank() && attachKey == name))
                ) continue
            }
            val s = startTimeLineRe.find(line)
            if (s != null) { start = s.groupValues[1].trim(); continue }
            val e = endTimeLineRe.find(line)
            if (e != null) { end = e.groupValues[1].trim(); continue }
            kept.add(line)
        }
        val head = when {
            start.isNotBlank() && end.isNotBlank() -> listOf("$start → $end")
            start.isNotBlank() -> listOf(start)
            end.isNotBlank() -> listOf(end)
            else -> emptyList()
        }
        return (head + kept)
            .joinToString("\n")
            .let { multiBlankLinesRe.replace(it, "\n\n") }
            .trim()
    }

    /** 在标题与正文中寻找最长命中的课程名；找不到返回空串。 */
    fun matchCourseName(title: String, content: String, courseNames: Collection<String>): String {
        val haystack = (title + " " + content).replace(" ", "").lowercase()
        fun hit(candidate: String) =
            candidate.trim().isNotBlank() &&
                haystack.contains(candidate.replace(" ", "").lowercase())

        courseNames.filter(::hit).maxByOrNull { it.length }?.let { return it }

        // 教务课名常带方向/班级后缀（如「软件工程（卓越班）」），通知里只写主干名。
        return courseNames
            .map { it.substringBefore("（").substringBefore("(").trim() }
            .filter { it.length >= 3 }
            .filter(::hit)
            .maxByOrNull { it.length }
            .orEmpty()
    }

}
