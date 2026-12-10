package com.fengkao.timetable.ui.xuexitong

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.data.model.CourseBlock
import com.fengkao.timetable.data.xuexitong.NoticeCategory
import com.fengkao.timetable.data.xuexitong.NoticeExtract
import com.fengkao.timetable.data.xuexitong.NoticeFormat
import com.fengkao.timetable.data.xuexitong.ScheduleChange
import com.fengkao.timetable.data.xuexitong.TaskItem
import com.fengkao.timetable.data.xuexitong.TaskStatus
import com.fengkao.timetable.data.xuexitong.XuexitongNotice
import com.fengkao.timetable.ui.glass.FlClashLiquidGlassDock
import com.fengkao.timetable.ui.glass.LocalGlassBackdrop
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.AtmosphereVariant
import com.fengkao.timetable.ui.theme.HeroDigitFamily
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.MonoTabularStyle
import com.fengkao.timetable.ui.theme.NativeAtmosphereBackdrop
import com.fengkao.timetable.ui.theme.NativeGlassCircleButton
import com.fengkao.timetable.ui.theme.NativeSize
import com.fengkao.timetable.ui.theme.NativeSpace
import com.fengkao.timetable.ui.theme.NothingRed
import com.fengkao.timetable.ui.theme.SkyInkPrimary
import com.fengkao.timetable.ui.theme.SkyInkSecondary

private enum class NoticeFilter(val label: String) {
    ALL("全部"),
    UNREAD("未读"),
    HOMEWORK("作业/测验"),
    SIGNIN("签到"),
    ANNOUNCEMENT("课程公告"),
    ARCHIVED("归档"),
}

private enum class SheetTab(val label: String) {
    TODO("待办"),
    CHANGE("课表异动"),
    RAW("通知原文"),
}

/** 关键字匹配：任一字段合并后子串命中即可（不区分大小写、忽略空白）。 */
private fun containsNormalized(needle: String, vararg parts: String): Boolean {
    if (needle.isEmpty()) return true
    for (p in parts) {
        if (p.filterNot { it.isWhitespace() }.lowercase().contains(needle)) return true
    }
    val combined = parts.joinToString("\n").filterNot { it.isWhitespace() }.lowercase()
    return combined.contains(needle)
}

private fun XuexitongNotice.matches(needle: String): Boolean =
    containsNormalized(needle, title, content, sender, attachmentName, deadline.orEmpty())

private fun TaskItem.matches(needle: String): Boolean =
    containsNormalized(needle, courseName, title, latest.title, latest.content)

private fun ScheduleChange.matches(needle: String): Boolean =
    containsNormalized(needle, courseName, excerpt, place, notice.title)

/**
 * 通知中心全屏二级页面（Nothing 视觉风格 + 复用 FlClash Ultra 液态玻璃三段切换）。
 *
 * 学习通给的是一串「通知事件」，用户要的是「还有哪几件事要办」，所以这里分三层：
 * 默认停在「待办」（同一作业的 3 条提醒合并成 1 张卡），「课表异动」看调课停课，
 * 「通知原文」保留逐条流水的原始视图——不丢信息，只是默认折起来。
 */
