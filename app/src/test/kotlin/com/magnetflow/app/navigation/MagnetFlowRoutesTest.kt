package com.magnetflow.app.navigation

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MagnetFlowRoutesTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun allParameterizedRoutesRoundTrip() {
        val lib = LibraryRoute(initialTab = 2)
        assertEquals(lib, json.decodeFromString<LibraryRoute>(json.encodeToString(lib)))
        assertEquals(0, LibraryRoute().initialTab)

        val search = SearchResultsRoute(query = "Interstellar 4K")
        assertEquals(search, json.decodeFromString<SearchResultsRoute>(json.encodeToString(search)))

        val detail = MagnetDetailRoute(infoHash = "0123456789abcdef0123456789abcdef01234567", magnetUri = "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567")
        assertEquals(detail, json.decodeFromString<MagnetDetailRoute>(json.encodeToString(detail)))

        val player = VideoPlayerRoute(infoHash = "abcd", fileIndex = 3)
        assertEquals(player, json.decodeFromString<VideoPlayerRoute>(json.encodeToString(player)))

        val viewer = ImageViewerRoute(infoHash = "abcd", startIndex = 5)
        assertEquals(viewer, json.decodeFromString<ImageViewerRoute>(json.encodeToString(viewer)))
    }

    @Test
    fun bundledSourcesAssetExistsAndIsNonEmpty() {
        val asset = File("src/main/assets/sources_v2.json")
        assertTrue("sources_v2.json must exist at ${asset.absolutePath}", asset.exists())
        val content = asset.readText(Charsets.UTF_8)
        assertTrue(content.contains("\"schemaVersion\": \"2.0.0\""))
        assertTrue(content.contains("\"totalSources\": 26"))
    }
}
