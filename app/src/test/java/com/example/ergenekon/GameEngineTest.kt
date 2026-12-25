package com.example.ergenekon

import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.UpgradeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class GameEngineTest {

    @Test
    fun playerMovementIsClampedInsideArenaBounds() {
        val engine = GameEngine(SoundEngine(initialEnabled = false))
        engine.startNewRun()
        engine.moveInputX = 1f
        engine.moveInputY = 0f

        repeat(400) {
            engine.step(0.05f)
        }

        val maxAllowed = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - GameConfig.PLAYER_RADIUS
        assertTrue("Player X should stay within arena walls", engine.player.x <= maxAllowed + 0.01f)
    }

    @Test
    fun enemiesNeverSpawnOnTopOfPlayer() {
        val engine = GameEngine(SoundEngine(initialEnabled = false))
        engine.startNewRun()
        engine.player.x = 120f
        engine.player.y = -80f

        repeat(180) {
            engine.enemySpawner.update(
                dt = 0.05f,
                elapsedSeconds = 15f,
                playerX = engine.player.x,
                playerY = engine.player.y,
                enemyPool = engine.enemyPool,
            )
        }

        assertTrue("Enemies should have spawned", engine.enemyPool.activeCount > 0)
        for (enemy in engine.enemyPool.active) {
            val dist = hypot(enemy.x - engine.player.x, enemy.y - engine.player.y)
            assertTrue(
                "Enemy spawned too close to player: $dist",
                dist >= GameConfig.SPAWN_SAFE_RADIUS - 1f,
            )
        }
    }

    @Test
    fun upgradesModifyGameplayStats() {
        val engine = GameEngine(SoundEngine(initialEnabled = false))
        engine.startNewRun()
        val initialDmg = engine.weaponSystem.baseDamage
        val initialSpd = engine.player.moveSpeed
        val initialCooldown = engine.weaponSystem.cooldown

        val choices = engine.experienceSystem.rollUpgradeChoices(engine.player, engine.weaponSystem)
        assertEquals(3, choices.size)

        val dmg = choices.first { it.type == UpgradeType.ATTACK_DAMAGE }
        val spd = choices.first { it.type == UpgradeType.MOVE_SPEED }
        val aspd = choices.first { it.type == UpgradeType.ATTACK_SPEED }

        engine.experienceSystem.applyUpgrade(dmg, engine.player, engine.weaponSystem)
        engine.experienceSystem.applyUpgrade(spd, engine.player, engine.weaponSystem)
        engine.experienceSystem.applyUpgrade(aspd, engine.player, engine.weaponSystem)

        assertTrue(engine.weaponSystem.baseDamage > initialDmg)
        assertTrue(engine.player.moveSpeed > initialSpd)
        assertTrue(engine.weaponSystem.cooldown < initialCooldown)
    }

    @Test
    fun collectingXpTriggersLevelUpAndPausesGame() {
        val engine = GameEngine(SoundEngine(initialEnabled = false))
        engine.startNewRun()

        // Drop a high-value gem right at the player's feet
        engine.experienceSystem.spawnGem(
            gemPool = engine.gemPool,
            x = engine.player.x,
            y = engine.player.y,
            xpValue = GameConfig.XP_BASE_TO_LEVEL + 10,
            seed = 0.5f,
        )

        engine.step(0.016f)

        assertEquals(GamePhase.LEVEL_UP, engine.phase)
        assertEquals(2, engine.experienceSystem.level)
        assertEquals(3, engine.pendingChoices.size)

        engine.selectUpgrade(engine.pendingChoices.first())
        assertEquals(GamePhase.PLAYING, engine.phase)
    }
}
