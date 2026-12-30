package com.magnetflow.feature.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.metadata.DetailFileBucket
import com.magnetflow.core.metadata.MetadataOrchestrator
import com.magnetflow.core.metadata.TorrentClassifier
import com.magnetflow.core.search.InfoHashNormalizer
import com.magnetflow.core.torrent.TorrentEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ViewerImageItem(
    val id: String,
    val title: String,
    val url: String,
    val fileIndex: Int? = null,
)

data class ImageViewerUiState(
    val images: List<ViewerImageItem> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

@HiltViewModel
class ImageViewerViewModel @Inject constructor(
    private val metadataOrchestrator: MetadataOrchestrator,
    private val torrentEngine: TorrentEngine,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImageViewerUiState())
    val uiState: StateFlow<ImageViewerUiState> = _uiState.asStateFlow()
    private var loadedHash: String? = null

    fun load(infoHash: String, forceRefresh: Boolean = false) {
        val hash = infoHash.trim().lowercase()
        if (!forceRefresh && loadedHash == hash && _uiState.value.images.isNotEmpty()) return
        loadedHash = hash
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            val magnetUri = InfoHashNormalizer.toMagnetUri(hash)
            val meta = metadataOrchestrator.getCachedOnly(hash)
                ?: metadataOrchestrator.resolve(hash, magnetUri, requireFileTree = true).getOrNull()

            if (meta == null) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "未能获取图片元数据") }
                return@launch
            }

            val items = mutableListOf<ViewerImageItem>()

            // Include preview screenshots immediately so gallery renders fast
            meta.previewUrls.forEachIndexed { idx, url ->
                if (url.isNotBlank()) {
                    items.add(
                        ViewerImageItem(
                            id = "preview_$idx",
                            title = "${meta.title} · 预览 ${idx + 1}",
                            url = url,
                        ),
                    )
                }
            }

            // Include real image files inside the torrent via local HTTP 206 stream
            val imageFiles = meta.files.filter {
                TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.IMAGE
            }
            if (imageFiles.isNotEmpty()) {
                imageFiles.forEach { file ->
                    val handle = torrentEngine.prepareStream(hash, magnetUri, file.index).getOrNull()
                    if (handle != null) {
                        items.add(
                            ViewerImageItem(
                                id = "file_${file.index}",
                                title = file.name,
                                url = handle.streamUrl,
                                fileIndex = file.index,
                            ),
                        )
                    }
                }
            }

            _uiState.update {
                it.copy(
                    images = items,
                    isLoading = false,
                    errorMessage = if (items.isEmpty()) "暂无可预览的图片" else null,
                )
            }
        }
    }
}
