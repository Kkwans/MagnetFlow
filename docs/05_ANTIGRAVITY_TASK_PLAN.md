# Antigravity 分阶段可执行开发任务书与验收规范（终版对齐 v8 原型）

> **使用方式**：将 `docs/` 全部 6 份规划文档与 `docs/prototype/MagnetFlow_UI_Prototype.html` 放入代码仓库根目录，将 `sources_v2.json` 放入 `app/src/main/assets/sources_v2.json`，按 **Phase 0 → Phase 5** 顺序，每次复制一个 Task 交给 **Antigravity** 执行。每完成一个 Task 必须跑通 `./gradlew assembleDebug` 与单元测试。

## Phase 0（P0）：工程基建、多皮肤材质引擎与数据库

### Task 0.1：搭建多模块 Gradle 工程与官方 Maven 依赖
- **目标**：按 `01_ARCHITECTURE_AND_TECH_STACK.md` 第 2–3 节创建 `app`、`core:*`、`feature:*` 多模块工程，引入全部经验证官方坐标（Compose BOM、Navigation Compose 2.8+、Hilt、Room + KSP、DataStore、OkHttp、Jsoup、`JsoupXpath`、`chrisbanes/haze` 2.x、Coil 3、`telephoto`、`com.frostwire:jlibtorrent-android:2.1.3.5`、`ktor-server-cio`、`dev.jdtech.mpv:libmpv`、`media3-exoplayer`）。
- **资产落位**：将 `sources_v2.json` 放入 `app/src/main/assets/sources_v2.json`。
- **验收标准**：`./gradlew assembleDebug` 零报错编译通过，`MainActivity` 已启用 `enableEdgeToEdge()`。

### Task 0.2：搭建 `core:designsystem` 4 套皮肤、3 档毛玻璃材质与通用组件
- **目标**：严格按 `04_PLAYER_GALLERY_AND_UI_SPEC.md` 第 1–2 节实现：
  - `ThemeMode`（`FOLLOW_SYSTEM` / `DARK` / `LIGHT`）、4 套皮肤（`darkroom` 暗室胶片、`oled` 纯粹墨黑、`editorial` 暖纸书墨、`sage` 莫奈灰绿）及可扩展 `SkinRegistry`。
  - `GlassStyle`（`LIQUID` / `SOFT` / `SOLID`）统一封装 `MagnetGlassSurface` 与 `MagnetGlassBottomSheet`（API < 31 自动降级）。
  - 基础高工艺组件：**缎面单色/克制开关 (`MagnetSatinSwitch`)**、**零右侧留白紧致箭头 (`OpticalChevronRight`)**、`tnum` 排版扩展、通用 `ReducedMotion` 动效开关工具。
- **验收标准**：编写 Compose Preview 覆盖 4 套皮肤 × 深浅模式 × 3 档玻璃材质，业务层零硬编码颜色。

### Task 0.3：搭建 `core:model`、`core:database`（Room 7 表）与 `AppPreferences`（DataStore 14 键）
- **目标**：按 `01_ARCHITECTURE_AND_TECH_STACK.md` 第 4–5 节实现 `search_sources`、`torrent_metadata_cache`、`collections`、`bookmarks`、`playback_history`、`search_history`、**`download_tasks`** 7 张表与 DAO，以及 `AppPreferences` 14 项偏好读写；首次启动自动导入 26 个内置源。
- **验收标准**：Room 内存数据库单元测试全绿（验证 26 源导入、下载任务暂停/继续状态更新、续播进度保存）。

## Phase 1（P0）：v2 多源搜索引擎、发现首页、独立搜索中间页与结果页

### Task 1.1：实现 `core:search` 规则解析器、InfoHash 归一化与并发聚合引擎
- **目标**：按 `02_SEARCH_ENGINE_AND_SOURCES.md` 实现 `XPathRuleParser`、`CssRuleParser`、`JsonRuleParser`、`InfoHashNormalizer`（含公共 Tracker 注入）、`MultiSourceSearchEngine`（`channelFlow` + `Semaphore(8)` 流式并发、跨源去重、镜像容灾、`CF_BLOCKED` 检测、协程即时取消）与两跳详情解析。
- **验收标准**：针对 `sources_v2.json` 中 `list_direct` 与 `two_hop_detail` 源编写 HTML Fixture 单元测试，`./gradlew :core:search:testDebugUnitTest` 全绿。

### Task 1.2：实现发现首页 (`feature:home`)、独立搜索中间页 (`SearchEntryScreen`) 与结果页 (`SearchResultsScreen`)
- **目标**：严格对齐 `04_PLAYER_GALLERY_AND_UI_SPEC.md` 第 3.1–3.3 节与 v8 原型：
  - **发现首页**：轻量化顶部栏 + 只读胶囊入口 + 「继续观看」大卡 + 2 列「最近打开」网格 + 悬浮毛玻璃 4 Tab 底部导航栏。
  - **独立搜索中间页**：自动聚焦搜索框 + 搜索历史胶囊 + **剪贴板磁力自动识别开关与 Android 10+ `ON_RESUME` 合规解析条**（忽略后内存去重）。
  - **搜索结果页**：吸顶毛玻璃栏、NSFW 模糊开关、列表/2 列封面流切换、带命中数与加载态的源 Tab 栏、筛选排序条。
