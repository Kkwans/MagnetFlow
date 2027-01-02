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

    private val TOKEN_SPLIT_REGEX = Regex("[\\s\\-_./+]+")
    private val COMPACT_STRIP_REGEX = Regex("[\\s\\-_]+")

    fun dedupKey(item: MagnetItem): String = when {
        item.infoHash.isNotBlank() -> item.infoHash.lowercase()
        !item.detailUrl.isNullOrBlank() -> "detail:${item.detailUrl}"
        else -> "title:${item.title}:${item.sizeText}"
    }

    fun relevanceScore(title: String, query: String): Int {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return 0
        val t = title.lowercase()
        var score = 0
        if (t.contains(q)) {
            score += 100
        } else {
            val compactQ = q.replace(COMPACT_STRIP_REGEX, "")
            if (compactQ.length >= 3 && t.replace(COMPACT_STRIP_REGEX, "").contains(compactQ)) {
                score += 80
            }
        }
        val tokens = q.split(TOKEN_SPLIT_REGEX).filter { it.isNotBlank() }
        if (tokens.isNotEmpty()) {
            val matched = tokens.count { t.contains(it) }
            score += (matched * 60) / tokens.size
            if (matched == tokens.size) score += 20
        }
        return score
    }

    fun mergeAndSort(
        itemsBySource: Map<String, List<MagnetItem>>,
        sortMode: SearchSortMode = SearchSortMode.RELEVANCE,
        query: String = "",
    ): List<MagnetItem> {
        val merged = LinkedHashMap<String, MagnetItem>()

        for ((_, list) in itemsBySource) {
            for (item in list) {
                val key = dedupKey(item)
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
        return sortList(list, sortMode, query)
    }

    fun sortList(
        list: List<MagnetItem>,
        sortMode: SearchSortMode,
        query: String = "",
    ): List<MagnetItem> = when (sortMode) {
        SearchSortMode.RELEVANCE -> list.sortedWith(
            compareByDescending<MagnetItem> { relevanceScore(it.title, query) }
                .thenByDescending { it.sourceIds.size }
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
