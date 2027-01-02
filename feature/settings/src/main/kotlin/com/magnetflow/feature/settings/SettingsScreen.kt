package com.magnetflow.feature.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.component.KeywordHighlighter
import com.magnetflow.core.designsystem.component.MagnetSatinSwitch
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassConfig
import com.magnetflow.core.designsystem.skins.SkinRegistry
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.KeywordHighlightColor
import com.magnetflow.core.model.KeywordHighlightStyle
import com.magnetflow.core.model.NavBarStyle
import com.magnetflow.core.model.PlayerEngineType
import com.magnetflow.core.model.SearchResultLayout
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.model.TorrentEngineType
import com.magnetflow.core.updater.InAppUpdateState
import com.magnetflow.core.updater.InstallLaunchResult
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import java.util.Locale
import java.io.File
import kotlin.math.roundToInt

private enum class SettingsSubPage(val routeKey: String, val title: String) {
    HUB("hub", "设置"),
    PREVIEW("preview", "预览与排版"),
    APPEARANCE("appearance", "外观与材质"),
    NAVIGATION("navigation", "导航与手势"),
    SEARCH_OPEN("search", "搜索与打开"),
    PLAYER("player", "播放器设置"),
    STORAGE("storage", "存储与缓存"),
    EXPERIMENTAL("experimental", "实验功能"),
    ABOUT("about", "关于与更新");

    companion object {
        fun fromRouteKey(key: String?): SettingsSubPage =
            entries.firstOrNull { it.routeKey == key } ?: HUB
    }
}

private data class PickerOption<T>(
    val value: T,
    val label: String,
    val desc: String = "",
)

