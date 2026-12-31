package com.magnetflow.core.model

import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory handoff store for rich navigation payloads (raw 400+ char magnet URIs,
 * titles, sizes, source names) so Navigation Compose route paths stay short and
 * free of illegal `?`/`&`/`=`/`%2F` characters that caused 100% crashes in rc.2.
 */
data class MagnetNavPayload(
    val infoHash: String,
    val magnetUri: String,
    val title: String = "",
    val sizeBytes: Long = 0L,
    val sourceName: String = "",
)

object MagnetNavPayloadStore {
    private val store = ConcurrentHashMap<String, MagnetNavPayload>()

    fun put(infoHash: String, magnetUri: String, title: String = "", sizeBytes: Long = 0L, sourceName: String = "") {
        val key = infoHash.trim().lowercase()
        if (key.isEmpty()) return
        val existing = store[key]
        store[key] = MagnetNavPayload(
            infoHash = key,
            magnetUri = magnetUri.ifBlank { existing?.magnetUri.orEmpty() },
            title = title.ifBlank { existing?.title.orEmpty() },
            sizeBytes = if (sizeBytes > 0L) sizeBytes else (existing?.sizeBytes ?: 0L),
            sourceName = sourceName.ifBlank { existing?.sourceName.orEmpty() },
        )
    }

    fun get(infoHash: String): MagnetNavPayload? = store[infoHash.trim().lowercase()]

    fun getMagnetUri(infoHash: String): String {
        val key = infoHash.trim().lowercase()
        return store[key]?.magnetUri?.takeIf { it.isNotBlank() }
            ?: if (key.isNotEmpty()) "magnet:?xt=urn:btih:$key" else ""
    }

    fun clear() {
        store.clear()
    }
}
