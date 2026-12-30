package com.magnetflow.core.torrent

import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.metadata.TorrentClassifier
import com.magnetflow.core.model.TorrentFileEntry
import com.magnetflow.core.model.TorrentMetadata
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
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

@Singleton
class RemoteTorrServerEngine @Inject constructor(
    private val httpFetcher: HttpFetcher,
    private val preferencesRepository: AppPreferencesRepository,
) : TorrentEngine {
    private val json = Json { ignoreUnknownKeys = true }
    private val speeds = MutableStateFlow<Map<String, Long>>(emptyMap())

    override suspend fun fetchMetadata(
        infoHash: String,
        magnetUri: String,
        timeoutMs: Long,
    ): Result<TorrentMetadata> {
        val base = preferencesRepository.preferences.first().torrServerUrl.trim().trimEnd('/')
        if (base.isEmpty()) return Result.failure(IllegalStateException("未配置远程 TorrServer 地址"))
        return try {
            val encoded = URLEncoder.encode(magnetUri, "UTF-8")
            val response = httpFetcher.execute(
                HttpRequest(url = "$base/stream/fname?link=$encoded&stat", timeoutMs = timeoutMs),
            )
            if (response.statusCode !in 200..299) {
                return Result.failure(IllegalStateException("TorrServer HTTP ${response.statusCode}"))
            }
            val root = json.parseToJsonElement(response.body) as? JsonObject
                ?: return Result.failure(IllegalStateException("Invalid TorrServer JSON"))
            val stats = (root["file_stats"] as? JsonArray).orEmpty().mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val id = (obj["id"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
                val path = (obj["path"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val length = (obj["length"] as? JsonPrimitive)?.longOrNull ?: 0L
                TorrentFileEntry(index = id - 1, path = path, name = path.substringAfterLast('/'), sizeBytes = length)
            }
            Result.success(
                TorrentMetadata(
                    infoHash = infoHash.lowercase(),
                    title = (root["title"] as? JsonPrimitive)?.contentOrNull ?: infoHash,
                    totalSizeBytes = stats.sumOf { it.sizeBytes },
                    fileCount = stats.size,
                    primaryType = TorrentClassifier.classify(stats),
                    files = stats,
                    resolvedTier = 2,
                    cachedAt = System.currentTimeMillis(),
                ),
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun prepareStream(infoHash: String, magnetUri: String, fileIndex: Int): Result<StreamHandle> {
        val base = preferencesRepository.preferences.first().torrServerUrl.trim().trimEnd('/')
        if (base.isEmpty()) return Result.failure(IllegalStateException("未配置远程 TorrServer 地址"))
        val encoded = URLEncoder.encode(magnetUri, "UTF-8")
        return Result.success(
            StreamHandle(
                infoHash = infoHash.lowercase(),
                fileIndex = fileIndex,
                streamUrl = "$base/stream?link=$encoded&index=${fileIndex + 1}&play",
                filePath = null,
                fileSize = 0L,
            ),
        )
    }

    override suspend fun startSelectiveDownload(
        infoHash: String,
        magnetUri: String,
        title: String,
        coverUrl: String?,
        selectedFileIndices: List<Int>,
        saveDir: String,
    ): Result<String> = Result.failure(UnsupportedOperationException("远程 TorrServer 模式下请使用本地引擎下载"))

    override suspend fun pauseTask(taskId: String) = Unit
    override suspend fun resumeTask(taskId: String) = Unit
    override suspend fun pauseAll() = Unit
    override suspend fun resumeAll() = Unit
    override suspend fun deleteTask(taskId: String, deleteFiles: Boolean) = Unit
    override fun observeLiveSpeeds(): StateFlow<Map<String, Long>> = speeds
    override suspend fun exportTorrentBytes(infoHash: String): ByteArray? = null
    override fun releaseStreamSoon(infoHash: String) = Unit
}
