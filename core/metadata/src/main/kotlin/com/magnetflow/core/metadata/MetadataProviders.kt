package com.magnetflow.core.metadata

import com.magnetflow.core.model.MediaCategory
import com.magnetflow.core.model.TorrentMetadata
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

interface MetadataProvider {
    val providerId: String
    val tier: Int
    suspend fun fetchMetadata(infoHash: String, magnetUri: String): Result<TorrentMetadata>
}

interface TorrentMetadataFetcher {
    suspend fun fetchViaBep9(infoHash: String, magnetUri: String, timeoutMs: Long = 25_000L): Result<TorrentMetadata>
}

@Singleton
class WhatsLinkMetadataProvider @Inject constructor(
    private val httpFetcher: HttpFetcher,
) : MetadataProvider {
    override val providerId: String = "whatslink"
    override val tier: Int = 1

    private val json = Json { ignoreUnknownKeys = true }
    private val rateMutex = Mutex()
    private var lastRequestAtMs = 0L

    override suspend fun fetchMetadata(infoHash: String, magnetUri: String): Result<TorrentMetadata> {
        return try {
            awaitRateSlot()
            val encoded = URLEncoder.encode(magnetUri, "UTF-8")
            val url = "https://whatslink.info/api/v1/link?url=$encoded"
            var response = httpFetcher.execute(
                HttpRequest(url = url, timeoutMs = 6_000L, useCookieJar = false),
            )
            if (response.statusCode == 429) {
                delay(1_200L)
                awaitRateSlot()
                response = httpFetcher.execute(
                    HttpRequest(url = url, timeoutMs = 6_000L, useCookieJar = false),
                )
            }
            if (response.statusCode !in 200..299 || response.body.isBlank()) {
                return Result.failure(IllegalStateException("WhatsLink HTTP ${response.statusCode}"))
            }

            val root = json.parseToJsonElement(response.body) as? JsonObject
                ?: return Result.failure(IllegalStateException("Invalid JSON"))
            val name = (root["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val size = (root["size"] as? JsonPrimitive)?.longOrNull ?: 0L
            val count = (root["count"] as? JsonPrimitive)?.intOrNull ?: 0
            val fileType = (root["file_type"] as? JsonPrimitive)?.contentOrNull.orEmpty().lowercase()
            val screenshots = (root["screenshots"] as? JsonArray)?.mapNotNull { elem ->
                ((elem as? JsonObject)?.get("screenshot") as? JsonPrimitive)?.contentOrNull
            }.orEmpty()

            if (name.isBlank() && count == 0 && screenshots.isEmpty()) {
                return Result.failure(NoSuchElementException("WhatsLink has no metadata for $infoHash"))
            }

            val category = when {
                fileType.contains("video") -> MediaCategory.VIDEO
                fileType.contains("image") -> MediaCategory.IMAGE
                fileType.contains("audio") -> MediaCategory.AUDIO
                fileType.contains("archive") -> MediaCategory.ARCHIVE
                else -> MediaCategory.OTHER
            }

            Result.success(
                TorrentMetadata(
                    infoHash = infoHash.lowercase(),
                    title = name.ifBlank { infoHash },
                    totalSizeBytes = size,
                    fileCount = count,
                    primaryType = category,
                    files = emptyList(),
                    previewUrls = screenshots,
                    resolvedTier = tier,
                    cachedAt = System.currentTimeMillis(),
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun awaitRateSlot() {
        rateMutex.withLock {
            val now = System.currentTimeMillis()
            val waitMs = MIN_INTERVAL_MS - (now - lastRequestAtMs)
            if (waitMs > 0L) delay(waitMs)
            lastRequestAtMs = System.currentTimeMillis()
        }
    }

    companion object {
        // Smooth token bucket (~4.5 req/s with 429 backoff)
        private const val MIN_INTERVAL_MS = 120L
    }
}

@Singleton
class CustomCloudMetadataProvider @Inject constructor(
    private val httpFetcher: HttpFetcher,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchMetadata(baseUrl: String, infoHash: String): Result<TorrentMetadata> {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isEmpty()) return Result.failure(IllegalArgumentException("Cloud URL not set"))
        return try {
            val response = httpFetcher.execute(
                HttpRequest(url = "$cleanBase/api/v1/metadata/${infoHash.lowercase()}", timeoutMs = 4_000L),
            )
            if (response.statusCode !in 200..299 || response.body.isBlank()) {
                return Result.failure(IllegalStateException("Cloud HTTP ${response.statusCode}"))
            }
            val parsed = json.decodeFromString<TorrentMetadata>(response.body)
            Result.success(parsed.copy(resolvedTier = 3, cachedAt = System.currentTimeMillis()))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
