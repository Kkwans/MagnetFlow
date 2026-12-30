package com.magnetflow.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.PlaybackHistoryDao
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.PlaybackHistoryEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.search.InfoHashNormalizer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeRecentItem(
    val infoHash: String,
    val magnetUri: String,
    val title: String,
    val coverUrl: String?,
    val subtitle: String,
    val sizeBadge: String?,
)

data class HomeUiState(
    val latestPlayback: PlaybackHistoryEntity? = null,
    val recentItems: List<HomeRecentItem> = emptyList(),
    val nsfwBlur: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    playbackHistoryDao: PlaybackHistoryDao,
    bookmarkDao: BookmarkDao,
    private val preferencesRepository: AppPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        playbackHistoryDao.observeLatest(),
        playbackHistoryDao.observeRecent(limit = 8),
        bookmarkDao.observeAll(),
        preferencesRepository.preferences,
    ) { latest, recents, bookmarks, prefs ->
        val recentItems = buildRecentItems(latest, recents, bookmarks)
        HomeUiState(
            latestPlayback = latest,
            recentItems = recentItems,
            nsfwBlur = prefs.nsfwBlur,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(),
    )

    fun toggleDarkLight(currentIsDark: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(if (currentIsDark) ThemeMode.LIGHT else ThemeMode.DARK)
        }
    }

    fun parseDirectMagnet(input: String): Pair<String, String>? {
        val hash = InfoHashNormalizer.extractInfoHash(input) ?: return null
        val displayName = InfoHashNormalizer.extractDisplayName(input)
        val uri = if (input.trim().startsWith("magnet:", ignoreCase = true)) {
            input.trim()
        } else {
            InfoHashNormalizer.toMagnetUri(hash, displayName)
        }
        return hash to uri
    }

    private fun buildRecentItems(
        latest: PlaybackHistoryEntity?,
        recents: List<PlaybackHistoryEntity>,
        bookmarks: List<BookmarkEntity>,
    ): List<HomeRecentItem> {
        val result = mutableListOf<HomeRecentItem>()
        val seen = mutableSetOf<String>()
        latest?.infoHash?.let { seen.add(it) }

        for (bm in bookmarks) {
            if (seen.add(bm.infoHash)) {
                result.add(
                    HomeRecentItem(
                        infoHash = bm.infoHash,
                        magnetUri = bm.magnetUri,
                        title = bm.title,
                        coverUrl = bm.coverUrl,
                        subtitle = bm.sourceName.ifBlank { "已收藏" },
                        sizeBadge = formatBytesShort(bm.sizeBytes),
                    ),
                )
            }
            if (result.size >= 4) return result
        }

        for (pb in recents) {
            if (seen.add(pb.infoHash)) {
                result.add(
                    HomeRecentItem(
                        infoHash = pb.infoHash,
                        magnetUri = InfoHashNormalizer.toMagnetUri(pb.infoHash, pb.fileName),
                        title = pb.fileName,
                        coverUrl = pb.coverUrl,
                        subtitle = "观看至 ${formatTime(pb.positionMs)}",
                        sizeBadge = null,
                    ),
                )
            }
            if (result.size >= 4) return result
        }
        return result
    }
}

internal fun formatTime(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

internal fun formatBytesShort(bytes: Long): String? {
    if (bytes <= 0L) return null
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    if (gb >= 1.0) return "%.1f GB".format(gb)
    val mb = bytes / (1024.0 * 1024.0)
    if (mb >= 1.0) return "%.0f MB".format(mb)
    val kb = bytes / 1024.0
    return "%.0f KB".format(kb)
}
