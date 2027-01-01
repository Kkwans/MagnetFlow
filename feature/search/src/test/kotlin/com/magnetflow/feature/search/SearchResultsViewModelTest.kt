package com.magnetflow.feature.search

import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.dao.SourceSearchLogDao
import com.magnetflow.core.database.dao.TorrentMetadataCacheDao
import com.magnetflow.core.database.entity.BookmarkEntity
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.database.entity.SourceSearchLogEntity
import com.magnetflow.core.database.entity.TorrentMetadataCacheEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.metadata.CustomCloudMetadataProvider
import com.magnetflow.core.metadata.MetadataOrchestrator
import com.magnetflow.core.metadata.TorrentMetadataFetcher
import com.magnetflow.core.metadata.WhatsLinkMetadataProvider
import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.TorrentMetadata
import com.magnetflow.core.model.SourceListRuleV2
import com.magnetflow.core.model.SourceParserV2
import com.magnetflow.core.model.SourceRequestV2
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.network.HttpResponse
import com.magnetflow.core.search.CssRuleParser
import com.magnetflow.core.search.JsonRuleParser
import com.magnetflow.core.search.MultiSourceSearchEngine
import com.magnetflow.core.search.RuleParserFactory
import com.magnetflow.core.search.SearchSortMode
import com.magnetflow.core.search.TwoHopDetailResolver
import com.magnetflow.core.search.XPathRuleParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

private class FakeSourceDao(private val list: List<SearchSourceEntity>) : SearchSourceDao {
    override fun observeAll(): Flow<List<SearchSourceEntity>> = MutableStateFlow(list)
    override suspend fun getAll(): List<SearchSourceEntity> = list
    override suspend fun getById(id: String): SearchSourceEntity? = list.firstOrNull { it.id == id }
    override fun observeById(id: String): Flow<SearchSourceEntity?> = MutableStateFlow(list.firstOrNull { it.id == id })
    override suspend fun count(): Int = list.size
    override suspend fun insertAllIgnore(sources: List<SearchSourceEntity>): List<Long> = emptyList()
    override suspend fun upsertAll(sources: List<SearchSourceEntity>) = Unit
    override suspend fun deleteById(id: String) = Unit
    override suspend fun setEnabled(id: String, enabled: Boolean, updatedAt: Long) = Unit
    override suspend fun setEnabledByIds(ids: List<String>, enabled: Boolean, updatedAt: Long) = Unit
    override suspend fun setEnabledByRegion(region: String, enabled: Boolean, updatedAt: Long) = Unit
    override suspend fun setAllEnabled(enabled: Boolean, updatedAt: Long) = Unit
    override suspend fun updateSortOrder(id: String, sortOrder: Int) = Unit
    override suspend fun updateHealth(id: String, latencyMs: Long?, status: String, activeMirror: String, updatedAt: Long) = Unit
}

private class FakeSourceSearchLogDao : SourceSearchLogDao {
    private val logs = MutableStateFlow<List<SourceSearchLogEntity>>(emptyList())
    override fun observeBySource(sourceId: String, limit: Int): Flow<List<SourceSearchLogEntity>> = logs
    override suspend fun insert(log: SourceSearchLogEntity) {
        logs.value = listOf(log) + logs.value
    }
    override suspend fun pruneToLatest(sourceId: String, keep: Int) = Unit
    override suspend fun clearForSource(sourceId: String) {
        logs.value = logs.value.filterNot { it.sourceId == sourceId }
    }
}