- **验收标准**：端到端搜索流程跑通，切源 Tab / 切视图 / 切皮肤不触发重复网络请求，剪贴板开关实时生效。

## Phase 2（P1）：列表增强解析与 3 层智能去广告

### Task 2.1：实现 `AdFileFilterEngine`（3 层去广告）与三层元数据调度器 (`core:metadata`)
- **目标**：
  - 按 `04_PLAYER_GALLERY_AND_UI_SPEC.md` 第 3.4 节实现 3 层确定性广告/杂项文件过滤（垃圾扩展名、广告关键词黑名单、主视频 `>= 200MB` 时同种子 `< 50MB` 贴片短片），支持单文件恢复。
  - 实现 `MetadataOrchestrator`：Tier 0 Room 缓存 → Tier 1 WhatsLink API（限流 + 429 退避）→ Tier 2 本地 `jlibtorrent` BEP-9 兜底（并发 ≤ 3，超时 6s）→ Tier 3 可选自定义后端。
  - 在 `SearchResultsScreen` 监听滚动静止（300ms 防抖），仅懒加载当前视口可见卡片。
- **验收标准**：`AdFileFilterEngine` 覆盖 10+ 边界单测全绿；快速滑动不发冗余请求，二次搜索命中缓存 0ms 渲染。

## Phase 3（P1）：双模 BT 引擎与三大彻底解耦媒体页

### Task 3.1：实现 `core:torrent` 双模引擎（内置 `jlibtorrent` + 远程 TorrServer）与下载前台服务
- **目标**：
  - 实现 `JLibtorrentLocalEngine`（前台保活 Service、128–512MB 环形缓存窗口、顺序 + 头尾分片优先调度、本地 Ktor CIO HTTP 206 Range 代理、退出播放 60s 释放）。
  - 实现完整下载任务控制 API：`startSelectiveDownload()`、`pauseTask(id)`、`resumeTask(id)`、`pauseAll()`、`resumeAll()`、`deleteTask(id, deleteFiles)`，实时推送下载字节数、网速与 ETA 至 Room `download_tasks` 与 `StateFlow`。
  - 实现可选 `RemoteTorrServerEngine` 与公共 Tracker 自动拉取注入。
- **验收标准**：健康磁力 5 秒内产出可用 `HTTP 206` 本地流地址，支持单文件勾选下载与暂停/继续持久化恢复。

### Task 3.2：实现文件优先磁力详情页 (`feature:detail`)
- **目标**：严格按 `04_PLAYER_GALLERY_AND_UI_SPEC.md` 第 3.4 节与 v8 原型实现：
  - 封面动态氛围模糊光（受 `ambient_glow` 控制）+ **无缝透明至毛玻璃滚动顶栏**（零矩形分层）。
  - 默认双主按钮：**「复制磁力」** + **「选择下载」**；右上角 `•••` 毛玻璃弹层收纳外部打开、种子信息、导出 `.torrent`。
  - 严格 `20.dp` 左右光学对齐的真实文件树（左轴目录/文件图标对齐 `20.dp`，右轴搜索图标/文件计数/`OpticalChevronRight` 精确对齐 `20.dp`），单行主次副信息（粗体大小 + 微胶囊时长 + 弱化格式 + 已看进度），扩展名筛选 Tab + 按需展开文件内搜索框 + 底部可展开/恢复的智能去广告抽屉。
- **验收标准**：返回栈流畅，点选视频进入 `VideoPlayerRoute`，点选图片进入 `ImageViewerRoute`，勾选文件点击「下载所选」立即写入 `download_tasks`。

### Task 3.3：实现独立视频播放页 (`feature:player`) 与 16 帧雪碧图
- **目标**：严格按 `04_PLAYER_GALLERY_AND_UI_SPEC.md` 第 3.5 节与 v8 原型实现：
  - `PlayerEngine` 双引擎抽象（默认 `LibMpvEngine` + 备选 `Media3Engine`），支持断点续播、音轨/字幕切换、手势控制与 PiP。
  - 竖屏 + 横屏影院全屏双形态，液态毛玻璃播放控件、双层进度条（已播放 + 缓冲 + 拖动高亮指示球）、**向上浮出毛玻璃倍速菜单 (`TransformOrigin(0.5f, 1f)`)**、右侧悬浮毛玻璃选集抽屉。
  - **跳过片头双模实现**：固定秒数（`0/15/30/90s` via `libmpv --start=+N` / `Media3.seekTo`）+ MKV `chapter-list` 自动检测 OP 章节浮出跳过胶囊。
  - 低优先级单线程 16 帧渐进雪碧图生成（拖拽进度条时让出带宽），支持横向胶片条、4×4 全景网格与点击精准 Seek。
