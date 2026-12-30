package com.magnetflow.feature.sources

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.component.MagnetSatinSwitch
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.SourceAccessRegion
import com.magnetflow.core.model.SourceStatus

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SourcesScreen(
    modifier: Modifier = Modifier,
    viewModel: SourcesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val windowLayout = LocalMagnetWindowLayout.current
    val context = LocalContext.current

    var showImportSheet by remember { mutableStateOf(false) }
    var showGuideSheet by remember { mutableStateOf(false) }
    var importUrl by remember { mutableStateOf("") }
    var cfUnlockTarget by remember { mutableStateOf<SearchSourceEntity?>(null) }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull().orEmpty()
            viewModel.importFromJsonOrUrl(content) { count, err ->
                Toast.makeText(
                    context,
                    if (err == null) "已导入 $count 个搜索源" else err,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(colors.bgCanvas)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (windowLayout.useNavigationRail) 36.dp else 108.dp),
        ) {
            // Header — 1:1 with prototype renderSources()
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("搜索源", color = colors.inkPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "已启用 ${state.enabledCount} / ${state.allSources.size} · 直连 ${state.cnCount} · 需代理 ${state.proxyCount}",
                            color = colors.inkMuted,
                            style = MaterialTheme.typography.bodySmall.tnum(),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable(enabled = !state.isTesting, onClick = viewModel::pingAllSources)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (state.isTesting) "测速中…" else "测速",
                                color = colors.inkSecondary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(colors.actionBg)
                                .clickable { showImportSheet = true }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("导入", color = colors.actionFg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Region Filter Chips + Quick Toggles
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(SourceFilter.entries) { filter ->
                            val active = state.filter == filter
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) colors.actionBg else colors.bgRecessed)
                                    .clickable { viewModel.selectFilter(filter) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = filter.label,
                                    color = if (active) colors.actionFg else colors.inkSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            // Quick batch region bar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.bgRecessed)
                            .clickable {
                                viewModel.enableOnlyCnDirect()
                                Toast.makeText(context, "已切换为仅开启国内直连源", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("仅开国内直连", color = colors.inkSecondary, fontSize = 11.5.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.bgRecessed)
                            .clickable {
                                viewModel.enableAllSources()
                                Toast.makeText(context, "已开启全部搜索源", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("全部开启", color = colors.inkSecondary, fontSize = 11.5.sp)
                    }
                }
            }

            // Grouped Sources (2-column grid on tablets >= 840dp, grouped rounded list on phones)
            item {
                if (windowLayout.useDualPane) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        state.filteredSources.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { source ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(colors.bgSurface)
                                            .border(0.5.dp, colors.hairline, RoundedCornerShape(18.dp)),
                                    ) {
                                        SourceItemRow(
                                            source = source,
                                            onToggle = { enabled -> viewModel.toggleSource(source.id, enabled) },
                                            onUnlock = { cfUnlockTarget = source },
                                        )
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.bgSurface)
                            .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp)),
                    ) {
                        state.filteredSources.forEachIndexed { idx, source ->
                            if (idx > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp)
                                        .height(0.5.dp)
                                        .background(colors.hairline),
                                )
                            }
                            SourceItemRow(
                                source = source,
                                onToggle = { enabled -> viewModel.toggleSource(source.id, enabled) },
                                onUnlock = { cfUnlockTarget = source },
                            )
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showGuideSheet = true }
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("国内直连与海外代理源说明", color = colors.inkMuted, fontSize = 12.5.sp)
                }
            }
        }

        // 4-Way Import Wizard Sheet
        MagnetGlassBottomSheet(visible = showImportSheet, onDismissRequest = { showImportSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("导入搜索源", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)

                ImportOptionTile(
                    icon = Icons.Rounded.ContentPaste,
                    title = "从剪贴板导入",
                    subtitle = "识别已复制的 JSON 规则或订阅链接",
                ) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    viewModel.importFromJsonOrUrl(text) { count, err ->
                        showImportSheet = false
                        Toast.makeText(context, if (err == null) "已从剪贴板导入 $count 个源" else err, Toast.LENGTH_SHORT).show()
                    }
                }

                ImportOptionTile(
                    icon = Icons.Rounded.Description,
                    title = "导入本地文件",
                    subtitle = "选择手机中的 .json 规则包",
                ) {
                    showImportSheet = false
                    openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.bgRecessed)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("在线更新链接", color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(colors.bgCanvas)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (importUrl.isEmpty()) {
                                Text("粘贴规则链接", color = colors.inkMuted, fontSize = 12.5.sp)
                            }
                            BasicTextField(
                                value = importUrl,
                                onValueChange = { importUrl = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.inkPrimary, fontSize = 12.5.sp),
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
                                    viewModel.importFromJsonOrUrl(importUrl) { count, err ->
                                        if (err == null) {
                                            showImportSheet = false
                                            importUrl = ""
                                            Toast.makeText(context, "已同步 $count 个搜索源", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("导入", color = colors.actionFg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                ImportOptionTile(
                    icon = Icons.Rounded.QrCodeScanner,
                    title = "扫码导入",
                    subtitle = "扫描包含订阅链接的二维码后粘贴到上方",
                ) {
                    Toast.makeText(context, "请使用系统扫码复制规则链接后点击「从剪贴板导入」", Toast.LENGTH_LONG).show()
                }
            }
        }

        // Guide Sheet
        MagnetGlassBottomSheet(visible = showGuideSheet, onDismissRequest = { showGuideSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("搜索源说明", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("• 直连：中国内地网络环境下可直接尝试访问的站点与镜像。", color = colors.inkSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Text("• 需代理：ThePirateBay、Nyaa、动漫花园、1337x、YTS、Torrents-CSV 等国际源，建议在「设置 → 网络代理」填入 HTTP/SOCKS5 代理后启用。", color = colors.inkSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Text("• 去验证：站点触发 Cloudflare 人机验证时，点击「去验证」完成一次确认即可自动记住 Cookie。", color = colors.inkSecondary, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        // Built-in WebView Cloudflare Unlock Overlay
        val unlockTarget = cfUnlockTarget
        if (unlockTarget != null) {
            var webViewRef by remember(unlockTarget.id) { mutableStateOf<WebView?>(null) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bgCanvas)
                    .statusBarsPadding(),
            ) {
                MagnetGlassSurface(modifier = Modifier.fillMaxWidth(), role = GlassRole.BAR, showBorder = false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(22.dp).clickable { cfUnlockTarget = null },
                        )
                        Text(unlockTarget.name, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.actionBg)
                                .clickable {
                                    val wv = webViewRef
                                    val cookie = CookieManager.getInstance().getCookie(unlockTarget.activeMirror)
                                    val ua = wv?.settings?.userAgentString
                                    viewModel.onCloudflareUnlocked(unlockTarget, cookie, ua)
                                    Toast.makeText(context, "已同步验证 Cookie", Toast.LENGTH_SHORT).show()
                                    cfUnlockTarget = null
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text("验证完成", color = colors.actionFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = WebViewClient()
                            loadUrl(unlockTarget.activeMirror)
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun ImportOptionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bgRecessed)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
            Column {
                Text(title, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = colors.inkMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        OpticalChevronRight(tint = colors.inkMuted)
    }
}

@Composable
private fun SourceItemRow(
    source: SearchSourceEntity,
    onToggle: (Boolean) -> Unit,
    onUnlock: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val isProxy = source.accessRegion == SourceAccessRegion.PROXY_REQUIRED.name
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = source.name,
                    color = colors.inkPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (isProxy) "需代理" else "直连",
                        color = if (isProxy) colors.accent else colors.inkSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (source.status == SourceStatus.CF_BLOCKED.name) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentSoft)
                            .clickable(onClick = onUnlock)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "去验证",
                            color = colors.inkPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            Text(
                text = buildString {
                    append(source.activeMirror.removePrefix("https://").removePrefix("http://"))
                    source.latencyMs?.let { append(" · ${it}ms") }
                    if (source.status == SourceStatus.TIMEOUT.name) append(" · 超时")
                    if (source.status == SourceStatus.ERROR.name) append(" · 异常")
                },
                color = colors.inkMuted,
                style = MaterialTheme.typography.bodySmall.tnum(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        MagnetSatinSwitch(
            checked = source.enabled,
            onCheckedChange = onToggle,
        )
    }
}
