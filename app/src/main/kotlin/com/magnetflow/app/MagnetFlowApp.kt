package com.magnetflow.app

import android.app.Application
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.database.seed.BuiltInSourcesSeeder
import com.magnetflow.core.network.DynamicCookieJar
import com.magnetflow.core.network.ProxyConfig
import com.magnetflow.core.network.ProxyConfigProvider
import com.magnetflow.core.torrent.TorrentEngine
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MagnetFlowApp : Application() {
    @Inject
    lateinit var builtInSourcesSeeder: BuiltInSourcesSeeder

    @Inject
    lateinit var preferencesRepository: AppPreferencesRepository

    @Inject
    lateinit var proxyConfigProvider: ProxyConfigProvider

    @Inject
    lateinit var cookieJar: DynamicCookieJar

    @Inject
    lateinit var torrentEngine: TorrentEngine

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        cookieJar.initPersistence(this)
        // Pre-warm DHT & session in background so magnet parsing starts hot
        torrentEngine.warmup()
        appScope.launch {
            runCatching { builtInSourcesSeeder.seedIfEmpty() }
        }
        appScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                proxyConfigProvider.update(
                    ProxyConfig(
                        enabled = prefs.proxyEnabled,
                        type = prefs.proxyType,
                        host = prefs.proxyHost,
                        port = prefs.proxyPort,
                    ),
                )
            }
        }
    }
}
