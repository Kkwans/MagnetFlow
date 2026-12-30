package com.magnetflow.core.player

object SkipIntroController {
    private val OP_CHAPTER_REGEX = Regex("""(?i)\b(op|opening|intro|theme)\b|片头|オープニング""")

    fun initialSeekPositionMs(resumePositionMs: Long, skipIntroSec: Int): Long {
        if (resumePositionMs > 5_000L) return resumePositionMs
        return if (skipIntroSec > 0) skipIntroSec * 1_000L else 0L
    }

    fun activeOpeningChapter(positionMs: Long, chapters: List<ChapterInfo>): ChapterInfo? {
        if (chapters.isEmpty()) return null
        return chapters.firstOrNull { chapter ->
            OP_CHAPTER_REGEX.containsMatchIn(chapter.title) &&
                positionMs in chapter.startMs until chapter.endMs
        }
    }

    fun nextSkipTargetMs(chapter: ChapterInfo, chapters: List<ChapterInfo>): Long {
        val next = chapters.firstOrNull { it.index == chapter.index + 1 }
        return next?.startMs ?: chapter.endMs
    }
}
