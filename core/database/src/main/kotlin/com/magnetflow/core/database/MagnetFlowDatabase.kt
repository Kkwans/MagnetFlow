package com.magnetflow.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.BrowseHistoryDao
import com.magnetflow.core.database.dao.CollectionDao
import com.magnetflow.core.database.dao.DownloadTaskDao
import com.magnetflow.core.database.dao.FavoriteTagDao
import com.magnetflow.core.database.dao.PlaybackHistoryDao
import com.magnetflow.core.database.dao.SearchHistoryDao
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.dao.SourceSearchLogDao
import com.magnetflow.core.database.dao.TorrentMetadataCacheDao
import com.magnetflow.core.database.dao.VfsNodeDao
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
import com.magnetflow.core.database.entity.VfsNodeEntity

@Database(
    entities = [
        SearchSourceEntity::class,
        SourceSearchLogEntity::class,
        TorrentMetadataCacheEntity::class,
        CollectionEntity::class,
        BookmarkEntity::class,
        FavoriteTagEntity::class,
        BrowseHistoryEntity::class,
        PlaybackHistoryEntity::class,
        SearchHistoryEntity::class,
        DownloadTaskEntity::class,
        VfsNodeEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class MagnetFlowDatabase : RoomDatabase() {
    abstract fun searchSourceDao(): SearchSourceDao
    abstract fun sourceSearchLogDao(): SourceSearchLogDao
    abstract fun torrentMetadataCacheDao(): TorrentMetadataCacheDao
    abstract fun collectionDao(): CollectionDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun favoriteTagDao(): FavoriteTagDao
    abstract fun browseHistoryDao(): BrowseHistoryDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun downloadTaskDao(): DownloadTaskDao
    abstract fun vfsNodeDao(): VfsNodeDao

    companion object {
        const val DATABASE_NAME = "magnetflow.db"
    }
}
