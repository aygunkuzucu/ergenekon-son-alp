package com.example.ergenekon

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.ClassMasterySystem
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.engine.classes.MasteryTrialCatalog
import com.example.ergenekon.engine.classes.MasteryTrialController
import com.example.ergenekon.engine.classes.MasteryTrialId
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.meta.AchievementCatalog
import com.example.ergenekon.meta.MetaProgressionEngine
import com.example.ergenekon.meta.MetaProgressionState
import com.example.ergenekon.meta.PermanentCaps
import com.example.ergenekon.meta.PermanentModifiers
import com.example.ergenekon.meta.RelicCatalog
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class Phase14MasteryTrialsTest {

    private lateinit var context: Context
    private lateinit var repo: SaveRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        repo = SaveRepository(context)
    }

    @Test
    fun idempotentClassRunProgress_duplicateTokenAfterOtherEventsHasZeroEffect() {
        val first = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "tok_alpha",
            timeSeconds = 40,
            kills = 15,
            wave = 3,
            stageCleared = 1,
            elitesKilled = 2,
            bossesDefeated = 1,
            regionsCleared = 1,
            isVictory = true,
            trialCleared = false,
            endlessWaveReached = 0,
            totalRunKills = 15,
        )
        assertFalse(first.duplicatePrevented)
        assertTrue(first.masteryXpGranted > 0)

        // Interleave a different valid event
        val second = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "tok_beta",
            timeSeconds = 60,
            kills = 10,
            wave = 4,
            stageCleared = 1,
            elitesKilled = 1,
            bossesDefeated = 0,
            regionsCleared = 0,
            isVictory = false,
            trialCleared = true,
            endlessWaveReached = 0,
            totalRunKills = 25,
        )
        assertFalse(second.duplicatePrevented)
        val snapshotBeforeDup = second.record
        val xpBefore = snapshotBeforeDup.classMasteryMap[HeroClassId.WARRIOR]!!.xp
        val recBefore = snapshotBeforeDup.classBestRecords[HeroClassId.WARRIOR]!!

        // Replay old token "tok_alpha" — MUST be completely ignored with ZERO mutation
        val dup = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "tok_alpha",
            timeSeconds = 999,
            kills = 500,
            wave = 99,
            stageCleared = 8,
            elitesKilled = 50,
            bossesDefeated = 10,
            regionsCleared = 8,
            isVictory = true,
            trialCleared = true,
            endlessWaveReached = 50,
            totalRunKills = 999,
        )
        assertTrue(dup.duplicatePrevented)
        assertEquals(0, dup.masteryXpGranted)
        assertEquals(xpBefore, dup.record.classMasteryMap[HeroClassId.WARRIOR]!!.xp)
        assertEquals(recBefore, dup.record.classBestRecords[HeroClassId.WARRIOR]!!)
        assertEquals(snapshotBeforeDup.meta.classVictoryIds, dup.record.meta.classVictoryIds)
        assertEquals(snapshotBeforeDup.meta.classEliteIds, dup.record.meta.classEliteIds)
        assertEquals(snapshotBeforeDup.meta.classTrialIds, dup.record.meta.classTrialIds)
    }

    @Test
    fun boundedTokenLedger_evictsOldestBeyond256() {
        var last = repo.loadRecord()
        for (i in 1..270) {
            last = repo.recordClassRunProgress(
                classId = HeroClassId.WARRIOR,
                runToken = "ledger_tok_$i",
                timeSeconds = 10,
                kills = 1,
                wave = 1,
                stageCleared = 0,
                elitesKilled = 0,
                bossesDefeated = 0,
                regionsCleared = 0,
                isVictory = false,
                trialCleared = false,
                endlessWaveReached = 0,
            ).record
        }
        assertEquals(256, last.processedClassTokens.size)
        assertFalse(last.processedClassTokens.contains("ledger_tok_1"))
        assertTrue(last.processedClassTokens.contains("ledger_tok_270"))

        // Persists across reload
        val reloaded = SaveRepository(context).loadRecord()
        assertEquals(256, reloaded.processedClassTokens.size)
        assertTrue(reloaded.processedClassTokens.contains("ledger_tok_270"))
    }

    @Test
    fun incrementalXpVsCumulativeBestKills_multiStageRun() {
        // Stage 1: 30 kills total (delta = 30)
        val sc1 = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "ms_sc1",
            timeSeconds = 50,
            kills = 30,
            wave = 2,
            stageCleared = 1,
            elitesKilled = 1,
            bossesDefeated = 1,
            regionsCleared = 1,
            isVictory = true,
            trialCleared = false,
            endlessWaveReached = 0,
            totalRunKills = 30,
        )
        // Stage 2: 20 new kills (delta = 20), cumulative totalRunKills = 50
        val sc2 = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "ms_sc2",
            timeSeconds = 110,
            kills = 20,
            wave = 4,
            stageCleared = 2,
            elitesKilled = 1,
            bossesDefeated = 1,
            regionsCleared = 1,
            isVictory = true,
            trialCleared = false,
            endlessWaveReached = 0,
            totalRunKills = 50,
        )
        val expectedXp = ClassMasterySystem.calculateRunMasteryXp(30, 1, 1, 1, false, 0) +
            ClassMasterySystem.calculateRunMasteryXp(20, 1, 1, 1, false, 0)
        assertEquals(expectedXp, sc2.record.classMasteryMap[HeroClassId.WARRIOR]!!.xp)
        assertEquals(50, sc2.record.classBestRecords[HeroClassId.WARRIOR]!!.bestKills)
        assertEquals(2, sc2.record.classBestRecords[HeroClassId.WARRIOR]!!.victories)
        assertTrue(sc1.masteryXpGranted > 0 && sc2.masteryXpGranted > 0)
    }

    @Test
    fun runTokens_areUniqueAcrossEngineRestarts() {
        val sound = SoundEngine(initialEnabled = false, initialMusicEnabled = false)
        val e1 = GameEngine(sound, Random(42))
        val e2 = GameEngine(sound, Random(42))
        e1.startNewRun(RegionId.KARA_ORMAN)
        e2.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(e1.currentRunToken.startsWith("run_"))
        assertNotEquals(e1.currentRunToken, e2.currentRunToken)
        sound.release()
    }

    @Test
    fun allSixteenMasteryTrials_threeTiersAndLocalization() {
        assertEquals(16, MasteryTrialId.entries.size)
        assertEquals(16, MasteryTrialCatalog.trials.size)
        HeroClassId.entries.forEach { classId ->
            assertEquals(4, MasteryTrialCatalog.forClass(classId).size)
        }
        MasteryTrialCatalog.trials.forEach { def ->
            assertTrue(def.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayName(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayDesc(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayDesc(AppLanguage.TR).isNotBlank())
            val std = def.targetFor(TrialDifficulty.STANDARD)
            val vet = def.targetFor(TrialDifficulty.VETERAN)
            val myt = def.targetFor(TrialDifficulty.MYTHIC)
            assertTrue(std <= vet && vet <= myt)
            assertTrue(
                def.goldRewardFor(TrialDifficulty.STANDARD) <
                    def.goldRewardFor(TrialDifficulty.VETERAN) &&
                    def.goldRewardFor(TrialDifficulty.VETERAN) <
                    def.goldRewardFor(TrialDifficulty.MYTHIC),
            )
        }
    }

    @Test
    fun masteryTrialCompletion_exactOnceGoldAndUnlocksClassRelicAt4Of4() {
        assertEquals(16, RelicCatalog.relics.size)
        val warriorTrials = MasteryTrialId.forClass(HeroClassId.WARRIOR)

        var lastGold = repo.loadRecord().gold
        // Clear first 3 — class relic MUST remain locked
        for (i in 0 until 3) {
            val res = repo.recordMasteryTrialCompleted(
                trialId = warriorTrials[i],
                difficulty = TrialDifficulty.STANDARD,
                timeSeconds = 30 + i,
                runToken = "mt_w_$i",
            )
            assertTrue(res.grantedGold > 0)
            assertEquals(lastGold + res.grantedGold, res.record.gold)
            lastGold = res.record.gold
            assertNull(res.unlockedClassRelicId)
            assertFalse(res.record.meta.unlockedRelicIds.contains(RelicId.TENGRIS_IRON_HEART))
        }

        // Duplicate replay of trial 0 STANDARD with new token grants 0 gold (exact-once per tier)
        val replay = repo.recordMasteryTrialCompleted(
            trialId = warriorTrials[0],
            difficulty = TrialDifficulty.STANDARD,
            timeSeconds = 20,
            runToken = "mt_w_0_replay",
        )
        assertEquals(0, replay.grantedGold)
        assertEquals(lastGold, replay.record.gold)
        assertEquals(20, replay.record.masteryTrialBestTimes[warriorTrials[0].rewardKey(TrialDifficulty.STANDARD)])

        // Clear 4th Warrior trial -> unlocks TENGRIS_IRON_HEART strictly once
        val fourth = repo.recordMasteryTrialCompleted(
            trialId = warriorTrials[3],
            difficulty = TrialDifficulty.VETERAN,
            timeSeconds = 42,
            runToken = "mt_w_3",
        )
        assertEquals(RelicId.TENGRIS_IRON_HEART, fourth.unlockedClassRelicId)
        assertTrue(fourth.record.meta.unlockedRelicIds.contains(RelicId.TENGRIS_IRON_HEART))

        // Re-clearing 4th trial on MYTHIC grants tier gold, does NOT re-unlock relic
        val mythic = repo.recordMasteryTrialCompleted(
            trialId = warriorTrials[3],
            difficulty = TrialDifficulty.MYTHIC,
            timeSeconds = 45,
            runToken = "mt_w_3_mythic",
        )
        assertTrue(mythic.grantedGold > 0)
        assertNull(mythic.unlockedClassRelicId)
        assertEquals(41, AchievementCatalog.achievements.size)
    }

    @Test
    fun legendarySkillMods_mutuallyExclusiveAndMeasurableEffects() {
        assertEquals(12, LegendarySkillModId.entries.size)
        HeroClassId.entries.forEach { classId ->
            assertEquals(3, LegendarySkillModId.forClass(classId).size)
        }

        // Selecting a mod replaces previous mod for that class (mutually exclusive)
        val s1 = repo.selectLegendarySkillMod(HeroClassId.WARRIOR, LegendarySkillModId.EARTHQUAKE)
        assertEquals(LegendarySkillModId.EARTHQUAKE, s1.selectedLegendaryMods[HeroClassId.WARRIOR])
        val s2 = repo.selectLegendarySkillMod(HeroClassId.WARRIOR, LegendarySkillModId.ANCESTRAL_WALL)
        assertEquals(LegendarySkillModId.ANCESTRAL_WALL, s2.selectedLegendaryMods[HeroClassId.WARRIOR])
        // Cross-class mod rejected
        val s3 = repo.selectLegendarySkillMod(HeroClassId.WARRIOR, LegendarySkillModId.THREE_EAGLES)
        assertEquals(LegendarySkillModId.ANCESTRAL_WALL, s3.selectedLegendaryMods[HeroClassId.WARRIOR])

        // Verify engine effects: THREE_EAGLES spawns flanking arrows
        val sound = SoundEngine(initialEnabled = false, initialMusicEnabled = false)
        val engine = GameEngine(sound, Random(7))
        engine.setHeroClass(HeroClassId.ARCHER, ClassMasteryProgress(), LegendarySkillModId.THREE_EAGLES)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(engine.activateClassSkill())
        assertTrue(engine.classAbilityController.eagleArrowActive)
        assertTrue(engine.classAbilityController.flankArrowActive[0])
        assertTrue(engine.classAbilityController.flankArrowActive[1])

        // Verify ANCESTRAL_WALL applies damage reduction buff
        engine.setHeroClass(HeroClassId.WARRIOR, ClassMasteryProgress(), LegendarySkillModId.ANCESTRAL_WALL)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(engine.activateClassSkill())
        assertTrue(engine.classAbilityController.ancestralWallTimer > 0f)
        assertTrue(engine.player.classAncestralWallMitigationPct > 0f)

        // Verify WIND_STEP applies speed bonus buff
        engine.setHeroClass(HeroClassId.ARCHER, ClassMasteryProgress(), LegendarySkillModId.WIND_STEP)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(engine.activateClassSkill())
        assertTrue(engine.classAbilityController.windStepTimer > 0f)
        assertTrue(engine.player.classWindStepSpeedBonus > 0f)

        // Verify boss invulnerability is respected by Eagle Shot
        engine.setHeroClass(HeroClassId.ARCHER, ClassMasteryProgress(), LegendarySkillModId.MARKED_PREY)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        boss.x = engine.player.x + 30f
        boss.y = engine.player.y
        val hpBefore = boss.hp
        engine.classAbilityController.bossIgnoreDamage = { true }
        engine.activateClassSkill()
        engine.step(0.016f)
        assertEquals(hpBefore, boss.hp, 0.001f)
        sound.release()
    }

    @Test
    fun masteryTrialController_completionAndTimeoutFailurePaths() {
        val ctrl = MasteryTrialController()
        ctrl.start(MasteryTrialId.WARRIOR_IRON_WALL, TrialDifficulty.STANDARD)
        assertFalse(ctrl.completed)
        assertFalse(ctrl.failed)
        ctrl.tick(dt = 35.1f, spiritCircleActive = false, nearestEnemyDist = 200f, playerHpRatio = 1f)
        assertTrue(ctrl.completed)
        assertFalse(ctrl.failed)

        // Failure by timeout on kill-based trial
        ctrl.start(MasteryTrialId.ARCHER_PIERCING_STORM, TrialDifficulty.STANDARD)
        ctrl.recordPierceHit()
        assertFalse(ctrl.completed)
        ctrl.tick(dt = 121f, spiritCircleActive = false, nearestEnemyDist = 200f, playerHpRatio = 1f)
        assertTrue(ctrl.failed)
        assertFalse(ctrl.completed)
    }

    @Test
    fun gameEngine_masteryTrialModeTransitionsAndEndlessCompatibility() {
        val sound = SoundEngine(initialEnabled = false, initialMusicEnabled = false)
        val engine = GameEngine(sound, Random(11))
        var callbackCount = 0
        var lastSucceeded = false
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onMasteryTrialComplete = { _, _, succeeded, _, _, _ ->
                callbackCount++
                lastSucceeded = succeeded
            },
        )
        engine.setHeroClass(HeroClassId.WARRIOR, ClassMasteryProgress(), LegendarySkillModId.EARTHQUAKE)
        engine.startMasteryTrialRun(MasteryTrialId.WARRIOR_IRON_WALL, TrialDifficulty.STANDARD)
        assertEquals(GameMode.MASTERY_TRIAL, engine.gameMode)
        assertEquals(GamePhase.PLAYING, engine.phase)
        // Advance past 35s target (auto-picking upgrades/blessings if player levels up)
        repeat(900) {
            when (engine.phase) {
                GamePhase.PLAYING -> {
                    engine.player.invulnTimer = 99f
                    engine.step(0.05f)
                }
                GamePhase.LEVEL_UP -> {
                    engine.pendingChoices.firstOrNull()?.let { engine.selectUpgrade(it) }
                }
                GamePhase.BLESSING_SELECT -> {
                    engine.pendingBlessingChoices.firstOrNull()?.let { engine.selectBlessing(it) }
                }
                GamePhase.CHEST_REWARD -> {
                    engine.dismissChestReward()
                }
                else -> return@repeat
            }
        }
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, callbackCount)
        assertTrue(lastSucceeded)

        // Music invariant remains hard-disabled
        assertFalse(sound.isMusicEnabled)
        // Legacy enemy pool still works in normal endless mode
        engine.startEndlessRun()
        assertEquals(GameMode.ENDLESS, engine.gameMode)
        assertFalse(engine.masteryTrialController.isActive)
        val enemy = engine.enemyPool.obtain()
        assertTrue(enemy != null)
        enemy?.init(1, EnemyType.KARABURA, 50f, 50f, 1f)
        assertTrue(enemy?.active == true)
        sound.release()
    }

    @Test
    fun extremeModifierStacking_remainsWithinSafePermanentCaps() {
        val state = MetaProgressionState(
            unlockedRelicIds = RelicId.entries.toSet(),
            equippedRelicIds = RelicId.entries.take(3),
        )
        val mods = PermanentModifiers()
        MetaProgressionEngine.computeModifiers(state, mods)
        assertTrue(mods.globalDamageBonusPct <= PermanentCaps.MAX_COMBINED_PERM_DMG_PCT + 0.001f)
        assertTrue(mods.maxHpBonusPct <= PermanentCaps.MAX_COMBINED_PERM_HP_PCT + 0.001f)
        assertTrue(mods.flatArmor <= PermanentCaps.MAX_COMBINED_PERM_ARMOR + 0.001f)
        assertTrue(mods.moveSpeedBonusPct <= PermanentCaps.MAX_COMBINED_PERM_SPEED_PCT + 0.001f)
        assertTrue(mods.critChanceBonusPct <= PermanentCaps.MAX_COMBINED_PERM_CRIT_PCT + 0.001f)
    }

    @Test
    fun saveMigration_preservesLegacyTokenAndRecoversFromCorruptPrefs() {
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(SaveRepository.KEY_LAST_MASTERY_RUN_TOKEN, "legacy_run_token_123")
            .putString(SaveRepository.KEY_SELECTED_LEGENDARY_MODS, "INVALID=BOGUS,WARRIOR=EARTHQUAKE")
            .putString(SaveRepository.KEY_COMPLETED_MASTERY_TRIALS, "WARRIOR_IRON_WALL,BOGUS_TRIAL")
            .putString(SaveRepository.KEY_MASTERY_TRIAL_BEST_TIMES, "BAD_ENTRY,WARRIOR_IRON_WALL_STANDARD=notanint")
            .commit()

        val loaded = SaveRepository(context).loadRecord()
        assertTrue(loaded.processedClassTokens.contains("legacy_run_token_123"))
        assertEquals(LegendarySkillModId.EARTHQUAKE, loaded.selectedLegendaryMods[HeroClassId.WARRIOR])
        assertTrue(loaded.completedMasteryTrialIds.contains("WARRIOR_IRON_WALL"))
        // Legacy music preference default remains true (while runtime SoundEngine stays disabled)
        assertTrue(loaded.musicEnabled)
        assertFalse(SoundEngine(initialEnabled = true, initialMusicEnabled = false).isMusicEnabled)
    }
}
