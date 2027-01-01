package com.magnetflow.core.search

import com.magnetflow.core.model.MagnetItem
import com.magnetflow.core.model.ProtocolType
import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceAccessRegion
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.network.HttpResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SearchEvent {
    data class SourceStarted(val sourceId: String, val sourceName: String) : SearchEvent
    data class SourceSucceeded(
        val sourceId: String,
        val sourceName: String,
        val items: List<MagnetItem>,
        val latencyMs: Long,
        val activeMirror: String,
    ) : SearchEvent

    data class SourceFailed(
        val sourceId: String,
        val sourceName: String,
        val status: SourceStatus,
        val message: String,
        val latencyMs: Long = 0L,
    ) : SearchEvent
}

@Singleton
class MultiSourceSearchEngine @Inject constructor(
    private val httpFetcher: HttpFetcher,
    private val parserFactory: RuleParserFactory,
) {
    fun search(
        query: String,
        sources: List<SearchSourceV2>,
        pageIndex: Int = 0,
        maxConcurrency: Int = DEFAULT_MAX_CONCURRENCY,
        sortMode: SearchSortMode = SearchSortMode.RELEVANCE,
    ): Flow<SearchEvent> = channelFlow {
        val enabledSources = sources
            .filter { it.enabled }
            .sortedBy { if (it.accessRegion == SourceAccessRegion.CN_DIRECT) 0 else 1 }
        val semaphore = Semaphore(maxConcurrency.coerceIn(1, 24))

        coroutineScope {
            enabledSources.map { source ->
                async {
                    semaphore.withPermit {
                        send(SearchEvent.SourceStarted(source.id, source.name))
                        val event = fetchSingleSource(query, source, pageIndex, sortMode)
                        send(event)
                    }
                }
            }.awaitAll()
        }
    }

    suspend fun fetchSingleSource(
        query: String,
        source: SearchSourceV2,
        pageIndex: Int = 0,
        sortMode: SearchSortMode = SearchSortMode.RELEVANCE,
    ): SearchEvent {
        SourceRuleValidator.validationError(source)?.let { err ->
            return SearchEvent.SourceFailed(
                sourceId = source.id,
                sourceName = source.name,
                status = SourceStatus.ERROR,
                message = "规则无效: $err",
                latencyMs = 0L,
            )
        }

        val templateOrigin = UrlTemplateBuilder.extractOrigin(source.request.searchUrlTemplate)
        val candidates = (listOf(templateOrigin) + source.mirrors)
            .map { it.trim().trimEnd('/') }
            .filter { it.startsWith("http://") || it.startsWith("https://") }
            .distinct()
            .take(4)
            .ifEmpty { listOf("") }

        val mappedSort = source.request.sortParamMap[sortMode.name]
            ?: source.request.sortParamMap["DEFAULT"]
            ?: ""
        val jsonBody = UrlTemplateBuilder.buildJsonBody(source, query, pageIndex, mappedSort)
        val formBody = UrlTemplateBuilder.buildFormBody(source, query, pageIndex, mappedSort)
        val queryTokens = buildRelevanceTokens(query)

        var lastErrorStatus = SourceStatus.ERROR
        var lastErrorMessage = "请求失败"
        var lastLatencyMs = 0L
        val effectiveTimeoutMs = source.request.timeoutMs.coerceIn(2_000L, DEFAULT_TIMEOUT_MS)

        for (mirror in candidates) {
            val url = UrlTemplateBuilder.buildSearchUrl(
                source = source,
                keyword = query,
                pageIndex = pageIndex,
                activeMirror = mirror.ifBlank { null },
                sort = mappedSort,
            )
            val attemptStart = System.nanoTime()
            val searchRequest = HttpRequest(
                url = url,
                method = source.request.method,
                headers = source.request.headers,
                formBody = formBody,
                jsonBody = jsonBody,
                responseCharset = source.request.encoding.takeIf { !it.equals("UTF-8", ignoreCase = true) },
                timeoutMs = effectiveTimeoutMs,
                useCookieJar = source.request.antiBot.useCookieJar,
            )
            var response: HttpResponse = try {
                httpFetcher.execute(searchRequest)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: SocketTimeoutException) {
                lastLatencyMs = ((System.nanoTime() - attemptStart) / 1_000_000L).coerceAtLeast(1L)
                lastErrorStatus = SourceStatus.TIMEOUT
                lastErrorMessage = "连接超时 (${effectiveTimeoutMs}ms)"
                continue
            } catch (_: InterruptedIOException) {
                lastLatencyMs = ((System.nanoTime() - attemptStart) / 1_000_000L).coerceAtLeast(1L)
                lastErrorStatus = SourceStatus.TIMEOUT
                lastErrorMessage = "连接超时 (${effectiveTimeoutMs}ms)"
                continue
            } catch (t: Throwable) {
                lastLatencyMs = ((System.nanoTime() - attemptStart) / 1_000_000L).coerceAtLeast(1L)
                lastErrorStatus = SourceStatus.ERROR
                lastErrorMessage = t.message ?: "网络异常"
                continue
            }

            // One-step auto-handshake for visitor-test gates (e.g. kisssub.org, comicat.org)
            if (
                response.statusCode in 200..299 &&
                response.body.contains("visitor_test", ignoreCase = true) &&
                response.body.contains("visitor-test", ignoreCase = true)
            ) {
                val formAction = VISITOR_FORM_ACTION_REGEX.find(response.body)
                    ?.groupValues?.getOrNull(1)
                    ?.replace("&amp;", "&")
                    ?.takeIf { it.isNotBlank() }
                    ?: "/addon.php?r=document/view&page=visitor-test"
                val handshakeUrl = UrlTemplateBuilder.resolveUrl(response.finalUrl, formAction)
                val handshakeOk = runCatching {
                    httpFetcher.execute(
                        HttpRequest(
                            url = handshakeUrl,
                            method = "POST",
                            headers = source.request.headers,
                            formBody = mapOf("visitor_test" to "human"),
                            timeoutMs = effectiveTimeoutMs,
                            useCookieJar = true,
                        ),
                    ).statusCode in 200..399
                }.getOrDefault(false)
                if (handshakeOk) {
                    val retryResp = runCatching {
                        httpFetcher.execute(searchRequest.copy(useCookieJar = true))
                    }.getOrNull()
                    if (retryResp != null) {
                        response = retryResp
                    }
                }
            }

            lastLatencyMs = response.latencyMs

            if (CloudflareDetector.isBlocked(response.statusCode, response.body)) {
                lastErrorStatus = SourceStatus.CF_BLOCKED
                lastErrorMessage = "需要通过验证"
                continue
            }

            if (response.statusCode !in 200..299) {
                lastErrorStatus = SourceStatus.ERROR
                lastErrorMessage = "HTTP ${response.statusCode}"
                continue
            }

            val engineKey = when (source.protocol) {
                ProtocolType.JSON_API, ProtocolType.AGGREGATOR -> "json"
                ProtocolType.RSS_XML -> "rss"
                ProtocolType.HTML_DECLARATIVE -> source.parser.engine
            }
            val parser = parserFactory.forEngine(engineKey)
            val customRegex = source.parser.detail.infoHashRegex.takeIf { it.isNotBlank() }?.let {
                runCatching { Regex(it) }.getOrNull()
            }
            val parsed = parser.parseList(response.body, source, response.finalUrl)
            val items = parsed.mapNotNull { raw ->
                val hash = raw.magnetOrHash?.let { InfoHashNormalizer.extractInfoHash(it, customRegex) }
                    ?: raw.detailUrl?.let { InfoHashNormalizer.extractInfoHash(it, customRegex) }
                    ?: ""
                val magnetUri = when {
                    hash.isNotBlank() -> InfoHashNormalizer.toMagnetUri(hash, raw.title)
                    raw.magnetOrHash?.startsWith("magnet:", ignoreCase = true) == true -> raw.magnetOrHash
                    else -> ""
                }
                val combinedMeta = "${raw.sizeText} ${raw.dateText}"
                val parsedBytes = InfoHashNormalizer.parseSizeBytes(raw.sizeText)
                    .takeIf { it > 0L }
                    ?: InfoHashNormalizer.parseSizeBytes(combinedMeta)
                val cleanSize = InfoHashNormalizer.formatCleanSize(combinedMeta, parsedBytes)
                val cleanDate = InfoHashNormalizer.extractCleanDate(raw.dateText)
                val resolution = extractResolution(raw.title)
                val displaySource = raw.subSource.ifBlank { source.name }
                val item = MagnetItem(
                    infoHash = hash,
                    title = raw.title,
                    magnetUri = magnetUri,
                    sizeBytes = parsedBytes,
                    sizeText = cleanSize,
                    dateText = cleanDate,
                    sourceIds = listOf(source.id),
                    sourceNames = listOf(displaySource),
                    detailUrl = raw.detailUrl,
                    fileCount = raw.fileCount,
                    seeders = raw.seeders,
                    leechers = raw.leechers,
                    resolution = resolution,
                    heat = if (raw.seeders > 0) "${raw.seeders} 做种" else "",
                    previewUrls = listOfNotNull(raw.previewUrl?.takeIf { it.startsWith("http") }),
                )
                if (!SourceRuleValidator.isValidResultItem(item)) return@mapNotNull null
                if (!matchesRelevance(item, query, queryTokens)) return@mapNotNull null
                item
            }

            return SearchEvent.SourceSucceeded(
                sourceId = source.id,
                sourceName = source.name,
                items = items,
                latencyMs = response.latencyMs,
                activeMirror = mirror.ifBlank { templateOrigin },
            )
        }

        return SearchEvent.SourceFailed(
            sourceId = source.id,
            sourceName = source.name,
            status = lastErrorStatus,
            message = lastErrorMessage,
            latencyMs = lastLatencyMs,
        )
    }

    private fun buildRelevanceTokens(query: String): List<String> = query
        .trim()
        .lowercase()
        .split(Regex("[\\s,，、/|+._-]+"))
        .map { it.trim() }
        .filter { it.length >= 2 || (it.length == 1 && it[0].code > 0x2E80) }
        .distinct()

    private fun matchesRelevance(item: MagnetItem, rawQuery: String, tokens: List<String>): Boolean {
        val trimmed = rawQuery.trim().lowercase()
        if (trimmed.isEmpty()) return true
        // Exact infoHash match
        if (trimmed.length in 32..40 && item.infoHash.equals(trimmed, ignoreCase = true)) return true
        if (tokens.isEmpty()) return true
        val lowerTitle = item.title.lowercase()
        if (tokens.any { lowerTitle.contains(it) }) return true
        // Compact match for codes with/without spaces or hyphens (e.g. "SNIS 110" vs "SNIS110")
        val compactQuery = trimmed.replace(Regex("[\\s\\-_./]+"), "")
        val compactTitle = lowerTitle.replace(Regex("[\\s\\-_./]+"), "")
        if (compactQuery.length >= 3 && compactTitle.contains(compactQuery)) return true
        // Allow cross-language matches (e.g. Chinese query returning English title from dedicated search endpoint)
        val queryHasCjk = trimmed.any { it.code in 0x4E00..0x9FFF }
        val titleHasCjk = lowerTitle.any { it.code in 0x4E00..0x9FFF }
        if (queryHasCjk && !titleHasCjk) return true
        return false
    }

    companion object {
        const val DEFAULT_MAX_CONCURRENCY = 14
        const val DEFAULT_TIMEOUT_MS = 14_000L

        private val RES_REGEX = Regex("(?i)\\b(8k|4320p|4k|2160p|1080p|1080i|720p|480p)\\b")
        private val VISITOR_FORM_ACTION_REGEX = Regex(
            pattern = """<form[^>]*action=['"]([^'"]+)['"]""",
            options = setOf(RegexOption.IGNORE_CASE),
        )

        fun extractResolution(title: String): String {
            val match = RES_REGEX.find(title)?.groupValues?.get(1)?.uppercase() ?: return ""
            return when (match) {
                "4320P" -> "8K"
                "2160P" -> "4K"
                "1080I" -> "1080P"
                else -> match
            }
        }
    }
}
