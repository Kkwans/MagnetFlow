package com.magnetflow.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.magnetflow.core.database.entity.BrowseHistoryEntity
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.theme.MagnetSemanticColors
import com.magnetflow.core.designsystem.component.CoverMediaKind
import com.magnetflow.core.designsystem.component.MagnetCoverFallback
import com.magnetflow.core.designsystem.component.MagnetCoverOverlayPill
import com.magnetflow.core.designsystem.component.inferCoverMediaKind
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.search.InfoHashNormalizer

@Composable
fun HomeScreen(
    onOpenSearchEntry: () -> Unit,
    onOpenDetail: (infoHash: String, magnetUri: String) -> Unit,
    onOpenPlayer: (infoHash: String, fileIndex: Int) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenLibraryHistory: () -> Unit = onOpenLibrary,
    onOpenSources: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    isDarkTheme: Boolean? = null,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val windowLayout = LocalMagnetWindowLayout.current
    val dark = isDarkTheme ?: colors.isDark
    var showManualMagnetSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize().background(colors.bgCanvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!windowLayout.isCompact) Modifier.widthIn(max = 1040.dp) else Modifier),
            contentPadding = PaddingValues(bottom = if (windowLayout.useNavigationRail) 36.dp else 108.dp),
        ) {
            // 1. Header — 1:1 v20 prototype renderHome()
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "MagnetFlow",
                        color = colors.inkPrimary,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                        ),
                    )
                    HomeHeaderCircleButton(
                        onClick = {
                            if (isDarkTheme != null) onToggleTheme() else viewModel.toggleDarkLight(dark)
                        },
                        contentDescription = "深浅色切换",
                    ) {
                        Icon(
                            imageVector = if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // 2. Prominent Search Bar (NO search history row!)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.bgRecessed)
                        .border(0.5.dp, colors.hairlineStrong, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSearchEntry)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Search, null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "搜索影片、动漫、图集或磁力链",
                        color = colors.inkMuted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 3. Full-Width 3-Col Horizontal Quick Entries (v20: 打开磁力 / 收藏夹 / 浏览历史)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickEntryCard(
                        icon = Icons.Rounded.Link,
                        label = "打开磁力",
                        modifier = Modifier.weight(1f),
                        onClick = { showManualMagnetSheet = true },
                    )
                    QuickEntryCard(
                        icon = Icons.Rounded.Bookmark,
                        label = "收藏夹",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenLibrary,
                    )
                    QuickEntryCard(
                        icon = Icons.Rounded.History,
                        label = "浏览历史",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenLibraryHistory,
                    )
                }
            }

            // 4. Compact Source Health Pill
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 14.dp, bottom = 22.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.bgSurface)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSources)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.okSourcesCount > 0) MagnetSemanticColors.ok(colors.isDark)
                                    else MagnetSemanticColors.mid(colors.isDark),
                                ),
                        )
                        Text(
                            text = "搜索源 ${state.okSourcesCount}/${state.enabledSourcesCount} 可用",
                            color = colors.inkPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.avgLatencyMs > 0L) {
                            Text(
                                text = "· ${state.avgLatencyMs}ms",
                                color = colors.inkMuted,
                                style = MaterialTheme.typography.bodySmall.tnum(),
                            )
                        }
                    }
                    OpticalChevronRight(tint = colors.inkMuted)
                }
            }

            // Optional Continue Watching (ONLY when experimentalOnlinePlay == true)
            if (state.experimentalOnlinePlay && state.latestPlayback != null) {
                val pb = state.latestPlayback!!
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 22.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("继续观看", color = colors.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "详情",
                                color = colors.inkMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable {
                                    onOpenDetail(pb.infoHash, InfoHashNormalizer.toMagnetUri(pb.infoHash, pb.fileName))
                                },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.Black)
                                .clickable { onOpenPlayer(pb.infoHash, pb.fileIndex) },
                        ) {
                            if (!pb.coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = pb.coverUrl,
                                    contentDescription = pb.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().then(if (state.nsfwBlur) Modifier.blur(20.dp) else Modifier),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))),
                            )
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .align(Alignment.Center)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                            Text(
                                text = pb.fileName,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                            )
                        }
                    }
                }
            }

            // 5. 最近浏览 (synced with Library -> 历史)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("最近浏览", color = colors.inkSecondary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "全部",
                        color = colors.inkMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable(onClick = onOpenLibraryHistory),
                    )
                }
            }

            if (state.recentBrowsed.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.bgSurface)
                            .border(0.5.dp, colors.hairline, RoundedCornerShape(18.dp))
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("暂无浏览记录", color = colors.inkMuted, fontSize = 13.sp)
                    }
                }
            } else {
                val leftCol = state.recentBrowsed.filterIndexed { i, _ -> i % 2 == 0 }
                val rightCol = state.recentBrowsed.filterIndexed { i, _ -> i % 2 == 1 }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            leftCol.forEach { entry ->
                                HomeMasonryCard(
                                    entry = entry,
                                    nsfwBlur = state.nsfwBlur,
                                    maxTitleLines = state.masonryTitleLines,
                                    onClick = { onOpenDetail(entry.infoHash, entry.magnetUri) },
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rightCol.forEach { entry ->
                                HomeMasonryCard(
                                    entry = entry,
                                    nsfwBlur = state.nsfwBlur,
                                    maxTitleLines = state.masonryTitleLines,
                                    onClick = { onOpenDetail(entry.infoHash, entry.magnetUri) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Manual Magnet Input Frosted Sheet
        MagnetGlassBottomSheet(
            visible = showManualMagnetSheet,
            onDismissRequest = { showManualMagnetSheet = false },
        ) {
            var draft by remember { mutableStateOf("") }
            var error by remember { mutableStateOf<String?>(null) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("打开磁力", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.bgRecessed)
                        .border(0.5.dp, colors.hairlineStrong, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (draft.isEmpty()) {
                        Text("粘贴 magnet: 链接或 InfoHash", color = colors.inkMuted, fontSize = 13.5.sp)
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it; error = null },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.inkPrimary),
                        cursorBrush = SolidColor(colors.inkPrimary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (error != null) {
                    Text(error!!, color = MagnetSemanticColors.error(colors.isDark), fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(colors.actionBg)
                        .clickable {
                            val parsed = viewModel.parseDirectMagnet(draft)
                            if (parsed != null) {
                                showManualMagnetSheet = false
                                onOpenDetail(parsed.first, parsed.second)
                            } else {
                                error = "未识别到有效的磁力链接或 InfoHash"
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("解析并打开", color = colors.actionFg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun HomeHeaderCircleButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    val colors = MagnetTheme.colors
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(colors.bgRecessed)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun QuickEntryCard(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bgSurface)
            .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, null, tint = colors.inkSecondary, modifier = Modifier.size(16.dp))
        Text(label, color = colors.inkPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun HomeMasonryCard(
    entry: BrowseHistoryEntity,
    nsfwBlur: Boolean,
    maxTitleLines: Int,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val meta = buildList {
        if (entry.videoCount > 0) add("${entry.videoCount} 视频")
        if (entry.imageCount > 0) add("${entry.imageCount} 图片")
        if (isEmpty() && entry.fileCount > 0) add("${entry.fileCount} 文件")
        if (entry.sourceName.isNotBlank()) add(entry.sourceName)
    }.joinToString(" · ")
    val displaySize = entry.sizeText.ifBlank { InfoHashNormalizer.formatCleanSize("", entry.sizeBytes) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bgSurface)
            .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        var coverFailed by remember(entry.coverUrl) { mutableStateOf(false) }
        val hasUsableCover = !entry.coverUrl.isNullOrBlank() && !coverFailed
        val mediaKind = remember(entry.title, entry.videoCount, entry.imageCount) {
            inferCoverMediaKind(
                title = entry.title,
                videoCount = entry.videoCount,
                imageCount = entry.imageCount,
            )
        }
        val showCompactWell = !hasUsableCover && mediaKind != CoverMediaKind.VIDEO
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (showCompactWell) Modifier.height(68.dp) else Modifier.aspectRatio(16f / 10f),
                ),
        ) {
            MagnetCoverFallback(
                kind = mediaKind,
                compactRow = showCompactWell,
                compactSizeText = if (showCompactWell) displaySize else "",
                iconSizeUnboxed = 44.dp,
                iconSizeBoxed = 24.dp,
                backdropSize = 48.dp,
                backdropCorner = 15.dp,
                modifier = Modifier.fillMaxSize(),
            )
            if (hasUsableCover) {
                AsyncImage(
                    model = entry.coverUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    onError = { coverFailed = true },
                    modifier = Modifier.fillMaxSize().then(if (nsfwBlur) Modifier.blur(18.dp) else Modifier),
                )
            }
            if (!showCompactWell && entry.resolution.isNotBlank()) {
                MagnetCoverOverlayPill(
                    text = entry.resolution,
                    fontSizeSp = 9.5f,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                )
            }
            if (!showCompactWell && displaySize.isNotBlank()) {
                MagnetCoverOverlayPill(
                    text = displaySize,
                    fontSizeSp = 10f,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = entry.title,
                color = colors.inkPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 17.sp,
                maxLines = if (maxTitleLines > 0) maxTitleLines else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(meta, color = colors.inkMuted, style = MaterialTheme.typography.labelSmall.tnum(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
