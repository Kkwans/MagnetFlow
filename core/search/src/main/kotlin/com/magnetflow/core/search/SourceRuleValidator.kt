package com.magnetflow.core.search

import com.magnetflow.core.model.MagnetItem
import com.magnetflow.core.model.SearchSourceV2

/**
 * Validates search source definitions and filters junk / navigation-only parsed items
 * before they enter the search results stream.
 */
object SourceRuleValidator {

    private val JUNK_CATEGORY_TITLE_REGEX = Regex(
        pattern = """^(home|next|prev|previous|page\s*\d+|more|porn\s*>\s*other|other|all|login|register|首页|下一页|上一页|登录|注册|更多)$""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val CATEGORY_BREADCRUMB_REGEX = Regex(
        pattern = """^[A-Za-z0-9\s]{2,20}\s*>\s*[A-Za-z0-9\s]{2,24}$""",
    )

    fun isValidSource(source: SearchSourceV2): Boolean {
        val template = source.request.searchUrlTemplate.trim()
        if (template.isEmpty()) return false
        val hasKeywordPlaceholder = template.contains("[keyword]") || template.contains("{keyword}")
        if (!hasKeywordPlaceholder) return false
        val hasValidScheme = template.startsWith("http://", ignoreCase = true) ||
            template.startsWith("https://", ignoreCase = true)
        if (!hasValidScheme) return false
        if (source.parser.list.item.isBlank()) return false
        return true
    }

    fun validationError(source: SearchSourceV2): String? {
        val template = source.request.searchUrlTemplate.trim()
        if (template.isEmpty()) return "搜索 URL 模板为空"
        if (!template.contains("[keyword]") && !template.contains("{keyword}")) {
            return "URL 模板缺少 [keyword] 占位符"
        }
        if (!template.startsWith("http://", ignoreCase = true) &&
            !template.startsWith("https://", ignoreCase = true)
        ) {
            return "URL 模板缺少 http/https 协议头"
        }
        if (source.parser.list.item.isBlank()) return "列表解析规则为空"
        return null
    }

    fun isValidResultItem(item: MagnetItem): Boolean {
        val title = item.title.trim()
        if (title.length < 2) return false
        if (JUNK_CATEGORY_TITLE_REGEX.matches(title)) return false
        if (CATEGORY_BREADCRUMB_REGEX.matches(title) && item.infoHash.isBlank()) return false

        val hasValidHash = item.infoHash.length == 40 || item.infoHash.length == 32
        val hasMagnet = item.magnetUri.startsWith("magnet:?xt=urn:btih:", ignoreCase = true)
        val hasDetailUrl = !item.detailUrl.isNullOrBlank() &&
            (item.detailUrl!!.startsWith("http://", ignoreCase = true) ||
                item.detailUrl!!.startsWith("https://", ignoreCase = true))

        return hasValidHash || hasMagnet || hasDetailUrl
    }
}
