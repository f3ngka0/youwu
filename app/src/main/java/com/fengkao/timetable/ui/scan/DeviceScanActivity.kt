package com.fengkao.timetable.ui.scan

import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView
import com.google.zxing.BarcodeFormat
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.ScanOptions

fun deviceScanOptions(prompt: String): ScanOptions = ScanOptions()
    .setCaptureActivity(DeviceScanActivity::class.java)
    .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
    .setPrompt(prompt)
    .setBeepEnabled(false)
    .setOrientationLocked(false)

class DeviceScanActivity : CaptureActivity() {
    private lateinit var scanner: DecoratedBarcodeView

    override fun initializeContent() = super.initializeContent().also { scanner = it }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scanner.cameraSettings.isContinuousFocusEnabled = true
        scanner.barcodeView.setMarginFraction(0.06)
        scanner.setDecoderFactory { hints ->
            val reader = MultiFormatReader()
            reader.setHints(hints + mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true,
            ))
            DeviceQrDecoder(reader)
        }
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        scanner.statusView.apply {
            gravity = Gravity.CENTER
            textSize = 15f
            setPadding(pad, pad, pad, pad * 3)
        }
        val back = TextView(this).apply {
            text = "返回"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.WHITE)
            setBackgroundColor(0x66000000)
            setOnClickListener { finish() }
        }
        addContentView(back, FrameLayout.LayoutParams(pad * 4, pad * 3, Gravity.TOP or Gravity.START).apply {
            marginStart = pad
            topMargin = pad * 3
        })
    }
}
