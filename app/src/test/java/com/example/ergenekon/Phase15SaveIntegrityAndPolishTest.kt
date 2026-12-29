package com.example.ergenekon

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.MasteryObjectiveType
import com.example.ergenekon.engine.classes.MasteryTrialCatalog
import com.example.ergenekon.engine.classes.MasteryTrialController
import com.example.ergenekon.engine.classes.MasteryTrialId
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.meta.PermanentModifiers
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.model.AppLanguage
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
class Phase15SaveIntegrityAndPolishTest {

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
    fun masteryBestTimes_persistAll16TrialsAcrossAll3DifficultiesAfterReload() {
        var timeSec = 12
        val expectedTimes = LinkedHashMap<String, Int>()
        for (trialId in MasteryTrialId.entries) {
            for (difficulty in TrialDifficulty.entries) {
                val outcome = repo.recordMasteryTrialCompleted(
                    trialId = trialId,
                    difficulty = difficulty,
                    timeSeconds = timeSec,
                    runToken = "p15_all_${trialId.name}_${difficulty.name}",
                )
                assertTrue(outcome.wasFirstClear)
                expectedTimes[trialId.rewardKey(difficulty)] = timeSec
                timeSec++
            }
        }
        assertEquals(48, expectedTimes.size)

        // Simulate fresh process restart / repository recreation
        val reloaded = SaveRepository(context).loadRecord()
        assertEquals(expectedTimes, reloaded.masteryTrialBestTimes)
        for ((key, expected) in expectedTimes) {
            assertEquals("Mismatch for $key", expected, reloaded.masteryTrialBestTimes[key])
        }
        assertEquals(4, HeroClassId.entries.count { reloaded.meta.unlockedRelicIds.contains(MasteryTrialId.relicForClass(it)) })
    }

    @Test
    fun saveSanitization_rejectsCorruptLegacyAndMasteryEntries() {
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(
                SaveRepository.KEY_TRIAL_BEST_TIMES,
                "DEMIR_IRADE:STANDARD=44,BAD_TRIAL:STANDARD=10,DEMIR_IRADE:BAD_DIFF=10,DEMIR_IRADE:STANDARD_X=12,KURT_AVI:VETERAN=-5,RUHUN_SINAVI:MYTHIC=9999999999999,malformed,WARRIOR_IRON_WALL_STANDARD=33,demir_irade:standard=19",
            )
            .putString(
                SaveRepository.KEY_TRIAL_BEST_KILLS,
                "KURT_AVI:MYTHIC=120,UNKNOWN:STANDARD=50,FIRTINA_SINAVI:STANDARD=-1,FIRTINA_SINAVI:STANDARD=999999999999",
            )
            .putString(
                SaveRepository.KEY_CLAIMED_TRIAL_REWARDS,
                "DEMIR_IRADE:STANDARD,BAD_TRIAL:STANDARD,DEMIR_IRADE:NOPE,WARRIOR_IRON_WALL_STANDARD,demir_irade:standard",
            )
            .putString(
                SaveRepository.KEY_MASTERY_TRIAL_BEST_TIMES,
                "WARRIOR_IRON_WALL_STANDARD=31,ARCHER_EAGLE_EYE_MYTHIC=48,SHAMAN_SOUL_KEEPER_VETERAN=0,WARRIOR_FAKE_STANDARD=11,WARRIOR_IRON_WALL_IMPOSSIBLE=15,WARRIOR_IRON_WALL=22,DEMIR_IRADE:STANDARD=25,BERSERKER_RED_STORM_STANDARD=-7,BERSERKER_RED_STORM_VETERAN=9999999999999,warrior_iron_wall_standard=9,malformed=abc,ARCHER_PERFECT_HUNT_STANDARD=notanint",
            )
            .putString(
                SaveRepository.KEY_COMPLETED_MASTERY_TRIALS,
                "WARRIOR_IRON_WALL,WARRIOR_IRON_WALL_STANDARD,WARRIOR_FAKE,WARRIOR_IRON_WALL_BAD,warrior_iron_wall,SHAMAN_SOUL_KEEPER_VETERAN,DEMIR_IRADE:STANDARD,   ",
            )
            .putString(
                SaveRepository.KEY_CLAIMED_MASTERY_REWARDS,
                "WARRIOR_IRON_WALL_STANDARD,WARRIOR_IRON_WALL,WARRIOR_FAKE_STANDARD,WARRIOR_IRON_WALL_BAD,warrior_iron_wall_standard,DEMIR_IRADE:STANDARD",
            )
            .commit()

        val loaded = SaveRepository(context).loadRecord()

        // Legacy Phase 12 records preserved & sanitized
        assertEquals(mapOf("DEMIR_IRADE:STANDARD" to 44), loaded.trialBestTimes)
        assertEquals(mapOf("KURT_AVI:MYTHIC" to 120), loaded.trialBestKills)
        assertEquals(setOf("DEMIR_IRADE:STANDARD"), loaded.claimedTrialRewardIds)

        // Phase 14 mastery records preserved & sanitized
        assertEquals(
            mapOf(
                "WARRIOR_IRON_WALL_STANDARD" to 31,
                "ARCHER_EAGLE_EYE_MYTHIC" to 48,
                "SHAMAN_SOUL_KEEPER_VETERAN" to 0,
            ),
            loaded.masteryTrialBestTimes,
        )
        assertEquals(
            setOf("WARRIOR_IRON_WALL", "WARRIOR_IRON_WALL_STANDARD", "SHAMAN_SOUL_KEEPER_VETERAN"),
            loaded.completedMasteryTrialIds,
        )
        assertEquals(setOf("WARRIOR_IRON_WALL_STANDARD"), loaded.claimedMasteryRewardIds)
    }

