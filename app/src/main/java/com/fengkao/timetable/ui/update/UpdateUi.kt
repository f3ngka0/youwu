package com.fengkao.timetable.ui.update

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fengkao.timetable.BuildConfig
import com.fengkao.timetable.R
import com.fengkao.timetable.data.update.UpdateInfo
import com.fengkao.timetable.ui.theme.*

@Composable
fun UpdateDialog(
    info: UpdateInfo,
    onLater: () -> Unit,
    onSkipVersion: () -> Unit,
    currentVersion: String = BuildConfig.VERSION_NAME,
) {
    val context = LocalContext.current
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { android.widget.Toast.makeText(context, "无法打开链接，请检查浏览器", android.widget.Toast.LENGTH_SHORT).show() }
    }
    Dialog(onDismissRequest = onLater, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp).widthIn(max = 420.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp), color = CardWhite,
        ) {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, top = 18.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_app_logo), null, Modifier.size(42.dp))
                    Column(Modifier.weight(1f).padding(start = 13.dp)) {
                        Text("有梧 ${info.version}", modifier = Modifier.semantics { heading() },
                            color = InkDark, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp)
                        Text("当前版本 $currentVersion", color = InkMid, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                    Box {
                        var more by remember { mutableStateOf(false) }
                        IconButton(onClick = { more = true }) {
                            Icon(Icons.Outlined.MoreVert, "更多更新选项", tint = InkMid)
                        }
                        DropdownMenu(expanded = more, onDismissRequest = { more = false },
                            shape = RoundedCornerShape(18.dp), containerColor = CardWhite) {
                            if (info.apkUrl != null) DropdownMenuItem(
                                text = { Text("查看发布页", color = InkDark) },
                                onClick = { more = false; open(info.pageUrl) },
                            )
                            DropdownMenuItem(text = { Text("跳过此版本", color = InkDark) },
                                onClick = { more = false; onSkipVersion() })
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 22.dp), color = StandardCardBorder)
                val scroll = rememberScrollState()
                val surface = CardWhite
                val thumb = InkMid.copy(alpha = 0.3f)
                Box(Modifier.weight(1f, fill = false).heightIn(max = 316.dp).drawWithContent {
                    drawContent()
                    val range = scroll.maxValue
                    if (range in 1 until Int.MAX_VALUE) {
                        val height = (size.height * size.height / (size.height + range))
                            .coerceAtLeast(18.dp.toPx()).coerceAtMost(size.height)
                        val y = (size.height - height) * scroll.value / range
                        drawRoundRect(thumb, Offset(size.width - 7.dp.toPx(), y),
                            Size(2.dp.toPx(), height), CornerRadius(1.dp.toPx()))
                    }
                }) {
                    Column(Modifier.verticalScroll(scroll).padding(horizontal = 22.dp, vertical = 16.dp)) {
                        ReleaseNotes(info)
                    }
                    if (scroll.canScrollForward) {
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(16.dp)
                            .background(Brush.verticalGradient(listOf(surface.copy(alpha = 0f), surface))))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onLater, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = InkDark.copy(alpha = 0.065f), contentColor = InkDark),
                        contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("稍后", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                    DownloadButton(info, ::open, Modifier.weight(2f))
                }
            }
        }
    }
}

@Composable
private fun DownloadButton(info: UpdateInfo, open: (String) -> Unit, modifier: Modifier) {
    val mirror = info.mirrorUrl
    val shortLabel = LocalDensity.current.fontScale > 1.5f
    Box(modifier) {
        var routesOpen by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().clip(CircleShape).background(InkDark),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).heightIn(min = 48.dp)
                .clickable(role = Role.Button) { open(info.apkUrl ?: info.pageUrl) }
                .padding(horizontal = 4.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                val label = when {
                    info.apkUrl == null -> if (shortLabel) "查看" else "查看发布页"
                    shortLabel -> "下载"
                    else -> "下载更新"
                }
                Text(label, color = CardWhite,
                    fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
            }
            if (mirror != null) {
                Box(Modifier.size(1.dp, 18.dp).background(CardWhite.copy(alpha = 0.3f)))
                IconButton(onClick = { routesOpen = true }) {
                    Icon(Icons.Outlined.KeyboardArrowDown, "选择 GitHub 直连或镜像下载", tint = CardWhite, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (mirror != null) DropdownMenu(expanded = routesOpen, onDismissRequest = { routesOpen = false },
            shape = RoundedCornerShape(18.dp), containerColor = CardWhite) {
            DropdownMenuItem(text = { Text("GitHub 直连", color = InkDark) },
                onClick = { routesOpen = false; open(requireNotNull(info.apkUrl)) })
            DropdownMenuItem(text = {
                Column {
                    Text("镜像下载", color = InkDark)
                    Text("第三方服务 gh-proxy.com", fontSize = 12.sp, color = InkMid)
                }
            }, onClick = { routesOpen = false; open(mirror) })
        }
    }
}

/**
 * 关于页里那行「检查更新 / 有新版本」入口。
 */
@Composable
fun UpdateRow(
    checking: Boolean,
    latest: UpdateInfo?,
    hint: String?,
    hintError: Boolean,
    onCheck: () -> Unit,
) {
    com.fengkao.timetable.ui.theme.NativeGlassPanel(corner = 26.dp) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    checking -> "正在检查更新…"
                    latest != null -> "发现新版本 ${latest.version}"
                    else -> "检查更新"
                },
                color = if (latest != null) BrandGreen else InkDark,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            val sub = when {
                latest != null -> "当前 ${BuildConfig.VERSION_NAME}，点击查看更新内容"
                checking -> "正在连接 GitHub"
                hint != null -> hint
                else -> "当前版本 ${BuildConfig.VERSION_NAME}"
            }
            Text(
                sub,
                color = if (hintError) InkMid else InkGray,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Spacer(Modifier.padding(horizontal = 4.dp))
        TextButton(onClick = onCheck, enabled = !checking) {
            Text(
                if (latest != null) "更新" else "检查",
                color = if (checking) InkGray else BrandGreen,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (checking) BrandGreenSoft.copy(alpha = 0.4f) else BrandGreenSoft)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
    }
}
