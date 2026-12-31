package com.magnetflow.feature.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.network.DynamicCookieJar
import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.search.CloudflareDetector
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SourceVerifyViewModel @Inject constructor(
    private val searchSourceDao: SearchSourceDao,
    private val cookieJar: DynamicCookieJar,
    private val httpFetcher: HttpFetcher,
) : ViewModel() {

    private val _source = MutableStateFlow<SearchSourceEntity?>(null)
    val source: StateFlow<SearchSourceEntity?> = _source.asStateFlow()

    private val _verifying = MutableStateFlow(false)
    val verifying: StateFlow<Boolean> = _verifying.asStateFlow()

    fun load(sourceId: String) {
        viewModelScope.launch {
            _source.value = searchSourceDao.getById(sourceId)
        }
    }

    fun completeVerification(
        sourceId: String,
        url: String,
        cookieHeader: String?,
        userAgent: String?,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (_verifying.value) return
        _verifying.value = true
        viewModelScope.launch {
            val entity = _source.value ?: searchSourceDao.getById(sourceId)
            val targetUrl = url.ifBlank { entity?.activeMirror.orEmpty() }
            if (entity != null && targetUrl.isNotBlank()) {
                cookieJar.syncFromWebView(targetUrl, cookieHeader, userAgent)
                val probe = runCatching {
                    httpFetcher.execute(
                        HttpRequest(
                            url = targetUrl,
                            method = "GET",
                            timeoutMs = 7_000L,
                            useCookieJar = true,
                        ),
                    )
                }.getOrNull()
                val blocked = probe == null || CloudflareDetector.isBlocked(probe.statusCode, probe.body)
                if (probe != null && probe.statusCode in 200..399 && !blocked) {
                    searchSourceDao.updateHealth(
                        id = entity.id,
                        latencyMs = probe.latencyMs,
                        status = SourceStatus.OK.name,
                        activeMirror = entity.activeMirror,
                        updatedAt = System.currentTimeMillis(),
                    )
                    _verifying.value = false
                    onResult(true, "验证通过，已同步凭证")
                    return@launch
                }
            }
            _verifying.value = false
            onResult(false, "凭证已同步，请完成页面验证后重试")
        }
    }
}
