# MagnetFlow V1 代码深度审计与 V2 全面修复规范 (`06_V1_CODE_AUDIT_AND_V2_FIX_SPEC.md`)

> **审计基准**：`https://github.com/Kkwans/MagnetFlow.git`（V1 实机验收反馈 + 5 张真机截图 + 全仓源码逐行审计）  
> **目标运行环境**：**Android 14+ (`minSdk = 34`, `targetSdk = 36`, `compileSdk = 37`)**，放弃对 Android 8–13 的历史包袱兼容，全面释放原生预测性返回、原生 `RenderEffect` 液态毛玻璃与 120Hz 高刷渲染性能。  
> **配套高保真原型**：`MagnetFlow_UI_Prototype.html`（V9 终版，涵盖本规范全部新增 UI/UX 交互）

---

## 一、全局工程基准升级（Android 14+ 专属优化）

### 1.1 提升 `minSdk` 至 34 并开启原生预测性返回

| 文件 | 现状问题 | V2 强制修改 |
|---|---|---|
| `gradle/libs.versions.toml` & `app/build.gradle.kts` & 所有模块 `build.gradle.kts` | `minSdk = 26`，导致大量 API 26–33 降级分支、Haze 降级逻辑与旧版返回动画路径 | 全部模块统一升级为 **`minSdk = 34`**，`targetSdk = 36`，`compileSdk = 37`。删除所有 `Build.VERSION.SDK_INT >= 31/33` 的冗余降级分支。 |
| `app/src/main/AndroidManifest.xml` | **缺失** `android:enableOnBackInvokedCallback="true"`，系统无法启用 Android 14+ 原生预测性返回回调 | 在 `<application>` 标签显式添加 `android:enableOnBackInvokedCallback="true"`。 |

---

## 二、九大核心问题根因定位与代码级修复方案

---

### 问题 1：预测性返回动画灾难（直角中心缩放 + 严重卡顿掉帧）

#### 1.1 源码根因定位
1. **`app/src/main/AndroidManifest.xml`**：缺少 `android:enableOnBackInvokedCallback="true"`，导致 Navigation Compose 的预测性返回手势与系统默认返回行为冲突。
2. **`app/src/main/kotlin/com/magnetflow/app/navigation/MagnetFlowNavHost.kt:166, 209`（性能杀手）**：
   - 整个 `NavHost` 被**双层全屏嵌套 `hazeSource`** 包裹：外层 `Box(Modifier.fillMaxSize().hazeSource(sheetHazeState))`（第 166 行）+ 内层 `Box(Modifier.fillMaxSize().hazeSource(navHazeState))`（第 209 行）。
   - 预测性返回手势每拖动 1 像素，Compose 就要在一帧内对整个屏幕执行**两次全屏 GPU GraphicsLayer 离屏录制 + 双重模糊重绘**，在 120Hz 屏幕上必然严重掉帧。
3. **`MagnetFlowNavHost.kt:214-215` 及各子路由**：
   - 路由配置了 `scaleOut` / `fadeOut` 却没有给退场页面做**动态圆角裁切（Rounded Corner Clip）**与平滑视差位移，且缺少成对的 `popEnterTransition` / `popExitTransition`，导致侧滑返回时画面呈现生硬的「纯直角中心缩小」效果。

#### 1.2 V2 根治方案
1. **清单启用**：`AndroidManifest.xml` 添加 `android:enableOnBackInvokedCallback="true"`。
2. **消除双层全屏 `hazeSource` 嵌套**：
   - 合并为**单一 `appHazeState`**，且**仅在底部导航栏可见或当前有弹窗打开时**才激活 `hazeBlur`；在无弹窗的全屏二级页面（详情页、搜索结果页、播放器、图片查看器）中，彻底避免全屏无意义离屏录制。
3. **Android 14+ 原生丝滑预测性返回转场（带系统圆角与视差）**：
   - 在 `NavHost` 中为所有二级页面统一配置空间连续的水平滑入/滑出 + 底层视差转场，并在 `popExitTransition` 中使用 `graphicsLayer` 配合窗口圆角（或系统圆角 `RoundedCornerShape(28.dp)` 渐进过渡）而非中心裸缩：
   ```kotlin
   private val PredictiveEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

   // 二级页面入场：右侧滑入 + 轻微淡入
   enterTransition = {
       slideInHorizontally(tween(260, easing = PredictiveEasing)) { it } + fadeIn(tween(180))
   }
   // 底层页面退让：向左视差位移 25%
   exitTransition = {
       slideOutHorizontally(tween(260, easing = PredictiveEasing)) { -it / 4 } + fadeOut(tween(180))
   }
   // 返回时底层页面恢复
   popEnterTransition = {
       slideInHorizontally(tween(240, easing = PredictiveEasing)) { -it / 4 } + fadeIn(tween(160))
   }
   // 预测性返回：前景页面沿手势方向平滑右滑退场（由 Navigation Compose 2.8+ 自动绑定系统 BackEvent 进度）
   popExitTransition = {
       slideOutHorizontally(tween(240, easing = PredictiveEasing)) { it } + fadeOut(tween(180))
   }
   ```
   - **禁止**在 `popExitTransition` 中使用无圆角裁切的 `scaleOut(targetScale = 0.85f)`；如需缩放效果，必须在 `Modifier.clip(RoundedCornerShape(28.dp))` + `shadowElevation` 之后执行，且缩放幅度不得超过 `0.94f`。
   - 顶层 4 个 Tab（`Home` / `Library` / `Sources` / `Settings`）之间保持轻量 `fadeIn(140ms)` / `fadeOut(120ms)`，不做滑动位移。

