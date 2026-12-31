package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceDetailRuleV2
import com.magnetflow.core.model.SourceListRuleV2
import com.magnetflow.core.model.SourceParserV2
import com.magnetflow.core.model.SourceRequestV2
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.network.HttpResponse
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class MultiSourceSearchEngineTest {

    private val parserFactory = RuleParserFactory(XPathRuleParser(), CssRuleParser(), JsonRuleParser(), RssXmlRuleParser())

    private fun cssSource(
        id: String,
        name: String,
        template: String,
        mirrors: List<String> = emptyList(),
    ) = SearchSourceV2(
        id = id,
        name = name,
        mirrors = mirrors,
        request = SourceRequestV2(searchUrlTemplate = template),
        parser = SourceParserV2(
            engine = "css",
            list = SourceListRuleV2(
                item = "div.r",
                title = "a.t",
                size = "span.s",
                date = "span.d",
                detailUrl = "a.t@href",
                magnet = "a.m@href",
            ),
            detail = SourceDetailRuleV2(magnet = "a.dl@href"),
        ),
    )

    @Test
    fun streamsDeduplicatesAndWeightsMultiSourceHits() = runTest {
        val hashShared = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val hashOnlyOne = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        val fetcher = object : HttpFetcher {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                val body = if (request.url.contains("s1.test")) {
                    """
                        <div class="r"><a class="t" href="/1">Shared Movie</a><span class="s">10 GB</span><span class="d">2024-01-01</span><a class="m" href="magnet:?xt=urn:btih:$hashShared">m</a></div>
                        <div class="r"><a class="t" href="/2">Single Huge Movie</a><span class="s">90 GB</span><span class="d">2024-02-01</span><a class="m" href="magnet:?xt=urn:btih:$hashOnlyOne">m</a></div>
                    """.trimIndent()
                } else {
                    """
                        <div class="r"><a class="t" href="/1">Shared Movie 4K Remux</a><span class="s">10 GB</span><span class="d">2024-01-01</span><a class="m" href="magnet:?xt=urn:btih:$hashShared">m</a></div>
                    """.trimIndent()
                }
                return HttpResponse(200, body, request.url, 42L)
            }
        }

        val engine = MultiSourceSearchEngine(fetcher, parserFactory)
        val events = engine.search(
            query = "movie",
            sources = listOf(
                cssSource("s1", "源一", "https://s1.test/?q=[keyword]"),
                cssSource("s2", "源二", "https://s2.test/?q=[keyword]"),
            ),
        ).toList()

        val succeeded = events.filterIsInstance<SearchEvent.SourceSucceeded>()
        assertEquals(2, succeeded.size)

        val merged = MagnetItemMerger.mergeAndSort(
            itemsBySource = succeeded.associate { it.sourceId to it.items },
            sortMode = SearchSortMode.RELEVANCE,
        )
        assertEquals(2, merged.size)
        // Shared hit across 2 sources ranks first despite smaller size
        assertEquals(hashShared, merged[0].infoHash)
        assertEquals(listOf("源一", "源二"), merged[0].sourceNames.sorted())
        assertEquals("Shared Movie 4K Remux", merged[0].title)
    }

    @Test
    fun mirrorFailoverAndCloudflareDetectionWork() = runTest {
        val calls = mutableListOf<String>()
        val fetcher = object : HttpFetcher {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                calls.add(request.url)
                return when {
                    request.url.contains("down.test") -> HttpResponse(503, "Service Unavailable", request.url, 10L)
                    request.url.contains("ok.test") -> HttpResponse(
                        200,
                        """<div class="r"><a class="t" href="/1">Test Mirror Hit</a><span class="s">2 GB</span><span class="d">2024-01-01</span><a class="m" href="magnet:?xt=urn:btih:cccccccccccccccccccccccccccccccccccccccc">m</a></div>""",
                        request.url,
                        25L,
                    )
                    request.url.contains("cf.test") -> HttpResponse(403, "<title>Just a moment...</title><div id='cf-browser-verification'></div>", request.url, 15L)
                    else -> HttpResponse(404, "", request.url, 5L)
                }
            }
        }

        val engine = MultiSourceSearchEngine(fetcher, parserFactory)
        val events = engine.search(
            query = "test",
            sources = listOf(
                cssSource("mirror_src", "镜像源", "https://down.test/?q=[keyword]", mirrors = listOf("https://ok.test")),
                cssSource("cf_src", "CF源", "https://cf.test/?q=[keyword]"),
            ),
        ).toList()

        val mirrorResult = events.filterIsInstance<SearchEvent.SourceSucceeded>().single()
        assertEquals("https://ok.test", mirrorResult.activeMirror)
        assertEquals(1, mirrorResult.items.size)

        val cfResult = events.filterIsInstance<SearchEvent.SourceFailed>().single()
        assertEquals(SourceStatus.CF_BLOCKED, cfResult.status)
    }

    @Test
    fun twoHopResolverSkipsNetworkWhenHashIsInDetailUrl() = runTest {
        val networkCalls = AtomicInteger(0)
        val fetcher = object : HttpFetcher {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                networkCalls.incrementAndGet()
                return HttpResponse(
                    200,
                    """<a class="dl" href="magnet:?xt=urn:btih:eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee">DL</a>""",
                    request.url,
                    20L,
                )
            }
        }
        val resolver = TwoHopDetailResolver(fetcher, parserFactory)
        val source = cssSource("two_hop", "两跳源", "https://twohop.test/?q=[keyword]")

        val shortcut = resolver.resolve(source, "https://twohop.test/hash/dddddddddddddddddddddddddddddddddddddddd.html").getOrThrow()
        assertFalse(shortcut.usedNetwork)
        assertEquals(0, networkCalls.get())
        assertEquals("dddddddddddddddddddddddddddddddddddddddd", shortcut.infoHash)

        val fetched = resolver.resolve(source, "/detail/999.html").getOrThrow()
        assertTrue(fetched.usedNetwork)
        assertEquals(1, networkCalls.get())
        assertEquals("eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee", fetched.infoHash)
    }

    @Test
    fun urlTemplateEncodesBase64KeywordAndBuildsFormBody() {
        val b64Source = SearchSourceV2(
            id = "b64_src",
            name = "B64",
            request = SourceRequestV2(
                searchUrlTemplate = "https://sobt.test/q/{kw_b64}.html?page={page}",
                formBodyTemplate = mapOf("key" to "{kw}", "from" to "{page}", "b64" to "{kw_b64}"),
            ),
            parser = SourceParserV2(
                list = SourceListRuleV2(item = "div.search-item"),
            ),
        )
        assertTrue(SourceRuleValidator.isValidSource(b64Source))
        val url = UrlTemplateBuilder.buildSearchUrl(b64Source, "music", pageIndex = 1)
        assertEquals("https://sobt.test/q/bXVzaWM.html?page=2", url)

        val form = UrlTemplateBuilder.buildFormBody(b64Source, "music", pageIndex = 0)
        assertEquals(mapOf("key" to "music", "from" to "1", "b64" to "bXVzaWM"), form)
    }

    @Test
    fun jsonRuleParserSupportsPipeFallbackPathsAndStripsHighlightTags() {
        val source = SearchSourceV2(
            id = "json_pipe",
            name = "PipeJson",
            protocol = com.magnetflow.core.model.ProtocolType.JSON_API,
            request = SourceRequestV2(searchUrlTemplate = "https://api.test/q={kw}"),
            parser = SourceParserV2(
                engine = "json",
                list = SourceListRuleV2(
                    item = "data.movies",
                    title = "title_long|title",
                    size = "torrents.0.size_bytes|torrents.0.size",
                    date = "torrents.0.date_uploaded_unix|date_uploaded_unix",
                    magnet = "torrents.0.hash",
                ),
            ),
        )
        val payload = """
            {"data":{"movies":[{"title":"<b>Music</b> Film","torrents":[{"hash":"ffffffffffffffffffffffffffffffffffffffff","size":"1.2 GB","date_uploaded_unix":"1700000000"}]}]}}
        """.trimIndent()
        val items = JsonRuleParser().parseList(payload, source, "https://api.test")
        assertEquals(1, items.size)
        assertEquals("Music Film", items[0].title)
        assertEquals("1.2 GB", items[0].sizeText)
        assertEquals("ffffffffffffffffffffffffffffffffffffffff", items[0].magnetOrHash)
    }

    @Test
    fun visitorTestAutoHandshakeRetriesOnceAndParsesResults() = runTest {
        val calls = mutableListOf<HttpRequest>()
        val hash = "1234567890abcdef1234567890abcdef12345678"
        val fetcher = object : HttpFetcher {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                calls.add(request)
                return when (calls.size) {
                    1 -> HttpResponse(
                        200,
                        """<form action="/addon.php?r=document/view&page=visitor-test" method="post"><input name="visitor_test" value="human"></form>""",
                        request.url,
                        20L,
                    )
                    2 -> HttpResponse(200, "ok", request.url, 15L)
                    else -> HttpResponse(
                        200,
                        """<div class="r"><a class="t" href="/show-$hash.html">Music Pack</a><span class="s">1.5 GB</span><span class="d">2026-01-01</span></div>""",
                        request.url,
                        25L,
                    )
                }
            }
        }
        val engine = MultiSourceSearchEngine(fetcher, parserFactory)
        val events = engine.search(
            query = "music",
            sources = listOf(cssSource("kiss", "爱恋动漫", "http://kisssub.test/search.php?keyword=[keyword]")),
        ).toList()

        val ok = events.filterIsInstance<SearchEvent.SourceSucceeded>().single()
        assertEquals(1, ok.items.size)
        assertEquals(hash, ok.items[0].infoHash)
        assertEquals(3, calls.size)
        assertEquals("POST", calls[1].method)
        assertEquals(mapOf("visitor_test" to "human"), calls[1].formBody)
    }
}
