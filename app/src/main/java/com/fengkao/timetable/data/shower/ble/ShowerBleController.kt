package com.fengkao.timetable.data.shower.ble

import android.content.Context
import com.fengkao.timetable.data.shower.ShowerApi
import com.fengkao.timetable.data.shower.ShowerAuth
import com.fengkao.timetable.data.shower.ShowerDevice
import com.fengkao.timetable.data.shower.ShowerSessionExpired
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/** 30 分钟后自动把本地界面状态刷新回未开水（不主动发蓝牙关水，仅重置显示）。 */
const val SHOWER_UI_AUTO_RESET_MS: Long = 30L * 60L * 1000L

/** Local transaction details are persisted before the command that may open the valve. */
data class BleSession(
    val sn: String,
    val mac: String,
    val consumeDate: String,
    val orderNo: String,
    val accountPhone: String = "",
    val openedAt: Long = 0L,
) {
    fun isUiExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        openedAt > 0L && nowMs - openedAt >= SHOWER_UI_AUTO_RESET_MS

    /** Clamp to 0..SHOWER_UI_AUTO_RESET_MS so backward wall-clock skew cannot delay reset by hours. */
    fun remainingUiResetMs(nowMs: Long = System.currentTimeMillis()): Long? =
        if (openedAt <= 0L) null else (openedAt + SHOWER_UI_AUTO_RESET_MS - nowMs).coerceIn(0L, SHOWER_UI_AUTO_RESET_MS)

    fun json() = JSONObject()
        .put("sn", sn)
        .put("mac", mac)
        .put("consumeDate", consumeDate)
        .put("orderNo", orderNo)
        .put("accountPhone", accountPhone)
        .put("openedAt", openedAt)

    companion object {
        fun from(json: JSONObject) = BleSession(
            json.getString("sn"),
            json.getString("mac"),
            json.optString("consumeDate"),
            json.optString("orderNo"),
            json.optString("accountPhone"),
            json.optLong("openedAt", 0L),
        )
    }
}

sealed interface BleOpenResult {
    data class Opened(val session: BleSession, val settledPrevious: Boolean = false) : BleOpenResult
    data class Resumed(val session: BleSession) : BleOpenResult
    data class Recovered(val message: String) : BleOpenResult
    data class Unconfirmed(val message: String) : BleOpenResult
    data class Failed(val message: String) : BleOpenResult
}

sealed interface BleInspection {
    data object Running : BleInspection
    data object Settled : BleInspection
    data class Pending(val message: String) : BleInspection
}

/** 采集到的消费数据：载荷用于本地校验，原始线上帧文本（`#...`）用于新版结算接口上传。 */
data class BleCollectedData(val payload: ByteArray, val rawFrameText: String? = null)

internal interface ShowerBleTransport {
    val isBluetoothOn: Boolean
    suspend fun connect(mac: String): BleConnectResult
    fun disconnect()
    suspend fun query(timeoutMs: Long = BleController.DEFAULT_TIMEOUT_MS): DeviceQueryState?
    suspend fun writeRate(downData: ByteArray): Boolean
    suspend fun closeValve(): Boolean
    suspend fun collect(): BleCollectedData?
    suspend fun writeBack(data: ByteArray): Boolean
}

private class AndroidBleTransport(context: Context) : ShowerBleTransport {
    private val ble = BleController(context)
    override val isBluetoothOn: Boolean get() = ble.isBluetoothOn
    override suspend fun connect(mac: String): BleConnectResult = ble.connect(mac)
    override fun disconnect() = ble.disconnect()
    override suspend fun query(timeoutMs: Long): DeviceQueryState? = ble.query(timeoutMs)
    override suspend fun writeRate(downData: ByteArray): Boolean = ble.writeRate(downData)
    override suspend fun closeValve(): Boolean = ble.closeValve()
    override suspend fun collect(): BleCollectedData? = ble.collect()
    override suspend fun writeBack(data: ByteArray): Boolean = ble.writeBack(data)
}

