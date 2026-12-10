package com.fengkao.timetable.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.ui.theme.*

internal val DangerBg: Color get() = if (IsDark) Color(0x2EE05D54) else Color(0xA6FFF2F1)
internal val DangerFg: Color get() = SignalError

@Composable
internal fun SettingsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = AccentAmber,
            onPrimary = Color.White,
            surface = NativeSheetFill,
            onSurface = InkDark,
            onSurfaceVariant = InkMid,
            background = CanvasBg,
            onBackground = InkDark,
        ),
        content = content,
    )
}

@Composable
internal fun SettingsPage(
    title: String,
    onBack: (() -> Unit)? = null,
    drawBackdrop: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val body: @Composable () -> Unit = {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (onBack != null) {
                NativeSubPageTopBar(
                    title = title,
                    onBack = onBack,
                    modifier = Modifier.padding(horizontal = NativeSpace.Lg, vertical = NativeSpace.Xs),
                )
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        color = SkyInkPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                    )
                }
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = NativeSpace.Lg)
                    .padding(top = 12.dp, bottom = NativeSpace.Xxl),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                content = content,
            )
        }
    }
    if (drawBackdrop) {
        NativeAtmosphereBackdrop(AtmosphereVariant.Calm) { body() }
    } else {
        body()
    }
}

@Composable
internal fun SettingsSection(
    title: String? = null,
    danger: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        if (title != null) {
            SettingsSectionTitle(title)
        }
        NativeGlassPanel(
            corner = NativeRadius.Card,
            fill = if (danger) DangerBg else NativeGlassFill,
            content = content,
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    val density = LocalDensity.current
    val screenHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx().coerceAtLeast(1f) }
    var isLightBg by remember { mutableStateOf(com.fengkao.timetable.ui.theme.isLightBackdropAtScreenY(0.3f)) }
    val titleColor = (if (isLightBg) com.fengkao.timetable.ui.theme.CurrentTheme.lightInkDark else Color(0xFFF5F5F2))
        .copy(alpha = 0.84f)
    Text(
        title,
        color = titleColor,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
        modifier = Modifier
            .onGloballyPositioned { coords ->
                val centerY = coords.positionInWindow().y + coords.size.height * 0.5f
                val next = com.fengkao.timetable.ui.theme.isLightBackdropAtScreenY(centerY / screenHeightPx)
                if (next != isLightBg) isLightBg = next
            }
            .padding(start = 20.dp, bottom = 10.dp),
    )
}

@Composable
internal fun SettingsItem(
    title: String,
    icon: ImageVector,
    subtitle: String? = null,
    value: String? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    divider: Boolean = false,
    valueColor: Color = InkGray,
    iconTint: Color = InkMid,
    onClick: () -> Unit,
) {
    SettingsRow(title, icon, subtitle, enabled, danger, onClick, iconTint = iconTint) {
        if (value != null) {
            Text(value, color = valueColor, fontSize = 13.sp, style = TabularStyle)
        }
        NativeChevron(tint = if (danger) DangerFg else InkMuted)
    }
    if (divider) SettingsDivider()
}

@Composable
internal fun SettingsSwitchItem(
    title: String,
    icon: ImageVector,
    subtitle: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    divider: Boolean = false,
    subtitleColor: Color = InkGray,
) {
    SettingsRow(title, icon, subtitle, enabled, false, { onChange(!checked) }, subtitleColor) {
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (IsDark) Color(0xFF111113) else Color.White,
                checkedTrackColor = AccentAmber,
                uncheckedThumbColor = if (IsDark) Color(0xFF9EA2AC) else Color.White,
                uncheckedTrackColor = WellBg,
                uncheckedBorderColor = Hairline,
            ),
        )
    }
    if (divider) SettingsDivider()
}

@Composable
internal fun AccountItem(
    title: String,
    icon: ImageVector,
    account: String,
    loggedIn: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    divider: Boolean = false,
) {
    SettingsRow(title, icon, account.ifBlank { "未登录" }, true, false, onClick) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentAmber)
        } else {
            val dotColor = if (loggedIn) SignalSuccess else InkMuted
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
                Text(
                    if (loggedIn) "已登录" else "未登录",
                    color = if (loggedIn) InkMid else InkGray,
                    fontSize = 12.sp,
                )
            }
        }
        NativeChevron()
    }
    if (divider) SettingsDivider()
}

@Composable
private fun SettingsRow(
    title: String,
    icon: ImageVector,
    subtitle: String?,
    enabled: Boolean,
    danger: Boolean,
    onClick: () -> Unit,
    subtitleColor: Color = InkGray,
    iconTint: Color = InkMid,
    trailing: @Composable RowScope.() -> Unit,
) {
    val multiline = !subtitle.isNullOrBlank()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = if (multiline) 68.dp else 60.dp)
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            icon,
            null,
            tint = (if (danger) DangerFg else iconTint).copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier
                .padding(top = if (multiline) 2.dp else 0.dp)
                .size(NativeSize.IconMd),
        )
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                color = if (danger) DangerFg else InkDark,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = subtitleColor,
                    modifier = Modifier.padding(top = NativeSpace.Xxs),
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = if (multiline) 2.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NativeSpace.Xxs),
            content = trailing,
        )
    }
}

@Composable
internal fun SettingsDivider() {
    NativeInsetDivider(startPadding = 22.dp + NativeSize.IconMd + 14.dp)
}

@Composable
internal fun SettingsValue(label: String, value: String, valueColor: Color = InkGray) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = InkMid, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            value.ifBlank { "暂无信息" },
            color = valueColor,
            fontSize = 14.sp,
            style = TabularStyle,
            modifier = Modifier.weight(1.4f),
        )
    }
}

@Composable
internal fun SettingsHint(text: String, error: Boolean = false) {
    if (error) {
        Text(
            text,
            color = SignalError,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DangerBg)
                .border(0.6.dp, DangerFg.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    } else {
        val density = LocalDensity.current
        val screenHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx().coerceAtLeast(1f) }
        var isLightBg by remember { mutableStateOf(com.fengkao.timetable.ui.theme.isLightBackdropAtScreenY(0.5f)) }
        val color = if (isLightBg) com.fengkao.timetable.ui.theme.CurrentTheme.lightInkDark.copy(alpha = 0.72f) else Color(0xFFD2D5DE)
        Text(
            text,
            color = color,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    val centerY = coords.positionInWindow().y + coords.size.height * 0.5f
                    val next = com.fengkao.timetable.ui.theme.isLightBackdropAtScreenY(centerY / screenHeightPx)
                    if (next != isLightBg) isLightBg = next
                }
                .padding(horizontal = NativeSpace.Md),
        )
    }
}

@Composable
internal fun StudentAvatar(name: String, large: Boolean = false) {
    Box(
        Modifier
            .size(if (large) NativeSize.AvatarLg else NativeSize.AvatarMd)
            .clip(CircleShape)
            .background(WellBg)
            .border(0.8.dp, Hairline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1).ifBlank { "梧" },
            color = InkDark,
            fontSize = if (large) 28.sp else 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
