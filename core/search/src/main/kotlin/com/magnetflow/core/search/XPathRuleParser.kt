package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import org.seimicrawler.xpath.JXDocument
import org.seimicrawler.xpath.JXNode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class XPathRuleParser @Inject constructor() : RuleParser {

    override fun parseList(content: String, source: SearchSourceV2, baseUrl: String): List<RawParsedItem> {
        val listRule = source.parser.list
        if (content.isBlank() || listRule.item.isBlank()) return emptyList()

        val doc = runCatching { JXDocument.create(content) }.getOrNull() ?: return emptyList()
        val itemNodes = runCatching { doc.selN(listRule.item) }.getOrDefault(emptyList())
        if (itemNodes.isEmpty()) return emptyList()

        val customRegex = source.parser.detail.infoHashRegex.takeIf { it.isNotBlank() }?.let {
            runCatching { Regex(it) }.getOrNull()
        }

        return itemNodes.mapNotNull { node ->
            val title = selectText(node, listRule.title).trim()
            if (title.isEmpty()) return@mapNotNull null

            val sizeText = selectText(node, listRule.size).trim()
            val dateText = selectText(node, listRule.date).trim()
            val rawDetailUrl = selectText(node, listRule.detailUrl).trim()
            val detailUrl = rawDetailUrl.takeIf { it.isNotEmpty() }?.let {
                UrlTemplateBuilder.resolveUrl(baseUrl, it)
            }
            var magnetOrHash = selectText(node, listRule.magnet).trim().ifEmpty { null }

            // Fallback: extract magnet or 40-char infoHash directly from item HTML
            if (magnetOrHash == null && node.isElement) {
                val html = runCatching { node.asElement().outerHtml() }.getOrDefault("")
                if (html.isNotBlank()) {
                    magnetOrHash = InfoHashNormalizer.extractInfoHash(html, customRegex)
                }
            }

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
            val doc = runCatching { JXDocument.create(content) }.getOrNull()
            val candidate = doc?.let {
                runCatching { it.selNOne(detailRule.magnet)?.asString() }.getOrNull()
            }?.trim()
            if (!candidate.isNullOrEmpty()) {
                InfoHashNormalizer.extractInfoHash(candidate, customRegex)?.let { return it }
                if (candidate.startsWith("magnet:", ignoreCase = true)) return candidate
            }
        }

        return InfoHashNormalizer.extractInfoHash(content, customRegex)
    }

    private fun selectText(node: JXNode, rawXpath: String): String {
        val trimmed = rawXpath.trim()
        if (trimmed.isEmpty()) return ""
        // Normalize absolute XPaths inside list items so they stay scoped to the current node
        val xpath = if (trimmed.startsWith("//")) ".$trimmed" else trimmed
        val selected = runCatching { node.selOne(xpath) }.getOrNull() ?: return ""
        return runCatching {
            when {
                selected.isElement -> selected.asElement().text()
                else -> selected.asString()
            }
        }.getOrDefault("")
    }
}
