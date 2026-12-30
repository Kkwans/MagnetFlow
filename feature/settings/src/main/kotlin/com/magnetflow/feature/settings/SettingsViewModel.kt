package com.magnetflow.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.AppPreferences
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.PlayerEngineType
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.model.TorrentEngineType
import com.magnetflow.core.network.ProxyConfig
import com.magnetflow.core.network.ProxyConfigProvider
import com.magnetflow.core.updater.GitHubUpdater
import com.magnetflow.core.updater.ReleaseUpdateInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val preferences: AppPreferences,
    val bookmarkHashes: List<String>,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
    private val proxyConfigProvider: ProxyConfigProvider,
    private val bookmarkDao: BookmarkDao,
    private val searchSourceDao: SearchSourceDao,
    private val gitHubUpdater: GitHubUpdater,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppPreferences(),
    )

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    fun setSkinId(id: String) = viewModelScope.launch { preferencesRepository.setSkinId(id) }
    fun setGlassStyle(style: GlassStyle) = viewModelScope.launch { preferencesRepository.setGlassStyle(style) }
    fun setAmbientGlow(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAmbientGlow(enabled) }
    fun setReducedMotion(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setReducedMotion(enabled) }
    fun setClipboardAutoDetect(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setClipboardAutoDetect(enabled) }
    fun setAdFilterEnabled(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAdFilterEnabled(enabled) }
    fun setNsfwBlur(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setNsfwBlur(enabled) }
    fun setSkipIntroSec(sec: Int) = viewModelScope.launch { preferencesRepository.setSkipIntroSec(sec) }
    fun setPlayerEngine(engine: PlayerEngineType) = viewModelScope.launch { preferencesRepository.setPlayerEngine(engine) }
    fun setTorrentEngine(engine: TorrentEngineType) = viewModelScope.launch { preferencesRepository.setTorrentEngine(engine) }
    fun setCacheSizeMb(mb: Int) = viewModelScope.launch { preferencesRepository.setCacheSizeMb(mb) }

    fun saveProxy(enabled: Boolean, type: String, host: String, port: Int) {
        viewModelScope.launch {
            preferencesRepository.setProxyEnabled(enabled)
            preferencesRepository.setProxyType(type)
            preferencesRepository.setProxyHost(host.trim())
            preferencesRepository.setProxyPort(port.coerceIn(1, 65535))
            proxyConfigProvider.update(ProxyConfig(enabled, type, host.trim(), port.coerceIn(1, 65535)))
        }
    }

    suspend fun exportBackupJson(): String {
        val prefs = preferencesRepository.preferences.first()
        val hashes = bookmarkDao.observeAll().first().map { it.infoHash }
        return json.encodeToString(BackupPayload(preferences = prefs, bookmarkHashes = hashes))
    }

    fun checkUpdate(currentVersion: String, onResult: (ReleaseUpdateInfo?, String?) -> Unit) {
        viewModelScope.launch {
            gitHubUpdater.checkLatestRelease(currentVersion)
                .onSuccess { onResult(it, null) }
                .onFailure { onResult(null, it.message ?: "检查更新失败") }
        }
    }
}
