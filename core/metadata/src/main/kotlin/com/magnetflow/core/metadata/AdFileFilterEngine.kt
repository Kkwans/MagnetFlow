package com.magnetflow.core.metadata

import com.magnetflow.core.model.TorrentFileEntry

data class FilteredFilesResult(
    val visible: List<TorrentFileEntry>,
    val hidden: List<TorrentFileEntry>,
)

object AdFileFilterEngine {
    private const val MAIN_VIDEO_THRESHOLD_BYTES = 200L * 1024L * 1024L
    private const val SHORT_CLIP_THRESHOLD_BYTES = 50L * 1024L * 1024L
    private const val QR_IMAGE_THRESHOLD_BYTES = 50L * 1024L

    private val JUNK_EXTENSIONS = setOf(
        "url", "lnk", "html", "htm", "apk", "exe", "bat", "txt", "nfo", "mht", "chm",
    )

    private val SYSTEM_PATH_MARKERS = listOf(
        "___padding_file",
        "__macosx/",
        "thumbs.db",
        "desktop.ini",
    )

    private val AD_KEYWORDS = listOf(
        "宣传", "推广", "广告", "最新地址", "防走失", "福利", "澳门", "威尼斯", "扫码", "公众号", "qq群",
        "promo", "sample",
    )

    private val SHORT_VIDEO_EXTENSIONS = setOf("mp4", "ts", "avi")
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif")
    private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "ts", "webm", "m2ts", "rmvb")

    fun filter(
        files: List<TorrentFileEntry>,
        enabled: Boolean = true,
        restoredIndices: Set<Int> = emptySet(),
    ): FilteredFilesResult {
        if (!enabled) {
            return FilteredFilesResult(
                visible = files.map { it.copy(isFilteredAd = false, adReason = null) },
                hidden = emptyList(),
            )
        }

        val hasMainVideo = files.any { file ->
            extensionOf(file.name) in VIDEO_EXTENSIONS && file.sizeBytes >= MAIN_VIDEO_THRESHOLD_BYTES
        }

        val visible = mutableListOf<TorrentFileEntry>()
        val hidden = mutableListOf<TorrentFileEntry>()

        for (file in files) {
            val reason = detectReason(file, hasMainVideo)
            if (reason != null && file.index !in restoredIndices) {
                hidden.add(file.copy(isFilteredAd = true, adReason = reason))
            } else {
                visible.add(file.copy(isFilteredAd = false, adReason = null))
            }
        }
        return FilteredFilesResult(visible = visible, hidden = hidden)
    }

    private fun detectReason(file: TorrentFileEntry, hasMainVideo: Boolean): String? {
        val lowerPath = file.path.lowercase()
        val lowerName = file.name.lowercase()
        val ext = extensionOf(file.name)

        // Layer 1: junk extensions & system residue
        if (SYSTEM_PATH_MARKERS.any { lowerPath.contains(it) || lowerName.contains(it) }) {
            return "系统残留文件"
        }
        if (ext in JUNK_EXTENSIONS) {
            return "杂项扩展名 .$ext"
        }

        // Layer 2: ad keywords & small QR code images
        val matchedKeyword = AD_KEYWORDS.firstOrNull { lowerName.contains(it) }
        if (matchedKeyword != null) {
            return if (ext in IMAGE_EXTENSIONS && file.sizeBytes < QR_IMAGE_THRESHOLD_BYTES) {
                "疑似广告二维码"
            } else {
                "命中广告词「$matchedKeyword」"
            }
        }
        if (ext in IMAGE_EXTENSIONS && file.sizeBytes < QR_IMAGE_THRESHOLD_BYTES &&
            (lowerName.contains("qr") || lowerName.contains("二维码"))
        ) {
            return "疑似广告二维码"
        }

        // Layer 3: short promo clip when torrent has a main video >= 200 MB
        if (hasMainVideo && ext in SHORT_VIDEO_EXTENSIONS && file.sizeBytes in 1 until SHORT_CLIP_THRESHOLD_BYTES) {
            return "疑似片头贴片短片"
        }

        return null
    }

    internal fun extensionOf(name: String): String =
        name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
}
