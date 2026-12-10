package com.fengkao.timetable.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.fengkao.timetable.R
import com.fengkao.timetable.widget.service.WidgetService
import kotlin.math.roundToInt
import java.time.LocalDate

/**
 * Nothing OS 点阵工业风桌面小组件渲染器：
 * - 深色对应深炭黑 #0D0D0F、浅色对应纯净白 #FFFFFF
 * - 核心指标使用 ROND=100 + wght=900 圆润加粗 Doto 点阵字体位图与单圆点时刻
 * - 14 格圆点时间标尺仅在「正在上课 / 即将上课 / 课间」等有进度可走的状态绘制
 * - 状态词为 Space Mono 全大写极小字，三级灰
 */
object WidgetRenderer {

    fun render(
        context: Context,
        medium: Boolean,
        snap: WidgetSnapshot,
        weather: WidgetWeather.Info?,
        widthDp: Int = 0,
        heightDp: Int = 0,
    ): RemoteViews {
        val views = RemoteViews(
            context.packageName,
            if (medium) R.layout.widget_next_class_medium else R.layout.widget_next_class_small,
        )
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            WidgetSizing.cardHeight(widthDp, heightDp, medium)?.let { height ->
                views.setViewLayoutHeight(R.id.widget_card, height.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
            }
        }
        val st = snap.status
        val emptyState = st.bigNumber.isNullOrBlank()
        val totalW = if (widthDp > 0) widthDp else if (medium) 330 else 172
        val leftSlotDp = if (medium) {
            ((totalW - 32) * 0.44f - 12f).roundToInt().coerceAtLeast(106)
        } else {
            (totalW - 32).coerceAtLeast(106)
        }

        // ---- 顶行：红点/静圈状态标识 + 等宽状态词 + 天气点阵图标 ----
        views.setImageViewBitmap(R.id.status_dot, statusDotBitmap(context, st.isLive))
        views.setTextViewText(R.id.status_label, st.label)
        views.setTextColor(R.id.status_label, context.color(R.color.w_text3))

        views.setViewVisibility(R.id.weather_icon, if (weather != null) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.weather_text, if (weather != null) View.VISIBLE else View.GONE)
        if (weather != null) {
            views.setImageViewBitmap(R.id.weather_icon, weatherDotBitmap(context, weather.code))
            views.setTextViewText(R.id.weather_text, "${weather.temp}°")
        }

        // ---- 主内容区：点阵倒计时/单点时刻 + 14 格进度标尺 + 课程名/教室 ----
        views.setViewVisibility(R.id.content_course, if (emptyState) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.content_empty, if (emptyState) View.VISIBLE else View.GONE)

        if (emptyState) {
            views.setImageViewBitmap(R.id.empty_moon, moonDotBitmap(context))
            views.setTextViewText(R.id.empty_title, st.title)
        } else {
            val big = st.bigNumber.orEmpty()
            views.setImageViewBitmap(
                R.id.big_clock_img,
                bigClockBitmap(
                    context = context,
                    text = big,
                    unit = st.unit,
                    isFullClock = st.isFullClock,
                    medium = medium,
                    maxWidthDp = leftSlotDp,
                    useDotFont = snap.useDotFont,
                ),
            )

            // 标尺仅在有进度可走的状态绘制；空态 / 明日预告 / 假期 / 未同步一律不画
            val rulerVisible = st.isLive && st.kind in setOf(
                WidgetStatus.Kind.COUNTDOWN,
                WidgetStatus.Kind.IN_CLASS,
                WidgetStatus.Kind.COURSE_GAP,
            )
            views.setViewVisibility(R.id.dot_ruler_img, if (rulerVisible) View.VISIBLE else View.GONE)
            if (rulerVisible) {
                views.setImageViewBitmap(
                    R.id.dot_ruler_img,
                    dotRulerBitmap(
                        context = context,
                        progress = st.dayProgress,
                        isLive = st.isLive,
                        widthDp = leftSlotDp,
                        useDotFont = snap.useDotFont,
                    ),
                )
            }

            val contentW = leftSlotDp * context.resources.displayMetrics.density
            val baseSp = if (medium) 14.5f else 15f
            val nameF = st.title
            val nameS = st.titleShort ?: st.title
            val (chosenName, chosenSp) = when {
                WidgetText.width(context, nameF, baseSp, true) <= contentW -> nameF to baseSp
                WidgetText.width(context, nameF, baseSp - 1.5f, true) <= contentW -> nameF to (baseSp - 1.5f)
                WidgetText.width(context, nameS, baseSp, true) <= contentW -> nameS to baseSp
                else -> WidgetText.ellipsize(context, nameF, baseSp - 1.5f, contentW, minChars = 4, bold = true) to (baseSp - 1.5f)
            }
            views.setTextViewText(R.id.course_name, chosenName)
            views.setTextViewTextSize(R.id.course_name, TypedValue.COMPLEX_UNIT_SP, chosenSp)

            val room = st.place.orEmpty()
            views.setViewVisibility(R.id.room_line, if (room.isBlank()) View.GONE else View.VISIBLE)
            if (room.isNotBlank()) views.setTextViewText(R.id.room_line, room)
        }

        // ---- 4×2 右栏：7 点周条 + 极小 W7；今日/明日精简列表 ----
        if (medium) {
            val useTomorrow = snap.today.isEmpty() || (st.kind == WidgetStatus.Kind.DAY_OVER && snap.tomorrow.isNotEmpty())
            val items = if (useTomorrow) snap.tomorrow else snap.today

            views.setImageViewBitmap(R.id.week_strip, weekStripBitmap(context, LocalDate.now().dayOfWeek.value - 1))
            val weekNo = parseWeekNo(snap.weekLabel)
            views.setViewVisibility(R.id.week_label, if (weekNo > 0) View.VISIBLE else View.GONE)
            if (weekNo > 0) views.setTextViewText(R.id.week_label, "W$weekNo")

            if (items.isEmpty()) {
                views.setViewVisibility(R.id.today_rows, View.GONE)
                views.setViewVisibility(R.id.today_empty, View.VISIBLE)
                views.setTextViewText(
                    R.id.today_empty,
                    if (st.kind == WidgetStatus.Kind.VACATION) "暂无课程安排" else "今天没有课程",
                )
            } else {
                views.setViewVisibility(R.id.today_rows, View.VISIBLE)
                views.setViewVisibility(R.id.today_empty, View.GONE)
                bindCourseList(context, views, items, st, useTomorrow, totalW)
            }
        }

        views.setOnClickPendingIntent(android.R.id.background, WidgetClicks.openApp(context))
        st.courseKey?.let {
            views.setOnClickPendingIntent(R.id.course_name, WidgetClicks.openCourse(context, it))
        }
        return views
    }

