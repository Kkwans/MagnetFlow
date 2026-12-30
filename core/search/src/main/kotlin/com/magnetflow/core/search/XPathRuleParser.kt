package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import org.htmlcleaner.CleanerProperties
import org.htmlcleaner.DomSerializer
import org.htmlcleaner.HtmlCleaner
import org.seimicrawler.xpath.JXDocument
import org.seimicrawler.xpath.JXNode
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.NodeList
import java.io.StringWriter
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import javax.xml.xpath.XPathConstants
import javax.xml.xpath.XPathFactory

/**
 * Magnet-Robot aligned XPath parser:
 *  1. Unwraps JS obfuscation shells (Base64.decode / decodeURIComponent(window.atob(...))).
 *  2. Evaluates standard XPath expressions via HtmlCleaner + DomSerializer + javax.xml.xpath.
 *  3. Gracefully falls back to JsoupXpath when a rule uses JsoupXpath-specific extensions.
 */
@Singleton
class XPathRuleParser @Inject constructor() : RuleParser {

    override fun parseList(content: String, source: SearchSourceV2, baseUrl: String): List<RawParsedItem> {
        val listRule = source.parser.list
        if (content.isBlank() || listRule.item.isBlank()) return emptyList()

        val decodedHtml = HtmlObfuscationDecoder.decode(content)
        val customRegex = source.parser.detail.infoHashRegex.takeIf { it.isNotBlank() }?.let {
            runCatching { Regex(it) }.getOrNull()
        }

        // Primary: HtmlCleaner + W3C DOM + standard javax.xml.xpath (matches Magnet-Robot)
        val htmlCleanerItems = parseListWithHtmlCleaner(decodedHtml, source, baseUrl, customRegex)
        if (htmlCleanerItems.isNotEmpty()) {
            return htmlCleanerItems
        }

        // Fallback: JsoupXpath (supports non-standard expressions such as allText(), /text(), etc.)
        return parseListWithJsoupXpath(decodedHtml, source, baseUrl, customRegex)
    }

    override fun parseDetailMagnet(content: String, source: SearchSourceV2): String? {
        if (content.isBlank()) return null
        val decodedHtml = HtmlObfuscationDecoder.decode(content)
        val detailRule = source.parser.detail
        val customRegex = detailRule.infoHashRegex.takeIf { it.isNotBlank() }?.let {
            runCatching { Regex(it) }.getOrNull()
        }

        if (detailRule.magnet.isNotBlank()) {
            // Primary: HtmlCleaner + javax.xml.xpath
            val domCandidate = runCatching {
                val dom = cleanToDocument(decodedHtml)
                val xpath = XPathFactory.newInstance().newXPath()
                val raw = xpath.evaluate(detailRule.magnet, dom, XPathConstants.STRING) as? String
                raw?.trim()
            }.getOrNull()
            if (!domCandidate.isNullOrEmpty()) {
                InfoHashNormalizer.extractInfoHash(domCandidate, customRegex)?.let { return it }
                if (domCandidate.startsWith("magnet:", ignoreCase = true)) return domCandidate
            }

            // Fallback: JsoupXpath
            val jxCandidate = runCatching {
                val doc = JXDocument.create(decodedHtml)
                doc.selNOne(detailRule.magnet)?.asString()?.trim()
            }.getOrNull()
            if (!jxCandidate.isNullOrEmpty()) {
                InfoHashNormalizer.extractInfoHash(jxCandidate, customRegex)?.let { return it }
                if (jxCandidate.startsWith("magnet:", ignoreCase = true)) return jxCandidate
            }
        }

        return InfoHashNormalizer.extractInfoHash(decodedHtml, customRegex)
    }

