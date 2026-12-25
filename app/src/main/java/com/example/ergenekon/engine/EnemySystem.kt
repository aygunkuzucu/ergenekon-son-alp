package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.model.EnemyType
import kotlin.math.floor
import kotlin.math.hypot

/**
 * Pooled enemy entity with basic chase AI, knockback decay, and soft separation.
 */
class EnemyEntity : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var id: Int = 0
    var type: EnemyType = EnemyType.KARABURA
    var x: Float = 0f
    var y: Float = 0f
    var knockVx: Float = 0f
    var knockVy: Float = 0f
    var radius: Float = GameConfig.KARABURA_RADIUS

    var hp: Float = GameConfig.KARABURA_HP
    var maxHp: Float = GameConfig.KARABURA_HP
    var speed: Float = GameConfig.KARABURA_SPEED
    var contactDamage: Float = GameConfig.KARABURA_DAMAGE
    var xpValue: Int = GameConfig.KARABURA_XP

    var facingRight: Boolean = true
    var animTime: Float = 0f
    var hitFlashTimer: Float = 0f

    fun init(
        nextId: Int,
        enemyType: EnemyType,
        spawnX: Float,
        spawnY: Float,
        difficultyScale: Float,
    ) {
        val safeScale = if (difficultyScale.isFinite()) difficultyScale.coerceAtLeast(1f) else 1f
        id = nextId
        type = enemyType
        x = if (spawnX.isFinite()) spawnX else 0f
        y = if (spawnY.isFinite()) spawnY else 0f
        knockVx = 0f
        knockVy = 0f
        animTime = (nextId % 11) * 0.37f
        hitFlashTimer = 0f

        when (enemyType) {
            EnemyType.KARABURA -> {
                radius = GameConfig.KARABURA_RADIUS
                maxHp = GameConfig.KARABURA_HP * safeScale
                speed = GameConfig.KARABURA_SPEED * (1f + (safeScale - 1f) * 0.14f)
                contactDamage = GameConfig.KARABURA_DAMAGE * (1f + (safeScale - 1f) * 0.18f)
                xpValue = GameConfig.KARABURA_XP
            }
            EnemyType.ALKARISI -> {
                radius = GameConfig.ALKARISI_RADIUS
                maxHp = GameConfig.ALKARISI_HP * safeScale
                speed = GameConfig.ALKARISI_SPEED * (1f + (safeScale - 1f) * 0.12f)
                contactDamage = GameConfig.ALKARISI_DAMAGE * (1f + (safeScale - 1f) * 0.18f)
                xpValue = GameConfig.ALKARISI_XP
            }
            EnemyType.GULYABANI -> {
                radius = GameConfig.GULYABANI_RADIUS
                maxHp = GameConfig.GULYABANI_HP * safeScale
                speed = GameConfig.GULYABANI_SPEED * (1f + (safeScale - 1f) * 0.10f)
                contactDamage = GameConfig.GULYABANI_DAMAGE * (1f + (safeScale - 1f) * 0.18f)
                xpValue = GameConfig.GULYABANI_XP
            }
        }
        hp = maxHp
    }

    override fun reset() {
        id = 0
        x = 0f
        y = 0f
        knockVx = 0f
        knockVy = 0f
        hp = 0f
        maxHp = 0f
        hitFlashTimer = 0f
        animTime = 0f
    }
}

/**
 * Updates enemy chase AI using a pre-allocated uniform spatial hash grid for
 * true O(N) soft separation across large waves with ZERO per-frame allocations.
 */
class EnemySystem {

    private val gridHeads = IntArray(GRID_BUCKET_COUNT) { -1 }
    private val nextInBucket = IntArray(GameConfig.MAX_ACTIVE_ENEMIES) { -1 }