private class FakeBookmarkDao : BookmarkDao {
    private val rows = MutableStateFlow<List<BookmarkEntity>>(emptyList())
    override fun observeAll(): Flow<List<BookmarkEntity>> = rows
    override suspend fun getAllSync(): List<BookmarkEntity> = rows.value
    override fun observeByCollection(collectionId: String): Flow<List<BookmarkEntity>> = flowOf(emptyList())
    override suspend fun getByHash(infoHash: String): BookmarkEntity? = rows.value.firstOrNull { it.infoHash == infoHash }
    override fun isBookmarked(infoHash: String): Flow<Boolean> = flowOf(false)
    override suspend fun upsert(bookmark: BookmarkEntity) {
        rows.value = rows.value.filterNot { it.infoHash == bookmark.infoHash } + bookmark
    }
    override suspend fun updateTags(infoHash: String, tagsJson: String) {
        rows.value = rows.value.map { if (it.infoHash == infoHash) it.copy(tagsJson = tagsJson) else it }
    }
    override suspend fun deleteByHash(infoHash: String) {
        rows.value = rows.value.filterNot { it.infoHash == infoHash }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SearchResultsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun switchingTabsSortAndViewNeverRefetchesNetwork() = runTest {
        val source = SearchSourceV2(
            id = "s1",
            name = "源一",
            request = SourceRequestV2(searchUrlTemplate = "https://s1.test/?q=[keyword]"),
            parser = SourceParserV2(
                engine = "css",
                list = SourceListRuleV2("div.r", "a.t", "span.s", "span.d", "a.t@href", "a.m@href"),
            ),
        )
        val sourceEntity = SearchSourceEntity(
            id = source.id,
            name = source.name,
            enabled = true,
            priority = 100,
            tagsJson = "[]",
            ruleJson = Json.encodeToString(source),
            activeMirror = "https://s1.test",
            status = "UNKNOWN",
            updatedAt = 0L,
        )
        val fetchCount = AtomicInteger(0)
        val fetcher = object : HttpFetcher {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                if (request.url.startsWith("https://s1.test")) fetchCount.incrementAndGet()
                return HttpResponse(
                    200,
                    """
                        <div class="r"><a class="t" href="/1">Small Item</a><span class="s">1 GB</span><span class="d">2024-01-01</span><a class="m" href="magnet:?xt=urn:btih:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa">m</a></div>
                        <div class="r"><a class="t" href="/2">Huge Item</a><span class="s">50 GB</span><span class="d">2024-02-01</span><a class="m" href="magnet:?xt=urn:btih:bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb">m</a></div>
                    """.trimIndent(),
                    request.url,
                    20L,
                )
            }
        }
        val factory = RuleParserFactory(XPathRuleParser(), CssRuleParser(), JsonRuleParser(), com.magnetflow.core.search.RssXmlRuleParser())
        val prefs = AppPreferencesRepository(FakeDataStore())
        val fakeCache = object : TorrentMetadataCacheDao {
            override suspend fun getByHash(infoHash: String): TorrentMetadataCacheEntity? = null
            override suspend fun upsert(entry: TorrentMetadataCacheEntity) = Unit
            override suspend fun deleteExpired(cutoffMs: Long): Int = 0
        }
        val fakeBep9 = object : TorrentMetadataFetcher {
            override suspend fun fetchViaBep9(infoHash: String, magnetUri: String, timeoutMs: Long): Result<TorrentMetadata> =
                Result.failure(NoSuchElementException("skip"))
        }
        val vm = SearchResultsViewModel(
            searchSourceDao = FakeSourceDao(listOf(sourceEntity)),
            sourceSearchLogDao = FakeSourceSearchLogDao(),
            bookmarkDao = FakeBookmarkDao(),
            preferencesRepository = prefs,
            searchEngine = MultiSourceSearchEngine(fetcher, factory),
            twoHopDetailResolver = TwoHopDetailResolver(fetcher, factory),
            metadataOrchestrator = MetadataOrchestrator(
                cacheDao = fakeCache,
                preferencesRepository = prefs,
                whatsLinkProvider = WhatsLinkMetadataProvider(fetcher),
                customCloudProvider = CustomCloudMetadataProvider(fetcher),
                bep9Fetcher = fakeBep9,
            ),
        )
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        vm.startSearchIfNeeded("item")
        advanceUntilIdle()
        assertEquals(1, fetchCount.get())
        assertEquals(2, vm.uiState.value.displayedItems.size)

        vm.selectSourceTab("s1")
        vm.selectSortMode(SearchSortMode.SIZE_DESC)
        vm.cycleResultLayout()
        vm.toggleNsfwBlur()
        advanceUntilIdle()

        assertEquals(1, fetchCount.get())
        assertEquals("Huge Item", vm.uiState.value.displayedItems.first().title)
        assertEquals(com.magnetflow.core.model.SearchResultLayout.CARD, vm.uiState.value.resultLayout)
        assertTrue(vm.uiState.value.nsfwBlur)
        collectJob.cancel()
    }
}