---

### 问题 2：液态毛玻璃（Liquid Glass）看起来完全不透明（灰板问题）

#### 2.1 源码根因定位
1. **`core/designsystem/src/main/kotlin/com/magnetflow/core/designsystem/glass/MagnetGlassConfig.kt:90-96`（核心元凶）**：
   ```kotlin
   fun toHazeBlurStyle(spec: MagnetGlassSpec): HazeBlurStyle = HazeBlurStyle {
       blurRadius(spec.blurRadius)
       noiseFactor(spec.noiseFactor)
       backgroundColor(spec.fallbackColor) // ❌ 致命错误：fallbackColor 的 alpha = 0.92f！
       colorEffects(listOf(HazeColorEffect.tint(spec.tintColor))) // ❌ 再叠加 0.66f–0.74f tint！
       fallbackColorEffect(HazeColorEffect.tint(spec.fallbackColor))
   }
   ```
   - 在 **Haze 2.0.0** 中，`backgroundColor(...)` 会在模糊采样**之前/底层**直接填充该颜色；传入 `0.92f` 不透明度的 `fallbackColor` 再叠加 `0.74f` 的 `tintColor`，综合不透明度高达 **`97.9%`**，模糊纹理被彻底糊死成一块死灰板！
2. **`feature/player/src/main/kotlin/com/magnetflow/feature/player/VideoPlayerScreen.kt:349`（横屏选集灰板白字）**：
   - 横屏右侧选集抽屉使用了 `role = GlassRole.SHEET`，在浅色模式下 `tokens.glassSheet` 是浅灰白色（`#F4F4F6`），而抽屉内部文字硬编码为 `Color.White`，导致浅灰底 + 白字完全无法辨认（真机截图 4）。
3. **`VideoPlayerScreen.kt:707`（SurfaceView 无法被模糊采样）**：
   - `VideoSurfaceHost` 使用 `SurfaceView`，其视频帧位于独立 SurfaceFlinger 硬件图层，Compose 的 `RenderEffect`（`hazeSource`）**完全采不到 `SurfaceView` 的画面像素**，导致播放器内所有毛玻璃控件背后只有黑底。

#### 2.2 V2 根治方案
1. **重写 `MagnetGlassConfig.kt`（真正的通透液态毛玻璃参数）**：
   - `backgroundColor(Color.Transparent)`：当 `blurEnabled == true`（Android 14+ 恒为 true）时，**严禁**将高不透明度的 `fallbackColor` 传给 `backgroundColor()`！
   - 降低 `tintAlpha`，让底层色彩与文字轮廓清晰透出，同时通过高光细描边（`0.75.dp` 内高光边框）与轻微噪点（`noiseFactor = 0.04f`）营造 Apple / Android 16 级液态玻璃质感：
     - **`GlassStyle.LIQUID`（液态毛玻璃，默认推荐）**：
       - `GlassRole.BAR`（底栏/顶栏）：`blurRadius = 28.dp`，浅色 `Color(0xFFFFFFFF).copy(alpha = 0.56f)` / 深色 `Color(0xFF141418).copy(alpha = 0.52f)`
       - `GlassRole.SHEET`（常规弹窗/底部抽屉）：`blurRadius = 36.dp`，浅色 `Color(0xFFFAFAFC).copy(alpha = 0.68f)` / 深色 `Color(0xFF18181E).copy(alpha = 0.64f)`
       - `GlassRole.DROPUP`（倍速上拉菜单/悬浮菜单）：`blurRadius = 32.dp`，浅色 `Color(0xFFFCFCFE).copy(alpha = 0.72f)` / 深色 `Color(0xFF16161C).copy(alpha = 0.62f)`
       - `GlassRole.PLAYER_DOCK`（播放器控件与横屏选集抽屉，**强制深色电影玻璃**，不受系统浅色模式干扰）：`blurRadius = 28.dp`，`Color(0xFF101015).copy(alpha = 0.50f)`，边框 `Color.White.copy(alpha = 0.16f)`
     - **`GlassStyle.FROSTED`（柔和磨砂）**：`blurRadius = 18.dp`，上述 alpha 提高 `+0.14f`，`noiseFactor = 0f`。
     - **`GlassStyle.SOLID`（纯净不透明）**：关闭 `hazeBlur`，使用 `tokens.bgSurface` 实色。
