package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.model.EnemyType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Continuously spawns escalating waves of enemies around ALP while strictly
 * respecting a safe exclusion ring so enemies never pop on top of the player.
 */
class EnemySpawner {

    private var spawnTimer: Float = 0.6f
    private var nextEnemyId: Int = 1

    fun reset() {
        spawnTimer = 0.45f
        nextEnemyId = 1
    }

    fun currentWave(elapsedSeconds: Float): Int = 1 + (elapsedSeconds / 25f).toInt()

    fun update(
        dt: Float,
        elapsedSeconds: Float,
        playerX: Float,
        playerY: Float,
        enemyPool: ObjectPool<EnemyEntity>,
    ) {
        spawnTimer -= dt
        if (spawnTimer > 0f) return

        val wave = currentWave(elapsedSeconds)
        val interval = (GameConfig.SPAWN_BASE_INTERVAL - elapsedSeconds * 0.0085f)
            .coerceAtLeast(GameConfig.SPAWN_MIN_INTERVAL)
        spawnTimer = interval

        val burstCount = when {
            elapsedSeconds < 20f -> 1
            elapsedSeconds < 55f -> if (Random.nextFloat() < 0.45f) 2 else 1
            elapsedSeconds < 110f -> 2 + if (Random.nextFloat() < 0.35f) 1 else 0
            else -> 3 + if (Random.nextFloat() < 0.4f) 1 else 0
        }

        val difficultyScale = 1f + (wave - 1) * 0.16f
        val minBoundX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + 28f
        val maxBoundX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 28f
        val minBoundY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + 28f
        val maxBoundY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 28f

        repeat(burstCount) {
            if (enemyPool.activeCount >= GameConfig.MAX_ACTIVE_ENEMIES) return
            val entity = enemyPool.obtain() ?: return

            val type = pickEnemyType(elapsedSeconds)
            val spawnPos = findSafeSpawnPoint(
                playerX = playerX,
                playerY = playerY,
                minBoundX = minBoundX,
                maxBoundX = maxBoundX,
                minBoundY = minBoundY,
                maxBoundY = maxBoundY,
            )

            entity.init(
                nextId = nextEnemyId++,
                enemyType = type,
                spawnX = spawnPos.first,
                spawnY = spawnPos.second,
                difficultyScale = difficultyScale,
            )
        }
    }

    private fun pickEnemyType(elapsedSeconds: Float): EnemyType {
        val roll = Random.nextFloat()
        return when {
            elapsedSeconds < 18f -> EnemyType.KARABURA
            elapsedSeconds < 45f -> if (roll < 0.72f) EnemyType.KARABURA else EnemyType.ALKARISI
            else -> when {
                roll < 0.56f -> EnemyType.KARABURA
                roll < 0.86f -> EnemyType.ALKARISI
                else -> EnemyType.GULYABANI
            }
        }
    }

    private fun findSafeSpawnPoint(
        playerX: Float,
        playerY: Float,
        minBoundX: Float,
        maxBoundX: Float,
        minBoundY: Float,
        maxBoundY: Float,
    ): Pair<Float, Float> {
        repeat(8) {
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val radius = GameConfig.SPAWN_SAFE_RADIUS +
                Random.nextFloat() * (GameConfig.SPAWN_MAX_RADIUS - GameConfig.SPAWN_SAFE_RADIUS)
            val candidateX = playerX + cos(angle) * radius
            val candidateY = playerY + sin(angle) * radius
            if (candidateX in minBoundX..maxBoundX && candidateY in minBoundY..maxBoundY) {
                return candidateX to candidateY
            }
        }
        // Fallback: spawn opposite the wall closest to the player, strictly outside safe radius
        val fallbackAngle = kotlin.math.atan2(-playerY, -playerX)
        val fx = (playerX + cos(fallbackAngle) * (GameConfig.SPAWN_SAFE_RADIUS + 40f))
            .coerceIn(minBoundX, maxBoundX)
        val fy = (playerY + sin(fallbackAngle) * (GameConfig.SPAWN_SAFE_RADIUS + 40f))
            .coerceIn(minBoundY, maxBoundY)
        return fx to fy
    }
}
