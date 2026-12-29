# astrbot巧克甜恋美化版

[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Version](https://img.shields.io/badge/version-2.55--theme.5-blue.svg)](../../releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84.svg?logo=android&logoColor=white)](https://developer.android.com/)
![Architecture](https://img.shields.io/badge/architecture-arm64--v8a-64748B.svg)

基于 [JunWan666/astrbot-for-android](https://github.com/JunWan666/astrbot-for-android) `1.4.1` 修改的非官方 Android 美化版。

- 当前开发与维护：**duming_gudi**（[GitHub](https://github.com/duming338-star)）
- 原项目开发者与维护：**JunWan666**（[GitHub](https://github.com/JunWan666)）
- 当前仓库：https://github.com/duming338-star/astrbot-AmairoChocolata

本项目主要做界面和个人化改造，不是 AstrBot 官方项目。

## 下载

**安装包在 GitHub Releases 里**。点击下载最新版本：

[![Download Releases](https://img.shields.io/badge/Download-Releases-blue?style=for-the-badge)](../../releases/latest)

Release 附件包含：

- `AstrBot-NRM-2.55-theme.5-arm64-v8a.apk` — 安装包
- `Astrbot-Beautified-2.55-theme.5-source.zip` — 源码归档
- `Astrbot-ThirdPartyNotices-2.55-theme.5.zip` — 第三方许可证和元数据
- `SHA256SUMS.txt` — SHA-256 校验值

版本信息：

| 项目 | 值 |
|---|---|
| 当前版本 | `2.55-theme.5` |
| 包名 | `io.astrbot.android.nrm` |
| 架构 | `arm64-v8a` |
| 最低系统 | Android 8.0 |
| 安装包大小 | 约 1.0 GiB |

APK 使用固定自签名证书；与 2.1.0 之后的同签名版本可以直接覆盖升级。安装前建议先在管理器里停止 AstrBot、QQ 等服务。

## 功能

### 去除 SnowLuma 和 NapCat，替换为 NotRainMeow

- 由于 SnowLuma 和 NapCat 上游已闭源，将 SnowLuma 替换为正常更新的 fork 项目 NotRainMeow。部署方式为在 NRM 单独页面下载并安装；本 App 仅在运行时从官方发布页下载 NotRainMeow。

### 界面与外观

- 重新设计的管理器界面和底部五项任务栏。
- 默认启动器图标使用新的 Q 版插画，可在图标设置中切换其他图标。
- 主题模式、预设强调色、自定义强调色。
- 应用图标预设、自定义图标和裁剪。
- 软件整体背景图上传和背景遮罩。

### 卡片背景与透明度

卡片背景按页面独立保存（首页 AstrBot、Linux QQ、NRM、网页、设置）：

- Q版图库和本地上传
- 每页独立背景图和背景图透明度
- 没有卡片背景图时可单独调整卡片透明度
- 默认卡片透明度 35%

### Q版贴纸

- 每个页面可独立设置贴纸
- 多选、拖动、双指旋转/缩放
- 单张贴纸大小、0°–360° 旋转
- 每页独立贴纸透明度
- 旧版配置自动迁移

### 底部任务栏

- 任务栏背景透明度可调，默认 30%
- 文字和图标保持不透明
- 选中页签高亮保持原样

### 默认背景

内置一张默认背景图；未设置自定义背景时使用。清除自定义背景后会恢复默认背景。

### Linux QQ 下载与导入

- 在线安装沿用原版 1.4.1 的官方 Linux QQ 下载地址和下载方式。
- **“Linux QQ”页面新增“导入 ARM64 安装包”**：如果 WiFi 或流量下载官方文件很慢，可以在浏览器、电脑或其他设备下载官方 Linux QQ ARM64 `.deb`，再导入安装。
- 导入不再限定 3.2.34-53644，可以安装官网更新的 ARM64 版本；安装完成后会显示实际版本。
- 导入时校验 ARM64 架构、安装包结构和版本信息。
- 流量下载慢时可直接使用导入安装，不依赖 App 内下载。

### NRM 下载与安装

- NotRainMeow 从官方发布页下载并校验 SHA-256。
- Node.js 优先使用 npmmirror 国内镜像，失败后回退到 nodejs.org。
- PRoot 客机使用 Android 当前默认网络的 DNS，不再固定使用公共 DNS。
- 安装 NotRainMeow 前暂停其他客机服务，避免 Android 进程限制导致 `Cannot fork`。

### 在线更新

设置 → 关于 → 检查更新，会读取本仓库的 `updates/manager.json` 以及对应 Release 的 APK。更新目录使用独立的 ECDSA P-256 公钥验证，公钥编入 APK，签名私钥不进入仓库。

详细更新记录见 [CHANGELOG.md](CHANGELOG.md)。

## 致谢

感谢 [JunWan666](https://github.com/JunWan666) 以及原项目 [astrbot-for-android](https://github.com/JunWan666/astrbot-for-android)。没有原项目就没有这个美化版。软件默认图标为落雪提供，[Pixiv](https://www.pixiv.net/users/101237447)
[bilibil](https://space.bilibili.com/1015395180?spm_id_from=333.337.0.0)

## 安装

1. 从 Releases 下载 `AstrBot-NRM-2.55-theme.5-arm64-v8a.apk`。
2. 覆盖安装或全新安装。
3. 首次启动时按界面提示初始化运行环境。
4. 如果之前安装过同包名版本，建议先停止正在运行的服务再覆盖安装。

> 安装包内置 Ubuntu/PRoot 运行资源，体积约 1 GiB，首次初始化可能需要较长时间。

## 构建

源码不包含预编译 APK，也不包含约 1 GiB 的完整运行时资源；构建时需要原版 1.4.1 APK 合并运行时资源。

具体步骤见 [BUILDING.md](BUILDING.md)。

源码仓库不包含签名私钥和更新签名私钥。请使用你自己的密钥；否则构建出的 APK 不能覆盖已有的 astrbot巧克甜恋美化版。

## 许可与署名

- 原 Android 管理器代码：MIT，Copyright (c) 2026 JunWan666。
- 管理器修改部分继续使用 MIT 许可，保留原许可和署名。
- 二改开发与维护：duming_gudi。
- AstrBot、NapCat、Linux QQ、Ubuntu、PRoot、Shizuku 等第三方组件分别遵循各自许可。
- 第三方清单见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
- 完整通知和元数据在 [third-party/](third-party/) 目录。
- 原始许可文件见 [LICENSE](LICENSE)、[NOTICE](NOTICE) 和 [AUTHORS.md](AUTHORS.md)。

### 运行时对应源码

如果发布包含运行时的 APK，请同时保留原项目和上游源码入口：

- [AstrBot v4.29.3 源码](https://github.com/AstrBotDevs/AstrBot/tree/v4.29.3)
- [PRoot Termux v5.1.107.101 源码](https://github.com/termux/proot/tree/v5.1.107.101)
- [原 Android 管理器项目](https://github.com/JunWan666/astrbot-for-android)
- 第三方通知和组件版本见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 与 [third-party/](third-party/)。

本项目是非官方修改版，与 JunWan666、AstrBot 官方没有隶属关系。

如有bug，请发送反馈到duming338@outlook.com

## 相关文档

- [CHANGELOG.md](CHANGELOG.md) — 版本更新记录
- [BUILDING.md](BUILDING.md) — 构建说明
- [README-upstream.md](README-upstream.md) — 原项目 README
