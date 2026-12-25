package com.example.ergenekon

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SaveRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun missingSaveDataReturnsSafeDefaults() {
        val repo = SaveRepository(context)
        val record = repo.loadRecord()

        assertEquals(0, record.bestTimeSeconds)
        assertEquals(0, record.bestKills)
        assertEquals(1, record.highestLevel)
        assertEquals(0, record.totalRuns)
        assertTrue(record.soundEnabled)
    }

    @Test
    fun savesAndPreservesPersonalBestsWithoutLowerOverwrites() {
        val repo = SaveRepository(context)

        val first = repo.saveRunResult(timeSeconds = 95, kills = 42, level = 5)
        assertTrue(first.isNewBestTime)
        assertTrue(first.isNewBestKills)
        assertEquals(95, first.record.bestTimeSeconds)
        assertEquals(42, first.record.bestKills)
        assertEquals(5, first.record.highestLevel)
        assertEquals(1, first.record.totalRuns)

        // Lower run must NOT overwrite previous bests
        val second = repo.saveRunResult(timeSeconds = 30, kills = 10, level = 2)
        assertFalse(second.isNewBestTime)
        assertFalse(second.isNewBestKills)
        assertEquals(95, second.record.bestTimeSeconds)
        assertEquals(42, second.record.bestKills)
        assertEquals(5, second.record.highestLevel)
        assertEquals(2, second.record.totalRuns)

        // Reloading from a fresh repository instance verifies persistence
        val reloaded = SaveRepository(context).loadRecord()
        assertEquals(second.record, reloaded)
    }

    @Test
    fun recoversGracefullyFromCorruptedSaveData() {
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(SaveRepository.KEY_BEST_TIME, "not_a_number")
            .putString(SaveRepository.KEY_BEST_KILLS, "88")
            .putInt(SaveRepository.KEY_HIGHEST_LEVEL, -4)
            .putString(SaveRepository.KEY_TOTAL_RUNS, "corrupt")
            .putString(SaveRepository.KEY_SOUND_ENABLED, "false")
            .commit()

        val repo = SaveRepository(context)
        val record = repo.loadRecord()

        assertEquals(0, record.bestTimeSeconds)
        assertEquals(88, record.bestKills)
        assertEquals(1, record.highestLevel)
        assertEquals(0, record.totalRuns)
        assertFalse(record.soundEnabled)
    }

    @Test
    fun persistsSelectedLanguageAcrossReloads() {
        val repo = SaveRepository(context)
        assertEquals(AppLanguage.TR, repo.loadRecord().language)

        repo.setLanguage(AppLanguage.EN)
        assertEquals(AppLanguage.EN, SaveRepository(context).loadRecord().language)

        repo.setLanguage(AppLanguage.TR)
        assertEquals(AppLanguage.TR, SaveRepository(context).loadRecord().language)

        // Corrupted language value falls back safely to TR
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(SaveRepository.KEY_LANGUAGE, "xx")
            .commit()
        assertEquals(AppLanguage.TR, SaveRepository(context).loadRecord().language)
    }
}
