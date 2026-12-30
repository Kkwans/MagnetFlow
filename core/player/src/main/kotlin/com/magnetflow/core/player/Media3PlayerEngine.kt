package com.magnetflow.core.player

import android.content.Context
import android.view.Surface
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class Media3PlayerEngine(
    context: Context,
) : PlayerEngine {

    private val _state = MutableStateFlow(PlayerState(isBuffering = true))
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val player = ExoPlayer.Builder(context.applicationContext).build()
    private var pollJob: Job? = null

    init {
        player.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.update { it.copy(isPlaying = isPlaying) }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    _state.update {
                        it.copy(
                            isBuffering = playbackState == Player.STATE_BUFFERING,
                            durationMs = player.duration.takeIf { d -> d != C.TIME_UNSET && d > 0L } ?: it.durationMs,
                        )
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    _state.update { it.copy(isBuffering = false, error = error.message ?: "播放错误") }
                }
            },
        )
        pollJob = scope.launch {
            while (true) {
                delay(400L)
                _state.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
                        durationMs = player.duration.takeIf { d -> d != C.TIME_UNSET && d > 0L } ?: it.durationMs,
                    )
                }
            }
        }
    }

    override fun attachSurface(surface: Surface) {
        player.setVideoSurface(surface)
    }

    override fun detachSurface() {
        player.clearVideoSurface()
    }

    override fun open(url: String, startPositionMs: Long, skipIntroSec: Int) {
        val initialMs = SkipIntroController.initialSeekPositionMs(startPositionMs, skipIntroSec)
        val item = MediaItem.fromUri(url)
        player.setMediaItem(item, initialMs)
        player.prepare()
        player.playWhenReady = true
    }

    override fun play() {
        player.play()
    }

    override fun pause() {
        player.pause()
    }

    override fun seekTo(positionMs: Long) {
        player.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        player.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    override fun selectAudioTrack(trackId: Int) = Unit
    override fun selectSubtitleTrack(trackId: Int) = Unit

    override fun release() {
        pollJob?.cancel()
        scope.cancel()
        player.release()
    }
}
