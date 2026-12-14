// Adapted from yehu-imei/linyu (MIT license).
package com.fengkao.timetable.data.shower.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/** 连接结果。**必须区分「连上了但不是水控设备」**——见 [NoService] */
sealed interface BleConnectResult {
    /** 已就绪，可以发命令 */
    data object Ready : BleConnectResult

    /**
     * 连上了，但设备上**没有 FF00/FF01/FF02 服务**。
     *
     * 这只有一个解释：**它根本不是水控设备**（不是蓝牙表）。
     * 上层据此可以**自动撤销**「这台需要蓝牙」的标记，避免以后每次白试。
     *
     * ⚠️ 和普通的连接失败（超时 / 连不上）**不是一回事**：
     * 那种情况设备可能确实是蓝牙表，只是走远了或正忙，标记要保留。
     */
    data object NoService : BleConnectResult

    /** 连接失败（找不到设备、超时、系统异常等） */
    data class Failed(val reason: String) : BleConnectResult
}

/**
 * 蓝牙水表的 GATT 连接管理。
 *
 * ## 与 `BluetoothScanner` 的分工
 *
 * `BluetoothScanner` 只负责**发现**设备（拿 MAC）；这个类负责**连接与控制**。
 * 两者互不依赖——已经有 MAC 时直接连即可，不需要再扫一遍。
 *
 * ## 设计：把回调包成挂起函数
 *
 * BLE 的天生形态是回调，直接写业务流程会变成多层嵌套 + 状态标志，
 * 极难维护（参考实现里就有一堆 `xxxInFlight` 布尔量）。
 * 这里把每个操作包成 **suspend 函数**，用 [CompletableDeferred] / [Channel]
 * 等结果，上层就能按顺序写：
 *
 * ```kotlin
 * val st = ble.query() ?: return fail()
 * val rate = api.rateOrder(...) ?: return fail()
 * if (!ble.writeRate(rate)) return fail()
 * ```
 *
 * ## 协议要点（详见 [BleFrame]）
 *
 * | 命令 | 用途 | 应答 |
 * |---|---|---|
 * | `0x23` | 查询状态 | payload ≥31B：`p[19]`=protocolType、`p[24..27]`=randomNumber、`p[28]`=state |
 * | `0x21` | 下发费率包 | `payload[0] == 0x80` 表示成功 |
 * | `0x22` | 关阀 | `payload[0] == 0x80` 表示成功 |
 * | `0x85` | 采集消费数据 | payload 即 xfData |
 * | `0x86` | 写回设备存储 | `payload[0] == 0x80` 表示成功 |
 *
 * ## ⚠️ 调用前必须已有蓝牙权限
 *
 * `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT`（Android 12+）由上层负责申请，
 * 这里只做 `@SuppressLint` 不做检查——权限没给会在系统层抛 SecurityException。
 */
@SuppressLint("MissingPermission")
class BleController(private val context: Context) {

    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("0000FF00-0000-1000-8000-00805F9B34FB")
        val NOTIFY_UUID: UUID = UUID.fromString("0000FF01-0000-1000-8000-00805F9B34FB")
        val WRITE_UUID: UUID = UUID.fromString("0000FF02-0000-1000-8000-00805F9B34FB")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        /** 单次写入分片大小。BLE 默认 MTU 23，减去 3 字节头就是 20 */
        private const val CHUNK = 20

        /** 分片之间要留点时间，写太快设备会丢 */
        private const val CHUNK_GAP_MS = 20L

        const val CMD_QUERY = 0x23
        const val CMD_RATE = 0x21
        const val CMD_CLOSE = 0x22
        const val CMD_COLLECT = 0x85
        const val CMD_COLLECT_ALT = 0xFB
        const val CMD_WRITE_BACK = 0x86
        const val CMD_WRITE_BACK_ALT = 0xFA

        /** 应答里表示「成功」的字节 */
        private const val ACK_OK = 0x80

