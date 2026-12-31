package com.magnetflow.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.BrowseHistoryEntity
import com.magnetflow.core.database.entity.CollectionEntity
import com.magnetflow.core.database.entity.DownloadTaskEntity
import com.magnetflow.core.database.entity.FavoriteTagEntity
import com.magnetflow.core.database.entity.PlaybackHistoryEntity
import com.magnetflow.core.database.entity.SearchHistoryEntity
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.database.entity.SourceSearchLogEntity
import com.magnetflow.core.database.entity.TorrentMetadataCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchSourceDao {
    @Query("SELECT * FROM search_sources ORDER BY sortOrder ASC, priority DESC, name ASC")
    fun observeAll(): Flow<List<SearchSourceEntity>>

    @Query("SELECT * FROM search_sources ORDER BY sortOrder ASC, priority DESC, name ASC")
    suspend fun getAll(): List<SearchSourceEntity>

    @Query("SELECT * FROM search_sources WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SearchSourceEntity?

    @Query("SELECT * FROM search_sources WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<SearchSourceEntity?>

    @Query("SELECT COUNT(*) FROM search_sources")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(sources: List<SearchSourceEntity>): List<Long>

    @Upsert
    suspend fun upsertAll(sources: List<SearchSourceEntity>)

    @Query("DELETE FROM search_sources WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE search_sources SET enabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE search_sources SET enabled = :enabled, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun setEnabledByIds(ids: List<String>, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE search_sources SET enabled = :enabled, updatedAt = :updatedAt WHERE accessRegion = :region")
    suspend fun setEnabledByRegion(region: String, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE search_sources SET enabled = :enabled, updatedAt = :updatedAt")
    suspend fun setAllEnabled(enabled: Boolean, updatedAt: Long)

    @Query("UPDATE search_sources SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: String, sortOrder: Int)

    @Transaction
    suspend fun updateSortOrders(orderedIds: List<String>) {
        orderedIds.forEachIndexed { index, id ->
            updateSortOrder(id, index)
        }
    }

    @Query("UPDATE search_sources SET latencyMs = :latencyMs, status = :status, activeMirror = :activeMirror, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateHealth(
        id: String,
        latencyMs: Long?,
        status: String,
        activeMirror: String,
        updatedAt: Long,
    )
}

@Dao
interface SourceSearchLogDao {
    @Query("SELECT * FROM source_search_logs WHERE sourceId = :sourceId ORDER BY timestamp DESC LIMIT :limit")
    fun observeBySource(sourceId: String, limit: Int = 20): Flow<List<SourceSearchLogEntity>>

    @Insert
    suspend fun insert(log: SourceSearchLogEntity)

    @Query(
        "DELETE FROM source_search_logs WHERE sourceId = :sourceId AND id NOT IN " +
            "(SELECT id FROM source_search_logs WHERE sourceId = :sourceId ORDER BY timestamp DESC LIMIT :keep)",
    )
    suspend fun pruneToLatest(sourceId: String, keep: Int = 20)

    @Query("DELETE FROM source_search_logs WHERE sourceId = :sourceId")
    suspend fun clearForSource(sourceId: String)

    @Transaction
    suspend fun recordLog(log: SourceSearchLogEntity, keep: Int = 20) {
        insert(log)
        pruneToLatest(log.sourceId, keep)
    }
}

@Dao
interface TorrentMetadataCacheDao {
    @Query("SELECT * FROM torrent_metadata_cache WHERE infoHash = :infoHash LIMIT 1")
    suspend fun getByHash(infoHash: String): TorrentMetadataCacheEntity?

    @Upsert
    suspend fun upsert(entry: TorrentMetadataCacheEntity)

    @Query("DELETE FROM torrent_metadata_cache WHERE cachedAt < :cutoffMs")
    suspend fun deleteExpired(cutoffMs: Long): Int
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CollectionEntity>>

    @Upsert
    suspend fun upsert(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    suspend fun getAllSync(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE collectionId = :collectionId ORDER BY createdAt DESC")
    fun observeByCollection(collectionId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE infoHash = :infoHash LIMIT 1")
    suspend fun getByHash(infoHash: String): BookmarkEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE infoHash = :infoHash)")
    fun isBookmarked(infoHash: String): Flow<Boolean>

    @Upsert
    suspend fun upsert(bookmark: BookmarkEntity)

    @Query("UPDATE bookmarks SET tagsJson = :tagsJson WHERE infoHash = :infoHash")
    suspend fun updateTags(infoHash: String, tagsJson: String)

    @Query("DELETE FROM bookmarks WHERE infoHash = :infoHash")
    suspend fun deleteByHash(infoHash: String)
}

@Dao
interface FavoriteTagDao {
    @Query("SELECT * FROM favorite_tags ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<FavoriteTagEntity>>

    @Query("SELECT * FROM favorite_tags ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllSync(): List<FavoriteTagEntity>

    @Upsert
    suspend fun upsert(tag: FavoriteTagEntity)

    @Query("DELETE FROM favorite_tags WHERE name = :name")
    suspend fun deleteByName(name: String)
}

@Dao
interface BrowseHistoryDao {
    @Query("SELECT * FROM browse_history ORDER BY viewedAt DESC")
    fun observeAll(): Flow<List<BrowseHistoryEntity>>

    @Query("SELECT * FROM browse_history ORDER BY viewedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 6): Flow<List<BrowseHistoryEntity>>

    @Query("SELECT * FROM browse_history WHERE infoHash = :infoHash LIMIT 1")
    suspend fun getByHash(infoHash: String): BrowseHistoryEntity?

    @Upsert
    suspend fun upsert(entry: BrowseHistoryEntity)

    @Query("DELETE FROM browse_history WHERE infoHash IN (:hashes)")
    suspend fun deleteByHashes(hashes: List<String>)

    @Query("DELETE FROM browse_history WHERE infoHash = :infoHash")
    suspend fun deleteByHash(infoHash: String)

    @Query("DELETE FROM browse_history")
    suspend fun clearAll()
}

@Dao
interface PlaybackHistoryDao {
    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC LIMIT 1")
    fun observeLatest(): Flow<PlaybackHistoryEntity?>

    @Query("SELECT * FROM playback_history WHERE infoHash = :infoHash LIMIT 1")
    suspend fun getByHash(infoHash: String): PlaybackHistoryEntity?

    @Upsert
    suspend fun upsert(entry: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history WHERE infoHash = :infoHash")
    suspend fun deleteByHash(infoHash: String)

    @Query("DELETE FROM playback_history")
    suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY lastSearchedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<SearchHistoryEntity>>

    @Query("SELECT * FROM search_history WHERE keyword = :keyword LIMIT 1")
    suspend fun getByKeyword(keyword: String): SearchHistoryEntity?

    @Upsert
    suspend fun upsert(entry: SearchHistoryEntity)

    @Transaction
    suspend fun recordSearch(keyword: String, nowMs: Long) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        val existing = getByKeyword(trimmed)
        if (existing == null) {
            upsert(SearchHistoryEntity(keyword = trimmed, count = 1, lastSearchedAt = nowMs))
        } else {
            upsert(existing.copy(count = existing.count + 1, lastSearchedAt = nowMs))
        }
    }

    @Query("DELETE FROM search_history WHERE keyword = :keyword")
    suspend fun deleteKeyword(keyword: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface DownloadTaskDao {
    @Query("SELECT * FROM download_tasks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadTaskEntity?

    @Upsert
    suspend fun upsert(task: DownloadTaskEntity)

    @Query("UPDATE download_tasks SET downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProgress(id: String, downloadedBytes: Long, totalBytes: Long, updatedAt: Long)

    @Query("UPDATE download_tasks SET status = :status, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, errorMessage: String? = null, updatedAt: Long)

    @Query("UPDATE download_tasks SET status = 'PAUSED', updatedAt = :updatedAt WHERE status = 'DOWNLOADING'")
    suspend fun pauseAllActive(updatedAt: Long): Int

    @Query("UPDATE download_tasks SET status = 'DOWNLOADING', errorMessage = NULL, updatedAt = :updatedAt WHERE status = 'PAUSED'")
    suspend fun resumeAllPaused(updatedAt: Long): Int

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteById(id: String)
}
