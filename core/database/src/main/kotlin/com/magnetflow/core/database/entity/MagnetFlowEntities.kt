package com.magnetflow.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "search_sources")
data class SearchSourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val enabled: Boolean,
    val priority: Int,
    val sortOrder: Int = 0,
    val tagsJson: String,
    val ruleJson: String,
    val activeMirror: String,
    val latencyMs: Long? = null,
    val status: String,
    val accessRegion: String = "CN_DIRECT",
    val subscriptionUrl: String? = null,
    val updatedAt: Long,
)

@Entity(
    tableName = "source_search_logs",
    indices = [Index(value = ["sourceId", "timestamp"])],
)
data class SourceSearchLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val sourceName: String,
    val query: String,
    val status: String,
    val resultCount: Int,
    val latencyMs: Long,
    val timestamp: Long,
)

@Entity(tableName = "torrent_metadata_cache")
data class TorrentMetadataCacheEntity(
    @PrimaryKey val infoHash: String,
    val title: String,
    val totalSizeBytes: Long,
    val fileCount: Int,
    val primaryType: String,
    val fileTreeJson: String,
    val previewUrlsJson: String,
    val spriteWebpPath: String? = null,
    val spriteTimestampsJson: String,
    val resolvedTier: Int,
    val cachedAt: Long,
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val sortOrder: Int,
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["collectionId"])],
)
data class BookmarkEntity(
    @PrimaryKey val infoHash: String,
    val collectionId: String? = null,
    val title: String,
    val magnetUri: String,
    val sizeBytes: Long,
    val sourceName: String,
    val coverUrl: String? = null,
    val note: String = "",
    val tagsJson: String = "[]",
    val videoCount: Int = 0,
    val imageCount: Int = 0,
    val fileCount: Int = 0,
    val resolution: String = "",
    val createdAt: Long,
)

@Entity(tableName = "favorite_tags")
data class FavoriteTagEntity(
    @PrimaryKey val name: String,
    val sortOrder: Int = 0,
    val createdAt: Long = 0L,
)

@Entity(tableName = "browse_history")
data class BrowseHistoryEntity(
    @PrimaryKey val infoHash: String,
    val title: String,
    val magnetUri: String,
    val sizeBytes: Long = 0L,
    val sizeText: String = "",
    val sourceName: String = "",
    val coverUrl: String? = null,
    val previewUrlsJson: String = "[]",
    val fileCount: Int = 0,
    val videoCount: Int = 0,
    val imageCount: Int = 0,
    val resolution: String = "",
    val viewedAt: Long,
)

@Entity(tableName = "playback_history")
data class PlaybackHistoryEntity(
    @PrimaryKey val infoHash: String,
    val fileIndex: Int,
    val fileName: String,
    val coverUrl: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long,
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val keyword: String,
    val count: Int,
    val lastSearchedAt: Long,
)

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey val id: String,
    val infoHash: String,
    val magnetUri: String,
    val title: String,
    val coverUrl: String? = null,
    val selectedFileIndicesJson: String,
    val primaryFileIndex: Int,
    val saveDir: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val status: String,
    val errorMessage: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
