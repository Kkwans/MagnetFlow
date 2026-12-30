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

        // Remove obsolete built-in sources that were dropped in V3 (e.g., src_intl_eztv)
        for (old in existingList) {
            if (old.id.startsWith("src_") && old.id !in bundleIds) {
                searchSourceDao.deleteById(old.id)
            }
        }

        val merged = bundle.sources.mapIndexed { index, source ->
            val prev = existing[source.id]
            val keptMirror = prev?.activeMirror?.takeIf {
                it.isNotBlank() && (source.mirrors.isEmpty() || it in source.mirrors)
            }
            SearchSourceEntity(
                id = source.id,
                name = source.name,
                enabled = prev?.enabled ?: source.enabled,
                priority = source.priority,
                sortOrder = prev?.sortOrder ?: index,
                tagsJson = json.encodeToString(source.tags),
                ruleJson = json.encodeToString<SearchSourceV2>(source),
                activeMirror = keptMirror ?: source.mirrors.firstOrNull().orEmpty(),
                latencyMs = prev?.latencyMs,
                status = prev?.status ?: SourceStatus.UNKNOWN.name,
                accessRegion = source.accessRegion.name,
                subscriptionUrl = bundle.subscriptionMeta.updateUrl.ifBlank { null },
                updatedAt = if (prev != null) prev.updatedAt else nowMs,
            )
        }
        searchSourceDao.upsertAll(merged)
        return merged.count { it.id !in existing }
    }

    companion object {
        const val DEFAULT_ASSET_NAME = "sources_v2.json"
    }
}
