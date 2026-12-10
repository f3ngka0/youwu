<div align="center">
  <img src="docs/screenshots/app-icon.svg" width="84" height="84" alt="有梧应用图标" />
  <h1>有梧（Youwu）</h1>
  <p><strong>集课程表、校园喝水、浴室热水控制与学习通通知于一体的 Android 应用（安装包约 2.5 MB）。</strong></p>

  <p>
    <a href="https://github.com/f3ngka0/youwu/releases"><img src="https://img.shields.io/github/v/release/f3ngka0/youwu?style=flat-square&color=D71921&label=Release" alt="Latest Release" /></a>
    <img src="https://img.shields.io/badge/Android-8.0%2B-111317?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/APK-~2.5_MB-111317?style=flat-square" alt="APK Size" />
    <a href="LICENSE"><img src="https://img.shields.io/github/license/f3ngka0/youwu?style=flat-square&color=555555" alt="MIT License" /></a>
    <a href="https://github.com/f3ngka0/youwu/stargazers"><img src="https://img.shields.io/github/stars/f3ngka0/youwu?style=flat-square&color=111317" alt="GitHub Stars" /></a>
  </p>

  <p>
    <a href="#功能一览">功能一览</a> &nbsp;|&nbsp;
    <a href="#安装与使用">安装与使用</a> &nbsp;|&nbsp;
    <a href="BUILD.md">自行构建</a> &nbsp;|&nbsp;
    <a href="docs/RELEASE_NOTES.md">更新日志</a>
  </p>

  <br />

  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/hero-dark.png" />
    <source media="(prefers-color-scheme: light)" srcset="docs/screenshots/hero-light.png" />
    <img src="docs/screenshots/hero-light.png" width="880" alt="有梧主界面预览：周课表、今日总览与校园服务" />
  </picture>
</div>

<br />

