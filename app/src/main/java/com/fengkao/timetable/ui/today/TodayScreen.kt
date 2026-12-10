package com.fengkao.timetable.ui.today

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.fengkao.timetable.ui.theme.AppIcons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fengkao.timetable.data.TermCalculator
import com.fengkao.timetable.data.model.CourseBlock
import com.fengkao.timetable.data.model.PeriodTime
import com.fengkao.timetable.data.xuexitong.ScheduleChange
import com.fengkao.timetable.data.xuexitong.TaskItem
import com.fengkao.timetable.data.xuexitong.TaskStatus
import com.fengkao.timetable.ui.LocalOpenNoticeCenter
import com.fengkao.timetable.ui.LocalOpenProfile
import com.fengkao.timetable.ui.MainViewModel
import com.fengkao.timetable.ui.schedule.CourseDetailHost
import com.fengkao.timetable.ui.schedule.SyncBarScrim
import com.fengkao.timetable.ui.stats.StatsCalculator
import com.fengkao.timetable.ui.theme.AppFontStyle
import com.fengkao.timetable.ui.theme.AtmosphereVariant
import com.fengkao.timetable.ui.theme.EffectiveSkyTopIsDark
import com.fengkao.timetable.ui.theme.HeroDigitFamily
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.InkMuted
import com.fengkao.timetable.ui.theme.IsDark
import com.fengkao.timetable.ui.theme.MonoTabularStyle
import com.fengkao.timetable.ui.theme.NativeAccountCircleButton
import com.fengkao.timetable.ui.theme.NativeGlassCircleButton
import com.fengkao.timetable.ui.theme.NativeGlassFill
import com.fengkao.timetable.ui.theme.NativeGlassPanel
import com.fengkao.timetable.ui.theme.NativeOptionalAtmosphereBackdrop
import com.fengkao.timetable.ui.theme.NativeRadius
import com.fengkao.timetable.ui.theme.NativeSize
import com.fengkao.timetable.ui.theme.NativeSpace
import com.fengkao.timetable.ui.theme.NativeTopBar
import com.fengkao.timetable.ui.theme.NothingRed
import com.fengkao.timetable.ui.theme.SkyInkPrimary
import com.fengkao.timetable.ui.theme.SkyInkSecondary
import com.fengkao.timetable.ui.theme.StandardCardBorder
import com.fengkao.timetable.ui.theme.StandardCardSpecular
import com.fengkao.timetable.ui.theme.ThemePreference
import com.fengkao.timetable.ui.theme.WellBg
import com.fengkao.timetable.ui.xuexitong.XuexitongViewModel
import com.fengkao.timetable.widget.WidgetWeather
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val WEEKDAY_CHARS = listOf("一", "二", "三", "四", "五", "六", "日")
private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")

private data class TodayHeroModel(
    val eyebrow: String,
    val figure: String,
    val unit: String,
    val courseName: String,
    val courseMeta: String,
    val isLive: Boolean,
    val isFullClock: Boolean,
)

private enum class TodayItemState { Past, Active, Next, Future }

/**
 * 「今日」默认首屏：
 * 暖白冷雾画布 + 统一顶栏 + 左右平衡倒计时 Hero + 透明玻璃今日进度卡 + 马卡龙色标今日列表。
 */
