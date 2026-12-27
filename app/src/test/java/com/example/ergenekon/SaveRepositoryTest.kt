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

    @Test
    fun recordRegionClearedGrantsFirstClearItemGoldAndUnlocksNextRegion() {
        val repo = SaveRepository(context)
        val region1 = com.example.ergenekon.model.RegionCatalog.get(com.example.ergenekon.model.RegionId.KARA_ORMAN)

        val outcome = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = 25)

        assertTrue(outcome.isFirstClear)
        assertEquals(region1.firstClearReward.itemId, outcome.firstClearItemId)
        assertEquals(region1.firstClearReward.goldAmount + 25, outcome.grantedGold)
        assertEquals(com.example.ergenekon.model.RegionId.BUZUL_YAYLASI, outcome.unlockedNextRegion)
        assertTrue(outcome.record.completedRegionIds.contains(region1.id.code))
        assertTrue(outcome.record.claimedFirstClearIds.contains(region1.id.code))
        assertTrue(outcome.record.unlockedRegionIds.contains(com.example.ergenekon.model.RegionId.BUZUL_YAYLASI.code))
        assertTrue(outcome.record.ownedItemIds.contains(region1.firstClearReward.itemId))
        assertEquals(region1.firstClearReward.goldAmount + 25, outcome.record.gold)
    }

    @Test
    fun recordRegionClearedSecondTimeDoesNotDuplicateFirstClearReward() {
        val repo = SaveRepository(context)
        val region1 = com.example.ergenekon.model.RegionCatalog.get(com.example.ergenekon.model.RegionId.KARA_ORMAN)

        val first = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = 10)
        val goldAfterFirst = first.record.gold
        val itemCountAfterFirst = first.record.ownedItemIds.size

        val replay = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = 30)

        assertFalse(replay.isFirstClear)
        assertEquals(null, replay.firstClearItemId)
        assertEquals(30, replay.grantedGold)
        assertEquals(goldAfterFirst + 30, replay.record.gold)
        assertEquals(itemCountAfterFirst, replay.record.ownedItemIds.size)
        assertEquals(1, replay.record.claimedFirstClearIds.count { it == region1.id.code })
    }

    @Test
    fun recordRegionClearedReplayWithZeroBonusGrantsZeroGold() {
        val repo = SaveRepository(context)
        val first = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = 0)
        val replay = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = 0)

        assertFalse(replay.isFirstClear)
        assertEquals(0, replay.grantedGold)
        assertEquals(null, replay.firstClearItemId)
        assertEquals(first.record.gold, replay.record.gold)
    }

    @Test
    fun recordRegionClearedPersistsAcrossFreshRepositoryReload() {
        val repo = SaveRepository(context)
        val region1 = com.example.ergenekon.model.RegionCatalog.get(com.example.ergenekon.model.RegionId.KARA_ORMAN)
        val expected = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = 45)

        val reloaded = SaveRepository(context).loadRecord()
        assertEquals(expected.record.gold, reloaded.gold)
        assertEquals(expected.record.unlockedRegionIds, reloaded.unlockedRegionIds)
        assertEquals(expected.record.completedRegionIds, reloaded.completedRegionIds)
        assertEquals(expected.record.claimedFirstClearIds, reloaded.claimedFirstClearIds)
        assertTrue(reloaded.ownedItemIds.contains(region1.firstClearReward.itemId))

        // Reloaded instance must still refuse to double-grant first-clear rewards
        val afterReloadReplay = SaveRepository(context).recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = 0)
        assertFalse(afterReloadReplay.isFirstClear)
        assertEquals(0, afterReloadReplay.grantedGold)
        assertEquals(null, afterReloadReplay.firstClearItemId)
    }

    @Test
    fun recordRegionClearedUnlocksOnlyImmediateNextRegion() {
        val repo = SaveRepository(context)
        val outcome = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN)

        assertTrue(outcome.record.unlockedRegionIds.contains(com.example.ergenekon.model.RegionId.KARA_ORMAN.code))
        assertTrue(outcome.record.unlockedRegionIds.contains(com.example.ergenekon.model.RegionId.BUZUL_YAYLASI.code))
        assertFalse(outcome.record.unlockedRegionIds.contains(com.example.ergenekon.model.RegionId.KIZIL_BOZKIR.code))
        assertFalse(outcome.record.unlockedRegionIds.contains(com.example.ergenekon.model.RegionId.ERLIKIN_GOLGESI.code))
    }

    @Test
    fun recordRegionClearedSequentiallyUnlocksAllFourRegions() {
        val repo = SaveRepository(context)
        repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN)
        repo.recordRegionCleared(com.example.ergenekon.model.RegionId.BUZUL_YAYLASI)
        val third = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KIZIL_BOZKIR)

        assertEquals(com.example.ergenekon.model.RegionId.ERLIKIN_GOLGESI, third.unlockedNextRegion)
        listOf(
            com.example.ergenekon.model.RegionId.KARA_ORMAN,
            com.example.ergenekon.model.RegionId.BUZUL_YAYLASI,
            com.example.ergenekon.model.RegionId.KIZIL_BOZKIR,
            com.example.ergenekon.model.RegionId.ERLIKIN_GOLGESI,
        ).forEach { id ->
            assertTrue(third.record.unlockedRegionIds.contains(id.code))
        }
        assertFalse(third.record.unlockedRegionIds.contains(com.example.ergenekon.model.RegionId.KUL_DAGLARI.code))
        assertEquals(3, third.record.completedRegionIds.size)
        assertEquals(3, third.record.claimedFirstClearIds.size)
    }

    @Test
    fun recordRegionClearedForFinalRegionHasNoNextRegionAndIsExactOnce() {
        val repo = SaveRepository(context)
        val region8 = com.example.ergenekon.model.RegionCatalog.get(com.example.ergenekon.model.RegionId.ERLIKIN_TAHTI)

        val first = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.ERLIKIN_TAHTI, bonusGold = 50)
        assertTrue(first.isFirstClear)
        assertEquals(null, first.unlockedNextRegion)
        assertEquals(region8.firstClearReward.itemId, first.firstClearItemId)
        assertEquals(region8.firstClearReward.goldAmount + 50, first.grantedGold)
        assertTrue(first.record.completedRegionIds.contains(region8.id.code))
        assertTrue(first.record.claimedFirstClearIds.contains(region8.id.code))

        val second = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.ERLIKIN_TAHTI, bonusGold = 50)
        assertFalse(second.isFirstClear)
        assertEquals(null, second.unlockedNextRegion)
        assertEquals(null, second.firstClearItemId)
        assertEquals(50, second.grantedGold)
        assertEquals(first.record.gold + 50, second.record.gold)
    }

    @Test
    fun recordRegionClearedWhenRewardItemAlreadyOwnedStillGrantsGoldOnceWithoutDuplicate() {
        val repo = SaveRepository(context)
        val region1 = com.example.ergenekon.model.RegionCatalog.get(com.example.ergenekon.model.RegionId.KARA_ORMAN)
        repo.grantItemsAndBestiary(
            newItemIds = listOf(region1.firstClearReward.itemId),
            bestiaryDelta = com.example.ergenekon.model.BestiaryStats(),
        )
        val ownedBefore = repo.loadRecord().ownedItemIds.size

        val outcome = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = 15)
        assertTrue(outcome.isFirstClear)
        assertEquals(null, outcome.firstClearItemId)
        assertEquals(ownedBefore, outcome.record.ownedItemIds.size)
        assertEquals(region1.firstClearReward.goldAmount + 15, outcome.grantedGold)

        val replay = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = 0)
        assertFalse(replay.isFirstClear)
        assertEquals(0, replay.grantedGold)
    }

    @Test
    fun recordRegionClearedCoercesNegativeBonusGoldToZero() {
        val repo = SaveRepository(context)
        val region1 = com.example.ergenekon.model.RegionCatalog.get(com.example.ergenekon.model.RegionId.KARA_ORMAN)

        val first = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = -500)
        assertEquals(region1.firstClearReward.goldAmount, first.grantedGold)
        assertEquals(region1.firstClearReward.goldAmount, first.record.gold)

        val replay = repo.recordRegionCleared(com.example.ergenekon.model.RegionId.KARA_ORMAN, bonusGold = -100)
        assertEquals(0, replay.grantedGold)
        assertEquals(first.record.gold, replay.record.gold)
    }

    @Test
    fun corruptedRegionPreferencesRecoverSafelyAndKeepDefaultRegionUnlocked() {
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(SaveRepository.KEY_UNLOCKED_REGIONS, "bad_id, , buzul_yaylasi")
            .putString(SaveRepository.KEY_COMPLETED_REGIONS, "unknown_zone, kara_orman")
            .putString(SaveRepository.KEY_CLAIMED_FIRST_CLEARS, "invalid, kara_orman")
            .putInt(SaveRepository.KEY_GOLD, -99)
            .commit()

        val repo = SaveRepository(context)
        val record = repo.loadRecord()

        assertTrue(record.unlockedRegionIds.contains(com.example.ergenekon.model.RegionId.KARA_ORMAN.code))
        assertTrue(record.unlockedRegionIds.contains(com.example.ergenekon.model.RegionId.BUZUL_YAYLASI.code))
        assertEquals(2, record.unlockedRegionIds.size)
        assertEquals(setOf(com.example.ergenekon.model.RegionId.KARA_ORMAN.code), record.completedRegionIds)
        assertEquals(setOf(com.example.ergenekon.model.RegionId.KARA_ORMAN.code), record.claimedFirstClearIds)
        assertEquals(0, record.gold)
    }
}
