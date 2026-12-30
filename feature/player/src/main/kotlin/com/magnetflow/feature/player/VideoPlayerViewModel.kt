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
import com.magnetflow.core.player.ChapterInfo
import com.magnetflow.core.player.LibMpvPlayerEngine
import com.magnetflow.core.player.Media3PlayerEngine
import com.magnetflow.core.player.PlayerEngine
import com.magnetflow.core.player.PlayerState
import com.magnetflow.core.player.SkipIntroController
import com.magnetflow.core.player.SpriteSheetGenerator
import com.magnetflow.core.search.InfoHashNormalizer
import com.magnetflow.core.torrent.TorrentEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
    val activeEngineType: PlayerEngineType = PlayerEngineType.LIBMPV,
    val playerAmbientGlow: Boolean = true,
    val playlist: List<TorrentFileEntry> = emptyList(),
    val skipIntroSec: Int = 0,
    val activeOpChapter: ChapterInfo? = null,
    val spriteFrames: List<Bitmap?> = List(SpriteSheetGenerator.FRAME_COUNT) { null },
    val spriteTimestamps: List<Long> = emptyList(),
    val spriteExpanded: Boolean = false,
    val liveSpeedBytesPerSec: Long = 0L,
    val isUserSeeking: Boolean = false,
    val coverUrl: String? = null,
)

@HiltViewModel
class VideoPlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val metadataOrchestrator: MetadataOrchestrator,
    private val torrentEngine: TorrentEngine,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val spriteSheetGenerator: SpriteSheetGenerator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VideoPlayerUiState())
    val uiState: StateFlow<VideoPlayerUiState> = _uiState.asStateFlow()

    private var engine: PlayerEngine? = null
    private var stateCollectJob: Job? = null
    private var spriteJob: Job? = null
    private var saveProgressJob: Job? = null
    private var currentLoadedKey: String? = null

    fun activeEngine(): PlayerEngine? = engine

    fun load(infoHash: String, fileIndex: Int, forceReload: Boolean = false) {
        val hash = infoHash.trim().lowercase()
        val key = "$hash:$fileIndex"
        if (!forceReload && currentLoadedKey == key && engine != null) return
        currentLoadedKey = key

        _uiState.update { it.copy(infoHash = hash, fileIndex = fileIndex, isPreparing = true, errorMessage = null) }

        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            _uiState.update {
                it.copy(
                    skipIntroSec = prefs.skipIntroSec,
                    activeEngineType = prefs.playerEngine,
                    playerAmbientGlow = prefs.playerAmbientGlow,
                )
            }

            val magnetUri = InfoHashNormalizer.toMagnetUri(hash)
            val meta = metadataOrchestrator.resolve(hash, magnetUri, requireFileTree = true).getOrNull()
            val videos = meta?.files.orEmpty().filter { TorrentClassifier.bucketForFile(it.name) == DetailFileBucket.VIDEO }
            val currentFile = meta?.files.orEmpty().firstOrNull { it.index == fileIndex } ?: videos.firstOrNull()
            val title = currentFile?.name ?: meta?.title ?: hash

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
            val resumeMs = playbackHistoryDao.getByHash(hash)?.takeIf { it.fileIndex == handle.fileIndex }?.positionMs ?: 0L

            releaseEngineOnly()
            val created: PlayerEngine = when (prefs.playerEngine) {
                PlayerEngineType.MEDIA3 -> Media3PlayerEngine(context)
                PlayerEngineType.LIBMPV -> LibMpvPlayerEngine(context)
            }
            engine = created
            created.open(handle.streamUrl, startPositionMs = resumeMs, skipIntroSec = prefs.skipIntroSec)

            _uiState.update { it.copy(streamUrl = handle.streamUrl, isPreparing = false) }

            stateCollectJob = viewModelScope.launch {
                created.state.collect { ps ->
                    val op = SkipIntroController.activeOpeningChapter(ps.positionMs, ps.chapters)
                    _uiState.update { it.copy(playerState = ps, activeOpChapter = op) }
                    if (ps.durationMs > 10_000L && spriteJob == null && _uiState.value.streamUrl != null) {
                        startSpriteGeneration(hash, handle.streamUrl, ps.durationMs)
                    }
                }
            }

            saveProgressJob = viewModelScope.launch {
                while (true) {
                    delay(4_000L)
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

    fun switchEngineAndRetry() {
        val current = _uiState.value
        val next = if (current.activeEngineType == PlayerEngineType.LIBMPV) {
            PlayerEngineType.MEDIA3
        } else {
            PlayerEngineType.LIBMPV
        }
        viewModelScope.launch {
            preferencesRepository.setPlayerEngine(next)
            load(current.infoHash, current.fileIndex, forceReload = true)
        }
    }

    private fun startSpriteGeneration(hash: String, streamUrl: String, durationMs: Long) {
        spriteJob = viewModelScope.launch {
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
                    if (update.index in nextFrames.indices) {
                        nextFrames[update.index] = update.bitmap
                    }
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
        engine?.setSpeed(speed)
    }

    fun selectAudioTrack(id: Int) {
        engine?.selectAudioTrack(id)
    }

    fun selectSubtitleTrack(id: Int) {
        engine?.selectSubtitleTrack(id)
    }

    fun setSkipIntroSec(sec: Int) {
        _uiState.update { it.copy(skipIntroSec = sec) }
        viewModelScope.launch { preferencesRepository.setSkipIntroSec(sec) }
    }

    fun skipActiveOpeningChapter() {
        val state = _uiState.value
        val op = state.activeOpChapter ?: return
        val target = SkipIntroController.nextSkipTargetMs(op, state.playerState.chapters)
        seekTo(target)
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
        releaseEngineOnly()
        if (hash.isNotBlank()) {
            torrentEngine.releaseStreamSoon(hash)
        }
        super.onCleared()
    }
}