@Composable
fun TodayScreen(
    viewModel: MainViewModel,
    xuexitongModel: XuexitongViewModel,
    onApplyScheduleChange: (ScheduleChange) -> Unit = {},
    drawBackdrop: Boolean = true,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val xuexitong by xuexitongModel.state.collectAsStateWithLifecycle()
    val openProfile = LocalOpenProfile.current
    val openNoticeCenter = LocalOpenNoticeCenter.current
    val context = LocalContext.current

    val settings = state.settings
    val term = state.term ?: TermCalculator.autoTerm()
    val termStart = viewModel.termStartOf(settings, term)
    val today = TermCalculator.today()
    val realWeek = TermCalculator.weekOf(termStart, today)
    val inTerm = !today.isBefore(termStart) && realWeek <= settings.termWeeks

    val courses = remember(state.schedule, settings.customCourses) {
        (state.schedule?.courses.orEmpty()) + settings.customCourses.map { it.toCourseBlock() }
    }
    val pts = settings.periodTimes()

    val nowClock by produceState(initialValue = LocalTime.now()) {
        while (true) {
            delay(30_000)
            value = LocalTime.now()
        }
    }
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }

    var detailCourse by remember { mutableStateOf<CourseBlock?>(null) }

    LaunchedEffect(detailCourse, state.noteCourseRequested) {
        if ((detailCourse != null || state.noteCourseRequested != null) && !state.courseNotesLoaded) {
            viewModel.loadCourseNotes()
        }
    }

    LaunchedEffect(state.openNoticesRequested) {
        if (state.openNoticesRequested) {
            viewModel.consumeOpenNotices()
            openNoticeCenter()
        }
    }
    LaunchedEffect(state.widgetCourseKey) {
        val key = state.widgetCourseKey ?: return@LaunchedEffect
        viewModel.consumeWidgetCourseKey()
        courses.firstOrNull { it.stableKey == key }?.let { detailCourse = it }
    }
    LaunchedEffect(state.noteCourseRequested) {
        val name = state.noteCourseRequested ?: return@LaunchedEffect
        viewModel.consumeNoteCourseRequest()
        courses.firstOrNull { it.name == name }?.let { detailCourse = it }
    }

    val todayCourses = remember(courses, settings.hiddenCourses, today, realWeek, inTerm) {
        if (!inTerm) emptyList()
        else courses.filter {
            it.dayOfWeek == today.dayOfWeek.value && realWeek in it.weeks && it.stableKey !in settings.hiddenCourses
        }.sortedBy { it.startPeriod }
    }

    val termWeeks = settings.termWeeks.coerceAtLeast(1)
    val clampedWeek = realWeek.coerceIn(1, termWeeks)
    val visibleCourses = remember(courses, settings.hiddenCourses) {
        courses.filterNot { it.stableKey in settings.hiddenCourses }
    }
    val weeklyLessons = remember(visibleCourses, termWeeks) {
        val counts = IntArray(termWeeks.coerceAtLeast(1))
        for (c in visibleCourses) {
            val l = (c.endPeriod - c.startPeriod + 1).coerceAtLeast(1)
            for (w in c.weeks) {
                if (w in 1..counts.size) counts[w - 1] += l
            }
        }
        counts.toList()
    }
    val termProgress = remember(visibleCourses, clampedWeek, termWeeks) {
        StatsCalculator.semesterProgress(visibleCourses, clampedWeek, termWeeks)
    }

    val hero = remember(courses, todayCourses, settings.hiddenCourses, today, nowClock, termStart, settings.termWeeks, pts) {
        computeTodayHero(courses, todayCourses, settings.hiddenCourses, today, nowClock, termStart, settings.termWeeks, pts)
    }

    val pendingTodos = remember(xuexitong.tasks, xuexitong.doneTaskKeys, nowMillis) {
        xuexitong.tasks.filter {
            com.fengkao.timetable.data.xuexitong.NoticeExtract.statusOf(it.deadlineMillis, nowMillis) != TaskStatus.CLOSED &&
                it.key !in xuexitong.doneTaskKeys
        }
    }
    val hasUrgentTodo = remember(pendingTodos, nowMillis) {
        pendingTodos.any { t ->
            com.fengkao.timetable.data.xuexitong.NoticeExtract.statusOf(t.deadlineMillis, nowMillis) == TaskStatus.URGENT
        }
    }
    val hasBadge = xuexitong.unreadCount > 0 || hasUrgentTodo

    val scope = rememberCoroutineScope()
    var weather by remember { mutableStateOf<WidgetWeather.Info?>(null) }
    LaunchedEffect(Unit) {
        val cached = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            WidgetWeather.cached(context)
        }
        if (cached != null) weather = cached
        if (cached == null || cached.rain15m.isEmpty() || !WidgetWeather.isFresh(context)) {
            WidgetWeather.refresh(context)?.let { weather = it }
        }
    }

    val dayChar = WEEKDAY_CHARS[(today.dayOfWeek.value - 1).coerceIn(0, 6)]
    val subtitleText = if (inTerm) "第 $realWeek 周 周$dayChar" else "周$dayChar"

    val scrollState = rememberScrollState()
    SyncBarScrim(scrollState)

    NativeOptionalAtmosphereBackdrop(enabled = drawBackdrop, variant = AtmosphereVariant.Hero) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = NativeSpace.Lg)
                .padding(top = NativeSpace.Xs, bottom = NativeSpace.BottomBarInset),
        ) {
            // 统一顶栏：与「服务」「课表」完全一致的大标题 + 副标 + 右上双玻璃圆钮
            NativeTopBar(
                title = "今日",
                subtitle = subtitleText,
                trailing = {
                    NativeGlassCircleButton(
                        icon = Icons.Outlined.Notifications,
                        contentDescription = "通知",
                        badgeDot = hasBadge,
                        onClick = openNoticeCenter,
                    )
                    NativeAccountCircleButton(onClick = openProfile)
                },
            )

            Spacer(Modifier.height(18.dp))

            // 平衡 Hero 区：左上状态+超大点阵时间 | 右上当日进程正圆 16 点阵微表盘 + 下方完整课名行
            TodayHeroSection(hero = hero, nowClock = nowClock)

            Spacer(Modifier.height(18.dp))

            // 今日课程速览板（方案三：无分割线紧凑单行，全部课程一眼看全，右侧教室同轴居中）
            NativeGlassPanel(corner = NativeRadius.Card, modifier = Modifier.fillMaxWidth()) {
                if (todayCourses.isEmpty()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (inTerm) "今日无课" else "当前不在学期内",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkDark,
                        )
                        if (inTerm && hero.eyebrow.endsWith("首节") && hero.courseName.isNotBlank()) {
                            Text(
                                "${hero.eyebrow} ${hero.figure}",
                                style = MonoTabularStyle.copy(
                                    fontSize = 12.sp,
                                    color = InkMuted,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    val itemStates = remember(todayCourses, pts, nowClock) {
                        computeTodayItemStates(todayCourses, pts, nowClock)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        todayCourses.forEachIndexed { idx, course ->
                            val startText = pts.getOrNull(course.startPeriod - 1)?.startText().orEmpty()
                            TodayCourseRow(
                                course = course,
                                startText = startText,
                                state = itemStates[idx],
                                onClick = { detailCourse = course },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 对称双格 Bento 小组件：校园天气（点击刷新 + 2H 降水格）+ 待办作业计数卡
            TodayBentoRow(
                weather = weather,
                pendingTodos = pendingTodos,
                nowMillis = nowMillis,
                onRefreshWeather = {
                    scope.launch {
                        val fresh = WidgetWeather.refresh(context, force = true)
                        if (fresh != null) {
                            weather = fresh
                            Toast.makeText(context, "天气已更新", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onOpenNotices = openNoticeCenter,
            )

            Spacer(Modifier.height(14.dp))

            // 底部 4×2 学期宽幅仪表盘：已上课时 + 距考试周 + 每周 LED 点阵课量柱阵
            TodayTermDashboardCard(
                progress = termProgress,
                weeklyLessons = weeklyLessons,
                currentWeek = clampedWeek,
                termWeeks = termWeeks,
            )
        }
    }

    // ---- 课程详情与笔记 Sheet（与课表页共用） ----
    detailCourse?.let { course ->
        CourseDetailHost(
            course = course,
            state = state,
            viewModel = viewModel,
            onDismiss = { detailCourse = null },
        )
    }
}

@Composable
private fun TodayHeroSection(hero: TodayHeroModel, nowClock: LocalTime) {
    val heroShadow = Shadow(
        color = if (EffectiveSkyTopIsDark) Color(0x8804060B) else Color(0x55FFFFFF),
        offset = Offset.Zero,
        blurRadius = 8f,
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = 96.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(end = 12.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (hero.isLive) {
                        Box(
                            modifier = Modifier.size(11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .clip(CircleShape)
                                    .background(NothingRed.copy(alpha = 0.24f))
                            )
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(NothingRed)
                            )
                        }
                    } else {
                        Box(
                            Modifier
                                .size(7.dp)
                                .border(1.5.dp, SkyInkSecondary.copy(alpha = 0.72f), CircleShape)
                        )
                    }
                    Text(
                        hero.eyebrow,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = SkyInkSecondary,
                        style = TextStyle(shadow = heroShadow),
                    )
                }
                Row {
                    val isDotFont = ThemePreference.fontStyle == AppFontStyle.DotMatrix
                    if (hero.isFullClock && ":" in hero.figure) {
                        val parts = hero.figure.split(":", limit = 2)
                        val clockFontSize = if (isDotFont) 58.sp else 62.sp
                        val clockStyle = TextStyle(
                            fontFamily = HeroDigitFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = clockFontSize,
                            lineHeight = clockFontSize,
                            letterSpacing = (-1.5).sp,
                            color = SkyInkPrimary,
                            fontFeatureSettings = "tnum",
                            shadow = heroShadow,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        )
                        // 保留完整像素冒号，向上微调使其与左右数字实际可见墨水中心对齐（不掉出基线下方）
                        val colonOffsetY = if (isDotFont) (-5.5).dp else (-2.5).dp
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(parts[0], style = clockStyle)
                            Text(
                                text = ":",
                                style = clockStyle.copy(letterSpacing = (-2).sp),
                                modifier = Modifier.offset(y = colonOffsetY),
                            )
                            Text(parts[1], style = clockStyle)
                        }
                    } else {
                        val figSize = when {
                            hero.figure.length <= 2 -> 74.sp
                            hero.figure.length <= 4 -> 58.sp
                            else -> 46.sp
                        }
                        Text(
                            hero.figure,
                            style = TextStyle(
                                fontFamily = HeroDigitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = figSize,
                                lineHeight = figSize,
                                letterSpacing = (-2).sp,
                                color = SkyInkPrimary,
                                shadow = heroShadow,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    if (hero.unit.isNotBlank()) {
                        Spacer(Modifier.width(7.dp))
                        Text(
                            hero.unit,
                            style = MonoTabularStyle.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                                color = SkyInkSecondary.copy(alpha = 0.86f),
                                shadow = heroShadow,
                            ),
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                }
            }
            TodayDayProgressDial(nowClock = nowClock)
        }
        if (hero.courseName.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    hero.courseName,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SkyInkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = heroShadow),
                    modifier = Modifier.weight(1f),
                )
                if (hero.courseMeta.isNotBlank()) {
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.width(96.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            hero.courseMeta,
                            style = MonoTabularStyle.copy(
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = SkyInkSecondary,
                                shadow = heroShadow,
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** 右上正圆「当日进程」微表盘：点阵主题为 16 点阵环，瑞士仪器主题为 24 刻度游标卡尺表盘。 */
@Composable
private fun TodayDayProgressDial(nowClock: LocalTime) {
    val fraction = ((nowClock.hour * 60 + nowClock.minute) / 1440f).coerceIn(0f, 1f)
    val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
    val isSwiss = ThemePreference.isSwissTheme
    val litColor = InkDark.copy(alpha = 0.88f)
    val dimColor = if (isSwiss) InkDark.copy(alpha = 0.18f) else InkMuted.copy(alpha = 0.28f)

    Box(
        modifier = Modifier
            .size(96.dp)
            .shadow(
                elevation = if (IsDark) 0.dp else 7.dp,
                shape = CircleShape,
                ambientColor = Color(0x16111317),
                spotColor = Color(0x1E111317),
            )
            .clip(CircleShape)
            .background(NativeGlassFill)
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(listOf(StandardCardSpecular, StandardCardBorder)),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            if (isSwiss) {
                val ticks = 24
                val rOut = size.minDimension * 0.445f
                val rInMajor = size.minDimension * 0.378f
                val rInMinor = size.minDimension * 0.402f
                val activeIdx = (fraction * ticks).toInt().coerceIn(0, ticks - 1)
                val majorStroke = 1.6.dp.toPx()
                val minorStroke = 1.1.dp.toPx()
                val headStroke = 2.2.dp.toPx()
                for (i in 0 until ticks) {
                    val angle = (-90.0 + (360.0 / ticks) * i) * PI / 180.0
                    val cosA = cos(angle).toFloat()
                    val sinA = sin(angle).toFloat()
                    val isMajor = i % 6 == 0
                    val isHead = i == activeIdx
                    val rIn = when {
                        isHead -> rInMajor - 1.5.dp.toPx()
                        isMajor -> rInMajor
                        else -> rInMinor
                    }
                    val col = when {
                        isHead -> NothingRed
                        i < activeIdx -> litColor
                        else -> dimColor
                    }
                    drawLine(
                        color = col,
                        start = Offset(cx + cosA * rIn, cy + sinA * rIn),
                        end = Offset(cx + cosA * rOut, cy + sinA * rOut),
                        strokeWidth = when {
                            isHead -> headStroke
                            isMajor -> majorStroke
                            else -> minorStroke
                        },
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                val totalDots = 16
                val activeDots = (fraction * totalDots).roundToInt().coerceIn(1, totalDots)
                val ringR = size.minDimension * 0.395f
                val baseDotR = 2.1.dp.toPx()
                val headDotR = 3.1.dp.toPx()
                for (i in 0 until totalDots) {
                    val angle = (-90.0 + (360.0 / totalDots) * i) * PI / 180.0
                    val x = cx + (cos(angle) * ringR).toFloat()
                    val y = cy + (sin(angle) * ringR).toFloat()
                    val isHead = i == activeDots - 1
                    when {
                        isHead -> drawCircle(color = NothingRed, radius = headDotR, center = Offset(x, y))
                        i < activeDots -> drawCircle(color = litColor, radius = baseDotR, center = Offset(x, y))
                        else -> drawCircle(color = dimColor, radius = baseDotR, center = Offset(x, y))
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$percent%",
                style = TextStyle(
                    fontFamily = HeroDigitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isSwiss) 20.sp else 19.sp,
                    lineHeight = 20.sp,
                    letterSpacing = (-0.6).sp,
                    color = InkDark,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "TODAY",
                style = MonoTabularStyle.copy(
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    letterSpacing = 0.6.sp,
                    color = InkMuted,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TodayCourseRow(
    course: CourseBlock,
    startText: String,
    state: TodayItemState,
    onClick: () -> Unit,
) {
    val isActive = state == TodayItemState.Active
    val isNext = state == TodayItemState.Next
    val isFocus = isActive || isNext
    val isPast = state == TodayItemState.Past
    // 严格遵守单一红点原则：仅「正在上课」亮红，其余统一单色灰阶
    val barColor = when (state) {
        TodayItemState.Active -> NothingRed
        TodayItemState.Next -> InkDark
        TodayItemState.Future -> InkMid.copy(alpha = 0.72f)
        TodayItemState.Past -> InkMuted.copy(alpha = 0.42f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 38.dp)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .alpha(if (isPast) 0.48f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(2.5.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(barColor)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = startText.ifBlank { "--:--" },
            style = MonoTabularStyle.copy(
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                fontWeight = if (isFocus) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isPast -> InkMuted
                    isActive -> NothingRed
                    isNext -> InkDark
                    else -> InkMid
                },
            ),
            maxLines = 1,
            modifier = Modifier.width(42.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = course.name,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            fontWeight = if (isFocus) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isPast) InkMid else InkDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (course.place.isNotBlank()) {
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier.width(88.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = course.place,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = when {
                        isPast -> InkMuted
                        isFocus -> InkMid
                        else -> InkMuted
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TodayBentoRow(
    weather: WidgetWeather.Info?,
    pendingTodos: List<TaskItem>,
    nowMillis: Long,
    onRefreshWeather: () -> Unit,
    onOpenNotices: () -> Unit,
) {
    val digitStyle = TextStyle(
        fontFamily = HeroDigitFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 38.sp,
        letterSpacing = (-1.0).sp,
        color = InkDark,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 左格：校园天气（点击可手动刷新 + 2H 降水脉冲突显）
        val rain = weather?.rain15m.orEmpty()
        val rainHit = remember(rain) { rain.indexOfFirst { it > 0.05f } }
        val rainTag = remember(weather, rainHit) {
            when {
                weather == null -> null
                rainHit == 0 -> "有雨"
                rainHit > 0 -> "${rainHit * 15}M"
                weather.code in 51..99 -> "有雨"
                else -> null
            }
        }

        NativeGlassPanel(
            corner = NativeRadius.Card,
            modifier = Modifier
                .weight(1f)
                .height(144.dp)
                .clip(RoundedCornerShape(NativeRadius.Card))
                .clickable(onClick = onRefreshWeather),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("校园天气", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = InkMid)
                    if (ThemePreference.isSwissTheme) {
                        SwissWeatherIcon(code = weather?.code ?: 3, tint = InkMid)
                    } else {
                        DotWeatherIcon(code = weather?.code ?: 3, tint = InkDark)
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (weather != null) {
                        Text(
                            text = "${weather.temp}°",
                            style = digitStyle,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                    } else {
                        Text(
                            text = "--°",
                            style = MonoTabularStyle.copy(
                                fontSize = 30.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkMuted,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    when {
                        rainTag != null -> Text(
                            text = rainTag,
                            style = MonoTabularStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = NothingRed,
                            ),
                            maxLines = 1,
                            modifier = Modifier
                                .alignByBaseline()
                                .drawBehind {
                                    val r = 2.75.dp.toPx()
                                    drawCircle(
                                        color = NothingRed,
                                        radius = r,
                                        center = Offset(r, size.height * 0.52f),
                                    )
                                }
                                .padding(start = 9.5.dp),
                        )
                        weather?.tempMin != null && weather.tempMax != null -> Text(
                            text = "${weather.tempMin}°/${weather.tempMax}°",
                            style = MonoTabularStyle.copy(fontSize = 11.sp, color = InkMuted),
                            modifier = Modifier.alignByBaseline(),
                            maxLines = 1,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    val offColor = InkMuted.copy(alpha = 0.28f)
                    val lightColor = InkDark.copy(alpha = 0.42f)
                    val barRadius = if (ThemePreference.isSwissTheme) 2.dp else 3.dp
                    Canvas(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    ) {
                        val slots = 8
                        val gap = 4.dp.toPx()
                        val segW = (size.width - gap * (slots - 1)) / slots
                        val r = CornerRadius(barRadius.toPx(), barRadius.toPx())
                        for (i in 0 until slots) {
                            val mm = rain.getOrElse(i) { 0f }
                            val c = when {
                                mm >= 0.25f -> NothingRed
                                mm > 0.02f -> lightColor
                                else -> offColor
                            }
                            drawRoundRect(
                                color = c,
                                topLeft = Offset(i * (segW + gap), 0f),
                                size = Size(segW, size.height),
                                cornerRadius = r,
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("NOW", style = MonoTabularStyle.copy(fontSize = 9.5.sp, color = InkMuted))
                        Text("2H", style = MonoTabularStyle.copy(fontSize = 9.5.sp, color = InkMuted))
                    }
                }
            }
        }

        // 右格：待办作业
        val urgentItems = remember(pendingTodos, nowMillis) {
            pendingTodos.map { t ->
                t.status == TaskStatus.URGENT ||
                    (t.deadlineMillis != null && t.deadlineMillis - nowMillis in 0..86_400_000L)
            }
        }
        val urgentCount = urgentItems.count { it }

        NativeGlassPanel(
            corner = NativeRadius.Card,
            modifier = Modifier
                .weight(1f)
                .height(144.dp)
                .clip(RoundedCornerShape(NativeRadius.Card))
                .clickable(onClick = onOpenNotices),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("待办作业", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = InkMid)
                    if (ThemePreference.isSwissTheme) {
                        SwissTodoIcon(hasUrgent = urgentCount > 0, tint = InkMid)
                    } else {
                        Icon(
                            imageVector = AppIcons.Outlined.NorthEast,
                            contentDescription = "查看待办",
                            tint = InkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${pendingTodos.size}",
                        style = digitStyle,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                    if (urgentCount > 0) {
                        Text(
                            text = "$urgentCount 急",
                            style = MonoTabularStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = NothingRed,
                            ),
                            modifier = Modifier
                                .alignByBaseline()
                                .drawBehind {
                                    val r = 2.75.dp.toPx()
                                    drawCircle(
                                        color = NothingRed,
                                        radius = r,
                                        center = Offset(r, size.height * 0.52f),
                                    )
                                }
                                .padding(start = 9.5.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    val offColor = InkMuted.copy(alpha = 0.28f)
                    val normalBarColor = InkDark.copy(alpha = 0.38f)
                    val barRadius = if (ThemePreference.isSwissTheme) 2.dp else 3.dp
                    Canvas(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    ) {
                        val r = CornerRadius(barRadius.toPx(), barRadius.toPx())
                        if (urgentItems.isEmpty()) {
                            val slots = 4
                            val gap = 5.dp.toPx()
                            val segW = (size.width - gap * (slots - 1)) / slots
                            for (i in 0 until slots) {
                                drawRoundRect(
                                    color = offColor,
                                    topLeft = Offset(i * (segW + gap), 0f),
                                    size = Size(segW, size.height),
                                    cornerRadius = r,
                                )
                            }
                        } else {
                            val shown = urgentItems.take(8)
                            val gap = 5.dp.toPx()
                            val segW = (size.width - gap * (shown.size - 1)) / shown.size
                            shown.forEachIndexed { i, isUrgent ->
                                drawRoundRect(
                                    color = if (isUrgent) NothingRed else normalBarColor,
                                    topLeft = Offset(i * (segW + gap), 0f),
                                    size = Size(segW, size.height),
                                    cornerRadius = r,
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("TASKS", style = MonoTabularStyle.copy(fontSize = 9.5.sp, color = InkMuted))
                        Text(if (urgentCount > 0) "24H" else "OK", style = MonoTabularStyle.copy(fontSize = 9.5.sp, color = InkMuted))
                    }
                }
            }
        }
    }
}

/**
 * 底部 4×2 学期仪表盘：
 * 数字收精至 32sp，让整屏形成 Hero(62-78sp) > Bento(38sp) > 学期(32sp) 的清晰阅读阶梯；
 * 下方点阵柱阵附带 W1 / W当前 / W末 极简坐标，仅当前周顶点亮唯一焦点红点。
 */
@Composable
private fun TodayTermDashboardCard(
    progress: StatsCalculator.SemesterProgress,
    weeklyLessons: List<Int>,
    currentWeek: Int,
    termWeeks: Int,
) {
    val statStyle = TextStyle(
        fontFamily = HeroDigitFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.8).sp,
        color = InkDark,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    NativeGlassPanel(
        corner = NativeRadius.Card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("已上课时", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = InkMid)
                    Row {
                        Text(
                            text = "${progress.doneLessons}",
                            style = statStyle,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                        if (progress.totalLessons > 0) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "/${progress.totalLessons}",
                                style = MonoTabularStyle.copy(
                                    fontSize = 12.sp,
                                    color = InkMuted,
                                ),
                                modifier = Modifier.alignByBaseline(),
                                maxLines = 1,
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("距考试周", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = InkMid)
                    Row {
                        val isExamNow = progress.weeksToExam == 0
                        Text(
                            text = if (isExamNow) "0" else "${progress.weeksToExam}",
                            style = statStyle.copy(
                                color = if (isExamNow) NothingRed else InkDark,
                            ),
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isExamNow) "本周" else "周",
                            fontSize = 12.sp,
                            color = if (isExamNow) NothingRed else InkMuted,
                            modifier = Modifier.alignByBaseline(),
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            val isSwiss = ThemePreference.isSwissTheme
            val pastDot = InkDark.copy(alpha = 0.86f)
            val curDot = InkDark
            val futureDot = InkMuted.copy(alpha = 0.52f)
            val examRing = InkMid.copy(alpha = 0.78f)
            val wellBar = WellBg
            val maxDots = 5

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isSwiss) 44.dp else 48.dp),
            ) {
                val count = termWeeks.coerceAtLeast(1)
                val barLevels = computeWeeklyLoadRatios(weeklyLessons, count)
                if (isSwiss) {
                    val gap = 4.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3.dp.toPx())
                    val r = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                    val strokeW = 1.2.dp.toPx()
                    for (i in 0 until count) {
                        val weekNum = i + 1
                        val level = barLevels.getOrElse(i) { 0.14f }
                        val ratio = if (level <= 0f) 0.14f else (0.24f + 0.76f * level)
                        val barH = (size.height * ratio).coerceAtLeast(5.dp.toPx())
                        val bx = i * (barW + gap)
                        val by = size.height - barH
                        val isExamWeek = weekNum == count
                        when {
                            weekNum == currentWeek -> drawRoundRect(
                                color = NothingRed,
                                topLeft = Offset(bx, by),
                                size = Size(barW, barH),
                                cornerRadius = r,
                            )
                            weekNum < currentWeek -> drawRoundRect(
                                color = InkDark.copy(alpha = 0.44f + 0.44f * level),
                                topLeft = Offset(bx, by),
                                size = Size(barW, barH),
                                cornerRadius = r,
                            )
                            isExamWeek -> drawRoundRect(
                                color = examRing,
                                topLeft = Offset(bx + strokeW * 0.5f, by + strokeW * 0.5f),
                                size = Size((barW - strokeW).coerceAtLeast(1f), (barH - strokeW).coerceAtLeast(1f)),
                                cornerRadius = r,
                                style = Stroke(width = strokeW),
                            )
                            else -> drawRoundRect(
                                color = wellBar,
                                topLeft = Offset(bx, by),
                                size = Size(barW, barH),
                                cornerRadius = r,
                            )
                        }
                    }
                } else {
                    val dotRadius = 2.3.dp.toPx()
                    val topRedRadius = 2.8.dp.toPx()
                    val haloRadius = 6.dp.toPx()
                    val padBottom = 2.dp.toPx()
                    val padTop = 3.dp.toPx()
                    val usableH = (size.height - padTop - padBottom - dotRadius * 2f).coerceAtLeast(1f)
                    val rowGap = (usableH / (maxDots - 1).coerceAtLeast(1)).coerceAtLeast(dotRadius * 2.4f)
                    val padX = topRedRadius + 3.dp.toPx()
                    val spanW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val stepX = if (count == 1) 0f else spanW / (count - 1).toFloat()

                    for (i in 0 until count) {
                        val weekNum = i + 1
                        val level = barLevels.getOrElse(i) { 0f }
                        val dotCount = if (level <= 0f) {
                            1
                        } else {
                            (1 + (level * (maxDots - 1)).roundToInt()).coerceIn(1, maxDots)
                        }
                        val cx = if (count == 1) size.width / 2f else padX + i * stepX
                        val isExamWeek = weekNum == count

                        for (row in 0 until dotCount) {
                            val cy = size.height - padBottom - dotRadius - row * rowGap
                            val isTop = row == dotCount - 1
                            when {
                                weekNum == currentWeek && isTop -> {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            0f to NothingRed.copy(alpha = 0.36f),
                                            1f to Color.Transparent,
                                            center = Offset(cx, cy),
                                            radius = haloRadius,
                                        ),
                                        radius = haloRadius,
                                        center = Offset(cx, cy),
                                    )
                                    drawCircle(
                                        color = NothingRed,
                                        radius = topRedRadius,
                                        center = Offset(cx, cy),
                                    )
                                }
                                weekNum == currentWeek -> {
                                    drawCircle(color = curDot, radius = dotRadius, center = Offset(cx, cy))
                                }
                                weekNum < currentWeek -> {
                                    drawCircle(color = pastDot, radius = dotRadius, center = Offset(cx, cy))
                                }
                                isExamWeek -> {
                                    drawCircle(
                                        color = examRing,
                                        radius = dotRadius,
                                        center = Offset(cx, cy),
                                        style = Stroke(width = 1.2.dp.toPx()),
                                    )
                                }
                                else -> {
                                    drawCircle(color = futureDot, radius = dotRadius, center = Offset(cx, cy))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("W1", style = MonoTabularStyle.copy(fontSize = 10.sp, color = InkMuted))
                Text("W$currentWeek", style = MonoTabularStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = InkMid))
                Text("W$termWeeks", style = MonoTabularStyle.copy(fontSize = 10.sp, color = InkMuted))
            }
        }
    }
}

@Composable
private fun SwissWeatherIcon(code: Int, tint: Color) {
    val isRain = code in 51..67 || code in 80..99
    val isClear = code == 0 || code == 1
    Canvas(Modifier.size(17.dp)) {
        val s = size.minDimension / 24f
        val strokeW = 1.7.dp.toPx()
        if (isClear) {
            val c = Offset(12f * s, 12f * s)
            val r = 4.6f * s
            drawCircle(color = NothingRed.copy(alpha = 0.16f), radius = r, center = c)
            drawCircle(color = NothingRed, radius = r, center = c, style = Stroke(width = strokeW))
            for (k in 0 until 8) {
                val a = k * PI / 4.0
                val ca = cos(a).toFloat()
                val sa = sin(a).toFloat()
                drawLine(
                    color = tint,
                    start = Offset(c.x + ca * 7.2f * s, c.y + sa * 7.2f * s),
                    end = Offset(c.x + ca * 9.3f * s, c.y + sa * 9.3f * s),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
            }
        } else {
            val cloudFill = if (isRain) NothingRed.copy(alpha = 0.12f) else tint.copy(alpha = 0.10f)
            val cloudStroke = if (isRain) NothingRed else tint
            val p = Path().apply {
                moveTo(7.2f * s, 16.5f * s)
                lineTo(17.4f * s, 16.5f * s)
                cubicTo(19.6f * s, 16.5f * s, 21f * s, 15f * s, 21f * s, 13f * s)
                cubicTo(21f * s, 11f * s, 19.4f * s, 9.5f * s, 17.3f * s, 9.6f * s)
                cubicTo(16.7f * s, 6.7f * s, 14.3f * s, 4.8f * s, 11.4f * s, 5.2f * s)
                cubicTo(9f * s, 5.5f * s, 7.2f * s, 7.4f * s, 6.9f * s, 9.8f * s)
                cubicTo(4.6f * s, 10.1f * s, 3f * s, 11.7f * s, 3f * s, 13.7f * s)
                cubicTo(3f * s, 15.4f * s, 4.7f * s, 16.5f * s, 7.2f * s, 16.5f * s)
                close()
            }
            drawPath(p, color = cloudFill)
            drawPath(p, color = cloudStroke, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (isRain) {
                for (dx in floatArrayOf(8f, 12f, 16f)) {
                    drawLine(
                        color = NothingRed,
                        start = Offset(dx * s, 19.2f * s),
                        end = Offset((dx - 0.8f) * s, 21.6f * s),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@Composable
private fun SwissTodoIcon(hasUrgent: Boolean, tint: Color) {
    Canvas(Modifier.size(17.dp)) {
        val s = size.minDimension / 24f
        val strokeW = 1.7.dp.toPx()
        val accentCol = if (hasUrgent) NothingRed else tint
        if (hasUrgent) {
            drawRoundRect(
                color = NothingRed.copy(alpha = 0.14f),
                topLeft = Offset(4.5f * s, 4.5f * s),
                size = Size(15f * s, 16f * s),
                cornerRadius = CornerRadius(3f * s, 3f * s),
            )
        }
        drawRoundRect(
            color = tint,
            topLeft = Offset(4.5f * s, 4.5f * s),
            size = Size(15f * s, 16f * s),
            cornerRadius = CornerRadius(3f * s, 3f * s),
            style = Stroke(width = strokeW),
        )
        drawLine(
            color = tint,
            start = Offset(9.2f * s, 3.2f * s),
            end = Offset(14.8f * s, 3.2f * s),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
        val check = Path().apply {
            moveTo(8.4f * s, 12.2f * s)
            lineTo(10.6f * s, 14.3f * s)
            lineTo(15.6f * s, 9.4f * s)
        }
        drawPath(check, color = accentCol, style = Stroke(width = strokeW * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(
            color = tint.copy(alpha = 0.68f),
            start = Offset(8.5f * s, 17f * s),
            end = Offset(15.5f * s, 17f * s),
            strokeWidth = strokeW * 0.9f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun DotWeatherIcon(code: Int, tint: Color) {
    val isRain = code in 51..67 || code in 80..99
    val isClear = code == 0 || code == 1
    Canvas(Modifier.size(16.dp)) {
        val u = size.width / 7f
        val r = u * 0.42f
        fun dot(gx: Float, gy: Float, c: Color = tint) {
            drawCircle(c, radius = r, center = Offset((gx + 0.5f) * u, (gy + 0.5f) * u))
        }
        if (isClear) {
            dot(3f, 3f); dot(3f, 0.7f); dot(3f, 5.3f); dot(0.7f, 3f); dot(5.3f, 3f)
            dot(1.4f, 1.4f); dot(4.6f, 1.4f); dot(1.4f, 4.6f); dot(4.6f, 4.6f)
        } else {
            dot(2f, 1.8f); dot(3f, 1.2f); dot(4f, 1.8f)
            dot(1f, 3f); dot(2f, 3f); dot(3f, 3f); dot(4f, 3f); dot(5f, 3f)
            if (isRain) {
                dot(1.8f, 5f, tint.copy(alpha = 0.65f))
                dot(3.4f, 5.7f, tint.copy(alpha = 0.65f))
                dot(4.8f, 4.8f, tint.copy(alpha = 0.65f))
            }
        }
    }
}

/** 按当学期真实课量分布做 Min-Max 动态归一化，放大各周之间的纵轴高低对比度。 */
internal fun computeWeeklyLoadRatios(weeklyLessons: List<Int>, count: Int): List<Float> {
    val sliced = List(count) { weeklyLessons.getOrElse(it) { 0 } }
    val sorted = sliced.filter { it > 0 }.sorted()
    if (sorted.isEmpty()) return List(count) { 0f }
    val minPositive = sorted.first().toFloat()
    val maxPositive = sorted.last().toFloat()
    if (maxPositive <= minPositive) return sliced.map { if (it <= 0) 0f else 0.7f }
    val p15Index = ((sorted.size - 1) * 0.15f).toInt().coerceIn(0, sorted.lastIndex)
    val baseMin = sorted[p15Index].toFloat().coerceAtMost(maxPositive - 1f)
    val span = (maxPositive - baseMin).coerceAtLeast(1f)
    return sliced.map { lessons ->
        when {
            lessons <= 0 -> 0f
            lessons < baseMin -> (lessons / baseMin * 0.14f).coerceIn(0.05f, 0.14f)
            else -> (0.14f + 0.86f * ((lessons - baseMin) / span)).coerceIn(0.14f, 1f)
        }
    }
}

private fun computeTodayItemStates(
    todayCourses: List<CourseBlock>,
    pts: List<PeriodTime>,
    now: LocalTime,
): List<TodayItemState> {
    if (todayCourses.isEmpty()) return emptyList()
    val startTimes = Array(pts.size) { i ->
        pts[i].let { LocalTime.of(it.startHour, it.startMinute) }
    }
    val endTimes = Array(pts.size) { i ->
        pts[i].let { LocalTime.of(it.endHour, it.endMinute) }
    }
    var nextKey: String? = null
    for (c in todayCourses) {
        val st = startTimes.getOrNull(c.startPeriod - 1) ?: continue
        if (now.isBefore(st)) {
            nextKey = c.stableKey
            break
        }
    }
    return todayCourses.map { course ->
        val start = startTimes.getOrNull(course.startPeriod - 1)
        val end = endTimes.getOrNull(course.endPeriod - 1)
        when {
            end != null && now.isAfter(end) -> TodayItemState.Past
            start != null && end != null && !now.isBefore(start) && !now.isAfter(end) -> TodayItemState.Active
            course.stableKey == nextKey -> TodayItemState.Next
            else -> TodayItemState.Future
        }
    }
}

private fun computeTodayHero(
    allCourses: List<CourseBlock>,
    todayCourses: List<CourseBlock>,
    hidden: Set<String>,
    today: LocalDate,
    now: LocalTime,
    termStart: LocalDate,
    termWeeks: Int,
    pts: List<PeriodTime>,
): TodayHeroModel {
    fun startOf(p: Int) = pts.getOrNull(p - 1)?.let { LocalTime.of(it.startHour, it.startMinute) }
    fun endOf(p: Int) = pts.getOrNull(p - 1)?.let { LocalTime.of(it.endHour, it.endMinute) }

    // 1. 正在上课
    for (c in todayCourses) {
        val st = startOf(c.startPeriod) ?: continue
        val en = endOf(c.endPeriod) ?: continue
        if (!now.isBefore(st) && !now.isAfter(en)) {
            val mins = Duration.between(now, en).toMinutes().coerceAtLeast(1)
            val useClock = mins >= 100
            val fig = if (useClock) en.format(TIME_FMT) else "$mins"
            val unit = if (useClock) "" else "MIN"
            val meta = c.place
            return TodayHeroModel(
                eyebrow = "距离下课",
                figure = fig,
                unit = unit,
                courseName = c.name,
                courseMeta = meta,
                isLive = true,
                isFullClock = useClock,
            )
        }
    }
    // 2. 今日下一节课
    for (c in todayCourses) {
        val st = startOf(c.startPeriod) ?: continue
        if (now.isBefore(st)) {
            val mins = Duration.between(now, st).toMinutes().coerceAtLeast(1)
            val useClock = mins >= 100
            val fig = if (useClock) st.format(TIME_FMT) else "$mins"
            val unit = if (useClock) "" else "MIN"
            val meta = c.place
            return TodayHeroModel(
                eyebrow = "距离上课",
                figure = fig,
                unit = unit,
                courseName = c.name,
                courseMeta = meta,
                // 仅 30 分钟内即将开课才点亮红点，提前数小时保持克制空心静点
                isLive = mins <= 30L,
                isFullClock = useClock,
            )
        }
    }
    // 3. 未来 7 天首节课（方案一：克制大时刻，空心静点不亮告警红）
    for (d in 1L..7L) {
        val day = today.plusDays(d)
        val w = TermCalculator.weekOf(termStart, day)
        if (day.isBefore(termStart) || w > termWeeks) continue
        val first = allCourses.filter {
            it.dayOfWeek == day.dayOfWeek.value && w in it.weeks && it.stableKey !in hidden
        }.minByOrNull { it.startPeriod } ?: continue
        val st = startOf(first.startPeriod)
        val eyebrow = if (d == 1L) "明天首节" else "周${WEEKDAY_CHARS[day.dayOfWeek.value - 1]}首节"
        return TodayHeroModel(
            eyebrow = eyebrow,
            figure = st?.format(TIME_FMT) ?: "--:--",
            unit = "",
            courseName = first.name,
            courseMeta = first.place,
            isLive = false,
            isFullClock = true,
        )
    }
    val inTerm = !today.isBefore(termStart) && TermCalculator.weekOf(termStart, today) <= termWeeks
    return TodayHeroModel(
        eyebrow = if (inTerm) "今日课程" else "假期中",
        figure = "--",
        unit = "",
        courseName = if (inTerm) "今天没有课程安排" else "当前不在学期内",
        courseMeta = "",
        isLive = false,
        isFullClock = false,
    )
}
