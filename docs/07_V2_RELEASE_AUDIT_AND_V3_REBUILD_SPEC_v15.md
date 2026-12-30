# MagnetFlow V2 (`v1.0.0-rc.2`) 深度代码审计与 V3 彻底重构方案 (v15 终版 · 基于 v1.0.0-rc.2 全量重构)

> **审计基准**：`https://github.com/Kkwans/MagnetFlow.git` (`HEAD = f8b6a4a`, `v1.0.0-rc.2`, `minSdk = 34`, Android 14–17)
> **优先级原则**：**搜索可用性与解析成功率、在线播放加载速度永远是第一优先级**；云盘式片库、Fileway 播放器交互、分类设置页与应用内更新是完整产品体验的核心闭环。严格遵守「UI 不好看就是 Bug，动画不优美、体验不自然就是 Bug」。

## 一、P0 致命 Bug 根因定位与精确修复（必须 100% 根治）

### P0-1：点击任意资源进入详情页 100% 闪退

* **根因定位**：

  1. `app/src/main/kotlin/com/magnetflow/app/navigation/MagnetFlowRoutes.kt:27` 定义了 `data class MagnetDetailRoute(val infoHash: String, val magnetUri: String)`，把长达 400+ 字符、包含 `?`、`&`、`=`、`%2F`、`%3A`、`+` 和中文 URL 编码的完整 `magnetUri` 作为 **必选 Path 路径参数** 传入 `navController.navigate(...)`。在 AndroidX Navigation 2.10 的 `NavDeepLink` URI 匹配中，路径段中的特殊/双编码字符会导致 `IllegalArgumentException: Navigation destination that matches request ... cannot be found` 直接闪退。

  2. `MagnetDetailViewModel.load()` 与 `MetadataOrchestrator.resolveProgressive()` 缺少外层 `CoroutineExceptionHandler` 防护。

* **精确修复方案**：

  1. **重构路由签名**：将 `MagnetDetailRoute` 改为**只传递 40 位纯十六进制安全字符**：

     ```
     @Serializable
     data class MagnetDetailRoute(val infoHash: String)
     
     
     ```

  2. 新增单例内存缓存 `MagnetNavPayloadStore`（`ConcurrentHashMap<String, MagnetNavPayload>`，保存 `magnetUri`、`title`、`sourceName`、`sizeBytes`、`coverUrl`），跳转前写入、详情页读取；若内存回收则自动用 `InfoHashNormalizer.toMagnetUri(infoHash)` + Room 缓存重建，**彻底杜绝 URL 路径参数崩溃**。

  3. 同步加固 `SearchResultsRoute(val query: String)`：改为 URL-safe Base64 编码或 `queryKey`，确保包含 `/`、`?`、`#`、`%` 的搜索词永不闪退。

  4. 为 `MagnetDetailViewModel` 的所有协程挂上 `CoroutineExceptionHandler`，兜底显示可读错误态与「重试」按钮。

### P0-2：底部导航栏 100% 全透明、文字重叠 + 支持自定义样式

* **根因定位**：

  * `MagnetFlowNavHost.kt:167-170` 将 `Modifier.hazeSource(appHazeState)` 挂在了最外层 `Row` 上，而 `MagnetBottomNavBar` 位于该 `Row` **内部**。Haze 2.0 禁止 `hazeEffect` 作为其自身 `hazeSource` 的子节点（自引用会被静默跳过）；叠加 `backgroundColor(Color.Transparent)` 导致底部栏完全透明。

* **精确修复 + 双形态自定义**：

  1. **解除 Haze 自引用**：将 `Modifier.hazeSource(appHazeState)` **仅挂在包裹 `NavHost` 的 `Box` 上**，`MagnetBottomNavBar` 放在外部作为**同级兄弟节点（Sibling）**。

  2. **支持两种导航栏形态（`AppPreferences.navBarStyle`）**：

     * **`FLOATING_PILL`（默认：独立悬浮液态玻璃药丸 Dock）**：左右水平边距 `20.dp`，底部距导航手势条 `10.dp`，高度 `62.dp`，`CircleShape`，调用 `MagnetGlassSurface(role = GlassRole.BAR, shape = CircleShape, hazeState = appHazeState)`，叠加顶部 `0.5dp` 高光边缘描边与柔和环境投影（`shadowElevation = 12.dp`），选中项使用弹簧滑动胶囊底托。

     * **`CLASSIC_BAR`（可选：传统底部一体导航栏）**：贴底全宽、顶部 `0.5dp` 细线分割、通透毛玻璃背景，适配习惯传统底栏的用户。

     * 列表底部安全留白：所有顶层列表 `contentPadding.bottom` 根据当前模式动态适配（悬浮模式 `108.dp`，一体模式 `88.dp`）。

