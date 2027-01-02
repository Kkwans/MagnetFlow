package com.magnetflow.feature.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.ui.text.style.TextAlign
import com.magnetflow.core.designsystem.component.MagnetFolderIcon
import com.magnetflow.core.designsystem.component.MagnetFolderIconSize
import com.magnetflow.core.model.DetailBrowseMode
import com.magnetflow.core.model.FileLayoutMode
import com.magnetflow.core.model.MediaCategory
import com.magnetflow.core.model.ThumbnailSize
import com.magnetflow.core.designsystem.component.MagnetSatinSwitch
import com.magnetflow.core.designsystem.component.OpticalChevronRight
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import com.magnetflow.core.designsystem.adaptive.LocalMagnetSplitController
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.metadata.DetailFileBucket
import com.magnetflow.core.metadata.TorrentClassifier
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.TorrentFileEntry

@Composable
fun MagnetDetailScreen(
    infoHash: String,
    magnetUri: String,
    onBack: () -> Unit,
    onOpenVideoPlayer: (infoHash: String, fileIndex: Int) -> Unit,
    onOpenImageViewer: (infoHash: String, startIndex: Int) -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier,
    embeddedInSplitPane: Boolean = false,
    viewModel: MagnetDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val ambientGlow = MagnetTheme.ambientGlow
    val glassStyle = MagnetTheme.glassStyle
    val context = LocalContext.current
    val listState = rememberLazyListState()

    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 18 }
    }

    var showMoreSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showSaveToCloudSheet by remember { mutableStateOf(false) }
    var showViewOptionsSheet by remember { mutableStateOf(false) }
    var showExternalOpenSheet by remember { mutableStateOf(false) }
    var showFrameCountSheet by remember { mutableStateOf(false) }
    var setAsDefaultToggle by remember { mutableStateOf(false) }

    LaunchedEffect(infoHash, magnetUri) {
        viewModel.load(infoHash, magnetUri)
    }

    fun copyMagnet() {
        viewModel.recordInternalCopy()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("magnet", state.magnetUri))
        Toast.makeText(context, "已复制磁力链接", Toast.LENGTH_SHORT).show()
    }

    fun launchExternalApp(appId: String) {
        val uri = Uri.parse(state.magnetUri)
        val pkg = externalAppPackage(appId)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (pkg != null) setPackage(pkg)
        }
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (!launched) {
            runCatching {
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), "打开磁力链接"))
            }.onFailure {
                Toast.makeText(context, "未找到可打开磁力链的应用", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun handleVideoClick(fileIndex: Int) {
        if (state.experimentalOnlinePlay) {
            onOpenVideoPlayer(state.infoHash, fileIndex)
        } else {
            showExternalOpenSheet = true
        }
    }

    val detailHazeState = rememberHazeState()
    Box(modifier = modifier.fillMaxSize().background(colors.bgCanvas)) {
        // Wrap ambient glow + scrollable LazyColumn as sibling haze source under top/bottom glass bars
        Box(modifier = Modifier.fillMaxSize().hazeSource(detailHazeState)) {
        // Seamless Ambient Cover Glow flowing behind status bar & header
        val coverUrl = state.metadata?.previewUrls?.firstOrNull()
        if (ambientGlow && glassStyle != GlassStyle.SOLID && !coverUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
            ) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.32f)
                        .blur(58.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, colors.bgCanvas),
                            ),
                        ),
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 68.dp, bottom = if (state.selectMode) 110.dp else 40.dp),
        ) {
            // v20 Hero Cover + Title & Meta + Primary CTAs + Unified Preview Section
            item {
                val previewUrls = state.metadata?.previewUrls.orEmpty()
                val allCleanFiles = state.visibleGroupedFiles.values.flatten()
                val videoFiles = allCleanFiles.filter { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.VIDEO }
                val imageFiles = allCleanFiles.filter { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.IMAGE }
                val sizeText = formatFileSize(state.metadata?.totalSizeBytes ?: 0L)
                val breakdownText = when {
                    videoFiles.isNotEmpty() && imageFiles.isNotEmpty() -> "${videoFiles.size} 视频 · ${imageFiles.size} 图"
                    videoFiles.isNotEmpty() -> "${videoFiles.size} 视频"
                    imageFiles.isNotEmpty() -> "${imageFiles.size} 图"
                    state.totalCleanFileCount > 0 -> "${state.totalCleanFileCount} 文件"
                    (state.metadata?.fileCount ?: 0) > 0 -> "${state.metadata?.fileCount} 文件"
                    else -> ""
                }
                val openLabel = if (state.defaultExternalApp.isNotBlank()) {
                    "用${externalAppLabel(state.defaultExternalApp)}打开"
                } else {
                    "打开磁力"
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(top = 4.dp, bottom = 16.dp),
                ) {
                    if (!coverUrl.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(colors.bgRecessed)
                                .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp))
                                .clickable {
                                    when {
                                        previewUrls.isNotEmpty() -> onOpenImageViewer(state.infoHash, 0)
                                        videoFiles.isNotEmpty() -> handleVideoClick(videoFiles.first().index)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = coverUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp, max = 250.dp)
                                    .then(if (state.nsfwBlur) Modifier.blur(20.dp) else Modifier),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    Text(
                        text = state.metadata?.title ?: "正在解析种子元数据…",
                        color = colors.inkPrimary,
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 23.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val metaLine = listOfNotNull(
                        sizeText.takeIf { it.isNotBlank() && it != "0 B" },
                        breakdownText.takeIf { it.isNotBlank() },
                        state.sourceName.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (metaLine.isNotEmpty()) {
                        Text(
                            text = metaLine,
                            color = colors.inkSecondary,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp).tnum(),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    // v20 CTAs: Primary = 打开磁力, Secondary = 复制磁力, Right Circle = 收藏
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(colors.actionBg)
                                .clickable {
                                    if (state.defaultExternalApp.isNotBlank()) {
                                        launchExternalApp(state.defaultExternalApp)
                                    } else {
                                        showExternalOpenSheet = true
                                    }
                                },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = colors.actionFg,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = openLabel,
                                color = colors.actionFg,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable(onClick = ::copyMagnet),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "复制磁力",
                                color = colors.inkPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (state.isBookmarked) colors.actionBg else colors.bgRecessed)
                                .clickable(onClick = viewModel::toggleBookmark),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (state.isBookmarked) "已收藏" else "收藏",
                                tint = if (state.isBookmarked) colors.actionFg else colors.inkPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    // Unified 预览 Section (hidden when no previews)
                    if (previewUrls.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "预览 · ${previewUrls.size} 张",
                                    color = colors.inkSecondary,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold).tnum(),
                                )

                            }
                            if (previewUrls.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .height(28.dp)
                                        .clip(CircleShape)
                                        .background(colors.bgRecessed)
                                        .clickable { showFrameCountSheet = true }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = if (state.spriteFrameCount == 0) "全部" else "最多 ${state.spriteFrameCount} 张",
                                        color = colors.inkSecondary,
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium).tnum(),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = colors.inkSecondary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        val shownPreviews = if (state.spriteFrameCount == 0) {
                            previewUrls
                        } else {
                            previewUrls.take(state.spriteFrameCount)
                        }
                        val balancedRows = remember(shownPreviews) {
                            partitionBalancedPreviewRows(shownPreviews)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            var runningIdx = 0
                            balancedRows.forEach { rowUrls ->
                                val rowStartIdx = runningIdx
                                runningIdx += rowUrls.size
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    rowUrls.forEachIndexed { colIdx, url ->
                                        val globalIdx = rowStartIdx + colIdx
                                        var tileFailed by remember(url) { mutableStateOf(false) }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        if (colors.isDark) listOf(Color(0xFF1F222B), Color(0xFF14161C))
                                                        else listOf(Color(0xFFECEFF4), Color(0xFFE1E5ED)),
                                                    ),
                                                )
                                                .clickable { onOpenImageViewer(state.infoHash, globalIdx) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Image,
                                                contentDescription = null,
                                                tint = colors.inkMuted.copy(alpha = 0.55f),
                                                modifier = Modifier.size(18.dp),
                                            )
                                            if (!tileFailed) {
                                                AsyncImage(
                                                    model = url,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    onError = { tileFailed = true },
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .then(if (state.nsfwBlur) Modifier.blur(18.dp) else Modifier),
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

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(0.5.dp)
                        .background(colors.hairline),
                )
            }

            // Extension Filter Tabs + Search Toggle (20dp symmetrical optical edges)
            item {
                val buckets = DetailFileBucket.entries.filter {
                    it == DetailFileBucket.ALL || (state.bucketCounts[it] ?: 0) > 0
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(buckets) { bucket ->
                            val active = state.selectedBucket == bucket
                            val count = state.bucketCounts[bucket] ?: 0
                            Column(
                                modifier = Modifier.clickable { viewModel.selectBucket(bucket) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = bucket.label,
                                        color = if (active) colors.inkPrimary else colors.inkMuted,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Text(
                                        text = count.toString(),
                                        color = (if (active) colors.inkPrimary else colors.inkMuted).copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.labelMedium.tnum(),
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(24.dp)
                                        .height(1.5.dp)
                                        .background(if (active) colors.inkPrimary else Color.Transparent),
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Single 1st-level Browse & Layout button reusing the More menu icon and sheet
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (showViewOptionsSheet) colors.bgRecessed else Color.Transparent)
                                .clickable { showViewOptionsSheet = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = "浏览与排版模式",
                                tint = if (showViewOptionsSheet) colors.inkPrimary else colors.inkMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (state.searchOpen) colors.bgRecessed else Color.Transparent)
                                .clickable(onClick = viewModel::toggleSearchOpen),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "筛选文件",
                                tint = if (state.searchOpen) colors.inkPrimary else colors.inkMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (state.selectMode) {
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(colors.bgRecessed)
                                    .clickable(onClick = viewModel::toggleSelectAllClean)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (state.selectedFileIndices.size == state.totalCleanFileCount && state.totalCleanFileCount > 0) "全不选" else "全选",
                                    color = colors.inkPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            if (state.searchOpen) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 10.dp)
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(colors.bgRecessed)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.fileQuery.isEmpty()) {
                                Text(text = "筛选当前种子内的文件", color = colors.inkMuted, fontSize = 13.sp)
                            }
                            BasicTextField(
                                value = state.fileQuery,
                                onValueChange = viewModel::onFileQueryChanged,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.inkPrimary, fontSize = 13.sp),
                                cursorBrush = SolidColor(colors.inkPrimary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.fileQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清空",
                                tint = colors.inkMuted,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { viewModel.onFileQueryChanged("") },
                            )
                        }
                    }
                }
            }

            when {
                state.isLoading || (state.isLoadingFileTree && state.visibleGroupedFiles.isEmpty()) -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = colors.inkSecondary,
                            )
                            val countHint = state.metadata?.fileCount?.takeIf { it > 0 }
                            val stageText = state.stageMessage.ifBlank {
                                if (countHint != null) "正在从种子节点获取 $countHint 个文件列表…" else "正在解析文件列表…"
                            }
                            Text(
                                text = stageText,
                                color = colors.inkMuted,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                (state.fileTreeError != null || state.errorMessage != null) && state.visibleGroupedFiles.isEmpty() -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = state.fileTreeError ?: state.errorMessage.orEmpty(),
                                color = colors.inkSecondary,
                                fontSize = 13.5.sp,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.actionBg)
                                    .clickable { viewModel.load(infoHash, magnetUri, forceRefresh = true) }
                                    .padding(horizontal = 18.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = "重新获取",
                                    color = colors.actionFg,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                state.visibleGroupedFiles.isEmpty() -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = "没有匹配的文件", color = colors.inkMuted, fontSize = 13.sp)
                        }
                    }
                }

                state.detailBrowseMode == DetailBrowseMode.FOLDER_TREE -> {
                    item(key = "detail_breadcrumb") {
                        val crumbs = state.currentFolderPath.split('/').filter { it.isNotBlank() }
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            item {
                                Text(
                                    text = "根目录",
                                    color = if (crumbs.isEmpty()) colors.inkPrimary else colors.inkMuted,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (crumbs.isEmpty()) FontWeight.SemiBold else FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { viewModel.navigateToFolderPath("") }
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                            itemsIndexed(crumbs) { idx, segment ->
                                val targetPath = crumbs.take(idx + 1).joinToString("/")
                                val isLast = idx == crumbs.lastIndex
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.ChevronRight, null, tint = colors.inkMuted, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = segment,
                                        color = if (isLast) colors.inkPrimary else colors.inkMuted,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { viewModel.navigateToFolderPath(targetPath) }
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (state.fileLayoutMode == FileLayoutMode.GRID) {
                        val dirCards = state.folderChildDirs
                        val fileCards = state.folderChildFiles
                        val combined = dirCards.map { it to (null as TorrentFileEntry?) } +
                            fileCards.map { ("" to 0) to it }
                        items(combined.chunked(2)) { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { (dirEntry, fileEntry) ->
                                    if (fileEntry == null) {
                                        val (dirName, count) = dirEntry
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { viewModel.enterFolder(dirName) },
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
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    MagnetFolderIcon(size = MagnetFolderIconSize.LG)
                                                    Text(
                                                        text = "$count 项",
                                                        color = colors.inkMuted,
                                                        style = MaterialTheme.typography.labelMedium.tnum(),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = dirName,
                                                color = colors.inkPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp),
                                            )
                                        }
                                    } else {
                                        val ext = fileEntry.name.substringAfterLast('.', "").uppercase().take(5).ifBlank { "FILE" }
                                        val bucket = TorrentClassifier.bucketForFile(fileEntry.name)
                                        val thumb = state.metadata?.previewUrls?.getOrNull(fileEntry.index)
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    when {
                                                        state.selectMode -> viewModel.toggleFileSelection(fileEntry.index)
                                                        bucket == DetailFileBucket.VIDEO -> handleVideoClick(fileEntry.index)
                                                        bucket == DetailFileBucket.IMAGE -> {
                                                            val imgOrdinal = state.metadata?.files.orEmpty()
                                                                .filter { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.IMAGE }
                                                                .indexOfFirst { it.index == fileEntry.index }
                                                                .coerceAtLeast(0)
                                                            onOpenImageViewer(state.infoHash, state.metadata?.previewUrls.orEmpty().size + imgOrdinal)
                                                        }
                                                        else -> viewModel.toggleFileSelection(fileEntry.index)
                                                    }
                                                },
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
                                                if (!thumb.isNullOrBlank() && (bucket == DetailFileBucket.VIDEO || bucket == DetailFileBucket.IMAGE)) {
                                                    AsyncImage(
                                                        model = thumb,
                                                        contentDescription = fileEntry.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                } else {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = when (bucket) {
                                                                DetailFileBucket.VIDEO -> Icons.Rounded.PlayCircleOutline
                                                                DetailFileBucket.IMAGE -> Icons.Rounded.Image
                                                                else -> Icons.Rounded.Description
                                                            },
                                                            contentDescription = null,
                                                            tint = colors.inkMuted,
                                                            modifier = Modifier.size(30.dp),
                                                        )
                                                        Text(ext, color = colors.inkSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                            Text(
                                                text = fileEntry.name,
                                                color = colors.inkPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp),
                                            )
                                            Text(
                                                text = formatFileSize(fileEntry.sizeBytes),
                                                color = colors.inkMuted,
                                                style = MaterialTheme.typography.labelMedium.tnum(),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    } else {
                        val isDetailed = state.fileLayoutMode == FileLayoutMode.THUMBNAIL
                        val thumbW = when (state.thumbnailSize) {
                            ThumbnailSize.SMALL -> 54.dp
                            ThumbnailSize.MEDIUM -> 72.dp
                            ThumbnailSize.LARGE -> 92.dp
                        }
                        val thumbH = when (state.thumbnailSize) {
                            ThumbnailSize.SMALL -> 36.dp
                            ThumbnailSize.MEDIUM -> 48.dp
                            ThumbnailSize.LARGE -> 60.dp
                        }
                        items(state.folderChildDirs, key = { "fdir_${it.first}" }) { (dirName, count) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.enterFolder(dirName) }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (isDetailed) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = thumbW, height = thumbH)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.bgRecessed)
                                            .border(0.5.dp, colors.hairline, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MagnetFolderIcon(size = MagnetFolderIconSize.SM)
                                    }
                                } else {
                                    MagnetFolderIcon(size = MagnetFolderIconSize.SM)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dirName, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("$count 个文件", color = colors.inkMuted, style = MaterialTheme.typography.labelMedium.tnum())
                                }
                                OpticalChevronRight(tint = colors.inkMuted)
                            }
                        }
                        itemsIndexed(state.folderChildFiles, key = { _, f -> "ffile_${f.index}" }) { idx, file ->
                            val isSelected = file.index in state.selectedFileIndices
                            val bucket = TorrentClassifier.bucketForFile(file.name)
                            val thumb = state.metadata?.previewUrls?.getOrNull(file.index)
                                ?: if (bucket == DetailFileBucket.VIDEO) state.metadata?.previewUrls?.firstOrNull() else null
                            val ext = file.name.substringAfterLast('.', "").uppercase().take(4).ifBlank { "FILE" }
                            if (idx > 0) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = if (isDetailed) (20.dp + thumbW + 12.dp) else 52.dp, end = 20.dp)
                                        .height(0.5.dp)
                                        .background(colors.hairline),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        when {
                                            state.selectMode -> viewModel.toggleFileSelection(file.index)
                                            bucket == DetailFileBucket.VIDEO -> handleVideoClick(file.index)
                                            bucket == DetailFileBucket.IMAGE -> {
                                                val imgOrdinal = state.metadata?.files.orEmpty()
                                                    .filter { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.IMAGE }
                                                    .indexOfFirst { it.index == file.index }
                                                    .coerceAtLeast(0)
                                                onOpenImageViewer(state.infoHash, state.metadata?.previewUrls.orEmpty().size + imgOrdinal)
                                            }
                                            else -> viewModel.toggleFileSelection(file.index)
                                        }
                                    }
                                    .padding(horizontal = 20.dp, vertical = if (isDetailed) 10.dp else 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (state.selectMode) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) colors.actionBg else Color.Transparent)
                                            .border(1.2.dp, if (isSelected) colors.actionBg else colors.inkMuted, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isSelected) Icon(Icons.Rounded.Check, null, tint = colors.actionFg, modifier = Modifier.size(13.dp))
                                    }
                                }
                                if (isDetailed) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = thumbW, height = thumbH)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.bgRecessed)
                                            .border(0.5.dp, colors.hairline, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!thumb.isNullOrBlank() && (bucket == DetailFileBucket.VIDEO || bucket == DetailFileBucket.IMAGE)) {
                                            AsyncImage(
                                                model = thumb,
                                                contentDescription = file.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .then(if (state.nsfwBlur) Modifier.blur(16.dp) else Modifier),
                                            )
                                            if (bucket == DetailFileBucket.VIDEO) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Black.copy(alpha = 0.22f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(Icons.Rounded.PlayCircleOutline, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        } else {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Icon(
                                                    imageVector = when (bucket) {
                                                        DetailFileBucket.VIDEO -> Icons.Rounded.PlayCircleOutline
                                                        DetailFileBucket.IMAGE -> Icons.Rounded.Image
                                                        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
                                                    },
                                                    contentDescription = null,
                                                    tint = colors.inkMuted,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                                if (state.thumbnailSize != ThumbnailSize.SMALL) {
                                                    Text(ext, color = colors.inkMuted, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                } else if (!state.selectMode) {
                                    Icon(
                                        imageVector = when (bucket) {
                                            DetailFileBucket.VIDEO -> Icons.Rounded.PlayCircleOutline
                                            DetailFileBucket.IMAGE -> Icons.Rounded.Image
                                            else -> Icons.AutoMirrored.Rounded.InsertDriveFile
                                        },
                                        contentDescription = null,
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name,
                                        color = colors.inkPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = if (isDetailed) 2 else 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatFileSize(file.sizeBytes)} · $ext",
                                        color = colors.inkMuted,
                                        style = MaterialTheme.typography.labelMedium.tnum(),
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                if (!state.selectMode && (bucket == DetailFileBucket.VIDEO || bucket == DetailFileBucket.IMAGE)) {
                                    OpticalChevronRight(tint = colors.inkMuted)
                                }
                            }
                        }
                    }
                }

                else -> {
                    state.visibleGroupedFiles.forEach { (dir, files) ->
                        val collapsed = dir in state.collapsedDirs
                        item(key = "dir_$dir") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.toggleDirCollapsed(dir) }
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (collapsed) Icons.Rounded.KeyboardArrowRight else Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = dir,
                                        color = colors.inkMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = files.size.toString(),
                                    color = colors.inkMuted,
                                    style = MaterialTheme.typography.labelMedium.tnum(),
                                )
                            }
                        }
                        if (!collapsed) {
                            itemsIndexed(files, key = { _, f -> "file_${f.index}" }) { idx, file ->
                                if (idx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = if (state.selectMode) 76.dp else 52.dp,
                                                end = 20.dp,
                                            )
                                            .height(0.5.dp)
                                            .background(colors.hairline),
                                    )
                                }
                                DetailFileRow(
                                    file = file,
                                    selectMode = state.selectMode,
                                    checked = file.index in state.selectedFileIndices,
                                    watchedPct = state.watchedPctByFile[file.index],
                                    onClick = {
                                        if (state.selectMode) {
                                            viewModel.toggleFileSelection(file.index)
                                        } else {
                                            when (TorrentClassifier.bucketForFile(file.name)) {
                                                DetailFileBucket.VIDEO -> handleVideoClick(file.index)
                                                DetailFileBucket.IMAGE -> {
                                                    val imgOrdinal = state.metadata?.files.orEmpty()
                                                        .filter { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.IMAGE }
                                                        .indexOfFirst { it.index == file.index }
                                                        .coerceAtLeast(0)
                                                    onOpenImageViewer(state.infoHash, state.metadata?.previewUrls.orEmpty().size + imgOrdinal)
                                                }
                                                else -> Toast.makeText(context, "已选中 ${file.name}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Smart Ad Filter Hidden Drawer
            if (state.hiddenJunkFiles.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = viewModel::toggleHiddenJunkDrawer)
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "已自动隐藏 ${state.hiddenJunkFiles.size} 个广告与杂项文件",
                                color = colors.inkMuted,
                                fontSize = 12.sp,
                            )
                            Icon(
                                imageVector = if (state.showHiddenJunkDrawer) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (state.showHiddenJunkDrawer) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.bgSurface)
                                    .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp)),
                            ) {
                                state.hiddenJunkFiles.forEachIndexed { idx, jf ->
                                    if (idx > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp)
                                                .height(0.5.dp)
                                                .background(colors.hairline),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = jf.name,
                                                color = colors.inkSecondary.copy(alpha = 0.72f),
                                                fontSize = 12.sp,
                                                textDecoration = TextDecoration.LineThrough,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${jf.adReason.orEmpty()} · ${formatFileSize(jf.sizeBytes)}",
                                                color = colors.inkMuted,
                                                style = MaterialTheme.typography.labelSmall.tnum(),
                                                modifier = Modifier.padding(top = 2.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.bgRecessed)
                                                .clickable { viewModel.restoreHiddenFile(jf.index) }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                        ) {
                                            Text(
                                                text = "恢复",
                                                color = colors.inkSecondary,
                                                fontSize = 11.sp,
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
        }

        // Seamless Top Bar (Transparent at scroll=0 -> Frosted on scroll)
        if (isScrolled) {
            MagnetGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                role = GlassRole.BAR,
                hazeState = detailHazeState,
                showBorder = false,
            ) {
                Column {
                    DetailTopBarContent(
                        selectMode = state.selectMode,
                        embeddedInSplitPane = embeddedInSplitPane,
                        onBack = onBack,
                        onExitSelect = viewModel::toggleSelectMode,
                        onMore = { showMoreSheet = true },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(colors.hairline),
                    )
                }
            }
        } else {
            DetailTopBarContent(
                selectMode = state.selectMode,
                embeddedInSplitPane = embeddedInSplitPane,
                onBack = onBack,
                onExitSelect = viewModel::toggleSelectMode,
                onMore = { showMoreSheet = true },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Sticky Selection Download Bar
        if (state.selectMode) {
            MagnetGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                role = GlassRole.BAR,
                hazeState = detailHazeState,
                showBorder = false,
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(colors.hairline),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "已选 ${state.selectedFileIndices.size} 项",
                                color = colors.inkPrimary,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp).tnum(),
                            )
                            Text(
                                text = formatFileSize(state.selectedSizeBytes),
                                color = colors.inkMuted,
                                style = MaterialTheme.typography.labelMedium.tnum(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.selectedFileIndices.isNotEmpty()) colors.actionBg else colors.bgRecessed,
                                )
                                .clickable(enabled = state.selectedFileIndices.isNotEmpty()) {
                                    viewModel.startDownloadSelected(
                                        onStarted = {
                                            Toast.makeText(context, "已加入下载队列", Toast.LENGTH_SHORT).show()
                                            onOpenDownloads()
                                        },
                                        onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                                    )
                                }
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "下载所选",
                                color = if (state.selectedFileIndices.isNotEmpty()) colors.actionFg else colors.inkMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // v20 More Actions Sheet: 2 Independent sheet-group Cards (Actions + Switch)
        MagnetGlassBottomSheet(visible = showMoreSheet, onDismissRequest = { showMoreSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "更多操作",
                    color = colors.inkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                // Card 1: Actions Group
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.sheetCardBg)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp)),
                ) {
                    var hasPrevRow = false
                    if (state.experimentalDownload) {
                        DetailSheetCardRow(Icons.Rounded.Download, if (state.selectMode) "退出选择下载" else "选择文件下载") {
                            showMoreSheet = false
                            viewModel.toggleSelectMode()
                        }
                        hasPrevRow = true
                    }
                    if (state.experimentalCloudDrive) {
                        if (hasPrevRow) Box(Modifier.fillMaxWidth().padding(start = 46.dp).height(0.5.dp).background(colors.hairline))
                        DetailSheetCardRow(Icons.Rounded.CloudUpload, "保存到云盘") {
                            showMoreSheet = false
                            showSaveToCloudSheet = true
                        }
                        hasPrevRow = true
                    }
                    if (hasPrevRow) Box(Modifier.fillMaxWidth().padding(start = 46.dp).height(0.5.dp).background(colors.hairline))
                    DetailSheetCardRow(Icons.Rounded.ContentCopy, "复制磁力链接") {
                        showMoreSheet = false
                        copyMagnet()
                    }
                    Box(Modifier.fillMaxWidth().padding(start = 46.dp).height(0.5.dp).background(colors.hairline))
                    DetailSheetCardRow(Icons.AutoMirrored.Rounded.OpenInNew, "用其他应用打开") {
                        showMoreSheet = false
                        showExternalOpenSheet = true
                    }
                    Box(Modifier.fillMaxWidth().padding(start = 46.dp).height(0.5.dp).background(colors.hairline))
                    DetailSheetCardRow(Icons.Rounded.Info, "查看种子信息") {
                        showMoreSheet = false
                        showInfoSheet = true
                    }
                }
                // Card 2: Switches Group
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.sheetCardBg)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp))
                        .clickable(onClick = viewModel::toggleAdFilter)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
                        Text("自动隐藏广告文件", color = colors.inkPrimary, fontSize = 14.sp)
                    }
                    MagnetSatinSwitch(checked = state.adFilterEnabled, onCheckedChange = { viewModel.toggleAdFilter() })
                }
            }
        }

        // External App Picker Sheet (with 设为默认打开方式 toggle)
        MagnetGlassBottomSheet(visible = showExternalOpenSheet, onDismissRequest = { showExternalOpenSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "选择打开方式",
                    color = colors.inkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.sheetCardBg)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp)),
                ) {
                    val apps = listOf(
                        "thunder" to "迅雷",
                        "115" to "115",
                        "pikpak" to "PikPak",
                        "system" to "系统默认",
                    )
                    apps.forEachIndexed { idx, (appId, label) ->
                        if (idx > 0) Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(colors.hairline))
                        val isDefault = state.defaultExternalApp == appId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (setAsDefaultToggle) {
                                        viewModel.setDefaultExternalApp(appId)
                                    }
                                    showExternalOpenSheet = false
                                    launchExternalApp(appId)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            if (isDefault) {
                                Icon(Icons.Rounded.Check, null, tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.sheetCardBg)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp))
                        .clickable { setAsDefaultToggle = !setAsDefaultToggle }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("设为默认打开方式", color = colors.inkPrimary, fontSize = 14.sp)
                    MagnetSatinSwitch(checked = setAsDefaultToggle, onCheckedChange = { setAsDefaultToggle = it })
                }
            }
        }

        // Preview Sprite Frame Count Picker Sheet
        MagnetGlassBottomSheet(visible = showFrameCountSheet, onDismissRequest = { showFrameCountSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("预览帧数量", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.sheetCardBg)
                        .border(0.5.dp, colors.hairline, RoundedCornerShape(16.dp)),
                ) {
                    listOf(4, 6, 9, 12, 16, 0).forEachIndexed { idx, count ->
                        if (idx > 0) Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(colors.hairline))
                        val active = state.spriteFrameCount == count
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setSpriteFrameCount(count)
                                    showFrameCountSheet = false
                                }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (count == 0) "全部" else "$count 张",
                                color = colors.inkPrimary,
                                fontSize = 14.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            if (active) {
                                Icon(Icons.Rounded.Check, null, tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Save to Cloud Drive Target Folder Sheet
        MagnetGlassBottomSheet(visible = showSaveToCloudSheet, onDismissRequest = { showSaveToCloudSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "保存到云盘",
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
                            showSaveToCloudSheet = false
                            viewModel.saveToCloudDrive(null) { count ->
                                Toast.makeText(context, "已保存 $count 个文件到云盘根目录", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MagnetFolderIcon(size = MagnetFolderIconSize.SM)
                    Text("云盘根目录", color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                state.vfsFolders.forEach { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showSaveToCloudSheet = false
                                viewModel.saveToCloudDrive(folder.id) { count ->
                                    Toast.makeText(context, "已保存 $count 个文件到「${folder.name}」", Toast.LENGTH_SHORT).show()
                                }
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

        // Decoupled Browse Mode + Layout Mode Sheet
        MagnetGlassBottomSheet(visible = showViewOptionsSheet, onDismissRequest = { showViewOptionsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("浏览与排版", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("目录浏览模式", color = colors.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        DetailBrowseMode.FOLDER_TREE to "文件夹层级",
                        DetailBrowseMode.GROUPED_COLLAPSIBLE to "折叠分组",
                    ).forEach { (mode, label) ->
                        val active = state.detailBrowseMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) colors.actionBg else colors.bgRecessed)
                                .clickable { viewModel.setBrowseMode(mode) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, color = if (active) colors.actionFg else colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Text("文件排版模式", color = colors.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        FileLayoutMode.THUMBNAIL to "详细列表",
                        FileLayoutMode.GRID to "网格卡片",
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

        // Torrent Info Sheet
        MagnetGlassBottomSheet(visible = showInfoSheet, onDismissRequest = { showInfoSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("种子信息", color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.bgRecessed)
                        .padding(12.dp),
                ) {
                    Text("特征码 (InfoHash)", color = colors.inkMuted, fontSize = 11.5.sp)
                    Text(
                        text = state.infoHash,
                        color = colors.inkPrimary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.bgRecessed)
                            .padding(12.dp),
                    ) {
                        Text("总大小", color = colors.inkMuted, fontSize = 11.5.sp)
                        Text(
                            text = formatFileSize(state.metadata?.totalSizeBytes ?: 0L),
                            color = colors.inkPrimary,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium).tnum(),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.bgRecessed)
                            .padding(12.dp),
                    ) {
                        Text("解析来源层级", color = colors.inkMuted, fontSize = 11.5.sp)
                        Text(
                            text = "Tier ${state.metadata?.resolvedTier ?: 0}",
                            color = colors.inkPrimary,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium).tnum(),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTopBarContent(
    selectMode: Boolean,
    embeddedInSplitPane: Boolean,
    onBack: () -> Unit,
    onExitSelect: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MagnetTheme.colors
    val splitController = LocalMagnetSplitController.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (embeddedInSplitPane && splitController != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.bgRecessed)
                    .clickable(onClick = { splitController.toggleLeftPane() }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (splitController.leftCollapsed) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess,
                    contentDescription = if (splitController.leftCollapsed) "展开左侧列表" else "全宽查看详情",
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else if (!embeddedInSplitPane) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.bgRecessed)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
            }
        } else {
            Spacer(modifier = Modifier.size(36.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selectMode) {
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(colors.bgRecessed)
                        .clickable(onClick = onExitSelect)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("完成选择", color = colors.inkPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.bgRecessed)
                    .clickable(onClick = onMore),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "更多", tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun DetailFileRow(
    file: TorrentFileEntry,
    selectMode: Boolean,
    checked: Boolean,
    watchedPct: Int?,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val bucket = TorrentClassifier.bucketForFile(file.name)
    val isPlayable = bucket == DetailFileBucket.VIDEO || bucket == DetailFileBucket.IMAGE
    val icon = when (bucket) {
        DetailFileBucket.VIDEO -> Icons.Rounded.PlayCircleOutline
        DetailFileBucket.SUBTITLE -> Icons.Rounded.ClosedCaption
        DetailFileBucket.IMAGE -> Icons.Rounded.Image
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
    val ext = file.name.substringAfterLast('.', "").uppercase()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (selectMode) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (checked) colors.actionBg else Color.Transparent)
                    .border(1.5.dp, if (checked) colors.actionBg else colors.hairlineStrong, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.actionFg, modifier = Modifier.size(12.dp))
                }
            }
        }
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPlayable) colors.inkPrimary else colors.inkMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                color = colors.inkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = formatFileSize(file.sizeBytes),
                    color = colors.inkSecondary,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold).tnum(),
                )
                file.durationMs?.takeIf { it > 0L }?.let { dur ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.bgRecessed)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = formatDuration(dur),
                            color = colors.inkPrimary,
                            style = MaterialTheme.typography.labelMedium.tnum(),
                        )
                    }
                }
                if (ext.isNotEmpty()) {
                    Text(text = ext, color = colors.inkMuted, fontSize = 11.sp)
                }
                if (watchedPct != null && watchedPct > 0) {
                    Text(
                        text = "· 已看 $watchedPct%",
                        color = colors.inkSecondary,
                        style = MaterialTheme.typography.labelMedium.tnum(),
                    )
                }
            }
        }
        if (!selectMode && isPlayable) {
            OpticalChevronRight(tint = colors.inkMuted)
        }
    }
}

@Composable
private fun DetailSheetCardRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
        Text(label, color = colors.inkPrimary, fontSize = 14.sp)
    }
}

private fun externalAppLabel(appId: String): String = when (appId) {
    "thunder" -> "迅雷"
    "115" -> "115"
    "pikpak" -> "PikPak"
    "system" -> "系统默认"
    else -> appId
}

private fun externalAppPackage(appId: String): String? = when (appId) {
    "thunder" -> "com.xunlei.downloadprovider"
    "115" -> "com.ylmf.androidclient"
    "pikpak" -> "com.pikcloud.pikpak"
    else -> null
}

internal fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    if (gb >= 1.0) return "%.2f GB".format(gb)
    val mb = bytes / (1024.0 * 1024.0)
    if (mb >= 1.0) return "%.1f MB".format(mb)
    val kb = bytes / 1024.0
    if (kb >= 1.0) return "%.0f KB".format(kb)
    return "$bytes B"
}

internal fun formatDuration(ms: Long): String {
    val total = (ms / 1_000L).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/**
 * Partitions preview URLs into balanced rows (2 or 3 items per row) so grids never leave
 * awkward empty holes (e.g. 5 -> [2, 3], 4 -> [2, 2], 7 -> [2, 2, 3], 8 -> [2, 3, 3]).
 */
private fun partitionBalancedPreviewRows(urls: List<String>): List<List<String>> {
    val n = urls.size
    if (n <= 3) return if (n == 0) emptyList() else listOf(urls)
    val rowSizes = when {
        n == 4 -> listOf(2, 2)
        n % 3 == 0 -> List(n / 3) { 3 }
        n % 3 == 1 -> listOf(2, 2) + List((n - 4) / 3) { 3 }
        else -> listOf(2) + List((n - 2) / 3) { 3 }
    }
    val rows = mutableListOf<List<String>>()
    var offset = 0
    for (size in rowSizes) {
        rows.add(urls.subList(offset, (offset + size).coerceAtMost(n)))
        offset += size
    }
    return rows
}
