package com.magnetflow.core.torrent

import com.magnetflow.core.model.TorrentMetadata
import kotlinx.coroutines.flow.StateFlow

data class StreamHandle(
    val infoHash: String,
    val fileIndex: Int,
    val streamUrl: String,
    val filePath: String?,
    val fileSize: Long,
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
