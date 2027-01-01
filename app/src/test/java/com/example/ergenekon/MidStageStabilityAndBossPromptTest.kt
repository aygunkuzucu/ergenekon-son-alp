package com.example.ergenekon

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.boss.BossPresentationCatalog
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.renderer.RegionEnvironmentCatalog
import com.example.ergenekon.ui.components.BossConfirmOverlay
import com.example.ergenekon.ui.components.GameHud
import com.example.ergenekon.ui.components.TurkicProgressBar
import com.example.ergenekon.ui.components.safeFraction
import com.example.ergenekon.viewmodel.GameViewModel
import com.example.ui.theme.ErgenekonTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MidStageStabilityAndBossPromptTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun prepareBossBehindMinions(region: RegionId, seed: Int = 7): Pair<GameEngine, RecordingSoundPlayer> {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(seed))
        engine.startNewRun(startRegion = region, enableCurses = false)
        engine.player.invulnTimer = 20f
        repeat(8) { idx ->
            val m = engine.enemyPool.obtain()!!
            m.init(
                nextId = 9000 + idx,
                enemyType = EnemyType.SHADOW_WRAITH,
                spawnX = engine.player.x + 300f + idx * 12f,
                spawnY = engine.player.y + 300f,
                difficultyScale = 1f,
                elite = false,
            )
            m.isBossMinion = true
        }
        engine.spawnStageBoss()
        val boss = engine.enemyPool.active.last { it.isBoss }
        boss.hp = 1f
        boss.speed = 0f
        return engine to sound
    }

    @Test
    fun killingBossWithActiveMinionsViaBurnDotDoesNotCrash() {
        val (engine, _) = prepareBossBehindMinions(RegionId.ERLIKIN_GOLGESI)
        val boss = engine.enemyPool.active.last { it.isBoss }
        boss.applyBurn(dps = 500f, duration = 2f)
        boss.burnTickTimer = 0.01f

        engine.step(0.02f)
        assertTrue("Defeat presentation should play before stage clear", engine.bossDefeatPending)
        repeat(45) {
            if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                return@repeat
            }
            engine.step(0.02f)
        }

        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
    }

    @Test
    fun killingBossWithActiveMinionsViaPrimarySlashDoesNotCrash() {
        val (engine, _) = prepareBossBehindMinions(RegionId.KIZIL_BOZKIR)
        val boss = engine.enemyPool.active.last { it.isBoss }
        boss.x = engine.player.x + 28f
        boss.y = engine.player.y
        engine.weaponSystem.baseDamage = 500f
        engine.weaponSystem.cooldown = 0.05f

        repeat(60) {
            if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
            if (engine.phase == GamePhase.LEVEL_UP && engine.pendingChoices.isNotEmpty()) {
                engine.selectUpgrade(engine.pendingChoices.first())
                return@repeat
            }
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                return@repeat
            }
            engine.step(0.02f)
        }

        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
    }

    @Test
    fun killingBossWithActiveMinionsViaWeaponsAndClassSkillDoesNotCrash() {
        val (engine, _) = prepareBossBehindMinions(RegionId.ERLIKIN_TAHTI)
        engine.setHeroClass(HeroClassId.WARRIOR)
        engine.weaponManager.unlockWeapon(WeaponId.GOK_KILICI)
        engine.weaponManager.unlockWeapon(WeaponId.RUH_ZINCIRI)
        engine.weaponManager.unlockWeapon(WeaponId.ATES_OKU)
        val boss = engine.enemyPool.active.last { it.isBoss }
        boss.x = engine.player.x + 36f
        boss.y = engine.player.y
        engine.activateClassSkill()

        repeat(60) {
            if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
            if (engine.phase == GamePhase.LEVEL_UP && engine.pendingChoices.isNotEmpty()) {
                engine.selectUpgrade(engine.pendingChoices.first())
                return@repeat
            }
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                return@repeat
            }
            engine.step(0.02f)
        }

        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
    }

    @Test
    fun allEightRegionsAllFourClassesMidStageAndBossSoakNoCrash() {
        val rng = Random(2026)
        for (region in RegionId.entries) {
            for (heroClass in HeroClassId.entries) {
                for (cursesOn in listOf(false, true)) {
                    val engine = GameEngine(
                        RecordingSoundPlayer(),
                        Random(region.ordinal * 100 + heroClass.ordinal * 10 + if (cursesOn) 1 else 0),
                    )
                    engine.setHeroClass(heroClass)
                    engine.startNewRun(startRegion = region, enableCurses = cursesOn)
                    WeaponId.entries.forEach { engine.weaponManager.unlockWeapon(it) }
                    engine.player.maxHp = 10_000f
                    engine.player.hp = 10_000f
                    engine.weaponSystem.baseDamage = 40f

                    var sawBoss = false
                    var ticks = 0
                    while (ticks < 1600 && engine.phase != GamePhase.STAGE_CLEAR && engine.phase != GamePhase.GAME_OVER) {
                        ticks++
                        when (engine.phase) {
                            GamePhase.LEVEL_UP -> {
                                if (engine.pendingChoices.isNotEmpty()) {
                                    engine.selectUpgrade(engine.pendingChoices[rng.nextInt(engine.pendingChoices.size)])
                                }
                            }
                            GamePhase.BLESSING_SELECT -> {
                                if (engine.pendingBlessingChoices.isNotEmpty()) {
                                    engine.selectBlessing(engine.pendingBlessingChoices[rng.nextInt(engine.pendingBlessingChoices.size)])
                                }
                            }
                            GamePhase.CHEST_REWARD -> engine.dismissChestReward()
                            GamePhase.PLAYING -> {
                                if (engine.bossPromptPending) {
                                    engine.acceptBossPrompt()
                                }
                                val angle = ticks * 0.07f
                                engine.moveInputX = kotlin.math.cos(angle)
                                engine.moveInputY = kotlin.math.sin(angle)
                                if (ticks % 90 == 0) {
                                    engine.activateClassSkill()
                                }
                                if (ticks >= 600 && !engine.bossSpawned && !engine.bossPromptPending) {
                                    engine.spawnStageBoss()
                                }
                                if (engine.bossSpawned && !sawBoss) {
                                    sawBoss = true
                                }
                                if (engine.bossSpawned && ticks == 1100) {
                                    engine.enemyPool.active.firstOrNull { it.isBoss }?.let { b ->
                                        b.hp = (b.hp * 0.2f).coerceAtLeast(1f)
                                    }
                                }
                                if (engine.bossSpawned && ticks == 1250) {
                                    engine.enemyPool.active.firstOrNull { it.isBoss }?.let { b ->
                                        b.x = engine.player.x + 28f
                                        b.y = engine.player.y
                                        b.hp = 1f
                                    }
                                }
                                val dt = when (ticks % 5) {
                                    0 -> 0.05f
                                    1 -> 0.016f
                                    2 -> 0.033f
                                    3 -> 0.008f
                                    else -> 0.02f
                                }
                                engine.step(dt)
                            }
                            else -> break
                        }
                        assertTrue("player.x finite in $region/$heroClass/curses=$cursesOn", engine.player.x.isFinite())
                        assertTrue("player.y finite in $region/$heroClass/curses=$cursesOn", engine.player.y.isFinite())
                        assertTrue("player.hp finite in $region/$heroClass/curses=$cursesOn", engine.player.hp.isFinite())
                        assertFalse("activeBossHp NaN in $region/$heroClass/curses=$cursesOn", engine.activeBossHp.isNaN())
                    }
                    assertTrue("boss spawned in $region/$heroClass/curses=$cursesOn", sawBoss)
                }
            }
        }
    }

    @Test
    fun safeFractionClampsNonFiniteAndOutOfBoundsValues() {
        assertEquals(0f, Float.NaN.safeFraction(), 0f)
        assertEquals(0f, Float.POSITIVE_INFINITY.safeFraction(), 0f)
        assertEquals(0f, Float.NEGATIVE_INFINITY.safeFraction(), 0f)
        assertEquals(0f, (-0.4f).safeFraction(), 0f)
        assertEquals(1f, 2.5f.safeFraction(), 0f)
        assertEquals(0.42f, 0.42f.safeFraction(), 0.0001f)
    }

    @Test
    fun campaignBossPromptFreezesDefersAndSummonsExactOnce() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)
        vm.startGame(RegionId.KARA_ORMAN)
        val engine = vm.engine
        engine.weaponSystem.baseDamage = 500f
        engine.weaponSystem.cooldown = 0.05f
        engine.player.invulnTimer = 20f

        val quota = engine.stageKillTarget
        repeat(quota) { idx ->
            val enemy = engine.enemyPool.obtain()!!
            enemy.init(1000 + idx, EnemyType.KARABURA, engine.player.x + 26f, engine.player.y, 1f, false)
            enemy.hp = 1f
            enemy.speed = 0f
        }
        repeat(30) {
            if (engine.bossPromptPending && engine.phase == GamePhase.PLAYING) return@repeat
            when (engine.phase) {
                GamePhase.LEVEL_UP -> if (engine.pendingChoices.isNotEmpty()) vm.selectUpgrade(engine.pendingChoices.first())
                GamePhase.BLESSING_SELECT -> if (engine.pendingBlessingChoices.isNotEmpty()) vm.selectBlessing(engine.pendingBlessingChoices.first())
                GamePhase.CHEST_REWARD -> vm.dismissChestReward()
                else -> vm.onFrame(0.02f)
            }
        }

        assertTrue("Prompt should trigger once kill quota is reached", engine.bossPromptPending)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertFalse("Boss should not auto-spawn before player confirms", engine.bossSpawned)
        assertTrue(vm.uiState.value.bossConfirmPromptVisible)
        assertFalse(vm.uiState.value.bossSummonAvailable)

        // Verify simulation time freezes while prompt is open
        val frozenElapsed = engine.elapsedSeconds
        vm.onFrame(0.05f)
        vm.onFrame(0.05f)
        assertEquals(frozenElapsed, engine.elapsedSeconds, 0.0001f)

        // Player taps "Hayır, Bekle"
        vm.deferBossSpawn()
        assertFalse(engine.bossPromptPending)
        assertFalse(engine.bossSpawned)
        assertTrue(engine.bossSummonDeferred)
        assertFalse(vm.uiState.value.bossConfirmPromptVisible)
        assertTrue(vm.uiState.value.bossSummonAvailable)

        // Simulation resumes without re-opening prompt (step past any active impact hitstop)
        repeat(5) {
            when (engine.phase) {
                GamePhase.LEVEL_UP -> if (engine.pendingChoices.isNotEmpty()) vm.selectUpgrade(engine.pendingChoices.first())
                GamePhase.BLESSING_SELECT -> if (engine.pendingBlessingChoices.isNotEmpty()) vm.selectBlessing(engine.pendingBlessingChoices.first())
                GamePhase.CHEST_REWARD -> vm.dismissChestReward()
                GamePhase.PLAYING -> vm.onFrame(0.05f)
                else -> Unit
            }
        }
        assertTrue(engine.elapsedSeconds > frozenElapsed)
        assertFalse(engine.bossPromptPending)

        // Drain any level-up opened by deferred XP pickup before clicking HUD summon button
        while (engine.phase == GamePhase.LEVEL_UP && engine.pendingChoices.isNotEmpty()) {
            vm.selectUpgrade(engine.pendingChoices.first())
        }
        if (engine.phase == GamePhase.BLESSING_SELECT && engine.pendingBlessingChoices.isNotEmpty()) {
            vm.selectBlessing(engine.pendingBlessingChoices.first())
        }
        if (engine.phase == GamePhase.CHEST_REWARD) {
            vm.dismissChestReward()
        }

        // Player taps "Boss Çağır" HUD button
        vm.summonBossNow()
        assertTrue(engine.bossSpawned)
        assertTrue(engine.isBossActive)
        assertFalse(engine.bossSummonDeferred)
        assertFalse(vm.uiState.value.bossSummonAvailable)

        // Calling summon again is a no-op
        vm.summonBossNow()
        assertEquals(1, engine.enemyPool.active.count { it.isBoss })

        // Reset via returnToMenu clears flags
        vm.returnToMenu()
        assertFalse(engine.bossPromptPending)
        assertFalse(engine.bossSummonDeferred)
        assertFalse(vm.uiState.value.bossConfirmPromptVisible)
        assertFalse(vm.uiState.value.bossSummonAvailable)
    }

    @Test
    fun bossConfirmOverlayAndSummonButtonRenderLocalizedWithAccessibleTouchTargets() {
        var confirmed = 0
        var deferred = 0
        var stageNumber by mutableStateOf(1)

        composeRule.setContent {
            ErgenekonTheme {
                CompositionLocalProvider(LocalGameStrings provides GameStrings.forLanguage(AppLanguage.TR)) {
                    BossConfirmOverlay(
                        stageNumber = stageNumber,
                        onConfirm = { confirmed++ },
                        onDefer = { deferred++ },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("boss_confirm_overlay").assertIsDisplayed()
        composeRule.onNodeWithText("BOSS YAKLAŞIYOR").assertIsDisplayed()
        composeRule.onNodeWithText("Evet, Gelsin").assertIsDisplayed()
        composeRule.onNodeWithText("Hayır, Bekle").assertIsDisplayed()

        val yesBounds = composeRule.onNodeWithTag("boss_confirm_yes_button").getUnclippedBoundsInRoot()
        val noBounds = composeRule.onNodeWithTag("boss_confirm_no_button").getUnclippedBoundsInRoot()
        assertTrue("Yes button height must be >= 48dp", (yesBounds.bottom - yesBounds.top).value >= 47.9f)
        assertTrue("No button height must be >= 48dp", (noBounds.bottom - noBounds.top).value >= 47.9f)

        // First choice dispatches once and locks out accidental second trigger on the same prompt
        composeRule.onNodeWithTag("boss_confirm_no_button").performClick()
        composeRule.onNodeWithTag("boss_confirm_yes_button").performClick()
        assertEquals(1, deferred)
        assertEquals(0, confirmed)

        // Fresh prompt for next stage unlocks and dispatches confirm cleanly once
        composeRule.runOnIdle { stageNumber = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("boss_confirm_yes_button").performClick()
        composeRule.onNodeWithTag("boss_confirm_no_button").performClick()
        assertEquals(1, confirmed)
        assertEquals(1, deferred)
    }

    @Test
    fun hudSummonBossButtonAndNanSafetyRenderCleanly() {
        var summoned = 0
        val state = GameUiState(
            phase = GamePhase.PLAYING,
            hp = Float.NaN,
            maxHp = 100f,
            xp = 10,
            xpToNextLevel = 100,
            comboCount = 5,
            comboTimerRatio = Float.NaN,
            stageNumber = 2,
            stageKills = 40,
            stageKillTarget = 35,
            bossSummonAvailable = true,
            bossActive = false,
            bossConfirmPromptVisible = false,
            language = AppLanguage.TR,
        )

        composeRule.setContent {
            ErgenekonTheme {
                CompositionLocalProvider(LocalGameStrings provides GameStrings.forLanguage(AppLanguage.TR)) {
                    GameHud(
                        state = state,
                        onPauseClick = {},
                        onSoundToggle = {},
                        onSummonBossClick = { summoned++ },
                    )
                }
            }
        }

        val btn = composeRule.onNodeWithTag("hud_summon_boss_button")
        btn.assertIsDisplayed()
        val bounds = btn.getUnclippedBoundsInRoot()
        assertTrue("Summon Boss button height must be >= 48dp", (bounds.bottom - bounds.top).value >= 47.9f)
        btn.performClick()
        assertEquals(1, summoned)
    }

    @Test
    fun fullEightStageCampaignWalkthroughWithoutCrashes() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)
        val engine = vm.engine

        vm.startGame(RegionId.KARA_ORMAN)
        val orderedRegions = RegionId.entries.sortedBy { it.stageNumber }
        assertEquals(8, orderedRegions.size)

        for ((idx, expectedRegion) in orderedRegions.withIndex()) {
            val expectedStage = expectedRegion.stageNumber
            assertEquals("Stage index mismatch", expectedStage, engine.currentStage)
            assertFalse("Prompt must be reset entering stage $expectedStage", engine.bossPromptPending)
            assertFalse("Deferred flag must be reset entering stage $expectedStage", engine.bossSummonDeferred)
            assertFalse("Boss must not be pre-spawned entering stage $expectedStage", engine.bossSpawned)

            // Keep player sturdy and fast-clearing across all 8 consecutive stages
            engine.player.maxHp = 5000f
            engine.player.hp = 5000f
            engine.player.invulnTimer = 20f
            engine.weaponSystem.baseDamage = 500f
            engine.weaponSystem.cooldown = 0.05f

            val remaining = (engine.stageKillTarget - engine.stageKills).coerceAtLeast(1)
            repeat(remaining) { kIdx ->
                val foe = engine.enemyPool.obtain() ?: return@repeat
                foe.init(5000 + idx * 100 + kIdx, EnemyType.KARABURA, engine.player.x + 24f, engine.player.y, 1f, false)
                foe.hp = 1f
                foe.speed = 0f
            }

            // Step until the pre-boss confirmation dialog appears
            repeat(120) {
                if (engine.bossPromptPending && engine.phase == GamePhase.PLAYING) return@repeat
                when (engine.phase) {
                    GamePhase.LEVEL_UP -> if (engine.pendingChoices.isNotEmpty()) vm.selectUpgrade(engine.pendingChoices.first())
                    GamePhase.BLESSING_SELECT -> if (engine.pendingBlessingChoices.isNotEmpty()) vm.selectBlessing(engine.pendingBlessingChoices.first())
                    GamePhase.CHEST_REWARD -> vm.dismissChestReward()
                    else -> vm.onFrame(0.02f)
                }
            }

            assertTrue("Stage $expectedStage should trigger boss prompt", engine.bossPromptPending)
            assertFalse("Active skill must be blocked while boss prompt is open on stage $expectedStage", engine.activateClassSkill())

            // Alternate defer + summon vs direct confirm across the 8 stages
            if (idx % 2 == 0) {
                vm.deferBossSpawn()
                assertTrue(engine.bossSummonDeferred)
                assertTrue(vm.uiState.value.bossSummonAvailable)
                vm.onFrame(0.04f)
                // Dismiss any level-up/blessing/chest overlay triggered on the resumed frame before tapping HUD summon
                while (engine.phase != GamePhase.PLAYING) {
                    when (engine.phase) {
                        GamePhase.LEVEL_UP -> if (engine.pendingChoices.isNotEmpty()) vm.selectUpgrade(engine.pendingChoices.first()) else break
                        GamePhase.BLESSING_SELECT -> if (engine.pendingBlessingChoices.isNotEmpty()) vm.selectBlessing(engine.pendingBlessingChoices.first()) else break
                        GamePhase.CHEST_REWARD -> vm.dismissChestReward()
                        else -> break
                    }
                }
                vm.summonBossNow()
            } else {
                vm.confirmBossSpawn()
            }

            assertTrue("Stage $expectedStage boss should be active", engine.isBossActive)
            assertEquals("Stage $expectedStage should spawn exactly 1 boss", 1, engine.enemyPool.active.count { it.isBoss })

            // Defeat boss cleanly and verify stage-clear transition & presentation metadata
            val boss = engine.bossController.activeBoss!!
            val spec = BossPresentationCatalog.forRegion(expectedRegion)
            assertEquals(expectedRegion, spec.regionId)
            val envCfg = RegionEnvironmentCatalog.forRegion(expectedRegion)
            assertTrue("Stage $expectedStage lightBeamAlpha cap", envCfg.lightBeamAlpha in 0f..0.075f)
            assertTrue("Stage $expectedStage ambientOverlayAlpha cap", envCfg.ambientOverlayAlpha in 0f..0.07f)

            // Apply lethal burn finish while stepping combat simulation
            boss.hp = 1f
            boss.applyBurn(dps = 500f, duration = 2f)
            boss.burnTickTimer = 0.01f

            repeat(90) {
                if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
                when (engine.phase) {
                    GamePhase.LEVEL_UP -> if (engine.pendingChoices.isNotEmpty()) vm.selectUpgrade(engine.pendingChoices.first())
                    GamePhase.BLESSING_SELECT -> if (engine.pendingBlessingChoices.isNotEmpty()) vm.selectBlessing(engine.pendingBlessingChoices.first())
                    GamePhase.RELIC_SELECT -> if (engine.pendingRelicChoices.isNotEmpty()) vm.selectRegionalRelic(engine.pendingRelicChoices.first())
                    GamePhase.CHEST_REWARD -> vm.dismissChestReward()
                    else -> vm.onFrame(0.03f)
                }
            }

            assertEquals("Stage $expectedStage must reach STAGE_CLEAR", GamePhase.STAGE_CLEAR, engine.phase)
            assertTrue("HUD hp must be finite after stage $expectedStage", vm.uiState.value.hp.isFinite())
            assertTrue("HUD bossHp must be finite after stage $expectedStage", vm.uiState.value.bossHp.isFinite())

            if (expectedStage < 8) {
                vm.proceedToNextStage()
            } else {
                assertTrue("Stage 8 must mark campaign final victory", vm.uiState.value.isCampaignFinalVictory)
            }
        }
    }

    @Test
    fun allSpecialModesAndNanProgressBarsRunCleanly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)

        // All Ancestors' Trials
        for (trial in TrialId.entries) {
            vm.startTrial(trial)
            vm.engine.player.maxHp = 5000f
            vm.engine.player.hp = 5000f
            repeat(20) {
                if (vm.engine.phase == GamePhase.PLAYING) {
                    vm.onFrame(0.03f)
                } else if (vm.engine.phase == GamePhase.LEVEL_UP && vm.engine.pendingChoices.isNotEmpty()) {
                    vm.selectUpgrade(vm.engine.pendingChoices.first())
                }
            }
            assertTrue("Trial ${trial.name} hp must remain finite", vm.uiState.value.hp.isFinite())
            vm.returnToMenu()
        }

        // Endless mode smoke
        vm.startEndless()
        vm.engine.player.maxHp = 5000f
        vm.engine.player.hp = 5000f
        repeat(25) {
            if (vm.engine.phase == GamePhase.PLAYING) {
                vm.onFrame(0.03f)
            }
        }
        assertTrue("Endless mode hp must remain finite", vm.uiState.value.hp.isFinite())

        // TurkicProgressBar must never throw on NaN / Infinity
        composeRule.setContent {
            ErgenekonTheme {
                TurkicProgressBar(fraction = Float.NaN)
            }
        }
        composeRule.waitForIdle()
    }
}
