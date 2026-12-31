package com.magnetflow.core.model

import kotlinx.serialization.Serializable

@Serializable
data class SourcesBundleV2(
    val schemaVersion: String = "2.0.0",
    val generatedAt: String = "",
    val subscriptionMeta: SubscriptionMeta = SubscriptionMeta(),
    val sources: List<SearchSourceV2> = emptyList(),
)

@Serializable
data class SubscriptionMeta(
    val name: String = "",
    val totalSources: Int = 0,
    val updateUrl: String = "",
    val notes: String = "",
)

@Serializable
data class SearchSourceV2(
    val id: String,
    val legacyId: Int? = null,
    val name: String,
    val description: String = "",
    val enabled: Boolean = true,
    val priority: Int = 100,
    val tags: List<String> = emptyList(),
    val accessRegion: SourceAccessRegion = SourceAccessRegion.CN_DIRECT,
    val protocol: ProtocolType = ProtocolType.HTML_DECLARATIVE,
    val updatedAt: String = "",
    val mirrors: List<String> = emptyList(),
    val request: SourceRequestV2 = SourceRequestV2(),
    val parser: SourceParserV2 = SourceParserV2(),
)

@Serializable
data class SourceRequestV2(
    val method: String = "GET",
    val searchUrlTemplate: String = "",
    val encoding: String = "UTF-8",
    val spaceEncoding: String = "PERCENT_20",
    val pageStart: Int = 1,
    val jsonBodyTemplate: String = "",
    val formBodyTemplate: Map<String, String> = emptyMap(),
    val sortParamMap: Map<String, String> = emptyMap(),
    val headers: Map<String, String> = emptyMap(),
    val timeoutMs: Long = 12_000L,
    val antiBot: SourceAntiBotV2 = SourceAntiBotV2(),
)

@Serializable
data class SourceAntiBotV2(
    val useCookieJar: Boolean = true,
    val allowWebViewFallback: Boolean = true,
)

@Serializable
data class SourceParserV2(
    val engine: String = "xpath",
    val mode: String = "list_direct",
    val list: SourceListRuleV2 = SourceListRuleV2(),
    val detail: SourceDetailRuleV2 = SourceDetailRuleV2(),
)

@Serializable
data class SourceListRuleV2(
    val item: String = "",
    val title: String = "",
    val size: String = "",
    val date: String = "",
    val detailUrl: String = "",
    val magnet: String = "",
    val seeders: String = "",
    val leechers: String = "",
    val previewUrl: String = "",
    val fileCount: String = "",
    val subSource: String = "",
)

@Serializable
data class SourceDetailRuleV2(
    val magnet: String = "",
    val infoHashRegex: String = "(?i)([a-f0-9]{40}|[a-z2-7]{32})",
)
