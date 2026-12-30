package com.magnetflow.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.magnetflow.core.database.seed.BuiltInSourcesSeeder
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuiltInSourcesSeederTest {

    private lateinit var context: Context
    private lateinit var db: MagnetFlowDatabase
    private lateinit var seeder: BuiltInSourcesSeeder

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MagnetFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        seeder = BuiltInSourcesSeeder(context, db.searchSourceDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun seedsAllCnAndGlobalSourcesIdempotently() = runTest {
        val assetFile = File("../../app/src/main/assets/sources_v2.json")
        assertTrue("Expected sources_v2.json at ${assetFile.absolutePath}", assetFile.exists())

        val firstCount = assetFile.inputStream().use { seeder.seedFromStream(it, nowMs = 1234L) }
        assertTrue("Expected >= 40 built-in sources, got $firstCount", firstCount >= 40)
        assertEquals(firstCount, db.searchSourceDao().count())
        assertNull(db.searchSourceDao().getById("src_10028"))

        val skrBt = db.searchSourceDao().getById("src_10029")
        assertNotNull(skrBt)
        assertEquals("磁力多 (SkrBT)", skrBt?.name)
        assertTrue(skrBt?.activeMirror?.startsWith("http") == true)

        val all = db.searchSourceDao().getAll()
        assertTrue(all.any { it.accessRegion == "CN_DIRECT" })
        assertTrue(all.any { it.accessRegion == "PROXY_REQUIRED" })

        val secondCount = assetFile.inputStream().use { seeder.seedFromStream(it, nowMs = 5678L) }
        assertEquals(0, secondCount)
        assertEquals(firstCount, db.searchSourceDao().count())
    }
}
