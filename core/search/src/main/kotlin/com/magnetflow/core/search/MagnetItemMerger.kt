package com.magnetflow.core.search

import com.magnetflow.core.model.MagnetItem

enum class SearchSortMode {
    RELEVANCE,
    SIZE,
    DATE,
}

object MagnetItemMerger {

    fun mergeAndSort(
        itemsBySource: Map<String, List<MagnetItem>>,
        sortMode: SearchSortMode = SearchSortMode.RELEVANCE,
    ): List<MagnetItem> {
        val merged = LinkedHashMap<String, MagnetItem>()

        for ((_, list) in itemsBySource) {
            for (item in list) {
                val key = when {
                    item.infoHash.isNotBlank() -> item.infoHash.lowercase()
                    !item.detailUrl.isNullOrBlank() -> "detail:${item.detailUrl}"
                    else -> "title:${item.title}:${item.sizeText}"
                }
                val existing = merged[key]
                if (existing == null) {
                    merged[key] = item
                } else {
                    val combinedIds = (existing.sourceIds + item.sourceIds).distinct()
                    val combinedNames = (existing.sourceNames + item.sourceNames).distinct()
                    merged[key] = existing.copy(
                        title = if (item.title.length > existing.title.length) item.title else existing.title,
                        magnetUri = existing.magnetUri.ifBlank { item.magnetUri },
                        sizeBytes = if (existing.sizeBytes > 0L) existing.sizeBytes else item.sizeBytes,
                        sizeText = existing.sizeText.ifBlank { item.sizeText },
                        dateText = existing.dateText.ifBlank { item.dateText },
                        sourceIds = combinedIds,
                        sourceNames = combinedNames,
                        detailUrl = existing.detailUrl ?: item.detailUrl,
                        fileCount = existing.fileCount ?: item.fileCount,
                        primaryType = existing.primaryType ?: item.primaryType,
                        previewUrls = if (existing.previewUrls.isNotEmpty()) existing.previewUrls else item.previewUrls,
                    )
                }
            }
        }

        val list = merged.values.toList()
        return when (sortMode) {
            SearchSortMode.RELEVANCE -> list.sortedWith(
                compareByDescending<MagnetItem> { it.sourceIds.size }
                    .thenByDescending { it.sizeBytes }
                    .thenByDescending { it.dateText },
            )
            SearchSortMode.SIZE -> list.sortedByDescending { it.sizeBytes }
            SearchSortMode.DATE -> list.sortedByDescending { it.dateText }
        }
    }
}
