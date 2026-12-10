package com.fengkao.timetable.ui.profile

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.saveable.rememberSaveable
import com.fengkao.timetable.data.local.AppSettings
import com.fengkao.timetable.ui.MainViewModel
import java.time.LocalDate
import com.fengkao.timetable.data.model.PeriodTime
import com.fengkao.timetable.ui.theme.*

private val TIME_REGEX = Regex("""^([01]?\d|2[0-3]):([0-5]\d)$""")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileEditors(
    editor: String?,
    settings: AppSettings,
    start: LocalDate,
    model: MainViewModel,
    onPickCustomBackdrop: () -> Unit = {},
    dismiss: () -> Unit,
) {
    if (editor == "date") {
        val picker = rememberDatePickerState(initialSelectedDateMillis = start.toEpochDay() * 86_400_000L)
        DatePickerDialog(onDismissRequest = dismiss, confirmButton = {
            TextButton(onClick = { picker.selectedDateMillis?.let { model.setTermStartEpochDay(it / 86_400_000L) }; dismiss() }) { Text("确定") }
        }, dismissButton = { TextButton(onClick = dismiss) { Text("取消") } }) {
            DatePicker(picker, title = { Text("第一周第一天", modifier = Modifier.padding(16.dp), color = InkDark) })
        }
    }
    if (editor == "periods") PeriodEditorDialog(settings.periodTimes(), dismiss) { model.setPeriodTimes(it); dismiss() }
    if (editor == "weeks") {
        var value by rememberSaveable { mutableStateOf(settings.termWeeks.toString()) }
        var error by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = dismiss, title = { Text("学期周数") }, text = {
            OutlinedTextField(value, { value = it; error = false }, singleLine = true, label = { Text("4–30 周") }, isError = error,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), supportingText = { if (error) Text("请输入 4–30 的整数") })
        }, confirmButton = { TextButton(onClick = { val weeks = value.toIntOrNull(); if (weeks != null && weeks in 4..30) { model.setTermWeeks(weeks); dismiss() } else error = true }) { Text("保存") } },
            dismissButton = { TextButton(onClick = dismiss) { Text("取消") } }, containerColor = CardWhite)
    }
    if (editor == "backdropTheme") {
        val isAuto = BackdropTheme.isAuto(settings.backdropTheme)
        val current = BackdropTheme.of(settings.backdropTheme)
        val hasCustom = settings.customBackdropPath.isNotBlank()
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("主题风格", color = InkDark, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val autoSelected = !hasCustom && isAuto
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (autoSelected) AccentAmberSoft else WellBg.copy(alpha = 0.5f))
                            .border(
                                width = if (autoSelected) 1.5.dp else 0.6.dp,
                                color = if (autoSelected) AccentAmber else Hairline,
                                shape = RoundedCornerShape(18.dp),
                            )
                            .clickable { model.setAutoBackdropTheme(); dismiss() }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier
                                .size(width = 64.dp, height = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFFEFF1F4),
                                            Color(0xFFD71921),
                                            Color(0xFF0A0A0D),
                                        )
                                    )
                                )
                                .border(0.6.dp, Hairline, RoundedCornerShape(10.dp))
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "跟随系统（默认）",
                                fontSize = 14.sp,
                                fontWeight = if (autoSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (autoSelected) AccentAmber else InkDark,
                            )
                            Text(
                                "浅色瑞士仪器 / 深色纯黑工业",
                                fontSize = 11.5.sp,
                                color = InkMuted,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        if (autoSelected) {
                            Box(
                                Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(AccentAmber),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = "已选",
                                    tint = AccentOnColor,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                    BackdropTheme.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { item ->
                                val selected = !hasCustom && !isAuto && item == current
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (selected) AccentAmberSoft else WellBg.copy(alpha = 0.5f))
                                        .border(
                                            width = if (selected) 1.5.dp else 0.6.dp,
                                            color = if (selected) AccentAmber else Hairline,
                                            shape = RoundedCornerShape(18.dp),
                                        )
                                        .clickable { model.setBackdropTheme(item); dismiss() }
                                        .padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(58.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Brush.verticalGradient(item.previewColors))
                                            .border(0.6.dp, Hairline, RoundedCornerShape(12.dp))
                                    ) {
                                        if (selected) {
                                            Box(
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(AccentAmber),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Check,
                                                    contentDescription = "已选",
                                                    tint = AccentOnColor,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        item.zhTitle,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) AccentAmber else InkDark,
                                        maxLines = 1,
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = dismiss) { Text("关闭", color = AccentAmber) } },
            containerColor = CardWhite,
            shape = RoundedCornerShape(26.dp),
        )
    }
    if (editor == "customBackdrop") {
        val preview by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, settings.customBackdropPath) {
            val path = settings.customBackdropPath
            value = if (path.isBlank()) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.fengkao.timetable.ui.schedule.decodeSampledFile(path, 540, 540)?.asImageBitmap()
            }
        }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("自定义背景图片", color = InkDark, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val previewImg = preview
                    if (previewImg != null) {
                        Image(
                            bitmap = previewImg,
                            contentDescription = "当前自定义背景",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(0.6.dp, Hairline, RoundedCornerShape(18.dp)),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(WellBg)
                                .clickable {
                                    model.clearCustomBackdropImage()
                                    dismiss()
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("恢复主题背景", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = InkDark)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(AccentAmberSoft)
                                .border(1.dp, AccentAmber, RoundedCornerShape(14.dp))
                                .clickable {
                                    dismiss()
                                    onPickCustomBackdrop()
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("更换图片", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = AccentAmber)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = dismiss) { Text("关闭", color = AccentAmber) } },
            containerColor = CardWhite,
            shape = RoundedCornerShape(26.dp),
        )
    }
    if (editor == "fontStyle") {
        val currentFont = AppFontStyle.of(settings.fontStyle)
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("字体模式", color = InkDark, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppFontStyle.entries.forEach { item ->
                        val selected = item == currentFont
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) AccentAmberSoft else WellBg.copy(alpha = 0.55f))
                                .border(
                                    width = if (selected) 1.5.dp else 0.6.dp,
                                    color = if (selected) AccentAmber else Hairline,
                                    shape = RoundedCornerShape(18.dp),
                                )
                                .clickable { model.setFontStyle(item); dismiss() }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.label,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) AccentAmber else InkDark,
                                )
                                Text(
                                    text = if (item == AppFontStyle.DotMatrix) "Doto 点阵数字 / 圆点表盘" else "Barlow 工业数字 / 游标刻度",
                                    fontSize = 11.5.sp,
                                    color = InkMuted,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "09:35",
                                fontFamily = if (item == AppFontStyle.DotMatrix) DotoFamily else BarlowFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = if (selected) AccentAmber else InkDark,
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = dismiss) { Text("关闭", color = AccentAmber) } },
            containerColor = CardWhite,
            shape = RoundedCornerShape(26.dp),
        )
    }
    if (editor == "url") {
        var url by rememberSaveable { mutableStateOf(settings.baseUrl) }
        AlertDialog(onDismissRequest = dismiss, title = { Text("教务系统地址") }, text = {
            OutlinedTextField(url, { url = it }, singleLine = true, placeholder = { Text("https://jwxt.xxx.edu.cn") })
        }, confirmButton = { TextButton(onClick = { model.setBaseUrl(url.trim().removeSuffix("/")); dismiss() }) { Text("保存") } },
            dismissButton = { TextButton(onClick = dismiss) { Text("取消") } }, containerColor = CardWhite)
    }
}