    fun update(
        dt: Float,
        enemies: List<EnemyEntity>,
        playerX: Float,
        playerY: Float,
    ) {
        if (!dt.isFinite() || dt <= 0f) return
        val safePlayerX = if (playerX.isFinite()) playerX else 0f
        val safePlayerY = if (playerY.isFinite()) playerY else 0f

        val minX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + 16f
        val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 16f
        val minY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + 16f
        val maxY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 16f

        val count = enemies.size
        if (count == 0) return

        // Reset spatial grid buckets in O(GRID_BUCKET_COUNT) without allocations
        for (b in 0 until GRID_BUCKET_COUNT) {
            gridHeads[b] = -1
        }

        // Populate spatial hash grid with active enemies
        val maxIndex = count.coerceAtMost(nextInBucket.size)
        for (i in 0 until maxIndex) {
            val e = enemies[i]
            if (!e.active || e.hp <= 0f) continue
            val cx = floor(e.x / CELL_SIZE).toInt()
            val cy = floor(e.y / CELL_SIZE).toInt()
            val bucket = hashBucket(cx, cy)
            nextInBucket[i] = gridHeads[bucket]
            gridHeads[bucket] = i
        }

        val decay = (1f - 9.5f * dt).coerceAtLeast(0f)

        for (i in 0 until maxIndex) {
            val e = enemies[i]
            if (!e.active || e.hp <= 0f) continue

            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)
            e.animTime += dt * when (e.type) {
                EnemyType.KARABURA -> 9.5f
                EnemyType.ALKARISI -> 4.2f
                EnemyType.GULYABANI -> 3.6f
            }

            // Direction toward player
            val dx = safePlayerX - e.x
            val dy = safePlayerY - e.y
            val dist = hypot(dx, dy)
            var moveX = 0f
            var moveY = 0f
            if (dist > 0.001f) {
                moveX = (dx / dist) * e.speed
                moveY = (dy / dist) * e.speed
            }

            if (dx > 2f) e.facingRight = true
            else if (dx < -2f) e.facingRight = false

            // Soft separation from neighbors in the 3x3 surrounding spatial cells
            var sepX = 0f
            var sepY = 0f
            val baseCx = floor(e.x / CELL_SIZE).toInt()
            val baseCy = floor(e.y / CELL_SIZE).toInt()
            for (oyCell in -1..1) {
                for (oxCell in -1..1) {
                    var j = gridHeads[hashBucket(baseCx + oxCell, baseCy + oyCell)]
                    var checks = 0
                    while (j != -1 && checks < MAX_NEIGHBORS_PER_CELL) {
                        if (j != i) {
                            val other = enemies[j]
                            if (other.active && other.hp > 0f) {
                                val ox = e.x - other.x
                                val oy = e.y - other.y
                                val minDist = e.radius + other.radius
                                val dSq = ox * ox + oy * oy
                                if (dSq > 0.001f && dSq < minDist * minDist) {
                                    val d = hypot(ox, oy)
                                    val push = (minDist - d) / minDist
                                    sepX += (ox / d) * push * 92f
                                    sepY += (oy / d) * push * 92f
                                }
                            }
                        }
                        j = nextInBucket[j]
                        checks++
                    }
                }
            }

            // Clamp knockback speed to prevent tunneling through arena walls on stacked hits
            e.knockVx = e.knockVx.coerceIn(-MAX_KNOCKBACK_SPEED, MAX_KNOCKBACK_SPEED)
            e.knockVy = e.knockVy.coerceIn(-MAX_KNOCKBACK_SPEED, MAX_KNOCKBACK_SPEED)

            moveX += sepX + e.knockVx
            moveY += sepY + e.knockVy

            e.knockVx *= decay
            e.knockVy *= decay

            val nextX = e.x + moveX * dt
            val nextY = e.y + moveY * dt
            e.x = if (nextX.isFinite()) nextX.coerceIn(minX, maxX) else e.x.coerceIn(minX, maxX)
            e.y = if (nextY.isFinite()) nextY.coerceIn(minY, maxY) else e.y.coerceIn(minY, maxY)
        }
    }

    private fun hashBucket(cx: Int, cy: Int): Int {
        val raw = (cx * 73856093) xor (cy * 19349663)
        return raw and (GRID_BUCKET_COUNT - 1)
    }

    companion object {
        private const val CELL_SIZE = 56f
        private const val GRID_BUCKET_COUNT = 256 // Power of two for fast bitmasking
        private const val MAX_NEIGHBORS_PER_CELL = 8
        private const val MAX_KNOCKBACK_SPEED = 420f
    }
}
