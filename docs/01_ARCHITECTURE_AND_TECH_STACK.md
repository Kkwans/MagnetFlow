# 架构选型、技术栈、数据模型与路由规范（终版对齐 v8 原型）

## 1. 最终技术栈决策：Kotlin 2.x + Jetpack Compose（Android 原生主方案）

经过对本地 BT 引擎构建门槛、视频硬解依赖可得性、反爬 WebView Cookie 互通、Android 15 Edge-to-Edge 全面屏沉浸与 Haze 2.x 毛玻璃渲染性能的逐项复核，**Android 原生（Kotlin 2.x + Jetpack Compose）是交给 Antigravity 落地成功率最高、视觉与交互最接近 v8 原型的唯一最优方案**。

### 1.1 核心架构排雷（防止 AI 编码代理踩坑）

1. **BT 引擎采用「内置 `jlibtorrent-android`（默认）+ 外部 TorrServer（可选远端）」双模抽象**：
   - 彻底避开内嵌 Go 版 TorrServer 所需的 `gomobile` + NDK 交叉编译地狱。
   - 默认内置 **`com.frostwire:jlibtorrent-android:2.1.3.5`**（Maven Central 单一 AAR，原生支持 API 26+、`arm64-v8a`/`x86_64` 与 Android 15 16KB 页对齐），搭配轻量本地回环 HTTP Range (`206 Partial Content`) 代理（`io.ktor:ktor-server-cio`），实现**纯 Gradle 零 Go 依赖**的 BEP-9 元数据抓取、边下边播、单文件选择性下载与任务暂停/继续。
   - 保留 `RemoteTorrServerEngine` 实现，供有 NAS/VPS 的进阶用户在设置页一键切换。
2. **视频播放器采用「`dev.jdtech.mpv:libmpv`（默认）+ `androidx.media3:media3-exoplayer`（备选）」双引擎抽象**：
   - 全部坐标来自官方 Maven Central / Google Maven，支持完整 ASS/SRT 字幕、多音轨、倍速、固定秒数跳过片头（`--start=+N`）与 MKV 章节（`chapter-list`）自动检测。
3. **毛玻璃材质采用 `chrisbanes/haze` 2.x 三档可配置体系**：
   - 统一封装 `MagnetGlassSurface`，按设置页「玻璃模糊材质」实时切换 `LIQUID`（液态高饱和毛玻璃）/ `SOFT`（柔和雾面）/ `SOLID`（纯色省电，关闭实时采样），API < 31 自动安全降级。

## 2. 经验证的 Gradle 依赖清单（100% 官方仓库可解析）

| 能力域 | 经验证的 Maven 坐标 | 用途说明 |
| :--- | :--- | :--- |
| **UI、沉浸与毛玻璃** | Jetpack Compose (Material 3 BOM)、`androidx.activity:activity-compose`（`enableEdgeToEdge`）、`dev.chrisbanes.haze:haze`、`haze-materials` | 声明式 UI、4 套皮肤引擎、Android 15 状态栏/小白条沉浸、3 档毛玻璃材质 |
| **架构与强类型导航** | Kotlin Coroutines + `StateFlow`/`channelFlow`、Hilt (DI)、`androidx.navigation:navigation-compose` (2.8+ 类型安全路由) | 并发流式搜索、状态管理、9 大页面无耦合导航与空间连续转场 |
| **网络与规则解析** | OkHttp 4 + Persistent CookieJar、Jsoup、`cn.wanghaomiao:JsoupXpath`、`kotlinx.serialization` | 兼容 26 个 XPath 源、CSS/JSON/Regex 解析、Cloudflare Cookie 同步 |
| **本地数据库与偏好** | Room (SQLite + KSP)、`androidx.datastore:datastore-preferences` | 7 张核心持久化表 + 14 项用户外观/引擎/交互偏好 |
| **图片、缩放与动态取色** | Coil 3 (`coil-compose`, `coil-network-okhttp`)、`me.saket.telephoto:zoomable-image-coil3`、`androidx.palette:palette-ktx` | 缩略图、NSFW 高斯模糊、零闪烁 `HorizontalPager` 缩放画廊与低版本动态取色兜底 |
| **本地 BT 与流媒体代理** | `com.frostwire:jlibtorrent-android:2.1.3.5` + `io.ktor:ktor-server-cio` | BEP-9 元数据、顺序分片边下边播、单文件勾选下载、单任务/批量暂停继续 |
| **视频播放与抽帧** | `dev.jdtech.mpv:libmpv`（主）+ `androidx.media3:media3-exoplayer`（备） | 全格式硬解/软解、ASS 字幕、音轨、倍速、跳过片头、16 帧雪碧图抽帧 |
| **扫码导入与更新** | `com.google.mlkit:barcode-scanning` + CameraX（可选模块）、GitHub Releases API | 源导入向导第 4 项（扫码导入 JSON/订阅链接）、App 自动检查更新 |

