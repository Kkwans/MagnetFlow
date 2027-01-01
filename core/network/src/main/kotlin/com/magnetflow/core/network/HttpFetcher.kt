package com.magnetflow.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

data class HttpRequest(
    val url: String,
    val method: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val formBody: Map<String, String> = emptyMap(),
    val jsonBody: String? = null,
    val responseCharset: String? = null,
    val timeoutMs: Long = 10_000L,
    val useCookieJar: Boolean = true,
)

data class HttpResponse(
    val statusCode: Int,
    val body: String,
    val finalUrl: String,
    val latencyMs: Long,
)

interface HttpFetcher {
    suspend fun execute(request: HttpRequest): HttpResponse
}

@Singleton
class OkHttpFetcher @Inject constructor(
    @Named("scraper") private val baseClient: OkHttpClient,
    private val cookieJar: DynamicCookieJar,
    private val proxyConfigProvider: ProxyConfigProvider,
) : HttpFetcher {

    override suspend fun execute(request: HttpRequest): HttpResponse = withContext(Dispatchers.IO) {
        val clientBuilder = baseClient.newBuilder()
            .callTimeout(request.timeoutMs.coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
        if (!request.useCookieJar) {
            clientBuilder.cookieJar(CookieJar.NO_COOKIES)
        }
        proxyConfigProvider.current().toJavaProxy()?.let { javaProxy ->
            clientBuilder.proxy(javaProxy)
        }
        val client = clientBuilder.build()

        val initialMethod = if (request.method.equals("POST", ignoreCase = true)) "POST" else "GET"
        val firstResponse = executeSingle(client, request, initialMethod)

        // Some Magnet-Robot sites define POST in site JSON but newer mirrors return 405; retry GET once
        if (initialMethod == "POST" && firstResponse.statusCode == 405) {
            return@withContext executeSingle(client, request, "GET")
        }
        firstResponse
    }

    private fun executeSingle(
        client: OkHttpClient,
        request: HttpRequest,
        method: String,
    ): HttpResponse {
        val reqBuilder = Request.Builder().url(request.url)
        val parsedUri = runCatching { URI(request.url) }.getOrNull()
        val parsedHost = parsedUri?.host
        val activeOrigin = if (parsedUri?.scheme != null && parsedUri.authority != null) {
            "${parsedUri.scheme}://${parsedUri.authority}"
        } else {
            null
        }
        val injectedUa = parsedHost?.let { cookieJar.getCustomUserAgent(it) }

        var hasUserAgent = false
        var hasAccept = false
        var hasAcceptLanguage = false
        var hasReferer = false
        var hasOrigin = false

        for ((k, v) in request.headers) {
            if (k.equals("Host", ignoreCase = true)) continue
            if (k.equals("Content-Length", ignoreCase = true)) continue
            when {
                k.equals("Origin", ignoreCase = true) && activeOrigin != null -> {
                    hasOrigin = true
                    reqBuilder.header(k, activeOrigin)
                }
                k.equals("Referer", ignoreCase = true) && activeOrigin != null -> {
                    hasReferer = true
                    val customRefUri = runCatching { URI(v.trim()) }.getOrNull()
                    val preservedPath = customRefUri?.rawPath?.takeIf { it.isNotBlank() } ?: "/"
                    val preservedQuery = customRefUri?.rawQuery?.let { "?$it" }.orEmpty()
                    reqBuilder.header(k, "$activeOrigin$preservedPath$preservedQuery")
                }
                k.equals("User-Agent", ignoreCase = true) -> {
                    hasUserAgent = true
                    reqBuilder.header(k, injectedUa ?: v)
                }
                k.equals("Accept", ignoreCase = true) -> {
                    hasAccept = true
                    reqBuilder.header(k, v)
                }
                k.equals("Accept-Language", ignoreCase = true) -> {
                    hasAcceptLanguage = true
                    reqBuilder.header(k, v)
                }
                else -> reqBuilder.header(k, v)
            }
        }
        if (!hasUserAgent) {
            reqBuilder.header("User-Agent", injectedUa ?: DEFAULT_DESKTOP_USER_AGENT)
        }
        if (!hasAccept) {
            reqBuilder.header("Accept", DEFAULT_ACCEPT)
        }
        if (!hasAcceptLanguage) {
            reqBuilder.header("Accept-Language", DEFAULT_ACCEPT_LANGUAGE)
        }
        if (!hasReferer && activeOrigin != null) {
            reqBuilder.header("Referer", "$activeOrigin/")
        }
        if (!hasOrigin && method == "POST" && activeOrigin != null) {
            reqBuilder.header("Origin", activeOrigin)
        }

        if (method == "POST") {
            val body = if (!request.jsonBody.isNullOrBlank()) {
                request.jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
            } else {
                FormBody.Builder().apply {
                    request.formBody.forEach { (k, v) -> add(k, v) }
                }.build()
            }
            reqBuilder.post(body)
        } else {
            reqBuilder.get()
        }

        val start = System.nanoTime()
        return client.newCall(reqBuilder.build()).execute().use { response ->
            val latencyMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(0L)
            val rawBytes = response.body?.bytes() ?: ByteArray(0)
            val explicitCharset = request.responseCharset?.takeIf { it.isNotBlank() }?.let {
                runCatching { Charset.forName(it) }.getOrNull()
            }
            val headerCharset = response.body?.contentType()?.charset()
            val decoded = decodeBodyBytes(rawBytes, explicitCharset ?: headerCharset)
            HttpResponse(
                statusCode = response.code,
                body = decoded,
                finalUrl = response.request.url.toString(),
                latencyMs = latencyMs,
            )
        }
    }

    private fun decodeBodyBytes(bytes: ByteArray, preferred: Charset?): String {
        if (bytes.isEmpty()) return ""
        if (preferred != null) return String(bytes, preferred)
        // Quick sniff for GBK/GB2312 meta charset in Chinese HTML sites
        val headAscii = String(bytes, 0, minOf(bytes.size, 2048), Charsets.ISO_8859_1).lowercase()
        val sniffed = when {
            headAscii.contains("charset=gbk") || headAscii.contains("charset=\"gbk\"") ||
                headAscii.contains("charset=gb2312") || headAscii.contains("charset=\"gb2312\"") ||
                headAscii.contains("charset=gb18030") -> runCatching { Charset.forName("GB18030") }.getOrNull()
            else -> null
        }
        return String(bytes, sniffed ?: Charsets.UTF_8)
    }

    companion object {
        const val DEFAULT_DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        const val DEFAULT_ACCEPT =
            "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
        const val DEFAULT_ACCEPT_LANGUAGE =
            "zh-CN,zh;q=0.9,en;q=0.8"
    }
}
