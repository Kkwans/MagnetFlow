package com.magnetflow.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.CollectionEntity
import com.magnetflow.core.database.entity.DownloadTaskEntity
import com.magnetflow.core.database.entity.PlaybackHistoryEntity
import com.magnetflow.core.database.entity.TorrentMetadataCacheEntity
import com.magnetflow.core.model.DownloadStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MagnetFlowDatabaseTest {

    private lateinit var db: MagnetFlowDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MagnetFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun downloadTaskLifecyclePauseResumeAndBatch() = runTest {
        val dao = db.downloadTaskDao()
        val t1 = DownloadTaskEntity(
            id = "task_1",
            infoHash = "0123456789abcdef0123456789abcdef01234567",
            magnetUri = "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567",
            title = "Interstellar 4K HDR",
            selectedFileIndicesJson = "[0,1]",
            primaryFileIndex = 0,
            saveDir = "/Download/MagnetFlow",
            downloadedBytes = 100L,
            totalBytes = 1000L,
            status = DownloadStatus.DOWNLOADING.name,
            createdAt = 100L,
            updatedAt = 100L,
        )
        val t2 = t1.copy(id = "task_2", infoHash = "abcdefabcdefabcdefabcdefabcdefabcdefabcd", createdAt = 200L)
        dao.upsert(t1)
        dao.upsert(t2)

        dao.updateStatus("task_1", DownloadStatus.PAUSED.name, updatedAt = 300L)
        assertEquals(DownloadStatus.PAUSED.name, dao.getById("task_1")?.status)

        dao.pauseAllActive(updatedAt = 400L)
        assertEquals(DownloadStatus.PAUSED.name, dao.getById("task_2")?.status)

        dao.resumeAllPaused(updatedAt = 500L)
        assertEquals(DownloadStatus.DOWNLOADING.name, dao.getById("task_1")?.status)
        assertEquals(DownloadStatus.DOWNLOADING.name, dao.getById("task_2")?.status)

        dao.updateProgress("task_1", downloadedBytes = 750L, totalBytes = 1000L, updatedAt = 600L)
        assertEquals(750L, dao.getById("task_1")?.downloadedBytes)

        dao.deleteById("task_1")
        assertNull(dao.getById("task_1"))
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun playbackHistoryTracksLatestResume() = runTest {
        val dao = db.playbackHistoryDao()
        dao.upsert(
            PlaybackHistoryEntity(
                infoHash = "hash_a",
                fileIndex = 0,
                fileName = "ep01.mkv",
                positionMs = 12_000L,
                durationMs = 60_000L,
                lastPlayedAt = 1000L,
            ),
        )
        dao.upsert(
            PlaybackHistoryEntity(
                infoHash = "hash_b",
                fileIndex = 1,
                fileName = "ep02.mkv",
                positionMs = 30_000L,
                durationMs = 90_000L,
                lastPlayedAt = 2000L,
            ),
        )
        assertEquals("hash_b", dao.observeLatest().first()?.infoHash)
        assertEquals(2, dao.observeRecent().first().size)
    }

    @Test
    fun collectionDeleteSetsBookmarkCollectionIdNull() = runTest {
        db.collectionDao().upsert(CollectionEntity(id = "col_1", name = "Sci-Fi", icon = "film", sortOrder = 0))
        db.bookmarkDao().upsert(
            BookmarkEntity(
                infoHash = "hash_1",
                collectionId = "col_1",
                title = "Dune 2",
                magnetUri = "magnet:?xt=urn:btih:hash_1",
                sizeBytes = 5000L,
                sourceName = "磁力猫",
                createdAt = 1000L,
            ),
        )
        assertEquals("col_1", db.bookmarkDao().getByHash("hash_1")?.collectionId)
        db.collectionDao().deleteById("col_1")
        val bookmark = db.bookmarkDao().getByHash("hash_1")
        assertNotNull(bookmark)
        assertNull(bookmark?.collectionId)
    }

    @Test
    fun metadataCacheEvictsExpiredEntries() = runTest {
        val dao = db.torrentMetadataCacheDao()
        dao.upsert(
            TorrentMetadataCacheEntity(
                infoHash = "old_hash",
                title = "Old",
                totalSizeBytes = 100L,
                fileCount = 1,
                primaryType = "VIDEO",
                fileTreeJson = "[]",
                previewUrlsJson = "[]",
                spriteTimestampsJson = "[]",
                resolvedTier = 1,
                cachedAt = 100L,
            ),
        )
        dao.upsert(
            TorrentMetadataCacheEntity(
                infoHash = "new_hash",
                title = "New",
                totalSizeBytes = 200L,
                fileCount = 2,
                primaryType = "IMAGE",
                fileTreeJson = "[]",
                previewUrlsJson = "[]",
                spriteTimestampsJson = "[]",
                resolvedTier = 2,
                cachedAt = 1000L,
            ),
        )
        val removed = dao.deleteExpired(cutoffMs = 500L)
        assertEquals(1, removed)
        assertNull(dao.getByHash("old_hash"))
        assertNotNull(dao.getByHash("new_hash"))
    }

    @Test
    fun searchHistoryIncrementsCountAndClears() = runTest {
        val dao = db.searchHistoryDao()
        dao.recordSearch("Interstellar", nowMs = 100L)
        dao.recordSearch("Interstellar", nowMs = 200L)
        val entry = dao.getByKeyword("Interstellar")
        assertEquals(2, entry?.count)
        assertEquals(200L, entry?.lastSearchedAt)
        dao.clearAll()
        assertEquals(0, dao.observeRecent().first().size)
    }
}
