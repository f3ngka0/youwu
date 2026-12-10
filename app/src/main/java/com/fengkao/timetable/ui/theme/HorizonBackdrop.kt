package com.fengkao.timetable.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val BAYER_4X4 = arrayOf(
    intArrayOf(0, 8, 2, 10),
    intArrayOf(12, 4, 14, 6),
    intArrayOf(3, 11, 1, 9),
    intArrayOf(15, 7, 13, 5),
)

/** 确定性 2D 哈希（0f..1f） */
internal fun horizonHash(col: Int, row: Int): Float {
    val n = sin(col * 12.9898f + row * 78.233f) * 43758.5453f
    return n - floor(n)
}

private fun smoothstepVal(a: Float, b: Float, x: Float): Float {
    val d = (b - a).takeIf { abs(it) > 1e-6f } ?: 1f
    val t = ((x - a) / d).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpArgb(a: Int, b: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    val ar = (a ushr 16) and 0xFF
    val ag = (a ushr 8) and 0xFF
    val ab = a and 0xFF
    val br = (b ushr 16) and 0xFF
    val bg = (b ushr 8) and 0xFF
    val bb = b and 0xFF
    val r = (ar + (br - ar) * k + 0.5f).toInt()
    val g = (ag + (bg - ag) * k + 0.5f).toInt()
    val bl = (ab + (bb - ab) * k + 0.5f).toInt()
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
}

/**
 * 裸露文字安全区衰减系数：
 * - 顶部 0..28%（顶栏 + 首页 Hero 大字 + 课表周栏）大幅压低纹理干扰
 * - 左侧时间轴 0..56dp 柔和衰减
 */
private fun textSafeFade(xn: Float, yn: Float, xPx: Float, density: Float): Float {
    val topCalm = 0.08f + 0.92f * smoothstepVal(0.18f, 0.38f, yn)
    val leftCalm = 0.25f + 0.75f * smoothstepVal(24f * density, 60f * density, xPx)
    val bottomCalm = 1f - 0.55f * smoothstepVal(0.84f, 0.97f, yn)
    return min(topCalm, leftCalm) * bottomCalm
}

/**
 * 4 槽位 LRU 轻量缓存：切换页面/尺寸瞬间命中，重渲染一律在后台线程执行，零主线程卡顿
 */
internal object HorizonBitmapCache {
    private const val MAX_ENTRIES = 4

    private data class CacheKey(
        val widthBucket: Int,
        val heightBucket: Int,
        val theme: BackdropTheme,
        val isDark: Boolean,
        val showTexture: Boolean,
        val densityBucket: Int,
        val customImagePath: String,
    )

    data class CacheEntry(
        val image: ImageBitmap,
        val lumaProfile: BackdropLumaProfile,
    )

    private val lru = object : LinkedHashMap<CacheKey, CacheEntry>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, CacheEntry>?): Boolean =
            size > MAX_ENTRIES
    }

    private fun keyOf(
        widthPx: Int,
        heightPx: Int,
        theme: BackdropTheme,
        isDark: Boolean,
        showTexture: Boolean,
        density: Float,
        customImagePath: String,
    ) = CacheKey(
        widthBucket = (widthPx + 15) / 16,
        heightBucket = (heightPx + 15) / 16,
        theme = theme,
        isDark = isDark,
        showTexture = showTexture,
        densityBucket = (density * 100f).roundToInt(),
        customImagePath = customImagePath,
    )

    @Synchronized
    fun getCached(
        widthPx: Int,
        heightPx: Int,
        theme: BackdropTheme,
        isDark: Boolean,
        showTexture: Boolean,
        density: Float,
        customImagePath: String = "",
    ): CacheEntry? = lru[keyOf(widthPx, heightPx, theme, isDark, showTexture, density, customImagePath)]

    fun getOrRender(
        widthPx: Int,
        heightPx: Int,
        theme: BackdropTheme,
        isDark: Boolean,
        showTexture: Boolean,
        density: Float,
        customImagePath: String = "",
    ): CacheEntry {
        val key = keyOf(widthPx, heightPx, theme, isDark, showTexture, density, customImagePath)
        synchronized(this) { lru[key]?.let { return it } }

        val customBmp = if (customImagePath.isNotBlank()) {
            renderCustomImageBitmap(widthPx, heightPx, customImagePath, isDark)
        } else null
        val bmp = customBmp ?: renderThemeBitmap(widthPx, heightPx, theme, isDark, showTexture, density)
        val usedCustom = if (customBmp != null) customImagePath else ""
        val lumaProfile = extractLumaProfile(bmp, theme, isDark, showTexture, usedCustom, customImagePath)
        val entry = CacheEntry(bmp.asImageBitmap(), lumaProfile)
        synchronized(this) { lru[key] = entry }
        return entry
    }

    /** 检查是否已经命中缓存 */
    fun hasCached(
        widthPx: Int,
        heightPx: Int,
        theme: BackdropTheme,
        isDark: Boolean,
        showTexture: Boolean,
        density: Float,
        customImagePath: String = "",
    ): Boolean = getCached(widthPx, heightPx, theme, isDark, showTexture, density, customImagePath) != null

    private fun extractLumaProfile(
        bmp: Bitmap,
        theme: BackdropTheme,
        isDark: Boolean,
        showTexture: Boolean,
        customImagePath: String = "",
        requestedCustomPath: String = customImagePath,
    ): BackdropLumaProfile {
        val w = bmp.width.coerceAtLeast(1)
        val h = bmp.height.coerceAtLeast(1)
        val bins = FloatArray(64)
        val xsLeft = intArrayOf(
            (w * 0.045f).toInt().coerceIn(0, w - 1),
            (w * 0.075f).toInt().coerceIn(0, w - 1),
            (w * 0.105f).toInt().coerceIn(0, w - 1),
        )
        for (i in bins.indices) {
            val y = ((i + 0.5f) / bins.size * h).toInt().coerceIn(0, h - 1)
            var sum = 0f
            for (x in xsLeft) sum += pixelLuma(bmp.getPixel(x, y))
            bins[i] = sum / xsLeft.size
        }
        val ysHeader = intArrayOf(
            (h * 0.08f).toInt().coerceIn(0, h - 1),
            (h * 0.13f).toInt().coerceIn(0, h - 1),
            (h * 0.18f).toInt().coerceIn(0, h - 1),
        )
        var headerSum = 0f
        var count = 0
        for (y in ysHeader) {
            for (s in 1..4) {
                val x = (w * (0.14f + s * 0.18f)).toInt().coerceIn(0, w - 1)
                headerSum += pixelLuma(bmp.getPixel(x, y))
                count++
            }
        }
        return BackdropLumaProfile(
            theme = theme,
            isDark = isDark,
            showTexture = showTexture,
            leftAxisBins = bins,
            headerLuma = if (count > 0) headerSum / count else if (isDark) 0.1f else 0.9f,
            customImagePath = customImagePath,
            requestedCustomPath = requestedCustomPath,
        )
    }

    private fun pixelLuma(argb: Int): Float {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    private fun renderCustomImageBitmap(widthPx: Int, heightPx: Int, path: String, isDark: Boolean): Bitmap? {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val w = max(1, widthPx)
            val h = max(1, heightPx)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while ((bounds.outWidth / (sample * 2)) >= w && (bounds.outHeight / (sample * 2)) >= h) {
                sample *= 2
            }
            val src = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return null
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val scale = max(w.toFloat() / src.width, h.toFloat() / src.height)
            val drawW = src.width * scale
            val drawH = src.height * scale
            val left = (w - drawW) * 0.5f
            val top = (h - drawH) * 0.5f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(src, null, RectF(left, top, left + drawW, top + drawH), paint)
            src.recycle()
            // 保护层：轻柔压低极端高光并给顶部状态栏/Hero区留出清晰可读的暗/浅遮罩
            val veilPaint = Paint().apply {
                shader = if (isDark) {
                    LinearGradient(
                        0f, 0f, 0f, h.toFloat(),
                        intArrayOf(0x62000000, 0x26000000, 0x1E000000, 0x48000000),
                        floatArrayOf(0f, 0.28f, 0.72f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                } else {
                    LinearGradient(
                        0f, 0f, 0f, h.toFloat(),
                        intArrayOf(0x36FFFFFF, 0x14FFFFFF, 0x10000000, 0x24000000),
                        floatArrayOf(0f, 0.28f, 0.75f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), veilPaint)
            out
        }.getOrNull()
    }

    private fun renderThemeBitmap(
        widthPx: Int,
        heightPx: Int,
        theme: BackdropTheme,
        isDark: Boolean,
        showTexture: Boolean,
        density: Float,
    ): Bitmap {
        // 统一以 0.5x 渲染再交由 GPU drawImage 缩放：省 75% 内存与 4x CPU 绘圆开销，肉眼观感保持一致
        val scale = 0.5f
        val rw = max(1, (widthPx * scale).roundToInt())
        val rh = max(1, (heightPx * scale).roundToInt())
        val rDensity = (density * scale).coerceAtLeast(0.5f)
        return when (theme) {
            BackdropTheme.StardustRim -> renderStardustRim(rw, rh, showTexture, rDensity)
            BackdropTheme.SwissInstrument -> renderSwissInstrument(rw, rh, isDark, showTexture, rDensity)
            BackdropTheme.NothingDark -> renderNothingDark(rw, rh, showTexture, rDensity)
            BackdropTheme.NothingLight -> renderNothingLight(rw, rh, isDark, showTexture, rDensity)
            BackdropTheme.LucentMist -> renderLucentMist(rw, rh, isDark, showTexture)
            BackdropTheme.GraphitePlate -> renderGraphitePlate(rw, rh, showTexture, rDensity)
            BackdropTheme.NightHalftone -> renderNightHalftone(rw, rh, showTexture, rDensity)
            BackdropTheme.HalftoneForest -> renderHalftoneForest(rw, rh, isDark, showTexture, rDensity)
            BackdropTheme.DotScreen -> renderDotScreen(rw, rh, isDark, showTexture, rDensity)
            BackdropTheme.HalftoneCyan -> renderHalftoneCyan(rw, rh, isDark, showTexture, rDensity)
            BackdropTheme.RisoHalftone -> renderRisoHalftone(rw, rh, isDark, showTexture, rDensity)
        }
    }

    // --------------------------------------------------------- 1. Stardust Rim（保留标杆质感，外提 yn 循环常量 + 零冗余放大）
    private fun renderStardustRim(w: Int, h: Int, showTexture: Boolean, density: Float): Bitmap {
        val voidBlack = 0xFF06070A.toInt()
        if (!showTexture) {
            val bitmap = Bitmap.createBitmap(max(4, w / 4), max(4, h / 4), Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawColor(voidBlack)
            return bitmap
        }

        val rw = max(180, min(w, 360))
        val rh = max(320, (h.toFloat() * rw / w).roundToInt())
        val pixels = IntArray(rw * rh)
        val invW = 1f / rw
        val invH = 1f / rh

        val iceBlue = 0xFF5A92D6.toInt()
        val frostBlue = 0xFFB8D6FA.toInt()
        val emberRed = 0xFFB83E1E.toInt()
        val warmGold = 0xFFE07642.toInt()
        val softCream = 0xFFFFDFC2.toInt()

        // 预计算只依赖 x 的曲线与安全区，省掉内层循环 60%+ 超越函数运算
        val curveBotYArr = FloatArray(rw)
        val botMaskArr = FloatArray(rw)
        val leftFadeArr = FloatArray(rw)
        val leftLo = 32f * density
        val leftHi = 68f * density
        val topLo = 92f * density
        val topHi = 180f * density
        for (x in 0 until rw) {
            val xn = x * invW
            curveBotYArr[x] = 0.86f - 0.24f * xn + sin(xn * 6.5f) * 0.025f
            botMaskArr[x] = smoothstepVal(0.05f, 0.75f, xn)
            leftFadeArr[x] = 0.22f + 0.78f * smoothstepVal(leftLo, leftHi, x * w * invW)
        }

        for (y in 0 until rh) {
            val yn = y * invH
            val topCalm = 0.42f + 0.58f * smoothstepVal(0.18f, 0.40f, yn)
            val curveTopX = 0.88f - 0.32f * smoothstepVal(0.05f, 0.42f, yn) + sin(yn * 16f) * 0.04f
            val blueTopWeight = (1f - smoothstepVal(0.28f, 0.48f, yn)) * topCalm
            val curveMidX = 0.32f + 0.45f * sin((yn - 0.22f) * 4.6f) + 0.14f * cos(yn * 9.5f)
            val emberMask = smoothstepVal(0.18f, 0.34f, yn) * (1f - smoothstepVal(0.84f, 0.96f, yn))
            val topFade = 0.24f + 0.76f * smoothstepVal(topLo, topHi, y * h * invH)
            val rowOff = y * rw
            val yHashTerm = y * 11 + 5

            for (x in 0 until rw) {
                val xn = x * invW
                val dTop = xn - curveTopX
                val blueRim = if (blueTopWeight > 0.001f) exp(-(dTop * dTop) / 0.008f) * blueTopWeight else 0f

                val dMid = xn - curveMidX
                val dMid2 = dMid * dMid
                val midGlow = if (emberMask > 0.001f) {
                    if (dMid > 0f) exp(-dMid2 / 0.025f) else exp(-dMid2 / 0.0022f)
                } else 0f
                val emberIntensity = midGlow * emberMask
                val hotEdge = if (emberMask > 0.001f) exp(-dMid2 / 0.0007f) * emberMask else 0f

                val dBot = yn - curveBotYArr[x]
                val botRim = exp(-(dBot * dBot) / 0.0025f) * botMaskArr[x]

                val safe = min(leftFadeArr[x], topFade)
                val totalEnergy = max(blueRim, max(emberIntensity, botRim)) * (0.36f + 0.64f * safe)
                val dustHash = horizonHash(x * 7 + 13, yHashTerm)
                val baseGlow = totalEnergy * 0.18f

                var finalCol = voidBlack
                val pAppear = (totalEnergy * 0.90f + 0.010f)
                if (dustHash < pAppear) {
                    val sparkColor = when {
                        hotEdge > 0.45f || botRim > 0.55f -> lerpArgb(warmGold, softCream, (hotEdge * 0.62f + botRim * 0.62f).coerceIn(0f, 0.72f))
                        blueRim > emberIntensity -> lerpArgb(iceBlue, frostBlue, (blueRim * 0.28f).coerceIn(0f, 0.35f))
                        else -> lerpArgb(emberRed, warmGold, (midGlow * 0.80f).coerceIn(0f, 0.85f))
                    }
                    val dotFactor = (0.28f + 0.52f * totalEnergy).coerceIn(0f, 0.80f)
                    finalCol = lerpArgb(voidBlack, sparkColor, dotFactor)
                } else if (baseGlow > 0.02f) {
                    val bgTint = if (blueRim > emberIntensity) iceBlue else emberRed
                    finalCol = lerpArgb(voidBlack, bgTint, baseGlow)
                }
                pixels[rowOff + x] = finalCol
            }
        }
        return Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, rw, 0, 0, rw, rh)
        }
    }

    // --------------------------------------------------------- 2. Nothing Dark（纯黑工业 · OS 4.0 标杆）
    private fun renderNothingDark(w: Int, h: Int, showTexture: Boolean, density: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF000000.toInt())
        if (!showTexture) return bitmap
        // 极克制的微米级工程点阵底纹（仅 5% 透明度，肉眼显精密质感，绝不干扰任何文字）
        val step = max(18f, 12f * density)
        val r = max(1f, 0.7f * density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        var y = step * 0.5f
        while (y < h) {
            val yn = y / h
            val env = smoothstepVal(0.24f, 0.44f, yn) * (1f - smoothstepVal(0.86f, 0.98f, yn))
            if (env > 0.02f) {
                paint.color = (0x00FFFFFF) or (((0.06f * env) * 255f).toInt().coerceIn(0, 255) shl 24)
                var x = step * 0.5f
                while (x < w) {
                    canvas.drawCircle(x, y, r, paint)
                    x += step
                }
            }
            y += step
        }
        return bitmap
    }

    // --------------------------------------------------------- 3. Nothing Light（纸白工业 · OS 4.0 标杆）
    private fun renderNothingLight(w: Int, h: Int, isDark: Boolean, showTexture: Boolean, density: Float): Bitmap {
        if (isDark) return renderNothingDark(w, h, showTexture, density)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawVerticalGradient(
            canvas, w, h,
            intArrayOf(0xFFF3F3F0.toInt(), 0xFFEDEDEA.toInt(), 0xFFF3F3F0.toInt()),
            floatArrayOf(0f, 0.52f, 1f),
        )
        if (!showTexture) return bitmap
        val step = max(18f, 12f * density)
        val r = max(1f, 0.7f * density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        var y = step * 0.5f
        while (y < h) {
            val yn = y / h
            val env = smoothstepVal(0.24f, 0.44f, yn) * (1f - smoothstepVal(0.86f, 0.98f, yn))
            if (env > 0.02f) {
                paint.color = (0x00141416) or (((0.06f * env) * 255f).toInt().coerceIn(0, 255) shl 24)
                var x = step * 0.5f
                while (x < w) {
                    canvas.drawCircle(x, y, r, paint)
                    x += step
                }
            }
            y += step
        }
        return bitmap
    }

    // --------------------------------------------------------- 4. Lucent Mist（微光磨砂 · OS 5.0 柔光无噪）
    private fun renderLucentMist(w: Int, h: Int, isDark: Boolean, showTexture: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (isDark) {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFF0A0C11.toInt(), 0xFF121620.toInt(), 0xFF0B0D12.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
            )
            if (showTexture) {
                val p1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.82f, h * 0.46f, max(w, h) * 0.62f,
                        intArrayOf(0x286C88B8, 0x0D3D4E6E, 0x00000000),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p1)
                val p2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.16f, h * 0.72f, max(w, h) * 0.54f,
                        intArrayOf(0x1EA67B62, 0x00000000),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p2)
            }
        } else {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFFF2F3F5.toInt(), 0xFFEAECEF.toInt(), 0xFFF3F3F1.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
            )
            if (showTexture) {
                val p1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.80f, h * 0.48f, max(w, h) * 0.60f,
                        intArrayOf(0x268BA8D6, 0x008BA8D6),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p1)
                val p2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.20f, h * 0.74f, max(w, h) * 0.52f,
                        intArrayOf(0x22DFC5AF, 0x00DFC5AF),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p2)
            }
        }
        return bitmap
    }

    // --------------------------------------------------------- 1b. Swiss Instrument（阳极银 / 炭黑精密仪器 · 无点阵）
    private fun renderSwissInstrument(
        w: Int,
        h: Int,
        isDark: Boolean,
        showTexture: Boolean,
        density: Float,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (isDark) {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFF0D0E11.toInt(), 0xFF14171D.toInt(), 0xFF0B0C0F.toInt()),
                floatArrayOf(0f, 0.58f, 1f),
            )
        } else {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFFEFF1F4.toInt(), 0xFFE5E8EE.toInt(), 0xFFECEEF2.toInt()),
                floatArrayOf(0f, 0.58f, 1f),
            )
        }
        if (!showTexture) return bitmap

        val glowPaint1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.85f, h * 0.08f, max(w, h) * 0.56f,
                if (isDark) intArrayOf(0x2E4A5872, 0x004A5872) else intArrayOf(0x4CBCC6D6, 0x00BCC6D6),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint1)

        val glowPaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.12f, h * 0.84f, max(w, h) * 0.50f,
                if (isDark) intArrayOf(0x1CD71921, 0x00D71921) else intArrayOf(0x14D71921, 0x00D71921),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint2)

        val glowPaint3 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.82f, h * 0.94f, max(w, h) * 0.46f,
                if (isDark) intArrayOf(0x26445670, 0x00445670) else intArrayOf(0x42B0BCCE, 0x00B0BCCE),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint3)
        // 48dp 精密基准网格线交由 HorizonBackdropCanvas 原生分辨率绘制，避免 0.5x 位图缩放发虚
        return bitmap
    }

    // --------------------------------------------------------- 5. Graphite Plate（降噪石墨暗纹，彻底消灭白雪花）
    private fun renderGraphitePlate(w: Int, h: Int, showTexture: Boolean, density: Float): Bitmap {
        val g0 = 0xFF0D0E11.toInt()
        val g1 = 0xFF14161B.toInt()
        val g2 = 0xFF1B1E25.toInt()
        val g3 = 0xFF232730.toInt()
        val g4 = 0xFF2B303B.toInt()

        if (!showTexture) {
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            drawVerticalGradient(Canvas(bitmap), w, h, intArrayOf(g0, g1, g0), floatArrayOf(0f, 0.5f, 1f))
            return bitmap
        }

        val blockPx = max(2, (2.4f * density).roundToInt())
        val cols = max(1, w / blockPx + 1)
        val rows = max(1, h / blockPx + 1)
        val pixels = IntArray(cols * rows)

        for (r in 0 until rows) {
            val yn = r.toFloat() / max(1, rows - 1)
            val env = smoothstepVal(0.22f, 0.44f, yn) * (1f - smoothstepVal(0.76f, 0.95f, yn))
            for (c in 0 until cols) {
                val xn = c.toFloat() / max(1, cols - 1)
                val w1 = sin(xn * 4.6f + cos(yn * 7.2f) * 1.4f)
                val w2 = cos(yn * 9.0f - sin(xn * 5.8f) * 1.6f)
                val ridge = exp(-abs(w1 + w2 * 0.6f) * 1.6f)
                val lum = (env * (0.12f + 0.68f * ridge)).coerceIn(0f, 0.85f)

                val threshold = (BAYER_4X4[r and 3][c and 3] + 0.5f) / 16f
                val scaled = lum * 4f
                val level = floor(scaled).toInt().coerceIn(0, 3)
                val pick = if (scaled - level > threshold) level + 1 else level
                pixels[r * cols + c] = when (pick) {
                    0 -> g0
                    1 -> g1
                    2 -> g2
                    3 -> g3
                    else -> g4
                }
            }
        }
        return Bitmap.createBitmap(cols, rows, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, cols, 0, 0, cols, rows)
        }
    }

    /** 旋转网屏点阵遍历器 */
    private inline fun forEachHalftoneDot(
        w: Int,
        h: Int,
        stepPx: Float,
        angleDeg: Float,
        drawDot: (xn: Float, yn: Float, px: Float, py: Float) -> Unit,
    ) {
        val rad = angleDeg * (PI.toFloat() / 180f)
        val cosA = cos(rad)
        val sinA = sin(rad)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val diag = hypot(w.toDouble(), h.toDouble()).toFloat() * 0.55f
        val halfSteps = (diag / stepPx).toInt() + 1
        val invW = 1f / w
        val invH = 1f / h
        for (gy in -halfSteps..halfSteps) {
            val v = gy * stepPx
            for (gx in -halfSteps..halfSteps) {
                val u = gx * stepPx
                val px = cx + u * cosA - v * sinA
                val py = cy + u * sinA + v * cosA
                if (px < -stepPx || px > w + stepPx || py < -stepPx || py > h + stepPx) continue
                drawDot((px * invW).coerceIn(0f, 1f), (py * invH).coerceIn(0f, 1f), px, py)
            }
        }
    }

    // --------------------------------------------------------- 6. Night Halftone（顶部静谧压暗 + 克制电蓝网点）
    private fun renderNightHalftone(w: Int, h: Int, showTexture: Boolean, density: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawVerticalGradient(
            canvas, w, h,
            intArrayOf(0xFF07080B.toInt(), 0xFF0C1018.toInt(), 0xFF07080B.toInt()),
            floatArrayOf(0f, 0.52f, 1f),
        )
        if (!showTexture) return bitmap

        val step = max(8f, 4.4f * density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val cobalt = 0xFF1D3CA8.toInt()
        val electric = 0xFF3FAEE8.toInt()
        val ice = 0xFFAEEBFF.toInt()

        forEachHalftoneDot(w, h, step, 45f) { xn, yn, px, py ->
            val safe = textSafeFade(xn, yn, px, density)
            if (safe <= 0.04f) return@forEachHalftoneDot
            val curve1 = 0.62f + 0.30f * sin((yn - 0.18f) * 5.6f)
            val d1 = abs(xn - curve1)
            val ribbon1 = exp(-(d1 * d1) / 0.022f)
            val curve2 = 0.28f + 0.26f * cos((yn - 0.34f) * 4.8f)
            val d2 = abs(xn - curve2)
            val ribbon2 = exp(-(d2 * d2) / 0.032f) * 0.62f
            val glow = (max(ribbon1, ribbon2) * safe).coerceIn(0f, 1f)
            if (glow < 0.08f) return@forEachHalftoneDot

            val radius = step * (0.09f + 0.30f * glow)
            val col = if (glow < 0.55f) lerpArgb(cobalt, electric, glow / 0.55f) else lerpArgb(electric, ice, ((glow - 0.55f) / 0.45f) * 0.45f)
            paint.color = (col and 0x00FFFFFF) or (((0.10f + 0.32f * glow) * 255f).toInt().coerceIn(0, 255) shl 24)
            canvas.drawCircle(px, py, radius, paint)
        }
        return bitmap
    }

    // --------------------------------------------------------- 7. Halftone Forest（柔和森雾网点，深浅双画布）
    private fun renderHalftoneForest(w: Int, h: Int, isDark: Boolean, showTexture: Boolean, density: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (isDark) {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFF0A100C.toInt(), 0xFF101B14.toInt(), 0xFF0A100C.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
            )
        } else {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFFF2F6EE.toInt(), 0xFFE6EFE0.toInt(), 0xFFF2F6EE.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
            )
        }
        if (!showTexture) return bitmap

        val step = max(8f, 4.4f * density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val lime = 0xFF9AC94B.toInt()
        val forest = 0xFF2F7A44.toInt()

        forEachHalftoneDot(w, h, step, 38f) { xn, yn, px, py ->
            val safe = textSafeFade(xn, yn, px, density)
            if (safe <= 0.04f) return@forEachHalftoneDot
            val mainDiag = yn - (0.34f + 0.40f * xn + 0.07f * sin(xn * 4.2f + yn * 2.0f))
            val mainWave = exp(-(mainDiag * mainDiag) / 0.044f)
            val strength = (mainWave * safe).coerceIn(0f, 1f)
            if (strength < 0.08f) return@forEachHalftoneDot

            val radius = step * (0.09f + 0.28f * strength)
            val col = if (isDark) lerpArgb(forest, lime, strength * 0.55f) else lerpArgb(lime, forest, 0.35f + strength * 0.55f)
            val alpha = (if (isDark) 0.08f + 0.26f * strength else 0.07f + 0.24f * strength)
            paint.color = (col and 0x00FFFFFF) or ((alpha * 255f).toInt().coerceIn(0, 255) shl 24)
            canvas.drawCircle(px, py, radius, paint)
        }
        return bitmap
    }

    // --------------------------------------------------------- 8. Dot Screen（细腻银盐网版，永不与黑字打架）
    private fun renderDotScreen(w: Int, h: Int, isDark: Boolean, showTexture: Boolean, density: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (isDark) {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFF0D0D0D.toInt(), 0xFF151515.toInt(), 0xFF0D0D0D.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
            )
        } else {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFFF4F1E9.toInt(), 0xFFECE7DC.toInt(), 0xFFF4F1E9.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
            )
        }
        if (!showTexture) return bitmap

        val step = max(9f, 4.8f * density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val ink = if (isDark) 0xFFDAD5C8.toInt() else 0xFF2B2B2B.toInt()

        forEachHalftoneDot(w, h, step, 45f) { xn, yn, px, py ->
            val safe = textSafeFade(xn, yn, px, density)
            if (safe <= 0.04f) return@forEachHalftoneDot
            val ridge = 0.52f + 0.36f * sin(xn * 4.5f - yn * 3.2f + cos(yn * 3.8f) * 0.7f)
            val valleyCenter = 0.28f + 0.34f * yn
            val lightSlash = exp(-((xn - valleyCenter) * (xn - valleyCenter)) / 0.032f)
            val tone = ((ridge - lightSlash * 0.65f).coerceIn(0f, 1f) * safe).coerceIn(0f, 1f)
            if (tone < 0.08f) return@forEachHalftoneDot

            val radius = step * (0.09f + 0.29f * tone)
            val alpha = 0.06f + 0.20f * tone
            paint.color = (ink and 0x00FFFFFF) or ((alpha * 255f).toInt().coerceIn(0, 255) shl 24)
            canvas.drawCircle(px, py, radius, paint)
        }
        return bitmap
    }

    // --------------------------------------------------------- 9. Halftone Cyan（清透晴空网点，去杂色降噪）
    private fun renderHalftoneCyan(w: Int, h: Int, isDark: Boolean, showTexture: Boolean, density: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (isDark) {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFF090E18.toInt(), 0xFF0E1829.toInt(), 0xFF090E18.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
            )
        } else {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFFF8FCFF.toInt(), 0xFFEEF6FD.toInt(), 0xFFF8FCFF.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
            )
        }
        if (!showTexture) return bitmap

        val step = max(8f, 4.4f * density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val cyan = 0xFF009CD4.toInt()
        val ocean = 0xFF1A57A8.toInt()

        forEachHalftoneDot(w, h, step, 36f) { xn, yn, px, py ->
            val safe = textSafeFade(xn, yn, px, density)
            if (safe <= 0.04f) return@forEachHalftoneDot
            val c1 = exp(-(((xn - 0.74f) * 0.85f) * ((xn - 0.74f) * 0.85f) + ((yn - 0.42f) * 1.1f) * ((yn - 0.42f) * 1.1f)) / 0.14f)
            val c2 = exp(-(((xn - 0.36f) * 0.85f) * ((xn - 0.36f) * 0.85f) + ((yn - 0.74f) * 1.2f) * ((yn - 0.74f) * 1.2f)) / 0.12f)
            val beam = exp(-((yn - (0.50f + 0.16f * xn)) * (yn - (0.50f + 0.16f * xn))) / 0.009f)
            val strength = ((max(c1, c2) - beam * 0.85f).coerceIn(0f, 1f) * safe).coerceIn(0f, 1f)
            if (strength < 0.08f) return@forEachHalftoneDot

            val col = lerpArgb(cyan, ocean, strength * 0.45f)
            val radius = step * (0.09f + 0.28f * strength)
            val alpha = 0.07f + 0.23f * strength
            paint.color = (col and 0x00FFFFFF) or ((alpha * 255f).toInt().coerceIn(0, 255) shl 24)
            canvas.drawCircle(px, py, radius, paint)
        }
        return bitmap
    }

    // --------------------------------------------------------- 10. Riso Halftone（轻柔孔版三色网印，不再刺眼）
    private fun renderRisoHalftone(w: Int, h: Int, isDark: Boolean, showTexture: Boolean, density: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (isDark) {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFF0C0E18.toInt(), 0xFF131626.toInt(), 0xFF0C0E18.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
            )
        } else {
            drawVerticalGradient(
                canvas, w, h,
                intArrayOf(0xFFF6F2E9.toInt(), 0xFFF0EADF.toInt(), 0xFFF6F2E9.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
            )
        }
        if (!showTexture) return bitmap

        val step = max(9f, 4.8f * density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val gold = 0xFFE8B02E.toInt()
        val coral = 0xFFEB6084.toInt()
        val cobalt = 0xFF4262E8.toInt()

        forEachHalftoneDot(w, h, step, 72f) { xn, yn, px, py ->
            val safe = textSafeFade(xn, yn, px, density)
            if (safe <= 0.05f) return@forEachHalftoneDot
            val corner = exp(-((xn - 0.86f) * (xn - 0.86f) + (yn - 0.76f) * (yn - 0.76f)) / 0.14f)
            val v = (corner * safe).coerceIn(0f, 1f)
            if (v < 0.09f) return@forEachHalftoneDot
            paint.color = (gold and 0x00FFFFFF) or (((0.07f + 0.19f * v) * 255f).toInt().coerceIn(0, 255) shl 24)
            canvas.drawCircle(px, py, step * (0.09f + 0.25f * v), paint)
        }

        forEachHalftoneDot(w, h, step, 45f) { xn, yn, px, py ->
            val safe = textSafeFade(xn, yn, px, density)
            if (safe <= 0.05f) return@forEachHalftoneDot
            val bloom = exp(-((xn - 0.88f) * (xn - 0.88f) + (yn - 0.44f) * (yn - 0.44f)) / 0.08f)
            val v = (bloom * safe).coerceIn(0f, 1f)
            if (v < 0.09f) return@forEachHalftoneDot
            paint.color = (coral and 0x00FFFFFF) or (((0.06f + 0.17f * v) * 255f).toInt().coerceIn(0, 255) shl 24)
            canvas.drawCircle(px, py, step * (0.09f + 0.24f * v), paint)
        }

        forEachHalftoneDot(w, h, step, 18f) { xn, yn, px, py ->
            val safe = textSafeFade(xn, yn, px, density)
            if (safe <= 0.05f) return@forEachHalftoneDot
            val waveCenter = 0.48f + 0.26f * sin((yn - 0.20f) * 4.5f)
            val body = exp(-((xn - waveCenter) * (xn - waveCenter)) / 0.085f)
            val v = (body * safe).coerceIn(0f, 1f)
            if (v < 0.09f) return@forEachHalftoneDot
            paint.color = (cobalt and 0x00FFFFFF) or (((0.06f + 0.20f * v) * 255f).toInt().coerceIn(0, 255) shl 24)
            canvas.drawCircle(px, py, step * (0.09f + 0.26f * v), paint)
        }
        return bitmap
    }

    private fun drawVerticalGradient(
        canvas: Canvas,
        w: Int,
        h: Int,
        colors: IntArray,
        positions: FloatArray,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), colors, positions, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    }
}

