package com.magnetflow.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.BookmarkDao
import com.magnetflow.core.database.dao.SearchHistoryDao
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.AppPreferences
import com.magnetflow.core.model.CoverFallbackStyle
import com.magnetflow.core.model.CoverIconStyle
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.KeywordHighlightColor
import com.magnetflow.core.model.KeywordHighlightStyle
import com.magnetflow.core.model.NavBarStyle
import com.magnetflow.core.model.PlayerEngineType
import com.magnetflow.core.model.SearchResultLayout
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.model.TorrentEngineType
import com.magnetflow.core.network.ProxyConfig
import com.magnetflow.core.network.ProxyConfigProvider
import com.magnetflow.core.updater.InAppUpdateManager
import com.magnetflow.core.updater.InAppUpdateState
import com.magnetflow.core.updater.InstallLaunchResult
import com.magnetflow.core.updater.ReleaseUpdateInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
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
    private val searchHistoryDao: SearchHistoryDao,
    private val updateManager: InAppUpdateManager,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    val preferences: StateFlow<AppPreferences> = preferencesRepository.state

    val updateState: StateFlow<InAppUpdateState> = updateManager.state

    private val _cacheUsageBytes = MutableStateFlow(0L)
    val cacheUsageBytes: StateFlow<Long> = _cacheUsageBytes.asStateFlow()

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    fun setSkinId(id: String) = viewModelScope.launch { preferencesRepository.setSkinId(id) }
    fun setGlassStyle(style: GlassStyle) = viewModelScope.launch { preferencesRepository.setGlassStyle(style) }
    fun setGlassCustomOpacity(opacity: Int) = viewModelScope.launch { preferencesRepository.setGlassCustomOpacity(opacity) }
    fun setGlassCustomBlur(blurDp: Int) = viewModelScope.launch { preferencesRepository.setGlassCustomBlur(blurDp) }
    fun resetGlassCustomParams() = viewModelScope.launch {
        preferencesRepository.setGlassCustomOpacity(-1)
        preferencesRepository.setGlassCustomBlur(-1)
    }
    fun setNavBarStyle(style: NavBarStyle) = viewModelScope.launch { preferencesRepository.setNavBarStyle(style) }
    fun setAmbientGlow(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAmbientGlow(enabled) }
    fun setPlayerAmbientGlow(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setPlayerAmbientGlow(enabled) }
    fun setReducedMotion(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setReducedMotion(enabled) }
    fun setPredictiveBackEnabled(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setPredictiveBackEnabled(enabled) }
    fun setSwipeTabSwitch(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setSwipeTabSwitch(enabled) }
    fun setHapticFeedback(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setHapticFeedback(enabled) }
    fun setClipboardAutoDetect(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setClipboardAutoDetect(enabled) }
    fun setAdFilterEnabled(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAdFilterEnabled(enabled) }
    fun setNsfwBlur(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setNsfwBlur(enabled) }
    fun setAutoSortSourcesByLatencyDisplay(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAutoSortSourcesByLatencyDisplay(enabled) }
    fun setAutoSortOnSearchComplete(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAutoSortOnSearchComplete(enabled) }
    // v20 Experimental
    fun setExperimentalOnlinePlay(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setExperimentalOnlinePlay(enabled) }
    fun setExperimentalCloudDrive(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setExperimentalCloudDrive(enabled) }
    fun setExperimentalDownload(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setExperimentalDownload(enabled) }
    // v20 Preview & Layout
    fun setSpriteFrameCount(count: Int) = viewModelScope.launch { preferencesRepository.setSpriteFrameCount(count) }
    fun setQuickPreviewOnClick(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setQuickPreviewOnClick(enabled) }
    fun setSearchResultLayout(layout: SearchResultLayout) = viewModelScope.launch { preferencesRepository.setSearchResultLayout(layout) }
    fun setMasonryTitleLines(lines: Int) = viewModelScope.launch { preferencesRepository.setMasonryTitleLines(lines) }
    fun setHideEmptySourceTabs(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setHideEmptySourceTabs(enabled) }
    fun setShowLibraryTabCounts(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setShowLibraryTabCounts(enabled) }
    fun setKwHighlightStyle(style: KeywordHighlightStyle) = viewModelScope.launch { preferencesRepository.setKwHighlightStyle(style) }
    fun setKwHighlightColor(color: KeywordHighlightColor) = viewModelScope.launch { preferencesRepository.setKwHighlightColor(color) }
    fun setCoverFallbackStyle(style: CoverFallbackStyle) = viewModelScope.launch { preferencesRepository.setCoverFallbackStyle(style) }
    fun setCoverIconStyle(style: CoverIconStyle) = viewModelScope.launch { preferencesRepository.setCoverIconStyle(style) }
    fun setCoverIconBackdrop(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setCoverIconBackdrop(enabled) }
    // v20 Search & External Open
    fun setDefaultExternalApp(appId: String) = viewModelScope.launch { preferencesRepository.setDefaultExternalApp(appId) }
    fun setSearchDefaultSort(sort: String) = viewModelScope.launch { preferencesRepository.setSearchDefaultSort(sort) }
    // Player & Storage
    fun setLongPressSpeed(speed: Float) = viewModelScope.launch { preferencesRepository.setLongPressSpeed(speed) }
    fun setDoubleTapSec(sec: Int) = viewModelScope.launch { preferencesRepository.setDoubleTapSec(sec) }
    fun setControlsHideSec(sec: Int) = viewModelScope.launch { preferencesRepository.setControlsHideSec(sec) }
    fun setLockHideSec(sec: Int) = viewModelScope.launch { preferencesRepository.setLockHideSec(sec) }
    fun setRememberProgress(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setRememberProgress(enabled) }
    fun setAutoPip(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAutoPip(enabled) }
    fun setPlayerEngine(engine: PlayerEngineType) = viewModelScope.launch { preferencesRepository.setPlayerEngine(engine) }
    fun setTorrentEngine(engine: TorrentEngineType) = viewModelScope.launch { preferencesRepository.setTorrentEngine(engine) }
    fun setTorrServerUrl(url: String) = viewModelScope.launch { preferencesRepository.setTorrServerUrl(url.trim()) }
    fun setCacheSizeMb(mb: Int) = viewModelScope.launch { preferencesRepository.setCacheSizeMb(mb) }

    fun clearSearchHistory() = viewModelScope.launch { searchHistoryDao.clearAll() }

    fun refreshCacheUsage(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheUsageBytes.value = computeTotalCacheBytes(context)
        }
    }

    fun clearCache(context: Context, onDone: (Long) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val before = computeTotalCacheBytes(context)
            val roots = listOfNotNull(context.cacheDir, context.externalCacheDir)
            roots.forEach { root ->
                root.listFiles()?.forEach { child ->
                    runCatching { child.deleteRecursively() }
                }
            }
            val after = computeTotalCacheBytes(context)
            _cacheUsageBytes.value = after
            onDone((before - after).coerceAtLeast(0L))
        }
    }

    private fun computeTotalCacheBytes(context: Context): Long {
        val roots = listOfNotNull(context.cacheDir, context.externalCacheDir)
        return roots.sumOf { root ->
            runCatching {
                if (!root.exists()) 0L
                else root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            }.getOrDefault(0L)
        }
    }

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

    fun checkUpdates(currentVersion: String) = updateManager.checkUpdates(currentVersion)
    fun selectUpdateCandidate(info: ReleaseUpdateInfo) = updateManager.selectCandidate(info)
    fun downloadUpdate(info: ReleaseUpdateInfo) = updateManager.downloadUpdate(info)
    fun cancelUpdateDownload() = updateManager.cancelDownload()
    fun installDownloadedUpdate(context: Context, apkFile: File): InstallLaunchResult =
        updateManager.installApk(context, apkFile)
}
