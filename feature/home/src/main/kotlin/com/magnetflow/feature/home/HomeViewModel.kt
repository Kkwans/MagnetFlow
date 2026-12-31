package com.magnetflow.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BrowseHistoryDao
import com.magnetflow.core.database.dao.PlaybackHistoryDao
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.entity.BrowseHistoryEntity
import com.magnetflow.core.database.entity.PlaybackHistoryEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.search.InfoHashNormalizer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val latestPlayback: PlaybackHistoryEntity? = null,
    val recentBrowsed: List<BrowseHistoryEntity> = emptyList(),
    val enabledSourcesCount: Int = 0,
    val okSourcesCount: Int = 0,
    val avgLatencyMs: Long = 0L,
    val experimentalOnlinePlay: Boolean = false,
    val nsfwBlur: Boolean = false,
    val masonryTitleLines: Int = 0,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    playbackHistoryDao: PlaybackHistoryDao,
    browseHistoryDao: BrowseHistoryDao,
    searchSourceDao: SearchSourceDao,
    private val preferencesRepository: AppPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        playbackHistoryDao.observeLatest(),
        browseHistoryDao.observeRecent(limit = 6),
        searchSourceDao.observeAll(),
        preferencesRepository.preferences,
    ) { latest, browsed, sources, prefs ->
        val enabled = sources.filter { it.enabled }
        val ok = enabled.filter { it.status == SourceStatus.OK.name }
        val avg = if (ok.isNotEmpty()) {
            ok.mapNotNull { it.latencyMs }.takeIf { it.isNotEmpty() }?.average()?.toLong() ?: 0L
        } else 0L
        HomeUiState(
            latestPlayback = latest,
            recentBrowsed = browsed,
            enabledSourcesCount = enabled.size,
            okSourcesCount = ok.size,
            avgLatencyMs = avg,
            experimentalOnlinePlay = prefs.experimentalOnlinePlay,
            nsfwBlur = prefs.nsfwBlur,
            masonryTitleLines = prefs.masonryTitleLines,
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
}