@Composable
internal fun PeriodEditorDialog(
    initial: List<PeriodTime>,
    onDismiss: () -> Unit,
    onSave: (List<PeriodTime>) -> Unit,
) {
    val periods = remember { initial.sortedBy { it.period } }
    val starts = remember { periods.map { it.startText() }.toMutableStateList() }
    val ends = remember { periods.map { it.endText() }.toMutableStateList() }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("作息时间", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                periods.forEachIndexed { i, p ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("第${p.period}节", fontSize = 13.sp, color = InkMid, modifier = Modifier.width(52.dp))
                        OutlinedTextField(
                            value = starts[i],
                            onValueChange = { starts[i] = it },
                            singleLine = true,
                            modifier = Modifier.width(86.dp),
                            textStyle = MaterialTheme.typography.bodySmall,
                        )
                        Text("  –  ", fontSize = 13.sp, color = InkGray)
                        OutlinedTextField(
                            value = ends[i],
                            onValueChange = { ends[i] = it },
                            singleLine = true,
                            modifier = Modifier.width(86.dp),
                            textStyle = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = mutableListOf<PeriodTime>()
                for ((i, p) in periods.withIndex()) {
                    val sm = TIME_REGEX.matchEntire(starts[i].trim())
                    val em = TIME_REGEX.matchEntire(ends[i].trim())
                    if (sm == null || em == null) {
                        error = "时间格式应为 HH:mm，如 08:00"
                        return@TextButton
                    }
                    parsed += PeriodTime(
                        period = p.period,
                        startHour = sm.groupValues[1].toInt(),
                        startMinute = sm.groupValues[2].toInt(),
                        endHour = em.groupValues[1].toInt(),
                        endMinute = em.groupValues[2].toInt(),
                    )
                }
                onSave(parsed)
            }) { Text("保存", color = BrandGreen) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        containerColor = CardWhite,
        shape = RoundedCornerShape(20.dp),
    )
}
