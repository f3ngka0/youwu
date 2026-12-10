package com.fengkao.timetable.ui.schedule

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import com.fengkao.timetable.ui.theme.AppIcons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fengkao.timetable.data.TermCalculator
import com.fengkao.timetable.data.model.CourseBlock
import com.fengkao.timetable.data.model.CourseNote
import com.fengkao.timetable.data.model.PeriodTime
import com.fengkao.timetable.data.xuexitong.ScheduleChange
import com.fengkao.timetable.ui.GlassBarState
import com.fengkao.timetable.ui.LocalArrangeMode
import com.fengkao.timetable.ui.LocalOpenProfile
import com.fengkao.timetable.ui.MainUiState
import com.fengkao.timetable.ui.MainViewModel
import com.fengkao.timetable.ui.theme.AccentAmber
import com.fengkao.timetable.ui.theme.AccentGlow
import com.fengkao.timetable.ui.theme.AtmosphereVariant
import com.fengkao.timetable.ui.theme.CoursePalette
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.IsDark
import com.fengkao.timetable.ui.theme.NativeAccountCircleButton
import com.fengkao.timetable.ui.theme.NativeGlassCircleButton
import com.fengkao.timetable.ui.theme.NativeGlassPanel
import com.fengkao.timetable.ui.theme.NativeInsetDivider
import com.fengkao.timetable.ui.theme.NativeOptionalAtmosphereBackdrop
import com.fengkao.timetable.ui.theme.NativeRadius
import com.fengkao.timetable.ui.theme.NativeSize
import com.fengkao.timetable.ui.theme.NativeSpace
import com.fengkao.timetable.ui.theme.NativeTopBar
import com.fengkao.timetable.ui.theme.NothingRed
import com.fengkao.timetable.ui.theme.SheetColor
import com.fengkao.timetable.ui.theme.SignalError
import com.fengkao.timetable.ui.theme.SkyInkPrimary
import com.fengkao.timetable.ui.theme.SkyInkSecondary
import com.fengkao.timetable.ui.theme.TabularStyle
import com.fengkao.timetable.ui.theme.WellBg
import com.fengkao.timetable.ui.theme.paletteFor
import com.fengkao.timetable.ui.theme.paletteMapForCourses
import com.fengkao.timetable.ui.xuexitong.XuexitongViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.time.LocalTime

private val DAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

private fun periodRangeText(pts: List<PeriodTime>, s: Int, e: Int): String {
    val st = pts.getOrNull(s - 1)?.startText() ?: "--:--"
    val en = pts.getOrNull(e - 1)?.endText() ?: "--:--"
    return "$st - $en"
}

private fun periodSpanText(start: Int, end: Int): String =
    if (end <= start) "第${start}节" else "${start}-${end}节"

