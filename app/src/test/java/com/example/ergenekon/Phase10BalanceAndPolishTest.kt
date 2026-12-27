package com.example.ergenekon

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.EnemySystem
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.blessings.BlessingCatalog
import com.example.ergenekon.engine.blessings.BlessingId
import com.example.ergenekon.engine.blessings.BlessingSystem
import com.example.ergenekon.engine.blessings.SynergySystem
import com.example.ergenekon.engine.boss.BossCallbacks
import com.example.ergenekon.engine.boss.BossController
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.BossZoneKind
import com.example.ergenekon.engine.boss.DemirKurtConfig
import com.example.ergenekon.engine.curses.RegionCurseCatalog
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.meta.AchievementCatalog
import com.example.ergenekon.meta.RelicCatalog
import com.example.ergenekon.meta.TalentCatalog
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.EquippedGear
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
import kotlin.math.abs
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class Phase10BalanceAndPolishTest {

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

    private fun newEngine(seed: Int = 1010): GameEngine =
        GameEngine(soundEngine = SilentSound(), random = Random(seed))

    // --- 1. Eight-Region Boss HP & Contact Damage Balance Curve ---

    @Test
    fun bossHpCurveIsStrictlyIncreasingAndSmoothedInLateCampaign() {
        val bossHps = RegionCatalog.regions.map { region ->
            val e = EnemyEntity()
            e.initAsBoss(region.stageNumber, StageCatalog.forStage(region.stageNumber), 0f, 0f)
            e.maxHp
        }
        assertEquals(8, bossHps.size)
        for (i in 1 until bossHps.size) {
            assertTrue(
                "Boss HP must strictly increase from R$i (${bossHps[i - 1]}) to R${i + 1} (${bossHps[i]})",
                bossHps[i] > bossHps[i - 1],
            )
        }
        // R4 -> R8 transitions must be smoothly paced (+15% to +35% per region)
        for (i in 4 until bossHps.size) {
            val growth = (bossHps[i] - bossHps[i - 1]) / bossHps[i - 1]
            assertTrue(
                "Boss HP jump R$i -> R${i + 1} out of smooth range: $growth",
                growth in 0.15f..0.35f,
            )
        }
    }

    @Test
    fun bossContactDamageCannotOneShotBasePlayerHpAcrossAllRegions() {
        RegionCatalog.regions.forEach { region ->
            val boss = EnemyEntity()
            boss.initAsBoss(region.stageNumber, StageCatalog.forStage(region.stageNumber), 0f, 0f)
            assertTrue(
                "R${region.stageNumber} boss contact damage (${boss.contactDamage}) must leave base HP survivable",
                boss.contactDamage < GameConfig.PLAYER_BASE_MAX_HP * 0.72f,
            )
            assertTrue(boss.contactDamage > 0f)
        }
    }

    // --- 2. Enemy Scaling, Animation Speeds & Archetype AI ---

    @Test
    fun allNineteenEnemyTypesScaleCleanlyAndHavePositiveAnimRates() {
        val ai = EnemySystem()
        val enemies = EnemyType.entries.mapIndexed { idx, type ->
            EnemyEntity().apply {
                active = true
                init(idx + 1, type, spawnX = -180f, spawnY = 0f, difficultyScale = 1.5f)
                animTime = 0f
            }
        }
        enemies.forEach { e ->
            assertTrue("${e.type} maxHp must be > 0", e.maxHp > 0f)
            assertTrue("${e.type} speed must be > 0", e.speed > 0f)
            assertTrue("${e.type} contactDamage must be > 0", e.contactDamage > 0f)
            assertTrue("${e.type} xpValue must be > 0", e.xpValue > 0)
        }
        ai.update(0.05f, enemies, playerX = 0f, playerY = 0f)
        enemies.forEach { e ->
            assertTrue("${e.type} animTime must advance", e.animTime > 0f)
            assertTrue("${e.type} position must stay finite", e.x.isFinite() && e.y.isFinite())
        }
    }

    @Test
    fun archetypeAiProducesFlankingWeavingAndHeavyKnockbackResistance() {
        val ai = EnemySystem()
        val weaver = EnemyEntity().apply {
            active = true
            init(2, EnemyType.SHADOW_WRAITH, spawnX = -200f, spawnY = 0f, difficultyScale = 1f)
            animTime = 1.0f
        }
        ai.update(0.05f, listOf(weaver), playerX = 0f, playerY = 0f)
        assertTrue(
            "Spectral weaver should drift laterally off the pure X axis (y=${weaver.y})",
            abs(weaver.y) > 0.05f,
        )

        val brute = EnemyEntity().apply {
            active = true
            init(10, EnemyType.MAGMA_BRUTE, spawnX = 0f, spawnY = 0f, difficultyScale = 1f)
            knockVx = 260f
        }
        val flanker = EnemyEntity().apply {
            active = true
            init(11, EnemyType.KARABURA, spawnX = 0f, spawnY = 0f, difficultyScale = 1f)
            knockVx = 260f
        }
        ai.update(0.05f, listOf(brute), playerX = 0f, playerY = 0f)
        ai.update(0.05f, listOf(flanker), playerX = 0f, playerY = 0f)
        assertTrue(
            "Heavy brute should resist knockback more than light flanker (bruteX=${brute.x}, flankerX=${flanker.x})",
            abs(brute.x) < abs(flanker.x),
        )
    }

    @Test
    fun bossHelpersOrbitSpreadAndEnemiesWallSlideWithoutEscapingBounds() {
        val ai = EnemySystem()
        val minion = EnemyEntity().apply {
            active = true
            init(2, EnemyType.MIRE_LURKER, spawnX = -150f, spawnY = 0f, difficultyScale = 1f)
            isBossMinion = true
        }
        ai.update(0.05f, listOf(minion), playerX = 0f, playerY = 0f)
        assertTrue("Boss helper must flank laterally instead of stacking on boss axis", abs(minion.y) > 0.05f)

        val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 16f
        val pinned = EnemyEntity().apply {
            active = true
            init(3, EnemyType.KARABURA, spawnX = maxX, spawnY = 0f, difficultyScale = 1f)
        }
        ai.update(0.05f, listOf(pinned), playerX = maxX + 200f, playerY = 300f)
        assertTrue("Enemy must stay clamped inside maxX", pinned.x <= maxX + 0.001f)
        assertTrue("Enemy pinned against wall must slide toward player Y", pinned.y > 0f)
    }

    // --- 3. Boss Fairness, Phase Breathing Delay & Zone Detonation Feedback ---

    @Test
    fun demirKurtChargeLocksEarlyEnoughForFairDodgeWindow() {
        assertTrue(
            "CHARGE_LOCK_EARLY_RATIO should give meaningful dodge window after lock",
            DemirKurtConfig.CHARGE_LOCK_EARLY_RATIO <= 0.65f,
        )
    }

    @Test
    fun bossPhaseTransitionsGrantBreathingDelayBeforeNextAttack() {
        val controller = BossController()
        val boss = EnemyEntity().apply {
            active = true
            initAsBoss(5, StageCatalog.forStage(5), 0f, 0f)
        }
        val player = PlayerEntity().apply {
            reset()
            x = 150f
            y = 0f
        }
        controller.startEncounter(boss, StageCatalog.forStage(5))

        // Drop HP straight to Phase 2 threshold
        boss.hp = boss.maxHp * DemirKurtConfig.PHASE_2_HP_RATIO - 1f
        controller.update(0.02f, player, stageClearPending = false)
        assertEquals(BossPhase.PHASE_2_BLOOD_MOON, controller.phase)
        assertTrue(
            "Phase 2 transition must set breathing delay (got ${controller.globalAttackDelay})",
            controller.globalAttackDelay >= 0.50f,
        )

        // Drop HP straight to Phase 3 threshold
        boss.hp = boss.maxHp * DemirKurtConfig.PHASE_3_HP_RATIO - 1f
        controller.update(0.02f, player, stageClearPending = false)
        assertEquals(BossPhase.PHASE_3_ANCIENT_FURY, controller.phase)
        assertTrue(
            "Phase 3 transition must set breathing delay (got ${controller.globalAttackDelay})",
            controller.globalAttackDelay >= 0.50f,
        )
    }

    @Test
    fun phase9BossZonesFireDetonationFeedbackAndShakeExactlyOnce() {
        val controller = BossController()
        var lavaCount = 0
        var lightningCount = 0
        var citadelCount = 0
        var shadowCount = 0
        var shakeCount = 0
        controller.callbacks = object : BossCallbacks {
            override fun onLavaEruptionDetonate(x: Float, y: Float, radius: Float) { lavaCount++ }
            override fun onLightningMarkerDetonate(x: Float, y: Float, radius: Float) { lightningCount++ }
            override fun onCitadelJudgmentDetonate(x: Float, y: Float, radius: Float) { citadelCount++ }
            override fun onShadowJudgmentDetonate(x: Float, y: Float, radius: Float) { shadowCount++ }
            override fun onScreenShake(amount: Float) { if (amount > 0f) shakeCount++ }
        }
        val boss = EnemyEntity().apply {
            active = true
            initAsBoss(8, StageCatalog.forStage(8), 0f, 0f)
        }
        val player = PlayerEntity().apply {
            reset()
            x = 900f
            y = 900f
        }
        controller.startEncounter(boss, StageCatalog.forStage(8))

        controller.zones[0].init(BossZoneKind.LAVA_ERUPTION, 0f, 0f, 70f, 0.04f, 0.5f, 15f)
        controller.zones[1].init(BossZoneKind.LIGHTNING_MARKER, 100f, 0f, 65f, 0.04f, 0.5f, 15f)
        controller.zones[2].init(BossZoneKind.CITADEL_JUDGMENT, -100f, 0f, 80f, 0.04f, 0.5f, 18f)
        controller.zones[3].init(BossZoneKind.SHADOW_JUDGMENT, 0f, 100f, 75f, 0.04f, 0.5f, 16f)

        // During telegraph: zero detonations
        controller.update(0.02f, player, stageClearPending = false)
        assertEquals(0, lavaCount + lightningCount + citadelCount + shadowCount)

        // After telegraph transitions to active: each fires exactly once
        controller.update(0.05f, player, stageClearPending = false)
        controller.update(0.05f, player, stageClearPending = false)
        assertEquals(1, lavaCount)
        assertEquals(1, lightningCount)
        assertEquals(1, citadelCount)
        assertEquals(1, shadowCount)
        assertEquals(4, shakeCount)
    }

    @Test
    fun clearActiveProjectilesAndZonesIsSilentAndClearsHazards() {
        val controller = BossController()
        var defeatFired = false
        controller.callbacks = object : BossCallbacks {
            override fun onBossDefeated(x: Float, y: Float) { defeatFired = true }
        }
        val boss = EnemyEntity().apply {
            active = true
            initAsBoss(7, StageCatalog.forStage(7), 0f, 0f)
        }
        controller.startEncounter(boss, StageCatalog.forStage(7))
        controller.projectiles[0].init(0f, 0f, 10f, 0f, 10f, 10f)
        controller.zones[0].init(BossZoneKind.LIGHTNING_MARKER, 0f, 0f, 60f, 0.5f, 0.5f, 15f)

        controller.clearActiveProjectilesAndZones()
        assertFalse(controller.projectiles[0].active)
        assertFalse(controller.zones[0].active)
        assertFalse("Silent cleanup on death must not invoke onBossDefeated", defeatFired)
    }

    // --- 4. Defense, Multipliers, Blessings, Relics & Talents ---

    @Test
    fun playerDefenseStackingEnforcesMinimumOneDamageFloor() {
        val player = PlayerEntity().apply {
            reset()
            permanentArmor = 500f
            flatArmor = 500f
        }
        val hpBefore = player.hp
        val tookHit = player.takeDamage(10f)
        assertTrue(tookHit)
        assertEquals(hpBefore - 1f, player.hp, 0.001f)
    }

    @Test
    fun blessingSynergyRelicAndTalentCatalogsRespectBounds() {
        val blessingSystem = BlessingSystem()
        BlessingId.entries.forEach { id ->
            val def = BlessingCatalog.get(id)
            assertTrue(def.nameTr.isNotBlank() && def.nameEn.isNotBlank())
        }
        val player = PlayerEntity().apply { reset() }
        val gear = EquippedGear()
        // Apply multiple blessings and verify multipliers remain finite & bounded
        blessingSystem.applyBlessing(BlessingId.TENGRIS_WRATH, player, null, gear)
        blessingSystem.applyBlessing(BlessingId.TENGRIS_WRATH, player, null, gear)
        blessingSystem.applyBlessing(BlessingId.GOLDEN_FORTUNE, player, null, gear)
        blessingSystem.applyBlessing(BlessingId.GOLDEN_FORTUNE, player, null, gear)
        blessingSystem.applyBlessing(BlessingId.IRON_WILL, player, null, gear)
        assertTrue(blessingSystem.modifiers.globalDamageMult in 1f..2.2f)
        assertTrue(blessingSystem.modifiers.goldMult in 1f..2.0f)
        assertNotNull(SynergySystem)
        assertTrue(RelicCatalog.relics.size >= 12)
        assertTrue(TalentCatalog.talents.isNotEmpty())
    }

    // --- 5. Economy, Save Migration, Pause Freeze & Death Priority ---

    @Test
    fun firstClearGrantsFullRewardOnceAndReplayGrantsScaledLowerBonus() {
        val repo = SaveRepository(context)
        val region = RegionCatalog.get(RegionId.KARA_ORMAN)
        val avgChest = (region.chestWeights.goldMin + region.chestWeights.goldMax) / 2
        val firstOutcome = repo.recordRegionCleared(RegionId.KARA_ORMAN, bonusGold = avgChest)
        assertTrue(firstOutcome.isFirstClear)
        assertEquals(region.firstClearReward.goldAmount + avgChest, firstOutcome.grantedGold)

        val replayBonus = kotlin.math.round(avgChest * 0.72f).toInt()
        val secondOutcome = repo.recordRegionCleared(RegionId.KARA_ORMAN, bonusGold = replayBonus)
        assertFalse(secondOutcome.isFirstClear)
        assertEquals(replayBonus, secondOutcome.grantedGold)
        assertTrue(secondOutcome.grantedGold < firstOutcome.grantedGold)
    }

    @Test
    fun saveRepositoryPreservesAllEightRegionUnlocksAndCampaignBoundary() {
        val repo = SaveRepository(context)
        RegionId.entries.forEach { r ->
            repo.recordRegionCleared(r, bonusGold = 10)
        }
        val reloaded = SaveRepository(context).loadRecord()
        assertEquals(8, reloaded.completedRegionIds.size)
        assertEquals(8, reloaded.unlockedRegionIds.size)
        assertNull("Region 8 must have no wraparound next region", RegionId.ERLIKIN_TAHTI.next)
        assertNotNull(RegionId.GOKLERIN_TAHTI.next)
        assertEquals(RegionId.ERLIKIN_TAHTI, RegionId.GOKLERIN_TAHTI.next)
    }

    @Test
    fun enginePauseFreezesSimulationAndGameOverTakesPriority() {
        val engine = newEngine()
        engine.startNewRun(startRegion = RegionId.KARA_ORMAN)
        val elapsedBefore = engine.elapsedSeconds
        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)
        repeat(10) { engine.step(0.05f) }
        assertEquals(elapsedBefore, engine.elapsedSeconds, 0.0001f)

        engine.resume()
        assertEquals(GamePhase.PLAYING, engine.phase)
        engine.step(0.05f)
        assertTrue(engine.elapsedSeconds > elapsedBefore)

        // Fatal damage transitions cleanly to GAME_OVER and halts further simulation
        engine.player.invulnTimer = 0f
        engine.player.takeDamage(9999f)
        engine.step(0.05f)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        val frozenTime = engine.elapsedSeconds
        engine.step(0.05f)
        assertEquals(frozenTime, engine.elapsedSeconds, 0.0001f)
    }

    // --- 6. Music Hard-Disabled Invariant & TR/EN Localization ---

    @Test
    fun backgroundMusicRemainsHardDisabled() {
        val sound = SoundEngine(initialEnabled = false)
        assertFalse(sound.isMusicEnabled)
        sound.isMusicEnabled = true
        assertFalse("SoundEngine.isMusicEnabled setter must remain a no-op", sound.isMusicEnabled)

        val vm = GameViewModel(ApplicationProvider.getApplicationContext())
        vm.toggleMusic()
        assertFalse("ViewModel musicEnabled must remain false", vm.uiState.value.musicEnabled)
        sound.release()
    }

    @Test
    fun trAndEnLocalizationStringsAreNonEmptyAcrossAllEndgameSystems() {
        val tr = GameStrings.forLanguage(AppLanguage.TR)
        val en = GameStrings.forLanguage(AppLanguage.EN)
        assertTrue(tr.campaignVictoryTitle.isNotBlank() && en.campaignVictoryTitle.isNotBlank())
        assertTrue(tr.replayFinalRegionButton.isNotBlank() && en.replayFinalRegionButton.isNotBlank())
        assertTrue(tr.stageClearFirstClearBanner.contains("%d") && en.stageClearFirstClearBanner.contains("%d"))
        assertTrue(tr.stageClearReplayNote.contains("%d") && en.stageClearReplayNote.contains("%d"))

        RegionCatalog.regions.forEach { r ->
            assertTrue(r.nameTr.isNotBlank() && r.nameEn.isNotBlank())
            assertTrue(r.bossNameTr.isNotBlank() && r.bossNameEn.isNotBlank())
            assertTrue(r.firstClearReward.titleTr.isNotBlank() && r.firstClearReward.titleEn.isNotBlank())
            val curse = RegionCurseCatalog.forRegion(r.id)
            assertTrue(curse.nameTr.isNotBlank() && curse.nameEn.isNotBlank())
        }
        RelicCatalog.relics.forEach { relic ->
            assertTrue(relic.nameTr.isNotBlank() && relic.nameEn.isNotBlank())
        }
        AchievementCatalog.achievements.forEach { ach ->
            assertTrue(ach.titleTr.isNotBlank() && ach.titleEn.isNotBlank())
        }
    }
}
