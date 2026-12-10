package com.fengkao.timetable.ui.service

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import com.fengkao.timetable.ui.theme.AppIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fengkao.timetable.ui.LocalOpenProfile
import com.fengkao.timetable.ui.glass.FlClashLiquidGlassDock
import com.fengkao.timetable.ui.glass.LocalGlassBackdrop
import com.fengkao.timetable.ui.shower.ShowerScreen
import com.fengkao.timetable.ui.shower.ShowerViewModel
import com.fengkao.timetable.ui.theme.AtmosphereVariant
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.NativeAccountCircleButton
import com.fengkao.timetable.ui.theme.NativeGlassCircleButton
import com.fengkao.timetable.ui.theme.NativeOptionalAtmosphereBackdrop
import com.fengkao.timetable.ui.theme.NativeSpace
import com.fengkao.timetable.ui.theme.NativeTopBar
import com.fengkao.timetable.ui.theme.NothingRed
import com.fengkao.timetable.ui.water.WaterScreen
import com.fengkao.timetable.ui.water.WaterViewModel

/** 服务页选中的服务（0 = 喝水，1 = 洗澡），切换 Tab 后保留。 */
object ServiceSelection {
    var index by mutableIntStateOf(0)
}

/**
 * 校园服务（居中 Tab）：
 * - 统一使用当前主题画布（不区分喝水/洗澡背景）
 * - 顶部复用底栏同款 FlClash Ultra 液态玻璃分段切换栏（喝水 / 洗澡）
 */
@Composable
fun ServiceScreen(
    waterModel: WaterViewModel = viewModel(),
    showerModel: ShowerViewModel = viewModel(),
    drawBackdrop: Boolean = true,
) {
    val openProfile = LocalOpenProfile.current
    val isShower = ServiceSelection.index == 1
    var waterManageNonce by remember { mutableIntStateOf(0) }
    var showerManageNonce by remember { mutableIntStateOf(0) }

    NativeOptionalAtmosphereBackdrop(enabled = drawBackdrop, variant = AtmosphereVariant.Hero) {
        val backdrop = LocalGlassBackdrop.current
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            NativeTopBar(
                title = "服务",
                subtitle = if (isShower) "浴室热水" else "校园直饮水",
                modifier = Modifier.padding(horizontal = NativeSpace.Lg).padding(top = NativeSpace.Xs),
                trailing = {
                    NativeGlassCircleButton(
                        icon = Icons.Outlined.Settings,
                        contentDescription = "设备管理",
                        onClick = {
                            if (isShower) showerManageNonce++ else waterManageNonce++
                        },
                    )
                    NativeAccountCircleButton(onClick = openProfile)
                },
            )
            FlClashLiquidGlassDock(
                count = 2,
                selected = ServiceSelection.index,
                onSelected = { ServiceSelection.index = it },
                backdrop = backdrop,
                modifier = Modifier
                    .padding(horizontal = NativeSpace.Lg)
                    .padding(top = 6.dp)
                    .fillMaxWidth(),
                barHeight = 46.dp,
                barPadding = 4.dp,
                lensGrowth = 5.dp,
                lensOverhang = 6.dp,
                accentTint = NothingRed,
                idleTint = InkDark,
            ) { idx, tint, scale ->
                val icon = if (idx == 0) AppIcons.Outlined.WaterDrop else AppIcons.Outlined.Shower
                val label = if (idx == 0) "喝水" else "洗澡"
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        },
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(17.dp))
                    Text(
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = ServiceSelection.index,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
                    label = "service",
                ) { index ->
                    if (index == 0) {
                        WaterScreen(
                            model = waterModel,
                            embedded = true,
                            manageRequestNonce = waterManageNonce,
                        )
                    } else {
                        ShowerScreen(
                            model = showerModel,
                            embedded = true,
                            manageRequestNonce = showerManageNonce,
                        )
                    }
                }
            }
        }
    }
}
