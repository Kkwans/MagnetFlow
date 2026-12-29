# 磁力增强解析、预览图与视频雪碧图全链路方案

## 1. 核心难题与架构原则

磁力链接（`magnet:?xt=urn:btih:<40位InfoHash>`）本身只包含种子的哈希指纹，**不包含文件列表、文件数、类型或视频画面**。如果直接用手机端在列表页对 50 条结果同时发起 P2P BEP-9（`ut_metadata`）抓取，会导致严重发热、耗电与冷门死种卡死。

因此，本方案采用 **「两阶段列表渲染 + 三层混合解析管线 + 强本地缓存」** 的工程架构。

## 2. 列表页两阶段渲染机制

- **阶段 1（0ms–1500ms，即时首屏）**：搜索引擎返回基础信息（标题、总大小、发布时间、InfoHash、来源）后，卡片立即渲染；文件数与预览图区域展示极简微光骨架屏（Shimmer）。
- **阶段 2（滑动静止 300ms 后触发，按视口懒解析）**：
  - 监听 `LazyColumn` / `LazyVerticalGrid` 的 `firstVisibleItemIndex` 与 `layoutInfo.visibleItemsInfo`，仅收集当前屏幕上可见的 **10–15 条**未命中缓存的 InfoHash。
  - 先查本地 Room `torrent_metadata_cache`（命中则 0ms 直接填充）。
  - 未命中缓存的 InfoHash 进入下方三层解析管线，解析完成后通过 `Flow` 局部刷新对应卡片，**不触发整页闪烁**。

## 3. 三层混合元数据与预览图解析管线

解析调度器按优先级依次降级（用户可在设置页自由开关各层并配置自建后端地址）：

| 层级 | 数据来源 | 返回能力 | 响应耗时 | 适用阶段与策略 |
| :--- | :--- | :--- | :--- | :--- |
| **Tier 0** | 本地 Room 缓存（TTL 30 天） | 文件列表、文件数、类型、预览图/雪碧图路径 | < 5ms | 最高优先级，所有列表项与详情页必先查本地 |
| **Tier 1** | 第三方磁力解析 API（如可配置的 `whatslink.info` 类接口或 `.torrent` 缓存库 `itorrents.org`） | 文件数、主类型、现成截图 URL（`screenshots`）、文件树 | 200ms–800ms | **MVP 首选列表增强源**；需内置客户端令牌桶限流（如 2 req/s）与 429 退避，避免被封 IP |
| **Tier 2** | 内置 `jlibtorrent-android` BEP-9（`ut_metadata`，可选外部 `TorrServer`） | 精准完整文件树、真实总大小、每个文件的索引与大小 | 1s–8s（取决于做种数） | 当 Tier 1 无记录或限流时自动兜底；限制并发数 <= 3，单任务超时 6 秒即放弃，防止拖垮手机网络 |
| **Tier 3** | 自建轻量 Go 云端后端（Phase 5 可选） | 缓存文件树、分类标签 + **异步预生成 4×4 WebP 视频雪碧图** | 50ms–300ms（命中缓存） | 配置自定义 Server URL 后自动提升为最高远端优先级，彻底解放手机算力与流量 |

### 3.1 第三方接口与自建接口统一适配层

在 `core:metadata` 中定义统一接口 `MetadataProvider`，避免任何第三方域名硬编码死锁：

```kotlin
interface MetadataProvider {
    val providerId: String
    val priority: Int
    suspend fun fetchMetadata(infoHash: String, magnetUri: String): Result<TorrentMetadata>
}
```

- 默认实现 `WhatsLinkMetadataProvider`（支持自定义 BaseURL，解析 `type`、`file_type`、`name`、`size`、`count`、`screenshots` 等字段）。
- 默认兜底实现 `JLibtorrentMetadataProvider`（调用内置 `jlibtorrent-android` 仅抓取 BEP-9 `TorrentInfo.files()` 元数据不落盘，超时 6s 释放）；若用户启用外部 TorrServer，则自动切换为 `RemoteTorrServerMetadataProvider`。
- 预留 `CustomCloudMetadataProvider` 对接 Phase 5 自建 Go 后端。

## 4. 文件分类与垃圾文件过滤引擎

拿到文件列表（`List<TorrentFile>`）后，由 `core:metadata` 中的 `TorrentClassifier` 自动完成以下计算：

### 4.1 垃圾/广告文件过滤规则（详情页默认隐藏，可一键“显示全部”）

自动过滤以下无意义文件，确保播放列表与图集浏览纯净：
由 `AdFileFilterEngine` 执行 3 层确定性规则（命中文件默认折叠至详情页底部「已自动隐藏 N 个广告与杂项文件」抽屉，且支持逐条手动「恢复」）：
- **规则 1（垃圾扩展名与系统残留）**：`.url`、`.lnk`、`.html`、`.htm`、`.apk`、`.exe`、`.bat`、`.txt`、`.nfo`、`.mht`、`.chm`、`___padding_file` 前缀、`__MACOSX/`、`Thumbs.db`、`desktop.ini`。
- **规则 2（广告关键词黑名单）**：文件名命中 `宣传`、`推广`、`广告`、`最新地址`、`防走失`、`福利`、`澳门`、`威尼斯`、`扫码`、`公众号`、`QQ群`、`promo`、`sample`（且图片 `< 50 KB` 时排除二维码小图）。
- **规则 3（小体积贴片短片）**：当种子内存在 `>= 200 MB` 的主视频时，自动将同种子内 `< 50 MB` 的 `.mp4`/`.ts`/`.avi` 短片标记为疑似广告。

