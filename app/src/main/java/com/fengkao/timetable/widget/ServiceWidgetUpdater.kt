package com.fengkao.timetable.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.fengkao.timetable.R
import com.fengkao.timetable.data.shower.ShowerStore
import com.fengkao.timetable.data.water.WaterStore
import com.fengkao.timetable.widget.service.*
import kotlinx.coroutines.launch

abstract class ServiceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        ids.forEach { ServiceWidgetUpdater.update(context, it) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        ServiceWidgetUpdater.update(context, id)
    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { ServiceWidgetStore(context).delete(it) }
    override fun onRestored(context: Context, oldIds: IntArray, newIds: IntArray) {
        // Restored credentials/devices must be chosen explicitly on this installation.
        oldIds.forEach { ServiceWidgetStore(context).delete(it) }
        newIds.forEach { ServiceWidgetStore(context).delete(it); ServiceWidgetUpdater.update(context, it) }
    }
}
class WaterControlWidgetProvider : ServiceWidgetProvider()
class ShowerControlWidgetProvider : ServiceWidgetProvider()

/**
 * 服务组件视觉模型：
 * @param tag 等宽全大写状态词 READY / RUNNING / FLOWING / UNKNOWN / UNBOUND / EXPIRED
 * @param ghost 次级/危险操作使用描边胶囊；主操作使用实心胶囊
 * @param dimIcon 未绑定/失效态身份图标压成三级灰
 * @param live 进行中（唯一红点）
 */
data class ServiceWidgetVisual(
    val service: WidgetService,
    val deviceName: String?,
    val action: String = "绑定设备",
    val hint: String = "",
    val tag: String = "READY",
    val ghost: Boolean = false,
    val dimIcon: Boolean = false,
    val live: Boolean = false,
)

object ServiceWidgetUpdater {
    private const val RC_SHOWER_RESET = 73

