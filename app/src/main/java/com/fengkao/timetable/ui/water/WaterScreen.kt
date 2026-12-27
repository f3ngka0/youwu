package com.fengkao.timetable.ui.water

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.fengkao.timetable.ui.theme.AppIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fengkao.timetable.ui.navigation.LocalPageActive
import com.fengkao.timetable.ui.profile.maskAccount
import com.fengkao.timetable.ui.schedule.SyncBarScrim
import com.fengkao.timetable.ui.theme.CanvasBg
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.IsDark
import com.fengkao.timetable.ui.theme.NativeGlassPanel
import com.fengkao.timetable.ui.theme.NativeGlowButton
import com.fengkao.timetable.ui.theme.NativeInsetDivider
import com.fengkao.timetable.ui.theme.SheetColor
import com.fengkao.timetable.ui.theme.SignalError
import com.fengkao.timetable.ui.theme.SignalSuccess
import com.fengkao.timetable.ui.theme.TabularStyle
import com.journeyapps.barcodescanner.ScanContract
import com.fengkao.timetable.ui.scan.deviceScanOptions

@Composable
fun WaterScreen(
    model: WaterViewModel = viewModel(),
    embedded: Boolean = false,
    manageRequestNonce: Int = 0,
) {
    LifeTheme(ServiceKind.Drinking) {
        WaterScreenContent(model, embedded, manageRequestNonce)
    }
}

