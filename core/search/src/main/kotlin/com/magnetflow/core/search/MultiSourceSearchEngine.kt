package com.magnetflow.core.search

import com.magnetflow.core.model.MagnetItem
import com.magnetflow.core.model.SearchSourceV2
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
    ): Flow<SearchEvent> = channelFlow {
        val enabledSources = sources.filter { it.enabled }
        val semaphore = Semaphore(maxConcurrency.coerceIn(1, 16))

        coroutineScope {
            enabledSources.map { source ->
                async {
                    semaphore.withPermit {
                        send(SearchEvent.SourceStarted(source.id, source.name))
                        val event = fetchSingleSource(query, source, pageIndex)
                        send(event)
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun fetchSingleSource(
        query: String,
        source: SearchSourceV2,
        pageIndex: Int,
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
            .take(3)
            .ifEmpty { listOf("") }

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
            )
            val attemptStart = System.nanoTime()
            val response: HttpResponse = try {
                httpFetcher.execute(
                    HttpRequest(
                        url = url,
                        method = source.request.method,
                        headers = source.request.headers,
                        timeoutMs = effectiveTimeoutMs,
                        useCookieJar = source.request.antiBot.useCookieJar,
                    ),
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: SocketTimeoutException) {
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

            lastLatencyMs = response.latencyMs

            if (CloudflareDetector.isBlocked(response.statusCode, response.body)) {
                return SearchEvent.SourceFailed(
                    sourceId = source.id,
                    sourceName = source.name,
                    status = SourceStatus.CF_BLOCKED,
                    message = "需要通过验证",
                    latencyMs = lastLatencyMs,
                )
            }

            if (response.statusCode in 500..599) {
                lastErrorStatus = SourceStatus.ERROR
                lastErrorMessage = "HTTP ${response.statusCode}"
                continue
            }

            if (response.statusCode !in 200..299) {
                return SearchEvent.SourceFailed(
                    sourceId = source.id,
                    sourceName = source.name,
                    status = SourceStatus.ERROR,
                    message = "HTTP ${response.statusCode}",
                    latencyMs = lastLatencyMs,
                )
            }

            val parser = parserFactory.forEngine(source.parser.engine)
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
                val item = MagnetItem(
                    infoHash = hash,
                    title = raw.title,
                    magnetUri = magnetUri,
                    sizeBytes = parsedBytes,
                    sizeText = cleanSize,
                    dateText = cleanDate,
                    sourceIds = listOf(source.id),
                    sourceNames = listOf(source.name),
                    detailUrl = raw.detailUrl,
                )
                if (SourceRuleValidator.isValidResultItem(item)) item else null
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

    companion object {
        const val DEFAULT_MAX_CONCURRENCY = 8
        const val DEFAULT_TIMEOUT_MS = 8_000L
    }
}