## 3. Clean Architecture + MVI 模块化目录规划

```text
MagnetFlow/
├── app/                              # MainActivity (enableEdgeToEdge)、NavHost、Hilt、assets/sources_v2.json
├── core/
│   ├── designsystem/                 # SkinRegistry (4 皮肤×深浅)、GlassStyle (3 档)、SatinSwitch、OpticalChevron、Haze 封装
│   ├── model/                        # 纯领域模型（MagnetItem、SearchSourceV2、TorrentFileEntry、DownloadTask、PlaybackProgress 等）
│   ├── database/                     # Room Database（7 张核心表）、DAO、DataStore Preferences、JSON/WebDAV 备份器
│   ├── network/                      # OkHttpClient、DynamicCookieJar、代理/DoH、公共 Tracker 订阅拉取器
│   ├── search/                       # v2 规则引擎（XPath/CSS/JSON）、并发聚合、InfoHash 去重、两跳解析、测速器
│   ├── metadata/                     # 三层元数据管线（Room -> WhatsLink -> BEP-9 -> 自建后端）、AdFileFilterEngine (3 层去广告)
│   ├── torrent/                      # TorrentEngine 接口、JLibtorrentLocalEngine + DownloadForegroundService、RemoteTorrServerEngine
│   ├── player/                       # PlayerEngine 接口（LibMpvEngine / Media3Engine）、SkipIntroController、SpriteGenerator
│   └── updater/                      # GitHub Releases API 检查更新、SHA-256 校验、APK 安装拉起
├── feature/
│   ├── home/                         # 发现首页（轻量化胶囊入口、继续观看、最近打开）
│   ├── search/                       # 独立搜索中间页（历史 + 剪贴板磁力识别开关）+ 搜索结果页（多源 Tab/筛选/封面流/NSFW 模糊）
│   ├── detail/                       # 文件优先磁力详情页（无缝沉浸顶栏、默认复制磁力、选择下载、3 层去广告抽屉）
│   ├── player/                       # 独立视频播放页（竖屏 + 横屏影院全屏、向上毛玻璃倍速、跳过片头、16 帧雪碧图、选集抽屉）
│   ├── viewer/                       # 独立沉浸式图片查看器（全出血、双层交叉淡入动态取色模糊背景、缩放、底片条）
│   ├── library/                      # 片库（收藏夹、下载任务完整管理器、续播历史）
│   ├── sources/                      # 搜索源（测速、启用开关、CF 解锁、4 方式极简导入向导）
│   └── settings/                     # 设置中心（外观与材质分组、毛玻璃选项弹层、播放与引擎、隐私与备份、关于更新）
└── docs/                             # 本套规范文档 + prototype/MagnetFlow_UI_Prototype.html
```

## 4. 本地数据库完整设计（Room Schema，7 张核心表）

Antigravity 必须按以下精确表结构建表，禁止省略关键状态字段：

1. **`search_sources`**：`id (PK)`, `name`, `enabled`, `priority`, `tagsJson`, `ruleJson`, `activeMirror`, `latencyMs`, `status` (`OK`/`TIMEOUT`/`CF_BLOCKED`/`ERROR`), `subscriptionUrl`, `updatedAt`。
2. **`torrent_metadata_cache`**（TTL 30 天）：`infoHash (PK)`, `title`, `totalSizeBytes`, `fileCount`, `primaryType`, `fileTreeJson`, `previewUrlsJson`, `spriteWebpPath`, `spriteTimestampsJson`, `resolvedTier`, `cachedAt`。
3. **`collections`**：`id (PK)`, `name`, `icon`, `sortOrder`。
4. **`bookmarks`**：`infoHash (PK)`, `collectionId (FK)`, `title`, `magnetUri`, `sizeBytes`, `sourceName`, `coverUrl`, `note`, `createdAt`。
5. **`playback_history`**：`infoHash (PK)`, `fileIndex`, `fileName`, `coverUrl`, `positionMs`, `durationMs`, `lastPlayedAt`（用于首页「继续观看」与片库「历史」）。
6. **`search_history`**：`keyword (PK)`, `count`, `lastSearchedAt`（隐私模式下暂停写入）。
7. **`download_tasks`**（支撑完整下载管理器）：
   - `id (PK)`、`infoHash`、`magnetUri`、`title`、`coverUrl`、`selectedFileIndicesJson`、`primaryFileIndex`（供「边下边播/立即播放」直达独立播放页）、`saveDir`、`downloadedBytes`、`totalBytes`、`status`（`DOWNLOADING` / `PAUSED` / `COMPLETED` / `ERROR`）、`errorMessage`、`createdAt`、`updatedAt`。

