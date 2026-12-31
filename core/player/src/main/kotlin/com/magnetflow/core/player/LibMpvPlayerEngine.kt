package com.magnetflow.core.player

import android.content.Context
import android.view.Surface
import dev.jdtech.mpv.MPVLib
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray

class LibMpvPlayerEngine(
    context: Context,
) : PlayerEngine, MPVLib.EventObserver {

    private val _state = MutableStateFlow(PlayerState(isBuffering = true))
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val mpv: MPVLib? = runCatching {
        MPVLib.create(context.applicationContext)?.apply {
            setOptionString("vo", "gpu")
            setOptionString("gpu-context", "android")
            setOptionString("opengl-es", "yes")
            setOptionString("force-window", "yes")
            setOptionString("hwdec", "mediacodec-copy")
            setOptionString("ytdl", "no")
            setOptionString("network-timeout", "60")
            setOptionString("stream-lavf-o", "reconnect=1,reconnect_streamed=1,reconnect_delay_max=2")
            setOptionString("cache", "yes")
            setOptionString("demuxer-max-bytes", "64MiB")
            setOptionString("keep-open", "yes")
            setOptionString("ao", "audiotrack")
            init()
            addObserver(this@LibMpvPlayerEngine)
            observeProperty("time-pos", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
            observeProperty("duration", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
            observeProperty("demuxer-cache-time", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
            observeProperty("pause", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
            observeProperty("paused-for-cache", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
        }
    }.getOrNull()

    private var released = false

    override fun attachSurface(surface: Surface) {
        if (released) return
        runCatching { mpv?.attachSurface(surface) }
    }

    override fun setSurfaceSize(width: Int, height: Int) {
        if (released || width <= 0 || height <= 0) return
        runCatching { mpv?.setPropertyString("android-surface-size", "${width}x${height}") }
    }

    override fun detachSurface() {
        if (released) return
        runCatching { mpv?.detachSurface() }
    }

    override fun open(url: String, startPositionMs: Long) {
        if (released) return
        val instance = mpv ?: run {
            _state.update { it.copy(isBuffering = false, error = "libmpv 初始化失败") }
            return
        }
        val initialMs = startPositionMs.coerceAtLeast(0L)
        runCatching {
            instance.setOptionString("start", if (initialMs > 0L) "+${initialMs / 1000.0}" else "0")
            instance.command(arrayOf("loadfile", url, "replace"))
            instance.setPropertyBoolean("pause", false)
        }.onFailure { err ->
            _state.update { it.copy(isBuffering = false, error = err.message) }
        }
    }

    override fun play() {
        runCatching { mpv?.setPropertyBoolean("pause", false) }
        _state.update { it.copy(isPlaying = true) }
    }

    override fun pause() {
        runCatching { mpv?.setPropertyBoolean("pause", true) }
        _state.update { it.copy(isPlaying = false) }
    }

    override fun seekTo(positionMs: Long) {
        val sec = (positionMs.coerceAtLeast(0L)) / 1000.0
        runCatching { mpv?.command(arrayOf("seek", sec.toString(), "absolute")) }
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.10f, 5.00f)
        runCatching { mpv?.setPropertyDouble("speed", clamped.toDouble()) }
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    override fun selectAudioTrack(trackId: Int) {
        runCatching { mpv?.setPropertyInt("aid", trackId) }
        _state.update { s ->
            s.copy(audioTracks = s.audioTracks.map { it.copy(selected = it.id == trackId) })
        }
    }

    override fun selectSubtitleTrack(trackId: Int) {
        runCatching {
            if (trackId < 0) mpv?.setPropertyString("sid", "no")
            else mpv?.setPropertyInt("sid", trackId)
        }
        _state.update { s ->
            s.copy(subtitleTracks = s.subtitleTracks.map { it.copy(selected = it.id == trackId) })
        }
    }

    override fun addExternalSubtitle(path: String) {
        if (released || path.isBlank()) return
        runCatching {
            mpv?.command(arrayOf("sub-add", path, "select"))
            refreshTracksAndChapters()
        }
    }

    override fun event(eventId: Int) {
        when (eventId) {
            MPVLib.MpvEvent.MPV_EVENT_FILE_LOADED -> {
                _state.update { it.copy(isBuffering = false, error = null) }
                refreshTracksAndChapters()
            }
            MPVLib.MpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                _state.update { it.copy(isBuffering = false) }
            }
            MPVLib.MpvEvent.MPV_EVENT_END_FILE -> {
                if (_state.value.durationMs <= 0L && _state.value.positionMs <= 0L) {
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            error = "播放源连接超时或暂无做种节点",
                        )
                    }
                }
            }
        }
    }

    override fun eventProperty(property: String, value: Double) {
        when (property) {
            "time-pos" -> _state.update { it.copy(positionMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
            "duration" -> _state.update { it.copy(durationMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
            "demuxer-cache-time" -> _state.update { it.copy(bufferedPositionMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        when (property) {
            "pause" -> _state.update { it.copy(isPlaying = !value) }
            "paused-for-cache" -> _state.update { it.copy(isBuffering = value) }
        }
    }

    private fun refreshTracksAndChapters() {
        val instance = mpv ?: return
        runCatching {
            val rawTracks = instance.getPropertyString("track-list") ?: "[]"
            val arr = JSONArray(rawTracks)
            val audio = mutableListOf<TrackInfo>()
            val subs = mutableListOf<TrackInfo>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val type = obj.optString("type")
                val id = obj.optInt("id", i + 1)
                val lang = obj.optString("lang", "")
                val title = obj.optString("title").ifBlank { lang.ifBlank { "$type #$id" } }
                val selected = obj.optBoolean("selected", false)
                if (type == "audio") audio.add(TrackInfo(id, title, lang, selected))
                if (type == "sub") subs.add(TrackInfo(id, title, lang, selected))
            }
            val rawChapters = instance.getPropertyString("chapter-list") ?: "[]"
            val cArr = JSONArray(rawChapters)
            val chapters = mutableListOf<ChapterInfo>()
            for (i in 0 until cArr.length()) {
                val obj = cArr.getJSONObject(i)
                val startMs = (obj.optDouble("time", 0.0) * 1000.0).toLong()
                val nextStartMs = if (i + 1 < cArr.length()) {
                    (cArr.getJSONObject(i + 1).optDouble("time", 0.0) * 1000.0).toLong()
                } else {
                    _state.value.durationMs.coerceAtLeast(startMs)
                }
                chapters.add(ChapterInfo(i, obj.optString("title", "Chapter ${i + 1}"), startMs, nextStartMs))
            }
            _state.update { it.copy(audioTracks = audio, subtitleTracks = subs, chapters = chapters) }
        }
    }

    override fun release() {
        if (released) return
        released = true
        runCatching {
            mpv?.removeObserver(this)
            mpv?.detachSurface()
            mpv?.destroy()
        }
    }
}
