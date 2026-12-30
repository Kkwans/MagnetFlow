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
import com.magnetflow.core.database.dao.CollectionDao
import com.magnetflow.core.database.dao.DownloadTaskDao
import com.magnetflow.core.database.dao.PlaybackHistoryDao
import com.magnetflow.core.database.dao.SearchHistoryDao
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.dao.TorrentMetadataCacheDao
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

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MagnetFlowDatabase =
        Room.databaseBuilder(
            context,
            MagnetFlowDatabase::class.java,
            MagnetFlowDatabase.DATABASE_NAME,
        )
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()

    @Provides
    fun provideSearchSourceDao(db: MagnetFlowDatabase): SearchSourceDao = db.searchSourceDao()

    @Provides
    fun provideTorrentMetadataCacheDao(db: MagnetFlowDatabase): TorrentMetadataCacheDao =
        db.torrentMetadataCacheDao()

    @Provides
    fun provideCollectionDao(db: MagnetFlowDatabase): CollectionDao = db.collectionDao()

    @Provides
    fun provideBookmarkDao(db: MagnetFlowDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    fun providePlaybackHistoryDao(db: MagnetFlowDatabase): PlaybackHistoryDao =
        db.playbackHistoryDao()

    @Provides
    fun provideSearchHistoryDao(db: MagnetFlowDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    fun provideDownloadTaskDao(db: MagnetFlowDatabase): DownloadTaskDao = db.downloadTaskDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.magnetFlowDataStore
}
