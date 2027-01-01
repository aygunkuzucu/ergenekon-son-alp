package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import kotlin.math.hypot

/**
 * Represents the playable hero ALP and manages movement, collision bounds,
 * animation state, facing direction, and stat scaling from upgrades.
 */
class PlayerEntity {
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var radius: Float = GameConfig.PLAYER_RADIUS

    var hp: Float = GameConfig.PLAYER_BASE_MAX_HP
    var maxHp: Float = GameConfig.PLAYER_BASE_MAX_HP
    var moveSpeed: Float = GameConfig.PLAYER_BASE_SPEED
    var pickupRadius: Float = GameConfig.PLAYER_PICKUP_RADIUS

    var facingX: Float = 1f
    var facingY: Float = 0f
    var facingRight: Boolean = true
    var isMoving: Boolean = false
    var walkAnimTime: Float = 0f

    var invulnTimer: Float = 0f
    var hurtFlashTimer: Float = 0f
    var terrainSlowMultiplier: Float = 1f

    // Phase 7: Temporary non-mutating blessing/curse modifiers (cleared on reset/run end)
    var blessingSpeedMultiplier: Float = 1f
    var wolfInstinctSpeedBonus: Float = 0f
    var curseSpeedMultiplier: Float = 1f
    var flatArmor: Float = 0f
    var damageMitigationPct: Float = 0f
    var spiritShieldHp: Float = 0f
    var spiritShieldMaxHp: Float = 0f

    // Phase 8: Permanent Hall of Ancestors modifiers (strictly separate from temporary blessings)
    var permanentArmor: Float = 0f
    var permanentSpeedBonusPct: Float = 0f
    var permanentShieldEffectiveness: Float = 0f
    var lastStandRatio: Float = 0f
    var lastStandUsedThisRun: Boolean = false
    var lastStandTriggeredJustNow: Boolean = false

    // Phase 13: Hero class & mastery modifiers (strictly separate from blessings/permanents)
    var classHpMultiplier: Float = 1f
    var classArmorBonus: Float = 0f
    var classSpeedMultiplier: Float = 1f
    var classHealingEfficiency: Float = 1f
    var classSpiritMitigationPct: Float = 0f
    var classLowHpMitigationPct: Float = 0f
    var warriorEliteArmorBonus: Float = 0f
    var isDashing: Boolean = false
    // Phase 14: Legendary Skill Mod temporary buffs (strictly capped)
    var classAncestralWallMitigationPct: Float = 0f
    var classWindStepSpeedBonus: Float = 0f

    // Phase 16: Hero class combat-feel & animation state (strictly temporary, cleared on reset)
    var warriorGuardWindowTimer: Float = 0f
    var warriorCounterattackTimer: Float = 0f
    var spiritShieldBrokenFlashTimer: Float = 0f
    var spiritShieldGainFlashTimer: Float = 0f
    var finalSurgeFlashTimer: Float = 0f
    var attackAnimTimer: Float = 0f
    var attackAnimDuration: Float = 0.20f
    var attackAnimAngle: Float = 0f
    var attackAnimSwingDir: Int = 1
    var lastDamageAbsorbed: Float = 0f
    var lastDamageBrokeShield: Boolean = false
    var lastDamageMitigatedTotal: Float = 0f

    // Phase 29: Run-scoped Regional Relic (Bölgesel Emanetler) modifiers (cleared on reset/run end)
    var emanetMomentumSpeedBonus: Float = 0f
    var emanetSpeedPenalty: Float = 0f
    var emanetDodgeMitigationPct: Float = 0f
    var emanetArmorBonus: Float = 0f
    var emanetMitigationPct: Float = 0f

    // Upgrade levels
    var damageRank: Int = 1
    var speedRank: Int = 1
    var attackSpeedRank: Int = 1
    var healthRank: Int = 1
    var rangeRank: Int = 1
    var magnetRank: Int = 1

