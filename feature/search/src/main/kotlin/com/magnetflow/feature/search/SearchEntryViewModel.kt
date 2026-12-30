package com.magnetflow.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.SearchHistoryDao
import com.magnetflow.core.database.entity.SearchHistoryEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.search.InfoHashNormalizer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ClipboardMagnet(
    val infoHash: String,
    val magnetUri: String,
    val title: String,
)

data class SearchEntryUiState(
    val query: String = "",
    val clipboardAutoDetect: Boolean = true,
    val detectedClipboard: ClipboardMagnet? = null,
    val history: List<SearchHistoryEntity> = emptyList(),
)

sealed interface SearchSubmitOutcome {
    data class OpenMagnet(val infoHash: String, val magnetUri: String) : SearchSubmitOutcome
    data class RunSearch(val query: String) : SearchSubmitOutcome
    data object Empty : SearchSubmitOutcome
}

@HiltViewModel
class SearchEntryViewModel @Inject constructor(
    private val searchHistoryDao: SearchHistoryDao,
    private val preferencesRepository: AppPreferencesRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val detectedClipboardFlow = MutableStateFlow<ClipboardMagnet?>(null)
    private val dismissedHashes = mutableSetOf<String>()

    val uiState: StateFlow<SearchEntryUiState> = combine(
        queryFlow,
        preferencesRepository.preferences,
        detectedClipboardFlow,
        searchHistoryDao.observeRecent(limit = 20),
    ) { query, prefs, detected, history ->
        SearchEntryUiState(
            query = query,
            clipboardAutoDetect = prefs.clipboardAutoDetect,
            detectedClipboard = if (prefs.clipboardAutoDetect) detected else null,
            history = history,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SearchEntryUiState(),
    )

    fun onQueryChanged(value: String) {
        queryFlow.value = value
    }

    fun onClipboardTextObserved(text: String?) {
        if (!uiState.value.clipboardAutoDetect) {
            detectedClipboardFlow.value = null
            return
        }
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return
        val hash = InfoHashNormalizer.extractInfoHash(raw) ?: return
        if (hash in dismissedHashes) return

        val title = InfoHashNormalizer.extractDisplayName(raw) ?: "剪贴板磁力链接"
        val magnetUri = if (raw.startsWith("magnet:", ignoreCase = true)) {
            raw
        } else {
            InfoHashNormalizer.toMagnetUri(hash, title)
        }
        detectedClipboardFlow.value = ClipboardMagnet(
            infoHash = hash,
            magnetUri = magnetUri,
            title = title,
        )
    }

    fun dismissClipboardMagnet() {
        detectedClipboardFlow.value?.infoHash?.let { dismissedHashes.add(it) }
        detectedClipboardFlow.value = null
    }

    fun toggleClipboardAutoDetect(enabled: Boolean) {
        if (!enabled) {
            detectedClipboardFlow.value = null
        }
        viewModelScope.launch {
            preferencesRepository.setClipboardAutoDetect(enabled)
        }
    }

    fun submitQuery(rawInput: String = queryFlow.value): SearchSubmitOutcome {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return SearchSubmitOutcome.Empty

        val isDirectMagnet = trimmed.startsWith("magnet:", ignoreCase = true) ||
            trimmed.matches(Regex("(?i)^[a-f0-9]{40}$")) ||
            trimmed.matches(Regex("(?i)^[a-z2-7]{32}$"))

        if (isDirectMagnet) {
            val hash = InfoHashNormalizer.extractInfoHash(trimmed)
            if (hash != null) {
                val uri = if (trimmed.startsWith("magnet:", ignoreCase = true)) {
                    trimmed
                } else {
                    InfoHashNormalizer.toMagnetUri(hash)
                }
                return SearchSubmitOutcome.OpenMagnet(hash, uri)
            }
        }

        viewModelScope.launch {
            searchHistoryDao.recordSearch(trimmed, System.currentTimeMillis())
        }
        return SearchSubmitOutcome.RunSearch(trimmed)
    }

    fun deleteHistoryKeyword(keyword: String) {
        viewModelScope.launch {
            searchHistoryDao.deleteKeyword(keyword)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            searchHistoryDao.clearAll()
        }
    }
}
