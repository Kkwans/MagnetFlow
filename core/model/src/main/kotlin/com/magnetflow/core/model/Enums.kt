package com.magnetflow.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    FOLLOW_SYSTEM,
    DARK,
    LIGHT,
}

@Serializable
enum class GlassStyle {
    LIQUID,
    SOFT,
    SOLID,
}

@Serializable
enum class TorrentEngineType {
    LOCAL_JLIBTORRENT,
    REMOTE_TORRSERVER,
}

@Serializable
enum class PlayerEngineType {
    LIBMPV,
    MEDIA3,
}

@Serializable
enum class SourceStatus {
    UNKNOWN,
    OK,
    TIMEOUT,
    CF_BLOCKED,
    ERROR,
}

@Serializable
enum class DownloadStatus {
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    ERROR,
}

@Serializable
enum class MediaCategory {
    VIDEO,
    IMAGE,
    ARCHIVE,
    AUDIO,
    OTHER,
}

@Serializable
enum class SourceAccessRegion {
    CN_DIRECT,
    PROXY_REQUIRED,
}

@Serializable
enum class NavBarStyle {
    FLOATING_PILL,
    CLASSIC_BAR,
}

@Serializable
enum class DetailBrowseMode {
    GROUPED_COLLAPSIBLE,
    FOLDER_TREE,
}

@Serializable
enum class FileLayoutMode {
    THUMBNAIL,
    GRID,
    COMPACT,
}

@Serializable
enum class ThumbnailSize {
    SMALL,
    MEDIUM,
    LARGE,
}

@Serializable
enum class SearchResultLayout {
    MASONRY,
    CARD,
    LIST,
    MINIMAL,
}

@Serializable
enum class KeywordHighlightStyle {
    TEXT,
    PILL,
    UNDERLINE,
}

@Serializable
enum class KeywordHighlightColor {
    ACCENT,
    AMBER,
    EMERALD,
    SKY,
    ROSE,
}

@Serializable
enum class ProtocolType {
    JSON_API,
    RSS_XML,
    AGGREGATOR,
    HTML_DECLARATIVE,
}

@Serializable
enum class CoverFallbackStyle {
    SATIN,
    AMBIENT,
}

@Serializable
enum class CoverIconStyle {
    EDITORIAL,
    GEOMETRIC,
    SOLID,
    GLYPH,
}
