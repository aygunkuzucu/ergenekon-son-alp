package com.example.ergenekon.engine

import androidx.compose.ui.graphics.Color
import com.example.ergenekon.config.GameConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Resolves sabre arc hit detection against enemies, knockback, enemy deaths,
 * XP crystal drops, and contact damage against the player.
 */
class CombatSystem {

    data class CombatCallbacks(
        val onEnemyHit: () -> Unit,
        val onEnemyKilled: () -> Unit,
        val onPlayerHurt: () -> Unit,
        val onScreenShake: (Float) -> Unit,
    )

    fun resolve(
        player: PlayerEntity,
        slashes: List<SlashEffect>,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        experienceSystem: ExperienceSystem,
        callbacks: CombatCallbacks,
    ): Int {
        var killsThisTick = 0
        val activeEnemies = enemyPool.active

        // 1. Resolve weapon slashes vs enemies
        for (sIdx in slashes.indices) {
            val slash = slashes[sIdx]
            if (!slash.active) continue
            val halfArc = slash.arcWidth * 0.5f

            var eIdx = activeEnemies.lastIndex
            while (eIdx >= 0) {
                val enemy = activeEnemies[eIdx]
                if (!slash.hitEnemyIds.contains(enemy.id)) {
                    val dx = enemy.x - slash.x
                    val dy = enemy.y - slash.y
                    val dist = hypot(dx, dy)
                    if (dist <= slash.range + enemy.radius) {
                        val angleToEnemy = atan2(dy, dx)
                        val deltaAngle = abs(wrapAngle(angleToEnemy - slash.angle))
                        if (deltaAngle <= halfArc || dist <= enemy.radius + 26f) {
                            slash.hitEnemyIds.add(enemy.id)

                            val isCrit = Random.nextFloat() < 0.14f
                            val finalDamage = slash.damage * if (isCrit) 1.5f else 1f
                            enemy.hp -= finalDamage
                            enemy.hitFlashTimer = 0.13f

                            // Apply knockback away from Alp
                            val norm = dist.coerceAtLeast(0.001f)
                            enemy.knockVx += (dx / norm) * GameConfig.WEAPON_KNOCKBACK
                            enemy.knockVy += (dy / norm) * GameConfig.WEAPON_KNOCKBACK

                            // Spawn damage popup & spark particles
                            damageTextPool.obtain()?.init(
                                spawnX = enemy.x,
                                spawnY = enemy.y - enemy.radius,
                                valueText = finalDamage.roundToInt().toString(),
                                tint = if (isCrit) Color(0xFFF2C94C) else Color(0xFFE2F9FF),
                                crit = isCrit,
                            )
                            EffectsHelper.burstParticles(
                                pool = particlePool,
                                x = enemy.x,
                                y = enemy.y,
                                count = if (isCrit) 8 else 5,
                                speedMin = 65f,
                                speedMax = 190f,
                                colorA = Color(0xFF22D3EE),
                                colorB = Color(0xFFF2C94C),
                                size = 4f,
                            )

                            if (enemy.hp <= 0f) {
                                killsThisTick++
                                experienceSystem.spawnGem(
                                    gemPool = gemPool,
                                    x = enemy.x,
                                    y = enemy.y,
                                    xpValue = enemy.xpValue,
                                    seed = enemy.id * 0.7f,
                                )
                                EffectsHelper.burstParticles(
                                    pool = particlePool,
                                    x = enemy.x,
                                    y = enemy.y,
                                    count = 10,
                                    speedMin = 50f,
                                    speedMax = 165f,
                                    colorA = Color(0xFF22D3EE),
                                    colorB = Color(0xFFB47B38),
                                    size = 6f,
                                )
                                enemyPool.releaseAtActiveIndex(eIdx)
                                callbacks.onEnemyKilled()
                                callbacks.onScreenShake(3.2f)
                            } else {
                                callbacks.onEnemyHit()
                            }
                        }
                    }
                }
                eIdx--
            }
        }

        // 2. Resolve enemy contact damage vs player
        if (player.invulnTimer <= 0f && player.isAlive()) {
            for (i in activeEnemies.indices) {
                val enemy = activeEnemies[i]
                val dx = player.x - enemy.x
                val dy = player.y - enemy.y
                val combined = player.radius + enemy.radius - 4f
                if (dx * dx + dy * dy <= combined * combined) {
                    if (player.takeDamage(enemy.contactDamage)) {
                        damageTextPool.obtain()?.init(
                            spawnX = player.x,
                            spawnY = player.y - 22f,
                            valueText = "-${enemy.contactDamage.roundToInt()}",
                            tint = Color(0xFFFF4D6D),
                            crit = true,
                        )
                        EffectsHelper.burstParticles(
                            pool = particlePool,
                            x = player.x,
                            y = player.y,
                            count = 9,
                            speedMin = 60f,
                            speedMax = 180f,
                            colorA = Color(0xFFE11D48),
                            colorB = Color(0xFFF2C94C),
                            size = 5f,
                        )
                        callbacks.onPlayerHurt()
                        callbacks.onScreenShake(7.5f)
                        break
                    }
                }
            }
        }

        return killsThisTick
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        val twoPi = (PI * 2.0).toFloat()
        while (r > PI) r -= twoPi
        while (r < -PI) r += twoPi
        return r
    }
}
