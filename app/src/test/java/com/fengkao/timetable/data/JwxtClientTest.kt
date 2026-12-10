package com.fengkao.timetable.data

import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.URLDecoder
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher

class JwxtClientTest {

    private fun generateRsaPair() = KeyPairGenerator.getInstance("RSA").apply {
        initialize(1024)
    }.generateKeyPair()

    private fun parseForm(body: String): Map<String, String> =
        body.split('&')
            .filter { it.isNotBlank() }
            .associate { pair ->
                val idx = pair.indexOf('=')
                if (idx < 0) pair to ""
                else URLDecoder.decode(pair.substring(0, idx), "UTF-8") to
                    URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
            }

    @Test
    fun loginRsaEncryptFetchScheduleAndCalendarWithSessionReuse() {
        val kp = generateRsaPair()
        val pub = kp.public as RSAPublicKey
        val modB64 = Base64.getEncoder().encodeToString(pub.modulus.toByteArray())
        val expB64 = Base64.getEncoder().encodeToString(pub.publicExponent.toByteArray())

        val loginPosts = AtomicInteger(0)
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    request.method == "GET" && path.startsWith("/jwglxt/xtgl/login_slogin.html") -> {
                        MockResponse()
                            .addHeader("Set-Cookie", "route=r123; Path=/")
                            .addHeader("Set-Cookie", "JSESSIONID=sess-1; Path=/jwglxt; HttpOnly")
                            .setBody("""<html><body><input type="hidden" id="csrftoken" name="csrftoken" value="tok-abc-123" /><input name="yhm" /></body></html>""")
                    }
                    request.method == "GET" && path.startsWith("/jwglxt/xtgl/login_getPublicKey.html") -> {
                        val cookie = request.getHeader("Cookie").orEmpty()
                        assertTrue("公钥请求应携带 Cookie: $cookie", "JSESSIONID=sess-1" in cookie && "route=r123" in cookie)
                        MockResponse().setBody(
                            JSONObject().put("modulus", modB64).put("exponent", expB64).toString()
                        )
                    }
                    request.method == "POST" && path.startsWith("/jwglxt/xtgl/login_slogin.html") -> {
                        loginPosts.incrementAndGet()
                        val form = parseForm(request.body.readUtf8())
                        assertEquals("tok-abc-123", form["csrftoken"])
                        assertEquals("20230001", form["yhm"])
                        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
                        cipher.init(Cipher.DECRYPT_MODE, kp.private)
                        val decrypted = String(cipher.doFinal(Base64.getDecoder().decode(form["mm"])), Charsets.UTF_8)
                        assertEquals("MyP@ss!2026", decrypted)
                        MockResponse()
                            .setResponseCode(302)
                            .addHeader("Location", "/jwglxt/xtgl/index_initMenu.html")
                            .addHeader("Set-Cookie", "JSESSIONID=sess-auth; Path=/jwglxt; HttpOnly")
                    }
                    request.method == "GET" && path.startsWith("/jwglxt/xtgl/index_initMenu.html") -> {
                        MockResponse().setBody("""<html><body><input id="sessionUserKey" value="20230001" /></body></html>""")
                    }
                    request.method == "POST" && path.startsWith("/jwglxt/kbcx/xskbcx_cxXsKb.html") -> {
                        val cookie = request.getHeader("Cookie").orEmpty()
                        assertTrue("课表请求应携带登录后 Cookie: $cookie", "JSESSIONID=sess-auth" in cookie)
                        val form = parseForm(request.body.readUtf8())
                        assertEquals("2026", form["xnm"])
                        assertEquals("12", form["xqm"])
                        MockResponse().setBody(
                            """
                            {
                              "xsxx": {"XM": "张三", "BJMC": "计科2301"},
                              "kbList": [
                                {
                                  "kcmc": "数据结构",
                                  "cdmc": "明理楼S-305",
                                  "xqmc": "主校区",
                                  "xm": "李老师",
                                  "xqj": "2",
                                  "jcs": "1-2,5-6",
                                  "zcd": "1-8周(单),10周",
                                  "jxbmc": "DS-01"
                                },
                                [
                                  {
                                    "kcmc": "数据结构",
                                    "cdmc": "明理楼S-305",
                                    "xqmc": "主校区",
                                    "xm": "李老师",
                                    "xqjmc": "星期二",
                                    "jc": "1-2节",
                                    "zcd": "2-4周（双）",
                                    "jxbmc": "DS-02",
                                    "cxbj": "1"
                                  }
                                ]
                              ]
                            }
                            """.trimIndent()
                        )
                    }
                    request.method == "GET" && path.startsWith("/jwglxt/xtgl/index_cxAreaFive.html") -> {
                        MockResponse().setBody("<div>2026-2027学年2学期(2027-03-01至2027-07-10)</div>")
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        try {
            val client = JwxtClient(baseUrl = server.url("/jwglxt").toString())
            val r1 = client.fetchSchedule("20230001", "MyP@ss!2026", TermSpec(2026, 2), wantTermStart = true)
            assertEquals("张三", r1.schedule.student.name)
            assertEquals("计科2301", r1.schedule.student.className)
            assertEquals("2027-03-01", r1.termStart)
            // 1-2 + 5-6 for normal class, plus 1-2 for nested retake class = 3 blocks
            assertEquals(3, r1.schedule.courses.size)
            val normalFirst = r1.schedule.courses.first { it.className == "DS-01" && it.startPeriod == 1 }
            assertEquals(listOf(1, 3, 5, 7, 10), normalFirst.weeks)
            val retake = r1.schedule.courses.first { it.className == "DS-02 重修" }
            assertEquals(listOf(2, 4), retake.weeks)

            // Second call with same credentials reuses cached session without re-logging in
            client.fetchSchedule("20230001", "MyP@ss!2026", TermSpec(2026, 2), wantTermStart = false)
            assertEquals(1, loginPosts.get())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun expiredSessionAutoReloginsOnce() {
        val kp = generateRsaPair()
        val pub = kp.public as RSAPublicKey
        val modB64 = Base64.getEncoder().encodeToString(pub.modulus.toByteArray())
        val expB64 = Base64.getEncoder().encodeToString(pub.publicExponent.toByteArray())

        val loginCount = AtomicInteger(0)
        val kbCount = AtomicInteger(0)
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    request.method == "GET" && path.startsWith("/jwglxt/xtgl/login_slogin.html") ->
                        MockResponse().setBody("""<input value="t1" id="csrftoken"><input name="yhm">""")
                    request.method == "GET" && path.startsWith("/jwglxt/xtgl/login_getPublicKey.html") ->
                        MockResponse().setBody(JSONObject().put("modulus", modB64).put("exponent", expB64).toString())
                    request.method == "POST" && path.startsWith("/jwglxt/xtgl/login_slogin.html") -> {
                        loginCount.incrementAndGet()
                        MockResponse().setBody("""<html><input value="20230001"></html>""")
                    }
                    request.method == "POST" && path.startsWith("/jwglxt/kbcx/xskbcx_cxXsKb.html") -> {
                        if (kbCount.incrementAndGet() == 1) {
                            MockResponse().setBody("""<html><p id="tips">登录已超时</p></html>""")
                        } else {
                            MockResponse().setBody(
                                """{"xsxx":{"XM":"李四"},"kbList":[{"kcmc":"高数","xqj":"1","jcs":"3-4","zcd":"1-4周"}]}"""
                            )
                        }
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        try {
            val client = JwxtClient(baseUrl = server.url("/jwglxt").toString())
            val res = client.fetchSchedule("20230001", "pw", TermSpec(2026, 1))
            assertEquals(2, loginCount.get())
            assertEquals(1, res.schedule.courses.size)
            assertEquals("高数", res.schedule.courses[0].name)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun wrongPasswordSurfacesTipsErrorWithoutRetry() {
        val kp = generateRsaPair()
        val pub = kp.public as RSAPublicKey
        val modB64 = Base64.getEncoder().encodeToString(pub.modulus.toByteArray())
        val expB64 = Base64.getEncoder().encodeToString(pub.publicExponent.toByteArray())

        val loginCount = AtomicInteger(0)
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    request.method == "GET" && path.startsWith("/jwglxt/xtgl/login_slogin.html") ->
                        MockResponse().setBody("""<input id="csrftoken" value="t1"><input name="yhm">""")
                    request.method == "GET" && path.startsWith("/jwglxt/xtgl/login_getPublicKey.html") ->
                        MockResponse().setBody(JSONObject().put("modulus", modB64).put("exponent", expB64).toString())
                    request.method == "POST" && path.startsWith("/jwglxt/xtgl/login_slogin.html") -> {
                        loginCount.incrementAndGet()
                        MockResponse().setBody(
                            """<html><p id="tips" class="bg_danger"><span></span>用户名或密码不正确，请重新输入！</p><input id="csrftoken" value="t2"><input name="yhm"></html>"""
                        )
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        try {
            val client = JwxtClient(baseUrl = server.url("/jwglxt").toString())
            try {
                client.fetchSchedule("20230001", "wrong", TermSpec(2026, 1))
                fail("应抛出密码错误异常")
            } catch (e: Exception) {
                assertTrue("应包含教务系统提示: ${e.message}", e.message.orEmpty().contains("用户名或密码不正确"))
                assertEquals("密码错误不应重复提交触发锁定", 1, loginCount.get())
            }
        } finally {
            server.shutdown()
        }
    }
}
