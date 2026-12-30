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
        val templateOrigin = UrlTemplateBuilder.extractOrigin(source.request.searchUrlTemplate)
        val candidates = (listOf(templateOrigin) + source.mirrors)
            .map { it.trim().trimEnd('/') }
            .filter { it.startsWith("http://") || it.startsWith("https://") }
            .distinct()
            .take(2)
            .ifEmpty { listOf("") }

        var lastErrorStatus = SourceStatus.ERROR
        var lastErrorMessage = "请求失败"

        for (mirror in candidates) {
            val url = UrlTemplateBuilder.buildSearchUrl(
                source = source,
                keyword = query,
                pageIndex = pageIndex,
                activeMirror = mirror.ifBlank { null },
            )
            val response: HttpResponse = try {
                httpFetcher.execute(
                    HttpRequest(
                        url = url,
                        method = source.request.method,
                        headers = source.request.headers,
                        timeoutMs = source.request.timeoutMs,
                        useCookieJar = source.request.antiBot.useCookieJar,
                    ),
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: SocketTimeoutException) {
                lastErrorStatus = SourceStatus.TIMEOUT
                lastErrorMessage = "请求超时"
                continue
            } catch (t: Throwable) {
                lastErrorStatus = SourceStatus.ERROR
                lastErrorMessage = t.message ?: "网络异常"
                continue
            }

            if (CloudflareDetector.isBlocked(response.statusCode, response.body)) {
                return SearchEvent.SourceFailed(
                    sourceId = source.id,
                    sourceName = source.name,
                    status = SourceStatus.CF_BLOCKED,
                    message = "需要完成人机验证",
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
                )
            }

            val parser = parserFactory.forEngine(source.parser.engine)
            val customRegex = source.parser.detail.infoHashRegex.takeIf { it.isNotBlank() }?.let {
                runCatching { Regex(it) }.getOrNull()
            }
            val parsed = parser.parseList(response.body, source, response.finalUrl)
            val items = parsed.map { raw ->
                val hash = raw.magnetOrHash?.let { InfoHashNormalizer.extractInfoHash(it, customRegex) }
                    ?: raw.detailUrl?.let { InfoHashNormalizer.extractInfoHash(it, customRegex) }
                    ?: ""
                val magnetUri = when {
                    hash.isNotBlank() -> InfoHashNormalizer.toMagnetUri(hash, raw.title)
                    raw.magnetOrHash?.startsWith("magnet:", ignoreCase = true) == true -> raw.magnetOrHash
                    else -> ""
                }
                MagnetItem(
                    infoHash = hash,
                    title = raw.title,
                    magnetUri = magnetUri,
                    sizeBytes = InfoHashNormalizer.parseSizeBytes(raw.sizeText),
                    sizeText = raw.sizeText,
                    dateText = raw.dateText,
                    sourceIds = listOf(source.id),
                    sourceNames = listOf(source.name),
                    detailUrl = raw.detailUrl,
                )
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
        )
    }

    companion object {
        const val DEFAULT_MAX_CONCURRENCY = 8
    }
}