### P0-3：预测性返回动画“居中缩放 + 直角边框” + 新增开关

* **根因定位**：`AndroidManifest.xml:14` 开启了 `enableOnBackInvokedCallback="true"`，但二级页面仅配置简单平移动画，无圆角遮罩与视差层级，且缺少开关。

* **精确修复方案**：

  1. 在 `AppPreferences` 与 `设置 → 导航与手势` 新增 **「预测性返回手势动画」** 开关（`predictiveBackEnabled: Boolean = true`）。

  2. 统一所有二级页面为 **空间连续性横向跟手过渡**：

     * `enterTransition`：`slideInHorizontally(tween(280, FastOutSlowInEasing)) { it }`

     * `exitTransition`：`slideOutHorizontally(tween(280, FastOutSlowInEasing)) { -(it * 0.25f).toInt() }`

     * `popEnterTransition`：`slideInHorizontally(tween(260, FastOutSlowInEasing)) { -(it * 0.25f).toInt() }`

     * `popExitTransition`：`slideOutHorizontally(tween(260, FastOutSlowInEasing)) { it }`

     * 开启预测性返回时，仅在手势进行期间给离场页面容器添加平滑圆角（`RoundedCornerShape(28.dp)`）与左侧 12dp 柔和边缘阴影，**严禁任何 `scaleOut` 居中缩小动画**；关闭开关后回退到极速 180ms 横向滑动。

### P0-4：全局搜索框聚焦样式修复（消灭丑陋的直角内边框）

* **精确修复方案**：所有搜索框、筛选输入框统一使用 `BasicTextField`（禁止使用自带矩形指示器的 `TextField` / `OutlinedTextField`），内部输入框本身**零边框、零聚焦框、透明背景**。仅在最外层 `CircleShape`（全圆角药丸）容器上通过 `onFocusChanged` 切换极克制的 `1.dp` 柔和描边（`outline.copy(alpha = 0.45f)`），保持内外圆角 100% 一致。

## 二、搜索引擎、解析器与结果页深度修复（第一优先级）

### 2.1 修复现有代码中的 5 类硬伤

1. **URL 编码区分 Path 与 Query（修复大量直连源搜索 404）**：

   * `UrlTemplateBuilder.kt:19` 区分 `[keyword]` 位于 `?` 之前（Path 段）还是之后（Query 参数）：Path 段强制使用 RFC 3986 编码（`URLEncoder.encode(...).replace("+", "%20")`），Query 段保留标准编码。

2. **补齐完整浏览器指纹头与域名镜像自动降级**：

   * 请求头统一携带真实移动端 Chrome `User-Agent`、`Accept-Language: zh-CN,zh;q=0.9,en;q=0.8` 与对应站点的 `Referer`。

   * 为每个源支持 `mirrorDomains: List<String>`，主域名超时或 403/404 时自动尝试下一个镜像域名。

3. **修复错误规则 & 建立启动/导入自检机制 + 详情页磁力二次提取兜底**：

   * 清理 `sources_v2.json` 中缺失 `[keyword]` 占位符的错误模板（如原 `src_intl_eztv`）、错误 XPath（如原 `src_10026` 误匹配分类链接 `Porn > Other`）以及死链规则。

   * **新增 `SourceRuleValidator`**：加载/导入规则前强制校验：① `searchUrlTemplate` 必须包含 `[keyword]`；② XPath/CSS 可编译；③ 解析结果强制过滤掉无有效 `infoHash` 且无有效 `detailUrl` 的垃圾节点。

   * 当列表页仅提供 `detailUrl` 而无 `magnet:` 链接时，按需请求详情页并用通用正则 `magnet:\?xt=urn:btih:[a-zA-Z0-9]{32,40}` 二次提取并缓存。

4. **测速逻辑升级（区分首页连通 vs 搜索接口可用）**：

   * `SourcesViewModel.pingOneInternal` 改为对 `UrlTemplateBuilder.buildSearchUrl(source, keyword = "test", pageIndex = 0)` 发起轻量 GET（5s 超时），仅返回 `200..299` 且未触发拦截页时记为 `OK`。

