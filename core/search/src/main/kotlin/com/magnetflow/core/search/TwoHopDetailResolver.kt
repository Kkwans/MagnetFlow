package com.magnetflow.core.search

import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import kotlinx.coroutines.CancellationException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class ResolvedMagnet(
    val infoHash: String,
    val magnetUri: String,
    val usedNetwork: Boolean,
)

@Singleton
class TwoHopDetailResolver @Inject constructor(
    private val httpFetcher: HttpFetcher,
    private val parserFactory: RuleParserFactory,
) {
    private val cache = ConcurrentHashMap<String, ResolvedMagnet>()

    suspend fun resolve(
        source: SearchSourceV2,
        detailUrl: String,
        activeMirror: String? = null,
        displayName: String? = null,
    ): Result<ResolvedMagnet> {
        val cleanUrl = detailUrl.trim()
        if (cleanUrl.isEmpty()) return Result.failure(IllegalArgumentException("Empty detail URL"))

        cache[cleanUrl]?.let { return Result.success(it) }

        val customRegex = source.parser.detail.infoHashRegex.takeIf { it.isNotBlank() }?.let {
            runCatching { Regex(it) }.getOrNull()
        }

        // Zero-request shortcut: most torrent sites embed the 40-char hash directly in detailUrl
        InfoHashNormalizer.extractInfoHash(cleanUrl, customRegex)?.let { hash ->
            val resolved = ResolvedMagnet(
                infoHash = hash,
                magnetUri = InfoHashNormalizer.toMagnetUri(hash, displayName),
                usedNetwork = false,
            )
            cache[cleanUrl] = resolved
            return Result.success(resolved)
        }

        return try {
            val baseOrigin = activeMirror?.takeIf { it.isNotBlank() }
                ?: source.mirrors.firstOrNull { it.isNotBlank() }
                ?: UrlTemplateBuilder.extractOrigin(source.request.searchUrlTemplate)
            val targetUrl = UrlTemplateBuilder.resolveUrl(baseOrigin, cleanUrl)
            val response = httpFetcher.execute(
                HttpRequest(
                    url = targetUrl,
                    method = "GET",
                    headers = source.request.headers,
                    timeoutMs = source.request.timeoutMs,
                    useCookieJar = source.request.antiBot.useCookieJar,
                ),
            )
            val decodedBody = HtmlObfuscationDecoder.decode(response.body)
            if (CloudflareDetector.isBlocked(response.statusCode, decodedBody)) {
                return Result.failure(IllegalStateException("CF_BLOCKED"))
            }
            if (response.statusCode !in 200..299) {
                return Result.failure(IllegalStateException("HTTP ${response.statusCode}"))
            }

            val parser = parserFactory.forEngine(source.parser.engine)
            val extracted = parser.parseDetailMagnet(decodedBody, source)
                ?: InfoHashNormalizer.extractInfoHash(decodedBody, customRegex)
                ?: return Result.failure(NoSuchElementException("Magnet not found on detail page"))
            val normalizedHash = InfoHashNormalizer.extractInfoHash(extracted, customRegex)
                ?: return Result.failure(NoSuchElementException("Invalid InfoHash on detail page"))

            val resolved = ResolvedMagnet(
                infoHash = normalizedHash,
                magnetUri = InfoHashNormalizer.toMagnetUri(normalizedHash, displayName),
                usedNetwork = true,
            )
            cache[cleanUrl] = resolved
            Result.success(resolved)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
