package com.magnetflow.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.magnetflow.core.database.entity.DownloadTaskEntity
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.DownloadStatus
import com.magnetflow.core.search.InfoHashNormalizer
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    initialTab: Int = 0,
    onOpenDetail: (infoHash: String, magnetUri: String) -> Unit,
    onOpenPlayer: (infoHash: String, fileIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = initialTab.coerceIn(0, 2), pageCount = { 3 })
    var actionTask by remember { mutableStateOf<DownloadTaskEntity?>(null) }

    Box(modifier = modifier.fillMaxSize().background(colors.bgCanvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header + Sliding Segmented Capsule synced with HorizontalPager
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 12.dp),
            ) {
                Text(
                    text = "片库",
                    color = colors.inkPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(12.dp))
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .padding(4.dp),
                ) {
                    val segmentWidth = maxWidth / 3f
                    val progress = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 2f)

                    // Sliding capsule thumb tracking finger swipe in real time
                    Box(
                        modifier = Modifier
                            .width(segmentWidth)
                            .fillMaxHeight()
                            .graphicsLayer {
                                translationX = segmentWidth.toPx() * progress
                            }
                            .shadow(elevation = 1.dp, shape = CircleShape, clip = false)
                            .clip(CircleShape)
                            .background(colors.bgSurface),
                    )

                    Row(modifier = Modifier.fillMaxSize()) {
                        listOf(
                            "收藏 ${state.favorites.size}",
                            "下载 ${state.downloads.size}",
                            "历史",
                        ).forEachIndexed { idx, label ->
                            val active = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.inkPrimary else colors.inkSecondary,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    ).tnum(),
                                )
                            }
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { page ->
                when (page) {
                    0 -> {
                        if (state.favorites.isEmpty()) {
                            EmptyHint("暂无收藏")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 104.dp),
                            ) {
                                itemsIndexed(state.favorites, key = { _, it -> it.infoHash }) { idx, bm ->
                                    if (idx > 0) {
                                        Box(Modifier.fillMaxWidth().padding(start = 76.dp).height(0.5.dp).background(colors.hairline))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenDetail(bm.infoHash, bm.magnetUri) }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        ThumbBox(url = bm.coverUrl, dimmed = false, onClick = null)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bm.title, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                text = listOfNotNull(formatLibBytes(bm.sizeBytes).takeIf { bm.sizeBytes > 0L }, bm.sourceName.takeIf { it.isNotBlank() }).joinToString(" · "),
                                                color = colors.inkMuted,
                                                style = MaterialTheme.typography.bodySmall.tnum(),
                                                modifier = Modifier.padding(top = 2.dp),
                                            )
                                        }
                                        OpticalChevronRight(tint = colors.inkMuted)
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (state.downloads.isEmpty()) {
                            EmptyHint("暂无下载任务")
                        } else {
                            val activeTasks = state.downloads.filter { it.status == DownloadStatus.DOWNLOADING.name }
                            val unfinished = state.downloads.filter { it.status != DownloadStatus.COMPLETED.name }
                            val totalSpeed = activeTasks.sumOf { state.liveSpeeds[it.id] ?: 0L }
                            val summary = when {
                                activeTasks.isNotEmpty() -> "${activeTasks.size} 项下载中 · ${formatLibSpeed(totalSpeed)}"
                                unfinished.isNotEmpty() -> "${unfinished.size} 项已暂停"
                                else -> "全部已完成 (${state.downloads.size})"
                            }

                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 104.dp),
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = summary,
                                            color = colors.inkMuted,
                                            style = MaterialTheme.typography.bodySmall.tnum(),
                                        )
                                        if (unfinished.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .height(28.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.bgRecessed)
                                                    .clickable(onClick = viewModel::toggleAllDownloads)
                                                    .padding(horizontal = 12.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = if (activeTasks.isNotEmpty()) "全部暂停" else "全部继续",
                                                    color = colors.inkSecondary,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                        }
                                    }
                                }
                                itemsIndexed(state.downloads, key = { _, it -> it.id }) { idx, task ->
                                    if (idx > 0) {
                                        Box(Modifier.fillMaxWidth().padding(start = 68.dp).height(0.5.dp).background(colors.hairline))
                                    }
                                    val isDl = task.status == DownloadStatus.DOWNLOADING.name
                                    val isPaused = task.status == DownloadStatus.PAUSED.name
                                    val isDone = task.status == DownloadStatus.COMPLETED.name
                                    val pct = if (task.totalBytes > 0L) {
                                        ((task.downloadedBytes * 100L) / task.totalBytes).toInt().coerceIn(0, 100)
                                    } else {
                                        if (isDone) 100 else 0
                                    }
                                    val speed = state.liveSpeeds[task.id] ?: 0L
                                    val sizePair = "${formatLibBytes(task.downloadedBytes)} / ${formatLibBytes(task.totalBytes)}"
                                    val statusSuffix = when {
                                        isDl -> formatLibSpeed(speed)
                                        isPaused -> "已暂停"
                                        isDone -> "已完成"
                                        else -> "异常"
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        ThumbBox(
                                            url = task.coverUrl,
                                            dimmed = isPaused,
                                            showPlayOverlay = true,
                                            onClick = { onOpenPlayer(task.infoHash, task.primaryFileIndex) },
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = task.title,
                                                    color = colors.inkPrimary,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                )
                                                Text(
                                                    text = "$pct%",
                                                    color = if (isPaused) colors.inkMuted else colors.inkSecondary,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tnum(),
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.bgRecessed),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .graphicsLayer {
                                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                                            scaleX = (pct / 100f).coerceAtLeast(0.02f)
                                                        }
                                                        .background(
                                                            when {
                                                                isPaused -> colors.inkMuted
                                                                isDone -> colors.inkSecondary
                                                                else -> colors.inkPrimary
                                                            },
                                                        ),
                                                )
                                            }
                                            Text(
                                                text = if (isDone) "${formatLibBytes(task.totalBytes)} · 已完成" else "$sizePair · $statusSuffix",
                                                color = colors.inkMuted,
                                                style = MaterialTheme.typography.labelMedium.tnum(),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 6.dp),
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (!isDone) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.bgRecessed)
                                                        .clickable { viewModel.toggleDownloadTask(task) },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = if (isDl) Icons.Rounded.Pause else Icons.Rounded.ArrowDownward,
                                                        contentDescription = if (isDl) "暂停下载" else "继续下载",
                                                        tint = colors.inkPrimary,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            } else {
                                                Row(
                                                    modifier = Modifier
                                                        .height(28.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.actionBg)
                                                        .clickable { onOpenPlayer(task.infoHash, task.primaryFileIndex) }
                                                        .padding(horizontal = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(Icons.Rounded.PlayArrow, null, tint = colors.actionFg, modifier = Modifier.size(14.dp))
                                                    Text("播放", color = colors.actionFg, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .clickable { actionTask = task },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Rounded.MoreVert, "更多操作", tint = colors.inkMuted, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (state.history.isEmpty()) {
                            EmptyHint("暂无观看历史")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 104.dp),
                            ) {
                                itemsIndexed(state.history, key = { _, it -> it.infoHash }) { idx, pb ->
                                    if (idx > 0) {
                                        Box(Modifier.fillMaxWidth().padding(start = 76.dp).height(0.5.dp).background(colors.hairline))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenPlayer(pb.infoHash, pb.fileIndex) }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        ThumbBox(url = pb.coverUrl, dimmed = false, showPlayOverlay = true, onClick = null)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pb.fileName, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                text = "看到 ${formatHistTime(pb.positionMs)}",
                                                color = colors.inkMuted,
                                                style = MaterialTheme.typography.bodySmall.tnum(),
                                                modifier = Modifier.padding(top = 2.dp),
                                            )
                                        }
                                        Icon(Icons.Rounded.PlayArrow, null, tint = colors.inkSecondary, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Download Task Action Sheet
        val target = actionTask
        MagnetGlassBottomSheet(visible = target != null, onDismissRequest = { actionTask = null }) {
            if (target != null) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(target.title, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 8.dp))
                    LibSheetRow(Icons.Rounded.PlayArrow, "边下边播 / 立即播放") {
                        actionTask = null
                        onOpenPlayer(target.infoHash, target.primaryFileIndex)
                    }
                    LibSheetRow(Icons.Rounded.Info, "查看种子详情") {
                        actionTask = null
                        onOpenDetail(target.infoHash, target.magnetUri.ifBlank { InfoHashNormalizer.toMagnetUri(target.infoHash, target.title) })
                    }
                    LibSheetRow(Icons.Rounded.DeleteOutline, "删除任务") {
                        viewModel.deleteDownloadTask(target.id, deleteFiles = false)
                        actionTask = null
                    }
                }
            }
        }
    }
}