@Composable
internal fun LifeTheme(kind: ServiceKind = ServiceKind.Drinking, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = kind.ink,
            onPrimary = if (IsDark) Color(0xFF1C1C20) else Color.White,
            primaryContainer = kind.soft,
            onPrimaryContainer = kind.ink,
            surface = CardWhite,
            onSurface = InkDark,
            onSurfaceVariant = InkMid,
            background = CanvasBg,
            onBackground = InkDark,
        ),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WaterScreenContent(
    model: WaterViewModel,
    embedded: Boolean,
    manageRequestNonce: Int,
) {
    val s by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var manual by rememberSaveable { mutableStateOf(false) }
    var showDeviceSheet by rememberSaveable { mutableStateOf(false) }
    var showAccountSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(manageRequestNonce) {
        if (manageRequestNonce > 0 && s.loggedIn) showDeviceSheet = true
    }

    val scanner = rememberLauncherForActivityResult(ScanContract()) {
        it.contents?.let { code -> model.bind(code, fromScan = true) }
    }
    fun scan() {
        scanner.launch(deviceScanOptions("将饮水机屏幕上的二维码对准框内\n避开反光，保持清晰后稍作停留"))
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) scan() else model.message("未开启相机权限，可手动输入设备编号")
    }
    fun requestScan() {
        if (context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) scan()
        else permission.launch(Manifest.permission.CAMERA)
    }

    val active = LocalPageActive.current
    LifecycleResumeEffect(active) {
        if (active) model.enter()
        onPauseOrDispose { }
    }

    LifePage(embedded = embedded) {
        if (!s.loggedIn) {
            WaterLogin(s, model)
        } else {
            val running = s.startSeconds > 0
            val deviceName = s.device?.name ?: "点击绑定饮水机"
            val badgeText = when {
                running -> "出水计时 ${s.startSeconds}s"
                s.device != null -> "设备号 ${s.device!!.id}"
                else -> "未绑定设备"
            }
            val statusHeading = when {
                s.busy -> "正在更新"
                s.refreshFailed -> "更新失败"
                running -> "饮水机已启动"
                s.device == null -> "尚未绑定设备"
                else -> "准备就绪"
            }
            val statusHint = when {
                s.device == null -> "点击上方设备名或右上角齿轮扫码绑定"
                running -> "请在设备上选择水温接水"
                else -> "启动后在设备上选择水温接水"
            }
            val actionLabel = if (running) "供水中 (${s.startSeconds}s)" else "启动饮水设备"

            Spacer(Modifier.height(4.dp))
            ServiceDeviceHero(
                deviceName = deviceName,
                badgeText = badgeText,
                isLive = running,
                isAlert = s.refreshFailed || s.error,
                isBound = s.device != null,
                onPickDevice = { showDeviceSheet = true },
            )
            ServiceStatusControlCard(
                statusHeading = statusHeading,
                statusHint = statusHint,
                actionLabel = actionLabel,
                enabled = s.device != null && !s.busy && s.startSeconds == 0,
                busy = s.busy,
                isLive = running,
                isAlert = s.refreshFailed || s.error,
                isBound = s.device != null,
                heroFigure = if (running) "%02d".format(s.startSeconds) else null,
                heroUnit = if (running) "S" else null,
                progressFraction = if (running) (s.startSeconds / 15f).coerceIn(0.08f, 1f) else null,
                onAction = model::start,
            )
            ServiceBottomTiles(
                leftTitle = "饮水账户",
                leftValue = maskAccount(s.phone).ifBlank { "已登录" },
                leftSubtitle = "点击切换",
                onLeftClick = { showAccountSheet = true },
                rightTitle = "支付方式",
                rightValue = "支付宝免密",
                rightSubtitle = "自动代扣已开",
                rightIcon = AppIcons.Outlined.AccountBalanceWallet,
            )
        }
        ServiceMessage(s.message, s.error, s.loggedIn && (s.refreshFailed || s.error), s.busy, model::refresh)
    }

    // ---- 饮水设备切换与绑定 Sheet ----
    if (showDeviceSheet && s.loggedIn) {
        ModalBottomSheet(
            onDismissRequest = { showDeviceSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SheetColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("饮水设备管理", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = InkDark)
                if (s.devices.isNotEmpty()) {
                    NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                        LazyColumn {
                            itemsIndexed(s.devices, key = { _, device -> device.id }) { idx, device ->
                                val selected = device.id == s.selectedId
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !s.busy) {
                                            model.select(device.id)
                                            showDeviceSheet = false
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(device.name, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = InkDark)
                                        Text(device.id, fontSize = 12.sp, color = InkMid, style = TabularStyle, modifier = Modifier.padding(top = 2.dp))
                                    }
                                    if (selected) {
                                        Text("当前", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ServiceKind.Drinking.ink)
                                    }
                                }
                                if (idx < s.devices.lastIndex) NativeInsetDivider(startPadding = 16.dp)
                            }
                        }
                    }
                }
                NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !s.busy) {
                                showDeviceSheet = false
                                requestScan()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text("扫码绑定新设备", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = InkDark)
                    }
                    NativeInsetDivider(startPadding = 16.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !s.busy) {
                                showDeviceSheet = false
                                manual = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text("手动输入设备编号", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = InkDark)
                    }
                }
            }
        }
    }

    // ---- 饮水账户 Sheet ----
    if (showAccountSheet && s.loggedIn) {
        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SheetColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("饮水账户", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = InkDark)
                NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(maskAccount(s.phone).ifBlank { "当前账户" }, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = InkDark, style = TabularStyle)
                            Text("支付宝免密扣款", fontSize = 12.sp, color = InkMid, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text("已登录", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ServiceKind.Drinking.ink)
                    }
                }
                NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !s.busy) {
                                showAccountSheet = false
                                model.logout()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text("退出并切换饮水账户", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = SignalError)
                    }
                }
            }
        }
    }

    // ---- 手动输入设备编号弹窗 ----
    if (manual && s.loggedIn) {
        var raw by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { manual = false },
            title = { Text("绑定饮水设备") },
            text = {
                OutlinedTextField(
                    raw,
                    { raw = it },
                    label = { Text("设备编号或二维码内容") },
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
internal fun WaterLogin(
    s: WaterUiState,
    model: WaterViewModel,
    showHeading: Boolean = true,
    submitLabel: String = "登录喝水账户",
) {
    LifeCard {
        if (showHeading) {
            Text("登录喝水账户", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = InkDark)
            Spacer(Modifier.height(6.dp))
            Text("首次使用完成登录，之后即可直接接水", color = InkMid, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))
        }
        OutlinedTextField(
            s.phone, model::phone,
            label = { Text("手机号") }, singleLine = true, enabled = !s.busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                s.graphCode, model::graph,
                label = { Text("图形验证码") }, singleLine = true, enabled = !s.busy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = model::loadCaptcha,
                enabled = !s.busy && s.validPhone && s.configured,
                modifier = Modifier.width(112.dp).height(56.dp),
            ) {
                val captchaBitmap = remember(s.captcha) { s.captcha?.asImageBitmap() }
                if (captchaBitmap != null) Image(captchaBitmap, "点击刷新图形验证码", Modifier.fillMaxSize())
                else Text("获取图形码", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                s.smsCode, model::sms,
                label = { Text("短信验证码") }, singleLine = true, enabled = !s.busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = model::sendSms,
                enabled = !s.busy && s.validPhone && s.captcha != null && s.graphCode.isNotBlank() && s.smsSeconds == 0,
                modifier = Modifier.width(112.dp),
            ) { Text(if (s.smsSeconds > 0) "${s.smsSeconds}s 后重发" else "发送验证码", fontSize = 12.sp) }
        }
        Spacer(Modifier.height(20.dp))
        NativeGlowButton(
            label = submitLabel,
            enabled = !s.busy && s.validPhone && s.smsCode.isNotBlank() && s.configured,
            busy = s.busy,
            brush = ServiceKind.Drinking.buttonBrush,
            contentColor = ServiceKind.Drinking.buttonText,
            onClick = model::login,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (s.configured) "登录信息加密保存在本机" else "喝水服务暂未开放，配置完成后即可登录",
            color = InkMid,
            fontSize = 12.sp,
        )
    }
}

@Composable
internal fun LifePage(embedded: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    SyncBarScrim(scroll)
    Column(
        Modifier
            .fillMaxSize()
            .then(if (embedded) Modifier else Modifier.statusBarsPadding())
            .imePadding()
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp)
            .padding(top = if (embedded) 4.dp else 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

@Composable
internal fun LifeCard(content: @Composable ColumnScope.() -> Unit) {
    NativeGlassPanel(corner = 26.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), content = content)
    }
}
