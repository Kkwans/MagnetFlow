package com.magnetflow.core.search

object CloudflareDetector {
    private val MARKERS = listOf(
        "cf-browser-verification",
        "just a moment",
        "challenge-platform",
        "cf-turnstile",
        "checking your browser",
        "_cf_chl_opt",
    )

    fun isBlocked(statusCode: Int, body: String): Boolean {
        if (statusCode != 403 && statusCode != 503) return false
        val lower = body.lowercase()
        return MARKERS.any { lower.contains(it) }
    }
}