## 5. DataStore 用户偏好键完整清单（`AppPreferences`）

| 偏好键名 | 类型 | 默认值 | 说明与生效范围 |
| :--- | :--- | :--- | :--- |
| `theme_mode` | Enum | `FOLLOW_SYSTEM` | `FOLLOW_SYSTEM` / `DARK` / `LIGHT` |
| `skin_id` | String | `"darkroom"` | `darkroom`（暗室胶片）/ `oled`（纯粹墨黑）/ `editorial`（暖纸书墨）/ `sage`（莫奈灰绿） |
| `glass_style` | Enum | `LIQUID` | `LIQUID`（液态毛玻璃）/ `SOFT`（柔和雾面）/ `SOLID`（纯色省电）— 全局联动顶底栏、设置弹层、倍速菜单、播放器坞与抽屉 |
| `ambient_glow` | Boolean | `true` | 动态氛围背景（详情页封面氛围光 + 图片查看器动态取色模糊背景） |
| `reduced_motion` | Boolean | `false` | 减弱动态效果（同时响应系统 `Settings.Global.ANIMATOR_DURATION_SCALE == 0`） |
| `clipboard_auto_detect` | Boolean | `true` | 进入搜索中间页时自动识别剪贴板 `magnet:` / 40 位 Hash |
| `ad_filter_enabled` | Boolean | `true` | 详情页 3 层智能隐藏广告与杂项文件 |
| `nsfw_blur` | Boolean | `false` | 搜索结果与详情封面一键高斯模糊防社死 |
| `skip_intro_sec` | Int | `0` | 固定跳过片头秒数（`0` / `15` / `30` / `90`） |
| `torrent_engine` | Enum | `LOCAL_JLIBTORRENT` | `LOCAL_JLIBTORRENT` / `REMOTE_TORRSERVER` |
| `player_engine` | Enum | `LIBMPV` | `LIBMPV` / `MEDIA3` |
| `cache_size_mb` | Int | `128` | 流式播放内存环形缓存窗口（`128` / `256` / `512`） |
| `download_path` | String | `"/Download/MagnetFlow"` | 本地下载保存目录 |
| `external_player` | String | `"SYSTEM_CHOOSER"` | 外部打开偏好（系统选择 / MX Player / VLC / 1DM+ / PikPak） |

## 6. 导航路由拓扑与空间连续转场表（Navigation Compose）

| 路由名称 | 参数 | 进入动画 | 返回动画 | 底部导航栏 |
| :--- | :--- | :--- | :--- | :--- |
| `HomeRoute` | 无 | 淡入 | — | 显示（4 Tab） |
| `LibraryRoute` | `initialTab` | 淡入 | — | 显示（4 Tab） |
| `SourcesRoute` | 无 | 淡入 | — | 显示（4 Tab） |
| `SettingsRoute` | 无 | 淡入 | — | 显示（4 Tab） |
| `SearchEntryRoute` | 无 | 从右侧轻滑入 (`slideInHorizontally { it / 4 } + fadeIn`) | 原路退回右侧 | 隐藏 |
| `SearchResultsRoute` | `query: String` | 从右侧推入 (`220ms`, `FastOutSlowIn`) | 原路退回右侧 | 隐藏 |
| `MagnetDetailRoute` | `infoHash: String`, `magnetUri: String` | 从右侧推入 (`240ms`) | 原路退回右侧 | 隐藏 |
| `VideoPlayerRoute` | `infoHash: String`, `fileIndex: Int` | 从右侧推入（进入全屏自动横屏锁定） | 原路退回详情/片库 | 隐藏 |
| `ImageViewerRoute` | `infoHash: String`, `startIndex: Int` | **缩放进入 (`scaleIn(0.94f) + fadeIn`)** | **缩放退回 (`scaleOut(0.94f) + fadeOut`)** | 隐藏 |
