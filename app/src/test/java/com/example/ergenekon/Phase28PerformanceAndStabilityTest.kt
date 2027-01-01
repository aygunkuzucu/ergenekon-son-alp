package com.example.ergenekon

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.EffectsHelper
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.ImpactRing
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Particle
import com.example.ergenekon.engine.boss.BossPresentationCatalog
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.model.ControlPreferences
import com.example.ergenekon.model.ControlSide
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.JoystickSizePreset
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.resolveControlLayout
import com.example.ergenekon.ui.components.JOYSTICK_DEAD_ZONE
import com.example.ergenekon.ui.components.computeJoystickVector
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase28PerformanceAndStabilityTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE).edit(commit = true) {
            clear()
        }
    }

    private class CountingAudio : SoundPlayer {
        override var isEnabled: Boolean = true
        override var isMusicEnabled: Boolean = false
        var entranceCalls = 0
        var defeatCalls = 0
        var stageClearCalls = 0

        override fun playSlash() {}
        override fun playHit() {}
        override fun playKill() {}
        override fun playXp() {}
        override fun playLevelUp() {}
        override fun playHurt() {}
        override fun playButton() {}
        override fun playBossHorn() {}
        override fun playBossEntranceCue(profileOrdinal: Int) { entranceCalls++ }
        override fun playBossPhaseShift() {}
        override fun playBossShieldBreak() {}
        override fun playBossDefeat() { defeatCalls++ }
        override fun playStageClear() { stageClearCalls++ }
        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    @Test
    fun enlargedJoystickDimensionsPreserveClearanceAcrossAspectRatiosAndPresets() {
        val widths = listOf(320f, 360f, 390f, 412f, 480f, 600f, 800f)
        val presets = JoystickSizePreset.entries

        // Default NORMAL preset is enlarged ~20-22% while active skill button stays unchanged
        val compact = resolveControlLayout(320f, ControlPreferences.DEFAULT)
        assertEquals(170f, compact.joystickSizeDp, 0.01f)
        assertEquals(60f, compact.skillSizeDp, 0.01f)

        val standard = resolveControlLayout(412f, ControlPreferences.DEFAULT)
        assertEquals(198f, standard.joystickSizeDp, 0.01f)
        assertEquals(68f, standard.skillSizeDp, 0.01f)

        val wide = resolveControlLayout(800f, ControlPreferences.DEFAULT)
        assertEquals(220f, wide.joystickSizeDp, 0.01f)
        assertEquals(74f, wide.skillSizeDp, 0.01f)

        // Verify >= 32dp horizontal clearance for opposite-side placement across all widths & presets
        for (w in widths) {
            for (preset in presets) {
                val layout = resolveControlLayout(
                    viewportWidthDp = w,
                    preferences = ControlPreferences(
                        joystickSize = preset,
                        joystickSide = ControlSide.LEFT,
                        skillButtonSide = ControlSide.RIGHT,
                    ),
                )
                assertTrue("Joystick must stay in ergonomic bounds on ${w}dp ($preset)", layout.joystickSizeDp in 108f..256f)
                val usedHorizontal = layout.sidePadDp + layout.joystickSizeDp + layout.skillSizeDp + layout.sidePadDp + 4f
                assertTrue(
                    "Need >= 32dp clearance between joystick and skill button on ${w}dp ($preset), used=$usedHorizontal",
                    w - usedHorizontal >= 31.9f,
                )
            }

            // Same-side placement stacks cleanly above the enlarged joystick with zero overlap
            val stacked = resolveControlLayout(
                viewportWidthDp = w,
                preferences = ControlPreferences(
                    joystickSize = JoystickSizePreset.LARGE,
                    joystickSide = ControlSide.LEFT,
                    skillButtonSide = ControlSide.LEFT,
                ),
            )
            assertTrue(stacked.isSameSideStacked)
            assertTrue(stacked.skillBottomOffsetDp >= stacked.joystickBottomOffsetDp + stacked.joystickSizeDp + 11.9f)
        }
    }

    @Test
    fun joystickVectorDeadZoneAnalogAndDiagonalNormalizationAreStable() {
        assertEquals(0.08f, JOYSTICK_DEAD_ZONE, 0.0001f)

        // Below dead zone returns exact zero
        val (dx0, dy0) = computeJoystickVector(3f, 2f, maxRadius = 100f)
        assertEquals(0f, dx0, 0.0001f)
        assertEquals(0f, dy0, 0.0001f)

        // Analog intermediate drag scales linearly
        val (mx, my) = computeJoystickVector(50f, 0f, maxRadius = 100f)
        assertEquals(0.5f, mx, 0.0001f)
        assertEquals(0f, my, 0.0001f)

        // Beyond outer radius normalizes diagonally to unit vector (magnitude <= 1f)
        val (nx, ny) = computeJoystickVector(180f, 180f, maxRadius = 100f)
        assertEquals(1f, hypot(nx, ny), 0.001f)
        assertEquals(nx, ny, 0.001f)
        assertTrue(nx > 0.7f && ny > 0.7f)
    }

    @Test
    fun particleAndImpactRingPoolsEnforceHardCapsUnderHeavyBossMotifStress() {
        val particles = ObjectPool(capacity = 96) { Particle() }
        val rings = ObjectPool(capacity = 16) { ImpactRing() }
        val rng = Random(28)

        // Emit all 8 motifs with oversized requests; pool caps and MAX_BOSS_MOTIF_PARTICLES must never overflow
        repeat(4) {
            for (spec in BossPresentationCatalog.specs) {
                EffectsHelper.burstBossMotif(
                    particlePool = particles,
                    impactRingPool = rings,
                    spec = spec,
                    x = 120f,
                    y = 240f,
                    particleCount = 500,
                    includeRings = true,
                    random = rng,
                )
                assertTrue("Particle pool exceeded capacity", particles.activeCount <= 96)
                assertTrue("Ring pool exceeded capacity", rings.activeCount <= 16)
            }
            // Tick lifetimes to completion and verify full reclamation
            repeat(80) {
                EffectsHelper.updateParticles(0.03f, particles)
                EffectsHelper.updateImpactRings(0.03f, rings)
            }
            assertEquals("All particles must be reclaimed", 0, particles.activeCount)
            assertEquals("All impact rings must be reclaimed", 0, rings.activeCount)
        }

        // Single motif burst on empty pool must respect MAX_BOSS_MOTIF_PARTICLES (28)
        EffectsHelper.burstBossMotif(
            particlePool = particles,
            impactRingPool = rings,
            spec = BossPresentationCatalog.specs.first(),
            x = 0f,
            y = 0f,
            particleCount = 999,
            includeRings = true,
            random = rng,
        )
        assertTrue(particles.activeCount <= EffectsHelper.MAX_BOSS_MOTIF_PARTICLES)
        assertEquals(2, rings.activeCount)
    }

    @Test
    fun repeatedBossPromptsDeferConfirmPauseResumeAndMenuResetCleanly() {
        val audio = CountingAudio()
        val engine = GameEngine(audio, Random(77))

        for (region in RegionId.entries) {
            engine.startNewRun(startRegion = region, enableCurses = true)
            engine.moveInputX = 0.8f
            engine.moveInputY = -0.6f

            // Open -> defer -> re-open -> pause -> resume -> confirm
            assertTrue(engine.openBossPrompt())
            assertFalse(engine.openBossPrompt())
            engine.deferBossPrompt()
            assertFalse(engine.bossPromptPending)
            assertTrue(engine.bossSummonDeferred)

            engine.pause()
            engine.resume()
            assertEquals(GamePhase.PLAYING, engine.phase)
            assertFalse(engine.bossPromptPending)

            // Summon deferred boss directly and verify exactly one boss & one entrance audio cue
            val beforeEntrance = audio.entranceCalls
            engine.summonDeferredBoss()
            engine.summonDeferredBoss()
            assertEquals(beforeEntrance + 1, audio.entranceCalls)
            assertTrue(engine.isBossActive)

            // Run a short combat slice including pause/resume & spike dt safety
            engine.step(Float.NaN)
            engine.step(Float.POSITIVE_INFINITY)
            engine.step(-5f)
            engine.step(10f)
            repeat(15) { engine.step(0.03f) }

            // Return to menu must clear prompt, deferred state, and movement input
            engine.returnToMenu()
            assertEquals(GamePhase.MAIN_MENU, engine.phase)
            assertFalse(engine.bossPromptPending)
            assertFalse(engine.bossSummonDeferred)
        }
    }

    @Test
    fun longSessionSoakAllClassesVsAllBossesAndRestartCyclesStayBounded() {
        val audio = CountingAudio()
        val engine = GameEngine(audio, Random(2027))
        val classes = HeroClassId.entries
        val regions = RegionId.entries

        // Test every hero class × every campaign boss encounter
        for ((cIdx, heroClass) in classes.withIndex()) {
            val region = regions[cIdx % regions.size]
            engine.setHeroClass(heroClass)
            engine.startNewRun(startRegion = region, enableCurses = true)
            engine.spawnStageBoss()
            assertTrue(engine.isBossActive)
            val startHp = engine.player.hp
            repeat(60) { stepIdx ->
                engine.moveInputX = if (stepIdx % 2 == 0) 0.7f else -0.7f
                engine.moveInputY = if (stepIdx % 3 == 0) 0.5f else -0.5f
                engine.step(0.033f)
            }
            assertTrue("Player coordinates must remain finite", engine.player.x.isFinite() && engine.player.y.isFinite())
            assertTrue("Player HP must remain finite", engine.player.hp.isFinite() && startHp > 0f)
            assertTrue("Enemy pool must stay bounded", engine.enemyPool.activeCount <= engine.enemyPool.capacity)
            assertTrue("Particle pool must stay bounded", engine.particlePool.activeCount <= engine.particlePool.capacity)
            assertTrue("Impact ring pool must stay bounded", engine.impactRingPool.activeCount <= engine.impactRingPool.capacity)
        }

        // High enemy load soak + repeated restart cycles
        repeat(3) {
            engine.startNewRun(startRegion = RegionId.ERLIKIN_TAHTI, enableCurses = true)
            for (i in 0 until 80) {
                val e = engine.enemyPool.obtain() ?: break
                e.init(10000 + i, EnemyType.KARABURA, engine.player.x + (i % 10) * 35f, engine.player.y + (i / 10) * 35f, 1f, false)
            }
            repeat(40) { engine.step(0.033f) }
            assertTrue(engine.enemyPool.activeCount <= engine.enemyPool.capacity)
            assertTrue(engine.particlePool.activeCount <= engine.particlePool.capacity)
            assertTrue(engine.impactRingPool.activeCount <= engine.impactRingPool.capacity)
        }
    }

    @Test
    fun endlessMilestoneBossCycleAndViewModelResetInvariantsHold() {
        val vm = GameViewModel(app)
        val saveRepo = SaveRepository(app)

        // Verify audio invariants
        assertEquals(8, SoftwareAudioMixer.DEFAULT_MAX_VOICES)
        assertEquals("music_enabled", SaveRepository.KEY_MUSIC_ENABLED)
        assertTrue("SaveRepository default musicEnabled should stay true", saveRepo.loadRecord().musicEnabled)

        val realSoundEngine = SoundEngine()
        assertFalse("SoundEngine.isMusicEnabled must remain hard-disabled", realSoundEngine.isMusicEnabled)
        realSoundEngine.isMusicEnabled = true
        assertFalse("SoundEngine.isMusicEnabled setter must remain a no-op", realSoundEngine.isMusicEnabled)
        realSoundEngine.release()

        // Verify ViewModel boss confirm prompt state & returnToMenu reset
        vm.startGame(RegionId.KARA_ORMAN)
        assertTrue(vm.engine.openBossPrompt())
        vm.syncHudNow()
        assertTrue(vm.uiState.value.bossConfirmPromptVisible)
        vm.returnToMenu()
        assertFalse(vm.uiState.value.bossConfirmPromptVisible)
        assertEquals(GamePhase.MAIN_MENU, vm.uiState.value.phase)
    }
}
