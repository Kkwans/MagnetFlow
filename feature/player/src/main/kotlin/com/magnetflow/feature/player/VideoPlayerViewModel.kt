package com.magnetflow.feature.player

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.PlaybackHistoryDao
import com.magnetflow.core.database.entity.PlaybackHistoryEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.metadata.DetailFileBucket
import com.magnetflow.core.metadata.MetadataOrchestrator
import com.magnetflow.core.metadata.TorrentClassifier
import com.magnetflow.core.model.PlayerEngineType
import com.magnetflow.core.model.TorrentFileEntry
import com.magnetflow.core.player.LibMpvPlayerEngine
import com.magnetflow.core.player.Media3PlayerEngine
import com.magnetflow.core.player.OnlineSubtitleItem
import com.magnetflow.core.player.OnlineSubtitleSearcher
import com.magnetflow.core.player.PlayerEngine
import com.magnetflow.core.player.PlayerState
import com.magnetflow.core.player.SpriteSheetGenerator
import com.magnetflow.core.search.InfoHashNormalizer
import com.magnetflow.core.torrent.StreamTelemetry
import com.magnetflow.core.torrent.TorrentEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VideoPlayerUiState(
    val infoHash: String = "",
    val fileIndex: Int = 0,
    val title: String = "",
    val streamUrl: String? = null,
    val isPreparing: Boolean = true,
    val errorMessage: String? = null,
    val playerState: PlayerState = PlayerState(),
    val streamTelemetry: StreamTelemetry = StreamTelemetry(),
    val activeEngineType: PlayerEngineType = PlayerEngineType.LIBMPV,
    val playerAmbientGlow: Boolean = true,
    val longPressSpeed: Float = 3.0f,
    val doubleTapSec: Int = 10,
    val controlsHideSec: Int = 5,
    val lockHideSec: Int = 3,
    val rememberProgress: Boolean = true,
    val autoPip: Boolean = false,
    val playlist: List<TorrentFileEntry> = emptyList(),
    val spriteFrames: List<Bitmap?> = List(SpriteSheetGenerator.FRAME_COUNT) { null },
    val spriteTimestamps: List<Long> = emptyList(),
    val spriteExpanded: Boolean = false,
    val isUserSeeking: Boolean = false,
    val coverUrl: String? = null,
    val isSearchingSubtitles: Boolean = false,
    val onlineSubtitles: List<OnlineSubtitleItem> = emptyList(),
    val subtitleSearchError: String? = null,
    val subtitleMessage: String? = null,
)

