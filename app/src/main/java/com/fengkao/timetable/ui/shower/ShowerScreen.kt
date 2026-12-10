package com.fengkao.timetable.ui.shower

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.fengkao.timetable.ui.theme.AppIcons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fengkao.timetable.data.shower.maskedShowerPhone
import com.fengkao.timetable.data.shower.showerAccountDisplayName
import com.fengkao.timetable.ui.navigation.LocalPageActive
import com.fengkao.timetable.ui.navigation.PageStack
import com.fengkao.timetable.ui.profile.SettingsItem
import com.fengkao.timetable.ui.profile.SettingsSection
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.NativeGlassPanel
import com.fengkao.timetable.ui.theme.NativeGlowButton
import com.fengkao.timetable.ui.theme.NativeInsetDivider
import com.fengkao.timetable.ui.theme.SheetColor
import com.fengkao.timetable.ui.theme.SignalError
import com.fengkao.timetable.ui.theme.SignalSuccess
import com.fengkao.timetable.ui.theme.TabularStyle
import com.fengkao.timetable.ui.water.DeviceManagementHeader
import com.fengkao.timetable.ui.water.LifeCard
import com.fengkao.timetable.ui.water.LifePage
import com.fengkao.timetable.ui.water.LifeTheme
import com.fengkao.timetable.ui.water.ServiceBottomTiles
import com.fengkao.timetable.ui.water.ServiceDeviceHero
import com.fengkao.timetable.ui.water.ServiceKind
import com.fengkao.timetable.ui.water.ServiceMessage
import com.fengkao.timetable.ui.water.ServiceStatusControlCard
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@Composable
fun ShowerScreen(
    model: ShowerViewModel = viewModel(),
    embedded: Boolean = false,
    manageRequestNonce: Int = 0,
) {
    LifeTheme(ServiceKind.Shower) {
        ShowerContent(model, embedded, manageRequestNonce)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShowerContent(
    model: ShowerViewModel,
    embedded: Boolean,
    manageRequestNonce: Int,
) {
    val s by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val holder = rememberSaveableStateHolder()
    var managing by rememberSaveable { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var secondLoginOpen by rememberSaveable { mutableStateOf(false) }
    var notePhone by rememberSaveable { mutableStateOf<String?>(null) }
    var showAccountSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(manageRequestNonce) {
        if (manageRequestNonce > 0 && s.loggedIn) managing = true
    }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { it.contents?.let(model::bind) }
    fun scan() {
        scanner.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("扫描趣智校园热水器二维码")
                .setBeepEnabled(false)
                .setOrientationLocked(false)
        )
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) scan() else model.message("未开启相机权限，可手动输入设备码")
    }
    fun requestScan() {
        if (context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) scan()
        else cameraPermission.launch(Manifest.permission.CAMERA)
    }
    val bluetoothPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.all { it }) model.scanNearby() else model.message("未允许蓝牙扫描，可扫码或手动绑定")
    }
    fun scanNearby() {
        val permissions = if (android.os.Build.VERSION.SDK_INT >= 31)
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (permissions.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) model.scanNearby()
        else bluetoothPermissions.launch(permissions)
    }
    val bluetoothEnable = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == android.app.Activity.RESULT_OK) scanNearby()
    }
    fun requestNearby() {
        val permitted = android.os.Build.VERSION.SDK_INT < 31 ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        val adapter = if (permitted) context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter else null
        if (adapter != null && !adapter.isEnabled) bluetoothEnable.launch(android.content.Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE))
        else scanNearby()
    }
    fun runWaterControl() { if (s.active && s.owner) model.stop() else model.start() }
    val enableForControl = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == android.app.Activity.RESULT_OK) runWaterControl()
        else model.message("请开启蓝牙并靠近设备后再试")
    }
    fun connectForControl() {
        val adapter = context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter
        if (adapter == null) model.message("本机不支持蓝牙")
        else if (!adapter.isEnabled) enableForControl.launch(android.content.Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE))
        else runWaterControl()
    }
    val permissionForControl = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) connectForControl() else model.message("需要蓝牙连接权限才能开关水")
    }
    fun requestWaterControl() {
        if (android.os.Build.VERSION.SDK_INT >= 31 &&
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionForControl.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            connectForControl()
        }
    }

    val active = LocalPageActive.current
    LifecycleResumeEffect(active) {
        if (active) model.enter()
        onPauseOrDispose { model.stopScan() }
    }

    PageStack(
        stack = if (managing && s.loggedIn) listOf("shower", "devices") else listOf("shower"),
        onBack = { managing = false },
        transparent = embedded,
    ) { page ->
        holder.SaveableStateProvider(page) {
            LifePage(embedded = embedded) {
                if (page == "devices") {
                    DeviceManagementHeader("浴室设备与账户") { managing = false }
                    if (s.devices.isNotEmpty()) ShowerDeviceSelector(s, model)
                    ShowerDeviceManager(
                        s, model, ::requestNearby, ::requestScan,
                        { model.beginSecondLogin(); secondLoginOpen = true },
                    ) { manual = true }
                    ShowerAccountsManager(s, model) { notePhone = it }
                } else {
                    if (!s.loggedIn) {
                        ShowerLogin(s, model)
                    } else {
                        val runningOwner = s.active && s.owner
                        val deviceName = s.device?.name ?: "点击绑定热水器"
                        val badgeText = when {
                            s.confirming -> "正在确认状态"
                            s.unknown -> "用水状态待确认"
                            runningOwner -> "供水进行中"
                            s.active -> "设备被他人使用"
                            s.device != null -> "设备号 ${s.device!!.sn}"
                            else -> "未绑定设备"
                        }
                        val statusHeading = when {
                            s.confirming -> if (runningOwner) "正在确认关水" else "正在确认开水"
                            s.unknown -> "状态待确认"
                            runningOwner -> "供水中"
                            s.active -> "设备使用中"
                            s.busy -> "正在更新"
                            s.refreshFailed -> "更新失败"
                            s.device == null -> "尚未绑定设备"
                            else -> "准备就绪"
                        }
                        val statusHint = when {
                            s.device == null -> "点击上方设备名或右上角齿轮扫描绑定"
                            runningOwner -> "点击下方按钮关水结算"
                            s.active -> "可直接点击开水，自动结算上一笔"
                            else -> "靠近设备，通过蓝牙开关水"
                        }
                        val actionLabel = if (runningOwner) "蓝牙关水结算" else "蓝牙开水"
                        val accountDisplay = showerAccountDisplayName(
                            s.selectedAccountPhone.ifBlank { s.phone },
                            s.accountNotes[s.selectedAccountPhone.ifBlank { s.phone }],
                        ).ifBlank { "已登录" }
                        val balObj = s.balance ?: s.accountBalances[s.selectedAccountPhone]
                        val balDigits = balObj?.amount?.takeIf { it.isNotBlank() && it.all { ch -> ch.isDigit() || ch == '.' } }

                        Spacer(Modifier.height(4.dp))
                        ServiceDeviceHero(
                            deviceName = deviceName,
                            badgeText = badgeText,
                            isLive = runningOwner,
                            isAlert = s.unknown || (s.active && !s.owner) || s.refreshFailed,
                            isBound = s.device != null,
                            onPickDevice = { managing = true },
                        )
                        ServiceStatusControlCard(
                            statusHeading = statusHeading,
                            statusHint = statusHint,
                            actionLabel = actionLabel,
                            enabled = s.device != null && !s.busy && !s.unknown,
                            busy = s.busy,
                            isLive = runningOwner || s.confirming,
                            isAlert = s.unknown || (s.active && !s.owner) || s.refreshFailed,
                            isBound = s.device != null,
                            dangerAction = runningOwner,
                            onAction = ::requestWaterControl,
                        )
                        ServiceBottomTiles(
                            leftTitle = "开水账户",
                            leftValue = accountDisplay,
                            leftSubtitle = "点击切换",
                            onLeftClick = { showAccountSheet = true },
                            rightTitle = "账户余额",
                            rightValue = balObj?.let { "¥ ${it.amount}" } ?: "--",
                            rightBigFigure = balDigits,
                            rightPrefix = if (balDigits != null) "¥" else null,
                            rightSubtitle = balObj?.source?.ifBlank { "校园钱包" } ?: "刷新后读取",
                            rightIcon = AppIcons.Outlined.AccountBalanceWallet,
                        )
                    }
                }
                ServiceMessage(s.message, s.error, s.loggedIn && (s.refreshFailed || s.unknown || s.error), s.busy, model::refresh)
                if (s.unknown && !s.confirming && s.message == null) {
                    ServiceMessage("用水状态待确认，请查看设备后重试", true, true, s.busy, model::refresh)
                }
            }
        }
    }

    LaunchedEffect(managing, showAccountSheet, s.accounts) {
        if (managing || showAccountSheet) model.refreshAccountBalances()
    }
    LaunchedEffect(managing, s.device != null) {
        if (!managing && s.device != null) model.stopScan()
    }
    LaunchedEffect(s.secondLogin.complete) {
        if (s.secondLogin.complete) secondLoginOpen = false
    }

    // ---- 专属开水账户切换 Sheet ----
    if (showAccountSheet && s.loggedIn) {
        val switchEnabled = !s.busy && !s.active && !s.unknown
        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SheetColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("开水账户", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = InkDark)
                    TextButton(onClick = model::refreshAccountBalances, enabled = !s.refreshingAccounts) {
                        Text(if (s.refreshingAccounts) "读取中…" else "刷新余额", color = ServiceKind.Shower.ink)
                    }
                }
                NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    val list = s.accounts.ifEmpty { listOf(s.phone).filter { it.isNotBlank() } }
                    list.forEachIndexed { idx, phone ->
                        val selected = phone == s.selectedAccountPhone || (s.selectedAccountPhone.isBlank() && idx == 0)
                        val bal = s.accountBalances[phone]?.let { "¥ ${it.amount}" }
                            ?: if (selected) s.balance?.let { "¥ ${it.amount}" } else null
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = switchEnabled) {
                                    model.selectAccount(phone)
                                    showAccountSheet = false
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    showerAccountDisplayName(phone, s.accountNotes[phone]),
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = InkDark,
                                    style = TabularStyle,
                                )
                                if (bal != null) {
                                    Text("余额 $bal", fontSize = 12.sp, color = InkMid, style = TabularStyle, modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { showAccountSheet = false; notePhone = phone }) {
                                    Text("备注", fontSize = 12.sp, color = InkMid)
                                }
                                if (selected) {
                                    Text("当前", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ServiceKind.Shower.ink)
                                }
                            }
                        }
                        if (idx < list.lastIndex) NativeInsetDivider(startPadding = 16.dp)
                    }
                }
                NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = switchEnabled) {
                                showAccountSheet = false
                                model.beginSecondLogin()
                                secondLoginOpen = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text("添加第二个开水账户", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = InkDark)
                    }
                }
            }
        }
    }

    notePhone?.let { phone ->
        var note by rememberSaveable(phone) { mutableStateOf(s.accountNotes[phone].orEmpty()) }
        AlertDialog(
            onDismissRequest = { notePhone = null },
            title = { Text("账户备注") },
            text = {
                OutlinedTextField(
                    note, { note = it.take(24) },
                    singleLine = true,
                    label = { Text(maskedShowerPhone(phone)) },
                    supportingText = { Text("最多 24 字；留空恢复手机号显示") },
                )
            },
            confirmButton = {
                TextButton(onClick = { model.saveAccountNote(phone, note); notePhone = null }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { notePhone = null }) { Text("取消") } },
            containerColor = CardWhite,
        )
    }

    if (secondLoginOpen && s.loggedIn) {
        AlertDialog(
            onDismissRequest = { if (!s.busy) secondLoginOpen = false },
            title = { Text("登录第二个账户") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val form = s.secondLogin
                    ShowerLoginFields(
                        form.phone, form.secret, form.smsMode, form.smsSeconds, s.busy,
                        model::secondPhone, model::secondSecret, model::secondMode, model::secondSms,
                        model::loginSecond, "验证并绑定账户",
                    )
                    ServiceMessage(form.message, form.error)
                }
            },
            confirmButton = {
                TextButton(onClick = { secondLoginOpen = false }, enabled = !s.busy) { Text("取消") }
            },
            containerColor = CardWhite,
        )
    }

    if (manual && s.loggedIn) {
        var raw by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { manual = false },
            title = { Text("绑定洗澡设备") },
            text = {
                OutlinedTextField(
                    raw, { raw = it },
                    label = { Text("12 位设备码或二维码内容") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { manual = false; model.bind(raw) },
                    enabled = raw.isNotBlank() && !s.busy,
                ) { Text("绑定") }
            },
            dismissButton = { TextButton(onClick = { manual = false }) { Text("取消") } },
            containerColor = CardWhite,
        )
    }
}

