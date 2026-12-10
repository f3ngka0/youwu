package com.fengkao.timetable.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import com.fengkao.timetable.ui.theme.AppIcons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fengkao.timetable.data.xuexitong.ScheduleChange
import com.fengkao.timetable.ui.glass.FlClashLiquidGlassDock
import com.fengkao.timetable.ui.navigation.LocalPageActive
import com.fengkao.timetable.ui.navigation.LocalPredictiveBack
import com.fengkao.timetable.ui.profile.ProfileScreen
import com.fengkao.timetable.ui.schedule.ScheduleScreen
import com.fengkao.timetable.ui.service.ServiceScreen
import com.fengkao.timetable.ui.theme.AccentAmber
import com.fengkao.timetable.ui.theme.AtmosphereVariant
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.NativeAtmosphereBackdrop
import com.fengkao.timetable.ui.theme.SheetColor
import com.fengkao.timetable.ui.theme.appBackground
import com.fengkao.timetable.ui.today.TodayScreen
import com.fengkao.timetable.ui.water.ServiceMessage
import com.fengkao.timetable.ui.xuexitong.NoticeCenterScreen
import com.fengkao.timetable.ui.xuexitong.XuexitongLogin
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay

/** 课表滚动联动：滚动时底栏遮罩微调（ScheduleScreen / TodayScreen 写入，底栏读取） */
object GlassBarState {
    var scrimBoost by mutableStateOf(0f)
}

private val BarMaxWidth = 288.dp
private val BarEdgeMargin = 20.dp
private const val TabsCount = 3

private val TabDefs = listOf(
    Triple(0, AppIcons.Outlined.WbSunny, "今日"),
    Triple(1, AppIcons.Outlined.WaterDrop, "服务"),
    Triple(2, AppIcons.Outlined.CalendarMonth, "课表"),
)

/** 选项内容的按压缩放系数（拖动药丸时图标随之放大） */
val LocalTabPressScale = staticCompositionLocalOf<() -> Float> { { 1f } }

/** 画布排课模式开关：开启时底栏让位，把底部空间还给排课表单 */
val LocalArrangeMode = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

/** 打开「我的」全屏二级页面（由三个一级页右上角的账户玻璃圆钮触发） */
val LocalOpenProfile = staticCompositionLocalOf<() -> Unit> { {} }

/** 打开「通知中心」全屏二级页面（由今日页铃铛 / 待办卡 / 系统通知触发） */
val LocalOpenNoticeCenter = staticCompositionLocalOf<() -> Unit> { {} }

