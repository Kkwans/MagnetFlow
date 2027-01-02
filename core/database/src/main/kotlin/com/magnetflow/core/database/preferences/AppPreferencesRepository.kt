package com.magnetflow.core.database.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.magnetflow.core.model.AppPreferences
import com.magnetflow.core.model.CoverFallbackStyle
import com.magnetflow.core.model.CoverIconStyle
import com.magnetflow.core.model.DetailBrowseMode
import com.magnetflow.core.model.FileLayoutMode
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.KeywordHighlightColor
import com.magnetflow.core.model.KeywordHighlightStyle
import com.magnetflow.core.model.NavBarStyle
import com.magnetflow.core.model.PlayerEngineType
import com.magnetflow.core.model.SearchResultLayout
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.model.ThumbnailSize
import com.magnetflow.core.model.TorrentEngineType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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
        val GLASS_CUSTOM_OPACITY = intPreferencesKey("glass_custom_opacity")
        val GLASS_CUSTOM_BLUR = intPreferencesKey("glass_custom_blur")
        val NAV_BAR_STYLE = stringPreferencesKey("nav_bar_style")
        val AMBIENT_GLOW = booleanPreferencesKey("ambient_glow")
        val PLAYER_AMBIENT_GLOW = booleanPreferencesKey("player_ambient_glow")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val PREDICTIVE_BACK_ENABLED = booleanPreferencesKey("predictive_back_enabled")
        val SWIPE_TAB_SWITCH = booleanPreferencesKey("swipe_tab_switch")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val CLIPBOARD_AUTO_DETECT = booleanPreferencesKey("clipboard_auto_detect")
        val AD_FILTER_ENABLED = booleanPreferencesKey("ad_filter_enabled")
        val NSFW_BLUR = booleanPreferencesKey("nsfw_blur")
        val AUTO_SORT_SOURCES_BY_LATENCY_DISPLAY = booleanPreferencesKey("auto_sort_sources_by_latency_display")
        val AUTO_SORT_ON_SEARCH_COMPLETE = booleanPreferencesKey("auto_sort_on_search_complete")
        // v20 Experimental gates
        val EXPERIMENTAL_ONLINE_PLAY = booleanPreferencesKey("experimental_online_play")
        val EXPERIMENTAL_CLOUD_DRIVE = booleanPreferencesKey("experimental_cloud_drive")
        val EXPERIMENTAL_DOWNLOAD = booleanPreferencesKey("experimental_download")
        // v20 Preview & Layout
        val SPRITE_FRAME_COUNT = intPreferencesKey("sprite_frame_count")
        val QUICK_PREVIEW_ON_CLICK = booleanPreferencesKey("quick_preview_on_click")
        val SEARCH_RESULT_LAYOUT = stringPreferencesKey("search_result_layout")
        val MASONRY_TITLE_LINES = intPreferencesKey("masonry_title_lines")
        val HIDE_EMPTY_SOURCE_TABS = booleanPreferencesKey("hide_empty_source_tabs")
        val SHOW_LIBRARY_TAB_COUNTS = booleanPreferencesKey("show_library_tab_counts")
        val KW_HIGHLIGHT_STYLE = stringPreferencesKey("kw_highlight_style")
        val KW_HIGHLIGHT_COLOR = stringPreferencesKey("kw_highlight_color")
        val COVER_FALLBACK_STYLE = stringPreferencesKey("cover_fallback_style")
        val COVER_ICON_STYLE = stringPreferencesKey("cover_icon_style")
        val COVER_ICON_BACKDROP = booleanPreferencesKey("cover_icon_backdrop")
        // v20 Search & Open
        val DEFAULT_EXTERNAL_APP = stringPreferencesKey("default_external_app")
        val SEARCH_DEFAULT_SORT = stringPreferencesKey("search_default_sort")

        val DETAIL_BROWSE_MODE = stringPreferencesKey("detail_browse_mode")
        val FILE_LAYOUT_MODE = stringPreferencesKey("file_layout_mode")
        val THUMBNAIL_SIZE = stringPreferencesKey("thumbnail_size")
        val LONG_PRESS_SPEED = floatPreferencesKey("long_press_speed")
        val DOUBLE_TAP_SEC = intPreferencesKey("double_tap_sec")
        val CONTROLS_HIDE_SEC = intPreferencesKey("controls_hide_sec")
        val LOCK_HIDE_SEC = intPreferencesKey("lock_hide_sec")
        val REMEMBER_PROGRESS = booleanPreferencesKey("remember_progress")
        val AUTO_PIP = booleanPreferencesKey("auto_pip")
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
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val preferences: Flow<AppPreferences> = dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { enumOrDefault(it, defaults.themeMode) } ?: defaults.themeMode,
            skinId = prefs[Keys.SKIN_ID] ?: defaults.skinId,
            glassStyle = prefs[Keys.GLASS_STYLE]?.let { enumOrDefault(it, defaults.glassStyle) } ?: defaults.glassStyle,
            glassCustomOpacity = prefs[Keys.GLASS_CUSTOM_OPACITY] ?: defaults.glassCustomOpacity,
            glassCustomBlur = prefs[Keys.GLASS_CUSTOM_BLUR] ?: defaults.glassCustomBlur,
            navBarStyle = prefs[Keys.NAV_BAR_STYLE]?.let { enumOrDefault(it, defaults.navBarStyle) } ?: defaults.navBarStyle,
            ambientGlow = prefs[Keys.AMBIENT_GLOW] ?: defaults.ambientGlow,
            playerAmbientGlow = prefs[Keys.PLAYER_AMBIENT_GLOW] ?: defaults.playerAmbientGlow,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: defaults.reducedMotion,
            predictiveBackEnabled = prefs[Keys.PREDICTIVE_BACK_ENABLED] ?: defaults.predictiveBackEnabled,
            swipeTabSwitch = prefs[Keys.SWIPE_TAB_SWITCH] ?: defaults.swipeTabSwitch,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: defaults.hapticFeedback,
            clipboardAutoDetect = prefs[Keys.CLIPBOARD_AUTO_DETECT] ?: defaults.clipboardAutoDetect,
            adFilterEnabled = prefs[Keys.AD_FILTER_ENABLED] ?: defaults.adFilterEnabled,
            nsfwBlur = prefs[Keys.NSFW_BLUR] ?: defaults.nsfwBlur,
            autoSortSourcesByLatencyDisplay = prefs[Keys.AUTO_SORT_SOURCES_BY_LATENCY_DISPLAY]
                ?: defaults.autoSortSourcesByLatencyDisplay,
            autoSortOnSearchComplete = prefs[Keys.AUTO_SORT_ON_SEARCH_COMPLETE]
                ?: defaults.autoSortOnSearchComplete,
            experimentalOnlinePlay = prefs[Keys.EXPERIMENTAL_ONLINE_PLAY] ?: defaults.experimentalOnlinePlay,
            experimentalCloudDrive = prefs[Keys.EXPERIMENTAL_CLOUD_DRIVE] ?: defaults.experimentalCloudDrive,
            experimentalDownload = prefs[Keys.EXPERIMENTAL_DOWNLOAD] ?: defaults.experimentalDownload,
            spriteFrameCount = prefs[Keys.SPRITE_FRAME_COUNT] ?: defaults.spriteFrameCount,
            quickPreviewOnClick = prefs[Keys.QUICK_PREVIEW_ON_CLICK] ?: defaults.quickPreviewOnClick,
            searchResultLayout = prefs[Keys.SEARCH_RESULT_LAYOUT]?.let { enumOrDefault(it, defaults.searchResultLayout) }
                ?: defaults.searchResultLayout,
            masonryTitleLines = prefs[Keys.MASONRY_TITLE_LINES] ?: defaults.masonryTitleLines,
            hideEmptySourceTabs = prefs[Keys.HIDE_EMPTY_SOURCE_TABS] ?: defaults.hideEmptySourceTabs,
            showLibraryTabCounts = prefs[Keys.SHOW_LIBRARY_TAB_COUNTS] ?: defaults.showLibraryTabCounts,
            kwHighlightStyle = prefs[Keys.KW_HIGHLIGHT_STYLE]?.let { enumOrDefault(it, defaults.kwHighlightStyle) }
                ?: defaults.kwHighlightStyle,
            kwHighlightColor = prefs[Keys.KW_HIGHLIGHT_COLOR]?.let { enumOrDefault(it, defaults.kwHighlightColor) }
                ?: defaults.kwHighlightColor,
            coverFallbackStyle = prefs[Keys.COVER_FALLBACK_STYLE]?.let { enumOrDefault(it, defaults.coverFallbackStyle) }
                ?: defaults.coverFallbackStyle,
            coverIconStyle = prefs[Keys.COVER_ICON_STYLE]?.let { enumOrDefault(it, defaults.coverIconStyle) }
                ?: defaults.coverIconStyle,
            coverIconBackdrop = prefs[Keys.COVER_ICON_BACKDROP] ?: defaults.coverIconBackdrop,
            defaultExternalApp = prefs[Keys.DEFAULT_EXTERNAL_APP] ?: defaults.defaultExternalApp,
            searchDefaultSort = prefs[Keys.SEARCH_DEFAULT_SORT] ?: defaults.searchDefaultSort,
            detailBrowseMode = prefs[Keys.DETAIL_BROWSE_MODE]?.let { enumOrDefault(it, defaults.detailBrowseMode) }
                ?: defaults.detailBrowseMode,
            fileLayoutMode = prefs[Keys.FILE_LAYOUT_MODE]?.let { enumOrDefault(it, defaults.fileLayoutMode) }
                ?: defaults.fileLayoutMode,
            thumbnailSize = prefs[Keys.THUMBNAIL_SIZE]?.let { enumOrDefault(it, defaults.thumbnailSize) }
                ?: defaults.thumbnailSize,
            longPressSpeed = prefs[Keys.LONG_PRESS_SPEED] ?: defaults.longPressSpeed,
            doubleTapSec = prefs[Keys.DOUBLE_TAP_SEC] ?: defaults.doubleTapSec,
            controlsHideSec = prefs[Keys.CONTROLS_HIDE_SEC] ?: defaults.controlsHideSec,
            lockHideSec = prefs[Keys.LOCK_HIDE_SEC] ?: defaults.lockHideSec,
            rememberProgress = prefs[Keys.REMEMBER_PROGRESS] ?: defaults.rememberProgress,
            autoPip = prefs[Keys.AUTO_PIP] ?: defaults.autoPip,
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

    /**
     * Eagerly-started singleton StateFlow so newly navigated subpages immediately read
     * the latest persisted preferences on frame 0 without flashing default Switch states.
     */
    val state: StateFlow<AppPreferences> = preferences.stateIn(
        scope = repoScope,
        started = SharingStarted.Eagerly,
        initialValue = defaults,
    )

    suspend fun setThemeMode(value: ThemeMode) = edit { it[Keys.THEME_MODE] = value.name }
    suspend fun setSkinId(value: String) = edit { it[Keys.SKIN_ID] = value }
    suspend fun setGlassStyle(value: GlassStyle) = edit { it[Keys.GLASS_STYLE] = value.name }
    suspend fun setGlassCustomOpacity(value: Int) = edit { it[Keys.GLASS_CUSTOM_OPACITY] = value }
    suspend fun setGlassCustomBlur(value: Int) = edit { it[Keys.GLASS_CUSTOM_BLUR] = value }
    suspend fun setNavBarStyle(value: NavBarStyle) = edit { it[Keys.NAV_BAR_STYLE] = value.name }
    suspend fun setAmbientGlow(value: Boolean) = edit { it[Keys.AMBIENT_GLOW] = value }
    suspend fun setPlayerAmbientGlow(value: Boolean) = edit { it[Keys.PLAYER_AMBIENT_GLOW] = value }
    suspend fun setReducedMotion(value: Boolean) = edit { it[Keys.REDUCED_MOTION] = value }
    suspend fun setPredictiveBackEnabled(value: Boolean) = edit { it[Keys.PREDICTIVE_BACK_ENABLED] = value }
    suspend fun setSwipeTabSwitch(value: Boolean) = edit { it[Keys.SWIPE_TAB_SWITCH] = value }
    suspend fun setHapticFeedback(value: Boolean) = edit { it[Keys.HAPTIC_FEEDBACK] = value }
    suspend fun setClipboardAutoDetect(value: Boolean) = edit { it[Keys.CLIPBOARD_AUTO_DETECT] = value }
    suspend fun setAdFilterEnabled(value: Boolean) = edit { it[Keys.AD_FILTER_ENABLED] = value }
    suspend fun setNsfwBlur(value: Boolean) = edit { it[Keys.NSFW_BLUR] = value }
    suspend fun setAutoSortSourcesByLatencyDisplay(value: Boolean) = edit {
        it[Keys.AUTO_SORT_SOURCES_BY_LATENCY_DISPLAY] = value
    }
    suspend fun setAutoSortOnSearchComplete(value: Boolean) = edit {
        it[Keys.AUTO_SORT_ON_SEARCH_COMPLETE] = value
    }
    suspend fun setExperimentalOnlinePlay(value: Boolean) = edit { it[Keys.EXPERIMENTAL_ONLINE_PLAY] = value }
    suspend fun setExperimentalCloudDrive(value: Boolean) = edit { it[Keys.EXPERIMENTAL_CLOUD_DRIVE] = value }
    suspend fun setExperimentalDownload(value: Boolean) = edit { it[Keys.EXPERIMENTAL_DOWNLOAD] = value }
    suspend fun setSpriteFrameCount(value: Int) = edit { it[Keys.SPRITE_FRAME_COUNT] = value }
    suspend fun setQuickPreviewOnClick(value: Boolean) = edit { it[Keys.QUICK_PREVIEW_ON_CLICK] = value }
    suspend fun setSearchResultLayout(value: SearchResultLayout) = edit { it[Keys.SEARCH_RESULT_LAYOUT] = value.name }
    suspend fun setMasonryTitleLines(value: Int) = edit { it[Keys.MASONRY_TITLE_LINES] = value }
    suspend fun setHideEmptySourceTabs(value: Boolean) = edit { it[Keys.HIDE_EMPTY_SOURCE_TABS] = value }
    suspend fun setShowLibraryTabCounts(value: Boolean) = edit { it[Keys.SHOW_LIBRARY_TAB_COUNTS] = value }
    suspend fun setKwHighlightStyle(value: KeywordHighlightStyle) = edit { it[Keys.KW_HIGHLIGHT_STYLE] = value.name }
    suspend fun setKwHighlightColor(value: KeywordHighlightColor) = edit { it[Keys.KW_HIGHLIGHT_COLOR] = value.name }
    suspend fun setCoverFallbackStyle(value: CoverFallbackStyle) = edit { it[Keys.COVER_FALLBACK_STYLE] = value.name }
    suspend fun setCoverIconStyle(value: CoverIconStyle) = edit { it[Keys.COVER_ICON_STYLE] = value.name }
    suspend fun setCoverIconBackdrop(value: Boolean) = edit { it[Keys.COVER_ICON_BACKDROP] = value }
    suspend fun setDefaultExternalApp(value: String) = edit { it[Keys.DEFAULT_EXTERNAL_APP] = value }
    suspend fun setSearchDefaultSort(value: String) = edit { it[Keys.SEARCH_DEFAULT_SORT] = value }
    suspend fun setDetailBrowseMode(value: DetailBrowseMode) = edit { it[Keys.DETAIL_BROWSE_MODE] = value.name }
    suspend fun setFileLayoutMode(value: FileLayoutMode) = edit { it[Keys.FILE_LAYOUT_MODE] = value.name }
    suspend fun setThumbnailSize(value: ThumbnailSize) = edit { it[Keys.THUMBNAIL_SIZE] = value.name }
    suspend fun setLongPressSpeed(value: Float) = edit { it[Keys.LONG_PRESS_SPEED] = value }
    suspend fun setDoubleTapSec(value: Int) = edit { it[Keys.DOUBLE_TAP_SEC] = value }
    suspend fun setControlsHideSec(value: Int) = edit { it[Keys.CONTROLS_HIDE_SEC] = value }
    suspend fun setLockHideSec(value: Int) = edit { it[Keys.LOCK_HIDE_SEC] = value }
    suspend fun setRememberProgress(value: Boolean) = edit { it[Keys.REMEMBER_PROGRESS] = value }
    suspend fun setAutoPip(value: Boolean) = edit { it[Keys.AUTO_PIP] = value }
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
