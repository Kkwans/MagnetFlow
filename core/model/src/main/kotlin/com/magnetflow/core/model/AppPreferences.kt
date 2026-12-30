package com.magnetflow.core.model

import kotlinx.serialization.Serializable

@Serializable
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.FOLLOW_SYSTEM,
    val skinId: String = "darkroom",
    val glassStyle: GlassStyle = GlassStyle.LIQUID,
    val ambientGlow: Boolean = true,
    val playerAmbientGlow: Boolean = true,
    val reducedMotion: Boolean = false,
    val clipboardAutoDetect: Boolean = true,
    val adFilterEnabled: Boolean = true,
    val nsfwBlur: Boolean = false,
    val skipIntroSec: Int = 0,
    val torrentEngine: TorrentEngineType = TorrentEngineType.LOCAL_JLIBTORRENT,
    val playerEngine: PlayerEngineType = PlayerEngineType.LIBMPV,
    val cacheSizeMb: Int = 128,
    val downloadPath: String = "/Download/MagnetFlow",
    val externalPlayer: String = "SYSTEM_CHOOSER",
    val proxyEnabled: Boolean = false,
    val proxyType: String = "HTTP",
    val proxyHost: String = "127.0.0.1",
    val proxyPort: Int = 7890,
    val torrServerUrl: String = "",
    val customCloudUrl: String = "",
)
