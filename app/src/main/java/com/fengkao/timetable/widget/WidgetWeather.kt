package com.fengkao.timetable.widget

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Widget 天气：与课程信息解耦的辅助模块（icon + 23°），15 分钟缓存；
 * 拉取失败静默隐藏，绝不阻塞主渲染。
 */
object WidgetWeather {

    data class Info(
        /** Open-Meteo weather_code（渲染器据此选点阵图标） */
        val code: Int,
        val temp: Int,
        val tempMin: Int? = null,
        val tempMax: Int? = null,
        /** 未来 2 小时每 15 分钟降水量（mm），最多 8 格 */
        val rain15m: List<Float> = emptyList(),
    )

    private const val PREFS = "widget_weather_cache"
    private const val KEY_JSON = "json"
    private const val KEY_TS = "ts"
    private const val FRESH_MS = 15 * 60 * 1000L
    private const val RETRY_COOLDOWN_MS = 2 * 60 * 1000L

    @Volatile private var memInfo: Info? = null
    @Volatile private var memLoaded = false
    @Volatile private var memTs = 0L
    @Volatile private var lastFailTs = 0L
    private val inFlight = AtomicBoolean(false)

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build()
    }

    fun cached(context: Context): Info? {
        if (memLoaded) return memInfo
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        memTs = sp.getLong(KEY_TS, 0L)
        val raw = sp.getString(KEY_JSON, null)
        memInfo = raw?.let { runCatching { fromJson(JSONObject(it)) }.getOrNull() }
        memLoaded = true
        return memInfo
    }

    fun isFresh(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val ts = if (memLoaded) memTs else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_TS, 0L).also { memTs = it }
        }
        val elapsed = nowMs - ts
        return ts > 0L && elapsed in 0L until FRESH_MS
    }

    private fun store(context: Context, info: Info) {
        val now = System.currentTimeMillis()
        memInfo = info
        memTs = now
        memLoaded = true
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_JSON, toJson(info).toString())
                .putLong(KEY_TS, now)
                .apply()
        }
    }

    /** 协程版后台拉取（带并发去重与失败冷却），供 Compose 与 WidgetUpdater 共用 */
    suspend fun refresh(context: Context, force: Boolean = false): Info? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && lastFailTs > 0L && (now - lastFailTs) in 0L until RETRY_COOLDOWN_MS) {
            return@withContext null
        }
        if (!inFlight.compareAndSet(false, true)) return@withContext null
        try {
            val fresh = fetch()
            if (fresh != null) {
                store(context.applicationContext, fresh)
                lastFailTs = 0L
            } else {
                lastFailTs = System.currentTimeMillis()
            }
            fresh
        } finally {
            inFlight.set(false)
        }
    }

    private fun toJson(i: Info) = JSONObject()
        .put("c", i.code)
        .put("t", i.temp)
        .apply {
            if (i.tempMin != null) put("tmin", i.tempMin)
            if (i.tempMax != null) put("tmax", i.tempMax)
            if (i.rain15m.isNotEmpty()) {
                put("r15", org.json.JSONArray(i.rain15m.map { it.toDouble() }))
            }
        }

    private fun fromJson(o: JSONObject): Info {
        val arr = o.optJSONArray("r15")
        val rain = buildList {
            if (arr != null) {
                for (idx in 0 until arr.length()) {
                    add(arr.optDouble(idx, 0.0).toFloat())
                }
            }
        }
        return Info(
            code = o.optInt("c", 3),
            temp = o.optInt("t", 0),
            tempMin = if (o.has("tmin")) o.optInt("tmin") else null,
            tempMax = if (o.has("tmax")) o.optInt("tmax") else null,
            rain15m = rain,
        )
    }

    private fun fetch(): Info? = runCatching {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=23.873&longitude=111.266" +
            "&current=temperature_2m,weather_code" +
            "&minutely_15=precipitation&forecast_minutely_15=8" +
            "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1" +
            "&timezone=Asia%2FShanghai"
        http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            val body = resp.body?.string() ?: return null
            val root = JSONObject(body)
            val cur = root.optJSONObject("current") ?: return null
            val temp = cur.optDouble("temperature_2m", Double.NaN)
            if (temp.isNaN()) return null

            val rainArr = root.optJSONObject("minutely_15")?.optJSONArray("precipitation")
            val rain = buildList {
                if (rainArr != null) {
                    for (i in 0 until minOf(8, rainArr.length())) {
                        val v = rainArr.optDouble(i, 0.0)
                        add(if (v.isNaN()) 0f else v.toFloat())
                    }
                }
            }

            val daily = root.optJSONObject("daily")
            val tMaxRaw = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, Double.NaN) ?: Double.NaN
            val tMinRaw = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, Double.NaN) ?: Double.NaN

            Info(
                code = cur.optInt("weather_code", 3),
                temp = kotlin.math.round(temp).toInt(),
                tempMin = if (tMinRaw.isNaN()) null else kotlin.math.round(tMinRaw).toInt(),
                tempMax = if (tMaxRaw.isNaN()) null else kotlin.math.round(tMaxRaw).toInt(),
                rain15m = rain,
            )
        }
    }.getOrNull()
}
