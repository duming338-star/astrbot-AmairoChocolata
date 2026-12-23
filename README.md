# Astrbot 美化版

基于 [JunWan666/astrbot-for-android](https://github.com/JunWan666/astrbot-for-android) `1.4.1` 修改的非官方 Android 美化版。

* 当前版本：`2.51`
* 包名：`io.astrbot.android.nrm`
* 架构：`arm64-v8a`
* 最低系统：Android 8.0
* 安装包大小：约 1.0 GiB（内置运行环境）

## 功能

* 重新设计的管理器界面，保留底部五项任务栏。
* 主题、强调色、自定义强调色、应用图标和自定义图标。
* 软件背景图上传、背景遮罩。
* 卡片背景按页面独立设置：

  * 首页 AstrBot
  * Linux QQ
  * NRM
  * 网页
  * 设置
* 卡片背景支持 Q版图库和本地上传，每个页面独立保存背景图、背景透明度和卡片透明度。
* 卡片没有设置背景图时，可以单独调整卡片透明度。
* Q版贴纸按页面独立设置：

  * 多选贴纸
  * 拖动位置
  * 双指旋转、缩放
  * 大小滑块
  * 0°–360° 旋转滑块
  * 每页独立贴纸透明度
* 底部任务栏背景透明度可调，文字和图标保持不透明。
* 内置默认背景，默认卡片透明度 35%，默认任务栏背景透明度 30%。

详细更新记录见 [CHANGELOG.md](CHANGELOG.md)。

## 安装

1. 从 Releases 下载 `AstrBot-NRM-2.51-arm64-v8a.apk`。
2. 覆盖安装或全新安装。
3. 首次启动时按界面提示初始化运行环境。
4. 如果之前安装过同包名版本，建议先停止正在运行的服务再覆盖安装。

> 安装包内置 Ubuntu/PRoot 运行资源，体积约 1 GiB。首次初始化可能需要额外时间。

## 构建

源码不包含预编译 APK 和完整的约 1 GiB 运行时资源。构建方式见 [BUILDING.md](BUILDING.md)。

源码仓库不包含签名私钥。请使用你自己的 keystore；否则构建出的 APK 不能覆盖已有的 Astrbot 巧克甜恋美化版。

## 许可与署名

* 原 Android 管理器代码：MIT，Copyright (c) 2026 JunWan666。
* 管理器的修改部分遵循原 MIT 许可，保留原许可和署名。
* AstrBot、NapCat、Linux QQ、Ubuntu、PRoot、Shizuku 等第三方组件分别遵循其自身许可。
* 第三方许可清单见 [THIRD\_PARTY\_NOTICES.md](THIRD_PARTY_NOTICES.md)。
* 原始许可文件见 [LICENSE](LICENSE)、[NOTICE](NOTICE) 和 [AUTHORS.md](AUTHORS.md)。
* 完整的第三方通知和元数据在 [third-party/](third-party/) 目录。

### 运行时对应源码

如果发布包含运行时的 APK，请同时保留原项目和上游源码入口：

* [AstrBot v4.29.3 源码](https://github.com/AstrBotDevs/AstrBot/tree/v4.29.3)
* [PRoot Termux v5.1.107.101 源码](https://github.com/termux/proot/tree/v5.1.107.101)
* [原 Android 管理器项目](https://github.com/JunWan666/astrbot-for-android)
* 第三方通知和组件版本见 [THIRD\_PARTY\_NOTICES.md](THIRD_PARTY_NOTICES.md) 与 [third-party/](third-party/)。

本项目是非官方修改版，与 JunWan666、AstrBot 官方没有隶属关系。

## 相关文档

* [CHANGELOG.md](CHANGELOG.md) — 版本更新记录
* [BUILDING.md](BUILDING.md) — 构建说明
* [README-upstream.md](README-upstream.md) — 原项目 README

