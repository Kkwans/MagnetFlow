package com.magnetflow.core.database

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.model.AppPreferences
import com.magnetflow.core.model.GlassStyle
import com.magnetflow.core.model.PlayerEngineType
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.core.model.TorrentEngineType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private class InMemoryPreferencesDataStore(
    initial: Preferences = emptyPreferences(),
) : DataStore<Preferences> {
    private val state = MutableStateFlow(initial)
    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val next = transform(state.value)
        state.value = next
        return next
    }
}

class AppPreferencesRepositoryTest {

    @Test
    fun defaultsAndAll14PreferenceKeysPersist() = runTest {
        val repo = AppPreferencesRepository(InMemoryPreferencesDataStore())

        // Verify all 14 defaults
        assertEquals(AppPreferences(), repo.preferences.first())

        // Update all 14 keys
        repo.setThemeMode(ThemeMode.DARK)
        repo.setSkinId("sage")
        repo.setGlassStyle(GlassStyle.SOFT)
        repo.setAmbientGlow(false)
        repo.setReducedMotion(true)
        repo.setClipboardAutoDetect(false)
        repo.setAdFilterEnabled(false)
        repo.setNsfwBlur(true)
        repo.setLongPressSpeed(2.5f)
        repo.setDoubleTapSec(15)
        repo.setTorrentEngine(TorrentEngineType.REMOTE_TORRSERVER)
        repo.setPlayerEngine(PlayerEngineType.MEDIA3)
        repo.setCacheSizeMb(512)
        repo.setDownloadPath("/sdcard/Movies/MagnetFlow")
        repo.setExternalPlayer("VLC")

        val updated = repo.preferences.first()
        assertEquals(ThemeMode.DARK, updated.themeMode)
        assertEquals("sage", updated.skinId)
        assertEquals(GlassStyle.SOFT, updated.glassStyle)
        assertEquals(false, updated.ambientGlow)
        assertEquals(true, updated.reducedMotion)
        assertEquals(false, updated.clipboardAutoDetect)
        assertEquals(false, updated.adFilterEnabled)
        assertEquals(true, updated.nsfwBlur)
        assertEquals(2.5f, updated.longPressSpeed)
        assertEquals(15, updated.doubleTapSec)
        assertEquals(TorrentEngineType.REMOTE_TORRSERVER, updated.torrentEngine)
        assertEquals(PlayerEngineType.MEDIA3, updated.playerEngine)
        assertEquals(512, updated.cacheSizeMb)
        assertEquals("/sdcard/Movies/MagnetFlow", updated.downloadPath)
        assertEquals("VLC", updated.externalPlayer)
    }
}
