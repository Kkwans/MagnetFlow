package com.magnetflow.core.updater

import android.os.Build
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import javax.inject.Inject
import javax.inject.Singleton

data class ReleaseUpdateInfo(
    val versionTag: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val apkFileName: String = "",
    val apkSizeBytes: Long = 0L,
    val htmlUrl: String,
    val isPrerelease: Boolean = false,
    val publishedAt: String = "",
)

data class ReleaseCheckResult(
    val latestStable: ReleaseUpdateInfo? = null,
    val latestPrerelease: ReleaseUpdateInfo? = null,
) {
    val candidates: List<ReleaseUpdateInfo>
        get() = listOfNotNull(latestStable, latestPrerelease)
            .sortedWith { a, b ->
                val cmp = GitHubUpdater.compareSemVer(b.versionTag, a.versionTag)
                if (cmp != 0) cmp else a.isPrerelease.compareTo(b.isPrerelease)
            }
}

@Singleton
class GitHubUpdater @Inject constructor(
    private val httpFetcher: HttpFetcher,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkReleases(
        currentVersion: String,
        owner: String = "Kkwans",
        repo: String = "MagnetFlow",
        supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
    ): Result<ReleaseCheckResult> {
        return try {
            val response = httpFetcher.execute(
                HttpRequest(
                    url = "https://api.github.com/repos/$owner/$repo/releases?per_page=15",
                    headers = mapOf("Accept" to "application/vnd.github+json"),
                    timeoutMs = 10_000L,
                    useCookieJar = false,
                ),
            )
            if (response.statusCode == 404) return Result.success(ReleaseCheckResult())
            if (response.statusCode !in 200..299) {
                return Result.failure(IllegalStateException("GitHub HTTP ${response.statusCode}"))
            }
            Result.success(parseReleasesJson(response.body, currentVersion, supportedAbis))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun checkLatestRelease(
        currentVersion: String,
        owner: String = "Kkwans",
        repo: String = "MagnetFlow",
    ): Result<ReleaseUpdateInfo?> {
        return checkReleases(currentVersion, owner, repo).map { it.candidates.firstOrNull() }
    }

    internal fun parseReleasesJson(
        body: String,
        currentVersion: String,
        supportedAbis: List<String> = listOf("arm64-v8a", "x86_64"),
    ): ReleaseCheckResult {
        val array = runCatching { json.parseToJsonElement(body) as? JsonArray }.getOrNull()
            ?: return ReleaseCheckResult()

        var bestStable: ReleaseUpdateInfo? = null
        var bestPre: ReleaseUpdateInfo? = null

        for (elem in array) {
            val obj = elem as? JsonObject ?: continue
            val isDraft = (obj["draft"] as? JsonPrimitive)?.booleanOrNull ?: false
            if (isDraft) continue

            val tag = (obj["tag_name"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
            if (tag.isBlank() || compareSemVer(tag, currentVersion) <= 0) continue

            val isPre = (obj["prerelease"] as? JsonPrimitive)?.booleanOrNull ?: tag.contains('-')
            val notes = (obj["body"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
            val htmlUrl = (obj["html_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val publishedAt = (obj["published_at"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val assets = (obj["assets"] as? JsonArray) ?: JsonArray(emptyList())
            val selectedAsset = selectBestApkAsset(assets, supportedAbis)

            val info = ReleaseUpdateInfo(
                versionTag = tag,
                releaseNotes = notes,
                apkDownloadUrl = selectedAsset?.first,
                apkFileName = selectedAsset?.second.orEmpty(),
                apkSizeBytes = selectedAsset?.third ?: 0L,
                htmlUrl = htmlUrl,
                isPrerelease = isPre,
                publishedAt = publishedAt,
            )

            if (isPre) {
                if (bestPre == null || compareSemVer(info.versionTag, bestPre.versionTag) > 0) {
                    bestPre = info
                }
            } else {
                if (bestStable == null || compareSemVer(info.versionTag, bestStable.versionTag) > 0) {
                    bestStable = info
                }
            }
        }

        // Hide prerelease if a newer or equal stable release is already available
        val finalPre = if (bestPre != null && bestStable != null && compareSemVer(bestPre.versionTag, bestStable.versionTag) <= 0) {
            null
        } else {
            bestPre
        }
        return ReleaseCheckResult(latestStable = bestStable, latestPrerelease = finalPre)
    }

    internal fun selectBestApkAsset(
        assets: JsonArray,
        supportedAbis: List<String>,
    ): Triple<String, String, Long>? {
        data class Candidate(val url: String, val name: String, val size: Long, val score: Int)

        val candidates = assets.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val name = (obj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val url = (obj["browser_download_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val size = (obj["size"] as? JsonPrimitive)?.longOrNull ?: 0L
            if (!name.endsWith(".apk", ignoreCase = true)) return@mapNotNull null
            if (!url.startsWith("https://", ignoreCase = true)) return@mapNotNull null
            if (size > MAX_APK_BYTES) return@mapNotNull null

            val lower = name.lowercase()
            val matchesSupportedAbi = supportedAbis.any { abi ->
                val aliases = when (abi.lowercase()) {
                    "arm64-v8a" -> listOf("arm64-v8a", "arm64", "aarch64")
                    "armeabi-v7a" -> listOf("armeabi-v7a", "armv7", "armeabi")
                    "x86_64" -> listOf("x86_64", "x64")
                    "x86" -> listOf("x86")
                    else -> listOf(abi.lowercase())
                }
                aliases.any { token ->
                    if (token == "x86") lower.contains("x86") && !lower.contains("x86_64")
                    else lower.contains(token)
                }
            }
            val abiTokenCount = listOf("arm64", "x86_64", "armeabi", "armv7").count { lower.contains(it) }
            val abiScore = when {
                matchesSupportedAbi && abiTokenCount == 1 && !lower.contains("universal") -> 3
                matchesSupportedAbi -> 2
                lower.contains("universal") || abiTokenCount == 0 -> 1
                else -> 0
            }
            if (abiScore == 0) return@mapNotNull null
            Candidate(url = url, name = name, size = size, score = abiScore)
        }

        return candidates.maxByOrNull { it.score }?.let { Triple(it.url, it.name, it.size) }
    }

    companion object {
        private const val MAX_APK_BYTES = 512L * 1024L * 1024L

        fun isNewerVersion(candidate: String, current: String): Boolean =
            compareSemVer(candidate, current) > 0

        /**
         * SemVer comparison with prerelease ordering:
         * `1.0.0 > 1.0.0-rc.10 > 1.0.0-rc.2 > 1.0.0-rc.1 > 0.1.0`
         */
        fun compareSemVer(a: String, b: String): Int {
            val pa = parseSemVer(a)
            val pb = parseSemVer(b)
            val maxCore = maxOf(pa.core.size, pb.core.size)
            for (i in 0 until maxCore) {
                val va = pa.core.getOrElse(i) { 0 }
                val vb = pb.core.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            if (pa.pre.isEmpty() && pb.pre.isEmpty()) return 0
            if (pa.pre.isEmpty()) return 1 // stable > prerelease
            if (pb.pre.isEmpty()) return -1 // prerelease < stable

            val maxPre = maxOf(pa.pre.size, pb.pre.size)
            for (i in 0 until maxPre) {
                val ia = pa.pre.getOrNull(i) ?: return -1
                val ib = pb.pre.getOrNull(i) ?: return 1
                val na = ia.toIntOrNull()
                val nb = ib.toIntOrNull()
                val cmp = when {
                    na != null && nb != null -> na.compareTo(nb)
                    na != null -> -1
                    nb != null -> 1
                    else -> ia.compareTo(ib, ignoreCase = true)
                }
                if (cmp != 0) return cmp
            }
            return 0
        }

        private data class ParsedVersion(val core: List<Int>, val pre: List<String>)

        private fun parseSemVer(raw: String): ParsedVersion {
            val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore('+')
            val parts = cleaned.split('-', limit = 2)
            val core = parts[0].split('.').mapNotNull { it.toIntOrNull() }
            val pre = if (parts.size > 1 && parts[1].isNotBlank()) parts[1].split('.') else emptyList()
            return ParsedVersion(core = core.ifEmpty { listOf(0) }, pre = pre)
        }
    }
}
