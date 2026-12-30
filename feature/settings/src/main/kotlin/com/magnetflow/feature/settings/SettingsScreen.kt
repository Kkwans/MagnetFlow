package com.magnetflow.feature.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.component.MagnetSatinSwitch
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.NavBarStyle
import com.magnetflow.core.model.PlayerEngineType
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.model.TorrentEngineType
import com.magnetflow.core.updater.InAppUpdateState
import com.magnetflow.core.updater.InstallLaunchResult
import com.mikepenz.markdown.m3.Markdown
import java.io.File

private enum class SettingsSubPage(val title: String) {
    HUB("设置"),
    APPEARANCE("外观与材质"),
    NAVIGATION("导航与手势"),
    PLAYER("播放器设置"),
    SEARCH_PRIVACY("搜索与隐私"),
    STORAGE("存储与下载"),
    ABOUT("关于与更新"),
}

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val windowLayout = LocalMagnetWindowLayout.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var subPage by remember { mutableStateOf(SettingsSubPage.HUB) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }

    val currentVersionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("1.0.0-rc.3").ifBlank { "1.0.0-rc.3" }
    }

    // Automatically resume APK install when returning from "Install unknown apps" permission screen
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

    BackHandler(enabled = subPage != SettingsSubPage.HUB) {
        subPage = SettingsSubPage.HUB
    }

    Box(modifier = modifier.fillMaxSize().background(colors.bgCanvas)) {
        AnimatedContent(
            targetState = subPage,
            transitionSpec = {
                if (targetState != SettingsSubPage.HUB) {
                    (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
                }
            },
            label = "settings_subpage",
        ) { page ->
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (page != SettingsSubPage.HUB) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable { subPage = SettingsSubPage.HUB },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = page.title,
                        color = colors.inkPrimary,
                        fontSize = if (page == SettingsSubPage.HUB) 22.sp else 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = if (windowLayout.useNavigationRail) 36.dp else 112.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (page) {
                        SettingsSubPage.HUB -> {
                            item {
                                SettingsCard {
                                    SettingsHubRow(Icons.Rounded.Palette, "外观与材质", "${prefs.themeMode.label()} · ${prefs.glassStyle.label()}") {
                                        subPage = SettingsSubPage.APPEARANCE
                                    }
                                    SettingsDivider()
                                    SettingsHubRow(Icons.Rounded.Gesture, "导航与手势", if (prefs.navBarStyle == NavBarStyle.FLOATING_PILL) "悬浮药丸导航" else "贴底一体导航") {
                                        subPage = SettingsSubPage.NAVIGATION
                                    }
                                }
                            }
                            item {
                                SettingsCard {
                                    SettingsHubRow(Icons.Rounded.PlayCircleOutline, "播放器设置", if (prefs.playerEngine == PlayerEngineType.LIBMPV) "libmpv 兼容优先" else "Media3 省电优先") {
                                        subPage = SettingsSubPage.PLAYER
                                    }
                                    SettingsDivider()
                                    SettingsHubRow(Icons.Rounded.Public, "搜索与隐私", if (prefs.proxyEnabled) "代理已启用" else "直连模式") {
                                        subPage = SettingsSubPage.SEARCH_PRIVACY
                                    }
                                    SettingsDivider()
                                    SettingsHubRow(Icons.Rounded.Storage, "存储与下载", "缓存上限 ${prefs.cacheSizeMb} MB") {
                                        subPage = SettingsSubPage.STORAGE
                                    }
                                }
                            }
                            item {
                                SettingsCard {
                                    SettingsHubRow(Icons.Rounded.SystemUpdate, "检查更新", "当前 v$currentVersionName") {
                                        showUpdateSheet = true
                                        viewModel.checkUpdates(currentVersionName)
                                    }
                                    SettingsDivider()
                                    SettingsHubRow(Icons.Rounded.Info, "关于 MagnetFlow", "开源磁力搜索与流媒体") {
                                        subPage = SettingsSubPage.ABOUT
                                    }
                                }
                            }
                        }

                        SettingsSubPage.APPEARANCE -> {
                            item {
                                SectionLabel("主题模式")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf(
                                        ThemeMode.FOLLOW_SYSTEM to "跟随系统",
                                        ThemeMode.LIGHT to "浅色",
                                        ThemeMode.DARK to "深色",
                                    ).forEach { (mode, label) ->
                                        SelectionPreviewCard(
                                            title = label,
                                            selected = prefs.themeMode == mode,
                                            previewColor = when (mode) {
                                                ThemeMode.LIGHT -> Color(0xFFF5F4EF)
                                                ThemeMode.DARK -> Color(0xFF141518)
                                                ThemeMode.FOLLOW_SYSTEM -> if (colors.isDark) Color(0xFF23252A) else Color(0xFFE7E4DC)
                                            },
                                            modifier = Modifier.weight(1f),
                                            onClick = { viewModel.setThemeMode(mode) },
                                        )
                                    }
                                }
                            }
                            item {
                                SectionLabel("玻璃模糊材质")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf(
                                        GlassStyle.LIQUID to "液态毛玻璃",
                                        GlassStyle.SOFT to "柔和雾面",
                                        GlassStyle.SOLID to "纯色省电",
                                    ).forEach { (style, label) ->
                                        SelectionPreviewCard(
                                            title = label,
                                            selected = prefs.glassStyle == style,
                                            previewColor = when (style) {
                                                GlassStyle.LIQUID -> if (colors.isDark) Color(0xFF2D303A) else Color(0xFFECEAE3)
                                                GlassStyle.SOFT -> if (colors.isDark) Color(0xFF23252B) else Color(0xFFE4E1D9)
                                                GlassStyle.SOLID -> colors.bgSurface
                                            },
                                            modifier = Modifier.weight(1f),
                                            onClick = { viewModel.setGlassStyle(style) },
                                        )
                                    }
                                }
                            }
                            item {
                                SectionLabel("底部导航栏样式")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf(
                                        NavBarStyle.FLOATING_PILL to "独立悬浮药丸",
                                        NavBarStyle.CLASSIC_BAR to "传统贴底一体",
                                    ).forEach { (style, label) ->
                                        SelectionPreviewCard(
                                            title = label,
                                            selected = prefs.navBarStyle == style,
                                            previewColor = colors.bgSurface,
                                            modifier = Modifier.weight(1f),
                                            onClick = { viewModel.setNavBarStyle(style) },
                                        )
                                    }
                                }
                            }
                            item {
                                SettingsCard {
                                    SwitchRow("全局氛围取色", "详情页背景随封面色温柔和过渡", prefs.ambientGlow, viewModel::setAmbientGlow)
                                    SettingsDivider()
                                    SwitchRow("减弱动态效果", "缩短页面与弹层过渡动画时长", prefs.reducedMotion, viewModel::setReducedMotion)
                                }
                            }
                        }

                        SettingsSubPage.NAVIGATION -> {
                            item {
                                SettingsCard {
                                    SwitchRow("预测性返回手势", "使用横向滑动与视差返回动画", prefs.predictiveBackEnabled, viewModel::setPredictiveBackEnabled)
                                    SettingsDivider()
                                    SwitchRow("左右滑动切换标签", "在片库与搜索结果页跟手切换分页", prefs.swipeTabSwitch, viewModel::setSwipeTabSwitch)
                                    SettingsDivider()
                                    SwitchRow("触觉反馈", "长按网格卡片与切换控件时轻微震动", prefs.hapticFeedback, viewModel::setHapticFeedback)
                                }
                            }
                        }

                        SettingsSubPage.PLAYER -> {
                            item {
                                SectionLabel("默认播放内核")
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
                            item {
                                SettingsCard {
                                    SwitchRow("播放器氛围取色", "竖屏播放背景跟随封面动态取色", prefs.playerAmbientGlow, viewModel::setPlayerAmbientGlow)
                                    SettingsDivider()
                                    SwitchRow("记住播放进度", "下次打开自动恢复上次观看位置", prefs.rememberProgress, viewModel::setRememberProgress)
                                    SettingsDivider()
                                    SwitchRow("自动画中画", "播放时切至桌面自动开启小窗", prefs.autoPip, viewModel::setAutoPip)
                                }
                            }
                            item {
                                SectionLabel("手势与控件")
                                SettingsCard {
                                    StepperChoiceRow("长按快进倍速", listOf(2.0f, 2.5f, 3.0f, 4.0f), prefs.longPressSpeed, { "${it}x" }, viewModel::setLongPressSpeed)
                                    SettingsDivider()
                                    StepperChoiceRow("双击快进/快退", listOf(5, 10, 15, 30), prefs.doubleTapSec, { "${it}s" }, viewModel::setDoubleTapSec)
                                    SettingsDivider()
                                    StepperChoiceRow("控制栏自动隐藏", listOf(3, 5, 8), prefs.controlsHideSec, { "${it}s" }, viewModel::setControlsHideSec)
                                }
                            }
                        }

                        SettingsSubPage.SEARCH_PRIVACY -> {
                            item {
                                var hostDraft by remember(prefs.proxyHost) { mutableStateOf(prefs.proxyHost) }
                                var portDraft by remember(prefs.proxyPort) { mutableStateOf(prefs.proxyPort.toString()) }
                                SectionLabel("网络代理")
                                SettingsCard {
                                    SwitchRow("启用网络代理", "用于访问需代理源与加速更新下载", prefs.proxyEnabled) { enabled ->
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
                            item {
                                SettingsCard {
                                    SwitchRow("剪贴板磁力识别", "回到应用时识别外部复制的磁力链接", prefs.clipboardAutoDetect, viewModel::setClipboardAutoDetect)
                                    SettingsDivider()
                                    SwitchRow("自动过滤广告文件", "隐藏宣传图与垃圾推广文本", prefs.adFilterEnabled, viewModel::setAdFilterEnabled)
                                    SettingsDivider()
                                    SwitchRow("缩略图隐私模糊", "搜索结果页默认模糊预览封面", prefs.nsfwBlur, viewModel::setNsfwBlur)
                                    SettingsDivider()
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

                        SettingsSubPage.STORAGE -> {
                            item {
                                SectionLabel("下载引擎")
                                SettingsCard {
                                    OptionChoiceRow("内置 jlibtorrent（开箱即用）", prefs.torrentEngine == TorrentEngineType.LOCAL_JLIBTORRENT) {
                                        viewModel.setTorrentEngine(TorrentEngineType.LOCAL_JLIBTORRENT)
                                    }
                                    SettingsDivider()
                                    OptionChoiceRow("远程 TorrServer", prefs.torrentEngine == TorrentEngineType.REMOTE_TORRSERVER) {
                                        viewModel.setTorrentEngine(TorrentEngineType.REMOTE_TORRSERVER)
                                    }
                                }
                            }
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
                                                        Toast.makeText(context, "已清理缓存 ${mb} MB", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("清理流媒体与字幕缓存", color = colors.inkPrimary, fontSize = 14.sp)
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
        }

        // In-App Updater Frosted Sheet (NO "统一签名" text, expanded Markdown changelog, zero-flicker StateFlow progress)
        MagnetGlassBottomSheet(visible = showUpdateSheet, onDismissRequest = { showUpdateSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("软件更新", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                when (val s = updateState) {
                    InAppUpdateState.Idle, InAppUpdateState.Checking -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.inkPrimary)
                            Spacer(Modifier.size(10.dp))
                            Text("正在检查新版本…", color = colors.inkSecondary, fontSize = 13.5.sp)
                        }
                    }
                    is InAppUpdateState.UpToDate -> {
                        Text("当前已是最新版本（v${s.currentVersion}）", color = colors.inkSecondary, fontSize = 13.5.sp, modifier = Modifier.padding(vertical = 12.dp))
                    }
                    is InAppUpdateState.UpdateAvailable -> {
                        Text(
                            text = "发现新版本 ${s.selected.versionTag}",
                            color = colors.inkPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 220.dp, max = 380.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.bgRecessed)
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        ) {
                            Markdown(content = s.selected.releaseNotes.ifBlank { "包含性能改进与问题修复。" })
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(colors.actionBg)
                                .clickable { viewModel.downloadUpdate(s.selected) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("立即下载并更新", color = colors.actionFg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    is InAppUpdateState.Downloading -> {
                        val progress = if (s.totalBytes > 0L) (s.downloadedBytes.toFloat() / s.totalBytes).coerceIn(0f, 1f) else 0f
                        Text("正在下载 ${s.info.versionTag}", color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                            color = colors.inkPrimary,
                            trackColor = colors.bgRecessed,
                        )
                        Text(
                            text = "${(progress * 100).toInt()}% · ${s.speedBytesPerSec / 1024} KB/s",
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
                            Text("取消下载", color = colors.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
                                    when (val result = viewModel.installDownloadedUpdate(context, s.apkFile)) {
                                        InstallLaunchResult.NeedsUnknownSourcesPermission -> {
                                            pendingInstallFile = s.apkFile
                                            Toast.makeText(context, "请开启允许安装未知应用后返回", Toast.LENGTH_LONG).show()
                                        }
                                        is InstallLaunchResult.VerificationFailed -> {
                                            Toast.makeText(context, result.reason, Toast.LENGTH_LONG).show()
                                        }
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
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.bgRecessed)
                                    .clickable { viewModel.checkUpdates(currentVersionName) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("重试", color = colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            if (!s.fallbackUrl.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.actionBg)
                                        .clickable {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.fallbackUrl))) }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("浏览器下载", color = colors.actionFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionPreviewCard(
    title: String,
    selected: Boolean,
    previewColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    // Soft elevated card + top-right circular checkmark badge (NO harsh black box border!)
    Box(
        modifier = modifier
            .shadow(
                elevation = if (selected) 8.dp else 2.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.50f else 0.12f),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) colors.bgSurface else colors.bgSurface.copy(alpha = 0.85f))
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(previewColor)
                    .border(0.5.dp, colors.hairline, RoundedCornerShape(12.dp)),
            )
            Text(
                text = title,
                color = if (selected) colors.inkPrimary else colors.inkSecondary,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(colors.actionBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, null, tint = colors.actionFg, modifier = Modifier.size(11.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = MagnetTheme.colors.inkMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val colors = MagnetTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.bgSurface)
            .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp)),
    ) {
        content()
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(0.5.dp)
            .background(MagnetTheme.colors.hairline),
    )
}

@Composable
private fun SettingsHubRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = colors.inkSecondary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.inkPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.inkMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 1.dp))
        }
        OpticalChevronRight(tint = colors.inkMuted)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.inkMuted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 1.dp))
        }
        MagnetSatinSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun OptionChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        if (selected) {
            Box(
                modifier = Modifier.size(18.dp).clip(CircleShape).background(colors.actionBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, null, tint = colors.actionFg, modifier = Modifier.size(11.dp))
            }
        }
    }
}

@Composable
private fun <T> StepperChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    format: (T) -> String,
    onSelect: (T) -> Unit,
) {
    val colors = MagnetTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                val active = option == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.actionBg else colors.bgRecessed)
                        .clickable { onSelect(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = format(option),
                        color = if (active) colors.actionFg else colors.inkSecondary,
                        style = MaterialTheme.typography.labelMedium.tnum(),
                    )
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

private fun GlassStyle.label(): String = when (this) {
    GlassStyle.LIQUID -> "液态毛玻璃"
    GlassStyle.SOFT -> "柔和雾面"
    GlassStyle.SOLID -> "纯色省电"
}