/**
 * 「课表」全周视图 Tab：
 * - 统一顶栏：左「课表」+ 正下方可点「第 N 周 ▾」，右「+ 添加」+ 账户圆钮
 * - 无死白大底板：直接落在暖白清晨冷雾画布上，保留原色马卡龙与画布排课，滚动与悬浮液态玻璃底栏实时折射联动
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(
    viewModel: MainViewModel,
    xuexitongModel: XuexitongViewModel,
    pendingArrangeChange: ScheduleChange? = null,
    onConsumePendingChange: () -> Unit = {},
    drawBackdrop: Boolean = true,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings = state.settings
    val term = state.term ?: TermCalculator.autoTerm()
    val termStart = viewModel.termStartOf(settings, term)
    val openProfile = LocalOpenProfile.current

    var showPlusSheet by remember { mutableStateOf(false) }
    var showWeekSheet by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var detailCourse by remember { mutableStateOf<CourseBlock?>(null) }
    var conflictGroup by remember { mutableStateOf<ScheduleSlotGroup?>(null) }
    var arrange by remember { mutableStateOf<ArrangeState?>(null) }

    val setArrangeMode = LocalArrangeMode.current
    LaunchedEffect(arrange != null) { setArrangeMode(arrange != null) }

    val courses = remember(state.schedule, settings.customCourses) {
        (state.schedule?.courses.orEmpty()) + settings.customCourses.map { it.toCourseBlock() }
    }
    val isDark = IsDark
    val paletteMap = remember(courses, isDark) { paletteMapForCourses(courses) }
    val today = TermCalculator.today()
    val pts = settings.periodTimes()

    LaunchedEffect(pendingArrangeChange) {
        val change = pendingArrangeChange ?: return@LaunchedEffect
        onConsumePendingChange()
        val next = buildArrangeState(change, courses, settings.termWeeks, termStart)
        arrange = next
        if (change.toDate != null) viewModel.selectWeek(next.startWeek)
    }

    LaunchedEffect(Unit) {
        if (!state.courseNotesLoaded) viewModel.loadCourseNotes()
    }

    val nowClock by produceState(initialValue = LocalTime.now()) {
        while (true) {
            delay(30_000)
            value = LocalTime.now()
        }
    }

    val highlightKey = remember(courses, settings.hiddenCourses, today, nowClock, termStart, settings.termWeeks, pts) {
        findHighlightCourseKey(courses, settings.hiddenCourses, today, nowClock, termStart, settings.termWeeks, pts)
    }

    NativeOptionalAtmosphereBackdrop(enabled = drawBackdrop, variant = AtmosphereVariant.Hero) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            if (arrange == null) {
                NativeTopBar(
                    title = "课表",
                    subtitle = "第 ${state.week} 周",
                    onSubtitleClick = { showWeekSheet = true },
                    modifier = Modifier.padding(horizontal = NativeSpace.Lg).padding(top = NativeSpace.Xs, bottom = NativeSpace.Xxs),
                    trailing = {
                        NativeGlassCircleButton(
                            icon = Icons.Filled.Add,
                            contentDescription = "添加课程",
                            onClick = { showPlusSheet = true },
                        )
                        NativeAccountCircleButton(onClick = openProfile)
                    },
                )
            } else {
                ArrangeTopBar(onExit = { arrange = null })
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "第 ${state.week} 周",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkyInkPrimary,
                        style = TabularStyle,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "点击课表空白格开始排课",
                        fontSize = 12.sp,
                        color = SkyInkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 课表主体：透明直接浮在氛围画布上，支持左右拖曳切周
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        if (arrange == null) Modifier.pointerDragWeekSwitch { delta -> viewModel.changeWeek(delta) }
                        else Modifier
                    )
            ) {
                WeekAnimatedGrid(
                    state = state,
                    courses = courses,
                    paletteMap = paletteMap,
                    termStart = termStart,
                    today = today,
                    highlightCourseKey = highlightKey,
                    draft = arrange?.let { a ->
                        GridDraft(
                            slots = a.slots,
                            activeIndex = a.activeIndex,
                            conflictIndexes = a.conflictIndexes,
                            label = a.name,
                            place = a.place,
                            onGesture = a::onGesture,
                        )
                    },
                    onSlotClick = { group ->
                        if (arrange == null) {
                            if (group.hasConflict) conflictGroup = group else detailCourse = group.primary
                        }
                    },
                )
            }

            // 画布排课底部精简表单
            arrange?.let { a ->
                ArrangePanel(
                    state = a,
                    periodTimes = pts,
                    onCancel = { arrange = null },
                    onSave = {
                        a.build().forEach { viewModel.addCustomCourse(it) }
                        arrange = null
                        Toast.makeText(context, "已排入课表：${a.name.trim()}", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    // ---- "+" 菜单 Sheet ----
    if (showPlusSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPlusSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SheetColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text("课表操作", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = InkDark)
                Spacer(Modifier.height(12.dp))
                NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    PlusAction(AppIcons.Outlined.Checkroom, "添加课程") {
                        showPlusSheet = false
                        arrange = buildArrangeState(null, courses, settings.termWeeks, termStart)
                    }
                    NativeInsetDivider(startPadding = 48.dp)
                    PlusAction(Icons.Filled.Search, "搜索课程") { showPlusSheet = false; showSearch = true }
                    NativeInsetDivider(startPadding = 48.dp)
                    PlusAction(AppIcons.Outlined.CalendarMonth, "切换学期或周次") { showPlusSheet = false; showWeekSheet = true }
                    NativeInsetDivider(startPadding = 48.dp)
                    PlusAction(Icons.Filled.Refresh, "立即刷新课表") { showPlusSheet = false; viewModel.refresh() }
                    NativeInsetDivider(startPadding = 48.dp)
                    PlusAction(AppIcons.Filled.Today, "回到本周") { showPlusSheet = false; viewModel.jumpToday() }
                }
            }
        }
    }

    // ---- 学期 / 周次选择 Sheet ----
    if (showWeekSheet) {
        ModalBottomSheet(
            onDismissRequest = { showWeekSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SheetColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text("学期", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = InkDark)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TermCalculator.selectableTerms(term).forEach { t ->
                        FilterChip(
                            selected = t == term,
                            onClick = {
                                viewModel.selectTerm(t)
                                showWeekSheet = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = WellBg,
                                selectedContainerColor = InkDark,
                                labelColor = InkDark,
                                selectedLabelColor = if (IsDark) Color(0xFF111113) else Color.White,
                            ),
                            border = null,
                            label = { Text("${t.xnm}-${(t.xnm + 1) % 100} 第${t.term}学期", fontSize = 13.sp) },
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("周次", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = InkDark)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        viewModel.jumpToday()
                        showWeekSheet = false
                    }) { Text("回到本周", color = AccentAmber, fontWeight = FontWeight.SemiBold) }
                }
                val realWeek = TermCalculator.weekOf(termStart, today)
                if (today.isBefore(termStart) || realWeek > settings.termWeeks) {
                    Text(
                        if (today.isBefore(termStart)) "本学期尚未开始" else "本学期已结束（共 ${settings.termWeeks} 周）",
                        fontSize = 13.sp,
                        color = InkMid,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (w in 1..settings.termWeeks) {
                        FilterChip(
                            selected = w == state.week,
                            onClick = {
                                viewModel.selectWeek(w)
                                showWeekSheet = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = WellBg,
                                selectedContainerColor = InkDark,
                                labelColor = InkDark,
                                selectedLabelColor = if (IsDark) Color(0xFF111113) else Color.White,
                            ),
                            border = null,
                            label = {
                                Text(
                                    if (w == realWeek && !today.isBefore(termStart)) "本周 $w" else "第 $w 周",
                                    fontSize = 13.sp,
                                    style = TabularStyle,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    // ---- 搜索课程 Sheet ----
    if (showSearch) {
        SearchSheet(
            courses = courses,
            paletteMap = paletteMap,
            periodTimes = pts,
            onDismiss = { showSearch = false },
            onPick = {
                showSearch = false
                detailCourse = it
            },
        )
    }

    // ---- 冲突课程列表 Sheet ----
    conflictGroup?.let { picked ->
        val currentWeekCourses = courses.filter {
            it.dayOfWeek == picked.dayOfWeek &&
                it.coversWeek(state.week) &&
                it.stableKey !in settings.hiddenCourses
        }
        val liveGroup = groupDayConflicts(currentWeekCourses).firstOrNull { g ->
            g.startPeriod <= picked.endPeriod && picked.startPeriod <= g.endPeriod
        }
        if (liveGroup == null || !liveGroup.hasConflict) {
            LaunchedEffect(picked, liveGroup) { conflictGroup = null }
        } else {
            ConflictCoursesSheet(
                group = liveGroup,
                paletteMap = paletteMap,
                periodTimes = pts,
                onDismiss = { conflictGroup = null },
                onPickCourse = { course ->
                    conflictGroup = null
                    detailCourse = course
                },
                onHideCourse = { course ->
                    viewModel.toggleCourseHidden(course.stableKey)
                    Toast.makeText(context, "已隐藏《${course.name}》，可在设置中恢复", Toast.LENGTH_SHORT).show()
                },
                onDeleteCustomCourse = { course ->
                    val match = settings.customCourses.firstOrNull { it.toCourseBlock() == course }
                    if (match != null) {
                        viewModel.removeCustomCourse(match)
                        Toast.makeText(context, "已删除手动课程《${course.name}》", Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }
    }

    // ---- 课程详情与笔记 Sheet ----
    detailCourse?.let { course ->
        CourseDetailHost(
            course = course,
            state = state,
            viewModel = viewModel,
            onDismiss = { detailCourse = null },
        )
    }
}

/** 供「今日」与「课表」共同复用的课程详情 + 笔记查看/编辑宿主 */
@Composable
internal fun CourseDetailHost(
    course: CourseBlock,
    state: MainUiState,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var noteEditor by remember(course.stableKey) { mutableStateOf<CourseNote?>(null) }
    var noteEditorOpen by remember(course.stableKey) { mutableStateOf(false) }
    var noteView by remember(course.stableKey) { mutableStateOf<CourseNote?>(null) }
    val courseNotes = state.courseNotes.filter { it.course == course.name }

    if (!noteEditorOpen && noteView == null) {
        CourseDetailSheet(
            course = course,
            periodTimes = state.settings.periodTimes(),
            notes = courseNotes,
            onDismiss = onDismiss,
            onAddNote = {
                noteEditor = null
                noteEditorOpen = true
            },
            onOpenNote = { noteView = it },
            onToggleNoteDone = { viewModel.setCourseNoteDone(it.id, !it.done) },
        )
    }
    noteView?.let { viewed ->
        val live = state.courseNotes.firstOrNull { it.id == viewed.id } ?: viewed
        NoteViewSheet(
            courseName = course.name,
            note = live,
            onDismiss = { noteView = null },
            onEdit = {
                noteEditor = live
                noteView = null
                noteEditorOpen = true
            },
            onDelete = {
                viewModel.deleteCourseNote(live.id)
                noteView = null
            },
        )
    }
    if (noteEditorOpen) {
        NoteEditorSheet(
            courseName = course.name,
            existing = noteEditor,
            onDismiss = { noteEditorOpen = false },
            onSave = {
                viewModel.saveCourseNote(it)
                noteEditorOpen = false
                Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
            },
            onDelete = {
                viewModel.deleteCourseNote(it)
                noteEditorOpen = false
            },
            onImportImage = { bytes -> viewModel.importNoteImage(bytes) },
        )
    }
}