    private fun bindCourseList(
        context: Context,
        views: RemoteViews,
        items: List<WidgetCourse>,
        st: WidgetStatus,
        useTomorrow: Boolean,
        totalWidthDp: Int,
    ) {
        val shown = windowAround(items, maxRows = 4)
        val allDone = !useTomorrow && st.kind == WidgetStatus.Kind.DAY_OVER
        val highlightKey = if (!useTomorrow && !allDone) st.courseKey else null
        val rightColPx = ((totalWidthDp - 32) * 0.56f - 6f).coerceAtLeast(110f) * context.resources.displayMetrics.density
        val nameAvail = (rightColPx - dp(context, 62)).coerceAtLeast(dp(context, 48))

        for (i in 0 until 4) {
            val rowId = ROW_IDS[i]
            val c = shown.getOrNull(i)
            if (c == null) {
                views.setViewVisibility(rowId, View.GONE)
                continue
            }
            views.setViewVisibility(rowId, View.VISIBLE)
            val highlighted = c.key == highlightKey
            val finished = allDone || (!highlighted && c.state == WidgetCourse.PAST)

            val markerKind = when {
                highlighted -> MarkerKind.ACTIVE
                finished -> MarkerKind.PAST
                else -> MarkerKind.FUTURE
            }
            views.setImageViewBitmap(DOT_IDS[i], rowMarkerBitmap(context, markerKind))
            views.setTextViewText(TIME_IDS[i], c.start.toString())

            var nameText = c.name
            var nameSp = 12f
            if (WidgetText.width(context, nameText, nameSp) > nameAvail) {
                val short = c.nameShort
                nameText = if (WidgetText.width(context, short, nameSp) <= nameAvail) short
                else WidgetText.ellipsize(context, nameText, 11f, nameAvail, minChars = 4)
                if (WidgetText.width(context, nameText, nameSp) > nameAvail) nameSp = 11f
            }
            views.setTextViewText(NAME_IDS[i], nameText)
            views.setTextViewTextSize(NAME_IDS[i], TypedValue.COMPLEX_UNIT_SP, nameSp)

            val nameColor = when {
                finished -> context.color(R.color.w_text3)
                else -> context.color(R.color.w_text)
            }
            val timeColor = when {
                finished -> context.color(R.color.w_text3)
                highlighted -> context.color(R.color.w_text)
                else -> context.color(R.color.w_text2)
            }
            views.setTextColor(NAME_IDS[i], nameColor)
            views.setTextColor(TIME_IDS[i], timeColor)
            views.setOnClickPendingIntent(rowId, WidgetClicks.openCourse(context, c.key))
        }
    }

