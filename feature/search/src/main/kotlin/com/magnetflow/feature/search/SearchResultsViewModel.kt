package com.magnetflow.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.metadata.MetadataOrchestrator
import com.magnetflow.core.model.MagnetItem
import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.search.InfoHashNormalizer
import com.magnetflow.core.search.MagnetItemMerger
import com.magnetflow.core.search.MultiSourceSearchEngine
import com.magnetflow.core.search.SearchEvent
import com.magnetflow.core.search.SearchSortMode
import com.magnetflow.core.search.TwoHopDetailResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

enum class ResultViewMode {
    LIST,
    GRID,
}

data class SourceTabState(
    val sourceId: String,
    val sourceName: String,
    val count: Int = 0,
    val isLoading: Boolean = false,
    val status: SourceStatus = SourceStatus.UNKNOWN,
    val errorMessage: String? = null,
)

data class SearchResultsUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val activeSourceTab: String = ALL_TAB_ID,
    val sortMode: SearchSortMode = SearchSortMode.RELEVANCE,
    val viewMode: ResultViewMode = ResultViewMode.LIST,
    val nsfwBlur: Boolean = false,
    val sourceTabs: List<SourceTabState> = emptyList(),
    val totalMergedCount: Int = 0,
    val displayedItems: List<MagnetItem> = emptyList(),
    val bookmarkedHashes: Set<String> = emptySet(),
    val statusMessage: String? = null,
) {
    companion object {
        const val ALL_TAB_ID = "ALL"
    }
}

private data class InternalSearchState(
    val query: String = "",
    val isSearching: Boolean = false,
    val activeSourceTab: String = SearchResultsUiState.ALL_TAB_ID,
    val sortMode: SearchSortMode = SearchSortMode.RELEVANCE,
    val viewMode: ResultViewMode = ResultViewMode.LIST,
    val itemsBySource: Map<String, List<MagnetItem>> = emptyMap(),
    val sourceTabs: Map<String, SourceTabState> = emptyMap(),
    val statusMessage: String? = null,
)