@Composable
private fun ShowerAccountsManager(s: ShowerUiState, model: ShowerViewModel, editNote: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("洗澡账户", color = InkMid, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        TextButton(onClick = model::refreshAccountBalances, enabled = !s.refreshingAccounts) {
            Text(if (s.refreshingAccounts) "读取中…" else "刷新余额")
        }
    }
    s.accounts.forEachIndexed { index, phone ->
        LifeCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Outlined.PersonOutline, null, tint = ServiceKind.Shower.ink, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        showerAccountDisplayName(phone, s.accountNotes[phone]),
                        color = InkDark, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, style = TabularStyle,
                    )
                    Text(
                        if (s.accountNotes[phone].isNullOrBlank()) "账户 ${index + 1}" else "账户 ${index + 1}  ${maskedShowerPhone(phone)}",
                        color = InkMid, fontSize = 12.sp, style = TabularStyle,
                    )
                }
                TextButton(onClick = { editNote(phone) }) { Text("备注") }
            }
            Spacer(Modifier.height(12.dp))
            val balance = s.accountBalances[phone]
            val error = s.accountBalanceErrors[phone]
            Text(balance?.source ?: "账户余额", color = InkMid, fontSize = 12.sp)
            Text(
                balance?.let { "¥ ${it.amount}" } ?: if (s.refreshingAccounts) "读取中…" else "暂未获取",
                color = InkDark, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, style = TabularStyle,
            )
            if (error != null) Text("余额未更新：$error", color = InkMid, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ShowerDeviceManager(
    s: ShowerUiState,
    model: ShowerViewModel,
    nearby: () -> Unit,
    scan: () -> Unit,
    secondLogin: () -> Unit,
    manual: () -> Unit,
) {
    val enabled = !s.busy && !s.active && !s.unknown
    SettingsSection("绑定与添加") {
        SettingsItem(
            "蓝牙扫描绑定", AppIcons.AutoMirrored.Outlined.BluetoothSearching,
            "扫描附近热水器", enabled = enabled && !s.scanning, divider = true,
            iconTint = ServiceKind.Shower.ink, onClick = nearby,
        )
        SettingsItem(
            "扫码绑定", AppIcons.Outlined.QrCodeScanner,
            enabled = enabled, divider = true,
            iconTint = ServiceKind.Shower.ink, onClick = scan,
        )
        SettingsItem(
            "手动输入设备编号", Icons.Outlined.Edit,
            enabled = enabled, divider = true,
            iconTint = ServiceKind.Shower.ink, onClick = manual,
        )
        SettingsItem(
            "登录第二个账户", AppIcons.Outlined.PersonAdd,
            s.accounts.getOrNull(1)?.let { "已绑定 ${maskedShowerPhone(it)}" } ?: "绑定另一个手机号",
            enabled = enabled, iconTint = ServiceKind.Shower.ink, onClick = secondLogin,
        )
    }
    if (s.scanning) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text("正在扫描附近热水器…", color = InkMid, fontSize = 13.sp)
        }
    }
    s.scanError?.let { ServiceMessage(it, true, true, s.busy, nearby) }
    if (s.scanCompleted && s.nearby.isEmpty()) {
        Text("附近未发现热水器，请靠近设备后重试，或使用扫码绑定", color = InkMid, fontSize = 13.sp)
    }
    if (s.nearby.isNotEmpty()) {
        SettingsSection("附近设备") {
            s.nearby.forEachIndexed { idx, device ->
                SettingsItem(
                    device.name, AppIcons.Outlined.Bluetooth,
                    "${device.mac}  信号 ${device.rssi} dBm",
                    enabled = enabled, divider = idx < s.nearby.lastIndex,
                    iconTint = ServiceKind.Shower.ink,
                ) { model.bind(device.mac) }
            }
        }
    }
    if (!enabled) Text("用水中或状态待确认时，不能更换设备或账户", color = InkMid, fontSize = 12.sp)
}

