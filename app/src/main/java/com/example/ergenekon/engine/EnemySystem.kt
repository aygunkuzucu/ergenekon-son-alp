package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.model.EnemyType
import kotlin.math.hypot

/**
 * Pooled enemy entity with basic chase AI, knockback decay, and soft separation.
 */
class EnemyEntity : Poolable {
    override var active: Boolean = false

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
        id = nextId
        type = enemyType
        x = spawnX
        y = spawnY
        knockVx = 0f
        knockVy = 0f
        animTime = (nextId % 11) * 0.37f
        hitFlashTimer = 0f

        when (enemyType) {
            EnemyType.KARABURA -> {
                radius = GameConfig.KARABURA_RADIUS
                maxHp = GameConfig.KARABURA_HP * difficultyScale
                speed = GameConfig.KARABURA_SPEED * (1f + (difficultyScale - 1f) * 0.14f)
                contactDamage = GameConfig.KARABURA_DAMAGE * (1f + (difficultyScale - 1f) * 0.18f)
                xpValue = GameConfig.KARABURA_XP
            }
            EnemyType.ALKARISI -> {
                radius = GameConfig.ALKARISI_RADIUS
                maxHp = GameConfig.ALKARISI_HP * difficultyScale
                speed = GameConfig.ALKARISI_SPEED * (1f + (difficultyScale - 1f) * 0.12f)
                contactDamage = GameConfig.ALKARISI_DAMAGE * (1f + (difficultyScale - 1f) * 0.18f)
                xpValue = GameConfig.ALKARISI_XP
            }
            EnemyType.GULYABANI -> {
                radius = GameConfig.GULYABANI_RADIUS
                maxHp = GameConfig.GULYABANI_HP * difficultyScale
                speed = GameConfig.GULYABANI_SPEED * (1f + (difficultyScale - 1f) * 0.10f)
                contactDamage = GameConfig.GULYABANI_DAMAGE * (1f + (difficultyScale - 1f) * 0.18f)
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
        hitFlashTimer = 0f
        animTime = 0f
    }
}

/**
 * Updates enemy chase AI and keeps enemies gently separated so swarms look organic.
 */
class EnemySystem {

    fun update(
        dt: Float,
        enemies: List<EnemyEntity>,
        playerX: Float,
        playerY: Float,
    ) {
        val minX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + 16f
        val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 16f
        val minY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + 16f
        val maxY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 16f

        val count = enemies.size
        for (i in 0 until count) {
            val e = enemies[i]
            if (!e.active) continue

            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)
            e.animTime += dt * when (e.type) {
                EnemyType.KARABURA -> 9.5f
                EnemyType.ALKARISI -> 4.2f
                EnemyType.GULYABANI -> 3.6f
            }

            // Direction toward player
            val dx = playerX - e.x
            val dy = playerY - e.y
            val dist = hypot(dx, dy).coerceAtLeast(0.001f)
            var moveX = (dx / dist) * e.speed
            var moveY = (dy / dist) * e.speed

            if (dx > 2f) e.facingRight = true
            else if (dx < -2f) e.facingRight = false

            // Soft separation from nearby neighbors (bounded inner check for smooth 60fps)
            var sepX = 0f
            var sepY = 0f
            val stepStart = (i - 10).coerceAtLeast(0)
            val stepEnd = (i + 10).coerceAtMost(count - 1)
            for (j in stepStart..stepEnd) {
                if (i == j) continue
                val other = enemies[j]
                if (!other.active) continue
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

            moveX += sepX + e.knockVx
            moveY += sepY + e.knockVy

            // Decay knockback velocity smoothly
            val decay = (1f - 9.5f * dt).coerceAtLeast(0f)
            e.knockVx *= decay
            e.knockVy *= decay

            e.x = (e.x + moveX * dt).coerceIn(minX, maxX)
            e.y = (e.y + moveY * dt).coerceIn(minY, maxY)
        }
    }
}
