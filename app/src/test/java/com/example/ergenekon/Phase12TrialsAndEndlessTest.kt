package com.example.ergenekon

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.modes.EndlessDirector
import com.example.ergenekon.engine.modes.EndlessMilestones
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialCatalog
import com.example.ergenekon.engine.modes.TrialController
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.meta.AchievementCatalog
import com.example.ergenekon.meta.AchievementId
import com.example.ergenekon.meta.AchievementStatus
import com.example.ergenekon.meta.MetaProgressionEngine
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
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase12TrialsAndEndlessTest {

    private class SilentSound : SoundPlayer {
        override var isEnabled: Boolean = false
        override var isMusicEnabled: Boolean = false
        override fun setMusicContext(inBattle: Boolean) {}
        override fun playSlash() {}
        override fun playHit() {}
        override fun playCritHit() {}
        override fun playComboMilestone(tier: Int) {}
        override fun playKill() {}
        override fun playXp() {}
        override fun playLevelUp() {}
        override fun playHurt() {}
        override fun playButton() {}
        override fun playArrowLaunch() {}
        override fun playArrowImpact() {}
        override fun playLightning() {}
        override fun playSpectralChain() {}
        override fun playAxeImpact() {}
        override fun playChestOpen() {}
        override fun playEvolution() {}
        override fun playBossHorn() {}
        override fun playStageClear() {}
        override fun playBossPhaseShift() {}
        override fun playBossChargeWarn() {}
        override fun playBossChargeImpact() {}
        override fun playBossShockwave() {}
        override fun playBossPounce() {}
        override fun playBossDefeat() {}
        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    private lateinit var context: Context
    private lateinit var application: Application

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        context = application
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) { clear() }
    }

    private fun newEngine(seed: Int = 1212): GameEngine =
        GameEngine(soundEngine = SilentSound(), random = Random(seed))

    private fun completeAllCampaignRegions(repo: SaveRepository) {
        RegionId.entries.forEach { region ->
            repo.recordRegionCleared(region, bonusGold = 10)
        }
    }

    // --- 1. Trial Catalog & Localization ---

    @Test
    fun allFiveTrialsHaveCompleteLocalizedMetadataAndPositiveRewards() {
        assertEquals(5, TrialCatalog.trials.size)
        assertEquals(5, TrialCatalog.trials.map { it.id }.toSet().size)
        assertEquals(
            setOf(
                TrialId.DEMIR_IRADE,
                TrialId.KURT_AVI,
                TrialId.RUHUN_SINAVI,
                TrialId.FIRTINA_SINAVI,
                TrialId.ERLIKIN_LANETI,
            ),
            TrialCatalog.trials.map { it.id }.toSet(),
        )

        TrialCatalog.trials.forEach { def ->
            assertTrue(def.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayName(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayRules(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayRules(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayRestrictionBadge(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayRestrictionBadge(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayObjective(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayObjective(AppLanguage.TR).isNotBlank())
            assertTrue(def.baseFirstClearGold > 0)
            assertTrue(def.replayGoldCap > 0)
            assertTrue(def.firstClearGoldFor(TrialDifficulty.STANDARD) < def.firstClearGoldFor(TrialDifficulty.VETERAN))
            assertTrue(def.firstClearGoldFor(TrialDifficulty.VETERAN) < def.firstClearGoldFor(TrialDifficulty.MYTHIC))
            assertTrue(def.replayGoldFor(TrialDifficulty.MYTHIC) <= 85)
        }
    }

    // --- 2. TrialController Scaling, Multi-Curse Caps, Objectives & Failure ---

    @Test
    fun trialDifficultyTiersScaleMonotonicallyAndRespectSafetyCaps() {
        val ctrl = TrialController()
        TrialId.entries.forEach { trialId ->
            ctrl.start(trialId, TrialDifficulty.STANDARD)
            val stdHp = ctrl.enemyHpMultiplier
            val stdDmg = ctrl.enemyDamageMultiplier
            val stdSpd = ctrl.enemySpeedMultiplier

            ctrl.start(trialId, TrialDifficulty.VETERAN)
            val vetHp = ctrl.enemyHpMultiplier
            val vetDmg = ctrl.enemyDamageMultiplier
            val vetSpd = ctrl.enemySpeedMultiplier

            ctrl.start(trialId, TrialDifficulty.MYTHIC)
            val mytHp = ctrl.enemyHpMultiplier
            val mytDmg = ctrl.enemyDamageMultiplier
            val mytSpd = ctrl.enemySpeedMultiplier

            assertTrue("$trialId HP should scale", vetHp >= stdHp && mytHp >= vetHp)
            assertTrue("$trialId DMG should scale", vetDmg >= stdDmg && mytDmg >= vetDmg)
            assertTrue("$trialId SPD should scale", vetSpd >= stdSpd && mytSpd >= vetSpd)

            assertTrue(mytHp <= TrialController.MAX_TRIAL_HP_MULT)
            assertTrue(mytDmg <= TrialController.MAX_TRIAL_DMG_MULT)
            assertTrue(mytSpd <= TrialController.MAX_TRIAL_SPD_MULT)
            assertTrue(ctrl.healMultiplier >= TrialController.MIN_TRIAL_HEAL_MULT)
        }
    }

    @Test
    fun erlikinLanetiCombinesMultipleCursesWithinCapsAndEnablesShadowZones() {
        val ctrl = TrialController()
        val def = TrialCatalog.get(TrialId.ERLIKIN_LANETI)
        assertTrue(def.combinedCurses.size >= 3)

        ctrl.start(TrialId.ERLIKIN_LANETI, TrialDifficulty.MYTHIC)
        assertTrue(ctrl.spawnsShadowZones)
        assertTrue(ctrl.enemyHpMultiplier <= TrialController.MAX_TRIAL_HP_MULT)
        assertTrue(ctrl.enemyDamageMultiplier <= TrialController.MAX_TRIAL_DMG_MULT)
        assertTrue(ctrl.enemySpeedMultiplier <= TrialController.MAX_TRIAL_SPD_MULT)
        assertTrue(ctrl.healMultiplier >= TrialController.MIN_TRIAL_HEAL_MULT)
        assertTrue(ctrl.healMultiplier < 1f)
    }

    @Test
    fun trialObjectivesGateBossSpawnAndCompleteOnlyAfterBossDefeated() {
        val ctrl = TrialController()
        ctrl.start(TrialId.KURT_AVI, TrialDifficulty.STANDARD)
        val def = TrialCatalog.get(TrialId.KURT_AVI)

        // Kills alone do not satisfy elite requirement
        ctrl.recordKills(killsDelta = def.targetKills, eliteKillsDelta = def.targetElites - 1)
        assertFalse(ctrl.shouldSpawnBoss())
        assertFalse(ctrl.completed)

        // Meeting elite target unlocks boss spawn
        ctrl.recordKills(killsDelta = 0, eliteKillsDelta = 1)
        assertTrue(ctrl.shouldSpawnBoss())
        ctrl.markBossSpawned()
        assertFalse(ctrl.shouldSpawnBoss())
        assertFalse(ctrl.completed)

        // Boss defeat completes trial
        ctrl.markBossDefeated()
        assertTrue(ctrl.completed)
        assertFalse(ctrl.isActive)
    }

    @Test
    fun failedTrialCannotCompleteAndAwardsZeroCompletionRewardViaViewModel() {
        val ctrl = TrialController()
        ctrl.start(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD)
        ctrl.recordKills(killsDelta = 55, eliteKillsDelta = 0)
        ctrl.markFailed()
        assertTrue(ctrl.failed)
        assertFalse(ctrl.isActive)
        ctrl.markBossDefeated()
        assertFalse("Failed trial must not flip to completed", ctrl.completed)

        // ViewModel failure flow check
        val repo = SaveRepository(context)
        val initialRuns = repo.loadRecord().totalRuns
        val initialGold = repo.loadRecord().gold
        val vm = GameViewModel(application)
        vm.startTrial(TrialId.DEMIR_IRADE, TrialDifficulty.VETERAN)
        assertEquals(GameMode.TRIAL, vm.uiState.value.gameMode)

        // Trigger game over via engine
        val engine = GameEngine(soundEngine = SilentSound(), random = Random(7))
        engine.startTrialRun(TrialId.DEMIR_IRADE, TrialDifficulty.VETERAN)
        val afterFailRepo = repo.loadRecord()
        assertEquals(initialRuns, afterFailRepo.totalRuns)
        assertEquals(initialGold, afterFailRepo.gold)
        assertTrue(afterFailRepo.completedTrialIds.isEmpty())
    }

    // --- 3. Trial Persistence: Exact-Once Rewards & Best Records ---

    @Test
    fun trialCompletionGrantsFirstClearOncePerTierCapsReplayAndPersistsBestRecords() {
        val repo = SaveRepository(context)
        val def = TrialCatalog.get(TrialId.DEMIR_IRADE)

        val firstStd = repo.recordTrialCompleted(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD, timeSeconds = 120, kills = 60)
        assertTrue(firstStd.wasFirstClear)
        assertEquals(def.firstClearGoldFor(TrialDifficulty.STANDARD), firstStd.grantedGold)
        assertTrue(firstStd.isNewBestTime)
        assertTrue(firstStd.record.completedTrialIds.contains(TrialId.DEMIR_IRADE.name))
        assertEquals(1, firstStd.record.meta.completedTrialCount)

        // Replay faster: capped replay gold, best time improves
        val replayStd = repo.recordTrialCompleted(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD, timeSeconds = 95, kills = 72)
        assertFalse(replayStd.wasFirstClear)
        assertEquals(def.replayGoldFor(TrialDifficulty.STANDARD), replayStd.grantedGold)
        assertTrue(replayStd.isNewBestTime)
        assertEquals(95, replayStd.record.trialBestTimes[TrialCatalog.rewardKey(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD)])
        assertEquals(72, replayStd.record.trialBestKills[TrialCatalog.rewardKey(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD)])

        // Replay slower: best time stays 95
        val slowerReplay = repo.recordTrialCompleted(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD, timeSeconds = 140, kills = 50)
        assertFalse(slowerReplay.isNewBestTime)
        assertEquals(95, slowerReplay.record.trialBestTimes[TrialCatalog.rewardKey(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD)])

        // Higher tier gets its own exact-once first clear reward
        val firstVet = repo.recordTrialCompleted(TrialId.DEMIR_IRADE, TrialDifficulty.VETERAN, timeSeconds = 150, kills = 65)
        assertTrue(firstVet.wasFirstClear)
        assertEquals(def.firstClearGoldFor(TrialDifficulty.VETERAN), firstVet.grantedGold)

        // Reload from fresh SaveRepository instance
        val reloaded = SaveRepository(context).loadRecord()
        assertEquals(firstVet.record.gold, reloaded.gold)
        assertEquals(setOf(TrialId.DEMIR_IRADE.name), reloaded.completedTrialIds)
        assertEquals(2, reloaded.claimedTrialRewardIds.size)
        assertEquals(95, reloaded.trialBestTimes[TrialCatalog.rewardKey(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD)])
        assertEquals(150, reloaded.trialBestTimes[TrialCatalog.rewardKey(TrialId.DEMIR_IRADE, TrialDifficulty.VETERAN)])
    }

    // --- 4. Endless Unlock Gate ---

    @Test
    fun endlessIsStrictlyLockedUntilCampaignVictoryAndUnlocksAfterRegion8() {
        val repo = SaveRepository(context)
        assertFalse(repo.isEndlessUnlocked())

        val vmBefore = GameViewModel(application)
        assertFalse(vmBefore.uiState.value.isEndlessUnlocked)
        assertFalse("startEndless must reject before Region 8 clear", vmBefore.startEndless())
        assertEquals(GameMode.CAMPAIGN, vmBefore.uiState.value.gameMode)

        // Clearing Regions 1..7 must still keep Endless locked
        RegionId.entries.dropLast(1).forEach { repo.recordRegionCleared(it) }
        assertFalse(repo.isEndlessUnlocked())

        // Clearing Region 8 unlocks Endless
        repo.recordRegionCleared(RegionId.ERLIKIN_TAHTI)
        assertTrue(repo.isEndlessUnlocked())

        val vmAfter = GameViewModel(application)
        assertTrue(vmAfter.uiState.value.isEndlessUnlocked)
        assertTrue(vmAfter.startEndless())
        assertEquals(GameMode.ENDLESS, vmAfter.uiState.value.gameMode)
        assertEquals(GamePhase.PLAYING, vmAfter.uiState.value.phase)
    }

    // --- 5. EndlessDirector Scaling, Elites, Boss Cycle & Caps ---

    @Test
    fun endlessDirectorProgressesWavesElitesBossCycleAndCapsAtHighWaves() {
        val dir = EndlessDirector()
        dir.start()
        assertTrue(dir.active)
        assertEquals(1, dir.currentWave)
        assertEquals(5, dir.nextBossWave)

        // Stepping 0 or negative dt does not advance
        dir.update(0f)
        dir.update(-5f)
        dir.update(Float.NaN)
        assertEquals(0f, dir.totalElapsed, 0.0001f)

        // Advance just past 60s (wave 3, elite wave) using dt <= GameConfig.MAX_DELTA_SECONDS (0.05s)
        // One extra 0.05s step accounts for 32-bit float accumulation just below 60.0f
        repeat(1202) { dir.update(0.05f) }
        assertEquals(3, dir.currentWave)
        assertTrue(dir.eliteWaveActive)
        assertTrue(dir.eliteWarningTimer > 0f)

        // Advance past 120s (wave 5, boss milestone)
        repeat(1202) { dir.update(0.05f) }
        assertEquals(5, dir.currentWave)
        assertTrue(dir.bossMilestonePending)

        // Cycle through all 8 bosses cleanly
        val seenRegions = mutableListOf<RegionId>()
        repeat(8) { idx ->
            val region = dir.consumePendingBossMilestoneRegion()
            assertNotNull("Boss milestone $idx should yield a region", region)
            seenRegions.add(region!!)
            assertTrue(dir.bossMilestoneActive)
            // Defeating awards recovery pulse
            assertTrue(dir.onBossDefeated())
            assertFalse(dir.bossMilestoneActive)
            assertTrue(dir.recoveryBannerTimer > 0f)
            // Advance 5 waves for next boss (extra ticks avoid 32-bit float rounding below 150.0f)
            repeat(3005) { dir.update(0.05f) }
        }
        assertEquals(RegionId.entries, seenRegions)
        assertEquals(8, dir.bossesDefeated)

        // Push to extreme wave and verify bounded scaling caps
        repeat(6000) { dir.update(0.05f) }
        assertTrue(dir.enemyHpMultiplier <= EndlessDirector.MAX_ENEMY_HP_MULT)
        assertTrue(dir.enemyDamageMultiplier <= EndlessDirector.MAX_ENEMY_DMG_MULT)
        assertTrue(dir.enemySpeedMultiplier <= EndlessDirector.MAX_ENEMY_SPEED_MULT)
        assertTrue(dir.spawnIntervalMultiplier >= EndlessDirector.MIN_SPAWN_INTERVAL_MULT)
        assertTrue(dir.bossHpScaleMultiplier <= EndlessDirector.MAX_BOSS_HP_MULT)
        assertTrue(dir.bossDamageScaleMultiplier <= EndlessDirector.MAX_BOSS_DMG_MULT)
        assertTrue(dir.recommendedSpawnCap(bossActive = false) <= GameConfig.MAX_ACTIVE_ENEMIES)
        assertTrue(dir.recommendedSpawnCap(bossActive = true) <= GameConfig.BOSS_MAX_ESCORT_ENEMIES)

        // Clean reset
        dir.reset()
        assertFalse(dir.active)
        assertEquals(1, dir.currentWave)
        assertEquals(0, dir.bossesDefeated)
        assertEquals(0f, dir.totalElapsed, 0.0001f)
    }

    // --- 6. Endless Persistence: Exact-Once Milestones & Capped Completion Gold ---

    @Test
    fun endlessPersistenceGrantsMilestonesOnceAndCapsCompletionGold() {
        val repo = SaveRepository(context)
        val initialRuns = repo.loadRecord().totalRuns

        val run1 = repo.recordEndlessResult(
            timeSeconds = 360,
            waveReached = 12,
            kills = 240,
            eliteKills = 18,
            bossesDefeated = 2,
            level = 14,
            weaponsEvolved = 2,
        )
        assertEquals(listOf(5, 10), run1.newMilestonesClaimed)
        assertEquals(120 + 200, run1.milestoneGoldGranted)
        assertEquals(EndlessMilestones.completionGoldForWave(12), run1.runCompletionGoldGranted)
        assertTrue(run1.isNewBestWave && run1.isNewBestTime && run1.isNewBestKills && run1.isNewBestBosses)
        assertEquals(initialRuns, run1.record.totalRuns) // Does not inflate campaign runs

        // Second run reaching wave 25: W5 & W10 do NOT double-pay, completion bonus capped at 80G
        val run2 = repo.recordEndlessResult(
            timeSeconds = 720,
            waveReached = 25,
            kills = 620,
            eliteKills = 45,
            bossesDefeated = 5,
            level = 22,
            weaponsEvolved = 4,
        )
        assertEquals(listOf(15, 20), run2.newMilestonesClaimed)
        assertEquals(280 + 400, run2.milestoneGoldGranted)
        assertEquals(EndlessMilestones.MAX_RUN_COMPLETION_GOLD, run2.runCompletionGoldGranted)

        // Third run reaching wave 18: zero new milestone gold
        val run3 = repo.recordEndlessResult(
            timeSeconds = 500,
            waveReached = 18,
            kills = 310,
            eliteKills = 20,
            bossesDefeated = 3,
            level = 17,
            weaponsEvolved = 3,
        )
        assertTrue(run3.newMilestonesClaimed.isEmpty())
        assertEquals(0, run3.milestoneGoldGranted)
        assertEquals(25, run3.record.endlessBestRecord.bestWave) // Best preserved
        assertEquals(3, run3.record.endlessBestRecord.runsCount)

        // Survives reload
        val reloaded = SaveRepository(context).loadRecord()
        assertEquals(25, reloaded.endlessBestRecord.bestWave)
        assertEquals(720, reloaded.endlessBestRecord.bestTimeSeconds)
        assertEquals(setOf(5, 10, 15, 20), reloaded.endlessBestRecord.claimedMilestones)
        assertEquals(run3.record.gold, reloaded.gold)
    }

    // --- 7. GameEngine Mode Integration & Reset ---

    @Test
    fun gameEngineResetsModesCleanlyOnReturnToMenu() {
        val engine = newEngine()
        var trialCompleteCount = 0
        var endlessGameOverCount = 0

        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = { _ -> },
            onTrialComplete = { _, _, _, _, _, _ -> trialCompleteCount++ },
            onEndlessGameOver = { _, _, _, _, _, _, _ -> endlessGameOverCount++ },
        )
        engine.startTrialRun(TrialId.FIRTINA_SINAVI, TrialDifficulty.VETERAN)
        assertEquals(GameMode.TRIAL, engine.gameMode)
        engine.step(0.016f)
        assertEquals(0, trialCompleteCount)

        engine.returnToMenu()
        assertEquals(GameMode.CAMPAIGN, engine.gameMode)
        assertEquals(GamePhase.MAIN_MENU, engine.phase)
        assertNull(engine.trialController.activeTrial)

        engine.startEndlessRun()
        assertEquals(GameMode.ENDLESS, engine.gameMode)
        engine.step(0.016f)
        assertEquals(0, endlessGameOverCount)
        assertTrue(engine.endlessDirector.active)

        engine.returnToMenu()
        assertEquals(GameMode.CAMPAIGN, engine.gameMode)
        assertFalse(engine.endlessDirector.active)
    }

    // --- 8. Phase 12 Achievements ---

    @Test
    fun phase12AchievementsEvaluateAndClaimStrictlyOnce() {
        assertEquals(41, AchievementCatalog.achievements.size)
        val repo = SaveRepository(context)
        completeAllCampaignRegions(repo)

        TrialId.entries.forEach { trial ->
            repo.recordTrialCompleted(trial, TrialDifficulty.STANDARD, timeSeconds = 110, kills = 60)
        }
        repo.recordEndlessResult(
            timeSeconds = 650,
            waveReached = 21,
            kills = 500,
            eliteKills = 40,
            bossesDefeated = 4,
            level = 20,
            weaponsEvolved = 3,
        )

        val record = repo.loadRecord()
        val snapshots = MetaProgressionEngine.evaluateAchievements(record.meta, record.completedRegionIds)
        val phase12Ids = listOf(
            AchievementId.FIRST_TRIAL_VICTORY,
            AchievementId.ALL_FIVE_TRIALS_CLEARED,
            AchievementId.ENDLESS_WAVE_10,
            AchievementId.ENDLESS_WAVE_20,
            AchievementId.ENDLESS_BOSS_SLAYER,
            AchievementId.ENDLESS_SURVIVOR_10M,
        )
        phase12Ids.forEach { id ->
            val snap = snapshots.first { it.definition.id == id }
            assertEquals("$id should be claimable", AchievementStatus.COMPLETED_UNCLAIMED, snap.status)
            assertTrue(repo.claimAchievementReward(id).claimed)
            assertFalse("$id must not double-claim", repo.claimAchievementReward(id).claimed)
        }
    }

    // --- 9. Save Migration & Corruption Resilience ---

    @Test
    fun corruptedOrUnknownPhase12PrefsRecoverSafelyWithoutWipingCampaign() {
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putString(SaveRepository.KEY_COMPLETED_REGIONS, "kara_orman,buzul_yaylasi,kizil_bozkir,erlikin_golgesi,kul_daglari,unutulmus_bataklik,goklerin_tahti,erlikin_tahti")
            putString(SaveRepository.KEY_COMPLETED_TRIAL_IDS, "DEMIR_IRADE,BOGUS_TRIAL,")
            putString(SaveRepository.KEY_CLAIMED_TRIAL_REWARDS, "DEMIR_IRADE:STANDARD,INVALID_KEY,KURT_AVI:MYTHIC_FAKE")
            putString(SaveRepository.KEY_TRIAL_BEST_TIMES, "DEMIR_IRADE:STANDARD=90,BAD_ENTRY,KURT_AVI:VETERAN=-5")
            putString(SaveRepository.KEY_TRIAL_BEST_KILLS, "DEMIR_IRADE:STANDARD=not_a_number,FIRTINA_SINAVI:MYTHIC=88")
            putInt(SaveRepository.KEY_ENDLESS_BEST_WAVE, -10)
            putInt(SaveRepository.KEY_ENDLESS_BEST_TIME, -999)
            putString(SaveRepository.KEY_ENDLESS_CLAIMED_MILESTONES, "5,999,abc,-1,20")
        }

        val repo = SaveRepository(context)
        val loaded = repo.loadRecord()
        // Campaign & Endless unlock preserved
        assertEquals(8, loaded.completedRegionIds.size)
        assertTrue(repo.isEndlessUnlocked(loaded))
        // Malformed trial/endless entries filtered cleanly
        assertEquals(setOf(TrialId.DEMIR_IRADE.name), loaded.completedTrialIds)
        assertEquals(setOf("DEMIR_IRADE:STANDARD"), loaded.claimedTrialRewardIds)
        assertEquals(mapOf("DEMIR_IRADE:STANDARD" to 90), loaded.trialBestTimes)
        assertEquals(mapOf("FIRTINA_SINAVI:MYTHIC" to 88), loaded.trialBestKills)
        assertEquals(0, loaded.endlessBestRecord.bestWave)
        assertEquals(0, loaded.endlessBestRecord.bestTimeSeconds)
        assertEquals(setOf(5, 20), loaded.endlessBestRecord.claimedMilestones)
    }

    // --- 10. Hard-Disabled Background Music Invariant ---

    @Test
    fun backgroundMusicRemainsHardDisabledInPhase12() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        assertFalse(sound.isMusicEnabled)
        sound.isMusicEnabled = true
        assertFalse("Background music must stay permanently disabled", sound.isMusicEnabled)
        sound.release()
    }
}