/**
 * 轻量零离屏 FBO 的全屏壁纸折射 Backdrop：
 * 直接定位主背景画布，按控件相对坐标平移后从缓存位图绘制到玻璃渲染通道，
 * 省掉每屏一整张 full-screen `rememberLayerBackdrop()` 离屏纹理。
 */
internal class HorizonImageBackdrop : Backdrop {
    override val isCoordinatesDependent: Boolean = true
    var layerCoordinates: LayoutCoordinates? = null
    var entry: HorizonBitmapCache.CacheEntry? by mutableStateOf(null)
    var fallbackColor: Color by mutableStateOf(Color.Black)

    fun headerHintLuma(): Float {
        val profile = entry?.lumaProfile ?: return -1f
        return if (profile.customImagePath.isBlank()) profile.headerLuma else -1f
    }

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val layerCoords = layerCoordinates ?: return
        val targetCoords = coordinates ?: return
        if (!layerCoords.isAttached || !targetCoords.isAttached) return
        val currentEntry = entry
        val bg = fallbackColor
        val offset = try {
            layerCoords.localPositionOf(targetCoords, Offset.Zero)
        } catch (_: IllegalArgumentException) {
            targetCoords.positionInWindow() - layerCoords.positionInWindow()
        }
        val rootSize = layerCoords.size
        if (rootSize.width <= 0 || rootSize.height <= 0) return
        translate(-offset.x, -offset.y) {
            if (currentEntry != null) {
                drawImage(
                    image = currentEntry.image,
                    dstOffset = IntOffset.Zero,
                    dstSize = rootSize,
                    filterQuality = FilterQuality.Low,
                )
            } else {
                drawRect(
                    color = bg,
                    size = Size(rootSize.width.toFloat(), rootSize.height.toFloat()),
                )
            }
        }
    }
}