@Composable
fun SettingsScreen(
    subSection: String? = null,
    onNavigateSubSection: (String) -> Unit = {},
    onBack: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val windowLayout = LocalMagnetWindowLayout.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val page = remember(subSection) { SettingsSubPage.fromRouteKey(subSection) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }

    // Reusable option picker sheets
    var pickerTitle by remember { mutableStateOf<String?>(null) }
    var pickerItems by remember { mutableStateOf<List<Pair<String, () -> Unit>>>(emptyList()) }
    var pickerSelected by remember { mutableStateOf("") }

    val currentVersionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("1.0.0-rc.7").ifBlank { "1.0.0-rc.7" }
    }

    DisposableEffect(lifecycleOwner, pendingInstallFile) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val apk = pendingInstallFile ?: return@LifecycleEventObserver
                if (context.packageManager.canRequestPackageInstalls()) {
                    pendingInstallFile = null
                    viewModel.installDownloadedUpdate(context, apk)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val skinDisplayName = remember(prefs.skinId) { SkinRegistry.get(prefs.skinId).displayName }

    Box(modifier = modifier.fillMaxSize().background(colors.bgCanvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header (with theme toggle on HUB only — 1st-level page symmetry!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (page != SettingsSubPage.HUB) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = page.title,
                        color = colors.inkPrimary,
                        fontSize = if (page == SettingsSubPage.HUB) 22.sp else 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (page == SettingsSubPage.HUB) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.bgRecessed)
                            .clickable(onClick = onToggleTheme),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "深浅色切换",
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = if (page == SettingsSubPage.HUB && !windowLayout.useNavigationRail) 112.dp else 40.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                when (page) {
                    SettingsSubPage.HUB -> {
                        val expSummary = listOfNotNull(
                            if (prefs.experimentalOnlinePlay) "边下边播" else null,
                            if (prefs.experimentalCloudDrive) "虚拟云盘" else null,
                            if (prefs.experimentalDownload) "本地下载" else null,
                        ).joinToString(" · ").ifBlank { "均已关闭" }

                        item {
                            SettingsCard {
                                SettingsHubRow(
                                    Icons.Rounded.PhotoLibrary,
                                    "预览与排版",
                                    "雪碧图 ${if (prefs.spriteFrameCount == 0) "全部" else "${prefs.spriteFrameCount} 帧"} · 标题${if (prefs.masonryTitleLines == 0) "完整展示" else "限 ${prefs.masonryTitleLines} 行"}",
                                ) { onNavigateSubSection(SettingsSubPage.PREVIEW.routeKey) }
                                SettingsDivider()
                                SettingsHubRow(
                                    Icons.Rounded.Palette,
                                    "外观与材质",
                                    "${prefs.themeMode.label()} · $skinDisplayName · ${prefs.navBarStyle.label()}",
                                ) { onNavigateSubSection(SettingsSubPage.APPEARANCE.routeKey) }
                                SettingsDivider()
                                SettingsHubRow(
                                    Icons.Rounded.Gesture,
                                    "导航与手势",
                                    "侧滑返回 · 滑动切换",
                                ) { onNavigateSubSection(SettingsSubPage.NAVIGATION.routeKey) }
                                SettingsDivider()
                                SettingsHubRow(
                                    Icons.Rounded.Search,
                                    "搜索与打开",
                                    "${externalAppLabel(prefs.defaultExternalApp)} · 排序 · 剪贴板与过滤",
                                ) { onNavigateSubSection(SettingsSubPage.SEARCH_OPEN.routeKey) }
                                if (prefs.experimentalOnlinePlay) {
                                    SettingsDivider()
                                    SettingsHubRow(
                                        Icons.Rounded.PlayCircleOutline,
                                        "播放器设置",
                                        "${if (prefs.playerEngine == PlayerEngineType.LIBMPV) "兼容优先" else "省电优先"} · 长按 ${prefs.longPressSpeed}x",
                                    ) { onNavigateSubSection(SettingsSubPage.PLAYER.routeKey) }
                                }
                                SettingsDivider()
                                SettingsHubRow(
                                    Icons.Rounded.Storage,
                                    "存储与缓存",
                                    "缓存上限 ${prefs.cacheSizeMb} MB",
                                ) { onNavigateSubSection(SettingsSubPage.STORAGE.routeKey) }
                                SettingsDivider()
                                SettingsHubRow(
                                    Icons.Rounded.Science,
                                    "实验功能",
                                    expSummary,
                                ) { onNavigateSubSection(SettingsSubPage.EXPERIMENTAL.routeKey) }
                            }
                        }
                        item {
                            SettingsCard {
                                SettingsHubRow(
                                    Icons.Rounded.SystemUpdate,
                                    "检查更新",
                                    "当前 v$currentVersionName",
                                ) {
                                    showUpdateSheet = true
                                    viewModel.checkUpdates(currentVersionName)
                                }
                                SettingsDivider()
                                SettingsHubRow(
                                    Icons.Rounded.Info,
                                    "关于 MagnetFlow",
                                    "开源磁力搜索",
                                ) { onNavigateSubSection(SettingsSubPage.ABOUT.routeKey) }
                            }
                        }
                    }

                    // 1. 预览与排版 (v20)
                    SettingsSubPage.PREVIEW -> {
                        item {
                            SettingsCard {
                                ValueRow("雪碧图预览帧数", if (prefs.spriteFrameCount == 0) "全部" else "${prefs.spriteFrameCount} 帧") {
                                    pickerTitle = "雪碧图预览帧数"
                                    pickerSelected = if (prefs.spriteFrameCount == 0) "全部" else "${prefs.spriteFrameCount} 帧"
                                    pickerItems = listOf(0, 4, 6, 9, 12, 16).map { cnt ->
                                        val label = if (cnt == 0) "全部" else "$cnt 帧"
                                        label to { viewModel.setSpriteFrameCount(cnt) }
                                    }
                                }
                                SettingsDivider()
                                ValueRow("无界网格标题行数", if (prefs.masonryTitleLines == 0) "完整展示" else "最多 ${prefs.masonryTitleLines} 行") {
                                    pickerTitle = "无界网格标题行数"
                                    pickerSelected = if (prefs.masonryTitleLines == 0) "完整展示" else "最多 ${prefs.masonryTitleLines} 行"
                                    pickerItems = listOf(0, 1, 2, 3).map { lines ->
                                        val label = if (lines == 0) "完整展示" else "最多 $lines 行"
                                        label to { viewModel.setMasonryTitleLines(lines) }
                                    }
                                }
                                SettingsDivider()
                                ValueRow("搜索结果默认排版", prefs.searchResultLayout.label()) {
                                    pickerTitle = "搜索结果默认排版"
                                    pickerSelected = prefs.searchResultLayout.label()
                                    pickerItems = SearchResultLayout.entries.map { l ->
                                        l.label() to { viewModel.setSearchResultLayout(l) }
                                    }
                                }
                                SettingsDivider()
                                SwitchRow("仅展示有结果的搜索源标签", "隐藏 0 结果与异常源标签", prefs.hideEmptySourceTabs, viewModel::setHideEmptySourceTabs)
                                SettingsDivider()
                                SwitchRow("单击快速预览，双击进入详情", "搜索结果单击弹出底部快速预览，双击直接进入详情页", prefs.quickPreviewOnClick, viewModel::setQuickPreviewOnClick)
                                SettingsDivider()
                                SwitchRow("片库标签显示数量", "在顶部分段标签旁显示数量角标", prefs.showLibraryTabCounts, viewModel::setShowLibraryTabCounts)
                            }
                        }
                        item {
                            SettingsCard {
                                ValueRow("搜索关键词高亮样式", prefs.kwHighlightStyle.label()) {
                                    pickerTitle = "搜索关键词高亮样式"
                                    pickerSelected = prefs.kwHighlightStyle.label()
                                    pickerItems = KeywordHighlightStyle.entries.map { st ->
                                        st.label() to { viewModel.setKwHighlightStyle(st) }
                                    }
                                }
                                SettingsDivider()
                                ValueRow("搜索关键词高亮颜色", prefs.kwHighlightColor.label()) {
                                    pickerTitle = "搜索关键词高亮颜色"
                                    pickerSelected = prefs.kwHighlightColor.label()
                                    pickerItems = KeywordHighlightColor.entries.map { col ->
                                        col.label() to { viewModel.setKwHighlightColor(col) }
                                    }
                                }
                            }
                        }
                        item {
                            val previewText = remember(prefs.kwHighlightStyle, prefs.kwHighlightColor, colors) {
                                KeywordHighlighter.buildHighlightedTitle(
                                    title = "效果预览：星际穿越 4K REMUX 蓝光原盘",
                                    query = "4K REMUX",
                                    style = prefs.kwHighlightStyle,
                                    colorOption = prefs.kwHighlightColor,
                                    tokens = colors,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.bgRecessed)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Text(text = previewText, color = colors.inkSecondary, fontSize = 13.sp)
                            }
                        }
                    }

                    // 2. 外观与材质 (v20)
                    SettingsSubPage.APPEARANCE -> {
                        item {
                            Column {
                                SectionLabel("深浅模式")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf(
                                        ThemeMode.FOLLOW_SYSTEM to "跟随系统",
                                        ThemeMode.LIGHT to "浅色",
                                        ThemeMode.DARK to "深色",
                                    ).forEach { (mode, label) ->
                                        ThemeModePreviewCard(
                                            mode = mode,
                                            label = label,
                                            selected = prefs.themeMode == mode,
                                            modifier = Modifier.weight(1f),
                                            onClick = { viewModel.setThemeMode(mode) },
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            val skins = remember { SkinRegistry.all() }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionLabel("主题皮肤")
                                skins.chunked(2).forEach { rowSkins ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        rowSkins.forEach { skin ->
                                            SkinChoiceCard(
                                                name = skin.displayName,
                                                swatch = skin.swatchColor,
                                                toneBg = skin.dark.bgCanvas,
                                                selected = prefs.skinId == skin.id,
                                                modifier = Modifier.weight(1f),
                                                onClick = { viewModel.setSkinId(skin.id) },
                                            )
                                        }
                                        if (rowSkins.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        // Monochrome centered 弹层背景材质 + expandable 自定义材质参数
                        item {
                            Column {
                                SectionLabel("弹层背景材质")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf(
                                        GlassStyle.LIQUID to "液态磨砂",
                                        GlassStyle.SOFT to "柔和雾面",
                                        GlassStyle.SOLID to "纯色",
                                    ).forEach { (style, label) ->
                                        val active = prefs.glassStyle == style
                                        MonochromeMaterialCard(
                                            style = style,
                                            label = label,
                                            selected = active,
                                            modifier = Modifier.weight(1f),
                                            onClick = { viewModel.setGlassStyle(style) },
                                        )
                                    }
                                }

                                if (prefs.glassStyle != GlassStyle.SOLID) {
                                    val defOp = MagnetGlassConfig.defaultOpacityPercent(prefs.glassStyle, colors.isDark)
                                    val defBl = MagnetGlassConfig.defaultBlurDp(prefs.glassStyle)
                                    val curOp = if (prefs.glassCustomOpacity in 25..95) prefs.glassCustomOpacity else defOp
                                    val curBl = if (prefs.glassCustomBlur in 4..36) prefs.glassCustomBlur else defBl
                                    val isCustom = prefs.glassCustomOpacity in 25..95 || prefs.glassCustomBlur in 4..36

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(colors.bgSurface)
                                            .border(0.5.dp, colors.hairline, RoundedCornerShape(18.dp))
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("自定义材质参数", color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = "恢复默认",
                                                color = if (isCustom) colors.inkPrimary else colors.inkMuted.copy(alpha = 0.6f),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.clickable(enabled = isCustom) { viewModel.resetGlassCustomParams() },
                                            )
                                        }
                                        Column {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("不透明度", color = colors.inkMuted, fontSize = 11.5.sp)
                                                Text("$curOp%", color = colors.inkSecondary, style = MaterialTheme.typography.labelMedium.tnum())
                                            }
                                            Slider(
                                                value = curOp.toFloat(),
                                                onValueChange = { viewModel.setGlassCustomOpacity(it.roundToInt().coerceIn(25, 95)) },
                                                valueRange = 25f..95f,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = colors.inkPrimary,
                                                    activeTrackColor = colors.inkPrimary,
                                                    inactiveTrackColor = colors.hairlineStrong,
                                                ),
                                            )
                                        }
                                        Column {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("模糊强度", color = colors.inkMuted, fontSize = 11.5.sp)
                                                Text("${curBl}dp", color = colors.inkSecondary, style = MaterialTheme.typography.labelMedium.tnum())
                                            }
                                            Slider(
                                                value = curBl.toFloat(),
                                                onValueChange = { viewModel.setGlassCustomBlur(it.roundToInt().coerceIn(4, 36)) },
                                                valueRange = 4f..36f,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = colors.inkPrimary,
                                                    activeTrackColor = colors.inkPrimary,
                                                    inactiveTrackColor = colors.hairlineStrong,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Live-synced 底部导航栏样式 preview cards
                        item {
                            val defOp = MagnetGlassConfig.defaultOpacityPercent(prefs.glassStyle, colors.isDark)
                            val effOpPct = if (prefs.glassStyle == GlassStyle.SOLID) 100 else (if (prefs.glassCustomOpacity in 25..95) prefs.glassCustomOpacity else defOp)
                            val previewOverlay = colors.bgSurface.copy(alpha = (effOpPct / 100f).coerceIn(0.25f, 1f))
                            Column {
                                SectionLabel("底部导航栏样式")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    NavBarStylePreviewCard(
                                        label = "独立悬浮药丸",
                                        sub = "悬浮胶囊导航",
                                        floating = true,
                                        barColor = previewOverlay,
                                        selected = prefs.navBarStyle == NavBarStyle.FLOATING_PILL,
                                        modifier = Modifier.weight(1f),
                                        onClick = { viewModel.setNavBarStyle(NavBarStyle.FLOATING_PILL) },
                                    )
                                    NavBarStylePreviewCard(
                                        label = "传统底部一体",
                                        sub = "贴底全宽导航",
                                        floating = false,
                                        barColor = previewOverlay,
                                        selected = prefs.navBarStyle == NavBarStyle.CLASSIC_BAR,
                                        modifier = Modifier.weight(1f),
                                        onClick = { viewModel.setNavBarStyle(NavBarStyle.CLASSIC_BAR) },
                                    )
                                }
                            }
                        }

                        item {
                            SettingsCard {
                                SwitchRow("动态氛围背景", "详情页背景随封面柔和过渡", prefs.ambientGlow, viewModel::setAmbientGlow)
                                SettingsDivider()
                                SwitchRow("播放器氛围取色", "竖屏播放背景跟随封面取色", prefs.playerAmbientGlow, viewModel::setPlayerAmbientGlow)
                                SettingsDivider()
                                SwitchRow("减弱动态效果", "缩短页面与弹层过渡动画", prefs.reducedMotion, viewModel::setReducedMotion)
                            }
                        }
                    }

                    // 3. 导航与手势 (v20: clean switch only)
                    SettingsSubPage.NAVIGATION -> {
                        item {
                            SettingsCard {
                                SwitchRow("侧滑返回动画", "", prefs.predictiveBackEnabled, viewModel::setPredictiveBackEnabled)
                                SettingsDivider()
                                SwitchRow("片库与结果页左右滑动切换", "", prefs.swipeTabSwitch, viewModel::setSwipeTabSwitch)
                                SettingsDivider()
                                SwitchRow("操作微震动触感反馈", "", prefs.hapticFeedback, viewModel::setHapticFeedback)
                            }
                        }
                    }

                    // 4. 搜索与打开 (v20: merged 默认打开方式 + 默认排序方式)
                    SettingsSubPage.SEARCH_OPEN -> {
                        item {
                            SettingsCard {
                                ValueRow("默认打开方式", externalAppLabel(prefs.defaultExternalApp)) {
                                    pickerTitle = "默认打开方式"
                                    pickerSelected = externalAppLabel(prefs.defaultExternalApp)
                                    pickerItems = listOf(
                                        "" to "每次询问",
                                        "thunder" to "迅雷",
                                        "115" to "115 网盘",
                                        "pikpak" to "PikPak",
                                        "system" to "系统默认",
                                    ).map { (id, label) -> label to { viewModel.setDefaultExternalApp(id) } }
                                }
                                SettingsDivider()
                                ValueRow("默认排序方式", sortDisplayLabel(prefs.searchDefaultSort)) {
                                    pickerTitle = "默认排序方式"
                                    pickerSelected = sortDisplayLabel(prefs.searchDefaultSort)
                                    pickerItems = listOf(
                                        "RELEVANCE" to "相关度",
                                        "DATE" to "最新收录",
                                        "SEEDERS" to "热度优先",
                                        "SIZE_DESC" to "体积最大",
                                        "SIZE_ASC" to "体积最小",
                                        "FILES_DESC" to "文件数最多",
                                    ).map { (id, label) -> label to { viewModel.setSearchDefaultSort(id) } }
                                }
                            }
                        }
                        item {
                            SettingsCard {
                                SwitchRow("自动识别剪贴板磁力", "", prefs.clipboardAutoDetect, viewModel::setClipboardAutoDetect)
                                SettingsDivider()
                                SwitchRow("测速后按延迟自动排序", "", prefs.autoSortSourcesByLatencyDisplay, viewModel::setAutoSortSourcesByLatencyDisplay)
                                SettingsDivider()
                                SwitchRow("自动隐藏广告文件", "", prefs.adFilterEnabled, viewModel::setAdFilterEnabled)
                                SettingsDivider()
                                SwitchRow("私密封面模糊", "", prefs.nsfwBlur, viewModel::setNsfwBlur)
                            }
                        }
                        item {
                            var hostDraft by remember(prefs.proxyHost) { mutableStateOf(prefs.proxyHost) }
                            var portDraft by remember(prefs.proxyPort) { mutableStateOf(prefs.proxyPort.toString()) }
                            Column {
                                SectionLabel("网络代理")
                                SettingsCard {
                                    SwitchRow("启用网络代理", "", prefs.proxyEnabled) { enabled ->
                                        viewModel.saveProxy(enabled, prefs.proxyType, hostDraft, portDraft.toIntOrNull() ?: 7890)
                                    }
                                    SettingsDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier.weight(1f).height(36.dp).clip(CircleShape).background(colors.bgRecessed).padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            BasicTextField(
                                                value = hostDraft,
                                                onValueChange = { hostDraft = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.inkPrimary),
                                                cursorBrush = SolidColor(colors.inkPrimary),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier.size(width = 76.dp, height = 36.dp).clip(CircleShape).background(colors.bgRecessed).padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            BasicTextField(
                                                value = portDraft,
                                                onValueChange = { portDraft = it.filter(Char::isDigit) },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.inkPrimary),
                                                cursorBrush = SolidColor(colors.inkPrimary),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .height(36.dp)
                                                .clip(CircleShape)
                                                .background(colors.actionBg)
                                                .clickable {
                                                    viewModel.saveProxy(prefs.proxyEnabled, prefs.proxyType, hostDraft, portDraft.toIntOrNull() ?: 7890)
                                                    Toast.makeText(context, "代理设置已保存", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 14.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("保存", color = colors.actionFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            SettingsCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.clearSearchHistory()
                                            Toast.makeText(context, "已清空搜索历史", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
                                    Text("清空搜索历史", color = colors.inkPrimary, fontSize = 14.sp)
                                }
                            }
                        }
                    }

                    // 5. 实验功能 (v20)
                    SettingsSubPage.EXPERIMENTAL -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.bgRecessed)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Text("以下实验功能默认关闭，开启后恢复对应入口。", color = colors.inkSecondary, fontSize = 12.5.sp)
                            }
                        }
                        item {
                            SettingsCard {
                                SwitchRow("在线边下边播（实验）", "开启后点击视频直接启动内置播放器", prefs.experimentalOnlinePlay, viewModel::setExperimentalOnlinePlay)
                                SettingsDivider()
                                SwitchRow("本地虚拟云盘（实验）", "开启后片库首位切换为层级云盘", prefs.experimentalCloudDrive, viewModel::setExperimentalCloudDrive)
                                SettingsDivider()
                                SwitchRow("本地下载（实验）", "开启后显示选择文件下载与片库下载页签", prefs.experimentalDownload, viewModel::setExperimentalDownload)
                            }
                        }
                    }

                    SettingsSubPage.PLAYER -> {
                        item {
                            Column {
                                SectionLabel("播放内核")
                                SettingsCard {
                                    OptionChoiceRow("libmpv（兼容优先）", prefs.playerEngine == PlayerEngineType.LIBMPV) {
                                        viewModel.setPlayerEngine(PlayerEngineType.LIBMPV)
                                    }
                                    SettingsDivider()
                                    OptionChoiceRow("Media3 ExoPlayer（省电优先）", prefs.playerEngine == PlayerEngineType.MEDIA3) {
                                        viewModel.setPlayerEngine(PlayerEngineType.MEDIA3)
                                    }
                                }
                            }
                        }
                        item {
                            SettingsCard {
                                SwitchRow("记住播放进度", "", prefs.rememberProgress, viewModel::setRememberProgress)
                                SettingsDivider()
                                SwitchRow("自动画中画", "", prefs.autoPip, viewModel::setAutoPip)
                            }
                        }
                    }

                    SettingsSubPage.STORAGE -> {
                        item {
                            SettingsCard {
                                StepperChoiceRow("流媒体缓存上限", listOf(128, 256, 512, 1024), prefs.cacheSizeMb, { "${it}MB" }, viewModel::setCacheSizeMb)
                                SettingsDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.clearCache(context) { freed ->
                                                val mb = freed / (1024 * 1024)
                                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                    Toast.makeText(context, "已清理缓存 $mb MB", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("清理本地流与字幕缓存", color = colors.inkPrimary, fontSize = 14.sp)
                                    OpticalChevronRight(tint = colors.inkMuted)
                                }
                            }
                        }
                    }

                    SettingsSubPage.ABOUT -> {
                        item {
                            SettingsCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("版本", color = colors.inkSecondary, fontSize = 14.sp)
                                    Text("v$currentVersionName", color = colors.inkPrimary, style = MaterialTheme.typography.bodyMedium.tnum())
                                }
                                SettingsDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showUpdateSheet = true
                                            viewModel.checkUpdates(currentVersionName)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("检查软件更新", color = colors.inkPrimary, fontSize = 14.sp)
                                    OpticalChevronRight(tint = colors.inkMuted)
                                }
                                SettingsDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Kkwans/MagnetFlow")))
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("GitHub 开源仓库", color = colors.inkPrimary, fontSize = 14.sp)
                                    OpticalChevronRight(tint = colors.inkMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reusable Option Picker Sheet
        MagnetGlassBottomSheet(visible = pickerTitle != null, onDismissRequest = { pickerTitle = null }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(pickerTitle.orEmpty(), color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.sheetCardBg)) {
                    pickerItems.forEachIndexed { idx, (label, onPick) ->
                        if (idx > 0) Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))
                        val active = label == pickerSelected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPick()
                                    pickerTitle = null
                                }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                            if (active) CheckBadge()
                        }
                    }
                }
            }
        }

        // In-App Updater Frosted Sheet
        MagnetGlassBottomSheet(visible = showUpdateSheet, onDismissRequest = { showUpdateSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("软件更新", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                when (val s = updateState) {
                    InAppUpdateState.Idle, InAppUpdateState.Checking -> {
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.inkPrimary)
                            Spacer(Modifier.size(10.dp))
                            Text("正在检查新版本…", color = colors.inkSecondary, fontSize = 13.5.sp)
                        }
                    }
                    is InAppUpdateState.UpToDate -> {
                        Text("当前已是最新版本（v${s.currentVersion}）", color = colors.inkSecondary, fontSize = 13.5.sp, modifier = Modifier.padding(vertical = 12.dp))
                    }
                    is InAppUpdateState.UpdateAvailable -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("发现新版本 ${s.selected.versionTag}", color = colors.inkPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("当前 v$currentVersionName", color = colors.inkMuted, style = MaterialTheme.typography.labelSmall.tnum())
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 140.dp, max = 340.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.bgRecessed)
                                .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp))
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Markdown(
                                content = s.selected.releaseNotes.ifBlank { "包含性能改进与问题修复。" },
                                colors = markdownColor(
                                    text = colors.inkSecondary,
                                    codeBackground = colors.bgSurface,
                                    inlineCodeBackground = colors.bgSurface,
                                    dividerColor = colors.hairline,
                                ),
                                typography = markdownTypography(
                                    h1 = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp, color = colors.inkPrimary),
                                    h2 = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp, color = colors.inkPrimary),
                                    h3 = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp, color = colors.inkPrimary),
                                    h4 = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp, color = colors.inkPrimary),
                                    text = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 19.sp, color = colors.inkSecondary),
                                    paragraph = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 19.sp, color = colors.inkSecondary),
                                    list = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 19.sp, color = colors.inkSecondary),
                                    ordered = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 19.sp, color = colors.inkSecondary),
                                    bullet = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 19.sp, color = colors.inkSecondary),
                                    code = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp, color = colors.inkPrimary),
                                ),
                            )
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth().height(44.dp).clip(CircleShape).background(colors.actionBg).clickable { viewModel.downloadUpdate(s.selected) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("立即下载并更新", color = colors.actionFg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    is InAppUpdateState.Downloading -> {
                        val progress = if (s.totalBytes > 0L) (s.downloadedBytes.toFloat() / s.totalBytes).coerceIn(0f, 1f) else 0f
                        Text("正在下载 ${s.info.versionTag}", color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(progress.coerceAtLeast(0.01f))
                                    .clip(CircleShape)
                                    .background(colors.inkPrimary),
                            )
                        }
                        Text(
                            text = "${(progress * 100).toInt()}% · ${formatTransferSpeed(s.speedBytesPerSec)}",
                            color = colors.inkMuted,
                            style = MaterialTheme.typography.labelMedium.tnum(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable { viewModel.cancelUpdateDownload() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("取消下载", color = colors.inkSecondary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    is InAppUpdateState.ReadyToInstall -> {
                        Text("下载完成：${s.info.versionTag}", color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(colors.actionBg)
                                .clickable {
                                    when (val res = viewModel.installDownloadedUpdate(context, s.apkFile)) {
                                        InstallLaunchResult.NeedsUnknownSourcesPermission -> pendingInstallFile = s.apkFile
                                        is InstallLaunchResult.VerificationFailed -> Toast.makeText(context, res.reason, Toast.LENGTH_LONG).show()
                                        InstallLaunchResult.Launched -> Unit
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("立即安装", color = colors.actionFg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    is InAppUpdateState.Error -> {
                        Text(s.message, color = colors.inkSecondary, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckBadge(modifier: Modifier = Modifier) {
    val colors = MagnetTheme.colors
    Box(modifier = modifier.size(18.dp).clip(CircleShape).background(colors.actionBg), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Check, null, tint = colors.actionFg, modifier = Modifier.size(11.dp))
    }
}

@Composable
private fun ChoiceCardShell(
    selected: Boolean,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(8.dp),
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MagnetTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .shadow(
                elevation = if (selected) 8.dp else 2.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.48f else 0.09f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.12f),
            )
            .clip(shape)
            .background(colors.bgSurface)
            .border(width = if (selected) 1.dp else 0.5.dp, color = if (selected) colors.hairlineStrong else colors.hairline, shape = shape)
            .clickable(onClick = onClick)
            .padding(padding),
    ) { content() }
}

@Composable
private fun ThemeModePreviewCard(mode: ThemeMode, label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MagnetTheme.colors
    ChoiceCardShell(selected = selected, modifier = modifier, onClick = onClick) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val previewShape = RoundedCornerShape(12.dp)
                when (mode) {
                    ThemeMode.FOLLOW_SYSTEM -> Row(modifier = Modifier.fillMaxWidth().height(56.dp).clip(previewShape).border(0.5.dp, colors.hairlineStrong, previewShape)) {
                        Column(modifier = Modifier.weight(1f).fillMaxHeight().background(Color(0xFFF2F2F5)).padding(6.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Box(Modifier.width(20.dp).height(5.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.15f)))
                            Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(6.dp)).background(Color.White))
                        }
                        Column(modifier = Modifier.weight(1f).fillMaxHeight().background(Color(0xFF151518)).padding(6.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Box(Modifier.width(20.dp).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.20f)))
                            Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.10f)))
                        }
                    }
                    ThemeMode.LIGHT -> Column(modifier = Modifier.fillMaxWidth().height(56.dp).clip(previewShape).background(Color(0xFFF2F2F5)).border(0.5.dp, colors.hairlineStrong, previewShape).padding(8.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Box(Modifier.width(32.dp).height(5.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.15f)))
                        Row(modifier = Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.20f)))
                            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.10f)))
                        }
                    }
                    ThemeMode.DARK -> Column(modifier = Modifier.fillMaxWidth().height(56.dp).clip(previewShape).background(Color(0xFF151518)).border(0.5.dp, Color.White.copy(alpha = 0.10f), previewShape).padding(8.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Box(Modifier.width(32.dp).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.20f)))
                        Row(modifier = Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.10f)).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.30f)))
                            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f)))
                        }
                    }
                }
                Text(label, color = if (selected) colors.inkPrimary else colors.inkSecondary, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
            }
            if (selected) CheckBadge(modifier = Modifier.align(Alignment.TopEnd).padding(2.dp))
        }
    }
}

