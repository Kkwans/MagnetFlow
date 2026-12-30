package com.magnetflow.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.DownloadTaskDao
import com.magnetflow.core.database.dao.PlaybackHistoryDao
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.DownloadTaskEntity
import com.magnetflow.core.database.entity.PlaybackHistoryEntity
import com.magnetflow.core.model.DownloadStatus
import com.magnetflow.core.torrent.TorrentEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val favorites: List<BookmarkEntity> = emptyList(),
    val downloads: List<DownloadTaskEntity> = emptyList(),
    val liveSpeeds: Map<String, Long> = emptyMap(),
    val history: List<PlaybackHistoryEntity> = emptyList(),
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val bookmarkDao: BookmarkDao,
    private val downloadTaskDao: DownloadTaskDao,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val torrentEngine: TorrentEngine,
) : ViewModel() {

    val uiState: StateFlow<LibraryUiState> = combine(
        bookmarkDao.observeAll(),
        downloadTaskDao.observeAll(),
        torrentEngine.observeLiveSpeeds(),
        playbackHistoryDao.observeRecent(limit = 30),
    ) { favs, dls, speeds, hist ->
        LibraryUiState(
            favorites = favs,
            downloads = dls,
            liveSpeeds = speeds,
            history = hist,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState(),
    )

    fun toggleDownloadTask(task: DownloadTaskEntity) {
        viewModelScope.launch {
            if (task.status == DownloadStatus.DOWNLOADING.name) {
                torrentEngine.pauseTask(task.id)
            } else {
                torrentEngine.resumeTask(task.id)
            }
        }
    }

    fun toggleAllDownloads() {
        val hasActive = uiState.value.downloads.any { it.status == DownloadStatus.DOWNLOADING.name }
        viewModelScope.launch {
            if (hasActive) torrentEngine.pauseAll() else torrentEngine.resumeAll()
        }
    }

    fun deleteDownloadTask(taskId: String, deleteFiles: Boolean = false) {
        viewModelScope.launch {
            torrentEngine.deleteTask(taskId, deleteFiles)
        }
    }

    fun removeBookmark(infoHash: String) {
        viewModelScope.launch { bookmarkDao.deleteByHash(infoHash) }
    }
}