2. **修复横屏选集抽屉**：
   - `VideoPlayerScreen.kt:349` 改为 `role = GlassRole.PLAYER_DOCK`（强制深色半透玻璃），文字保持高对比白色系（主文 `Color.White`，副文 `Color.White.copy(0.68f)`）。
3. **视频渲染宿主流切换为 `TextureView`**：
   - `VideoSurfaceHost` 改用 `TextureView`（Media3 使用 `player.setVideoTextureView(textureView)`；libmpv 在 `onSurfaceTextureAvailable` 中 `mpv.attachSurface(Surface(surfaceTexture))`），使播放器所有 `GlassRole.PLAYER_DOCK` 浮层与选集抽屉**真正实时模糊底层播放的视频帧**！

---

### 问题 3：视频播放器灾难级 Bug（无限弹出跳过片头 + 加载重叠 + 播不出来 + 竖屏死黑背景）

#### 3.1 源码根因定位
1. **无限弹出「跳过片头」底部弹窗（`MagnetGlassBottomSheet.kt:23-36` + `MagnetGlassSheetHost.kt:55-62`）**：
   - `MagnetGlassBottomSheet` 使用 `SideEffect { hostState.upsert(MagnetSheetEntry(...)) }`。由于 `MagnetSheetEntry` 是包含两个新鲜 Lambda（`onDismissRequest`, `content`）的 `data class`，且 `VideoPlayerScreen` 因播放进度/缓冲状态高频重组，每次重组都会触发 `SideEffect` 重写 `mutableStateListOf`，进而强制 `MagnetGlassSheetHostOverlay` 全量重组并打断/重放 `AnimatedVisibility`；同时 `MagnetGlassSheetLayer` 外层 `Box(Modifier.fillMaxSize())` 在 `visible = false` 时从未卸载，拦截触摸并引发状态抖动重开！
2. **加载转圈、错误文本与中心播放/±10s 按钮重叠（`VideoPlayerScreen.kt:430-461`，真机截图 2、3）**：
   - 第 430–461 行在显示 `state.isPreparing` 转圈和 `state.errorMessage`（如 `BEP-9 metadata timeout`）时，**无条件渲染了中央的 `Replay10 / Play / Forward10` 按钮行**，导致三个大圆按钮直接盖在转圈和错误字上！
3. **视频完全加载不出来（`BEP-9 metadata timeout`）**：
   - 详见**问题 4**（`JLibtorrentLocalEngine` 零 DHT 节点、零公开 Tracker、无 `.torrent` HTTP 镜像加速、6 秒冷启动必超时）。
4. **竖屏播放页背景硬编码死黑（`VideoPlayerScreen.kt:395`）**：
   - 竖屏根布局硬编码 `.background(Color(0xFF08080A))` 与顶部栏 `.background(Color.Black)`，在浅色模式下极其割裂，且在深色模式下也缺乏氛围层次感。

#### 3.2 V2 根治方案
1. **彻底重构 `MagnetGlassSheetHost`（根治无限弹窗）**：
   - 废弃 `SideEffect { hostState.upsert(data class) }` 模式！改用稳定的状态持有器 `MagnetSheetState`（内部以 `mutableStateOf` 持有 `visible`、`showHandle`、`onDismissRequest`、`content`），`MagnetGlassBottomSheet` 仅在首次挂载时 `DisposableEffect` 注册一次 token，后续通过 `LaunchedEffect(visible)` 同步 `visible`，**绝不在 `SideEffect` 中替换列表元素**。
   - 在 `MagnetGlassSheetLayer` 中，使用 `MutableTransitionState(visible)`：当 `!transitionState.currentState && !transitionState.targetState` 时直接 `return`，彻底销毁遮罩层，不占布局、不拦截任何点击。
   - 弹窗内按钮点击与背景遮罩点击做防抖（`if (!visible) return`），关闭时只置一次 `showSkipIntroSheet = false`。
2. **播放器状态机严格互斥渲染（消除重叠）**：
   - 视频画面区域划分 3 个**严格互斥**的中央覆盖层：
     1. **准备/缓冲态（`state.isPreparing || ps.isBuffering`）**：**隐藏**中央 `Replay10 / Play / Forward10` 按钮！仅居中显示精致毛玻璃加载胶囊（旋转指示器 + 阶段文案，如 `正在连接节点获取视频流…` / `正在缓冲 · 2.4 MB/s`）。
     2. **错误态（`state.errorMessage != null`）**：**隐藏**中央播放控制按钮！居中显示清晰错误卡片（图标 + 简短原因 + **「重试加载」** 主按钮 + **「切换引擎 (Media3/libmpv)」** 次按钮）。
     3. **就绪/播放态**：仅在点击屏幕唤出控制栏时显示 `Replay10 / Play / Forward10`（3 秒无操作自动淡出）。
