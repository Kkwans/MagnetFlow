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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import com.magnetflow.core.designsystem.theme.MagnetSemanticColors
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.SourceAccessRegion
import com.magnetflow.core.model.SourceStatus

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SourcesScreen(
    onOpenSourceDetail: (sourceId: String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SourcesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val windowLayout = LocalMagnetWindowLayout.current
    val context = LocalContext.current

    var showImportSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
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

    val rawPingProgress = if (state.pingTotal > 0) {
        (state.pingCompleted.toFloat() / state.pingTotal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val pingProgress by animateFloatAsState(
        targetValue = rawPingProgress,
        animationSpec = tween(240),
        label = "ping_progress",
    )

    Box(modifier = modifier.fillMaxSize().background(colors.bgCanvas)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (windowLayout.useNavigationRail) 36.dp else 108.dp),
        ) {
            // Clean v10 Header: title + compact actions (Ping, Import, More)
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("搜索源", color = colors.inkPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "已启用 ${state.enabledCount}/${state.allSources.size} · 直连 ${state.cnCount} · 代理 ${state.proxyCount}",
                            color = colors.inkMuted,
                            style = MaterialTheme.typography.bodySmall.tnum(),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable(onClick = viewModel::pingAllSources)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (state.isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(11.dp),
                                    strokeWidth = 1.5.dp,
                                    color = colors.inkSecondary,
                                )
                                Text(
                                    text = "${state.pingCompleted}/${state.pingTotal}",
                                    color = colors.inkSecondary,
                                    style = MaterialTheme.typography.labelMedium.tnum(),
                                )
                            } else {
                                Icon(Icons.Rounded.Speed, null, tint = colors.inkSecondary, modifier = Modifier.size(14.dp))
                                Text("测速", color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(colors.actionBg)
                                .clickable { showImportSheet = true }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("导入", color = colors.actionFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable { showMoreSheet = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.MoreHoriz, "更多操作", tint = colors.inkSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Single-Row Filter + Reorder Toggle
            item(key = "filter_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(SourceFilter.entries, key = { it.name }) { filter ->
                            val active = state.filter == filter
                            val count = when (filter) {
                                SourceFilter.ALL -> state.allSources.size
                                SourceFilter.CN_DIRECT -> state.cnCount
                                SourceFilter.PROXY_REQUIRED -> state.proxyCount
                                SourceFilter.ENABLED -> state.enabledCount
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) colors.actionBg else Color.Transparent)
                                    .clickable { viewModel.selectFilter(filter) }
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "${filter.label} $count",
                                    color = if (active) colors.actionFg else colors.inkSecondary,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium).tnum(),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (state.isReorderMode) colors.actionBg else Color.Transparent)
                            .clickable(onClick = viewModel::toggleReorderMode)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = "排序",
                            tint = if (state.isReorderMode) colors.actionFg else colors.inkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (state.isReorderMode) "完成" else "排序",
                            color = if (state.isReorderMode) colors.actionFg else colors.inkMuted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Smooth Zero-Flicker Ping Progress Bar
            item(key = "ping_progress") {
                AnimatedVisibility(
                    visible = state.isTesting,
                    enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                    exit = shrinkVertically(tween(200)) + fadeOut(tween(150)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp, color = colors.inkSecondary)
                                Text("测速中", color = colors.inkMuted, fontSize = 11.sp)
                            }
                            Text(
                                text = "${state.pingCompleted} / ${state.pingTotal}",
                                color = colors.inkMuted,
                                style = MaterialTheme.typography.labelMedium.tnum(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                        scaleX = pingProgress.coerceAtLeast(0.02f)
                                    }
                                    .background(colors.inkPrimary),
                            )
                        }
                    }
                }
            }

            // Grouped Sources (real LazyColumn items with stable keys for zero-flicker updates)
            if (windowLayout.useDualPane) {
                val pairs = state.filteredSources.chunked(2)
                items(
                    count = pairs.size,
                    key = { idx -> "pair_${pairs[idx].joinToString("_") { it.id }}" },
                ) { idx ->
                    val pair = pairs[idx]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 12.dp),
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
                                    isPinging = source.id in state.pingingIds,
                                    isReorderMode = state.isReorderMode,
                                    onOpenDetail = { onOpenSourceDetail(source.id) },
                                    onToggle = { enabled -> viewModel.toggleSource(source.id, enabled) },
                                    onUnlock = { cfUnlockTarget = source },
                                    onMoveUp = { viewModel.moveSource(source.id, -1) },
                                    onMoveDown = { viewModel.moveSource(source.id, 1) },
                                    onPinTop = { viewModel.pinToTop(source.id) },
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                val list = state.filteredSources
                items(
                    count = list.size,
                    key = { idx -> list[idx].id },
                ) { idx ->
                    val source = list[idx]
                    val isFirst = idx == 0
                    val isLast = idx == list.lastIndex
                    val shape = when {
                        isFirst && isLast -> RoundedCornerShape(20.dp)
                        isFirst -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                        isLast -> RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
                        else -> RoundedCornerShape(0.dp)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .padding(horizontal = 16.dp)
                            .clip(shape)
                            .background(colors.bgSurface),
                    ) {
                        if (!isFirst) {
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
                            isPinging = source.id in state.pingingIds,
                            isReorderMode = state.isReorderMode,
                            onOpenDetail = { onOpenSourceDetail(source.id) },
                            onToggle = { enabled -> viewModel.toggleSource(source.id, enabled) },
                            onUnlock = { cfUnlockTarget = source },
                            onMoveUp = { viewModel.moveSource(source.id, -1) },
                            onMoveDown = { viewModel.moveSource(source.id, 1) },
                            onPinTop = { viewModel.pinToTop(source.id) },
                        )
                    }
                }
            }
        }

        // More Actions Overflow Glass Sheet (v15 clean secondary actions)
        MagnetGlassBottomSheet(visible = showMoreSheet, onDismissRequest = { showMoreSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                Text("搜索源管理", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { viewModel.setAutoSortByLatencyDisplay(!state.autoSortByLatencyDisplay) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("测速后按延迟自动排序", color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("仅调整列表展示顺序，不改变搜索优先级", color = colors.inkMuted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    MagnetSatinSwitch(
                        checked = state.autoSortByLatencyDisplay,
                        onCheckedChange = viewModel::setAutoSortByLatencyDisplay,
                    )
                }
                Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(0.5.dp).background(colors.hairline))
                MoreActionRow(Icons.Rounded.Sort, "按测速延迟永久重排优先级") {
                    showMoreSheet = false
                    viewModel.sortByLatency {
                        Toast.makeText(context, "已按延迟从快到慢排序", Toast.LENGTH_SHORT).show()
                    }
                }
                MoreActionRow(
                    icon = Icons.Rounded.WifiOff,
                    label = if (state.failedCount > 0) "关闭 ${state.failedCount} 个超时/异常源" else "关闭超时/异常源",
                    tint = if (state.failedCount > 0) MagnetSemanticColors.error(colors.isDark) else colors.inkSecondary,
                ) {
                    showMoreSheet = false
                    viewModel.disableFailedSources { count ->
                        Toast.makeText(
                            context,
                            if (count > 0) "已关闭 $count 个无响应源" else "当前没有超时或异常源",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
                MoreActionRow(Icons.Rounded.Public, "仅启用国内直连源") {
                    showMoreSheet = false
                    viewModel.enableOnlyCnDirect()
                    Toast.makeText(context, "已切换为仅开启国内直连源", Toast.LENGTH_SHORT).show()
                }
                MoreActionRow(Icons.Rounded.Speed, "全部开启") {
                    showMoreSheet = false
                    viewModel.enableAllSources()
                    Toast.makeText(context, "已开启全部搜索源", Toast.LENGTH_SHORT).show()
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
                                    CookieManager.getInstance().flush()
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
private fun MoreActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MagnetTheme.colors.inkSecondary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Text(label, color = if (tint == MagnetSemanticColors.error(MagnetTheme.colors.isDark)) tint else MagnetTheme.colors.inkPrimary, fontSize = 14.sp)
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
    isPinging: Boolean,
    isReorderMode: Boolean,
    onOpenDetail: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onUnlock: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onPinTop: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val isProxy = source.accessRegion == SourceAccessRegion.PROXY_REQUIRED.name
    val domain = source.activeMirror.removePrefix("https://").removePrefix("http://").trimEnd('/')

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isReorderMode, onClick = onOpenDetail)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isReorderMode) {
            Icon(Icons.Rounded.DragHandle, null, tint = colors.inkMuted, modifier = Modifier.size(18.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = source.name,
                    color = colors.inkPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isProxy) "需代理" else "直连",
                    color = colors.inkMuted,
                    fontSize = 11.sp,
                )
            }
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SourceLatencyInline(
                    status = source.status,
                    latencyMs = source.latencyMs,
                    isPinging = isPinging,
                )
                Text(
                    text = domain,
                    color = colors.inkMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (isReorderMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .clickable(onClick = onPinTop),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.VerticalAlignTop, "置顶", tint = colors.inkPrimary, modifier = Modifier.size(15.dp))
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .clickable(onClick = onMoveUp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.KeyboardArrowUp, "上移", tint = colors.inkSecondary, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .clickable(onClick = onMoveDown),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "下移", tint = colors.inkSecondary, modifier = Modifier.size(16.dp))
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (source.status == SourceStatus.CF_BLOCKED.name) {
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(colors.bgRecessed)
                            .clickable(onClick = onUnlock)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("验证 ↗", color = colors.inkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
                MagnetSatinSwitch(
                    checked = source.enabled,
                    onCheckedChange = onToggle,
                )
            }
        }
    }
}

@Composable
internal fun SourceLatencyInline(
    status: String,
    latencyMs: Long?,
    isPinging: Boolean,
) {
    val colors = MagnetTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when {
            isPinging -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(10.dp),
                    strokeWidth = 1.5.dp,
                    color = colors.inkMuted,
                )
                Text("测速中", color = colors.inkMuted, fontSize = 11.5.sp)
            }

            status == SourceStatus.TIMEOUT.name || status == SourceStatus.ERROR.name -> {
                val c = MagnetSemanticColors.error(colors.isDark)
                Box(Modifier.size(5.5.dp).clip(CircleShape).background(c))
                Text(
                    text = if (status == SourceStatus.TIMEOUT.name) "超时" else "异常",
                    color = c,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            status == SourceStatus.CF_BLOCKED.name -> {
                val c = MagnetSemanticColors.mid(colors.isDark)
                Box(Modifier.size(5.5.dp).clip(CircleShape).background(c))
                Text("待验证", color = c, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            }

            latencyMs != null -> {
                val c = MagnetSemanticColors.latencyColor(latencyMs, colors.isDark)
                Box(Modifier.size(5.5.dp).clip(CircleShape).background(c))
                Text(
                    text = "${latencyMs}ms",
                    color = c,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium).tnum(),
                )
            }

            else -> {
                Text("未测速", color = colors.inkMuted, fontSize = 11.5.sp)
            }
        }
    }
}