@Composable
fun NoticeCenterScreen(
    notices: List<XuexitongNotice>,
    locallyReadIds: Set<String>,
    archivedIds: Set<String>,
    doneTaskKeys: Set<String>,
    unreadCount: Int,
    lastFetchAt: Long,
    loggedIn: Boolean,
    sessionExpired: Boolean,
    busy: Boolean,
    courses: List<CourseBlock>,
    now: Long,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onMarkAllRead: () -> Unit,
    onMarkRead: (String) -> Unit,
    onArchive: (String) -> Unit,
    onUnarchive: (String) -> Unit,
    onArchiveRead: () -> Unit,
    onTaskDone: (String, Boolean) -> Unit,
    onConnect: () -> Unit,
    onApplyChange: (ScheduleChange) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(SheetTab.TODO) }
    var filter by rememberSaveable { mutableStateOf(NoticeFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }

    fun isUnread(notice: XuexitongNotice) =
        notice.serverUnread && notice.id !in locallyReadIds

    val needle = remember(query) { query.trim().filterNot { it.isWhitespace() }.lowercase() }
    val keyword = query.trim()

    // 归档是「收起来」，不是「删掉」：默认三层视图都看不到，只有「归档」筛选能翻出来。
    val activeNotices = remember(notices, archivedIds) {
        notices.filter { it.id !in archivedIds }
    }
    val archivedNotices = remember(notices, archivedIds) {
        notices.filter { it.id in archivedIds }
    }

    val tasks by produceState(initialValue = emptyList<TaskItem>(), activeNotices, now) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            NoticeExtract.buildTasks(activeNotices, now)
        }
    }
    val changes by produceState(initialValue = emptyList<ScheduleChange>(), activeNotices) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            NoticeExtract.buildChanges(activeNotices)
        }
    }
    val isDark = com.fengkao.timetable.ui.theme.IsDark
    val courseVisualMap by produceState<Map<String, NoticeCourseVisual>>(initialValue = emptyMap(), notices, courses, isDark) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val names = courses.map { it.name }.distinct()
            buildMap(notices.size) {
                for (n in notices) {
                    put(n.id, noticeCourseVisual(n, names, isDark))
                }
            }
        }
    }
    val visibleTasks = remember(tasks, needle, doneTaskKeys) {
        val matched = if (needle.isEmpty()) tasks else tasks.filter { it.matches(needle) }
        matched.sortedBy { if (it.key in doneTaskKeys) 1 else 0 }
    }
    val visibleChanges = remember(changes, needle) {
        if (needle.isEmpty()) changes else changes.filter { it.matches(needle) }
    }

    val filtered = remember(activeNotices, archivedNotices, filter, locallyReadIds, needle) {
        val byCategory = when (filter) {
            NoticeFilter.ALL -> activeNotices
            NoticeFilter.UNREAD -> activeNotices.filter { it.serverUnread && it.id !in locallyReadIds }
            NoticeFilter.HOMEWORK -> activeNotices.filter { it.category == NoticeCategory.HOMEWORK }
            NoticeFilter.SIGNIN -> activeNotices.filter { it.category == NoticeCategory.SIGNIN }
            NoticeFilter.ANNOUNCEMENT -> activeNotices.filter { it.category == NoticeCategory.ANNOUNCEMENT }
            NoticeFilter.ARCHIVED -> archivedNotices
        }
        if (needle.isEmpty()) byCategory else byCategory.filter { it.matches(needle) }
    }

    val pendingTaskCount = remember(tasks, doneTaskKeys) {
        tasks.count { it.status != TaskStatus.CLOSED && it.key !in doneTaskKeys }
    }
    val badgeCount = if (pendingTaskCount > 0) pendingTaskCount else unreadCount

    NativeAtmosphereBackdrop(AtmosphereVariant.Hero) {
        val backdrop = LocalGlassBackdrop.current
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // ── 二级页顶栏：左 40dp 玻璃返回 + 居中「通知中心 + Doto 红色计数」 + 右 40dp 刷新圆钮
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NativeSpace.Lg, vertical = NativeSpace.Xs)
                    .heightIn(min = NativeSize.ControlMd),
                contentAlignment = Alignment.Center,
            ) {
                NativeGlassCircleButton(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = "返回",
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = NativeSize.ControlMd + NativeSpace.Xs),
                ) {
                    Text(
                        text = "通知中心",
                        color = SkyInkPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (badgeCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(NothingRed)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "%02d".format(badgeCount.coerceAtMost(99)),
                                color = Color.White,
                                fontFamily = HeroDigitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                NativeGlassCircleButton(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = "刷新通知",
                    onClick = { if (loggedIn && !busy) onRefresh() },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            // ── 摘要同步条（红点状态 + 等宽同步时刻胶囊）
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (loggedIn) NothingRed else NoticeFaint)
                    )
                    Text(
                        text = when {
                            !loggedIn -> "尚未连接学习通"
                            busy -> "正在同步学习通通知…"
                            else -> "$pendingTaskCount 项待办 · ${activeNotices.size} 条同步通知"
                        },
                        color = SkyInkSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(NoticeCardNothing)
                        .border(1.dp, NoticeBorderNothing, RoundedCornerShape(50))
                        .liquidPress(enabled = loggedIn && !busy, onClick = onRefresh)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (busy) "同步中…" else NoticeFormat.fetchAge(lastFetchAt),
                        color = NoticeSub,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        style = MonoTabularStyle,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Icon(
                        Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = NoticeSub,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }

            // ── 关键字搜索：极细边框硬件圆角框 + NothingRed 光标
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(NoticeCardNothing)
                    .border(1.dp, NoticeBorderNothing, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Search,
                    null,
                    tint = NoticeFaint,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            "搜索课程、作业或关键字",
                            color = NoticeMeta,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = NoticeInk, fontSize = 13.sp, lineHeight = 18.sp),
                        cursorBrush = SolidColor(NothingRed),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Outlined.Close,
                        "清空搜索",
                        tint = NoticeFaint,
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .liquidPress(pressedScale = 0.9f) { query = "" },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // ── 三段视图切换：直接复用底栏/服务页同款 FlClash Ultra 液态玻璃胶囊
            FlClashLiquidGlassDock(
                count = SheetTab.entries.size,
                selected = tab.ordinal,
                onSelected = { tab = SheetTab.entries[it] },
                backdrop = backdrop,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth(),
                barHeight = 46.dp,
                barPadding = 4.dp,
                lensGrowth = 5.dp,
                lensOverhang = 6.dp,
                accentTint = NothingRed,
                idleTint = InkMid,
            ) { idx, tint, _ ->
                val item = SheetTab.entries[idx]
                val count = when (item) {
                    SheetTab.TODO -> visibleTasks.count { it.status != TaskStatus.CLOSED }
                    SheetTab.CHANGE -> visibleChanges.size
                    SheetTab.RAW -> filtered.size
                }
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.label,
                        color = tint,
                        fontSize = 13.sp,
                        fontWeight = if (tab.ordinal == idx) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (count > 0) {
                        Text(
                            text = "$count",
                            color = tint.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            style = MonoTabularStyle,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // ── 分类筛选（仅通知原文）
            if (tab == SheetTab.RAW) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NoticeFilter.entries.forEach { item ->
                        FilterPill(
                            label = if (item == NoticeFilter.UNREAD) "未读 $unreadCount" else item.label,
                            selected = filter == item,
                            onClick = { filter = item },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            when {
                !loggedIn -> Box(Modifier.fillMaxWidth().weight(1f)) { ConnectState(onConnect = onConnect) }
                tab == SheetTab.TODO -> if (visibleTasks.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        EmptyState(
                            text = if (keyword.isNotEmpty()) "没有匹配「$keyword」的待办" else "没有待办",
                            hint = if (keyword.isNotEmpty()) {
                                "换个关键字，或点搜索框右侧 × 清空"
                            } else {
                                "学习通里有作业、考试时会自动汇总到这里"
                            },
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (sessionExpired) {
                            item { SessionExpiredBanner(onConnect = onConnect) }
                        }
                        items(visibleTasks, key = { it.key }) { task ->
                            val done = task.key in doneTaskKeys
                            TaskCard(
                                task = task,
                                now = now,
                                done = done,
                                onToggleDone = { onTaskDone(task.key, !done) },
                            )
                        }
                        item {
                            SheetFooter(
                                if (doneTaskKeys.isEmpty()) {
                                    "已合并同一份作业的多条提醒 · 截止时间来自学习通原文"
                                } else {
                                    "已完成 ${doneTaskKeys.size} 件会沉到列表底部 · 仅保存在本机"
                                }
                            )
                        }
                    }
                }

                tab == SheetTab.CHANGE -> if (visibleChanges.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        EmptyState(
                            text = "没有课表异动",
                            hint = "调课、停课、补课类公告会汇总到这里",
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (sessionExpired) {
                            item { SessionExpiredBanner(onConnect = onConnect) }
                        }
                        items(visibleChanges, key = { "change-${it.noticeId}" }) { change ->
                            ChangeCard(
                                change = change,
                                onApply = { onApplyChange(change) },
                            )
                        }
                        item {
                            SheetFooter(
                                "只有明确写清「改到哪天第几节」的公告才提供写入课表；" +
                                    "互调与停课需自行确认"
                            )
                        }
                    }
                }

                filtered.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f)) {
                    EmptyState(
                        text = when {
                            keyword.isNotEmpty() -> "没有匹配「$keyword」的通知"
                            notices.isEmpty() -> "暂无学习通通知"
                            else -> "当前分类暂无通知"
                        },
                        hint = when {
                            keyword.isNotEmpty() -> "换个关键字，或点搜索框右侧 × 清空"
                            notices.isEmpty() -> "有新的作业、签到或公告时会自动出现在这里"
                            else -> null
                        },
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (sessionExpired) {
                        item { SessionExpiredBanner(onConnect = onConnect) }
                    }
                    items(filtered, key = { it.id }) { notice ->
                        val archived = notice.id in archivedIds
                        val precomputedVisual = courseVisualMap[notice.id]
                        NoticeItemCard(
                            notice = notice,
                            courses = courses,
                            precomputedVisual = precomputedVisual,
                            unread = isUnread(notice),
                            expanded = expandedId == notice.id,
                            archived = archived,
                            onToggle = {
                                if (expandedId == notice.id) {
                                    expandedId = null
                                } else {
                                    expandedId = notice.id
                                    if (isUnread(notice)) onMarkRead(notice.id)
                                }
                            },
                            onMarkRead = { onMarkRead(notice.id) },
                            onArchive = { onArchive(notice.id) },
                            onUnarchive = { onUnarchive(notice.id) },
                        )
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NoticeChipButton(
                                label = "归档全部已读",
                                onClick = onArchiveRead,
                            )
                            if (unreadCount > 0) {
                                NoticeChipButton(
                                    label = "全部标为已读",
                                    onClick = onMarkAllRead,
                                )
                            }
                        }
                    }
                    item { SheetFooter("已读与归档仅保存在本机 · 通知内容来自学习通通知中心") }
                }
            }
        }
    }
}

@Composable
private fun SessionExpiredBanner(onConnect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NoticeDangerBg)
            .border(1.dp, NoticeDangerBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "学习通登录已失效，通知可能不是最新的。",
            color = NoticeDangerFg,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            "重新登录",
            color = NoticeActionFg,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(NoticeActionBg)
                .liquidPress(pressedScale = 0.94f, onClick = onConnect)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SheetFooter(text: String) {
    Text(
        text,
        color = NoticeMeta,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        label,
        color = if (selected) NoticeActionFg else NoticeSub,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        maxLines = 1,
        softWrap = false,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) NoticeActionBg else NoticeCardNothing)
            .border(1.dp, if (selected) NoticeActionBg else NoticeBorderNothing, shape)
            .liquidPress(pressedScale = 0.95f, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
    )
}

@Composable
private fun ConnectState(onConnect: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 36.dp),
        ) {
            Text("还没有连接学习通", color = SkyInkPrimary, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "登录后自动汇总作业、签到与课程公告，课表页也会显示最新通知。",
                color = SkyInkSecondary,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onConnect,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = NoticeActionBg, contentColor = NoticeActionFg),
            ) {
                Text("连接学习通", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmptyState(text: String, hint: String?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, color = SkyInkSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            if (!hint.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(hint, color = NoticeMeta, fontSize = 11.5.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun NoticeItemCard(
    notice: XuexitongNotice,
    courses: List<CourseBlock>,
    precomputedVisual: NoticeCourseVisual? = null,
    unread: Boolean,
    expanded: Boolean,
    archived: Boolean,
    onToggle: () -> Unit,
    onMarkRead: () -> Unit,
    onArchive: () -> Unit,
    onUnarchive: () -> Unit,
) {
    val visual = precomputedVisual ?: remember(notice.id, courses) { noticeCourseVisual(notice, courses) }
    val shape = RoundedCornerShape(22.dp)
    val content = remember(notice.content, notice.title, notice.attachmentName) {
        NoticeFormat.cleanContent(notice.content, notice.title, notice.attachmentName)
    }
    val title = remember(notice.title, notice.category) {
        NoticeFormat.cleanTitle(notice.title, notice.category).ifBlank { "学习通通知" }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NoticeCardNothing)
            .border(1.dp, NoticeBorderNothing, shape)
            .liquidPress(pressedScale = 0.985f, onClick = onToggle)
    ) {
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(visual.base)
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 15.dp, end = 15.dp, top = 13.dp, bottom = 13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoursePill(visual)
                Spacer(Modifier.width(8.dp))
                val sender = NoticeFormat.senderLabel(notice.sender).ifBlank { "学习通" }
                val time = NoticeFormat.relativeTime(notice.timeMillis)
                Text(
                    listOf(sender, time).filter { it.isNotBlank() }.joinToString(" · "),
                    color = NoticeMeta,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    style = MonoTabularStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (unread) {
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(NothingRed))
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                title,
                color = NoticeInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 21.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (content.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    content,
                    color = NoticeSub,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedVisibility(
                visible = expanded &&
                    notice.category == NoticeCategory.HOMEWORK &&
                    !notice.deadline.isNullOrBlank(),
                enter = expandVertically(animationSpec = androidx.compose.animation.core.tween(220)) + fadeIn(),
                exit = shrinkVertically(animationSpec = androidx.compose.animation.core.tween(180)) + fadeOut(),
            ) {
                Box(Modifier.padding(top = 8.dp)) { DeadlineChip(notice.deadline.orEmpty()) }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val attachment = notice.attachmentName.takeIf { it.isNotBlank() }
                if (attachment != null) {
                    Text(
                        buildString {
                            append("📎 ")
                            append(attachment)
                            if (notice.attachmentSize.isNotBlank()) append("（${notice.attachmentSize}）")
                        },
                        color = NoticeInk,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                } else {
                    Spacer(Modifier.width(0.dp))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NoticeChipButton(
                        label = if (archived) "还原" else "归档",
                        onClick = if (archived) onUnarchive else onArchive,
                    )
                    if (unread) {
                        NoticeChipButton(
                            label = "已读",
                            primary = true,
                            onClick = onMarkRead,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeChipButton(
    label: String,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = if (primary) NoticeActionFg else NoticeSub,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = if (primary) FontWeight.Bold else FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (primary) NoticeActionBg else NoticeCapsule)
            .then(
                if (primary) Modifier
                else Modifier.border(1.dp, NoticeBorderNothing, RoundedCornerShape(50))
            )
            .liquidPress(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
    )
}

@Composable
private fun CoursePill(visual: NoticeCourseVisual) {
    Text(
        visual.courseName.ifBlank { "学习通" },
        color = visual.pillText,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = 160.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(visual.pillBg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

@Composable
private fun DeadlineChip(deadline: String) {
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NoticeDangerBg)
            .border(1.dp, NoticeDangerBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(NothingRed))
        Text(
            "截止：$deadline",
            color = NoticeDangerFg,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            style = MonoTabularStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
