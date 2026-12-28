package com.example.ergenekon.engine.classes

import androidx.compose.ui.graphics.Color
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.DamageText
import com.example.ergenekon.engine.EffectsHelper
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.ExperienceSystem
import com.example.ergenekon.engine.ImpactRing
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Particle
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.XpGem
import com.example.ergenekon.model.EnemyType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Deterministic, zero-allocation active skill & class-passive controller.
 *
 * Uses existing EnemyPool, Boss immunity/shield hooks, ImpactRing/Particle/DamageText pools,
 * and SoundEngine callbacks. Completely frozen when step() is not called (paused/overlays).
 */
class ClassAbilityController(
    private val random: Random = Random.Default,
) {
    var activeClassId: HeroClassId = HeroClassId.WARRIOR
        private set

    var cooldownRemaining: Float = 0f
        private set
    var cooldownTotal: Float = 7.0f
        private set

    // Active skill state (zero allocations — primitive fields + reused HashSets)
    var eagleArrowActive: Boolean = false
        private set
    var eagleArrowX: Float = 0f
        private set
    var eagleArrowY: Float = 0f
        private set
    var eagleArrowVx: Float = 0f
        private set
    var eagleArrowVy: Float = 0f
        private set
    var eagleArrowAngle: Float = 0f
        private set
    var eagleArrowLife: Float = 0f
        private set
    private var eagleArrowDamage: Float = 0f
    private val eagleHitIds = HashSet<Int>(24)

    var spiritCircleActive: Boolean = false
        private set
    var spiritCircleX: Float = 0f
        private set
    var spiritCircleY: Float = 0f
        private set
    var spiritCircleRadius: Float = 175f
        private set
    var spiritCircleLife: Float = 0f
        private set
    var spiritCircleMaxLife: Float = 4.2f
        private set
    private var spiritPulseTimer: Float = 0f
    private var spiritPulseDamage: Float = 0f

    var bloodRushActive: Boolean = false
        private set
    var bloodRushLife: Float = 0f
        private set
    private var bloodRushDirX: Float = 1f
    private var bloodRushDirY: Float = 0f
    private var bloodRushSpeed: Float = 860f
    private var bloodRushDamage: Float = 0f
    private val rushHitIds = HashSet<Int>(24)

    // Passives
    var warriorEliteStacks: Int = 0
        private set
    var warriorEliteArmorBonus: Float = 0f
        private set

    private var archerFocusTargetId: Int = -1
    var archerFocusStacks: Int = 0
        private set

    private var shamanHealCooldown: Float = 0f

    // Reusable callbacks wired by GameEngine
    var onScreenShake: ((Float) -> Unit)? = null
    var onEnemyKilledWithInfo: ((EnemyType, Boolean) -> Unit)? = null
    var onEliteKilled: ((Float, Float) -> Unit)? = null
    var onBossKilled: ((Float, Float) -> Unit)? = null
    var bossIgnoreDamage: ((EnemyEntity) -> Boolean)? = null
    var bossShieldAbsorb: ((EnemyEntity, Float) -> Float)? = null
    var onPlaySkillSound: ((ClassSkillId) -> Unit)? = null
    var globalDamageSupplier: (() -> Float)? = null
    var regenMultiplierSupplier: (() -> Float)? = null

    val isAnySkillActive: Boolean
        get() = eagleArrowActive || spiritCircleActive || bloodRushActive

    fun configureForClass(classId: HeroClassId) {
        activeClassId = classId
        val skill = HeroClassCatalog.get(classId).skill
        cooldownTotal = skill.cooldownSec
    }

    fun reset(classId: HeroClassId = activeClassId) {
        activeClassId = classId
        val skill = HeroClassCatalog.get(classId).skill
        cooldownTotal = skill.cooldownSec
        cooldownRemaining = 0f
        eagleArrowActive = false
        eagleArrowLife = 0f
        eagleHitIds.clear()
        spiritCircleActive = false
        spiritCircleLife = 0f
        spiritPulseTimer = 0f
        bloodRushActive = false
        bloodRushLife = 0f
        rushHitIds.clear()
        warriorEliteStacks = 0
        warriorEliteArmorBonus = 0f
        archerFocusTargetId = -1
        archerFocusStacks = 0
        shamanHealCooldown = 0f
    }

    fun clearActiveEffectsOnTransition() {
        eagleArrowActive = false
        eagleArrowLife = 0f
        eagleHitIds.clear()
        spiritCircleActive = false
        spiritCircleLife = 0f
        bloodRushActive = false
        bloodRushLife = 0f
        rushHitIds.clear()
    }

    fun onEliteDefeated(player: PlayerEntity) {
        if (activeClassId != HeroClassId.WARRIOR) return
        val nextArmor = (warriorEliteArmorBonus + HeroClassCaps.WARRIOR_ARMOR_PER_ELITE)
            .coerceAtMost(HeroClassCaps.WARRIOR_MAX_ELITE_ARMOR)
        if (nextArmor > warriorEliteArmorBonus) {
            warriorEliteArmorBonus = nextArmor
            warriorEliteStacks = (nextArmor / HeroClassCaps.WARRIOR_ARMOR_PER_ELITE).roundToInt()
            player.warriorEliteArmorBonus = warriorEliteArmorBonus
        }
    }

    fun onArcherHitTarget(enemyId: Int) {
        if (activeClassId != HeroClassId.ARCHER) return
        if (enemyId == archerFocusTargetId) {
            if (archerFocusStacks < HeroClassCaps.ARCHER_MAX_STACKS) {
                archerFocusStacks++
            }
        } else {
            archerFocusTargetId = enemyId
            archerFocusStacks = 1
        }
    }

    fun archerBonusCrit(): Float =
        if (activeClassId == HeroClassId.ARCHER) {
            (archerFocusStacks * HeroClassCaps.ARCHER_CRIT_PER_STACK).coerceIn(0f, 0.16f)
        } else {
            0f
        }

    fun berserkerRageMultiplier(player: PlayerEntity, mods: ClassEffectiveModifiers): Float {
        if (activeClassId != HeroClassId.BERSERKER || player.maxHp <= 0f) return 1f
        val hpRatio = (player.hp / player.maxHp).coerceIn(0f, 1f)
        // Scales linearly from 0% bonus at 100% HP up to rageBonusCap at <= 25% HP
        val missingScale = ((1f - hpRatio) / 0.75f).coerceIn(0f, 1f)
        val bonus = (missingScale * mods.rageBonusCap).coerceIn(0f, HeroClassCaps.MAX_RAGE_BONUS_CAP)
        return 1f + bonus
    }

    fun onXpGemCollected(
        player: PlayerEntity,
        mods: ClassEffectiveModifiers,
        damageTextPool: ObjectPool<DamageText>,
    ) {
        if (activeClassId != HeroClassId.SHAMAN) return
        if (shamanHealCooldown > 0f || !player.isAlive() || player.hp >= player.maxHp) return
        if (random.nextFloat() >= HeroClassCaps.SHAMAN_HEAL_CHANCE) return

        val regenMult = (regenMultiplierSupplier?.invoke() ?: 1f).coerceIn(0.25f, 1f)
        val healAmt = (player.maxHp * HeroClassCaps.SHAMAN_HEAL_RATIO * mods.healingEfficiencyMult * regenMult)
            .coerceAtLeast(1f)
        player.hp = (player.hp + healAmt).coerceAtMost(player.maxHp)
        shamanHealCooldown = HeroClassCaps.SHAMAN_HEAL_COOLDOWN_SEC
        damageTextPool.obtain()?.init(
            spawnX = player.x,
            spawnY = player.y - 26f,
            valueText = "+${healAmt.roundToInt()}",
            tint = COLOR_SHAMAN,
            crit = false,
            random = random,
        )
    }

    /**
     * Attempts to trigger the equipped class's active skill.
     * Strictly prevents duplicate activation while on cooldown or mid-charge.
     */
    fun activateSkill(
        player: PlayerEntity,
        mods: ClassEffectiveModifiers,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        impactRingPool: ObjectPool<ImpactRing>,
        experienceSystem: ExperienceSystem,
    ): Boolean {
        if (!player.isAlive() || cooldownRemaining > 0.01f) return false
        val def = HeroClassCatalog.get(activeClassId)
        val skill = def.skill
        val globalMult = (globalDamageSupplier?.invoke() ?: 1f).coerceIn(0.5f, 2.5f)
        val scaledBase = skill.baseDamage * mods.skillDamageMult * globalMult

        when (skill.id) {
            ClassSkillId.SHIELD_STRIKE -> {
                cooldownTotal = skill.cooldownSec
                cooldownRemaining = skill.cooldownSec
                impactRingPool.obtain()?.init(player.x, player.y, 18f, skill.range, 9f, 0.36f, COLOR_GOLD, true)
                EffectsHelper.burstParticles(
                    particlePool, player.x, player.y, count = 20,
                    speedMin = 80f, speedMax = 260f,
                    colorA = COLOR_GOLD, colorB = COLOR_ICE, size = 6f, random = random,
                )
                applyRadialDamage(
                    centerX = player.x,
                    centerY = player.y,
                    radius = skill.range,
                    damage = scaledBase,
                    staggerDuration = 0.85f,
                    knockbackStrength = 260f,
                    enemyPool = enemyPool,
                    gemPool = gemPool,
                    particlePool = particlePool,
                    damageTextPool = damageTextPool,
                    impactRingPool = impactRingPool,
                    experienceSystem = experienceSystem,
                    tint = COLOR_GOLD,
                )
                onScreenShake?.invoke(7.5f)
                onPlaySkillSound?.invoke(skill.id)
                return true
            }

            ClassSkillId.EAGLE_SHOT -> {
                cooldownTotal = skill.cooldownSec
                cooldownRemaining = skill.cooldownSec
                val angle = findAimAngle(player, enemyPool.active)
                val speed = 640f * mods.projectileSpeedMult
                eagleArrowActive = true
                eagleArrowX = player.x + cos(angle) * 18f
                eagleArrowY = player.y + sin(angle) * 18f
                eagleArrowVx = cos(angle) * speed
                eagleArrowVy = sin(angle) * speed
                eagleArrowAngle = angle
                eagleArrowLife = skill.durationSec
                eagleArrowDamage = scaledBase * mods.projectileDamageMult
                eagleHitIds.clear()
                impactRingPool.obtain()?.init(player.x, player.y, 10f, 52f, 4.5f, 0.20f, COLOR_ARCHER, false)
                onScreenShake?.invoke(3.5f)
                onPlaySkillSound?.invoke(skill.id)
                return true
            }

            ClassSkillId.SPIRIT_CIRCLE -> {
                cooldownTotal = skill.cooldownSec
                cooldownRemaining = skill.cooldownSec
                spiritCircleActive = true
                spiritCircleX = player.x
                spiritCircleY = player.y
                spiritCircleRadius = skill.range
                spiritCircleMaxLife = skill.durationSec * mods.effectDurationMult * mods.skillDurationMult
                spiritCircleLife = spiritCircleMaxLife
                spiritPulseTimer = 0.05f // Pulse immediately for snappy feedback
                spiritPulseDamage = scaledBase * mods.areaDamageMult
                val shieldGain = (player.maxHp * 0.14f * mods.healingEfficiencyMult).coerceAtLeast(10f)
                player.spiritShieldMaxHp = maxOf(player.spiritShieldMaxHp, shieldGain)
                player.spiritShieldHp = (player.spiritShieldHp + shieldGain).coerceAtMost(player.spiritShieldMaxHp + 20f)
                impactRingPool.obtain()?.init(player.x, player.y, 20f, spiritCircleRadius, 7f, 0.42f, COLOR_SHAMAN, true)
                onScreenShake?.invoke(4.0f)
                onPlaySkillSound?.invoke(skill.id)
                return true
            }

            ClassSkillId.BLOOD_RUSH -> {
                if (bloodRushActive) return false
                cooldownTotal = skill.cooldownSec
                cooldownRemaining = skill.cooldownSec
                val mag = hypot(player.facingX, player.facingY)
                bloodRushDirX = if (mag > 0.05f) player.facingX / mag else 1f
                bloodRushDirY = if (mag > 0.05f) player.facingY / mag else 0f
                bloodRushActive = true
                bloodRushLife = skill.durationSec
                bloodRushSpeed = skill.range / skill.durationSec
                bloodRushDamage = scaledBase * mods.meleeDamageMult
                rushHitIds.clear()
                player.isDashing = true
                player.invulnTimer = maxOf(player.invulnTimer, skill.durationSec + 0.08f)
                impactRingPool.obtain()?.init(player.x, player.y, 12f, 68f, 6f, 0.25f, COLOR_BERSERKER, false)
                onScreenShake?.invoke(6.0f)
                onPlaySkillSound?.invoke(skill.id)
                return true
            }
        }
    }

    fun update(
        rawDt: Float,
        player: PlayerEntity,
        mods: ClassEffectiveModifiers,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        impactRingPool: ObjectPool<ImpactRing>,
        experienceSystem: ExperienceSystem,
    ): Int {
        if (!rawDt.isFinite() || rawDt <= 0f) return 0
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_DELTA_SECONDS)

        if (cooldownRemaining > 0f) cooldownRemaining = (cooldownRemaining - dt).coerceAtLeast(0f)
        if (shamanHealCooldown > 0f) shamanHealCooldown = (shamanHealCooldown - dt).coerceAtLeast(0f)

        var kills = 0

        // 1. Archer Eagle Shot piercing projectile
        if (eagleArrowActive) {
            eagleArrowX += eagleArrowVx * dt
            eagleArrowY += eagleArrowVy * dt
            eagleArrowLife -= dt
            kills += resolveLineHits(
                x = eagleArrowX,
                y = eagleArrowY,
                hitRadius = 26f,
                damage = eagleArrowDamage,
                visitedIds = eagleHitIds,
                enemyPool = enemyPool,
                gemPool = gemPool,
                particlePool = particlePool,
                damageTextPool = damageTextPool,
                impactRingPool = impactRingPool,
                experienceSystem = experienceSystem,
                tint = COLOR_ARCHER,
            )
            val wall = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS
            val wallY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS
            if (eagleArrowLife <= 0f || kotlin.math.abs(eagleArrowX) > wall || kotlin.math.abs(eagleArrowY) > wallY) {
                eagleArrowActive = false
            }
        }

        // 2. Shaman Spirit Circle AoE field & protection
        if (spiritCircleActive) {
            spiritCircleLife -= dt
            val dxP = player.x - spiritCircleX
            val dyP = player.y - spiritCircleY
            val insideCircle = dxP * dxP + dyP * dyP <= spiritCircleRadius * spiritCircleRadius
            player.classSpiritMitigationPct = if (insideCircle) 0.22f else 0f

            spiritPulseTimer -= dt
            if (spiritPulseTimer <= 0f) {
                spiritPulseTimer = 0.55f
                kills += applyRadialDamage(
                    centerX = spiritCircleX,
                    centerY = spiritCircleY,
                    radius = spiritCircleRadius,
                    damage = spiritPulseDamage,
                    staggerDuration = 0.45f,
                    knockbackStrength = 60f,
                    enemyPool = enemyPool,
                    gemPool = gemPool,
                    particlePool = particlePool,
                    damageTextPool = damageTextPool,
                    impactRingPool = impactRingPool,
                    experienceSystem = experienceSystem,
                    tint = COLOR_SHAMAN,
                )
                impactRingPool.obtain()?.init(spiritCircleX, spiritCircleY, 22f, spiritCircleRadius, 4.5f, 0.30f, COLOR_SHAMAN, false)
            }
            if (spiritCircleLife <= 0f) {
                spiritCircleActive = false
                player.classSpiritMitigationPct = 0f
            }
        } else {
            player.classSpiritMitigationPct = 0f
        }

        // 3. Berserker Blood Rush forward charge
        if (bloodRushActive) {
            bloodRushLife -= dt
            val minX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + player.radius
            val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - player.radius
            val minY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + player.radius
            val maxY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - player.radius
            player.x = (player.x + bloodRushDirX * bloodRushSpeed * dt).coerceIn(minX, maxX)
            player.y = (player.y + bloodRushDirY * bloodRushSpeed * dt).coerceIn(minY, maxY)
            kills += resolveLineHits(
                x = player.x,
                y = player.y,
                hitRadius = player.radius + 36f,
                damage = bloodRushDamage,
                visitedIds = rushHitIds,
                enemyPool = enemyPool,
                gemPool = gemPool,
                particlePool = particlePool,
                damageTextPool = damageTextPool,
                impactRingPool = impactRingPool,
                experienceSystem = experienceSystem,
                tint = COLOR_BERSERKER,
            )
            if (bloodRushLife <= 0f) {
                bloodRushActive = false
                player.isDashing = false
            }
        } else if (player.isDashing) {
            player.isDashing = false
        }

        return kills
    }

    fun buildHudSnapshot(player: PlayerEntity, mods: ClassEffectiveModifiers): ClassSkillHudSnapshot {
        val def = HeroClassCatalog.get(activeClassId)
        val stacks: Int
        val label: String
        when (activeClassId) {
            HeroClassId.WARRIOR -> {
                stacks = warriorEliteStacks
                label = if (stacks > 0) "+${"%.1f".format(warriorEliteArmorBonus)} ARM" else ""
            }
            HeroClassId.ARCHER -> {
                stacks = archerFocusStacks
                label = if (stacks > 0) "+${stacks * 4}% CRT" else ""
            }
            HeroClassId.SHAMAN -> {
                stacks = if (shamanHealCooldown <= 0f) 1 else 0
                label = if (spiritCircleActive) "SHLD" else ""
            }
            HeroClassId.BERSERKER -> {
                val pct = ((berserkerRageMultiplier(player, mods) - 1f) * 100f).roundToInt()
                stacks = pct / 5
                label = if (pct > 0) "+$pct% DMG" else ""
            }
        }
        return ClassSkillHudSnapshot(
            classId = activeClassId,
            skillId = def.skill.id,
            cooldownRemaining = cooldownRemaining,
            cooldownTotal = cooldownTotal,
            isActive = isAnySkillActive,
            passiveStacks = stacks,
            passiveLabel = label,
        )
    }

    private fun findAimAngle(player: PlayerEntity, enemies: List<EnemyEntity>): Float {
        var nearestDistSq = Float.MAX_VALUE
        var targetX = player.x + player.facingX
        var targetY = player.y + player.facingY
        var found = false
        val seekSq = 560f * 560f
        for (i in enemies.indices) {
            val e = enemies[i]
            if (!e.active || e.hp <= 0f) continue
            val dx = e.x - player.x
            val dy = e.y - player.y
            val dSq = dx * dx + dy * dy
            if (dSq < nearestDistSq && dSq <= seekSq) {
                nearestDistSq = dSq
                targetX = e.x
                targetY = e.y
                found = true
            }
        }
        return if (found && hypot(targetX - player.x, targetY - player.y) > 0.1f) {
            atan2(targetY - player.y, targetX - player.x)
        } else {
            atan2(player.facingY, player.facingX)
        }
    }

    private fun applyRadialDamage(
        centerX: Float,
        centerY: Float,
        radius: Float,
        damage: Float,
        staggerDuration: Float,
        knockbackStrength: Float,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        impactRingPool: ObjectPool<ImpactRing>,
        experienceSystem: ExperienceSystem,
        tint: Color,
    ): Int {
        var kills = 0
        val active = enemyPool.active
        val rSq = radius * radius
        var i = active.lastIndex
        while (i >= 0) {
            val e = active[i]
            if (!e.active || e.hp <= 0f) {
                i--
                continue
            }
            val dx = e.x - centerX
            val dy = e.y - centerY
            val maxR = radius + e.radius
            if (dx * dx + dy * dy <= maxR * maxR && rSq > 0f) {
                val killed = damageEnemy(
                    enemy = e,
                    activeIndex = i,
                    rawDamage = damage,
                    staggerDuration = staggerDuration,
                    kbDirX = dx,
                    kbDirY = dy,
                    knockbackStrength = knockbackStrength,
                    enemyPool = enemyPool,
                    gemPool = gemPool,
                    particlePool = particlePool,
                    damageTextPool = damageTextPool,
                    impactRingPool = impactRingPool,
                    experienceSystem = experienceSystem,
                    tint = tint,
                )
                if (killed) kills++
            }
            i--
        }
        return kills
    }

    private fun resolveLineHits(
        x: Float,
        y: Float,
        hitRadius: Float,
        damage: Float,
        visitedIds: HashSet<Int>,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        impactRingPool: ObjectPool<ImpactRing>,
        experienceSystem: ExperienceSystem,
        tint: Color,
    ): Int {
        var kills = 0
        val active = enemyPool.active
        var i = active.lastIndex
        while (i >= 0) {
            val e = active[i]
            if (!e.active || e.hp <= 0f || visitedIds.contains(e.id)) {
                i--
                continue
            }
            val dx = e.x - x
            val dy = e.y - y
            val r = hitRadius + e.radius
            if (dx * dx + dy * dy <= r * r) {
                visitedIds.add(e.id)
                val killed = damageEnemy(
                    enemy = e,
                    activeIndex = i,
                    rawDamage = damage,
                    staggerDuration = 0.25f,
                    kbDirX = dx,
                    kbDirY = dy,
                    knockbackStrength = 140f,
                    enemyPool = enemyPool,
                    gemPool = gemPool,
                    particlePool = particlePool,
                    damageTextPool = damageTextPool,
                    impactRingPool = impactRingPool,
                    experienceSystem = experienceSystem,
                    tint = tint,
                )
                if (killed) kills++
            }
            i--
        }
        return kills
    }

    private fun damageEnemy(
        enemy: EnemyEntity,
        activeIndex: Int,
        rawDamage: Float,
        staggerDuration: Float,
        kbDirX: Float,
        kbDirY: Float,
        knockbackStrength: Float,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        impactRingPool: ObjectPool<ImpactRing>,
        experienceSystem: ExperienceSystem,
        tint: Color,
    ): Boolean {
        if (enemy.isBoss && bossIgnoreDamage?.invoke(enemy) == true) {
            damageTextPool.obtain()?.init(enemy.x, enemy.y - enemy.radius - 6f, "IMMUNE", tint, false, random)
            return false
        }
        val finalDmg = if (enemy.isBoss) {
            bossShieldAbsorb?.invoke(enemy, rawDamage) ?: rawDamage
        } else {
            rawDamage
        }
        if (finalDmg <= 0f || !finalDmg.isFinite()) return false

        enemy.hp = (enemy.hp - finalDmg).coerceAtLeast(0f)
        enemy.hitFlashTimer = 0.16f
        if (staggerDuration > 0f && !enemy.isBoss) {
            enemy.applySlow(0.30f, staggerDuration)
        }
        val dist = hypot(kbDirX, kbDirY).coerceAtLeast(0.001f)
        val kbScale = if (enemy.isBoss) 0.12f else 1.0f
        enemy.knockVx += (kbDirX / dist) * knockbackStrength * kbScale
        enemy.knockVy += (kbDirY / dist) * knockbackStrength * kbScale

        damageTextPool.obtain()?.init(
            spawnX = enemy.x,
            spawnY = enemy.y - enemy.radius,
            valueText = finalDmg.roundToInt().toString(),
            tint = tint,
            crit = true,
            random = random,
        )

        if (enemy.hp <= 0f) {
            val dropX = enemy.x
            val dropY = enemy.y
            val dropXp = enemy.xpValue
            val dropSeed = enemy.id * 0.7f
            val wasElite = enemy.isElite
            val wasBoss = enemy.isBoss
            val killedType = enemy.type
            enemyPool.releaseAtActiveIndex(activeIndex)
            experienceSystem.spawnGem(gemPool, dropX, dropY, dropXp, dropSeed)
            EffectsHelper.burstParticles(
                particlePool, dropX, dropY, count = if (wasBoss) 28 else if (wasElite) 18 else 10,
                speedMin = 60f, speedMax = 220f, colorA = tint, colorB = COLOR_ICE, size = 5.5f, random = random,
            )
            impactRingPool.obtain()?.init(dropX, dropY, 10f, if (wasBoss) 130f else 56f, 5f, 0.28f, tint, wasElite || wasBoss)
            if (wasBoss) onBossKilled?.invoke(dropX, dropY)
            else if (wasElite) onEliteKilled?.invoke(dropX, dropY)
            onEnemyKilledWithInfo?.invoke(killedType, wasElite || wasBoss)
            return true
        }
        return false
    }

    companion object {
        private val COLOR_GOLD = Color(0xFFF2C94C)
        private val COLOR_ARCHER = Color(0xFF34D399)
        private val COLOR_SHAMAN = Color(0xFF67E8F9)
        private val COLOR_BERSERKER = Color(0xFFFF4D6D)
        private val COLOR_ICE = Color(0xFFE2F9FF)
    }
}
