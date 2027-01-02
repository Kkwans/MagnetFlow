package com.magnetflow.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.dao.SourceSearchLogDao
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.database.entity.SourceSearchLogEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.metadata.DetailFileBucket
import com.magnetflow.core.metadata.MetadataOrchestrator
import com.magnetflow.core.metadata.TorrentClassifier
import com.magnetflow.core.model.KeywordHighlightColor
import com.magnetflow.core.model.KeywordHighlightStyle
import com.magnetflow.core.model.MagnetItem
import com.magnetflow.core.model.SearchResultLayout
import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceAccessRegion
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.model.TorrentMetadata
import com.magnetflow.core.search.InfoHashNormalizer
import com.magnetflow.core.search.MagnetItemMerger
import com.magnetflow.core.search.MultiSourceSearchEngine
import com.magnetflow.core.search.SearchEvent
import com.magnetflow.core.search.SearchSortMode
import com.magnetflow.core.search.TwoHopDetailResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

data class SourceTabState(
    val sourceId: String,
    val sourceName: String,
    val sortOrder: Int = 0,
    val accessRegion: SourceAccessRegion = SourceAccessRegion.CN_DIRECT,
    val count: Int = 0,
    val isLoading: Boolean = false,
    val status: SourceStatus = SourceStatus.UNKNOWN,
    val latencyMs: Long = 0L,
    val errorMessage: String? = null,
)

data class SearchResultsUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val completedSources: Int = 0,
    val totalSources: Int = 0,
    val failedSourceIds: List<String> = emptyList(),
    val failedSourceNames: List<String> = emptyList(),
    val activeSourceTab: String = ALL_TAB_ID,
    val sortMode: SearchSortMode = SearchSortMode.RELEVANCE,
    val resultLayout: SearchResultLayout = SearchResultLayout.MASONRY,
    val masonryTitleLines: Int = 0,
    val hideEmptySourceTabs: Boolean = true,
    val hiddenEmptyTabCount: Int = 0,
    val kwHighlightStyle: KeywordHighlightStyle = KeywordHighlightStyle.TEXT,
    val kwHighlightColor: KeywordHighlightColor = KeywordHighlightColor.ACCENT,
    val nsfwBlur: Boolean = false,
    val quickPreviewOnClick: Boolean = true,
    val sourceTabs: List<SourceTabState> = emptyList(),
    val totalMergedCount: Int = 0,
    val itemsBySource: Map<String, List<MagnetItem>> = emptyMap(),
    val mergedAllItems: List<MagnetItem> = emptyList(),
    val displayedItems: List<MagnetItem> = emptyList(),
    val bookmarkedHashes: Set<String> = emptySet(),
    val statusMessage: String? = null,
    val isLoadingMore: Boolean = false,
    val hasMorePages: Boolean = true,
    val hasMoreByTab: Map<String, Boolean> = emptyMap(),
) {
    companion object {
        const val ALL_TAB_ID = "ALL"
    }
}

private data class ResolvedDetail(
    val infoHash: String,
    val magnetUri: String,
)

private data class InternalSearchState(
    val query: String = "",
    val isSearching: Boolean = false,
    val completedSources: Int = 0,
    val totalSources: Int = 0,
    val activeSourceTab: String = SearchResultsUiState.ALL_TAB_ID,
    val sortMode: SearchSortMode = SearchSortMode.RELEVANCE,
    val manualSortOverride: Boolean = false,
    // Per-source pages: each inner List<MagnetItem> is an independently sorted page batch
    val pagedItemsBySource: Map<String, List<List<MagnetItem>>> = emptyMap(),
    // Per-page batches for the ALL aggregate tab so page 1 never shifts when page 2+ arrives
    val allTabBatches: List<Map<String, List<MagnetItem>>> = emptyList(),
    // Out-of-band enrichment overlays so resolving infoHash/metadata never collapses or reorders displayed rows
    val resolvedDetailByUrl: Map<String, ResolvedDetail> = emptyMap(),
    val metadataByHash: Map<String, TorrentMetadata> = emptyMap(),
    val sourceTabs: Map<String, SourceTabState> = emptyMap(),
    val statusMessage: String? = null,
    val pageIndexByTab: Map<String, Int> = emptyMap(),
    val isLoadingMore: Boolean = false,
    val hasMoreByTab: Map<String, Boolean> = emptyMap(),
)

