package com.example.ergenekon

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import android.media.AudioFocusRequest
import android.media.AudioManager
import com.example.ergenekon.audio.AndroidAudioSystemBridge
import com.example.ergenekon.audio.AudioInterruptSink
import com.example.ergenekon.audio.AudioRouteState
import com.example.ergenekon.audio.FocusPlatformAdapter
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.MasteryTrialId
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.renderer.EnvironmentRenderCache
import com.example.ergenekon.renderer.RegionEnvironmentCatalog
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase22VisualReadabilityAndPerformanceTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun allEightRegionsMeetReadabilityContrastAndRestrainedGlowThresholds() {
        val playerCyanLum = relativeLuminance(0xFF22D3EE)
        val goldTelegraphLum = relativeLuminance(0xFFFACC15)
        val crimsonDangerLum = relativeLuminance(0xFFFF4D6D)

        for (regionId in RegionId.entries) {
            val cfg = RegionEnvironmentCatalog.forRegion(regionId)
            val baseLum = relativeLuminance(cfg.floorBaseHex)
            val midLum = relativeLuminance(cfg.floorMidHex)

            // Player, gold loot/telegraphs, and crimson boss danger zones must stay unmistakably clear
            assertTrue(
                "$regionId player contrast too low",
                contrastRatio(playerCyanLum, baseLum) >= 7.0,
            )
            assertTrue(
                "$regionId gold telegraph contrast too low",
                contrastRatio(goldTelegraphLum, baseLum) >= 8.0,
            )
            assertTrue(
                "$regionId crimson danger contrast too low",
                contrastRatio(crimsonDangerLum, baseLum) >= 4.0,
            )
            assertTrue(
                "$regionId floor tonal step should stay subtle (mid >= base)",
                midLum >= baseLum,
            )

            // Restrained fog, beam, ambient overlay, and localized prop glow alphas
            assertTrue("$regionId fogAlpha exceeded cap", cfg.fogAlpha in 0.0f..0.085f)
            assertTrue("$regionId lightBeamAlpha exceeded cap", cfg.lightBeamAlpha in 0.0f..0.075f)
            assertTrue("$regionId ambientOverlayAlpha exceeded cap", cfg.ambientOverlayAlpha in 0.0f..0.07f)

            val glowOuterAlpha = alphaFraction(cfg.glowOuterHex)
            val glowInnerAlpha = alphaFraction(cfg.glowInnerHex)
            assertTrue("$regionId glowOuterAlpha too bright: $glowOuterAlpha", glowOuterAlpha <= 0.16f)
            assertTrue("$regionId glowInnerAlpha too bright: $glowInnerAlpha", glowInnerAlpha <= 0.28f)
        }

        // Verify hue-matched regions (volcanic/throne/swamp/frost) keep extra headroom for telegraphs
        assertTrue(alphaFraction(RegionEnvironmentCatalog.forRegion(RegionId.KUL_DAGLARI).glowInnerHex) <= 0.22f)
        assertTrue(alphaFraction(RegionEnvironmentCatalog.forRegion(RegionId.ERLIKIN_TAHTI).glowInnerHex) <= 0.21f)
        assertTrue(alphaFraction(RegionEnvironmentCatalog.forRegion(RegionId.UNUTULMUS_BATAKLIK).glowOuterHex) <= 0.13f)
        assertTrue(alphaFraction(RegionEnvironmentCatalog.forRegion(RegionId.BUZUL_YAYLASI).glowInnerHex) <= 0.20f)
    }

    @Test
    fun environmentAtlasAndRenderCacheReuseAssetsWithoutDuplication() {
        val atlas = EnvironmentAtlas()
        val cache = EnvironmentRenderCache()

        for (regionId in RegionId.entries) {
            val first = atlas.forRegion(regionId)
            val second = atlas.forRegion(regionId)
            assertSame(first, second)
            assertSame(first.wallTile, second.wallTile)
            assertEquals(32, first.wallTile.width)
            assertEquals(32, first.wallTile.height)
            for (v in 0 until 4) {
                assertSame(first.floorTiles[v], second.floorTiles[v])
                assertSame(first.props[v], second.props[v])
            }

            // Cached sky & preview sky brushes stay stable for the same viewport dimensions
            val skyA = cache.skyBrush(regionId, 1080f)
            val skyB = cache.skyBrush(regionId, 1080f)
            assertSame(skyA, skyB)

            val prevA = cache.previewSkyBrush(regionId, 100f)
            val prevB = cache.previewSkyBrush(regionId, 100f)
            assertSame(prevA, prevB)

            // Hoisted static arrays stay fixed-size and identical across calls
            assertEquals(4, cache.wallCornerOffsets.size)
            assertEquals(3, cache.previewPropXFractions.size)
            assertEquals(3, cache.previewPropVariants.size)
        }

        // Changing viewport height rebuilds sky brushes cleanly without keeping stale sizes
        val oldBrush = cache.skyBrush(RegionId.KARA_ORMAN, 1080f)
        val newBrush = cache.skyBrush(RegionId.KARA_ORMAN, 1920f)
        assertNotSame(oldBrush, newBrush)
    }

    @Test
    fun cameraShakeIsClampedAndClearedOnPauseGameOverAndStageClear() {
        val vm = GameViewModel(app)
        vm.startGame(RegionId.KARA_ORMAN)

        // Heavy boss/combo shake never exceeds MAX_SCREEN_SHAKE
        vm.engine.bossController.callbacks?.onScreenShake(28f)
        assertTrue(
            "Shake exceeded MAX_SCREEN_SHAKE: ${vm.engine.screenShake}",
            vm.engine.screenShake <= GameConfig.MAX_SCREEN_SHAKE,
        )
        assertEquals(GameConfig.MAX_SCREEN_SHAKE, vm.engine.screenShake, 0.001f)

        // Non-finite shake inputs are safely ignored
        vm.engine.bossController.callbacks?.onScreenShake(Float.NaN)
        vm.engine.bossController.callbacks?.onScreenShake(Float.POSITIVE_INFINITY)
        assertTrue(vm.engine.screenShake.isFinite())
        assertEquals(GameConfig.MAX_SCREEN_SHAKE, vm.engine.screenShake, 0.001f)

        // Pause immediately clears shake to eliminate frozen-frame jitter
        vm.pauseGame()
        assertEquals(GamePhase.PAUSED, vm.engine.phase)
        assertEquals(0f, vm.engine.screenShake, 0f)

        // Resume + shake + real game over clears shake
        vm.resumeGame()
        vm.engine.bossController.callbacks?.onScreenShake(9.5f)
        assertTrue(vm.engine.screenShake > 0f)
        vm.engine.player.hp = 0f
        vm.onFrame(0.05f)
        assertEquals(GamePhase.GAME_OVER, vm.engine.phase)
        assertEquals(0f, vm.engine.screenShake, 0f)

        // Stage clear (real Mastery Trial victory) clears shake
        vm.engine.setHeroClass(HeroClassId.WARRIOR, legendaryMod = null)
        vm.engine.startMasteryTrialRun(MasteryTrialId.WARRIOR_IRON_WALL, TrialDifficulty.STANDARD)
        vm.engine.bossController.callbacks?.onScreenShake(10f)
        vm.engine.masteryTrialController.tick(34.98f, false, 300f, 1f)
        vm.onFrame(0.05f)
        assertEquals(GamePhase.STAGE_CLEAR, vm.engine.phase)
        assertEquals(0f, vm.engine.screenShake, 0f)

        vm.returnToMenu()
    }

    @Test
    fun cameraCoordinatesRemainFiniteAndArenaBoundedAcrossExtremes() {
        val vm = GameViewModel(app)
        vm.startGame(RegionId.KIZIL_BOZKIR)

        // Recover gracefully from corrupted camera/player values
        vm.engine.cameraX = Float.NaN
        vm.engine.cameraY = Float.POSITIVE_INFINITY
        vm.engine.player.x = 5000f
        vm.engine.player.y = -5000f
        vm.onFrame(0.03f)

        val maxCamX = GameConfig.ARENA_HALF_WIDTH + 120f
        val maxCamY = GameConfig.ARENA_HALF_HEIGHT + 120f
        assertTrue(vm.engine.cameraX.isFinite())
        assertTrue(vm.engine.cameraY.isFinite())
        assertTrue(vm.engine.cameraX in -maxCamX..maxCamX)
        assertTrue(vm.engine.cameraY in -maxCamY..maxCamY)

        vm.returnToMenu()
    }

    @Test
    fun phase21AudioInvariantsRemainIntact() {
        val vm = GameViewModel(app)
        assertFalse(vm.uiState.value.musicEnabled)
        assertEquals(8, SoftwareAudioMixer.DEFAULT_MAX_VOICES)
        assertTrue(SaveRepository(app).loadRecord().musicEnabled)

        val listeners = ArrayList<AudioManager.OnAudioFocusChangeListener>()
        val regainedGenerations = ArrayList<Long>()
        val adapter = object : FocusPlatformAdapter {
            override val useModernFocusApi: Boolean = true
            override fun requestModern(
                request: AudioFocusRequest,
                listener: AudioManager.OnAudioFocusChangeListener,
            ): Boolean {
                listeners.add(listener)
                return true
            }
            override fun abandonModern(request: AudioFocusRequest) {}
            override fun requestLegacy(listener: AudioManager.OnAudioFocusChangeListener): Boolean = true
            override fun abandonLegacy(listener: AudioManager.OnAudioFocusChangeListener) {}
        }
        val sink = object : AudioInterruptSink {
            override fun onAudioFocusLost(permanent: Boolean, canDuck: Boolean, callbackGeneration: Long) {}
            override fun onAudioFocusRegained(callbackGeneration: Long) {
                regainedGenerations.add(callbackGeneration)
            }
            override fun onAudioRouteChanged(newRoute: AudioRouteState, requiresTrackReset: Boolean) {}
        }
        val bridge = AndroidAudioSystemBridge(
            context = app,
            sink = sink,
            focusPlatformAdapterOverride = adapter,
        )

        assertTrue(bridge.requestFocus(1L))
        bridge.abandonFocus()
        assertTrue(bridge.requestFocus(2L))
        // Delivering callback on old session 1's listener must carry immutable gen=1, never gen=2
        listeners[0].onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(listOf(1L), regainedGenerations)

        bridge.detachAndRelease()
        vm.returnToMenu()
    }

    private fun relativeLuminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        fun lin(c: Double): Double = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    private fun contrastRatio(l1: Double, l2: Double): Double {
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun alphaFraction(argb: Long): Float = ((argb shr 24) and 0xFF) / 255f
}
