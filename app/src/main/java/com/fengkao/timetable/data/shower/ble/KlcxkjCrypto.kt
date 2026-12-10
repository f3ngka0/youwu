// Adapted from yehu-imei/linyu (MIT license).
package com.fengkao.timetable.data.shower.ble

import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * 凯路设备域 AES 加解密（纯 Kotlin 实现，替代第三方 `libklcxkjencry.so`）。
 * 算法：AES-128-ECB，密钥 `"20210118klcx@002"`，标准 Base64，兼容 PKCS#7（1..16）与零填充。
 */
object KlcxkjCrypto {

    private const val AES_KEY = "20210118klcx@002"
    private val KEY_SPEC = SecretKeySpec(AES_KEY.toByteArray(Charsets.US_ASCII), "AES")
    private val B64_LUT = IntArray(128) { -1 }.apply {
        for (i in 0..25) this['A'.code + i] = i
        for (i in 0..25) this['a'.code + i] = 26 + i
        for (i in 0..9) this['0'.code + i] = 52 + i
        this['+'.code] = 62
        this['/'.code] = 63
    }

    val isAvailable: Boolean get() = true
    val failureReason: String? get() = null

    /**
     * AES 解密（设备域 `clData`）。
     * 明文格式 `<前缀>-<dataHex>`，取 `-` 之后作为 0x86 写回数据；失败返回 null。
     */
    fun decryptByAes(cipher: String): String? {
        if (cipher.isBlank()) return null
        return try {
            val decoded = base64Decode(cipher)
            if (decoded.isEmpty() || decoded.size % 16 != 0) return null
            val decrypted = aesEcbDecrypt(decoded) ?: return null
            stripPaddingToText(decrypted).takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    // The water meter protocol mandates this fixed-key mode for clData written back to hardware.
    @android.annotation.SuppressLint("GetInstance")
    private fun aesEcbDecrypt(data: ByteArray): ByteArray? = try {
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, KEY_SPEC)
        cipher.doFinal(data)
    } catch (_: Exception) {
        null
    }

    /**
     * AES-128 块长固定 16 字节，因此 PKCS#7 填充值严格落在 1..16（不能是 1..n，
     * 否则 48 字节无填充 ASCII `'0'`(0x30=48) 会误判成非法填充导致结算失败）。
     */
    private fun stripPaddingToText(decrypted: ByteArray): String {
        val n = decrypted.size
        if (n == 0) return ""
        val last = decrypted[n - 1].toInt() and 0xFF
        var end = n
        if (last in 1..16 && last <= n) {
            val start = n - last
            for (i in n - 1 downTo start) {
                if ((decrypted[i].toInt() and 0xFF) != last) return ""
            }
            end = start
        }
        for (i in 0 until end) {
            if (decrypted[i].toInt() == 0) {
                end = i
                break
            }
        }
        return if (end == 0) "" else String(decrypted, 0, end, Charsets.UTF_8)
    }

    private fun base64Decode(input: String): ByteArray {
        val maxLen = (input.length * 3) / 4 + 3
        val out = ByteArray(maxLen)
        var outPos = 0
        var q0 = 0
        var q1 = 0
        var q2 = 0
        var cnt = 0
        for (i in 0 until input.length) {
            val c = input[i].code
            if (c == '='.code || c >= 128) break
            val v = B64_LUT[c]
            if (v < 0) break
            when (cnt) {
                0 -> { q0 = v; cnt = 1 }
                1 -> { q1 = v; cnt = 2 }
                2 -> { q2 = v; cnt = 3 }
                else -> {
                    out[outPos++] = (((q0 shl 2) or (q1 ushr 4)) and 0xFF).toByte()
                    out[outPos++] = (((q1 and 0x0F) shl 4) or (q2 ushr 2)).toByte()
                    out[outPos++] = (((q2 and 0x03) shl 6) or v).toByte()
                    cnt = 0
                }
            }
        }
        if (cnt == 2) {
            out[outPos++] = (((q0 shl 2) or (q1 ushr 4)) and 0xFF).toByte()
        } else if (cnt == 3) {
            out[outPos++] = (((q0 shl 2) or (q1 ushr 4)) and 0xFF).toByte()
            out[outPos++] = (((q1 and 0x0F) shl 4) or (q2 ushr 2)).toByte()
        }
        return if (outPos == out.size) out else out.copyOf(outPos)
    }
}