5. **Cookie 持久化与验证流程闭环**：

   * `DynamicCookieJar` 持久化保存各域名 Cookie 与 User-Agent，重启不丢失；内置 WebView 验证页监听 `onPageFinished`，自动 `CookieManager.getInstance().flush()`；`SourceDetailScreen.kt` 当 `source.status == SourceStatus.CF_BLOCKED` 时在「立即测速」左侧并排显示 **「去验证」** 按钮。

### 2.2 搜索结果页「防跳动流式追加」与「瀑布流自动分页」

1. **彻底解决「全部」Tab 列表上跳**：首次渲染有效结果后锁定已浏览区段顺序；晚到达的结果按 `infoHash` 去重后追加至列表末尾，顶部显示轻浮药丸 `新到达 N 条结果 · 重新排序`，由用户点击或切换排序时再重排；`LazyColumn` 使用稳定唯一 `key`。

2. **瀑布流无限滚动分页（Page 1 / 2 / 3...）**：`SearchResultsViewModel` 按 `sourceId` 维护 `pageBySource` / `hasMoreBySource` / `loadingMoreBySource`，滚动距底部 ≤ 5 条时自动触发 `loadNextPage(sourceId)` 并去重追加。

## 三、搜索源管理页 UI 与交互重构

1. **表头瘦身 & 数量整合进筛选胶囊**：删除 `SourcesScreen.kt:154-159` 多行统计副标题，将等宽数字整合进胶囊：`全部 46`、`国内直连 32`、`需代理 14`、`已启用 28`。

2. **真正可用的拖拽排序 + 一键置顶**：废除单个 `item { Column }` 写法，改用真正 `LazyColumn` `items(..., key = { it.id })`，排序模式下支持跟手拖拽位移（`graphicsLayer` + 触觉反馈）与右侧 **「置顶」按钮（`Icons.Rounded.VerticalAlignTop`）**，松手持久化 `sortOrder`。

3. **「测速后按延迟自动排序（仅展示）」开关（默认开启）**：在 `AppPreferences` 新增 `autoSortSourcesByLatencyDisplay: Boolean = true`。开启时仅影响列表展示顺序，**绝不覆写数据库 `sortOrder`**，搜索执行优先级与结果页 Tab 顺序始终遵循用户手动排序。

## 四、片库彻底重构：迅雷云盘式层级文件夹与真实文件列表（VFS）

* **技术可行性结论**：**100% 可实现，无需退化为书签式收藏**。磁力资源的本质是 `infoHash` + `fileIndex`（种子内文件索引）+ 元数据文件树。我们在本地 Room v4 构建轻量级 **虚拟文件系统（Virtual File System, `VfsNodeEntity`）**：保存磁力时，将种子内的**真实有效文件列表**（视频、图片、字幕及原目录结构）直接展开写入用户选定的文件夹下，每个文件节点绑定 `(infoHash, magnetUri, fileIndex, fileSize, duration, mimeKind)`。用户在片库中操作完全等同于迅雷云盘，**点击视频文件直接起播、点击图片直接进看图器**，不再绕回磁力详情页。

### 4.1 交互与 UI 规范（对齐 v13 原型）

1. **片库 3 个顶层 Tab**：**`云盘` · `下载` · `历史`**（彻底移除「收藏」与顶部目录筛选胶囊）。

2. **云盘式面包屑与层级浏览**：

   * 顶部左侧显示可点击面包屑路径（如 `全部文件 › 4K 影视 › Interstellar.2014...`），点击任意层级瞬间回退；右侧提供 **`+ 新建`** 按钮，在当前目录创建新文件夹。

   * 列表采用文件夹优先、文件在后的清晰排序，**支持与详情页一致的多排版布局切换**：`缩略图列表`（默认 **中图**，支持小/中/大切换）、`双列网格`、`紧凑列表`。非视频/非图片文件与文件夹在缩略图/网格模式下统一使用相同尺寸的圆角预览槽位（图标 + 格式角标），保证左缘绝对齐整。

3. **完整文件管理能力（点击右侧 `···` 打开操作面板）**：

   * **重命名**：修改任意文件夹或文件的展示名称（不影响底层 `infoHash` 与 `fileIndex`）。

   * **移动到其他文件夹**：弹出目录选择器，支持跨层级自由移动文件夹或单个文件（内置循环父目录防呆校验）。

   * **删除**：删除单个文件或递归删除整个文件夹及子项。