@Composable
private fun SkinChoiceCard(name: String, swatch: Color, toneBg: Color, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MagnetTheme.colors
    ChoiceCardShell(selected = selected, modifier = modifier, padding = PaddingValues(12.dp), onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(0f to swatch, 0.50f to swatch, 0.52f to toneBg, 1f to toneBg, start = Offset.Zero, end = Offset(100f, 100f)))
                        .border(0.75.dp, Color.Gray.copy(alpha = 0.32f), CircleShape),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, color = if (selected) colors.inkPrimary else colors.inkSecondary, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (selected) "使用中" else "点击切换", color = colors.inkMuted, fontSize = 10.5.sp)
                }
            }
            if (selected) CheckBadge()
        }
    }
}

@Composable
private fun MonochromeMaterialCard(
    style: GlassStyle,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    ChoiceCardShell(selected = selected, modifier = modifier, onClick = onClick) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.bgRecessed)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(12.dp)),
                ) {
                    // Crisp, unblurred background page content (upper area stays 100% sharp!)
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.fillMaxWidth(0.72f).height(5.dp).clip(CircleShape).background(colors.inkPrimary.copy(alpha = 0.55f)))
                        Box(Modifier.fillMaxWidth(0.48f).height(4.dp).clip(CircleShape).background(colors.inkMuted.copy(alpha = 0.50f)))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(5.dp)).background(colors.inkPrimary.copy(alpha = 0.24f)))
                            Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(5.dp)).background(colors.inkPrimary.copy(alpha = 0.44f)))
                        }
                    }

                    // Overlapping bottom sheet: ONLY this region blurs/veils what sits behind it
                    val sheetShape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 4.dp, vertical = 3.dp)
                            .fillMaxWidth()
                            .height(27.dp)
                            .clip(sheetShape),
                    ) {
                        when (style) {
                            GlassStyle.LIQUID -> {
                                // Clear liquid glass: visible blurred shapes + subtle specular rim
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .blur(5.dp)
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(colors.inkPrimary.copy(alpha = 0.28f)))
                                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(colors.inkPrimary.copy(alpha = 0.52f)))
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colors.bgSurface.copy(alpha = if (colors.isDark) 0.46f else 0.44f))
                                        .border(0.8.dp, if (colors.isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.85f), sheetShape),
                                )
                            }
                            GlassStyle.SOFT -> {
                                // Soft satin mist: gentle high-opacity frost with muted bleed
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .blur(9.dp)
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(colors.inkPrimary.copy(alpha = 0.20f)))
                                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(colors.inkPrimary.copy(alpha = 0.36f)))
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colors.bgSurface.copy(alpha = if (colors.isDark) 0.82f else 0.78f))
                                        .border(0.5.dp, colors.hairlineStrong, sheetShape),
                                )
                            }
                            GlassStyle.SOLID -> {
                                // Solid opaque sheet: zero bleed-through
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colors.bgSurface)
                                        .border(0.75.dp, colors.hairlineStrong, sheetShape),
                                )
                            }
                        }
                        // Tiny sheet drag handle to make the overlapping sheet unmistakable
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 4.dp)
                                .width(16.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(colors.inkMuted.copy(alpha = 0.55f)),
                        )
                    }
                }
                Text(label, color = if (selected) colors.inkPrimary else colors.inkSecondary, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center, maxLines = 1)
            }
            if (selected) CheckBadge(modifier = Modifier.align(Alignment.TopEnd).padding(2.dp))
        }
    }
}

