package com.magnetflow.core.network.di

import com.magnetflow.core.network.DynamicCookieJar
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.OkHttpFetcher
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NetworkModule {

    @Binds
    @Singleton
    abstract fun bindHttpFetcher(impl: OkHttpFetcher): HttpFetcher

    companion object {
        @Provides
        @Singleton
        fun provideOkHttpClient(cookieJar: DynamicCookieJar): OkHttpClient =
            OkHttpClient.Builder()
                .cookieJar(cookieJar)
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()
    }
}
