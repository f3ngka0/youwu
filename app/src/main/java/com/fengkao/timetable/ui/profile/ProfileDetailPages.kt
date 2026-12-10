package com.fengkao.timetable.ui.profile

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fengkao.timetable.BuildConfig
import com.fengkao.timetable.R
import com.fengkao.timetable.ui.MainUiState
import com.fengkao.timetable.ui.MainViewModel
import com.fengkao.timetable.ui.shower.*
import com.fengkao.timetable.ui.theme.*
import com.fengkao.timetable.ui.water.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun LoadingHint(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentAmber)
        Text(text, color = InkGray, fontSize = 12.sp)
    }
}

@Composable
internal fun SyncSummary(state: MainUiState, onSync: () -> Unit) {
    val busy = state.syncing || state.backgroundSyncing
    val error = state.syncMessage ?: state.backgroundSyncError
    val status = when {
        busy -> "同步中"
        error != null -> "同步失败"
        state.settings.lastSyncAt > 0 -> "已同步"
        else -> "未同步"
    }
    NativeGlassPanel(corner = 26.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(AppIcons.Outlined.Sync, null, tint = AccentAmber, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text("当前状态：$status", color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                val at = state.settings.lastSyncAt
                val time = if (at > 0) {
                    Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA))
                } else "从未同步"
                Text("上次同步 $time", color = InkGray, fontSize = 12.sp, style = TabularStyle, modifier = Modifier.padding(top = 3.dp))
            }
            TextButton(onClick = onSync, enabled = !busy) {
                if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentAmber)
                else Text("立即同步", color = AccentAmber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    error?.takeUnless { busy }?.let { SettingsHint(it, error = true) }
}

@Composable
internal fun WaterAccountPage(state: WaterUiState, model: WaterViewModel, confirm: (String) -> Unit) {
    if (state.loggedIn) {
        ServiceAccountDetails(maskAccount(state.phone), state.busy, "喝水", { confirm("water-login") }, { confirm("water") })
    } else WaterLogin(state, model)
    if (state.busy) LoadingHint("正在处理喝水账户…")
    state.message?.let { SettingsHint(it, state.error) }
}

@Composable
internal fun ShowerAccountPage(state: ShowerUiState, model: ShowerViewModel, confirm: (String) -> Unit) {
    if (state.loggedIn) {
        ServiceAccountDetails(maskAccount(state.phone), state.busy, "洗澡", { confirm("shower-login") }, { confirm("shower") })
    } else ShowerLogin(state, model)
    if (state.busy) LoadingHint("正在处理洗澡账户…")
    state.message?.let { SettingsHint(it, state.error) }
}

@Composable
private fun ServiceAccountDetails(account: String, busy: Boolean, name: String, relogin: () -> Unit, logout: () -> Unit) {
    SettingsSection {
        SettingsValue("账号", account)
        SettingsDivider()
        SettingsValue("账户状态", "已登录")
        SettingsDivider()
        SettingsItem("重新登录", AppIcons.AutoMirrored.Outlined.Login, enabled = !busy, onClick = relogin)
    }
    SettingsSection(danger = true) {
        SettingsItem("退出${name}账户", AppIcons.AutoMirrored.Outlined.Logout, enabled = !busy, danger = true, onClick = logout)
    }
}

@Composable
internal fun AboutPage(
    openLicenses: () -> Unit,
    state: MainUiState,
    onCheckUpdate: () -> Unit,
    onOpenUpdate: (com.fengkao.timetable.data.update.UpdateInfo) -> Unit,
    onOpenEasterEggStats: () -> Unit = {},
) {
    val context = LocalContext.current
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var activeToast by remember { mutableStateOf<Toast?>(null) }

    Column(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                val now = System.currentTimeMillis()
                tapCount = if (now - lastTapMs <= 2500L) tapCount + 1 else 1
                lastTapMs = now
                when {
                    tapCount >= 5 -> {
                        tapCount = 0
                        activeToast?.cancel()
                        onOpenEasterEggStats()
                    }
                    tapCount >= 2 -> {
                        activeToast?.cancel()
                        activeToast = Toast.makeText(
                            context,
                            "再点 ${5 - tapCount} 次打开课表统计",
                            Toast.LENGTH_SHORT,
                        ).also { it.show() }
                    }
                }
            }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black)
                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.ic_app_logo),
                contentDescription = "有梧应用图标",
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text("有梧", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = InkDark)
        Text("版本 ${BuildConfig.VERSION_NAME}", color = InkGray, fontSize = 13.sp, style = TabularStyle)
    }
    com.fengkao.timetable.ui.update.UpdateRow(
        checking = state.updateChecking,
        latest = state.updateAvailable,
        hint = state.updateHint,
        hintError = state.updateHintError,
        onCheck = {
            val found = state.updateAvailable
            if (found != null) onOpenUpdate(found) else onCheckUpdate()
        },
    )
    SettingsSection { SettingsItem("开源许可", AppIcons.Outlined.Description, onClick = openLicenses) }
    SettingsHint("数据直连学校教务与校园服务，凭据仅本地加密保存。")
}