@Composable
private fun NavBarStylePreviewCard(
    label: String,
    sub: String,
    floating: Boolean,
    barColor: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    ChoiceCardShell(selected = selected, modifier = modifier, padding = PaddingValues(10.dp), onClick = onClick) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.bgRecessed)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Row(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(6.dp)).background(colors.inkMuted.copy(alpha = 0.25f)))
                        Box(Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(6.dp)).background(colors.inkPrimary.copy(alpha = 0.25f)))
                    }
                    Row(
                        modifier = Modifier
                            .then(
                                if (floating) Modifier.padding(bottom = 6.dp).fillMaxWidth(0.86f).clip(CircleShape).border(0.5.dp, colors.hairlineStrong, CircleShape)
                                else Modifier.fillMaxWidth().border(0.5.dp, colors.hairlineStrong),
                            )
                            .height(20.dp)
                            .background(barColor)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.width(10.dp).height(6.dp).clip(CircleShape).background(colors.inkPrimary))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(colors.inkPrimary.copy(alpha = 0.35f)))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(colors.inkPrimary.copy(alpha = 0.35f)))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(colors.inkPrimary.copy(alpha = 0.35f)))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, color = if (selected) colors.inkPrimary else colors.inkSecondary, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    Text(sub, color = colors.inkMuted, fontSize = 10.5.sp)
                }
            }
            if (selected) CheckBadge(modifier = Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable private fun SectionLabel(text: String) {
    Text(text, color = MagnetTheme.colors.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
}

@Composable private fun SettingsCard(content: @Composable () -> Unit) {
    val colors = MagnetTheme.colors
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.bgSurface).border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp))) { content() }
}

