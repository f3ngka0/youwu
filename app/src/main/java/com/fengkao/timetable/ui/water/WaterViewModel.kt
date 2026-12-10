package com.fengkao.timetable.ui.water

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fengkao.timetable.data.water.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class WaterUiState(
    val loggedIn: Boolean = false,
    val configured: Boolean = false,
    val phone: String = "",
    val graphCode: String = "",
    val smsCode: String = "",
    val captcha: Bitmap? = null,
    val busy: Boolean = false,
    val smsSeconds: Int = 0,
    val devices: List<WaterDevice> = emptyList(),
    val selectedId: String = "",
    val message: String? = null,
    val error: Boolean = false,
    val startSeconds: Int = 0,
    val refreshFailed: Boolean = false,
) {
    val device: WaterDevice? get() = devices.firstOrNull { it.id == selectedId }
    val validPhone: Boolean get() = phone.matches(Regex("^1\\d{10}$"))
}

class WaterViewModel(application: Application) : AndroidViewModel(application) {
    private val api = WaterApi()
    private val store = WaterStore(application)
    private var token = ""
    private var captchaKey = ""
    private var smsPhone = ""
    private val _state = MutableStateFlow(WaterUiState(configured = api.configured))
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val savedToken = store.token()
            val savedPhone = store.phone()
            val savedDevices = store.devices()
            val savedSelected = store.selectedId()
            token = savedToken
            _state.update {
                if (it.busy) it else it.copy(
                    loggedIn = savedToken.isNotBlank(),
                    phone = it.phone.ifBlank { savedPhone },
                    devices = savedDevices,
                    selectedId = savedSelected,
                )
            }
        }
    }

    private companion object {
        /** 钱包支付失败、可改走支付宝免密的业务码：-82 需要支付、-88 未签约代扣、-20 未绑定一卡通。 */
        val PAYMENT_FALLBACK_CODES = setOf(-82, -88, -20)
        val VALID_DEVICE_ID_REGEX = Regex("[A-Za-z0-9][A-Za-z0-9_-]{5,63}")
    }

    /** 仅移除喝水凭据，保留同一账户的默认设备，不影响其他服务。 */
    fun logout() {
        if (_state.value.busy) return
        runAction {
            withContext(Dispatchers.IO) { store.expire() }
            token = ""; captchaKey = ""; smsPhone = ""
            _state.update { it.copy(loggedIn = false, captcha = null, graphCode = "", smsCode = "", message = "已退出喝水账户") }
        }
    }

    fun enter() {
        val stored = store.token()
        token = stored
        if (stored.isBlank()) {
            _state.update { it.copy(loggedIn = false) }
        } else {
            _state.update { it.copy(loggedIn = true, phone = store.phone(), devices = store.devices(), selectedId = store.selectedId()) }
            refresh()
        }
    }
    fun phone(value: String) {
        captchaKey = ""
        smsPhone = ""
        _state.update { it.copy(phone = value.filter(Char::isDigit).take(11), captcha = null, graphCode = "", smsCode = "", message = null) }
    }
    fun graph(value: String) { _state.update { it.copy(graphCode = value.trim().take(12)) } }
    fun sms(value: String) { _state.update { it.copy(smsCode = value.filter(Char::isDigit).take(8)) } }
    fun message(text: String) { _state.update { it.copy(message = text, error = true) } }

    private fun runAction(action: suspend () -> Unit) {
        if (_state.value.busy) return
        viewModelScope.launch {
            if (!com.fengkao.timetable.widget.ServiceOperationGate.water.tryLock()) {
                message("饮水操作正在进行，请稍后再试")
                return@launch
            }
            _state.update { it.copy(busy = true, message = null, error = false) }
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (e is WaterSessionExpired) {
                    store.expire(); token = ""
                    captchaKey = ""; smsPhone = ""
                    _state.update { it.copy(loggedIn = false, captcha = null, graphCode = "", smsCode = "") }
                }
                _state.update { it.copy(message = e.message ?: "网络连接失败，请重试", error = true) }
            } finally {
                _state.update { it.copy(busy = false) }
                com.fengkao.timetable.widget.ServiceOperationGate.water.unlock()
                com.fengkao.timetable.widget.ServiceWidgetUpdater.updateAll(getApplication())
            }
        }
    }

    fun loadCaptcha() {
        if (!_state.value.validPhone) return message("请输入正确的手机号")
        runAction {
            captchaKey = ""
            _state.update { it.copy(captcha = null, graphCode = "") }
            val key = UUID.randomUUID().toString().replace("-", "").take(10)
            val bitmap = withContext(Dispatchers.IO) {
                val bytes = api.captcha(key)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("图形验证码解析失败")
            }
            captchaKey = key
            _state.update { it.copy(captcha = bitmap) }
        }
    }

    fun sendSms() {
        val s = _state.value
        if (!s.validPhone || captchaKey.isBlank() || s.graphCode.isBlank() || s.smsSeconds > 0) return
        val key = captchaKey
        runAction {
            withContext(Dispatchers.IO) { api.sendSms(s.phone, s.graphCode, key) }
            smsPhone = s.phone
            _state.update { it.copy(message = "短信已发送，请查收") }
            countdown(60, sms = true)
        }
    }

    fun login() {
        val s = _state.value
        if (!s.validPhone || s.smsCode.isBlank() || smsPhone != s.phone) return message("请先获取短信验证码")
        runAction {
            val newToken = withContext(Dispatchers.IO) { api.login(s.phone, s.smsCode) }
            withContext(Dispatchers.IO) { store.saveLogin(newToken, s.phone) }
            token = newToken
            _state.update { it.copy(loggedIn = true, captcha = null, graphCode = "", smsCode = "",
                devices = store.devices(), selectedId = store.selectedId()) }
            refreshDevices()
        }
    }

    private suspend fun syncDevices() {
        val remote = withContext(Dispatchers.IO) { api.devices(token) }
        val devices = (remote + _state.value.devices).distinctBy { it.id }
        val selected = _state.value.selectedId.takeIf { id -> devices.any { it.id == id } } ?: devices.firstOrNull()?.id.orEmpty()
        store.saveDevices(devices, selected)
        _state.update { it.copy(devices = devices, selectedId = selected) }
    }
    private suspend fun refreshDevices() {
        _state.update { it.copy(refreshFailed = false) }
        try { syncDevices() }
        catch (e: Exception) { _state.update { it.copy(refreshFailed = true) }; throw e }
    }
    fun refresh() { if (token.isNotBlank()) runAction { refreshDevices() } }
    fun select(id: String) {
        if (_state.value.busy || _state.value.devices.none { it.id == id }) return
        store.saveDevices(_state.value.devices, id)
        _state.update { it.copy(selectedId = id, message = null) }
    }
    fun bind(raw: String, fromScan: Boolean = false) {
        val parsed = DeviceIdParser.normalize(raw)
        if (!VALID_DEVICE_ID_REGEX.matches(parsed) || !parsed.any(Char::isDigit)) return message("未识别到有效设备编号，请扫描饮水机二维码")
        if (token.isBlank()) return message("请先登录喝水账户")
        runAction {
            // 扫码结果多是流水号，先向服务端换取真实设备 ID 再收藏；手动输入已是设备编号，不再多请求一次。
            val id = if (fromScan) withContext(Dispatchers.IO) { api.resolveQrDevice(token, parsed) } else parsed
            withContext(Dispatchers.IO) { api.bind(token, id) }
            val devices = _state.value.devices.let { if (it.any { device -> device.id == id }) it else it + WaterDevice(id, "饮水设备") }
            store.saveDevices(devices, id)
            _state.update { it.copy(devices = devices, selectedId = id, message = "已绑定，并设为默认设备") }
            syncDevices()
        }
    }
    fun start() {
        val device = _state.value.device ?: return
        startFromWidget(store.phone(), device.id)
    }
    fun startFromWidget(phone: String, id: String) {
        runAction {
            val currentToken = store.token()
            if (currentToken.isBlank() || phone != store.phone()) throw java.io.IOException("饮水账户已退出，请重新登录并绑定")
            val device = store.devices().firstOrNull { it.id == id } ?: throw java.io.IOException("组件设备已移除，请重新绑定")
            if (store.controlCooldownRemaining() > 0) throw java.io.IOException("刚发送过启动请求，请先确认设备状态")
            // 状态预检只用于给出更准确的提示；会话过期立即上抛，普通网络错误不阻止启动请求。
            val status = withContext(Dispatchers.IO) {
                try { api.status(currentToken, device.id) }
                catch (e: WaterSessionExpired) { throw e }
                catch (_: Exception) { null }
            }
            if (status?.offline == true) throw java.io.IOException("设备当前不在线，请稍后再试")
            if (status?.disabled == true) throw java.io.IOException("设备已被禁用，请联系管理员")
            if (status != null && !status.available) throw java.io.IOException("设备正在使用中，请稍后再试")
            // Persist before sending: timeouts and repeated widget taps cannot resend immediately.
            store.markControlAttempt()
            try { withContext(Dispatchers.IO) { api.start(currentToken, device.id, ptype = 91) } }
            catch (e: java.net.SocketTimeoutException) { throw java.io.IOException("启动结果未确认，请先查看设备状态，避免重复启动") }
            catch (e: WaterApiException) {
                // 仅支付方式相关失败才回退支付宝免密（21）；设备准备中/欠费等重试无意义，可能重复扣费。
                if (e.code !in PAYMENT_FALLBACK_CODES) throw e
                try { withContext(Dispatchers.IO) { api.start(currentToken, device.id, ptype = 21) } }
                catch (_: WaterApiException) { throw e }
                catch (retry: java.net.SocketTimeoutException) { throw java.io.IOException("启动结果未确认，请先查看设备状态，避免重复启动") }
            }
            _state.update { it.copy(message = "设备已启动，请在饮水机上选择水温并接水") }
            countdown(10, sms = false)
        }
    }
    private fun countdown(seconds: Int, sms: Boolean) {
        val deadline = SystemClock.elapsedRealtime() + seconds * 1000L
        _state.update { if (sms) it.copy(smsSeconds = seconds) else it.copy(startSeconds = seconds) }
        viewModelScope.launch {
            do {
                delay(1000)
                val remaining = ((deadline - SystemClock.elapsedRealtime() + 999) / 1000).toInt().coerceAtLeast(0)
                _state.update { if (sms) it.copy(smsSeconds = remaining) else it.copy(startSeconds = remaining) }
            } while (remaining > 0)
        }
    }
}