@HiltViewModel
class VideoPlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val metadataOrchestrator: MetadataOrchestrator,
    private val torrentEngine: TorrentEngine,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val spriteSheetGenerator: SpriteSheetGenerator,
    private val onlineSubtitleSearcher: OnlineSubtitleSearcher,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VideoPlayerUiState())
    val uiState: StateFlow<VideoPlayerUiState> = _uiState.asStateFlow()

    private var engine: PlayerEngine? = null
    private var stateCollectJob: Job? = null
    private var telemetryJob: Job? = null
    private var spriteJob: Job? = null
    private var saveProgressJob: Job? = null
    private var currentLoadedKey: String? = null

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        _uiState.update {
            it.copy(
                isPreparing = false,
                errorMessage = throwable.message ?: "播放器发生异常",
            )
        }
    }

    fun activeEngine(): PlayerEngine? = engine

    fun load(infoHash: String, fileIndex: Int, forceReload: Boolean = false) {
        val hash = infoHash.trim().lowercase()
        val key = "$hash:$fileIndex"
        if (!forceReload && currentLoadedKey == key && engine != null) return
        currentLoadedKey = key

        _uiState.update {
            it.copy(
                infoHash = hash,
                fileIndex = fileIndex,
                isPreparing = true,
                errorMessage = null,
                streamTelemetry = StreamTelemetry(infoHash = hash, stage = "正在准备播放环境…"),
            )
        }

        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch(exceptionHandler) {
            torrentEngine.observeStreamTelemetry(hash).collect { tele ->
                _uiState.update { it.copy(streamTelemetry = tele) }
            }
        }

        viewModelScope.launch(exceptionHandler) {
            val prefs = preferencesRepository.preferences.first()
            _uiState.update {
                it.copy(
                    activeEngineType = prefs.playerEngine,
                    playerAmbientGlow = prefs.playerAmbientGlow,
                    longPressSpeed = prefs.longPressSpeed,
                    doubleTapSec = prefs.doubleTapSec,
                    controlsHideSec = prefs.controlsHideSec,
                    lockHideSec = prefs.lockHideSec,
                    rememberProgress = prefs.rememberProgress,
                    autoPip = prefs.autoPip,
                )
            }

            val payload = com.magnetflow.core.model.MagnetNavPayloadStore.get(hash)
            val magnetUri = payload?.magnetUri?.ifBlank { InfoHashNormalizer.toMagnetUri(hash) }
                ?: InfoHashNormalizer.toMagnetUri(hash)
            val meta = metadataOrchestrator.resolve(hash, magnetUri, requireFileTree = true).getOrNull()
            val videos = meta?.files.orEmpty().filter { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.VIDEO }
            val currentFile = meta?.files.orEmpty().firstOrNull { it.index == fileIndex } ?: videos.firstOrNull()
            val title = currentFile?.name ?: meta?.title ?: payload?.title.orEmpty().ifBlank { hash }

            _uiState.update {
                it.copy(
                    title = title,
                    playlist = videos,
                    coverUrl = meta?.previewUrls?.firstOrNull(),
                )
            }

            val streamResult = torrentEngine.prepareStream(hash, magnetUri, currentFile?.index ?: fileIndex)
            if (streamResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isPreparing = false,
                        errorMessage = streamResult.exceptionOrNull()?.message ?: "无法创建本地播放流（可能暂无做种节点）",
                    )
                }
                return@launch
            }

            val handle = streamResult.getOrThrow()
            val resumeMs = if (prefs.rememberProgress) {
                playbackHistoryDao.getByHash(hash)?.takeIf { it.fileIndex == handle.fileIndex }?.positionMs ?: 0L
            } else {
                0L
            }

            releaseEngineOnly()
            val created: PlayerEngine = when (prefs.playerEngine) {
                PlayerEngineType.MEDIA3 -> Media3PlayerEngine(context)
                PlayerEngineType.LIBMPV -> runCatching { LibMpvPlayerEngine(context) }
                    .getOrElse { Media3PlayerEngine(context) }
            }
            engine = created
            created.open(handle.streamUrl, startPositionMs = resumeMs)

            _uiState.update { it.copy(streamUrl = handle.streamUrl, isPreparing = false) }

            stateCollectJob = viewModelScope.launch(exceptionHandler) {
                created.state.collect { ps ->
                    _uiState.update { it.copy(playerState = ps) }
                    if (ps.durationMs > 10_000L && spriteJob == null && _uiState.value.streamUrl != null) {
                        startSpriteGeneration(hash, handle.streamUrl, ps.durationMs)
                    }
                }
            }

            saveProgressJob = viewModelScope.launch(exceptionHandler) {
                while (true) {
                    delay(4_000L)
                    if (!prefs.rememberProgress) continue
                    val ps = _uiState.value.playerState
                    if (ps.positionMs > 0L && ps.durationMs > 0L) {
                        playbackHistoryDao.upsert(
                            PlaybackHistoryEntity(
                                infoHash = hash,
                                fileIndex = handle.fileIndex,
                                fileName = _uiState.value.title,
                                coverUrl = _uiState.value.coverUrl,
                                positionMs = ps.positionMs,
                                durationMs = ps.durationMs,
                                lastPlayedAt = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun playPrevEpisode() {
        val state = _uiState.value
        val idx = state.playlist.indexOfFirst { it.index == state.fileIndex }
        if (idx > 0) load(state.infoHash, state.playlist[idx - 1].index, forceReload = true)
    }

    fun playNextEpisode() {
        val state = _uiState.value
        val idx = state.playlist.indexOfFirst { it.index == state.fileIndex }
        if (idx >= 0 && idx < state.playlist.lastIndex) {
            load(state.infoHash, state.playlist[idx + 1].index, forceReload = true)
        }
    }

    fun searchOnlineSubtitles(query: String) {
        val target = query.ifBlank { _uiState.value.title }
        if (target.isBlank()) return
        _uiState.update { it.copy(isSearchingSubtitles = true, subtitleSearchError = null, subtitleMessage = null) }
        viewModelScope.launch(exceptionHandler) {
            val found = onlineSubtitleSearcher.search(target)
            _uiState.update {
                it.copy(
                    isSearchingSubtitles = false,
                    onlineSubtitles = found,
                    subtitleSearchError = if (found.isEmpty()) "未找到匹配字幕" else null,
                )
            }
        }
    }

    fun downloadAndAttachSubtitle(item: OnlineSubtitleItem) {
        _uiState.update { it.copy(subtitleMessage = "正在下载字幕…") }
        viewModelScope.launch(exceptionHandler) {
            onlineSubtitleSearcher.download(item)
                .onSuccess { file ->
                    engine?.addExternalSubtitle(file.absolutePath)
                    _uiState.update { it.copy(subtitleMessage = "已加载字幕：${item.title}") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(subtitleMessage = err.message ?: "下载字幕失败") }
                }
        }
    }

    fun clearSubtitleMessage() {
        _uiState.update { it.copy(subtitleMessage = null) }
    }

    fun switchEngineAndRetry() {
        val current = _uiState.value
        val next = if (current.activeEngineType == PlayerEngineType.LIBMPV) {
            PlayerEngineType.MEDIA3
        } else {
            PlayerEngineType.LIBMPV
        }
        viewModelScope.launch(exceptionHandler) {
            preferencesRepository.setPlayerEngine(next)
            load(current.infoHash, current.fileIndex, forceReload = true)
        }
    }

    private fun startSpriteGeneration(hash: String, streamUrl: String, durationMs: Long) {
        spriteJob = viewModelScope.launch(exceptionHandler) {
            val stamps = MutableList(SpriteSheetGenerator.FRAME_COUNT) { idx ->
                val ratio = 0.05 + (0.90 * idx / (SpriteSheetGenerator.FRAME_COUNT - 1))
                (durationMs * ratio).toLong()
            }
            _uiState.update { it.copy(spriteTimestamps = stamps) }
            spriteSheetGenerator.generateProgressively(
                infoHash = hash,
                streamUrl = streamUrl,
                durationMs = durationMs,
                isUserSeeking = { _uiState.value.isUserSeeking },
            ).collect { update ->
                _uiState.update { state ->
                    val nextFrames = state.spriteFrames.toMutableList()
                    if (update.index in nextFrames.indices) nextFrames[update.index] = update.bitmap
                    state.copy(spriteFrames = nextFrames)
                }
            }
        }
    }

    fun togglePlayPause() {
        val e = engine ?: return
        if (_uiState.value.playerState.isPlaying) e.pause() else e.play()
    }

    fun seekRelative(deltaMs: Long) {
        val ps = _uiState.value.playerState
        val target = (ps.positionMs + deltaMs).coerceIn(0L, ps.durationMs.coerceAtLeast(ps.positionMs + deltaMs))
        engine?.seekTo(target)
    }

    fun seekTo(positionMs: Long) {
        engine?.seekTo(positionMs)
    }

    fun setUserSeeking(seeking: Boolean) {
        _uiState.update { it.copy(isUserSeeking = seeking) }
    }

    fun setSpeed(speed: Float) {
        engine?.setSpeed(speed.coerceIn(0.10f, 5.00f))
    }

    fun selectAudioTrack(id: Int) {
        engine?.selectAudioTrack(id)
    }

    fun selectSubtitleTrack(id: Int) {
        engine?.selectSubtitleTrack(id)
    }

    fun setPlayerAmbientGlow(enabled: Boolean) {
        _uiState.update { it.copy(playerAmbientGlow = enabled) }
        viewModelScope.launch(exceptionHandler) { preferencesRepository.setPlayerAmbientGlow(enabled) }
    }

    fun toggleSpriteExpanded() {
        _uiState.update { it.copy(spriteExpanded = !it.spriteExpanded) }
    }

    private fun releaseEngineOnly() {
        stateCollectJob?.cancel()
        stateCollectJob = null
        spriteJob?.cancel()
        spriteJob = null
        saveProgressJob?.cancel()
        saveProgressJob = null
        engine?.release()
        engine = null
    }

    override fun onCleared() {
        val hash = _uiState.value.infoHash
        telemetryJob?.cancel()
        releaseEngineOnly()
        if (hash.isNotBlank()) torrentEngine.releaseStreamSoon(hash)
        super.onCleared()
    }
}
