package com.example.ergenekon.engine

import androidx.compose.ui.graphics.Color
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.blessings.BlessingCaps
import com.example.ergenekon.model.EnemyType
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
        val onBossKilled: (Float, Float) -> Unit = { _, _ -> },
        val onEnemyKilledWithInfo: (EnemyType, Boolean) -> Unit = { _, _ -> },
        val onCritHit: () -> Unit = {},
        val onImpactRing: (x: Float, y: Float, fromR: Float, toR: Float, width: Float, life: Float, color: Color, crossFlash: Boolean) -> Unit = { _, _, _, _, _, _, _, _ -> },
        val onHitstop: (Float) -> Unit = {},
        val comboDamageMultiplier: () -> Float = { 1f },
        val bossIgnoreDamage: (EnemyEntity) -> Boolean = { false },
        val bossShieldAbsorb: (EnemyEntity, Float) -> Float = { _, dmg -> dmg },
        val critChanceBonus: () -> Float = { 0f },
        val globalDamageMultiplier: () -> Float = { 1f },
        val woundedDamageBonus: () -> Float = { 0f },
        val slowedDamageBonus: () -> Float = { 0f },
        val enemyContactDamageMultiplier: () -> Float = { 1f },
        val onTargetHit: (Int) -> Unit = {},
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

                        val totalCritChance = (BlessingCaps.BASE_CRIT_CHANCE + callbacks.critChanceBonus())
                            .coerceIn(0f, BlessingCaps.MAX_TOTAL_CRIT_CHANCE)
                        val isCrit = random.nextFloat() < totalCritChance
                        val comboMult = callbacks.comboDamageMultiplier()
                        val globalMult = callbacks.globalDamageMultiplier().coerceIn(0.5f, 2.0f)
                        val isWounded = enemy.maxHp > 0f && (enemy.hp / enemy.maxHp) <= BlessingCaps.WOUNDED_HP_RATIO_THRESHOLD
                        val woundedMult = if (isWounded) 1f + callbacks.woundedDamageBonus().coerceIn(0f, BlessingCaps.MAX_WOUNDED_DMG_BONUS) else 1f
                        val slowedMult = if (enemy.slowTimer > 0f) 1f + callbacks.slowedDamageBonus().coerceIn(0f, BlessingCaps.MAX_SLOWED_DMG_BONUS) else 1f
                        val rawDamage = slash.damage * comboMult * globalMult * woundedMult * slowedMult * if (isCrit) 1.5f else 1f
                        if (enemy.isBoss && callbacks.bossIgnoreDamage(enemy)) {
                            damageTextPool.obtain()?.init(
                                spawnX = enemy.x,
                                spawnY = enemy.y - enemy.radius - 6f,
                                valueText = "IMMUNE",
                                tint = COLOR_TURQUOISE,
                                crit = false,
                                random = random,
                            )
                            eIdx--
                            continue
                        }
                        val finalDamage = if (enemy.isBoss) {
                            callbacks.bossShieldAbsorb(enemy, rawDamage)
                        } else {
                            rawDamage
                        }
                        enemy.hp = (enemy.hp - finalDamage).coerceAtLeast(0f)
                        enemy.hitFlashTimer = if (isCrit) 0.18f else 0.13f
                        callbacks.onTargetHit(enemy.id)

                        // Apply knockback away from Alp (heavier punch on crits, boss resists knockback)
                        val norm = dist.coerceAtLeast(0.001f)
                        val kbScale = (if (isCrit) 1.38f else 1.0f) * (if (enemy.isBoss) 0.14f else 1.0f)
                        enemy.knockVx += (dx / norm) * GameConfig.WEAPON_KNOCKBACK * kbScale
                        enemy.knockVy += (dy / norm) * GameConfig.WEAPON_KNOCKBACK * kbScale

                        // Spawn damage popup & energetic hit spark burst
                        damageTextPool.obtain()?.init(
                            spawnX = enemy.x,
                            spawnY = enemy.y - enemy.radius,
                            valueText = if (isCrit) "${finalDamage.roundToInt()}!" else finalDamage.roundToInt().toString(),
                            tint = if (isCrit) COLOR_GOLD else COLOR_ICE,
                            crit = isCrit,
                            random = random,
                        )
                        EffectsHelper.burstParticles(
                            pool = particlePool,
                            x = enemy.x,
                            y = enemy.y,
                            count = if (isCrit) 13 else 7,
                            speedMin = if (isCrit) 90f else 65f,
                            speedMax = if (isCrit) 260f else 200f,
                            colorA = if (isCrit) COLOR_GOLD else COLOR_TURQUOISE,
                            colorB = if (isCrit) COLOR_ICE else COLOR_GOLD,
                            size = if (isCrit) 5.5f else 4.2f,
                            random = random,
                        )
                        // Impact cross-flash ring right at contact
                        callbacks.onImpactRing(
                            enemy.x,
                            enemy.y,
                            if (isCrit) 10f else 7f,
                            if (isCrit) 56f else 34f,
                            if (isCrit) 5.5f else 3.2f,
                            if (isCrit) 0.24f else 0.16f,
                            if (isCrit) COLOR_GOLD else COLOR_ICE,
                            isCrit,
                        )

                        if (enemy.hp <= 0f) {
                            killsThisTick++
                            val dropX = enemy.x
                            val dropY = enemy.y
                            val dropXp = enemy.xpValue
                            val dropSeed = enemy.id * 0.7f
                            val wasElite = enemy.isElite
                            val wasBoss = enemy.isBoss
                            val killedType = enemy.type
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
                                count = if (wasBoss) 32 else if (wasElite) 22 else 14,
                                speedMin = 60f,
                                speedMax = if (wasBoss) 300f else if (wasElite) 250f else 200f,
                                colorA = if (wasBoss || wasElite) COLOR_GOLD else COLOR_TURQUOISE,
                                colorB = if (wasBoss || wasElite) COLOR_CRIMSON else COLOR_GOLD,
                                size = if (wasBoss) 8.5f else if (wasElite) 7f else 6f,
                                random = random,
                            )
                            callbacks.onImpactRing(
                                dropX,
                                dropY,
                                12f,
                                if (wasBoss) 150f else if (wasElite) 94f else 54f,
                                if (wasBoss) 9f else if (wasElite) 7f else 4.5f,
                                if (wasBoss) 0.45f else if (wasElite) 0.34f else 0.24f,
                                if (wasBoss || wasElite) COLOR_GOLD else COLOR_TURQUOISE,
                                wasBoss || wasElite,
                            )
                            if (wasBoss) {
                                callbacks.onBossKilled(dropX, dropY)
                                callbacks.onHitstop(0.036f)
                            } else if (wasElite) {
                                callbacks.onEliteKilled(dropX, dropY)
                                callbacks.onHitstop(0.032f)
                            } else if (isCrit) {
                                callbacks.onHitstop(0.020f)
                            }
                            callbacks.onEnemyKilledWithInfo(killedType, wasElite || wasBoss)
                            callbacks.onEnemyKilled()
                            callbacks.onScreenShake(if (wasBoss) 11f else if (wasElite) 6.5f else if (isCrit) 4.8f else 3.4f)
                        } else if (isCrit) {
                            callbacks.onCritHit()
                            callbacks.onHitstop(0.018f)
                            callbacks.onScreenShake(4.0f)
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
                if (!enemy.active || enemy.hp <= 0f || enemy.bossSkipContactDamage) continue
                val dx = player.x - enemy.x
                val dy = player.y - enemy.y
                val combined = player.radius + enemy.radius - 4f
                if (dx * dx + dy * dy <= combined * combined) {
                    val dmgMult = callbacks.enemyContactDamageMultiplier().coerceIn(0.5f, 1.6f)
                    val incomingDmg = enemy.contactDamage * dmgMult
                    if (player.takeDamage(incomingDmg)) {
                        damageTextPool.obtain()?.init(
                            spawnX = player.x,
                            spawnY = player.y - 22f,
                            valueText = "-${incomingDmg.roundToInt()}",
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