    private fun windowAround(items: List<WidgetCourse>, maxRows: Int): List<WidgetCourse> {
        if (items.size <= maxRows) return items
        val focus = items.indexOfFirst { it.state != WidgetCourse.PAST }
            .let { if (it < 0) items.size - 1 else it }
        val start = (focus - 1).coerceIn(0, items.size - maxRows)
        return items.subList(start, start + maxRows)
    }

    private val bitmapCache = android.util.LruCache<String, Bitmap>(32)

    private inline fun cachedBitmap(context: Context, key: String, build: () -> Bitmap): Bitmap {
        val fullKey = "${key}_${context.resources.displayMetrics.densityDpi}_${context.color(R.color.w_text)}"
        bitmapCache.get(fullKey)?.let { return it }
        return build().also { bitmapCache.put(fullKey, it) }
    }

    fun statusDotBitmap(context: Context, isLive: Boolean): Bitmap =
        cachedBitmap(context, "dot_$isLive") {
            val px = dp(context, 7).roundToInt().coerceAtLeast(10)
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val center = px / 2f
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            if (isLive) {
                p.style = Paint.Style.FILL
                p.color = context.color(R.color.w_nothing_red)
                canvas.drawCircle(center, center, px * 0.44f, p)
            } else {
                val stroke = px * 0.22f
                p.style = Paint.Style.STROKE
                p.strokeWidth = stroke
                p.color = context.color(R.color.w_text3)
                canvas.drawCircle(center, center, px * 0.44f - stroke / 2f, p)
            }
            bmp
        }

    private enum class MarkerKind { ACTIVE, PAST, FUTURE }

    private fun rowMarkerBitmap(context: Context, kind: MarkerKind): Bitmap =
        cachedBitmap(context, "marker_${kind.ordinal}") {
            val px = dp(context, 12).roundToInt().coerceAtLeast(14)
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val c = px / 2f
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            when (kind) {
                MarkerKind.ACTIVE -> {
                    p.style = Paint.Style.FILL
                    p.color = context.color(R.color.w_nothing_red)
                    canvas.drawCircle(c, c, px * 0.30f, p)
                }
                MarkerKind.PAST -> {
                    p.style = Paint.Style.FILL
                    p.color = context.color(R.color.w_dot_off)
                    canvas.drawCircle(c, c, px * 0.26f, p)
                }
                MarkerKind.FUTURE -> {
                    val sw = px * 0.12f
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = sw
                    p.color = context.color(R.color.w_text3)
                    canvas.drawCircle(c, c, px * 0.26f, p)
                }
            }
            bmp
        }

