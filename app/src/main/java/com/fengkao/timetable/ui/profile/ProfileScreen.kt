package com.fengkao.timetable.ui.profile

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel as composeViewModel
import com.fengkao.timetable.SyncScheduler
import com.fengkao.timetable.data.TermCalculator
import com.fengkao.timetable.ui.MainViewModel
import com.fengkao.timetable.ui.discover.DiscoverScreen
import com.fengkao.timetable.ui.navigation.PageStack
import com.fengkao.timetable.ui.shower.ShowerViewModel
import com.fengkao.timetable.ui.stats.StatsCalculator
import com.fengkao.timetable.ui.theme.*
import com.fengkao.timetable.ui.water.WaterViewModel
import com.fengkao.timetable.ui.xuexitong.XuexitongAccountPage
import com.fengkao.timetable.ui.xuexitong.XuexitongViewModel

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    waterModel: WaterViewModel = composeViewModel(),
    showerModel: ShowerViewModel = composeViewModel(),
    xuexitongModel: XuexitongViewModel = composeViewModel(),
    onExit: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val water by waterModel.state.collectAsStateWithLifecycle()
    val shower by showerModel.state.collectAsStateWithLifecycle()
    val xuexitong by xuexitongModel.state.collectAsStateWithLifecycle()
    val infoModel: ProfileInfoViewModel = composeViewModel()
    val context = LocalContext.current
    val pageStateHolder = rememberSaveableStateHolder()
    var stack by rememberSaveable { mutableStateOf(listOf(ProfilePage.HOME.name)) }
    fun go(next: ProfilePage) { stack = pushProfilePage(stack, next) }
    fun back() {
        if (stack.size > 1) stack = popProfilePage(stack)
        else onExit()
    }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val pickCustomBackdrop = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            viewModel.setCustomBackdropImage(uri) { ok ->
                if (!ok) Toast.makeText(context, "图片读取失败", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val s = state.settings
    val student = state.schedule?.student
    val name = student?.name?.takeIf { it.isNotBlank() } ?: s.account.ifBlank { "未登录教务系统" }
    val studentId = student?.studentId?.takeIf { it.isNotBlank() } ?: s.account
    val term = state.term ?: TermCalculator.autoTerm()
    val start = viewModel.termStartOf(s, term)
    val today = TermCalculator.today()
    val week = TermCalculator.weekOf(start, today)
    val clampedWeek = week.coerceIn(1, s.termWeeks.coerceAtLeast(1))
    val weekText = when {
        today.isBefore(start) -> "尚未开学，共 ${s.termWeeks} 周"
        week > s.termWeeks -> "学期已结束，共 ${s.termWeeks} 周"
        else -> "当前第 $week 周，共 ${s.termWeeks} 周"
    }

    val allCourses = remember(state.schedule, s.hiddenCourses, s.customCourses) {
        val official = state.schedule?.courses.orEmpty().filterNot { it.stableKey in s.hiddenCourses }
        official + s.customCourses.map { it.toCourseBlock() }
    }
    val progress = remember(allCourses, clampedWeek, s.termWeeks) {
        StatsCalculator.semesterProgress(allCourses, clampedWeek, s.termWeeks.coerceAtLeast(1))
    }

    SettingsTheme {
        NativeAtmosphereBackdrop(AtmosphereVariant.Calm) {
        PageStack(stack, ::back) { key ->
            val page = ProfilePage.valueOf(key)
            if (page == ProfilePage.INSIGHTS) {
                DiscoverScreen(viewModel, onBack = ::back, drawBackdrop = false)
            } else {
                pageStateHolder.SaveableStateProvider(page.name) {
                    SettingsPage(
                        title = page.title,
                        onBack = if (page == ProfilePage.HOME) onExit else ::back,
                        drawBackdrop = false,
                    ) {
                        when (page) {
                            ProfilePage.HOME -> {
                                ProfileHeroCard(
                                    name = name,
                                    studentId = studentId,
                                    currentWeek = clampedWeek,
                                    termWeeks = s.termWeeks.coerceAtLeast(1),
                                    doneLessons = progress.doneLessons,
                                    totalLessons = progress.totalLessons,
                                    percent = progress.percent,
                                    ratio = (progress.percent / 100f).coerceIn(0f, 1f),
                                    onAccountClick = { if (state.loggedIn) go(ProfilePage.ACCOUNT) else viewModel.requestTeachingLogin() },
                                )

                                SettingsSection("课表与服务") {
                                    SettingsItem("课程表设置", AppIcons.Outlined.CalendarMonth, divider = true) { go(ProfilePage.SCHEDULE) }
                                    if (state.loggedIn) {
                                        SettingsItem("同步与数据", AppIcons.Outlined.Sync, value = if (s.autoSync) "自动" else "手动", divider = true) { go(ProfilePage.SYNC) }
                                    } else {
                                        SettingsItem("登录教务系统", AppIcons.AutoMirrored.Outlined.Login, divider = true, onClick = viewModel::requestTeachingLogin)
                                    }
                                    SettingsItem("校园服务账户", AppIcons.Outlined.WaterDrop) { go(ProfilePage.SERVICES) }
                                }
                                SettingsSection("应用") {
                                    SettingsItem(
                                        "个性化",
                                        AppIcons.Outlined.Palette,
                                        divider = true,
                                    ) { go(ProfilePage.PERSONALIZATION) }
                                    SettingsItem("应用设置", Icons.Outlined.Settings, divider = true) { go(ProfilePage.APP) }
                                    SettingsItem("关于", Icons.Outlined.Info) { go(ProfilePage.ABOUT) }
                                }
                            }

                            ProfilePage.ACCOUNT -> {
                                Column(
                                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    StudentAvatar(name, large = true)
                                    Text(name, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = InkDark)
                                    Text("学号 ${studentId.ifBlank { "暂无信息" }}", color = InkGray, fontSize = 13.sp, style = TabularStyle)
                                }
                                SettingsSection {
                                    SettingsItem("个人信息", Icons.Outlined.Person, divider = true) { go(ProfilePage.PERSONAL_INFO) }
                                    SettingsItem("教务系统账户", AppIcons.Outlined.School) { go(ProfilePage.TEACHING_ACCOUNT) }
                                }
                                if (state.loggedIn) SettingsSection(danger = true) {
                                    SettingsItem(
                                        "退出当前用户",
                                        AppIcons.AutoMirrored.Outlined.Logout,
                                        danger = true,
                                        enabled = !state.syncing && !state.backgroundSyncing,
                                    ) { confirm = "user" }
                                }
                                if (state.syncing || state.backgroundSyncing) SettingsHint("正在同步，完成后可退出当前用户")
                            }

                            ProfilePage.PERSONAL_INFO -> {
                                SettingsSection {
                                    SettingsValue("姓名", student?.name.orEmpty()); SettingsDivider()
                                    SettingsValue("学号", studentId); SettingsDivider()
                                    SettingsValue("专业", student?.major.orEmpty()); SettingsDivider()
                                    SettingsValue("年级", student?.grade.orEmpty()); SettingsDivider()
                                    SettingsValue("学院", student?.department.orEmpty()); SettingsDivider()
                                    SettingsValue("班级", student?.className.orEmpty())
                                }
                                if (student == null) SettingsHint("完成教务同步后自动显示")
                            }

                            ProfilePage.TEACHING_ACCOUNT -> {
                                SettingsSection {
                                    SettingsValue("账号", maskAccount(s.account)); SettingsDivider()
                                    SettingsValue("账户状态", if (state.loggedIn) "已绑定" else "未绑定"); SettingsDivider()
                                    SettingsValue("同步凭据", if (s.passwordEnc.isNotBlank()) "已加密保存" else "未保存")
                                }
                                SettingsHint("更换用户请返回个人账户退出后重新登录，校园服务账户独立保存。")
                            }

                            ProfilePage.SCHEDULE -> {
                                SettingsSection {
                                    SettingsItem("学期设置", AppIcons.Outlined.CalendarMonth, value = "第 $clampedWeek/${s.termWeeks} 周", divider = true) { go(ProfilePage.TERM) }
                                    SettingsItem("上课时间", AppIcons.Outlined.Schedule, divider = true) { go(ProfilePage.PERIODS) }
                                    SettingsSwitchItem("显示周末", Icons.Outlined.DateRange, checked = s.showWeekend, onChange = viewModel::setShowWeekend)
                                }
                                SettingsSection {
                                    SettingsItem("管理已添加课程", Icons.AutoMirrored.Outlined.List) { go(ProfilePage.COURSES) }
                                }
                            }

                            ProfilePage.TERM -> {
                                SettingsSection {
                                    SettingsValue("当前学期", term.label); SettingsDivider()
                                    SettingsItem("第一周第一天", AppIcons.Outlined.Event, value = start.toString(), divider = true) { editor = "date" }
                                    SettingsItem("学期周数", Icons.Outlined.DateRange, value = "${s.termWeeks} 周") { editor = "weeks" }
                                }
                                SettingsHint(weekText)
                            }

                            ProfilePage.PERIODS -> {
                                SettingsSection {
                                    s.periodTimes().forEach {
                                        SettingsValue("第 ${it.period} 节", "${it.startText()} – ${it.endText()}")
                                        SettingsDivider()
                                    }
                                    SettingsItem("编辑上课时间", Icons.Outlined.Edit) { editor = "periods" }
                                }
                            }

                            ProfilePage.COURSES -> CourseManagement(state, viewModel)

                            ProfilePage.SYNC -> {
                                SyncSummary(state, viewModel::refresh)
                                SettingsSection {
                                    SettingsSwitchItem(
                                        "自动更新课程表",
                                        AppIcons.Outlined.Sync,
                                        "启动及每 ${SyncScheduler.PERIOD_HOURS} 小时后台更新",
                                        s.autoSync,
                                        viewModel::setAutoSync,
                                        divider = true,
                                    )
                                    SettingsItem("教务同步设置", AppIcons.Outlined.School) { go(ProfilePage.TEACHING_SYNC) }
                                }
                            }

                            ProfilePage.TEACHING_SYNC -> {
                                SettingsSection {
                                    SettingsValue("同步账号", maskAccount(s.account)); SettingsDivider()
                                    SettingsValue("数据来源", "新版正方教务系统"); SettingsDivider()
                                    SettingsItem("教务系统地址", AppIcons.Outlined.Language, value = hostOf(s.baseUrl)) { editor = "url" }
                                }
                                SettingsHint("当前固定连接 jwxt.gxuwz.edu.cn 教务系统，凭据仅本地保存。")
                            }

                            ProfilePage.SERVICES -> {
                                SettingsSection {
                                    AccountItem("喝水账户", AppIcons.Outlined.WaterDrop, maskAccount(water.phone), water.loggedIn, water.busy, { go(ProfilePage.WATER) }, divider = true)
                                    AccountItem("洗澡账户", AppIcons.Outlined.Shower, maskAccount(shower.phone), shower.loggedIn, shower.busy, { go(ProfilePage.SHOWER) }, divider = true)
                                    AccountItem("学习通账户", Icons.Outlined.Notifications, maskAccount(xuexitong.phone), xuexitong.loggedIn && !xuexitong.sessionExpired, xuexitong.busy, { go(ProfilePage.XUEXITONG) })
                                }
                            }

                            ProfilePage.WATER -> WaterAccountPage(water, waterModel) { confirm = it }
                            ProfilePage.SHOWER -> ShowerAccountPage(shower, showerModel) { confirm = it }
                            ProfilePage.XUEXITONG -> XuexitongAccountPage(xuexitong, xuexitongModel)

                            ProfilePage.PERSONALIZATION -> {
                                val isAutoBackdrop = BackdropTheme.isAuto(s.backdropTheme)
                                val currentBackdrop = BackdropTheme.resolve(s.backdropTheme, IsDark)
                                val currentFont = AppFontStyle.of(s.fontStyle)
                                val hasCustomBg = s.customBackdropPath.isNotBlank()
                                SettingsSection("主题与外观") {
                                    SettingsItem(
                                        "主题风格",
                                        AppIcons.Outlined.Palette,
                                        value = when {
                                            hasCustomBg -> "自定义图片"
                                            isAutoBackdrop -> "跟随系统 (${currentBackdrop.zhTitle})"
                                            else -> currentBackdrop.zhTitle
                                        },
                                        divider = true,
                                    ) { editor = "backdropTheme" }
                                    SettingsItem(
                                        "自定义背景图片",
                                        AppIcons.Outlined.Image,
                                        value = if (hasCustomBg) "已设置" else null,
                                        divider = true,
                                    ) {
                                        if (hasCustomBg) editor = "customBackdrop"
                                        else pickCustomBackdrop.launch("image/*")
                                    }
                                    SettingsSwitchItem(
                                        title = "背景纹理叠加",
                                        icon = AppIcons.Outlined.AutoAwesome,
                                        checked = s.kyotoDigits,
                                        onChange = viewModel::setKyotoDigits,
                                    )
                                }
                                SettingsSection("字体") {
                                    SettingsItem("字体模式", AppIcons.Outlined.TextFields, value = currentFont.label) { editor = "fontStyle" }
                                }
                            }

                            ProfilePage.APP -> {
                                SettingsSection {
                                    SettingsItem("欢迎与初次设置", AppIcons.Outlined.WavingHand, divider = true, onClick = viewModel::reopenWelcome)
                                    SettingsItem("高级设置", Icons.Outlined.Settings) { go(ProfilePage.ADVANCED) }
                                }
                            }

                            ProfilePage.ADVANCED -> {
                                SettingsSection {
                                    SettingsItem("教务连接设置", AppIcons.Outlined.Language, divider = true) { go(ProfilePage.TEACHING_SYNC) }
                                    SettingsSwitchItem("预测性返回手势", AppIcons.Outlined.Swipe, "滑动返回时预览上一页", s.predictiveBack, viewModel::setPredictiveBack)
                                }
                            }

                            ProfilePage.ABOUT -> AboutPage(
                                openLicenses = { go(ProfilePage.LICENSES) },
                                state = state,
                                onCheckUpdate = { viewModel.checkUpdate(manual = true) },
                                onOpenEasterEggStats = { go(ProfilePage.INSIGHTS) },
                            )

                            ProfilePage.LICENSES -> LicensesPage(infoModel)
                            ProfilePage.INSIGHTS -> Unit
                        }
                    }
                }
            }
        }
        }
        ProfileEditors(
            editor = editor,
            settings = s,
            start = start,
            model = viewModel,
            onPickCustomBackdrop = { pickCustomBackdrop.launch("image/*") },
            dismiss = { editor = null },
        )
        confirm?.let { action ->
            val user = action == "user"
            val waterAction = action.startsWith("water")
            val relogin = action.endsWith("login")
            val service = if (waterAction) "喝水" else "洗澡"
            val busy = if (user) state.syncing || state.backgroundSyncing else if (waterAction) water.busy else shower.busy
            AlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text(if (user) "确认退出当前用户？" else if (relogin) "重新登录${service}账户？" else "退出${service}账户？", color = InkDark) },
                text = {
                    Text(
                        if (user) "将清除本机保存的教务账号密码与课表缓存。之后可在“我的”重新登录，喝水与洗澡账户不受影响。"
                        else "仅移除${service}服务的登录凭据，保留同一账户的默认设备，其他账户不受影响。",
                        color = InkMid,
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            confirm = null
                            if (user) {
                                stack = listOf(ProfilePage.HOME.name)
                                viewModel.logout()
                            } else if (waterAction) waterModel.logout() else showerModel.logout()
                        },
                    ) { Text(if (relogin) "重新登录" else "退出", color = DangerFg) }
                },
                dismissButton = { TextButton(onClick = { confirm = null }) { Text("取消", color = InkGray) } },
                containerColor = NativeSheetFill,
                shape = RoundedCornerShape(24.dp),
            )
        }
    }
}

