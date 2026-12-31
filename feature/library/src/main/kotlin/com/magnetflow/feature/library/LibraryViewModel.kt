package com.magnetflow.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.BrowseHistoryDao
import com.magnetflow.core.database.dao.DownloadTaskDao
import com.magnetflow.core.database.dao.FavoriteTagDao
import com.magnetflow.core.database.dao.VfsNodeDao
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.BrowseHistoryEntity
import com.magnetflow.core.database.entity.DownloadTaskEntity
import com.magnetflow.core.database.entity.FavoriteTagEntity
import com.magnetflow.core.database.entity.VfsNodeEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.DownloadStatus
import com.magnetflow.core.model.FileLayoutMode
import com.magnetflow.core.model.ThumbnailSize
import com.magnetflow.core.torrent.TorrentEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

data class LibraryUiState(
    val experimentalCloudDrive: Boolean = false,
    val experimentalDownload: Boolean = false,
    val showLibraryTabCounts: Boolean = false,
    val nsfwBlur: Boolean = false,
    val masonryTitleLines: Int = 0,
    val vfsAllNodes: List<VfsNodeEntity> = emptyList(),
    val vfsChildren: List<VfsNodeEntity> = emptyList(),
    val vfsChildCounts: Map<Long, Int> = emptyMap(),
    val vfsFolders: List<VfsNodeEntity> = emptyList(),
    val currentFolderId: Long? = null,
    val breadcrumbs: List<VfsNodeEntity> = emptyList(),
    val rootItemCount: Int = 0,
    val fileLayoutMode: FileLayoutMode = FileLayoutMode.THUMBNAIL,
    val thumbnailSize: ThumbnailSize = ThumbnailSize.MEDIUM,
    val favorites: List<BookmarkEntity> = emptyList(),
    val favoriteTags: List<FavoriteTagEntity> = emptyList(),
    val downloads: List<DownloadTaskEntity> = emptyList(),
    val liveSpeeds: Map<String, Long> = emptyMap(),
    val browseHistory: List<BrowseHistoryEntity> = emptyList(),
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val vfsNodeDao: VfsNodeDao,
    private val bookmarkDao: BookmarkDao,
    private val favoriteTagDao: FavoriteTagDao,
    private val browseHistoryDao: BrowseHistoryDao,
    private val downloadTaskDao: DownloadTaskDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val torrentEngine: TorrentEngine,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val currentFolderIdFlow = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(vfsNodeDao.observeAll(), currentFolderIdFlow) { all, fid -> all to fid },
        preferencesRepository.preferences,
        combine(bookmarkDao.observeAll(), favoriteTagDao.observeAll()) { favs, tags -> favs to tags },
        combine(downloadTaskDao.observeAll(), torrentEngine.observeLiveSpeeds()) { d, s -> d to s },
        browseHistoryDao.observeAll(),
    ) { (allNodes, folderId), prefs, (favs, tags), (dls, speeds), hist ->
        val byId = allNodes.associateBy { it.id }
        val validFolderId = folderId?.takeIf { byId.containsKey(it) }
        val children = allNodes.filter { it.parentId == validFolderId }
            .sortedWith(compareByDescending<VfsNodeEntity> { it.isFolder }.thenBy { it.name.lowercase() })

        val counts = HashMap<Long, Int>()
        for (node in allNodes) {
            val pid = node.parentId ?: continue
            counts[pid] = (counts[pid] ?: 0) + 1
        }

        val breadcrumbs = mutableListOf<VfsNodeEntity>()
        var cursor = validFolderId?.let { byId[it] }
        var guard = 0
        while (cursor != null && guard < 16) {
            breadcrumbs.add(0, cursor)
            cursor = cursor.parentId?.let { byId[it] }
            guard++
        }

        LibraryUiState(
            experimentalCloudDrive = prefs.experimentalCloudDrive,
            experimentalDownload = prefs.experimentalDownload,
            showLibraryTabCounts = prefs.showLibraryTabCounts,
            nsfwBlur = prefs.nsfwBlur,
            masonryTitleLines = prefs.masonryTitleLines,
            vfsAllNodes = allNodes,
            vfsChildren = children,
            vfsChildCounts = counts,
            vfsFolders = allNodes.filter { it.isFolder },
            currentFolderId = validFolderId,
            breadcrumbs = breadcrumbs,
            rootItemCount = allNodes.count { it.parentId == null },
            fileLayoutMode = prefs.fileLayoutMode,
            thumbnailSize = prefs.thumbnailSize,
            favorites = favs,
            favoriteTags = tags,
            downloads = dls,
            liveSpeeds = speeds,
            browseHistory = hist,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState(),
    )

    fun parseTags(tagsJson: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(tagsJson) }.getOrDefault(emptyList())

    fun addFavoriteTag(name: String) {
        val clean = name.trim()
        if (clean.isEmpty() || clean == "全部") return
        viewModelScope.launch {
            favoriteTagDao.upsert(
                FavoriteTagEntity(
                    name = clean,
                    sortOrder = uiState.value.favoriteTags.size,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun deleteFavoriteTag(name: String) {
        viewModelScope.launch {
            favoriteTagDao.deleteByName(name)
            // Detach tag from all bookmarks
            val all = bookmarkDao.getAllSync()
            for (bm in all) {
                val current = parseTags(bm.tagsJson)
                if (name in current) {
                    val updated = current.filterNot { it == name }
                    bookmarkDao.updateTags(bm.infoHash, json.encodeToString(updated))
                }
            }
        }
    }

    fun toggleBookmarkTag(infoHash: String, tagName: String) {
        viewModelScope.launch {
            val bm = bookmarkDao.getByHash(infoHash) ?: return@launch
            val current = parseTags(bm.tagsJson).toMutableList()
            if (tagName in current) current.remove(tagName) else current.add(tagName)
            bookmarkDao.updateTags(infoHash, json.encodeToString(current))
        }
    }

    fun deleteHistoryItem(infoHash: String) {
        viewModelScope.launch { browseHistoryDao.deleteByHash(infoHash) }
    }

    fun deleteHistoryBatch(hashes: List<String>) {
        if (hashes.isEmpty()) return
        viewModelScope.launch { browseHistoryDao.deleteByHashes(hashes) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { browseHistoryDao.clearAll() }
    }

    fun enterFolder(folderId: Long?) {
        currentFolderIdFlow.value = folderId
    }

    fun navigateUp(): Boolean {
        val fid = currentFolderIdFlow.value ?: return false
        val current = uiState.value.vfsAllNodes.firstOrNull { it.id == fid }
        currentFolderIdFlow.value = current?.parentId
        return true
    }

    fun setFileLayoutMode(mode: FileLayoutMode) {
        viewModelScope.launch { preferencesRepository.setFileLayoutMode(mode) }
    }

    fun setThumbnailSize(size: ThumbnailSize) {
        viewModelScope.launch { preferencesRepository.setThumbnailSize(size) }
    }

    fun createFolder(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val parentId = currentFolderIdFlow.value
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            vfsNodeDao.insert(
                VfsNodeEntity(
                    parentId = parentId,
                    name = clean,
                    isFolder = true,
                    mediaCategory = "FOLDER",
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
    }

    fun renameNode(id: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch { vfsNodeDao.rename(id, clean) }
    }

    fun moveNode(id: Long, newParentId: Long?) {
        if (id == newParentId) return
        viewModelScope.launch { vfsNodeDao.move(id, newParentId) }
    }

    fun deleteNodeRecursive(node: VfsNodeEntity) {
        viewModelScope.launch {
            if (node.isFolder) deleteFolderChildren(node.id)
            vfsNodeDao.deleteById(node.id)
            if (currentFolderIdFlow.value == node.id) currentFolderIdFlow.value = node.parentId
        }
    }

    private suspend fun deleteFolderChildren(folderId: Long) {
        val children = vfsNodeDao.getChildrenSync(folderId)
        for (child in children) {
            if (child.isFolder) deleteFolderChildren(child.id)
            vfsNodeDao.deleteById(child.id)
        }
    }

    fun toggleDownloadTask(task: DownloadTaskEntity) {
        viewModelScope.launch {
            if (task.status == DownloadStatus.DOWNLOADING.name) torrentEngine.pauseTask(task.id)
            else torrentEngine.resumeTask(task.id)
        }
    }

    fun toggleAllDownloads() {
        val hasActive = uiState.value.downloads.any { it.status == DownloadStatus.DOWNLOADING.name }
        viewModelScope.launch {
            if (hasActive) torrentEngine.pauseAll() else torrentEngine.resumeAll()
        }
    }

    fun deleteDownloadTask(taskId: String, deleteFiles: Boolean = false) {
        viewModelScope.launch { torrentEngine.deleteTask(taskId, deleteFiles) }
    }

    fun removeBookmark(infoHash: String) {
        viewModelScope.launch { bookmarkDao.deleteByHash(infoHash) }
    }
}
