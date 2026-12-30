package com.magnetflow.core.player

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class OnlineSubtitleItem(
    val id: String,
    val title: String,
    val language: String,
    val source: String,
    val downloadUrl: String,
    val format: String = "srt",
)

@Singleton
class OnlineSubtitleSearcher @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val subtitleDir: File by lazy {
        File(context.cacheDir, "subtitles").apply { mkdirs() }
    }

    suspend fun search(query: String): List<OnlineSubtitleItem> = withContext(Dispatchers.IO) {
        val cleaned = cleanQuery(query)
        if (cleaned.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(cleaned, "UTF-8")

        val results = mutableListOf<OnlineSubtitleItem>()
        // 1. Xunlei/Thunder public subtitle API (fast direct CN response)
        results.addAll(queryThunderSubtitles(cleaned, encoded))
        // 2. OpenSubtitles public REST fallback (v2)
        if (results.size < 6) {
            results.addAll(queryOpenSubtitles(encoded))
        }
        results.distinctBy { it.downloadUrl }
    }

    suspend fun download(item: OnlineSubtitleItem): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(item.downloadUrl)
                .header("User-Agent", "MagnetFlow/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("下载字幕失败 (HTTP ${resp.code})")
                val bytes = resp.body?.bytes() ?: error("字幕内容为空")
                val safeExt = item.format.lowercase().takeIf { it in setOf("srt", "ass", "ssa", "vtt") } ?: "srt"
                val safeName = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)
                val outFile = File(subtitleDir, "sub_${safeName}.$safeExt")
                outFile.writeBytes(bytes)
                outFile
            }
        }
    }

    private fun queryThunderSubtitles(raw: String, encoded: String): List<OnlineSubtitleItem> {
        return runCatching {
            val url = "https://api-shoulei-ssl.xunlei.com/oracle/subtitle?name=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val arr = json.optJSONArray("data") ?: return emptyList()
                buildList {
                    for (i in 0 until minOf(arr.length(), 15)) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val dl = obj.optString("url").trim()
                        if (dl.isBlank()) continue
                        val name = obj.optString("name").ifBlank { raw }
                        val ext = obj.optString("ext").ifBlank { "srt" }.lowercase()
                        val langs = obj.optJSONArray("languages")?.let { la ->
                            (0 until la.length()).mapNotNull { la.optString(it).takeIf(String::isNotBlank) }
                                .joinToString("/")
                        }.orEmpty().ifBlank { "中文" }
                        add(
                            OnlineSubtitleItem(
                                id = obj.optString("gcid").ifBlank { "xl_$i" },
                                title = name,
                                language = langs,
                                source = "迅雷字幕",
                                downloadUrl = dl,
                                format = ext,
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun queryOpenSubtitles(encoded: String): List<OnlineSubtitleItem> {
        return runCatching {
            val url = "https://rest.opensubtitles.org/search/query-$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "TemporaryUserAgent")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val arr = JSONArray(resp.body?.string().orEmpty())
                buildList {
                    for (i in 0 until minOf(arr.length(), 10)) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val dl = obj.optString("SubDownloadLink").trim()
                        if (dl.isBlank()) continue
                        add(
                            OnlineSubtitleItem(
                                id = obj.optString("IDSubtitleFile").ifBlank { "os_$i" },
                                title = obj.optString("SubFileName").ifBlank { "Subtitle #$i" },
                                language = obj.optString("LanguageName").ifBlank { "EN" },
                                source = "OpenSubtitles",
                                downloadUrl = dl,
                                format = obj.optString("SubFormat").ifBlank { "srt" }.lowercase(),
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun cleanQuery(raw: String): String {
        return raw
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""(1080p|2160p|4K|720p|x264|x265|HEVC|WEB-DL|BluRay|HDR|AAC|DTS|mp4|mkv|avi)""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""[._-]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
