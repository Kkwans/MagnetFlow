package com.magnetflow.core.updater

import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject
import javax.inject.Singleton

data class ReleaseUpdateInfo(
    val versionTag: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val htmlUrl: String,
)

@Singleton
class GitHubUpdater @Inject constructor(
    private val httpFetcher: HttpFetcher,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(
        currentVersion: String,
        owner: String = "Kkwans",
        repo: String = "MagnetFlow",
    ): Result<ReleaseUpdateInfo?> {
        return try {
            val response = httpFetcher.execute(
                HttpRequest(
                    url = "https://api.github.com/repos/$owner/$repo/releases/latest",
                    headers = mapOf("Accept" to "application/vnd.github+json"),
                    timeoutMs = 8_000L,
                    useCookieJar = false,
                ),
            )
            if (response.statusCode == 404) return Result.success(null)
            if (response.statusCode !in 200..299) {
                return Result.failure(IllegalStateException("GitHub HTTP ${response.statusCode}"))
            }
            val root = json.parseToJsonElement(response.body) as? JsonObject
                ?: return Result.success(null)
            val tag = (root["tag_name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val body = (root["body"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val htmlUrl = (root["html_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val apkUrl = (root["assets"] as? JsonArray)?.firstOrNull { elem ->
                val name = ((elem as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull.orEmpty()
                name.endsWith(".apk", ignoreCase = true)
            }?.let { elem ->
                ((elem as? JsonObject)?.get("browser_download_url") as? JsonPrimitive)?.contentOrNull
            }

            if (tag.isBlank() || !isNewerVersion(tag, currentVersion)) {
                Result.success(null)
            } else {
                Result.success(
                    ReleaseUpdateInfo(
                        versionTag = tag,
                        releaseNotes = body,
                        apkDownloadUrl = apkUrl,
                        htmlUrl = htmlUrl,
                    ),
                )
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    internal fun isNewerVersion(candidate: String, current: String): Boolean {
        val cParts = candidate.removePrefix("v").removePrefix("V").split(".").mapNotNull { it.toIntOrNull() }
        val rParts = current.removePrefix("v").removePrefix("V").split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(cParts.size, rParts.size)
        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val r = rParts.getOrElse(i) { 0 }
            if (c != r) return c > r
        }
        return false
    }
}