3. **竖屏播放页：跟随浅色/深色主题 + 视频动态氛围取色（可开关）**：
   - 新增设置项：**`播放器氛围取色`**（`playerDynamicAmbient: Boolean = true`，位于设置页「显示与外观」分组，默认开启）。
   - **取色管线**：视频封面图或首帧雪碧图加载后，通过 `androidx.palette:palette-ktx` 提取 `dominantSwatch` / `vibrantSwatch` / `mutedSwatch`，计算两套完全不同的氛围色板：
     - **浅色模式（Light）**：以 `tokens.bgCanvas` 为基底，顶部及视频区域下方叠加**低饱和、高明度**的柔和氛围光晕渐变（如 `extractedColor.copy(alpha = 0.16f)` 渐隐至 `tokens.bgCanvas`），播放列表、操作胶囊、文字全部使用浅色主题高对比语义色（`inkPrimary` / `bgSurface`），**不再是一片死黑**！
     - **深色模式（Dark）**：以 `#0B0B0F` 为基底，叠加**低明度、中饱和**的影院级氛围柔光（`extractedColor.darken(0.72f).copy(alpha = 0.34f)` 渐隐至 `#0B0B0F`），高级感拉满。
     - **关闭氛围取色时**：纯净跟随当前浅色/深色主题的 `tokens.bgCanvas` 与 `tokens.bgSurface`（仅 16:9 视频画面框本身保持 `#000000` 黑边以防漏光）。

---

### 问题 4：剪贴板磁力解析慢 + 详情页「全部 0 / 没有匹配的文件」（真机截图 5）

#### 4.1 源码根因定位
1. **`core/torrent/src/main/kotlin/com/magnetflow/core/torrent/JLibtorrentLocalEngine.kt`**：
   - `SessionManager()` 启动时**没有配置任何 DHT Bootstrap 路由节点**（`dht_bootstrap_nodes` 为空）！手机冷启动根本连不上 DHT 网络！
   - 从剪贴板复制的裸磁力链接（仅 `magnet:?xt=urn:btih:...`）**没有注入公开 Tracker 列表**，只能干等 DHT 慢慢爬节点。
   - `BEP9_TIMEOUT_MS = 6_000L`（仅 6 秒），冷启动 DHT 建表通常需要 8–15 秒，必然 100% 超时。
2. **`core/metadata/src/main/kotlin/com/magnetflow/core/metadata/MetadataOrchestrator.kt` + `MetadataProviders.kt`**：
   - `WhatsLinkMetadataProvider` 接口只返回 `name`、`size`、`count`（例如 `5`）和 `screenshots`，**不返回 `files` 文件列表（`files = emptyList()`）**。
   - 当 6 秒 BEP-9 超时后，`MetadataOrchestrator` 直接把 `WhatsLink` 的 `previewFallback` 当作最终结果返回，于是详情页顶部显示 `7.01 GB · 5 个文件` 和封面图，但下方文件树拿到的是空列表，直接渲染成 **`全部 0` / `没有匹配的文件`**（真机截图 5）！

#### 4.2 V2 根治方案（三阶段极速元数据管道）
1. **Stage 0（App 启动后台预热 DHT）**：
   - 在 `Application.onCreate()` 异步启动 `TorrentEngine` 会话，写入完整 `SettingsPack`：
     - `dht_bootstrap_nodes`: `router.bittorrent.com:6881,router.utorrent.com:6881,dht.transmissionbt.com:6881,dht.aelitis.com:6881`
     - `enable_dht = true`, `enable_lsd = true`, `enable_natpmp = true`, `enable_upnp = true`
   - 内置 15+ 高可用公开 UDP/HTTP Tracker（如 `udp://tracker.opentrackr.org:1337/announce`, `udp://open.stealth.si:80/announce`, `udp://tracker.torrent.eu.org:451/announce`, `udp://exodus.desync.com:6969/announce` 等），解析任何裸磁力时自动追加 `&tr=...`。
2. **Stage 1.5（新增 HTTP `.torrent` 缓存镜像极速通道，0.3–1.2 秒出文件树！）**：
   - 与 WhatsLink 和 BEP-9 **并发竞速**请求公开 `.torrent` 缓存站（支持 Bencode 本地解析直接还原完整 `TorrentFileEntry` 文件树）：
     1. `https://itorrents.org/torrent/${INFO_HASH_UPPER}.torrent`
     2. `https://btcache.me/torrent/${INFO_HASH_UPPER}`
     3. `https://torrage.info/torrent.php?h=${INFO_HASH_UPPER}`
   - 任意一个返回有效 Bencode `.torrent` 文件（`TorrentInfo(bytes)`），**1 秒内即直接解出 100% 完整文件列表、精确文件大小与目录树**，彻底告别死等 DHT！
