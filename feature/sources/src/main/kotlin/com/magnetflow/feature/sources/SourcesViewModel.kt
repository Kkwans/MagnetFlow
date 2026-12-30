package com.magnetflow.feature.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceAccessRegion
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.model.SourcesBundleV2
import com.magnetflow.core.network.DynamicCookieJar
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.search.CloudflareDetector
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URI
import javax.inject.Inject

enum class SourceFilter(val label: String) {
    ALL("全部"),
    CN_DIRECT("国内直连"),
    PROXY_REQUIRED("需代理"),
    ENABLED("已启用"),
}

data class SourcesUiState(
    val allSources: List<SearchSourceEntity> = emptyList(),
    val filteredSources: List<SearchSourceEntity> = emptyList(),
    val filter: SourceFilter = SourceFilter.ALL,
    val enabledCount: Int = 0,
    val cnCount: Int = 0,
    val proxyCount: Int = 0,
    val isTesting: Boolean = false,
)

@HiltViewModel
class SourcesViewModel @Inject constructor(
    private val searchSourceDao: SearchSourceDao,
    private val httpFetcher: HttpFetcher,
    private val cookieJar: DynamicCookieJar,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val filterFlow = MutableStateFlow(SourceFilter.ALL)
    private val testingFlow = MutableStateFlow(false)

    val uiState: StateFlow<SourcesUiState> = combine(
        searchSourceDao.observeAll(),
        filterFlow,
        testingFlow,
    ) { all, filter, testing ->
        val filtered = when (filter) {
            SourceFilter.ALL -> all
            SourceFilter.CN_DIRECT -> all.filter { it.accessRegion == SourceAccessRegion.CN_DIRECT.name }
            SourceFilter.PROXY_REQUIRED -> all.filter { it.accessRegion == SourceAccessRegion.PROXY_REQUIRED.name }
            SourceFilter.ENABLED -> all.filter { it.enabled }
        }
        SourcesUiState(
            allSources = all,
            filteredSources = filtered,
            filter = filter,
            enabledCount = all.count { it.enabled },
            cnCount = all.count { it.accessRegion == SourceAccessRegion.CN_DIRECT.name },
            proxyCount = all.count { it.accessRegion == SourceAccessRegion.PROXY_REQUIRED.name },
            isTesting = testing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SourcesUiState(),
    )

    fun selectFilter(filter: SourceFilter) {
        filterFlow.value = filter
    }

    fun toggleSource(id: String, enabled: Boolean) {
        viewModelScope.launch {
            searchSourceDao.setEnabled(id, enabled, System.currentTimeMillis())
        }
    }

    fun enableOnlyCnDirect() {
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            searchSourceDao.setEnabledByRegion(SourceAccessRegion.CN_DIRECT.name, true, now)
            searchSourceDao.setEnabledByRegion(SourceAccessRegion.PROXY_REQUIRED.name, false, now)
        }
    }

    fun enableAllSources() {
        viewModelScope.launch {
            searchSourceDao.setAllEnabled(true, System.currentTimeMillis())
        }
    }

    fun pingAllSources() {
        if (testingFlow.value) return
        testingFlow.value = true
        viewModelScope.launch {
            try {
                val semaphore = Semaphore(6)
                val sources = searchSourceDao.getAll()
                coroutineScope {
                    sources.map { entity ->
                        async {
                            semaphore.withPermit {
                                val target = entity.activeMirror.ifBlank { return@withPermit }
                                val start = System.nanoTime()
                                val res = runCatching {
                                    httpFetcher.execute(
                                        HttpRequest(
                                            url = target,
                                            method = "GET",
                                            timeoutMs = 5_000L,
                                        ),
                                    )
                                }
                                val elapsed = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                                val now = System.currentTimeMillis()
                                val response = res.getOrNull()
                                val status = when {
                                    response == null -> SourceStatus.TIMEOUT
                                    CloudflareDetector.isBlocked(response.statusCode, response.body) -> SourceStatus.CF_BLOCKED
                                    response.statusCode in 200..499 -> SourceStatus.OK
                                    else -> SourceStatus.ERROR
                                }
                                searchSourceDao.updateHealth(
                                    id = entity.id,
                                    latencyMs = if (status == SourceStatus.OK) elapsed else null,
                                    status = status.name,
                                    activeMirror = target,
                                    updatedAt = now,
                                )
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                testingFlow.value = false
            }
        }
    }

    fun importFromJsonOrUrl(raw: String, onDone: (Int, String?) -> Unit) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            onDone(0, "内容为空")
            return
        }
        viewModelScope.launch {
            val content = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                val fetched = runCatching {
                    httpFetcher.execute(HttpRequest(url = trimmed, timeoutMs = 10_000L))
                }.getOrNull()
                if (fetched == null || fetched.statusCode !in 200..299) {
                    onDone(0, "拉取规则链接失败")
                    return@launch
                }
                fetched.body
            } else {
                trimmed
            }

            val parsedSources = runCatching {
                if (content.trimStart().startsWith("[")) {
                    json.decodeFromString<List<SearchSourceV2>>(content)
                } else {
                    json.decodeFromString<SourcesBundleV2>(content).sources
                }
            }.getOrNull()

            if (parsedSources.isNullOrEmpty()) {
                onDone(0, "规则格式无效，请检查 JSON")
                return@launch
            }

            val existing = searchSourceDao.getAll().associateBy { it.id }
            val now = System.currentTimeMillis()
            val merged = parsedSources.map { src ->
                val prev = existing[src.id]
                SearchSourceEntity(
                    id = src.id,
                    name = src.name,
                    // Preserve user local enabled toggle when updating existing rules
                    enabled = prev?.enabled ?: src.enabled,
                    priority = src.priority,
                    tagsJson = json.encodeToString(src.tags),
                    ruleJson = json.encodeToString(src),
                    activeMirror = src.mirrors.firstOrNull().orEmpty(),
                    latencyMs = prev?.latencyMs,
                    status = prev?.status ?: SourceStatus.UNKNOWN.name,
                    accessRegion = src.accessRegion.name,
                    subscriptionUrl = trimmed.takeIf { it.startsWith("http") } ?: prev?.subscriptionUrl,
                    updatedAt = now,
                )
            }
            searchSourceDao.upsertAll(merged)
            onDone(merged.size, null)
        }
    }

    fun onCloudflareUnlocked(source: SearchSourceEntity, cookieHeader: String?, userAgent: String?) {
        val host = runCatching { URI(source.activeMirror).host }.getOrNull() ?: return
        if (!userAgent.isNullOrBlank()) {
            cookieJar.setCustomUserAgent(host, userAgent)
        }
        if (!cookieHeader.isNullOrBlank()) {
            cookieHeader.split(";").forEach { pair ->
                val parts = pair.trim().split("=", limit = 2)
                if (parts.size == 2) {
                    cookieJar.injectCookie(host, parts[0].trim(), parts[1].trim())
                }
            }
        }
        viewModelScope.launch {
            searchSourceDao.updateHealth(
                id = source.id,
                latencyMs = source.latencyMs,
                status = SourceStatus.OK.name,
                activeMirror = source.activeMirror,
                updatedAt = System.currentTimeMillis(),
            )
        }
    }
}
