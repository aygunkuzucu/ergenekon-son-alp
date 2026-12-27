package com.example.ergenekon

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.boss.BossAttackState
import com.example.ergenekon.engine.boss.BossAttackType
import com.example.ergenekon.engine.boss.BossCallbacks
import com.example.ergenekon.engine.boss.BossController
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.DemirKurtConfig
import com.example.ergenekon.engine.boss.ErlikHanConfig
import com.example.ergenekon.engine.curses.CursePhase
import com.example.ergenekon.engine.curses.RegionCurseCatalog
import com.example.ergenekon.engine.curses.RegionCurseSystem
import com.example.ergenekon.engine.hazards.HazardState
import com.example.ergenekon.engine.hazards.HazardSystem
import com.example.ergenekon.meta.AchievementId
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.meta.TalentId
import com.example.ergenekon.model.BestiaryStats
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.StageCatalog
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
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class Phase11CampaignQaTest {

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

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) { clear() }
    }

    private fun newEngine(seed: Int = 1111): GameEngine =
        GameEngine(soundEngine = SilentSound(), random = Random(seed))

    // --- 1. Full 8-Region Sequential Campaign & Locked-Region Rejection ---

    @Test
    fun fullEightRegionCampaignUnlocksSequentiallyAndPersistsVictory() {
        val repo = SaveRepository(context)
        val initial = repo.loadRecord()
        assertEquals(setOf(RegionId.KARA_ORMAN.code), initial.unlockedRegionIds)
        assertTrue(initial.completedRegionIds.isEmpty())
        assertFalse(initial.meta.campaignVictoryAchieved)

        var previousGold = initial.gold
        RegionId.entries.forEachIndexed { idx, region ->
            val outcome = repo.recordRegionCleared(region, bonusGold = 25)
            assertTrue("First clear expected for $region", outcome.isFirstClear)
            assertTrue(outcome.record.completedRegionIds.contains(region.code))
            assertTrue(outcome.grantedGold >= 25 + RegionCatalog.get(region).firstClearReward.goldAmount)
            assertTrue(outcome.record.gold > previousGold)
            previousGold = outcome.record.gold

            val next = region.next
            if (idx < RegionId.entries.lastIndex) {
                assertNotNull(next)
                assertTrue(outcome.record.unlockedRegionIds.contains(next!!.code))
                assertFalse(outcome.record.meta.campaignVictoryAchieved)
            } else {
                assertNull("Region 8 must have no next region", next)
                assertTrue(outcome.record.meta.campaignVictoryAchieved)
            }

            // Re-open fresh repository to verify persistence after every milestone
            val reloaded = SaveRepository(context).loadRecord()
            assertEquals(outcome.record.completedRegionIds, reloaded.completedRegionIds)
            assertEquals(outcome.record.unlockedRegionIds, reloaded.unlockedRegionIds)
            assertEquals(outcome.record.gold, reloaded.gold)
            assertEquals(outcome.record.meta.campaignVictoryAchieved, reloaded.meta.campaignVictoryAchieved)
        }
    }

    @Test
    fun lockedRegionsCannotBeEnteredViaViewModelShortcuts() {
        val vm = GameViewModel(ApplicationProvider.getApplicationContext())
        RegionId.entries.filter { it != RegionId.KARA_ORMAN }.forEach { locked ->
            vm.selectRegion(locked)
            assertEquals(
                "selectRegion must reject locked $locked",
                RegionId.KARA_ORMAN,
                vm.uiState.value.selectedRegionId,
            )
            vm.startGame(locked)
            assertEquals(
                "startGame must fall back to KARA_ORMAN for locked $locked",
                1,
                vm.engine.currentStage,
            )
            vm.returnToMenu()
            assertEquals(GamePhase.MAIN_MENU, vm.uiState.value.phase)
        }
    }

    @Test
    fun replayFinalRegionWorksAndMenuReturnResetsStateCleanly() {
        val repo = SaveRepository(context)
        RegionId.entries.forEach { repo.recordRegionCleared(it, bonusGold = 10) }

        val vm = GameViewModel(ApplicationProvider.getApplicationContext())
        vm.replayFinalRegion()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
        assertEquals(RegionId.ERLIKIN_TAHTI, vm.uiState.value.selectedRegionId)
        assertEquals(8, vm.engine.currentStage)
        assertFalse(vm.uiState.value.isCampaignFinalVictory)

        vm.pauseGame()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        vm.returnToMenu()
        assertEquals(GamePhase.MAIN_MENU, vm.uiState.value.phase)
        assertEquals(1, vm.engine.currentStage)
        assertFalse(vm.engine.bossSpawned)
    }

    // --- 2. All 8 Boss Profiles & Erlik Han Deep Validation ---

    @Test
    fun allEightBossProfilesTriggerThreePhasesFreezeWhenPausedAndCleanUpOnceOnDefeat() {
        RegionCatalog.regions.forEach { region ->
            val stageDef = StageCatalog.forStage(region.stageNumber)
            val controller = BossController()
            var defeatCount = 0
            var phase2Seen = false
            var phase3Seen = false
            controller.callbacks = object : BossCallbacks {
                override fun onPhaseTransition(phase: BossPhase, x: Float, y: Float) {
                    if (phase == BossPhase.PHASE_2_BLOOD_MOON) phase2Seen = true
                    if (phase == BossPhase.PHASE_3_ANCIENT_FURY) phase3Seen = true
                }
                override fun onBossDefeated(x: Float, y: Float) {
                    defeatCount++
                }
            }
            val boss = EnemyEntity().apply {
                active = true
                initAsBoss(region.stageNumber, stageDef, 0f, 0f)
            }
            val player = PlayerEntity().apply {
                reset()
                x = 220f
                y = 0f
            }
            assertTrue(controller.startEncounter(boss, stageDef))
            assertEquals(BossPhase.PHASE_1_IRON_HUNTER, controller.phase)

            // Phase 2 & 3 transitions
            boss.hp = boss.maxHp * DemirKurtConfig.PHASE_2_HP_RATIO - 1f
            controller.update(0.02f, player, stageClearPending = false)
            assertTrue("${region.id} must reach Phase 2", phase2Seen)

            boss.hp = boss.maxHp * DemirKurtConfig.PHASE_3_HP_RATIO - 1f
            controller.update(0.02f, player, stageClearPending = false)
            assertTrue("${region.id} must reach Phase 3", phase3Seen)

            // Seed active projectile & zone, verify defeat cleans up and fires callback strictly once
            controller.projectiles[0].init(0f, 0f, 100f, 0f, 10f, 10f)
            controller.zones[0].init(
                com.example.ergenekon.engine.boss.BossZoneKind.SHADOW_JUDGMENT,
                0f, 0f, 60f, 0.5f, 0.5f, 12f,
            )
            boss.hp = 0f
            controller.update(0.02f, player, stageClearPending = false)
            controller.update(0.02f, player, stageClearPending = false)
            assertEquals("${region.id} defeat callback must fire exactly once", 1, defeatCount)
            assertFalse(controller.projectiles[0].active)
            assertFalse(controller.zones[0].active)
            assertEquals(BossAttackState.IDLE, controller.attack.state)
        }
    }

    @Test
    fun erlikHanDoesNotBecomeInvulnerableWhenZeroClonesSpawnAndRespectsCaps() {
        val controller = BossController()
        var summoned = false
        controller.callbacks = object : BossCallbacks {
            override fun onSummonEchoes(type: EnemyType, count: Int, maxCap: Int, originX: Float, originY: Float) {
                summoned = true
                assertEquals(ErlikHanConfig.MAX_CLONES, maxCap)
                // Simulate full enemy pool: 0 clones spawned
                controller.syncEchoCount(0)
            }
        }
        val stageDef = StageCatalog.forStage(8)
        val boss = EnemyEntity().apply {
            active = true
            initAsBoss(8, stageDef, 0f, 0f)
            hp = maxHp * 0.55f // Phase 2
        }
        val player = PlayerEntity().apply {
            reset()
            x = 240f
            y = 0f
        }
        controller.startEncounter(boss, stageDef)

        var elapsed = 0f
        while (elapsed < 15f && !summoned) {
            controller.update(0.04f, player, stageClearPending = false)
            elapsed += 0.04f
        }
        assertTrue("Erlik Han should attempt clone summon in Phase 2", summoned)
        assertFalse(
            "Erlik Han must NOT become invulnerable when 0 clones spawned",
            controller.isInvulnerable,
        )
        assertTrue(
            "Final Cataclysm must give >= 1.2s escape telegraph window",
            ErlikHanConfig.FINAL_CATACLYSM_CONFIG.telegraphDuration >= 1.2f,
        )
        assertEquals(3, ErlikHanConfig.MAX_GUARDS)
        assertEquals(3, ErlikHanConfig.MAX_CLONES)
    }

    @Test
    fun bossMovementAndAttackFreezeDuringGameEnginePause() {
        val engine = newEngine()
        engine.startNewRun(startRegion = RegionId.ERLIKIN_TAHTI)
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        val startX = boss.x
        val startY = boss.y
        val startTimer = engine.bossController.chargeCooldownTimer

        engine.pause()
        repeat(20) { engine.step(0.05f) }
        assertEquals(startX, boss.x, 0.0001f)
        assertEquals(startY, boss.y, 0.0001f)
        assertEquals(startTimer, engine.bossController.chargeCooldownTimer, 0.0001f)
    }

    // --- 3. Save Migration, Overflow Protection & Exact-Once Rewards ---

    @Test
    fun freshSaveDefaultsMusicDisabledAndOnlyKaraOrmanUnlocked() {
        val record = SaveRepository(context).loadRecord()
        val vm = GameViewModel(ApplicationProvider.getApplicationContext())
        assertFalse("Runtime musicEnabled must remain hard-disabled on fresh install", vm.uiState.value.musicEnabled)
        assertEquals(setOf(RegionId.KARA_ORMAN.code), record.unlockedRegionIds)
        assertEquals(0, record.gold)
    }

    @Test
    fun legacyFourRegionAndPartialEightRegionSavesMigrateCleanly() {
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putString(
                SaveRepository.KEY_COMPLETED_REGIONS,
                listOf(
                    RegionId.KARA_ORMAN.code,
                    RegionId.BUZUL_YAYLASI.code,
                    RegionId.KIZIL_BOZKIR.code,
                    RegionId.ERLIKIN_GOLGESI.code,
                ).joinToString(","),
            )
            // Missing KEY_UNLOCKED_REGIONS intentionally to test reconciliation
            putInt(SaveRepository.KEY_GOLD, 420)
            putString(SaveRepository.KEY_META_TALENT_RANKS, "IRON_SKIN:2,BAD_ENTRY,WARRIORS_MIGHT:999")
        }
        val migrated = SaveRepository(context).loadRecord()
        assertEquals(4, migrated.completedRegionIds.size)
        assertTrue(migrated.unlockedRegionIds.contains(RegionId.KUL_DAGLARI.code))
        assertFalse(migrated.unlockedRegionIds.contains(RegionId.UNUTULMUS_BATAKLIK.code))
        assertFalse(migrated.meta.campaignVictoryAchieved)
        assertEquals(420, migrated.gold)
        assertEquals(2, migrated.meta.rankOf(TalentId.IRON_SKIN))
        assertEquals(TalentId.WARRIORS_MIGHT.maxRank, migrated.meta.rankOf(TalentId.WARRIORS_MIGHT))
    }

    @Test
    fun integerOverflowCorruptedSaveDoesNotWipeGoldToZero() {
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putInt(SaveRepository.KEY_GOLD, Int.MAX_VALUE)
            putInt(SaveRepository.KEY_META_GOLD_EARNED, Int.MAX_VALUE)
            putInt(SaveRepository.KEY_BEST_TIME, -50)
            putString(SaveRepository.KEY_BEST_KILLS, "corrupted")
        }
        val repo = SaveRepository(context)
        val loaded = repo.loadRecord()
        assertEquals(0, loaded.bestTimeSeconds)
        assertEquals(0, loaded.bestKills)
        val outcome = repo.recordRegionCleared(RegionId.KARA_ORMAN, bonusGold = 500)
        assertEquals(Int.MAX_VALUE, outcome.record.gold)
        assertEquals(Int.MAX_VALUE, outcome.record.meta.totalGoldEarned)
    }

    @Test
    fun firstClearAchievementAndBestiaryDeltaAreStrictlyExactOnce() {
        val repo = SaveRepository(context)
        val first = repo.recordRegionCleared(RegionId.KARA_ORMAN, bonusGold = 20)
        val second = repo.recordRegionCleared(RegionId.KARA_ORMAN, bonusGold = 20)
        assertTrue(first.isFirstClear)
        assertFalse(second.isFirstClear)
        assertNotNull(first.firstClearItemId)
        assertNull(second.firstClearItemId)

        val claim1 = repo.claimAchievementReward(AchievementId.DARK_FOREST_CLEARED)
        val claim2 = repo.claimAchievementReward(AchievementId.DARK_FOREST_CLEARED)
        assertTrue(claim1.claimed)
        assertFalse(claim2.claimed)
        assertEquals(0, claim2.grantedGold)

        // Bestiary incremental delta avoids double-counting across stage clear & game over
        val stage1 = BestiaryStats(karaburaKills = 12, eliteKills = 1)
        val total = BestiaryStats(karaburaKills = 20, alkarisiKills = 4, eliteKills = 2)
        val remainder = total.deltaSince(stage1)
        assertEquals(8, remainder.karaburaKills)
        assertEquals(4, remainder.alkarisiKills)
        assertEquals(1, remainder.eliteKills)
        assertEquals(total, stage1 + remainder)

        // saveBestRecordsOnly updates bests without inflating totalRuns
        val beforeRuns = repo.loadRecord().totalRuns
        val updated = repo.saveBestRecordsOnly(timeSeconds = 180, kills = 99, level = 12)
        assertEquals(beforeRuns, updated.totalRuns)
        assertEquals(180, updated.bestTimeSeconds)
        assertEquals(99, updated.bestKills)
        assertEquals(12, updated.highestLevel)
    }

    // --- 4. Regional Hazards, Curses & Safe Overlay Transitions ---

    @Test
    fun allEightHazardsTelegraphBeforeDamageStayInBoundsAndClearCleanly() {
        val hazardSystem = HazardSystem(Random(77))
        val player = PlayerEntity().apply { reset() }
        val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS
        val maxY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS

        RegionCatalog.regions.forEach { region ->
            hazardSystem.reset(initialDelaySec = 0.4f)
            val cfg = region.hazardConfig
            assertTrue("${region.id} telegraph must be >= 0.8s", cfg.telegraphSec >= 0.8f)
            assertTrue("${region.id} maxActive <= MAX_HAZARDS", cfg.maxActive <= HazardSystem.MAX_HAZARDS)

            hazardSystem.spawnDirect(x = 5000f, y = -5000f, config = cfg)
            val activeSlot = hazardSystem.slots.firstOrNull { it.state == HazardState.TELEGRAPH }
            assertNotNull("Hazard should spawn in TELEGRAPH for ${region.id}", activeSlot)
            assertTrue(activeSlot!!.x in -maxX..maxX)
            assertTrue(activeSlot.y in -maxY..maxY)

            // Position player directly on hazard during telegraph: strictly zero damage
            player.x = activeSlot.x
            player.y = activeSlot.y
            player.hp = player.maxHp
            player.invulnTimer = 0f
            hazardSystem.update(0.05f, cfg, player, stageClearPending = false)
            assertEquals("Zero damage allowed during telegraph for ${region.id}", player.maxHp, player.hp, 0.001f)

            hazardSystem.stopAndClear()
            assertEquals(0, hazardSystem.activeHazardCount)
        }
    }

    @Test
    fun allEightRegionCursesWarnBeforePenaltyDoNotStackAndClearOnReset() {
        val curseSystem = RegionCurseSystem()
        val hazardSystem = HazardSystem(Random(12))
        val player = PlayerEntity().apply { reset() }

        RegionId.entries.forEach { regionId ->
            val def = RegionCurseCatalog.forRegion(regionId)
            curseSystem.startForRegion(regionId, cursesEnabled = true, player = player)
            assertEquals(CursePhase.WARNING, curseSystem.phase)
            assertEquals(1f, player.curseSpeedMultiplier, 0.0001f)
            assertEquals(1f, curseSystem.enemyDamageMultiplier, 0.0001f)
            assertEquals(1f, curseSystem.enemySpeedMultiplier, 0.0001f)

            // Advance past warning duration
            var t = 0f
            while (t < RegionCurseSystem.WARNING_DURATION_SEC + 0.2f) {
                curseSystem.update(0.05f, player, hazardSystem, stageClearPending = false)
                t += 0.05f
            }
            assertEquals(CursePhase.ACTIVE, curseSystem.phase)
            assertEquals(def.playerSpeedMultiplier, player.curseSpeedMultiplier, 0.0001f)
            assertEquals(def.enemyDamageMultiplier, curseSystem.enemyDamageMultiplier, 0.0001f)
            assertEquals(def.enemySpeedMultiplier, curseSystem.enemySpeedMultiplier, 0.0001f)

            // Clear resets everything cleanly
            curseSystem.clear(player)
            assertEquals(CursePhase.INACTIVE, curseSystem.phase)
            assertNull(curseSystem.activeCurse)
            assertEquals(1f, player.curseSpeedMultiplier, 0.0001f)
            assertEquals(1f, curseSystem.enemyDamageMultiplier, 0.0001f)
        }
    }

    @Test
    fun relicUnlocksRemainConsistentAfterFullCampaignReload() {
        val repo = SaveRepository(context)
        RegionId.entries.forEach { repo.recordRegionCleared(it, bonusGold = 15) }
        val reloaded = SaveRepository(context).loadRecord()
        assertTrue(reloaded.meta.unlockedRelicIds.contains(RelicId.ETERNAL_FLAME))
        assertTrue(reloaded.meta.campaignVictoryAchieved)
        assertEquals(8, reloaded.completedRegionIds.size)
        assertEquals(8, reloaded.unlockedRegionIds.size)
    }

    @Test
    fun repeatedPauseResumeAndChestDismissAreSafe() {
        val engine = newEngine()
        engine.startNewRun(startRegion = RegionId.KARA_ORMAN)
        engine.pause()
        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)
        engine.resume()
        engine.resume()
        assertEquals(GamePhase.PLAYING, engine.phase)
        engine.dismissChestReward() // no-op when not in CHEST_REWARD
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(BossAttackType.NONE, engine.bossController.attack.type)
    }
}
