package com.magnetflow.core.database.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.magnetflow.core.database.MagnetFlowDatabase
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.magnetFlowDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "magnetflow_preferences",
)

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE search_sources ADD COLUMN accessRegion TEXT NOT NULL DEFAULT 'CN_DIRECT'")
        }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE search_sources ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `source_search_logs` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`sourceId` TEXT NOT NULL, " +
                    "`sourceName` TEXT NOT NULL, " +
                    "`query` TEXT NOT NULL, " +
                    "`status` TEXT NOT NULL, " +
                    "`resultCount` INTEGER NOT NULL, " +
                    "`latencyMs` INTEGER NOT NULL, " +
                    "`timestamp` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_source_search_logs_sourceId_timestamp` " +
                    "ON `source_search_logs` (`sourceId`, `timestamp`)",
            )
        }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `vfs_nodes` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`parentId` INTEGER, " +
                    "`name` TEXT NOT NULL, " +
                    "`isFolder` INTEGER NOT NULL, " +
                    "`infoHash` TEXT NOT NULL, " +
                    "`magnetUri` TEXT NOT NULL, " +
                    "`fileIndex` INTEGER NOT NULL, " +
                    "`filePath` TEXT NOT NULL, " +
                    "`sizeBytes` INTEGER NOT NULL, " +
                    "`mediaCategory` TEXT NOT NULL, " +
                    "`thumbnailUrl` TEXT, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_vfs_nodes_parentId_isFolder_name` " +
                    "ON `vfs_nodes` (`parentId`, `isFolder`, `name`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_vfs_nodes_infoHash` " +
                    "ON `vfs_nodes` (`infoHash`)",
            )
            val now = System.currentTimeMillis()
            listOf("4K 影视", "动画剧集", "摄影图集").forEach { folderName ->
                db.execSQL(
                    "INSERT INTO `vfs_nodes` (`parentId`, `name`, `isFolder`, `infoHash`, `magnetUri`, `fileIndex`, `filePath`, `sizeBytes`, `mediaCategory`, `thumbnailUrl`, `createdAt`, `updatedAt`) " +
                        "VALUES (NULL, '$folderName', 1, '', '', -1, '', 0, 'FOLDER', NULL, $now, $now)",
                )
            }
        }
    }

    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE bookmarks ADD COLUMN tagsJson TEXT NOT NULL DEFAULT '[]'")
            db.execSQL("ALTER TABLE bookmarks ADD COLUMN videoCount INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE bookmarks ADD COLUMN imageCount INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE bookmarks ADD COLUMN fileCount INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE bookmarks ADD COLUMN resolution TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `favorite_tags` (" +
                    "`name` TEXT NOT NULL PRIMARY KEY, " +
                    "`sortOrder` INTEGER NOT NULL DEFAULT 0, " +
                    "`createdAt` INTEGER NOT NULL DEFAULT 0)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `browse_history` (" +
                    "`infoHash` TEXT NOT NULL PRIMARY KEY, " +
                    "`title` TEXT NOT NULL, " +
                    "`magnetUri` TEXT NOT NULL, " +
                    "`sizeBytes` INTEGER NOT NULL DEFAULT 0, " +
                    "`sizeText` TEXT NOT NULL DEFAULT '', " +
                    "`sourceName` TEXT NOT NULL DEFAULT '', " +
                    "`coverUrl` TEXT, " +
                    "`previewUrlsJson` TEXT NOT NULL DEFAULT '[]', " +
                    "`fileCount` INTEGER NOT NULL DEFAULT 0, " +
                    "`videoCount` INTEGER NOT NULL DEFAULT 0, " +
                    "`imageCount` INTEGER NOT NULL DEFAULT 0, " +
                    "`resolution` TEXT NOT NULL DEFAULT '', " +
                    "`viewedAt` INTEGER NOT NULL)",
            )
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MagnetFlowDatabase =
        Room.databaseBuilder(
            context,
            MagnetFlowDatabase::class.java,
            MagnetFlowDatabase.DATABASE_NAME,
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .addCallback(
                object : androidx.room.RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        val now = System.currentTimeMillis()
                        listOf("4K 影视", "动画剧集", "摄影图集").forEach { folderName ->
                            db.execSQL(
                                "INSERT INTO `vfs_nodes` (`parentId`, `name`, `isFolder`, `infoHash`, `magnetUri`, `fileIndex`, `filePath`, `sizeBytes`, `mediaCategory`, `thumbnailUrl`, `createdAt`, `updatedAt`) " +
                                    "VALUES (NULL, '$folderName', 1, '', '', -1, '', 0, 'FOLDER', NULL, $now, $now)",
                            )
                        }
                    }
                },
            )
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()

    @Provides
    fun provideSearchSourceDao(db: MagnetFlowDatabase): SearchSourceDao = db.searchSourceDao()

    @Provides
    fun provideSourceSearchLogDao(db: MagnetFlowDatabase): SourceSearchLogDao = db.sourceSearchLogDao()

    @Provides
    fun provideTorrentMetadataCacheDao(db: MagnetFlowDatabase): TorrentMetadataCacheDao =
        db.torrentMetadataCacheDao()

    @Provides
    fun provideCollectionDao(db: MagnetFlowDatabase): CollectionDao = db.collectionDao()

    @Provides
    fun provideBookmarkDao(db: MagnetFlowDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    fun provideFavoriteTagDao(db: MagnetFlowDatabase): FavoriteTagDao = db.favoriteTagDao()

    @Provides
    fun provideBrowseHistoryDao(db: MagnetFlowDatabase): BrowseHistoryDao = db.browseHistoryDao()

    @Provides
    fun providePlaybackHistoryDao(db: MagnetFlowDatabase): PlaybackHistoryDao =
        db.playbackHistoryDao()

    @Provides
    fun provideSearchHistoryDao(db: MagnetFlowDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    fun provideDownloadTaskDao(db: MagnetFlowDatabase): DownloadTaskDao = db.downloadTaskDao()

    @Provides
    fun provideVfsNodeDao(db: MagnetFlowDatabase): VfsNodeDao = db.vfsNodeDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.magnetFlowDataStore
}