    private fun parseListWithHtmlCleaner(
        html: String,
        source: SearchSourceV2,
        baseUrl: String,
        customRegex: Regex?,
    ): List<RawParsedItem> {
        val listRule = source.parser.list
        return runCatching {
            val dom = cleanToDocument(html)
            val xpath = XPathFactory.newInstance().newXPath()
            val nodeList = xpath.evaluate(listRule.item, dom, XPathConstants.NODESET) as? NodeList
                ?: return emptyList()
            if (nodeList.length == 0) return emptyList()

            val results = mutableListOf<RawParsedItem>()
            for (i in 0 until nodeList.length) {
                val node = nodeList.item(i) ?: continue
                val title = evalNodeText(xpath, node, listRule.title).trim()
                if (title.isEmpty()) continue

                val sizeText = evalNodeText(xpath, node, listRule.size).trim()
                val dateText = evalNodeText(xpath, node, listRule.date).trim()
                val rawDetailUrl = evalNodeText(xpath, node, listRule.detailUrl).trim()
                val detailUrl = rawDetailUrl.takeIf { it.isNotEmpty() }?.let {
                    UrlTemplateBuilder.resolveUrl(baseUrl, it)
                }
                var magnetOrHash = evalNodeText(xpath, node, listRule.magnet).trim().ifEmpty { null }

                if (magnetOrHash == null && node is Element) {
                    val itemHtml = nodeToHtml(node)
                    if (itemHtml.isNotBlank()) {
                        magnetOrHash = InfoHashNormalizer.extractInfoHash(itemHtml, customRegex)
                    }
                }

                results.add(
                    RawParsedItem(
                        title = title,
                        sizeText = sizeText,
                        dateText = dateText,
                        detailUrl = detailUrl,
                        magnetOrHash = magnetOrHash,
                    ),
                )
            }
            results
        }.getOrDefault(emptyList())
    }

    private fun parseListWithJsoupXpath(
        html: String,
        source: SearchSourceV2,
        baseUrl: String,
        customRegex: Regex?,
    ): List<RawParsedItem> {
        val listRule = source.parser.list
        val doc = runCatching { JXDocument.create(html) }.getOrNull() ?: return emptyList()
        val itemNodes = runCatching { doc.selN(listRule.item) }.getOrDefault(emptyList())
        if (itemNodes.isEmpty()) return emptyList()

        return itemNodes.mapNotNull { node ->
            val title = selectJxText(node, listRule.title).trim()
            if (title.isEmpty()) return@mapNotNull null

            val sizeText = selectJxText(node, listRule.size).trim()
            val dateText = selectJxText(node, listRule.date).trim()
            val rawDetailUrl = selectJxText(node, listRule.detailUrl).trim()
            val detailUrl = rawDetailUrl.takeIf { it.isNotEmpty() }?.let {
                UrlTemplateBuilder.resolveUrl(baseUrl, it)
            }
            var magnetOrHash = selectJxText(node, listRule.magnet).trim().ifEmpty { null }

            if (magnetOrHash == null && node.isElement) {
                val itemHtml = runCatching { node.asElement().outerHtml() }.getOrDefault("")
                if (itemHtml.isNotBlank()) {
                    magnetOrHash = InfoHashNormalizer.extractInfoHash(itemHtml, customRegex)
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

    private fun cleanToDocument(html: String): Document {
        val cleaner = HtmlCleaner()
        val props: CleanerProperties = cleaner.properties
        props.isOmitXmlDeclaration = true
        props.isNamespacesAware = false
        props.isOmitComments = true
        val tagNode = cleaner.clean(html)
        return DomSerializer(props, false).createDOM(tagNode)
    }

    private fun evalNodeText(xpath: javax.xml.xpath.XPath, node: Node, rawXpath: String): String {
        val trimmed = rawXpath.trim()
        if (trimmed.isEmpty()) return ""
        val scopedXpath = if (trimmed.startsWith("//")) ".$trimmed" else trimmed
        // Strip JsoupXpath-only functions like /allText() gracefully
        val normalized = scopedXpath
            .replace("/allText()", "")
            .replace("/text()", "")
        val result = runCatching {
            val evaluated = xpath.evaluate(normalized, node, XPathConstants.STRING) as? String
            evaluated?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        }.getOrDefault("")
        return result
    }

    private fun nodeToHtml(node: Node): String {
        return runCatching {
            val transformer = TransformerFactory.newInstance().newTransformer()
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes")
            val writer = StringWriter()
            transformer.transform(DOMSource(node), StreamResult(writer))
            writer.toString()
        }.getOrDefault("")
    }

    private fun selectJxText(node: JXNode, rawXpath: String): String {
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
