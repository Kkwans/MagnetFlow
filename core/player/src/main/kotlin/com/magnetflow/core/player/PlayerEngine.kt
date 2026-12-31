package com.magnetflow.core.player

import android.view.Surface
import kotlinx.coroutines.flow.StateFlow

data class TrackInfo(
    val id: Int,
    val title: String,
    val language: String = "",
    val selected: Boolean = false,
)

data class ChapterInfo(
    val index: Int,
    val title: String,
    val startMs: Long,
    val endMs: Long,
)

data class PlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val audioTracks: List<TrackInfo> = emptyList(),
    val subtitleTracks: List<TrackInfo> = emptyList(),
    val chapters: List<ChapterInfo> = emptyList(),
    val error: String? = null,
)

interface PlayerEngine {
    val state: StateFlow<PlayerState>
    fun attachSurface(surface: Surface)
    fun setSurfaceSize(width: Int, height: Int) {}
    fun detachSurface()
    fun open(url: String, startPositionMs: Long = 0L)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun setSpeed(speed: Float)
    fun selectAudioTrack(trackId: Int)
    fun selectSubtitleTrack(trackId: Int)
    fun addExternalSubtitle(path: String)
    fun release()
}
