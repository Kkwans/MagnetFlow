package com.magnetflow.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.BrowseHistoryDao
import com.magnetflow.core.database.dao.PlaybackHistoryDao
import com.magnetflow.core.database.dao.VfsNodeDao
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.BrowseHistoryEntity
import com.magnetflow.core.database.entity.VfsNodeEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.metadata.AdFileFilterEngine
import com.magnetflow.core.metadata.DetailFileBucket
import com.magnetflow.core.metadata.MetadataOrchestrator
import com.magnetflow.core.metadata.TorrentClassifier
import com.magnetflow.core.model.ClipboardMonitor
import com.magnetflow.core.model.DetailBrowseMode
import com.magnetflow.core.model.FileLayoutMode
import com.magnetflow.core.model.ThumbnailSize
import com.magnetflow.core.model.TorrentFileEntry
import com.magnetflow.core.model.TorrentMetadata
import com.magnetflow.core.search.InfoHashNormalizer
import com.magnetflow.core.torrent.TorrentEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineExceptionHandler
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
    val stageMessage: String = "",
    val fileTreeError: String? = null,
    val errorMessage: String? = null,
    val metadata: TorrentMetadata? = null,
    val isBookmarked: Boolean = false,
    val adFilterEnabled: Boolean = true,
    val nsfwBlur: Boolean = false,
    val experimentalOnlinePlay: Boolean = false,
    val experimentalDownload: Boolean = false,
    val experimentalCloudDrive: Boolean = false,
    val defaultExternalApp: String = "",
    val spriteFrameCount: Int = 9,
    val sourceName: String = "",
    val detailBrowseMode: DetailBrowseMode = DetailBrowseMode.FOLDER_TREE,
    val fileLayoutMode: FileLayoutMode = FileLayoutMode.THUMBNAIL,
    val thumbnailSize: ThumbnailSize = ThumbnailSize.MEDIUM,
    val currentFolderPath: String = "",
    val selectedBucket: DetailFileBucket = DetailFileBucket.ALL,
    val bucketCounts: Map<DetailFileBucket, Int> = emptyMap(),
    val searchOpen: Boolean = false,
    val fileQuery: String = "",
    val selectMode: Boolean = false,
    val selectedFileIndices: Set<Int> = emptySet(),
    val collapsedDirs: Set<String> = emptySet(),
    val showHiddenJunkDrawer: Boolean = false,
    val visibleGroupedFiles: Map<String, List<TorrentFileEntry>> = emptyMap(),
    val folderChildDirs: List<Pair<String, Int>> = emptyList(),
    val folderChildFiles: List<TorrentFileEntry> = emptyList(),
    val hiddenJunkFiles: List<TorrentFileEntry> = emptyList(),
    val totalCleanFileCount: Int = 0,
    val selectedSizeBytes: Long = 0L,
    val watchedPctByFile: Map<Int, Int> = emptyMap(),
    val vfsFolders: List<VfsNodeEntity> = emptyList(),
)

private data class DetailLocalState(
    val infoHash: String = "",
    val magnetUri: String = "",
    val isLoading: Boolean = true,
    val isLoadingFileTree: Boolean = false,
    val stageMessage: String = "",
    val fileTreeError: String? = null,
    val errorMessage: String? = null,
    val metadata: TorrentMetadata? = null,
    val currentFolderPath: String = "",
    val selectedBucket: DetailFileBucket = DetailFileBucket.ALL,
    val searchOpen: Boolean = false,
    val fileQuery: String = "",
    val selectMode: Boolean = false,
    val selectedFileIndices: Set<Int> = emptySet(),
    val collapsedDirs: Set<String> = emptySet(),
    val restoredFileIndices: Set<Int> = emptySet(),
    val showHiddenJunkDrawer: Boolean = false,
    val isBookmarked: Boolean = false,
    val sourceName: String = "",
    val watchedPctByFile: Map<Int, Int> = emptyMap(),
)

