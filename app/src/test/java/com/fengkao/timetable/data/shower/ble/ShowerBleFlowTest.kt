package com.fengkao.timetable.data.shower.ble

import com.fengkao.timetable.data.shower.ShowerAuth
import com.fengkao.timetable.data.shower.ShowerBleRate
import com.fengkao.timetable.data.shower.ShowerBleUpload
import com.fengkao.timetable.data.shower.ShowerDevice
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class ShowerBleFlowTest {

    private val auth = ShowerAuth("loginCode", "u1", "a1", "p1", "13800138000")
    private val device = ShowerDevice(
        sn = "SN001",
        name = "宿舍热水器",
        mac = "AABBCCDDEEFF",
        bluetoothOnly = true,
        deviceId = 42,
        bigTypeId = 1,
        smallTypeId = 2,
        realMac = "AABBCCDDEEFF",
    )

    private fun encryptClData(plain: String): String {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec("20210118klcx@002".toByteArray(Charsets.US_ASCII), "AES"))
        return java.util.Base64.getEncoder().encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
    }

    private class FakeTransport(
        private val queryStates: ArrayDeque<DeviceQueryState?>,
        private val closeResult: Boolean = true,
        private val writeBackResult: Boolean = true,
        private val writeRateResult: Boolean = true,
    ) : ShowerBleTransport {
        val events = mutableListOf<String>()
        var lastWriteBack: ByteArray? = null
        override val isBluetoothOn: Boolean = true
        override suspend fun connect(mac: String): BleConnectResult {
            events += "connect:$mac"
            return BleConnectResult.Ready
        }
        override fun disconnect() { events += "disconnect" }
        override suspend fun query(timeoutMs: Long): DeviceQueryState? {
            events += "query"
            return queryStates.removeFirstOrNull()
        }
        override suspend fun writeRate(downData: ByteArray): Boolean {
            events += "writeRate"
            return writeRateResult
        }
        override suspend fun closeValve(): Boolean {
            events += "closeValve"
            return closeResult
        }
        override suspend fun collect(): BleCollectedData? {
            events += "collect"
            val payload = ByteArray(48) { if (it == 0) 0x80.toByte() else 0x11 }
            return BleCollectedData(payload, BleFrame.frameTextForPayload(BleController.CMD_COLLECT, payload))
        }
        override suspend fun writeBack(data: ByteArray): Boolean {
            events += "writeBack"
            lastWriteBack = data
            return writeBackResult
        }
    }

    @Test fun uiSessionAutoResetsExactlyAtThirtyMinutes() {
        val t0 = 1_700_000_000_000L
        val session = BleSession("SN001", "AABBCCDDEEFF", "20261206", "ORD1", auth.phone, openedAt = t0)
        assertFalse(session.isUiExpired(t0 + SHOWER_UI_AUTO_RESET_MS - 1L))
        assertEquals(1L, session.remainingUiResetMs(t0 + SHOWER_UI_AUTO_RESET_MS - 1L))
        assertTrue(session.isUiExpired(t0 + SHOWER_UI_AUTO_RESET_MS))
        assertEquals(0L, session.remainingUiResetMs(t0 + SHOWER_UI_AUTO_RESET_MS))

        val restored = BleSession.from(session.json())
        assertEquals(t0, restored.openedAt)
    }

    @Test fun legacySessionWithoutOpenedAtDoesNotImmediatelyExpire() {
        val legacy = BleSession("SN001", "AABBCCDDEEFF", "20261206", "ORD1", auth.phone, openedAt = 0L)
        assertFalse(legacy.isUiExpired(System.currentTimeMillis()))
        assertNull(legacy.remainingUiResetMs(System.currentTimeMillis()))
    }

    @Test fun openSettlesUnsettledPreviousBillAndOpensInOneTap() = runBlocking {
        val transport = FakeTransport(
            ArrayDeque(
                listOf(
                    DeviceQueryState("01", "AAAA1111", state = 3, devType = 0x20, a1 = 0x01),
                    DeviceQueryState("01", "BBBB2222", state = 0, devType = 0x20, a1 = 0x01),
                )
            )
        )
        var rateRandom = ""
        val controller = ShowerBleController(
            ble = transport,
            fetchRate = { _, _, st ->
                rateRandom = st.randomNumber
                ShowerBleRate(byteArrayOf(0x01, 0x02), "20261206", "ORD-NEW")
            },
            uploadBill = { _, _, _ -> ShowerBleUpload(encryptClData("ok-01020304")) },
            reportFail = { _, _ -> },
            nowMs = { 5_000L },
            pauseMs = {},
        )

        var prepared: BleSession? = null
        val result = controller.open(device, auth, previous = null) { prepared = it }

        assertTrue(result is BleOpenResult.Opened)
        val opened = result as BleOpenResult.Opened
        assertTrue(opened.settledPrevious)
        assertEquals("ORD-NEW", opened.session.orderNo)
        assertEquals(5_000L, opened.session.openedAt)
        assertEquals("BBBB2222", rateRandom)
        assertEquals(opened.session, prepared)
        assertEquals(
            listOf("connect:AABBCCDDEEFF", "query", "collect", "writeBack", "query", "writeRate"),
            transport.events,
        )
    }

    @Test fun openClosesActiveMeterReconnectsSettlesAndOpensInOneTap() = runBlocking {
        val transport = FakeTransport(
            ArrayDeque(
                listOf(
                    DeviceQueryState("01", "AAAA1111", state = 1, devType = 0x20, a1 = 0x01),
                    DeviceQueryState("01", "BBBB2222", state = 6, devType = 0x20, a1 = 0x01),
                    DeviceQueryState("01", "CCCC3333", state = 0, devType = 0x20, a1 = 0x01),
                )
            )
        )
        var rateRandom = ""
        val controller = ShowerBleController(
            ble = transport,
            fetchRate = { _, _, st ->
                rateRandom = st.randomNumber
                ShowerBleRate(byteArrayOf(0x09), "20261206", "ORD-AFTER-CLOSE")
            },
            uploadBill = { _, _, _ -> ShowerBleUpload(encryptClData("ok-0506")) },
            reportFail = { _, _ -> },
            nowMs = { 9_000L },
            pauseMs = {},
        )

        val result = controller.open(device, auth, previous = null) {}

        assertTrue(result is BleOpenResult.Opened)
        val opened = result as BleOpenResult.Opened
        assertTrue(opened.settledPrevious)
        assertEquals("CCCC3333", rateRandom)
        assertEquals(
            listOf(
                "connect:AABBCCDDEEFF",
                "query",
                "closeValve",
                "disconnect",
                "connect:AABBCCDDEEFF",
                "query",
                "collect",
                "writeBack",
                "query",
                "writeRate",
            ),
            transport.events,
        )
    }

    @Test fun openWhenIdleStillWorksWithStalePreviousSession() = runBlocking {
        val transport = FakeTransport(
            ArrayDeque(listOf(DeviceQueryState("01", "DDDD4444", state = 0, devType = 0x20, a1 = 0x01)))
        )
        val controller = ShowerBleController(
            ble = transport,
            fetchRate = { _, _, _ -> ShowerBleRate(byteArrayOf(0x01), "20261206", "ORD-IDLE") },
            uploadBill = { _, _, _ -> fail("idle meter must not upload bill"); ShowerBleUpload("") },
            reportFail = { _, _ -> },
            nowMs = { 12_000L },
            pauseMs = {},
        )
        val previous = BleSession("SN001", "AABBCCDDEEFF", "20261205", "ORD-OLD", auth.phone, openedAt = 1_000L)
        val result = controller.open(device, auth, previous = previous) {}
        assertTrue(result is BleOpenResult.Opened)
        assertFalse((result as BleOpenResult.Opened).settledPrevious)
    }

    @Test fun settleAcceptsRawWireFrameClDataWithoutAes() = runBlocking {
        val wireBack = BleFrame.cmdToWire(BleController.CMD_WRITE_BACK, byteArrayOf(0x01, 0x02, 0x03))
        val wireClDataHex = BleFrame.toHex(wireBack).lowercase()
        assertTrue(BleFrame.isWireFrame(wireBack))

        val transport = FakeTransport(
            ArrayDeque(
                listOf(
                    DeviceQueryState("", "AAAA", state = 3, devType = 0, a1 = 1),
                    DeviceQueryState("", "BBBB", state = 0, devType = 0, a1 = 1),
                )
            )
        )
        var capturedRawText: String? = null
        val controller = ShowerBleController(
            ble = transport,
            fetchRate = { _, _, _ -> ShowerBleRate(BleFrame.cmdToWire(BleController.CMD_RATE, byteArrayOf(0x01)), "20261214", "ORD-WIRE") },
            uploadBill = { _, _, collected ->
                capturedRawText = collected.rawFrameText
                ShowerBleUpload(wireClDataHex)
            },
            reportFail = { _, _ -> },
            nowMs = { 15_000L },
            pauseMs = {},
        )

        val result = controller.open(device, auth, previous = null) {}
        assertTrue(result is BleOpenResult.Opened)
        assertTrue(capturedRawText?.startsWith("#6000") == true)
        assertArrayEquals(wireBack, transport.lastWriteBack)
    }
}
