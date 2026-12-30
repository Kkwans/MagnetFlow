package com.magnetflow.core.metadata

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.magnetflow.core.database.dao.TorrentMetadataCacheDao
import com.magnetflow.core.database.entity.TorrentMetadataCacheEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.MediaCategory
import com.magnetflow.core.model.TorrentFileEntry
import com.magnetflow.core.model.TorrentMetadata
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.network.HttpResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

private class FakeCacheDao : TorrentMetadataCacheDao {
    private val map = mutableMapOf<String, TorrentMetadataCacheEntity>()
    override suspend fun getByHash(infoHash: String): TorrentMetadataCacheEntity? = map[infoHash]
    override suspend fun upsert(entry: TorrentMetadataCacheEntity) {
        map[entry.infoHash] = entry
    }
    override suspend fun deleteExpired(cutoffMs: Long): Int = 0
}

private class FakePrefsStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    override val data: Flow<Preferences> = state
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val next = transform(state.value)
        state.value = next
        return next
    }
}

class MetadataOrchestratorTest {

    @Test
    fun tier0CacheHitSkipsRemoteAndTier2FallbackPopulatesCache() = runTest {
        val cacheDao = FakeCacheDao()
        val httpCalls = AtomicInteger(0)
        val bep9Calls = AtomicInteger(0)

        val fetcher = object : HttpFetcher {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                httpCalls.incrementAndGet()
                return HttpResponse(
                    200,
                    """{"name":"Demo Film","size":2048,"count":2,"file_type":"video","screenshots":[{"screenshot":"https://img.test/1.jpg"}]}""",
                    request.url,
                    30L,
                )
            }
        }
        val bep9 = object : TorrentMetadataFetcher {
            override suspend fun fetchViaBep9(infoHash: String, magnetUri: String, timeoutMs: Long): Result<TorrentMetadata> {
                bep9Calls.incrementAndGet()
                return Result.success(
                    TorrentMetadata(
                        infoHash = infoHash,
                        title = "Demo Film BEP9",
                        totalSizeBytes = 2048L,
                        fileCount = 1,
                        primaryType = MediaCategory.VIDEO,
                        files = listOf(TorrentFileEntry(0, "Demo.mkv", "Demo.mkv", 2048L)),
                        resolvedTier = 2,
                    ),
                )
            }
        }

        val orchestrator = MetadataOrchestrator(
            cacheDao = cacheDao,
            preferencesRepository = AppPreferencesRepository(FakePrefsStore()),
            whatsLinkProvider = WhatsLinkMetadataProvider(fetcher),
            customCloudProvider = CustomCloudMetadataProvider(fetcher),
            bep9Fetcher = bep9,
        )

        val hash = "abcdefabcdefabcdefabcdefabcdefabcdefabcd"
        val magnet = "magnet:?xt=urn:btih:$hash"

        // First call (preview only): hits Tier 1 WhatsLink
        val preview = orchestrator.resolve(hash, magnet, requireFileTree = false, nowMs = 1_000L).getOrThrow()
        assertEquals(1, preview.resolvedTier)
        assertEquals(1, httpCalls.get())
        assertEquals(0, bep9Calls.get())

        // Second call (preview only): hits Tier 0 cache, zero network
        val cachedPreview = orchestrator.resolve(hash, magnet, requireFileTree = false, nowMs = 2_000L).getOrThrow()
        assertEquals(0, cachedPreview.resolvedTier)
        assertEquals(1, httpCalls.get())
        assertEquals(0, bep9Calls.get())

        // Third call (requireFileTree = true): falls back to Tier 2 BEP-9 and merges screenshot
        val full = orchestrator.resolve(hash, magnet, requireFileTree = true, nowMs = 3_000L).getOrThrow()
        assertEquals(2, full.resolvedTier)
        assertEquals(1, bep9Calls.get())
        assertEquals(1, full.files.size)
        assertTrue(full.previewUrls.contains("https://img.test/1.jpg"))
    }
}
