package com.magnetflow.app

import android.app.Application
import com.magnetflow.core.database.seed.BuiltInSourcesSeeder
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

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            runCatching { builtInSourcesSeeder.seedIfEmpty() }
        }
    }
}
