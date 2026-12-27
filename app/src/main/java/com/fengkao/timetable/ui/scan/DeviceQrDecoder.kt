package com.fengkao.timetable.ui.scan

import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.Reader
import com.google.zxing.Result
import com.journeyapps.barcodescanner.Decoder

/** 普通印刷码走原解码器。液晶屏网格干扰或亮度差太小时，再尝试局部二值化。 */
internal class DeviceQrDecoder(reader: Reader) : Decoder(reader) {
    // 每个解码线程独占一个实例，复用工作区，避免逐帧分配整幅图的积分表。
    private var sums = IntArray(0)
    private var pixels = ByteArray(0)
    private var smallCode = false

    override fun decode(source: LuminanceSource): Result? {
        super.decode(source)?.let { return it }
        val w = source.width
        val h = source.height
        val stride = w + 1
        if (pixels.size != w * h || sums.size != stride * (h + 1)) {
            sums = IntArray(stride * (h + 1))
            pixels = ByteArray(w * h)
        }
        val input = source.matrix
        for (y in 0 until h) {
            var row = 0
            for (x in 0 until w) {
                row += input[y * w + x].toInt() and 0xff
                val above = y * stride + x + 1
                sums[above + stride] = sums[above] + row
            }
        }
        // 小窗口平滑屏幕像素纹理，大窗口跟随局部背光。交替适配不同拍摄距离。
        val blur = if (smallCode) 1 else 2
        val radius = if (smallCode) 10 else 20
        smallCode = !smallCode
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dark = mean(x, y, blur, w, h) < mean(x, y, radius, w, h)
                pixels[y * w + x] = if (dark) 0 else -1
            }
        }
        return super.decode(PlanarYUVLuminanceSource(pixels, w, h, 0, 0, w, h, false))
    }

    private fun mean(x: Int, y: Int, radius: Int, w: Int, h: Int): Int {
        val left = (x - radius).coerceAtLeast(0)
        val right = (x + radius + 1).coerceAtMost(w)
        val top = (y - radius).coerceAtLeast(0)
        val bottom = (y + radius + 1).coerceAtMost(h)
        val a = top * (w + 1)
        val b = bottom * (w + 1)
        return (sums[b + right] - sums[b + left] - sums[a + right] + sums[a + left]) /
            ((right - left) * (bottom - top))
    }
}