/** Based on LinYu's MIT-licensed FF00/FF01/FF02 protocol implementation. */
class ShowerBleController internal constructor(
    private val ble: ShowerBleTransport,
    private val fetchRate: suspend (ShowerAuth, ShowerDevice, DeviceQueryState) -> com.fengkao.timetable.data.shower.ShowerBleRate,
    private val uploadBill: suspend (ShowerAuth, DeviceQueryState, BleCollectedData) -> com.fengkao.timetable.data.shower.ShowerBleUpload,
    private val reportFail: suspend (ShowerAuth, String) -> Unit,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val pauseMs: suspend (Long) -> Unit = { delay(it) },
) {
    constructor(context: Context, api: ShowerApi) : this(
        ble = AndroidBleTransport(context),
        fetchRate = { auth, device, state -> withContext(Dispatchers.IO) { api.bleRate(auth, device, state) } },
        uploadBill = { auth, state, collected ->
            withContext(Dispatchers.IO) { api.bleUpload(auth, state, collected.payload, collected.rawFrameText) }
        },
        reportFail = { auth, consumeDate -> withContext(Dispatchers.IO) { api.bleFail(auth, consumeDate) } },
    )

    fun disconnect() = ble.disconnect()
    val isBluetoothOn get() = ble.isBluetoothOn

    private suspend fun connect(mac: String): String? = when (val result = ble.connect(mac)) {
        BleConnectResult.Ready -> null
        BleConnectResult.NoService -> "设备没有蓝牙水控服务，请检查绑定的设备"
        is BleConnectResult.Failed -> result.reason
    }

    private suspend fun reconnect(mac: String): String? {
        ble.disconnect()
        pauseMs(300L)
        var error = connect(mac)
        if (error != null) {
            pauseMs(500L)
            error = connect(mac)
        }
        return error
    }

    /** 结算写回后重新查询表端，拿到全新的 state=0 与 randomNumber 以便继续直接开水。 */
    private suspend fun refreshIdleState(mac: String): DeviceQueryState? {
        pauseMs(250L)
        ble.query()?.takeIf { it.state == 0 }?.let { return it }
        if (reconnect(mac) != null) return null
        return ble.query()?.takeIf { it.state == 0 }
    }

    suspend fun open(device: ShowerDevice, auth: ShowerAuth, previous: BleSession?,
        onPrepared: (BleSession) -> Unit): BleOpenResult {
        require(previous == null || previous.isUiExpired(nowMs()) || previous.accountPhone.isBlank() || previous.accountPhone == auth.phone) {
            "请使用开水时的账户"
        }
        if (!device.controlMac.matches(Regex("[0-9A-F]{12}"))) return BleOpenResult.Failed("设备蓝牙地址无效，请重新绑定")
        connect(device.controlMac)?.let { return BleOpenResult.Failed(it) }
        var state = ble.query() ?: run {
            ble.disconnect()
            return BleOpenResult.Failed("设备未响应，请靠近热水器重试")
        }
        var settledPrevious = false
        if (state.state != 0) {
            if (state.state != 3 && state.state != 6) {
                // 水表仍处于正在使用状态：自动先关阀，再按协议重连结算上一笔，然后直接开水。
                if (!ble.closeValve()) {
                    ble.disconnect()
                    return BleOpenResult.Failed("未能关闭上一笔用水，请靠近热水器重试")
                }
                // LinYu observed that collecting on the original connection can produce an invalid bill.
                reconnect(device.controlMac)?.let {
                    return BleOpenResult.Failed("已关闭上一笔用水，但重连结算失败，请重试")
                }
                state = ble.query() ?: run {
                    ble.disconnect()
                    return BleOpenResult.Failed("已关闭上一笔用水，但设备未响应，请重试")
                }
                if (state.state != 0 && state.state != 3 && state.state != 6) {
                    ble.disconnect()
                    return BleOpenResult.Failed("设备仍在用水，请靠近热水器重试")
                }
            }
            if (state.state == 3 || state.state == 6) {
                val settleError = settle(state, auth)
                if (settleError != null) {
                    ble.disconnect()
                    return BleOpenResult.Failed(settleError)
                }
                settledPrevious = true
                state = refreshIdleState(device.controlMac) ?: run {
                    ble.disconnect()
                    return BleOpenResult.Recovered("上一笔用水已结算，请靠近后重试开水")
                }
            } else {
                settledPrevious = true
            }
        }
        val rate = try { fetchRate(auth, device, state) }
            catch (e: CancellationException) { throw e }
            catch (e: ShowerSessionExpired) { throw e }
            catch (e: Exception) {
                ble.disconnect()
                return BleOpenResult.Failed(e.message ?: "获取蓝牙费率失败")
            }
        val session = BleSession(device.sn, device.controlMac, rate.consumeDate, rate.orderNo, auth.phone, openedAt = nowMs())
        onPrepared(session)
        // From here on a timeout is unknown, never a safe retry.
        return if (ble.writeRate(rate.data)) BleOpenResult.Opened(session, settledPrevious = settledPrevious)
        else BleOpenResult.Unconfirmed("开水指令已发送，但设备未确认。请核对水流后刷新状态")
    }

    /** Read-only confirmation: do not send another rate or settle a bill while waiting. */
    suspend fun confirmRunning(session: BleSession, auth: ShowerAuth): Boolean {
        require(session.accountPhone.isBlank() || session.accountPhone == auth.phone) { "请使用开水时的账户" }
        if (connect(session.mac) != null) return false
        val state = ble.query(timeoutMs = 1_000) ?: return false
        return state.state != 0 && state.state != 3 && state.state != 6
    }

    suspend fun inspect(session: BleSession, auth: ShowerAuth): BleInspection {
        require(session.accountPhone.isBlank() || session.accountPhone == auth.phone) { "请使用开水时的账户" }
        connect(session.mac)?.let { return BleInspection.Pending(it) }
        val state = ble.query() ?: return BleInspection.Pending("设备未响应，请靠近后重试")
        return when (state.state) {
            0 -> BleInspection.Settled
            3, 6 -> {
                val error = settle(state, auth)
                if (error == null) BleInspection.Settled else BleInspection.Pending(error)
            }
            else -> BleInspection.Running
        }
    }

    suspend fun close(session: BleSession, auth: ShowerAuth): BleInspection {
        require(session.accountPhone.isBlank() || session.accountPhone == auth.phone) { "请使用开水时的账户" }
        connect(session.mac)?.let { return BleInspection.Pending(it) }
        val before = ble.query() ?: return BleInspection.Pending("设备未响应，未发送关水指令")
        if (before.state == 0) return BleInspection.Settled
        if (before.state == 3 || before.state == 6) {
            val error = settle(before, auth)
            return if (error == null) BleInspection.Settled else BleInspection.Pending(error)
        }
        if (!ble.closeValve()) return BleInspection.Pending("关水未确认，请检查水流并重试")
        // LinYu observed that collecting on the original connection can produce an invalid bill.
        if (reconnect(session.mac) != null) return BleInspection.Pending("水已关闭，但结算未完成；靠近设备后点击重试")
        val after = ble.query() ?: return BleInspection.Pending("水已关闭，但结算状态未确认")
        if (after.state == 0) return BleInspection.Settled
        val settleError = settle(after, auth)
        if (settleError != null) {
            runCatching { reportFail(auth, session.consumeDate) }
            return BleInspection.Pending("水已关闭，但结算未完成：$settleError")
        }
        return BleInspection.Settled
    }

    private suspend fun settle(state: DeviceQueryState, auth: ShowerAuth): String? {
        val collected = ble.collect()?.takeIf { it.payload.isNotEmpty() } ?: return "未能读取设备消费数据"
        val upload = try { uploadBill(auth, state, collected) }
            catch (e: CancellationException) { throw e }
            catch (e: ShowerSessionExpired) { throw e }
            catch (e: Exception) { return e.message ?: "结算上传失败" }
        // 新版 /order/bluetooth/app/upload/data 直接返回完整线上帧 HEX（与 downData 同格式）；
        // 若不是线上帧，再按旧版 AES Base64 (`<前缀>-<dataHex>`) 兼容解密。
        val back = BleFrame.fromHex(upload.clData)?.takeIf(BleFrame::isWireFrame)
            ?: KlcxkjCrypto.decryptByAes(upload.clData)
                ?.substringAfter('-', "")
                ?.let(BleFrame::fromHex)
                ?.takeIf { it.isNotEmpty() }
            ?: return "结算已上传，但写回数据无效，请重试"
        return if (ble.writeBack(back)) null else "结算已上传，但设备写回失败，请重试"
    }
}
