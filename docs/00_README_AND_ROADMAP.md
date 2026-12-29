# MagnetFlow（磁力搜索与媒体流 App）项目总览与执行路线图（终版对齐 v8 原型）

> **文档定位**：本套技术方案文档专为 **Antigravity**（AI 编码代理）分阶段自动化开发设计，与高保真交互原型 `MagnetFlow_UI_Prototype.html (v8)` 保持 **1:1 严格对齐**。文档内所有功能、交互、动效、材质与数据模型均已完成 Android 原生工程可行性核验，按 **P0 → P1 → P2 → P3** 优先级顺序递进执行。

## 1. 项目背景与核心约束

- **分发与定位**：个人自用为主，通过 **GitHub Releases** 直接发布 APK（无需上架 Google Play 或国内应用商店，不受应用商店 P2P/磁力审核限制）。
- **设计哲学与审美红线**（Antigravity 全程必须遵守）：
  - **UI 不好看就是 Bug，动画不优美、体验不自然就是 Bug。**
  - 禁止无意义的装饰性小字、解释性文案、功能界面的 Slogan，禁止过度卡片化与容器套容器。
  - 颜色、阴影、毛玻璃模糊都必须有功能理由；高信息密度下保持清晰的视觉层级与严格的 **20.dp 光学对齐对称**。
  - 空间连续性：所有动画必须「从哪里进、从哪里出」——底部弹层贴底滑入/原路滑出，倍速菜单从触发按钮向上锚定浮出，页面推入遵循横向位移，独立图片查看器遵循缩放进入/退回。
  - 说人话：面向普通用户隐藏底层架构与技术黑话，二级功能按需展开，日常操作克制、反馈即时。
- **核心能力闭环**：
  1. **独立搜索入口与多源并发**：首页轻量化呈现，点击搜索框进入独立 **搜索中间页**（搜索历史 + 可开关的剪贴板磁力自动识别）；多搜索源并发流式聚合、InfoHash 跨源去重、单源 Tab 切换、测速与 Cloudflare 解锁，内置 26 个清洗源并提供 **4 方式极简源导入向导**（剪贴板 / 本地 `.json` / 在线更新链接 / 扫码）。
  2. **列表增强解析与防社死**：两阶段视口懒加载异步补全**文件数、资源类型角标与预览图**，支持精致列表 / 2 列视觉封面流双视图与 **NSFW 一键高斯模糊开关**。
  3. **三大媒体页面彻底解耦**：
     - **文件优先详情页 (`MagnetDetailScreen`)**：无顶部耦合播放器；透明渐变至毛玻璃的无缝沉浸顶栏、默认主操作 **复制磁力** + **选择下载**、基于真实路径树的扩展名筛选、**3 层智能去广告与杂项文件过滤**（底部可展开恢复抽屉）。
     - **独立视频播放页 (`VideoPlayerScreen`)**：竖屏与横屏全屏影院双形态、液态毛玻璃播放控件、**向上浮出毛玻璃倍速菜单**、固定秒数 + MKV 章节双模 **跳过片头**、16 帧渐进雪碧图时间轴与悬浮毛玻璃选集抽屉。
     - **独立沉浸式图片查看器 (`ImageViewerScreen`)**：全出血独立路由（非弹窗）、零闪烁 `HorizontalPager` 跟手切换、双层交叉淡入动态取色模糊氛围背景与双指缩放。
  4. **片库与完整下载管理**：收藏夹、续播历史与 **完整本地下载管理器**（实时总速、单任务/全部暂停与继续、边下边播、删除任务）。
  5. **可扩展多皮肤与材质引擎**：深色 / 浅色 / 跟随系统 + 4 套预置皮肤（**暗室胶片** / **纯粹墨黑** / **暖纸书墨** / **莫奈灰绿**）+ 3 档 **玻璃模糊材质**（液态毛玻璃 / 柔和雾面 / 纯色省电）+ **动态氛围背景** + **减弱动态效果** + Android 15 Edge-to-Edge 状态栏与手势导航条沉浸。

## 2. 子文档索引与落位规范

请将本套文档统一放入代码仓库根目录的 `docs/` 文件夹，将 `sources_v2.json` 放入 `app/src/main/assets/sources_v2.json`，并将 `MagnetFlow_UI_Prototype.html` 放入 `docs/prototype/` 作为视觉与交互的唯一基准参考：