@Composable
internal fun HorizonBackdropCanvas(
    variant: AtmosphereVariant,
    theme: BackdropTheme = ThemePreference.backdropTheme,
    showTexture: Boolean = ThemePreference.textureOverlay,
    customImagePath: String = ThemePreference.customBackdropPath,
    backdropTarget: HorizonImageBackdrop? = null,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val isDark = IsDark
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val syncHit = remember(sizePx, theme, isDark, showTexture, customImagePath, density.density) {
        if (sizePx.width > 0 && sizePx.height > 0) {
            HorizonBitmapCache.getCached(
                widthPx = sizePx.width,
                heightPx = sizePx.height,
                theme = theme,
                isDark = isDark,
                showTexture = showTexture,
                density = density.density,
                customImagePath = customImagePath,
            )
        } else null
    }
    var asyncEntry by remember { mutableStateOf<HorizonBitmapCache.CacheEntry?>(null) }
    LaunchedEffect(sizePx, theme, isDark, showTexture, customImagePath, density.density) {
        if (sizePx.width <= 0 || sizePx.height <= 0) return@LaunchedEffect
        if (syncHit != null) {
            asyncEntry = syncHit
            return@LaunchedEffect
        }
        val dispatcher = if (customImagePath.isNotBlank()) Dispatchers.IO else Dispatchers.Default
        asyncEntry = withContext(dispatcher) {
            HorizonBitmapCache.getOrRender(
                widthPx = sizePx.width,
                heightPx = sizePx.height,
                theme = theme,
                isDark = isDark,
                showTexture = showTexture,
                density = density.density,
                customImagePath = customImagePath,
            )
        }
    }
    val activeEntry = syncHit ?: asyncEntry
    val fallbackBg = CanvasBg
    SideEffect {
        if (activeEntry != null && runtimeBackdropLuma != activeEntry.lumaProfile) {
            runtimeBackdropLuma = activeEntry.lumaProfile
        }
        backdropTarget?.let {
            if (it.entry !== activeEntry) it.entry = activeEntry
            if (it.fallbackColor != fallbackBg) it.fallbackColor = fallbackBg
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { sizePx = it }
            .then(
                if (backdropTarget != null) Modifier.onGloballyPositioned {
                    backdropTarget.layerCoordinates = it
                } else Modifier
            )
    ) {
        if (activeEntry != null) {
            drawImage(
                image = activeEntry.image,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Low,
            )
        } else {
            drawRect(fallbackBg)
        }
        if (theme == BackdropTheme.SwissInstrument && showTexture && customImagePath.isBlank()) {
            val stepPx = 48f * density.density
            val lineColor = if (isDark) Color(0x12808896) else Color(0x14707886)
            val strokePx = 1f
            var x = stepPx
            while (x < size.width) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = strokePx)
                x += stepPx
            }
            var y = stepPx
            while (y < size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = strokePx)
                y += stepPx
            }
        }
    }
}
