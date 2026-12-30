package com.magnetflow.feature.search

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.magnetflow.core.database.dao.SearchHistoryDao
import com.magnetflow.core.database.entity.SearchHistoryEntity
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class FakeDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    override val data: Flow<Preferences> = state
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val next = transform(state.value)
        state.value = next
        return next
    }
}

private class FakeSearchHistoryDao : SearchHistoryDao {
    private val rows = MutableStateFlow<List<SearchHistoryEntity>>(emptyList())
    override fun observeRecent(limit: Int): Flow<List<SearchHistoryEntity>> = rows
    override suspend fun getByKeyword(keyword: String): SearchHistoryEntity? =
        rows.value.firstOrNull { it.keyword == keyword }

    override suspend fun upsert(entry: SearchHistoryEntity) {
        rows.value = rows.value.filterNot { it.keyword == entry.keyword } + entry
    }

    override suspend fun deleteKeyword(keyword: String) {
        rows.value = rows.value.filterNot { it.keyword == keyword }
    }

    override suspend fun clearAll() {
        rows.value = emptyList()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SearchEntryViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun clipboardMagnetDetectionDismissAndToggleWork() = runTest {
        val prefs = AppPreferencesRepository(FakeDataStore())
        val vm = SearchEntryViewModel(FakeSearchHistoryDao(), prefs)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val hash1 = "1111111111111111111111111111111111111111"
        val hash2 = "2222222222222222222222222222222222222222"
        vm.onClipboardTextObserved("magnet:?xt=urn:btih:$hash1&dn=Interstellar+4K")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.detectedClipboard)
        assertEquals("Interstellar 4K", vm.uiState.value.detectedClipboard?.title)

        // Dismiss same hash -> stays dismissed
        vm.dismissClipboardMagnet()
        vm.onClipboardTextObserved("magnet:?xt=urn:btih:$hash1")
        advanceUntilIdle()
        assertNull(vm.uiState.value.detectedClipboard)

        // New hash -> prompts again
        vm.onClipboardTextObserved(hash2)
        advanceUntilIdle()
        assertEquals(hash2, vm.uiState.value.detectedClipboard?.infoHash)

        // Toggle off -> clears immediately
        vm.toggleClipboardAutoDetect(false)
        advanceUntilIdle()
        assertNull(vm.uiState.value.detectedClipboard)
        collectJob.cancel()
    }

    @Test
    fun submitMagnetOpensDirectlyAndKeywordRecordsHistory() = runTest {
        val historyDao = FakeSearchHistoryDao()
        val vm = SearchEntryViewModel(historyDao, AppPreferencesRepository(FakeDataStore()))

        val magnetOutcome = vm.submitQuery("magnet:?xt=urn:btih:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")
        assertTrue(magnetOutcome is SearchSubmitOutcome.OpenMagnet)

        val keywordOutcome = vm.submitQuery("Dune Part Two")
        assertTrue(keywordOutcome is SearchSubmitOutcome.RunSearch)
        advanceUntilIdle()
        assertEquals(1, historyDao.observeRecent().first().size)
    }
}
