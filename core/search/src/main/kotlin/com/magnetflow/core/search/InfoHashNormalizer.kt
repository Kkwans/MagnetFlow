package com.magnetflow.core.search

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

object InfoHashNormalizer {
    private val BTIH_PARAM_REGEX = Regex("""(?i)xt=urn:btih:([a-f0-9]{40}|[a-z2-7]{32})""")
    private val HEX_40_REGEX = Regex("""(?i)(?<![a-f0-9])([a-f0-9]{40})(?![a-f0-9])""")
    private val BASE32_32_REGEX = Regex("""(?i)(?<![a-z2-7])([a-z2-7]{32})(?![a-z2-7])""")
    private val DN_PARAM_REGEX = Regex("""(?i)[?&]dn=([^&]+)""")
    private val SIZE_REGEX = Regex("""(?i)([0-9]+(?:\.[0-9]+)?)\s*(TiB|TB|T|GiB|GB|G|MiB|MB|M|KiB|KB|K|B)""")
    private val DATE_REGEX = Regex("""(\d{4}[-/.]\d{1,2}[-/.]\d{1,2})""")

    val DEFAULT_TRACKERS: List<String> = listOf(
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://open.stealth.si:80/announce",
        "udp://tracker.torrent.eu.org:451/announce",
        "udp://tracker.bittor.pw:1337/announce",
        "http://tracker.openbittorrent.com:80/announce",
    )

    fun extractInfoHash(input: String, customRegex: Regex? = null): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        // 1. Prefer explicit xt=urn:btih: parameter
        BTIH_PARAM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { candidate ->
            return normalizeCandidate(candidate)
        }

        // 2. Try source-specific custom regex if supplied
        if (customRegex != null) {
            customRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { candidate ->
                normalizeCandidate(candidate)?.let { return it }
            }
        }

        // 3. Fallback to standalone 40-char hex hash
        HEX_40_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { candidate ->
            return candidate.lowercase(Locale.ROOT)
        }

        // 4. Fallback to standalone 32-char Base32 hash (must decode cleanly to 20 bytes)
        BASE32_32_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { candidate ->
            return decodeBase32ToHex(candidate)
        }

        return null
    }

    fun extractDisplayName(magnetUri: String): String? {
        val encoded = DN_PARAM_REGEX.find(magnetUri)?.groupValues?.getOrNull(1) ?: return null
        return runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun toMagnetUri(
        infoHash: String,
        displayName: String? = null,
        includeTrackers: Boolean = true,
    ): String {
        val normalized = extractInfoHash(infoHash) ?: infoHash.trim().lowercase(Locale.ROOT)
        val sb = StringBuilder("magnet:?xt=urn:btih:").append(normalized)
        if (!displayName.isNullOrBlank()) {
            sb.append("&dn=").append(URLEncoder.encode(displayName.trim(), "UTF-8"))
        }
        if (includeTrackers) {
            for (tr in DEFAULT_TRACKERS) {
                sb.append("&tr=").append(URLEncoder.encode(tr, "UTF-8"))
            }
        }
        return sb.toString()
    }

    fun parseSizeBytes(sizeText: String): Long {
        val cleaned = sizeText.replace(",", "").trim()
        val match = SIZE_REGEX.find(cleaned) ?: return 0L
        val value = match.groupValues[1].toDoubleOrNull() ?: return 0L
        val unit = match.groupValues[2].uppercase(Locale.ROOT)
        val multiplier = when (unit) {
            "T", "TB", "TIB" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
            "G", "GB", "GIB" -> 1024.0 * 1024.0 * 1024.0
            "M", "MB", "MIB" -> 1024.0 * 1024.0
            "K", "KB", "KIB" -> 1024.0
            else -> 1.0
        }
        return (value * multiplier).toLong().coerceAtLeast(0L)
    }

    fun formatCleanSize(rawSizeText: String, fallbackBytes: Long = 0L): String {
        val bytes = parseSizeBytes(rawSizeText).takeIf { it > 0L } ?: fallbackBytes
        if (bytes <= 0L) return ""
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        val tb = gb * 1024.0
        return when {
            bytes >= tb -> String.format(Locale.US, "%.2f TB", bytes / tb)
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun extractCleanDate(rawDateText: String): String {
        if (rawDateText.isBlank()) return ""
        DATE_REGEX.find(rawDateText)?.groupValues?.getOrNull(1)?.let { return it.replace('/', '-').replace('.', '-') }
        return rawDateText
            .replace(Regex("""(文件大小|创建时间|添加时间|收录时间|发布时间|文件格式|热度)[：:\s]*\S+"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(16)
    }

    private fun normalizeCandidate(candidate: String): String? {
        val clean = candidate.trim()
        return when {
            clean.length == 40 && clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' } ->
                clean.lowercase(Locale.ROOT)
            clean.length == 32 -> decodeBase32ToHex(clean)
            else -> null
        }
    }

    private fun decodeBase32ToHex(base32: String): String? {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val upper = base32.uppercase(Locale.ROOT)
        if (upper.length != 32) return null

        var buffer = 0
        var bitsLeft = 0
        val out = ByteArray(20)
        var outIndex = 0

        for (ch in upper) {
            val value = alphabet.indexOf(ch)
            if (value < 0) return null
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                if (outIndex >= out.size) return null
                out[outIndex++] = ((buffer shr bitsLeft) and 0xFF).toByte()
            }
        }
        if (outIndex != 20) return null
        return buildString(40) {
            for (b in out) {
                val hex = (b.toInt() and 0xFF).toString(16)
                if (hex.length == 1) append('0')
                append(hex)
            }
        }
    }
}
