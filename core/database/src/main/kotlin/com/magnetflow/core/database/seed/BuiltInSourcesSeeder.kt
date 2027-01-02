package com.magnetflow.core.database.seed

import android.content.Context
import com.magnetflow.core.database.dao.SearchSourceDao
import com.magnetflow.core.database.entity.SearchSourceEntity
import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceStatus
import com.magnetflow.core.model.SourcesBundleV2
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BuiltInSourcesSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val searchSourceDao: SearchSourceDao,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun seedIfEmpty(
        assetName: String = DEFAULT_ASSET_NAME,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = context.assets.open(assetName).use { input ->
        seedFromStream(input, nowMs)
    }

    suspend fun seedFromStream(
        inputStream: InputStream,
        nowMs: Long = System.currentTimeMillis(),
    ): Int {
        val raw = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val bundle = json.decodeFromString<SourcesBundleV2>(raw)
        val bundleIds = bundle.sources.mapTo(mutableSetOf()) { it.id }
        val existingList = searchSourceDao.getAll()
        val existing = existingList.associateBy { it.id }

        // Remove obsolete built-in sources that were dropped in V3.1
        for (old in existingList) {
            val isBuiltIn = old.id.startsWith("src_") ||
                old.id.startsWith("api_") ||
                old.id.startsWith("rss_") ||
                old.id.startsWith("agg_")
            if (isBuiltIn && old.id !in bundleIds) {
                searchSourceDao.deleteById(old.id)
            }
        }

        var nextNewOrder = (existingList.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val merged = bundle.sources.map { source ->
            val prev = existing[source.id]
            val newRuleJson = json.encodeToString<SearchSourceV2>(source)
            val ruleChanged = prev != null && prev.ruleJson != newRuleJson
            val keptMirror = if (!ruleChanged) {
                prev?.activeMirror?.takeIf {
                    it.isNotBlank() && (source.mirrors.isEmpty() || it in source.mirrors)
                }
            } else {
                null
            }
            val shouldReEnable = ruleChanged && prev.status in setOf(
                SourceStatus.ERROR.name,
                SourceStatus.TIMEOUT.name,
                SourceStatus.CF_BLOCKED.name,
            )
            val shouldForceDisable = ruleChanged && !source.enabled
            SearchSourceEntity(
                id = source.id,
                name = source.name,
                enabled = when {
                    shouldForceDisable -> false
                    shouldReEnable -> source.enabled
                    else -> prev?.enabled ?: source.enabled
                },
                priority = source.priority,
                sortOrder = prev?.sortOrder ?: (nextNewOrder++),
                tagsJson = json.encodeToString(source.tags),
                ruleJson = newRuleJson,
                activeMirror = keptMirror ?: source.mirrors.firstOrNull().orEmpty(),
                latencyMs = if (ruleChanged) null else prev?.latencyMs,
                status = if (ruleChanged) SourceStatus.UNKNOWN.name else (prev?.status ?: SourceStatus.UNKNOWN.name),
                accessRegion = source.accessRegion.name,
                subscriptionUrl = bundle.subscriptionMeta.updateUrl.ifBlank { null },
                updatedAt = if (prev != null && !ruleChanged) prev.updatedAt else nowMs,
            )
        }
        searchSourceDao.upsertAll(merged)
        return merged.count { it.id !in existing }
    }

    companion object {
        const val DEFAULT_ASSET_NAME = "sources_v3.json"
    }
}