@Composable private fun SettingsDivider() {
    Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(MagnetTheme.colors.hairline))
}

@Composable private fun SettingsHubRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = MagnetTheme.colors
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = colors.inkSecondary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.inkPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.inkMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 1.dp))
        }
        OpticalChevronRight(tint = colors.inkMuted)
    }
}

@Composable private fun ValueRow(title: String, value: String, onClick: () -> Unit) {
    val colors = MagnetTheme.colors
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = colors.inkPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, color = colors.inkMuted, fontSize = 13.sp)
            OpticalChevronRight(tint = colors.inkMuted)
        }
    }
}

@Composable private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = MagnetTheme.colors
    Row(modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) Text(subtitle, color = colors.inkMuted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 1.dp))
        }
        MagnetSatinSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable private fun OptionChoiceRow(title: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MagnetTheme.colors
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        if (selected) CheckBadge()
    }
}

@Composable private fun <T> StepperChoiceRow(title: String, options: List<T>, selected: T, format: (T) -> String, onSelect: (T) -> Unit) {
    val colors = MagnetTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                val active = option == selected
                Box(modifier = Modifier.weight(1f).height(32.dp).clip(RoundedCornerShape(10.dp)).background(if (active) colors.actionBg else colors.bgRecessed).clickable { onSelect(option) }, contentAlignment = Alignment.Center) {
                    Text(format(option), color = if (active) colors.actionFg else colors.inkSecondary, style = MaterialTheme.typography.labelMedium.tnum())
                }
            }
        }
    }
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.FOLLOW_SYSTEM -> "跟随系统"
    ThemeMode.LIGHT -> "浅色"
    ThemeMode.DARK -> "深色"
}

