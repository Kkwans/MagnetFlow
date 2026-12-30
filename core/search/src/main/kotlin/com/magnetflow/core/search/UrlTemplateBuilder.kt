package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.Charset

object UrlTemplateBuilder {

    fun buildSearchUrl(
        source: SearchSourceV2,
        keyword: String,
        pageIndex: Int = 0,
        activeMirror: String? = null,
        sort: String = "",
    ): String {
        val charsetName = source.request.encoding.ifBlank { "UTF-8" }
        val safeCharset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
        val trimmedKeyword = keyword.trim()
        val rawTemplate = source.request.searchUrlTemplate
            .replace("{keyword}", "[keyword]")
            .replace("{page}", "[page]")
            .replace("{sort}", "[sort]")
        val pageNumber = (source.request.pageStart + pageIndex).coerceAtLeast(source.request.pageStart)

        val keywordIndex = rawTemplate.indexOf("[keyword]")
        val queryIndex = rawTemplate.indexOf('?')
        val isKeywordInPath = keywordIndex != -1 && (queryIndex == -1 || keywordIndex < queryIndex)

        // RFC 3986: URL path segments encode spaces as %20; query params use form encoding (+)
        val queryEncodedKeyword = URLEncoder.encode(trimmedKeyword, safeCharset.name())
        val pathEncodedKeyword = queryEncodedKeyword.replace("+", "%20")
        val encodedKeyword = if (isKeywordInPath) pathEncodedKeyword else queryEncodedKeyword

        var url = rawTemplate
            .replace("[keyword]", encodedKeyword)
            .replace("[page]", pageNumber.toString())
            .replace("[sort]", URLEncoder.encode(sort, safeCharset.name()))

        val targetMirror = activeMirror?.takeIf { it.isNotBlank() }
        if (targetMirror != null) {
            url = replaceOrigin(url, targetMirror)
        }
        return url
    }

    fun replaceOrigin(url: String, mirrorOrigin: String): String {
        val orig = runCatching { URI(url) }.getOrNull() ?: return url
        val mirror = runCatching { URI(mirrorOrigin.trim().trimEnd('/')) }.getOrNull() ?: return url
        if (mirror.scheme.isNullOrBlank() || mirror.host.isNullOrBlank()) return url
        val portSuffix = if (mirror.port != -1) ":${mirror.port}" else ""
        val path = orig.rawPath.orEmpty()
        val query = orig.rawQuery?.let { "?$it" }.orEmpty()
        return "${mirror.scheme}://${mirror.host}$portSuffix$path$query"
    }

    fun resolveUrl(baseUrl: String, href: String): String {
        val cleanHref = href.trim()
        if (cleanHref.isEmpty()) return ""
        if (cleanHref.startsWith("magnet:", ignoreCase = true)) return cleanHref
        if (cleanHref.startsWith("http://", ignoreCase = true) || cleanHref.startsWith("https://", ignoreCase = true)) {
            return cleanHref
        }
        if (cleanHref.startsWith("//")) {
            val scheme = runCatching { URI(baseUrl).scheme }.getOrNull()?.ifBlank { "https" } ?: "https"
            return "$scheme:$cleanHref"
        }
        return runCatching {
            val base = URI(baseUrl)
            base.resolve(cleanHref).toString()
        }.getOrDefault(cleanHref)
    }

    fun extractOrigin(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return url
        val scheme = uri.scheme ?: return url
        val host = uri.host ?: return url
        val portSuffix = if (uri.port != -1) ":${uri.port}" else ""
        return "$scheme://$host$portSuffix"
    }
}
