package com.magnetflow.feature.library

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.BrowseHistoryEntity
import com.magnetflow.core.database.entity.DownloadTaskEntity
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.component.MagnetFolderIcon
import com.magnetflow.core.designsystem.component.MagnetFolderIconSize
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.theme.MagnetSemanticColors
import com.magnetflow.core.designsystem.component.CoverMediaKind
import com.magnetflow.core.designsystem.component.MagnetCoverFallback
import com.magnetflow.core.designsystem.component.MagnetCoverOverlayPill
import com.magnetflow.core.designsystem.component.inferCoverMediaKind
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.DownloadStatus
import com.magnetflow.core.search.InfoHashNormalizer
import kotlinx.coroutines.launch

private data class LibTabSpec(
    val id: String,
    val label: String,
    val count: Int,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    initialTab: Int = 0,
    onOpenDetail: (infoHash: String, magnetUri: String) -> Unit,
    onOpenPlayer: (infoHash: String, fileIndex: Int) -> Unit,
    onToggleTheme: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val windowLayout = LocalMagnetWindowLayout.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 2-char symmetric tab labels (v20: 收藏 / [下载] / 历史; or 云盘 when experimentalCloudDrive=true)
    val tabs = remember(state.experimentalCloudDrive, state.experimentalDownload, state.favorites.size, state.rootItemCount, state.downloads.size, state.browseHistory.size) {
        buildList {
            add(
                LibTabSpec(
                    id = "favorites",
                    label = if (state.experimentalCloudDrive) "云盘" else "收藏",
                    count = if (state.experimentalCloudDrive) state.rootItemCount else state.favorites.size,
                ),
            )
            if (state.experimentalDownload) {
                add(LibTabSpec(id = "downloads", label = "下载", count = state.downloads.size))
            }
            add(LibTabSpec(id = "history", label = "历史", count = state.browseHistory.size))
        }
    }

    val safeInitial = remember(initialTab, tabs.size) {
        when {
            initialTab == 2 -> tabs.indexOfFirst { it.id == "history" }.coerceAtLeast(0)
            initialTab == 1 -> tabs.indexOfFirst { it.id == "downloads" }.takeIf { it >= 0 } ?: 0
            else -> 0
        }
    }
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { tabs.size })

    LaunchedEffect(safeInitial, tabs.size) {
        if (pagerState.currentPage != safeInitial) {
            pagerState.animateScrollToPage(safeInitial)
        }
    }

    var activeFavTag by remember { mutableStateOf("全部") }
    var favMasonryMode by remember { mutableStateOf(true) }
    var showFavLayoutSheet by remember { mutableStateOf(false) }
    var showManageTagsSheet by remember { mutableStateOf(false) }
    var editTagsTarget by remember { mutableStateOf<BookmarkEntity?>(null) }
    var newTagDraft by remember { mutableStateOf("") }

    var historyMultiSelect by remember { mutableStateOf(false) }
    val selectedHistoryHashes = remember { mutableStateListOf<String>() }

    BackHandler(enabled = historyMultiSelect) {
        historyMultiSelect = false
        selectedHistoryHashes.clear()
    }

    LaunchedEffect(state.favoriteTags) {
        if (activeFavTag != "全部" && state.favoriteTags.none { it.name == activeFavTag }) {
            activeFavTag = "全部"
        }
    }

    val bottomPad = if (windowLayout.useNavigationRail) 36.dp else 108.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgCanvas),
    ) {
        // Header with 1st-level page symmetry theme toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "片库",
                    color = colors.inkPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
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

            // Segmented Tab Bar (2-char symmetric labels, optional miniature count pills)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(colors.bgRecessed)
                    .padding(4.dp),
            ) {
                val segWidth = maxWidth / tabs.size.coerceAtLeast(1)
                val indicatorOffset = segWidth * (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    .coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())
                Box(
                    modifier = Modifier
                        .width(segWidth)
                        .fillMaxHeight()
                        .graphicsLayer { translationX = indicatorOffset.toPx() }
                        .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                        .clip(CircleShape)
                        .background(colors.bgSurface),
                )
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    tabs.forEachIndexed { idx, tab ->
                        val active = pagerState.currentPage == idx
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tab.label,
                                color = if (active) colors.inkPrimary else colors.inkSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            )
                            if (state.showLibraryTabCounts) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.inkPrimary.copy(alpha = 0.08f))
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = "${tab.count}",
                                        color = colors.inkMuted,
                                        style = MaterialTheme.typography.labelSmall.tnum(),
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val tabId = tabs.getOrNull(page)?.id ?: "favorites"
            when (tabId) {
                "favorites" -> {
                    if (state.experimentalCloudDrive) {
                        // Cloud drive VFS mode (only when enabled in Experimental settings)
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomPad),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (state.vfsChildren.isEmpty()) {
                                item {
                                    EmptyLibPlaceholder("当前文件夹为空")
                                }
                            } else {
                                val pairs = state.vfsChildren.chunked(2)
                                items(pairs) { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        pair.forEach { node ->
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(colors.bgSurface)
                                                    .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp))
                                                    .clickable {
                                                        if (node.isFolder) viewModel.enterFolder(node.id)
                                                        else onOpenDetail(node.infoHash, node.magnetUri)
                                                    },
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(16f / 10f)
                                                        .background(colors.bgRecessed),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (node.isFolder) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            MagnetFolderIcon(size = MagnetFolderIconSize.LG)
                                                            Text(
                                                                "${state.vfsChildCounts[node.id] ?: 0} 项",
                                                                color = colors.inkMuted,
                                                                style = MaterialTheme.typography.labelSmall.tnum(),
                                                            )
                                                        }
                                                    } else {
                                                        var vfsThumbFailed by remember(node.thumbnailUrl) { mutableStateOf(false) }
                                                        LibraryCoverFallback(
                                                            title = node.name,
                                                            videoCount = 0,
                                                            imageCount = 0,
                                                            compact = false,
                                                            modifier = Modifier.fillMaxSize(),
                                                        )
                                                        if (!node.thumbnailUrl.isNullOrBlank() && !vfsThumbFailed) {
                                                            AsyncImage(
                                                                model = node.thumbnailUrl,
                                                                contentDescription = node.name,
                                                                contentScale = ContentScale.Crop,
                                                                onError = { vfsThumbFailed = true },
                                                                modifier = Modifier.fillMaxSize(),
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = node.name,
                                                    color = colors.inkPrimary,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = if (node.isFolder) TextAlign.Center else TextAlign.Start,
                                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                                )
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        // Default v20 Favorites with ZERO built-in preset tags
                        val filteredFavs = remember(state.favorites, activeFavTag) {
                            if (activeFavTag == "全部") state.favorites
                            else state.favorites.filter { activeFavTag in viewModel.parseTags(it.tagsJson) }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = bottomPad),
                        ) {
                            // Tag Bar: 全部 + custom user tags + single 管理 button
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp)
                                        .padding(bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LazyRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        val allTags = listOf("全部") + state.favoriteTags.map { it.name }
                                        items(allTags, key = { it }) { tag ->
                                            val active = activeFavTag == tag
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (active) colors.actionBg else colors.bgRecessed)
                                                    .clickable { activeFavTag = tag }
                                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                            ) {
                                                Text(
                                                    text = tag,
                                                    color = if (active) colors.actionFg else colors.inkSecondary,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                                )
                                            }
                                        }
                                        item(key = "manage_tags") {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.bgRecessed)
                                                    .clickable { showManageTagsSheet = true }
                                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                            ) {
                                                Text("管理", color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(colors.bgRecessed)
                                            .clickable { showFavLayoutSheet = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GridView,
                                            contentDescription = "排版布局",
                                            tint = colors.inkSecondary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }

                            if (filteredFavs.isEmpty()) {
                                item {
                                    EmptyLibPlaceholder(
                                        if (activeFavTag == "全部") "暂无收藏内容" else "当前标签下暂无收藏",
                                    )
                                }
                            } else if (favMasonryMode) {
                                val leftCol = filteredFavs.filterIndexed { i, _ -> i % 2 == 0 }
                                val rightCol = filteredFavs.filterIndexed { i, _ -> i % 2 == 1 }
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            leftCol.forEach { bm ->
                                                FavoriteMasonryCard(
                                                    bm = bm,
                                                    tags = viewModel.parseTags(bm.tagsJson),
                                                    nsfwBlur = state.nsfwBlur,
                                                    maxTitleLines = state.masonryTitleLines,
                                                    onClick = { onOpenDetail(bm.infoHash, bm.magnetUri) },
                                                    onEditTags = { editTagsTarget = bm },
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            rightCol.forEach { bm ->
                                                FavoriteMasonryCard(
                                                    bm = bm,
                                                    tags = viewModel.parseTags(bm.tagsJson),
                                                    nsfwBlur = state.nsfwBlur,
                                                    maxTitleLines = state.masonryTitleLines,
                                                    onClick = { onOpenDetail(bm.infoHash, bm.magnetUri) },
                                                    onEditTags = { editTagsTarget = bm },
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(colors.bgSurface)
                                            .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp)),
                                    ) {
                                        filteredFavs.forEachIndexed { idx, bm ->
                                            if (idx > 0) {
                                                Box(
                                                    Modifier.fillMaxWidth().padding(start = 88.dp).height(0.5.dp).background(colors.hairline),
                                                )
                                            }
                                            FavoriteListRow(
                                                bm = bm,
                                                tags = viewModel.parseTags(bm.tagsJson),
                                                nsfwBlur = state.nsfwBlur,
                                                onClick = { onOpenDetail(bm.infoHash, bm.magnetUri) },
                                                onEditTags = { editTagsTarget = bm },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "downloads" -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomPad),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.downloads.isEmpty()) {
                            item { EmptyLibPlaceholder("暂无下载任务") }
                        } else {
                            items(state.downloads, key = { it.id }) { task ->
                                DownloadRow(
                                    task = task,
                                    speedBytes = state.liveSpeeds[task.id] ?: 0L,
                                    onToggle = { viewModel.toggleDownloadTask(task) },
                                    onOpen = { onOpenDetail(task.infoHash, task.magnetUri) },
                                    onDelete = { viewModel.deleteDownloadTask(task.id) },
                                )
                            }
                        }
                    }
                }

                else -> {
                    // Browse History Tab (0ms local cache, NO fake xx:xx playback progress!)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = bottomPad),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.browseHistory.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (historyMultiSelect) "已选 ${selectedHistoryHashes.size} 项" else "共 ${state.browseHistory.size} 条浏览记录",
                                        color = colors.inkMuted,
                                        style = MaterialTheme.typography.bodySmall.tnum(),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (historyMultiSelect) {
                                            Text(
                                                text = "删除",
                                                color = MagnetSemanticColors.error(colors.isDark),
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.clickable {
                                                    viewModel.deleteHistoryBatch(selectedHistoryHashes.toList())
                                                    selectedHistoryHashes.clear()
                                                    historyMultiSelect = false
                                                },
                                            )
                                            Text(
                                                text = "取消",
                                                color = colors.inkSecondary,
                                                fontSize = 12.5.sp,
                                                modifier = Modifier.clickable {
                                                    selectedHistoryHashes.clear()
                                                    historyMultiSelect = false
                                                },
                                            )
                                        } else {
                                            Text(
                                                text = "管理",
                                                color = colors.inkSecondary,
                                                fontSize = 12.5.sp,
                                                modifier = Modifier.clickable { historyMultiSelect = true },
                                            )
                                            Text(
                                                text = "清空",
                                                color = colors.inkMuted,
                                                fontSize = 12.5.sp,
                                                modifier = Modifier.clickable {
                                                    viewModel.clearAllHistory()
                                                    Toast.makeText(context, "已清空浏览历史", Toast.LENGTH_SHORT).show()
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.browseHistory.isEmpty()) {
                            item { EmptyLibPlaceholder("暂无浏览历史") }
                        } else {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(colors.bgSurface)
                                        .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp)),
                                ) {
                                    state.browseHistory.forEachIndexed { idx, entry ->
                                        if (idx > 0) {
                                            Box(Modifier.fillMaxWidth().padding(start = 88.dp).height(0.5.dp).background(colors.hairline))
                                        }
                                        val checked = entry.infoHash in selectedHistoryHashes
                                        BrowseHistoryRow(
                                            entry = entry,
                                            nsfwBlur = state.nsfwBlur,
                                            multiSelect = historyMultiSelect,
                                            checked = checked,
                                            onClick = {
                                                if (historyMultiSelect) {
                                                    if (checked) selectedHistoryHashes.remove(entry.infoHash)
                                                    else selectedHistoryHashes.add(entry.infoHash)
                                                } else {
                                                    onOpenDetail(entry.infoHash, entry.magnetUri)
                                                }
                                            },
                                            onLongClick = {
                                                historyMultiSelect = true
                                                if (!checked) selectedHistoryHashes.add(entry.infoHash)
                                            },
                                            onDelete = { viewModel.deleteHistoryItem(entry.infoHash) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Favorites Layout Picker Sheet
    MagnetGlassBottomSheet(visible = showFavLayoutSheet, onDismissRequest = { showFavLayoutSheet = false }) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "排版布局",
                color = colors.inkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            listOf(
                Triple(true, "双列网格", "瀑布流封面卡片展示"),
                Triple(false, "列表视图", "紧凑单列清晰浏览"),
            ).forEach { (isMasonry, title, desc) ->
                val selected = favMasonryMode == isMasonry
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) colors.bgRecessed else Color.Transparent)
                        .clickable {
                            favMasonryMode = isMasonry
                            showFavLayoutSheet = false
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = title,
                            color = colors.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Text(
                            text = desc,
                            color = colors.inkMuted,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                    if (selected) {
                        Icon(Icons.Rounded.Check, null, tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    // Manage Tags Sheet (Add + Delete)
    MagnetGlassBottomSheet(visible = showManageTagsSheet, onDismissRequest = { showManageTagsSheet = false }) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("管理标签", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (newTagDraft.isEmpty()) {
                        Text("输入新标签名称", color = colors.inkMuted, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = newTagDraft,
                        onValueChange = { newTagDraft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.inkPrimary),
                        cursorBrush = SolidColor(colors.inkPrimary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(colors.actionBg)
                        .clickable {
                            if (newTagDraft.isNotBlank()) {
                                viewModel.addFavoriteTag(newTagDraft)
                                newTagDraft = ""
                            }
                        }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("添加", color = colors.actionFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (state.favoriteTags.isEmpty()) {
                Text("暂无自定义标签", color = colors.inkMuted, fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 10.dp))
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.sheetCardBg),
                ) {
                    state.favoriteTags.forEachIndexed { i, tag ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tag.name, color = colors.inkPrimary, fontSize = 14.sp)
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "删除标签",
                                tint = MagnetSemanticColors.error(colors.isDark),
                                modifier = Modifier.size(18.dp).clickable { viewModel.deleteFavoriteTag(tag.name) },
                            )
                        }
                    }
                }
            }
        }
    }

    // Edit Bookmark Tags Sheet
    val targetBm = editTagsTarget
    MagnetGlassBottomSheet(visible = targetBm != null, onDismissRequest = { editTagsTarget = null }) {
        if (targetBm != null) {
            val latestBm = state.favorites.firstOrNull { it.infoHash == targetBm.infoHash } ?: targetBm
            val assigned = viewModel.parseTags(latestBm.tagsJson)
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("编辑标签", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (state.favoriteTags.isEmpty()) {
                    Text("尚未创建标签，请先点击标签栏「管理」新建。", color = colors.inkMuted, fontSize = 13.sp)
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.sheetCardBg),
                    ) {
                        state.favoriteTags.forEachIndexed { i, tag ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))
                            val selected = tag.name in assigned
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.toggleBookmarkTag(latestBm.infoHash, tag.name) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(tag.name, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                                if (selected) Icon(Icons.Rounded.Check, null, tint = colors.inkPrimary, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteMasonryCard(
    bm: BookmarkEntity,
    tags: List<String>,
    nsfwBlur: Boolean,
    maxTitleLines: Int,
    onClick: () -> Unit,
    onEditTags: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val displaySize = InfoHashNormalizer.formatCleanSize("", bm.sizeBytes)
    val meta = buildList {
        if (bm.videoCount > 0) add("${bm.videoCount} 视频")
        if (bm.imageCount > 0) add("${bm.imageCount} 图片")
        if (isEmpty() && bm.fileCount > 0) add("${bm.fileCount} 文件")
        if (bm.sourceName.isNotBlank()) add(bm.sourceName)
    }.joinToString(" · ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bgSurface)
            .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(colors.bgRecessed),
        ) {
            var coverFailed by remember(bm.coverUrl) { mutableStateOf(false) }
            LibraryCoverFallback(
                title = bm.title,
                videoCount = bm.videoCount,
                imageCount = bm.imageCount,
                compact = false,
                modifier = Modifier.fillMaxSize(),
            )
            if (!bm.coverUrl.isNullOrBlank() && !coverFailed) {
                AsyncImage(
                    model = bm.coverUrl,
                    contentDescription = bm.title,
                    contentScale = ContentScale.Crop,
                    onError = { coverFailed = true },
                    modifier = Modifier.fillMaxSize().then(if (nsfwBlur) Modifier.blur(18.dp) else Modifier),
                )
            }
            if (bm.resolution.isNotBlank()) {
                MagnetCoverOverlayPill(
                    text = bm.resolution,
                    fontSizeSp = 9.5f,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                )
            }
            if (displaySize.isNotBlank()) {
                MagnetCoverOverlayPill(
                    text = displaySize,
                    fontSizeSp = 10f,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = bm.title,
                color = colors.inkPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 17.sp,
                maxLines = if (maxTitleLines > 0) maxTitleLines else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
            // Inline tag edit button at the right end of meta row (zero wasted bottom row!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (meta.isNotBlank()) {
                        Text(meta, color = colors.inkMuted, style = MaterialTheme.typography.labelSmall.tnum(), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (tags.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 3.dp)) {
                            tags.take(2).forEach { t ->
                                Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(colors.bgRecessed).padding(horizontal = 5.dp, vertical = 1.dp)) {
                                    Text(t, color = colors.inkSecondary, fontSize = 9.5.sp)
                                }
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .clickable(onClick = onEditTags),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.LocalOffer, "编辑标签", tint = colors.inkMuted, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

@Composable
private fun FavoriteListRow(
    bm: BookmarkEntity,
    tags: List<String>,
    nsfwBlur: Boolean,
    onClick: () -> Unit,
    onEditTags: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val displaySize = InfoHashNormalizer.formatCleanSize("", bm.sizeBytes)
    val meta = buildList {
        if (displaySize.isNotBlank()) add(displaySize)
        if (bm.videoCount > 0) add("${bm.videoCount} 视频")
        if (bm.imageCount > 0) add("${bm.imageCount} 图片")
        if (bm.sourceName.isNotBlank()) add(bm.sourceName)
    }.joinToString(" · ")

    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.size(width = 64.dp, height = 46.dp).clip(RoundedCornerShape(10.dp)).background(colors.bgRecessed)) {
            var coverFailed by remember(bm.coverUrl) { mutableStateOf(false) }
            LibraryCoverFallback(
                title = bm.title,
                videoCount = bm.videoCount,
                imageCount = bm.imageCount,
                compact = true,
                modifier = Modifier.fillMaxSize(),
            )
            if (!bm.coverUrl.isNullOrBlank() && !coverFailed) {
                AsyncImage(
                    model = bm.coverUrl,
                    contentDescription = bm.title,
                    contentScale = ContentScale.Crop,
                    onError = { coverFailed = true },
                    modifier = Modifier.fillMaxSize().then(if (nsfwBlur) Modifier.blur(14.dp) else Modifier),
                )
            }
            if (bm.resolution.isNotBlank()) {
                Box(
                    modifier = Modifier.align(Alignment.TopStart).padding(3.dp).clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(bm.resolution, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(bm.title, color = colors.inkPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (meta.isNotBlank()) {
                Text(meta, color = colors.inkMuted, style = MaterialTheme.typography.labelSmall.tnum(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
            if (tags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 3.dp)) {
                    tags.take(3).forEach { t ->
                        Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(colors.bgRecessed).padding(horizontal = 5.dp, vertical = 1.dp)) {
                            Text(t, color = colors.inkSecondary, fontSize = 9.5.sp)
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(colors.bgRecessed).clickable(onClick = onEditTags),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.LocalOffer, "编辑标签", tint = colors.inkMuted, modifier = Modifier.size(14.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowseHistoryRow(
    entry: BrowseHistoryEntity,
    nsfwBlur: Boolean,
    multiSelect: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val size = entry.sizeText.ifBlank { InfoHashNormalizer.formatCleanSize("", entry.sizeBytes) }
    val meta = buildList {
        if (size.isNotBlank()) add(size)
        if (entry.videoCount > 0) add("${entry.videoCount} 视频")
        if (entry.imageCount > 0) add("${entry.imageCount} 图片")
        if (entry.sourceName.isNotBlank()) add(entry.sourceName)
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (multiSelect) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (checked) colors.actionBg else Color.Transparent)
                    .border(1.2.dp, if (checked) colors.actionBg else colors.inkMuted, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) Icon(Icons.Rounded.Check, null, tint = colors.actionFg, modifier = Modifier.size(13.dp))
            }
        }
        Box(modifier = Modifier.size(width = 64.dp, height = 46.dp).clip(RoundedCornerShape(10.dp)).background(colors.bgRecessed)) {
            var coverFailed by remember(entry.coverUrl) { mutableStateOf(false) }
            LibraryCoverFallback(
                title = entry.title,
                videoCount = entry.videoCount,
                imageCount = entry.imageCount,
                compact = true,
                modifier = Modifier.fillMaxSize(),
            )
            if (!entry.coverUrl.isNullOrBlank() && !coverFailed) {
                AsyncImage(
                    model = entry.coverUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    onError = { coverFailed = true },
                    modifier = Modifier.fillMaxSize().then(if (nsfwBlur) Modifier.blur(14.dp) else Modifier),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.title, color = colors.inkPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (meta.isNotBlank()) {
                Text(meta, color = colors.inkMuted, style = MaterialTheme.typography.labelSmall.tnum(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (!multiSelect) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "删除",
                tint = colors.inkMuted,
                modifier = Modifier.size(17.dp).clickable(onClick = onDelete),
            )
        }
    }
}

@Composable
private fun DownloadRow(
    task: DownloadTaskEntity,
    speedBytes: Long,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val pct = if (task.totalBytes > 0L) (task.downloadedBytes.toFloat() / task.totalBytes).coerceIn(0f, 1f) else 0f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bgSurface)
            .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(task.title, color = colors.inkPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val speedLabel = when {
                speedBytes >= 1024L * 1024L -> "%.1f MB/s".format(speedBytes / (1024.0 * 1024.0))
                speedBytes >= 1024L -> "${speedBytes / 1024L} KB/s"
                speedBytes > 0L -> "$speedBytes B/s"
                else -> "0 KB/s"
            }
            Text(
                "${(pct * 100).toInt()}% · $speedLabel",
                color = colors.inkMuted,
                style = MaterialTheme.typography.labelSmall.tnum(),
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(colors.bgRecessed).clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (task.status == DownloadStatus.DOWNLOADING.name) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                null,
                tint = colors.inkPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
        Icon(Icons.Rounded.DeleteOutline, "删除", tint = colors.inkMuted, modifier = Modifier.size(18.dp).clickable(onClick = onDelete))
    }
}

@Composable
private fun EmptyLibPlaceholder(text: String) {
    val colors = MagnetTheme.colors
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = colors.inkMuted, fontSize = 13.5.sp)
    }
}

@Composable
private fun LibraryCoverFallback(
    title: String,
    videoCount: Int,
    imageCount: Int,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val kind = remember(title, videoCount, imageCount) {
        inferCoverMediaKind(title = title, videoCount = videoCount, imageCount = imageCount)
    }
    MagnetCoverFallback(
        kind = kind,
        iconSizeUnboxed = if (compact) 24.dp else 44.dp,
        iconSizeBoxed = if (compact) 16.dp else 24.dp,
        backdropSize = if (compact) 30.dp else 48.dp,
        backdropCorner = if (compact) 9.dp else 15.dp,
        modifier = modifier,
    )
}
