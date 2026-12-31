# 01 · MagnetFlow RC.5 (v20) 架构总纲、RC.4 审计与产品设计铁律

> **基线分支**：`main` 分支 `v1.0.0-rc.4`（commit `fee7b17`）  
> **目标版本**：`v1.0.0-rc.5`（1.0 正式发布候选版）  
> **唯一视觉标准**：同目录 `MagnetFlow_UI_Prototype.html`（v20）

---

## 一、1.0 核心定位与三大实验功能门控

1. **核心护城河**：把「**国内直连 + 境外全协议高命中磁力搜索 + 关键词高亮 + 原比例大图与多帧预览 + 无界网格瀑布流 + 一键外部打开（迅雷/115/PikPak/系统）**」打磨到极致。
2. **三大实验功能默认关闭**（保留底层代码不删，在 `设置 → 实验功能` 统一提供开关）：
   - `experimentalOnlinePlay = false`：关闭时首页无「继续观看」，点击视频文件展示雪碧图预览与外部打开弹层，**绝不启动内置播放器**。
   - `experimentalCloudDrive = false`：关闭时片库默认展示「**收藏**」与「**浏览历史**」。
   - `experimentalDownload = false`：关闭时隐藏磁力详情页「··· → 选择文件下载」以及片库「下载」Tab，避免与外部下载工具冲突。
3. **默认外部打开应用**：`defaultExternalApp: String = ""`（收纳于 `设置 → 搜索与打开`；`""` 为每次询问，支持设为 `thunder` / `115` / `pikpak` / `system`），详情页主按钮为「**打开磁力**」（设置默认后显示如「用迅雷打开」）。

---

## 二、DataStore (`AppPreferences.kt`) 完整配置项

```kotlin
// 实验功能开关（全部默认关闭）
val EXPERIMENTAL_ONLINE_PLAY = booleanPreferencesKey("experimental_online_play")   // default = false
val EXPERIMENTAL_CLOUD_DRIVE = booleanPreferencesKey("experimental_cloud_drive")   // default = false
val EXPERIMENTAL_DOWNLOAD = booleanPreferencesKey("experimental_download")         // default = false

// 预览与排版
val SPRITE_FRAME_COUNT = intPreferencesKey("sprite_frame_count")                   // 4, 6, 9(default), 12, 16, 0(全部)
val SEARCH_RESULT_LAYOUT = stringPreferencesKey("search_result_layout")            // "MASONRY"(default) | "CARD" | "LIST"
val MASONRY_TITLE_LINES = intPreferencesKey("masonry_title_lines")                 // 0(完整展示, default) | 1 | 2 | 3
val HIDE_EMPTY_SOURCE_TABS = booleanPreferencesKey("hide_empty_source_tabs")       // default = true
val KW_HIGHLIGHT_STYLE = stringPreferencesKey("kw_highlight_style")                // "TEXT"(default) | "PILL" | "UNDERLINE"
val SHOW_LIBRARY_TAB_COUNTS = booleanPreferencesKey("show_library_tab_counts")      // default = false
val KW_HIGHLIGHT_COLOR = stringPreferencesKey("kw_highlight_color")                // "ACCENT"(default) | "AMBER" | "EMERALD" | "SKY" | "ROSE"

// 搜索与打开
val DEFAULT_EXTERNAL_APP = stringPreferencesKey("default_external_app")            // ""(每次询问) | "thunder" | "115" | "pikpak" | "system"
val SEARCH_DEFAULT_SORT = stringPreferencesKey("search_default_sort")              // "RELEVANCE"(default) | "DATE" | "SEEDERS" | "SIZE_DESC" | "SIZE_ASC" | "FILES_DESC"

// 外观与交互
val SHEET_MATERIAL_STYLE = stringPreferencesKey("sheet_material_style")            // "LIQUID"(default) | "SOFT" | "SOLID"
val GLASS_CUSTOM_OPACITY = intPreferencesKey("glass_custom_opacity")               // -1(默认最佳值) 或 25..95
val GLASS_CUSTOM_BLUR = intPreferencesKey("glass_custom_blur")                     // -1(默认最佳值) 或 4..36 (dp)
val PREDICTIVE_BACK_ENABLED = booleanPreferencesKey("predictive_back_enabled")     // default = true
```

---

## 三、全 App 文案与视觉设计铁律（违反即 Bug）

1. **禁止说明书腔 / PRD 腔 / 工程师腔**：前端界面绝不出现「稳定分页无跳动」「不触发剪贴板弹窗」「原比例大图」等向用户解释技术实现或功能的废话。
2. **禁止第三方品牌名与冗余「（默认）」后缀污染 UI**：设置项与选项列表中绝不出现任何第三方软件名，也不在选项名称后硬加「（默认）」字样。
2.1 **液态毛玻璃高级通透质感 + 前景高可读性铁律**：悬浮导航栏保持真正的液态玻璃通透质感（默认液态磨砂：浅色约 56% / 深色约 48% 不透明度 + 28dp 强模糊 + 190% 饱和度 + 顶部高光描边；柔和雾面：浅色 74% / 深色 68% + 14dp 模糊），**绝不用死板高不透明底色毁掉玻璃质感**；前景可读性通过提高未选中项对比度（74% `ink`）+ 极细微反色文字/图标柔光阴影（浅色白晕、深色暗影）+ 选中态胶囊高亮实现，并支持用户在「外观与材质」自定义不透明度与模糊强度（支持一键恢复默认）。
3. **零浪费行与严格分组**：卡片底部绝不为单个图标独占一行；底部弹层（如详情页「更多操作」）必须将普通操作行与开关行拆分为独立分组卡片（`sheet-group`），禁止把单个开关夹在普通操作行中间。
4. **皮肤与深浅色自适应图标**：所有文件夹图标必须绑定皮肤令牌（`folderBack` / `folderFront` / `folderRim`），随 4 套主题皮肤与深浅模式自然融合，绝不写死灰白透明度。
5. **空间连续性与骨架稳定**：页面从哪进就从哪出，列表与弹层骨架稳定零闪烁刷新。