| 序号 | 文件名 | 覆盖范围 | Antigravity 参考阶段 |
| :--- | :--- | :--- | :--- |
| 00 | `00_README_AND_ROADMAP.md` | 项目总览、设计哲学红线、优先级矩阵与全局守则 | 全阶段（入口） |
| 01 | `01_ARCHITECTURE_AND_TECH_STACK.md` | Kotlin + Compose 技术栈、经验证 Maven 坐标、模块分层、Room 7 张表、DataStore 键清单与导航路由表 | Phase 0 |
| 02 | `02_SEARCH_ENGINE_AND_SOURCES.md` | 原 APK 27 源审计、v2 规则引擎 Schema、并发聚合引擎、两跳详情解析与反爬降级机制 | Phase 1 |
| 03 | `03_METADATA_PREVIEW_AND_SPRITE.md` | 三层混合元数据管线、3 层广告/杂项文件过滤器、端侧与云端 4×4 雪碧图生成方案 | Phase 2 & Phase 5 |
| 04 | `04_PLAYER_GALLERY_AND_UI_SPEC.md` | 4 套皮肤全量色板令牌、3 档毛玻璃材质规范、动效曲线、9 大页面 1:1 交互与底层工程实现细则 | Phase 0 / 3 / 4 |
| 05 | `05_ANTIGRAVITY_TASK_PLAN.md` | 按 Sprint 拆分的原子化开发任务书、验收命令与可直接粘贴给 Antigravity 的启动指令 | 全阶段执行清单 |
| Data | `sources_v2.json` | 从原 APK 提取清洗并升级为 v2 格式的 26 个开箱即用搜索源配置 | Phase 1 资产 |
| Proto | `MagnetFlow_UI_Prototype.html` | 最终确认的 v8 高保真交互原型（9 大页面、4 皮肤、3 档玻璃材质、全量真实交互） | UI 视觉唯一基准 |

## 3. 优先级规划矩阵（全部落地，严格分序）

| 优先级 | 阶段 | 核心交付物 | 里程碑验收标志 |
| :--- | :--- | :--- | :--- |
| **P0** | Phase 0：工程基建、多皮肤材质引擎与数据库 | Gradle 多模块工程、Compose + Haze 2.x 4 皮肤 + 3 档玻璃材质底座、Room 7 张表、DataStore 偏好层、Edge-to-Edge 导航骨架 | `./gradlew assembleDebug` 通过，4 套皮肤 × 深浅模式 × 3 档材质预览全绿 |
| **P0** | Phase 1：v2 多源搜索引擎、搜索中间页与结果页 | `sources_v2.json`（26 源）、并发流式聚合与去重、`SearchEntryScreen`（历史+剪贴板识别开关）、`SearchResultsScreen`（源 Tab/视图切换/NSFW 模糊） | 任意关键词 3 秒内并发流式返回多源结果，剪贴板磁力识别可开关生效 |
| **P1** | Phase 2：列表增强解析与 3 层智能去广告 | 三层元数据管线（Room → WhatsLink → BEP-9）、视口防抖懒加载、`AdFileFilterEngine` 3 层确定性广告/杂项过滤 | 快速滑动不发冗余请求，详情页自动折叠广告杂项且支持单条恢复 |
| **P1** | Phase 3：双模 BT 引擎与三大解耦媒体页 | `jlibtorrent-android` + Ktor HTTP 206 服务（+ 外部 TorrServer）、文件优先 `MagnetDetailScreen`、独立 `VideoPlayerScreen`（向上毛玻璃倍速/跳过片头/16 帧雪碧图）、独立 `ImageViewerScreen`（零闪烁+动态取色模糊） | 详情页默认复制磁力，点击文件直达独立播放/图集页，边下边播与切集流畅无闪烁 |
| **P2** | Phase 4：片库与下载管理、4 方式源导入、设置与 CI | `LibraryScreen`（收藏/历史/完整暂停继续删除下载器）、`SourcesScreen`（4 方式导入向导/测速/CF 解锁）、`SettingsScreen`（全量材质与引擎配置）、GitHub Releases 自动打包与更新 | 下载任务暂停/继续/删除持久化正常，4 方式源导入与 Release Workflow 跑通 |
| **P3** | Phase 5：可选轻量 Go 云端增强后端 | Docker 一键部署的 Go 元数据缓存 + FFmpeg 4×4 WebP 雪碧图服务（`server/`） | 配置自定义后端 URL 后，冷门种子预览图与雪碧图秒开 |

## 4. 给 Antigravity 的全局开发守则

1. **严禁破坏模块边界**：`core:search`、`core:torrent`、`core:metadata`、`core:player`、`core:database` 与 `feature:*` 严格通过接口解耦。
2. **先测试后交付**：每完成一个 Task 必须补齐核心单元测试并运行 `./gradlew testDebugUnitTest` 与 `./gradlew assembleDebug` 确认全绿。
3. **默认保护手机闪存**：未触发用户显式「下载所选」前，流式播放与元数据解析默认运行在受控环形缓存窗口（128–512MB）内，退出播放后 60 秒自动释放会话。
4. **UI 100% 对齐令牌与原型**：严禁在业务 Composable 中硬编码颜色值、严禁使用刺眼霓虹绿/预设紫/突兀黄、严禁 `transition: all` 式无界动画，严格遵循 `04_PLAYER_GALLERY_AND_UI_SPEC.md`。