4. **保存入口闭环**：在磁力详情页点击「保存」时，弹出云盘目录选择器（支持选定已有目录或现场新建目录），确认后将该磁力下的**全部有效文件**直接写入目标文件夹（可自动包裹为同名子文件夹或直接平铺）。

### 4.2 Room v4 `VfsNodeEntity` Schema（预留 NAS / Tailscale 云同步字段）

```
@Entity(
    tableName = "vfs_nodes",
    indices = [Index("parentId"), Index("infoHash")]
)
data class VfsNodeEntity(
    @PrimaryKey val id: String,
    val parentId: String,                 // "root" 表示根目录
    val nodeType: String,                 // "FOLDER" | "FILE"
    val name: String,                     // 用户可自由重命名
    val mediaKind: String? = null,        // "VIDEO" | "IMAGE" | "SUBTITLE" | "OTHER"
    val infoHash: String? = null,         // 文件节点关联的磁力 InfoHash
    val magnetUri: String? = null,        // 完整磁力链（含 Tracker）
    val fileIndex: Int? = null,           // 种子内部精确文件索引，用于直连流式播放
    val sizeBytes: Long = 0L,
    val durationSec: Int = 0,
    val coverUrl: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val remoteId: String? = null,         // 预留 V2 NAS/Tailscale 同步远端 ID
    val syncStatus: String = "LOCAL"      // LOCAL | SYNCED | DIRTY
)


```

## 五、详情页文件树、全局剪贴板与 Fileway 级播放器体验

### 5.1 详情页主按钮重构 + 文件列表统一槽位与「目录模式 / 排版布局」解耦

* **主操作区重构**：详情页顶部双按钮为 **`复制磁力`** 与 **`保存到云盘`**（高频核心操作）；低频的 **`选择文件下载`** 移入右上角 **`更多`（`···`）** 菜单。

* **默认中图 & 全类型统一槽位**：文件列表默认使用 **`缩略图列表（中图 72×48dp）`**。在缩略图与网格模式下，**字幕、压缩包、文档等非媒体文件必须放入与视频缩略图完全等宽等高的圆角预览槽位**（居中图标 + 格式标签如 `ASS`/`ZIP`），严禁退化为小图标导致列表左缘错位突兀。

* **目录模式与文件排版彻底解耦（可自由组合）**：工具栏提供两个独立开关——① **目录浏览模式**（`展开折叠列表` vs `文件夹目录层级`\[带面包屑可逐级进入\]）；② **文件排版布局**（`缩略图列表 [小/中/大]` / `双列网格` / `紧凑列表`），两者正交组合，均记忆在 `AppPreferences`。

### 5.2 全局剪贴板磁力链接自动识别（严格防自触发）

* 在 `MainActivity.onWindowFocusChanged(hasFocus = true)` 读取系统剪贴板，识别磁力链或 40 位 Hash（去重），弹出底部液态玻璃轻弹窗，提供 **「保存到云盘」** 与 **「在线查看」**。

* **防自触发硬要求**：用户在 MagnetFlow 软件内部点击「复制磁力」时，必须立即调用 `ClipboardMonitor.recordInternalCopy(infoHash)` 写入已处理记录，**严禁软件内复制触发自己的剪贴板识别弹窗**。

### 5.3 在线播放提速、Fileway 极简底栏、二级字幕与全屏液态玻璃抽屉

1. **本地 `JLibtorrentLocalEngine` 在线流媒体提速（核心）**：

   * 内置 `DEFAULT_TRACKERS` 扩充至 20+ 个国内外高可用 UDP/HTTP/WSS 公共 Tracker（支持自定义订阅 URL）。

   * `SettingsPack` 并发调优：`connections_limit = 300`、`active_downloads = 4`、`announce_to_all_trackers = true`、`announce_to_all_tiers = true`、`enable_dht = true`、`enable_lsd = true`、`enable_upnp = true`、`enable_natpmp = true`。

   * **滑动窗口分片调度**：在线播放优先拉取头部 2% 与尾部 1%（加速 MP4 MOOV / MKV Cues 起播），收到任意 HTTP Range 请求时将 `[currentPiece .. currentPiece + 32MB]` 设为 `Priority.SEVEN` 并调用 `setPieceDeadline`。

2. **彻底移除「跳过片头」功能**：从所有屏幕、ViewModel 与偏好项中完全删除。

