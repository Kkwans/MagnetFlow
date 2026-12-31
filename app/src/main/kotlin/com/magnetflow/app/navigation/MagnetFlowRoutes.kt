package com.magnetflow.app.navigation

import kotlinx.serialization.Serializable
import java.nio.charset.StandardCharsets
import java.util.Base64

@Serializable
data object HomeRoute

@Serializable
data class LibraryRoute(val initialTab: Int = 0)

@Serializable
data object SourcesRoute

@Serializable
data class SourceDetailRoute(val sourceId: String)

@Serializable
data class SourceVerifyRoute(val sourceId: String)

@Serializable
data object SettingsRoute

@Serializable
data class SettingsSubRoute(val section: String)

@Serializable
data object SearchEntryRoute

@Serializable
data class SearchResultsRoute(val encodedQuery: String) {
    fun decodeQuery(): String = runCatching {
        String(
            Base64.getUrlDecoder().decode(encodedQuery),
            StandardCharsets.UTF_8,
        )
    }.getOrDefault(encodedQuery)

    companion object {
        fun create(query: String): SearchResultsRoute {
            val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(
                query.toByteArray(StandardCharsets.UTF_8),
            )
            return SearchResultsRoute(encodedQuery = encoded)
        }
    }
}

@Serializable
data class MagnetDetailRoute(val infoHash: String)

@Serializable
data class VideoPlayerRoute(val infoHash: String, val fileIndex: Int = 0)

@Serializable
data class ImageViewerRoute(val infoHash: String, val startIndex: Int = 0)
