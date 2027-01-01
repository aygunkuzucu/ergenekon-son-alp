package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionDefinition
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.SpawnWeight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Continuously spawns escalating waves of enemies around ALP while strictly
 * respecting a minimum safe exclusion distance and arena boundaries.
 * Zero per-spawn heap allocations; accepts an injectable Random for deterministic tests.
 */
class EnemySpawner(
    private val random: Random = Random.Default,
) {
    private var spawnTimer: Float = 0.6f
    private var nextEnemyId: Int = 1
    private var nextEliteSpawnSec: Float = GameConfig.ELITE_SPAWN_INTERVAL_SEC

    // Reusable coordinate output holder to avoid allocating Pair<Float, Float> per spawn
    private var outSpawnX: Float = 0f
    private var outSpawnY: Float = 0f

    fun reset() {
        spawnTimer = 0.45f
        nextEnemyId = 1
        nextEliteSpawnSec = GameConfig.ELITE_SPAWN_INTERVAL_SEC
    }

    fun currentWave(elapsedSeconds: Float): Int {
        val safeElapsed = if (elapsedSeconds.isFinite()) elapsedSeconds.coerceAtLeast(0f) else 0f
        return 1 + (safeElapsed / 25f).toInt()
    }

    fun allocateBossId(): Int = nextEnemyId++

    fun update(
        dt: Float,
        elapsedSeconds: Float,
        playerX: Float,
        playerY: Float,
        enemyPool: ObjectPool<EnemyEntity>,
        maxActiveCap: Int = GameConfig.MAX_ACTIVE_ENEMIES,
        region: RegionDefinition = RegionCatalog.get(RegionId.KARA_ORMAN),
        enemyHpMultiplier: Float = 1f,
        spawnIntervalMultiplier: Float = 1f,
        eliteIntervalSecOverride: Float = GameConfig.ELITE_SPAWN_INTERVAL_SEC,
        waveOverride: Int = -1,
    ) {
        if (!dt.isFinite() || dt <= 0f) return
        val safeElapsed = if (elapsedSeconds.isFinite()) elapsedSeconds.coerceAtLeast(0f) else 0f
        val safePlayerX = if (playerX.isFinite()) playerX else 0f
        val safePlayerY = if (playerY.isFinite()) playerY else 0f
        val safeHpMult = if (enemyHpMultiplier.isFinite()) enemyHpMultiplier.coerceIn(0.5f, 6.0f) else 1f
        val safeIntervalMult = if (spawnIntervalMultiplier.isFinite()) spawnIntervalMultiplier.coerceIn(0.45f, 1.5f) else 1f
        val safeEliteInterval = if (eliteIntervalSecOverride.isFinite()) eliteIntervalSecOverride.coerceIn(4f, 60f) else GameConfig.ELITE_SPAWN_INTERVAL_SEC

        spawnTimer -= dt
        if (spawnTimer > 0f) return

        val wave = if (waveOverride > 0) waveOverride else currentWave(safeElapsed)
        val interval = ((GameConfig.SPAWN_BASE_INTERVAL - safeElapsed * 0.0085f) * safeIntervalMult)
            .coerceAtLeast(GameConfig.SPAWN_MIN_INTERVAL * 0.72f)
        spawnTimer = interval

        val stageNum = region.stageNumber.coerceAtLeast(1)
        val burstCount = when {
            safeElapsed < 10f -> 1
            safeElapsed < 20f -> if (stageNum >= 4 && random.nextFloat() < 0.40f) 2 else 1
            safeElapsed < 55f -> when {
                stageNum >= 6 -> 2 + if (random.nextFloat() < 0.30f) 1 else 0
                stageNum >= 3 -> if (random.nextFloat() < 0.60f) 2 else 1
                else -> if (random.nextFloat() < 0.45f) 2 else 1
            }
            safeElapsed < 110f -> 2 + if (random.nextFloat() < (0.30f + (stageNum - 1) * 0.05f).coerceAtMost(0.65f)) 1 else 0
            else -> 3 + if (random.nextFloat() < (0.35f + (stageNum - 1) * 0.04f).coerceAtMost(0.65f)) 1 else 0
        }.coerceAtMost(4)

        val difficultyScale = campaignDifficultyScale(stageNum, wave)
        val minBoundX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + 28f
        val maxBoundX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 28f
        val minBoundY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + 28f
        val maxBoundY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 28f

        for (i in 0 until burstCount) {
            if (enemyPool.activeCount >= maxActiveCap) return
            val foundSafe = findSafeSpawnPoint(
                playerX = safePlayerX,
                playerY = safePlayerY,
                minBoundX = minBoundX,
                maxBoundX = maxBoundX,
                minBoundY = minBoundY,
                maxBoundY = maxBoundY,
            )
            if (!foundSafe) return

            val entity = enemyPool.obtain() ?: return
            val isElite = safeElapsed >= nextEliteSpawnSec && i == 0
            val type = if (isElite) {
                nextEliteSpawnSec = safeElapsed + safeEliteInterval
                pickWeightedType(region.eliteWeights, fallback = region.bossType)
            } else {
                pickWeightedType(region.enemyWeights, fallback = EnemyType.KARABURA)
            }

            entity.init(
                nextId = nextEnemyId++,
                enemyType = type,
                spawnX = outSpawnX,
                spawnY = outSpawnY,
                difficultyScale = difficultyScale,
                elite = isElite,
            )
            if (safeHpMult != 1f) {
                entity.maxHp = (entity.maxHp * safeHpMult).coerceAtLeast(1f)
                entity.hp = entity.maxHp
            }
        }
    }

    private fun pickWeightedType(weights: List<SpawnWeight>, fallback: EnemyType): EnemyType {
        if (weights.isEmpty()) return fallback
        var total = 0
        for (i in weights.indices) {
            total += weights[i].weight.coerceAtLeast(0)
        }
        if (total <= 0) return weights[0].enemyType
        var roll = random.nextInt(total)
        for (i in weights.indices) {
            val w = weights[i].weight.coerceAtLeast(0)
            if (roll < w) return weights[i].enemyType
            roll -= w
        }
        return weights.last().enemyType
    }

    /**
     * Searches for a spawn coordinate strictly inside arena bounds AND at least
     * SPAWN_SAFE_RADIUS away from the player. Safely handles edges and corners via
     * randomized ring attempts followed by a deterministic 16-angle sweep fallback.
     */
    private fun findSafeSpawnPoint(
        playerX: Float,
        playerY: Float,
        minBoundX: Float,
        maxBoundX: Float,
        minBoundY: Float,
        maxBoundY: Float,
    ): Boolean {
        val safeRadius = GameConfig.SPAWN_SAFE_RADIUS
        val maxRadius = GameConfig.SPAWN_MAX_RADIUS
        val clampedPx = playerX.coerceIn(minBoundX, maxBoundX)
        val clampedPy = playerY.coerceIn(minBoundY, maxBoundY)

        // Pass 1: random ring samples
        for (attempt in 0 until 10) {
            val angle = random.nextFloat() * TWO_PI
            val radius = safeRadius + random.nextFloat() * (maxRadius - safeRadius)
            val cx = clampedPx + cos(angle) * radius
            val cy = clampedPy + sin(angle) * radius
            if (cx in minBoundX..maxBoundX && cy in minBoundY..maxBoundY) {
                if (hypot(cx - playerX, cy - playerY) >= safeRadius) {
                    outSpawnX = cx
                    outSpawnY = cy
                    return true
                }
            }
        }

        // Pass 2: deterministic 16-direction inward sweep for edge/corner positions
        val angleStep = TWO_PI / 16f
        val startOffset = random.nextFloat() * angleStep
        val probeRadius = safeRadius + 36f
        var bestDist = -1f
        var bestX = clampedPx
        var bestY = clampedPy

        for (step in 0 until 16) {
            val angle = startOffset + step * angleStep
            val cx = (clampedPx + cos(angle) * probeRadius).coerceIn(minBoundX, maxBoundX)
            val cy = (clampedPy + sin(angle) * probeRadius).coerceIn(minBoundY, maxBoundY)
            val dist = hypot(cx - playerX, cy - playerY)
            if (dist >= safeRadius && cx.isFinite() && cy.isFinite()) {
                outSpawnX = cx
                outSpawnY = cy
                return true
            }
            if (dist > bestDist) {
                bestDist = dist
                bestX = cx
                bestY = cy
            }
        }

        // Final corner guard: accept only if strictly outside safe exclusion radius
        return if (bestDist >= safeRadius && bestX.isFinite() && bestY.isFinite()) {
            outSpawnX = bestX
            outSpawnY = bestY
            true
        } else {
            false
        }
    }

    companion object {
        private const val TWO_PI = (PI * 2.0).toFloat()

        /**
         * Gentle, welcoming opening in Stage 1 that smoothly accelerates through Stage 8
         * and tightens slightly as the player approaches each stage's boss quota.
         */
        fun campaignSpawnIntervalMultiplier(stageNumber: Int, stageKillProgress: Float): Float {
            val s = stageNumber.coerceAtLeast(1)
            val p = if (stageKillProgress.isFinite()) stageKillProgress.coerceIn(0f, 1f) else 0f
            val stageMult = 1.08f - (s - 1) * 0.055f
            return (stageMult - p * 0.10f).coerceIn(0.62f, 1.12f)
        }

        /**
         * Elite enemies appear less often in early learning chapters and more regularly
         * in later chapters to reward aggressive play with extra XP & evolution chests.
         */
        fun campaignEliteIntervalSec(stageNumber: Int): Float {
            val s = stageNumber.coerceAtLeast(1)
            return (36f - (s - 1) * 2.3f).coerceIn(18f, 38f)
        }

        /**
         * Smooth escalating enemy stat multiplier across Campaign stages and in-stage waves.
         */
        fun campaignDifficultyScale(stageNumber: Int, wave: Int): Float {
            val s = stageNumber.coerceAtLeast(1)
            val w = wave.coerceAtLeast(1)
            val stageOffset = (s - 1).toFloat()
            val stageScale = 1f + stageOffset * 0.16f + stageOffset * stageOffset * 0.015f
            val waveScale = 1f + (w - 1) * 0.18f
            return (stageScale * waveScale).coerceAtLeast(1f)
        }
    }
}
