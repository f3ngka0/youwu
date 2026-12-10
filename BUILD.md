# 从源码构建有梧

本指南面向希望自行编译、运行离线演示版或适配其他学校教务系统的开发者。产品功能介绍请直接阅读 [README.md](README.md)。

## 环境要求

| 工具 | 版本要求 |
| --- | --- |
| JDK | 17（配置 `JAVA_HOME` 或在 Android Studio 中指定） |
| Android SDK | Platform 36、Build-Tools 36.0.0、Platform-Tools |
| Gradle | 使用仓库内置 Wrapper（8.14.3） |

在 Android Studio 中直接打开仓库，或在项目根目录创建 `local.properties` 并指定 `sdk.dir` 即可。项目为纯 Kotlin / Jetpack Compose 工程，无需额外安装 Python 或本地 NDK 环境。

## 常用构建命令

以下命令在项目根目录的 PowerShell 中执行（macOS / Linux 将 `.\gradlew.bat` 替换为 `./gradlew`）：

```powershell
# 运行全量单元测试
.\gradlew.bat testDebugUnitTest

# 构建调试包（输出至 app/build/outputs/apk/debug/）
.\gradlew.bat assembleDebug

# 构建正式压缩包（输出至 app/build/outputs/apk/release/，约 2.5 MB）
.\gradlew.bat assembleRelease
```

安装调试包到已连接的设备或模拟器：

```powershell
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

## 离线演示包（Demo）

项目提供独立的 `demo` 变体（包名 `com.fengkao.timetable.demo`），完全复用正式版界面并内置虚构的课表、天气、通知、笔记与水控设备数据。该变体移除了联网和蓝牙权限，不会读写正式版私有数据，适合截图和界面预览：

```powershell
.\gradlew.bat assembleDemo
adb install -r .\app\build\outputs\apk\demo\app-demo.apk
adb shell am start -S -n com.fengkao.timetable.demo/com.fengkao.timetable.demo.DemoActivity --es screen today
```

`screen` 可选值：`today`（默认）、`schedule`、`water`、`shower`、`water-login`、`shower-login`、`welcome`、`login`。

> [!NOTE]
> 演示包仅用于功能展示与界面验收，请勿作为正式安装包分发。

## 可选本机配置

### 1. 饮水服务配置

```powershell
Copy-Item .\water.properties.example .\water.properties
```

在 `water.properties` 中填写合法使用的饮水平台 `API_GATEWAY`（HTTPS 地址）与 `API_CID`。缺失该文件不影响编译与运行，进入喝水页时会提示未配置。

### 2. 正式发布签名

```powershell
Copy-Item .\keystore.properties.example .\keystore.properties
```

在 `keystore.properties` 中填入本机密钥库路径与凭据后再执行 `assembleRelease`。未配置时将产出未签名 APK。真实凭据、密钥库和本机配置文件均已被 `.gitignore` 忽略，请勿提交到仓库。

## 适配其他高校

教务登录与课表拉取逻辑集中在 [`JwxtClient.kt`](app/src/main/java/com/fengkao/timetable/data/JwxtClient.kt)（标准新正方教务接口）。如需适配其他采用同类教务系统的高校，修改 `DEFAULT_BASE_URL` 及对应接口路径即可，并可运行 [`JwxtClientTest.kt`](app/src/test/java/com/fengkao/timetable/data/JwxtClientTest.kt) 做离线协议回归测试。
