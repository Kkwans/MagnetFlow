package com.magnetflow.core.metadata

import com.magnetflow.core.model.TorrentFileEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdFileFilterEngineTest {

    private fun f(idx: Int, name: String, sizeMb: Double = 10.0, path: String = name) = TorrentFileEntry(
        index = idx,
        path = path,
        name = name,
        sizeBytes = (sizeMb * 1024 * 1024).toLong(),
    )

    @Test
    fun filtersAllThreeLayersAndSupportsSingleFileRestore() {
        val files = listOf(
            f(0, "Interstellar.2014.4K.mkv", sizeMb = 4500.0),
            f(1, "Interstellar.chs.ass", sizeMb = 0.2),
            f(2, "最新地址.url", sizeMb = 0.001),
            f(3, "Readme.txt", sizeMb = 0.01),
            f(4, "installer.apk", sizeMb = 12.0),
            f(5, "___padding_file_0_if_you_see_this", sizeMb = 1.0),
            f(6, "Thumbs.db", sizeMb = 0.02, path = "folder/Thumbs.db"),
            f(7, "澳门威尼斯宣传图.jpg", sizeMb = 0.03),
            f(8, "qrcode_follow.png", sizeMb = 0.02),
            f(9, "promo_intro.mp4", sizeMb = 15.0),
            f(10, "short_clip.mp4", sizeMb = 25.0), // Layer 3: < 50MB when main video >= 200MB
            f(11, "bonus_featurette.mp4", sizeMb = 120.0), // >= 50MB so kept
            f(12, "poster.jpg", sizeMb = 2.0), // Normal high-res image kept
        )

        val result = AdFileFilterEngine.filter(files, enabled = true)
        assertEquals(listOf(0, 1, 11, 12), result.visible.map { it.index })
        assertEquals(9, result.hidden.size)
        assertTrue(result.hidden.all { it.isFilteredAd && !it.adReason.isNullOrBlank() })

        // Restoring a single hidden file brings it back into visible
        val restored = AdFileFilterEngine.filter(files, enabled = true, restoredIndices = setOf(10))
        assertTrue(restored.visible.any { it.index == 10 && !it.isFilteredAd })
        assertEquals(8, restored.hidden.size)

        // Disabling ad filter shows everything
        val disabled = AdFileFilterEngine.filter(files, enabled = false)
        assertEquals(files.size, disabled.visible.size)
        assertTrue(disabled.hidden.isEmpty())
    }

    @Test
    fun shortVideoNotFilteredWhenNoLargeMainVideoExists() {
        val files = listOf(
            f(0, "clip1.mp4", sizeMb = 20.0),
            f(1, "clip2.mp4", sizeMb = 35.0),
        )
        val result = AdFileFilterEngine.filter(files, enabled = true)
        assertEquals(2, result.visible.size)
        assertTrue(result.hidden.isEmpty())
    }
}
