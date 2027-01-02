package com.magnetflow.core.model

import kotlinx.serialization.Serializable

@Serializable
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.FOLLOW_SYSTEM,
    val skinId: String = "darkroom",
    val glassStyle: GlassStyle = GlassStyle.LIQUID,
    val glassCustomOpacity: Int = -1,
    val glassCustomBlur: Int = -1,
    val navBarStyle: NavBarStyle = NavBarStyle.FLOATING_PILL,
    val ambientGlow: Boolean = true,
    val playerAmbientGlow: Boolean = true,
    val reducedMotion: Boolean = false,
    val predictiveBackEnabled: Boolean = true,
    val swipeTabSwitch: Boolean = true,
    val hapticFeedback: Boolean = true,
    val clipboardAutoDetect: Boolean = true,
    val adFilterEnabled: Boolean = true,
    val nsfwBlur: Boolean = false,
    val autoSortSourcesByLatencyDisplay: Boolean = true,
    val autoSortOnSearchComplete: Boolean = true,
    // v20 Experimental Feature Gates (ALL OFF by default)
    val experimentalOnlinePlay: Boolean = false,
    val experimentalCloudDrive: Boolean = false,
    val experimentalDownload: Boolean = false,
    // v20 Preview & Layout
    val spriteFrameCount: Int = 6, // 6 = balanced 2x3 default; 0 = show all available previews
    val quickPreviewOnClick: Boolean = true, // true = single-click quick preview, double-click detail
    val searchResultLayout: SearchResultLayout = SearchResultLayout.MASONRY,
    val masonryTitleLines: Int = 0, // 0 = full title, 1..3 = maxLines
    val hideEmptySourceTabs: Boolean = true,
    val showLibraryTabCounts: Boolean = false,
    val kwHighlightStyle: KeywordHighlightStyle = KeywordHighlightStyle.TEXT,
    val kwHighlightColor: KeywordHighlightColor = KeywordHighlightColor.ACCENT,
    val coverFallbackStyle: CoverFallbackStyle = CoverFallbackStyle.SATIN,
    val coverIconStyle: CoverIconStyle = CoverIconStyle.EDITORIAL,
    val coverIconBackdrop: Boolean = false,
    // v20 Search & External Open
    val defaultExternalApp: String = "", // "" (ask every time) | "thunder" | "115" | "pikpak" | "system"
    val searchDefaultSort: String = "RELEVANCE",
    val detailBrowseMode: DetailBrowseMode = DetailBrowseMode.FOLDER_TREE,
    val fileLayoutMode: FileLayoutMode = FileLayoutMode.THUMBNAIL,
    val thumbnailSize: ThumbnailSize = ThumbnailSize.MEDIUM,
    val longPressSpeed: Float = 3.0f,
    val doubleTapSec: Int = 10,
    val controlsHideSec: Int = 5,
    val lockHideSec: Int = 3,
    val rememberProgress: Boolean = true,
    val autoPip: Boolean = false,
    val torrentEngine: TorrentEngineType = TorrentEngineType.LOCAL_JLIBTORRENT,
    val playerEngine: PlayerEngineType = PlayerEngineType.LIBMPV,
    val cacheSizeMb: Int = 1024,
    val downloadPath: String = "/Download/MagnetFlow",
    val externalPlayer: String = "SYSTEM_CHOOSER",
    val proxyEnabled: Boolean = false,
    val proxyType: String = "HTTP",
    val proxyHost: String = "127.0.0.1",
    val proxyPort: Int = 7890,
    val torrServerUrl: String = "",
    val customCloudUrl: String = "",
)
