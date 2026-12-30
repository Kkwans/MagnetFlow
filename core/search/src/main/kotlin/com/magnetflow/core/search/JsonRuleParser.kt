package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JsonRuleParser @Inject constructor() : RuleParser {
    private val json = Json { ignoreUnknownKeys = true }

    override fun parseList(content: String, source: SearchSourceV2, baseUrl: String): List<RawParsedItem> {
        val listRule = source.parser.list
        if (content.isBlank() || listRule.item.isBlank()) return emptyList()

        val root = runCatching { json.parseToJsonElement(content) }.getOrNull() ?: return emptyList()
        val array = if (listRule.item.trim() == "$") {
            root as? JsonArray
        } else {
            resolvePath(root, listRule.item) as? JsonArray
        } ?: return emptyList()

        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val title = readString(obj, listRule.title).trim()
            if (title.isEmpty()) return@mapNotNull null

            val rawSize = readString(obj, listRule.size).trim()
            val sizeText = formatIfRawBytes(rawSize)
            val dateText = readString(obj, listRule.date).trim()
            val rawDetail = readString(obj, listRule.detailUrl).trim()
            val detailUrl = rawDetail.takeIf { it.isNotEmpty() }?.let {
                UrlTemplateBuilder.resolveUrl(baseUrl, it)
            }
            val magnetOrHash = readString(obj, listRule.magnet).trim().ifEmpty { null }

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
            val root = runCatching { json.parseToJsonElement(content) }.getOrNull()
            val candidate = root?.let { (resolvePath(it, detailRule.magnet) as? JsonPrimitive)?.contentOrNull }
            if (!candidate.isNullOrBlank()) {
                InfoHashNormalizer.extractInfoHash(candidate, customRegex)?.let { return it }
            }
        }
        return InfoHashNormalizer.extractInfoHash(content, customRegex)
    }

    private fun readString(obj: JsonObject, path: String): String {
        if (path.isBlank()) return ""
        val elem = resolvePath(obj, path) ?: return ""
        return (elem as? JsonPrimitive)?.contentOrNull.orEmpty()
    }

    private fun formatIfRawBytes(raw: String): String {
        val bytes = raw.toLongOrNull() ?: return raw
        if (bytes < 1024L) return "$bytes B"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 1.0) return "%.2f GB".format(gb)
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) return "%.1f MB".format(mb)
        return "%.0f KB".format(bytes / 1024.0)
    }

    private fun resolvePath(root: JsonElement, rawPath: String): JsonElement? {
        val cleaned = rawPath.trim().removePrefix("$").removePrefix(".")
        if (cleaned.isEmpty()) return root
        var current: JsonElement? = root
        for (segment in cleaned.split(".")) {
            if (segment.isBlank()) continue
            current = when (current) {
                is JsonObject -> current[segment]
                is JsonArray -> segment.toIntOrNull()?.let { idx -> current.getOrNull(idx) }
                else -> null
            } ?: return null
        }
        return current
    }
}
