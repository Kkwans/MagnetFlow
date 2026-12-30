package com.magnetflow.feature.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.metadata.MetadataOrchestrator
import com.magnetflow.core.search.InfoHashNormalizer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ViewerImageItem(
    val title: String,
    val url: String,
)

data class ImageViewerUiState(
    val images: List<ViewerImageItem> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class ImageViewerViewModel @Inject constructor(
    private val metadataOrchestrator: MetadataOrchestrator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImageViewerUiState())
    val uiState: StateFlow<ImageViewerUiState> = _uiState.asStateFlow()

    fun load(infoHash: String) {
        viewModelScope.launch {
            val hash = infoHash.trim().lowercase()
            val meta = metadataOrchestrator.getCachedOnly(hash)
                ?: metadataOrchestrator.resolve(hash, InfoHashNormalizer.toMagnetUri(hash), requireFileTree = false).getOrNull()
            val urls = meta?.previewUrls.orEmpty().mapIndexed { idx, url ->
                ViewerImageItem(title = "${meta?.title ?: hash} · ${idx + 1}", url = url)
            }
            _uiState.update { it.copy(images = urls, isLoading = false) }
        }
    }
}
