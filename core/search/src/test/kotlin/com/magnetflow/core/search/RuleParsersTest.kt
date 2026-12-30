package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceDetailRuleV2
import com.magnetflow.core.model.SourceListRuleV2
import com.magnetflow.core.model.SourceParserV2
import com.magnetflow.core.model.SourcesBundleV2
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RuleParsersTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val xpathParser = XPathRuleParser()
    private val cssParser = CssRuleParser()
    private val jsonParser = JsonRuleParser()

    private fun loadBundledSource(id: String): SearchSourceV2 {
        val file = File("../../app/src/main/assets/sources_v2.json")
        assertTrue("Expected sources_v2.json at ${file.absolutePath}", file.exists())
        val bundle = json.decodeFromString<SourcesBundleV2>(file.readText(Charsets.UTF_8))
        return bundle.sources.first { it.id == id }
    }

    @Test
    fun xpathParsesListDirectFixtureFromBundledSobtSource() {
        val source = loadBundledSource("src_10001")
        val html = """
            <html><body>
              <div class="search-item">
                <div class="item-title"><h3><a href="magnet:?xt=urn:btih:1111111111111111111111111111111111111111">Interstellar 2014 2160p</a></h3></div>
                <div class="item-bar"><span>BT</span><span>2024-06-01</span><span>48.2 GB</span></div>
              </div>
              <div class="search-item">
                <div class="item-title"><h3><a href="/hash/2222222222222222222222222222222222222222.html">Dune Part Two 4K</a></h3></div>
                <div class="item-bar"><span>BT</span><span>2024-05-15</span><span>32.5 GB</span></div>
              </div>
            </body></html>
        """.trimIndent()

        val items = xpathParser.parseList(html, source, "https://sobt22.top")
        assertEquals(2, items.size)
        assertEquals("Interstellar 2014 2160p", items[0].title)
        assertEquals("48.2 GB", items[0].sizeText)
        assertEquals("2024-06-01", items[0].dateText)
        assertEquals("magnet:?xt=urn:btih:1111111111111111111111111111111111111111", items[0].magnetOrHash)
        assertEquals("Dune Part Two 4K", items[1].title)
    }

    @Test
    fun xpathParsesTwoHopListAndDetailFromBundledClmSource() {
        val source = loadBundledSource("src_10004")
        val listHtml = """
            <html><body>
              <ul id="Search_list_wrapper">
                <li>
                  <a class="SearchListTitle_result_title" href="/detail/998877.html">Blade Runner 2049 UHD</a>
                  <div class="Search_list_info">2024-03-10 · 61.4 GB</div>
                </li>
              </ul>
            </body></html>
        """.trimIndent()
        val detailHtml = """
            <html><body>
              <a id="down-url" href="magnet:?xt=urn:btih:ABCDEFABCDEFABCDEFABCDEFABCDEFABCDEFABCD">Download</a>
            </body></html>
        """.trimIndent()

        val list = xpathParser.parseList(listHtml, source, "https://clm45.top")
        assertEquals(1, list.size)
        assertEquals("https://clm45.top/detail/998877.html", list[0].detailUrl)

        val hash = xpathParser.parseDetailMagnet(detailHtml, source)
        assertEquals("abcdefabcdefabcdefabcdefabcdefabcdefabcd", hash)
    }

    @Test
    fun cssParserExtractsTextAndAttributes() {
        val source = SearchSourceV2(
            id = "css_test",
            name = "CSS Test",
            parser = SourceParserV2(
                engine = "css",
                list = SourceListRuleV2(
                    item = "div.row",
                    title = "a.title",
                    size = "span.size",
                    date = "span.date",
                    detailUrl = "a.title@href",
                    magnet = "a.mag@href",
                ),
                detail = SourceDetailRuleV2(magnet = "a.dl@href"),
            ),
        )
        val html = """
            <div class="row">
              <a class="title" href="/item/1">Oppenheimer 4K</a>
              <span class="size">19.2 GB</span>
              <span class="date">2024-02-01</span>
              <a class="mag" href="magnet:?xt=urn:btih:3333333333333333333333333333333333333333">Mag</a>
            </div>
        """.trimIndent()
        val items = cssParser.parseList(html, source, "https://example.org")
        assertEquals(1, items.size)
        assertEquals("Oppenheimer 4K", items[0].title)
        assertEquals("https://example.org/item/1", items[0].detailUrl)
        assertEquals("19.2 GB", items[0].sizeText)
    }

    @Test
    fun jsonParserExtractsNestedItems() {
        val source = SearchSourceV2(
            id = "json_test",
            name = "JSON Test",
            parser = SourceParserV2(
                engine = "json",
                list = SourceListRuleV2(
                    item = "$.data.items",
                    title = "name",
                    size = "sizeLabel",
                    date = "created",
                    magnet = "infoHash",
                ),
            ),
        )
        val payload = """
            {
              "data": {
                "items": [
                  {
                    "name": "Arrival 2160p",
                    "sizeLabel": "24.0 GB",
                    "created": "2024-01-12",
                    "infoHash": "4444444444444444444444444444444444444444"
                  }
                ]
              }
            }
        """.trimIndent()
        val items = jsonParser.parseList(payload, source, "https://api.example.org")
        assertEquals(1, items.size)
        assertEquals("Arrival 2160p", items[0].title)
        assertEquals("4444444444444444444444444444444444444444", items[0].magnetOrHash)
    }
}
