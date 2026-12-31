package com.magnetflow.core.torrent

import android.content.Context
import com.frostwire.jlibtorrent.Priority
import com.frostwire.jlibtorrent.SessionManager
import com.frostwire.jlibtorrent.SessionParams
import com.frostwire.jlibtorrent.SettingsPack
import com.frostwire.jlibtorrent.Sha1Hash
import com.frostwire.jlibtorrent.TorrentHandle
import com.frostwire.jlibtorrent.TorrentInfo
import com.magnetflow.core.database.dao.DownloadTaskDao
import com.magnetflow.core.database.entity.DownloadTaskEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.metadata.TorrentClassifier
import com.magnetflow.core.model.DownloadStatus
import com.magnetflow.core.model.TorrentFileEntry
import com.magnetflow.core.model.TorrentMetadata
import com.magnetflow.core.search.InfoHashNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JLibtorrentLocalEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadTaskDao: DownloadTaskDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val streamServer: LocalHttpStreamServer,
    private val okHttpClient: OkHttpClient,
) : TorrentEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val sessionLock = Any()
    @Volatile
    private var sessionManager: SessionManager? = null

    private val liveSpeeds = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val streamTelemetryMap = ConcurrentHashMap<String, MutableStateFlow<StreamTelemetry>>()
    private val streamReleaseJobs = ConcurrentHashMap<String, Job>()
    private val taskIdByHash = ConcurrentHashMap<String, String>()
    private val torrentInfoCache = ConcurrentHashMap<String, TorrentInfo>()
    private var tickerJob: Job? = null

    private val streamCacheDir: File by lazy {
        File(context.cacheDir, "stream_cache").apply { mkdirs() }
    }

    private val torrentCacheHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(4L, TimeUnit.SECONDS)
            .readTimeout(6L, TimeUnit.SECONDS)
            .callTimeout(7L, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    override fun warmup() {
        scope.launch {
            runCatching { ensureSession() }
        }
    }

    private fun ensureSession(): SessionManager = synchronized(sessionLock) {
        sessionManager?.let { if (it.isRunning) return it }
        val sm = SessionManager()
        val settings = SettingsPack().apply {
            setString(
                com.frostwire.jlibtorrent.swig.settings_pack.string_types.dht_bootstrap_nodes.swigValue(),
                DHT_BOOTSTRAP_NODES,
            )
            setBoolean(com.frostwire.jlibtorrent.swig.settings_pack.bool_types.enable_dht.swigValue(), true)
            setBoolean(com.frostwire.jlibtorrent.swig.settings_pack.bool_types.enable_lsd.swigValue(), true)
            setBoolean(com.frostwire.jlibtorrent.swig.settings_pack.bool_types.enable_natpmp.swigValue(), true)
            setBoolean(com.frostwire.jlibtorrent.swig.settings_pack.bool_types.enable_upnp.swigValue(), true)
            setBoolean(com.frostwire.jlibtorrent.swig.settings_pack.bool_types.announce_to_all_trackers.swigValue(), true)
            setBoolean(com.frostwire.jlibtorrent.swig.settings_pack.bool_types.announce_to_all_tiers.swigValue(), true)
            setInteger(com.frostwire.jlibtorrent.swig.settings_pack.int_types.connections_limit.swigValue(), 300)
            setInteger(com.frostwire.jlibtorrent.swig.settings_pack.int_types.active_downloads.swigValue(), 4)
        }
        sm.start(SessionParams(settings))
        sessionManager = sm
        startSpeedTicker()
        sm
    }

    private fun startSpeedTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (true) {
                delay(1_000L)
                val sm = sessionManager ?: continue
                if (!sm.isRunning) continue
                val speeds = mutableMapOf<String, Long>()
                val now = System.currentTimeMillis()
                for ((hash, taskId) in taskIdByHash) {
                    val handle = runCatching { sm.find(Sha1Hash(hash)) }.getOrNull() ?: continue
                    val status = runCatching { handle.status() }.getOrNull() ?: continue
                    val rate = status.downloadRate().toLong().coerceAtLeast(0L)
                    speeds[taskId] = rate
                    val done = status.totalWantedDone()
                    val total = status.totalWanted()
                    downloadTaskDao.updateProgress(taskId, done, total, now)
                    if (total > 0L && done >= total && status.isFinished) {
                        downloadTaskDao.updateStatus(taskId, DownloadStatus.COMPLETED.name, null, now)
                    }
                }
                liveSpeeds.value = speeds
            }
        }
    }

    override suspend fun fetchMetadata(
        infoHash: String,
        magnetUri: String,
        timeoutMs: Long,
    ): Result<TorrentMetadata> = withContext(Dispatchers.IO) {
        val hash = infoHash.trim().lowercase()
        torrentInfoCache[hash]?.let { return@withContext Result.success(toMetadata(hash, it)) }

        try {
            val baseMagnet = magnetUri.ifBlank { InfoHashNormalizer.toMagnetUri(hash) }
            val enrichedMagnet = enrichMagnetWithTrackers(hash, baseMagnet)

            val resolvedTi = raceTorrentCacheAndBep9(hash, enrichedMagnet, timeoutMs)
            if (resolvedTi != null) {
                torrentInfoCache[hash] = resolvedTi
                Result.success(toMetadata(hash, resolvedTi))
            } else {
                Result.failure(NoSuchElementException("暂未连接到做种节点（已尝试 HTTP 镜像与 BEP-9）"))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun raceTorrentCacheAndBep9(
        hash: String,
        enrichedMagnet: String,
        timeoutMs: Long,
    ): TorrentInfo? = coroutineScope {
        val winner = CompletableDeferred<TorrentInfo?>()

        val httpJob = launch {
            val fromMirror = fetchFromHttpTorrentMirrors(hash)
            if (fromMirror != null) {
                winner.complete(fromMirror)
            }
        }

        val bep9Job = launch {
            val sm = runCatching { ensureSession() }.getOrNull() ?: return@launch
            val timeoutSec = (timeoutMs / 1_000L).toInt().coerceIn(8, 30)
            val data = runCatching { sm.fetchMagnet(enrichedMagnet, timeoutSec, streamCacheDir) }.getOrNull()
            val ti = data?.let { runCatching { TorrentInfo.bdecode(it) }.getOrNull() }
            if (ti != null) {
                winner.complete(ti)
            }
        }

        val completionJob = launch {
            httpJob.join()
            bep9Job.join()
            if (!winner.isCompleted) {
                winner.complete(null)
            }
        }

        val result = winner.await()
        httpJob.cancel()
        bep9Job.cancel()
        completionJob.cancel()
        result
    }

    private suspend fun fetchFromHttpTorrentMirrors(infoHash: String): TorrentInfo? = coroutineScope {
        val upper = infoHash.uppercase()
        val urls = listOf(
            "https://itorrents.org/torrent/$upper.torrent",
            "https://btcache.me/torrent/$upper",
            "https://torrage.info/torrent.php?h=$upper",
            "https://watercache.libertycorp.org/get/$upper",
            "https://t.hash.is/${infoHash.lowercase()}.torrent",
        )
        val jobs = urls.map { url ->
            async {
                runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                        .get()
                        .build()
                    torrentCacheHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val bytes = resp.body?.bytes() ?: return@use null
                        if (bytes.size < 20 || bytes[0] != 'd'.code.toByte()) return@use null
                        TorrentInfo.bdecode(bytes)
                    }
                }.getOrNull()
            }
        }
        val remaining = jobs.toMutableList()
        while (remaining.isNotEmpty()) {
            val (finished, ti) = select {
                remaining.forEach { d ->
                    d.onAwait { res -> d to res }
                }
            }
            remaining.remove(finished)
            if (ti != null) {
                remaining.forEach { it.cancel() }
                return@coroutineScope ti
            }
        }
        null
    }

    override fun observeStreamTelemetry(infoHash: String): Flow<StreamTelemetry> {
        val hash = infoHash.trim().lowercase()
        return telemetryFlow(hash).asStateFlow()
    }

    private fun telemetryFlow(hash: String): MutableStateFlow<StreamTelemetry> =
        streamTelemetryMap.getOrPut(hash) { MutableStateFlow(StreamTelemetry(infoHash = hash)) }

    override suspend fun prepareStream(
        infoHash: String,
        magnetUri: String,
        fileIndex: Int,
    ): Result<StreamHandle> = withContext(Dispatchers.IO) {
        val hash = infoHash.trim().lowercase()
        streamReleaseJobs.remove(hash)?.cancel()
        pruneStreamCacheIfNeeded()

        val tele = telemetryFlow(hash)
        tele.value = StreamTelemetry(infoHash = hash, stage = "正在解析种子元数据…")

        val sm = ensureSession()
        val enrichedMagnet = enrichMagnetWithTrackers(hash, magnetUri.ifBlank { InfoHashNormalizer.toMagnetUri(hash) })
        val ti = torrentInfoCache[hash] ?: run {
            val fetched = fetchMetadata(hash, enrichedMagnet, timeoutMs = 25_000L)
            if (fetched.isFailure) {
                val msg = fetched.exceptionOrNull()?.message ?: "无法解析种子信息"
                tele.value = StreamTelemetry(infoHash = hash, stage = msg, error = msg)
                return@withContext Result.failure(fetched.exceptionOrNull()!!)
            }
            torrentInfoCache[hash] ?: return@withContext Result.failure(IllegalStateException("Missing TorrentInfo"))
        }

        tele.value = StreamTelemetry(infoHash = hash, stage = "正在连接做种节点…")

        val files = ti.files()
        val safeIndex = fileIndex.coerceIn(0, (files.numFiles() - 1).coerceAtLeast(0))
        val targetSaveDir = File(streamCacheDir, hash).apply { mkdirs() }
        val existingHandle = runCatching { sm.find(Sha1Hash(hash)) }.getOrNull()
        var handle = existingHandle ?: run {
            val priorities = Array(files.numFiles()) { i ->
                if (i == safeIndex) Priority.SEVEN else Priority.IGNORE
            }
            sm.download(ti, targetSaveDir, null, priorities, null, com.frostwire.jlibtorrent.swig.torrent_flags_t())
            var found: TorrentHandle? = null
            for (attempt in 0 until 20) {
                found = runCatching { sm.find(Sha1Hash(hash)) }.getOrNull()
                if (found != null) break
                delay(100L)
            }
            found
        }

        val filePath = File(targetSaveDir, files.filePath(safeIndex)).absolutePath
        val fileSize = files.fileSize(safeIndex)
        android.util.Log.d(
            "MagnetFlowStream",
            "prepareStream hash=$hash idx=$safeIndex handleFound=${handle != null} fileSize=$fileSize path=$filePath",
        )

        if (handle != null) {
            runCatching {
                PUBLIC_TRACKERS.forEach { tracker ->
                    runCatching { handle.addTracker(com.frostwire.jlibtorrent.AnnounceEntry(tracker)) }
                }
                handle.filePriority(safeIndex, Priority.SEVEN)
                handle.resume()
                handle.forceReannounce()
                prioritizeHeadAndTail(ti, handle, safeIndex)
            }
        }

        val port = streamServer.ensureStarted { reqHash, reqIdx ->
            resolveLocalTarget(reqHash, reqIdx)
        }
        tele.value = StreamTelemetry(infoHash = hash, stage = "正在缓冲首帧…")
        Result.success(
            StreamHandle(
                infoHash = hash,
                fileIndex = safeIndex,
                streamUrl = "http://127.0.0.1:$port/stream/$hash/$safeIndex",
                filePath = filePath,
                fileSize = fileSize,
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
    ): Result<String> = withContext(Dispatchers.IO) {
        val hash = infoHash.trim().lowercase()
        val taskId = "dl_${hash.take(12)}_${UUID.randomUUID().toString().take(6)}"
        val now = System.currentTimeMillis()
        val resolvedDir = resolveSaveDirectory(saveDir)
        val enrichedMagnet = enrichMagnetWithTrackers(hash, magnetUri.ifBlank { InfoHashNormalizer.toMagnetUri(hash, title) })

        val ti = torrentInfoCache[hash] ?: fetchMetadata(hash, enrichedMagnet, 25_000L).let {
            torrentInfoCache[hash]
        }
        val totalBytes = if (ti != null && selectedFileIndices.isNotEmpty()) {
            val files = ti.files()
            selectedFileIndices.distinct()
                .filter { it in 0 until files.numFiles() }
                .sumOf { files.fileSize(it) }
        } else {
            ti?.totalSize() ?: 0L
        }

        val primaryIdx = selectedFileIndices.firstOrNull() ?: 0
        downloadTaskDao.upsert(
            DownloadTaskEntity(
                id = taskId,
                infoHash = hash,
                magnetUri = enrichedMagnet,
                title = title,
                coverUrl = coverUrl,
                selectedFileIndicesJson = json.encodeToString(selectedFileIndices),
                primaryFileIndex = primaryIdx,
                saveDir = resolvedDir.absolutePath,
                downloadedBytes = 0L,
                totalBytes = totalBytes,
                status = DownloadStatus.DOWNLOADING.name,
                createdAt = now,
                updatedAt = now,
            ),
        )
        taskIdByHash[hash] = taskId

        scope.launch {
            runCatching {
                val sm = ensureSession()
                if (ti != null) {
                    val selectedSet = selectedFileIndices.toSet()
                    val priorities = Array(ti.files().numFiles()) { idx ->
                        if (selectedSet.isEmpty() || idx in selectedSet) Priority.NORMAL else Priority.IGNORE
                    }
                    sm.download(ti, resolvedDir, null, priorities, null, com.frostwire.jlibtorrent.swig.torrent_flags_t())
                } else {
                    sm.download(enrichedMagnet, resolvedDir, com.frostwire.jlibtorrent.swig.torrent_flags_t())
                }
                DownloadForegroundService.start(context, title)
            }.onFailure { err ->
                downloadTaskDao.updateStatus(taskId, DownloadStatus.ERROR.name, err.message, System.currentTimeMillis())
            }
        }

        Result.success(taskId)
    }

    override suspend fun pauseTask(taskId: String): Unit = withContext(Dispatchers.IO) {
        val task = downloadTaskDao.getById(taskId) ?: return@withContext
        downloadTaskDao.updateStatus(taskId, DownloadStatus.PAUSED.name, null, System.currentTimeMillis())
        runCatching { sessionManager?.find(Sha1Hash(task.infoHash))?.pause() }
        Unit
    }

    override suspend fun resumeTask(taskId: String): Unit = withContext(Dispatchers.IO) {
        val task = downloadTaskDao.getById(taskId) ?: return@withContext
        downloadTaskDao.updateStatus(taskId, DownloadStatus.DOWNLOADING.name, null, System.currentTimeMillis())
        taskIdByHash[task.infoHash] = taskId
        runCatching {
            val sm = ensureSession()
            val handle = sm.find(Sha1Hash(task.infoHash))
            if (handle != null) {
                handle.resume()
            } else {
                val enriched = enrichMagnetWithTrackers(task.infoHash, task.magnetUri)
                sm.download(enriched, File(task.saveDir), com.frostwire.jlibtorrent.swig.torrent_flags_t())
            }
        }
        Unit
    }

    override suspend fun pauseAll(): Unit = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        downloadTaskDao.pauseAllActive(now)
        for ((hash, _) in taskIdByHash) {
            runCatching { sessionManager?.find(Sha1Hash(hash))?.pause() }
        }
    }

    override suspend fun resumeAll(): Unit = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        downloadTaskDao.resumeAllPaused(now)
        for ((hash, _) in taskIdByHash) {
            runCatching { sessionManager?.find(Sha1Hash(hash))?.resume() }
        }
    }

    override suspend fun deleteTask(taskId: String, deleteFiles: Boolean): Unit = withContext(Dispatchers.IO) {
        val task = downloadTaskDao.getById(taskId) ?: return@withContext
        taskIdByHash.remove(task.infoHash)
        runCatching {
            val sm = sessionManager
            val handle = sm?.find(Sha1Hash(task.infoHash))
            if (sm != null && handle != null) {
                sm.remove(handle)
            }
        }
        if (deleteFiles) {
            runCatching { File(task.saveDir).deleteRecursively() }
        }
        downloadTaskDao.deleteById(taskId)
    }

    override fun observeLiveSpeeds(): StateFlow<Map<String, Long>> = liveSpeeds.asStateFlow()

    override suspend fun exportTorrentBytes(infoHash: String): ByteArray? = withContext(Dispatchers.IO) {
        torrentInfoCache[infoHash.trim().lowercase()]?.bencode()
    }

    override fun releaseStreamSoon(infoHash: String) {
        val hash = infoHash.trim().lowercase()
        streamReleaseJobs.remove(hash)?.cancel()
        streamReleaseJobs[hash] = scope.launch {
            delay(60_000L)
            if (!taskIdByHash.containsKey(hash)) {
                runCatching {
                    val sm = sessionManager
                    val handle = sm?.find(Sha1Hash(hash))
                    if (sm != null && handle != null) sm.remove(handle)
                }
            }
        }
    }

    private fun resolveLocalTarget(infoHash: String, fileIndex: Int): LocalStreamTarget? {
        val ti = torrentInfoCache[infoHash] ?: return null
        val files = ti.files()
        if (fileIndex !in 0 until files.numFiles()) return null
        val handle = runCatching { sessionManager?.find(Sha1Hash(infoHash)) }.getOrNull()
        val baseDir = handle?.savePath()?.let { File(it) } ?: File(streamCacheDir, infoHash)
        val file = File(baseDir, files.filePath(fileIndex))
        val name = files.fileName(fileIndex).lowercase()
        val mime = when {
            name.endsWith(".mp4") || name.endsWith(".m4v") -> "video/mp4"
            name.endsWith(".mkv") -> "video/x-matroska"
            name.endsWith(".webm") -> "video/webm"
            name.endsWith(".avi") -> "video/x-msvideo"
            name.endsWith(".ts") -> "video/mp2t"
            name.endsWith(".jpg") || name.endsWith(".jpeg") -> "image/jpeg"
            name.endsWith(".png") -> "image/png"
            name.endsWith(".webp") -> "image/webp"
            name.endsWith(".gif") -> "image/gif"
            else -> "application/octet-stream"
        }
        val totalFileSize = files.fileSize(fileIndex)
        val tele = telemetryFlow(infoHash)
        return LocalStreamTarget(
            file = file,
            totalSize = totalFileSize,
            contentType = mime,
            onSeekByteOffset = { byteOffset ->
                if (handle != null) {
                    runCatching {
                        val req = ti.mapFile(fileIndex, byteOffset, 1024)
                        val startPiece = req.piece()
                        val endPiece = (startPiece + 24).coerceAtMost(ti.numPieces() - 1)
                        for (p in startPiece..endPiece) {
                            handle.piecePriority(p, Priority.SEVEN)
                            handle.setPieceDeadline(p, (p - startPiece) * 60)
                        }
                    }
                }
            },
            awaitRangeReady = { offset, length ->
                if (handle == null) {
                    file.exists() && file.length() > offset
                } else {
                    val safeLen = length.coerceAtLeast(1L).coerceAtMost((totalFileSize - offset).coerceAtLeast(1L))
                    val startPiece = runCatching { ti.mapFile(fileIndex, offset, 1).piece() }.getOrDefault(0)
                    val endPiece = runCatching { ti.mapFile(fileIndex, (offset + safeLen - 1L).coerceAtLeast(offset), 1).piece() }
                        .getOrDefault(startPiece)
                    val fileEndPiece = runCatching { ti.mapFile(fileIndex, (totalFileSize - 1L).coerceAtLeast(0L), 1).piece() }
                        .getOrDefault(ti.numPieces() - 1)

                    // Prioritize sliding 24-piece window ahead of current read offset
                    val windowEnd = (startPiece + 24).coerceAtMost(fileEndPiece)
                    runCatching {
                        for (p in startPiece..windowEnd) {
                            if (!handle.havePiece(p)) {
                                handle.piecePriority(p, Priority.SEVEN)
                                handle.setPieceDeadline(p, (p - startPiece) * 60)
                            }
                        }
                    }

                    val deadlineMs = System.currentTimeMillis() + 45_000L
                    var lastLogMs = 0L
                    var ready = false
                    while (System.currentTimeMillis() < deadlineMs) {
                        val allHave = runCatching {
                            (startPiece..endPiece).all { handle.havePiece(it) }
                        }.getOrDefault(false)
                        if (allHave && file.exists() && file.length() > offset) {
                            ready = true
                            break
                        }
                        runCatching {
                            val st = handle.status()
                            val headStart = ti.mapFile(fileIndex, 0L, 1).piece()
                            val headEnd = (headStart + 11).coerceAtMost(fileEndPiece)
                            val headCount = (headEnd - headStart + 1).coerceAtLeast(1)
                            val headReady = (headStart..headEnd).count { handle.havePiece(it) }
                            val headPct = (headReady * 100) / headCount
                            val now = System.currentTimeMillis()
                            if (now - lastLogMs >= 3_000L) {
                                lastLogMs = now
                                android.util.Log.d(
                                    "MagnetFlowStream",
                                    "wait hash=${infoHash.take(8)} off=$offset p=$startPiece..$endPiece have=$allHave peers=${st.numPeers()} seeds=${st.numSeeds()} rate=${st.downloadRate()}B/s head=$headPct% exists=${file.exists()} len=${file.length()}",
                                )
                            }
                            tele.value = StreamTelemetry(
                                infoHash = infoHash,
                                stage = if (st.numPeers() == 0) "正在搜寻做种节点…" else "正在缓冲首帧 $headPct%",
                                peers = st.numPeers(),
                                seeds = st.numSeeds(),
                                downloadRateBytesPerSec = st.downloadRate().toLong().coerceAtLeast(0L),
                                bufferedHeadPct = headPct,
                            )
                        }
                        delay(120L)
                    }
                    ready
                }
            },
        )
    }

    private fun prioritizeHeadAndTail(ti: TorrentInfo, handle: TorrentHandle, fileIndex: Int) {
        val fileSize = ti.files().fileSize(fileIndex)
        if (fileSize <= 0L) return
        // 32MB sliding window ahead of start offset for fast streaming start & seek
        val headEnd = (32L * 1024L * 1024L).coerceAtMost(fileSize)
        val tailStart = (fileSize - (fileSize * 1 / 100).coerceAtLeast(1024L * 1024L)).coerceAtLeast(0L)
        val fileEndPiece = ti.mapFile(fileIndex, (fileSize - 1L).coerceAtLeast(0L), 1).piece()
            .coerceAtMost((ti.numPieces() - 1).coerceAtLeast(0))
        val headPiece = ti.mapFile(fileIndex, 0L, 1).piece()
        val headEndPiece = ti.mapFile(fileIndex, (headEnd - 1L).coerceAtLeast(0L), 1).piece()
            .coerceAtMost(fileEndPiece)
        for (p in headPiece..headEndPiece) {
            handle.piecePriority(p, Priority.SEVEN)
            handle.setPieceDeadline(p, (p - headPiece) * 100)
        }
        val tailPiece = ti.mapFile(fileIndex, tailStart, 1).piece().coerceAtMost(fileEndPiece)
        for (p in tailPiece..fileEndPiece) {
            handle.piecePriority(p, Priority.SEVEN)
            handle.setPieceDeadline(p, 400 + (p - tailPiece) * 80)
        }
    }

    private suspend fun pruneStreamCacheIfNeeded() {
        val maxBytes = preferencesRepository.preferences.first().cacheSizeMb.toLong() * 1024L * 1024L
        val entries = streamCacheDir.listFiles().orEmpty().sortedBy { it.lastModified() }
        var total = entries.sumOf { directorySize(it) }
        for (entry in entries) {
            if (total <= maxBytes) break
            if (entry.name in taskIdByHash.values) continue
            val size = directorySize(entry)
            if (entry.deleteRecursively()) total -= size
        }
    }

    private fun directorySize(file: File): Long =
        if (file.isFile) file.length() else file.listFiles().orEmpty().sumOf { directorySize(it) }

    private fun resolveSaveDirectory(raw: String): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        val sanitized = raw.trim().trimStart('/').ifBlank { "Download/MagnetFlow" }
        return File(base, sanitized).apply { mkdirs() }
    }

    private fun toMetadata(hash: String, ti: TorrentInfo): TorrentMetadata {
        val storage = ti.files()
        val fileList = (0 until storage.numFiles()).map { idx ->
            TorrentFileEntry(
                index = idx,
                path = storage.filePath(idx),
                name = storage.fileName(idx),
                sizeBytes = storage.fileSize(idx),
            )
        }
        return TorrentMetadata(
            infoHash = hash,
            title = ti.name().ifBlank { hash },
            totalSizeBytes = ti.totalSize(),
            fileCount = fileList.size,
            primaryType = TorrentClassifier.classify(fileList),
            files = fileList,
            resolvedTier = 2,
            cachedAt = System.currentTimeMillis(),
        )
    }

    companion object {
        const val DHT_BOOTSTRAP_NODES =
            "router.bittorrent.com:6881,router.utorrent.com:6881,dht.transmissionbt.com:6881,dht.aelitis.com:6881"

        val PUBLIC_TRACKERS = listOf(
            "udp://tracker.opentrackr.org:1337/announce",
            "udp://open.stealth.si:80/announce",
            "udp://tracker.torrent.eu.org:451/announce",
            "udp://exodus.desync.com:6969/announce",
            "udp://tracker.moeking.me:6969/announce",
            "udp://tracker.openbittorrent.com:6969/announce",
            "udp://opentracker.i2p.rocks:6969/announce",
            "udp://tracker.dler.org:6969/announce",
            "udp://open.demonii.com:1337/announce",
            "udp://explodie.org:6969/announce",
            "udp://tracker.tiny-vps.com:6969/announce",
            "udp://tracker.bittor.pw:1337/announce",
            "http://tracker.opentrackr.org:1337/announce",
            "https://tracker.tamersunion.org:443/announce",
            "https://tracker.gbitt.info:443/announce",
            "http://open.acgnxtracker.com:80/announce",
            "https://opentracker.i2p.rocks:443/announce",
            "udp://p4p.arenabg.com:1337/announce",
            "udp://tracker.internetwarriors.net:1337/announce",
            "udp://tracker.leechers-paradise.org:6969/announce",
            "udp://tracker.coppersurfer.tk:6969/announce",
            "udp://tracker.cyberia.is:6969/announce",
            "udp://tracker.auctor.tv:6969/announce",
            "udp://retracker01-msk-virt.corbina.net:80/announce",
            "http://tracker.openbittorrent.com:80/announce",
        )

        fun enrichMagnetWithTrackers(infoHash: String, rawMagnet: String): String {
            val base = rawMagnet.ifBlank { InfoHashNormalizer.toMagnetUri(infoHash) }
            val existingLower = base.lowercase()
            val sb = StringBuilder(base)
            for (tracker in PUBLIC_TRACKERS) {
                val encoded = URLEncoder.encode(tracker, "UTF-8")
                if (!existingLower.contains(encoded.lowercase()) && !existingLower.contains(tracker.lowercase())) {
                    sb.append("&tr=").append(encoded)
                }
            }
            return sb.toString()
        }
    }
}
