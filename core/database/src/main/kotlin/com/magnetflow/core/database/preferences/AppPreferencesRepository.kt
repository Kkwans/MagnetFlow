package com.magnetflow.core.database.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.magnetflow.core.model.AppPreferences
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.PlayerEngineType
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.model.TorrentEngineType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SKIN_ID = stringPreferencesKey("skin_id")
        val GLASS_STYLE = stringPreferencesKey("glass_style")
        val AMBIENT_GLOW = booleanPreferencesKey("ambient_glow")
        val PLAYER_AMBIENT_GLOW = booleanPreferencesKey("player_ambient_glow")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val CLIPBOARD_AUTO_DETECT = booleanPreferencesKey("clipboard_auto_detect")
        val AD_FILTER_ENABLED = booleanPreferencesKey("ad_filter_enabled")
        val NSFW_BLUR = booleanPreferencesKey("nsfw_blur")
        val SKIP_INTRO_SEC = intPreferencesKey("skip_intro_sec")
        val TORRENT_ENGINE = stringPreferencesKey("torrent_engine")
        val PLAYER_ENGINE = stringPreferencesKey("player_engine")
        val CACHE_SIZE_MB = intPreferencesKey("cache_size_mb")
        val DOWNLOAD_PATH = stringPreferencesKey("download_path")
        val EXTERNAL_PLAYER = stringPreferencesKey("external_player")
        val PROXY_ENABLED = booleanPreferencesKey("proxy_enabled")
        val PROXY_TYPE = stringPreferencesKey("proxy_type")
        val PROXY_HOST = stringPreferencesKey("proxy_host")
        val PROXY_PORT = intPreferencesKey("proxy_port")
        val TORRSERVER_URL = stringPreferencesKey("torrserver_url")
        val CUSTOM_CLOUD_URL = stringPreferencesKey("custom_cloud_url")
    }

    private val defaults = AppPreferences()

    val preferences: Flow<AppPreferences> = dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { enumOrDefault(it, defaults.themeMode) } ?: defaults.themeMode,
            skinId = prefs[Keys.SKIN_ID] ?: defaults.skinId,
            glassStyle = prefs[Keys.GLASS_STYLE]?.let { enumOrDefault(it, defaults.glassStyle) } ?: defaults.glassStyle,
            ambientGlow = prefs[Keys.AMBIENT_GLOW] ?: defaults.ambientGlow,
            playerAmbientGlow = prefs[Keys.PLAYER_AMBIENT_GLOW] ?: defaults.playerAmbientGlow,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: defaults.reducedMotion,
            clipboardAutoDetect = prefs[Keys.CLIPBOARD_AUTO_DETECT] ?: defaults.clipboardAutoDetect,
            adFilterEnabled = prefs[Keys.AD_FILTER_ENABLED] ?: defaults.adFilterEnabled,
            nsfwBlur = prefs[Keys.NSFW_BLUR] ?: defaults.nsfwBlur,
            skipIntroSec = prefs[Keys.SKIP_INTRO_SEC] ?: defaults.skipIntroSec,
            torrentEngine = prefs[Keys.TORRENT_ENGINE]?.let { enumOrDefault(it, defaults.torrentEngine) } ?: defaults.torrentEngine,
            playerEngine = prefs[Keys.PLAYER_ENGINE]?.let { enumOrDefault(it, defaults.playerEngine) } ?: defaults.playerEngine,
            cacheSizeMb = prefs[Keys.CACHE_SIZE_MB] ?: defaults.cacheSizeMb,
            downloadPath = prefs[Keys.DOWNLOAD_PATH] ?: defaults.downloadPath,
            externalPlayer = prefs[Keys.EXTERNAL_PLAYER] ?: defaults.externalPlayer,
            proxyEnabled = prefs[Keys.PROXY_ENABLED] ?: defaults.proxyEnabled,
            proxyType = prefs[Keys.PROXY_TYPE] ?: defaults.proxyType,
            proxyHost = prefs[Keys.PROXY_HOST] ?: defaults.proxyHost,
            proxyPort = prefs[Keys.PROXY_PORT] ?: defaults.proxyPort,
            torrServerUrl = prefs[Keys.TORRSERVER_URL] ?: defaults.torrServerUrl,
            customCloudUrl = prefs[Keys.CUSTOM_CLOUD_URL] ?: defaults.customCloudUrl,
        )
    }

    suspend fun setThemeMode(value: ThemeMode) = edit { it[Keys.THEME_MODE] = value.name }
    suspend fun setSkinId(value: String) = edit { it[Keys.SKIN_ID] = value }
    suspend fun setGlassStyle(value: GlassStyle) = edit { it[Keys.GLASS_STYLE] = value.name }
    suspend fun setAmbientGlow(value: Boolean) = edit { it[Keys.AMBIENT_GLOW] = value }
    suspend fun setPlayerAmbientGlow(value: Boolean) = edit { it[Keys.PLAYER_AMBIENT_GLOW] = value }
    suspend fun setReducedMotion(value: Boolean) = edit { it[Keys.REDUCED_MOTION] = value }
    suspend fun setClipboardAutoDetect(value: Boolean) = edit { it[Keys.CLIPBOARD_AUTO_DETECT] = value }
    suspend fun setAdFilterEnabled(value: Boolean) = edit { it[Keys.AD_FILTER_ENABLED] = value }
    suspend fun setNsfwBlur(value: Boolean) = edit { it[Keys.NSFW_BLUR] = value }
    suspend fun setSkipIntroSec(value: Int) = edit { it[Keys.SKIP_INTRO_SEC] = value }
    suspend fun setTorrentEngine(value: TorrentEngineType) = edit { it[Keys.TORRENT_ENGINE] = value.name }
    suspend fun setPlayerEngine(value: PlayerEngineType) = edit { it[Keys.PLAYER_ENGINE] = value.name }
    suspend fun setCacheSizeMb(value: Int) = edit { it[Keys.CACHE_SIZE_MB] = value }
    suspend fun setDownloadPath(value: String) = edit { it[Keys.DOWNLOAD_PATH] = value }
    suspend fun setExternalPlayer(value: String) = edit { it[Keys.EXTERNAL_PLAYER] = value }
    suspend fun setProxyEnabled(value: Boolean) = edit { it[Keys.PROXY_ENABLED] = value }
    suspend fun setProxyType(value: String) = edit { it[Keys.PROXY_TYPE] = value }
    suspend fun setProxyHost(value: String) = edit { it[Keys.PROXY_HOST] = value }
    suspend fun setProxyPort(value: Int) = edit { it[Keys.PROXY_PORT] = value }
    suspend fun setTorrServerUrl(value: String) = edit { it[Keys.TORRSERVER_URL] = value }
    suspend fun setCustomCloudUrl(value: String) = edit { it[Keys.CUSTOM_CLOUD_URL] = value }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit(block)
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        try {
            enumValueOf<T>(name)
        } catch (_: IllegalArgumentException) {
            default
        }
}
