package com.fengkao.timetable.data

import com.fengkao.timetable.data.model.CachedSchedule
import com.fengkao.timetable.data.model.CourseBlock
import com.fengkao.timetable.data.model.StudentInfo
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.math.BigInteger
import java.security.KeyFactory
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import java.util.TreeSet
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher

/**
 * 纯 Kotlin / OkHttp 正方教务客户端（替代原 Chaquopy + new-school-sdk Python 运行时）。
 *
 * 流程：
 * 1. GET  /xtgl/login_slogin.html          → 获取 csrftoken 与初始会话 Cookie（JSESSIONID / route）
 * 2. GET  /xtgl/login_getPublicKey.html    → 获取 RSA 公钥（modulus / exponent）
 * 3. POST /xtgl/login_slogin.html          → RSA/ECB/PKCS1Padding 加密密码登录
 * 4. POST /kbcx/xskbcx_cxXsKb.html         → 拉取原始课表 JSON 并本地稳健解析
 * 5. GET  /xtgl/index_cxAreaFive.html      → （按需）抓取当前学期校历开学日期
 *
 * 性能策略：按账号在进程内缓存会话，会话失效时自动清理并重登重试一次。
 */
class JwxtClient(
    baseUrl: String = DEFAULT_BASE_URL,
    private val baseClient: OkHttpClient = defaultHttpClient(),
) {
    private val baseUrl: String = baseUrl.trimEnd('/')

    private data class CachedSession(
        val passwordHash: Int,
        val client: OkHttpClient,
    )

    private val sessionLock = Any()
    private val sessionCache = HashMap<String, CachedSession>()

    class SessionExpiredException(message: String) : IOException(message)

    data class FetchResult(
        val schedule: CachedSchedule,
        val termStart: String,
    )

    fun fetchSchedule(
        account: String,
        password: String,
        term: TermSpec,
        wantTermStart: Boolean = false,
    ): FetchResult {
        val cleanAccount = account.trim()
        if (cleanAccount.isEmpty() || password.isEmpty()) {
            throw IllegalArgumentException("账号和密码不能为空")
        }

        val firstClient = getOrLogin(cleanAccount, password)
        val rawJson = try {
            requestScheduleJson(firstClient, cleanAccount, term)
        } catch (_: Exception) {
            invalidateSession(cleanAccount)
            val retryClient = getOrLogin(cleanAccount, password)
            requestScheduleJson(retryClient, cleanAccount, term)
        }

        val schedule = parseRawSchedule(rawJson, cleanAccount, term)
        val activeClient = synchronized(sessionLock) { sessionCache[cleanAccount]?.client } ?: firstClient
        val termStart = if (wantTermStart) fetchTermStart(activeClient, term) else ""
        return FetchResult(schedule = schedule, termStart = termStart)
    }

    fun invalidateSession(account: String) {
        synchronized(sessionLock) {
            sessionCache.remove(account.trim())
        }
    }

    private fun getOrLogin(account: String, password: String): OkHttpClient {
        val pwHash = password.hashCode()
        synchronized(sessionLock) {
            val cached = sessionCache[account]
            if (cached != null && cached.passwordHash == pwHash) {
                return cached.client
            }
        }

        val sessionClient = baseClient.newBuilder()
            .cookieJar(InMemoryCookieJar())
            .build()
        login(sessionClient, account, password)

        synchronized(sessionLock) {
            sessionCache[account] = CachedSession(pwHash, sessionClient)
        }
        return sessionClient
    }

    private fun login(client: OkHttpClient, account: String, password: String) {
        // 1. 获取登录页 csrftoken 与初始 Cookie
        val loginUrl = "$baseUrl$LOGIN_PATH"
        val loginPageHtml = executeText(
            client,
            Request.Builder()
                .url(loginUrl)
                .header("User-Agent", DESKTOP_UA)
                .get()
                .build(),
        )
        val csrfToken = extractCsrfToken(loginPageHtml)
            ?: throw IOException("无法获取教务系统登录令牌，请稍后重试")

        // 2. 获取 RSA 公钥
        val now = System.currentTimeMillis()
        val pubKeyUrl = "$baseUrl$PUBLIC_KEY_PATH".toHttpUrl().newBuilder()
            .addQueryParameter("time", now.toString())
            .addQueryParameter("_", now.toString())
            .build()
        val pubKeyBody = executeText(
            client,
            Request.Builder()
                .url(pubKeyUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("X-Requested-With", "XMLHttpRequest")
                .get()
                .build(),
        )
        val pubJson = runCatching { JSONObject(pubKeyBody) }.getOrNull()
            ?: throw IOException("教务系统公钥响应格式异常")
        val modulus = pubJson.optString("modulus").trim()
        val exponent = pubJson.optString("exponent").trim()
        if (modulus.isEmpty() || exponent.isEmpty()) {
            throw IOException("教务系统未返回有效的加密公钥")
        }

        // 3. RSA 加密密码并提交登录
        val encryptedPassword = encryptRsaPassword(password, modulus, exponent)
        val postUrl = loginUrl.toHttpUrl().newBuilder()
            .addQueryParameter("time", now.toString())
            .build()
        val form = FormBody.Builder()
            .add("csrftoken", csrfToken)
            .add("yhm", account)
            .add("mm", encryptedPassword)
            .build()
        val postResp = executeWithMeta(
            client,
            Request.Builder()
                .url(postUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Referer", loginUrl)
                .post(form)
                .build(),
        )
        verifyLoginResponse(postResp.finalUrl, postResp.body, account)
    }

    private fun requestScheduleJson(client: OkHttpClient, account: String, term: TermSpec): JSONObject {
        val xqm = TERM_CODE[term.term] ?: "3"
        val url = "$baseUrl$SCHEDULE_API_PATH".toHttpUrl().newBuilder()
            .addQueryParameter("gnmkdm", "N2151")
            .addQueryParameter("su", account)
            .build()
        val form = FormBody.Builder()
            .add("xnm", term.xnm.toString())
            .add("xqm", xqm)
            .add("kzlx", "ck")
            .build()
        val resp = executeWithMeta(
            client,
            Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("X-Requested-With", "XMLHttpRequest")
                .post(form)
                .build(),
        )
        val trimmed = resp.body.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("{")) {
            val tips = extractTipsText(resp.body)
            throw SessionExpiredException(tips.ifBlank { "教务会话已失效，正在重新登录" })
        }
        val json = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: throw SessionExpiredException("教务系统返回的课表格式无法识别")
        if (!json.has("kbList")) {
            throw IOException("教务系统返回数据缺少课表字段")
        }
        return json
    }

    private fun fetchTermStart(client: OkHttpClient, term: TermSpec): String {
        val calClient = client.newBuilder()
            .callTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
        for (path in CALENDAR_PATHS) {
            try {
                val html = executeText(
                    calClient,
                    Request.Builder()
                        .url("$baseUrl$path")
                        .header("User-Agent", DESKTOP_UA)
                        .get()
                        .build(),
                )
                val match = extractTermStartDate(html, term)
                if (match.isNotEmpty()) return match
            } catch (_: Exception) {
                continue
            }
        }
        return ""
    }

    private data class HttpResult(val finalUrl: String, val body: String)

    private fun executeText(client: OkHttpClient, request: Request): String =
        executeWithMeta(client, request).body

    private fun executeWithMeta(client: OkHttpClient, request: Request): HttpResult {
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("教务系统请求失败（HTTP ${resp.code}）")
            }
            return HttpResult(resp.request.url.toString(), body)
        }
    }

    private class InMemoryCookieJar : CookieJar {
        private val store = ArrayList<Cookie>()

        @Synchronized
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            for (incoming in cookies) {
                store.removeAll {
                    it.name == incoming.name && it.domain == incoming.domain && it.path == incoming.path
                }
                if (incoming.expiresAt > System.currentTimeMillis()) {
                    store.add(incoming)
                }
            }
        }

        @Synchronized
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            store.removeAll { it.expiresAt <= now }
            return store.filter { it.matches(url) }
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://jwxt.gxuwz.edu.cn/jwglxt"
        private const val LOGIN_PATH = "/xtgl/login_slogin.html"
        private const val PUBLIC_KEY_PATH = "/xtgl/login_getPublicKey.html"
        private const val SCHEDULE_API_PATH = "/kbcx/xskbcx_cxXsKb.html"
        private val CALENDAR_PATHS = listOf(
            "/xtgl/index_cxAreaFive.html",
            "/xtgl/index_cxAreaFive.html?localeKey=zh_CN",
        )
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/62.0.3202.89 Safari/537.36"

        private val TERM_CODE = mapOf(1 to "3", 2 to "12", 3 to "16")

        private val CSRF_INPUT_RE = Regex("""<input\b[^>]*\b(?:id|name)\s*=\s*["']csrftoken["'][^>]*>""", RegexOption.IGNORE_CASE)
        private val ATTR_VALUE_RE = Regex("""\bvalue\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
        private val TIPS_RE = Regex("""<([a-z0-9]+)\b[^>]*\bid\s*=\s*["']tips["'][^>]*>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val HTML_TAG_RE = Regex("""<[^>]+>""")
        private val CAL_RE = Regex("""(\d{4})-(\d{4})学年\s*(\d+)\s*学期\s*[（(]\s*(\d{4}-\d{1,2}-\d{1,2})\s*至""")
        private val WEEK_SPLIT_RE = Regex("""[,，;；、\s]+""")
        private val ODD_EVEN_BRACKET_RE = Regex("""[（(]\s*[单双]\s*[)）]""")
        private val DIGITS_RE = Regex("""\d+""")
        private val WEEKDAY_NUM_RE = Regex("""[1-7]""")
        private val WEEKDAY_CN = mapOf('一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '日' to 7, '天' to 7)

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        internal fun extractCsrfToken(html: String): String? {
            val tag = CSRF_INPUT_RE.find(html)?.value ?: return null
            return ATTR_VALUE_RE.find(tag)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        }

        internal fun extractTipsText(html: String): String {
            val inner = TIPS_RE.find(html)?.groupValues?.getOrNull(2) ?: return ""
            return inner
                .replace(HTML_TAG_RE, " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace(Regex("""\s+"""), " ")
                .trim()
        }

        internal fun verifyLoginResponse(finalUrl: String, html: String, account: String) {
            val tips = extractTipsText(html)
            if (tips.isNotEmpty()) {
                throw IOException(tips)
            }
            val stillOnLoginPage =
                (finalUrl.contains("login_slogin", ignoreCase = true) || extractCsrfToken(html) != null) &&
                    html.contains("name=\"yhm\"", ignoreCase = true)
            if (stillOnLoginPage && !html.contains("value=\"$account\"")) {
                throw IOException("登录失败，请检查学号和密码")
            }
        }

        internal fun encryptRsaPassword(password: String, modulusB64: String, exponentB64: String): String {
            val decoder = Base64.getDecoder()
            val modulus = BigInteger(1, decoder.decode(modulusB64))
            val exponent = BigInteger(1, decoder.decode(exponentB64))
            val keySpec = RSAPublicKeySpec(modulus, exponent)
            val publicKey = KeyFactory.getInstance("RSA").generatePublic(keySpec)
            val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            cipher.init(Cipher.ENCRYPT_MODE, publicKey)
            val encrypted = cipher.doFinal(password.toByteArray(Charsets.UTF_8))
            return Base64.getEncoder().encodeToString(encrypted)
        }

        internal fun extractTermStartDate(html: String, term: TermSpec): String {
            val m = CAL_RE.find(html) ?: return ""
            val year = m.groupValues[1].toIntOrNull() ?: return ""
            val termNum = m.groupValues[3].toIntOrNull() ?: return ""
            return if (year == term.xnm && termNum == term.term) m.groupValues[4] else ""
        }

        internal fun parseWeekday(course: JSONObject): Int? {
            for (key in arrayOf("xqj", "week_day", "xqjmc")) {
                if (!course.has(key) || course.isNull(key)) continue
                val text = course.optString(key).trim()
                if (text.isEmpty()) continue
                WEEKDAY_NUM_RE.find(text)?.value?.toIntOrNull()?.let { return it }
                for ((ch, num) in WEEKDAY_CN) {
                    if (ch in text) return num
                }
            }
            return null
        }

        internal fun parseWeeks(weekText: String?): List<Int> {
            val text = weekText?.trim().orEmpty()
            if (text.isEmpty()) return emptyList()
            val weeks = TreeSet<Int>()
            for (rawPart in WEEK_SPLIT_RE.split(text)) {
                val part = rawPart.trim()
                if (part.isEmpty()) continue
                val odd = "单" in part
                val even = "双" in part
                val cleaned = ODD_EVEN_BRACKET_RE.replace(part, "")
                val nums = DIGITS_RE.findAll(cleaned).mapNotNull { it.value.toIntOrNull() }.toList()
                if (nums.isEmpty()) continue
                val start = if (nums.size == 1) nums[0] else minOf(nums[0], nums[1])
                val end = if (nums.size == 1) nums[0] else maxOf(nums[0], nums[1])
                for (w in start..end) {
                    if (w <= 0) continue
                    if (odd && w % 2 == 0) continue
                    if (even && w % 2 == 1) continue
                    weeks.add(w)
                }
            }
            return weeks.toList()
        }

        internal fun parseRawSections(raw: String?): List<Pair<Int, Int>> {
            val text = raw?.trim().orEmpty()
            if (text.isEmpty()) return emptyList()
            val out = ArrayList<Pair<Int, Int>>(2)
            for (part in text.split(',', '，', ';', '；', '、')) {
                val nums = DIGITS_RE.findAll(part).mapNotNull { it.value.toIntOrNull() }.filter { it > 0 }.toList()
                if (nums.isEmpty()) continue
                out.add(nums.min() to nums.max())
            }
            return out
        }

        private fun flattenKbItems(array: JSONArray?, out: MutableList<JSONObject>) {
            if (array == null) return
            for (i in 0 until array.length()) {
                when (val item = array.opt(i)) {
                    is JSONObject -> out.add(item)
                    is JSONArray -> flattenKbItems(item, out)
                }
            }
        }

        /**
         * 直接解析正方原始 JSON（xsxx + kbList），完整保留重修/同时间冲突课程与多段节次。
         */
        internal fun parseRawSchedule(raw: JSONObject, account: String, term: TermSpec): CachedSchedule {
            val xsxx = raw.optJSONObject("xsxx")
            val kbItems = ArrayList<JSONObject>()
            flattenKbItems(raw.optJSONArray("kbList"), kbItems)

            val merged = LinkedHashMap<String, CourseBlock>(kbItems.size.coerceAtLeast(8))
            for (course in kbItems) {
                val name = course.optString("kcmc").trim()
                if (name.isEmpty()) continue
                val day = parseWeekday(course) ?: continue
                if (day !in 1..7) continue
                val weeksText = course.optString("zcd").trim()
                val weeks = parseWeeks(weeksText)
                if (weeks.isEmpty()) continue
                val rawSection = course.optString("jcs").trim().ifEmpty { course.optString("jc").trim() }
                val sections = parseRawSections(rawSection)
                if (sections.isEmpty()) continue

                val place = course.optString("cdmc").trim()
                val campus = course.optString("xqmc").trim()
                val teacher = course.optString("xm").trim()
                val jxbmc = course.optString("jxbmc").trim()
                val cxbj = course.optString("cxbj").trim()
                val kcxz = course.optString("kcxzmc").trim().ifEmpty { course.optString("kcxz").trim() }
                val isRetake = (cxbj == "1") || ("重修" in cxbj) || ("重修" in kcxz) || ("重修" in jxbmc)
                val className = if (isRetake && "重修" !in jxbmc) {
                    if (jxbmc.isNotEmpty()) "$jxbmc 重修" else "重修"
                } else {
                    jxbmc
                }

                for ((start, end) in sections) {
                    val block = CourseBlock(
                        name = name,
                        place = place,
                        teacher = teacher,
                        campus = campus,
                        dayOfWeek = day,
                        startPeriod = start,
                        endPeriod = end,
                        weeks = weeks,
                        weeksText = weeksText,
                        className = className,
                    )
                    val key = "$name|$day|$start|$end|$place|$teacher|$className"
                    val prev = merged[key]
                    merged[key] = if (prev == null) {
                        block
                    } else {
                        val combinedText = when {
                            prev.weeksText.isBlank() -> block.weeksText
                            block.weeksText.isBlank() || prev.weeksText == block.weeksText -> prev.weeksText
                            else -> "${prev.weeksText} ${block.weeksText}"
                        }
                        prev.copy(
                            weeks = (prev.weeks + block.weeks).distinct().sorted(),
                            weeksText = combinedText,
                        )
                    }
                }
            }

            val courses = merged.values.sortedWith(
                compareBy({ it.dayOfWeek }, { it.startPeriod }, { it.endPeriod }, { it.name })
            )
            val student = StudentInfo(
                name = xsxx?.optString("XM")?.trim().orEmpty().ifEmpty { account },
                studentId = account,
                className = xsxx?.optString("BJMC")?.trim().orEmpty(),
            )
            return CachedSchedule(
                xnm = term.xnm,
                term = term.term,
                fetchedAt = System.currentTimeMillis(),
                student = student,
                courses = courses,
            )
        }
    }
}
