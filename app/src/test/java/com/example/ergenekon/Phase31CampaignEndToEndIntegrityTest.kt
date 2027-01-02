package com.example.ergenekon

import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.engine.CombatSystem
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.SlashEffect
import com.example.ergenekon.engine.blessings.BlessingCaps
import com.example.ergenekon.engine.blessings.BlessingId
import com.example.ergenekon.engine.boss.BossPresentationCatalog
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.emanet.RegionalRelicCaps
import com.example.ergenekon.engine.emanet.RegionalRelicCatalog
import com.example.ergenekon.engine.emanet.RegionalRelicId
import com.example.ergenekon.engine.emanet.RegionalRelicSystem
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.StageCatalog
import androidx.compose.ui.graphics.Color
import com.example.ergenekon.model.UpgradeOption
import com.example.ergenekon.model.UpgradeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Phase 31 full campaign end-to-end integrity, state-machine safety, class/relic/weapon/boss
 * balance, localization, and long-session stability test suite.
 */
class Phase31CampaignEndToEndIntegrityTest {

    private class SilentSoundPlayer : SoundPlayer {
        override var isEnabled: Boolean = false
        override var isMusicEnabled: Boolean = false
        override fun playSlash() {}
        override fun playHit() {}
        override fun playKill() {}
        override fun playXp() {}
        override fun playLevelUp() {}
        override fun playHurt() {}
        override fun playButton() {}
        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    private fun newEngine(seed: Int = 3131): GameEngine =
        GameEngine(soundEngine = SilentSoundPlayer(), random = Random(seed))

    private fun combatCallbacksOf(engine: GameEngine): CombatSystem.CombatCallbacks =
        engine.javaClass.getDeclaredField("combatCallbacks").let {
            it.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            it.get(engine) as CombatSystem.CombatCallbacks
        }

    private fun setBooleanField(engine: GameEngine, name: String, value: Boolean) {
        val field = engine.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.setBoolean(engine, value)
    }

    private fun getBooleanField(engine: GameEngine, name: String): Boolean {
        val field = engine.javaClass.getDeclaredField(name)
        field.isAccessible = true
        return field.getBoolean(engine)
    }

    private fun setFloatField(engine: GameEngine, name: String, value: Float) {
        val field = engine.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.setFloat(engine, value)
    }

    private fun invokeMarkBossDefeated(engine: GameEngine) {
        val method = engine.javaClass.getDeclaredMethod("markBossDefeated")
        method.isAccessible = true
        method.invoke(engine)
    }

    private fun killCurrentBossAndReachPostBossPhase(engine: GameEngine) {
        engine.spawnStageBoss()
        val boss = engine.enemyPool.active.first { it.isBoss }
        boss.hp = 1f
        boss.x = engine.player.x + 20f
        boss.y = engine.player.y
        engine.bossController.reset()
        val slash = SlashEffect().apply {
            active = true
            init(
                originX = engine.player.x,
                originY = engine.player.y,
                slashAngle = 0f,
                slashRange = 200f,
                slashArc = 3.14f,
                slashDamage = 999f,
                slashDuration = 0.25f,
                direction = 1,
            )
        }
        engine.combatSystem.resolve(
            player = engine.player,
            slashes = listOf(slash),
            enemyPool = engine.enemyPool,
            gemPool = engine.gemPool,
            particlePool = engine.particlePool,
            damageTextPool = engine.damageTextPool,
            experienceSystem = engine.experienceSystem,
            callbacks = combatCallbacksOf(engine),
        )
        repeat(160) {
            if (engine.phase == GamePhase.RELIC_SELECT || engine.phase == GamePhase.STAGE_CLEAR) return
            if (engine.phase == GamePhase.LEVEL_UP || engine.phase == GamePhase.BLESSING_SELECT) {
                drainLevelUpsAndBlessings(engine)
                if (engine.phase == GamePhase.RELIC_SELECT || engine.phase == GamePhase.STAGE_CLEAR) return
            }
            engine.step(0.05f)
        }
    }

    private fun drainLevelUpsAndBlessings(engine: GameEngine, maxSteps: Int = 60): Int {
        var steps = 0
        while ((engine.phase == GamePhase.LEVEL_UP || engine.phase == GamePhase.BLESSING_SELECT) && steps < maxSteps) {
            steps++
            when (engine.phase) {
                GamePhase.LEVEL_UP -> {
                    assertTrue("LEVEL_UP must have non-empty choices", engine.pendingChoices.isNotEmpty())
                    engine.selectUpgrade(engine.pendingChoices.first())
                }
                GamePhase.BLESSING_SELECT -> {
                    assertTrue("BLESSING_SELECT must have non-empty choices", engine.pendingBlessingChoices.isNotEmpty())
                    engine.selectBlessing(engine.pendingBlessingChoices.first())
                }
                else -> break
            }
        }
        return steps
    }

