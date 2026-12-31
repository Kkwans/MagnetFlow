package com.magnetflow.core.network.di

import com.magnetflow.core.network.DynamicCookieJar
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.OkHttpFetcher
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.Inet6Address
import java.net.InetAddress
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

@Module
@InstallIn(SingletonComponent::class)
abstract class NetworkModule {

    @Binds
    @Singleton
    abstract fun bindHttpFetcher(impl: OkHttpFetcher): HttpFetcher

    companion object {
        private val ipv4PreferredDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val addresses = Dns.SYSTEM.lookup(hostname)
                return addresses.sortedBy { it is Inet6Address }
            }
        }

        @Provides
        @Singleton
        fun provideOkHttpClient(cookieJar: DynamicCookieJar): OkHttpClient =
            OkHttpClient.Builder()
                .dns(ipv4PreferredDns)
                .cookieJar(cookieJar)
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()

        @Provides
        @Singleton
        @Named("scraper")
        fun provideScraperOkHttpClient(cookieJar: DynamicCookieJar): OkHttpClient {
            val trustAllManager = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
            val sslContext = SSLContext.getInstance("TLS").apply {
                init(null, arrayOf<TrustManager>(trustAllManager), SecureRandom())
            }
            return OkHttpClient.Builder()
                .dns(ipv4PreferredDns)
                .cookieJar(cookieJar)
                .sslSocketFactory(sslContext.socketFactory, trustAllManager)
                .hostnameVerifier(HostnameVerifier { _, _ -> true })
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(4_500, TimeUnit.MILLISECONDS)
                .readTimeout(12_000, TimeUnit.MILLISECONDS)
                .writeTimeout(8_000, TimeUnit.MILLISECONDS)
                .build()
        }
    }
}