3. **Stage 2（BEP-9 延长与流式更新）**：
   - BEP-9 超时提升至 `25_000L`（25 秒），且采用 **`Flow<MetadataState>` 渐进发射**：
     - 0.5 秒：先展示 WhatsLink 返回的标题、总大小、预览图；此时若 `files.isEmpty()` 且 `fileCount > 0`，文件树区域显示**「正在从种子节点获取 5 个文件列表…」加载态 + 节点连接数**，**绝不**显示 `全部 0 / 没有匹配的文件`！
     - 1–10 秒：HTTP `.torrent` 镜像或 BEP-9 任一成功，立刻热更新完整文件树并写入 Room 本地缓存（下次打开 0ms 秒开）。
     - 若 25 秒后仍未获取到文件列表：展示友好提示「暂未连接到做种节点，无法读取文件列表」+ **「重新获取」** 按钮，同时仍保留「复制磁力 / 外部打开」可用。

---

### 问题 5：搜索引擎能力差（远不如 `Magnet-Robot`）+ 缺少实时进度、失败区分与单源搜索记录

#### 5.1 源码根因定位
1. **`core/search/src/main/kotlin/com/magnetflow/core/search/XPathRuleParser.kt:66`（解析逻辑致命 Bug）**：
   - `sources_v2.json` 中有 7 条规则在列表子项内写了**绝对路径 XPath**（以 `//` 开头，如 `src_10009` 的 `//div[@class='ssbox']//h3`、`src_10018` 的 `//li[@class='media'][1]...`、`src_10025` 的 `//dd[@class='info']/span[3]`）。在 JsoupXpath 中，`node.selOne("//...")` 会从**整篇文档根节点**重新查找，导致所有结果都错抓成第一条或解析失败！
2. **`sources_v2.json` 与 `MultiSourceSearchEngine.kt` 请求头/域名问题**：
   - `src_10001`（SOBT）配置为 `POST` 但 `body = null`，且所有旧 `Magnet-Robot` 源在 `headers` 中硬编码了旧域名 `Host` / `Origin` / `Referer`；一旦切换镜像域名或重定向，OkHttp 带着错误的 `Host` 头请求直接返回 `HTTP 400 / 403 / 421`！
   - `MultiSourceSearchEngine.kt:76` 仅尝试 `take(2)` 个镜像且无动态替换 `Host`/`Referer`；此外部分老域名已失效，而 V1 默认把 45/46 个源（含 14 个需代理源）全部开启并并发请求，导致大量死源/需代理源占满并发槽位（`maxConcurrency`），真正能搜出结果的快源反而被排队拖死！
3. **搜索结果页信息盲区**：
   - 没有顶部实时搜索进度条（`已完成 12 / 18 个源 · 找到 86 条`）。
   - 没有区分「**搜索无结果 (0条)**」vs「**请求超时**」vs「**网络/解析异常**」vs「**需 Cloudflare 验证**」。
   - 在搜索结果页切换到某个超时/异常数据源 Tab 时，**无法一键关闭该源**。
   - 缺少**单数据源搜索记录**（历史搜过什么词、耗时多少 ms、返回多少条、成功/超时状态）。

#### 5.2 V2 根治方案
1. **修复解析器与请求器**：
   - `XPathRuleParser.kt:63`：对所有 item 内相对查询做自动归一化：若 `xpath.startsWith("//")` 则自动补点为 `".$xpath"`，同时兼容 `text()` 与 `@href` 提取；对 `Magnet-Robot` 风格列表页增加**兜底正则提取**（当 XPath 未命中 `magnet` 字段但 HTML 节点内含 40 位 infoHash / `magnet:?xt=` 时自动提取）。
   - `HttpFetcher` / `MultiSourceSearchEngine.kt`：**自动剥离 `sources_v2.json` 中硬编码的 `Host` 头**（交由 OkHttp 按实际请求 URL 自动生成），并动态将 `Origin`/`Referer` 替换为当前 `activeMirror`！对于 `POST` 源（如 `src_10001`），若模板 URL 已包含 `[keyword]` 则自动降级为 `GET` 或按配置发送正确 `FormBody`。
   - **并发调度优化**：按用户自定义排序优先级（`sortOrder`）与历史测速结果优先调度高可用源；将默认并发度提升至 `8`，单源超时默认设为 `8_000ms`（避免慢源拖死进度条）。
2. **数据源清洗与扩充（`sources_v2.json` V3）**：
   - 完整核对 `site-1.0.0-extracted.json`（`Magnet-Robot` 27 源）每一条的 URL 模板、编码与 XPath，修正全部 7 处绝对路径 XPath 与失效域名，为高可用源补充最新备用镜像，并将国际高质量直连/代理 API 源（`Torrents-CSV`, `ThePirateBay API`, `YTS`, `EZTV`, `Bangumi.moe`, `Mikan`, `ACG.RIP`, `Nyaa.si`, `BT4G`, `BTDigg`, `Knaben`, `BitSearch`, `SolidTorrents`, `1337x` 等）按实测可用性分层标注。
