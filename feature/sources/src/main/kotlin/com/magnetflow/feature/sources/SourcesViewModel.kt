package com.magnetflow.feature.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceAccessRegion
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.model.SourcesBundleV2
import com.magnetflow.core.network.DynamicCookieJar
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.search.CloudflareDetector
import com.magnetflow.core.search.UrlTemplateBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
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
import java.net.SocketTimeoutException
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
    val failedCount: Int = 0,
    val isTesting: Boolean = false,
    val pingingIds: Set<String> = emptySet(),
    val pingCompleted: Int = 0,
    val pingTotal: Int = 0,
    val isReorderMode: Boolean = false,
    val autoSortByLatencyDisplay: Boolean = true,
)

private data class PingRuntimeState(
    val isTesting: Boolean = false,
    val pingingIds: Set<String> = emptySet(),
    val pingCompleted: Int = 0,
    val pingTotal: Int = 0,
)

@HiltViewModel
class SourcesViewModel @Inject constructor(
    private val searchSourceDao: SearchSourceDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val httpFetcher: HttpFetcher,
    private val cookieJar: DynamicCookieJar,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val filterFlow = MutableStateFlow(SourceFilter.ALL)
    private val reorderModeFlow = MutableStateFlow(false)
    private val pingStateFlow = MutableStateFlow(PingRuntimeState())
    private var pingJob: Job? = null

    val uiState: StateFlow<SourcesUiState> = combine(
        searchSourceDao.observeAll(),
        filterFlow,
        pingStateFlow,
        reorderModeFlow,
        preferencesRepository.preferences,
    ) { all, filter, ping, reorderMode, prefs ->
        val filteredRaw = when (filter) {
            SourceFilter.ALL -> all
            SourceFilter.CN_DIRECT -> all.filter { it.accessRegion == SourceAccessRegion.CN_DIRECT.name }
            SourceFilter.PROXY_REQUIRED -> all.filter { it.accessRegion == SourceAccessRegion.PROXY_REQUIRED.name }
            SourceFilter.ENABLED -> all.filter { it.enabled }
        }
        // Display-only REAL-TIME copy sort: re-ranks live during ping as each source finishes!
        // NEVER modifies DB sortOrder or search result priority.
        val displayed = if (prefs.autoSortSourcesByLatencyDisplay && !reorderMode) {
            filteredRaw.sortedWith(
                compareBy<SearchSourceEntity> { entity ->
                    when (entity.status) {
                        SourceStatus.OK.name -> if (entity.latencyMs != null) 0 else 1
                        SourceStatus.UNKNOWN.name -> 2
                        SourceStatus.CF_BLOCKED.name -> 3
                        else -> 4
                    }
                }.thenBy { it.latencyMs ?: Long.MAX_VALUE }.thenBy { it.sortOrder },
            )
        } else {
            filteredRaw
        }
        val failedCount = all.count {
            it.enabled && (it.status == SourceStatus.TIMEOUT.name || it.status == SourceStatus.ERROR.name)
        }
        SourcesUiState(
            allSources = all,
            filteredSources = displayed,
            filter = filter,
            enabledCount = all.count { it.enabled },
            cnCount = all.count { it.accessRegion == SourceAccessRegion.CN_DIRECT.name },
            proxyCount = all.count { it.accessRegion == SourceAccessRegion.PROXY_REQUIRED.name },
            failedCount = failedCount,
            isTesting = ping.isTesting,
            pingingIds = ping.pingingIds,
            pingCompleted = ping.pingCompleted,
            pingTotal = ping.pingTotal,
            isReorderMode = reorderMode,
            autoSortByLatencyDisplay = prefs.autoSortSourcesByLatencyDisplay,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SourcesUiState(),
    )

    fun selectFilter(filter: SourceFilter) {
        filterFlow.value = filter
    }

    fun toggleReorderMode() {
        reorderModeFlow.value = !reorderModeFlow.value
    }

    fun setAutoSortByLatencyDisplay(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSortSourcesByLatencyDisplay(enabled)
        }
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

    fun disableFailedSources(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val failedIds = searchSourceDao.getAll()
                .filter { it.enabled && (it.status == SourceStatus.TIMEOUT.name || it.status == SourceStatus.ERROR.name) }
                .map { it.id }
            if (failedIds.isNotEmpty()) {
                searchSourceDao.setEnabledByIds(failedIds, false, System.currentTimeMillis())
            }
            onDone(failedIds.size)
        }
    }

    fun sortByLatency(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val all = searchSourceDao.getAll()
            val sorted = all.sortedWith(
                compareBy<SearchSourceEntity> { entity ->
                    when (entity.status) {
                        SourceStatus.OK.name -> if (entity.latencyMs != null) 0 else 1
                        SourceStatus.UNKNOWN.name -> 2
                        SourceStatus.CF_BLOCKED.name -> 3
                        else -> 4
                    }
                }.thenBy { it.latencyMs ?: Long.MAX_VALUE }.thenBy { it.name },
            )
            searchSourceDao.updateSortOrders(sorted.map { it.id })
            onDone()
        }
    }

    fun moveSource(id: String, delta: Int) {
        viewModelScope.launch {
            val list = searchSourceDao.getAll().toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx < 0) return@launch
            val targetIdx = (idx + delta).coerceIn(0, list.lastIndex)
            if (targetIdx == idx) return@launch
            val item = list.removeAt(idx)
            list.add(targetIdx, item)
            searchSourceDao.updateSortOrders(list.map { it.id })
        }
    }

    fun pinToTop(id: String) {
        viewModelScope.launch {
            val list = searchSourceDao.getAll().toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx <= 0) return@launch
            val item = list.removeAt(idx)
            list.add(0, item)
            searchSourceDao.updateSortOrders(list.map { it.id })
        }
    }

    fun stopPing() {
        pingJob?.cancel()
        pingJob = null
        pingStateFlow.value = PingRuntimeState()
    }

    fun pingAllSources() {
        if (pingStateFlow.value.isTesting) {
            stopPing()
            return
        }
        pingJob = viewModelScope.launch {
            val sources = searchSourceDao.getAll()
            if (sources.isEmpty()) return@launch
            pingStateFlow.value = PingRuntimeState(
                isTesting = true,
                pingingIds = emptySet(),
                pingCompleted = 0,
                pingTotal = sources.size,
            )
            try {
                val semaphore = Semaphore(6)
                coroutineScope {
                    sources.map { entity ->
                        async {
                            semaphore.withPermit {
                                pingStateFlow.update { it.copy(pingingIds = it.pingingIds + entity.id) }
                                try {
                                    pingOneInternal(entity)
                                } finally {
                                    pingStateFlow.update {
                                        it.copy(
                                            pingingIds = it.pingingIds - entity.id,
                                            pingCompleted = it.pingCompleted + 1,
                                        )
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                pingStateFlow.value = PingRuntimeState()
            }
        }
    }

    fun pingSingleSource(id: String) {
        viewModelScope.launch {
            val entity = searchSourceDao.getById(id) ?: return@launch
            pingStateFlow.update { it.copy(pingingIds = it.pingingIds + id) }
            try {
                pingOneInternal(entity)
            } finally {
                pingStateFlow.update { it.copy(pingingIds = it.pingingIds - id) }
            }
        }
    }

    private suspend fun pingOneInternal(entity: SearchSourceEntity) {
        val parsedRule = runCatching { json.decodeFromString<SearchSourceV2>(entity.ruleJson) }.getOrNull()
        val target = if (parsedRule != null) {
            UrlTemplateBuilder.buildSearchUrl(
                source = parsedRule,
                keyword = "test",
                pageIndex = 0,
                activeMirror = entity.activeMirror.ifBlank { null },
            )
        } else {
            entity.activeMirror
        }
        if (target.isBlank()) return

        val start = System.nanoTime()
        var timedOut = false
        val res = try {
            httpFetcher.execute(
                HttpRequest(
                    url = target,
                    method = parsedRule?.request?.method ?: "GET",
                    headers = parsedRule?.request?.headers ?: emptyMap(),
                    timeoutMs = 5_000L,
                    useCookieJar = parsedRule?.request?.antiBot?.useCookieJar ?: true,
                ),
            )
        } catch (_: SocketTimeoutException) {
            timedOut = true
            null
        } catch (_: Throwable) {
            null
        }
        val elapsed = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        val status = when {
            timedOut -> SourceStatus.TIMEOUT
            res == null -> SourceStatus.TIMEOUT
            CloudflareDetector.isBlocked(res.statusCode, res.body) -> SourceStatus.CF_BLOCKED
            res.statusCode in 200..299 -> SourceStatus.OK
            else -> SourceStatus.ERROR
        }
        searchSourceDao.updateHealth(
            id = entity.id,
            latencyMs = if (status == SourceStatus.OK || status == SourceStatus.CF_BLOCKED) elapsed else null,
            status = status.name,
            activeMirror = entity.activeMirror.ifBlank { UrlTemplateBuilder.extractOrigin(target) },
            updatedAt = System.currentTimeMillis(),
        )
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
            val nextBaseOrder = (existing.values.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val now = System.currentTimeMillis()
            val merged = parsedSources.mapIndexed { idx, src ->
                val prev = existing[src.id]
                SearchSourceEntity(
                    id = src.id,
                    name = src.name,
                    enabled = prev?.enabled ?: src.enabled,
                    priority = src.priority,
                    sortOrder = prev?.sortOrder ?: (nextBaseOrder + idx),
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
        cookieJar.syncFromWebView(source.activeMirror, cookieHeader, userAgent)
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
