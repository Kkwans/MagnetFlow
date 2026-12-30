<div align="center">

# MagnetFlow

**搜得到、看清内容、直接播放的 Android 原生磁力与流媒体应用。**

内置多源并发搜索、BT 引擎与双播放核心，支持手机与平板自适应双栏工作区，开箱即用。

[v1.0.0-rc.3 预发布版](https://github.com/Kkwans/MagnetFlow/releases/tag/v1.0.0-rc.3) · [下载 APK](https://github.com/Kkwans/MagnetFlow/releases/download/v1.0.0-rc.3/MagnetFlow-v1.0.0-rc.3-arm64-x86_64.apk) · [快速开始](#快速开始) · [从源码构建](#从源码构建) · [English](README_EN.md)

</div>

## 看看 MagnetFlow

| 搜索结果（深色） | 磁力详情与文件树 | 设置中心（浅色） |
| --- | --- | --- |
| <img src="docs/images/phone-search.png" alt="搜索结果" width="240"> | <img src="docs/images/phone-detail.png" alt="磁力详情" width="240"> | <img src="docs/images/phone-settings-light.png" alt="设置中心" width="240"> |

| 平板横屏 · 侧边栏 + 实时搜索 + 内嵌详情三栏工作区 |
| --- |
| ![平板横屏三栏工作区](docs/images/tablet-split-workspace.png) |

> 截图来自 Android 15 模拟器（手机 `1080×2400` 与平板横屏 `2560×1600 @ 360dpi`）实测，搜索结果均为公开示例关键词。

## 可以做什么

- **多源并发搜索（V3 引擎）**：内置 **45 个**已清洗去重的搜索源（**国内直连 32 个** / **需代理 13 个**），完整支持 JS 混淆剥壳解码（`Base64.decode` / `decodeURIComponent(window.atob(...))`）、`HtmlCleaner + 标准 XPath` 与双阶段详情提取；结果页支持防跳动流式追加、自动分页、实时进度与异常源一键关闭。
- **元数据与广告过滤**：本地 Room 缓存 → BT 引擎 → 公共预览接口 → 可选自定义云端四级编排，视口静止 300ms 懒加载封面与文件数，内置三层确定性广告文件过滤（支持单文件恢复）。
- **云盘式片库（VFS）与详情解耦**：Room v4 层级云盘支持新建文件夹、重命名、移动、删除与直接起播，提供深浅双色微立体文件夹图标、网格居中标题与长按菜单；磁力详情页将「目录浏览模式」与「文件排版模式」正交解耦，支持一键「保存到云盘」。
- **内置 BT 引擎与 Fileway 播放器**：集成 `jlibtorrent-android`（22 个公共 Tracker、32MB 滑动窗口预取）与本地 Ktor CIO HTTP 206 Range 流媒体代理；重构双内核播放器（`libmpv` / `Media3 ExoPlayer`），支持长按倍速、双击快进退、滑动调进度/亮度/音量、统一深色液态玻璃侧边抽屉、3×2 对称倍速 + `0.10x~5.00x`（步进 `0.01x`）精调与在线字幕搜索热加载。
- **方案二黑白工业风图标、双形态底栏与二级设置**：全新瑞士极简自适应图标，支持「独立悬浮药丸 / 传统贴底一体」双形态毛玻璃底栏、预测性返回开关、剪贴板防回环与分类二级设置中心。
- **克制的视觉与材质系统**：提供 4 套主题皮肤（`暗室胶片` / `纯粹墨黑` / `暖纸书墨` / `莫奈灰绿`）× 3 档 Haze 2.0 玻璃材质（`液态毛玻璃` / `柔和雾面` / `纯色省电`），支持 Android 15 `enableEdgeToEdge()` 沉浸与 `20dp` 双轴光学对齐。
- **平板端多窗口适配**：`< 600dp` 手机保留悬浮毛玻璃底栏；`600–839dp` 自动切换为 `80dp` 侧边导航栏；`≥ 840dp` 支持可折叠 `232dp` 侧边栏、双列搜索源网格、居中限宽弹层，以及带磁吸锚点与比例气泡的可拖动主从双栏工作区。
- **软件内检查与更新**：通过 GitHub Releases 同时检测正式版与预览版，遵循 SemVer 与预发布号排序，支持代理下载、实时进度与网速显示、取消下载、包名与版本号防降级校验，并通过 `FileProvider` 安全调起系统安装器。

## 快速开始

### 1. 安装 APK

前往 [v1.0.0-rc.3 预发布版](https://github.com/Kkwans/MagnetFlow/releases/tag/v1.0.0-rc.3) 下载 `MagnetFlow-v1.0.0-rc.3-arm64-x86_64.apk` 并安装。

- **系统要求**：Android **14（API 34）及以上**；安装包包含 **`arm64-v8a`** 与 **`x86_64`** 架构。
- **默认即可搜索**：首次启动自动导入内置 45 个搜索源。在无代理的网络环境下，建议在 **搜索源 → 仅开国内直连** 获得更快的响应速度。

<details>
<summary>如何校验下载的 APK？</summary>

从同一发布页下载配套的 `.sha256` 文件。在下载目录打开 PowerShell，对比输出与校验文件中的 SHA-256 值：

```powershell
Get-FileHash -Algorithm SHA256 -LiteralPath "MagnetFlow-v1.0.0-rc.1-arm64-x86_64.apk"
```

</details>

### 2. 配置代理（可选）

如果需要访问标有「需代理」的国际搜索源或加速下载 GitHub 更新包，进入 **设置 → 搜索与网络 → 网络代理**，开启开关并填入 HTTP 或 SOCKS5 代理地址（例如 `127.0.0.1:7890`）。

### 3. 应用内更新

进入 **设置 → 数据与关于 → 检查更新**，即可在毛玻璃弹层中直接检查新版本、切换正式/预览渠道、查看更新说明并下载安装。

- 首次在应用内触发安装时，需按系统提示允许 MagnetFlow「安装未知应用」。
- 覆盖安装会保留收藏、历史、搜索源与偏好设置，无需卸载旧版。

> **签名提示**：`v1.0.0-rc.1` 预发布包为本地 Debug 签名构建，仅用于早期真机验收。后续若切换正式签名发布版，升级前需先卸载旧签名包。

## 文档与架构

工程采用 18 模块 Clean Architecture（`:app`、9 个 `:core:*`、8 个 `:feature:*`）：

| 文档 | 内容 |
| --- | --- |
| [00 · 总览与路线图](docs/00_README_AND_ROADMAP.md) | 项目定位、阶段目标与设计铁律 |
| [01 · 架构与依赖](docs/01_ARCHITECTURE_AND_DEPS.md) | 模块边界、数据流与已验证依赖版本 |
| [02 · 数据层设计](docs/02_DATA_LAYER.md) | Room 7 张表、DataStore 偏好与内置源迁移 |
| [03 · 核心引擎](docs/03_CORE_ENGINES.md) | 搜索规则、四级元数据、广告过滤、BT 与播放器 |
| [04 · 设计与交互](docs/04_UI_DESIGN_AND_TOKENS.md) | 皮肤色板、Haze 玻璃规范、排版与动效参数 |
| [05 · 任务计划](docs/05_ANTIGRAVITY_TASK_PLAN.md) | 分阶段执行清单与测试门禁 |
| [高保真交互原型](docs/prototype/MagnetFlow_UI_Prototype.html) | v8 UI 与交互验收基准 |
| [发布记录](https://github.com/Kkwans/MagnetFlow/releases) | 公开版本、APK 与校验文件 |

## 从源码构建

环境要求：**JDK 17**、**Android SDK**（`compileSdk 37` / `buildTools 36.0.0`）。

```powershell
git clone https://github.com/Kkwans/MagnetFlow.git
cd MagnetFlow
.\gradlew.bat assembleDebug testDebugUnitTest
```

构建完成后，调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。在 GitHub 上推送 `v*` 标签会自动触发 [release.yml](.github/workflows/release.yml) 运行单元测试、构建并发布 Release。

## 许可与致谢

本项目采用 [MIT 许可证](LICENSE)。本应用仅作为公开网络信息检索、磁力元数据解析与本地媒体播放工具，不提供、不存储、不分发任何受版权保护的内容；请仅访问和使用您有权获取的资源。

感谢 [jlibtorrent](https://github.com/frostwire/frostwire-jlibtorrent)、[libmpv](https://github.com/jarnedemeulemeester/libmpv-android)、AndroidX Media3、[Haze](https://github.com/chrisbanes/haze)、[Ktor](https://ktor.io/)、[Coil](https://coil-kt.github.io/coil/)、[Telephoto](https://github.com/saket/telephoto) 与 [JsoupXpath](https://github.com/zhegexiaohuozi/JsoupXpath) 等开源项目。