3. **搜索结果页全面升级（详见 V9 原型）**：
   - **顶部实时进度条**：搜索进行中在来源 Tab 下方显示 2dp 细进度条 + 精简状态行（`搜索中 14/22 · 已找到 94 条 · 3 个异常`），完成后平滑收起为统计摘要。
   - **来源 Tab 状态可视化**：每个数据源 Tab 带紧凑状态角标：
     - 加载中：微型旋转圈
     - 有结果：结果数（如 `BT4G 24`）
     - 无结果：淡灰 `0`
     - 超时 / 异常：玫瑰红圆点 / 感叹号
     - 需验证：琥珀色盾牌
   - **异常/超时态操作卡（支持一键关闭源）**：切到超时/异常源 Tab 时，明确展示原因（如「连接超时（8000ms）— 可能是域名失效或需代理」），并提供两个直接操作按钮：**「重试此源」** 与 **「关闭此源」**（点击后直接将 `SearchSourceEntity.enabled = false` 并弹出可撤销 Toast）。
   - **单数据源搜索历史（Room 新增 `SourceSearchLogEntity`）**：
     - 表结构：`id, sourceId, sourceName, query, status, resultCount, latencyMs, timestamp`（每个源保留最近 20 条）。
     - 在搜索结果页的来源栏右侧（或长按/点击来源 Tab 详情按钮）及搜索源管理页点击任意源，可展开该源的**「搜索记录」毛玻璃抽屉**：展示最近每次搜索的关键词、耗时（色标）、结果数与状态，点击历史词可直接重搜。

---

### 问题 6：搜索源管理页 UI 重构 + 实时测速 + 拖拽排序 + 自动排序 + 一键关闭超时源

#### 6.1 源码根因定位
- `SourcesScreen.kt` 顶部堆砌了两行丑陋的圆角灰胶囊（第一行筛选 + 第二行 `仅开国内直连`/`全部开启`），视觉层级混乱。
- `SourcesViewModel.kt` 的 `pingAllSources()` 仅有一个布尔值 `isTesting`，既无单个源的测速中状态（`pingingIds`），也无进度（`pingCompleted / pingTotal`），更荒谬的是把 HTTP `400..499` 也判成了 `SourceStatus.OK`！
- 列表中「需代理」「去验证」全是完全一样的扁平灰椭圆，`1195ms` 和 `超时` 只是无区分度的浅灰小字。
- `SearchSourceEntity` 缺少可手动调整的 `sortOrder` 排序字段，不支持拖拽调整顺序，也未把排序顺序同步到搜索结果页 Tab 与搜索调度优先级。

#### 6.2 V2 根治方案（严格对齐 V9 原型）
1. **顶部重构（干净克制，告别两行杂乱胶囊）**：
   - 标题行：`搜索源` + 副标题统计（`已启用 18 / 46 · 直连 12 · 需代理 6`）；右侧仅保留 **「测速」** 与 **「导入」** 两个主按钮。
   - **单行控制栏**：左侧为紧凑分段/滑动筛选（`全部` / `直连` / `代理` / `已启用`），右侧为一个干净的 **「排序与批量管理」图标按钮（`⋮` / 排序图标）**，点击弹出液态毛玻璃菜单，收口所有二级动作：
     - **按测速延迟自动排序**（快源置顶，超时沉底）
     - **一键关闭超时/异常源**（显示具体数量，如 `关闭 9 个超时源`）
     - **仅启用国内直连源**
     - **全部开启**
2. **实时测速体验升级**：
   - `SourcesUiState` 新增 `pingingIds: Set<String>`、`pingCompleted: Int`、`pingTotal: Int`。
   - 测速开始时，列表顶部平滑展开细进度条（`测速中 16 / 46 · 可用 12 · 超时 4`），可随时点击「停止」。
   - **每个正在测速的源行内**显示微型旋转加载圈（`14.dp CircularProgressIndicator`）；测速完成后立刻以**语义色标徽章**展示延迟（严格区分信息层级）：
     - **`< 500ms`（极快）**：翡翠绿圆点 + 浅绿微透底徽章（如 `● 218ms`）
     - **`500–1500ms`（正常）**：琥珀黄圆点 + 浅琥珀微透底徽章（如 `● 890ms`）
     - **`> 1500ms`（较慢）**：暖橙色圆点 + 浅橙微透底徽章（如 `● 2.1s`）
     - **`超时 / 异常`**：玫瑰红圆点 + 浅红微透底徽章（如 `● 超时` / `● 不可达`）
     - **`需验证 (CF)`**：独立琥珀描边可点击小按钮 `验证 ↗`（与普通属性标签在形状与边框上明确区隔）
   - 区域标识（`直连` / `代理`）降噪为**精致小字微边框标签**（`4dp` 圆角小标，不再使用笨重的大椭圆），与高优先级的延迟色标形成清晰主次层级。
   - 修正 HTTP 判定：仅 `200..399` 视为 `OK`，`403/503` 且命中 CF 特征视为 `CF_BLOCKED`，其余 `4xx/5xx` 视为 `ERROR`。