/** 主框架：3-Tab 居中悬浮液态玻璃底栏（今日 / 服务 / 课表）+ 「我的」「通知中心」全屏路由 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val xuexitongModel: com.fengkao.timetable.ui.xuexitong.XuexitongViewModel = viewModel()
    val xuexitong by xuexitongModel.state.collectAsStateWithLifecycle()
    com.fengkao.timetable.ui.xuexitong.XuexitongNotificationPermissionEffect(xuexitongModel)
    val tabStateHolder = rememberSaveableStateHolder()
    val backdrop = rememberLayerBackdrop()
    val context = LocalContext.current

    var arrangeActive by remember { mutableStateOf(false) }
    var profileOpen by rememberSaveable { mutableStateOf(false) }
    var noticeCenterOpen by rememberSaveable { mutableStateOf(false) }
    var showXuexitongLogin by rememberSaveable { mutableStateOf(false) }
    var pendingArrangeChange by remember { mutableStateOf<ScheduleChange?>(null) }

    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }

    val setArrangeMode = remember { { on: Boolean -> arrangeActive = on } }
    val openProfile = remember { { profileOpen = true } }
    val openNoticeCenter = remember { { noticeCenterOpen = true } }
    val bottomBarScrim = remember { { GlassBarState.scrimBoost } }

    BackHandler(enabled = profileOpen) { profileOpen = false }
    BackHandler(enabled = noticeCenterOpen && !profileOpen) { noticeCenterOpen = false }

    Box(
        Modifier
            .fillMaxSize()
            .background(appBackground())
    ) {
        // 内容注册为玻璃折射源：底栏实时折射滚动的马卡龙课程块与卡片；共享一张静态背景画布避免切 Tab 重复构建
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            NativeAtmosphereBackdrop(AtmosphereVariant.Hero) {
                AnimatedContent(
                    targetState = state.selectedTab.coerceIn(0, TabsCount - 1),
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
                    label = "tab",
                ) { tab ->
                    tabStateHolder.SaveableStateProvider(tab) {
                        CompositionLocalProvider(
                            LocalPredictiveBack provides state.settings.predictiveBack,
                            LocalPageActive provides (!profileOpen && !noticeCenterOpen && tab == state.selectedTab),
                            LocalArrangeMode provides setArrangeMode,
                            LocalOpenProfile provides openProfile,
                            LocalOpenNoticeCenter provides openNoticeCenter,
                        ) {
                            when (tab) {
                                1 -> ServiceScreen(drawBackdrop = false)
                                2 -> ScheduleScreen(
                                    viewModel = viewModel,
                                    xuexitongModel = xuexitongModel,
                                    pendingArrangeChange = pendingArrangeChange,
                                    onConsumePendingChange = { pendingArrangeChange = null },
                                    drawBackdrop = false,
                                )
                                else -> TodayScreen(
                                    viewModel = viewModel,
                                    xuexitongModel = xuexitongModel,
                                    onApplyScheduleChange = { change ->
                                        pendingArrangeChange = change
                                        viewModel.setTab(2)
                                    },
                                    drawBackdrop = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 排课模式或打开二级全屏页时收起底栏
        AnimatedVisibility(
            visible = !arrangeActive && !profileOpen && !noticeCenterOpen,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            GlassBottomBar(
                selected = state.selectedTab.coerceIn(0, TabsCount - 1),
                onTabSelected = viewModel::setTab,
                backdrop = backdrop,
                scrimBoost = bottomBarScrim,
                modifier = Modifier
                    .padding(horizontal = BarEdgeMargin)
                    .widthIn(max = BarMaxWidth)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            )
        }

        // 「通知中心」全屏二级覆盖层（由今日页铃铛 / 待办卡进入）
        AnimatedVisibility(
            visible = noticeCenterOpen && !profileOpen,
            enter = slideInHorizontally(tween(240)) { it / 5 } + fadeIn(tween(200)),
            exit = slideOutHorizontally(tween(200)) { it / 5 } + fadeOut(tween(180)),
        ) {
            val noticeCourses = remember(state.schedule, state.settings.customCourses) {
                (state.schedule?.courses.orEmpty()) + state.settings.customCourses.map { it.toCourseBlock() }
            }
            CompositionLocalProvider(
                LocalPredictiveBack provides state.settings.predictiveBack,
                LocalPageActive provides (noticeCenterOpen && !profileOpen),
            ) {
                NoticeCenterScreen(
                    notices = xuexitong.notices,
                    locallyReadIds = xuexitong.locallyReadIds,
                    archivedIds = xuexitong.archivedIds,
                    doneTaskKeys = xuexitong.doneTaskKeys,
                    unreadCount = xuexitong.unreadCount,
                    lastFetchAt = xuexitong.lastFetchAt,
                    loggedIn = xuexitong.loggedIn,
                    sessionExpired = xuexitong.sessionExpired,
                    busy = xuexitong.busy,
                    courses = noticeCourses,
                    now = nowMillis,
                    onBack = { noticeCenterOpen = false },
                    onRefresh = { xuexitongModel.refresh() },
                    onMarkAllRead = { xuexitongModel.markAllRead() },
                    onMarkRead = xuexitongModel::markRead,
                    onArchive = xuexitongModel::archive,
                    onUnarchive = xuexitongModel::unarchive,
                    onArchiveRead = { xuexitongModel.archiveRead() },
                    onTaskDone = { key, done -> xuexitongModel.setTaskDone(key, done) },
                    onConnect = { showXuexitongLogin = true },
                    onApplyChange = { change ->
                        noticeCenterOpen = false
                        pendingArrangeChange = change
                        viewModel.setTab(2)
                    },
                )
            }
        }

        // 「我的」全屏二级覆盖层（点任意一级页右上角账户圆钮进入）
        AnimatedVisibility(
            visible = profileOpen,
            enter = slideInHorizontally(tween(240)) { it / 5 } + fadeIn(tween(200)),
            exit = slideOutHorizontally(tween(200)) { it / 5 } + fadeOut(tween(180)),
        ) {
            CompositionLocalProvider(
                LocalPredictiveBack provides state.settings.predictiveBack,
                LocalPageActive provides profileOpen,
            ) {
                ProfileScreen(
                    viewModel = viewModel,
                    xuexitongModel = xuexitongModel,
                    onExit = { profileOpen = false },
                )
            }
        }
    }

    if (showXuexitongLogin) {
        ModalBottomSheet(
            onDismissRequest = { showXuexitongLogin = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SheetColor,
        ) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
                XuexitongLogin(
                    state = xuexitong,
                    model = xuexitongModel,
                    showHeading = true,
                    submitLabel = if (xuexitong.sessionExpired) "重新登录学习通" else "登录学习通",
                )
                ServiceMessage(xuexitong.message, xuexitong.error)
            }
        }
    }

    // 检查更新：冷启动静默查一次
    LaunchedEffect(Unit) { viewModel.autoCheckUpdate() }
    state.updateAvailable?.let { info ->
        com.fengkao.timetable.ui.update.UpdateDialog(
            info = info,
            onDownload = {
                com.fengkao.timetable.ui.update.openUpdatePage(context, info)
                viewModel.dismissUpdatePrompt()
            },
            onLater = { viewModel.dismissUpdatePrompt() },
            onSkipVersion = { viewModel.skipUpdateVersion(info.version) },
        )
    }
}

/**
 * 1:1 移植 FlClash Ultra 液态玻璃底栏（复用 FlClashLiquidGlassDock 实现水滴透镜折射与果冻晃动）。
 */
@Composable
private fun GlassBottomBar(
    selected: Int,
    onTabSelected: (Int) -> Unit,
    backdrop: Backdrop,
    scrimBoost: () -> Float,
    modifier: Modifier = Modifier,
) {
    FlClashLiquidGlassDock(
        count = TabsCount,
        selected = selected,
        onSelected = onTabSelected,
        backdrop = backdrop,
        modifier = modifier,
        barHeight = 62.dp,
        barPadding = 4.dp,
        lensGrowth = 8.dp,
        lensOverhang = 10.dp,
        accentTint = AccentAmber,
        idleTint = InkDark,
        scrimBoost = scrimBoost,
    ) { idx, tint, scale ->
        val (_, icon, label) = TabDefs[idx]
        TabContent(
            icon = icon,
            label = label,
            tint = tint,
            scale = scale,
        )
    }
}

/** 底栏 Tab 内容：图标在上（25dp）、11sp 文字在下，等比清晰缩放不压扁 */
@Composable
private fun TabContent(
    icon: ImageVector,
    label: String,
    tint: Color,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(25.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            color = tint,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