    private fun weatherDotBitmap(context: Context, code: Int): Bitmap {
        val isRain = code in 51..67 || code in 80..99
        val isClear = code == 0 || code == 1
        val kindKey = when {
            isClear -> "clear"
            isRain -> "rain"
            else -> "cloud"
        }
        return cachedBitmap(context, "wx_$kindKey") {
            val px = dp(context, 13).roundToInt().coerceAtLeast(18)
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val unit = px / 7f
            val r = unit * 0.42f
            val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.w_text2) }
            val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.w_nothing_red) }

            fun dot(gx: Float, gy: Float, paint: Paint = inkPaint) {
                canvas.drawCircle((gx + 0.5f) * unit, (gy + 0.5f) * unit, r, paint)
            }

            if (isClear) {
                dot(3f, 3f); dot(3f, 0.7f); dot(3f, 5.3f); dot(0.7f, 3f); dot(5.3f, 3f)
                dot(1.4f, 1.4f); dot(4.6f, 1.4f); dot(1.4f, 4.6f); dot(4.6f, 4.6f)
            } else {
                dot(2f, 1.8f); dot(3f, 1.2f); dot(4f, 1.8f)
                dot(1f, 3f); dot(2f, 3f); dot(3f, 3f); dot(4f, 3f); dot(5f, 3f)
                if (isRain) {
                    dot(1.8f, 5f, redPaint)
                    dot(3.4f, 5.7f, redPaint)
                    dot(4.8f, 4.8f, redPaint)
                }
            }
            bmp
        }
    }

    /**
     * 绘制圆润加粗 Doto 点阵大数字（ROND=100, wght=800）或「HH · mm」单圆点时刻，
     * 并紧贴右下角绘制 Space Mono 单位（MIN）。
     */
    private fun bigClockBitmap(
        context: Context,
        text: String,
        unit: String?,
        isFullClock: Boolean,
        medium: Boolean,
        maxWidthDp: Int,
        useDotFont: Boolean = true,
    ): Bitmap {
        val d = context.resources.displayMetrics.density
        val hDp = if (medium) 46 else 48
        val wPx = (maxWidthDp * d).roundToInt().coerceAtLeast(120)
        val hPx = (hDp * d).roundToInt().coerceAtLeast(60)
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val dotoTypeface = if (useDotFont) cachedDotoTypeface(context) else cachedBarlowTypeface(context)
        val monoTypeface = if (useDotFont) cachedMonoTypeface(context) else cachedPlexMonoTypeface(context)

        val textColor = context.color(R.color.w_text)
        val unitColor = context.color(R.color.w_text3)

        val dotoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dotoTypeface
            color = textColor
            letterSpacing = if (useDotFont) -0.05f else -0.025f
            fontFeatureSettings = "tnum"
            if (useDotFont) {
                fontVariationSettings = "'ROND' 100, 'wght' 900"
            }
        }
        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = monoTypeface
            color = unitColor
            textSize = (if (medium) 9.5f else 10f) * d
            letterSpacing = 0.08f
        }

        if (isFullClock && ":" in text) {
            var sizeSp = if (medium) 32f else 34f
            dotoPaint.textSize = sizeSp * d
            if (useDotFont) {
                val parts = text.split(":", limit = 2)
                val dotGap = 4f * d
                val dotDia = 5f * d
                while (dotoPaint.measureText(parts[0]) + dotoPaint.measureText(parts[1]) + dotGap * 2 + dotDia > wPx - 2f * d && sizeSp > 22f) {
                    sizeSp -= 2f
                    dotoPaint.textSize = sizeSp * d
                }
                val fm = dotoPaint.fontMetrics
                val baseline = (hPx - (fm.ascent + fm.descent)) / 2f
                val leftW = dotoPaint.measureText(parts[0])
                canvas.drawText(parts[0], 0f, baseline, dotoPaint)

                val dotCx = leftW + dotGap + dotDia / 2f
                val dotCy = baseline + fm.ascent * 0.42f
                canvas.drawCircle(dotCx, dotCy, dotDia / 2f, dotoPaint)

                canvas.drawText(parts[1], leftW + dotGap * 2 + dotDia, baseline, dotoPaint)
            } else {
                while (dotoPaint.measureText(text) > wPx - 2f * d && sizeSp > 22f) {
                    sizeSp -= 2f
                    dotoPaint.textSize = sizeSp * d
                }
                val fm = dotoPaint.fontMetrics
                val baseline = (hPx - (fm.ascent + fm.descent)) / 2f
                canvas.drawText(text, 0f, baseline, dotoPaint)
            }
        } else {
            val unitW = if (!unit.isNullOrBlank()) unitPaint.measureText(unit) + 5f * d else 0f
            var sizeSp = when {
                text.length <= 2 -> if (medium) 40f else 42f
                else -> if (medium) 32f else 34f
            }
            dotoPaint.textSize = sizeSp * d
            while (dotoPaint.measureText(text) + unitW > wPx - 2f * d && sizeSp > 24f) {
                sizeSp -= 2f
                dotoPaint.textSize = sizeSp * d
            }
            val fm = dotoPaint.fontMetrics
            val baseline = (hPx - (fm.ascent + fm.descent)) / 2f
            val numW = dotoPaint.measureText(text)
            canvas.drawText(text, 0f, baseline, dotoPaint)
            if (!unit.isNullOrBlank()) {
                canvas.drawText(unit, numW + 4f * d, baseline, unitPaint)
            }
        }
        return bmp
    }

    private fun dotRulerBitmap(
        context: Context,
        progress: Int,
        isLive: Boolean,
        widthDp: Int,
        useDotFont: Boolean = true,
    ): Bitmap {
        val d = context.resources.displayMetrics.density
        val wPx = (widthDp * d).roundToInt().coerceAtLeast(100)
        val hPx = (7f * d).roundToInt().coerceAtLeast(10)
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val count = 14
        val pastColor = context.color(R.color.w_dot_past)
        val redColor = context.color(R.color.w_nothing_red)
        val offColor = context.color(R.color.w_dot_off)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val allDone = progress >= 100
        val nowIdx = when {
            allDone -> count
            !isLive -> -1
            else -> ((progress.coerceIn(0, 99) / 100f) * (count - 1)).roundToInt().coerceIn(0, count - 1)
        }

        if (!useDotFont) {
            val gap = 4f * d
            val segW = (wPx - gap * (count - 1)) / count.toFloat()
            val slotH = 4f * d
            val top = (hPx - slotH) / 2f
            val r = 1.5f * d
            for (i in 0 until count) {
                val left = i * (segW + gap)
                paint.color = when {
                    i < nowIdx -> pastColor
                    i == nowIdx -> redColor
                    else -> offColor
                }
                canvas.drawRoundRect(left, top, left + segW, top + slotH, r, r, paint)
            }
        } else {
            val rNormal = 2.3f * d
            val rActive = 3.1f * d
            val pad = rActive + 0.5f * d
            val step = (wPx - pad * 2f) / (count - 1).toFloat()
            val cy = hPx / 2f

            for (i in 0 until count) {
                val cx = pad + i * step
                when {
                    i < nowIdx -> {
                        paint.color = pastColor
                        canvas.drawCircle(cx, cy, rNormal, paint)
                    }
                    i == nowIdx -> {
                        paint.color = redColor
                        canvas.drawCircle(cx, cy, rActive, paint)
                    }
                    else -> {
                        paint.color = offColor
                        canvas.drawCircle(cx, cy, rNormal, paint)
                    }
                }
            }
        }
        return bmp
    }

    // ------------------------------------------------------------ 点阵图标

    private val MOON_GRID = listOf(
        "..####.",
        ".####..",
        ".###...",
        ".###...",
        ".###...",
        ".####..",
        "..####.",
    )

    internal fun gridBitmap(context: Context, grid: List<String>, sizeDp: Int, color: Int): Bitmap {
        val px = dp(context, sizeDp).roundToInt().coerceAtLeast(16)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val unit = px / 7f
        val r = unit * 0.36f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        grid.forEachIndexed { gy, row ->
            row.forEachIndexed { gx, c ->
                if (c == '#') canvas.drawCircle((gx + 0.5f) * unit, (gy + 0.5f) * unit, r, paint)
            }
        }
        return bmp
    }

    /** 空态点阵月亮（三级灰） */
    fun moonDotBitmap(context: Context): Bitmap =
        cachedBitmap(context, "moon") { gridBitmap(context, MOON_GRID, 18, context.color(R.color.w_text3)) }

    private val WATER_GRID = listOf(
        "...#...",
        "..###..",
        "..###..",
        ".#####.",
        "#######",
        "#######",
        ".#####.",
    )
    private val SHOWER_GRID = listOf(
        "#######",
        "#######",
        "..#.#..",
        "..#.#..",
        ".#.#.#.",
        ".#.#.#.",
        ".......",
    )
    private val SLIDERS_GRID = listOf(
        ".......",
        ".##....",
        ".......",
        "#######",
        ".......",
        "....##.",
        ".......",
    )

    /** 服务组件身份点阵图标（水滴 / 花洒）；失效/未绑定时压成三级灰 */
    fun serviceDotIconBitmap(context: Context, service: WidgetService, dim: Boolean): Bitmap =
        cachedBitmap(context, "svc_${service.name}_$dim") {
            val grid = if (service == WidgetService.SHOWER) SHOWER_GRID else WATER_GRID
            val color = context.color(if (dim) R.color.w_text3 else R.color.w_text)
            gridBitmap(context, grid, 16, color)
        }

    /** 服务组件顶行滑杆（设置）点阵图标 */
    fun slidersBitmap(context: Context): Bitmap =
        cachedBitmap(context, "sliders") { gridBitmap(context, SLIDERS_GRID, 13, context.color(R.color.w_text3)) }

    /** 7 点周条：今天实心主墨色，其余为关闭灰点 */
    private fun weekStripBitmap(context: Context, todayIdx: Int): Bitmap =
        cachedBitmap(context, "week_$todayIdx") {
            val d = context.resources.displayMetrics.density
            val gap = 15f * d
            val wPx = (7 * gap + 6f * d).roundToInt()
            val hPx = (13f * d).roundToInt()
            val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val todayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.w_text) }
            val offPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.w_dot_off) }
            val rToday = 2.6f * d
            val rOff = 2.2f * d
            val cy = hPx / 2f
            for (i in 0 until 7) {
                val cx = 3f * d + rToday + i * gap
                if (i == todayIdx) {
                    canvas.drawCircle(cx, cy, rToday, todayPaint)
                } else {
                    canvas.drawCircle(cx, cy, rOff, offPaint)
                }
            }
            bmp
        }

    private val WEEK_NO_RE = Regex("第(\\d+)周")
    private val SANS_BOLD: Typeface by lazy { Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    @Volatile private var cachedDoto: Typeface? = null
    @Volatile private var cachedBarlow: Typeface? = null
    @Volatile private var cachedMono: Typeface? = null
    @Volatile private var cachedPlexMono: Typeface? = null

    private fun cachedDotoTypeface(context: Context): Typeface = cachedDoto ?: run {
        (runCatching { ResourcesCompat.getFont(context, R.font.doto_bold) }.getOrNull() ?: SANS_BOLD)
            .also { cachedDoto = it }
    }

    private fun cachedBarlowTypeface(context: Context): Typeface = cachedBarlow ?: run {
        (runCatching { ResourcesCompat.getFont(context, R.font.barlow_bold) }.getOrNull() ?: SANS_BOLD)
            .also { cachedBarlow = it }
    }

    private fun cachedMonoTypeface(context: Context): Typeface = cachedMono ?: run {
        (runCatching { ResourcesCompat.getFont(context, R.font.space_mono_bold) }.getOrNull()
            ?: Typeface.create(Typeface.MONOSPACE, Typeface.BOLD))
            .also { cachedMono = it }
    }

    private fun cachedPlexMonoTypeface(context: Context): Typeface = cachedPlexMono ?: run {
        (runCatching { ResourcesCompat.getFont(context, R.font.plex_mono_medium) }.getOrNull()
            ?: cachedMonoTypeface(context))
            .also { cachedPlexMono = it }
    }

    private fun parseWeekNo(weekLabel: String): Int =
        WEEK_NO_RE.find(weekLabel)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

    private val ROW_IDS = intArrayOf(R.id.today_row1, R.id.today_row2, R.id.today_row3, R.id.today_row4)
    private val DOT_IDS = intArrayOf(R.id.row_dot1, R.id.row_dot2, R.id.row_dot3, R.id.row_dot4)
    private val TIME_IDS = intArrayOf(R.id.row_time1, R.id.row_time2, R.id.row_time3, R.id.row_time4)
    private val NAME_IDS = intArrayOf(R.id.row_name1, R.id.row_name2, R.id.row_name3, R.id.row_name4)

    private fun Context.color(id: Int): Int = ContextCompat.getColor(this, id)
    private fun dp(context: Context, v: Int): Float = v * context.resources.displayMetrics.density
}
