package com.fengkao.timetable

import com.fengkao.timetable.PropertyTestSupport.forAll
import com.fengkao.timetable.data.ScheduleRepository
import com.fengkao.timetable.data.TermSpec
import com.fengkao.timetable.data.model.CourseBlock
import com.fengkao.timetable.data.shower.ShowerAuth
import com.fengkao.timetable.data.shower.ShowerBleRate
import com.fengkao.timetable.data.shower.ShowerBleUpload
import com.fengkao.timetable.data.shower.ShowerDevice
import com.fengkao.timetable.data.shower.ble.BleConnectResult
import com.fengkao.timetable.data.shower.ble.BleFrame
import com.fengkao.timetable.data.shower.ble.BleInspection
import com.fengkao.timetable.data.shower.ble.BleOpenResult
import com.fengkao.timetable.data.shower.ble.BleSession
import com.fengkao.timetable.data.shower.ble.DeviceQueryParser
import com.fengkao.timetable.data.shower.ble.DeviceQueryState
import com.fengkao.timetable.data.shower.ble.KlcxkjCrypto
import com.fengkao.timetable.data.shower.ble.SHOWER_UI_AUTO_RESET_MS
import com.fengkao.timetable.data.shower.ble.ShowerBleController
import com.fengkao.timetable.data.shower.ble.ShowerBleTransport
import com.fengkao.timetable.data.update.UpdateChecker
import com.fengkao.timetable.data.water.DeviceIdParser
import com.fengkao.timetable.ui.schedule.groupDayConflicts
import com.fengkao.timetable.ui.theme.BackdropLumaProfile
import com.fengkao.timetable.ui.theme.BackdropTheme
import com.fengkao.timetable.ui.theme.EffectiveSkyTopIsDark
import com.fengkao.timetable.ui.theme.SkyInkPrimary
import com.fengkao.timetable.ui.theme.ThemePreference
import com.fengkao.timetable.ui.theme.axisInkSetForScreenY
import com.fengkao.timetable.ui.theme.runtimeBackdropLuma
import com.fengkao.timetable.ui.theme.updateBackdropTheme
import com.fengkao.timetable.ui.theme.updateThemeDark
import com.fengkao.timetable.ui.theme.weekHeaderInkSet
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Every historically fixed bug (git history + recent iterations) encoded as randomized property tests.
 */
class HistoricalBugsPropertyTest {

    // ------------------------------------------------------------ Commit 624dd6b: BLE frames & 28/31B query

