package com.magnetflow.core.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DynamicCookieJar @Inject constructor() : CookieJar {
    private val cookieStore = ConcurrentHashMap<String, ConcurrentHashMap<String, Cookie>>()
    private val userAgents = ConcurrentHashMap<String, String>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val hostCookies = cookieStore.getOrPut(url.host.lowercase()) { ConcurrentHashMap() }
        val now = System.currentTimeMillis()
        for (cookie in cookies) {
            if (cookie.expiresAt < now) {
                hostCookies.remove(cookie.name)
            } else {
                hostCookies[cookie.name] = cookie
            }
        }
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
        if (secure) builder.secure()
        hostCookies[name] = builder.build()
    }

    fun clearHost(host: String) {
        val normalizedHost = host.lowercase()
        cookieStore.remove(normalizedHost)
        userAgents.remove(normalizedHost)
    }

    fun setCustomUserAgent(host: String, userAgent: String) {
        userAgents[host.lowercase()] = userAgent
    }

    fun getCustomUserAgent(host: String): String? = userAgents[host.lowercase()]
}