@Composable
private fun ShowerDeviceSelector(s: ShowerUiState, model: ShowerViewModel) {
    val enabled = !s.busy && !s.active && !s.unknown
    SettingsSection("已绑定设备") {
        s.devices.forEachIndexed { idx, device ->
            val selected = device.sn == s.selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled) { model.select(device.sn) }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(device.name, color = InkDark, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    Text(device.sn, color = InkMid, fontSize = 12.sp, style = TabularStyle, modifier = Modifier.padding(top = 2.dp))
                }
                if (selected) {
                    Text("当前", color = ServiceKind.Shower.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (idx < s.devices.lastIndex) NativeInsetDivider(startPadding = 16.dp)
        }
    }
}

@Composable
internal fun ShowerLogin(
    s: ShowerUiState,
    model: ShowerViewModel,
    showHeading: Boolean = true,
    submitLabel: String = "登录洗澡账户",
) {
    LifeCard {
        if (showHeading) {
            Text("登录洗澡账户", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = InkDark)
            Spacer(Modifier.height(6.dp))
            Text("首次登录后，下次直接开水", color = InkMid, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))
        }
        ShowerLoginFields(
            s.phone, s.secret, s.smsMode, s.smsSeconds, s.busy,
            model::phone, model::secret, model::mode, model::sendSms, model::login, submitLabel,
        )
    }
}