    fun reset() {
        x = 0f
        y = 0f
        vx = 0f
        vy = 0f
        hp = GameConfig.PLAYER_BASE_MAX_HP
        maxHp = GameConfig.PLAYER_BASE_MAX_HP
        moveSpeed = GameConfig.PLAYER_BASE_SPEED
        pickupRadius = GameConfig.PLAYER_PICKUP_RADIUS
        facingX = 1f
        facingY = 0f
        facingRight = true
        isMoving = false
        walkAnimTime = 0f
        invulnTimer = 0f
        hurtFlashTimer = 0f
        terrainSlowMultiplier = 1f
        blessingSpeedMultiplier = 1f
        wolfInstinctSpeedBonus = 0f
        curseSpeedMultiplier = 1f
        flatArmor = 0f
        damageMitigationPct = 0f
        spiritShieldHp = 0f
        spiritShieldMaxHp = 0f
        lastStandUsedThisRun = false
        lastStandTriggeredJustNow = false
        warriorEliteArmorBonus = 0f
        classSpiritMitigationPct = 0f
        classAncestralWallMitigationPct = 0f
        classWindStepSpeedBonus = 0f
        warriorGuardWindowTimer = 0f
        warriorCounterattackTimer = 0f
        spiritShieldBrokenFlashTimer = 0f
        spiritShieldGainFlashTimer = 0f
        finalSurgeFlashTimer = 0f
        attackAnimTimer = 0f
        attackAnimDuration = 0.20f
        attackAnimAngle = 0f
        attackAnimSwingDir = 1
        lastDamageAbsorbed = 0f
        lastDamageBrokeShield = false
        lastDamageMitigatedTotal = 0f
        emanetMomentumSpeedBonus = 0f
        emanetSpeedPenalty = 0f
        emanetDodgeMitigationPct = 0f
        emanetArmorBonus = 0f
        emanetMitigationPct = 0f
        isDashing = false
        damageRank = 1
        speedRank = 1
        attackSpeedRank = 1
        healthRank = 1
        rangeRank = 1
        magnetRank = 1
    }

    fun update(dt: Float, inputX: Float, inputY: Float) {
        if (!dt.isFinite() || dt <= 0f) return

        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (hurtFlashTimer > 0f) hurtFlashTimer = (hurtFlashTimer - dt).coerceAtLeast(0f)
        if (warriorGuardWindowTimer > 0f) warriorGuardWindowTimer = (warriorGuardWindowTimer - dt).coerceAtLeast(0f)
        if (warriorCounterattackTimer > 0f) warriorCounterattackTimer = (warriorCounterattackTimer - dt).coerceAtLeast(0f)
        if (spiritShieldBrokenFlashTimer > 0f) spiritShieldBrokenFlashTimer = (spiritShieldBrokenFlashTimer - dt).coerceAtLeast(0f)
        if (spiritShieldGainFlashTimer > 0f) spiritShieldGainFlashTimer = (spiritShieldGainFlashTimer - dt).coerceAtLeast(0f)
        if (finalSurgeFlashTimer > 0f) finalSurgeFlashTimer = (finalSurgeFlashTimer - dt).coerceAtLeast(0f)
        if (attackAnimTimer > 0f) attackAnimTimer = (attackAnimTimer - dt).coerceAtLeast(0f)

        val safeInX = if (inputX.isFinite()) inputX else 0f
        val safeInY = if (inputY.isFinite()) inputY else 0f

        val mag = hypot(safeInX, safeInY)
        if (mag > 0.08f) {
            val clamped = mag.coerceAtMost(1f)
            val nx = safeInX / mag
            val ny = safeInY / mag
            val slowMult = if (terrainSlowMultiplier.isFinite()) terrainSlowMultiplier.coerceIn(0.35f, 1.0f) else 1f
            val curseMult = if (curseSpeedMultiplier.isFinite()) curseSpeedMultiplier.coerceIn(0.55f, 1.0f) else 1f
            val blessMult = if (blessingSpeedMultiplier.isFinite()) blessingSpeedMultiplier.coerceIn(1.0f, 1.40f) else 1f
            val permSpdMult = 1f + (if (permanentSpeedBonusPct.isFinite()) permanentSpeedBonusPct.coerceIn(0f, 0.14f) else 0f)
            val wolfMult = 1f + (if (wolfInstinctSpeedBonus.isFinite()) wolfInstinctSpeedBonus.coerceIn(0f, 0.30f) else 0f)
            val windStepMult = 1f + (if (classWindStepSpeedBonus.isFinite()) classWindStepSpeedBonus.coerceIn(0f, 0.25f) else 0f)
            val classSpdMult = if (classSpeedMultiplier.isFinite()) classSpeedMultiplier.coerceIn(0.90f, 1.24f) else 1f
            val emanetSpdMult = (1f +
                (if (emanetMomentumSpeedBonus.isFinite()) emanetMomentumSpeedBonus.coerceIn(0f, 0.16f) else 0f) -
                (if (emanetSpeedPenalty.isFinite()) emanetSpeedPenalty.coerceIn(0f, 0.12f) else 0f))
                .coerceIn(0.85f, 1.18f)
            val effectiveSpeed = (moveSpeed * classSpdMult * permSpdMult * blessMult * wolfMult * windStepMult * emanetSpdMult * slowMult * curseMult).coerceIn(85f, 440f)
            vx = nx * effectiveSpeed * clamped
            vy = ny * effectiveSpeed * clamped
            facingX = nx
            facingY = ny
            if (nx > 0.08f) facingRight = true
            else if (nx < -0.08f) facingRight = false
            isMoving = true
            walkAnimTime += dt * (7.5f + clamped * 3.5f)
        } else {
            vx = 0f
            vy = 0f
            isMoving = false
            walkAnimTime += dt * 1.8f
        }

        x += vx * dt
        y += vy * dt

        // Guard against any non-finite drift and clamp strictly inside the valley basalt walls
        val minX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + radius
        val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - radius
        val minY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + radius
        val maxY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - radius
        x = if (x.isFinite()) x.coerceIn(minX, maxX) else 0f
        y = if (y.isFinite()) y.coerceIn(minY, maxY) else 0f
    }

