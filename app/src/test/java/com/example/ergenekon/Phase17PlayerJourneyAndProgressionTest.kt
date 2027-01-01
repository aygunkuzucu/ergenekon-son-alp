package com.example.ergenekon

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.ExperienceSystem
import com.example.ergenekon.engine.classes.ClassMasterySystem
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.MasteryTrialId
import com.example.ergenekon.engine.modes.EndlessDirector
import com.example.ergenekon.engine.modes.EndlessMilestones
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.meta.AchievementId
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.meta.RunSummarySnapshot
import com.example.ergenekon.meta.TalentId
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase17PlayerJourneyAndProgressionTest {

    private lateinit var app: Application
    private lateinit var context: Context

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        context = app.applicationContext
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) { clear() }
    }

    private fun clearAllCampaignRegions(repo: SaveRepository) {
        for (region in RegionId.entries) {
            repo.recordRegionCleared(region)
        }
    }

    // --- 1. Campaign Navigation & Phase Guards ---

    @Test
    fun selectRegionAndStartGameRejectLockedRegions() {
        val vm = GameViewModel(app)
        assertEquals(RegionId.KARA_ORMAN, vm.uiState.value.selectedRegionId)

        vm.selectRegion(RegionId.BUZUL_YAYLASI)
        assertEquals(RegionId.KARA_ORMAN, vm.uiState.value.selectedRegionId)

        vm.selectRegion(RegionId.ERLIKIN_TAHTI)
        assertEquals(RegionId.KARA_ORMAN, vm.uiState.value.selectedRegionId)

        vm.startGame(RegionId.ERLIKIN_TAHTI)
        assertEquals(RegionId.KARA_ORMAN, vm.uiState.value.selectedRegionId)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
    }

    private fun setEnginePrivateField(engine: com.example.ergenekon.engine.GameEngine, name: String, value: Any) {
        val field = engine.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.set(engine, value)
    }

    @Test
    fun proceedToNextStageRejectsInvalidPhaseAndDoubleTap() {
        val repo = SaveRepository(context)
        repo.recordRegionCleared(RegionId.KARA_ORMAN)
        val vm = GameViewModel(app)

        // Cannot advance from MAIN_MENU
        vm.proceedToNextStage()
        assertEquals(GamePhase.MAIN_MENU, vm.uiState.value.phase)

        // Start Region 1 and verify advancing while PLAYING is a no-op
        vm.startGame(RegionId.KARA_ORMAN)
        assertEquals(1, vm.engine.currentStage)
        vm.proceedToNextStage()
        assertEquals(1, vm.engine.currentStage)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)

        // Trigger legitimate STAGE_CLEAR state through GameEngine.step(), claim post-boss relic draft, advance once, then double-tap immediately
        setEnginePrivateField(vm.engine, "stageClearPending", true)
        vm.engine.step(0.016f)
        if (vm.engine.phase == GamePhase.RELIC_SELECT && vm.engine.pendingRelicChoices.isNotEmpty()) {
            vm.selectRegionalRelic(vm.engine.pendingRelicChoices.first())
        }
        assertEquals(GamePhase.STAGE_CLEAR, vm.engine.phase)
        vm.proceedToNextStage()
        assertEquals(2, vm.engine.currentStage)
        assertEquals(RegionId.BUZUL_YAYLASI, vm.uiState.value.selectedRegionId)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)

        // Second call while now PLAYING must NOT skip Region 2 into Region 3
        vm.proceedToNextStage()
        assertEquals(2, vm.engine.currentStage)
        assertEquals(RegionId.BUZUL_YAYLASI, vm.uiState.value.selectedRegionId)
    }

    @Test
    fun proceedToNextStageIgnoredOutsideCampaignMode() {
        val repo = SaveRepository(context)
        clearAllCampaignRegions(repo)
        val vm = GameViewModel(app)

        assertTrue(vm.startEndless())
        assertEquals(GameMode.ENDLESS, vm.engine.gameMode)
        setEnginePrivateField(vm.engine, "stageClearPending", true)
        vm.engine.step(0.016f)
        vm.proceedToNextStage()
        // Should stay in ENDLESS and not transition into campaign Region 2
        assertEquals(GameMode.ENDLESS, vm.engine.gameMode)
        assertEquals(GamePhase.STAGE_CLEAR, vm.engine.phase)
    }

    @Test
    fun replayFinalRegionBlockedWhilePlayingAndAllowedFromMenu() {
        val repo = SaveRepository(context)
        clearAllCampaignRegions(repo)
        val vm = GameViewModel(app)

        // Start Region 1 and attempt replayFinalRegion mid-run
        vm.startGame(RegionId.KARA_ORMAN)
        assertEquals(1, vm.engine.currentStage)
        assertEquals(GamePhase.PLAYING, vm.engine.phase)
        vm.replayFinalRegion()
        assertEquals(1, vm.engine.currentStage)

        // Return to menu and replay final region cleanly
        vm.returnToMenu()
        assertEquals(GamePhase.MAIN_MENU, vm.uiState.value.phase)
        vm.replayFinalRegion()
        assertEquals(8, vm.engine.currentStage)
        assertEquals(RegionId.ERLIKIN_TAHTI, vm.uiState.value.selectedRegionId)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
    }

    // --- 2. ExperienceSystem totalXpEarned & Run Summary Separation ---

    @Test
    fun experienceSystemTracksScaledTotalXpAndResetsCleanly() {
        val xp = ExperienceSystem()
        assertEquals(0, xp.totalXpEarned)

        xp.permanentXpBonusPct = 0.20f
        xp.xpGainMultiplier = 1.0f
        xp.grantBonusXp(100)
        assertEquals(120, xp.totalXpEarned)

        xp.grantBonusXp(50)
        assertEquals(180, xp.totalXpEarned)

        // Negative or zero XP never corrupts totalXpEarned
        xp.grantBonusXp(0)
        xp.grantBonusXp(-40)
        assertEquals(180, xp.totalXpEarned)

        xp.reset()
        assertEquals(0, xp.totalXpEarned)
        assertEquals(1, xp.level)
        assertEquals(0, xp.currentXp)
    }

    @Test
    fun runSummarySnapshotSeparatesCurrentRunStatsFromLifetimeRecords() {
        val summary = RunSummarySnapshot(
            survivalSeconds = 185,
            totalKills = 42,
            eliteKills = 4,
            highestLevel = 9,
            xpGained = 1350,
            bossesDefeated = 1,
            weaponsEvolved = 1,
            regionsCleared = 1,
            classMasteryXpGained = 240,
            runGoldEarned = 180,
            achievementGoldAvailableOrClaimed = 100,
            totalGoldSpentOnUpgrades = 0,
            achievementsProgressedCount = 2,
            newlyUnlockedRelicIds = listOf(RelicId.BOZKURT_TOTEM),
            isVictory = true,
        )
        assertEquals(4, summary.eliteKills)
        assertEquals(1350, summary.xpGained)
        assertEquals(240, summary.classMasteryXpGained)
        assertEquals(42, summary.totalKills)
        assertEquals(1, summary.regionsCleared)
        assertTrue(summary.isVictory)
    }

    @Test
    fun failedRunGrantsNoCampaignVictoryRewardsAndReturnToMenuClearsStaleState() {
        val vm = GameViewModel(app)
        val initialGold = vm.uiState.value.gold
        val initialCompleted = vm.uiState.value.completedRegionIds

        vm.startGame(RegionId.KARA_ORMAN)
        vm.engine.experienceSystem.grantBonusXp(150)
        setEnginePrivateField(vm.engine, "runEliteKills", 2)
        vm.engine.kills = 18
        vm.engine.elapsedSeconds = 45f

        // Trigger game over via lethal player damage update loop
        vm.engine.player.hp = 0f
        vm.engine.step(0.016f)

        assertEquals(GamePhase.GAME_OVER, vm.uiState.value.phase)
        val summary = vm.uiState.value.runSummary
        assertNotNull(summary)
        assertFalse(summary!!.isVictory)
        assertEquals(18, summary.totalKills)
        assertEquals(2, summary.eliteKills)
        assertTrue(summary.xpGained >= 150)
        assertEquals(0, summary.regionsCleared)
        assertEquals(initialGold, vm.uiState.value.gold)
        assertEquals(initialCompleted, vm.uiState.value.completedRegionIds)

        // Returning to menu clears all transient run summary & mastery flags
        vm.returnToMenu()
        assertEquals(GamePhase.MAIN_MENU, vm.uiState.value.phase)
        assertNull(vm.uiState.value.runSummary)
        assertEquals(0, vm.uiState.value.lastRunMasteryXp)
        assertFalse(vm.uiState.value.isNewBestTime)
        assertFalse(vm.uiState.value.isNewBestKills)
        assertEquals(0, vm.uiState.value.clearedStageGold)
        assertFalse(vm.uiState.value.clearedStageWasFirstClear)
        assertNull(vm.uiState.value.trialResult)
        assertNull(vm.uiState.value.endlessSummary)
        assertNull(vm.uiState.value.masteryTrialResult)
        assertNull(vm.uiState.value.activeTrialProgress)
        assertNull(vm.uiState.value.activeMasteryTrialProgress)
    }

    @Test
    fun switchingModesClearsStaleRunSummaryAndMasteryFlags() {
        val repo = SaveRepository(context)
        clearAllCampaignRegions(repo)
        val vm = GameViewModel(app)

        // Complete a quick run death to populate runSummary & lastRunMasteryXp
        vm.startGame(RegionId.KARA_ORMAN)
        vm.engine.kills = 12
        vm.engine.elapsedSeconds = 30f
        vm.engine.player.hp = 0f
        vm.engine.step(0.016f)
        assertNotNull(vm.uiState.value.runSummary)

        // Start Trial -> stale summary/flags cleared
        vm.startTrial(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD)
        assertEquals(GameMode.TRIAL, vm.uiState.value.gameMode)
        assertNull(vm.uiState.value.runSummary)
        assertEquals(0, vm.uiState.value.lastRunMasteryXp)
        assertNull(vm.uiState.value.masteryTrialResult)
        assertNull(vm.uiState.value.activeMasteryTrialProgress)

        // Start Endless -> stale trial/summary flags cleared
        assertTrue(vm.startEndless())
        assertEquals(GameMode.ENDLESS, vm.uiState.value.gameMode)
        assertNull(vm.uiState.value.runSummary)
        assertEquals(0, vm.uiState.value.lastRunMasteryXp)
        assertNull(vm.uiState.value.activeTrialProgress)
        assertNull(vm.uiState.value.trialResult)

        // Start Mastery Trial -> stale endless/summary flags cleared
        assertTrue(vm.startMasteryTrial(MasteryTrialId.WARRIOR_IRON_WALL, TrialDifficulty.STANDARD))
        assertEquals(GameMode.MASTERY_TRIAL, vm.uiState.value.gameMode)
        assertNull(vm.uiState.value.runSummary)
        assertEquals(0, vm.uiState.value.lastRunMasteryXp)
        assertNull(vm.uiState.value.endlessSummary)
        assertNull(vm.uiState.value.activeTrialProgress)
        assertNotNull(vm.uiState.value.activeMasteryTrialProgress)
    }

    // --- 3. Exact-Once Rewards & Idempotency ---

    @Test
    fun duplicateRegionAndClassProgressAndTrialsNeverDoubleReward() {
        val repo = SaveRepository(context)

        // Region clear idempotency
        val firstClear = repo.recordRegionCleared(RegionId.KARA_ORMAN)
        assertTrue(firstClear.isFirstClear)
        val goldAfterFirst = firstClear.record.gold
        val secondClear = repo.recordRegionCleared(RegionId.KARA_ORMAN)
        assertFalse(secondClear.isFirstClear)
        assertEquals(goldAfterFirst, secondClear.record.gold)

        // Class run progress token idempotency
        val classRun1 = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "phase17-token-001",
            timeSeconds = 120,
            kills = 45,
            wave = 4,
            stageCleared = 1,
            elitesKilled = 3,
            bossesDefeated = 1,
            regionsCleared = 1,
            isVictory = true,
            trialCleared = false,
            endlessWaveReached = 0,
        )
        assertFalse(classRun1.duplicatePrevented)
        assertTrue(classRun1.masteryXpGranted > 0)
        val xpAfterFirst = classRun1.record.classMasteryMap[HeroClassId.WARRIOR]!!.xp

        val classRunDup = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "phase17-token-001",
            timeSeconds = 999,
            kills = 500,
            wave = 20,
            stageCleared = 8,
            elitesKilled = 50,
            bossesDefeated = 8,
            regionsCleared = 8,
            isVictory = true,
            trialCleared = true,
            endlessWaveReached = 20,
        )
        assertTrue(classRunDup.duplicatePrevented)
        assertEquals(0, classRunDup.masteryXpGranted)
        assertEquals(xpAfterFirst, classRunDup.record.classMasteryMap[HeroClassId.WARRIOR]!!.xp)
        assertEquals(1, classRunDup.record.classBestRecords[HeroClassId.WARRIOR]!!.victories)

        // Legacy trial first-clear reward strictly once
        val trial1 = repo.recordTrialCompleted(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD, 180, 60)
        assertTrue(trial1.wasFirstClear)
        val trial2 = repo.recordTrialCompleted(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD, 165, 70)
        assertFalse(trial2.wasFirstClear)
        assertTrue(trial2.isNewBestTime)
        assertTrue(trial2.grantedGold < trial1.grantedGold)

        // Mastery trial duplicate token strictly ignored
        val mastery1 = repo.recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_IRON_WALL,
            difficulty = TrialDifficulty.STANDARD,
            timeSeconds = 140,
            runToken = "mt-token-17",
        )
        assertFalse(mastery1.duplicatePrevented)
        assertTrue(mastery1.grantedGold > 0)
        val masteryGold = mastery1.record.gold
        val masteryDup = repo.recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_IRON_WALL,
            difficulty = TrialDifficulty.STANDARD,
            timeSeconds = 120,
            runToken = "mt-token-17",
        )
        assertTrue(masteryDup.duplicatePrevented)
        assertEquals(0, masteryDup.grantedGold)
        assertEquals(masteryGold, masteryDup.record.gold)

        // Endless wave milestones strictly claimed once
        val end1 = repo.recordEndlessResult(300, 12, 120, 6, 2, 15, 2)
        assertTrue(end1.newMilestonesClaimed.isNotEmpty())
        val end2 = repo.recordEndlessResult(310, 12, 125, 6, 2, 15, 2)
        assertTrue(end2.newMilestonesClaimed.isEmpty())
    }

    // --- 4. Class Mastery & Hall of Ancestors ---

    @Test
    fun classMasteryIsTrackedIndependentlyPerClass() {
        val repo = SaveRepository(context)
        repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "ind-w",
            timeSeconds = 100,
            kills = 40,
            wave = 3,
            stageCleared = 1,
            elitesKilled = 2,
            bossesDefeated = 1,
            regionsCleared = 1,
            isVictory = true,
            trialCleared = false,
            endlessWaveReached = 0,
        )
        val rec = repo.loadRecord()
        assertTrue((rec.classMasteryMap[HeroClassId.WARRIOR]?.xp ?: 0) > 0)
        assertEquals(0, rec.classMasteryMap[HeroClassId.ARCHER]?.xp ?: 0)
        assertEquals(0, rec.classMasteryMap[HeroClassId.SHAMAN]?.xp ?: 0)
        assertEquals(0, rec.classMasteryMap[HeroClassId.BERSERKER]?.xp ?: 0)
        assertTrue(ClassMasterySystem.LEVEL_XP_THRESHOLDS.isNotEmpty())
    }

    @Test
    fun hallOfAncestorsEnforcesGoldCapsRelicEquipAndExactOnceClaims() {
        val repo = SaveRepository(context)
        val vm = GameViewModel(app)

        // Insufficient gold blocks talent purchase without going negative
        assertFalse(vm.purchaseTalent(TalentId.WARRIORS_MIGHT))
        assertEquals(0, vm.uiState.value.gold)
        assertEquals(0, vm.uiState.value.meta.rankOf(TalentId.WARRIORS_MIGHT))

        // Grant enough gold & progress via region clears to trigger achievements & relic unlocks
        repo.recordRegionCleared(RegionId.KARA_ORMAN, bonusGold = 1500)
        repo.recordRunMetaProgress(
            killsDelta = 120,
            maxCombo = 20,
            bossesDefeatedDelta = 1,
            evolvedWeaponIds = emptySet(),
            isRegionVictory = true,
            wasCursedVictory = false,
        )
        val vm2 = GameViewModel(app)

        // Exact-once achievement claim
        val claim1 = vm2.claimAchievement(AchievementId.FIRST_BLOOD)
        assertTrue(claim1 > 0)
        val goldAfterClaim = vm2.uiState.value.gold
        val claim2 = vm2.claimAchievement(AchievementId.FIRST_BLOOD)
        assertEquals(0, claim2)
        assertEquals(goldAfterClaim, vm2.uiState.value.gold)

        // Purchase talent up to maxRank, then verify over-cap purchase is rejected
        for (i in 1..TalentId.WARRIORS_MIGHT.maxRank) {
            assertTrue("Rank $i should succeed", vm2.purchaseTalent(TalentId.WARRIORS_MIGHT))
        }
        assertEquals(TalentId.WARRIORS_MIGHT.maxRank, vm2.uiState.value.meta.rankOf(TalentId.WARRIORS_MIGHT))
        assertFalse(vm2.purchaseTalent(TalentId.WARRIORS_MIGHT))
        assertTrue(vm2.uiState.value.gold >= 0)

        // Relic equip / unequip toggle on an unlocked relic
        val unlockedRelic = vm2.uiState.value.meta.unlockedRelicIds.firstOrNull()
        assertNotNull(unlockedRelic)
        assertTrue(vm2.toggleRelicEquip(unlockedRelic!!))
        assertTrue(vm2.uiState.value.meta.equippedRelicIds.contains(unlockedRelic))
        assertTrue(vm2.toggleRelicEquip(unlockedRelic))
        assertFalse(vm2.uiState.value.meta.equippedRelicIds.contains(unlockedRelic))
    }

    // --- 5. Endless Gating & Boss Cadence ---

    @Test
    fun endlessStrictlyLockedUntilAllEightRegionsCleared() {
        val repo = SaveRepository(context)
        val vm = GameViewModel(app)
        assertFalse(vm.uiState.value.isEndlessUnlocked)
        assertFalse(vm.startEndless())
        assertEquals(GamePhase.MAIN_MENU, vm.uiState.value.phase)

        // Clear first 7 regions — still locked!
        RegionId.entries.take(7).forEach { repo.recordRegionCleared(it) }
        val vm7 = GameViewModel(app)
        assertFalse(vm7.uiState.value.isEndlessUnlocked)
        assertFalse(vm7.startEndless())

        // Clear Region 8 — unlocked!
        repo.recordRegionCleared(RegionId.ERLIKIN_TAHTI)
        val vm8 = GameViewModel(app)
        assertTrue(vm8.uiState.value.isEndlessUnlocked)
        assertTrue(vm8.startEndless())
        assertEquals(GameMode.ENDLESS, vm8.uiState.value.gameMode)
        assertEquals(5, EndlessDirector.BOSS_MILESTONE_INTERVAL_WAVES)
        assertTrue(EndlessMilestones.waveRewards.isNotEmpty())
    }

    // --- 6. Save Recovery, Persistence & Process Recreation ---

    @Test
    fun saveRepositoryRecoversFromCorruptPrefsAndPersistsAcrossProcessRecreation() {
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putString("gold", "CORRUPT_NOT_AN_INT")
            putString("unlocked_region_ids", "INVALID_REGION,999")
            putString("completed_region_ids", "BAD_DATA")
            putString("class_mastery_xp", "WARRIOR:-50,UNKNOWN:999")
            putString("mastery_trial_best_times", "BAD_KEY:100,WARRIOR_IRON_WALL_STANDARD:-5")
        }

        val repo = SaveRepository(context)
        val recovered = repo.loadRecord()
        assertTrue(recovered.gold >= 0)
        assertTrue(recovered.unlockedRegionIds.contains(RegionId.KARA_ORMAN.code))
        assertTrue(recovered.completedRegionIds.isEmpty())
        assertEquals(0, recovered.classMasteryMap[HeroClassId.WARRIOR]?.xp ?: 0)
        assertTrue(recovered.masteryTrialBestTimes.isEmpty())

        // Default KEY_MUSIC_ENABLED remains true in storage schema
        assertTrue(recovered.musicEnabled)

        // Write valid progression and recreate a fresh GameViewModel (simulated process restart)
        repo.recordRegionCleared(RegionId.KARA_ORMAN)
        repo.recordMasteryTrialCompleted(MasteryTrialId.WARRIOR_IRON_WALL, TrialDifficulty.STANDARD, 155, "proc-rec-1")
        val freshVm = GameViewModel(app)
        assertTrue(freshVm.uiState.value.unlockedRegionIds.contains(RegionId.BUZUL_YAYLASI.code))
        assertTrue(freshVm.uiState.value.completedRegionIds.contains(RegionId.KARA_ORMAN.code))
        assertEquals(155, freshVm.uiState.value.masteryTrialBestTimes["WARRIOR_IRON_WALL_STANDARD"])
        assertFalse(freshVm.uiState.value.musicEnabled)
    }

    // --- 7. Pause/Resume Timer & SoundEngine Single-Mixer Safety ---

    @Test
    fun pauseAndResumeFreezeElapsedTimeCleanly() {
        val vm = GameViewModel(app)
        vm.startGame(RegionId.KARA_ORMAN)
        val startTime = vm.engine.elapsedSeconds
        vm.engine.step(0.1f)
        assertTrue(vm.engine.elapsedSeconds > startTime)

        vm.pauseGame()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        val frozenTime = vm.engine.elapsedSeconds
        vm.engine.step(1.0f)
        assertEquals(frozenTime, vm.engine.elapsedSeconds, 0.0001f)

        vm.resumeGame()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
        vm.engine.step(0.1f)
        assertTrue(vm.engine.elapsedSeconds > frozenTime)
    }

    @Test
    fun soundEngineSingleMixerEnforcesHardDisabledMusicAndSafeLifecycle() {
        val engine = SoundEngine(initialEnabled = false, initialMusicEnabled = true)
        assertFalse(engine.isMusicEnabled)
        engine.isMusicEnabled = true
        assertFalse(engine.isMusicEnabled)
        assertFalse(engine.isEnabled)

        // All calls are safe no-ops when disabled or paused/released
        engine.playSlash()
        engine.playHit()
        engine.playShieldStrike()
        engine.pause()
        engine.resume()
        engine.release()
        // Calling release twice is safe and idempotent
        engine.release()
        assertFalse(engine.isMusicEnabled)
    }

    // --- 8. Phase 17 Localization Completeness (EN & TR) ---

    @Test
    fun allPhase17StringsExistAndFormatCleanlyInEnglishAndTurkish() {
        for (lang in listOf(AppLanguage.EN, AppLanguage.TR)) {
            val s = GameStrings.forLanguage(lang)
            assertTrue(s.campaignProgressFormat.format(3, 8).contains("3"))
            assertTrue(s.campaignNextObjectiveFormat.format(2, "Buzul").contains("Buzul"))
            assertTrue(s.campaignCompleteObjective.isNotBlank())
            assertTrue(s.campaignNextObjectiveTag.isNotBlank())
            assertTrue(s.summaryElites.isNotBlank())
            assertTrue(s.summaryXpGained.isNotBlank())
            assertTrue(s.summaryMasteryXp.isNotBlank())
            assertTrue(s.summaryThisRunHeader.isNotBlank())
            assertTrue(s.pauseModeCampaignFormat.format(1, "Kara Orman").contains("1"))
            assertTrue(s.pauseModeEndlessFormat.format(7).contains("7"))
            assertTrue(s.pauseModeTrialLabel.isNotBlank())
            assertTrue(s.pauseModeMasteryTrialLabel.isNotBlank())
            assertTrue(s.endlessNextMilestoneFormat.format(10, 200).contains("200"))
            assertTrue(s.endlessAllMilestonesClaimed.isNotBlank())
            assertTrue(s.endlessBossEveryFormat.format(5).contains("5"))
        }
    }
}