### 4.2 资源主类型自动判定（用于列表页角标与筛选器）

统计过滤后有效文件的字节占比与数量：
- **视频（`VIDEO`）**：`.mp4`、`.mkv`、`.avi`、`.mov`、`.wmv`、`.flv`、`.ts`、`.webm`、`.m2ts`、`.rmvb` 体积占比 >= 50%，或存在单个 >= 50MB 的视频文件。
- **图集（`IMAGE`）**：非视频类资源中，`.jpg`、`.jpeg`、`.png`、`.webp`、`.gif`、`.bmp`、`.avif` 数量 >= 3 或体积占比 >= 60%。
- **压缩包（`ARCHIVE`）**：`.zip`、`.rar`、`.7z`、`.tar`、`.gz`、`.iso` 体积占比 >= 60%。
- **音频（`AUDIO`）**：`.mp3`、`.flac`、`.wav`、`.aac`、`.m4a`、`.ogg` 体积占比 >= 60%。
- **其他（`OTHER`）**：不满足以上规则（如软件、文档、电子书等）。

## 5. 视频雪碧图（Sprite Sheet）双路径生成方案

视频雪碧图让用户无需拖着进度条慢慢缓冲，就能像看电影胶片一样一眼掌握全片内容，且点击任意缩略格即可精准 Seek 跳转。

### 5.1 统一雪碧图数据契约

无论由手机端生成还是云端生成，均输出同一套标准格式，UI 层零差异渲染：

- **图片格式**：单张 **4×4 网格 WebP 拼图**（共 16 帧，单帧推荐 `320×180`，整张图 `1280×720`，WebP 质量 72，单张体积仅约 **60KB–110KB**）。
- **时间映射元数据（`SpriteSheetMeta`）**：
  - `imagePathOrUrl: String`（本地路径或远端 URL）
  - `rows: Int = 4`、`cols: Int = 4`
  - `tileWidth: Int = 320`、`tileHeight: Int = 180`
  - `durationMs: Long`（视频总时长）
  - `timestampsMs: List<Long>`（16 个精确采样时间点，按 `5%` 到 `95%` 均匀分布，避开片头黑屏与片尾字幕）

### 5.2 路径 A：详情页端侧按需生成（P1 阶段默认启用，零服务器成本）

1. 用户进入详情页并开始流式播放某个视频文件时，播放器已持有内置 `jlibtorrent-android` + Ktor CIO 本地回环 HTTP 206 流地址 `http://127.0.0.1:<port>/stream/{infoHash}/{fileIndex}`（或外部 TorrServer 流地址）。
2. 后台启动一个**低优先级单线程协程**（`Dispatchers.IO.limitedParallelism(1)`，且在用户主动拖拽进度条时自动暂停让出带宽）：
   - 按 `5%, 11%, 17%, ..., 95%` 计算 16 个关键帧时间点。
   - 调用 `MediaMetadataRetriever`（或 `libmpv` 独立无头实例 / FFmpeg `-ss <t> -i <http_url> -frames:v 1`）逐帧利用 HTTP `Range` 请求只抓取关键帧附近的少量字节。
   - **渐进式渲染**：每抽完 1 帧就通过 `StateFlow` 实时点亮 4×4 网格中对应的格子（无需等 16 帧全抽完才显示）。
   - 16 帧全部完成后，用 Android `Bitmap` + `Canvas` 拼接为一张 `1280×720` 的 WebP 文件落盘至应用缓存目录，并将路径写入 Room `torrent_metadata_cache`，下次打开秒出。

### 5.3 路径 B：轻量 Go 云端异步抽帧服务（P3 / Phase 5 可选增强）

为彻底消除手机端抽帧流量与发热，Phase 5 提供一个可 Docker 一键部署在个人 VPS / NAS 上的轻量 Go 服务：
- **接口设计**：
  - `GET /api/v1/metadata/{infoHash}`：查询缓存的元数据与雪碧图状态（`READY` / `PROCESSING` / `NOT_FOUND`）。
  - `POST /api/v1/sprite/{infoHash}`：触发异步抽帧任务（传入 `fileIndex`）。
- **后端核心流**：`anacrolix/torrent`（开启随机读流，仅下载头部 moov atom 与 16 个关键帧偏移处分片）→ FFmpeg 抽取关键帧并执行 `-vf "scale=320:180,tile=4x4"` 输出单张 WebP → 存入本地磁盘或 Cloudflare R2，返回 CDN 链接。
- **流量控制**：单部 2GB 视频仅消耗约 5MB–15MB 随机分片流量即可拼出完整 4×4 雪碧图。
