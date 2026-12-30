package com.magnetflow.app.navigation

import com.magnetflow.core.model.SourceAccessRegion
import com.magnetflow.core.model.SourcesBundleV2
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

        val search = SearchResultsRoute.create("Interstellar 4K")
        assertEquals(search, json.decodeFromString<SearchResultsRoute>(json.encodeToString(search)))
        assertEquals("Interstellar 4K", search.decodeQuery())

        val detail = MagnetDetailRoute(infoHash = "0123456789abcdef0123456789abcdef01234567")
        assertEquals(detail, json.decodeFromString<MagnetDetailRoute>(json.encodeToString(detail)))

        val player = VideoPlayerRoute(infoHash = "abcd", fileIndex = 3)
        assertEquals(player, json.decodeFromString<VideoPlayerRoute>(json.encodeToString(player)))

        val viewer = ImageViewerRoute(infoHash = "abcd", startIndex = 5)
        assertEquals(viewer, json.decodeFromString<ImageViewerRoute>(json.encodeToString(viewer)))
    }

    @Test
    fun bundledSourcesAssetExistsAndIsValid() {
        val asset = File("src/main/assets/sources_v2.json")
        assertTrue("sources_v2.json must exist at ${asset.absolutePath}", asset.exists())
        val content = asset.readText(Charsets.UTF_8)
        val payload = json.decodeFromString<SourcesBundleV2>(content)
        assertEquals("2.0.0", payload.schemaVersion)
        assertEquals(45, payload.sources.size)
        assertEquals(32, payload.sources.count { it.accessRegion == SourceAccessRegion.CN_DIRECT })
        assertEquals(13, payload.sources.count { it.accessRegion == SourceAccessRegion.PROXY_REQUIRED })
        assertTrue(payload.sources.all { it.request.searchUrlTemplate.contains("[keyword]") })
    }
}
