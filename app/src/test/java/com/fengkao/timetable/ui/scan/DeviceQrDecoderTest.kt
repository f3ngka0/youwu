package com.fengkao.timetable.ui.scan

import com.fengkao.timetable.data.water.DeviceIdParser
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.*
import org.junit.Test

class DeviceQrDecoderTest {
    private val url = "https://i.hnkzy.com/q/1/123456789012345"

    private fun sample(side: Int, lcd: Boolean): PlanarYUVLuminanceSource {
        val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, side, side)
        val data = ByteArray(side * side) { i ->
            val x = i % side
            val y = i / side
            val dark = matrix[x, y]
            if (lcd) {
                // 模拟蓝色液晶屏上深浅模块亮度接近、背光不均且带有固定的网格纹。
                val grid = if (x % 4 == 0 || y % 4 == 0) 6 else 0
                ((if (dark) 65 else 79) + x * 18 / side - grid).toByte()
            } else if (dark) 0 else -1
        }
        return PlanarYUVLuminanceSource(data, side, side, 0, 0, side, side, false)
    }

    @Test fun readsPrintedAndDimLcdCodesAndExtractsFinalPathSegment() {
        val decoder = DeviceQrDecoder(MultiFormatReader())
        assertEquals(url, decoder.decode(sample(256, false))?.text)
        val frame = sample(288, true)
        val result = decoder.decode(frame) ?: decoder.decode(frame)
        assertEquals(url, result?.text)
        assertEquals("123456789012345", DeviceIdParser.normalize(result!!.text))
    }

    @Test fun blankFrameDoesNotBind() {
        val frame = PlanarYUVLuminanceSource(ByteArray(320 * 320), 320, 320, 0, 0, 320, 320, false)
        assertNull(DeviceQrDecoder(MultiFormatReader()).decode(frame))
    }
}
