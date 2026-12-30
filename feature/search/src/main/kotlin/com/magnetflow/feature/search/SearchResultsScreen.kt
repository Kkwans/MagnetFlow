package com.magnetflow.feature.search

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.MagnetItem
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.search.SearchSortMode
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@Composable
fun SearchResultsScreen(
    query: String,
    onBack: () -> Unit,
    onEditQuery: (currentQuery: String) -> Unit,
    onOpenDetail: (infoHash: String, magnetUri: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchResultsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MagnetTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var showSortSheet by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<MagnetItem?>(null) }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()

    LaunchedEffect(query) {
        viewModel.startSearchIfNeeded(query)
    }

    // Two-stage viewport lazy metadata enrichment (300ms scroll-idle debounce)
    LaunchedEffect(listState, gridState, state.viewMode, state.displayedItems) {
        snapshotFlow {
            val isScrolling = if (state.viewMode == ResultViewMode.LIST) {
                listState.isScrollInProgress
            } else {
                gridState.isScrollInProgress
            }
            val visibleIndices = if (state.viewMode == ResultViewMode.LIST) {
                listState.layoutInfo.visibleItemsInfo.map { it.index }
            } else {
                gridState.layoutInfo.visibleItemsInfo.map { it.index }
            }
            isScrolling to visibleIndices
        }
            .debounce(300L)
            .filter { (scrolling, _) -> !scrolling }
            .collect { (_, indices) ->
                val visible = indices.mapNotNull { state.displayedItems.getOrNull(it) }
                if (visible.isNotEmpty()) {
                    viewModel.enrichVisibleItems(visible)
                }
            }
    }

    fun openResolved(item: MagnetItem) {
        scope.launch {
            val resolved = viewModel.resolveItemMagnet(item)
            if (resolved != null) {
                onOpenDetail(resolved.first, resolved.second)
            } else {
                Toast.makeText(context, "未能解析该资源磁力链接", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val screenHazeState = rememberHazeState()
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = with(LocalDensity.current) { headerHeightPx.toDp() }

    Box(modifier = modifier.fillMaxSize().background(colors.bgCanvas)) {
        // Results Body scrolls underneath the sticky frosted header for real Haze blur
        Box(modifier = Modifier.fillMaxSize().hazeSource(screenHazeState)) {
            when {
                state.isSearching && state.displayedItems.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(top = headerHeightDp)) {
                        LoadingSkeletonList()
                    }
                }

                state.displayedItems.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = headerHeightDp)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = state.statusMessage ?: "未找到相关资源",
                            color = colors.inkSecondary,
                            fontSize = 14.sp,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.actionBg)
                                .clickable(onClick = viewModel::retrySearch)
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = "重新搜索",
                                color = colors.actionFg,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                state.viewMode == ResultViewMode.GRID -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 184.dp),
                        state = gridState,
                        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = headerHeightDp + 14.dp, bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(
                            items = state.displayedItems,
                            key = { it.infoHash.ifBlank { it.detailUrl ?: it.title } },
                        ) { item ->
                            ResultGridCard(
                                item = item,
                                query = state.query,
                                nsfwBlur = state.nsfwBlur,
                                onClick = { openResolved(item) },
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = headerHeightDp + 4.dp, bottom = 32.dp),
                    ) {
                        itemsIndexed(
                            items = state.displayedItems,
                            key = { _, it -> it.infoHash.ifBlank { it.detailUrl ?: it.title } },
                        ) { idx, item ->
                            if (idx > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 98.dp)
                                        .height(0.5.dp)
                                        .background(colors.hairline),
                                )
                            }
                            ResultListRow(
                                item = item,
                                query = state.query,
                                nsfwBlur = state.nsfwBlur,
                                onClick = { openResolved(item) },
                                onMoreClick = { actionTarget = item },
                            )
                        }
                    }
                }
            }
        }

        // Sticky Frosted Compound Header — 1:1 with prototype renderSearchResults()
        MagnetGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onSizeChanged { headerHeightPx = it.height },
            role = GlassRole.BAR,
            hazeState = screenHazeState,
            showBorder = false,
        ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RoundBarButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable { onEditQuery(state.query.ifBlank { query }) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = state.query.ifBlank { query }.ifBlank { "全部资源" },
                                color = colors.inkPrimary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(14.dp),
                            )
                        }

                        RoundBarButton(
                            onClick = viewModel::toggleNsfwBlur,
                            highlighted = state.nsfwBlur,
                        ) {
                            Icon(
                                imageVector = if (state.nsfwBlur) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "NSFW 模糊",
                                tint = if (state.nsfwBlur) colors.actionFg else colors.inkSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable { showSortSheet = true }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = sortLabel(state.sortMode),
                                color = colors.inkSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }

                        RoundBarButton(onClick = viewModel::toggleViewMode) {
                            Icon(
                                imageVector = if (state.viewMode == ResultViewMode.LIST) {
                                    Icons.Rounded.GridView
                                } else {
                                    Icons.Rounded.ViewAgenda
                                },
                                contentDescription = "切换视图",
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Source Tabs Row
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item {
                            SourceTabPill(
                                label = "全部",
                                count = state.totalMergedCount,
                                active = state.activeSourceTab == SearchResultsUiState.ALL_TAB_ID,
                                loading = state.isSearching,
                                hasError = false,
                                onClick = { viewModel.selectSourceTab(SearchResultsUiState.ALL_TAB_ID) },
                            )
                        }
                        if (state.isSearching) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.bgRecessed)
                                        .clickable(onClick = viewModel::stopSearch)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = "停止搜索",
                                        tint = colors.inkSecondary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "停止",
                                        color = colors.inkSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                        items(state.sourceTabs, key = { it.sourceId }) { tab ->
                            SourceTabPill(
                                label = tab.sourceName,
                                count = tab.count,
                                active = state.activeSourceTab == tab.sourceId,
                                loading = tab.isLoading,
                                hasError = tab.status == SourceStatus.CF_BLOCKED || tab.status == SourceStatus.ERROR || tab.status == SourceStatus.TIMEOUT,
                                onClick = { viewModel.selectSourceTab(tab.sourceId) },
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(colors.hairline),
                    )
                }
            }

        // Sort Picker Glass Sheet
        MagnetGlassBottomSheet(visible = showSortSheet, onDismissRequest = { showSortSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "排序方式",
                    color = colors.inkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                listOf(
                    SearchSortMode.RELEVANCE to "相关度优先",
                    SearchSortMode.SIZE to "体积从大到小",
                    SearchSortMode.DATE to "最新收录",
                ).forEach { (mode, label) ->
                    val selected = state.sortMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) colors.accentSoft else Color.Transparent)
                            .clickable {
                                viewModel.selectSortMode(mode)
                                showSortSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            color = colors.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Result Item Action Glass Sheet
        val currentTarget = actionTarget
        MagnetGlassBottomSheet(
            visible = currentTarget != null,
            onDismissRequest = { actionTarget = null },
        ) {
            if (currentTarget != null) {
                val bookmarked = currentTarget.infoHash in state.bookmarkedHashes
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = currentTarget.title,
                        color = colors.inkPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    SheetActionRow(
                        icon = Icons.Rounded.ContentCopy,
                        label = "复制磁力链接",
                        onClick = {
                            actionTarget = null
                            scope.launch {
                                val resolved = viewModel.resolveItemMagnet(currentTarget)
                                if (resolved != null) {
                                    clipboard.setText(AnnotatedString(resolved.second))
                                    Toast.makeText(context, "已复制磁力链接", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "解析失败", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    )
                    SheetActionRow(
                        icon = if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        label = if (bookmarked) "取消收藏" else "收藏资源",
                        onClick = {
                            viewModel.toggleBookmark(currentTarget)
                            actionTarget = null
                        },
                    )
                    SheetActionRow(
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        label = "外部应用打开",
                        onClick = {
                            actionTarget = null
                            scope.launch {
                                val resolved = viewModel.resolveItemMagnet(currentTarget)
                                if (resolved != null) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(resolved.second)))
                                    }.onFailure {
                                        Toast.makeText(context, "未找到可打开磁力链的应用", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RoundBarButton(
    onClick: () -> Unit,
    highlighted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = MagnetTheme.colors
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (highlighted) colors.actionBg else colors.bgRecessed)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun SourceTabPill(
    label: String,
    count: Int,
    active: Boolean,
    loading: Boolean,
    hasError: Boolean,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) colors.actionBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            color = if (active) colors.actionFg else colors.inkSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        when {
            loading -> CircularProgressIndicator(
                modifier = Modifier.size(10.dp),
                strokeWidth = 1.5.dp,
                color = if (active) colors.actionFg else colors.inkMuted,
            )
            hasError -> Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFD9822B)),
            )
            count > 0 -> Text(
                text = count.toString(),
                color = if (active) colors.actionFg.copy(alpha = 0.72f) else colors.inkMuted,
                style = MaterialTheme.typography.labelSmall.tnum(),
            )
        }
    }
}

@Composable
private fun ResultListRow(
    item: MagnetItem,
    query: String,
    nsfwBlur: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(86.dp)
                .height(58.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.bgSurface),
            contentAlignment = Alignment.Center,
        ) {
            val cover = item.previewUrls.firstOrNull()
            if (!cover.isNullOrBlank()) {
                AsyncImage(
                    model = cover,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (nsfwBlur) Modifier.blur(20.dp) else Modifier),
                )
            } else {
                Text(
                    text = placeholderBadgeForTitle(item.title),
                    color = colors.inkMuted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = highlightKeyword(item.title, query, colors.accent),
                color = colors.inkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val metaLine = buildList {
                if (item.sizeText.isNotBlank()) add(item.sizeText)
                item.fileCount?.let { add("$it 个文件") }
            }.joinToString(" · ")
            if (metaLine.isNotEmpty()) {
                Text(
                    text = metaLine,
                    color = colors.inkSecondary,
                    style = MaterialTheme.typography.bodySmall.tnum(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            val sourceLine = buildList {
                if (item.sourceNames.isNotEmpty()) add(item.sourceNames.joinToString(", "))
                val formattedDate = formatDisplayDate(item.dateText)
                if (formattedDate.isNotBlank()) add(formattedDate)
            }.joinToString(" · ")
            Text(
                text = sourceLine,
                color = colors.inkMuted,
                style = MaterialTheme.typography.labelMedium.tnum(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.bgRecessed)
                .clickable(onClick = onMoreClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "更多操作",
                tint = colors.inkMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ResultGridCard(
    item: MagnetItem,
    query: String,
    nsfwBlur: Boolean,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.bgSurface),
            contentAlignment = Alignment.Center,
        ) {
            val cover = item.previewUrls.firstOrNull()
            if (!cover.isNullOrBlank()) {
                AsyncImage(
                    model = cover,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (nsfwBlur) Modifier.blur(20.dp) else Modifier),
                )
            } else {
                Text(
                    text = placeholderBadgeForTitle(item.title),
                    color = colors.inkMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp,
                )
            }
            if (item.sizeText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.60f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = item.sizeText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall.tnum(),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = highlightKeyword(item.title, query, colors.accent),
            color = colors.inkPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 18.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = buildList {
                item.sourceNames.firstOrNull()?.let { add(it) }
                item.fileCount?.let { add("$it 文件") }
            }.joinToString(" · "),
            color = colors.inkMuted,
            style = MaterialTheme.typography.labelMedium.tnum(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

@Composable
private fun LoadingSkeletonList() {
    val colors = MagnetTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(6) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(86.dp)
                        .height(58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.bgRecessed),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.bgRecessed),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.48f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.bgRecessed),
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            color = colors.inkPrimary,
            fontSize = 14.sp,
        )
    }
}

private fun sortLabel(mode: SearchSortMode): String = when (mode) {
    SearchSortMode.RELEVANCE -> "热度"
    SearchSortMode.SIZE -> "体积"
    SearchSortMode.DATE -> "时间"
}

private fun placeholderBadgeForTitle(title: String): String {
    val lower = title.lowercase()
    return when {
        listOf(".mp4", ".mkv", ".avi", ".mov", ".wmv", "1080p", "2160p", "4k", "x265", "hevc", "web-dl", "h264", "s01e", "s02e", "s03e", "s04e").any { lower.contains(it) } -> "VIDEO"
        listOf(".flac", ".mp3", ".aac", ".wav", "ost").any { lower.contains(it) } -> "AUDIO"
        listOf(".jpg", ".png", ".webp", "图集", "写真", "comic", "manga").any { lower.contains(it) } -> "IMG"
        lower.endsWith(".iso") || lower.contains("linux") || lower.contains("ubuntu") -> "ISO"
        listOf(".zip", ".rar", ".7z", ".tar").any { lower.contains(it) } -> "ARC"
        else -> "MAGNET"
    }
}

private fun formatDisplayDate(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val epochSec = trimmed.toLongOrNull()
    if (epochSec != null && epochSec in 1_000_000_000L..4_000_000_000L) {
        return runCatching {
            val date = java.time.Instant.ofEpochSecond(epochSec)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
            "%04d/%02d/%02d".format(date.year, date.monthValue, date.dayOfMonth)
        }.getOrDefault(trimmed)
    }
    return trimmed
}

private fun highlightKeyword(title: String, query: String, highlightColor: Color): AnnotatedString {
    val kw = query.trim()
    if (kw.isEmpty()) return AnnotatedString(title)
    return buildAnnotatedString {
        append(title)
        val idx = title.indexOf(kw, ignoreCase = true)
        if (idx >= 0) {
            addStyle(
                style = SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold),
                start = idx,
                end = idx + kw.length,
            )
        }
    }
}
