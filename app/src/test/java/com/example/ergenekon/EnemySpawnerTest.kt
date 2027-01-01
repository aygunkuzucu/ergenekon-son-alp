package com.example.ergenekon

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.EnemySpawner
import com.example.ergenekon.engine.ObjectPool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class EnemySpawnerTest {

    @Test
    fun respectsMinimumSpawnDistanceAndArenaBoundaries() {
        val spawner = EnemySpawner(random = Random(101))
        val pool = ObjectPool(GameConfig.MAX_ACTIVE_ENEMIES) { EnemyEntity() }

        val minX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS
        val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS
        val minY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS
        val maxY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS

        repeat(150) {
            spawner.update(0.05f, 35f, 120f, -80f, pool)
        }

        assertTrue("Expected enemies to spawn", pool.activeCount > 0)
        for (enemy in pool.active) {
            assertTrue(enemy.x.isFinite() && enemy.y.isFinite())
            assertTrue("Enemy outside X bounds: ${enemy.x}", enemy.x in minX..maxX)
            assertTrue("Enemy outside Y bounds: ${enemy.y}", enemy.y in minY..maxY)
            val dist = hypot(enemy.x - 120f, enemy.y - (-80f))
            assertTrue(
                "Enemy spawned inside safe radius ($dist < ${GameConfig.SPAWN_SAFE_RADIUS})",
                dist >= GameConfig.SPAWN_SAFE_RADIUS,
            )
        }
    }

    @Test
    fun handlesAllFourArenaCornersWithoutInvalidOrUnsafeSpawns() {
        val minBoundX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + 28f
        val maxBoundX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 28f
        val minBoundY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + 28f
        val maxBoundY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 28f

        val corners = listOf(
            minBoundX to minBoundY,
            maxBoundX to minBoundY,
            minBoundX to maxBoundY,
            maxBoundX to maxBoundY,
        )

        for ((cornerIndex, corner) in corners.withIndex()) {
            val spawner = EnemySpawner(random = Random(200 + cornerIndex))
            val pool = ObjectPool(GameConfig.MAX_ACTIVE_ENEMIES) { EnemyEntity() }
            val (px, py) = corner

            repeat(120) {
                spawner.update(0.05f, 60f, px, py, pool)
            }

            assertTrue("Expected spawns near corner $cornerIndex", pool.activeCount > 0)
            for (enemy in pool.active) {
                assertTrue(enemy.x.isFinite() && enemy.y.isFinite())
                assertTrue(enemy.x in minBoundX..maxBoundX)
                assertTrue(enemy.y in minBoundY..maxBoundY)
                val dist = hypot(enemy.x - px, enemy.y - py)
                assertTrue(
                    "Corner $cornerIndex enemy spawned too close: $dist",
                    dist >= GameConfig.SPAWN_SAFE_RADIUS,
                )
            }
        }
    }

    @Test
    fun enforcesMaxEnemyPoolCapAndRateLimit() {
        val spawner = EnemySpawner(random = Random(55))
        val pool = ObjectPool(GameConfig.MAX_ACTIVE_ENEMIES) { EnemyEntity() }

        // Single huge dt should only trigger one spawn tick, never a flood
        spawner.update(10f, 120f, 0f, 0f, pool)
        assertTrue("Single tick should be rate limited, got ${pool.activeCount}", pool.activeCount <= 4)

        // Many ticks must cap strictly at MAX_ACTIVE_ENEMIES
        repeat(1000) {
            spawner.update(0.3f, 200f, 0f, 0f, pool)
        }
        assertEquals(GameConfig.MAX_ACTIVE_ENEMIES, pool.activeCount)
    }

    @Test
    fun handlesNonFinitePlayerCoordinatesSafely() {
        val spawner = EnemySpawner(random = Random(9))
        val pool = ObjectPool(10) { EnemyEntity() }
        repeat(40) {
            spawner.update(0.05f, 10f, Float.NaN, Float.POSITIVE_INFINITY, pool)
        }
        for (enemy in pool.active) {
            assertTrue(enemy.x.isFinite() && enemy.y.isFinite())
        }
    }

    @Test
    fun campaignDifficultyAndTempoEscalateSmoothlyAcrossStages() {
        var prevScale = 0f
        var prevInterval = Float.MAX_VALUE
        var prevElite = Float.MAX_VALUE

        for (stage in 1..8) {
            val scale = EnemySpawner.campaignDifficultyScale(stage, wave = 1)
            val interval = EnemySpawner.campaignSpawnIntervalMultiplier(stage, stageKillProgress = 0f)
            val lateInterval = EnemySpawner.campaignSpawnIntervalMultiplier(stage, stageKillProgress = 1f)
            val elite = EnemySpawner.campaignEliteIntervalSec(stage)

            assertTrue("Stage $stage difficulty must be finite", scale.isFinite())
            assertTrue("Stage $stage difficulty must increase", scale > prevScale)
            assertTrue("Stage $stage spawn interval must speed up", interval < prevInterval)
            assertTrue("Stage $stage in-stage interval must tighten", lateInterval < interval)
            assertTrue("Stage $stage elite interval must shrink", elite < prevElite)
            assertTrue(interval in 0.62f..1.12f)
            assertTrue(elite in 18f..38f)

            prevScale = scale
            prevInterval = interval
            prevElite = elite
        }

        // Non-finite progress is safely clamped
        assertTrue(EnemySpawner.campaignSpawnIntervalMultiplier(1, Float.NaN).isFinite())
        assertTrue(EnemySpawner.campaignSpawnIntervalMultiplier(8, Float.POSITIVE_INFINITY).isFinite())
    }
}
