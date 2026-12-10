package com.fengkao.timetable.widget

import android.content.Context
import android.graphics.Typeface
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.fengkao.timetable.R

/**
 * 文本预处理与测量：
 * - 课名清洗（去括号备注）；简称仅使用用户自定义，无内置词典
 * - 测量驱动的阶梯降级（sp→px、fitChars 保底截断）
 * - 测量用 typeface 与布局一致：课名/行名为 sans-serif-medium（+bold），
 *   行内时间/教室行/状态词为 Space Mono Bold，避免字号降级与截断偏差
 */
object WidgetText {

    private val cleanNameRe = Regex("[（(【\\[][^（）()【】\\[\\]]*[）)\\]]")
    private val parensRe = Regex("[（(][^()（）]*[)）]")
    private val sepRe = Regex("[\\s\\-—–]")
    private val teachBuildRe = Regex("第?(\\d+)号?教学楼")
    private val buildingRe = Regex("楼(?=[A-Za-z0-9])")
    private val blockRe = Regex("栋(?=[A-Za-z0-9])")
    private val gymFloorRe = Regex("风雨球馆(\\d+)楼")
    private val gymMainRe = Regex("体育馆主馆")
    private val labEndRe = Regex("实训室$")
    private val fieldRe = Regex("^(运动场|室外田径场|田径场)")

    @Volatile private var cachedMonoTypeface: Typeface? = null
    private val sansMediumBold: Typeface by lazy { Typeface.create("sans-serif-medium", Typeface.BOLD) }
    private val sansMediumNormal: Typeface by lazy { Typeface.create("sans-serif-medium", Typeface.NORMAL) }

    /** 课名清洗：去掉括号内的教学班/教师/语种/班次备注 */
    fun cleanName(raw: String): String {
        val s = cleanNameRe.replace(raw, "").trim()
        return s.ifBlank { raw.trim() }
    }

    /** 课名显示：用户自定义简称 > 清洗后全称（内置缩写词典已按需求移除） */
    fun shortName(cleaned: String, overrides: Map<String, String> = emptyMap()): String =
        overrides[cleaned] ?: cleaned

    /** 教室缩写（全称保留在 App 内，点击可看） */
    fun abbrRoom(raw: String): String {
        var s = raw.replace('（', '(').replace('）', ')').replace('　', ' ')
        s = parensRe.replace(s, "")
        s = sepRe.replace(s, "")
        s = teachBuildRe.replace(s, "$1教")
        s = buildingRe.replace(s, "")
        s = blockRe.replace(s, "")
        s = gymFloorRe.replace(s, "球馆$1F")
        s = gymMainRe.replace(s, "体育馆")
        s = labEndRe.replace(s, "实训")
        s = fieldRe.replace(s, "操场")
        return s.trim().ifBlank { raw.trim() }
    }

    // ------------------------------------------------------------ 测量

    private fun monoTypeface(context: Context): Typeface {
        cachedMonoTypeface?.let { return it }
        val tf = runCatching { ResourcesCompat.getFont(context, R.font.space_mono_bold) }
            .getOrNull() ?: Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        cachedMonoTypeface = tf
        return tf
    }

    private val scratchPaint = ThreadLocal.withInitial { TextPaint(TextPaint.ANTI_ALIAS_FLAG) }

    private fun paint(context: Context, sp: Float, bold: Boolean, mono: Boolean = false): TextPaint =
        scratchPaint.get()!!.apply {
            textSize = sp * context.resources.displayMetrics.scaledDensity
            typeface = when {
                mono -> monoTypeface(context)
                bold -> sansMediumBold
                else -> sansMediumNormal
            }
        }

    fun width(context: Context, text: String, sp: Float, bold: Boolean = false, mono: Boolean = false): Float =
        paint(context, sp, bold, mono).measureText(text)

    /** 在 maxPx 内截断为「前 n 字 + …」，且保底不少于 minChars 个字符 */
    fun ellipsize(
        context: Context,
        text: String,
        sp: Float,
        maxPx: Float,
        minChars: Int = 4,
        bold: Boolean = false,
        mono: Boolean = false,
    ): String {
        val p = paint(context, sp, bold, mono)
        if (p.measureText(text) <= maxPx) return text
        val cut = android.text.TextUtils.ellipsize(text, p, maxPx, android.text.TextUtils.TruncateAt.END).toString()
        return if (cut.length >= minChars) cut else text.take(minChars) + "…"
    }
}
