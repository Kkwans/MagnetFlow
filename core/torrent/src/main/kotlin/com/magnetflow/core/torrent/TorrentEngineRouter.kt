package com.magnetflow.core.torrent

import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.metadata.TorrentMetadataFetcher
import com.magnetflow.core.model.TorrentEngineType
import com.magnetflow.core.model.TorrentMetadata
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TorrentEngineRouter @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
    private val localEngine: JLibtorrentLocalEngine,
    private val remoteEngine: RemoteTorrServerEngine,
) : TorrentEngine, TorrentMetadataFetcher {

    private suspend fun activeEngine(): TorrentEngine {
        val prefs = preferencesRepository.preferences.first()
        return if (prefs.torrentEngine == TorrentEngineType.REMOTE_TORRSERVER && prefs.torrServerUrl.isNotBlank()) {
            remoteEngine
        } else {
            localEngine
        }
    }

    override fun warmup() {
        localEngine.warmup()
    }

    override suspend fun fetchViaBep9(infoHash: String, magnetUri: String, timeoutMs: Long): Result<TorrentMetadata> =
        activeEngine().fetchMetadata(infoHash, magnetUri, timeoutMs)

    override suspend fun fetchMetadata(infoHash: String, magnetUri: String, timeoutMs: Long): Result<TorrentMetadata> =
        activeEngine().fetchMetadata(infoHash, magnetUri, timeoutMs)

    override suspend fun prepareStream(infoHash: String, magnetUri: String, fileIndex: Int): Result<StreamHandle> =
        activeEngine().prepareStream(infoHash, magnetUri, fileIndex)

    override fun observeStreamTelemetry(infoHash: String): Flow<StreamTelemetry> =
        localEngine.observeStreamTelemetry(infoHash)

    override suspend fun startSelectiveDownload(
        infoHash: String,
        magnetUri: String,
        title: String,
        coverUrl: String?,
        selectedFileIndices: List<Int>,
        saveDir: String,
    ): Result<String> = localEngine.startSelectiveDownload(infoHash, magnetUri, title, coverUrl, selectedFileIndices, saveDir)

    override suspend fun pauseTask(taskId: String) = localEngine.pauseTask(taskId)
    override suspend fun resumeTask(taskId: String) = localEngine.resumeTask(taskId)
    override suspend fun pauseAll() = localEngine.pauseAll()
    override suspend fun resumeAll() = localEngine.resumeAll()
    override suspend fun deleteTask(taskId: String, deleteFiles: Boolean) = localEngine.deleteTask(taskId, deleteFiles)
    override fun observeLiveSpeeds(): StateFlow<Map<String, Long>> = localEngine.observeLiveSpeeds()
    override suspend fun exportTorrentBytes(infoHash: String): ByteArray? = localEngine.exportTorrentBytes(infoHash)
    override fun releaseStreamSoon(infoHash: String) = localEngine.releaseStreamSoon(infoHash)
}
