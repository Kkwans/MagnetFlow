package com.magnetflow.core.search

import com.magnetflow.core.model.MagnetItem

enum class SearchSortMode(val label: String) {
    RELEVANCE("相关度"),
    DATE("最新"),
    SEEDERS("热度"),
    SIZE_DESC("体积大"),
    SIZE_ASC("体积小"),
    FILES_DESC("文件数"),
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
                        videoCount = existing.videoCount ?: item.videoCount,
                        imageCount = existing.imageCount ?: item.imageCount,
                        seeders = maxOf(existing.seeders, item.seeders),
                        leechers = maxOf(existing.leechers, item.leechers),
                        resolution = existing.resolution.ifBlank { item.resolution },
                        heat = existing.heat.ifBlank { item.heat },
                        primaryType = existing.primaryType ?: item.primaryType,
                        previewUrls = if (existing.previewUrls.isNotEmpty()) existing.previewUrls else item.previewUrls,
                    )
                }
            }
        }

        val list = merged.values.toList()
        return sortList(list, sortMode)
    }

    fun sortList(list: List<MagnetItem>, sortMode: SearchSortMode): List<MagnetItem> = when (sortMode) {
        SearchSortMode.RELEVANCE -> list.sortedWith(
            compareByDescending<MagnetItem> { it.sourceIds.size }
                .thenByDescending { it.seeders }
                .thenByDescending { it.sizeBytes }
                .thenByDescending { InfoHashNormalizer.parseDateEpochMs(it.dateText) },
        )
        SearchSortMode.DATE -> list.sortedWith(
            compareByDescending<MagnetItem> { InfoHashNormalizer.parseDateEpochMs(it.dateText) }
                .thenByDescending { it.seeders },
        )
        SearchSortMode.SEEDERS -> list.sortedWith(
            compareByDescending<MagnetItem> { it.seeders }
                .thenByDescending { it.sourceIds.size }
                .thenByDescending { it.sizeBytes },
        )
        SearchSortMode.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
        SearchSortMode.SIZE_ASC -> list.sortedWith(
            compareBy<MagnetItem> { if (it.sizeBytes > 0L) it.sizeBytes else Long.MAX_VALUE },
        )
        SearchSortMode.FILES_DESC -> list.sortedWith(
            compareByDescending<MagnetItem> { it.fileCount ?: -1 }
                .thenByDescending { it.sizeBytes },
        )
    }
}