@HiltViewModel
class SearchResultsViewModel @Inject constructor(
    private val searchSourceDao: SearchSourceDao,
    private val bookmarkDao: BookmarkDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val searchEngine: MultiSourceSearchEngine,
    private val twoHopDetailResolver: TwoHopDetailResolver,
    private val metadataOrchestrator: MetadataOrchestrator,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val internalState = MutableStateFlow(InternalSearchState())
    private val enrichedHashes = mutableSetOf<String>()
    private var loadedSourcesById: Map<String, SearchSourceV2> = emptyMap()
    private var activeJob: Job? = null
    private var startedQuery: String? = null

    val uiState: StateFlow<SearchResultsUiState> = combine(
        internalState,
        preferencesRepository.preferences,
        bookmarkDao.observeAll(),
    ) { state, prefs, bookmarks ->
        val mergedAll = MagnetItemMerger.mergeAndSort(state.itemsBySource, state.sortMode)
        val displayed = if (state.activeSourceTab == SearchResultsUiState.ALL_TAB_ID) {
            mergedAll
        } else {
            val single = state.itemsBySource[state.activeSourceTab].orEmpty()
            MagnetItemMerger.mergeAndSort(mapOf(state.activeSourceTab to single), state.sortMode)
        }
        SearchResultsUiState(
            query = state.query,
            isSearching = state.isSearching,
            activeSourceTab = state.activeSourceTab,
            sortMode = state.sortMode,
            viewMode = state.viewMode,
            nsfwBlur = prefs.nsfwBlur,
            sourceTabs = state.sourceTabs.values.toList(),
            totalMergedCount = mergedAll.size,
            displayedItems = displayed,
            bookmarkedHashes = bookmarks.mapTo(mutableSetOf()) { it.infoHash },
            statusMessage = state.statusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SearchResultsUiState(),
    )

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

    private fun runSearch(query: String) {
        startedQuery = query
        activeJob?.cancel()
        internalState.update {
            it.copy(
                query = query,
                isSearching = true,
                activeSourceTab = SearchResultsUiState.ALL_TAB_ID,
                itemsBySource = emptyMap(),
                sourceTabs = emptyMap(),
                statusMessage = null,
            )
        }

        activeJob = viewModelScope.launch {
            val entities = searchSourceDao.getAll().filter { it.enabled }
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

            internalState.update { state ->
                state.copy(
                    sourceTabs = sources.associate { s ->
                        s.id to SourceTabState(sourceId = s.id, sourceName = s.name, isLoading = true)
                    },
                )
            }

            searchEngine.search(query, sources).collect { event ->
                when (event) {
                    is SearchEvent.SourceStarted -> {
                        internalState.update { state ->
                            val updated = state.sourceTabs.toMutableMap()
                            val current = updated[event.sourceId]
                                ?: SourceTabState(event.sourceId, event.sourceName)
                            updated[event.sourceId] = current.copy(isLoading = true)
                            state.copy(sourceTabs = updated)
                        }
                    }

                    is SearchEvent.SourceSucceeded -> {
                        internalState.update { state ->
                            val itemsMap = state.itemsBySource.toMutableMap()
                            itemsMap[event.sourceId] = event.items
                            val tabsMap = state.sourceTabs.toMutableMap()
                            val current = tabsMap[event.sourceId]
                                ?: SourceTabState(event.sourceId, event.sourceName)
                            tabsMap[event.sourceId] = current.copy(
                                count = event.items.size,
                                isLoading = false,
                                status = SourceStatus.OK,
                                errorMessage = null,
                            )
                            state.copy(itemsBySource = itemsMap, sourceTabs = tabsMap)
                        }
                        launch {
                            searchSourceDao.updateHealth(
                                id = event.sourceId,
                                latencyMs = event.latencyMs,
                                status = SourceStatus.OK.name,
                                activeMirror = event.activeMirror,
                                updatedAt = System.currentTimeMillis(),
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
                                errorMessage = event.message,
                            )
                            state.copy(sourceTabs = tabsMap)
                        }
                    }
                }
            }

            internalState.update { state ->
                state.copy(
                    isSearching = false,
                    sourceTabs = state.sourceTabs.mapValues { (_, tab) -> tab.copy(isLoading = false) },
                )
            }
        }
    }

    fun stopSearch() {
        activeJob?.cancel()
        activeJob = null
        internalState.update { state ->
            state.copy(
                isSearching = false,
                sourceTabs = state.sourceTabs.mapValues { (_, tab) -> tab.copy(isLoading = false) },
            )
        }
    }

    fun selectSourceTab(tabId: String) {
        internalState.update { it.copy(activeSourceTab = tabId) }
    }

    fun selectSortMode(mode: SearchSortMode) {
        internalState.update { it.copy(sortMode = mode) }
    }

    fun toggleViewMode() {
        internalState.update {
            it.copy(viewMode = if (it.viewMode == ResultViewMode.LIST) ResultViewMode.GRID else ResultViewMode.LIST)
        }
    }

    fun toggleNsfwBlur() {
        val next = !uiState.value.nsfwBlur
        viewModelScope.launch {
            preferencesRepository.setNsfwBlur(next)
        }
    }

    fun enrichVisibleItems(visibleItems: List<MagnetItem>) {
        val orchestrator = metadataOrchestrator
        val targets = visibleItems
            .filter { it.infoHash.isNotBlank() && it.infoHash !in enrichedHashes }
            .take(12)
        if (targets.isEmpty()) return
        targets.forEach { enrichedHashes.add(it.infoHash) }

        viewModelScope.launch {
            targets.forEach { item ->
                val meta = orchestrator.resolve(
                    infoHash = item.infoHash,
                    magnetUri = item.magnetUri.ifBlank { InfoHashNormalizer.toMagnetUri(item.infoHash, item.title) },
                    requireFileTree = false,
                ).getOrNull() ?: return@forEach

                internalState.update { state ->
                    val updatedMap = state.itemsBySource.mapValues { (_, list) ->
                        list.map { existing ->
                            if (existing.infoHash == item.infoHash) {
                                existing.copy(
                                    fileCount = if (meta.fileCount > 0) meta.fileCount else existing.fileCount,
                                    primaryType = meta.primaryType,
                                    previewUrls = if (meta.previewUrls.isNotEmpty()) meta.previewUrls else existing.previewUrls,
                                )
                            } else {
                                existing
                            }
                        }
                    }
                    state.copy(itemsBySource = updatedMap)
                }
            }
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
        return twoHopDetailResolver.resolve(source, detailUrl, displayName = item.title)
            .getOrNull()
            ?.let { it.infoHash to it.magnetUri }
    }
}
