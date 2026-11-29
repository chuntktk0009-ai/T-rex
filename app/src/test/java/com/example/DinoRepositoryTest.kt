package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.DinoPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DinoRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `repository persists care actions overlay position and settings across reloads`() = runTest {
        val prefsFile = File(tempFolder.newFolder(), "test_dino.preferences_pb")
        val t0 = System.currentTimeMillis()

        val job1 = Job()
        val scope1 = CoroutineScope(Dispatchers.IO + job1)
        val ds1 = PreferenceDataStoreFactory.create(scope = scope1) { prefsFile }
        val repo1 = DinoPreferencesRepository(ds1)

        repo1.renameDino("Rexi")
        repo1.feed(t0)
        repo1.saveOverlayPosition(240, 510)
        repo1.setSoundEnabled(false)
        repo1.setOverlayHidden(true)
        job1.cancelAndJoin()

        val job2 = Job()
        val scope2 = CoroutineScope(Dispatchers.IO + job2)
        val ds2 = PreferenceDataStoreFactory.create(scope = scope2) { prefsFile }
        val repo2 = DinoPreferencesRepository(ds2)
        val loaded = repo2.getCurrentSynced(t0)
        job2.cancelAndJoin()

        assertEquals("Rexi", loaded.name)
        assertEquals(240, loaded.overlayX)
        assertEquals(510, loaded.overlayY)
        assertFalse(loaded.soundEnabled)
        assertTrue(loaded.isOverlayHidden)
        assertTrue(loaded.experience >= 15)
    }
}
