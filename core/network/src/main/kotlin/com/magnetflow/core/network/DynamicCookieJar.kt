package com.magnetflow.core.network

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DynamicCookieJar @Inject constructor() : CookieJar {
    private val cookieStore = ConcurrentHashMap<String, ConcurrentHashMap<String, Cookie>>()
    private val userAgents = ConcurrentHashMap<String, String>()

    @Volatile
    private var prefs: SharedPreferences? = null

    fun initPersistence(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        loadAllFromPrefs(sp)
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val host = url.host.lowercase()
        val hostCookies = cookieStore.getOrPut(host) { ConcurrentHashMap() }
        val now = System.currentTimeMillis()
        var changed = false
        for (cookie in cookies) {
            if (cookie.expiresAt < now) {
                if (hostCookies.remove(cookie.name) != null) changed = true
            } else {
                hostCookies[cookie.name] = cookie
                changed = true
            }
        }
        if (changed) persistHost(host)
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val host = url.host.lowercase()
        val now = System.currentTimeMillis()
        val results = mutableListOf<Cookie>()
        cookieStore.forEach { (storedHost, cookiesMap) ->
            if (host == storedHost || host.endsWith(".$storedHost")) {
                val iterator = cookiesMap.entries.iterator()
                while (iterator.hasNext()) {
                    val cookie = iterator.next().value
                    if (cookie.expiresAt < now) {
                        iterator.remove()
                    } else {
                        results.add(cookie)
                    }
                }
            }
        }
        return results
    }

    fun injectCookie(host: String, name: String, value: String, secure: Boolean = true) {
        val normalizedHost = host.lowercase()
        val hostCookies = cookieStore.getOrPut(normalizedHost) { ConcurrentHashMap() }
        val builder = Cookie.Builder()
            .name(name)
            .value(value)
            .domain(normalizedHost)
            .path("/")
            .expiresAt(System.currentTimeMillis() + DEFAULT_COOKIE_TTL_MS)
        if (secure) builder.secure()
        hostCookies[name] = builder.build()
        persistHost(normalizedHost)
    }

    /**
     * Imports a raw WebView `CookieManager.getCookie(url)` header string into this CookieJar
     * and persists it for future OkHttp requests.
     */
    fun syncFromWebView(url: String, cookieHeader: String?, userAgent: String? = null) {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return
        val secure = url.startsWith("https://", ignoreCase = true)
        if (!userAgent.isNullOrBlank()) {
            setCustomUserAgent(host, userAgent)
        }
        if (cookieHeader.isNullOrBlank()) return
        val hostCookies = cookieStore.getOrPut(host) { ConcurrentHashMap() }
        val expiresAt = System.currentTimeMillis() + DEFAULT_COOKIE_TTL_MS
        cookieHeader.split(';').forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val name = part.substring(0, idx).trim()
                val value = part.substring(idx + 1).trim()
                if (name.isNotEmpty()) {
                    val builder = Cookie.Builder()
                        .name(name)
                        .value(value)
                        .domain(host)
                        .path("/")
                        .expiresAt(expiresAt)
                    if (secure) builder.secure()
                    hostCookies[name] = builder.build()
                }
            }
        }
        persistHost(host)
    }

    fun clearHost(host: String) {
        val normalizedHost = host.lowercase()
        cookieStore.remove(normalizedHost)
        userAgents.remove(normalizedHost)
        prefs?.edit()
            ?.remove("$KEY_PREFIX_COOKIE$normalizedHost")
            ?.remove("$KEY_PREFIX_UA$normalizedHost")
            ?.apply()
    }

    fun setCustomUserAgent(host: String, userAgent: String) {
        val normalizedHost = host.lowercase()
        userAgents[normalizedHost] = userAgent
        prefs?.edit()?.putString("$KEY_PREFIX_UA$normalizedHost", userAgent)?.apply()
    }

    fun getCustomUserAgent(host: String): String? = userAgents[host.lowercase()]

    private fun persistHost(host: String) {
        val sp = prefs ?: return
        val map = cookieStore[host]
        if (map == null || map.isEmpty()) {
            sp.edit().remove("$KEY_PREFIX_COOKIE$host").apply()
            return
        }
        val now = System.currentTimeMillis()
        val encoded = map.values
            .filter { it.expiresAt >= now }
            .joinToString(separator = RECORD_SEP) { cookie ->
                listOf(
                    cookie.name,
                    cookie.value,
                    cookie.domain,
                    cookie.path,
                    cookie.expiresAt.toString(),
                    if (cookie.secure) "1" else "0",
                    if (cookie.httpOnly) "1" else "0",
                ).joinToString(FIELD_SEP)
            }
        sp.edit().putString("$KEY_PREFIX_COOKIE$host", encoded).apply()
    }

    private fun loadAllFromPrefs(sp: SharedPreferences) {
        val now = System.currentTimeMillis()
        for ((key, value) in sp.all) {
            val str = value as? String ?: continue
            when {
                key.startsWith(KEY_PREFIX_UA) -> {
                    val host = key.removePrefix(KEY_PREFIX_UA)
                    if (str.isNotBlank()) userAgents[host] = str
                }
                key.startsWith(KEY_PREFIX_COOKIE) -> {
                    val host = key.removePrefix(KEY_PREFIX_COOKIE)
                    val hostCookies = ConcurrentHashMap<String, Cookie>()
                    str.split(RECORD_SEP).forEach { record ->
                        val parts = record.split(FIELD_SEP)
                        if (parts.size >= 7) {
                            val expiresAt = parts[4].toLongOrNull() ?: return@forEach
                            if (expiresAt < now) return@forEach
                            runCatching {
                                val builder = Cookie.Builder()
                                    .name(parts[0])
                                    .value(parts[1])
                                    .domain(parts[2])
                                    .path(parts[3])
                                    .expiresAt(expiresAt)
                                if (parts[5] == "1") builder.secure()
                                if (parts[6] == "1") builder.httpOnly()
                                hostCookies[parts[0]] = builder.build()
                            }
                        }
                    }
                    if (hostCookies.isNotEmpty()) {
                        cookieStore[host] = hostCookies
                    }
                }
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "magnetflow_cookies"
        private const val KEY_PREFIX_COOKIE = "c:"
        private const val KEY_PREFIX_UA = "ua:"
        private const val RECORD_SEP = "\n"
        private const val FIELD_SEP = "\t"
        private const val DEFAULT_COOKIE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    }
}