    fun takeDamage(amount: Float): Boolean {
        if (!amount.isFinite() || amount <= 0f) return false
        if (invulnTimer > 0f || hp <= 0f) return false

        lastDamageAbsorbed = 0f
        lastDamageBrokeShield = false
        lastDamageMitigatedTotal = 0f

        val safeTempArmor = if (flatArmor.isFinite()) flatArmor.coerceAtLeast(0f) else 0f
        val safePermArmor = if (permanentArmor.isFinite()) permanentArmor.coerceIn(0f, 5f) else 0f
        val safeClassArmor = if (classArmorBonus.isFinite()) classArmorBonus.coerceIn(-2f, 6.5f) else 0f
        val safeEliteArmor = if (warriorEliteArmorBonus.isFinite()) warriorEliteArmorBonus.coerceIn(0f, 3.0f) else 0f
        val safeEmanetArmor = if (emanetArmorBonus.isFinite()) emanetArmorBonus.coerceIn(0f, 8.0f) else 0f
        val safeArmor = (safeTempArmor + safePermArmor + safeClassArmor + safeEliteArmor + safeEmanetArmor).coerceAtLeast(0f)
        val lowHpActive = maxHp > 0f && (hp / maxHp) <= 0.40f
        val lowHpMit = if (lowHpActive && classLowHpMitigationPct.isFinite()) classLowHpMitigationPct.coerceIn(0f, 0.22f) else 0f
        val spiritMit = if (classSpiritMitigationPct.isFinite()) classSpiritMitigationPct.coerceIn(0f, 0.25f) else 0f
        val wallMit = if (classAncestralWallMitigationPct.isFinite()) classAncestralWallMitigationPct.coerceIn(0f, 0.25f) else 0f
        val guardMit = if (warriorGuardWindowTimer > 0f) 0.20f else 0f
        val emanetMit = (if (emanetMitigationPct.isFinite()) emanetMitigationPct.coerceIn(0f, 0.20f) else 0f) +
            (if (emanetDodgeMitigationPct.isFinite()) emanetDodgeMitigationPct.coerceIn(0f, 0.14f) else 0f)
        val baseMit = if (damageMitigationPct.isFinite()) damageMitigationPct.coerceIn(0f, 0.45f) else 0f
        val safeMitigation = (baseMit + spiritMit + wallMit + lowHpMit + guardMit + emanetMit).coerceIn(0f, 0.60f)
        val mitigated = if (safeArmor > 0f || safeMitigation > 0f) {
            ((amount - safeArmor) * (1f - safeMitigation)).coerceAtLeast(1f)
        } else {
            amount
        }
        lastDamageMitigatedTotal = (amount - mitigated).coerceAtLeast(0f)

        val remainingAfterShield = if (spiritShieldHp > 0f) {
            val absorbed = minOf(spiritShieldHp, mitigated)
            spiritShieldHp = (spiritShieldHp - absorbed).coerceAtLeast(0f)
            lastDamageAbsorbed = absorbed
            if (spiritShieldHp <= 0f) {
                lastDamageBrokeShield = true
                spiritShieldBrokenFlashTimer = 0.45f
            }
            (mitigated - absorbed).coerceAtLeast(0f)
        } else {
            mitigated
        }

        val nextHp = hp - remainingAfterShield
        if (nextHp <= 0f && lastStandRatio > 0f && !lastStandUsedThisRun) {
            lastStandUsedThisRun = true
            lastStandTriggeredJustNow = true
            hp = (maxHp * lastStandRatio.coerceIn(0.05f, 0.30f)).coerceAtLeast(1f).coerceAtMost(maxHp)
            invulnTimer = 1.6f
            hurtFlashTimer = 0.30f
            return true
        }

        hp = nextHp.coerceIn(0f, maxHp)
        invulnTimer = GameConfig.PLAYER_INVULN_DURATION
        hurtFlashTimer = 0.22f
        return true
    }

    fun isAlive(): Boolean = hp > 0f
}