private fun NavBarStyle.label(): String = when (this) {
    NavBarStyle.FLOATING_PILL -> "悬浮药丸"
    NavBarStyle.CLASSIC_BAR -> "底部一体"
}

private fun SearchResultLayout.label(): String = when (this) {
    SearchResultLayout.MASONRY -> "无界网格"
    SearchResultLayout.CARD -> "精致卡片"
    SearchResultLayout.LIST -> "紧凑列表"
    SearchResultLayout.MINIMAL -> "极简列表"
}

private fun formatTransferSpeed(bytesPerSec: Long): String = when {
    bytesPerSec >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB/s", bytesPerSec / (1024.0 * 1024.0))
    bytesPerSec >= 1024L -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
    bytesPerSec > 0L -> "$bytesPerSec B/s"
    else -> "0 KB/s"
}

private fun KeywordHighlightStyle.label(): String = when (this) {
    KeywordHighlightStyle.TEXT -> "高亮文字"
    KeywordHighlightStyle.PILL -> "底色胶囊"
    KeywordHighlightStyle.UNDERLINE -> "下划线"
}

private fun KeywordHighlightColor.label(): String = when (this) {
    KeywordHighlightColor.ACCENT -> "跟随主题"
    KeywordHighlightColor.AMBER -> "琥珀金"
    KeywordHighlightColor.EMERALD -> "翠绿"
    KeywordHighlightColor.SKY -> "天青"
    KeywordHighlightColor.ROSE -> "玫红"
}

private fun externalAppLabel(id: String): String = when (id) {
    "thunder" -> "迅雷"
    "115" -> "115 网盘"
    "pikpak" -> "PikPak"
    "system" -> "系统默认"
    else -> "每次询问"
}

private fun sortDisplayLabel(sort: String): String = when (sort) {
    "DATE" -> "最新收录"
    "SEEDERS" -> "热度优先"
    "SIZE_DESC" -> "体积最大"
    "SIZE_ASC" -> "体积最小"
    "FILES_DESC" -> "文件数最多"
    else -> "相关度"
}
