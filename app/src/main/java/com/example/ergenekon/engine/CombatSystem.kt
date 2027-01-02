package com.example.ergenekon.engine

import androidx.compose.ui.graphics.Color
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.blessings.BlessingCaps
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.model.EnemyType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Resolves sabre / class-signature attack hit detection against enemies, knockback, enemy deaths,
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
        val onWarriorHeavyHit: () -> Unit = {},
        val onBerserkerStrike: () -> Unit = {},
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
        val relicHitDamageMultiplier: (distSq: Float, isElite: Boolean, isBoss: Boolean) -> Float = { _, _, _ -> 1f },
        val onRelicSlashHit: (enemy: EnemyEntity, hitDamage: Float) -> Unit = { _, _ -> },
        val onRelicCloseKill: (distSq: Float) -> Unit = {},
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
                        val isCounterHit = slash.attackStyle == HeroClassId.WARRIOR && player.warriorCounterattackTimer > 0f
                        val counterMult = if (isCounterHit) 1.35f else 1f
                        if (isCounterHit) {
                            player.warriorCounterattackTimer = 0f
                        }
                        val relicMult = callbacks.relicHitDamageMultiplier(dSq, enemy.isElite, enemy.isBoss)
                            .let { if (it.isFinite()) it.coerceIn(1f, 2.15f) else 1f }
                        val rawDamage = slash.damage * comboMult * globalMult * woundedMult * slowedMult * counterMult * relicMult * if (isCrit) 1.5f else 1f
                        if (enemy.isBoss && callbacks.bossIgnoreDamage(enemy)) {
                            damageTextPool.obtain()?.init(
                                spawnX = enemy.x,
                                spawnY = enemy.y - enemy.radius - 6f,
                                valueText = "IMMUNE",
                                tint = COLOR_TURQUOISE,
                                crit = false,
                                random = random,
                                textStyle = DamageTextStyle.IMMUNE,
                            )
                            eIdx--
                            continue
                        }
                        val finalDamage = if (enemy.isBoss) {
                            callbacks.bossShieldAbsorb(enemy, rawDamage)
                        } else {
                            rawDamage
                        }
                        if (!finalDamage.isFinite()) {
                            eIdx--
                            continue
                        }
                        val shieldAbsorbed = enemy.isBoss && finalDamage < rawDamage - 0.5f
                        if (enemy.isBoss && finalDamage <= 0.01f) {
                            damageTextPool.obtain()?.init(
                                spawnX = enemy.x,
                                spawnY = enemy.y - enemy.radius - 6f,
                                valueText = "BLOCKED",
                                tint = COLOR_SHIELD_BLUE,
                                crit = false,
                                random = random,
                                textStyle = DamageTextStyle.BLOCKED,
                            )
                            callbacks.onImpactRing(enemy.x, enemy.y, 10f, 38f, 4f, 0.16f, COLOR_SHIELD_BLUE, false)
                            eIdx--
                            continue
                        }

                        enemy.hp = (enemy.hp - finalDamage).coerceAtLeast(0f)
                        enemy.hitFlashTimer = if (isCrit || isCounterHit) 0.19f else 0.13f
                        callbacks.onTargetHit(enemy.id)
                        callbacks.onRelicSlashHit(enemy, finalDamage)

                        // Distinct hit reactions for light / heavy / elite / boss targets
                        val norm = dist.coerceAtLeast(0.001f)
                        val weightKbMult = when {
                            enemy.isBoss -> 0.12f
                            enemy.isHeavyEnemy -> 0.45f
                            enemy.isElite -> 0.65f
                            else -> 1.0f
                        }
                        val classKbMult = when (slash.attackStyle) {
                            HeroClassId.WARRIOR -> if (isCounterHit) 1.45f else 1.25f
                            HeroClassId.BERSERKER -> 0.90f
                            HeroClassId.ARCHER -> 0.85f
                            HeroClassId.SHAMAN -> 0.80f
                        }
                        val kbScale = (if (isCrit) 1.32f else 1.0f) * weightKbMult * classKbMult
                        enemy.knockVx += (dx / norm) * GameConfig.WEAPON_KNOCKBACK * kbScale
                        enemy.knockVy += (dy / norm) * GameConfig.WEAPON_KNOCKBACK * kbScale

                        // Warrior heavy cleave gives a short controlled stagger/slow on non-boss foes
                        if (slash.isHeavyCleave && !enemy.isBoss) {
                            enemy.applySlow(if (enemy.isHeavyEnemy) 0.22f else 0.34f, if (isCounterHit) 0.42f else 0.26f)
                        }

                        // Spawn damage popup with distinct visual style
                        val popupStyle = when {
                            isCounterHit -> DamageTextStyle.STATUS
                            isCrit -> DamageTextStyle.CRIT
                            shieldAbsorbed -> DamageTextStyle.BLOCKED
                            else -> DamageTextStyle.NORMAL
                        }
                        val popupText = when {
                            isCounterHit -> "${finalDamage.roundToInt()} CTR!"
                            isCrit -> "${finalDamage.roundToInt()}!"
                            shieldAbsorbed -> "${finalDamage.roundToInt()} BLK"
                            else -> finalDamage.roundToInt().toString()
                        }
                        val popupColor = when {
                            isCounterHit -> COLOR_GOLD
                            isCrit -> if (slash.attackStyle == HeroClassId.ARCHER) COLOR_EMERALD_CRIT else COLOR_GOLD
                            shieldAbsorbed -> COLOR_SHIELD_BLUE
                            slash.attackStyle == HeroClassId.BERSERKER -> COLOR_DAMAGE_RED
                            slash.attackStyle == HeroClassId.SHAMAN -> COLOR_SHAMAN_TEXT
                            else -> COLOR_ICE
                        }
                        damageTextPool.obtain()?.init(
                            spawnX = enemy.x,
                            spawnY = enemy.y - enemy.radius,
                            valueText = popupText,
                            tint = popupColor,
                            crit = isCrit || isCounterHit,
                            random = random,
                            textStyle = popupStyle,
                        )
                        val sparkColorA = when (slash.attackStyle) {
                            HeroClassId.WARRIOR -> COLOR_GOLD
                            HeroClassId.ARCHER -> COLOR_EMERALD_CRIT
                            HeroClassId.SHAMAN -> COLOR_SHAMAN_TEXT
                            HeroClassId.BERSERKER -> COLOR_CRIMSON
                        }
                        EffectsHelper.burstParticles(
                            pool = particlePool,
                            x = enemy.x,
                            y = enemy.y,
                            count = if (isCrit || isCounterHit) 13 else if (slash.isHeavyCleave) 9 else 7,
                            speedMin = if (isCrit || isCounterHit) 95f else 65f,
                            speedMax = if (isCrit || isCounterHit) 265f else 205f,
                            colorA = sparkColorA,
                            colorB = if (isCrit || isCounterHit) COLOR_ICE else COLOR_GOLD,
                            size = if (isCrit || isCounterHit) 5.5f else if (slash.isHeavyCleave) 4.8f else 4.2f,
                            random = random,
                        )
                        // Impact cross-flash ring right at contact (ground shock ring for Warrior heavy hits)
                        val ringToR = when {
                            isCounterHit -> 68f
                            isCrit -> 56f
                            slash.isHeavyCleave -> 46f
                            else -> 34f
                        }
                        callbacks.onImpactRing(
                            enemy.x,
                            enemy.y,
                            if (isCrit || isCounterHit) 10f else 7f,
                            ringToR,
                            if (isCrit || isCounterHit || slash.isHeavyCleave) 5.2f else 3.2f,
                            if (isCrit || isCounterHit) 0.24f else 0.16f,
                            popupColor,
                            isCrit || isCounterHit || slash.isHeavyCleave,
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
                                count = if (wasBoss) 28 else if (wasElite) 22 else 14,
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
                            if (isCrit) {
                                callbacks.onCritHit()
                            }
                            if (wasBoss) {
                                callbacks.onBossKilled(dropX, dropY)
                                callbacks.onHitstop(0.036f)
                            } else if (wasElite) {
                                callbacks.onEliteKilled(dropX, dropY)
                                callbacks.onHitstop(0.032f)
                            } else if (isCrit || isCounterHit) {
                                callbacks.onHitstop(0.020f)
                            }
                            callbacks.onRelicCloseKill(dSq)
                            callbacks.onEnemyKilledWithInfo(killedType, wasElite || wasBoss)
                            callbacks.onEnemyKilled()
                            callbacks.onScreenShake(if (wasBoss) 11f else if (wasElite) 6.5f else if (isCrit || isCounterHit) 5.0f else if (slash.isHeavyCleave) 4.0f else 3.2f)
                        } else if (isCrit || isCounterHit) {
                            callbacks.onCritHit()
                            callbacks.onHitstop(0.018f)
                            callbacks.onScreenShake(if (isCounterHit) 5.2f else 4.0f)
                        } else {
                            callbacks.onEnemyHit()
                            when (slash.attackStyle) {
                                HeroClassId.WARRIOR -> callbacks.onWarriorHeavyHit()
                                HeroClassId.BERSERKER -> callbacks.onBerserkerStrike()
                                else -> Unit
                            }
                        }
                    }
                }
                eIdx = minOf(eIdx - 1, activeEnemies.lastIndex)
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
                    val wasGuarding = player.warriorGuardWindowTimer > 0f
                    if (player.takeDamage(incomingDmg)) {
                        when {
                            player.lastDamageBrokeShield -> {
                                damageTextPool.obtain()?.init(
                                    spawnX = player.x,
                                    spawnY = player.y - 26f,
                                    valueText = "SHIELD BREAK",
                                    tint = COLOR_SHIELD_BLUE,
                                    crit = false,
                                    random = random,
                                    textStyle = DamageTextStyle.STATUS,
                                )
                                callbacks.onImpactRing(player.x, player.y, 12f, 56f, 4.5f, 0.28f, COLOR_SHIELD_BLUE, false)
                            }
                            player.lastDamageAbsorbed > 0.5f -> {
                                damageTextPool.obtain()?.init(
                                    spawnX = player.x,
                                    spawnY = player.y - 26f,
                                    valueText = "BLK ${player.lastDamageAbsorbed.roundToInt()}",
                                    tint = COLOR_SHIELD_BLUE,
                                    crit = false,
                                    random = random,
                                    textStyle = DamageTextStyle.BLOCKED,
                                )
                            }
                            wasGuarding -> {
                                player.warriorCounterattackTimer = 2.5f
                                damageTextPool.obtain()?.init(
                                    spawnX = player.x,
                                    spawnY = player.y - 26f,
                                    valueText = "GUARD! -${(incomingDmg - player.lastDamageMitigatedTotal).coerceAtLeast(1f).roundToInt()}",
                                    tint = COLOR_GOLD,
                                    crit = false,
                                    random = random,
                                    textStyle = DamageTextStyle.STATUS,
                                )
                                callbacks.onImpactRing(player.x, player.y, 12f, 58f, 5f, 0.26f, COLOR_GOLD, true)
                            }
                            else -> {
                                damageTextPool.obtain()?.init(
                                    spawnX = player.x,
                                    spawnY = player.y - 22f,
                                    valueText = "-${(incomingDmg - player.lastDamageMitigatedTotal).coerceAtLeast(1f).roundToInt()}",
                                    tint = COLOR_DAMAGE_RED,
                                    crit = true,
                                    random = random,
                                    textStyle = DamageTextStyle.CRIT,
                                )
                            }
                        }
                        EffectsHelper.burstParticles(
                            pool = particlePool,
                            x = player.x,
                            y = player.y,
                            count = 9,
                            speedMin = 60f,
                            speedMax = 180f,
                            colorA = if (wasGuarding) COLOR_GOLD else COLOR_CRIMSON,
                            colorB = COLOR_GOLD,
                            size = 5f,
                            random = random,
                        )
                        callbacks.onPlayerHurt()
                        callbacks.onScreenShake(if (wasGuarding) 4.5f else 7.5f)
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
        private val COLOR_SHIELD_BLUE = Color(0xFF7DD3FC)
        private val COLOR_EMERALD_CRIT = Color(0xFF34D399)
        private val COLOR_SHAMAN_TEXT = Color(0xFF67E8F9)
        private val COLOR_ICE = Color(0xFFE2F9FF)
        private val COLOR_DAMAGE_RED = Color(0xFFFF4D6D)
        private val COLOR_CRIMSON = Color(0xFFE11D48)
    }
}
