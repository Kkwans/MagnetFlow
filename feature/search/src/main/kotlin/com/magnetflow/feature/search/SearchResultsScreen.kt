package com.magnetflow.feature.search

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.magnetflow.core.designsystem.component.KeywordHighlighter
import com.magnetflow.core.designsystem.glass.GlassRole
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassSurface
import com.magnetflow.core.designsystem.theme.MagnetSemanticColors
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.designsystem.theme.tnum
import com.magnetflow.core.model.ClipboardMonitor
import com.magnetflow.core.model.KeywordHighlightColor
import com.magnetflow.core.model.KeywordHighlightStyle
import com.magnetflow.core.model.MagnetItem
import com.magnetflow.core.model.MagnetNavPayloadStore
import com.magnetflow.core.model.SearchResultLayout
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.search.InfoHashNormalizer
import com.magnetflow.core.search.SearchSortMode
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@Composable
fun SearchResultsScreen(
    query: String,
    onBack: () -> Unit,
    onEditQuery: (currentQuery: String) -> Unit,
    onOpenDetail: (infoHash: String, magnetUri: String) -> Unit,
    onOpenSourceDetail: (sourceId: String) -> Unit = {},
    onOpenSourceVerify: (sourceId: String) -> Unit = onOpenSourceDetail,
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
    var historySheetSource by remember { mutableStateOf<SourceTabState?>(null) }
    val sourceLogs by remember(historySheetSource?.sourceId) {
        val sid = historySheetSource?.sourceId
        if (sid != null) viewModel.observeSourceLogs(sid) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(query) {
        viewModel.startSearchIfNeeded(query)
    }

    val tabIds = remember(state.sourceTabs) {
        listOf(SearchResultsUiState.ALL_TAB_ID) + state.sourceTabs.map { it.sourceId }
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabIds.size.coerceAtLeast(1) })
    val tabsRowState = rememberLazyListState()

    LaunchedEffect(pagerState.currentPage, tabIds) {
        val targetId = tabIds.getOrNull(pagerState.currentPage) ?: SearchResultsUiState.ALL_TAB_ID
        if (state.activeSourceTab != targetId) {
            viewModel.selectSourceTab(targetId)
        }
        runCatching {
            val scrollIdx = pagerState.currentPage.coerceIn(0, (tabIds.size - 1).coerceAtLeast(0))
            tabsRowState.animateScrollToItem(scrollIdx)
        }
    }

    LaunchedEffect(state.activeSourceTab, tabIds) {
        val idx = tabIds.indexOf(state.activeSourceTab)
        if (idx >= 0 && idx != pagerState.currentPage) {
            pagerState.animateScrollToPage(idx)
        }
    }

    fun openResolved(item: MagnetItem) {
        scope.launch {
            val resolved = viewModel.resolveItemMagnet(item)
            if (resolved != null) {
                MagnetNavPayloadStore.put(
                    infoHash = resolved.first,
                    magnetUri = resolved.second,
                    title = item.title,
                    sizeBytes = item.sizeBytes,
                    sourceName = item.sourceNames.firstOrNull().orEmpty(),
                )
                onOpenDetail(resolved.first, resolved.second)
            } else {
                Toast.makeText(context, "未能解析该资源磁力链接", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val screenHazeState = rememberHazeState()
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = with(LocalDensity.current) { headerHeightPx.toDp() }
    val rawProgress = if (state.totalSources > 0) {
        (state.completedSources.toFloat() / state.totalSources.toFloat()).coerceIn(0f, 1f)
    } else {
        if (state.isSearching) 0.08f else 1f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(260),
        label = "search_progress",
    )

    val pullUpConnection = remember(state.isLoadingMore, state.hasMorePages, state.isSearching) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (available.y < -24f && !state.isLoadingMore && !state.isSearching && state.hasMorePages) {
                    viewModel.loadNextPage()
                }
                return Offset.Zero
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(colors.bgCanvas)) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(screenHazeState)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { page -> tabIds.getOrNull(page) ?: "page_$page" },
            ) { page ->
                val pageTabId = tabIds.getOrNull(page) ?: SearchResultsUiState.ALL_TAB_ID
                val isAllTab = pageTabId == SearchResultsUiState.ALL_TAB_ID
                val tabState = if (isAllTab) null else state.sourceTabs.firstOrNull { it.sourceId == pageTabId }
                val pageItems = if (isAllTab) state.displayedItems else state.itemsBySource[pageTabId].orEmpty()
                val listState = rememberLazyListState()
                val staggeredState = rememberLazyStaggeredGridState()

                LaunchedEffect(listState, staggeredState, state.resultLayout, pageItems) {
                    snapshotFlow {
                        val isScrolling = if (state.resultLayout == SearchResultLayout.MASONRY) {
                            staggeredState.isScrollInProgress
                        } else {
                            listState.isScrollInProgress
                        }
                        val indices = if (state.resultLayout == SearchResultLayout.MASONRY) {
                            staggeredState.layoutInfo.visibleItemsInfo.map { it.index }
                        } else {
                            listState.layoutInfo.visibleItemsInfo.map { it.index }
                        }
                        isScrolling to indices
                    }
                        .debounce(300L)
                        .filter { (scrolling, _) -> !scrolling }
                        .collect { (_, indices) ->
                            val visible = indices.mapNotNull { pageItems.getOrNull(it) }
                            if (visible.isNotEmpty()) {
                                viewModel.enrichVisibleItems(visible)
                            }
                            val lastVisible = indices.maxOrNull() ?: -1
                            if (pageItems.size >= 8 && lastVisible >= pageItems.size - 4 && state.hasMorePages) {
                                viewModel.loadNextPage()
                            }
                        }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .nestedScroll(pullUpConnection),
                ) {
                    Spacer(modifier = Modifier.height(headerHeightDp))

                    if (isAllTab && state.failedSourceIds.isNotEmpty() && !state.isSearching) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.bgRecessed)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MagnetSemanticColors.error(colors.isDark)),
                                )
                                val previewNames = state.failedSourceNames.take(2).joinToString("、")
                                val suffix = if (state.failedSourceNames.size > 2) "等" else ""
                                Text(
                                    text = "${state.failedSourceIds.size} 个源无响应（$previewNames$suffix）",
                                    color = colors.inkSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.bgSurface)
                                    .clickable {
                                        viewModel.disableAllFailedSources()
                                        Toast.makeText(context, "已关闭无响应的搜索源", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 11.dp, vertical = 4.dp),
                            ) {
                                Text("关闭", color = colors.inkPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    // v20 Single-Source Tab Top Action Bar:
                    // Symmetrical 28dp rounded pills: Left = 历史记录, Right = ↻ 240ms (or ↻ 刷新)
                    if (tabState != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 12.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(28.dp)
                                    .clip(CircleShape)
                                    .background(colors.bgRecessed)
                                    .clickable { historySheetSource = tabState }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.History, null, tint = colors.inkSecondary, modifier = Modifier.size(13.5.dp))
                                Text("历史记录", color = colors.inkSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                            }

                            Row(
                                modifier = Modifier
                                    .height(28.dp)
                                    .clip(CircleShape)
                                    .background(colors.bgRecessed)
                                    .clickable { viewModel.retrySingleSource(tabState.sourceId) }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, "重新搜索", tint = colors.inkSecondary, modifier = Modifier.size(13.5.dp))
                                Text(
                                    text = if (tabState.latencyMs > 0L) "${tabState.latencyMs}ms" else "刷新",
                                    color = colors.inkSecondary,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium).tnum(),
                                )
                            }
                        }
                    }

                    when {
                        (isAllTab && state.isSearching && pageItems.isEmpty()) -> {
                            LoadingSkeletonList()
                        }

                        (tabState != null && tabState.isLoading && pageItems.isEmpty()) -> {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.inkSecondary,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "正在搜索 ${tabState.sourceName}…",
                                    color = colors.inkPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }

                        (tabState != null && (tabState.status == SourceStatus.TIMEOUT ||
                            tabState.status == SourceStatus.ERROR ||
                            tabState.status == SourceStatus.CF_BLOCKED)) -> {
                            val isCf = tabState.status == SourceStatus.CF_BLOCKED
                            val accentColor = if (isCf) MagnetSemanticColors.mid(colors.isDark) else MagnetSemanticColors.error(colors.isDark)
                            Box(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(colors.bgSurface)
                                        .border(0.5.dp, colors.hairline, RoundedCornerShape(20.dp))
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(colors.bgRecessed),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (isCf) Icons.Rounded.Shield else Icons.Rounded.WifiOff,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = when {
                                            isCf -> "需要完成验证"
                                            tabState.status == SourceStatus.TIMEOUT -> "连接超时"
                                            else -> "请求异常"
                                        },
                                        color = colors.inkPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = tabState.errorMessage ?: "当前无法连接该源",
                                        color = colors.inkMuted,
                                        fontSize = 12.sp,
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .height(34.dp)
                                                .clip(CircleShape)
                                                .background(colors.actionBg)
                                                .clickable {
                                                    if (isCf) onOpenSourceVerify(tabState.sourceId)
                                                    else viewModel.retrySingleSource(tabState.sourceId)
                                                }
                                                .padding(horizontal = 18.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (isCf) "去验证 ↗" else "重试",
                                                color = colors.actionFg,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .height(34.dp)
                                                .clip(CircleShape)
                                                .background(colors.bgRecessed)
                                                .clickable {
                                                    viewModel.disableSource(tabState.sourceId)
                                                    Toast.makeText(context, "已关闭 ${tabState.sourceName}", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 18.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "关闭此源",
                                                color = MagnetSemanticColors.error(colors.isDark),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        pageItems.isEmpty() -> {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = state.statusMessage ?: "暂无匹配结果",
                                    color = colors.inkSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (tabState != null) "已连通 · 0 条" else "可以尝试更换关键词或开启更多搜索源",
                                    color = colors.inkMuted,
                                    fontSize = 12.sp,
                                )
                                if (isAllTab) {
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
                        }

                        state.resultLayout == SearchResultLayout.MASONRY -> {
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Fixed(2),
                                state = staggeredState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalItemSpacing = 10.dp,
                            ) {
                                staggeredItemsIndexed(
                                    items = pageItems,
                                    key = { _, it -> it.infoHash.ifBlank { it.detailUrl ?: it.title } },
                                ) { idx, item ->
                                    ResultMasonryCard(
                                        item = item,
                                        idx = idx,
                                        query = state.query,
                                        titleMaxLines = if (state.masonryTitleLines == 0) Int.MAX_VALUE else state.masonryTitleLines,
                                        kwStyle = state.kwHighlightStyle,
                                        kwColor = state.kwHighlightColor,
                                        nsfwBlur = state.nsfwBlur,
                                        onClick = { openResolved(item) },
                                    )
                                }
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    PaginationFooter(
                                        isLoading = state.isLoadingMore,
                                        hasMore = state.hasMorePages,
                                        onLoadMore = viewModel::loadNextPage,
                                    )
                                }
                            }
                        }

                        state.resultLayout == SearchResultLayout.CARD -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(
                                    items = pageItems,
                                    key = { _, it -> it.infoHash.ifBlank { it.detailUrl ?: it.title } },
                                ) { _, item ->
                                    ResultRichCard(
                                        item = item,
                                        query = state.query,
                                        titleMaxLines = if (state.masonryTitleLines == 0) Int.MAX_VALUE else state.masonryTitleLines,
                                        kwStyle = state.kwHighlightStyle,
                                        kwColor = state.kwHighlightColor,
                                        nsfwBlur = state.nsfwBlur,
                                        onClick = { openResolved(item) },
                                    )
                                }
                                item(key = "pagination_footer_card") {
                                    PaginationFooter(
                                        isLoading = state.isLoadingMore,
                                        hasMore = state.hasMorePages,
                                        onLoadMore = viewModel::loadNextPage,
                                    )
                                }
                            }
                        }

                        else -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                            ) {
                                itemsIndexed(
                                    items = pageItems,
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
                                        isAllTab = isAllTab,
                                        kwStyle = state.kwHighlightStyle,
                                        kwColor = state.kwHighlightColor,
                                        nsfwBlur = state.nsfwBlur,
                                        onClick = { openResolved(item) },
                                        onMoreClick = { actionTarget = item },
                                    )
                                }
                                item(key = "pagination_footer_list") {
                                    PaginationFooter(
                                        isLoading = state.isLoadingMore,
                                        hasMore = state.hasMorePages,
                                        onLoadMore = viewModel::loadNextPage,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = state.pendingNewCount > 0 && state.activeSourceTab == SearchResultsUiState.ALL_TAB_ID,
            enter = fadeIn(tween(180)) + expandVertically(tween(180)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = headerHeightDp + 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.50f else 0.18f),
                        spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.22f),
                    )
                    .clip(CircleShape)
                    .background(colors.actionBg)
                    .clickable { viewModel.applyPendingReorder() }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(colors.actionFg))
                    Text(
                        text = "新到达 ${state.pendingNewCount} 条结果 · 重新排序",
                        color = colors.actionFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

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
                            text = state.sortMode.label,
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

                    RoundBarButton(onClick = viewModel::cycleResultLayout) {
                        Icon(
                            imageVector = when (state.resultLayout) {
                                SearchResultLayout.MASONRY -> Icons.Rounded.GridView
                                SearchResultLayout.CARD -> Icons.Rounded.ViewAgenda
                                SearchResultLayout.LIST -> Icons.AutoMirrored.Rounded.ViewList
                            },
                            contentDescription = "切换排版（无界网格/精致卡片/紧凑列表）",
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = state.isSearching,
                    enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                    exit = shrinkVertically(tween(220)) + fadeOut(tween(150)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(10.dp),
                                    strokeWidth = 1.5.dp,
                                    color = colors.inkSecondary,
                                )
                                Text(
                                    text = "搜索中 ${state.completedSources}/${state.totalSources}",
                                    color = colors.inkMuted,
                                    style = MaterialTheme.typography.labelMedium.tnum(),
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "${state.totalMergedCount} 条",
                                    color = colors.inkMuted,
                                    style = MaterialTheme.typography.labelMedium.tnum(),
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.bgRecessed)
                                        .clickable(onClick = viewModel::stopSearch)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(Icons.Rounded.Stop, null, tint = colors.inkSecondary, modifier = Modifier.size(10.dp))
                                    Text("停止", color = colors.inkSecondary, fontSize = 10.5.sp)
                                }
                            }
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
                                        scaleX = animatedProgress.coerceAtLeast(0.02f)
                                    }
                                    .background(colors.inkPrimary),
                            )
                        }
                    }
                }

                LazyRow(
                    state = tabsRowState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item(key = SearchResultsUiState.ALL_TAB_ID) {
                        SourceTabPill(
                            label = "全部",
                            count = state.totalMergedCount,
                            active = pagerState.currentPage == 0,
                            status = SourceStatus.OK,
                            loading = false,
                            dimmed = false,
                            onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                        )
                    }
                    itemsIndexed(state.sourceTabs, key = { _, it -> it.sourceId }) { idx, tab ->
                        val pageIdx = idx + 1
                        val active = pagerState.currentPage == pageIdx
                        val exactCount = state.itemsBySource[tab.sourceId].orEmpty().size
                        val isEmpty = tab.status == SourceStatus.OK && exactCount == 0
                        val isFailed = tab.status == SourceStatus.TIMEOUT || tab.status == SourceStatus.ERROR
                        SourceTabPill(
                            label = tab.sourceName,
                            count = exactCount,
                            active = active,
                            status = tab.status,
                            loading = tab.isLoading,
                            dimmed = !active && (isEmpty || isFailed),
                            onClick = { scope.launch { pagerState.animateScrollToPage(pageIdx) } },
                        )
                    }
                    item(key = "hide_empty_toggle") {
                        Row(
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .clip(CircleShape)
                                .background(colors.bgRecessed)
                                .clickable(onClick = viewModel::toggleHideEmptySourceTabs)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (state.hideEmptySourceTabs) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = if (state.hideEmptySourceTabs) {
                                    if (state.hiddenEmptyTabCount > 0) "已隐藏 ${state.hiddenEmptyTabCount}" else "仅看有结果"
                                } else {
                                    "显示全部源"
                                },
                                color = colors.inkMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))
            }
        }

        // 6-Option Sort Picker Glass Sheet (NO （默认） suffix)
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
                SearchSortMode.entries.forEach { mode ->
                    val selected = state.sortMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) colors.bgRecessed else Color.Transparent)
                            .clickable {
                                viewModel.selectSortMode(mode)
                                showSortSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = mode.label,
                            color = colors.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        if (selected) {
                            Icon(Icons.Rounded.Check, null, tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Per-Source Search History Glass Sheet
        val histSource = historySheetSource
        MagnetGlassBottomSheet(visible = histSource != null, onDismissRequest = { historySheetSource = null }) {
            if (histSource != null) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(
                        text = "${histSource.sourceName} · 搜索记录",
                        color = colors.inkPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    if (sourceLogs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                            Text("暂无搜索记录", color = colors.inkMuted, fontSize = 13.sp)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.sheetCardBg),
                        ) {
                            sourceLogs.take(6).forEachIndexed { idx, log ->
                                if (idx > 0) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(colors.hairline))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(log.query, color = colors.inkPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${formatLogTime(log.timestamp)} · ${log.latencyMs}ms",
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
                                    Text(statusLabel, color = statusColor, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium).tnum())
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier.weight(1f).height(38.dp).clip(CircleShape).background(colors.bgRecessed).clickable {
                                val sid = histSource.sourceId
                                historySheetSource = null
                                onOpenSourceDetail(sid)
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("查看源详情", color = colors.inkPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                        Box(
                            modifier = Modifier.weight(1f).height(38.dp).clip(CircleShape).background(colors.bgRecessed).clickable {
                                val sid = histSource.sourceId
                                val sname = histSource.sourceName
                                historySheetSource = null
                                viewModel.disableSource(sid)
                                Toast.makeText(context, "已关闭 $sname", Toast.LENGTH_SHORT).show()
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("关闭此源", color = MagnetSemanticColors.error(colors.isDark), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        val currentTarget = actionTarget
        MagnetGlassBottomSheet(visible = currentTarget != null, onDismissRequest = { actionTarget = null }) {
            if (currentTarget != null) {
                val bookmarked = currentTarget.infoHash in state.bookmarkedHashes
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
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
                    SheetActionRow(Icons.Rounded.ContentCopy, "复制磁力链接") {
                        actionTarget = null
                        scope.launch {
                            val resolved = viewModel.resolveItemMagnet(currentTarget)
                            if (resolved != null) {
                                ClipboardMonitor.recordInternalCopy(resolved.first)
                                clipboard.setText(AnnotatedString(resolved.second))
                                Toast.makeText(context, "已复制磁力链接", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "解析失败", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    SheetActionRow(
                        icon = if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        label = if (bookmarked) "取消收藏" else "收藏资源",
                    ) {
                        viewModel.toggleBookmark(currentTarget)
                        actionTarget = null
                    }
                    SheetActionRow(Icons.AutoMirrored.Rounded.OpenInNew, "外部应用打开") {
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
                    }
                }
            }
        }
    }
}

@Composable
private fun PaginationFooter(
    isLoading: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Box(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.6.dp, color = colors.inkMuted)
                Text("加载中", color = colors.inkMuted, fontSize = 12.sp)
            }
            !hasMore -> Text("没有更多了", color = colors.inkMuted.copy(alpha = 0.72f), fontSize = 11.5.sp)
            else -> Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(colors.bgRecessed)
                    .clickable(onClick = onLoadMore)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("加载更多", color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ResultMasonryCard(
    item: MagnetItem,
    idx: Int,
    query: String,
    titleMaxLines: Int,
    kwStyle: KeywordHighlightStyle,
    kwColor: KeywordHighlightColor,
    nsfwBlur: Boolean,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val aspect = when (idx % 3) {
        0 -> 16f / 10f
        1 -> 4f / 3f
        else -> 1f / 1f
    }
    val resBadge = item.resolution.ifBlank { extractResolutionBadge(item.title) }
    val cleanSize = item.sizeText.ifBlank {
        if (item.sizeBytes > 0L) InfoHashNormalizer.formatCleanSize("", item.sizeBytes) else ""
    }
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
                .aspectRatio(aspect)
                .background(colors.bgRecessed),
            contentAlignment = Alignment.Center,
        ) {
            val cover = item.previewUrls.firstOrNull()
            if (!cover.isNullOrBlank()) {
                AsyncImage(
                    model = cover,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().then(if (nsfwBlur) Modifier.blur(20.dp) else Modifier),
                )
            } else {
                Text(placeholderBadgeForTitle(item.title), color = colors.inkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
            }
            if (resBadge.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(resBadge, color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold).tnum())
                }
            }
            if (cleanSize.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(cleanSize, color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium).tnum())
                }
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = KeywordHighlighter.buildHighlightedTitle(item.title, query, kwStyle, kwColor, colors),
                color = colors.inkPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 17.sp,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = buildList {
                formatMediaBreakdown(item).takeIf { it.isNotBlank() }?.let { add(it) }
                item.sourceNames.firstOrNull()?.let { add(it) }
            }.joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    color = colors.inkMuted,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp).tnum(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ResultRichCard(
    item: MagnetItem,
    query: String,
    titleMaxLines: Int,
    kwStyle: KeywordHighlightStyle,
    kwColor: KeywordHighlightColor,
    nsfwBlur: Boolean,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    val cleanSize = item.sizeText.ifBlank {
        if (item.sizeBytes > 0L) InfoHashNormalizer.formatCleanSize("", item.sizeBytes) else ""
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.bgSurface)
            .border(0.5.dp, colors.hairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        if (item.previewUrls.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val previews = item.previewUrls.take(3)
                previews.forEach { url ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.bgRecessed),
                    ) {
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().then(if (nsfwBlur) Modifier.blur(18.dp) else Modifier),
                        )
                    }
                }
                repeat((3 - previews.size).coerceAtLeast(0)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.bgRecessed),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(placeholderBadgeForTitle(item.title), color = colors.inkMuted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Text(
            text = KeywordHighlighter.buildHighlightedTitle(item.title, query, kwStyle, kwColor, colors),
            color = colors.inkPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 19.sp,
            maxLines = titleMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val leftMeta = listOfNotNull(
                cleanSize.takeIf { it.isNotBlank() },
                formatMediaBreakdown(item).takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            Text(leftMeta.ifBlank { "大小待解析" }, color = colors.inkMuted, style = MaterialTheme.typography.labelMedium.tnum())
            Text(item.sourceNames.firstOrNull().orEmpty(), color = colors.inkMuted, style = MaterialTheme.typography.labelMedium)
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
    status: SourceStatus,
    loading: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
) {
    val colors = MagnetTheme.colors
    Row(
        modifier = Modifier
            .alpha(if (dimmed) 0.55f else 1f)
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
            status == SourceStatus.TIMEOUT || status == SourceStatus.ERROR -> Box(
                modifier = Modifier.size(5.5.dp).clip(CircleShape).background(MagnetSemanticColors.error(colors.isDark)),
            )
            status == SourceStatus.CF_BLOCKED -> Box(
                modifier = Modifier.size(5.5.dp).clip(CircleShape).background(MagnetSemanticColors.mid(colors.isDark)),
            )
            count > 0 -> Text(
                text = count.toString(),
                color = if (active) colors.actionFg.copy(alpha = 0.72f) else colors.inkMuted,
                style = MaterialTheme.typography.labelSmall.tnum(),
            )
            else -> Text(
                text = "0",
                color = if (active) colors.actionFg.copy(alpha = 0.5f) else colors.inkMuted.copy(alpha = 0.45f),
                style = MaterialTheme.typography.labelSmall.tnum(),
            )
        }
    }
}

@Composable
private fun ResultListRow(
    item: MagnetItem,
    query: String,
    isAllTab: Boolean,
    kwStyle: KeywordHighlightStyle,
    kwColor: KeywordHighlightColor,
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
                    modifier = Modifier.fillMaxSize().then(if (nsfwBlur) Modifier.blur(20.dp) else Modifier),
                )
            } else {
                Text(placeholderBadgeForTitle(item.title), color = colors.inkMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = KeywordHighlighter.buildHighlightedTitle(item.title, query, kwStyle, kwColor, colors),
                color = colors.inkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val cleanSize = item.sizeText.ifBlank {
                if (item.sizeBytes > 0L) InfoHashNormalizer.formatCleanSize("", item.sizeBytes) else ""
            }
            val metaLine = listOfNotNull(
                cleanSize.takeIf { it.isNotBlank() },
                formatMediaBreakdown(item).takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            Text(
                text = metaLine.ifBlank { "大小待解析" },
                color = colors.inkSecondary,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium).tnum(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
            val sourceLine = buildList {
                if (isAllTab && item.sourceNames.isNotEmpty()) add(item.sourceNames.first())
                val formattedDate = formatDisplayDate(item.dateText)
                if (formattedDate.isNotBlank()) add(formattedDate)
                if (item.heat.isNotBlank()) add("热度 ${item.heat}")
            }.joinToString(" · ")
            if (sourceLine.isNotBlank()) {
                Text(
                    text = sourceLine,
                    color = colors.inkMuted,
                    style = MaterialTheme.typography.labelMedium.tnum(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.bgRecessed)
                .clickable(onClick = onMoreClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.FolderOpen, "操作", tint = colors.inkMuted, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun LoadingSkeletonList() {
    val colors = MagnetTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(6) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.width(86.dp).height(58.dp).clip(RoundedCornerShape(12.dp)).background(colors.bgRecessed))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.fillMaxWidth(0.85f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(colors.bgRecessed))
                    Box(modifier = Modifier.fillMaxWidth(0.48f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(colors.bgRecessed))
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
        Icon(icon, null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
        Text(label, color = colors.inkPrimary, fontSize = 14.sp)
    }
}

private fun formatMediaBreakdown(item: MagnetItem): String {
    val v = item.videoCount ?: 0
    val img = item.imageCount ?: 0
    val total = item.fileCount ?: 0
    return when {
        v > 0 && img > 0 -> "$v 视频 · $img 图"
        v > 0 -> "$v 视频"
        img > 0 -> "$img 图"
        total > 0 -> "$total 文件"
        else -> ""
    }
}

private fun extractResolutionBadge(title: String): String {
    val m = Regex("""(2160p|4k|1080p|720p)""", RegexOption.IGNORE_CASE).find(title)?.value ?: return ""
    return m.uppercase().replace("2160P", "4K")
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

private fun formatLogTime(timestampMs: Long): String = runCatching {
    val dt = java.time.Instant.ofEpochMilli(timestampMs)
        .atZone(java.time.ZoneId.systemDefault())
        .toLocalDateTime()
    "%02d/%02d %02d:%02d".format(dt.monthValue, dt.dayOfMonth, dt.hour, dt.minute)
}.getOrDefault("")