3. **拖拽手动排序 & 全局优先级联动**：
   - Room `SearchSourceEntity` 新增 `sortOrder: Int`（默认按内置优先级初始化），`SearchSourceDao` 新增 `@Transaction suspend fun updateSortOrders(orderedIds: List<String>)`。
   - `SourcesScreen` 列表每行左侧（或右侧开关旁）提供细腻的**六点拖拽手柄（`Icons.Rounded.DragHandle`）**，接入 `sh.calvin.reorderable:reorderable`（或原生 `LazyColumn` 长按/手柄拖拽），拖动时当前行轻微浮起缩放（`1.02f`）+ 震动反馈，松手持久化 `sortOrder`。
   - **全局联动**：`MultiSourceSearchEngine` 的调度顺序、`SearchResultsScreen` 的数据源 Tab 排列顺序，全部严格按 `ORDER BY sortOrder ASC` 读取！

---

### 问题 7：支持左右滑动切换 Tab（片库 + 搜索结果页）

#### 7.1 源码根因定位
- `LibraryScreen.kt:72` 仅用 `var activeTab by remember { mutableIntStateOf(...) }` 切换 `when (activeTab)`，不支持手指左右滑动。
- `SearchResultsScreen.kt` 同样仅用 `selectedSourceId` 切换单列表，无法在数据源 Tab 之间左右滑动。

#### 7.2 V2 根治方案
- **片库页（`LibraryScreen.kt`）**：使用 Compose Foundation 原生 **`HorizontalPager(state = rememberPagerState(initialPage = initialTab, pageCount = { 3 }))`**，将顶部 3 段胶囊指示器与 `pagerState.currentPage` + `pagerState.currentPageOffsetFraction` **实时联动**（滑动时白色高亮胶囊丝滑跟手平移），点击胶囊则 `scope.launch { pagerState.animateScrollToPage(idx) }`。
- **搜索结果页（`SearchResultsScreen.kt`）**：将来源 Tab 栏（`全部` + 各启用数据源按 `sortOrder` 排列）与 **`HorizontalPager`** 双向绑定，左右滑动切换数据源时顶部 `LazyRow` 来源栏自动 `animateScrollToItem` 居中对齐当前 Tab，且每页独立保持滚动位置（`rememberLazyListState` 按 `sourceId` 缓存）。

---

### 问题 8：图片查看器黑屏 + 零加载进度/失败反馈

#### 8.1 源码根因定位
- `ImageViewerScreen.kt` 中的主图 `ZoomableAsyncImage` 和底部胶片缩略图 `AsyncImage` 没有任何 `Loading` / `Error` 状态渲染，网络慢或失败时透明占位直接透出纯黑背景。
- `ImageViewerViewModel.kt` 仅读取 `meta?.previewUrls`（WhatsLink 截图），完全未接入种子内的真实图片文件（`.jpg`/`.png`/`.webp` 通过 `LocalHttpStreamServer` 输出）。

#### 8.2 V2 根治方案
- **主图加载态与失败重试**：改用 Coil 3 `SubcomposeAsyncImage`（或监听 `AsyncImagePainter.State`）：
  - `Loading`：居中显示毛玻璃圆环加载器 + 动态提示文案（如 `加载图片中…` / 若走本地流则显示缓冲进度百分比）。
  - `Error`：居中显示破图图标 + 具体原因（超时/404）+ **「点击重试」** 胶囊按钮（递增 `retryKey` 重新触发 Coil 请求）。
- **底部胶片缩略图占位**：每个缩略图格使用 `Color.White.copy(alpha = 0.08f)` 柔和骨架底色 + 微型加载状态，避免黑洞一片。
- **双数据源支持**：`ImageViewerViewModel` 根据入口参数同时支持：(1) 种子内真实图片文件（通过 `LocalHttpStreamServer` 本地流 URL，支持 `fileIndex` 定位）；(2) 详情页预览截图（`previewUrls`）。
- **动态取色背景平滑过渡**：切换图片时使用 `animateColorAsState(tween(320ms))` 平滑渐变背景光晕，杜绝生硬闪烁。

---

## 三、V2 验收检查清单（Antigravity 提交前必须逐项自验）

