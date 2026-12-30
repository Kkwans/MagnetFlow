package com.magnetflow.core.metadata

import com.magnetflow.core.database.dao.TorrentMetadataCacheDao
import com.magnetflow.core.database.entity.TorrentMetadataCacheEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.MediaCategory
import com.magnetflow.core.model.TorrentFileEntry
import com.magnetflow.core.model.TorrentMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

data class MetadataProgress(
    val metadata: TorrentMetadata?,
    val isLoadingFileTree: Boolean,
    val fileTreeError: String? = null,
)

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

    fun resolveProgressive(
        infoHash: String,
        magnetUri: String,
        requireFileTree: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
    ): Flow<MetadataProgress> = flow {
        val normalized = infoHash.trim().lowercase()
        if (normalized.isEmpty()) {
            emit(MetadataProgress(metadata = null, isLoadingFileTree = false, fileTreeError = "无效的 InfoHash"))
            return@flow
        }

        // Tier 0: Local Room cache (30-day TTL)
        val cached = cacheDao.getByHash(normalized)?.toDomain()?.withSingleFileFallbackIfNeeded()
        val isFresh = cached != null && (nowMs - cached.cachedAt) <= CACHE_TTL_MS
        if (isFresh && (!requireFileTree || cached.files.isNotEmpty())) {
            emit(MetadataProgress(metadata = cached.copy(resolvedTier = 0), isLoadingFileTree = false))
            return@flow
        }

        var previewFallback: TorrentMetadata? = cached
        if (cached != null) {
            emit(
                MetadataProgress(
                    metadata = cached,
                    isLoadingFileTree = requireFileTree && cached.files.isEmpty(),
                ),
            )
        }

        // Tier 3: Optional custom cloud server
        val cloudUrl = runCatching { preferencesRepository.preferences.first().customCloudUrl }.getOrDefault("")
        if (cloudUrl.isNotBlank()) {
            val cloudResult = customCloudProvider.fetchMetadata(cloudUrl, normalized)
            if (cloudResult.isSuccess) {
                val meta = cloudResult.getOrThrow().withSingleFileFallbackIfNeeded()
                persist(meta)
                previewFallback = meta
                if (!requireFileTree || meta.files.isNotEmpty()) {
                    emit(MetadataProgress(metadata = meta, isLoadingFileTree = false))
                    return@flow
                }
            }
        }

        // Tier 1: WhatsLink fast preview API (returns title, size, count & screenshots)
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
                val needsMoreFiles = requireFileTree && meta.files.isEmpty()
                emit(MetadataProgress(metadata = meta, isLoadingFileTree = needsMoreFiles))
                if (!needsMoreFiles) return@flow
            }
        }

        // Tier 2: Race HTTP .torrent mirrors + jlibtorrent BEP-9 (25s timeout)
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
            emit(MetadataProgress(metadata = merged, isLoadingFileTree = false))
        } else {
            val fallback = previewFallback?.withSingleFileFallbackIfNeeded()
            if (fallback != null && fallback.files.isNotEmpty()) {
                emit(MetadataProgress(metadata = fallback, isLoadingFileTree = false))
            } else {
                emit(
                    MetadataProgress(
                        metadata = fallback,
                        isLoadingFileTree = false,
                        fileTreeError = if (fallback != null) {
                            "暂未连接到做种节点，无法读取文件列表"
                        } else {
                            bep9Result.exceptionOrNull()?.message ?: "无法解析种子元数据"
                        },
                    ),
                )
            }
        }
    }

    suspend fun resolve(
        infoHash: String,
        magnetUri: String,
        requireFileTree: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): Result<TorrentMetadata> {
        var last: MetadataProgress? = null
        resolveProgressive(infoHash, magnetUri, requireFileTree, nowMs).collect { progress ->
            last = progress
        }
        val finalMeta = last?.metadata
        return if (finalMeta != null) {
            Result.success(finalMeta)
        } else {
            Result.failure(NoSuchElementException(last?.fileTreeError ?: "无法解析种子元数据"))
        }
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
        const val BEP9_TIMEOUT_MS = 25_000L
    }
}