// ---------------------------------------------------------------- 周视图网格

@Composable
private fun WeekAnimatedGrid(
    state: MainUiState,
    courses: List<CourseBlock>,
    paletteMap: Map<String, CoursePalette>,
    termStart: LocalDate,
    today: LocalDate,
    highlightCourseKey: String?,
    draft: GridDraft? = null,
    onSlotClick: (ScheduleSlotGroup) -> Unit,
) {
    val settings = state.settings
    AnimatedContent(
        targetState = state.week,
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            val move = tween<IntOffset>(280, easing = FastOutSlowInEasing)
            (slideInHorizontally(move) { it * dir } + fadeIn(tween(180))) togetherWith
                (slideOutHorizontally(move) { -it * dir } + fadeOut(tween(180)))
        },
        label = "weekSlide",
    ) { week ->
        val ws = TermCalculator.weekStart(termStart, week)
        val wc = remember(courses, week, settings.hiddenCourses) {
            courses.filter { it.coversWeek(week) && it.stableKey !in settings.hiddenCourses }
        }
        val we = ws.plusDays(6)
        val dow = today.takeIf { !it.isBefore(ws) && !it.isAfter(we) }
        val listScroll = rememberScrollState()
        SyncBarScrim(listScroll)
        val draftTop = draft?.slots?.getOrNull(draft.activeIndex)?.start
        val density = androidx.compose.ui.platform.LocalDensity.current
        LaunchedEffect(draftTop) {
            if (draftTop == null) return@LaunchedEffect
            val rowPx = with(density) { ScheduleRowHeight.toPx() }
            val target = ((draftTop - 2) * rowPx).toInt().coerceAtLeast(0)
            listScroll.animateScrollTo(target)
        }
        Column(Modifier.fillMaxSize()) {
            // 横轴固定在顶部，不随下面课表上下滚动
            ScheduleWeekHeader(
                weekStart = ws,
                today = dow,
                showWeekend = settings.showWeekend,
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(listScroll)
            ) {
                ScheduleGrid(
                    weekCourses = wc,
                    weekStart = ws,
                    today = dow,
                    periodTimes = settings.periodTimes(),
                    paletteMap = paletteMap,
                    showWeekend = settings.showWeekend,
                    highlightCourseKey = highlightCourseKey,
                    draft = draft,
                    includeHeader = false,
                    scrollPxProvider = { listScroll.value },
                    onSlotClick = onSlotClick,
                )
                Spacer(Modifier.height(NativeSpace.BottomBarInset))
            }
        }
    }
}

