package com.magnetflow.core.model

import java.util.concurrent.atomic.AtomicReference

/**
 * Prevents the app's own "Copy magnet" action from re-triggering the global
 * clipboard magnet detection bottom sheet.
 */
object ClipboardMonitor {

    private data class InternalCopyRecord(
        val infoHash: String,
        val timestampMs: Long,
    )

    private val lastInternalCopy = AtomicReference<InternalCopyRecord?>(null)
    private val lastDismissedHash = AtomicReference<String?>(null)

    fun recordInternalCopy(infoHashOrMagnet: String) {
        val hash = extractInfoHash(infoHashOrMagnet) ?: return
        lastInternalCopy.set(InternalCopyRecord(hash, System.currentTimeMillis()))
        lastDismissedHash.set(hash)
    }

    fun dismissHash(infoHashOrMagnet: String) {
        val hash = extractInfoHash(infoHashOrMagnet) ?: return
        lastDismissedHash.set(hash)
    }

    fun reset() {
        lastInternalCopy.set(null)
        lastDismissedHash.set(null)
    }

    /**
     * Returns the extracted magnet URI if [clipboardText] contains an external magnet
     * link that was NOT copied by MagnetFlow itself and NOT already dismissed.
     */
    fun detectExternalMagnet(clipboardText: String?): DetectedMagnet? {
        if (clipboardText.isNullOrBlank()) return null
        val trimmed = clipboardText.trim()
        val hash = extractInfoHash(trimmed) ?: return null

        val internal = lastInternalCopy.get()
        if (internal != null && internal.infoHash == hash) {
            return null
        }
        if (lastDismissedHash.get() == hash) {
            return null
        }

        val magnetUri = if (trimmed.startsWith("magnet:", ignoreCase = true)) {
            trimmed.substringBefore('\n').substringBefore(' ').trim()
        } else {
            "magnet:?xt=urn:btih:$hash"
        }
        return DetectedMagnet(infoHash = hash, magnetUri = magnetUri)
    }

    data class DetectedMagnet(
        val infoHash: String,
        val magnetUri: String,
    )

    private val MAGNET_BTIH_REGEX = Regex(
        pattern = """(?i)btih:([a-f0-9]{40}|[a-z2-7]{32})""",
    )
    private val HEX_HASH_REGEX = Regex(
        pattern = """(?i)^[a-f0-9]{40}$""",
    )

    fun extractInfoHash(raw: String): String? {
        val clean = raw.trim()
        MAGNET_BTIH_REGEX.find(clean)?.groupValues?.getOrNull(1)?.let {
            return it.lowercase()
        }
        if (HEX_HASH_REGEX.matches(clean)) {
            return clean.lowercase()
        }
        return null
    }
}
