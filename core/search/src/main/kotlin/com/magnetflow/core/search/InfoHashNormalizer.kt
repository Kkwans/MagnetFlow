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
    private val DATE_REGEX = Regex("""(\d{4})[-/.年](\d{1,2})[-/.月](\d{1,2})""")
    private val UNIX_TS_REGEX = Regex("""^\d{10,13}$""")
    private val RELATIVE_TIME_REGEX = Regex("""(?i)(\d+)\s*(分钟|小时|天|日|周|星期|个?月|年|min(?:ute)?s?|hours?|days?|weeks?|months?|years?)\s*(前|ago)""")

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
        val trimmed = rawDateText.trim()
        if (trimmed.isBlank()) return ""
        if (UNIX_TS_REGEX.matches(trimmed)) {
            val epochMs = trimmed.toLongOrNull()?.let { if (trimmed.length <= 10) it * 1000L else it }
            if (epochMs != null && epochMs > 946_684_800_000L) {
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = epochMs }
                return String.format(
                    Locale.US,
                    "%04d-%02d-%02d",
                    cal.get(java.util.Calendar.YEAR),
                    cal.get(java.util.Calendar.MONTH) + 1,
                    cal.get(java.util.Calendar.DAY_OF_MONTH),
                )
            }
        }
        DATE_REGEX.find(trimmed)?.let { m ->
            val y = m.groupValues[1].toIntOrNull()
            val mo = m.groupValues[2].toIntOrNull()
            val d = m.groupValues[3].toIntOrNull()
            if (y != null && mo != null && d != null && mo in 1..12 && d in 1..31) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
            }
        }
        return trimmed
            .replace(Regex("""(文件大小|创建时间|添加时间|收录时间|发布时间|文件格式|热度)[：:\s]*\S+"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(16)
    }

    fun parseDateEpochMs(dateText: String, nowMs: Long = System.currentTimeMillis()): Long {
        val trimmed = dateText.trim()
        if (trimmed.isBlank()) return 0L
        if (UNIX_TS_REGEX.matches(trimmed)) {
            val raw = trimmed.toLongOrNull() ?: return 0L
            return if (trimmed.length <= 10) raw * 1000L else raw
        }
        DATE_REGEX.find(trimmed)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val d = m.groupValues[3].toIntOrNull() ?: return@let
            if (mo in 1..12 && d in 1..31) {
                val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(y, mo - 1, d, 0, 0, 0)
                }
                return cal.timeInMillis
            }
        }
        if (trimmed.contains("刚刚") || trimmed.contains("今天") || trimmed.equals("today", ignoreCase = true)) {
            return nowMs
        }
        if (trimmed.contains("昨天") || trimmed.equals("yesterday", ignoreCase = true)) {
            return (nowMs - 86_400_000L).coerceAtLeast(0L)
        }
        if (trimmed.contains("前天")) {
            return (nowMs - 2 * 86_400_000L).coerceAtLeast(0L)
        }
        RELATIVE_TIME_REGEX.find(trimmed)?.let { m ->
            val amount = m.groupValues[1].toLongOrNull() ?: return@let
            val unit = m.groupValues[2].lowercase(Locale.ROOT)
            val unitMs = when {
                unit.startsWith("min") || unit == "分钟" -> 60_000L
                unit.startsWith("hour") || unit == "小时" -> 3_600_000L
                unit.startsWith("day") || unit == "天" || unit == "日" -> 86_400_000L
                unit.startsWith("week") || unit == "周" || unit == "星期" -> 7 * 86_400_000L
                unit.startsWith("month") || unit.contains("月") -> 30 * 86_400_000L
                unit.startsWith("year") || unit == "年" -> 365 * 86_400_000L
                else -> 0L
            }
            if (unitMs > 0L) return (nowMs - amount * unitMs).coerceAtLeast(0L)
        }
        return 0L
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
