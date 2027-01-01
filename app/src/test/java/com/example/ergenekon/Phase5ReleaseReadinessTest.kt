package com.example.ergenekon

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Poolable
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5ReleaseReadinessTest {

    private class DummyItem : Poolable {
        override var active: Boolean = false
        override var poolSlot: Int = -1
        override var activeIndex: Int = -1
        var value: Int = 0
        override fun reset() {
            value = 0
        }
    }

    @Test
    fun inputResetsOnPauseLevelUpGameOverStageClearAndMenu() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound)
        engine.startNewRun(RegionId.KARA_ORMAN)

        // Pause clears movement input
        engine.moveInputX = 1f
        engine.moveInputY = -0.5f
        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)
        assertEquals(0f, engine.moveInputX, 0f)
        assertEquals(0f, engine.moveInputY, 0f)
        engine.resume()

        // Level-up transition clears movement input
        engine.moveInputX = -0.8f
        engine.moveInputY = 0.6f
        engine.experienceSystem.pendingLevelUps = 1
        engine.step(0.016f)
        assertEquals(GamePhase.LEVEL_UP, engine.phase)
        assertEquals(0f, engine.moveInputX, 0f)
        assertEquals(0f, engine.moveInputY, 0f)

        // Return to menu clears input and active pools
        engine.moveInputX = 0.9f
        engine.moveInputY = -0.9f
        engine.returnToMenu()
        assertEquals(GamePhase.MAIN_MENU, engine.phase)
        assertEquals(0f, engine.moveInputX, 0f)
        assertEquals(0f, engine.moveInputY, 0f)

        // Game Over transition clears input and hazards
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.hazardSystem.spawnDirect(120f, 120f, engine.currentRegion.hazardConfig)
        engine.moveInputX = 1f
        engine.moveInputY = 1f
        engine.player.hp = 0f
        engine.step(0.016f)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals(0f, engine.moveInputX, 0f)
        assertEquals(0f, engine.moveInputY, 0f)
        assertEquals(0, engine.hazardSystem.activeHazardCount)

        // Stage Clear transition via real combat clears input and hazards
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.hazardSystem.spawnDirect(250f, 250f, engine.currentRegion.hazardConfig)
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss
        assertNotNull(boss)
        boss!!.hp = 1f
        boss.x = engine.player.x + 30f
        boss.y = engine.player.y
        engine.player.invulnTimer = 5f
        engine.moveInputX = -0.05f
        engine.moveInputY = 0.05f
        var ticks = 0
        while (engine.phase != GamePhase.STAGE_CLEAR && ticks < 150) {
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                break
            }
            boss.x = engine.player.x + 30f
            boss.y = engine.player.y
            engine.step(0.016f)
            ticks++
        }
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(0f, engine.moveInputX, 0f)
        assertEquals(0f, engine.moveInputY, 0f)
        assertEquals(0, engine.hazardSystem.activeHazardCount)
    }

    @Test
    fun objectPoolHandlesExhaustionDoubleReleaseAndZeroLeakAcrossRestarts() {
        val pool = ObjectPool(capacity = 4) { DummyItem() }
        val obtained = mutableListOf<DummyItem>()
        repeat(4) {
            val item = pool.obtain()
            assertNotNull(item)
            item!!.value = it + 1
            obtained.add(item)
        }
        assertNull(pool.obtain())
        assertEquals(4, pool.activeCount)
        assertEquals(0, pool.availableCount)

        // Double release must be a safe no-op without overflowing freeStack
        pool.release(obtained[0])
        pool.release(obtained[0])
        assertEquals(3, pool.activeCount)
        assertEquals(1, pool.availableCount)

        pool.releaseAll()
        assertEquals(0, pool.activeCount)
        assertEquals(4, pool.availableCount)

        // Repeated engine restarts must leave every pool clean and bounded
        val engine = GameEngine(RecordingSoundPlayer())
        repeat(20) { idx ->
            val region = RegionCatalog.regions[idx % RegionCatalog.regions.size].id
            engine.startNewRun(region)
            repeat(8) { engine.step(0.016f) }
            engine.returnToMenu()
            assertEquals(0, engine.enemyPool.activeCount)
            assertEquals(0, engine.gemPool.activeCount)
            assertEquals(0, engine.particlePool.activeCount)
            assertEquals(0, engine.damageTextPool.activeCount)
            assertEquals(0, engine.impactRingPool.activeCount)
            assertEquals(0, engine.hazardSystem.activeHazardCount)
            assertFalse(engine.bossController.isEncounterActive)
            assertEquals(0f, engine.screenShake, 0f)
            assertEquals(0f, engine.hitstopTimer, 0f)
        }
    }

    @Test
    fun bossEncounterFreezesWhenPausedAndClearsCleanlyOnMenuOrNextStage() {
        val engine = GameEngine(RecordingSoundPlayer())
        engine.startNewRun(RegionId.BUZUL_YAYLASI)
        engine.spawnStageBoss()
        assertTrue(engine.bossController.isEncounterActive)
        val boss = engine.bossController.activeBoss!!
        val startX = boss.x
        val startY = boss.y

        engine.pause()
        repeat(10) { engine.step(0.016f) }
        assertEquals(startX, boss.x, 0.001f)
        assertEquals(startY, boss.y, 0.001f)

        engine.returnToMenu()
        assertFalse(engine.bossController.isEncounterActive)
        assertFalse(engine.bossController.isBurrowed)
        assertFalse(engine.bossController.isInvulnerable)
        assertEquals(0, engine.bossController.projectiles.count { it.active })
        assertEquals(0, engine.bossController.zones.count { it.active })
        assertEquals(0f, engine.activeBossHp, 0f)
    }

    @Test
    fun stepSafelyHandlesNonFiniteNegativeAndExtremeDeltaTime() {
        val engine = GameEngine(RecordingSoundPlayer())
        engine.startNewRun(RegionId.KARA_ORMAN)
        val initialElapsed = engine.elapsedSeconds

        engine.moveInputX = 1f
        engine.step(Float.NaN)
        engine.step(Float.POSITIVE_INFINITY)
        engine.step(Float.NEGATIVE_INFINITY)
        engine.step(-1f)
        engine.step(0f)
        assertEquals(initialElapsed, engine.elapsedSeconds, 0f)
        assertEquals(0f, engine.player.x, 0f)

        // Extreme frame spike must be clamped to MAX_DELTA_SECONDS
        engine.step(10f)
        assertEquals(GameConfig.MAX_DELTA_SECONDS, engine.elapsedSeconds, 0.001f)
        assertTrue(engine.player.x.isFinite())
        assertTrue(engine.player.y.isFinite())
        assertTrue(kotlin.math.abs(engine.player.x) < GameConfig.ARENA_HALF_WIDTH)
        assertTrue(kotlin.math.abs(engine.player.y) < GameConfig.ARENA_HALF_HEIGHT)
    }

    @Test
    fun soundEngineKeepsMusicDisabledHandlesBurstsAndIdempotentRelease() {
        val engine = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        assertFalse(engine.isMusicEnabled)
        engine.isMusicEnabled = true
        assertFalse(engine.isMusicEnabled)

        // Rapid burst playback must not throw or overwhelm callers
        repeat(40) {
            engine.playSlash()
            engine.playHit()
            engine.playCritHit()
            engine.playKill()
            engine.playXp()
            engine.playArrowLaunch()
            engine.playArrowImpact()
            engine.playLightning()
            engine.playSpectralChain()
            engine.playAxeImpact()
            engine.playBossChargeWarn()
            engine.playBossChargeImpact()
            engine.playBossShockwave()
            engine.playBossPounce()
            engine.playButton()
        }

        engine.pause()
        engine.resume()
        engine.release()
        // Second release and calls after release must be safe no-ops
        engine.release()
        engine.playSlash()
        engine.playKill()
        engine.playStageClear()
        assertFalse(engine.isMusicEnabled)
    }

    @Test
    fun allFourRegionsHaveDistinctThemesHazardsAndBosses() {
        val regions = RegionCatalog.regions
        assertEquals(8, regions.size)
        assertEquals(8, regions.map { it.decorationTheme }.toSet().size)
        assertEquals(8, regions.map { it.hazardConfig.kind }.toSet().size)
        assertEquals(8, regions.map { it.bossProfile }.toSet().size)
        regions.forEach { region ->
            assertTrue(region.killTarget > 0)
            assertTrue(region.hazardConfig.telegraphSec >= 0.35f)
            assertTrue(region.hazardConfig.activeSec > 0f)
            assertTrue(region.palette.runeAccentHex != 0L)
        }
    }

    @Test
    fun legacySaveMissingPhase4KeysLoadsSafelyWithDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear()
            .putInt(SaveRepository.KEY_BEST_TIME, 95)
            .putInt(SaveRepository.KEY_BEST_KILLS, 42)
            .putInt(SaveRepository.KEY_HIGHEST_LEVEL, 7)
            .putInt(SaveRepository.KEY_TOTAL_RUNS, 3)
            .putString(SaveRepository.KEY_LANGUAGE, "tr")
            .commit()

        val repo = SaveRepository(context)
        val record = repo.loadRecord()
        assertEquals(95, record.bestTimeSeconds)
        assertEquals(42, record.bestKills)
        assertEquals(7, record.highestLevel)
        assertEquals(3, record.totalRuns)
        assertTrue(record.unlockedRegionIds.contains(RegionId.KARA_ORMAN.code))
        assertEquals(0, record.completedRegionIds.size)
        assertEquals(0, record.claimedFirstClearIds.size)
        assertEquals(0, record.gold)
    }
}
