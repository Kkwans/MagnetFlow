package com.magnetflow.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class HttpRequest(
    val url: String,
    val method: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val formBody: Map<String, String> = emptyMap(),
    val timeoutMs: Long = 12_000L,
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
    private val baseClient: OkHttpClient,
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

        val reqBuilder = Request.Builder().url(request.url)
        val parsedHost = runCatching { java.net.URI(request.url).host }.getOrNull()
        val injectedUa = parsedHost?.let { cookieJar.getCustomUserAgent(it) }

        var hasUserAgent = false
        for ((k, v) in request.headers) {
            // Skip Host header so mirror origin swaps never trigger mismatched Host rejections
            if (k.equals("Host", ignoreCase = true)) continue
            if (k.equals("User-Agent", ignoreCase = true)) {
                hasUserAgent = true
                reqBuilder.header(k, injectedUa ?: v)
            } else {
                reqBuilder.header(k, v)
            }
        }
        if (!hasUserAgent) {
            reqBuilder.header("User-Agent", injectedUa ?: DEFAULT_USER_AGENT)
        }

        if (request.method.equals("POST", ignoreCase = true)) {
            val form = FormBody.Builder().apply {
                request.formBody.forEach { (k, v) -> add(k, v) }
            }.build()
            reqBuilder.post(form)
        } else {
            reqBuilder.get()
        }

        val start = System.nanoTime()
        client.newCall(reqBuilder.build()).execute().use { response ->
            val latencyMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(0L)
            HttpResponse(
                statusCode = response.code,
                body = response.body?.string().orEmpty(),
                finalUrl = response.request.url.toString(),
                latencyMs = latencyMs,
            )
        }
    }

    companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