3. **Fileway 风格极简控制与全手势操作**：

   * **中央区域**：仅保留单个干净的「播放 / 暂停」毛玻璃按钮（**移除左右 ±10s 按钮**）；缓冲/错误态隐藏播放按钮，零重叠。

   * **全屏底部控制栏（Fileway 布局）**：

     * **左侧**：最左端为 **`播放 / 暂停` 图标按钮**，紧跟**纯图标** `上一集`（`SkipPrevious`）与 `下一集`（`SkipNext`）按钮（**不显示文字**）。

     * **右侧**：依次为 **`字幕`**、**`音轨`**、**`倍速`**、**`设置`（齿轮图标）**、**`退出全屏`**。

   * **全屏统一深色液态玻璃侧边抽屉（`player-glass-drawer`）**：全屏模式下点击 **`选集`**、**`字幕`**、**`音轨`**、**`倍速`**、**`设置`** 任意一项，均统一从右侧滑出深色液态玻璃圆角抽屉（**严禁点击字幕盲切循环**）。

   * **锁屏与控栏自动隐藏**：

     * 锁屏后立即隐藏全部控栏，且**彻底移除底部「已锁定屏幕」提示条**；锁屏按钮本身在 `lockHideSec`（默认 `3 秒`，可自定义）后自动淡出，轻点屏幕再次唤出。

     * 未锁屏状态下，无操作 `controlsHideSec`（默认 `5 秒`，可自定义）后自动隐藏全部控栏，轻点屏幕唤出。

   * **全手势交互**：长按快进（默认 `3.0x`，支持自定义）、左侧双击快退 / 右侧双击快进（时长 `doubleTapSec` 默认 `10s`，可自定义）、左侧滑动调亮度、右侧滑动调音量、横向滑动拖拽进度。

4. **「字幕」与「音轨」彻底拆分 + 二级在线字幕搜索**：

   * **音轨面板**：独立轻量级列表，仅展示内封音轨切换。

   * **字幕一级面板**：仅展示**已加载字幕与内封字幕** + `关闭字幕`，底部固定一行简洁次级入口 **`在线搜索字幕 ›`**（不在一级面板堆砌搜索框与来源标签）。

   * **字幕二级面板（在线搜索字幕）**：进入即自动按清洗后的当前视频片名并发检索（OpenSubtitles REST v1 / 伪射手 Assrt v1 / 迅雷 CID 公开哈希接口），支持手动改词与按来源筛选；点击 **「加载」** 下载至 `cacheDir/subtitles/`，通过 `libmpv` `sub-add` 无缝热挂载，同时将该字幕加入一级面板列表并自动选中。

5. **自定义倍速（`0.10x ~ 5.00x`，步进 `0.01x`）**：

   * 倍速面板内置快捷预设采用 **6 档对称 3×2 网格**：**`0.5x`、`0.75x`、`1.0x`、`1.25x`、`1.5x`、`2.0x`**（彻底消除单行缺口不对称）。

   * 下方提供 **自定义微调卡片**：支持 `0.10x ~ 5.00x` 滑动条（步进 `0.01x`）与 3 等宽触感按钮 **`-0.01`** / **`1.0x`** / **`+0.01`**，实时调用 `MPVLib.setPropertyDouble("speed", rate)`。

   * **全屏抽屉按钮质感红线**：倍速预设、微调按钮与播放设置选项均必须配备清晰的半透明液态玻璃胶囊底托（`rgba(255,255,255,0.11)` + `0.75dp` 描边），选中态为高对比白色实心胶囊 + 柔和投影，**严禁纯文本无底托的不可点观感**。

6. **播放器内设置面板（齿轮图标）**：采用分组毛玻璃卡片 + 当前值徽标 + 清晰胶囊选项，无需退出播放器即可调节 `长按快进倍速`、`双击快进/快退时长`、`控栏自动隐藏时间`、`锁屏按钮自动隐藏时间`。

## 六、设置页分类二级重构 + 可视化设计卡片 + 应用内更新根因修复

### 6.1 分类二级页面架构与丰富的个性化配置

废除原平铺长列表，将「设置」首页重构为清爽的 **分类入口列表**，点击进入专属二级页面：