@Composable
private fun ThumbBox(
    url: String?,
    dimmed: Boolean,
    showPlayOverlay: Boolean = false,
    onClick: (() -> Unit)?,
) {
    val colors = MagnetTheme.colors
    Box(
        modifier = Modifier
            .width(56.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgSurface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(if (dimmed) 0.55f else 1f),
            )
        }
        if (showPlayOverlay) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp).offset(x = 0.5.dp))
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = text, color = MagnetTheme.colors.inkMuted, fontSize = 13.5.sp)
    }
}

@Composable
private fun LibSheetRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
        Text(label, color = colors.inkPrimary, fontSize = 14.sp)
    }
}

private fun formatLibBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    if (gb >= 1.0) return "%.1f GB".format(gb)
    val mb = bytes / (1024.0 * 1024.0)
    if (mb >= 1.0) return "%.0f MB".format(mb)
    return "%.0f KB".format(bytes / 1024.0)
}

private fun formatLibSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0 KB/s"
    val mb = bytesPerSec / (1024.0 * 1024.0)
    if (mb >= 1.0) return "%.1f MB/s".format(mb)
    return "%.0f KB/s".format(bytesPerSec / 1024.0)
}

private fun formatHistTime(ms: Long): String {
    val total = (ms / 1_000L).coerceAtLeast(0L)
    return "%02d:%02d".format(total / 60, total % 60)
}
