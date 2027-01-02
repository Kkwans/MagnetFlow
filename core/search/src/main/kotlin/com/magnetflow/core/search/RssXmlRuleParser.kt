package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure JVM + Android compatible RSS/XML parser for Nyaa, Sukebei, DMHY, Mikan, ACG.RIP, etc.
 * Supports standard <item>, <enclosure>, `nyaa:*`, and `torznab:attr` extensions.
 */
@Singleton
class RssXmlRuleParser @Inject constructor() : RuleParser {

    override fun parseList(content: String, source: SearchSourceV2, baseUrl: String): List<RawParsedItem> {
        if (content.isBlank()) return emptyList()
        val trimmed = content.trim().removePrefix("\uFEFF")
        val doc = runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                // Android's Harmony/Expat DocumentBuilderFactoryImpl throws ParserConfigurationException
                // on Apache Xerces security features. Apply them best-effort so Android doesn't fail all RSS feeds.
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { isExpandEntityReferences = false }
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(trimmed)))
        }.getOrNull() ?: return emptyList()

        val items = doc.getElementsByTagName("item")
        val results = mutableListOf<RawParsedItem>()
        for (i in 0 until items.length) {
            val el = items.item(i) as? Element ?: continue
            val title = childText(el, "title").trim()
            if (title.isEmpty()) continue

            val link = childText(el, "link").trim()
            val guid = childText(el, "guid").trim()
            val pubDate = childText(el, "pubDate").trim()
            val enclosureUrl = firstAttr(el, "enclosure", "url")
            val enclosureLen = firstAttr(el, "enclosure", "length")

            // nyaa:* fields
            val nyaaHash = childText(el, "nyaa:infoHash").trim()
            val nyaaSize = childText(el, "nyaa:size").trim()
            val nyaaSeeders = childText(el, "nyaa:seeders").trim().toIntOrNull() ?: 0
            val nyaaLeechers = childText(el, "nyaa:leechers").trim().toIntOrNull() ?: 0

            // torznab:attr fallback
            var torznabSeeders = 0
            var torznabPeers = 0
            var torznabHash = ""
            var torznabSize = ""
            val torznabAttrs = el.getElementsByTagName("torznab:attr")
            for (j in 0 until torznabAttrs.length) {
                val attr = torznabAttrs.item(j) as? Element ?: continue
                when (attr.getAttribute("name").lowercase()) {
                    "seeders" -> torznabSeeders = attr.getAttribute("value").toIntOrNull() ?: 0
                    "peers" -> torznabPeers = attr.getAttribute("value").toIntOrNull() ?: 0
                    "infohash" -> torznabHash = attr.getAttribute("value").trim()
                    "size" -> torznabSize = attr.getAttribute("value").trim()
                }
            }

            val rawMagnet = sequenceOf(
                if (enclosureUrl.startsWith("magnet:", ignoreCase = true)) enclosureUrl else "",
                if (link.startsWith("magnet:", ignoreCase = true)) link else "",
                nyaaHash,
                torznabHash,
                if (guid.startsWith("magnet:", ignoreCase = true)) guid else "",
                childText(el, "description"),
            ).firstOrNull { it.isNotBlank() && InfoHashNormalizer.extractInfoHash(it) != null }

            val detailUrl = when {
                link.startsWith("http://", ignoreCase = true) || link.startsWith("https://", ignoreCase = true) -> link
                guid.startsWith("http://", ignoreCase = true) || guid.startsWith("https://", ignoreCase = true) -> guid
                enclosureUrl.startsWith("http://", ignoreCase = true) || enclosureUrl.startsWith("https://", ignoreCase = true) -> enclosureUrl
                else -> null
            }

            val rawSize = nyaaSize.ifBlank { torznabSize }.ifBlank { enclosureLen }
            val sizeText = formatIfRawBytes(rawSize)

            results.add(
                RawParsedItem(
                    title = title,
                    sizeText = sizeText,
                    dateText = InfoHashNormalizer.extractCleanDate(pubDate),
                    detailUrl = detailUrl?.let { UrlTemplateBuilder.resolveUrl(baseUrl, it) },
                    magnetOrHash = rawMagnet,
                    seeders = if (nyaaSeeders > 0) nyaaSeeders else torznabSeeders,
                    leechers = if (nyaaLeechers > 0) nyaaLeechers else (torznabPeers - torznabSeeders).coerceAtLeast(0),
                ),
            )
        }
        return results
    }

    override fun parseDetailMagnet(content: String, source: SearchSourceV2): String? =
        InfoHashNormalizer.extractInfoHash(content)

    private fun childText(parent: Element, tagName: String): String {
        val nodes = parent.getElementsByTagName(tagName)
        if (nodes.length == 0) return ""
        return nodes.item(0)?.textContent.orEmpty()
    }

    private fun firstAttr(parent: Element, tagName: String, attrName: String): String {
        val nodes = parent.getElementsByTagName(tagName)
        if (nodes.length == 0) return ""
        val el = nodes.item(0) as? Element ?: return ""
        return el.getAttribute(attrName).orEmpty()
    }

    private fun formatIfRawBytes(raw: String): String {
        val bytes = raw.trim().toLongOrNull() ?: return raw
        if (bytes <= 0L) return ""
        if (bytes < 1024L) return "$bytes B"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 1.0) return "%.2f GB".format(gb)
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) return "%.1f MB".format(mb)
        return "%.0f KB".format(bytes / 1024.0)
    }
}
