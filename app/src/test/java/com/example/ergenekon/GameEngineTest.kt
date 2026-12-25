package com.example.ergenekon

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.UpgradeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun initialStateStartsInMainMenuWithZeroedMetrics() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(42))
        assertEquals(GamePhase.MAIN_MENU, engine.phase)
        assertEquals(0f, engine.elapsedSeconds, 0.0001f)
        assertEquals(0, engine.kills)
        assertEquals(0, engine.enemyPool.activeCount)
        assertEquals(0, engine.gemPool.activeCount)
        assertEquals(0, engine.weaponSystem.activeSlashes.size)
    }

    @Test
    fun startGameTransitionsToPlayingAndResetsEntities() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(42))
        engine.startNewRun()

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(0f, engine.player.x, 0.0001f)
        assertEquals(0f, engine.player.y, 0.0001f)
        assertEquals(GameConfig.PLAYER_BASE_MAX_HP, engine.player.hp, 0.0001f)
        assertEquals(1, engine.experienceSystem.level)
    }

    @Test
    fun pauseFreezesSimulationAndWorldTimeAndResumeContinues() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(7))
        engine.startNewRun()
        engine.moveInputX = 1f
        engine.step(0.05f)

        val xBeforePause = engine.player.x
        val elapsedBeforePause = engine.elapsedSeconds
        val worldTimeBeforePause = engine.worldTime

        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)

        repeat(20) {
            engine.step(0.05f)
        }

        assertEquals(xBeforePause, engine.player.x, 0.0001f)
        assertEquals(elapsedBeforePause, engine.elapsedSeconds, 0.0001f)
        assertEquals(worldTimeBeforePause, engine.worldTime, 0.0001f)

        engine.resume()
        assertEquals(GamePhase.PLAYING, engine.phase)
        engine.moveInputX = 1f
        engine.step(0.05f)
        assertTrue(engine.player.x > xBeforePause)
        assertTrue(engine.elapsedSeconds > elapsedBeforePause)
        assertTrue(engine.worldTime > worldTimeBeforePause)
    }

    @Test
    fun deltaTimeSpikesNegativeAndNonFiniteValuesAreSafe() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(11))
        engine.startNewRun()
        engine.moveInputX = 1f

        // Huge spike after backgrounding must be clamped to MAX_DELTA_SECONDS
        engine.step(10.0f)
        assertEquals(GameConfig.MAX_DELTA_SECONDS, engine.elapsedSeconds, 0.0001f)

        val afterSpikeX = engine.player.x
        engine.step(Float.NaN)
        engine.step(Float.POSITIVE_INFINITY)
        engine.step(Float.NEGATIVE_INFINITY)
        engine.step(-2.0f)

        assertEquals(GameConfig.MAX_DELTA_SECONDS, engine.elapsedSeconds, 0.0001f)
        assertEquals(afterSpikeX, engine.player.x, 0.0001f)
        assertTrue(engine.player.x.isFinite())
        assertTrue(engine.player.y.isFinite())
    }

    @Test
    fun gameOverTriggersCallbackOnceAndStopsSimulation() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(99))
        var gameOverCount = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> gameOverCount++ },
            onLevelUp = {},
        )
        engine.startNewRun()

        // Deal lethal contact damage via an overlapping Gulyabani
        val enemy = engine.enemyPool.obtain()!!
        enemy.init(1, EnemyType.GULYABANI, 0f, 0f, difficultyScale = 10f)
        engine.player.hp = 5f
        engine.player.invulnTimer = 0f

        engine.step(0.016f)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals(0f, engine.player.hp, 0.0001f)
        assertEquals(1, gameOverCount)

        // Subsequent steps must not re-fire game over or advance elapsed time
        val frozenTime = engine.elapsedSeconds
        repeat(10) { engine.step(0.05f) }
        assertEquals(1, gameOverCount)
        assertEquals(frozenTime, engine.elapsedSeconds, 0.0001f)
    }

    @Test
    fun restartAndReturnToMenuCleanAllPoolsAndActiveSlashes() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(5))
        engine.startNewRun()

        engine.enemyPool.obtain()!!.init(1, EnemyType.KARABURA, 400f, 0f, 1f)
        engine.gemPool.obtain()!!.init(100f, 100f, 14, 0f)
        engine.weaponSystem.slashPool.obtain()!!.init(0f, 0f, 0f, 100f, 1.8f, 20f, 0.3f, 1)
        engine.kills = 12
        engine.elapsedSeconds = 40f

        engine.returnToMenu()
        assertEquals(GamePhase.MAIN_MENU, engine.phase)
        assertEquals(0, engine.enemyPool.activeCount)
        assertEquals(0, engine.gemPool.activeCount)
        assertEquals(0, engine.weaponSystem.activeSlashes.size)

        engine.startNewRun()
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(0, engine.kills)
        assertEquals(0f, engine.elapsedSeconds, 0.0001f)
        assertEquals(0, engine.enemyPool.activeCount)
        assertEquals(0, engine.gemPool.activeCount)
        assertEquals(0, engine.particlePool.activeCount)
        assertEquals(0, engine.damageTextPool.activeCount)
        assertEquals(0, engine.weaponSystem.activeSlashes.size)
    }

    @Test
    fun playerMovementIsClampedInsideArenaBounds() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(123))
        engine.startNewRun()
        engine.moveInputX = 1f
        engine.moveInputY = -1f

        repeat(400) {
            engine.step(0.05f)
        }

        val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - GameConfig.PLAYER_RADIUS
        val minY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + GameConfig.PLAYER_RADIUS
        assertTrue(engine.player.x <= maxX + 0.01f)
        assertTrue(engine.player.y >= minY - 0.01f)
    }

    @Test
    fun levelUpIgnoresStaleUpgradeSelectionOutsidePendingChoices() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(17))
        engine.startNewRun()
        engine.experienceSystem.spawnGem(engine.gemPool, 0f, 0f, GameConfig.XP_BASE_TO_LEVEL + 5, 0f)
        engine.step(0.016f)

        assertEquals(GamePhase.LEVEL_UP, engine.phase)
        val staleOption = engine.pendingChoices.first().copy(id = "stale_id", type = UpgradeType.ATTACK_DAMAGE)
        val prevDamage = engine.weaponSystem.baseDamage

        engine.selectUpgrade(staleOption)
        assertEquals(GamePhase.LEVEL_UP, engine.phase)
        assertEquals(prevDamage, engine.weaponSystem.baseDamage, 0.0001f)

        engine.selectUpgrade(engine.pendingChoices.first())
        assertEquals(GamePhase.PLAYING, engine.phase)
    }
}