    fun service(context: Context, id: Int): WidgetService? {
        val cls = AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider?.className
        return when (cls) {
            WaterControlWidgetProvider::class.java.name -> WidgetService.WATER
            ShowerControlWidgetProvider::class.java.name -> WidgetService.SHOWER
            else -> null
        }
    }
    private val scope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )

    fun updateAll(context: Context) {
        val app = context.applicationContext
        scope.launch {
            runCatching {
                val manager = AppWidgetManager.getInstance(app) ?: return@runCatching
                val waterIds = manager.getAppWidgetIds(ComponentName(app, WaterControlWidgetProvider::class.java))
                val showerIds = manager.getAppWidgetIds(ComponentName(app, ShowerControlWidgetProvider::class.java))
                if (waterIds.isEmpty() && showerIds.isEmpty()) {
                    syncShowerResetAlarm(app)
                    return@runCatching
                }
                waterIds.forEach { update(app, it) }
                showerIds.forEach { update(app, it) }
                syncShowerResetAlarm(app)
            }
        }
    }

    /** 有进行中的蓝牙开水会话时，安排 30 分钟后自动触发一次组件刷新以回到未开水外观。 */
    private fun syncShowerResetAlarm(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val ids = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, ShowerControlWidgetProvider::class.java))
        val intent = Intent(context, ShowerControlWidgetProvider::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        val pi = PendingIntent.getBroadcast(
            context,
            RC_SHOWER_RESET,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
        if (ids.isEmpty()) return
        val remaining = ShowerStore(context).bleSession()?.remainingUiResetMs() ?: return
        val triggerAt = System.currentTimeMillis() + remaining + 1_000L
        try {
            val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exactAllowed) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }
    fun update(context: Context, id: Int) {
        val service = service(context, id) ?: return
        val store = ServiceWidgetStore(context)
        val binding = store.binding(id)?.takeIf { it.service == service }
        val water = WaterStore(context)
        val shower = ShowerStore(context)
        val device = if (service == WidgetService.WATER) water.devices().firstOrNull { it.id == binding?.deviceId }?.name
            else shower.devices().firstOrNull { it.sn == binding?.deviceId }?.name
        val valid = binding != null && device != null && if (service == WidgetService.WATER)
            water.phone() == binding.accountPhone && water.token().isNotBlank()
            else shower.accounts().any { it.phone == binding.accountPhone }
        val session = shower.bleSession()
        val operation = when {
            service == WidgetService.WATER -> WidgetOperation.START
            shower.pending() -> WidgetOperation.CHECK
            session?.sn == binding?.deviceId && shower.controllingPhone() == binding?.accountPhone -> WidgetOperation.STOP
            else -> WidgetOperation.START
        }
        val label = when (operation) {
            WidgetOperation.CHECK -> "确认状态"
            WidgetOperation.STOP -> "关闭热水"
            WidgetOperation.START -> if (service == WidgetService.SHOWER) "开启热水" else "启动饮水"
        }

        val stateTag: String
        val ghost: Boolean
        val live: Boolean
        val hint: String
        if (!valid) {
            if (binding == null) {
                stateTag = "UNBOUND"
                hint = "点击选择组件使用的设备"
            } else {
                stateTag = "EXPIRED"
                hint = "点击重新选择设备"
            }
            ghost = false
            live = false
        } else if (service == WidgetService.SHOWER) {
            val running = session?.sn == binding?.deviceId && shower.controllingPhone() == binding?.accountPhone
            when {
                shower.pending() -> { stateTag = "UNKNOWN"; live = false; ghost = true; hint = "" }
                running -> { stateTag = "RUNNING"; live = true; ghost = true; hint = "" }
                else -> { stateTag = "READY"; live = false; ghost = false; hint = "" }
            }
        } else {
            val flowing = water.controlCooldownRemaining() > 0L
            if (flowing) {
                stateTag = "FLOWING"; live = true; ghost = true; hint = "已启动 出水中"
            } else {
                stateTag = "READY"; live = false; ghost = false; hint = ""
            }
        }

        val visual = ServiceWidgetVisual(
            service = service,
            deviceName = device.takeIf { valid },
            action = if (valid) label else "绑定设备",
            hint = hint,
            tag = stateTag,
            ghost = ghost,
            dimIcon = !valid,
            live = live,
        )
        val views = render(context, visual)
        val click = pending(context, id, !valid, operation)
        views.setOnClickPendingIntent(R.id.service_widget_action, click)
        views.setOnClickPendingIntent(R.id.service_widget_target, pending(context, id, true, operation))
        views.setOnClickPendingIntent(R.id.service_widget_settings, pending(context, id, true, operation))
        AppWidgetManager.getInstance(context).updateAppWidget(id, views)
    }
    fun render(context: Context, visual: ServiceWidgetVisual): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_service_control).apply {
            setImageViewBitmap(R.id.service_widget_icon, WidgetRenderer.serviceDotIconBitmap(context, visual.service, visual.dimIcon))
            setImageViewBitmap(R.id.service_widget_state_dot, WidgetRenderer.statusDotBitmap(context, visual.live))
            setTextViewText(R.id.service_widget_status_tag, visual.tag)
            setTextViewText(R.id.service_widget_target, visual.deviceName ?: "尚未绑定设备")
            setTextColor(
                R.id.service_widget_target,
                ContextCompat.getColor(context, if (visual.deviceName == null) R.color.w_text3 else R.color.w_text),
            )
            setContentDescription(R.id.service_widget_target, visual.deviceName ?: "尚未绑定设备")
            setTextViewText(R.id.service_widget_status, visual.hint)
            setViewVisibility(R.id.service_widget_status, if (visual.hint.isBlank()) View.GONE else View.VISIBLE)
            setInt(
                R.id.service_widget_action,
                "setBackgroundResource",
                if (visual.ghost) R.drawable.w_btn_ghost else R.drawable.w_btn_solid,
            )
            setTextViewText(R.id.service_widget_action, visual.action)
            setTextColor(
                R.id.service_widget_action,
                ContextCompat.getColor(context, if (visual.ghost) R.color.w_text else R.color.w_btn_fg),
            )
            setImageViewBitmap(R.id.service_widget_settings, WidgetRenderer.slidersBitmap(context))
            setContentDescription(
                R.id.service_widget_action,
                listOf(visual.action, visual.hint).filter(String::isNotBlank).joinToString("，"),
            )
            setContentDescription(R.id.service_widget_settings, "重新绑定组件设备和账户")
        }
    }
    private fun pending(context: Context, id: Int, bind: Boolean, operation: WidgetOperation): PendingIntent =
        PendingIntent.getActivity(context, id, Intent(context, ServiceWidgetActivity::class.java)
            .setData(Uri.parse("youwu-widget://$id/${if (bind) "bind" else "control"}/${operation.name}"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra("bind", bind).putExtra("operation", operation.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
