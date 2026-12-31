package com.magnetflow.core.model

import kotlinx.serialization.Serializable

@Serializable
data class MagnetItem(
    val infoHash: String,
    val title: String,
    val magnetUri: String,
    val sizeBytes: Long = 0L,
    val sizeText: String = "",
    val dateText: String = "",
    val sourceIds: List<String> = emptyList(),
    val sourceNames: List<String> = emptyList(),
    val detailUrl: String? = null,
    val fileCount: Int? = null,
    val videoCount: Int? = null,
    val imageCount: Int? = null,
    val seeders: Int = 0,
    val leechers: Int = 0,
    val resolution: String = "",
    val heat: String = "",
    val primaryType: MediaCategory? = null,
    val previewUrls: List<String> = emptyList(),
)

@Serializable
data class TorrentFileEntry(
    val index: Int,
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long? = null,
    val isFilteredAd: Boolean = false,
    val adReason: String? = null,
)

@Serializable
data class TorrentMetadata(
    val infoHash: String,
    val title: String,
    val totalSizeBytes: Long,
    val fileCount: Int,
    val primaryType: MediaCategory,
    val files: List<TorrentFileEntry> = emptyList(),
    val previewUrls: List<String> = emptyList(),
    val spriteWebpPath: String? = null,
    val spriteTimestampsMs: List<Long> = emptyList(),
    val resolvedTier: Int = 0,
    val cachedAt: Long = 0L,
)

@Serializable
data class DownloadTask(
    val id: String,
    val infoHash: String,
    val magnetUri: String,
    val title: String,
    val coverUrl: String? = null,
    val selectedFileIndices: List<Int> = emptyList(),
    val primaryFileIndex: Int = 0,
    val saveDir: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.DOWNLOADING,
    val errorMessage: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class PlaybackProgress(
    val infoHash: String,
    val fileIndex: Int,
    val fileName: String,
    val coverUrl: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
)

@Serializable
data class CollectionFolder(
    val id: String,
    val name: String,
    val icon: String = "folder",
    val sortOrder: Int = 0,
)

@Serializable
data class BookmarkItem(
    val infoHash: String,
    val collectionId: String? = null,
    val title: String,
    val magnetUri: String,
    val sizeBytes: Long = 0L,
    val sourceName: String = "",
    val coverUrl: String? = null,
    val note: String = "",
    val createdAt: Long = 0L,
)

@Serializable
data class SearchHistoryEntry(
    val keyword: String,
    val count: Int = 1,
    val lastSearchedAt: Long = 0L,
)
