package com.fengkao.timetable.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.fengkao.timetable.TimetableApp
import com.fengkao.timetable.data.TermCalculator
import com.fengkao.timetable.data.local.DEFAULT_BASE_URL
import com.fengkao.timetable.data.model.*
import com.fengkao.timetable.data.shower.ShowerBalance
import com.fengkao.timetable.data.shower.ShowerDevice
import com.fengkao.timetable.data.water.WaterDevice
import com.fengkao.timetable.ui.*
import com.fengkao.timetable.ui.login.LoginScreen
import com.fengkao.timetable.ui.theme.ColdStartSplashHost
import com.fengkao.timetable.ui.theme.TimetableTheme
import com.fengkao.timetable.ui.water.*
import com.fengkao.timetable.ui.shower.*
import com.fengkao.timetable.ui.welcome.WelcomeScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Only compiled into the offline .demo app. Uses the production screens with fictional state. */
class DemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        var mainModelState by mutableStateOf<MainViewModel?>(null)
        var screenState by mutableStateOf("")
        setContent {
            TimetableTheme {
                ColdStartSplashHost(ready = mainModelState != null) {
                    val main = mainModelState!!
                    when (screenState) {
                        "welcome" -> WelcomeScreen(main)
                        "login" -> LoginScreen(main)
                        "update" -> {
                            MainScaffold(main)
                            com.fengkao.timetable.ui.update.UpdateDialog(
                                info = com.fengkao.timetable.data.update.UpdateInfo(
                                    "2.0.2", "有梧 2.0.2", demoNotes,
                                    "https://github.com/f3ngka0/youwu/releases",
                                    "https://github.com/f3ngka0/youwu/releases/download/v2.0.2/youwu-2.0.2.apk", true,
                                ), onLater = ::finish, onSkipVersion = ::finish, currentVersion = "2.0.1",
                            )
                        }
                        else -> MainScaffold(main)
                    }
                }
            }
        }
        lifecycleScope.launch {
            val container = (application as TimetableApp).container
            val term = TermCalculator.autoTerm()
            val start = TermCalculator.today().minusWeeks(6).with(java.time.DayOfWeek.MONDAY)
            val courses = DemoFixtures.courses
            val now = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                container.settings.setAutoSync(false)
                container.settings.saveCredentials("DEMO-STUDENT", null, DEFAULT_BASE_URL, false)
                container.settings.completeWelcome()
                container.settings.setTermStartEpochDay(start.toEpochDay(), term)
                container.settings.setLastSync(term.xnm, term.term, now)
                container.settings.setTermWeeks(18)
                container.cache.save(CachedSchedule(term.xnm, term.term, now,
                    StudentInfo("演示同学", "DEMO-STUDENT", "24计算机科学与技术1班",
                        "电子信息与人工智能学院", "计算机科学与技术", "2026"), courses))
                container.changes.save(listOf(
                    CourseChange(ChangeType.CHANGED, "数据结构", "本周四 3–5 节 明科楼 512 → 周五 3–4 节", now),
                    CourseChange(ChangeType.ADDED, "中国传统文化", "周四 8–9 节 图书馆 报告厅", now),
                ))
                container.settings.setCourseMeta("数据结构", CourseMeta(CourseType.MAJOR, 6.0, true))
                container.settings.setCourseMeta("高等数学（上）", CourseMeta(CourseType.MAJOR, 6.0, true))
                container.settings.setCourseMeta("程序设计基础实验", CourseMeta(CourseType.EXP, 2.0))
                container.settings.setCourseMeta("大学体育（三）", CourseMeta(CourseType.PUB, 1.0))
                container.settings.setBackdropTheme("auto")
                container.settings.setFontStyle(intent.getStringExtra("font") ?: "normal")
                container.settings.setBusyBlocks(listOf(
                    BusyBlock(1, "班级例会", 9, 1280, 1350),
                    BusyBlock(3, "程序设计竞赛集训", 10, 1140, 1290),
                ))
                // 学习通通知样例：待办 / 课表异动 / 原文三层都有内容可看。
                // 直接写 store 而不改仓库：release 变体里不存在任何 demo 注入入口。
                val notices = DemoFixtures.notices(now)
                com.fengkao.timetable.data.xuexitong.XuexitongStore(this@DemoActivity).apply {
                    saveLogin("DEMO-STUDENT", "", "[]")
                    saveNotices(notices)
                    setLastFetchAt(now - 3 * 60_000L)
                    setBaselineDone()
                }
                // 离线演示天气缓存（演示包无网络权限，写入虚构天气供今日页展示）
                getSharedPreferences("widget_weather_cache", MODE_PRIVATE)
                    .edit()
                    .putString("json", """{"c":0,"t":22,"tmin":18,"tmax":26,"r15":[0,0,0,0,0,0,0,0]}""")
                    .putLong("ts", now)
                    .commit()
                // 演示包不保留真实喝水 token，避免触发无网关刷新报错；由下方演示状态直接注入
                com.fengkao.timetable.data.water.WaterStore(this@DemoActivity).expire()
                // 课程笔记：作业 / 笔记 / 考点三类各一条，含两条提醒。
                // 先清空再写，否则每次启动都会多出一批新 UUID 的重复笔记。
                container.notes.all().forEach { container.notes.delete(it.id) }
                DemoFixtures.notes(TermCalculator.today(), now).forEach { container.notes.upsert(it) }
            }
            val provider = ViewModelProvider(this@DemoActivity)
            val main = provider[MainViewModel::class.java]
            val water = provider[WaterViewModel::class.java]
            val shower = provider[ShowerViewModel::class.java]
            main.state.first { it.bootstrapped }
            val screen = intent.getStringExtra("screen").orEmpty()
            setState(water, WaterUiState(loggedIn = screen != "water-login", configured = true, phone = "13800001234",
                devices = listOf(WaterDevice("DEMO-WATER-01", "教学楼一层饮水机"), WaterDevice("DEMO-WATER-02", "图书馆二层饮水机")),
                selectedId = "DEMO-WATER-01"))
            setState(shower, ShowerUiState(loggedIn = screen != "shower-login", phone = "13800001234", accounts = listOf("13800001234", "13900005678"), selectedAccountPhone = "13800001234", accountNotes = mapOf("13800001234" to "宿舍账户", "13900005678" to "备用账户"), accountBalances = mapOf("13800001234" to ShowerBalance("20.00", "趣智校园钱包余额"), "13900005678" to ShowerBalance("12.38", "趣智校园钱包余额")),
                devices = listOf(ShowerDevice("DEMO-SHOWER-01", "演示浴室热水器", "000000000001", true),
                    ShowerDevice("DEMO-SHOWER-02", "备用热水器", "000000000002", true)),
                selected = "DEMO-SHOWER-01", balance = ShowerBalance("20.00", "演示余额")))
            // Optional screenshot states stay inside the permission-free demo build.
            when (intent.getStringExtra("serviceState")) {
                "accounts" -> setState(shower, shower.state.value.copy(phone = "13800001234",
                    accounts = listOf("13800001234", "13900005678"), selectedAccountPhone = "13800001234",
                    accountNotes = mapOf("13800001234" to "宿舍账户", "13900005678" to "备用账户"),
                    accountBalances = mapOf("13800001234" to ShowerBalance("20.00", "趣智校园钱包余额"), "13900005678" to ShowerBalance("12.38", "趣智校园钱包余额"))))
                "single" -> {
                    setState(water, water.state.value.copy(devices = water.state.value.devices.take(1)))
                    setState(shower, shower.state.value.copy(devices = shower.state.value.devices.take(1)))
                }
                "empty" -> {
                    setState(water, water.state.value.copy(devices = emptyList(), selectedId = ""))
                    setState(shower, shower.state.value.copy(devices = emptyList(), selected = ""))
                }
                "busy" -> {
                    setState(water, water.state.value.copy(busy = true))
                    setState(shower, shower.state.value.copy(busy = true))
                }
                "error" -> {
                    setState(water, water.state.value.copy(refreshFailed = true, error = true, message = "设备更新失败，请重试"))
                    setState(shower, shower.state.value.copy(refreshFailed = true, error = true, message = "设备更新失败，请重试"))
                }
                "active" -> setState(shower, shower.state.value.copy(active = true, owner = true))
                "occupied" -> setState(shower, shower.state.value.copy(active = true, owner = false))
                "unknown" -> setState(shower, shower.state.value.copy(unknown = true))
                "started" -> setState(water, water.state.value.copy(startSeconds = 8))
            }
            main.setTab(when (screen) {
                "water", "water-login", "shower", "shower-login", "service" -> 1
                "schedule" -> 2
                else -> 0
            })
            com.fengkao.timetable.ui.service.ServiceSelection.index = if (screen.startsWith("shower")) 1 else 0
            if (screen == "welcome") {
                container.settings.restartWelcome()
                container.settings.setWelcomeStep(intent.getIntExtra("step", 0))
                val settings = container.settings.first()
                setState(main, main.state.value.copy(settings = settings))
            }
            screenState = screen
            mainModelState = main
            if (screen == "water") {
                kotlinx.coroutines.delay(1000)
                setState(
                    water,
                    WaterUiState(
                        loggedIn = true,
                        configured = true,
                        phone = "13800001234",
                        devices = if (intent.getStringExtra("serviceState") == "many") {
                            (1..40).map { WaterDevice("DEMO-WATER-" + it.toString().padStart(2, '0'), "教学楼 ${it} 层饮水机") }
                        } else listOf(
                            WaterDevice("DEMO-WATER-01", "教学楼一层饮水机"),
                            WaterDevice("DEMO-WATER-02", "图书馆二层饮水机"),
                        ),
                        selectedId = "DEMO-WATER-01",
                    ),
                )
            }
        }
    }

    // Fixture injection lives exclusively in this build type; release contains no demo hooks.
    @Suppress("UNCHECKED_CAST")
    private fun <T> setState(model: Any, value: T) {
        val field = model.javaClass.getDeclaredField("_state").apply { isAccessible = true }
        (field.get(model) as MutableStateFlow<T>).value = value
    }
}

private val demoNotes = """
# 有梧 2.0.2

[GitHub 下载](https://github.com/f3ngka0/youwu/releases/download/v2.0.2/youwu-2.0.2.apk) | [第三方镜像下载](https://gh-proxy.com/https://github.com/f3ngka0/youwu/releases/download/v2.0.2/youwu-2.0.2.apk)

## 扫码与饮水

- 喝水和洗澡默认竖屏扫码，改善了液晶屏二维码的识别效果。
- 饮水设备列表可单独滚动，扫码和手动绑定入口固定在底部。
- 修复饮水机空闲时被误判为离线的问题。

## 首次使用与更新

- 跳过教务登录后直接进入首页，之后可在“我的”里登录。
- 更新日志支持 Markdown。点下载按钮右侧的箭头，可改用镜像下载。

## 安装说明

支持 Android 8.0 及以上，通用安装包约 2.6 MB。与公开版 2.0.1 使用相同签名，可直接覆盖升级并保留本机数据。
""".trimIndent()
