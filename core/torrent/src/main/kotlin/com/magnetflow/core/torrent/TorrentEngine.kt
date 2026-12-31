package com.magnetflow.core.torrent

import com.magnetflow.core.model.TorrentMetadata
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

data class StreamHandle(
    val infoHash: String,
    val fileIndex: Int,
    val streamUrl: String,
    val filePath: String?,
    val fileSize: Long,
)

data class StreamTelemetry(
    val infoHash: String = "",
    val stage: String = "",
    val peers: Int = 0,
    val seeds: Int = 0,
    val downloadRateBytesPerSec: Long = 0L,
    val bufferedHeadPct: Int = 0,
    val error: String? = null,
)

interface TorrentEngine {
    fun warmup() = Unit

    suspend fun fetchMetadata(
        infoHash: String,
        magnetUri: String,
        timeoutMs: Long = 25_000L,
    ): Result<TorrentMetadata>

    suspend fun prepareStream(
        infoHash: String,
        magnetUri: String,
        fileIndex: Int,
    ): Result<StreamHandle>

    fun observeStreamTelemetry(infoHash: String): Flow<StreamTelemetry> = emptyFlow()

    suspend fun startSelectiveDownload(
        infoHash: String,
        magnetUri: String,
        title: String,
        coverUrl: String?,
        selectedFileIndices: List<Int>,
        saveDir: String,
    ): Result<String>

    suspend fun pauseTask(taskId: String)
    suspend fun resumeTask(taskId: String)
    suspend fun pauseAll()
    suspend fun resumeAll()
    suspend fun deleteTask(taskId: String, deleteFiles: Boolean)
    fun observeLiveSpeeds(): StateFlow<Map<String, Long>>
    suspend fun exportTorrentBytes(infoHash: String): ByteArray?
    fun releaseStreamSoon(infoHash: String)
}
