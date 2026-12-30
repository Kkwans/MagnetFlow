package com.magnetflow.feature.settings

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.component.MagnetSatinSwitch
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.skins.SkinRegistry
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.PlayerEngineType
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.model.TorrentEngineType
import com.magnetflow.core.updater.InAppUpdateState
import com.magnetflow.core.updater.InstallLaunchResult
import kotlinx.coroutines.launch

private enum class SettingsPicker {
    THEME, SKIN, GLASS, ENGINE, SKIP_INTRO, CACHE, TORRENT_ENGINE
}

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentVersion = remember(context) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName.orEmpty().ifBlank { "1.0.0-rc.1" }
        }.getOrDefault("1.0.0-rc.1")
    }

    var activePicker by remember { mutableStateOf<SettingsPicker?>(null) }
    var showProxySheet by remember { mutableStateOf(false) }
    var showUpdateSheet by remember { mutableStateOf(false) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val jsonText = viewModel.exportBackupJson()
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(jsonText.toByteArray(Charsets.UTF_8)) }
                    true
                }.getOrDefault(false)
                Toast.makeText(context, if (ok) "备份已导出" else "导出失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val themeLabel = when (prefs.themeMode) {
        ThemeMode.FOLLOW_SYSTEM -> "跟随系统"
        ThemeMode.DARK -> "深色"
        ThemeMode.LIGHT -> "浅色"
    }
    val skinName = SkinRegistry.get(prefs.skinId).displayName
    val glassLabel = when (prefs.glassStyle) {
        GlassStyle.LIQUID -> "液态毛玻璃"
        GlassStyle.SOFT -> "柔和雾面"
        GlassStyle.SOLID -> "纯色省电"
    }
    val engineLabel = if (prefs.playerEngine == PlayerEngineType.LIBMPV) "libmpv 兼容优先" else "Media3 省电优先"
    val skipLabel = if (prefs.skipIntroSec == 0) "关闭" else "${prefs.skipIntroSec} 秒"
    val torrentLabel = if (prefs.torrentEngine == TorrentEngineType.LOCAL_JLIBTORRENT) "内置引擎" else "远端 TorrServer"
    val proxyLabel = if (prefs.proxyEnabled) "${prefs.proxyType} ${prefs.proxyHost}:${prefs.proxyPort}" else "关闭"

    val windowLayout = LocalMagnetWindowLayout.current
    Box(
        modifier = modifier.fillMaxSize().background(colors.bgCanvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!windowLayout.isCompact) Modifier.widthIn(max = 720.dp) else Modifier),
            contentPadding = PaddingValues(bottom = if (windowLayout.useNavigationRail) 36.dp else 108.dp),
        ) {
            item {
                Text(
                    text = "设置",
                    color = colors.inkPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp, bottom = 16.dp),
                )
            }

            // Group 1: Appearance & Material
            item {
                SettingsSection("外观与材质") {
                    SettingsPickerRow(Icons.Rounded.Contrast, "深浅模式", themeLabel, isFirst = true) { activePicker = SettingsPicker.THEME }
                    SettingsPickerRow(Icons.Rounded.Palette, "主题皮肤", skinName) { activePicker = SettingsPicker.SKIN }
                    SettingsPickerRow(Icons.Rounded.AutoAwesome, "玻璃模糊材质", glassLabel) { activePicker = SettingsPicker.GLASS }
                    SettingsSwitchRow(Icons.Rounded.WbSunny, "动态氛围背景", prefs.ambientGlow, viewModel::setAmbientGlow)
                    SettingsSwitchRow(Icons.Rounded.Air, "减弱动态效果", prefs.reducedMotion, viewModel::setReducedMotion)
                }
            }

            // Group 2: Search & Network
            item {
                SettingsSection("搜索与网络") {
                    SettingsSwitchRow(Icons.Rounded.ContentPaste, "自动识别剪贴板磁力", prefs.clipboardAutoDetect, viewModel::setClipboardAutoDetect, isFirst = true)
                    SettingsSwitchRow(Icons.Rounded.Shield, "自动隐藏广告文件", prefs.adFilterEnabled, viewModel::setAdFilterEnabled)
                    SettingsSwitchRow(Icons.Rounded.VisibilityOff, "私密封面模糊", prefs.nsfwBlur, viewModel::setNsfwBlur)
                    SettingsPickerRow(Icons.Rounded.Public, "网络代理", proxyLabel) { showProxySheet = true }
                }
            }

            // Group 3: Playback & Storage
            item {
                SettingsSection("播放与存储") {
                    SettingsPickerRow(Icons.Rounded.PlayCircleOutline, "解码模式", engineLabel, isFirst = true) { activePicker = SettingsPicker.ENGINE }
                    SettingsPickerRow(Icons.Rounded.FastForward, "跳过片头", skipLabel) { activePicker = SettingsPicker.SKIP_INTRO }
                    SettingsPickerRow(Icons.Rounded.CloudDownload, "下载引擎", torrentLabel) { activePicker = SettingsPicker.TORRENT_ENGINE }
                    SettingsPickerRow(Icons.Rounded.Memory, "流式缓存", "${prefs.cacheSizeMb} MB") { activePicker = SettingsPicker.CACHE }
                    SettingsPickerRow(Icons.Rounded.Folder, "下载位置", prefs.downloadPath.removePrefix("/Download/")) {
                        Toast.makeText(context, "当前目录: ${prefs.downloadPath}", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            // Group 4: Data & About
            item {
                SettingsSection("数据与关于") {
                    SettingsPickerRow(Icons.Rounded.SaveAlt, "导出备份", "JSON", isFirst = true) {
                        saveBackupLauncher.launch("magnetflow-backup.json")
                    }
                    SettingsPickerRow(Icons.Rounded.SystemUpdate, "检查更新", "v$currentVersion") {
                        showUpdateSheet = true
                        viewModel.checkUpdates(currentVersion)
                    }
                }
            }
        }

        // Frosted Option Picker Sheets
        val picker = activePicker
        MagnetGlassBottomSheet(visible = picker != null, onDismissRequest = { activePicker = null }) {
            when (picker) {
                SettingsPicker.THEME -> OptionSheetContent(
                    title = "深浅模式",
                    options = listOf(
                        Triple(ThemeMode.FOLLOW_SYSTEM, "跟随系统", prefs.themeMode == ThemeMode.FOLLOW_SYSTEM),
                        Triple(ThemeMode.DARK, "深色", prefs.themeMode == ThemeMode.DARK),
                        Triple(ThemeMode.LIGHT, "浅色", prefs.themeMode == ThemeMode.LIGHT),
                    ),
                    onSelect = { viewModel.setThemeMode(it); activePicker = null },
                )

                SettingsPicker.SKIN -> {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                        Text("主题皮肤", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                        SkinRegistry.all().forEach { skin ->
                            val selected = prefs.skinId == skin.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) colors.accentSoft else Color.Transparent)
                                    .clickable {
                                        viewModel.setSkinId(skin.id)
                                        activePicker = null
                                    }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(Modifier.size(18.dp).clip(CircleShape).background(skin.swatchColor))
                                    Text(skin.displayName, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                                }
                                if (selected) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                SettingsPicker.GLASS -> OptionSheetContent(
                    title = "玻璃模糊材质",
                    options = listOf(
                        Triple(GlassStyle.LIQUID, "液态毛玻璃", prefs.glassStyle == GlassStyle.LIQUID),
                        Triple(GlassStyle.SOFT, "柔和雾面", prefs.glassStyle == GlassStyle.SOFT),
                        Triple(GlassStyle.SOLID, "纯色省电", prefs.glassStyle == GlassStyle.SOLID),
                    ),
                    onSelect = { viewModel.setGlassStyle(it); activePicker = null },
                )

                SettingsPicker.ENGINE -> OptionSheetContent(
                    title = "解码模式",
                    options = listOf(
                        Triple(PlayerEngineType.LIBMPV, "libmpv 兼容优先", prefs.playerEngine == PlayerEngineType.LIBMPV),
                        Triple(PlayerEngineType.MEDIA3, "Media3 省电优先", prefs.playerEngine == PlayerEngineType.MEDIA3),
                    ),
                    onSelect = { viewModel.setPlayerEngine(it); activePicker = null },
                )

                SettingsPicker.SKIP_INTRO -> OptionSheetContent(
                    title = "跳过片头",
                    options = listOf(0, 15, 30, 90).map { s ->
                        Triple(s, if (s == 0) "关闭" else "跳过前 $s 秒", prefs.skipIntroSec == s)
                    },
                    onSelect = { viewModel.setSkipIntroSec(it); activePicker = null },
                )

                SettingsPicker.CACHE -> OptionSheetContent(
                    title = "流式缓存",
                    options = listOf(128, 256, 512).map { mb ->
                        Triple(mb, "$mb MB", prefs.cacheSizeMb == mb)
                    },
                    onSelect = { viewModel.setCacheSizeMb(it); activePicker = null },
                )

                SettingsPicker.TORRENT_ENGINE -> OptionSheetContent(
                    title = "下载引擎",
                    options = listOf(
                        Triple(TorrentEngineType.LOCAL_JLIBTORRENT, "内置 jlibtorrent（默认）", prefs.torrentEngine == TorrentEngineType.LOCAL_JLIBTORRENT),
                        Triple(TorrentEngineType.REMOTE_TORRSERVER, "远端 TorrServer", prefs.torrentEngine == TorrentEngineType.REMOTE_TORRSERVER),
                    ),
                    onSelect = { viewModel.setTorrentEngine(it); activePicker = null },
                )

                null -> Unit
            }
        }

        // Proxy Config Sheet (for PROXY_REQUIRED international sources)
        var proxyEnabled by remember(prefs, showProxySheet) { mutableStateOf(prefs.proxyEnabled) }
        var proxyType by remember(prefs, showProxySheet) { mutableStateOf(prefs.proxyType) }
        var proxyHost by remember(prefs, showProxySheet) { mutableStateOf(prefs.proxyHost) }
        var proxyPort by remember(prefs, showProxySheet) { mutableStateOf(prefs.proxyPort.toString()) }

        MagnetGlassBottomSheet(visible = showProxySheet, onDismissRequest = { showProxySheet = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("网络代理（国际源）", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        MagnetSatinSwitch(checked = proxyEnabled, onCheckedChange = { proxyEnabled = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("HTTP", "SOCKS5").forEach { t ->
                            val selected = proxyType.equals(t, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) colors.actionBg else colors.bgRecessed)
                                    .clickable { proxyType = t }
                                    .padding(horizontal = 16.dp, vertical = 7.dp),
                            ) {
                                Text(t, color = if (selected) colors.actionFg else colors.inkSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProxyInputBox(
                            value = proxyHost,
                            onValueChange = { proxyHost = it },
                            placeholder = "127.0.0.1",
                            modifier = Modifier.weight(2f),
                        )
                        ProxyInputBox(
                            value = proxyPort,
                            onValueChange = { proxyPort = it.filter(Char::isDigit) },
                            placeholder = "7890",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(colors.actionBg)
                            .clickable {
                                val port = proxyPort.toIntOrNull() ?: 7890
                                viewModel.saveProxy(proxyEnabled, proxyType, proxyHost, port)
                                Toast.makeText(context, "代理设置已保存", Toast.LENGTH_SHORT).show()
                                showProxySheet = false
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("保存", color = colors.actionFg, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
        }

        // In-App Update Frosted Glass Sheet (Check / Download / Verify / Install)
        MagnetGlassBottomSheet(visible = showUpdateSheet, onDismissRequest = { showUpdateSheet = false }) {
            UpdateSheetContent(
                currentVersion = currentVersion,
                state = updateState,
                onRecheck = { viewModel.checkUpdates(currentVersion) },
                onSelectCandidate = viewModel::selectUpdateCandidate,
                onDownload = viewModel::downloadUpdate,
                onCancelDownload = viewModel::cancelUpdateDownload,
                onInstall = { file ->
                    when (val res = viewModel.installDownloadedUpdate(context, file)) {
                        InstallLaunchResult.Launched -> showUpdateSheet = false
                        InstallLaunchResult.NeedsUnknownSourcesPermission -> {
                            Toast.makeText(context, "请允许 MagnetFlow 安装应用，授权后返回再点「立即安装」", Toast.LENGTH_LONG).show()
                        }
                        is InstallLaunchResult.VerificationFailed -> {
                            Toast.makeText(context, res.reason, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onOpenBrowser = { url ->
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                },
            )
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = MagnetTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
    ) {
        Text(
            text = title,
            color = colors.inkMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
        )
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
}

@Composable
private fun SettingsPickerRow(
    icon: ImageVector,
    title: String,
    value: String,
    isFirst: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    if (!isFirst) {
        Box(Modifier.fillMaxWidth().padding(start = 52.dp).height(0.5.dp).background(colors.hairline))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(icon, null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
            Text(title, color = colors.inkPrimary, fontSize = 14.5.sp)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = value,
                color = colors.inkMuted,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp).tnum(),
            )
            OpticalChevronRight(tint = colors.inkMuted)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    isFirst: Boolean = false,
) {
    val colors = MagnetTheme.colors
    if (!isFirst) {
        Box(Modifier.fillMaxWidth().padding(start = 52.dp).height(0.5.dp).background(colors.hairline))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(icon, null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
            Text(title, color = colors.inkPrimary, fontSize = 14.5.sp)
        }
        MagnetSatinSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> OptionSheetContent(
    title: String,
    options: List<Triple<T, String, Boolean>>,
    onSelect: (T) -> Unit,
) {
    val colors = MagnetTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Text(title, color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
        options.forEach { (value, label, selected) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) colors.accentSoft else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                if (selected) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ProxyInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = MagnetTheme.colors
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgRecessed)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text(placeholder, color = colors.inkMuted, fontSize = 13.sp)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.inkPrimary, fontSize = 13.sp).tnum(),
            cursorBrush = SolidColor(colors.inkPrimary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun UpdateSheetContent(
    currentVersion: String,
    state: InAppUpdateState,
    onRecheck: () -> Unit,
    onSelectCandidate: (com.magnetflow.core.updater.ReleaseUpdateInfo) -> Unit,
    onDownload: (com.magnetflow.core.updater.ReleaseUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: (java.io.File) -> Unit,
    onOpenBrowser: (String) -> Unit,
) {
    val colors = MagnetTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("应用更新", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)

        when (state) {
            InAppUpdateState.Idle,
            InAppUpdateState.Checking -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                ) {
                    CircularProgressIndicator(
                        color = colors.inkPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Text("正在检查 GitHub Releases…", color = colors.inkSecondary, fontSize = 13.5.sp)
                }
            }

            is InAppUpdateState.UpToDate -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.bgRecessed)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Check, null, tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "当前已是最新版本 v${state.currentVersion}",
                        color = colors.inkPrimary,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp).tnum(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .clickable(onClick = onRecheck),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("重新检查", color = colors.inkPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                }
            }

            is InAppUpdateState.UpdateAvailable -> {
                val sel = state.selected
                if (state.candidates.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.candidates.forEach { cand ->
                            val active = cand.versionTag == sel.versionTag
                            val label = if (cand.isPrerelease) "预览版 ${cand.versionTag}" else "正式版 ${cand.versionTag}"
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) colors.actionBg else colors.bgRecessed)
                                    .clickable { onSelectCandidate(cand) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.actionFg else colors.inkSecondary,
                                    style = MaterialTheme.typography.labelMedium.tnum(),
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "发现新版本 ${sel.versionTag}",
                        color = colors.inkPrimary,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tnum(),
                    )
                    if (sel.apkSizeBytes > 0L) {
                        Text(
                            text = formatUpdateBytes(sel.apkSizeBytes),
                            color = colors.inkMuted,
                            style = MaterialTheme.typography.labelMedium.tnum(),
                        )
                    }
                }
                if (sel.releaseNotes.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.bgRecessed)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Text(sel.releaseNotes, color = colors.inkSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(colors.actionBg)
                            .clickable { onDownload(sel) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("下载并安装", color = colors.actionFg, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (sel.htmlUrl.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable { onOpenBrowser(sel.htmlUrl) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("浏览器", color = colors.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            is InAppUpdateState.Downloading -> {
                val progress = if (state.totalBytes > 0L) {
                    (state.downloadedBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "正在下载 ${state.info.versionTag}",
                        color = colors.inkPrimary,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium).tnum(),
                    )
                    Text(
                        text = if (state.totalBytes > 0L) "${(progress * 100).toInt()}%" else "…",
                        color = colors.inkSecondary,
                        style = MaterialTheme.typography.bodySmall.tnum(),
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    color = colors.progress,
                    trackColor = colors.bgRecessed,
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${formatUpdateBytes(state.downloadedBytes)} / ${formatUpdateBytes(state.totalBytes)}",
                        color = colors.inkMuted,
                        style = MaterialTheme.typography.labelMedium.tnum(),
                    )
                    Text(
                        text = "${formatUpdateBytes(state.speedBytesPerSec)}/s",
                        color = colors.inkMuted,
                        style = MaterialTheme.typography.labelMedium.tnum(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .clickable(onClick = onCancelDownload),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("取消下载", color = colors.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }

            is InAppUpdateState.ReadyToInstall -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.bgRecessed)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Check, null, tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${state.info.versionTag} 已下载完成（${formatUpdateBytes(state.apkFile.length())}）",
                        color = colors.inkPrimary,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp).tnum(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(colors.actionBg)
                        .clickable { onInstall(state.apkFile) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("立即安装", color = colors.actionFg, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            is InAppUpdateState.Error -> {
                Text(state.message, color = colors.inkSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(colors.actionBg)
                            .clickable(onClick = onRecheck),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("重试", color = colors.actionFg, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    state.fallbackUrl?.let { url ->
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable { onOpenBrowser(url) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("浏览器打开", color = colors.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

private fun formatUpdateBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) "%.1f MB".format(mb) else "${(bytes / 1024.0).toInt()} KB"
}
