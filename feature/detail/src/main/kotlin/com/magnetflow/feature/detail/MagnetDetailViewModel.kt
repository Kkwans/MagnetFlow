package com.magnetflow.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.PlaybackHistoryDao
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.metadata.AdFileFilterEngine
import com.magnetflow.core.metadata.DetailFileBucket
import com.magnetflow.core.metadata.MetadataOrchestrator
import com.magnetflow.core.metadata.TorrentClassifier
import com.magnetflow.core.model.TorrentFileEntry
import com.magnetflow.core.model.TorrentMetadata
import com.magnetflow.core.search.InfoHashNormalizer
import com.magnetflow.core.torrent.TorrentEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MagnetDetailUiState(
    val infoHash: String = "",
    val magnetUri: String = "",
    val isLoading: Boolean = true,
    val isLoadingFileTree: Boolean = false,
    val fileTreeError: String? = null,
    val errorMessage: String? = null,
    val metadata: TorrentMetadata? = null,
    val isBookmarked: Boolean = false,
    val adFilterEnabled: Boolean = true,
    val nsfwBlur: Boolean = false,
    val selectedBucket: DetailFileBucket = DetailFileBucket.ALL,
    val bucketCounts: Map<DetailFileBucket, Int> = emptyMap(),
    val searchOpen: Boolean = false,
    val fileQuery: String = "",
    val selectMode: Boolean = false,
    val selectedFileIndices: Set<Int> = emptySet(),
    val collapsedDirs: Set<String> = emptySet(),
    val showHiddenJunkDrawer: Boolean = false,
    val visibleGroupedFiles: Map<String, List<TorrentFileEntry>> = emptyMap(),
    val hiddenJunkFiles: List<TorrentFileEntry> = emptyList(),
    val totalCleanFileCount: Int = 0,
    val selectedSizeBytes: Long = 0L,
    val watchedPctByFile: Map<Int, Int> = emptyMap(),
)

private data class DetailLocalState(
    val infoHash: String = "",
    val magnetUri: String = "",
    val isLoading: Boolean = true,
    val isLoadingFileTree: Boolean = false,
    val fileTreeError: String? = null,
    val errorMessage: String? = null,
    val metadata: TorrentMetadata? = null,
    val selectedBucket: DetailFileBucket = DetailFileBucket.ALL,
    val searchOpen: Boolean = false,
    val fileQuery: String = "",
    val selectMode: Boolean = false,
    val selectedFileIndices: Set<Int> = emptySet(),
    val collapsedDirs: Set<String> = emptySet(),
    val restoredFileIndices: Set<Int> = emptySet(),
    val showHiddenJunkDrawer: Boolean = false,
    val isBookmarked: Boolean = false,
    val watchedPctByFile: Map<Int, Int> = emptyMap(),
)

