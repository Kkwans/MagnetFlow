package com.magnetflow.feature.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.dao.SourceSearchLogDao
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.database.entity.SourceSearchLogEntity
import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.network.DynamicCookieJar
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.search.CloudflareDetector
import com.magnetflow.core.search.UrlTemplateBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.net.SocketTimeoutException
import javax.inject.Inject

data class SourceDetailUiState(
    val source: SearchSourceEntity? = null,
    val priorityRank: Int = 1,
    val totalSourceCount: Int = 1,
    val logs: List<SourceSearchLogEntity> = emptyList(),
    val avgLatencyMs: Long? = null,
    val totalResults: Int = 0,
    val successRate: Int = 0,
    val isPinging: Boolean = false,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class SourceDetailViewModel @Inject constructor(
    private val searchSourceDao: SearchSourceDao,
    private val sourceSearchLogDao: SourceSearchLogDao,
    private val httpFetcher: HttpFetcher,
    private val cookieJar: DynamicCookieJar,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val sourceIdFlow = MutableStateFlow<String?>(null)
    private val isPingingFlow = MutableStateFlow(false)

    val uiState: StateFlow<SourceDetailUiState> = sourceIdFlow
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) {
                flowOf(SourceDetailUiState())
            } else {
                combine(
                    searchSourceDao.observeAll(),
                    sourceSearchLogDao.observeBySource(id, limit = 30),
                    isPingingFlow,
                ) { all, logs, isPinging ->
                    val idx = all.indexOfFirst { it.id == id }
                    val source = all.getOrNull(idx)
                    val okLogs = logs.filter { it.status == SourceStatus.OK.name }
                    val avgMs = if (okLogs.isNotEmpty()) {
                        okLogs.map { it.latencyMs }.average().toLong()
                    } else {
                        source?.latencyMs
                    }
                    val totalResults = logs.sumOf { it.resultCount }
                    val rate = if (logs.isNotEmpty()) {
                        ((okLogs.size * 100f) / logs.size).toInt()
                    } else if (source?.status == SourceStatus.OK.name) {
                        100
                    } else {
                        0
                    }
                    SourceDetailUiState(
                        source = source,
                        priorityRank = if (idx >= 0) idx + 1 else 1,
                        totalSourceCount = all.size.coerceAtLeast(1),
                        logs = logs,
                        avgLatencyMs = avgMs,
                        totalResults = totalResults,
                        successRate = rate,
                        isPinging = isPinging,
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = SourceDetailUiState(),
        )

    fun load(sourceId: String) {
        if (sourceIdFlow.value != sourceId) {
            sourceIdFlow.value = sourceId
        }
    }

    fun toggleEnabled(enabled: Boolean) {
        val id = sourceIdFlow.value ?: return
        viewModelScope.launch {
            searchSourceDao.setEnabled(id, enabled, System.currentTimeMillis())
        }
    }

    fun moveToRank(targetRank: Int) {
        val id = sourceIdFlow.value ?: return
        viewModelScope.launch {
            val all = searchSourceDao.getAll().toMutableList()
            val curIdx = all.indexOfFirst { it.id == id }
            if (curIdx < 0) return@launch
            val destIdx = (targetRank - 1).coerceIn(0, (all.size - 1).coerceAtLeast(0))
            if (curIdx == destIdx) return@launch
            val item = all.removeAt(curIdx)
            all.add(destIdx, item)
            searchSourceDao.updateSortOrders(all.map { it.id })
        }
    }

    fun clearHistory() {
        val id = sourceIdFlow.value ?: return
        viewModelScope.launch {
            sourceSearchLogDao.clearForSource(id)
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

    fun pingNow() {
        val source = uiState.value.source ?: return
        if (isPingingFlow.value) return
        val parsedRule = runCatching { json.decodeFromString<SearchSourceV2>(source.ruleJson) }.getOrNull()
        val target = if (parsedRule != null) {
            UrlTemplateBuilder.buildSearchUrl(
                source = parsedRule,
                keyword = "test",
                pageIndex = 0,
                activeMirror = source.activeMirror.ifBlank { null },
            )
        } else {
            source.activeMirror
        }
        if (target.isBlank()) return
        isPingingFlow.value = true
        viewModelScope.launch {
            try {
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
                    timedOut || res == null -> SourceStatus.TIMEOUT
                    CloudflareDetector.isBlocked(res.statusCode, res.body) -> SourceStatus.CF_BLOCKED
                    res.statusCode in 200..299 -> SourceStatus.OK
                    else -> SourceStatus.ERROR
                }
                searchSourceDao.updateHealth(
                    id = source.id,
                    latencyMs = if (status == SourceStatus.OK || status == SourceStatus.CF_BLOCKED) elapsed else null,
                    status = status.name,
                    activeMirror = source.activeMirror.ifBlank { UrlTemplateBuilder.extractOrigin(target) },
                    updatedAt = System.currentTimeMillis(),
                )
            } finally {
                isPingingFlow.value = false
            }
        }
    }
}
