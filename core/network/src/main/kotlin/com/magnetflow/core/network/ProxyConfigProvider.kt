package com.magnetflow.core.network

import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

data class ProxyConfig(
    val enabled: Boolean = false,
    val type: String = "HTTP",
    val host: String = "127.0.0.1",
    val port: Int = 7890,
) {
    fun toJavaProxy(): Proxy? {
        if (!enabled || host.isBlank() || port !in 1..65535) return null
        val proxyType = if (type.equals("SOCKS", ignoreCase = true) || type.equals("SOCKS5", ignoreCase = true)) {
            Proxy.Type.SOCKS
        } else {
            Proxy.Type.HTTP
        }
        return Proxy(proxyType, InetSocketAddress(host.trim(), port))
    }
}

@Singleton
class ProxyConfigProvider @Inject constructor() {
    private val configRef = AtomicReference(ProxyConfig())

    fun update(config: ProxyConfig) {
        configRef.set(config)
    }

    fun current(): ProxyConfig = configRef.get()
}
