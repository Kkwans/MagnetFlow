package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import javax.inject.Inject
import javax.inject.Singleton

data class RawParsedItem(
    val title: String,
    val sizeText: String = "",
    val dateText: String = "",
    val detailUrl: String? = null,
    val magnetOrHash: String? = null,
    val seeders: Int = 0,
    val leechers: Int = 0,
    val previewUrl: String? = null,
    val fileCount: Int? = null,
    val subSource: String = "",
)

interface RuleParser {
    fun parseList(content: String, source: SearchSourceV2, baseUrl: String): List<RawParsedItem>
    fun parseDetailMagnet(content: String, source: SearchSourceV2): String?
}

@Singleton
class RuleParserFactory @Inject constructor(
    private val xpathRuleParser: XPathRuleParser,
    private val cssRuleParser: CssRuleParser,
    private val jsonRuleParser: JsonRuleParser,
    private val rssXmlRuleParser: RssXmlRuleParser,
) {
    fun forEngine(engine: String): RuleParser = when (engine.trim().lowercase()) {
        "css" -> cssRuleParser
        "json" -> jsonRuleParser
        "rss", "xml", "rss_xml" -> rssXmlRuleParser
        else -> xpathRuleParser
    }
}