> [!IMPORTANT]
> **许可与免责声明**
> - **开源许可**：本项目基于 [MIT License](LICENSE) 开源，仅供个人学习与技术交流，按「现状」提供，不作任何明示或暗示的担保；使用本项目及其衍生构建产生的风险与责任由使用者自行承担。
> - **非官方性质**：本项目为独立个人开源作品，与梧州学院、正方教务系统、超星学习通及各校园饮水/洗浴服务商均无任何隶属、合作或官方授权关系；相关名称与服务权益均归原权利人所有。
> - **合规与数据边界**：应用不内置公共账号、不绕过鉴权、不提供代签/自动提交或高频抓取功能，仅作为本地工具辅助用户以**本人合法账号**直连访问；所有账号凭据、笔记与图片均加密保存在用户本机，不经过任何第三方服务器。请自觉遵守学校及各平台使用条款与相关法律法规，严禁用于商业用途或干扰目标服务正常运行。
> - **权利人反馈**：如相关机构或权利人认为本项目存在任何侵权或不当之处，请通过 [GitHub Issues](https://github.com/f3ngka0/youwu/issues) 联系，核实后将第一时间调整或移除。

## 功能一览

### 1. 今日总览

- 上下课倒计时、当前教室与当日进度表盘
- 今日全部课程单行列表
- 校园实时天气与未来 2 小时降雨趋势
- 待办作业计数、学期已上课时柱状图与考试周倒计时

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/today-light.png" width="250" alt="今日总览浅色" /><br /><sub>浅色「瑞士仪器」主题</sub></td>
    <td align="center"><img src="docs/screenshots/today-dark.png" width="250" alt="今日总览深色" /><br /><sub>深色「纯黑工业」主题</sub></td>
    <td align="center"><img src="docs/screenshots/profile.png" width="250" alt="个人中心" /><br /><sub>个人中心与学期进度</sub></td>
  </tr>
</table>

### 2. 课程表、画布排课与笔记

- 教务课表同步与离线缓存，支持自动获取开学日期、重修/冲突课显示与课表异动对比
- 画布排课：在课表网格上直接点选、涂抹和拖拽手动添加课程，撞课自动标红
- 课程笔记：按「作业 / 笔记 / 考点」分类记录文字与图片，支持定时提醒通知
- 课时学分统计与空闲时段查询

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/schedule.png" width="250" alt="周课表" /><br /><sub>周课表</sub></td>
    <td align="center"><img src="docs/screenshots/add-course.png" width="250" alt="画布排课" /><br /><sub>网格画布排课</sub></td>
    <td align="center"><img src="docs/screenshots/course-notes.png" width="250" alt="课程笔记" /><br /><sub>课程详情与笔记</sub></td>
  </tr>
</table>

### 3. 校园服务（喝水 / 洗澡）

- 喝水与洗澡整合在同一服务页，顶部一键切换
- 校园直饮水：扫码或手动编号绑定设备、默认设备切换、一键启动
- 浴室热水：余额查询、多账户切换、蓝牙设备扫描与一键开关水结算

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/water.png" width="250" alt="校园直饮水" /><br /><sub>校园直饮水</sub></td>
    <td align="center"><img src="docs/screenshots/shower.png" width="250" alt="浴室热水浅色" /><br /><sub>浴室蓝牙开水（浅色）</sub></td>
    <td align="center"><img src="docs/screenshots/shower-dark.png" width="250" alt="浴室热水深色" /><br /><sub>浴室蓝牙开水（深色）</sub></td>
  </tr>
</table>

### 4. 学习通通知中心

- 同一作业的多次提醒自动合并为单条待办，显示截止时间与倒计时
- 自动识别调课、停课与互调公告，支持将明确改期的调课一键写入课表
- 通知原文分类筛选、关键字搜索以及本地已读与归档

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/notice-center.png" width="250" alt="待办列表" /><br /><sub>作业待办归并</sub></td>
    <td align="center"><img src="docs/screenshots/notice-change.png" width="250" alt="课表异动" /><br /><sub>调课与停课识别</sub></td>
    <td align="center"><img src="docs/screenshots/notice-raw.png" width="250" alt="通知原文" /><br /><sub>通知原文与筛选</sub></td>
  </tr>
</table>

### 5. 桌面微件与个性化

- 提供 `2×2`（下一节课）与 `4×2`（今日概览）两种桌面微件，支持即将上课、上课中、课间与无课状态
- 默认跟随系统明暗自动切换浅色「瑞士仪器」与深色「纯黑工业」，另有多套主题与自定义背景图可选
- 支持「瑞士仪器 / 点阵」双字体切换与液态玻璃底栏

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/widget-soon.png" width="250" alt="即将上课微件" /><br /><sub>即将上课</sub></td>
    <td align="center"><img src="docs/screenshots/widget-active.png" width="250" alt="正在上课微件" /><br /><sub>正在上课</sub></td>
    <td align="center"><img src="docs/screenshots/widget-idle.png" width="250" alt="明日预告微件" /><br /><sub>明日预告</sub></td>
  </tr>
</table>

---

## 安装与使用

- **系统要求**：Android 8.0（API 26）及以上，安装包约 **2.5 MB**。
- **安装步骤**：从 [Releases 页面](https://github.com/f3ngka0/youwu/releases) 下载 `app-release.apk` 安装，首次打开跟随引导导入课表，再按需登录喝水、洗澡与学习通账号；长按桌面空白处可添加桌面微件。
- **适用范围**：教务同步目前适配梧州学院新正方教务系统，喝水与洗澡依赖对应校园水控设备；手动排课、课程笔记与桌面微件可离线独立使用。

---

## 文档与许可

| 文档 | 说明 |
| --- | --- |
| [BUILD.md](BUILD.md) | 源码编译、离线演示包运行与签名指南 |
| [docs/RELEASE_NOTES.md](docs/RELEASE_NOTES.md) | 版本更新日志 |
| [docs/SCREENSHOTS.md](docs/SCREENSHOTS.md) | 离线演示数据与截图清单 |
| [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) | 第三方开源依赖许可 |

问题反馈与建议请提交至 [GitHub Issues](https://github.com/f3ngka0/youwu/issues)。本项目基于 [MIT License](LICENSE) 开源。

<sub>注：本页配图均采自离线演示版（虚构课程、学号、设备与余额）。</sub>
