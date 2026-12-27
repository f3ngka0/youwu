package com.fengkao.timetable.ui.update

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.BuildConfig
import com.fengkao.timetable.data.update.UpdateInfo
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid

@Composable
fun UpdateDialog(
    info: UpdateInfo,
    onLater: () -> Unit,
    onSkipVersion: () -> Unit,
) {
    val context = LocalContext.current
    val mirror = info.mirrorUrl
    var useMirror by rememberSaveable(info.version) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onLater,
        containerColor = CardWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text("发现新版本 ${info.version}", color = InkDark, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "当前版本 ${BuildConfig.VERSION_NAME}",
                    color = InkGray,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        text = {
            Column {
                Column(Modifier.weight(1f, fill = false).heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    ReleaseNotes(info.notes.ifBlank { "这个版本带来了一些改进与修复。" })
                }
                if (mirror != null) {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        for (proxy in listOf(false, true)) {
                            val selected = useMirror == proxy
                            Row(Modifier.weight(1f).heightIn(min = 48.dp)
                                .selectable(selected, role = Role.RadioButton) { useMirror = proxy },
                                verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected, onClick = null)
                                Text(if (proxy) "镜像下载" else "GitHub 直连",
                                    modifier = Modifier.padding(start = 6.dp), color = InkDark, fontSize = 13.sp)
                            }
                        }
                    }
                    Text(if (useMirror) "第三方镜像 gh-proxy.com，仅用于下载公开安装包。"
                        else "直连下载较慢时，可切换到第三方镜像。", color = InkGray, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val url = mirror?.takeIf { useMirror } ?: info.apkUrl ?: info.pageUrl
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    .onFailure { android.widget.Toast.makeText(context, "无法打开链接，请检查浏览器", android.widget.Toast.LENGTH_SHORT).show() }
            }) {
                Text(
                    if (info.apkUrl != null) "去下载" else "查看发布页",
                    color = BrandGreen,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onLater) { Text("以后再说", color = InkGray, fontSize = 13.sp) }
                TextButton(onClick = onSkipVersion) { Text("不再提示", color = InkGray, fontSize = 13.sp) }
            }
        },
    )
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