@HiltViewModel
class MagnetDetailViewModel @Inject constructor(
    private val metadataOrchestrator: MetadataOrchestrator,
    private val bookmarkDao: BookmarkDao,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val torrentEngine: TorrentEngine,
) : ViewModel() {

    private val localState = MutableStateFlow(DetailLocalState())
    private var loadedHash: String? = null

    val uiState: StateFlow<MagnetDetailUiState> = combine(
        localState,
        preferencesRepository.preferences,
    ) { local, prefs ->
        val allFiles = local.metadata?.files.orEmpty()
        val filtered = AdFileFilterEngine.filter(
            files = allFiles,
            enabled = prefs.adFilterEnabled,
            restoredIndices = local.restoredFileIndices,
        )

        val counts = mutableMapOf(DetailFileBucket.ALL to filtered.visible.size)
        for (file in filtered.visible) {
            val bucket = TorrentClassifier.bucketForFile(file.name)
            counts[bucket] = (counts[bucket] ?: 0) + 1
        }

        val q = local.fileQuery.trim().lowercase()
        fun matches(file: TorrentFileEntry): Boolean {
            if (local.selectedBucket != DetailFileBucket.ALL &&
                TorrentClassifier.bucketForFile(file.name) != local.selectedBucket
            ) {
                return false
            }
            if (q.isNotEmpty() &&
                !file.name.lowercase().contains(q) &&
                !file.path.lowercase().contains(q)
            ) {
                return false
            }
            return true
        }

        val visibleFiltered = filtered.visible.filter(::matches)
        val hiddenFiltered = filtered.hidden.filter(::matches)

        val grouped = LinkedHashMap<String, MutableList<TorrentFileEntry>>()
        for (file in visibleFiltered) {
            val dir = file.path.substringBeforeLast('/', missingDelimiterValue = "").ifBlank { "/" }
            grouped.getOrPut(dir) { mutableListOf() }.add(file)
        }

        val selectedSize = allFiles
            .filter { it.index in local.selectedFileIndices }
            .sumOf { it.sizeBytes.coerceAtLeast(0L) }

        MagnetDetailUiState(
            infoHash = local.infoHash,
            magnetUri = local.magnetUri,
            isLoading = local.isLoading,
            isLoadingFileTree = local.isLoadingFileTree,
            fileTreeError = local.fileTreeError,
            errorMessage = local.errorMessage,
            metadata = local.metadata,
            isBookmarked = local.isBookmarked,
            adFilterEnabled = prefs.adFilterEnabled,
            nsfwBlur = prefs.nsfwBlur,
            selectedBucket = local.selectedBucket,
            bucketCounts = counts,
            searchOpen = local.searchOpen,
            fileQuery = local.fileQuery,
            selectMode = local.selectMode,
            selectedFileIndices = local.selectedFileIndices,
            collapsedDirs = local.collapsedDirs,
            showHiddenJunkDrawer = local.showHiddenJunkDrawer,
            visibleGroupedFiles = grouped,
            hiddenJunkFiles = hiddenFiltered,
            totalCleanFileCount = filtered.visible.size,
            selectedSizeBytes = selectedSize,
            watchedPctByFile = local.watchedPctByFile,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MagnetDetailUiState(),
    )

    fun load(infoHash: String, magnetUri: String, forceRefresh: Boolean = false) {
        val hash = infoHash.trim().lowercase()
        if (!forceRefresh && loadedHash == hash && localState.value.metadata != null) return
        loadedHash = hash

        val uri = magnetUri.ifBlank { InfoHashNormalizer.toMagnetUri(hash) }
        localState.update {
            it.copy(
                infoHash = hash,
                magnetUri = uri,
                isLoading = true,
                isLoadingFileTree = true,
                fileTreeError = null,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            bookmarkDao.isBookmarked(hash).collect { bookmarked ->
                localState.update { it.copy(isBookmarked = bookmarked) }
            }
        }
        viewModelScope.launch {
            val pb = playbackHistoryDao.getByHash(hash)
            if (pb != null && pb.durationMs > 0L) {
                val pct = ((pb.positionMs * 100L) / pb.durationMs).toInt().coerceIn(1, 100)
                localState.update { it.copy(watchedPctByFile = mapOf(pb.fileIndex to pct)) }
            }
        }
        viewModelScope.launch {
            metadataOrchestrator.resolveProgressive(hash, uri, requireFileTree = true).collect { progress ->
                localState.update {
                    it.copy(
                        metadata = progress.metadata ?: it.metadata,
                        isLoading = progress.metadata == null && progress.isLoadingFileTree,
                        isLoadingFileTree = progress.isLoadingFileTree,
                        fileTreeError = progress.fileTreeError,
                        errorMessage = if (progress.metadata == null && !progress.isLoadingFileTree) {
                            progress.fileTreeError ?: "无法解析种子元数据（可能暂无做种节点）"
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    fun toggleBookmark() {
        val state = localState.value
        val hash = state.infoHash
        if (hash.isBlank()) return
        viewModelScope.launch {
            if (state.isBookmarked) {
                bookmarkDao.deleteByHash(hash)
            } else {
                bookmarkDao.upsert(
                    BookmarkEntity(
                        infoHash = hash,
                        collectionId = null,
                        title = state.metadata?.title ?: hash,
                        magnetUri = state.magnetUri,
                        sizeBytes = state.metadata?.totalSizeBytes ?: 0L,
                        sourceName = "磁力详情",
                        coverUrl = state.metadata?.previewUrls?.firstOrNull(),
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    fun selectBucket(bucket: DetailFileBucket) {
        localState.update { it.copy(selectedBucket = bucket) }
    }

    fun toggleSearchOpen() {
        localState.update {
            val nextOpen = !it.searchOpen
            it.copy(searchOpen = nextOpen, fileQuery = if (!nextOpen) "" else it.fileQuery)
        }
    }

    fun onFileQueryChanged(query: String) {
        localState.update { it.copy(fileQuery = query) }
    }

    fun toggleSelectMode() {
        localState.update { it.copy(selectMode = !it.selectMode) }
    }

    fun toggleFileSelection(index: Int) {
        localState.update { state ->
            val next = state.selectedFileIndices.toMutableSet()
            if (!next.add(index)) next.remove(index)
            state.copy(selectedFileIndices = next)
        }
    }

    fun toggleSelectAllClean() {
        val cleanIndices = uiState.value.visibleGroupedFiles.values.flatten().map { it.index }.toSet()
        localState.update { state ->
            val next = if (state.selectedFileIndices.containsAll(cleanIndices) && cleanIndices.isNotEmpty()) {
                emptySet()
            } else {
                cleanIndices
            }
            state.copy(selectedFileIndices = next)
        }
    }

    fun toggleDirCollapsed(dir: String) {
        localState.update { state ->
            val next = state.collapsedDirs.toMutableSet()
            if (!next.add(dir)) next.remove(dir)
            state.copy(collapsedDirs = next)
        }
    }

    fun toggleHiddenJunkDrawer() {
        localState.update { it.copy(showHiddenJunkDrawer = !it.showHiddenJunkDrawer) }
    }

    fun restoreHiddenFile(index: Int) {
        localState.update { state ->
            state.copy(restoredFileIndices = state.restoredFileIndices + index)
        }
    }

    fun toggleAdFilter() {
        viewModelScope.launch {
            val current = preferencesRepository.preferences.first().adFilterEnabled
            preferencesRepository.setAdFilterEnabled(!current)
        }
    }

    fun startDownloadSelected(onStarted: (String) -> Unit, onError: (String) -> Unit) {
        val state = localState.value
        val indices = state.selectedFileIndices.sorted()
        if (indices.isEmpty()) return
        viewModelScope.launch {
            val saveDir = preferencesRepository.preferences.first().downloadPath
            torrentEngine.startSelectiveDownload(
                infoHash = state.infoHash,
                magnetUri = state.magnetUri,
                title = state.metadata?.title ?: state.infoHash,
                coverUrl = state.metadata?.previewUrls?.firstOrNull(),
                selectedFileIndices = indices,
                saveDir = saveDir,
            ).onSuccess { taskId ->
                localState.update { it.copy(selectMode = false, selectedFileIndices = emptySet()) }
                onStarted(taskId)
            }.onFailure { err ->
                onError(err.message ?: "启动下载失败")
            }
        }
    }

    suspend fun exportTorrentBytes(): ByteArray? =
        torrentEngine.exportTorrentBytes(localState.value.infoHash)
}