1. **外观与材质**（高质感可视化预览卡片直接平铺；选中态采用柔和微抬升底色 + 细腻双层描边投影 + 右上角实心圆点勾选徽标，**严禁生硬粗黑矩形框**）：

   * **深浅模式**：3 张迷你 UI 预览卡片（`跟随系统` / `浅色` / `深色`），点击即时切换。

   * **主题皮肤**：2×2 四宫格可视化色板卡片（`暗房墨黑` / `松石深蓝` / `陶土暖棕` / `岩灰极简`），直接展开展示，不再折叠进弹层。

   * **玻璃模糊材质**：3 张实时材质样式卡片（`液态玻璃` / `柔和雾面` / `纯色省电`）。

   * **底部导航栏样式**：2 张迷你结构示意图卡片（**`独立悬浮药丸` \[默认\]** vs **`传统底部一体`**），实时生效。

   * 开关项：`动态氛围背景`、`播放器氛围取色`、`减弱动态效果`。

2. **导航与手势**：`预测性返回手势动画`、`片库与结果页左右滑动切换`、`操作微震动触感反馈`。

3. **播放器设置**：`解码模式`、`长按快进倍速`、`双击快进/快退时长`、`控栏自动隐藏时间`、`锁屏按钮自动隐藏`、`自动记忆播放进度`、`切回桌面自动画中画`。

4. **搜索与隐私**：`自动识别剪贴板磁力`、`测速后按延迟自动排序（仅展示）`、`自动隐藏广告文件`、`私密封面模糊`。

5. **存储与下载**：`下载位置`、`流式边播缓存上限`（256MB / 512MB / 1GB / 2GB）、`一键清理本地流缓存`。

6. **检查更新**（独立入口，带版本号与红点徽标）。

### 6.2 `rc.1` / `rc.2` 应用内更新失败深度代码审计与彻底修复

* **源码审计发现的 5 个真实根因**：

  1. **弹层高度硬编码过小**：`SettingsScreen.kt:679` 将更新日志容器写死为 `.height(120.dp)`，导致仅显示 4 行文本，阅读体验极差。

  2. **未接入 Markdown 渲染**：`SettingsScreen.kt:685` 直接用普通 `Text(sel.releaseNotes)` 渲染原文，导致界面裸露 `## MagnetFlow v1.0.0-rc.2` 源码符号。

  3. **GitHub APK 下载无请求头、无镜像降级、无重试**：`InAppUpdateManager.kt:144-147` 仅传 `.header("Accept", "application/octet-stream")`，缺少 `User-Agent`，无 GitHub 加速镜像 fallback，且 `readTimeout` 仅 45 秒，国内网络下载 `objects.githubusercontent.com` 极易中断或卡死。

  4. **未知来源安装授权后不会自动恢复安装**：`InAppUpdateManager.kt:245-251` 检测到 `!canRequestPackageInstalls()` 时会跳转系统设置页并返回 `NeedsUnknownSourcesPermission`，但 `SettingsScreen.kt` **没有监听 `Lifecycle.Event.ON_RESUME`**，导致用户授权返回 App 后什么都不发生，误以为更新坏了。

  5. **历史签名切换提示缺失**：`rc.1` 升级 `rc.2` 时切换了正式统一签名证书，Android 系统会拒绝覆盖安装，UI 需捕获并给出清晰提示（「检测到旧版测试签名，请先卸载旧版再安装；后续所有正式版已统一签名，永不冲突」）。

* **V3 应用内更新重构要求**：

  1. **大面积 Markdown 更新弹层**：弹层最大高度提升至屏幕 **`65% ~ 75%`**，更新日志区 `heightIn(min = 220.dp, max = 380.dp)` 可流畅滚动；接入轻量级 Compose Markdown 渲染库（如 `multiplatform-markdown-renderer-m3`），正确渲染 `# / ## / ###` 标题、有序/无序列表、`**加粗**`、`行内代码` 与分割线。

  2. **纯净标题 + 零闪烁下载中 UI**：更新弹层标题区仅展示版本号与安装包大小，**严禁添加「统一签名」等无关工程徽标**；点击「下载并安装」后通过 StateFlow 原地更新进度条、已下载/总大小（MB）与速度（MB/s），**严禁重建弹层导致画面闪烁**；下载完成后切换为 **「立即安装」** 主按钮。

  3. **下载链路加固**：`InAppUpdateManager` 补齐 `User-Agent`、延长读超时至 120s、支持自动重试（2 次）与可选 GitHub 代理镜像降级；`SettingsScreen` 通过 `DisposableEffect(lifecycleOwner)` 监听 `ON_RESUME`，授权未知来源返回后**自动继续调用 `installApk()`**。

## 七、App Icon 最终定稿（方案二：瑞士极简黑白工业风）