        const val DEFAULT_TIMEOUT_MS = 8_000L
    }

    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    @Volatile private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null

    private data class IncomingFrame(val cmd: Int, val payload: ByteArray, val rawWire: ByteArray)

    /** 收到的帧（cmd + payload + 原始线上帧）。用 Channel 而非回调，上层可以直接 await */
    private val incoming = Channel<IncomingFrame>(Channel.UNLIMITED)

    /** 累积收到的字节，按 `0x0A` 切帧——一帧可能分多次通知到达 */
    private val rxBuf = java.io.ByteArrayOutputStream()

    private var notifySignal: CompletableDeferred<Boolean>? = null
    private var writeSignal: CompletableDeferred<Boolean>? = null

    @Volatile private var ready = false

    /** 本次连接是否遇到「连上了但没水控服务」——用于区分设备类型猜错的场景 */
    @Volatile private var sawNoService = false

    val isBluetoothOn: Boolean get() = adapter?.isEnabled == true

    // ════════════════════════════════════════════
    //  连接
    // ════════════════════════════════════════════

    /**
     * 把各种写法的 MAC 归一化成 `getRemoteDevice` 要求的格式。
     *
     * ## ⚠️ 这里踩过坑：两种格式要求是**相反**的
     *
     * - 服务端接口（`rateOrder` 的 `macAddress` 参数）要 **无冒号**：`AABBCCDDEEFF`
     * - `BluetoothAdapter.getRemoteDevice()` 要 **带冒号**：`C4:7F:0E:DD:D7:C0`
     *
     * 之前上层把冒号去掉后直接传进来，`getRemoteDevice` 抛异常，
     * 日志里就是「MAC 非法 AABBCCDDEEFF」——**12 位十六进制它不认**。
     *
     * 归一化放在这里做（而不是让每个调用方自己拼），是因为**只有这一层知道
     * `getRemoteDevice` 的要求**；上层只管传服务端给的那个值。
     *
     * @return 带冒号的大写 MAC；长度不对时返回 null
     */
    private fun normalizeMac(raw: String): String? {
        val plain = raw.replace(":", "").replace("-", "").uppercase()
        if (plain.length != 12 || !plain.all { it in "0123456789ABCDEF" }) return null
        return plain.chunked(2).joinToString(":")
    }

    /**
     * 连接到指定 MAC，并等到「服务发现 + 通知开启」全部就绪。
     *
     * @param mac 服务端给的 MAC（**可带冒号也可不带**，内部会归一化）
     *
     * ⚠️ 只有返回 [BleConnectResult.Ready] 才能发命令。刚 connected 就写，
     * 特征还没拿到，会静默失败（`writeCharacteristic` 返回 false，但很容易被忽略）。
     */
    suspend fun connect(mac: String, timeoutMs: Long = 15_000L): BleConnectResult {
        val a = adapter ?: return BleConnectResult.Failed("本机没有蓝牙适配器")
        if (!a.isEnabled) return BleConnectResult.Failed("蓝牙未开启")

        val normalized = normalizeMac(mac)
            ?: return BleConnectResult.Failed("设备地址无效")

        val device = try {
            a.getRemoteDevice(normalized)
        } catch (_: Throwable) {
            return BleConnectResult.Failed("设备地址无效")
        }

        // 先清干净，避免上一次的残留状态影响这一次
        disconnect()
        ready = false
        sawNoService = false
        val notifyDone = CompletableDeferred<Boolean>()
        notifySignal = notifyDone

        return try {
            withTimeout(timeoutMs) {
                gatt = device.connectGatt(context, false, callback)
                // 等「通知已开启」——这才是真正可用的时刻
                if (notifyDone.await()) BleConnectResult.Ready
                else if (sawNoService) BleConnectResult.NoService
                else BleConnectResult.Failed("连接中断")
            }
        } catch (_: TimeoutCancellationException) {
            // 超时前如果已经发现「没有水控服务」，也算 NoService
            if (sawNoService) BleConnectResult.NoService
            else BleConnectResult.Failed("连接超时，请靠近设备后重试")
        } catch (t: CancellationException) {
            throw t
        } catch (_: Throwable) {
            BleConnectResult.Failed("蓝牙连接异常")
        } finally {
            notifySignal = null
            if (sawNoService || !ready) disconnect()
        }
    }

    fun disconnect() {
        ready = false
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
        gatt = null
        writeChar = null
        synchronized(rxBuf) { rxBuf.reset() }
        // 把还挂着的等待都放掉，别让上层协程悬着
        notifySignal?.takeIf { !it.isCompleted }?.complete(false)
        writeSignal?.takeIf { !it.isCompleted }?.complete(false)
    }

    // ════════════════════════════════════════════
    //  收发
    // ════════════════════════════════════════════

    /**
     * 发送已编码好的线上帧，并等待匹配命令字的应答帧。
     *
     * @return 应答帧（含 payload 与原始线上帧）；超时或写入失败返回 null
     */
    private suspend fun sendWireAndAwait(
        wire: ByteArray,
        replyCmds: Set<Int>,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): IncomingFrame? {
        if (!ready) return null

        // ⚠️ **先清残留、再发命令**——顺序不能反。
        // 设备会**主动推帧**（上一笔未结算交易的 0x22+0x85，即官方「蓝牙重连自动结算」
        // 的设备侧机制）。如果先 write 再 drain，写命令与等应答之间的窗口里到达的
        // 主动推帧会被误当成**本次命令的应答**：2026-09-29 实测，上一笔的消费数据
        // 被用这一笔的会话上传，服务端对不上账，报 170「签名错误」。
        drainIncoming()

        if (!write(wire)) return null
        return try {
            withTimeout(timeoutMs) {
                while (true) {
                    val frame = incoming.receive()
                    if (frame.cmd in replyCmds) return@withTimeout frame
                }
                @Suppress("UNREACHABLE_CODE") null
            }
        } catch (_: TimeoutCancellationException) {
            null
        }
    }

    /**
     * 发一条命令并**等对应 cmd 的应答帧**。
     *
     * @return 应答 payload；超时或写入失败返回 null
     */
    private suspend fun sendAndAwait(
        cmd: Int,
        data: ByteArray = ByteArray(0),
        replyCmd: Int = cmd,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): ByteArray? = sendWireAndAwait(BleFrame.cmdToWire(cmd, data), setOf(replyCmd), timeoutMs)?.payload

    /** 查询设备状态（`0x23`）。返回 null 表示无有效应答或不支持该载荷格式。 */
    suspend fun query(timeoutMs: Long = DEFAULT_TIMEOUT_MS): DeviceQueryState? {
        val p = sendAndAwait(CMD_QUERY, data = DeviceQueryParser.requestData(), timeoutMs = timeoutMs)
            ?: return null
        return DeviceQueryParser.parse(p)
    }

    /**
     * 下发费率包（`0x21`）。
     *
     * ⚠️ 这是**真正开阀**的一步。`downData` 必须来自服务端的 `rateOrder` 应答，
     * 不能自己造——写错可能多扣钱或损坏设备。
     *
     * 新版 `/order/bluetooth/app/downRate/rateOrder` 直接返回完整线上帧（`#...\\n`），
     * 此时直接写入 BLE（与官方 `CmdBleUtils.downFateToDev` 一致）；旧版纯载荷则自动封装。
     *
     * @param downData 费率包原始字节（由服务端返回的 hex 串解码而来）
     */
    suspend fun writeRate(downData: ByteArray, timeoutMs: Long = DEFAULT_TIMEOUT_MS): Boolean {
        val p = if (BleFrame.isWireFrame(downData)) {
            val replyCmd = BleFrame.parseWire(downData)?.let(BleFrame::cmdOf) ?: CMD_RATE
            sendWireAndAwait(downData, setOf(replyCmd, CMD_RATE), timeoutMs)?.payload
        } else {
            sendAndAwait(CMD_RATE, downData, timeoutMs = timeoutMs)
        } ?: return false
        return p.isNotEmpty() && (p[0].toInt() and 0xFF) == ACK_OK
    }

    /** 关阀（`0x22`），SDK使用一个零字节表示无参数。 */
    suspend fun closeValve(timeoutMs: Long = DEFAULT_TIMEOUT_MS): Boolean {
        val p = sendAndAwait(CMD_CLOSE, data = byteArrayOf(0), timeoutMs = timeoutMs) ?: return false
        return p.isNotEmpty() && (p[0].toInt() and 0xFF) == ACK_OK
    }

    /**
     * 采集消费数据（`0x85`）。
     *
     * 同时保留载荷与原始线上帧文本（`#...`，不含 `\\n`），供新版结算接口上传 `xfData`。
     */
    suspend fun collect(timeoutMs: Long = DEFAULT_TIMEOUT_MS): BleCollectedData? {
        val frame = sendWireAndAwait(
            BleFrame.cmdToWire(CMD_COLLECT, byteArrayOf(0)),
            setOf(CMD_COLLECT, CMD_COLLECT_ALT),
            timeoutMs = timeoutMs
        ) ?: return null
        return BleCollectedData(frame.payload, BleFrame.wireFrameText(frame.rawWire))
    }

    /**
     * 把结算结果写回设备存储（`0x86` / `0xFA`）。
     *
     * 新版 `/order/bluetooth/app/upload/data` 返回的 `clData` 解码后已是完整线上帧，
     * 直接写入（与官方 `CmdBleUtils.fanhuicunchu` 一致）；旧版纯载荷则走 `0x86` 封装。
     */
    suspend fun writeBack(data: ByteArray, timeoutMs: Long = DEFAULT_TIMEOUT_MS): Boolean {
        val p = if (BleFrame.isWireFrame(data)) {
            val replyCmd = BleFrame.parseWire(data)?.let(BleFrame::cmdOf) ?: CMD_WRITE_BACK
            sendWireAndAwait(data, setOf(replyCmd, CMD_WRITE_BACK, CMD_WRITE_BACK_ALT), timeoutMs)?.payload
        } else {
            sendAndAwait(CMD_WRITE_BACK, data, timeoutMs = timeoutMs)
        } ?: return false
        return p.isNotEmpty() && (p[0].toInt() and 0xFF) == ACK_OK
    }

    /** 丢掉还没被取走的帧 */
    private fun drainIncoming() {
        while (incoming.tryReceive().isSuccess) Unit
    }
    // ════════════════════════════════════════════
    //  写入（分片）
    // ════════════════════════════════════════════

    /**
     * 把线上帧分片写入。
     *
     * ⚠️ 必须**分片**且**逐片等回执**：BLE 单次写入上限是 MTU-3（默认 20 字节），
     * 一帧 HEX 文本动辄上百字节，一次性写只会失败；而连续写不等回执，
     * 设备侧会丢片。
     */
    private suspend fun write(wire: ByteArray): Boolean {
        val c = writeChar ?: return false
        val g = gatt ?: return false

        var offset = 0
        while (offset < wire.size) {
            val len = minOf(CHUNK, wire.size - offset)
            val chunk = wire.copyOfRange(offset, offset + len)
            val signal = CompletableDeferred<Boolean>()
            writeSignal = signal

            val accepted = try {
                writeChunk(g, c, chunk)
            } catch (_: Throwable) {
                writeSignal = null
                return false
            }
            if (!accepted) {
                writeSignal = null
                return false
            }
            val ok = try {
                withTimeout(3_000L) { signal.await() }
            } catch (_: TimeoutCancellationException) {
                writeSignal = null
                return false
            }
            writeSignal = null
            if (!ok) return false

            offset += len
            if (offset < wire.size) kotlinx.coroutines.delay(CHUNK_GAP_MS)
        }
        return true
    }

    /** 兼容各 API 版本的写入调用 */
    private fun writeChunk(
        g: BluetoothGatt,
        c: BluetoothGattCharacteristic,
        chunk: ByteArray
    ): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        // ⚠️ Android 13+ 这个重载返回的是 BluetoothStatusCodes，**不是** BluetoothGatt.GATT_SUCCESS
        // （后者是旧 API 的返回值）。混用会被 Lint 判 WrongConstant；虽然两者数值恰好都是 0、
        // 实际比较能过，但语义不对，统一用 BluetoothStatusCodes。
        g.writeCharacteristic(c, chunk, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) ==
            android.bluetooth.BluetoothStatusCodes.SUCCESS
    } else {
        @Suppress("DEPRECATION")
        c.value = chunk
        @Suppress("DEPRECATION")
        c.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        @Suppress("DEPRECATION")
        g.writeCharacteristic(c)
    }

    // ════════════════════════════════════════════
    //  GATT 回调
    // ════════════════════════════════════════════

    private val callback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (g !== gatt) return
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    runCatching { g.discoverServices() }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    ready = false
                    notifySignal?.takeIf { !it.isCompleted }?.complete(false)
                    writeSignal?.takeIf { !it.isCompleted }?.complete(false)
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (g !== gatt) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                notifySignal?.takeIf { !it.isCompleted }?.complete(false)
                return
            }
            val svc = g.getService(SERVICE_UUID)
            val notify = svc?.getCharacteristic(NOTIFY_UUID)
            val write = svc?.getCharacteristic(WRITE_UUID)
            if (svc == null || notify == null || write == null) {
                sawNoService = true
                notifySignal?.takeIf { !it.isCompleted }?.complete(false)
                return
            }
            writeChar = write
            runCatching { g.setCharacteristicNotification(notify, true) }

            val cccd = notify.getDescriptor(CCCD_UUID)
            if (cccd == null) {
                notifySignal?.takeIf { !it.isCompleted }?.complete(false)
                return
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(cccd)
                }
            }.onFailure {
                notifySignal?.takeIf { !it.isCompleted }?.complete(false)
            }
        }

        override fun onDescriptorWrite(
            g: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (g !== gatt) return
            val ok = status == BluetoothGatt.GATT_SUCCESS
            ready = ok
            notifySignal?.takeIf { !it.isCompleted }?.complete(ok)
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (g !== gatt) return
            writeSignal?.takeIf { !it.isCompleted }?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (g !== gatt) return
            val bytes = characteristic.value ?: return
            appendAndDispatch(bytes)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (g !== gatt) return
            appendAndDispatch(value)
        }
    }

    /** 累积字节并按 `0x0A` 切出完整帧（限制残余缓存上限 4KB，防止异常噪声导致无限增长） */
    private fun appendAndDispatch(bytes: ByteArray) {
        val frames = mutableListOf<ByteArray>()
        synchronized(rxBuf) {
            rxBuf.write(bytes)
            val all = rxBuf.toByteArray()
            var start = 0
            for (i in all.indices) {
                if (all[i].toInt() and 0xFF == BleFrame.WIRE_END) {
                    frames += all.copyOfRange(start, i + 1)
                    start = i + 1
                }
            }
            rxBuf.reset()
            val remain = all.size - start
            if (remain in 1..4096) rxBuf.write(all, start, remain)
        }
        for (f in frames) {
            val frame = BleFrame.parseWire(f) ?: continue
            val cmd = BleFrame.cmdOf(frame)
            val payload = BleFrame.payloadOf(frame) ?: ByteArray(0)
            incoming.trySend(IncomingFrame(cmd, payload, f))
        }
    }
}