    @Test
    fun mixedValidAndCorruptMasteryCompletions_neverUnlockClassRelicUntil4Valid() {
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(
                SaveRepository.KEY_COMPLETED_MASTERY_TRIALS,
                "WARRIOR_IRON_WALL,WARRIOR_SHIELD_BREAKER,WARRIOR_LAST_GUARDIAN,WARRIOR_FAKE_FOURTH,WARRIOR_UNBREAKABLE_BAD",
            )
            .commit()

        val loaded = SaveRepository(context).loadRecord()
        assertFalse(loaded.meta.unlockedRelicIds.contains(RelicId.TENGRIS_IRON_HEART))

        // Completing the real 4th trial unlocks TENGRIS_IRON_HEART exactly once
        val unlock = repo.let { SaveRepository(context) }.recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_UNBREAKABLE,
            difficulty = TrialDifficulty.STANDARD,
            timeSeconds = 52,
            runToken = "unlock_4th_valid",
        )
        assertEquals(RelicId.TENGRIS_IRON_HEART, unlock.unlockedClassRelicId)
        assertTrue(unlock.record.meta.unlockedRelicIds.contains(RelicId.TENGRIS_IRON_HEART))

        // Replaying with a new token grants no extra relic unlock and no duplicate gold
        val replay = SaveRepository(context).recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_UNBREAKABLE,
            difficulty = TrialDifficulty.STANDARD,
            timeSeconds = 40,
            runToken = "unlock_4th_replay_new_token",
        )
        assertNull(replay.unlockedClassRelicId)
        assertEquals(0, replay.grantedGold)
        assertEquals(40, replay.record.masteryTrialBestTimes["WARRIOR_UNBREAKABLE_STANDARD"])
    }

    @Test
    fun exactOnceRewards_prevBestZeroReplaced_andIndependentXpVsRewardTokens() {
        val def = MasteryTrialCatalog.get(MasteryTrialId.WARRIOR_IRON_WALL)

        // First clear with 0s (edge case)
        val first = repo.recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_IRON_WALL,
            difficulty = TrialDifficulty.STANDARD,
            timeSeconds = 0,
            runToken = "run1_mt_save",
        )
        assertTrue(first.wasFirstClear)
        assertEquals(def.goldRewardFor(TrialDifficulty.STANDARD), first.grantedGold)
        assertEquals(0, first.record.masteryTrialBestTimes["WARRIOR_IRON_WALL_STANDARD"])

        // Replay with a real time 29s replaces 0 without granting gold again
        val improvedFromZero = repo.recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_IRON_WALL,
            difficulty = TrialDifficulty.STANDARD,
            timeSeconds = 29,
            runToken = "run2_mt_save",
        )
        assertFalse(improvedFromZero.wasFirstClear)
        assertEquals(0, improvedFromZero.grantedGold)
        assertEquals(29, improvedFromZero.record.masteryTrialBestTimes["WARRIOR_IRON_WALL_STANDARD"])

        // Faster time 21s replaces 29s without granting gold again
        val faster = repo.recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_IRON_WALL,
            difficulty = TrialDifficulty.STANDARD,
            timeSeconds = 21,
            runToken = "run3_mt_save",
        )
        assertEquals(0, faster.grantedGold)
        assertEquals(21, faster.record.masteryTrialBestTimes["WARRIOR_IRON_WALL_STANDARD"])

        // Slower time 40s does not overwrite 21s
        val slower = repo.recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_IRON_WALL,
            difficulty = TrialDifficulty.STANDARD,
            timeSeconds = 40,
            runToken = "run4_mt_save",
        )
        assertEquals(0, slower.grantedGold)
        assertEquals(21, slower.record.masteryTrialBestTimes["WARRIOR_IRON_WALL_STANDARD"])

        // Distinct difficulty tier (VETERAN) grants its own reward once
        val vet = repo.recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_IRON_WALL,
            difficulty = TrialDifficulty.VETERAN,
            timeSeconds = 35,
            runToken = "run5_mt_save",
        )
        assertTrue(vet.wasFirstClear)
        assertEquals(def.goldRewardFor(TrialDifficulty.VETERAN), vet.grantedGold)
        assertEquals(35, vet.record.masteryTrialBestTimes["WARRIOR_IRON_WALL_VETERAN"])

        // Replayed save token produces zero mutations
        val goldBeforeDup = vet.record.gold
        val dup = repo.recordMasteryTrialCompleted(
            trialId = MasteryTrialId.WARRIOR_IRON_WALL,
            difficulty = TrialDifficulty.MYTHIC,
            timeSeconds = 10,
            runToken = "run5_mt_save",
        )
        assertTrue(dup.duplicatePrevented)
        assertEquals(0, dup.grantedGold)
        assertEquals(goldBeforeDup, dup.record.gold)
        assertNull(dup.record.masteryTrialBestTimes["WARRIOR_IRON_WALL_MYTHIC"])

        // Independent XP token using same base run succeeds
        val xpOutcome = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "run5_mt_xp",
            timeSeconds = 35,
            kills = 12,
            wave = 2,
            stageCleared = 0,
            elitesKilled = 1,
            bossesDefeated = 0,
            regionsCleared = 0,
            isVictory = false,
            trialCleared = false,
            endlessWaveReached = 0,
            totalRunKills = 12,
        )
        assertFalse(xpOutcome.duplicatePrevented)
        assertTrue(xpOutcome.masteryXpGranted > 0)

        // Fresh repo instance retains exact gold, best times, rewards, and tokens
        val reloaded = SaveRepository(context).loadRecord()
        assertEquals(goldBeforeDup, reloaded.gold)
        assertEquals(21, reloaded.masteryTrialBestTimes["WARRIOR_IRON_WALL_STANDARD"])
        assertEquals(35, reloaded.masteryTrialBestTimes["WARRIOR_IRON_WALL_VETERAN"])
        assertTrue(reloaded.processedClassTokens.contains("run5_mt_save"))
        assertTrue(reloaded.processedClassTokens.contains("run5_mt_xp"))
    }

    @Test
    fun tokenLedger_bounded256Retention_eviction_andLegacyPhase13Migration() {
        // Legacy Phase 13 single token migration when Phase 14 ledger is empty
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(SaveRepository.KEY_LAST_MASTERY_RUN_TOKEN, "legacy_p13_token_01")
            .remove(SaveRepository.KEY_PROCESSED_CLASS_TOKENS)
            .commit()

        val migratedRepo = SaveRepository(context)
        val migrated = migratedRepo.loadRecord()
        assertTrue(migrated.processedClassTokens.contains("legacy_p13_token_01"))

        val rejectedLegacy = migratedRepo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "legacy_p13_token_01",
            timeSeconds = 20, kills = 5, wave = 1, stageCleared = 0,
            elitesKilled = 0, bossesDefeated = 0, regionsCleared = 0,
            isVictory = false, trialCleared = false, endlessWaveReached = 0, totalRunKills = 5,
        )
        assertTrue(rejectedLegacy.duplicatePrevented)

        // Fill beyond 256 tokens and confirm oldest evicted after reload
        for (i in 0 until SaveRepository.MAX_PROCESSED_CLASS_TOKENS) {
            migratedRepo.recordClassRunProgress(
                classId = HeroClassId.WARRIOR,
                runToken = "ledger_tok_$i",
                timeSeconds = 10, kills = 1, wave = 1, stageCleared = 0,
                elitesKilled = 0, bossesDefeated = 0, regionsCleared = 0,
                isVictory = false, trialCleared = false, endlessWaveReached = 0, totalRunKills = 1,
            )
        }
        val reloaded = SaveRepository(context).loadRecord()
        assertEquals(SaveRepository.MAX_PROCESSED_CLASS_TOKENS, reloaded.processedClassTokens.size)
        assertFalse(reloaded.processedClassTokens.contains("legacy_p13_token_01"))
        assertTrue(reloaded.processedClassTokens.contains("ledger_tok_${SaveRepository.MAX_PROCESSED_CLASS_TOKENS - 1}"))
        assertTrue(reloaded.processedClassTokens.contains("ledger_tok_0"))

        // Duplicate rejection persists across process recreation
        val postReloadDup = SaveRepository(context).recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "ledger_tok_0",
            timeSeconds = 999, kills = 999, wave = 99, stageCleared = 8,
            elitesKilled = 99, bossesDefeated = 9, regionsCleared = 8,
            isVictory = true, trialCleared = true, endlessWaveReached = 99, totalRunKills = 999,
        )
        assertTrue(postReloadDup.duplicatePrevented)
        assertEquals(0, postReloadDup.masteryXpGranted)

        // cachedRecord stays identical to freshly read prefs
        assertEquals(postReloadDup.record.processedClassTokens, SaveRepository(context).loadRecord().processedClassTokens)
    }

    @Test
    fun all16MasteryTrialObjectives_incrementCorrectlyAndFreezeAfterTerminalState() {
        val controller = MasteryTrialController()
        for (def in MasteryTrialCatalog.trials) {
            controller.start(def.id, TrialDifficulty.STANDARD)
            val target = def.targetFor(TrialDifficulty.STANDARD)
            when (def.objectiveType) {
                MasteryObjectiveType.SURVIVE_TIME,
                MasteryObjectiveType.HAZARD_SURVIVE_TIME -> {
                    controller.tick(target.toFloat() + 0.1f, false, 300f, 1f)
                }
                MasteryObjectiveType.DISTANT_SURVIVE -> {
                    controller.tick(2f, false, 149f, 1f)
                    assertEquals(0, controller.snapshot()!!.currentValue)
                    controller.tick(target.toFloat(), false, 150f, 1f)
                }
                MasteryObjectiveType.CIRCLE_ACTIVE_TIME -> {
                    controller.tick(2f, false, 300f, 1f)
                    assertEquals(0, controller.snapshot()!!.currentValue)
                    controller.tick(target.toFloat(), true, 300f, 1f)
                }
                MasteryObjectiveType.LOW_HP_SURVIVE_TIME -> {
                    controller.tick(2f, false, 300f, 0.46f)
                    assertEquals(0, controller.snapshot()!!.currentValue)
                    controller.tick(target.toFloat(), false, 300f, 0.45f)
                }
                MasteryObjectiveType.DEFEAT_ELITES -> {
                    controller.recordKills(target, target)
                }
                MasteryObjectiveType.DEFEAT_BOSS -> {
                    controller.recordBossDefeated()
                }
                MasteryObjectiveType.CONSECUTIVE_CRITS -> {
                    repeat(target) { controller.recordCritHit() }
                }
                MasteryObjectiveType.PIERCE_HITS -> {
                    repeat(target) { controller.recordPierceHit() }
                }
                MasteryObjectiveType.RESTORE_HEALTH -> {
                    controller.recordHealthRestored(target.toFloat())
                }
                MasteryObjectiveType.LOW_HP_DAMAGE -> {
                    controller.recordLowHpDamage(target.toFloat())
                }
            }
            assertTrue("Trial ${def.id} should be completed", controller.completed)
            val frozenElapsed = controller.elapsedSeconds
            val frozenVal = controller.snapshot()!!.currentValue
            // Extra mutations after completion MUST be frozen
            controller.tick(5f, true, 500f, 0.1f)
            controller.recordKills(10, 5)
            controller.recordCritHit()
            controller.recordPierceHit()
            controller.recordHealthRestored(50f)
            controller.recordLowHpDamage(500f)
            controller.markFailed()
            assertFalse(controller.failed)
            assertEquals(frozenElapsed, controller.elapsedSeconds, 0.0001f)
            assertEquals(frozenVal, controller.snapshot()!!.currentValue)
        }
    }

    @Test
    fun gameEngine_timeoutWinsOverRegen_andPauseFreezesMasteryTimer_andModeSwitchResets() {
        val engine = GameEngine(SoundEngine(initialEnabled = false, initialMusicEnabled = false), Random(42L))
        engine.setPermanentModifiers(PermanentModifiers().apply { regenPerSec = 50f })
        var masteryCallbacks = 0
        var lastSucceeded: Boolean? = null
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = { _ -> },
            onMasteryTrialComplete = { _, _, succeeded, _, _, _ ->
                masteryCallbacks++
                lastSucceeded = succeeded
            },
        )
        // Use SHAMAN_SPIRIT_WALKER without casting Spirit Circle so 120s timeout fires deterministically even with 50 HP/s regen
        engine.setHeroClass(HeroClassId.SHAMAN, legendaryMod = null)
        engine.startMasteryTrialRun(MasteryTrialId.SHAMAN_SPIRIT_WALKER, TrialDifficulty.STANDARD)
        val firstToken = engine.currentRunToken
        assertEquals(GameMode.MASTERY_TRIAL, engine.gameMode)

        // Pause strictly freezes mastery timer
        engine.pause()
        val elapsedPaused = engine.masteryTrialController.elapsedSeconds
        repeat(20) { engine.step(0.05f) }
        assertEquals(elapsedPaused, engine.masteryTrialController.elapsedSeconds, 0.0001f)

        // Resume and drive straight to timeout (120s limit for Spirit Walker)
        engine.resume()
        for (i in 0 until 4000) {
            if (engine.phase == GamePhase.GAME_OVER || engine.phase == GamePhase.STAGE_CLEAR) break
            if (engine.phase == GamePhase.LEVEL_UP) {
                engine.selectUpgrade(engine.pendingChoices.first())
                continue
            }
            if (engine.phase == GamePhase.BLESSING_SELECT) {
                engine.selectBlessing(engine.pendingBlessingChoices.first())
                continue
            }
            if (engine.phase == GamePhase.CHEST_REWARD) {
                engine.dismissChestReward()
                continue
            }
            engine.step(0.05f)
        }
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertTrue(engine.masteryTrialController.failed)
        assertFalse(engine.masteryTrialController.completed)
        assertEquals(1, masteryCallbacks)
        assertEquals(false, lastSucceeded)

        // Extra steps after game over must not fire duplicate callbacks
        repeat(5) { engine.step(0.05f) }
        assertEquals(1, masteryCallbacks)

        // Mode switch to Campaign clears mastery trial state and produces unique UUID token
        engine.startNewRun(startRegion = RegionId.KARA_ORMAN, enableCurses = false)
        assertEquals(GameMode.CAMPAIGN, engine.gameMode)
        assertFalse(engine.masteryTrialController.isActive)
        assertNotEquals(firstToken, engine.currentRunToken)

        // Verify completion wins cleanly over same-tick player death
        masteryCallbacks = 0
        lastSucceeded = null
        engine.setHeroClass(HeroClassId.WARRIOR, legendaryMod = null)
        engine.startMasteryTrialRun(MasteryTrialId.WARRIOR_IRON_WALL, TrialDifficulty.STANDARD)
        engine.masteryTrialController.tick(34.98f, false, 300f, 1f)
        engine.player.hp = 0f
        engine.step(0.05f)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertTrue(engine.masteryTrialController.completed)
        assertEquals(1, masteryCallbacks)
        assertEquals(true, lastSucceeded)
    }

    @Test
    fun gameEngine_shamanXpGemHealIsNotDoubleCounted_andLowHpDamageThresholdAligned() {
        val engine = GameEngine(SoundEngine(initialEnabled = false, initialMusicEnabled = false), Random(1L))
        engine.setHeroClass(HeroClassId.SHAMAN, legendaryMod = null)
        engine.startMasteryTrialRun(MasteryTrialId.SHAMAN_ANCESTRAL_HEALING, TrialDifficulty.STANDARD)
        engine.player.hp = engine.player.maxHp * 0.5f

        // Direct callback simulation mirrors ClassAbilityController.onXpGemCollected exact path
        engine.masteryTrialController.recordHealthRestored(10f)
        assertEquals(10, engine.masteryTrialController.snapshot()!!.currentValue)

        // Trigger a real XP gem heal via engine.classAbilityController (single-count check)
        val beforeVal = engine.masteryTrialController.progressFloat
        val hpBefore = engine.player.hp
        engine.experienceSystem.spawnGem(engine.gemPool, engine.player.x, engine.player.y, 10, 0f)
        engine.step(0.016f)
        val actualHealDelta = (engine.player.hp - hpBefore).coerceAtLeast(0f)
        val trackedDelta = engine.masteryTrialController.progressFloat - beforeVal
        if (actualHealDelta > 0f) {
            assertEquals("Heal delta must match tracked delta exactly (no double count)", actualHealDelta, trackedDelta, 0.25f)
        }

        // Verify localization completeness & objective units in EN and TR
        for (lang in AppLanguage.entries) {
            val strings = GameStrings.forLanguage(lang)
            assertTrue(strings.masteryTrialRewardClaimed.isNotBlank())
            assertTrue(strings.masteryTrialBestTimeSecFormat.format(25).isNotBlank())
            assertTrue(strings.masteryTrialActiveModFormat.format("Test").isNotBlank())
            assertTrue(strings.masteryTrialRemainingTimeFormat.format(30).isNotBlank())
            for (def in MasteryTrialCatalog.trials) {
                assertTrue(def.displayName(lang).isNotBlank())
                assertTrue(def.displayDesc(lang).isNotBlank())
                assertTrue(def.unitLabel(lang).isNotBlank())
                assertTrue(def.formatProgress(1, def.targetFor(TrialDifficulty.STANDARD), lang).contains(def.unitLabel(lang)))
            }
        }
        // Verify Berserker Blood Rage description matches 40% threshold
        val bloodRage = MasteryTrialCatalog.get(MasteryTrialId.BERSERKER_BLOOD_RAGE)
        assertTrue(bloodRage.descEn.contains("40%"))
        assertTrue(bloodRage.descTr.contains("40"))
        val lastBreath = MasteryTrialCatalog.get(MasteryTrialId.BERSERKER_LAST_BREATH)
        assertTrue(lastBreath.descEn.contains("45%"))
        assertTrue(lastBreath.descTr.contains("45"))
    }
}