1. **SDK 与返回动画**：`minSdk = 34`，`AndroidManifest.xml` 已开启 `enableOnBackInvokedCallback="true"`，侧滑返回丝滑跟手、无直角中心缩放、无掉帧。
2. **液态毛玻璃**：`MagnetGlassConfig` 中 `backgroundColor(Color.Transparent)`，底栏、弹窗、倍速菜单、横屏选集抽屉均能肉眼清晰看到底层模糊透色；横屏选集抽屉在浅色模式下仍为深色玻璃 + 清晰白字。
3. **播放器**：切换 `TextureView`；加载/错误时隐藏中央播放控制按钮；彻底无「跳过片头」无限弹窗；竖屏跟随浅色/深色主题并支持动态氛围取色（设置页可开关）。
4. **磁力解析与详情页**：预热 DHT + 公开 Tracker + HTTP `.torrent` 镜像极速通道，剪贴板磁力 1–3 秒内出完整文件树，不再出现「5 个文件 / 全部 0」。
5. **搜索引擎**：修复 7 处绝对路径 XPath 与硬编码 `Host` 头，搜索结果页具备实时进度条、状态区分、超时一键关闭源、单源搜索记录抽屉、左右滑动切源。
6. **搜索源管理**：单行筛选 + 排序/批量菜单、实时测速进度与行内转圈、多级色标延迟徽章、拖拽排序联动搜索优先级、按延迟自动排序、一键关闭超时源。
7. **片库与图片查看器**：片库支持 `HorizontalPager` 左右滑动；图片查看器具备加载态、失败重试与缩略图占位，彻底告别黑屏。


---

## 10. v10 体验与视觉精修增量规范（必须一并落地）

以下 5 项为对照 `MagnetFlow_UI_Prototype_v10.html` 的最新强制视觉与交互红线：

1. **克制的语义色彩与标签体系（禁止高饱和彩虹胶囊）**
   - 搜索源管理页与单源历史记录弹层严禁使用高饱和霓虹色底胶囊（如亮绿/亮紫/亮红填充块）。
   - 网络类型（`直连` / `需代理`）改用轻量无边框次级文字（`11sp`, `inkMuted`）内联展示；延迟/状态改用 **`5.5dp` 语义微圆点 + 等宽数字**（低饱和苹果系克制色：深色 `#30B36B / #D69E2E / #D97736 / #DC5852`，浅色 `#1E874B / #AD7211 / #BA5319 / #C43B35`），保证深浅双模式下均高可读且不刺眼。
   - 禁止在搜索源列表底部或页面内塞入教用户操作的说明性废话文案。

2. **独立「搜索源详情页」(`SourceDetailScreen`)**
   - 在搜索源管理页点击任意搜索源条目，**Push 进入独立的 `source-detail/{sourceId}` 页面**（具备空间连续性的 Push/Pop 转场），而非仅弹半屏 Sheet。
   - 详情页单层清晰呈现：
     - 顶栏：返回按钮、源名称、域名、右侧启用开关。
     - 连通性摘要卡：当前连通状态与延迟、`立即测速`（页内无闪烁原地刷新）、`去验证 ↗`（若为 CF 源），下方 3 列等宽数据条（`平均耗时` / `历史命中` / `成功率`，细线分隔，零卡片套卡片）。
     - 基本信息区：网络类型、当前优先级位次、来源类型。
     - 历史搜索记录列表：展示关键词、时间、耗时、结果数或明确状态（`无结果` / `超时` / `待验证`），点击任意记录可直接发起重新搜索。
   - 搜索结果页仍保留单源历史记录弹层（采用同一套克制语义色与高对比排版），并提供「查看源详情」直达 `SourceDetailScreen`。

3. **测速与并发搜索「零闪烁」原地增量刷新**
   - 测速与搜索过程中，**严禁**每完成一个源就触发整页重组闪烁或列表 key 重置；必须仅对单行状态字段（`StateFlow` 细粒度切片或 `LazyColumn` 稳定 `key = { it.id }` + 独立 `Row` 状态）进行原地静默更新，进度条平滑过渡，加载环仅在对应条目上安静旋转并平滑切换为最终延迟值。

4. **搜索结果页 Tab 智能动态排序**
   - 在 `全部` Tab 之后，各搜索源 Tab 不再死板按配置顺序排列，而是按以下 4 级分层动态排序（每层内部仍严格尊重用户在搜索源管理页拖拽设定的优先级顺序）：
     1. **有结果（`count > 0`）** — 置顶最前
     2. **搜索中（`searching`）**
     3. **已连通但无结果（`0 条`）** — 弱化透明度
     4. **超时 / 异常 / 待验证** — 自动沉底至最右侧

5. **空间连续性滑动切页动效**
   - 片库（`收藏 / 下载 / 历史`）分段控制器必须配备跟随 `HorizontalPager` 实时偏移的**滑动胶囊指示器**，左右跟手滑动切换且有自然弹性阻尼。
   - 搜索结果页通过 `HorizontalPager` 支持跟手左右滑动切换源 Tab，点击 Tab 切换时内容区按方向（左/右）平滑位移过渡，符合「从哪里进、从哪里出」的空间连续性哲学。
