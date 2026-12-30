package com.magnetflow.core.metadata

import com.magnetflow.core.database.dao.TorrentMetadataCacheDao
import com.magnetflow.core.database.entity.TorrentMetadataCacheEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.MediaCategory
import com.magnetflow.core.model.TorrentFileEntry
import com.magnetflow.core.model.TorrentMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MetadataOrchestrator @Inject constructor(
    private val cacheDao: TorrentMetadataCacheDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val whatsLinkProvider: WhatsLinkMetadataProvider,
    private val customCloudProvider: CustomCloudMetadataProvider,
    private val bep9Fetcher: TorrentMetadataFetcher,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val bep9Semaphore = Semaphore(MAX_BEP9_CONCURRENCY)

    suspend fun resolve(
        infoHash: String,
        magnetUri: String,
        requireFileTree: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): Result<TorrentMetadata> {
        val normalized = infoHash.trim().lowercase()
        if (normalized.isEmpty()) {
            return Result.failure(IllegalArgumentException("Blank InfoHash"))
        }

        // Tier 0: Local Room cache (30-day TTL)
        val cached = cacheDao.getByHash(normalized)?.toDomain()?.withSingleFileFallbackIfNeeded()
        val isFresh = cached != null && (nowMs - cached.cachedAt) <= CACHE_TTL_MS
        if (isFresh && (!requireFileTree || cached.files.isNotEmpty())) {
            return Result.success(cached.copy(resolvedTier = 0))
        }

        // Tier 3: Optional custom cloud server (highest remote priority when configured)
        val cloudUrl = runCatching { preferencesRepository.preferences.first().customCloudUrl }.getOrDefault("")
        if (cloudUrl.isNotBlank()) {
            val cloudResult = customCloudProvider.fetchMetadata(cloudUrl, normalized)
            if (cloudResult.isSuccess) {
                val meta = cloudResult.getOrThrow()
                if (!requireFileTree || meta.files.isNotEmpty()) {
                    persist(meta)
                    return Result.success(meta)
                }
            }
        }

        // Tier 1: WhatsLink fast preview API (returns screenshots & count)
        var previewFallback: TorrentMetadata? = cached
        if (!requireFileTree || cached?.previewUrls.isNullOrEmpty()) {
            val wlResult = try {
                whatsLinkProvider.fetchMetadata(normalized, magnetUri)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
            if (wlResult.isSuccess) {
                val meta = wlResult.getOrThrow().withSingleFileFallbackIfNeeded()
                previewFallback = meta
                persist(meta)
                if (!requireFileTree || meta.files.isNotEmpty()) {
                    return Result.success(meta)
                }
            }
        }

        // Tier 2: Built-in jlibtorrent BEP-9 ut_metadata fallback (max 3 concurrent, 6s timeout)
        val bep9Result = bep9Semaphore.withPermit {
            try {
                bep9Fetcher.fetchViaBep9(normalized, magnetUri, timeoutMs = BEP9_TIMEOUT_MS)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

        if (bep9Result.isSuccess) {
            val bep9 = bep9Result.getOrThrow()
            val merged = bep9.copy(
                previewUrls = if (bep9.previewUrls.isNotEmpty()) bep9.previewUrls else previewFallback?.previewUrls.orEmpty(),
                primaryType = if (bep9.files.isNotEmpty()) TorrentClassifier.classify(bep9.files) else bep9.primaryType,
                resolvedTier = 2,
                cachedAt = nowMs,
            )
            persist(merged)
            return Result.success(merged)
        }

        return previewFallback?.withSingleFileFallbackIfNeeded()?.let { Result.success(it) }
            ?: bep9Result
    }

    private fun TorrentMetadata.withSingleFileFallbackIfNeeded(): TorrentMetadata {
        if (files.isNotEmpty()) return this
        if (fileCount <= 1 && title.isNotBlank() && totalSizeBytes > 0L) {
            val synthesized = listOf(
                TorrentFileEntry(
                    index = 0,
                    path = title,
                    name = title,
                    sizeBytes = totalSizeBytes,
                ),
            )
            return copy(
                fileCount = 1,
                files = synthesized,
                primaryType = if (primaryType == MediaCategory.OTHER) TorrentClassifier.classify(synthesized) else primaryType,
            )
        }
        return this
    }

    suspend fun getCachedOnly(infoHash: String): TorrentMetadata? =
        cacheDao.getByHash(infoHash.trim().lowercase())?.toDomain()

    private suspend fun persist(meta: TorrentMetadata) {
        cacheDao.upsert(
            TorrentMetadataCacheEntity(
                infoHash = meta.infoHash.lowercase(),
                title = meta.title,
                totalSizeBytes = meta.totalSizeBytes,
                fileCount = if (meta.fileCount > 0) meta.fileCount else meta.files.size,
                primaryType = meta.primaryType.name,
                fileTreeJson = json.encodeToString(meta.files),
                previewUrlsJson = json.encodeToString(meta.previewUrls),
                spriteWebpPath = meta.spriteWebpPath,
                spriteTimestampsJson = json.encodeToString(meta.spriteTimestampsMs),
                resolvedTier = meta.resolvedTier,
                cachedAt = meta.cachedAt,
            ),
        )
    }

    private fun TorrentMetadataCacheEntity.toDomain(): TorrentMetadata {
        val category = runCatching { MediaCategory.valueOf(primaryType) }.getOrDefault(MediaCategory.OTHER)
        val files = runCatching { json.decodeFromString<List<TorrentFileEntry>>(fileTreeJson) }.getOrDefault(emptyList())
        val previews = runCatching { json.decodeFromString<List<String>>(previewUrlsJson) }.getOrDefault(emptyList())
        val stamps = runCatching { json.decodeFromString<List<Long>>(spriteTimestampsJson) }.getOrDefault(emptyList())
        return TorrentMetadata(
            infoHash = infoHash,
            title = title,
            totalSizeBytes = totalSizeBytes,
            fileCount = fileCount,
            primaryType = category,
            files = files,
            previewUrls = previews,
            spriteWebpPath = spriteWebpPath,
            spriteTimestampsMs = stamps,
            resolvedTier = resolvedTier,
            cachedAt = cachedAt,
        )
    }

    companion object {
        const val CACHE_TTL_MS = 30L * 24L * 60L * 60L * 1_000L
        const val MAX_BEP9_CONCURRENCY = 3
        const val BEP9_TIMEOUT_MS = 6_000L
    }
}
