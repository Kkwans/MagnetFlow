package com.magnetflow.core.search

import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * Unwraps common client-side JS obfuscation shells used by Magnet-Robot target sites
 * before passing HTML to HtmlCleaner / XPath parsers:
 *  - document.write(Base64.decode("..."))
 *  - document.write(decodeURIComponent(window.atob("...")))
 *  - document.write(atob("..."))
 *
 * Runs up to [MAX_PASSES] passes to handle nested wrappers and safely returns the
 * original HTML if decoding fails.
 */
object HtmlObfuscationDecoder {

    private const val MAX_PASSES = 3

    private val BASE64_DECODE_REGEX = Regex(
        pattern = """document\.write\(\s*Base64\.decode\(\s*(['"])([A-Za-z0-9+/=_\-\s]+)\1\s*\)\s*\)""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val ATOB_DECODE_URI_REGEX = Regex(
        pattern = """document\.write\(\s*decodeURIComponent\(\s*(?:window\.)?atob\(\s*(['"])([A-Za-z0-9+/=_\-\s]+)\1\s*\)\s*\)\s*\)""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val PLAIN_ATOB_REGEX = Regex(
        pattern = """document\.write\(\s*(?:window\.)?atob\(\s*(['"])([A-Za-z0-9+/=_\-\s]+)\1\s*\)\s*\)""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val RAW_SCRIPT_ATOB_URI_REGEX = Regex(
        pattern = """decodeURIComponent\(\s*(?:window\.)?atob\(\s*(['"])([A-Za-z0-9+/=_\-\s]{64,})\1\s*\)\s*\)""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    fun decode(rawHtml: String): String {
        if (rawHtml.isBlank()) return rawHtml
        if (!mightBeObfuscated(rawHtml)) return rawHtml

        var current = rawHtml
        repeat(MAX_PASSES) {
            val decoded = decodeOnce(current)
            if (decoded == current) return current
            current = decoded
            if (!mightBeObfuscated(current)) return current
        }
        return current
    }

    private val FROM_CHAR_CODE_REGEX = Regex(
        pattern = """document\.write\(\s*String\.fromCharCode\(([0-9,\s]+)\)\s*\)""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val HEX_WRITE_REGEX = Regex(
        pattern = """document\.write\(\s*(['"])((?:\\x[0-9a-fA-F]{2}|[^'"\\])+)\1\s*\)""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private fun mightBeObfuscated(html: String): Boolean {
        return html.contains("Base64.decode", ignoreCase = true) ||
            html.contains("atob(", ignoreCase = true) ||
            html.contains("fromCharCode(", ignoreCase = true) ||
            (html.contains("document.write(", ignoreCase = true) && html.contains("\\x"))
    }

    private fun decodeOnce(input: String): String {
        var result = input

        // 1. document.write(Base64.decode("..."))
        result = BASE64_DECODE_REGEX.replace(result) { match ->
            val payload = match.groupValues[2]
            decodeBase64Utf8(payload) ?: match.value
        }

        // 2. document.write(decodeURIComponent(window.atob("...")))
        result = ATOB_DECODE_URI_REGEX.replace(result) { match ->
            val payload = match.groupValues[2]
            val utf8 = decodeBase64Utf8(payload) ?: return@replace match.value
            safeUrlDecode(utf8)
        }

        // 3. document.write(atob("..."))
        result = PLAIN_ATOB_REGEX.replace(result) { match ->
            val payload = match.groupValues[2]
            val utf8 = decodeBase64Utf8(payload) ?: return@replace match.value
            if (utf8.contains('%')) safeUrlDecode(utf8) else utf8
        }

        // 3b. document.write(String.fromCharCode(...))
        if (result.contains("fromCharCode(", ignoreCase = true)) {
            result = FROM_CHAR_CODE_REGEX.replace(result) { match ->
                val chars = match.groupValues[1]
                    .split(',')
                    .mapNotNull { it.trim().toIntOrNull()?.takeIf { c -> c in 1..0xFFFF }?.toChar() }
                if (chars.isNotEmpty()) String(chars.toCharArray()) else match.value
            }
        }

        // 3c. document.write("\x3cdiv...\x3e")
        if (result.contains("\\x")) {
            result = HEX_WRITE_REGEX.replace(result) { match ->
                val payload = match.groupValues[2]
                if (!payload.contains("\\x")) return@replace match.value
                Regex("\\\\x([0-9a-fA-F]{2})").replace(payload) { hex ->
                    hex.groupValues[1].toInt(16).toChar().toString()
                }
            }
        }

        // 4. Direct decodeURIComponent(window.atob("...")) for large HTML chunks
        if (result == input && input.length < 250_000) {
            val match = RAW_SCRIPT_ATOB_URI_REGEX.find(input)
            if (match != null) {
                val utf8 = decodeBase64Utf8(match.groupValues[2])
                if (utf8 != null) {
                    val decodedHtml = safeUrlDecode(utf8)
                    if (decodedHtml.contains('<') && decodedHtml.contains('>')) {
                        result = input + "\n" + decodedHtml
                    }
                }
            }
        }

        return result
    }

    private fun decodeBase64Utf8(raw: String): String? {
        val cleaned = raw.filterNot { it.isWhitespace() }
        if (cleaned.isEmpty()) return null
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return runCatching {
            val bytes = Base64.getDecoder().decode(padded)
            String(bytes, StandardCharsets.UTF_8)
        }.recoverCatching {
            val bytes = Base64.getUrlDecoder().decode(padded)
            String(bytes, StandardCharsets.UTF_8)
        }.getOrNull()
    }

    /**
     * Tolerates literal `%` characters that are not part of a valid `%XX` sequence.
     */
    private fun safeUrlDecode(text: String): String {
        val sanitized = text.replace(Regex("%(?![0-9A-Fa-f]{2})"), "%25")
        return runCatching {
            URLDecoder.decode(sanitized, StandardCharsets.UTF_8.name())
        }.getOrDefault(text)
    }
}