@HiltViewModel
class MagnetDetailViewModel @Inject constructor(
    private val metadataOrchestrator: MetadataOrchestrator,
    private val bookmarkDao: BookmarkDao,
    private val browseHistoryDao: BrowseHistoryDao,
    private val vfsNodeDao: VfsNodeDao,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val torrentEngine: TorrentEngine,
) : ViewModel() {

    private val localState = MutableStateFlow(DetailLocalState())
    private val json = Json { ignoreUnknownKeys = true }
    private var loadedHash: String? = null

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        localState.update {
            it.copy(
                isLoading = false,
                isLoadingFileTree = false,
                errorMessage = throwable.message ?: "解析详情时发生异常",
            )
        }
    }

    val uiState: StateFlow<MagnetDetailUiState> = combine(
        localState,
        preferencesRepository.preferences,
        vfsNodeDao.observeAllFolders(),
    ) { local, prefs, vfsFolders ->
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

        // Compute direct child folders & files for FOLDER_TREE drill-down mode
        val normFolder = local.currentFolderPath.trim('/')
        val prefix = if (normFolder.isEmpty()) "" else "$normFolder/"
        val dirCounts = LinkedHashMap<String, Int>()
        val directFiles = mutableListOf<TorrentFileEntry>()
        for (file in visibleFiltered) {
            val normPath = file.path.trim('/')
            if (prefix.isNotEmpty() && !normPath.startsWith(prefix)) continue
            val remainder = normPath.removePrefix(prefix)
            val slashIdx = remainder.indexOf('/')
            if (slashIdx >= 0) {
                val subDir = remainder.substring(0, slashIdx)
                dirCounts[subDir] = (dirCounts[subDir] ?: 0) + 1
            } else {
                directFiles.add(file)
            }
        }

        val selectedSize = allFiles
            .filter { it.index in local.selectedFileIndices }
            .sumOf { it.sizeBytes.coerceAtLeast(0L) }

        MagnetDetailUiState(
            infoHash = local.infoHash,
            magnetUri = local.magnetUri,
            isLoading = local.isLoading,
            isLoadingFileTree = local.isLoadingFileTree,
            stageMessage = local.stageMessage,
            fileTreeError = local.fileTreeError,
            errorMessage = local.errorMessage,
            metadata = local.metadata,
            isBookmarked = local.isBookmarked,
            adFilterEnabled = prefs.adFilterEnabled,
            nsfwBlur = prefs.nsfwBlur,
            experimentalOnlinePlay = prefs.experimentalOnlinePlay,
            experimentalDownload = prefs.experimentalDownload,
            experimentalCloudDrive = prefs.experimentalCloudDrive,
            defaultExternalApp = prefs.defaultExternalApp,
            spriteFrameCount = prefs.spriteFrameCount,
            sourceName = local.sourceName,
            detailBrowseMode = prefs.detailBrowseMode,
            fileLayoutMode = prefs.fileLayoutMode,
            thumbnailSize = prefs.thumbnailSize,
            currentFolderPath = normFolder,
            selectedBucket = local.selectedBucket,
            bucketCounts = counts,
            searchOpen = local.searchOpen,
            fileQuery = local.fileQuery,
            selectMode = local.selectMode,
            selectedFileIndices = local.selectedFileIndices,
            collapsedDirs = local.collapsedDirs,
            showHiddenJunkDrawer = local.showHiddenJunkDrawer,
            visibleGroupedFiles = grouped,
            folderChildDirs = dirCounts.entries.map { it.key to it.value },
            folderChildFiles = directFiles,
            hiddenJunkFiles = hiddenFiltered,
            totalCleanFileCount = filtered.visible.size,
            selectedSizeBytes = selectedSize,
            watchedPctByFile = local.watchedPctByFile,
            vfsFolders = vfsFolders,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MagnetDetailUiState(),
    )

    fun setDefaultExternalApp(appId: String) {
        viewModelScope.launch(exceptionHandler) {
            preferencesRepository.setDefaultExternalApp(appId)
        }
    }

    fun setSpriteFrameCount(count: Int) {
        viewModelScope.launch(exceptionHandler) {
            preferencesRepository.setSpriteFrameCount(count)
        }
    }

    fun recordInternalCopy() {
        val state = localState.value
        ClipboardMonitor.recordInternalCopy(state.infoHash.ifBlank { state.magnetUri })
    }

    fun setBrowseMode(mode: DetailBrowseMode) {
        viewModelScope.launch(exceptionHandler) {
            preferencesRepository.setDetailBrowseMode(mode)
        }
    }

    fun setFileLayoutMode(mode: FileLayoutMode) {
        viewModelScope.launch(exceptionHandler) {
            preferencesRepository.setFileLayoutMode(mode)
        }
    }

    fun setThumbnailSize(size: ThumbnailSize) {
        viewModelScope.launch(exceptionHandler) {
            preferencesRepository.setThumbnailSize(size)
        }
    }

    fun enterFolder(childName: String) {
        localState.update { state ->
            val next = if (state.currentFolderPath.isEmpty()) childName else "${state.currentFolderPath}/$childName"
            state.copy(currentFolderPath = next)
        }
    }

    fun navigateToFolderPath(path: String) {
        localState.update { it.copy(currentFolderPath = path.trim('/')) }
    }

    fun saveToCloudDrive(targetParentId: Long?, onDone: (Int) -> Unit) {
        val state = localState.value
        val meta = state.metadata ?: return
        val hash = state.infoHash
        if (hash.isBlank()) return

        viewModelScope.launch(exceptionHandler) {
            val now = System.currentTimeMillis()
            val files = meta.files
            if (files.isEmpty()) {
                vfsNodeDao.insert(
                    VfsNodeEntity(
                        parentId = targetParentId,
                        name = meta.title.ifBlank { hash },
                        isFolder = false,
                        infoHash = hash,
                        magnetUri = state.magnetUri,
                        fileIndex = 0,
                        filePath = meta.title.ifBlank { hash },
                        sizeBytes = meta.totalSizeBytes,
                        mediaCategory = meta.primaryType.name,
                        thumbnailUrl = meta.previewUrls.firstOrNull(),
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                onDone(1)
                return@launch
            }

            // Create a root folder for the torrent when it contains multiple files
            val rootId = if (files.size > 1) {
                val existing = vfsNodeDao.findFolderByName(targetParentId, meta.title.ifBlank { hash })
                existing?.id ?: vfsNodeDao.insert(
                    VfsNodeEntity(
                        parentId = targetParentId,
                        name = meta.title.ifBlank { hash },
                        isFolder = true,
                        infoHash = hash,
                        magnetUri = state.magnetUri,
                        mediaCategory = "FOLDER",
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            } else {
                targetParentId
            }

            val folderCache = HashMap<String, Long?>()
            folderCache[""] = rootId

            suspend fun ensureFolder(path: String): Long? {
                val norm = path.trim('/')
                if (norm.isEmpty()) return rootId
                if (folderCache.containsKey(norm)) return folderCache[norm]
                val parentPath = norm.substringBeforeLast('/', "")
                val name = norm.substringAfterLast('/')
                val parentId = ensureFolder(parentPath)
                val found = vfsNodeDao.findFolderByName(parentId, name)
                val id = found?.id ?: vfsNodeDao.insert(
                    VfsNodeEntity(
                        parentId = parentId,
                        name = name,
                        isFolder = true,
                        infoHash = hash,
                        magnetUri = state.magnetUri,
                        mediaCategory = "FOLDER",
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                folderCache[norm] = id
                return id
            }

            var savedCount = 0
            for (file in files) {
                val normPath = file.path.trim('/')
                val dirPath = normPath.substringBeforeLast('/', "")
                val parentId = ensureFolder(dirPath)
                vfsNodeDao.insert(
                    VfsNodeEntity(
                        parentId = parentId,
                        name = file.name,
                        isFolder = false,
                        infoHash = hash,
                        magnetUri = state.magnetUri,
                        fileIndex = file.index,
                        filePath = file.path,
                        sizeBytes = file.sizeBytes,
                        mediaCategory = TorrentClassifier.classify(listOf(file)).name,
                        thumbnailUrl = meta.previewUrls.getOrNull(file.index) ?: meta.previewUrls.firstOrNull(),
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                savedCount++
            }
            onDone(savedCount)
        }
    }

    fun load(infoHash: String, magnetUri: String, forceRefresh: Boolean = false) {
        val hash = infoHash.trim().lowercase()
        if (!forceRefresh && loadedHash == hash && localState.value.metadata != null) return
        loadedHash = hash

        val payload = com.magnetflow.core.model.MagnetNavPayloadStore.get(hash)
        val seedMeta = payload?.takeIf { it.title.isNotBlank() || it.sizeBytes > 0L }?.let {
            TorrentMetadata(
                infoHash = hash,
                title = it.title.ifBlank { hash },
                totalSizeBytes = it.sizeBytes,
                fileCount = 0,
                primaryType = com.magnetflow.core.model.MediaCategory.OTHER,
            )
        }
        val uri = magnetUri.ifBlank { InfoHashNormalizer.toMagnetUri(hash) }
        localState.update {
            it.copy(
                infoHash = hash,
                magnetUri = uri,
                sourceName = payload?.sourceName.orEmpty().ifBlank { it.sourceName },
                metadata = it.metadata ?: seedMeta,
                isLoading = it.metadata == null && seedMeta == null,
                isLoadingFileTree = true,
                stageMessage = "正在并发查询云端预览、种子镜像与 DHT 节点…",
                fileTreeError = null,
                errorMessage = null,
            )
        }

        if (seedMeta != null) {
            recordBrowseHistory(hash, uri, seedMeta, payload.sourceName)
        }

        viewModelScope.launch(exceptionHandler) {
            bookmarkDao.isBookmarked(hash).collect { bookmarked ->
                localState.update { it.copy(isBookmarked = bookmarked) }
            }
        }
        viewModelScope.launch(exceptionHandler) {
            val pb = playbackHistoryDao.getByHash(hash)
            if (pb != null && pb.durationMs > 0L) {
                val pct = ((pb.positionMs * 100L) / pb.durationMs).toInt().coerceIn(1, 100)
                localState.update { it.copy(watchedPctByFile = mapOf(pb.fileIndex to pct)) }
            }
        }
        viewModelScope.launch(exceptionHandler) {
            metadataOrchestrator.resolveProgressive(hash, uri, requireFileTree = true).collect { progress ->
                val latestMeta = progress.metadata ?: localState.value.metadata
                localState.update {
                    it.copy(
                        metadata = latestMeta,
                        isLoading = latestMeta == null && progress.isLoadingFileTree,
                        isLoadingFileTree = progress.isLoadingFileTree,
                        stageMessage = progress.stageMessage,
                        fileTreeError = progress.fileTreeError,
                        errorMessage = if (latestMeta == null && !progress.isLoadingFileTree) {
                            progress.fileTreeError ?: "无法解析种子元数据（可能暂无做种节点）"
                        } else {
                            null
                        },
                    )
                }
                if (progress.metadata != null) {
                    recordBrowseHistory(hash, uri, progress.metadata!!, localState.value.sourceName)
                }
            }
        }
    }

    private fun recordBrowseHistory(hash: String, uri: String, meta: TorrentMetadata, sourceName: String) {
        viewModelScope.launch(exceptionHandler) {
            val vCount = meta.files.count { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.VIDEO }
            val iCount = meta.files.count { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.IMAGE }
            val res = Regex("""(2160p|4k|1080p|720p)""", RegexOption.IGNORE_CASE)
                .find(meta.title)?.value?.uppercase()?.replace("2160P", "4K").orEmpty()
            browseHistoryDao.upsert(
                BrowseHistoryEntity(
                    infoHash = hash,
                    title = meta.title.ifBlank { hash },
                    magnetUri = uri,
                    sizeBytes = meta.totalSizeBytes,
                    sizeText = formatFileSize(meta.totalSizeBytes),
                    sourceName = sourceName.ifBlank { "磁力资源" },
                    coverUrl = meta.previewUrls.firstOrNull(),
                    previewUrlsJson = json.encodeToString(meta.previewUrls),
                    fileCount = meta.fileCount.takeIf { it > 0 } ?: meta.files.size,
                    videoCount = vCount,
                    imageCount = iCount,
                    resolution = res,
                    viewedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun toggleBookmark() {
        val state = localState.value
        val hash = state.infoHash
        if (hash.isBlank()) return
        viewModelScope.launch(exceptionHandler) {
            if (state.isBookmarked) {
                bookmarkDao.deleteByHash(hash)
            } else {
                val meta = state.metadata
                val vCount = meta?.files?.count { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.VIDEO } ?: 0
                val iCount = meta?.files?.count { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.IMAGE } ?: 0
                val res = Regex("""(2160p|4k|1080p|720p)""", RegexOption.IGNORE_CASE)
                    .find(meta?.title.orEmpty())?.value?.uppercase()?.replace("2160P", "4K").orEmpty()
                bookmarkDao.upsert(
                    BookmarkEntity(
                        infoHash = hash,
                        collectionId = null,
                        title = meta?.title ?: hash,
                        magnetUri = state.magnetUri,
                        sizeBytes = meta?.totalSizeBytes ?: 0L,
                        sourceName = state.sourceName.ifBlank { "磁力详情" },
                        coverUrl = meta?.previewUrls?.firstOrNull(),
                        videoCount = vCount,
                        imageCount = iCount,
                        fileCount = meta?.fileCount?.takeIf { it > 0 } ?: (meta?.files?.size ?: 0),
                        resolution = res,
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
        viewModelScope.launch(exceptionHandler) {
            val current = preferencesRepository.preferences.first().adFilterEnabled
            preferencesRepository.setAdFilterEnabled(!current)
        }
    }

    fun startDownloadSelected(onStarted: (String) -> Unit, onError: (String) -> Unit) {
        val state = localState.value
        val indices = state.selectedFileIndices.sorted()
        if (indices.isEmpty()) return
        viewModelScope.launch(exceptionHandler) {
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
        runCatching { torrentEngine.exportTorrentBytes(localState.value.infoHash) }.getOrNull()
}