@Composable
private fun PlusAction(
    icon: ImageVector,
    title: String,
    tint: Color = InkDark,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = if (tint == InkDark) InkMid else tint)
        Spacer(Modifier.width(13.dp))
        Text(title, fontSize = 15.sp, color = tint, fontWeight = FontWeight.Medium)
    }
}

/** 滚动 → 底栏遮罩联动 */
@Composable
internal fun SyncBarScrim(scrollState: androidx.compose.foundation.ScrollState) {
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.isScrollInProgress }
            .collectLatest { scrolling ->
                animate(
                    initialValue = GlassBarState.scrimBoost,
                    targetValue = if (scrolling) 1f else 0f,
                    animationSpec = tween(400),
                ) { v, _ -> GlassBarState.scrimBoost = v }
            }
    }
}

private fun Modifier.pointerDragWeekSwitch(onSwitch: (Int) -> Unit): Modifier =
    pointerInput(Unit) {
        var acc = 0f
        detectHorizontalDragGestures(
            onDragStart = { acc = 0f },
            onDragEnd = {
                if (acc < -90f) onSwitch(1) else if (acc > 90f) onSwitch(-1)
            },
        ) { change, dragAmount ->
            acc += dragAmount
            change.consume()
        }
    }

// ---------------------------------------------------------------- 冲突课程 Sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConflictCoursesSheet(
    group: ScheduleSlotGroup,
    paletteMap: Map<String, CoursePalette>,
    periodTimes: List<PeriodTime>,
    onDismiss: () -> Unit,
    onPickCourse: (CourseBlock) -> Unit,
    onHideCourse: (CourseBlock) -> Unit,
    onDeleteCustomCourse: (CourseBlock) -> Unit,
) {
    val dayLabel = DAY_NAMES[(group.dayOfWeek - 1).coerceIn(0, 6)]
    val spanLabel = periodSpanText(group.startPeriod, group.endPeriod)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NothingRed)
                )
                Text(
                    "课程冲突",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkDark,
                )
            }
            Text(
                "$dayLabel $spanLabel 共有 ${group.courses.size} 门重叠课程，点击查看详情",
                fontSize = 13.sp,
                color = InkMid,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(14.dp))
            NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                group.courses.forEachIndexed { idx, course ->
                    val pal = paletteMap[course.name] ?: paletteFor(course.name)
                    val tagText = when {
                        course.isCustom -> "手动添加"
                        "重修" in course.className -> "重修"
                        else -> "教务"
                    }
                    val tagTint = when {
                        "重修" in course.className -> NothingRed
                        course.isCustom -> AccentAmber
                        else -> InkMid
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPickCourse(course) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.width(4.dp).height(38.dp).clip(CircleShape).background(pal.bar))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    course.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InkDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(tagTint.copy(alpha = 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        tagText,
                                        fontSize = 10.5.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tagTint,
                                    )
                                }
                            }
                            Text(
                                "${periodSpanText(course.startPeriod, course.endPeriod)}  ${periodRangeText(periodTimes, course.startPeriod, course.endPeriod)}",
                                fontSize = 12.sp,
                                color = InkMid,
                                style = TabularStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val meta = listOf(course.place, course.teacher).filter { it.isNotBlank() }.joinToString("  ")
                            if (meta.isNotBlank()) {
                                Text(
                                    meta,
                                    fontSize = 12.sp,
                                    color = InkMid.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        if (course.isCustom) {
                            TextButton(onClick = { onDeleteCustomCourse(course) }) {
                                Text("删除", fontSize = 12.5.sp, color = NothingRed, fontWeight = FontWeight.Medium)
                            }
                        } else {
                            TextButton(onClick = { onHideCourse(course) }) {
                                Text("隐藏", fontSize = 12.5.sp, color = InkMid, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    if (idx < group.courses.lastIndex) NativeInsetDivider(startPadding = 32.dp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 课程详情 Sheet（Native 极简风格）

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseDetailSheet(
    course: CourseBlock,
    periodTimes: List<PeriodTime>,
    notes: List<CourseNote>,
    onDismiss: () -> Unit,
    onAddNote: () -> Unit,
    onOpenNote: (CourseNote) -> Unit,
    onToggleNoteDone: (CourseNote) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                course.name,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                color = InkDark,
            )
            val subtitle = listOf(course.teacher, course.place).filter { it.isNotBlank() }.joinToString("  ")
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    fontSize = 14.sp,
                    color = InkMid,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                val rows = listOf(
                    "时间" to "${DAY_NAMES[course.dayOfWeek - 1]} ${periodRangeText(periodTimes, course.startPeriod, course.endPeriod)}",
                    "节次" to periodSpanText(course.startPeriod, course.endPeriod),
                    "周次" to course.weeksText.ifBlank { course.weeks.joinToString("、") },
                    "地点" to course.place.ifBlank { "待定" },
                    "教师" to course.teacher.ifBlank { "待定" },
                    "校区" to course.campus.ifBlank { "—" },
                    "教学班" to course.className.ifBlank { "—" },
                ).filter { it.second != "—" }
                rows.forEachIndexed { idx, (label, value) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, fontSize = 14.sp, color = InkMid)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            value,
                            fontSize = 14.sp,
                            color = InkDark,
                            fontWeight = FontWeight.Medium,
                            style = TabularStyle,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (idx < rows.lastIndex) NativeInsetDivider(startPadding = 16.dp)
                }
            }

            Spacer(Modifier.height(18.dp))
            CourseNotesSection(
                notes = notes,
                onAdd = onAddNote,
                onOpen = onOpenNote,
                onToggleDone = onToggleNoteDone,
            )
        }
    }
}

// ---------------------------------------------------------------- 搜索

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchSheet(
    courses: List<CourseBlock>,
    paletteMap: Map<String, CoursePalette>,
    periodTimes: List<PeriodTime>,
    onDismiss: () -> Unit,
    onPick: (CourseBlock) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索课程、教师或教室") },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = InkMid) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            val trimmed = query.trim()
            val results = if (trimmed.isEmpty()) emptyList() else courses.filter {
                it.name.contains(trimmed, true) ||
                    it.teacher.contains(trimmed, true) ||
                    it.place.contains(trimmed, true)
            }
            if (results.isEmpty()) {
                Text(
                    if (trimmed.isEmpty()) "输入关键词查找本学期课程" else "没有匹配的课程",
                    fontSize = 13.sp,
                    color = InkMid,
                    modifier = Modifier.padding(vertical = 20.dp).fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            } else {
                NativeGlassPanel(corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        results.forEachIndexed { idx, c ->
                            SearchResultRow(c, periodTimes, paletteMap, onClick = { onPick(c) })
                            if (idx < results.lastIndex) NativeInsetDivider(startPadding = 34.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    course: CourseBlock,
    periodTimes: List<PeriodTime>,
    paletteMap: Map<String, CoursePalette>,
    onClick: () -> Unit,
) {
    val pal = paletteMap[course.name] ?: paletteFor(course.name)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.5.dp).height(24.dp).clip(CircleShape).background(pal.bar))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(course.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = InkDark)
            Text(
                "${periodRangeText(periodTimes, course.startPeriod, course.endPeriod)}  ${course.place}",
                fontSize = 12.sp,
                color = InkMid,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TabularStyle,
            )
        }
        Text(
            "${DAY_NAMES[course.dayOfWeek - 1]} ${periodSpanText(course.startPeriod, course.endPeriod)}",
            fontSize = 12.sp,
            color = InkMid,
            style = TabularStyle,
        )
    }
}

private fun findHighlightCourseKey(
    courses: List<CourseBlock>,
    hidden: Set<String>,
    today: LocalDate,
    now: LocalTime,
    termStart: LocalDate,
    termWeeks: Int,
    pts: List<PeriodTime>,
): String? {
    val realWeek = TermCalculator.weekOf(termStart, today)
    if (today.isBefore(termStart) || realWeek > termWeeks) return null
    val list = courses.filter {
        it.dayOfWeek == today.dayOfWeek.value && realWeek in it.weeks && it.stableKey !in hidden
    }.sortedBy { it.startPeriod }
    fun startOf(p: Int) = pts.getOrNull(p - 1)?.let { LocalTime.of(it.startHour, it.startMinute) }
    fun endOf(p: Int) = pts.getOrNull(p - 1)?.let { LocalTime.of(it.endHour, it.endMinute) }

    list.firstOrNull { c ->
        val st = startOf(c.startPeriod)
        val en = endOf(c.endPeriod)
        st != null && en != null && !now.isBefore(st) && !now.isAfter(en)
    }?.let { return it.stableKey }

    return list.firstOrNull { c ->
        val st = startOf(c.startPeriod)
        st != null && now.isBefore(st)
    }?.stableKey
}

private fun buildArrangeState(
    change: ScheduleChange?,
    courses: List<CourseBlock>,
    termWeeks: Int,
    termStart: LocalDate,
): ArrangeState {
    val known = change != null && change.applicable
    val day = if (known) change?.toDate?.dayOfWeek?.value else null
    val start = if (known) change?.toStartPeriod else null
    val end = if (known) change?.toEndPeriod else null
    val slot = if (day != null && start != null) {
        ArrangeSlot(day, start, (end ?: start).coerceAtLeast(start))
    } else {
        val todayDay = TermCalculator.today().dayOfWeek.value
        firstFreeSlot(courses, todayDay)
    }
    val week = if (known) {
        TermCalculator.weekOf(termStart, change?.toDate ?: TermCalculator.today())
            .coerceIn(1, termWeeks)
    } else null
    return ArrangeState(
        courses = courses,
        termWeeks = termWeeks,
        prefillName = change?.courseName.orEmpty(),
        prefillPlace = if (known) change?.place.orEmpty() else "",
        prefillSlots = listOf(slot),
        prefillWeek = week,
    )
}

private fun firstFreeSlot(courses: List<CourseBlock>, preferredDay: Int): ArrangeSlot {
    val days = listOf(preferredDay, 1, 3, 5, 2, 4, 6, 7).map { ((it - 1) % 7) + 1 }.distinct()
    for (d in days) {
        for (s in 1..11 step 2) {
            val e = s + 1
            val clash = courses.any { c ->
                c.dayOfWeek == d && !(e < c.startPeriod || s > c.endPeriod)
            }
            if (!clash) return ArrangeSlot(d, s, e)
        }
    }
    return ArrangeSlot(preferredDay, 1, 2)
}