* **已锁定方案**：**方案二（瑞士极简黑白工业风）**，暖米白底色 `#F2F1EC` 搭配极简黑白磁力流几何标志，开箱即用资源包 `app_icon_res/` 已打包在 ZIP 内，直接复制到 `app/src/main/res/` 即可。

## 八、V3 验收硬门槛（Antigravity 发布 rc.3 前必须逐条自测通过）

1. **零闪退验收**：从搜索结果、历史、剪贴板弹窗连续打开 10 个不同资源（含中文名、特殊字符、超长 Tracker）进入详情页 0 闪退。

2. **导航栏与搜索框验收**：底部导航栏支持「独立悬浮药丸（默认）」与「传统底部一体」无闪烁切换；所有圆角搜索框聚焦时**绝无直角内边框**。

3. **搜索与分页验收**：Path/Query 编码正确；脏规则被拦截；详情页磁力二次提取兜底生效；「全部」Tab 不上跳；单源 Tab 滚底自动分页。

4. **云盘式片库验收**：片库「云盘」Tab 以层级文件夹 + 真实文件列表展示；支持面包屑导航、新建文件夹、重命名、移动、删除；点击视频/图片直接起播或看图。

5. **播放器 Fileway 交互验收**：彻底删除「跳过片头」；拆分「字幕」与「音轨」；字幕一级面板仅展示已加载/内封字幕 + `在线搜索字幕 ›` 二级入口，在线加载后自动回写一级列表；倍速仅保留 `0.5/1/1.25/1.5/2x` + `0.10–5.00x`（步进 `0.01`）自定义；全屏底栏最左为播放/暂停 + 纯图标上下集，点击选集/字幕/音轨/倍速/设置全部弹出统一深色液态玻璃侧边抽屉；锁屏无底部提示文字且按钮按设置自动隐藏。

6. **设置页与应用内更新验收**：设置页为分类二级架构，「外观与材质」使用可视化预览卡片无空洞留白；应用内更新弹层高度充足且正确渲染 Markdown、显示下载进度条/速度/取消，并在未知来源授权返回后自动唤起安装器。

7. **App Icon 验收**：已替换为方案二自适应图标，桌面与 Android 14+ 主题图标渲染清晰居中。

---

## 十二、Magnet-Robot (`base.zip`) 反编译实证结论与 v15 终版补全规范（基于 `v1.0.0-rc.2` 全量重构基准）

> **版本基准声明**：当前仓库 `main` 分支仍停留在 **`v1.0.0-rc.2`**（此后尚未合入任何 V3 代码改动）。本文档为**基于 `v1.0.0-rc.2` 的完整全量重构规范**，请按全量清单逐项落地并自测验收。

### 12.1 Magnet-Robot (`base.zip` / `classes*.dex`) 反编译核心发现
通过 `jadx 1.5.1` 反编译云盘 `base.zip` 中的 `classes.dex` / `classes2.dex` / `classes3.dex` 及解密 `StringFog` (`j1.a` XOR) 字符串，已查明 Magnet-Robot 能在十余个站点稳定搜出结果、而 MagnetFlow `rc.2` 仅 2 个源可用的**三大技术根因**：

1. **JS 混淆壳前置解码（`b3.r.r()` / `b3.r.t()` — `DisposeManager.java`）**：
   - 国内大量磁力站在 HTTP 200 返回的 HTML 中，将真实列表或详情内容包裹在两种 JS 混淆语句内，直接跑 DOM/CSS 解析必然返回 0 条结果。
   - Magnet-Robot 在解析**任何列表页与详情页 HTML 之前**，必先执行双层解码预处理：
     - 若包含 `document.write(Base64.decode(`：截取 `document.write(Base64.decode(` 与 `));` 之间的字符串，去引号后执行 `Base64.decode(...)`。
     - 若包含 `document.write(decodeURIComponent(window.atob("`：截取至 `")));` 之间内容，先 `Base64.decode(...)`，再执行 `URLDecoder.decode(str, "utf-8")`。
2. **原生 `HtmlCleaner + XPath` 规则引擎（`b3.r.M()` + `d3.c.a()`）**：
   - `assets/site-1.0.0.json` 中 27 个站点均使用标准 XPath 表达式（`group`、`title`、`date`、`size`、`url`、`magnet`）与定制 `header`（含桌面 Chrome UA、`Referer`、`Host`、`Origin` 等）。
   - MagnetFlow 必须完整实现 `HtmlCleaner` 容错转 DOM + 标准 `XPath` 求值（而非脆弱的 CSS 选择器转换），并原样保留各站点 `method`（含 `POST`）、`header` 与 `searchUrl` 占位符替换（`[keyword]` / `[page]`）。
