package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CssRuleParser @Inject constructor() : RuleParser {

    override fun parseList(content: String, source: SearchSourceV2, baseUrl: String): List<RawParsedItem> {
        val listRule = source.parser.list
        if (content.isBlank() || listRule.item.isBlank()) return emptyList()

        val doc = Jsoup.parse(content, baseUrl)
        val elements = runCatching { doc.select(listRule.item) }.getOrDefault(emptyList())
        if (elements.isEmpty()) return emptyList()

        return elements.mapNotNull { el ->
            val title = selectValue(el, listRule.title).trim()
            if (title.isEmpty()) return@mapNotNull null

            val sizeText = selectValue(el, listRule.size).trim()
            val dateText = selectValue(el, listRule.date).trim()
            val rawDetail = selectValue(el, listRule.detailUrl).trim()
            val detailUrl = rawDetail.takeIf { it.isNotEmpty() }?.let {
                UrlTemplateBuilder.resolveUrl(baseUrl, it)
            }
            val magnetOrHash = selectValue(el, listRule.magnet).trim().ifEmpty { null }

            RawParsedItem(
                title = title,
                sizeText = sizeText,
                dateText = dateText,
                detailUrl = detailUrl,
                magnetOrHash = magnetOrHash,
            )
        }
    }

    override fun parseDetailMagnet(content: String, source: SearchSourceV2): String? {
        if (content.isBlank()) return null
        val detailRule = source.parser.detail
        val customRegex = detailRule.infoHashRegex.takeIf { it.isNotBlank() }?.let {
            runCatching { Regex(it) }.getOrNull()
        }

        if (detailRule.magnet.isNotBlank()) {
            val doc = Jsoup.parse(content)
            val candidate = selectValue(doc, detailRule.magnet).trim()
            if (candidate.isNotEmpty()) {
                InfoHashNormalizer.extractInfoHash(candidate, customRegex)?.let { return it }
            }
        }
        return InfoHashNormalizer.extractInfoHash(content, customRegex)
    }

    private fun selectValue(root: Element, rule: String): String {
        val clean = rule.trim()
        if (clean.isEmpty()) return ""
        val atIdx = clean.lastIndexOf('@')
        val selector = if (atIdx > 0) clean.substring(0, atIdx).trim() else clean
        val attr = if (atIdx > 0) clean.substring(atIdx + 1).trim() else null
        val target = runCatching { root.selectFirst(selector) }.getOrNull() ?: return ""
        return if (!attr.isNullOrEmpty()) target.attr(attr) else target.text()
    }
}
