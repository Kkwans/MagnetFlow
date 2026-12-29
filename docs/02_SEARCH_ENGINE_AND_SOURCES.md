# 磁力搜索数据、v2 插件化规则引擎与并发聚合方案

## 1. 原 APK（Magnet-Robot）搜索源审计结论

从 `base.zip` 中提取的 `assets/site-1.0.0.json` 为明文 JSON，共包含 27 条记录。经过结构化审计，梳理出以下关键特征与遗留缺陷：

| 审计维度 | 原始现状 | 在新 App（v2 规则引擎）中的改进策略 |
| :--- | :--- | :--- |
| **源数量与重复项** | 共 27 条（ID `10001`–`10029`）；`10027`（磁力多）与 `10028`（磁狐搜索）的 `searchUrl` 完全重复；`10029` 也重名为「磁力多」 | 已在 `sources_v2.json` 中自动去重至 **26 个独立源**，并将 `10029` 明确命名为「磁力多 (SkrBT)」 |
| **域名时效性** | 大部分 `updateTime` 为 2022–2023 年，多为高频轮换镜像域名（如 `sobt22.top`、`clb13.vip`、`clm45.top`） | 引入 `mirrors: string[]` 多备用域名数组 + 自动测速故障转移 + **远程 JSON 订阅 URL 热更新** |
| **解析模式差异** | 18 个源可在列表页直接取 `magnet` 或含 InfoHash 的 `href`；9 个源配置了 `url` 字段，必须二次请求详情页提取磁力链 | 在 `parser.mode` 中显式声明 `list_direct` 与 `two_hop_detail`，避免运行时盲猜 |
| **数据规范问题** | `10002` 硬编码了过期 `Cookie: PHPSESSID=...`；`10029` 的 `mainUrl` 缺失 `https://` 协议头 | 已清理硬编码过期 Cookie，改为运行时动态 `CookieJar` 管理；补全所有缺失协议头 |
| **请求方法与占位符** | 1 个源（`10001` SOBT）使用 `POST`，其余 26 个使用 `GET`；统一使用 `[keyword]` 与 `[page]` 占位符 | 保留 `[keyword]`（URL 编码）与 `[page]` 占位符，并新增可选 `[sort]` 排序占位符支持 |

## 2. v2 插件化搜索源 JSON 规范（Schema）

所有内置源（`assets/sources_v2.json`）及外部远程订阅源必须遵循以下 JSON 结构：

```json
{
  "schemaVersion": "2.0.0",
  "subscriptionMeta": {
    "name": "规则集名称",
    "totalSources": 26,
    "updateUrl": "https://raw.githubusercontent.com/<user>/<repo>/main/sources_v2.json"
  },
  "sources": [
    {
      "id": "src_10004",
      "legacyId": 10004,
      "name": "磁力猫",
      "description": "一站式全网磁力多引擎搜索",
      "enabled": true,
      "priority": 100,
      "tags": ["general"],
      "updatedAt": "2023-05-12 14:44:00",
      "mirrors": [
        "https://clm45.top",
        "https://clm46.top"
      ],
      "request": {
        "method": "GET",
        "searchUrlTemplate": "https://clm45.top/[keyword]&sort=rele&p=[page]",
        "encoding": "UTF-8",
        "pageStart": 1,
        "headers": {
          "User-Agent": "Mozilla/5.0 ...",
          "Referer": "https://clm45.top/"
        },
        "timeoutMs": 12000,
        "antiBot": {
          "useCookieJar": true,
          "allowWebViewFallback": true
        }
      },
      "parser": {
        "engine": "xpath",
        "mode": "two_hop_detail",
        "list": {
          "item": "//div[@class='search-item']",
          "title": ".//div[@class='item-title']//h3/a",
          "size": ".//div[@class='item-bar']//span[3]",
          "date": ".//div[@class='item-bar']//span[2]",
          "detailUrl": ".//div[@class='item-title']//h3/a/@href",
          "magnet": ""
        },
        "detail": {
          "magnet": "//a[starts-with(@href,'magnet:')]/@href",
          "infoHashRegex": "(?i)([a-f0-9]{40}|[a-z2-7]{32})"
        }
      }
    }
  ]
}
```

