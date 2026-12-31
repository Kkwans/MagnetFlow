package com.magnetflow.core.torrent

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondOutputStream
import io.ktor.server.routing.get
import io.ktor.server.routing.head
import io.ktor.server.routing.routing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import javax.inject.Inject
import javax.inject.Singleton

data class LocalStreamTarget(
    val file: File,
    val totalSize: Long,
    val contentType: String,
    val onSeekByteOffset: (Long) -> Unit = {},
    val awaitRangeReady: suspend (offset: Long, length: Long) -> Boolean = { _, _ -> true },
)

@Singleton
class LocalHttpStreamServer @Inject constructor() {
    private var server: EmbeddedServer<*, *>? = null
    private var port: Int = 0
    private var resolver: ((String, Int) -> LocalStreamTarget?)? = null

    @Synchronized
    fun ensureStarted(targetResolver: (infoHash: String, fileIndex: Int) -> LocalStreamTarget?): Int {
        resolver = targetResolver
        if (server != null && port > 0) return port

        val freePort = java.net.ServerSocket(0).use { it.localPort }
        val instance = embeddedServer(CIO, host = "127.0.0.1", port = freePort) {
            routing {
                head("/stream/{infoHash}/{fileIndex}") {
                    val hash = call.parameters["infoHash"].orEmpty().lowercase()
                    val index = call.parameters["fileIndex"]?.toIntOrNull() ?: 0
                    val target = resolver?.invoke(hash, index)
                    if (target == null || target.totalSize <= 0L) {
                        call.respond(HttpStatusCode.NotFound)
                        return@head
                    }
                    // Always return 200 OK with full size even before the first piece hits disk
                    call.response.header(HttpHeaders.AcceptRanges, "bytes")
                    call.response.header(HttpHeaders.ContentLength, target.totalSize.toString())
                    call.response.header(HttpHeaders.ContentType, target.contentType)
                    call.respond(HttpStatusCode.OK)
                }

                get("/stream/{infoHash}/{fileIndex}") {
                    val hash = call.parameters["infoHash"].orEmpty().lowercase()
                    val index = call.parameters["fileIndex"]?.toIntOrNull() ?: 0
                    val target = resolver?.invoke(hash, index)
                    if (target == null) {
                        call.respond(HttpStatusCode.NotFound)
                        return@get
                    }

                    val totalSize = target.totalSize.coerceAtLeast(target.file.length())
                    val rangeHeader = call.request.headers[HttpHeaders.Range]
                    val range = ByteRangeParser.parse(rangeHeader, totalSize)
                    val contentType = runCatching { ContentType.parse(target.contentType) }
                        .getOrDefault(ContentType.Application.OctetStream)

                    call.response.header(HttpHeaders.AcceptRanges, "bytes")

                    if (rangeHeader != null && range == null) {
                        call.response.header(HttpHeaders.ContentRange, "bytes */$totalSize")
                        call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
                        return@get
                    }

                    val start = range?.start ?: 0L
                    val end = range?.endInclusive ?: (totalSize - 1L).coerceAtLeast(0L)
                    val length = if (totalSize > 0L) (end - start + 1L) else 0L

                    target.onSeekByteOffset(start)

                    // Wait for the initial chunk BEFORE opening RandomAccessFile or replying
                    // so libmpv / ExoPlayer NEVER get 404 or read sparse zero bytes!
                    val initialReady = target.awaitRangeReady(start, minOf(length, 256L * 1024L))
                    if (!initialReady || !target.file.exists()) {
                        call.respond(HttpStatusCode.GatewayTimeout, "Stream piece timeout")
                        return@get
                    }

                    call.response.header(HttpHeaders.ContentLength, length.toString())
                    if (range != null) {
                        call.response.header(HttpHeaders.ContentRange, "bytes $start-$end/$totalSize")
                    }

                    val status = if (range != null) HttpStatusCode.PartialContent else HttpStatusCode.OK
                    call.respondOutputStream(contentType = contentType, status = status) {
                        withContext(Dispatchers.IO) {
                            RandomAccessFile(target.file, "r").use { raf ->
                                var currentOffset = start
                                val buffer = ByteArray(64 * 1024)
                                var remaining = length
                                while (remaining > 0L) {
                                    val toRead = minOf(remaining, buffer.size.toLong()).toInt()
                                    val chunkReady = target.awaitRangeReady(currentOffset, toRead.toLong())
                                    if (!chunkReady) break
                                    raf.seek(currentOffset)
                                    val read = raf.read(buffer, 0, toRead)
                                    if (read <= 0) break
                                    write(buffer, 0, read)
                                    currentOffset += read
                                    remaining -= read
                                }
                            }
                        }
                    }
                }
            }
        }
        instance.start(wait = false)
        port = freePort
        server = instance
        return port
    }

    fun streamUrl(infoHash: String, fileIndex: Int): String =
        "http://127.0.0.1:$port/stream/${infoHash.lowercase()}/$fileIndex"

    @Synchronized
    fun stop() {
        server?.stop(gracePeriodMillis = 200L, timeoutMillis = 500L)
        server = null
        port = 0
    }
}
