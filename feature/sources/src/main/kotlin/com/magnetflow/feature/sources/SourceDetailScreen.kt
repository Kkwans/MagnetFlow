package com.magnetflow.feature.sources

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.magnetflow.core.designsystem.component.MagnetSatinSwitch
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
fun SourceDetailScreen(
    sourceId: String,
    onBack: () -> Unit,
    onRerunSearch: (query: String) -> Unit,
    onOpenVerify: (sourceId: String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SourceDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val context = LocalContext.current
    var showVerifyWebView by remember { mutableStateOf(false) }
    var showRankSheet by remember { mutableStateOf(false) }

    LaunchedEffect(sourceId) {
        viewModel.load(sourceId)
    }

    val source = state.source
    val domain = source?.activeMirror?.removePrefix("https://")?.removePrefix("http://")?.trimEnd('/').orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
            .navigationBarsPadding(),
    ) {
        // Sticky Top Bar
        MagnetGlassSurface(modifier = Modifier.fillMaxWidth(), role = GlassRole.BAR, showBorder = false) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = source?.name ?: "搜索源详情",
                                color = colors.inkPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (domain.isNotBlank()) {
                                Text(
                                    text = domain,
                                    color = colors.inkMuted,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (source != null) {
                        MagnetSatinSwitch(
                            checked = source.enabled,
                            onCheckedChange = viewModel::toggleEnabled,
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))
            }
        }

        if (source == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("未找到该搜索源", color = colors.inkMuted, fontSize = 13.5.sp)
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Connectivity Summary Card + 3-column typographic metric strip
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.bgSurface)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("当前连通性", color = colors.inkMuted, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            SourceLatencyInline(
                                status = source.status,
                                latencyMs = source.latencyMs,
                                isPinging = state.isPinging,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (source.status == SourceStatus.CF_BLOCKED.name) {
                                Box(
                                    modifier = Modifier
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .background(colors.bgRecessed)
                                        .clickable { onOpenVerify(source.id) }
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "去验证 ↗",
                                        color = colors.inkPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.actionBg)
                                    .clickable(enabled = !state.isPinging, onClick = viewModel::pingNow)
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (state.isPinging) "测速中…" else "立即测速",
                                    color = colors.actionFg,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp)
                            .height(0.5.dp)
                            .background(colors.hairline),
                    )

                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricCell(
                            value = state.avgLatencyMs?.let { "${it}ms" } ?: "--",
                            label = "平均耗时",
                            modifier = Modifier.weight(1f),
                        )
                        Box(Modifier.width(0.5.dp).height(34.dp).background(colors.hairline))
                        MetricCell(
                            value = state.totalResults.toString(),
                            label = "历史命中",
                            modifier = Modifier.weight(1f),
                        )
                        Box(Modifier.width(0.5.dp).height(34.dp).background(colors.hairline))
                        MetricCell(
                            value = "${state.successRate}%",
                            label = "成功率",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Basic Info
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "基本信息",
                        color = colors.inkMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.bgSurface)
                            .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp)),
                    ) {
                        InfoRow(
                            label = "网络类型",
                            value = if (source.accessRegion == SourceAccessRegion.CN_DIRECT.name) "国内直连" else "需代理",
                        )
                        Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(colors.hairline))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showRankSheet = true }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("显示顺序", color = colors.inkSecondary, fontSize = 13.5.sp)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "第 ${state.priorityRank} 位 / 共 ${state.totalSourceCount} 位",
                                    color = colors.inkPrimary,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium).tnum(),
                                )
                                Icon(Icons.Rounded.ChevronRight, null, tint = colors.inkMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                        Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(colors.hairline))
                        val isBuiltIn = source.id.startsWith("src_") || source.id.startsWith("api_") || source.id.startsWith("rss_") || source.id.startsWith("agg_")
                        InfoRow(
                            label = "来源类型",
                            value = if (isBuiltIn) "内置规则" else "自定义导入",
                        )
                    }
                }
            }

            // Full Per-Source Search History
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("历史搜索记录", color = colors.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        if (state.logs.isNotEmpty()) {
                            Text(
                                text = "清空",
                                color = colors.inkMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable(onClick = viewModel::clearHistory),
                            )
                        }
                    }

                    if (state.logs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(colors.bgSurface)
                                .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp))
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("暂无搜索记录", color = colors.inkMuted, fontSize = 13.sp)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(colors.bgSurface)
                                .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp)),
                        ) {
                            state.logs.forEachIndexed { idx, log ->
                                if (idx > 0) {
                                    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(colors.hairline))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onRerunSearch(log.query) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(
                                            text = log.query,
                                            color = colors.inkPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${formatDetailLogTime(log.timestamp)} · ${log.latencyMs}ms",
                                            color = colors.inkMuted,
                                            style = MaterialTheme.typography.labelMedium.tnum(),
                                            modifier = Modifier.padding(top = 2.dp),
                                        )
                                    }
                                    val statusLabel = when (log.status) {
                                        SourceStatus.OK.name -> if (log.resultCount > 0) "${log.resultCount} 条" else "无结果"
                                        SourceStatus.CF_BLOCKED.name -> "待验证"
                                        else -> "超时"
                                    }
                                    val statusColor = when (log.status) {
                                        SourceStatus.OK.name -> if (log.resultCount > 0) colors.inkPrimary else colors.inkMuted
                                        SourceStatus.CF_BLOCKED.name -> MagnetSemanticColors.mid(colors.isDark)
                                        else -> MagnetSemanticColors.error(colors.isDark)
                                    }
                                    Text(
                                        text = statusLabel,
                                        color = statusColor,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium).tnum(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    MagnetGlassBottomSheet(visible = showRankSheet, onDismissRequest = { showRankSheet = false }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("调整显示顺序", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("选择该搜索源在列表与搜索结果标签栏中的位置", color = colors.inkMuted, fontSize = 12.sp)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.sheetCardBg),
            ) {
                items((1..state.totalSourceCount).toList()) { rank ->
                    if (rank > 1) {
                        Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(colors.hairline))
                    }
                    val active = rank == state.priorityRank
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.moveToRank(rank)
                                showRankSheet = false
                                Toast.makeText(context, "已调整到第 $rank 位", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (rank == 1) "第 1 位（置顶）" else "第 $rank 位",
                            color = colors.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        if (active) {
                            Icon(Icons.Rounded.Check, null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showVerifyWebView && source != null && source.activeMirror.isNotBlank()) {
        val targetSource = source
        var webViewRef by remember(targetSource.id) { mutableStateOf<WebView?>(null) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgCanvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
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
                        modifier = Modifier.size(22.dp).clickable { showVerifyWebView = false },
                    )
                    Text(targetSource.name, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.actionBg)
                            .clickable {
                                CookieManager.getInstance().flush()
                                val cookie = CookieManager.getInstance().getCookie(targetSource.activeMirror)
                                val ua = webViewRef?.settings?.userAgentString
                                viewModel.onCloudflareUnlocked(targetSource, cookie, ua)
                                Toast.makeText(context, "已同步验证 Cookie", Toast.LENGTH_SHORT).show()
                                showVerifyWebView = false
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
                        loadUrl(targetSource.activeMirror)
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun MetricCell(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = MagnetTheme.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = colors.inkPrimary,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold).tnum(),
            textAlign = TextAlign.Center,
        )
        Text(
            text = label,
            color = colors.inkMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = colors.inkSecondary, fontSize = 13.5.sp)
        Text(value, color = colors.inkPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
    }
}

private fun formatDetailLogTime(timestampMs: Long): String = runCatching {
    val dt = java.time.Instant.ofEpochMilli(timestampMs)
        .atZone(java.time.ZoneId.systemDefault())
        .toLocalDateTime()
    "%02d/%02d %02d:%02d".format(dt.monthValue, dt.dayOfMonth, dt.hour, dt.minute)
}.getOrDefault("")