### 2.1 解析引擎扩展能力

- **`parser.engine`**：支持 `xpath`（默认，100% 兼容迁移源）、`css`（Jsoup CSS Selector，便于用户手写新源）与 `json`（JSONPath，便于对接 API 型聚合源如 Bitmagnet / Jackett / Prowlarr）。
- **InfoHash 归一化算法**：无论站点返回完整 `magnet:?xt=urn:btih:...`、详情页相对路径 `/hash/abcdef...html` 还是 32 位 Base32 哈希，解析器必须通过正则统一提取并转换为 **40 位小写十六进制 InfoHash**，自动补全标准磁力头与公共 Tracker 列表，以此作为全应用唯一主键。

## 3. 多源并发聚合搜索引擎架构

### 3.1 搜索执行模式

应用支持用户在搜索页无缝切换两种视图模式，底层共享同一次并发请求流（不重复发包）：

1. **聚合模式（默认「全部」Tab）**：
   - 将所有 `enabled == true` 的源通过 Kotlin `channelFlow` + `Semaphore(maxConcurrency = 8)` 并发启动。
   - 任意单个源返回结果后立即 `emit` 到 UI，无需等待最慢的源超时。
   - **跨源去重合并**：按 `infoHash` 合并相同资源——保留信息最全的标题、记录命中的所有来源标签（如 `[磁力猫, 1024BT]`）、保留最早/最新的发布时间，命中源越多的条目在“相关度排序”中获得额外加权。
2. **分源模式（单源 Tab）**：
   - 顶部胶囊 Tab 栏展示「全部」以及各个已启用搜索源。
   - 每个 Tab 自带**实时状态指示**：请求中显示极细呼吸加载环、完成显示命中条数、失败/被 Cloudflare 拦截显示橙色感叹号角标（点击可直接查看报错或一键解锁）。
   - 支持用户随时点击「停止搜索」取消尚未返回的协程。

### 3.2 两跳详情页（`two_hop_detail`）懒加载优化

原 APK 中有 9 个源需要二次请求详情页才能拿到磁力链。若在列表页一次性并发抓取 20 条详情页，极易触发站点限流（HTTP 429）。本方案采用**按需懒解析**：

- 列表页先展示标题、大小、时间与 `detailUrl`（此时 `infoHash` 可先尝试用正则从 `detailUrl` 中提取，大部分站点 URL 本身就包含 40 位哈希，**可直接省去二次请求**）。
- 仅当 `detailUrl` 不含有效哈希时，在用户**点击进入详情页 / 点击复制磁力 / 列表项停留可见**时，才触发单条 `detailUrl` 请求提取磁力链，并将结果写入本地缓存。

### 3.3 反爬与死链治理机制

1. **多镜像自动故障转移**：当主域名出现 DNS 解析失败、连接超时或 5xx 时，引擎自动按 `mirrors` 列表顺序替换 `searchUrlTemplate` 的 `scheme://host` 重试一次，成功后自动更新数据库中的 `activeMirror`。
2. **Cloudflare / 人机验证解锁**：
   - 响应拦截器检测到 HTTP 403/503 且 Body 包含 `cf-browser-verification` / `Just a moment` 时，标记该源状态为 `CF_BLOCKED`。
   - 用户在源管理页或报错弹窗点击「解锁」，拉起应用内原生 `WebView` 加载该站点主页；待用户完成验证后，通过 `CookieManager` 读取 `cf_clearance` 与对应 `User-Agent` 同步注入 OkHttp `CookieJar`（有效期通常 1–2 天）。
3. **批量测速与健康度评分**：源管理页提供「一键测速」功能，并发向每个源发送轻量探测请求（`HEAD` 或固定热词查询），记录延迟（ms）与可用状态，支持按延迟自动排序和一键禁用超时死链。
4. **远程规则订阅**：支持填入多个 GitHub Raw / Gist 订阅链接，点击「更新规则」时按 `id` 增量合并（保留用户本地的 `enabled` 开关状态与自建规则）。