    @Test
    fun bleFrameRoundTripNoiseResilienceAndBitFlipRejection() {
        forAll("BleFrame round-trip & corruption rejection", trials = 400, seed = 62401L) { rng, _ ->
            val cmd = rng.nextInt(0, 256)
            val dataLen = rng.nextInt(0, 253)
            val data = ByteArray(dataLen) { rng.nextInt(0, 256).toByte() }
            val frame = BleFrame.build(cmd, data)
            assertTrue("Built frame must verify", BleFrame.verify(frame))
            assertEquals(cmd, BleFrame.cmdOf(frame))
            assertArrayEquals(data, BleFrame.payloadOf(frame))

            val wire = BleFrame.toWire(frame)
            assertArrayEquals(frame, BleFrame.parseWire(wire))

            // Leading noise bytes + CRLF must still recover valid frame
            val noiseLen = rng.nextInt(0, 8)
            val noise = ByteArray(noiseLen) {
                var b = rng.nextInt(0, 256)
                if (b == BleFrame.WIRE_START || b == BleFrame.WIRE_END) b = 0x00
                b.toByte()
            }
            val crlfWire = noise + wire.copyOf(wire.size - 1) + byteArrayOf(0x0D, BleFrame.WIRE_END.toByte())
            assertArrayEquals("Noisy CRLF wire should recover", frame, BleFrame.parseWire(crlfWire))

            // Corrupting any CRC/framing-protected hex nibble (head/len/flag/cmd/data/crc/tail) must fail verify
            val protectedByteIndices = (listOf(0, 2, 3, 4) + (6 until frame.size)).toIntArray()
            val targetByte = protectedByteIndices[rng.nextInt(protectedByteIndices.size)]
            val hexIdx = 1 + targetByte * 2 + rng.nextInt(2)
            val mutated = wire.copyOf()
            mutated[hexIdx] = if (mutated[hexIdx] == '0'.code.toByte()) '1'.code.toByte() else '0'.code.toByte()
            assertNull("Mutated hex frame at byte $targetByte must be rejected", BleFrame.parseWire(mutated))
        }

        // Payload > 252 must reject instead of overflowing 1-byte length
        var threw = false
        try {
            BleFrame.build(0x21, ByteArray(253))
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue("Payload > 252 must throw IllegalArgumentException", threw)
    }

    @Test
    fun deviceQueryParserHandles28And31ByteFramesAndRejectsShort() {
        forAll("DeviceQueryParser 28B vs 31B", trials = 300, seed = 62402L) { rng, _ ->
            val badLen = listOf(0, 1, 10, 27, 29, 30)[rng.nextInt(6)]
            val badArr = ByteArray(badLen).apply { if (isNotEmpty()) this[0] = 0x80.toByte() }
            assertNull(DeviceQueryParser.parse(badArr))

            val stateVal = rng.nextInt(0, 10)
            // 28-byte short layout: payload[0]=0x80, state=19, random=21..22 (4 hex), devType=23, a1=24
            val p28 = ByteArray(28) { rng.nextInt(0, 256).toByte() }.apply {
                this[0] = 0x80.toByte()
                this[19] = stateVal.toByte()
            }
            val parsed28 = DeviceQueryParser.parse(p28)
            assertNotNull(parsed28)
            assertEquals("", parsed28!!.protocolType)
            assertEquals(stateVal, parsed28.state)
            assertEquals(4, parsed28.randomNumber.length)
            assertEquals(p28[23].toInt() and 0xFF, parsed28.devType)
            assertEquals(p28[24].toInt() and 0xFF, parsed28.a1)

            // 31+ byte long layout: payload[0]=0x80, protocol=19, random=24..27 (8 hex), state=28, devType=29, a1=30
            val len = rng.nextInt(31, 49)
            val p31 = ByteArray(len) { rng.nextInt(0, 256).toByte() }.apply {
                this[0] = 0x80.toByte()
                this[28] = stateVal.toByte()
            }
            val parsed31 = DeviceQueryParser.parse(p31)
            assertNotNull(parsed31)
            assertEquals(2, parsed31!!.protocolType.length)
            assertEquals(stateVal, parsed31.state)
            assertEquals(8, parsed31.randomNumber.length)
            assertEquals(p31[29].toInt() and 0xFF, parsed31.devType)
            assertEquals(p31[30].toInt() and 0xFF, parsed31.a1)
        }
    }

    // ------------------------------------------------------------ Commit b5fc9d9: Water QR / DeviceIdParser

    @Test
    fun deviceIdParserPrefersExplicitDeviceKeyOverGenericId() {
        forAll("DeviceIdParser priority & plus safety", trials = 300, seed = 5901L) { rng, _ ->
            val decoy = "user${rng.nextInt(1000, 9999)}"
            val realId = "DEV${rng.nextInt(10000000, 99999999)}"
            val keyName = listOf("deviceId", "device_id", "did")[rng.nextInt(3)]
            val url = "https://water.example.com/scan?id=$decoy&$keyName=$realId&extra=1"
            assertEquals(realId, DeviceIdParser.normalize(url))

            val json = """{"id":"$decoy","$keyName":"$realId"}"""
            assertEquals(realId, DeviceIdParser.normalize(json))

            // Literal '+' must not become space
            val withPlus = "A+B123456"
            assertEquals(withPlus, DeviceIdParser.normalize(withPlus))
        }
    }

    // ------------------------------------------------------------ Commit e790b08: Semver comparison

    @Test
    fun updateCheckerSemverOrderIsStrictAndRejectsGarbage() {
        forAll("UpdateChecker semver order", trials = 300, seed = 7908L) { rng, _ ->
            val a = "${rng.nextInt(0, 10)}.${rng.nextInt(0, 20)}.${rng.nextInt(0, 30)}"
            val b = "${rng.nextInt(0, 10)}.${rng.nextInt(0, 20)}.${rng.nextInt(0, 30)}"
            assertFalse("Irreflexive: $a", UpdateChecker.isNewer(a, a))
            if (UpdateChecker.isNewer(a, b)) {
                assertFalse("Asymmetric: $a vs $b", UpdateChecker.isNewer(b, a))
            }
            // Garbage/malformed versions must never falsely report update
            val bad = listOf("", "   ", "abc", "v", "1.x.2", "NaN")[rng.nextInt(6)]
            assertFalse("Malformed remote '$bad' must not be newer", UpdateChecker.isNewer(bad, a))
            assertFalse("Malformed local '$bad' must not trigger update", UpdateChecker.isNewer(a, bad))
        }
    }

    // ------------------------------------------------------------ Session Bug: KlcxkjCrypto AES & PKCS#7 1..16

    @Test
    fun klcxkjCryptoDecryptsAllValidPaddingModesAndUnpadded48ByteHexEndingInZero() {
        val keySpec = SecretKeySpec("20210118klcx@002".toByteArray(Charsets.US_ASCII), "AES")
        val pkcsCipher = Cipher.getInstance("AES/ECB/PKCS5Padding").apply { init(Cipher.ENCRYPT_MODE, keySpec) }
        val rawCipher = Cipher.getInstance("AES/ECB/NoPadding").apply { init(Cipher.ENCRYPT_MODE, keySpec) }
        val hexChars = "0123456789ABCDEF"

        forAll("KlcxkjCrypto PKCS#7 & unpadded ASCII hex", trials = 300, seed = 8601L) { rng, _ ->
            // 1) PKCS#7 padded random payload
            val bodyLen = rng.nextInt(4, 60)
            val plain = "86-" + (1..bodyLen).map { hexChars[rng.nextInt(16)] }.joinToString("")
            val enc = Base64.getEncoder().encodeToString(pkcsCipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
            assertEquals(plain, KlcxkjCrypto.decryptByAes(enc))

            // 2) Exact 48-byte unpadded ASCII ending in '0' (0x30 = 48) — previously failed!
            val unpadded48 = "86-" + (1..44).map { hexChars[rng.nextInt(16)] }.joinToString("") + "0"
            assertEquals(48, unpadded48.length)
            val enc48 = Base64.getEncoder().encodeToString(rawCipher.doFinal(unpadded48.toByteArray(Charsets.US_ASCII)))
            assertEquals(unpadded48, KlcxkjCrypto.decryptByAes(enc48))

            // 3) Corrupt non-16-byte Base64 must return null
            val corruptLen = rng.nextInt(1, 16)
            val corrupt = Base64.getEncoder().encodeToString(ByteArray(corruptLen) { 0x41 })
            assertNull("Non-16-byte ciphertext must return null", KlcxkjCrypto.decryptByAes(corrupt))
        }
    }

    // ------------------------------------------------------------ Session Bug: BLE one-tap open + 30-min reset

    @Test
    fun bleSessionAutoResetClampsBackwardClockSkewAndExpiresAt30Min() {
        forAll("BleSession 30-min reset boundary", trials = 300, seed = 3030L) { rng, _ ->
            val openedAt = rng.nextLong(1_000_000_000_000L, 2_000_000_000_000L)
            val delta = rng.nextLong(-7_200_000L, 7_200_000L)
            val now = openedAt + delta
            val session = BleSession("SN1", "AABBCCDDEEFF", "20261001", "O1", "13800138000", openedAt = openedAt)

            assertEquals(delta >= SHOWER_UI_AUTO_RESET_MS, session.isUiExpired(now))
            val rem = session.remainingUiResetMs(now)!!
            assertTrue("remainingUiResetMs must stay in 0..30m, got $rem", rem in 0L..SHOWER_UI_AUTO_RESET_MS)
            if (delta >= SHOWER_UI_AUTO_RESET_MS) assertEquals(0L, rem)
        }
    }

    @Test
    fun showerBleOneTapOpenAlwaysHandlesActiveOrUnsettledStatesAndCloseHandlesAlreadyIdle() = runBlocking {
        val auth = ShowerAuth("code", "u1", "a1", "p1", "13800138000")
        val device = ShowerDevice("SN1", "浴室", "AABBCCDDEEFF", bluetoothOnly = true)
        val keySpec = SecretKeySpec("20210118klcx@002".toByteArray(Charsets.US_ASCII), "AES")
        val encCipher = Cipher.getInstance("AES/ECB/PKCS5Padding").apply { init(Cipher.ENCRYPT_MODE, keySpec) }
        val clData = Base64.getEncoder().encodeToString(encCipher.doFinal("86-01020304".toByteArray()))

        forAll("ShowerBleController single-tap open & idle close", trials = 60, seed = 9901L) { rng, _ ->
            val initialState = listOf(0, 1, 2, 3, 4, 5, 6)[rng.nextInt(7)]
            val queue = ArrayDeque<DeviceQueryState>()
            queue.add(DeviceQueryState("20", "11223344", initialState, 0x20, 0x01))
            if (initialState != 0 && initialState != 3 && initialState != 6) {
                // After closeValve + reconnect -> either unsettled(3) or idle(0)
                val postClose = if (rng.nextBoolean()) 3 else 0
                queue.add(DeviceQueryState("20", "22334455", postClose, 0x20, 0x01))
                if (postClose == 3) queue.add(DeviceQueryState("20", "33445566", 0, 0x20, 0x01))
            } else if (initialState == 3 || initialState == 6) {
                queue.add(DeviceQueryState("20", "33445566", 0, 0x20, 0x01))
            }

            val transport = object : ShowerBleTransport {
                override val isBluetoothOn: Boolean = true
                override suspend fun connect(mac: String) = BleConnectResult.Ready
                override fun disconnect() {}
                override suspend fun query(timeoutMs: Long) = queue.removeFirstOrNull()
                override suspend fun writeRate(downData: ByteArray) = true
                override suspend fun closeValve() = true
                override suspend fun collect() = com.fengkao.timetable.data.shower.ble.BleCollectedData(
                    ByteArray(42).apply { this[0] = 0x80.toByte() }
                )
                override suspend fun writeBack(data: ByteArray) = true
            }
            val controller = ShowerBleController(
                ble = transport,
                fetchRate = { _, _, _ -> ShowerBleRate(byteArrayOf(0x01), "202610011200", "ORD1") },
                uploadBill = { _, _, _ -> ShowerBleUpload(clData) },
                reportFail = { _, _ -> },
                nowMs = { 1_790_000_000_000L },
                pauseMs = {},
            )
            val res = runBlocking { controller.open(device, auth, null) {} }
            assertTrue("Expected Opened for initialState=$initialState, got $res", res is BleOpenResult.Opened)
            assertEquals(initialState != 0, (res as BleOpenResult.Opened).settledPrevious)
        }

        // close() when meter already reached state == 0 after closeValve + reconnect must return Settled
        val closeQueue = ArrayDeque(
            listOf(
                DeviceQueryState("20", "11223344", 1, 0x20, 0x01),
                DeviceQueryState("20", "22334455", 0, 0x20, 0x01),
            )
        )
        var failReported = false
        val closeController = ShowerBleController(
            ble = object : ShowerBleTransport {
                override val isBluetoothOn = true
                override suspend fun connect(mac: String) = BleConnectResult.Ready
                override fun disconnect() {}
                override suspend fun query(timeoutMs: Long) = closeQueue.removeFirstOrNull()
                override suspend fun writeRate(downData: ByteArray) = true
                override suspend fun closeValve() = true
                override suspend fun collect(): com.fengkao.timetable.data.shower.ble.BleCollectedData? = null
                override suspend fun writeBack(data: ByteArray) = true
            },
            fetchRate = { _, _, _ -> ShowerBleRate(byteArrayOf(0x01), "d", "o") },
            uploadBill = { _, _, _ -> ShowerBleUpload(clData) },
            reportFail = { _, _ -> failReported = true },
            pauseMs = {},
        )
        val closeRes = closeController.close(BleSession("SN1", "AABBCCDDEEFF", "d", "o", auth.phone, 1L), auth)
        assertEquals(BleInspection.Settled, closeRes)
        assertFalse("Should not reportFail when already settled", failReported)
    }

    // ------------------------------------------------------------ Session Bug: Timetable conflicts & sections

    @Test
    fun scheduleConflictsPreservesAllCoursesAndPrioritizesOfficialFirst() {
        forAll("groupDayConflicts partition & official priority", trials = 300, seed = 7701L) { rng, _ ->
            val count = rng.nextInt(0, 14)
            val dayCourses = (1..count).map { i ->
                val a = rng.nextInt(1, 13)
                val b = rng.nextInt(a, minOf(14, a + 4))
                CourseBlock(
                    name = "课程$i",
                    place = "教室$i",
                    teacher = "老师$i",
                    campus = "",
                    dayOfWeek = 1,
                    startPeriod = a,
                    endPeriod = b,
                    weeks = listOf(1),
                    weeksText = "1周",
                    className = "班$i",
                    isCustom = rng.nextBoolean(),
                )
            }
            val groups = groupDayConflicts(dayCourses)
            // 1) Bijection: total courses preserved without dropping any
            assertEquals(dayCourses.size, groups.sumOf { it.courses.size })
            // 2) Adjacent groups strictly disjoint and sorted
            for (i in 0 until groups.size - 1) {
                assertTrue(
                    "Adjacent groups must not overlap: ${groups[i]} vs ${groups[i + 1]}",
                    groups[i].endPeriod < groups[i + 1].startPeriod,
                )
            }
            // 3) Each group spans exact min..max and puts official (!isCustom) before custom (isCustom)
            for (g in groups) {
                assertEquals(g.courses.minOf { it.startPeriod }, g.startPeriod)
                assertEquals(g.courses.maxOf { it.endPeriod }, g.endPeriod)
                assertEquals(g.courses.size > 1, g.hasConflict)
                if (g.courses.any { !it.isCustom }) {
                    assertFalse("Official course must lead conflict slot", g.primary.isCustom)
                }
            }
        }
    }

    @Test
    fun parseSectionsRejectsZeroAndPreservesMultiNumberSpan() {
        forAll("parseSections invariants", trials = 300, seed = 7702L) { rng, _ ->
            val segs = rng.nextInt(1, 4)
            val raw = (1..segs).joinToString(",") {
                val a = rng.nextInt(1, 15)
                val b = rng.nextInt(1, 15)
                val c = rng.nextInt(1, 15)
                if (rng.nextBoolean()) "$a-$b-$c" else "$a-$b"
            }
            val parsed = ScheduleRepository.parseSections(raw)
            assertTrue(parsed.isNotEmpty())
            for ((s, e) in parsed) {
                assertTrue("start must be >= 1, got $s from $raw", s >= 1)
                assertTrue("start <= end violated: $s..$e from $raw", s <= e)
            }
        }
        assertEquals(listOf(2 to 2), ScheduleRepository.parseSections("0-2"))
        assertEquals(listOf(1 to 3), ScheduleRepository.parseSections("1-2-3"))
        assertEquals(listOf(1 to 2, 5 to 6), ScheduleRepository.parseSections("1-2,5-6"))

        // Official vs Custom courses with identical metadata must have distinct stableKeys
        val official = CourseBlock("高数", "A101", "张", "", 1, 1, 2, listOf(1), "1周", "", isCustom = false)
        val custom = official.copy(isCustom = true)
        assertNotEquals(official.stableKey, custom.stableKey)

        // Merged courses must not drop distinct weeksText
        val json = """{"courses":[
            {"course":"高数","place":"A101","teacher":"张","week_day":1,"section":"1-2","weeks_arr":[1,2],"weeks_text":"1-2周","class_name":"1班"},
            {"course":"高数","place":"A101","teacher":"张","week_day":1,"section":"1-2","weeks_arr":[5,6],"weeks_text":"5-6周","class_name":"1班"}
        ]}"""
        val sched = ScheduleRepository.parseBridgeJsonStatic(json, "u1", TermSpec(2026, 1))!!
        assertEquals(1, sched.courses.size)
        assertEquals(listOf(1, 2, 5, 6), sched.courses[0].weeks)
        assertTrue(sched.courses[0].weeksText.contains("5-6周"))
    }

    // ------------------------------------------------------------ Session Bug: Theme Contrast & Polarity

    @Test
    fun allTenThemesAndCustomFallbackMaintainHighContrastInBothModes() {
        fun luma(c: androidx.compose.ui.graphics.Color): Float =
            0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

        try {
            ThemePreference.customBackdropPath = ""
            runtimeBackdropLuma = null
            for (theme in BackdropTheme.entries) {
                for (dark in listOf(true, false)) {
                    updateThemeDark(dark)
                    updateBackdropTheme(theme)
                    val skyLuma = luma(SkyInkPrimary)
                    if (EffectiveSkyTopIsDark) {
                        assertTrue("${theme.title} dark=$dark skyTopDark=true must use light ink, got $skyLuma", skyLuma >= 0.80f)
                    } else {
                        assertTrue("${theme.title} dark=$dark skyTopDark=false must use dark ink, got $skyLuma", skyLuma <= 0.25f)
                    }
                    // Specifically verify LucentMist Light mode is NEVER white-on-white
                    if (theme == BackdropTheme.LucentMist && !dark) {
                        assertFalse("LucentMist Light must have light sky top", EffectiveSkyTopIsDark)
                        assertTrue("LucentMist Light SkyInkPrimary must be dark, got $skyLuma", skyLuma <= 0.25f)
                    }
                    val whLuma = luma(weekHeaderInkSet().primary)
                    assertTrue(whLuma <= 0.25f || whLuma >= 0.85f)
                    for (y in 0..10) {
                        val axLuma = luma(axisInkSetForScreenY(y / 10f).primary)
                        assertTrue(axLuma <= 0.25f || axLuma >= 0.85f)
                    }
                }
            }

            // Missing custom image fallback on dark StardustRim must keep light ink on pitch-black fallback
            updateThemeDark(false)
            updateBackdropTheme(BackdropTheme.StardustRim)
            ThemePreference.customBackdropPath = "/nonexistent/bg.jpg"
            runtimeBackdropLuma = BackdropLumaProfile(
                theme = BackdropTheme.StardustRim,
                isDark = false,
                showTexture = true,
                leftAxisBins = FloatArray(8) { 0.03f },
                headerLuma = 0.03f,
                customImagePath = "",
                requestedCustomPath = "/nonexistent/bg.jpg",
            )
            assertTrue("Fallback pitch-black backdrop must report EffectiveSkyTopIsDark=true", EffectiveSkyTopIsDark)
            assertTrue("SkyInkPrimary must be light on pitch-black fallback", luma(SkyInkPrimary) >= 0.85f)
        } finally {
            ThemePreference.customBackdropPath = ""
            runtimeBackdropLuma = null
            updateThemeDark(true)
            updateBackdropTheme(BackdropTheme.StardustRim)
        }
    }
}
