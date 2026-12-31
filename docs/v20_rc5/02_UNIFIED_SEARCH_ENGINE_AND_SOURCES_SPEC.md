# 02 · 搜索引擎重构、国内直连 + GitHub 优质源矩阵与关键词高亮规范

> **第一优先级**：搜索是 MagnetFlow 的生命线。本规范结合国内直连实测反馈与 GitHub 2025-2026 活跃开源生态（`blueslmj/magnet-finder`、`philogicae/torrent-search-mcp`、`LightDestory/qBittorrent-Search-Plugins`、`Ryuk-me/Torrent-Api-py`、`anh9000/anitorrent`、Jackett/Prowlarr Cardigann Schema），构建**国内直连 + 国际多协议双轨高命中搜索引擎**。

---

## 一、国内直连源保真原则（核心硬性要求）

真实网络实测表明：**大量中文磁力站点仅支持国内直连网络访问**（用户实测不挂代理时国内直连可用源约 23 个，开启海外代理反而降至约 19 个）。因此必须严格遵守以下规则：

1. **严禁因海外代理超时而误删国内直连源**：Antigravity 在本地验证时，必须分别在 **国内直连（关闭代理）** 与 **开启代理** 两种环境下运行测试，只要在任一环境下能返回真实有效磁力即保留！
2. **完整覆盖用户实测可用的国内直连站点**：包括但不限于 `磁力搜索`、`吃力网分享`、`BT联盟`、`磁力引擎搜索`、`磁力片`、`磁力星球`、`天天磁力`、`磁力多`、`磁狐搜索`、`BTSOW`、`高清族`、`btfox`、`种子搜吃力网`、`飞鱼磁力`、`动漫花园`、`磁力狐`、`磁力狗`、`磁力猫`、`BT目录`、`SoKitty`、`小草磁力`、`torrentkitty`、`磁力宝` 等，统一通过标准 HTTP 工程适配并去重（仅清理确认 404/NXDOMAIN 且双环境均彻底失效的死域与重复条目）。
3. **搜索适配排查清单（彻底解决「能连通却 0 结果 / HTTP 404 / 无法解析磁力」）**：
   - **标准 HTTP 请求头**：按站点声明补齐 `User-Agent`（移动端/桌面端 UA 对齐）、`Referer`、`Origin`、`Accept-Language: zh-CN,zh;q=0.9`，开启重定向与持久化 `CookieJar`。
   - **字符集与编码**：支持 `UTF-8` / `GBK` / `GB2312` 自动检测；按站点声明 `spaceEncoding`（`PERCENT_20` vs `PLUS`）及 `GET` / `POST` 表单编码，彻底解决中文与多词查询返回 404 或空列表的问题。
   - **页面解析与混淆解码**：支持 XPath / CSS 选择器、正则提取、标准 `Base64` / `URLDecode` 内联片段解码，以及「列表页 → 详情页」两阶段磁力提取（带并发限流与本地缓存）。
   - **可扩展 JSON 规则包**：内置源与用户自定义/远程导入规则统一采用同一套声明式 JSON Schema（兼容 Cardigann 风格字段映射），后续域名变更无需发版即可热更新。

---

## 二、通用四协议搜索引擎架构 (`UnifiedSearchEngine`)

| 协议类型 (`ProtocolType`) | 适用站点 | 核心优势 | 通用解析机制 |
|---|---|---|---|
| **`JSON_API`**（境外优先） | Knaben、TPB (`apibay.org`)、Torrents-CSV、YTS、AnimeTosho、TheRARBG、EZTV、SolidTorrents、Bangumi.moe | **无 Cloudflare 拦截**、毫秒响应、原生返回 `seeders`/`size`/`date` 与缩略图 | 声明式 `urlTemplate` + `method` + `jsonBodyTemplate` + `sortParamMap` + `JsonPath` 映射 |
| **`RSS_XML`** | Nyaa.si、Nyaa Sukebei、动漫花园 DMHY、蜜柑计划 Mikan、ACG.RIP | 结构极稳定、零 HTML 改版风险 | 统一 `XmlPullParser` 解析 `<item>` + `nyaa:*` / `torznab:*` 命名空间 |
| **`AGGREGATOR`** | Knaben (`api.knaben.org/v1`)、Snowfl、TorrentClaw、TorrentDownload | 单接口聚合十余个公开站，提升冷门资源命中率 | 返回原始子源标签，按 40 位小写 `infoHash` 跨站去重合并 |
| **`HTML_DECLARATIVE`** | 国内直连中文站全集 + 1337x、BitSearch、LimeTorrents、GloTorrents、TorrentGalaxy、UIndex、97D | 全量覆盖国内直连中文源与细分站 | 统一请求头/编码/Cookie + 内联 Base64 解码 + XPath/CSS 提取 + 两阶段详情页磁力提取 |

---

## 三、2026 GitHub 调研境外高可用源候选池（与国内直连源并存）

