package com.fengkao.timetable.data.shower.ble

import org.junit.Assert.assertEquals
import org.junit.Test

/** 与趣智校园 6.5.31 官方 `libklcxkjencry.so` `signParams1` 实测输出交叉验证的固定向量。 */
class BleSignBuilderTest {

    @Test
    fun signerMatchesOfficialSignParams1Output() {
        assertEquals(
            "98439fa63612c46d1769a11ed83b3f68",
            KlcxkjSigner.signParams("a", "b"),
        )
    }

    @Test
    fun rateOrderSignatureMatchesOfficialSignParams1Vector() {
        assertEquals(
            "e9b790184b45ac719f1525b21063ea19",
            BleSignBuilder.signRateOrder(
                loginCode = "a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6",
                telephone = "13800001111",
                deviceId = "915",
                xfModel = "0",
                randomNumber = "69020000",
            ),
        )
    }
}
