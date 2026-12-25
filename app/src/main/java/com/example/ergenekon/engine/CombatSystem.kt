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
 * Accepts an injectable Random for deterministic damage/crit tests.
 */
class CombatSystem(
    private val random: Random = Random.Default,
) {

    data class CombatCallbacks(
        val onEnemyHit: () -> Unit,
        val onEnemyKilled: () -> Unit,
        val onPlayerHurt: () -> Unit,
        val onScreenShake: (Float) -> Unit,
        val onEliteKilled: (Float, Float) -> Unit = { _, _ -> },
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
            if (!slash.active || slash.damage <= 0f || !slash.damage.isFinite()) continue
            val halfArc = slash.arcWidth * 0.5f

            var eIdx = activeEnemies.lastIndex
            while (eIdx >= 0) {
                val enemy = activeEnemies[eIdx]
                if (!enemy.active || enemy.hp <= 0f) {
                    eIdx--
                    continue
                }

                val dx = enemy.x - slash.x
                val dy = enemy.y - slash.y
                val maxHitDist = slash.range + enemy.radius
                val dSq = dx * dx + dy * dy
                if (dSq <= maxHitDist * maxHitDist) {
                    val dist = hypot(dx, dy)
                    val angleToEnemy = atan2(dy, dx)
                    val deltaAngle = abs(wrapAngle(angleToEnemy - slash.angle))
                    if (deltaAngle <= halfArc || dist <= enemy.radius + 26f) {
                        // Single hash lookup + insert guarantees an enemy is hit at most once per slash
                        if (!slash.hitEnemyIds.add(enemy.id)) {
                            eIdx--
                            continue
                        }

                        val isCrit = random.nextFloat() < 0.14f
                        val finalDamage = slash.damage * if (isCrit) 1.5f else 1f
                        enemy.hp = (enemy.hp - finalDamage).coerceAtLeast(0f)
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
                            tint = if (isCrit) COLOR_GOLD else COLOR_ICE,
                            crit = isCrit,
                            random = random,
                        )
                        EffectsHelper.burstParticles(
                            pool = particlePool,
                            x = enemy.x,
                            y = enemy.y,
                            count = if (isCrit) 8 else 5,
                            speedMin = 65f,
                            speedMax = 190f,
                            colorA = COLOR_TURQUOISE,
                            colorB = COLOR_GOLD,
                            size = 4f,
                            random = random,
                        )

                        if (enemy.hp <= 0f) {
                            killsThisTick++
                            val dropX = enemy.x
                            val dropY = enemy.y
                            val dropXp = enemy.xpValue
                            val dropSeed = enemy.id * 0.7f
                            val wasElite = enemy.isElite
                            // Release enemy BEFORE callbacks so state is always clean and duplicate XP is impossible
                            enemyPool.releaseAtActiveIndex(eIdx)
                            experienceSystem.spawnGem(
                                gemPool = gemPool,
                                x = dropX,
                                y = dropY,
                                xpValue = dropXp,
                                seed = dropSeed,
                            )
                            EffectsHelper.burstParticles(
                                pool = particlePool,
                                x = dropX,
                                y = dropY,
                                count = if (wasElite) 16 else 10,
                                speedMin = 50f,
                                speedMax = if (wasElite) 210f else 165f,
                                colorA = COLOR_TURQUOISE,
                                colorB = if (wasElite) COLOR_GOLD else COLOR_BRONZE,
                                size = 6f,
                                random = random,
                            )
                            if (wasElite) {
                                callbacks.onEliteKilled(dropX, dropY)
                            }
                            callbacks.onEnemyKilled()
                            callbacks.onScreenShake(3.2f)
                        } else {
                            callbacks.onEnemyHit()
                        }
                    }
                }
                eIdx--
            }
        }

        // 2. Resolve enemy contact damage vs player (at most one damage event per tick + cooldown)
        if (player.invulnTimer <= 0f && player.isAlive()) {
            for (i in activeEnemies.indices) {
                val enemy = activeEnemies[i]
                if (!enemy.active || enemy.hp <= 0f) continue
                val dx = player.x - enemy.x
                val dy = player.y - enemy.y
                val combined = player.radius + enemy.radius - 4f
                if (dx * dx + dy * dy <= combined * combined) {
                    if (player.takeDamage(enemy.contactDamage)) {
                        damageTextPool.obtain()?.init(
                            spawnX = player.x,
                            spawnY = player.y - 22f,
                            valueText = "-${enemy.contactDamage.roundToInt()}",
                            tint = COLOR_DAMAGE_RED,
                            crit = true,
                            random = random,
                        )
                        EffectsHelper.burstParticles(
                            pool = particlePool,
                            x = player.x,
                            y = player.y,
                            count = 9,
                            speedMin = 60f,
                            speedMax = 180f,
                            colorA = COLOR_CRIMSON,
                            colorB = COLOR_GOLD,
                            size = 5f,
                            random = random,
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

    companion object {
        private val COLOR_TURQUOISE = Color(0xFF22D3EE)
        private val COLOR_GOLD = Color(0xFFF2C94C)
        private val COLOR_BRONZE = Color(0xFFB47B38)
        private val COLOR_ICE = Color(0xFFE2F9FF)
        private val COLOR_DAMAGE_RED = Color(0xFFFF4D6D)
        private val COLOR_CRIMSON = Color(0xFFE11D48)
    }
}