### A. JSON API 优先源
| ID | 名称 | 协议 | 入口端点 |
|---|---|---|---|
| `api_knaben` | Knaben 聚合 | `JSON_API` (`POST`) | `https://api.knaben.org/v1` |
| `api_apibay` | ThePirateBay | `JSON_API` | `https://apibay.org/q.php?q={kw}` |
| `api_torrentscsv` | Torrents-CSV | `JSON_API` | `https://torrents-csv.com/service/search?q={kw}&size=50&page={page}` |
| `api_animetosho` | AnimeTosho | `JSON_API` | `https://feed.animetosho.org/json?q={kw}&page={page}`（自带视频截图） |
| `api_yts` | YTS 电影 | `JSON_API` | `https://yts.mx/api/v2/list_movies.json?query_term={kw}&sort_by={sort}&page={page}` |
| `api_therarbg` | TheRARBG | `JSON_API` | `https://therarbg.to/get-posts/keywords:{kw_pct20}:format:json/?page={page}` |
| `api_bangumi` | 萌番组 Bangumi | `JSON_API` (`POST`) | `https://bangumi.moe/api/torrent/search` |
| `api_eztv` | EZTV 美剧 | `JSON_API` | `https://eztvx.to/api/get-torrents?limit=50&page={page}`（须强相关性过滤） |
| `api_solid` | SolidTorrents | `JSON_API` | `https://solidtorrents.to/api/v1/search?q={kw}&sort={sort}&page={page}` |

### B. 结构化 RSS / XML 源
- `Nyaa.si`、`Nyaa Sukebei`、`动漫花园 DMHY`、`蜜柑计划 Mikan`、`ACG.RIP`。

### C. 国内直连中文源 + 活跃 HTML 源
- 完整保留前述国内直连可用源清单 + 2026 活跃国际 HTML 源（`BitSearch`、`UIndex`、`TorrentGalaxy`、`LimeTorrents`、`GloTorrents`、`TorrentDownload`、`TorrentClaw`、`Snowfl`、`1337x`、`97D`），按双环境实测结果落盘 `sources_v3.json`。

---

## 四、搜索排序、关键词高亮与单源操作栏规范

1. **默认排序改为「相关度 (`RELEVANCE`)」**：
   - 支持 6 种排序：`相关度 (默认)`、`最新收录`、`热度优先`、`体积最大`、`体积最小`、`文件数最多`。
   - **服务端排序 vs 本地排序明确分层**：支持排序参数的站点（如 Knaben、Nyaa、YTS、SolidTorrents 及带排序路由的中文站）直接下发服务端参数；不支持该排序维度的站点自动在客户端按已拉取结果字段执行稳定本地重排，确保每一种排序选项都 100% 真实有效。
   - **严格相关性过滤**：零匹配站点不得用「站内热榜」充数，结果入列前校验至少命中查询词有效 Token（或精确匹配 InfoHash / IMDb ID）。
2. **搜索关键词高亮（支持自定义样式与颜色）**：
   - 在搜索结果页（无界网格、精致卡片、紧凑列表）标题中，按中英文分词忽略大小写高亮所有命中的查询关键词（Compose `AnnotatedString` + `SpanStyle`）。
   - 用户可在 `设置 → 预览与排版` 自定义：
     - **高亮样式**：默认 **`高亮文字`**（醒目主题强调色加粗，清晰克制），可选 `底色胶囊`、`下划线`。
     - **高亮颜色**：默认 **`跟随主题`**（按 4 套皮肤调性映射克制和谐的高对比强调色，**绝不用突兀的科技蓝/青，也绝不用与正文相同的黑白灰**）：
       - `暗室胶片` → **暗室红 / 胶片朱砂**（深色 `#F87171` / 浅色 `#C83E37`）
       - `纯粹墨黑` → **工业琥珀金**（深色 `#FACC15` / 浅色 `#B45309`）
       - `暖纸书墨` → **暖纸焦糖琥珀**（深色 `#E5A96D` / 浅色 `#B45309`）
       - `莫奈灰绿` → **森绿青黛**（深色 `#5EEAD4` / 浅色 `#0F766E`）
       另可选 `琥珀金`、`翠绿`、`天青`、`玫红`，选项名不带「（默认）」。
3. **单源 Tab 顶部操作栏重构**：
   - 彻底移除不够准确的「直连 / 需代理」标签；
   - **左侧**：`历史记录`（点击查看该源近期搜索历史）；
   - **右侧**：将刷新图标与响应耗时合二为一（如 `↻ 240ms`，不显示「重新搜索」文字），且**与左侧「历史记录」使用完全一致的圆角胶囊按钮样式**（同高度 `28.dp`、同圆角、同次级底色与字号），视觉严格对称且触控热区充足。
4. **标签角标与结果列表 100% 一致**：
   - 搜索源 Tab 角标数字与当前筛选条件下的真实命中结果严格同源，严禁出现「角标显示 3 条，点进去空列表或数量不一致」的 Bug。

---

## 五、双环境本地健康审计测试 (`SourceHealthAuditTest.kt`)

```bash
# 1. 国内直连环境（关闭代理）实测：
./gradlew :app:testDebugUnitTest --tests "com.magnetflow.search.SourceHealthAuditTest" --info

# 2. 开启代理环境实测：
./gradlew :app:testDebugUnitTest --tests "com.magnetflow.search.SourceHealthAuditTest" -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=7890 --info
```

测试输出双环境对照表（直连命中数 / 代理命中数 / 耗时 / 有效磁力校验），**任一环境通过即保留并标注推荐访问模式**；同步完成稳定分页（`NestedScrollConnection` 弹性过拉加载 + 固定 `48.dp` Footer 骨架）。
