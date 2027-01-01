package com.example.ergenekon

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.BossPresentationCatalog
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.ControlPreferences
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.renderer.RegionEnvironmentCatalog
import com.example.ergenekon.ui.components.GameHud
import com.example.ergenekon.ui.components.JOYSTICK_DEAD_ZONE
import com.example.ergenekon.ui.components.StageClearOverlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase26BossPresentationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE).edit(commit = true) {
            clear()
        }
    }

    private class RecordingSoundPlayer : SoundPlayer {
        override var isEnabled: Boolean = true
        override var isMusicEnabled: Boolean = false
        val entranceCues = mutableListOf<Int>()
        var phaseShiftCalls = 0
        var shieldBreakCalls = 0
        var bossDefeatCalls = 0
        var shieldStrikeCalls = 0
        var stageClearCalls = 0

        override fun playSlash() {}
        override fun playHit() {}
        override fun playKill() {}
        override fun playXp() {}
        override fun playLevelUp() {}
        override fun playHurt() {}
        override fun playButton() {}
        override fun playBossHorn() {}
        override fun playBossEntranceCue(profileOrdinal: Int) { entranceCues.add(profileOrdinal) }
        override fun playBossShieldBreak() { shieldBreakCalls++ }
        override fun playBossPhaseShift() { phaseShiftCalls++ }
        override fun playBossDefeat() { bossDefeatCalls++ }
        override fun playShieldStrike() { shieldStrikeCalls++ }
        override fun playStageClear() { stageClearCalls++ }
        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    @Test
    fun allEightBossesHaveUniqueIdentityInTurkishAndEnglish() {
        val specs = BossPresentationCatalog.specs
        assertEquals(8, specs.size)
        assertEquals(RegionId.entries.toSet(), specs.map { it.regionId }.toSet())
        assertEquals(
            BossProfile.entries.filter { it != BossProfile.STANDARD_STAGE_BOSS }.toSet(),
            specs.map { it.profile }.toSet(),
        )
        assertEquals(8, specs.map { it.motif }.toSet().size)
        assertEquals(8, specs.map { it.nameTr }.toSet().size)
        assertEquals(8, specs.map { it.nameEn }.toSet().size)
        assertEquals(8, specs.map { it.titleTr }.toSet().size)
        assertEquals(8, specs.map { it.titleEn }.toSet().size)

        // Ensure phase names are unique per boss and non-blank across TR and EN
        specs.forEach { spec ->
            assertEquals(3, listOf(spec.phase1Tr, spec.phase2Tr, spec.phase3Tr).toSet().size)
            assertEquals(3, listOf(spec.phase1En, spec.phase2En, spec.phase3En).toSet().size)
            assertSame(spec, BossPresentationCatalog.forProfile(spec.profile))
            assertSame(spec, BossPresentationCatalog.forRegion(spec.regionId))
            assertTrue(spec.displayName(AppLanguage.TR).isNotBlank())
            assertTrue(spec.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(spec.displayTitle(AppLanguage.TR).isNotBlank())
            assertTrue(spec.displayTitle(AppLanguage.EN).isNotBlank())
            assertTrue(spec.entranceShake <= GameConfig.MAX_SCREEN_SHAKE)
            assertTrue(spec.phaseShiftShake <= GameConfig.MAX_SCREEN_SHAKE)
            assertTrue(spec.defeatShake <= GameConfig.MAX_SCREEN_SHAKE)
            assertTrue(spec.entranceFlashAlpha <= 0.40f)
            assertTrue(spec.phaseFlashAlpha <= 0.40f)
            assertTrue(spec.defeatFlashAlpha <= 0.40f)
            assertTrue(spec.entranceParticleCount in 1..28)
            assertTrue(spec.phaseParticleCount in 1..28)
            assertTrue(spec.defeatParticleCount in 1..28)
            assertTrue(spec.defeatVictoryDelaySec in 0.50f..0.90f)
        }
    }

    @Test
    fun bossEntranceFiresExactOnceAndUsesRegionalAudioCue() {
        val audio = RecordingSoundPlayer()
        val engine = GameEngine(audio)
        engine.startNewRun(startRegion = RegionId.BUZUL_YAYLASI)

        engine.spawnStageBoss()
        assertTrue(engine.isBossActive)
        assertTrue(engine.bossEntranceDispatched)
        assertEquals(BossProfile.BUZUL_CADISI, engine.activeBossProfile)
        assertEquals(listOf(BossProfile.BUZUL_CADISI.ordinal), audio.entranceCues)
        assertTrue(engine.bossBannerTimer > 0f)
        assertTrue(engine.particlePool.activeCount <= engine.particlePool.capacity)
        assertTrue(engine.impactRingPool.activeCount <= engine.impactRingPool.capacity)

        // Repeated spawn attempt must be a strict no-op
        engine.spawnStageBoss()
        assertEquals(1, audio.entranceCues.size)
    }

    @Test
    fun endlessMilestoneBossUsesMilestoneRegionProfile() {
        val audio = RecordingSoundPlayer()
        val engine = GameEngine(audio)
        engine.startEndlessRun()

        engine.spawnEndlessMilestoneBoss(RegionId.KUL_DAGLARI)
        assertTrue(engine.isBossActive)
        assertEquals(BossProfile.KOR_EJDERHASI, engine.activeBossProfile)
        assertEquals(listOf(BossProfile.KOR_EJDERHASI.ordinal), audio.entranceCues)

        engine.spawnEndlessMilestoneBoss(RegionId.ERLIKIN_TAHTI)
        assertEquals(1, audio.entranceCues.size)
    }

    @Test
    fun phaseTransitionRejectsDuplicatePhaseEvents() {
        val audio = RecordingSoundPlayer()
        val engine = GameEngine(audio)
        engine.startNewRun(startRegion = RegionId.KARA_ORMAN)
        engine.spawnStageBoss()

        val cb = engine.bossController.callbacks!!
        cb.onPhaseTransition(BossPhase.PHASE_2_BLOOD_MOON, 0f, 0f)
        assertEquals(1, audio.phaseShiftCalls)

        // Duplicate Phase 2 or regressed Phase 1 event must be rejected
        cb.onPhaseTransition(BossPhase.PHASE_2_BLOOD_MOON, 0f, 0f)
        cb.onPhaseTransition(BossPhase.PHASE_1_IRON_HUNTER, 0f, 0f)
        assertEquals(1, audio.phaseShiftCalls)

        // Phase 3 advances cleanly once
        cb.onPhaseTransition(BossPhase.PHASE_3_ANCIENT_FURY, 0f, 0f)
        cb.onPhaseTransition(BossPhase.PHASE_3_ANCIENT_FURY, 0f, 0f)
        assertEquals(2, audio.phaseShiftCalls)
    }

    @Test
    fun shieldBreakAndBlockedFeedbackRespectPoolsAndCooldown() {
        val audio = RecordingSoundPlayer()
        val engine = GameEngine(audio)
        engine.startNewRun(startRegion = RegionId.BUZUL_YAYLASI)
        engine.spawnStageBoss()
        val boss = engine.enemyPool.active.first { it.isBoss }

        val cb = engine.bossController.callbacks!!
        cb.onIceShieldBroken(boss.x, boss.y)
        assertTrue(engine.bossShieldBrokenFlash > 0f)
        assertEquals(1, audio.shieldBreakCalls)

        cb.onEchoShieldBroken(boss.x, boss.y)
        assertEquals(2, audio.shieldBreakCalls)

        // Blocked feedback cooldown gates rapid spam
        engine.emitBossBlockedFeedback(boss)
        engine.emitBossBlockedFeedback(boss)
        assertEquals(1, audio.shieldStrikeCalls)
        assertTrue(engine.particlePool.activeCount <= engine.particlePool.capacity)
        assertTrue(engine.impactRingPool.activeCount <= engine.impactRingPool.capacity)
        assertTrue(engine.damageTextPool.activeCount <= engine.damageTextPool.capacity)

        // After advancing past 0.40s cooldown (using clamped frame steps), blocked feedback emits again
        repeat(10) { engine.step(0.05f) }
        engine.emitBossBlockedFeedback(boss)
        assertEquals(2, audio.shieldStrikeCalls)
    }

    @Test
    fun bossDefeatFiresOnceAndPauseFreezesPresentationTimers() {
        val audio = RecordingSoundPlayer()
        val engine = GameEngine(audio)
        engine.startNewRun(startRegion = RegionId.ERLIKIN_TAHTI)
        engine.spawnStageBoss()
        val boss = engine.enemyPool.active.first { it.isBoss }

        val bannerBeforePause = engine.bossBannerTimer
        engine.pause()
        engine.step(0.25f)
        assertEquals(bannerBeforePause, engine.bossBannerTimer, 0.0001f)

        engine.resume()
        engine.step(0.10f)
        assertTrue(engine.bossBannerTimer < bannerBeforePause)

        var stageClearCount = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = { _ -> },
            onChestReward = { _ -> },
            onStageClear = { stageClearCount++ },
        )

        // Trigger defeat through boss callback and boss HP zero
        engine.bossController.callbacks?.onBossDefeated(boss.x, boss.y)
        val defeatDelay = BossPresentationCatalog.forProfile(BossProfile.ERLIK_HAN).defeatVictoryDelaySec
        assertEquals(defeatDelay, engine.bossDefeatTimer, 0.001f)
        assertEquals(1, audio.bossDefeatCalls)

        // Lifecycle pause freezes defeat timer cleanly
        engine.pause()
        engine.step(0.20f)
        assertEquals(defeatDelay, engine.bossDefeatTimer, 0.001f)
        engine.resume()

        // Defeat the boss legitimately through the player's sabre slash
        engine.returnToMenu()
        engine.startNewRun(startRegion = RegionId.ERLIKIN_TAHTI)
        engine.spawnStageBoss()
        val liveBoss = engine.enemyPool.active.first { it.isBoss }
        liveBoss.x = engine.player.x + 28f
        liveBoss.y = engine.player.y
        liveBoss.hp = 1f
        liveBoss.speed = 0f
        repeat(40) {
            if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
            if (engine.phase == GamePhase.LEVEL_UP && engine.pendingChoices.isNotEmpty()) {
                engine.selectUpgrade(engine.pendingChoices.first())
                return@repeat
            }
            if (engine.phase == GamePhase.BLESSING_SELECT && engine.pendingBlessingChoices.isNotEmpty()) {
                engine.selectBlessing(engine.pendingBlessingChoices.first())
                return@repeat
            }
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                return@repeat
            }
            liveBoss.x = engine.player.x + 28f
            liveBoss.y = engine.player.y
            engine.step(0.04f)
        }
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, stageClearCount)
        assertEquals(1, audio.stageClearCalls)
        assertEquals(2, audio.bossDefeatCalls)
        assertFalse(engine.bossEntranceDispatched)
        assertFalse(engine.isBossActive)
    }

    @Test
    fun lifecycleTransitionsCleanAllBossPresentationState() {
        val audio = RecordingSoundPlayer()
        val engine = GameEngine(audio)
        engine.startNewRun(startRegion = RegionId.KARA_ORMAN)
        engine.spawnStageBoss()
        engine.bossController.callbacks?.onIceShieldBroken(0f, 0f)
        assertTrue(engine.bossEntranceDispatched)
        assertTrue(engine.bossShieldBrokenFlash > 0f)

        engine.advanceToNextStage()
        assertFalse(engine.bossEntranceDispatched)
        assertEquals(0f, engine.bossDefeatTimer, 0.0001f)
        assertEquals(0f, engine.bossShieldBrokenFlash, 0.0001f)

        engine.spawnStageBoss()
        assertTrue(engine.bossEntranceDispatched)
        engine.returnToMenu()
        assertFalse(engine.bossEntranceDispatched)
        assertEquals(0f, engine.bossDefeatTimer, 0.0001f)
        assertEquals(0f, engine.bossShieldBrokenFlash, 0.0001f)
    }

    @Test
    fun allFourHeroClassesCanEngageAllEightBosses() {
        val audio = RecordingSoundPlayer()
        val engine = GameEngine(audio)
        HeroClassId.entries.forEach { heroClass ->
            RegionId.entries.forEach { region ->
                engine.setHeroClass(heroClass)
                engine.startNewRun(startRegion = region)
                engine.spawnStageBoss()
                val expectedSpec = BossPresentationCatalog.forRegion(region)
                assertEquals(expectedSpec.profile, engine.activeBossProfile)
                assertTrue(engine.isBossActive)
                engine.step(0.05f)
                assertTrue(engine.particlePool.activeCount <= engine.particlePool.capacity)
                assertTrue(engine.impactRingPool.activeCount <= engine.impactRingPool.capacity)
            }
        }
    }

    @Test
    fun soundEngineBossCuesRunSafelyWithoutMusicEnabled() {
        val engine = SoundEngine(initialEnabled = false, initialMusicEnabled = true, context = app)
        assertFalse(engine.isMusicEnabled)
        for (i in -1..10) {
            engine.playBossEntranceCue(i)
        }
        engine.playBossShieldBreak()
        engine.release()
    }

    @Test
    fun bossHudAndBannersRenderRegionalIdentityShieldAndLowHpState() {
        val state = GameUiState(
            phase = GamePhase.PLAYING,
            stageNumber = RegionId.BUZUL_YAYLASI.stageNumber,
            bossActive = true,
            bossProfile = BossProfile.BUZUL_CADISI,
            bossHp = 180f,
            bossMaxHp = 1000f,
            bossPhase = 2,
            bossBannerTimer = 2.0f,
            bossShieldActive = true,
            bossShieldHp = 120f,
            bossShieldMaxHp = 200f,
            bossShieldBrokenFlash = 0.25f,
            language = AppLanguage.TR,
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalGameStrings provides GameStrings.forLanguage(AppLanguage.TR)) {
                GameHud(
                    state = state,
                    onPauseClick = {},
                    onSoundToggle = {},
                )
            }
        }
        composeRule.onNodeWithTag("hud_boss_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_boss_phase_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_boss_low_hp_tag").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_boss_shield_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_boss_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_boss_banner", useUnmergedTree = true).assertExists()
    }

    @Test
    fun bossPhaseBannerAndStageClearBossBadgeRenderCorrectly() {
        val phaseState = GameUiState(
            phase = GamePhase.PLAYING,
            stageNumber = RegionId.ERLIKIN_TAHTI.stageNumber,
            bossActive = true,
            bossProfile = BossProfile.ERLIK_HAN,
            bossHp = 300f,
            bossMaxHp = 1000f,
            bossPhase = 3,
            bossBannerTimer = 0f,
            bossPhaseBannerTimer = 1.5f,
            language = AppLanguage.EN,
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalGameStrings provides GameStrings.forLanguage(AppLanguage.EN)) {
                GameHud(state = phaseState, onPauseClick = {}, onSoundToggle = {})
            }
        }
        composeRule.onNodeWithTag("hud_boss_phase_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_boss_phase_banner").assertTextContains("FINAL CATACLYSM", substring = true)
    }

    @Test
    fun stageClearOverlayShowsDefeatedBossBadgeAndFirstClearReward() {
        val clearState = GameUiState(
            phase = GamePhase.STAGE_CLEAR,
            stageNumber = RegionId.KUL_DAGLARI.stageNumber,
            clearedStageGold = 180,
            clearedStageWasFirstClear = true,
            language = AppLanguage.EN,
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalGameStrings provides GameStrings.forLanguage(AppLanguage.EN)) {
                StageClearOverlay(
                    state = clearState,
                    onNextStage = {},
                    onMainMenu = {},
                )
            }
        }
        composeRule.onNodeWithTag("stage_clear_defeated_boss_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("stage_clear_reward_banner").assertIsDisplayed()
    }

    @Test
    fun phase21To25RegressionInvariantsRemainIntact() {
        // Phase 21: Music permanently disabled in SoundEngine, 8-voice mixer, default save pref true
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true, context = app)
        assertFalse(sound.isMusicEnabled)
        sound.release()
        assertEquals(8, SoftwareAudioMixer.DEFAULT_MAX_VOICES)
        assertTrue(SaveRepository(app).loadRecord().musicEnabled)

        // Phase 22: Screen shake cap
        assertTrue(GameConfig.MAX_SCREEN_SHAKE <= 12f)

        // Phase 23.1: EnvironmentAtlas & light budget
        assertEquals(8, RegionEnvironmentCatalog.MAX_LIT_TORCHES)
        assertTrue(EnvironmentAtlas::class.java.simpleName.isNotEmpty())

        // Phase 25: Controls & tutorial persistence defaults
        assertEquals(0.08f, JOYSTICK_DEAD_ZONE, 0.0001f)
        assertEquals(ControlPreferences.DEFAULT, SaveRepository(app).loadRecord().controlPreferences)
        assertFalse(SaveRepository(app).loadRecord().tutorialCompleted)
    }
}