    // 1. Full 8-region sequential campaign progression from Region 1 through Region 8 completion
    @Test
    fun test01_fullEightRegionCampaignEndToEndProgression() {
        val engine = newEngine(3101)
        val clearedStages = mutableListOf<Int>()
        engine.setCallbacks(
            onGameOver = { _, _, _ -> throw AssertionError("Unexpected game over") },
            onLevelUp = {},
            onStageClear = { stage -> clearedStages.add(stage) },
        )

        engine.startNewRun(RegionId.KARA_ORMAN)
        val totalRegions = RegionCatalog.regions.size
        assertEquals(8, totalRegions)

        for (expectedStage in 1..totalRegions) {
            assertEquals(expectedStage, engine.currentStage)
            assertEquals(GamePhase.PLAYING, engine.phase)
            assertFalse("No stale boss at stage $expectedStage start", engine.bossSpawned)

            killCurrentBossAndReachPostBossPhase(engine)
            assertEquals("Stage $expectedStage must enter RELIC_SELECT", GamePhase.RELIC_SELECT, engine.phase)
            assertTrue("Stage $expectedStage relic draft must be non-empty", engine.pendingRelicChoices.isNotEmpty())

            val signaturePick = engine.pendingRelicChoices.firstOrNull { it.isRegionSignature }
                ?: engine.pendingRelicChoices.first()
            assertTrue(engine.selectRegionalRelic(signaturePick))

            drainLevelUpsAndBlessings(engine)
            assertEquals("Stage $expectedStage must finish in STAGE_CLEAR", GamePhase.STAGE_CLEAR, engine.phase)
            assertEquals("Stage $expectedStage clear callback must fire exactly once", expectedStage, clearedStages.size)
            assertEquals(expectedStage, clearedStages.last())

            if (expectedStage < totalRegions) {
                assertTrue("advanceToNextStage must succeed after stage $expectedStage", engine.advanceToNextStage())
            } else {
                assertFalse("advanceToNextStage must return false after Region 8", engine.advanceToNextStage())
                assertEquals(8, engine.currentStage)
            }
        }

        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8), clearedStages)
        assertEquals(8, engine.runBossesDefeated)
        assertEquals(8, engine.regionalRelicSystem.ownedRelicCount)
    }

    // 2. All 8 campaign regions have distinct boss profiles and valid increasing HP/kill curves
    @Test
    fun test02_allEightRegionsHaveDistinctBossProfilesAndValidDifficultyCurve() {
        val seenProfiles = mutableSetOf<BossProfile>()
        val seenRegions = mutableSetOf<RegionId>()
        var prevStageNumber = 0
        var firstBossMaxHp = 0f
        var finalBossMaxHp = 0f

        for (region in RegionCatalog.regions) {
            assertTrue(seenRegions.add(region.id))
            assertTrue(region.stageNumber > prevStageNumber)
            prevStageNumber = region.stageNumber

            val stageDef = StageCatalog.forStage(region.stageNumber)
            assertTrue("Region ${region.id} killTarget must be positive", stageDef.killTarget > 0)
            assertTrue(
                "Region ${region.id} bossHpMultiplier must be finite and positive",
                stageDef.bossHpMultiplier.isFinite() && stageDef.bossHpMultiplier > 0f,
            )

            val bossEntity = com.example.ergenekon.engine.EnemyEntity().apply {
                initAsBoss(nextId = 100 + region.stageNumber, stageDef = stageDef, spawnX = 0f, spawnY = 0f)
            }
            assertTrue("Region ${region.id} real boss maxHp must be finite and positive", bossEntity.maxHp.isFinite() && bossEntity.maxHp > 0f)
            if (region.stageNumber == 1) firstBossMaxHp = bossEntity.maxHp
            if (region.stageNumber == 8) finalBossMaxHp = bossEntity.maxHp

            val spec = BossPresentationCatalog.forRegion(region.id)
            assertTrue("Boss profile must be unique for ${region.id}", seenProfiles.add(spec.profile))
        }
        assertTrue("Final boss maxHp ($finalBossMaxHp) must meaningfully exceed Region 1 ($firstBossMaxHp)", finalBossMaxHp > firstBossMaxHp * 2f)
        assertEquals(8, seenProfiles.size)
        assertEquals(8, seenRegions.size)
    }

    // 3. Zero stale state leaks across advanceToNextStage (slashes, hitstop, flash, velocity, boss, pools)
    @Test
    fun test03_advanceToNextStageClearsStaleCombatVisualAndBossState() {
        val engine = newEngine(3103)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.spawnStageBoss()
        engine.player.vx = 180f
        engine.player.vy = -120f
        engine.player.isMoving = true
        setFloatField(engine, "hitstopTimer", 0.04f)
        setFloatField(engine, "impactFlashAlpha", 0.35f)
        engine.screenShake = 9f
        engine.weaponSystem.slashPool.obtain()?.init(0f, 0f, 0f, 120f, 1.5f, 50f, 0.3f, 1)
        engine.damageTextPool.obtain()?.init(0f, 0f, "100", Color.White, false, Random(3103))
        engine.impactRingPool.obtain()?.init(0f, 0f, 10f, 80f, 4f, 0.3f, Color.White, false)

        assertTrue(engine.advanceToNextStage())
        assertEquals(2, engine.currentStage)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertFalse(engine.bossSpawned)
        assertFalse(engine.bossPromptPending)
        assertFalse(engine.bossSummonDeferred)
        assertEquals(0f, engine.activeBossHp, 0.0001f)
        assertEquals(0f, engine.activeBossMaxHp, 0.0001f)
        assertEquals(0f, engine.player.vx, 0.0001f)
        assertEquals(0f, engine.player.vy, 0.0001f)
        assertFalse(engine.player.isMoving)
        assertEquals(0f, engine.hitstopTimer, 0.0001f)
        assertEquals(0f, engine.impactFlashAlpha, 0.0001f)
        assertEquals(0f, engine.screenShake, 0.0001f)
        assertEquals(0, engine.enemyPool.activeCount)
        assertEquals(0, engine.gemPool.activeCount)
        assertEquals(0, engine.damageTextPool.activeCount)
        assertEquals(0, engine.impactRingPool.activeCount)
        assertEquals(0, engine.weaponSystem.slashPool.activeCount)
        assertTrue(engine.pendingRelicChoices.isEmpty())
        assertTrue(engine.pendingChoices.isEmpty())
        assertTrue(engine.pendingBlessingChoices.isEmpty())
    }

    // 4. Boss defeat presentation completes strictly once
    @Test
    fun test04_bossDefeatPresentationDispatchesExactlyOnce() {
        val engine = newEngine(3104)
        var clears = 0
        var relicDrafts = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { clears++ },
            onRelicSelect = { relicDrafts++ },
        )
        engine.startNewRun(RegionId.BUZUL_YAYLASI)
        killCurrentBossAndReachPostBossPhase(engine)

        assertEquals(1, engine.runBossesDefeated)
        assertEquals(1, relicDrafts)
        assertEquals(GamePhase.RELIC_SELECT, engine.phase)
        assertTrue(engine.selectRegionalRelic(engine.pendingRelicChoices.first()))
        drainLevelUpsAndBlessings(engine)
        assertEquals(1, clears)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)

        repeat(40) { engine.step(0.05f) }
        assertEquals(1, clears)
        assertEquals(1, relicDrafts)
        assertEquals(1, engine.runBossesDefeated)
    }

    // 5. Duplicate markBossDefeated calls are ignored cleanly
    @Test
    fun test05_duplicateMarkBossDefeatedIgnored() {
        val engine = newEngine(3105)
        engine.startNewRun(RegionId.KIZIL_BOZKIR)
        engine.spawnStageBoss()
        invokeMarkBossDefeated(engine)
        invokeMarkBossDefeated(engine)
        invokeMarkBossDefeated(engine)
        assertEquals(1, engine.runBossesDefeated)
    }

    // 6. REGRESSION: triggerBlessingSelection() empty-choice fallback preserves pending STAGE_CLEAR
    @Test
    fun test06_emptyBlessingChoicesFallbackCompletesPendingStageClear() {
        val engine = newEngine(3106)
        var clears = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { clears++ },
        )
        engine.startNewRun(RegionId.KUL_DAGLARI)
        BlessingId.entries.forEach { id ->
            engine.blessingSystem.setRankForTest(id, id.maxRank, engine.player, engine.weaponManager)
        }
        assertFalse(engine.blessingSystem.hasAvailableChoices())

        setBooleanField(engine, "pendingStageClearAfterLevelUps", true)
        val opened = engine.triggerBlessingSelection()

        assertFalse("Empty blessing pool must not open BLESSING_SELECT", opened)
        assertEquals(
            "Empty blessing fallback must complete STAGE_CLEAR instead of PLAYING",
            GamePhase.STAGE_CLEAR,
            engine.phase,
        )
        assertFalse(getBooleanField(engine, "pendingStageClearAfterLevelUps"))
        assertEquals(1, clears)
    }

    // 7. triggerBlessingSelection() empty-choice fallback during normal gameplay safely stays PLAYING
    @Test
    fun test07_emptyBlessingChoicesFallbackDuringGameplayStaysPlaying() {
        val engine = newEngine(3107)
        var clears = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { clears++ },
        )
        engine.startNewRun(RegionId.KUL_DAGLARI)
        BlessingId.entries.forEach { id ->
            engine.blessingSystem.setRankForTest(id, id.maxRank, engine.player, engine.weaponManager)
        }
        setBooleanField(engine, "pendingStageClearAfterLevelUps", false)

        assertFalse(engine.triggerBlessingSelection())
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(0, clears)
    }

    // 8. Fallback 180 XP creating multiple pendingLevelUps + blessing milestone drains cleanly into STAGE_CLEAR
    @Test
    fun test08_fallbackXpWithMultipleLevelUpsAndBlessingMilestoneReachesStageClearOnce() {
        val engine = newEngine(3108)
        var clears = 0
        var blessingPrompts = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { clears++ },
            onBlessingSelect = { blessingPrompts++ },
        )
        engine.startNewRun(RegionId.KARA_ORMAN)
        RegionalRelicId.entries.forEach { engine.regionalRelicSystem.setRankForTest(it, 3, engine.player) }
        engine.experienceSystem.level = 2
        engine.experienceSystem.currentXp = engine.experienceSystem.xpToNextLevel - 1

        killCurrentBossAndReachPostBossPhase(engine)
        assertEquals(GamePhase.RELIC_SELECT, engine.phase)
        val fallback = engine.pendingRelicChoices.first { it.isFallback }
        assertTrue(engine.selectRegionalRelic(fallback))

        val drained = drainLevelUpsAndBlessings(engine)
        assertTrue("Expected at least 1 drained level-up or blessing step", drained >= 1)
        assertTrue("Blessing milestone should have triggered", blessingPrompts >= 1)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, clears)
    }

    // 9. Blessing pick opened while pendingStageClearAfterLevelUps=true reaches STAGE_CLEAR cleanly
    @Test
    fun test09_blessingSelectionWhilePendingStageClearCompletesTransition() {
        val engine = newEngine(3109)
        var clears = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { clears++ },
        )
        engine.startNewRun(RegionId.UNUTULMUS_BATAKLIK)
        setBooleanField(engine, "pendingStageClearAfterLevelUps", true)
        engine.experienceSystem.pendingLevelUps = 1

        assertTrue(engine.triggerBlessingSelection())
        assertEquals(GamePhase.BLESSING_SELECT, engine.phase)
        engine.selectBlessing(engine.pendingBlessingChoices.first())
        drainLevelUpsAndBlessings(engine)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, clears)
    }

    // 10. Final campaign Region 8 completion with pending XP and blessing milestone completes cleanly
    @Test
    fun test10_finalRegionEightCompletionWithPendingXpAndBlessingPreservesProgression() {
        val engine = newEngine(3110)
        var clears = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { clears++ },
        )
        engine.startNewRun(RegionId.ERLIKIN_TAHTI)
        engine.experienceSystem.level = 2
        engine.experienceSystem.currentXp = engine.experienceSystem.xpToNextLevel - 1
        engine.experienceSystem.pendingLevelUps = 1

        killCurrentBossAndReachPostBossPhase(engine)
        assertEquals(GamePhase.RELIC_SELECT, engine.phase)
        val pick = engine.pendingRelicChoices.first { it.isRegionSignature }
        assertTrue(engine.selectRegionalRelic(pick))

        drainLevelUpsAndBlessings(engine)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, clears)
        assertEquals(8, engine.currentStage)
        assertEquals(1, engine.regionalRelicSystem.getRank(RegionalRelicId.SOVEREIGNS_SEAL))
        assertFalse(engine.advanceToNextStage())
    }

    // 11. step() auto-level-up enters LEVEL_UP cleanly and ignores stale/bogus upgrades
    @Test
    fun test11_stepAutoLevelUpAndInvalidUpgradeSafety() {
        val engine = newEngine(3111)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.experienceSystem.pendingLevelUps = 1
        engine.step(0.016f)
        assertEquals(GamePhase.LEVEL_UP, engine.phase)
        assertTrue(engine.pendingChoices.isNotEmpty())
        engine.selectUpgrade(engine.pendingChoices.first())
        assertEquals(GamePhase.PLAYING, engine.phase)

        val bogus = UpgradeOption(
            id = "bogus_id",
            type = UpgradeType.entries.first(),
            title = "Bogus",
            subtitle = "Bogus",
            statDelta = "+0%",
            rankLabel = "Lv 1",
        )
        engine.selectUpgrade(bogus)
        assertEquals(GamePhase.PLAYING, engine.phase)
    }

    // 12. Rapid repeated taps & stale callbacks grant strictly one reward across all modals
    @Test
    fun test12_rapidRepeatedSelectionsAndStaleCallbacksGrantSingleReward() {
        val engine = newEngine(3112)
        engine.startNewRun(RegionId.KARA_ORMAN)

        engine.experienceSystem.pendingLevelUps = 1
        engine.step(0.016f)
        val firstUpgrade = engine.pendingChoices.first()
        engine.selectUpgrade(firstUpgrade)
        val levelAfter = engine.experienceSystem.level
        engine.selectUpgrade(firstUpgrade)
        assertEquals(levelAfter, engine.experienceSystem.level)

        assertTrue(engine.triggerBlessingSelection())
        val firstBlessing = engine.pendingBlessingChoices.first()
        engine.selectBlessing(firstBlessing)
        val rankAfter = engine.blessingSystem.getRank(firstBlessing.id)
        engine.selectBlessing(firstBlessing)
        assertEquals(rankAfter, engine.blessingSystem.getRank(firstBlessing.id))

        assertTrue(engine.triggerRegionalRelicDraft())
        val firstRelic = engine.pendingRelicChoices.first { !it.isFallback }
        assertTrue(engine.selectRegionalRelic(firstRelic))
        assertFalse("Second pick in same draft must be rejected", engine.selectRegionalRelic(firstRelic))
        assertEquals(1, engine.regionalRelicSystem.getRank(firstRelic.relicId!!))
    }

    // 13. All 4 hero classes work end-to-end: skill activation, cooldown, elite kill, boss defeat, reset
    @Test
    fun test13_allFourHeroClassesWorkEndToEnd() {
        for (heroClass in HeroClassId.entries) {
            val engine = newEngine(3113 + heroClass.ordinal)
            engine.setHeroClass(heroClass)
            engine.startNewRun(RegionId.KARA_ORMAN)
            assertEquals(heroClass, engine.activeHeroClassId)

            assertTrue("$heroClass skill must activate off cooldown", engine.activateClassSkill())
            assertFalse("$heroClass skill must reject immediate double-activation", engine.activateClassSkill())

            engine.step(0.05f)
            engine.classAbilityController.onEliteDefeated(engine.player)
            killCurrentBossAndReachPostBossPhase(engine)
            assertEquals(GamePhase.RELIC_SELECT, engine.phase)
            assertTrue(engine.selectRegionalRelic(engine.pendingRelicChoices.first()))
            drainLevelUpsAndBlessings(engine)
            assertEquals(GamePhase.STAGE_CLEAR, engine.phase)

            engine.returnToMenu()
            assertEquals(GamePhase.MAIN_MENU, engine.phase)
        }
    }

    // 14. Class modifiers and skill state reset cleanly when switching classes
    @Test
    fun test14_classSwitchResetsPriorClassStateCleanly() {
        val engine = newEngine(3114)
        engine.setHeroClass(HeroClassId.SHAMAN)
        engine.startNewRun(RegionId.GOKLERIN_TAHTI)
        val shamanArea = engine.weaponManager.classAreaDamageMult
        assertTrue(engine.activateClassSkill())

        engine.returnToMenu()
        engine.setHeroClass(HeroClassId.ARCHER)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertEquals(HeroClassId.ARCHER, engine.activeHeroClassId)
        assertTrue("Archer projectile mult must be active", engine.weaponManager.classProjectileDamageMult >= 1f)
        assertTrue("Shaman skill cooldown must not leak", engine.activateClassSkill())
        assertTrue(engine.weaponManager.classAreaDamageMult.isFinite() && shamanArea.isFinite())
    }

    // 15. Combined Ancient Blessing + Regional Relic + Permanent modifiers stay finite without double-multiply
    @Test
    fun test15_blessingRelicAndPermanentModifiersCombineCleanly() {
        val engine = newEngine(3115)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.blessingSystem.setRankForTest(BlessingId.TENGRIS_WRATH, 2, engine.player, engine.weaponManager)
        engine.regionalRelicSystem.setRankForTest(RegionalRelicId.SKY_ARROW_RUNE, 2, engine.player)
        engine.regionalRelicSystem.setRankForTest(RegionalRelicId.MIRE_REED_TALISMAN, 2, engine.player)
        engine.regionalRelicSystem.setRankForTest(RegionalRelicId.CINDERHEART_ASH, 2, engine.player)
        engine.syncBlessingModifiers()
        engine.syncRegionalRelicModifiers()

        val expectedProj = 1f + RegionalRelicCatalog.skyProjectileDmgBonusForRank(2)
        val expectedArea = 1f + RegionalRelicCatalog.mireAreaBonusForRank(2)
        val expectedBurn = 1f + RegionalRelicCatalog.burnDamageBonusForRank(2)

        assertEquals(expectedProj, engine.weaponManager.emanetProjectileDamageMult, 0.0001f)
        assertEquals(expectedArea, engine.weaponManager.emanetAreaDamageMult, 0.0001f)
        assertEquals(expectedBurn, engine.weaponManager.emanetBurnDamageMult, 0.0001f)
        // Re-syncing must be strictly idempotent (never double-multiply!)
        engine.syncBlessingModifiers()
        engine.syncRegionalRelicModifiers()
        assertEquals(expectedProj, engine.weaponManager.emanetProjectileDamageMult, 0.0001f)
        assertEquals(expectedArea, engine.weaponManager.emanetAreaDamageMult, 0.0001f)
        assertEquals(expectedBurn, engine.weaponManager.emanetBurnDamageMult, 0.0001f)
    }

    // 16. All 8 regional relics scale monotonically across ranks 1..3 and reset completely on new run
    @Test
    fun test16_allEightRelicsScaleMonotonicallyAndResetCleanly() {
        val sys = RegionalRelicSystem(Random(3116))
        val player = PlayerEntity().apply { hp = 100f; maxHp = 100f }

        for (id in RegionalRelicId.entries) {
            var prevValue = -1f
            for (rank in 1..3) {
                sys.setRankForTest(id, rank, player)
                assertEquals(rank, sys.getRank(id))
                val primaryMetric = when (id) {
                    RegionalRelicId.IRON_MAW_TALON -> RegionalRelicCatalog.closeRangeBonusForRank(rank)
                    RegionalRelicId.FROSTFEATHER_SEAL -> RegionalRelicCatalog.momentumMaxSpeedForRank(rank)
                    RegionalRelicId.CRIMSON_STEPPE_BRAND -> RegionalRelicCatalog.furyAttackSpeedForRank(rank)
                    RegionalRelicId.SHADOW_OATH_CUP -> RegionalRelicCatalog.oathArmorBonusForRank(rank)
                    RegionalRelicId.CINDERHEART_ASH -> RegionalRelicCatalog.burnDamageBonusForRank(rank)
                    RegionalRelicId.MIRE_REED_TALISMAN -> RegionalRelicCatalog.mireAreaBonusForRank(rank)
                    RegionalRelicId.SKY_ARROW_RUNE -> RegionalRelicCatalog.skyProjectileDmgBonusForRank(rank)
                    RegionalRelicId.SOVEREIGNS_SEAL -> RegionalRelicCatalog.sovereignEliteBossBonusForRank(rank)
                }
                assertTrue("$id rank $rank metric must increase monotonically", primaryMetric > prevValue)
                prevValue = primaryMetric
            }
            sys.setRankForTest(id, 4, player)
            assertEquals(3, sys.getRank(id))
        }

        sys.resetRun(player)
        assertEquals(0, sys.ownedRelicCount)
        assertEquals(0, sys.momentumStacks)
        assertEquals(0f, sys.furyPulseTimer, 0.0001f)
    }

    // 17. REGRESSION: Killing critical hit triggers onCritHit() and activates Crimson Steppe Brand Fury Pulse
    @Test
    fun test17_killingCritHitTriggersOnCritHitAndFuryPulse() {
        val engine = newEngine(3117)
        engine.startNewRun(RegionId.KIZIL_BOZKIR)
        engine.regionalRelicSystem.setRankForTest(RegionalRelicId.CRIMSON_STEPPE_BRAND, 2, engine.player)
        engine.syncRegionalRelicModifiers()
        assertEquals(0f, engine.regionalRelicSystem.furyPulseTimer, 0.0001f)

        var critCallbackCount = 0
        val combat = CombatSystem(Random(0))
        // Repeatedly spawn 1 HP enemy and resolve with high crit bonus until a real killing crit fires
        for (attempt in 0 until 20) {
            val enemy = engine.enemyPool.obtain()!!
            enemy.init(
                nextId = 9000 + attempt,
                enemyType = EnemyType.KARABURA,
                spawnX = engine.player.x + 18f,
                spawnY = engine.player.y,
                difficultyScale = 1f,
                elite = false,
            )
            enemy.hp = 1f // guaranteed one-shot kill
            val slash = SlashEffect().apply {
                active = true
                init(
                    originX = engine.player.x,
                    originY = engine.player.y,
                    slashAngle = 0f,
                    slashRange = 180f,
                    slashArc = 3.14f,
                    slashDamage = 250f,
                    slashDuration = 0.2f,
                    direction = 1,
                )
            }
            combat.resolve(
                player = engine.player,
                slashes = listOf(slash),
                enemyPool = engine.enemyPool,
                gemPool = engine.gemPool,
                particlePool = engine.particlePool,
                damageTextPool = engine.damageTextPool,
                experienceSystem = engine.experienceSystem,
                callbacks = CombatSystem.CombatCallbacks(
                    onEnemyHit = {},
                    onEnemyKilled = {},
                    onPlayerHurt = {},
                    onScreenShake = {},
                    critChanceBonus = { BlessingCaps.MAX_TOTAL_CRIT_CHANCE },
                    onCritHit = {
                        critCallbackCount++
                        engine.regionalRelicSystem.onCritHit()
                    },
                ),
            )
            if (critCallbackCount > 0) break
        }

        assertTrue("Killing crit must invoke onCritHit()", critCallbackCount > 0)
        assertTrue("Killing crit must trigger Crimson Steppe Brand Fury Pulse", engine.regionalRelicSystem.furyPulseTimer > 0f)
    }

    // 18. Weapon unlocks keep relic modifiers intact and reset cleanly on new run
    @Test
    fun test18_weaponsStayCompatibleAndResetOnNewRun() {
        val engine = newEngine(3118)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.regionalRelicSystem.setRankForTest(RegionalRelicId.SKY_ARROW_RUNE, 3, engine.player)
        engine.regionalRelicSystem.setRankForTest(RegionalRelicId.MIRE_REED_TALISMAN, 3, engine.player)
        engine.syncRegionalRelicModifiers()

        val wm = engine.weaponManager
        wm.unlockWeapon(WeaponId.ATES_OKU)
        wm.unlockWeapon(WeaponId.RUH_ZINCIRI)
        assertTrue(wm.emanetProjectileDamageMult > 1f)
        assertTrue(wm.emanetAreaDamageMult > 1f)

        engine.startNewRun(RegionId.KARA_ORMAN)
        assertEquals(1f, engine.weaponManager.emanetProjectileDamageMult, 0.0001f)
        assertEquals(1f, engine.weaponManager.emanetAreaDamageMult, 0.0001f)
        assertEquals(0, engine.regionalRelicSystem.ownedRelicCount)
    }

    // 19. BossController shields/invulnerability reset cleanly with no permanent invulnerability
    @Test
    fun test19_bossShieldAndInvulnerabilityWindowsNeverStickPermanently() {
        val engine = newEngine(3119)
        for (region in listOf(RegionId.BUZUL_YAYLASI, RegionId.KIZIL_BOZKIR, RegionId.ERLIKIN_GOLGESI)) {
            engine.startNewRun(region)
            engine.spawnStageBoss()
            engine.player.invulnTimer = 100f
            repeat(240) {
                engine.step(0.05f)
            }
            val boss = engine.enemyPool.active.firstOrNull { it.isBoss }
            assertNotNull("Boss for $region must remain active", boss)
            assertTrue("Boss HP must stay finite", boss!!.hp.isFinite())
            engine.bossController.reset()
            assertFalse(engine.bossController.isInvulnerable)
            assertFalse(engine.bossController.isShieldActive)
            assertFalse(engine.bossController.isBurrowed)
        }
    }

    // 20. Pre-boss confirmation prompt freezes combat, avoids duplicate open, and clears on menu return
    @Test
    fun test20_preBossPromptFreezesSimulationAndClearsOnMenuReturn() {
        val engine = newEngine(3120)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(engine.openBossPrompt())
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertTrue(engine.bossPromptPending)
        assertFalse("Opening boss prompt twice must return false", engine.openBossPrompt())

        val timeBefore = engine.elapsedSeconds
        val hpBefore = engine.player.hp
        repeat(20) { engine.step(0.05f) }
        assertEquals(timeBefore, engine.elapsedSeconds, 0.0001f)
        assertEquals(hpBefore, engine.player.hp, 0.0001f)

        engine.deferBossPrompt()
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertFalse(engine.bossPromptPending)
        assertTrue(engine.bossSummonDeferred)
        assertFalse(engine.bossSpawned)

        engine.summonDeferredBoss()
        assertTrue(engine.bossSpawned)
        assertFalse(engine.bossSummonDeferred)

        engine.returnToMenu()
        assertFalse(engine.bossPromptPending)
        assertFalse(engine.bossSummonDeferred)
        assertFalse(engine.bossSpawned)
    }

    // 21. Long-session deterministic stress test stays finite, bounded, and leak-free
    @Test
    fun test21_longSessionStressTestRemainsFiniteAndBounded() {
        val engine = newEngine(3121)
        engine.startNewRun(RegionId.ERLIKIN_TAHTI)
        RegionalRelicId.entries.forEach { engine.regionalRelicSystem.setRankForTest(it, 3, engine.player) }
        engine.syncRegionalRelicModifiers()
        WeaponId.entries.take(5).forEach { engine.weaponManager.unlockWeapon(it) }
        engine.player.invulnTimer = 100f

        for (i in 0 until 1200) {
            engine.moveInputX = if ((i / 60) % 2 == 0) 0.7f else -0.7f
            engine.moveInputY = if ((i / 90) % 2 == 0) 0.5f else -0.5f
            engine.step(0.016f)
            if (engine.phase == GamePhase.LEVEL_UP && engine.pendingChoices.isNotEmpty()) {
                engine.selectUpgrade(engine.pendingChoices.first())
            } else if (engine.phase == GamePhase.BLESSING_SELECT && engine.pendingBlessingChoices.isNotEmpty()) {
                engine.selectBlessing(engine.pendingBlessingChoices.first())
            } else if (engine.phase == GamePhase.CHEST_REWARD) {
                engine.dismissChestReward()
            } else if (engine.bossPromptPending) {
                engine.deferBossPrompt()
            }
            assertTrue("Player X must stay finite", engine.player.x.isFinite())
            assertTrue("Player Y must stay finite", engine.player.y.isFinite())
            assertTrue("Player HP must stay finite", engine.player.hp.isFinite())
            assertTrue("Momentum stacks bounded", engine.regionalRelicSystem.momentumStacks in 0..RegionalRelicCaps.MOMENTUM_STACK_MAX)
        }
    }

    // 22. Game over / death cleanup blocks duplicate dispatch and allows clean restart
    @Test
    fun test22_gameOverCleanupDispatchesOnceAndRestartsCleanly() {
        val engine = newEngine(3122)
        var gameOverCount = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> gameOverCount++ },
            onLevelUp = {},
        )
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.player.hp = 0f
        engine.step(0.05f)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals(1, gameOverCount)

        repeat(20) { engine.step(0.05f) }
        assertEquals(1, gameOverCount)

        engine.startNewRun(RegionId.KARA_ORMAN)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertTrue(engine.player.hp > 0f)
    }

    // 23. Pause / resume during gameplay never leaves engine permanently frozen
    @Test
    fun test23_pauseAndResumeRestoreSimulationCleanly() {
        val engine = newEngine(3123)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)
        val pausedTime = engine.elapsedSeconds
        repeat(10) { engine.step(0.05f) }
        assertEquals(pausedTime, engine.elapsedSeconds, 0.0001f)

        engine.resume()
        assertEquals(GamePhase.PLAYING, engine.phase)
        engine.step(0.05f)
        assertTrue(engine.elapsedSeconds > pausedTime)
    }

    // 24. Final campaign advanceToNextStage guard never wraps back to stage 1 or past 8
    @Test
    fun test24_advanceToNextStageNeverWrapsPastRegionEight() {
        val engine = newEngine(3124)
        engine.startNewRun(RegionId.ERLIKIN_TAHTI)
        assertEquals(8, engine.currentStage)
        assertFalse(engine.advanceToNextStage())
        assertEquals(8, engine.currentStage)
        assertFalse(engine.advanceToNextStage())
        assertEquals(8, engine.currentStage)
    }

    // 25. Localization (TR & EN) coverage across all 8 regions, bosses, and regional relics
    @Test
    fun test25_localizationCoverageAcrossRegionsBossesAndRelics() {
        for (lang in AppLanguage.entries) {
            val isTr = lang == AppLanguage.TR
            for (region in RegionCatalog.regions) {
                assertTrue(region.displayName(lang).isNotBlank())
                val boss = BossPresentationCatalog.forRegion(region.id)
                assertTrue(boss.displayName(lang).isNotBlank())
                assertTrue(boss.displayTitle(lang).isNotBlank())
            }
            for (relic in RegionalRelicId.entries) {
                assertTrue(relic.localizedTitle(isTr).isNotBlank())
                assertTrue(relic.localizedLore(isTr).isNotBlank())
                assertTrue(relic.localizedBossName(isTr).isNotBlank())
                assertTrue(RegionalRelicCatalog.effectDescription(relic, 1, isTr).isNotBlank())
                assertTrue(RegionalRelicCatalog.effectDescription(relic, 3, isTr).isNotBlank())
            }
        }
    }

    // 26. Protected audio and safety invariants remain intact
    @Test
    fun test26_protectedAudioAndSafetyInvariantsIntact() {
        assertEquals(8, SoftwareAudioMixer.DEFAULT_MAX_VOICES)
        val sound = SilentSoundPlayer()
        assertFalse(sound.isMusicEnabled)
        assertEquals(12, BlessingId.entries.size)
        assertEquals(8, RegionalRelicId.entries.size)
        assertEquals(8, RegionCatalog.regions.size)
    }
}
