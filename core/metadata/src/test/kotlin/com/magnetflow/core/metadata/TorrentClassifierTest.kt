package com.magnetflow.core.metadata

import com.magnetflow.core.model.MediaCategory
import com.magnetflow.core.model.TorrentFileEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class TorrentClassifierTest {

    private fun f(idx: Int, name: String, sizeMb: Double) = TorrentFileEntry(
        index = idx,
        path = name,
        name = name,
        sizeBytes = (sizeMb * 1024 * 1024).toLong(),
    )

    @Test
    fun classifiesAllPrimaryCategories() {
        assertEquals(MediaCategory.VIDEO, TorrentClassifier.classify(listOf(f(0, "movie.mkv", 1200.0))))
        assertEquals(
            MediaCategory.IMAGE,
            TorrentClassifier.classify(
                listOf(f(0, "1.jpg", 2.0), f(1, "2.png", 3.0), f(2, "3.webp", 1.5)),
            ),
        )
        assertEquals(MediaCategory.ARCHIVE, TorrentClassifier.classify(listOf(f(0, "pack.7z", 800.0))))
        assertEquals(MediaCategory.AUDIO, TorrentClassifier.classify(listOf(f(0, "album.flac", 300.0))))
        assertEquals(MediaCategory.OTHER, TorrentClassifier.classify(listOf(f(0, "book.epub", 5.0))))
    }
}