@Composable
private fun ShowerLoginFields(
    phone: String,
    secret: String,
    smsMode: Boolean,
    smsSeconds: Int,
    busy: Boolean,
    onPhone: (String) -> Unit,
    onSecret: (String) -> Unit,
    onMode: () -> Unit,
    onSms: () -> Unit,
    onLogin: () -> Unit,
    submitLabel: String,
) {
    OutlinedTextField(
        phone, onPhone,
        label = { Text("手机号") }, singleLine = true, enabled = !busy,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            secret, onSecret,
            label = { Text(if (smsMode) "短信验证码" else "密码") },
            singleLine = true, enabled = !busy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f),
            visualTransformation = if (smsMode) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = if (smsMode) KeyboardType.Number else KeyboardType.Password),
        )
        if (smsMode) {
            TextButton(
                onClick = onSms,
                enabled = !busy && phone.matches(Regex("1\\d{10}")) && smsSeconds == 0,
                modifier = Modifier.width(112.dp),
            ) {
                Text(if (smsSeconds > 0) "${smsSeconds}s 后重发" else "发送验证码", fontSize = 12.sp)
            }
        }
    }
    TextButton(onClick = onMode, enabled = !busy) {
        Text(if (smsMode) "使用密码登录" else "使用验证码登录", fontSize = 12.sp)
    }
    Spacer(Modifier.height(8.dp))
    NativeGlowButton(
        label = submitLabel,
        enabled = !busy && phone.matches(Regex("1\\d{10}")) && secret.isNotBlank(),
        busy = busy,
        brush = ServiceKind.Shower.buttonBrush,
        contentColor = ServiceKind.Shower.buttonText,
        onClick = onLogin,
    )
    Spacer(Modifier.height(12.dp))
    Text("登录信息加密保存在本机", color = InkMid, fontSize = 12.sp)
}
