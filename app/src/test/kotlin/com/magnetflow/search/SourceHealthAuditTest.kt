package com.magnetflow.search

import com.magnetflow.core.model.SourcesBundleV2
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.network.HttpResponse
import com.magnetflow.core.search.CssRuleParser
import com.magnetflow.core.search.JsonRuleParser
import com.magnetflow.core.search.MultiSourceSearchEngine
import com.magnetflow.core.search.RssXmlRuleParser
import com.magnetflow.core.search.RuleParserFactory
import com.magnetflow.core.search.SearchEvent
import com.magnetflow.core.search.SearchSortMode
import com.magnetflow.core.search.XPathRuleParser
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.Dns
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.nio.charset.Charset
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Dual-environment health audit test for MagnetFlow v20 (`sources_v3.json`).
 *
 * Run Direct (CN):
 *   ./gradlew :app:testDebugUnitTest --tests "com.magnetflow.search.SourceHealthAuditTest" --info
 * Run Proxy:
 *   ./gradlew :app:testDebugUnitTest --tests "com.magnetflow.search.SourceHealthAuditTest" -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=7890 --info
 */
class SourceHealthAuditTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun auditAllSourcesInCurrentEnvironment() = runBlocking {
        val assetFile = File("src/main/assets/sources_v3.json")
        assertTrue("Missing sources_v3.json at ${assetFile.absolutePath}", assetFile.isFile)
        val bundle = json.decodeFromString<SourcesBundleV2>(assetFile.readText(Charsets.UTF_8))

        val proxyHost = System.getProperty("https.proxyHost")?.trim().orEmpty()
        val proxyPort = System.getProperty("https.proxyPort")?.toIntOrNull() ?: 0
        val useProxy = proxyHost.isNotEmpty() && proxyPort > 0
        val modeLabel = if (useProxy) "PROXY ($proxyHost:$proxyPort)" else "DIRECT (CN)"

        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslCtx = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
        }
        val ipv4Dns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> =
                Dns.SYSTEM.lookup(hostname).sortedBy { it is Inet6Address }
        }
        val cookieStore = java.util.concurrent.ConcurrentHashMap<String, MutableList<okhttp3.Cookie>>()
        val clientBuilder = OkHttpClient.Builder()
            .dns(ipv4Dns)
            .cookieJar(object : okhttp3.CookieJar {
                override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
                    val list = cookieStore.getOrPut(url.host) { mutableListOf() }
                    cookies.forEach { c ->
                        list.removeAll { it.name == c.name }
                        list.add(c)
                    }
                }
                override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> =
                    cookieStore[url.host].orEmpty().toList()
            })
            .sslSocketFactory(sslCtx.socketFactory, trustAll)
            .hostnameVerifier(HostnameVerifier { _, _ -> true })
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
        if (useProxy) {
            clientBuilder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(proxyHost, proxyPort)))
        }
        val okClient = clientBuilder.build()

        val fetcher = object : HttpFetcher {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                val rb = Request.Builder().url(request.url)
                request.headers.forEach { (k, v) ->
                    if (!k.equals("Host", true) && !k.equals("Content-Length", true)) {
                        rb.header(k, v)
                    }
                }
                if (request.headers.keys.none { it.equals("User-Agent", true) }) {
                    rb.header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
                }
                if (request.method.equals("POST", true)) {
                    val body = if (!request.jsonBody.isNullOrBlank()) {
                        request.jsonBody!!.toRequestBody("application/json; charset=utf-8".toMediaType())
                    } else {
                        FormBody.Builder().apply {
                            request.formBody.forEach { (k, v) -> add(k, v) }
                        }.build()
                    }
                    rb.post(body)
                }
                val start = System.nanoTime()
                return okClient.newCall(rb.build()).execute().use { resp ->
                    val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                    val raw = resp.body?.bytes() ?: ByteArray(0)
                    val cs = request.responseCharset?.let { runCatching { Charset.forName(it) }.getOrNull() }
                        ?: resp.body?.contentType()?.charset()
                        ?: Charsets.UTF_8
                    HttpResponse(resp.code, String(raw, cs), resp.request.url.toString(), ms)
                }
            }
        }

        val engine = MultiSourceSearchEngine(
            httpFetcher = fetcher,
            parserFactory = RuleParserFactory(XPathRuleParser(), CssRuleParser(), JsonRuleParser(), RssXmlRuleParser()),
        )

        val overrideKw = System.getProperty("audit.query")?.ifBlank { null }
        fun probeQueryFor(srcId: String): String {
            if (overrideKw != null) return overrideKw
            return when {
                srcId in setOf("rss_mikan", "rss_acgrip", "rss_dmhy", "src_cn_kisssub", "src_cn_comicat", "api_bangumi_moe") -> "海贼王"
                srcId in setOf("rss_nyaa", "api_animetosho", "rss_tokyotosho") -> "One Piece"
                srcId == "api_yts" -> "Dune"
                srcId == "api_eztv" -> "1080p"
                else -> "music"
            }
        }

        val events = mutableListOf<SearchEvent>()
        val groupedByQuery = bundle.sources.groupBy { probeQueryFor(it.id) }
        for ((q, groupSources) in groupedByQuery) {
            val evs = engine.search(
                query = q,
                sources = groupSources.map { it.copy(enabled = true) },
                pageIndex = 0,
                maxConcurrency = 12,
                sortMode = SearchSortMode.RELEVANCE,
            ).toList()
            events.addAll(evs)
        }

        val kw = overrideKw ?: "domain-aware (Ubuntu/海贼王/One Piece/Dune/1080p)"

        val sb = StringBuilder()
        sb.appendLine("=== SourceHealthAuditTest [$modeLabel] query='$kw' total=${bundle.sources.size} ===")
        var okHits = 0
        var okZero = 0
        var failCount = 0
        for (src in bundle.sources) {
            val ev = events.lastOrNull {
                (it is SearchEvent.SourceSucceeded && it.sourceId == src.id) ||
                    (it is SearchEvent.SourceFailed && it.sourceId == src.id)
            }
            when (ev) {
                is SearchEvent.SourceSucceeded -> {
                    val hasValidMagnet = ev.items.any { it.infoHash.length >= 32 || it.magnetUri.startsWith("magnet:") }
                    if (ev.items.isNotEmpty()) okHits++ else okZero++
                    sb.appendLine(
                        "OK   | %-22s | %-16s | %4dms | hits=%3d | validHash=%s | %s"
                            .format(src.id, src.name, ev.latencyMs, ev.items.size, hasValidMagnet, src.protocol),
                    )
                }
                is SearchEvent.SourceFailed -> {
                    failCount++
                    sb.appendLine(
                        "FAIL | %-22s | %-16s | %4dms | %-10s | %s"
                            .format(src.id, src.name, ev.latencyMs, ev.status.name, ev.message.take(60)),
                    )
                }
                else -> Unit
            }
        }
        sb.appendLine("=== SUMMARY [$modeLabel]: okWithHits=$okHits, okZero=$okZero, fail=$failCount ===")
        println(sb.toString())

        val outFile = File("build/reports/source_audit_${if (useProxy) "proxy" else "direct"}.txt")
        outFile.parentFile?.mkdirs()
        outFile.writeText(sb.toString(), Charsets.UTF_8)

        assertTrue("Expected at least 1 source in sources_v3.json", bundle.sources.isNotEmpty())
    }
}