- **验收标准**：起播、拖拽 Seek、向上倍速切换、跳过片头、横竖屏切换与切集全部流畅无卡顿。

### Task 3.4：实现独立沉浸式图片查看器 (`feature:viewer`)
- **目标**：按 `04_PLAYER_GALLERY_AND_UI_SPEC.md` 第 3.6 节实现全屏独立路由（缩放进入/退回）、`HorizontalPager` + `telephoto` 零闪烁跟手滑动与双指缩放、`Crossfade` 双层动态取色模糊氛围背景（受 `ambient_glow` 与 `glass_style` 控制）、单击显隐浮层、底部缩略图条与单图/批量保存至相册。
- **验收标准**：快速连续滑动切换图片零闪烁、背景氛围色平滑流转、保存相册正常。

## Phase 4（P2）：片库与下载管理、4 方式源导入、设置中心与 GitHub CI

### Task 4.1：实现片库与完整下载管理器 (`feature:library`)
- **目标**：按 `04_PLAYER_GALLERY_AND_UI_SPEC.md` 第 3.7 节实现收藏夹（自定义分组/备注）、续播历史与 **下载列表**：顶部实时总速与「全部暂停 / 全部继续」、封面缩略图点击边下边播、单行结构化进度与剩余时间、独立 **暂停 / 继续** 圆钮与 `•••` 毛玻璃操作表（边下边播 / 查看详情 / 删除任务）。
- **验收标准**：暂停/继续/全部暂停/删除任务状态跨重启完整保留，边下边播直达播放页。

### Task 4.2：实现源管理页、4 方式导入向导与 Cloudflare 解锁 (`feature:sources`)
- **目标**：一键并发测速、启用开关、**4 方式极简导入向导**（剪贴板 / 本地 `.json` SAF / 在线更新链接 / CameraX + ML Kit 扫码）与内置 `WebView` CF 解锁页（同步 `cf_clearance` 与 UA 至 OkHttp）。
- **验收标准**：4 种导入方式均可成功合并新源并持久化，模拟 CF 拦截可拉起 WebView 写回 Cookie。

### Task 4.3：实现设置中心 (`feature:settings`) 与 GitHub Release 自动构建 (`core:updater`)
- **目标**：
  - 按 `04_PLAYER_GALLERY_AND_UI_SPEC.md` 第 3.9 节实现全部设置项（所有选项弹窗严格接入 `MagnetGlassBottomSheet`，所有开关使用 `MagnetSatinSwitch`）。
  - 实现 JSON / WebDAV 备份恢复、生物识别/PIN 应用锁、GitHub Releases API 检查更新与 `.github/workflows/release.yml` 自动打 `arm64-v8a` / `universal` APK。
- **验收标准**：全部 14 项偏好跨重启生效，备份恢复完整还原收藏与源，CI Workflow 配置无语法错误。

## Phase 5（P3）：可选轻量 Go 云端增强后端（独立目录 `server/`）

### Task 5.1：Docker 化 Go 元数据缓存 + FFmpeg 4×4 WebP 雪碧图服务
- **目标**：在 `server/` 编写 `anacrolix/torrent` + SQLite/Redis + FFmpeg (`scale=320:180,tile=4x4`) 服务与 `docker-compose.yml`，提供 `GET /api/v1/metadata/{infoHash}` 与 `POST /api/v1/sprite/{infoHash}`，并在 App 接入 `CustomCloudMetadataProvider`。
- **验收标准**：`docker compose up -d` 启动可用，App 配置后端 URL 后列表预览与雪碧图秒开。

---

## 附录：交给 Antigravity 的开箱执行指令（直接复制发送）

> 请先完整阅读 `docs/` 目录下的全部 6 份规划文档（`00` 至 `05`），并对照 `docs/prototype/MagnetFlow_UI_Prototype.html`（v8 终版高保真交互原型）以及 `app/src/main/assets/sources_v2.json`。
> 严格遵守 `00_README_AND_ROADMAP.md` 中的设计哲学红线与 `04_PLAYER_GALLERY_AND_UI_SPEC.md` 的色板令牌、3 档毛玻璃材质、20dp 光学对齐及动效规范，按 `05_ANTIGRAVITY_TASK_PLAN.md` 的顺序执行开发。
> 现在请先完成 **Phase 0（Task 0.1、Task 0.2、Task 0.3）**：搭建多模块工程、经验证的 Maven Central 依赖、`core:designsystem`（4 套皮肤 × 深浅模式 × 3 档 Haze 2.x 玻璃材质 + 缎面开关 + 紧致光学箭头）以及 Room 7 张表与 DataStore 14 项偏好。每完成一个 Task，请运行 `./gradlew assembleDebug` 与 `./gradlew testDebugUnitTest`，确认全绿后再向我汇报。