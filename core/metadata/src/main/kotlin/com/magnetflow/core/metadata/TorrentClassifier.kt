package com.magnetflow.core.metadata

import com.magnetflow.core.model.MediaCategory
import com.magnetflow.core.model.TorrentFileEntry

enum class DetailFileBucket(val label: String) {
    ALL("全部"),
    VIDEO("视频"),
    SUBTITLE("字幕"),
    IMAGE("图片"),
    OTHER("其他"),
}

object TorrentClassifier {
    val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "ts", "webm", "m2ts", "rmvb")
    val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif")
    val ARCHIVE_EXTENSIONS = setOf("zip", "rar", "7z", "tar", "gz", "iso")
    val AUDIO_EXTENSIONS = setOf("mp3", "flac", "wav", "aac", "m4a", "ogg")
    val SUBTITLE_EXTENSIONS = setOf("srt", "ass", "ssa", "vtt", "sub", "idx", "sup")

    fun bucketForFile(name: String): DetailFileBucket {
        val ext = AdFileFilterEngine.extensionOf(name)
        return when (ext) {
            in VIDEO_EXTENSIONS -> DetailFileBucket.VIDEO
            in SUBTITLE_EXTENSIONS -> DetailFileBucket.SUBTITLE
            in IMAGE_EXTENSIONS -> DetailFileBucket.IMAGE
            else -> DetailFileBucket.OTHER
        }
    }

    fun classify(files: List<TorrentFileEntry>): MediaCategory {
        if (files.isEmpty()) return MediaCategory.OTHER
        val totalBytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }.coerceAtLeast(1L)

        var videoBytes = 0L
        var hasLargeVideo = false
        var imageBytes = 0L
        var imageCount = 0
        var archiveBytes = 0L
        var audioBytes = 0L

        for (file in files) {
            val ext = AdFileFilterEngine.extensionOf(file.name)
            val size = file.sizeBytes.coerceAtLeast(0L)
            when (ext) {
                in VIDEO_EXTENSIONS -> {
                    videoBytes += size
                    if (size >= 50L * 1024L * 1024L) hasLargeVideo = true
                }
                in IMAGE_EXTENSIONS -> {
                    imageBytes += size
                    imageCount++
                }
                in ARCHIVE_EXTENSIONS -> archiveBytes += size
                in AUDIO_EXTENSIONS -> audioBytes += size
            }
        }

        return when {
            hasLargeVideo || videoBytes.toDouble() / totalBytes >= 0.50 -> MediaCategory.VIDEO
            imageCount >= 3 || imageBytes.toDouble() / totalBytes >= 0.60 -> MediaCategory.IMAGE
            archiveBytes.toDouble() / totalBytes >= 0.60 -> MediaCategory.ARCHIVE
            audioBytes.toDouble() / totalBytes >= 0.60 -> MediaCategory.AUDIO
            else -> MediaCategory.OTHER
        }
    }
}
