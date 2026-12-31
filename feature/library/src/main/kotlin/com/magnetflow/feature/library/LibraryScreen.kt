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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.ViewAgenda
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.magnetflow.core.database.entity.DownloadTaskEntity
import com.magnetflow.core.database.entity.VfsNodeEntity
import com.magnetflow.core.designsystem.component.MagnetFolderIcon
import com.magnetflow.core.designsystem.component.MagnetFolderIconSize
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.theme.MagnetSemanticColors
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.DownloadStatus
import com.magnetflow.core.model.FileLayoutMode
import com.magnetflow.core.model.MediaCategory
import com.magnetflow.core.model.ThumbnailSize
import com.magnetflow.core.search.InfoHashNormalizer
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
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
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = initialTab.coerceIn(0, 2), pageCount = { 3 })

    var actionTask by remember { mutableStateOf<DownloadTaskEntity?>(null) }
    var actionNode by remember { mutableStateOf<VfsNodeEntity?>(null) }
    var showCreateFolderSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VfsNodeEntity?>(null) }
    var moveTarget by remember { mutableStateOf<VfsNodeEntity?>(null) }
    var showLayoutSheet by remember { mutableStateOf(false) }
    var folderNameDraft by remember { mutableStateOf("") }

    BackHandler(enabled = pagerState.currentPage == 0 && state.currentFolderId != null) {
        viewModel.navigateUp()
    }

    Box(modifier = modifier.fillMaxSize().background(colors.bgCanvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header + Sliding Segmented Capsule synced with HorizontalPager
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "片库",
                        color = colors.inkPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (pagerState.currentPage == 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(colors.bgRecessed)
                                    .clickable { showLayoutSheet = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                val icon = when (state.fileLayoutMode) {
                                    FileLayoutMode.GRID -> Icons.Rounded.GridView
                                    FileLayoutMode.COMPACT -> Icons.AutoMirrored.Rounded.ViewList
                                    FileLayoutMode.THUMBNAIL -> Icons.Rounded.ViewAgenda
                                }
                                Icon(icon, "排版模式", tint = colors.inkSecondary, modifier = Modifier.size(16.dp))
                            }
                            Row(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(colors.actionBg)
                                    .clickable {
                                        folderNameDraft = ""
                                        showCreateFolderSheet = true
                                    }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = colors.actionFg, modifier = Modifier.size(15.dp))
                                Text("新建", color = colors.actionFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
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
                        val labels = listOf(
                            "云盘 ${state.rootItemCount}",
                            "下载 ${state.downloads.size}",
                            "历史",
                        )
                        labels.forEachIndexed { idx, label ->
                            val selected = pagerState.currentPage == idx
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
                                    color = if (selected) colors.inkPrimary else colors.inkMuted,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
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
                        // Cloud-Drive VFS Tab
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Breadcrumb bar
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                item {
                                    Text(
                                        text = "云盘",
                                        color = if (state.breadcrumbs.isEmpty()) colors.inkPrimary else colors.inkMuted,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (state.breadcrumbs.isEmpty()) FontWeight.SemiBold else FontWeight.Medium,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { viewModel.enterFolder(null) }
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                    )
                                }
                                itemsIndexed(state.breadcrumbs, key = { _, b -> b.id }) { idx, crumb ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            null,
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        val isCurrent = idx == state.breadcrumbs.lastIndex
                                        Text(
                                            text = crumb.name,
                                            color = if (isCurrent) colors.inkPrimary else colors.inkMuted,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { viewModel.enterFolder(crumb.id) }
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }

                            val children = state.vfsChildren
                            if (children.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(bottom = 100.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        MagnetFolderIcon(size = MagnetFolderIconSize.LG)
                                        Spacer(Modifier.height(12.dp))
                                        Text("文件夹为空", color = colors.inkMuted, fontSize = 13.5.sp)
                                        Text(
                                            "可在磁力详情页点击「保存到云盘」",
                                            color = colors.inkMuted,
                                            fontSize = 11.5.sp,
                                            modifier = Modifier.padding(top = 4.dp),
                                        )
                                    }
                                }
                            } else if (state.fileLayoutMode == FileLayoutMode.GRID) {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(children, key = { it.id }) { node ->
                                        val childCount = state.vfsChildCounts[node.id] ?: 0
                                        VfsGridCard(
                                            node = node,
                                            childCount = childCount,
                                            onClick = {
                                                handleVfsNodeClick(node, viewModel, onOpenPlayer, onOpenDetail)
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                actionNode = node
                                            },
                                        )
                                    }
                                }
                            } else {
                                val isCompact = state.fileLayoutMode == FileLayoutMode.COMPACT
                                val thumbHeight = when (state.thumbnailSize) {
                                    ThumbnailSize.SMALL -> 44.dp
                                    ThumbnailSize.MEDIUM -> 58.dp
                                    ThumbnailSize.LARGE -> 76.dp
                                }
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 116.dp),
                                ) {
                                    itemsIndexed(children, key = { _, n -> n.id }) { idx, node ->
                                        val childCount = state.vfsChildCounts[node.id] ?: 0
                                        if (idx > 0) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = if (isCompact) 48.dp else 92.dp)
                                                    .height(0.5.dp)
                                                    .background(colors.hairline),
                                            )
                                        }
                                        VfsListRow(
                                            node = node,
                                            childCount = childCount,
                                            isCompact = isCompact,
                                            thumbHeight = thumbHeight,
                                            onClick = {
                                                handleVfsNodeClick(node, viewModel, onOpenPlayer, onOpenDetail)
                                            },
                                            onMoreClick = { actionNode = node },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // Downloads Tab
                        val downloads = state.downloads
                        if (downloads.isEmpty()) {
                            EmptyLibraryHint("暂无下载任务")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 116.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        val hasActive = downloads.any { it.status == DownloadStatus.DOWNLOADING.name }
                                        Text(
                                            text = if (hasActive) "全部暂停" else "全部继续",
                                            color = colors.inkSecondary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable(onClick = viewModel::toggleAllDownloads)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                items(downloads, key = { it.id }) { task ->
                                    DownloadTaskCard(
                                        task = task,
                                        speedBytesPerSec = state.liveSpeeds[task.id] ?: 0L,
                                        onToggle = { viewModel.toggleDownloadTask(task) },
                                        onOpenDetail = {
                                            onOpenDetail(task.infoHash, task.magnetUri)
                                        },
                                        onMoreClick = { actionTask = task },
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        // Playback History Tab
                        val history = state.history
                        if (history.isEmpty()) {
                            EmptyLibraryHint("暂无播放记录")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 116.dp),
                            ) {
                                itemsIndexed(history, key = { _, h -> h.infoHash }) { idx, pb ->
                                    if (idx > 0) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp)
                                                .height(0.5.dp)
                                                .background(colors.hairline),
                                        )
                                    }
                                    val pct = if (pb.durationMs > 0L) {
                                        ((pb.positionMs * 100L) / pb.durationMs).toInt().coerceIn(0, 100)
                                    } else 0
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenPlayer(pb.infoHash, pb.fileIndex) }
                                            .padding(horizontal = 4.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                            Text(
                                                text = pb.fileName.ifBlank { pb.infoHash },
                                                color = colors.inkPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "已看 $pct%",
                                                color = colors.inkMuted,
                                                style = MaterialTheme.typography.labelMedium.tnum(),
                                                modifier = Modifier.padding(top = 3.dp),
                                            )
                                        }
                                        OpticalChevronRight(tint = colors.inkMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // VFS Node Action Sheet (long-press on grid / more on list)
        MagnetGlassBottomSheet(visible = actionNode != null, onDismissRequest = { actionNode = null }) {
            val node = actionNode
            if (node != null) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(
                        text = node.name,
                        color = colors.inkPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    SheetActionItem(Icons.Rounded.Edit, "重命名") {
                        actionNode = null
                        folderNameDraft = node.name
                        renameTarget = node
                    }
                    SheetActionItem(Icons.AutoMirrored.Rounded.DriveFileMove, "移动到…") {
                        actionNode = null
                        moveTarget = node
                    }
                    if (!node.isFolder && node.infoHash.isNotBlank()) {
                        SheetActionItem(Icons.Rounded.Info, "查看磁力详情") {
                            actionNode = null
                            onOpenDetail(node.infoHash, node.magnetUri)
                        }
                    }
                    SheetActionItem(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "删除",
                        tint = MagnetSemanticColors.error(colors.isDark),
                    ) {
                        actionNode = null
                        viewModel.deleteNodeRecursive(node)
                        Toast.makeText(context, "已删除", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        // Create Folder Sheet
        MagnetGlassBottomSheet(visible = showCreateFolderSheet, onDismissRequest = { showCreateFolderSheet = false }) {
            FolderNameSheetContent(
                title = "新建文件夹",
                initialValue = folderNameDraft,
                onValueChange = { folderNameDraft = it },
                confirmLabel = "创建",
                onConfirm = {
                    viewModel.createFolder(folderNameDraft)
                    showCreateFolderSheet = false
                },
                onCancel = { showCreateFolderSheet = false },
            )
        }

        // Rename Sheet
        MagnetGlassBottomSheet(visible = renameTarget != null, onDismissRequest = { renameTarget = null }) {
            val target = renameTarget
            if (target != null) {
                FolderNameSheetContent(
                    title = "重命名",
                    initialValue = folderNameDraft,
                    onValueChange = { folderNameDraft = it },
                    confirmLabel = "保存",
                    onConfirm = {
                        viewModel.renameNode(target.id, folderNameDraft)
                        renameTarget = null
                    },
                    onCancel = { renameTarget = null },
                )
            }
        }

        // Move Target Sheet
        MagnetGlassBottomSheet(visible = moveTarget != null, onDismissRequest = { moveTarget = null }) {
            val target = moveTarget
            if (target != null) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(
                        text = "移动到…",
                        color = colors.inkPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.moveNode(target.id, null)
                                moveTarget = null
                                Toast.makeText(context, "已移动到根目录", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MagnetFolderIcon(size = MagnetFolderIconSize.SM)
                        Text("云盘根目录", color = colors.inkPrimary, fontSize = 14.sp)
                    }
                    state.vfsFolders
                        .filter { it.id != target.id }
                        .forEach { folder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        viewModel.moveNode(target.id, folder.id)
                                        moveTarget = null
                                        Toast.makeText(context, "已移动到 ${folder.name}", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MagnetFolderIcon(size = MagnetFolderIconSize.SM)
                                Text(folder.name, color = colors.inkPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                }
            }
        }

        // Layout Mode Switcher Sheet
        MagnetGlassBottomSheet(visible = showLayoutSheet, onDismissRequest = { showLayoutSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("文件排版", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        FileLayoutMode.THUMBNAIL to "详细列表",
                        FileLayoutMode.GRID to "双列网格",
                        FileLayoutMode.COMPACT to "紧凑列表",
                    ).forEach { (mode, label) ->
                        val active = state.fileLayoutMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) colors.actionBg else colors.bgRecessed)
                                .clickable { viewModel.setFileLayoutMode(mode) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, color = if (active) colors.actionFg else colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                if (state.fileLayoutMode == FileLayoutMode.THUMBNAIL) {
                    Text("缩略图尺寸", color = colors.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThumbnailSize.SMALL to "小图",
                            ThumbnailSize.MEDIUM to "中图",
                            ThumbnailSize.LARGE to "大图",
                        ).forEach { (size, label) ->
                            val active = state.thumbnailSize == size
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) colors.actionBg else colors.bgRecessed)
                                    .clickable { viewModel.setThumbnailSize(size) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(label, color = if (active) colors.actionFg else colors.inkPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        // Download Task Action Sheet
        MagnetGlassBottomSheet(visible = actionTask != null, onDismissRequest = { actionTask = null }) {
            val task = actionTask
            if (task != null) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(task.title, color = colors.inkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 10.dp))
                    SheetActionItem(Icons.Rounded.Info, "查看磁力详情") {
                        actionTask = null
                        onOpenDetail(task.infoHash, task.magnetUri)
                    }
                    SheetActionItem(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "删除任务",
                        tint = MagnetSemanticColors.error(colors.isDark),
                    ) {
                        actionTask = null
                        viewModel.deleteDownloadTask(task.id)
                    }
                }
            }
        }
    }
}

private fun handleVfsNodeClick(
    node: VfsNodeEntity,
    viewModel: LibraryViewModel,
    onOpenPlayer: (String, Int) -> Unit,
    onOpenDetail: (String, String) -> Unit,
) {
    if (node.isFolder) {
        viewModel.enterFolder(node.id)
    } else if (node.mediaCategory == MediaCategory.VIDEO.name && node.infoHash.isNotBlank()) {
        onOpenPlayer(node.infoHash, node.fileIndex.coerceAtLeast(0))
    } else if (node.infoHash.isNotBlank()) {
        onOpenDetail(node.infoHash, node.magnetUri)
    }
}

/**
 * Grid card strictly obeying v15 spec + USER FEEDBACK:
 * - Folder: large redesigned 3D MagnetFolderIcon + "X 项" inside the top preview box;
 *   bottom area shows ONLY the centered folder name (NO duplicate "X 项", NO "···" row).
 * - File: thumbnail OR equal-size unified non-media placeholder box;
 *   bottom area shows centered filename + compact centered size.
 * - More actions triggered via long-press with haptic feedback.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VfsGridCard(
    node: VfsNodeEntity,
    childCount: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.bgSurface)
                .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (node.isFolder) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MagnetFolderIcon(size = MagnetFolderIconSize.LG)
                    Text(
                        text = "$childCount 项",
                        color = colors.inkMuted,
                        style = MaterialTheme.typography.labelMedium.tnum(),
                    )
                }
            } else if (!node.thumbnailUrl.isNullOrBlank() &&
                (node.mediaCategory == MediaCategory.VIDEO.name || node.mediaCategory == MediaCategory.IMAGE.name)
            ) {
                AsyncImage(
                    model = node.thumbnailUrl,
                    contentDescription = node.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // Equal-size unified placeholder box for non-media / thumbnail-less files
                val ext = node.name.substringAfterLast('.', "").uppercase().take(5).ifBlank { "FILE" }
                val icon = when (node.mediaCategory) {
                    MediaCategory.VIDEO.name -> Icons.Rounded.VideoFile
                    MediaCategory.IMAGE.name -> Icons.Rounded.Image
                    MediaCategory.AUDIO.name -> Icons.Rounded.AudioFile
                    MediaCategory.ARCHIVE.name -> Icons.Rounded.Archive
                    else -> Icons.Rounded.Description
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(icon, null, tint = colors.inkMuted, modifier = Modifier.size(30.dp))
                    Text(
                        text = ext,
                        color = colors.inkSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                    )
                }
            }
        }

        // Centered name (USER FEEDBACK) — ZERO duplicate "X 项", ZERO "···" button
        Text(
            text = node.name,
            color = colors.inkPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, start = 4.dp, end = 4.dp),
        )
        if (!node.isFolder && node.sizeBytes > 0L) {
            Text(
                text = formatVfsBytes(node.sizeBytes),
                color = colors.inkMuted,
                style = MaterialTheme.typography.labelMedium.tnum(),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun VfsListRow(
    node: VfsNodeEntity,
    childCount: Int,
    isCompact: Boolean,
    thumbHeight: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = if (isCompact) 10.dp else 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isCompact) {
            if (node.isFolder) {
                MagnetFolderIcon(size = MagnetFolderIconSize.SM)
            } else {
                Icon(
                    imageVector = when (node.mediaCategory) {
                        MediaCategory.VIDEO.name -> Icons.Rounded.VideoFile
                        MediaCategory.IMAGE.name -> Icons.Rounded.Image
                        MediaCategory.AUDIO.name -> Icons.Rounded.AudioFile
                        else -> Icons.Rounded.Description
                    },
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            val thumbWidth = thumbHeight * 4f / 3f
            Box(
                modifier = Modifier
                    .size(width = thumbWidth, height = thumbHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.bgSurface)
                    .border(0.5.dp, colors.hairline, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (node.isFolder) {
                    MagnetFolderIcon(size = MagnetFolderIconSize.MD)
                } else if (!node.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = node.thumbnailUrl,
                        contentDescription = node.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val ext = node.name.substringAfterLast('.', "").uppercase().take(4).ifBlank { "FILE" }
                    Text(ext, color = colors.inkMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = node.name,
                color = colors.inkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = if (isCompact) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = if (node.isFolder) {
                "$childCount 项"
            } else {
                formatVfsBytes(node.sizeBytes)
            }
            Text(
                text = meta,
                color = colors.inkMuted,
                style = MaterialTheme.typography.labelMedium.tnum(),
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = onMoreClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.MoreVert, "更多", tint = colors.inkMuted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTaskEntity,
    speedBytesPerSec: Long,
    onToggle: () -> Unit,
    onOpenDetail: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val progress = if (task.totalBytes > 0L) (task.downloadedBytes.toFloat() / task.totalBytes).coerceIn(0f, 1f) else 0f
    val isDownloading = task.status == DownloadStatus.DOWNLOADING.name
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.bgSurface)
            .border(0.5.dp, colors.hairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenDetail)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.bgRecessed)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isDownloading) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isDownloading) "暂停" else "继续",
                tint = colors.inkPrimary,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(task.title, color = colors.inkPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(colors.bgRecessed)) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(colors.inkPrimary))
            }
            Text(
                text = if (isDownloading && speedBytesPerSec > 0L) {
                    "${formatVfsBytes(speedBytesPerSec)}/s · ${(progress * 100).toInt()}%"
                } else {
                    "${formatVfsBytes(task.downloadedBytes)} / ${formatVfsBytes(task.totalBytes)}"
                },
                color = colors.inkMuted,
                style = MaterialTheme.typography.labelMedium.tnum(),
            )
        }
        Icon(Icons.Rounded.MoreVert, "更多", tint = colors.inkMuted, modifier = Modifier.size(18.dp).clickable(onClick = onMoreClick))
    }
}

@Composable
private fun EmptyLibraryHint(text: String) {
    Box(Modifier.fillMaxSize().padding(bottom = 100.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MagnetTheme.colors.inkMuted, fontSize = 13.5.sp)
    }
}

@Composable
private fun SheetActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MagnetTheme.colors.inkSecondary,
    onClick: () -> Unit,
) {
    val isError = tint == MagnetSemanticColors.error(MagnetTheme.colors.isDark)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        Text(label, color = if (isError) tint else MagnetTheme.colors.inkPrimary, fontSize = 14.sp)
    }
}

@Composable
private fun FolderNameSheetContent(
    title: String,
    initialValue: String,
    onValueChange: (String) -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(CircleShape)
                .background(colors.bgRecessed)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (initialValue.isEmpty()) {
                Text("输入文件夹名称", color = colors.inkMuted, fontSize = 13.5.sp)
            }
            BasicTextField(
                value = initialValue,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.inkPrimary, fontSize = 13.5.sp),
                cursorBrush = SolidColor(colors.inkPrimary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(colors.bgRecessed)
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Text("取消", color = colors.inkSecondary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(colors.actionBg)
                    .clickable(enabled = initialValue.isNotBlank(), onClick = onConfirm),
                contentAlignment = Alignment.Center,
            ) {
                Text(confirmLabel, color = colors.actionFg, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun formatVfsBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> "%.2f GB".format(bytes / gb)
        bytes >= mb -> "%.1f MB".format(bytes / mb)
        bytes >= kb -> "%.0f KB".format(bytes / kb)
        else -> "$bytes B"
    }
}