@Composable
internal fun LicensesPage(model: ProfileInfoViewModel) {
    val state by model.licenses.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { model.loadLicenses() }
    if (state.loading) LoadingHint("正在读取开源许可…")
    state.error?.let {
        SettingsHint(it, error = true)
        TextButton(onClick = model::loadLicenses) { Text("重试", color = AccentAmber) }
    }
    if (state.text.isNotBlank()) {
        NativeGlassPanel(corner = 24.dp) {
            Text(
                state.text,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = InkMid,
                modifier = Modifier.padding(18.dp),
            )
        }
    }
    if (!state.loading && state.error == null && state.text.isBlank()) SettingsHint("暂无许可信息")
}

@Composable
internal fun CourseManagement(state: MainUiState, model: MainViewModel) {
    val courses = state.schedule?.courses.orEmpty().sortedWith(compareBy({ it.dayOfWeek }, { it.startPeriod }))
    val custom = state.settings.customCourses
    val hidden = state.settings.hiddenCourses
    var pendingDelete by remember { mutableStateOf<com.fengkao.timetable.data.model.CustomCourse?>(null) }
    SettingsHint("教务课程隐藏仅影响本地显示，不影响同步数据")
    if (hidden.isNotEmpty()) {
        TextButton(onClick = model::restoreAllCourses) {
            Text("恢复全部隐藏课程", color = AccentAmber, fontWeight = FontWeight.Medium)
        }
    }
    if (courses.isEmpty() && custom.isEmpty()) {
        SettingsHint(if (state.syncing || state.backgroundSyncing) "正在同步课程…" else "暂无课程数据，可先同步或在课表页添加课程")
    }
    if (courses.isNotEmpty()) SettingsSection("教务课程（${courses.size} 项）") {
        courses.forEachIndexed { idx, course ->
            val isHidden = course.stableKey in hidden
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        course.name,
                        color = if (isHidden) InkGray else InkDark,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (isHidden) TextDecoration.LineThrough else null,
                    )
                    val day = listOf("一", "二", "三", "四", "五", "六", "日").getOrElse(course.dayOfWeek - 1) { "?" }
                    Text(
                        "周$day 第${course.startPeriod}-${course.endPeriod}节  ${course.place.ifBlank { "待定" }}  ${course.teacher.ifBlank { "—" }}",
                        color = InkGray,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                TextButton(onClick = { model.toggleCourseHidden(course.stableKey) }) {
                    Text(if (isHidden) "显示" else "隐藏", color = if (isHidden) AccentAmber else InkMid)
                }
            }
            if (idx != courses.lastIndex) NativeInsetDivider(startPadding = 18.dp)
        }
    }
    if (custom.isNotEmpty()) SettingsSection("手动添加（${custom.size} 项）") {
        custom.forEachIndexed { idx, course ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(course.name, color = InkDark, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "第${course.startPeriod}-${course.endPeriod}节  ${course.startWeek}-${course.endWeek}周",
                        color = InkGray,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                TextButton(onClick = { pendingDelete = course }) { Text("删除", color = DangerFg) }
            }
            if (idx != custom.lastIndex) NativeInsetDivider(startPadding = 18.dp)
        }
    }
    pendingDelete?.let { course ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除手动课程？", color = InkDark) },
            text = { Text(course.name, color = InkMid) },
            confirmButton = {
                TextButton(onClick = { model.removeCustomCourse(course); pendingDelete = null }) {
                    Text("删除", color = DangerFg)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消", color = InkGray) } },
            containerColor = NativeSheetFill,
            shape = RoundedCornerShape(24.dp),
        )
    }
}