@HiltViewModel
class SearchResultsViewModel @Inject constructor(
    private val searchSourceDao: SearchSourceDao,
    private val sourceSearchLogDao: SourceSearchLogDao,
    private val bookmarkDao: BookmarkDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val searchEngine: MultiSourceSearchEngine,
    private val twoHopDetailResolver: TwoHopDetailResolver,
    private val metadataOrchestrator: MetadataOrchestrator,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val internalState = MutableStateFlow(InternalSearchState())
    // Value semantics: 0L = in-flight, Long.MAX_VALUE = succeeded, >0L = retryAfterEpochMs
    private val enrichStateByHash = ConcurrentHashMap<String, Long>()
    private val detailResolveStateByUrl = ConcurrentHashMap<String, Long>()
    private val activeMirrorBySource = ConcurrentHashMap<String, String>()
    private var loadedSourcesById: Map<String, SearchSourceV2> = emptyMap()
    private var loadedEntitiesById: Map<String, SearchSourceEntity> = emptyMap()
    private var activeJob: Job? = null
    private var loadMoreJob: Job? = null
    private var startedQuery: String? = null
    private var lastLoadMoreEpochMs: Long = 0L

    val uiState: StateFlow<SearchResultsUiState> = combine(
        internalState,
        preferencesRepository.state,
        bookmarkDao.observeAll(),
    ) { state, prefs, bookmarks ->
        val mergedAll = buildMergedAllItems(state)
        val sortedBySource = buildSortedBySource(state)
        val displayed = if (state.activeSourceTab == SearchResultsUiState.ALL_TAB_ID) {
            mergedAll
        } else {
            sortedBySource[state.activeSourceTab].orEmpty()
        }

        // Smart 4-tier dynamic tab ordering:
        // Tier 0: count > 0 -> Tier 1: searching -> Tier 2: OK & 0 results -> Tier 3: failed/timeout/CF
        // Preserve user's configured sortOrder within each tier
        val allOrderedTabs = state.sourceTabs.values.sortedWith(
            compareBy<SourceTabState> { tab ->
                when {
                    tab.status == SourceStatus.OK && tab.count > 0 -> 0
                    tab.isLoading -> 1
                    tab.status == SourceStatus.OK && tab.count == 0 -> 2
                    tab.status == SourceStatus.UNKNOWN -> 1
                    else -> 3
                }
            }.thenBy { it.sortOrder },
        )
        val orderedTabs = allOrderedTabs.filter { tab ->
            !prefs.hideEmptySourceTabs ||
                tab.sourceId == state.activeSourceTab ||
                (tab.status == SourceStatus.OK && tab.count > 0) ||
                tab.isLoading ||
                tab.status == SourceStatus.UNKNOWN
        }
        val hiddenEmptyCount = (allOrderedTabs.size - orderedTabs.size).coerceAtLeast(0)

        val failedTabs = allOrderedTabs.filter {
            it.status == SourceStatus.TIMEOUT || it.status == SourceStatus.ERROR || it.status == SourceStatus.CF_BLOCKED
        }

        SearchResultsUiState(
            query = state.query,
            isSearching = state.isSearching,
            completedSources = state.completedSources,
            totalSources = state.totalSources,
            failedSourceIds = failedTabs.map { it.sourceId },
            failedSourceNames = failedTabs.map { it.sourceName },
            activeSourceTab = state.activeSourceTab,
            sortMode = state.sortMode,
            resultLayout = prefs.searchResultLayout,
            masonryTitleLines = prefs.masonryTitleLines,
            hideEmptySourceTabs = prefs.hideEmptySourceTabs,
            hiddenEmptyTabCount = hiddenEmptyCount,
            kwHighlightStyle = prefs.kwHighlightStyle,
            kwHighlightColor = prefs.kwHighlightColor,
            nsfwBlur = prefs.nsfwBlur,
            quickPreviewOnClick = prefs.quickPreviewOnClick,
            sourceTabs = orderedTabs,
            totalMergedCount = mergedAll.size,
            itemsBySource = sortedBySource,
            mergedAllItems = mergedAll,
            displayedItems = displayed,
            bookmarkedHashes = bookmarks.mapTo(mutableSetOf()) { it.infoHash },
            statusMessage = state.statusMessage,
            isLoadingMore = state.isLoadingMore,
            hasMorePages = state.hasMoreByTab[state.activeSourceTab] ?: true,
            hasMoreByTab = state.hasMoreByTab,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SearchResultsUiState(),
    )

    private fun overlayEnrichments(
        item: MagnetItem,
        resolvedDetailByUrl: Map<String, ResolvedDetail>,
        metadataByHash: Map<String, TorrentMetadata>,
    ): MagnetItem {
        var current = item
        if (current.infoHash.isBlank() && !current.detailUrl.isNullOrBlank()) {
            resolvedDetailByUrl[current.detailUrl]?.let { resolved ->
                current = current.copy(
                    infoHash = resolved.infoHash,
                    magnetUri = resolved.magnetUri,
                )
            }
        }
        val hashKey = current.infoHash.lowercase()
        if (hashKey.isNotBlank()) {
            metadataByHash[hashKey]?.let { meta ->
                val vCount = if (meta.files.isNotEmpty()) {
                    meta.files.count { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.VIDEO }
                } else null
                val iCount = if (meta.files.isNotEmpty()) {
                    meta.files.count { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.IMAGE }
                } else null
                // Prefer authoritative metadata size (fixes sources like Torrent Kitty returning fake placeholder sizes)
                val nextBytes = if (meta.totalSizeBytes > 0L) meta.totalSizeBytes else current.sizeBytes
                val nextSizeText = when {
                    meta.totalSizeBytes > 0L -> InfoHashNormalizer.formatCleanSize("", meta.totalSizeBytes)
                    current.sizeText.isBlank() && nextBytes > 0L -> InfoHashNormalizer.formatCleanSize("", nextBytes)
                    else -> current.sizeText
                }
                current = current.copy(
                    sizeBytes = nextBytes,
                    sizeText = nextSizeText,
                    fileCount = if (meta.fileCount > 0) meta.fileCount else current.fileCount,
                    videoCount = vCount ?: current.videoCount,
                    imageCount = iCount ?: current.imageCount,
                    primaryType = meta.primaryType,
                    previewUrls = if (meta.previewUrls.isNotEmpty()) meta.previewUrls else current.previewUrls,
                )
            }
        }
        return current
    }

    private fun buildMergedAllItems(state: InternalSearchState): List<MagnetItem> {
        if (state.allTabBatches.isEmpty()) return emptyList()
        if (state.manualSortOverride) {
            // User explicitly switched sort mode: overlay authoritative metadata first, then globally re-sort
            val flatBySource = linkedMapOf<String, MutableList<MagnetItem>>()
            state.allTabBatches.forEach { batch ->
                batch.forEach { (sid, list) ->
                    val target = flatBySource.getOrPut(sid) { mutableListOf() }
                    list.forEach { raw ->
                        target.add(overlayEnrichments(raw, state.resolvedDetailByUrl, state.metadataByHash))
                    }
                }
            }
            return MagnetItemMerger.mergeAndSort(flatBySource, state.sortMode, state.query)
        }
        // Default / pagination mode: sort each page batch independently and append strictly below earlier pages
        val seenKeys = hashSetOf<String>()
        val result = mutableListOf<MagnetItem>()
        state.allTabBatches.forEach { batch ->
            val batchSorted = MagnetItemMerger.mergeAndSort(batch, state.sortMode, state.query)
            batchSorted.forEach { raw ->
                val rawKey = MagnetItemMerger.dedupKey(raw)
                if (seenKeys.add(rawKey)) {
                    result.add(overlayEnrichments(raw, state.resolvedDetailByUrl, state.metadataByHash))
                }
            }
        }
        return result
    }

    private fun buildSortedBySource(state: InternalSearchState): Map<String, List<MagnetItem>> {
        if (state.pagedItemsBySource.isEmpty()) return emptyMap()
        return state.pagedItemsBySource.mapValues { (sid, pages) ->
            if (state.manualSortOverride) {
                val flat = pages.flatten().map { raw ->
                    overlayEnrichments(raw, state.resolvedDetailByUrl, state.metadataByHash)
                }
                MagnetItemMerger.mergeAndSort(mapOf(sid to flat), state.sortMode, state.query)
            } else {
                val seenKeys = hashSetOf<String>()
                val ordered = mutableListOf<MagnetItem>()
                pages.forEach { pageItems ->
                    val pageSorted = MagnetItemMerger.mergeAndSort(mapOf(sid to pageItems), state.sortMode, state.query)
                    pageSorted.forEach { raw ->
                        val rawKey = MagnetItemMerger.dedupKey(raw)
                        if (seenKeys.add(rawKey)) {
                            ordered.add(overlayEnrichments(raw, state.resolvedDetailByUrl, state.metadataByHash))
                        }
                    }
                }
                ordered
            }
        }
    }

    fun observeSourceLogs(sourceId: String): Flow<List<SourceSearchLogEntity>> =
        sourceSearchLogDao.observeBySource(sourceId, limit = 20)

    fun startSearchIfNeeded(query: String) {
        val clean = query.trim()
        if (startedQuery == clean && (activeJob?.isActive == true || internalState.value.sourceTabs.isNotEmpty())) {
            return
        }
        runSearch(clean)
    }

    fun retrySearch() {
        val query = internalState.value.query
        if (query.isNotBlank()) runSearch(query)
    }

    fun retrySingleSource(sourceId: String) {
        val source = loadedSourcesById[sourceId] ?: return
        val query = internalState.value.query
        if (query.isBlank()) return
        viewModelScope.launch {
            internalState.update { state ->
                val tabs = state.sourceTabs.toMutableMap()
                tabs[sourceId]?.let {
                    tabs[sourceId] = it.copy(isLoading = true, status = SourceStatus.UNKNOWN, errorMessage = null)
                }
                state.copy(
                    sourceTabs = tabs,
                    pageIndexByTab = state.pageIndexByTab + (sourceId to 0),
                    hasMoreByTab = state.hasMoreByTab + (sourceId to supportsPagination(source)),
                )
            }
            searchEngine.search(query, listOf(source), maxConcurrency = 1, sortMode = internalState.value.sortMode).collect { event ->
                if (internalState.value.query != query) return@collect
                handleSearchEvent(query, event, incrementProgress = false, pageIndex = 0, appendToAllTab = true)
            }
        }
    }

    fun disableSource(sourceId: String) {
        viewModelScope.launch {
            searchSourceDao.setEnabled(sourceId, false, System.currentTimeMillis())
            internalState.update { state ->
                val tabs = state.sourceTabs.toMutableMap()
                tabs.remove(sourceId)
                val paged = state.pagedItemsBySource.toMutableMap()
                paged.remove(sourceId)
                val batches = state.allTabBatches.map { batch -> batch - sourceId }
                val nextActive = if (state.activeSourceTab == sourceId) {
                    SearchResultsUiState.ALL_TAB_ID
                } else {
                    state.activeSourceTab
                }
                state.copy(
                    sourceTabs = tabs,
                    pagedItemsBySource = paged,
                    allTabBatches = batches,
                    activeSourceTab = nextActive,
                )
            }
        }
    }

    fun enableSource(sourceId: String) {
        viewModelScope.launch {
            searchSourceDao.setEnabled(sourceId, true, System.currentTimeMillis())
        }
    }

    fun disableAllFailedSources() {
        val ids = uiState.value.failedSourceIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            searchSourceDao.setEnabledByIds(ids, false, System.currentTimeMillis())
            internalState.update { state ->
                val tabs = state.sourceTabs.toMutableMap()
                ids.forEach { tabs.remove(it) }
                val nextActive = if (state.activeSourceTab in ids) {
                    SearchResultsUiState.ALL_TAB_ID
                } else {
                    state.activeSourceTab
                }
                state.copy(sourceTabs = tabs, activeSourceTab = nextActive)
            }
        }
    }

    private fun runSearch(query: String) {
        startedQuery = query
        activeJob?.cancel()
        loadMoreJob?.cancel()
        loadMoreJob = null
        enrichStateByHash.clear()
        detailResolveStateByUrl.clear()
        activeMirrorBySource.clear()
        lastLoadMoreEpochMs = 0L
        internalState.update {
            it.copy(
                query = query,
                isSearching = true,
                completedSources = 0,
                totalSources = 0,
                activeSourceTab = SearchResultsUiState.ALL_TAB_ID,
                manualSortOverride = false,
                pagedItemsBySource = emptyMap(),
                allTabBatches = listOf(emptyMap()),
                resolvedDetailByUrl = emptyMap(),
                metadataByHash = emptyMap(),
                sourceTabs = emptyMap(),
                statusMessage = null,
                pageIndexByTab = emptyMap(),
                hasMoreByTab = emptyMap(),
                isLoadingMore = false,
            )
        }

        activeJob = viewModelScope.launch {
            val prefsSnapshot = preferencesRepository.state.value
            val defaultSort = prefsSnapshot.searchDefaultSort.let {
                runCatching { SearchSortMode.valueOf(it) }.getOrNull()
            } ?: SearchSortMode.RELEVANCE
            internalState.update { it.copy(sortMode = defaultSort) }

            val entities = searchSourceDao.getAll().filter { it.enabled }
            loadedEntitiesById = entities.associateBy { it.id }
            val sources = entities.mapNotNull { entity ->
                runCatching { json.decodeFromString<SearchSourceV2>(entity.ruleJson) }.getOrNull()
                    ?.copy(enabled = entity.enabled)
            }
            loadedSourcesById = sources.associateBy { it.id }

            if (sources.isEmpty()) {
                internalState.update {
                    it.copy(isSearching = false, statusMessage = "当前没有启用的搜索源")
                }
                return@launch
            }

            val initialHasMore = sources.associate { s -> s.id to supportsPagination(s) } +
                (SearchResultsUiState.ALL_TAB_ID to sources.any { supportsPagination(it) })
            internalState.update { state ->
                state.copy(
                    totalSources = sources.size,
                    hasMoreByTab = initialHasMore,
                    sourceTabs = sources.mapIndexed { idx, s ->
                        val region = entities.firstOrNull { it.id == s.id }?.accessRegion?.let {
                            runCatching { SourceAccessRegion.valueOf(it) }.getOrNull()
                        } ?: s.accessRegion
                        s.id to SourceTabState(
                            sourceId = s.id,
                            sourceName = s.name,
                            sortOrder = idx,
                            accessRegion = region,
                            isLoading = true,
                        )
                    }.toMap(),
                )
            }

            searchEngine.search(query, sources, sortMode = internalState.value.sortMode).collect { event ->
                handleSearchEvent(query, event, incrementProgress = true, pageIndex = 0, appendToAllTab = true)
            }

            internalState.update { state ->
                state.copy(
                    isSearching = false,
                    completedSources = state.totalSources,
                    sourceTabs = state.sourceTabs.mapValues { (_, tab) -> tab.copy(isLoading = false) },
                )
            }
        }
    }

    /**
     * Returns the number of genuinely new items appended (used by pagination to stop when a source loops page 1).
     */
    private fun handleSearchEvent(
        query: String,
        event: SearchEvent,
        incrementProgress: Boolean,
        pageIndex: Int,
        appendToAllTab: Boolean,
    ): Int {
        var newlyAddedCount = 0
        when (event) {
            is SearchEvent.SourceStarted -> {
                internalState.update { state ->
                    val hasExistingItems = !state.pagedItemsBySource[event.sourceId].isNullOrEmpty()
                    if (hasExistingItems) return@update state
                    val updated = state.sourceTabs.toMutableMap()
                    val current = updated[event.sourceId]
                        ?: SourceTabState(event.sourceId, event.sourceName)
                    updated[event.sourceId] = current.copy(isLoading = true)
                    state.copy(sourceTabs = updated)
                }
            }

            is SearchEvent.SourceSucceeded -> {
                event.activeMirror.takeIf { it.isNotBlank() }?.let { mirror ->
                    activeMirrorBySource[event.sourceId] = mirror
                }
                internalState.update { state ->
                    val pagedMap = state.pagedItemsBySource.toMutableMap()
                    val existingPages = pagedMap[event.sourceId].orEmpty()
                    val existingSourceKeys = existingPages.flatten().mapTo(hashSetOf()) { MagnetItemMerger.dedupKey(it) }
                    val uniqueIncoming = event.items
                        .distinctBy { MagnetItemMerger.dedupKey(it) }
                        .filter { MagnetItemMerger.dedupKey(it) !in existingSourceKeys }

                    val nextPages = if (pageIndex == 0 && existingPages.isEmpty()) {
                        if (uniqueIncoming.isNotEmpty()) listOf(uniqueIncoming) else emptyList()
                    } else if (pageIndex == 0 && existingPages.isNotEmpty()) {
                        // Single-source retry replaces page 0 cleanly
                        val dedupIncoming = event.items.distinctBy { MagnetItemMerger.dedupKey(it) }
                        if (dedupIncoming.isNotEmpty()) listOf(dedupIncoming) + existingPages.drop(1) else existingPages
                    } else {
                        if (uniqueIncoming.isNotEmpty()) existingPages + listOf(uniqueIncoming) else existingPages
                    }
                    pagedMap[event.sourceId] = nextPages

                    val nextBatches = state.allTabBatches.toMutableList()
                    if (appendToAllTab) {
                        while (nextBatches.size <= pageIndex) {
                            nextBatches.add(emptyMap())
                        }
                        val earlierAllKeys = if (pageIndex == 0) {
                            emptySet()
                        } else {
                            nextBatches.take(pageIndex).flatMap { it.values.flatten() }
                                .mapTo(hashSetOf()) { MagnetItemMerger.dedupKey(it) }
                        }
                        val allUniqueIncoming = event.items
                            .distinctBy { MagnetItemMerger.dedupKey(it) }
                            .filter { MagnetItemMerger.dedupKey(it) !in earlierAllKeys }
                        if (allUniqueIncoming.isNotEmpty() || pageIndex == 0) {
                            val batchMap = nextBatches[pageIndex].toMutableMap()
                            val prevInBatch = batchMap[event.sourceId].orEmpty()
                            batchMap[event.sourceId] = if (pageIndex == 0) {
                                allUniqueIncoming
                            } else {
                                (prevInBatch + allUniqueIncoming).distinctBy { MagnetItemMerger.dedupKey(it) }
                            }
                            nextBatches[pageIndex] = batchMap
                        }
                        newlyAddedCount = if (pageIndex == 0) allUniqueIncoming.size else allUniqueIncoming.size
                    } else {
                        newlyAddedCount = uniqueIncoming.size
                    }

                    val totalForSource = nextPages.sumOf { it.size }
                    val tabsMap = state.sourceTabs.toMutableMap()
                    val current = tabsMap[event.sourceId]
                        ?: SourceTabState(event.sourceId, event.sourceName)
                    tabsMap[event.sourceId] = current.copy(
                        count = totalForSource,
                        isLoading = false,
                        status = SourceStatus.OK,
                        latencyMs = event.latencyMs,
                        errorMessage = null,
                    )
                    state.copy(
                        pagedItemsBySource = pagedMap,
                        allTabBatches = nextBatches,
                        sourceTabs = tabsMap,
                        completedSources = if (incrementProgress) state.completedSources + 1 else state.completedSources,
                    )
                }
                if (event.items.isNotEmpty()) {
                    enrichVisibleItems(event.items.take(12))
                }
                viewModelScope.launch {
                    val now = System.currentTimeMillis()
                    searchSourceDao.updateHealth(
                        id = event.sourceId,
                        latencyMs = event.latencyMs,
                        status = SourceStatus.OK.name,
                        activeMirror = event.activeMirror,
                        updatedAt = now,
                    )
                    sourceSearchLogDao.recordLog(
                        SourceSearchLogEntity(
                            sourceId = event.sourceId,
                            sourceName = event.sourceName,
                            query = query,
                            status = SourceStatus.OK.name,
                            resultCount = event.items.size,
                            latencyMs = event.latencyMs,
                            timestamp = now,
                        ),
                    )
                }
            }

            is SearchEvent.SourceFailed -> {
                internalState.update { state ->
                    val tabsMap = state.sourceTabs.toMutableMap()
                    val current = tabsMap[event.sourceId]
                        ?: SourceTabState(event.sourceId, event.sourceName)
                    tabsMap[event.sourceId] = current.copy(
                        isLoading = false,
                        status = event.status,
                        latencyMs = event.latencyMs,
                        errorMessage = event.message,
                    )
                    state.copy(
                        sourceTabs = tabsMap,
                        completedSources = if (incrementProgress) state.completedSources + 1 else state.completedSources,
                    )
                }
                viewModelScope.launch {
                    val now = System.currentTimeMillis()
                    val entity = loadedEntitiesById[event.sourceId]
                    if (entity != null) {
                        searchSourceDao.updateHealth(
                            id = event.sourceId,
                            latencyMs = if (event.status == SourceStatus.CF_BLOCKED) event.latencyMs else null,
                            status = event.status.name,
                            activeMirror = entity.activeMirror,
                            updatedAt = now,
                        )
                    }
                    sourceSearchLogDao.recordLog(
                        SourceSearchLogEntity(
                            sourceId = event.sourceId,
                            sourceName = event.sourceName,
                            query = query,
                            status = event.status.name,
                            resultCount = 0,
                            latencyMs = event.latencyMs,
                            timestamp = now,
                        ),
                    )
                }
            }
        }
        return newlyAddedCount
    }

    fun stopSearch() {
        activeJob?.cancel()
        activeJob = null
        loadMoreJob?.cancel()
        loadMoreJob = null
        internalState.update { state ->
            state.copy(
                isSearching = false,
                completedSources = state.totalSources,
                sourceTabs = state.sourceTabs.mapValues { (_, tab) -> tab.copy(isLoading = false) },
            )
        }
    }

    fun selectSourceTab(tabId: String) {
        internalState.update { it.copy(activeSourceTab = tabId) }
    }

    fun selectSortMode(mode: SearchSortMode) {
        internalState.update {
            it.copy(
                sortMode = mode,
                manualSortOverride = true,
            )
        }
    }

    fun loadNextPage() {
        val now = System.currentTimeMillis()
        if (now - lastLoadMoreEpochMs < 800L) return
        val state = internalState.value
        val activeTab = state.activeSourceTab
        if (state.isLoadingMore || state.isSearching || state.query.isBlank()) return
        if (state.hasMoreByTab[activeTab] == false) return
        val nextPage = (state.pageIndexByTab[activeTab] ?: 0) + 1
        val isAllTab = activeTab == SearchResultsUiState.ALL_TAB_ID
        val targetSources = if (isAllTab) {
            state.sourceTabs.values
                .filter { it.status == SourceStatus.OK && it.count > 0 && state.hasMoreByTab[it.sourceId] != false }
                .mapNotNull { loadedSourcesById[it.sourceId] }
                .filter { supportsPagination(it) }
        } else {
            listOfNotNull(loadedSourcesById[activeTab]).filter { supportsPagination(it) }
        }
        if (targetSources.isEmpty()) {
            internalState.update { it.copy(hasMoreByTab = it.hasMoreByTab + (activeTab to false)) }
            return
        }

        lastLoadMoreEpochMs = now
        internalState.update { cur ->
            val updatedPages = cur.pageIndexByTab.toMutableMap()
            updatedPages[activeTab] = nextPage
            if (isAllTab) {
                targetSources.forEach { src ->
                    val prev = updatedPages[src.id] ?: 0
                    if (nextPage > prev) updatedPages[src.id] = nextPage
                }
            }
            cur.copy(
                isLoadingMore = true,
                pageIndexByTab = updatedPages,
            )
        }
        val querySnapshot = state.query
        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            var totalNewItems = 0
            val newBySource = mutableMapOf<String, Int>()
            try {
                searchEngine.search(querySnapshot, targetSources, pageIndex = nextPage, sortMode = state.sortMode).collect { event ->
                    if (internalState.value.query != querySnapshot) return@collect
                    val added = handleSearchEvent(
                        query = querySnapshot,
                        event = event,
                        incrementProgress = false,
                        pageIndex = nextPage,
                        appendToAllTab = isAllTab,
                    )
                    totalNewItems += added
                    when (event) {
                        is SearchEvent.SourceSucceeded -> newBySource[event.sourceId] = (newBySource[event.sourceId] ?: 0) + added
                        is SearchEvent.SourceFailed -> newBySource.putIfAbsent(event.sourceId, 0)
                        else -> Unit
                    }
                }
            } finally {
                lastLoadMoreEpochMs = System.currentTimeMillis()
                internalState.update { cur ->
                    if (cur.query != querySnapshot) return@update cur
                    val nextHasMore = cur.hasMoreByTab.toMutableMap()
                    nextHasMore[activeTab] = totalNewItems > 0
                    if (isAllTab) {
                        targetSources.forEach { src ->
                            if ((newBySource[src.id] ?: 0) <= 0) {
                                nextHasMore[src.id] = false
                            }
                        }
                    }
                    cur.copy(
                        isLoadingMore = false,
                        hasMoreByTab = nextHasMore,
                    )
                }
            }
        }
    }

    fun setResultLayout(layout: SearchResultLayout) {
        viewModelScope.launch {
            preferencesRepository.setSearchResultLayout(layout)
        }
    }

    fun cycleResultLayout() {
        viewModelScope.launch {
            val current = preferencesRepository.state.value.searchResultLayout
            val next = when (current) {
                SearchResultLayout.MASONRY -> SearchResultLayout.CARD
                SearchResultLayout.CARD -> SearchResultLayout.LIST
                SearchResultLayout.LIST -> SearchResultLayout.MINIMAL
                SearchResultLayout.MINIMAL -> SearchResultLayout.MASONRY
            }
            preferencesRepository.setSearchResultLayout(next)
        }
    }

    fun pinSourceToTop(sourceId: String) {
        viewModelScope.launch {
            val all = searchSourceDao.getAll().toMutableList()
            val idx = all.indexOfFirst { it.id == sourceId }
            if (idx > 0) {
                val item = all.removeAt(idx)
                all.add(0, item)
                searchSourceDao.updateSortOrders(all.map { it.id })
            }
            val orderById = all.mapIndexed { i, e -> e.id to i }.toMap()
            internalState.update { state ->
                val updatedTabs = state.sourceTabs.mapValues { (id, tab) ->
                    val newOrder = orderById[id] ?: if (id == sourceId) -1 else tab.sortOrder + 1
                    tab.copy(sortOrder = newOrder)
                }
                state.copy(sourceTabs = updatedTabs)
            }
        }
    }

    fun toggleHideEmptySourceTabs() {
        viewModelScope.launch {
            val current = preferencesRepository.state.value.hideEmptySourceTabs
            preferencesRepository.setHideEmptySourceTabs(!current)
        }
    }

    fun toggleNsfwBlur() {
        val next = !uiState.value.nsfwBlur
        viewModelScope.launch {
            preferencesRepository.setNsfwBlur(next)
        }
    }

    private fun supportsPagination(source: SearchSourceV2): Boolean {
        val req = source.request
        val hasUrlPage = req.searchUrlTemplate.contains("{page}") || req.searchUrlTemplate.contains("[page]")
        val hasJsonPage = req.jsonBodyTemplate.contains("{page}") || req.jsonBodyTemplate.contains("[page]")
        val hasFormPage = req.formBodyTemplate.values.any { it.contains("{page}") || it.contains("[page]") }
        return hasUrlPage || hasJsonPage || hasFormPage
    }

    private fun canAttempt(map: ConcurrentHashMap<String, Long>, key: String, now: Long): Boolean {
        val state = map[key] ?: return true
        if (state == 0L || state == Long.MAX_VALUE) return false
        return now >= state
    }

    fun enrichVisibleItems(visibleItems: List<MagnetItem>) {
        val orchestrator = metadataOrchestrator
        val now = System.currentTimeMillis()

        // 1. Concurrently pre-resolve visible two-hop items
        val twoHopTargets = visibleItems
            .filter {
                it.infoHash.isBlank() &&
                    !it.detailUrl.isNullOrBlank() &&
                    canAttempt(detailResolveStateByUrl, it.detailUrl!!, now)
            }
            .take(12)
        twoHopTargets.forEach { it.detailUrl?.let { url -> detailResolveStateByUrl[url] = 0L } }

        if (twoHopTargets.isNotEmpty()) {
            viewModelScope.launch {
                val sem = Semaphore(4)
                coroutineScope {
                    twoHopTargets.map { item ->
                        async {
                            sem.withPermit {
                                val detailUrl = item.detailUrl ?: return@withPermit
                                val sourceId = item.sourceIds.firstOrNull() ?: return@withPermit
                                val source = loadedSourcesById[sourceId] ?: return@withPermit
                                val resolved = twoHopDetailResolver.resolve(
                                    source = source,
                                    detailUrl = detailUrl,
                                    activeMirror = activeMirrorBySource[sourceId],
                                    displayName = item.title,
                                ).getOrNull()
                                if (resolved == null) {
                                    detailResolveStateByUrl[detailUrl] = System.currentTimeMillis() + 5_000L
                                    return@withPermit
                                }
                                detailResolveStateByUrl[detailUrl] = Long.MAX_VALUE

                                internalState.update { state ->
                                    state.copy(
                                        resolvedDetailByUrl = state.resolvedDetailByUrl + (
                                            detailUrl to ResolvedDetail(resolved.infoHash, resolved.magnetUri)
                                            ),
                                    )
                                }

                                if (canAttempt(enrichStateByHash, resolved.infoHash, System.currentTimeMillis())) {
                                    enrichStateByHash[resolved.infoHash] = 0L
                                    val meta = orchestrator.resolve(
                                        infoHash = resolved.infoHash,
                                        magnetUri = resolved.magnetUri,
                                        requireFileTree = false,
                                    ).getOrNull()
                                    if (meta != null) {
                                        enrichStateByHash[resolved.infoHash] = Long.MAX_VALUE
                                        applyMetadataToItem(resolved.infoHash, meta)
                                    } else {
                                        enrichStateByHash[resolved.infoHash] = System.currentTimeMillis() + 5_000L
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
            }
        }

        // 2. Concurrently enrich visible items that already have an infoHash
        val targets = visibleItems
            .filter { it.infoHash.isNotBlank() && canAttempt(enrichStateByHash, it.infoHash, now) }
            .take(20)
        if (targets.isEmpty()) return
        targets.forEach { enrichStateByHash[it.infoHash] = 0L }

        viewModelScope.launch {
            val sem = Semaphore(8)
            coroutineScope {
                targets.map { item ->
                    async {
                        sem.withPermit {
                            val meta = orchestrator.resolve(
                                infoHash = item.infoHash,
                                magnetUri = item.magnetUri.ifBlank {
                                    InfoHashNormalizer.toMagnetUri(item.infoHash, item.title)
                                },
                                requireFileTree = false,
                            ).getOrNull()
                            if (meta != null) {
                                enrichStateByHash[item.infoHash] = Long.MAX_VALUE
                                applyMetadataToItem(item.infoHash, meta)
                            } else {
                                enrichStateByHash[item.infoHash] = System.currentTimeMillis() + 5_000L
                            }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    private fun applyMetadataToItem(
        infoHash: String,
        meta: TorrentMetadata,
    ) {
        val key = infoHash.lowercase()
        internalState.update { state ->
            state.copy(metadataByHash = state.metadataByHash + (key to meta))
        }
    }

    fun toggleBookmark(item: MagnetItem) {
        if (item.infoHash.isBlank()) return
        viewModelScope.launch {
            if (item.infoHash in uiState.value.bookmarkedHashes) {
                bookmarkDao.deleteByHash(item.infoHash)
            } else {
                bookmarkDao.upsert(
                    BookmarkEntity(
                        infoHash = item.infoHash,
                        collectionId = null,
                        title = item.title,
                        magnetUri = item.magnetUri.ifBlank { InfoHashNormalizer.toMagnetUri(item.infoHash, item.title) },
                        sizeBytes = item.sizeBytes,
                        sourceName = item.sourceNames.firstOrNull().orEmpty(),
                        coverUrl = item.previewUrls.firstOrNull(),
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    suspend fun resolveItemMagnet(item: MagnetItem): Pair<String, String>? {
        if (item.infoHash.isNotBlank()) {
            val uri = item.magnetUri.ifBlank { InfoHashNormalizer.toMagnetUri(item.infoHash, item.title) }
            return item.infoHash to uri
        }
        val detailUrl = item.detailUrl ?: return null
        val sourceId = item.sourceIds.firstOrNull() ?: return null
        val source = loadedSourcesById[sourceId] ?: return null
        val resolved = twoHopDetailResolver.resolve(
            source = source,
            detailUrl = detailUrl,
            activeMirror = activeMirrorBySource[sourceId],
            displayName = item.title,
        ).getOrNull() ?: return null
        detailResolveStateByUrl[detailUrl] = Long.MAX_VALUE
        internalState.update { state ->
            state.copy(
                resolvedDetailByUrl = state.resolvedDetailByUrl + (
                    detailUrl to ResolvedDetail(resolved.infoHash, resolved.magnetUri)
                    ),
            )
        }
        return resolved.infoHash to resolved.magnetUri
    }
}