3. **双阶段磁力提取与 InfoHash 补全（`b3.r.M()` + `b3.r.C()`）**：
   - **一阶段（列表直出）**：当 `expressionModel.url` 为空时，执行 `magnet` 相对 XPath（如 `.//div[@class='item-title']//h3/a/@href`），若结果已是 `magnet:?xt=...` 直接使用；若为包含 40 位十六进制哈希（`[0-9a-fA-F]{40}`）的详情路径，直接提取哈希拼装 `magnet:?xt=urn:btih:<HASH>`。
   - **二阶段（详情反查）**：当 `expressionModel.url` 非空时（如磁力猫、磁力狗、btfox、ØMagnet、吴签磁力、动漫花园等），先以 `mainUrl` 补全相对路径请求详情页，经同一 `r(html)` 解码后再执行 `magnet` 绝对 XPath（如 `//a[@id='down-url']/@href`、`//input[@id='input-magnet']/@value`）。
4. **`nmmedit` Native 保护补充说明**：
   - `com.one.magnetsearchingrobot.search.request.a`（`FeiyuSearch`）与 `request.b` 启用了 `com.nmmedit.protect.NativeUtil` (d2c) 加固，其 `.so` 位于本机 `C:\MyProgram\TODO\Magnet-Robot` 的完整 `base.apk` 中。若个别站点在实现上述三步后仍有额外签名/跳转/聚合接口需求，请 Antigravity 直接在本机用 `rea` / `jadx` / `objdump` 对 `base.apk` 中的 `libnmmp.so` 或动态网络请求做补充分析。

### 12.2 v15 全局高级模糊弹层与排版规范
1. **全局统一高级模糊玻璃材质**：不仅视频全屏菜单面板，**全局所有底部弹层（ModalBottomSheet）、选项弹层、操作菜单、更新弹窗、Toast** 均必须应用高级实时模糊玻璃材质（Android 14+ 使用 `Haze` / `RenderEffect.createBlurEffect` + 半透明表面底色 + 1px 顶边微高光 + 轻透背景压暗层，严禁使用不透明纯色弹层或过重灰黑蒙层把浅色玻璃压脏），并与设置中的「玻璃模糊材质」（液态玻璃 / 柔和雾面 / 纯色省电）全局实时联动。
2. **弹层内部对齐与紧凑间距**：弹层标题（如「搜索源管理」）与下方分组卡片必须**严格左右齐平**（统一 20dp 水平边距），移除标题与首行之间多余空白与悬浮分隔线；选项行采用统一圆角底色图标盒 + 主副双行文案 + 右侧开关/勾选态。

### 12.3 片库（云盘）与磁力详情双列网格卡片精简规范
1. **大尺寸双层立体文件夹图标**：网格卡片顶部预览区采用大尺寸双层立体文件夹矢量图标（约 52×42dp，带翻盖层次与柔和投影），图标正下方紧凑展示 `X 项`。
2. **去重信息与无按钮长按交互**：网格卡片底部信息区**严禁重复展示 `X 项`**，且**严禁在网格卡片上放置独占一行的 `···` 更多按钮**（文件夹网格卡底部仅保留名称单行/两行；文件网格卡仅保留名称 + 单行大小/格式）。网格卡片的「重命名 / 移动 / 删除」等更多操作统一通过**长按卡片（配触觉反馈 `HapticFeedbackType.LongPress`）**唤起毛玻璃操作弹层；列表模式仍可保留行尾轻量化 `···` 图标。

### 12.4 搜索源测速后延迟自动排序（默认开启 · 仅作用于展示）
1. **默认开启 + 独立开关**：在「搜索源管理」弹层顶部与「设置 → 搜索与网络」中提供「测速后按延迟自动排序」开关（默认 **开启**），并明确标注「仅用于列表延迟展示，不影响搜索优先级」。
2. **展示层排序隔离**：测速完成或开关切换时，仅对搜索源管理页的 **UI 展示列表副本** 按延迟升序排序（正常毫秒数升序 → 待测 → 需验证 → 超时/异常置底），**绝不修改**搜索源底层配置顺序、搜索并发优先级及搜索结果页排序策略。
