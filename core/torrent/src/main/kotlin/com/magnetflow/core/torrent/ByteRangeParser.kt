package com.magnetflow.core.torrent

data class ByteRange(
    val start: Long,
    val endInclusive: Long,
) {
    val contentLength: Long get() = (endInclusive - start + 1L).coerceAtLeast(0L)
}

object ByteRangeParser {
    private val RANGE_REGEX = Regex("""(?i)^bytes=(\d*)-(\d*)$""")

    fun parse(header: String?, totalSize: Long): ByteRange? {
        if (header.isNullOrBlank() || totalSize <= 0L) return null
        val match = RANGE_REGEX.matchEntire(header.trim()) ?: return null
        val startStr = match.groupValues[1]
        val endStr = match.groupValues[2]

        return when {
            startStr.isNotEmpty() && endStr.isNotEmpty() -> {
                val start = startStr.toLongOrNull() ?: return null
                val rawEnd = endStr.toLongOrNull() ?: return null
                if (start >= totalSize || start > rawEnd) return null
                ByteRange(start, rawEnd.coerceAtMost(totalSize - 1L))
            }
            startStr.isNotEmpty() -> {
                val start = startStr.toLongOrNull() ?: return null
                if (start >= totalSize) return null
                ByteRange(start, totalSize - 1L)
            }
            endStr.isNotEmpty() -> {
                val suffix = endStr.toLongOrNull() ?: return null
                if (suffix <= 0L) return null
                val start = (totalSize - suffix).coerceAtLeast(0L)
                ByteRange(start, totalSize - 1L)
            }
            else -> null
        }
    }
}