@Composable
private fun ProfileHeroCard(
    name: String,
    studentId: String,
    currentWeek: Int,
    termWeeks: Int,
    doneLessons: Int,
    totalLessons: Int,
    percent: Int,
    ratio: Float,
    onAccountClick: () -> Unit,
) {
    NativeGlassPanel(corner = NativeRadius.Card) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onAccountClick)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            StudentAvatar(name)
            Column(Modifier.weight(1f)) {
                Text(name, color = InkDark, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (studentId.isBlank()) "点击登录并同步课表" else "学号 $studentId",
                    color = InkGray,
                    fontSize = 12.sp,
                    style = TabularStyle,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            NativeChevron()
        }
        NativeInsetDivider(startPadding = 22.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("学期进度", color = InkDark, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                Text(
                    "$percent%",
                    color = InkMid,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    style = MonoTabularStyle,
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(WellBg),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(ratio.coerceIn(0.03f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(InkDark.copy(alpha = 0.88f)),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(NothingRed)
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("第 $currentWeek/$termWeeks 周", color = InkGray, fontSize = 11.5.sp, style = MonoTabularStyle)
                Text(
                    if (totalLessons > 0) "$doneLessons/$totalLessons 节" else "已上 $doneLessons 节",
                    color = InkGray,
                    fontSize = 11.5.sp,
                    style = MonoTabularStyle,
                )
            }
        }
    }
}

private fun hostOf(url: String) = runCatching { java.net.URI(url).host ?: url }.getOrDefault(url)
