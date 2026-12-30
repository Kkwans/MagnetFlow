package com.magnetflow.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.CollectionDao
import com.magnetflow.core.database.dao.DownloadTaskDao
import com.magnetflow.core.database.dao.PlaybackHistoryDao
import com.magnetflow.core.database.dao.SearchHistoryDao
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.dao.TorrentMetadataCacheDao
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.CollectionEntity
import com.magnetflow.core.database.entity.DownloadTaskEntity
import com.magnetflow.core.database.entity.PlaybackHistoryEntity
import com.magnetflow.core.database.entity.SearchHistoryEntity
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.database.entity.TorrentMetadataCacheEntity

@Database(
    entities = [
        SearchSourceEntity::class,
        TorrentMetadataCacheEntity::class,
        CollectionEntity::class,
        BookmarkEntity::class,
        PlaybackHistoryEntity::class,
        SearchHistoryEntity::class,
        DownloadTaskEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class MagnetFlowDatabase : RoomDatabase() {
    abstract fun searchSourceDao(): SearchSourceDao
    abstract fun torrentMetadataCacheDao(): TorrentMetadataCacheDao
    abstract fun collectionDao(): CollectionDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun downloadTaskDao(): DownloadTaskDao

    companion object {
        const val DATABASE_NAME = "magnetflow.db"
    }
}
