package com.example.ergenekon.engine.emanet

import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.classes.ClassAbilityController
import com.example.ergenekon.model.RegionId
import kotlin.random.Random

/**
 * Manages run-scoped Regional Relics (Bölgesel Emanetler):
 * - 8 unique relics (max rank 3 each), zero duplicate draft cards, never offers maxed relics.
 * - Strictly run-scoped: resets on startNewRun() and returnToMenu(); preserved across
 *   pause/resume and advanceToNextStage().
 * - Zero per-frame heap allocations inside combat/movement hot paths.
 */
class RegionalRelicSystem(
    private val random: Random = Random.Default,
) {
    private val ranks = IntArray(RegionalRelicId.entries.size)
    val modifiers = RegionalRelicModifiers()

    // Reusable scratch list for draft candidate rolling
    private val candidatePool = ArrayList<RegionalRelicId>(RegionalRelicId.entries.size)

    // Volatile combat timers (reset on stage advance, run start, menu return)
    var momentumStacks: Int = 0
        private set
    private var momentumBuildTimer: Float = 0f
    private var momentumDecayTimer: Float = 0f
    var furyPulseTimer: Float = 0f
        private set
    private var closeKillHealCooldown: Float = 0f
    private var appliedMaxHpBonus: Float = 0f

    // One-shot zero-alloc combat feedback flags consumed by GameEngine
    var momentumMaxJustReached: Boolean = false
    var furyJustActivated: Boolean = false

    val totalRelicLevels: Int
        get() {
            var sum = 0
            for (i in ranks.indices) sum += ranks[i]
            return sum
        }

    val ownedRelicCount: Int
        get() {
            var count = 0
            for (i in ranks.indices) {
                if (ranks[i] > 0) count++
            }
            return count
        }

    fun getRank(id: RegionalRelicId): Int = ranks[id.ordinal]

    fun hasRelic(id: RegionalRelicId): Boolean = ranks[id.ordinal] > 0

    fun canApplyRelic(id: RegionalRelicId): Boolean = ranks[id.ordinal] < id.maxRank

    fun hasUpgradeableRelics(): Boolean {
        for (i in ranks.indices) {
            if (ranks[i] < RegionalRelicCaps.MAX_RANK) return true
        }
        return false
    }

    /**
     * Full reset on new run or return to main menu.
     * Reverts any flat Max HP delta previously applied to [player] when supplied.
     */
    fun resetRun(player: PlayerEntity? = null) {
        if (player != null && appliedMaxHpBonus > 0f) {
            player.maxHp = (player.maxHp - appliedMaxHpBonus).coerceAtLeast(1f)
            player.hp = player.hp.coerceAtMost(player.maxHp)
        }
        appliedMaxHpBonus = 0f
        for (i in ranks.indices) ranks[i] = 0
        modifiers.clear()
        resetVolatileTimers()
        if (player != null) {
            clearPlayerModifiers(player)
        }
    }

    /**
     * Clears volatile timers between stages while preserving collected relics and ranks.
     */
    fun resetStageTimers(player: PlayerEntity? = null) {
        resetVolatileTimers()
        if (player != null) {
            player.emanetMomentumSpeedBonus = 0f
            player.emanetDodgeMitigationPct = 0f
        }
    }

    private fun resetVolatileTimers() {
        momentumStacks = 0
        momentumBuildTimer = 0f
        momentumDecayTimer = 0f
        furyPulseTimer = 0f
        closeKillHealCooldown = 0f
        momentumMaxJustReached = false
        furyJustActivated = false
    }

    private fun clearPlayerModifiers(player: PlayerEntity) {
        player.emanetMomentumSpeedBonus = 0f
        player.emanetDodgeMitigationPct = 0f
        player.emanetSpeedPenalty = 0f
        player.emanetArmorBonus = 0f
        player.emanetMitigationPct = 0f
    }

    /**
     * Rolls up to [count] strictly unique non-maxed Regional Relic choices.
     * Guarantees the boss's [preferredRegion] relic appears if it is not yet maxed.
     * When all 8 relics are maxed at rank 3, returns a single safe fallback tribute card.
     */
    fun rollDraftChoices(
        preferredRegion: RegionId? = null,
        count: Int = RegionalRelicCaps.DEFAULT_DRAFT_COUNT,
    ): List<RegionalRelicOption> {
        val targetCount = count.coerceIn(1, 3)
        candidatePool.clear()
        for (id in RegionalRelicId.entries) {
            if (ranks[id.ordinal] < id.maxRank) {
                candidatePool.add(id)
            }
        }
        if (candidatePool.isEmpty()) {
            return listOf(
                RegionalRelicOption(
                    id = RegionalRelicCaps.FALLBACK_OPTION_ID,
                    relicId = null,
                    currentRank = RegionalRelicCaps.MAX_RANK,
                    nextRank = RegionalRelicCaps.MAX_RANK,
                    isRegionSignature = false,
                    isFallback = true,
                ),
            )
        }

        val result = ArrayList<RegionalRelicOption>(minOf(targetCount, candidatePool.size))
        val signatureRelic = preferredRegion?.let { RegionalRelicCatalog.forRegion(it) }
        if (signatureRelic != null && candidatePool.remove(signatureRelic)) {
            val cur = ranks[signatureRelic.ordinal]
            result.add(
                RegionalRelicOption(
                    id = "emanet_${signatureRelic.name}_${cur + 1}",
                    relicId = signatureRelic,
                    currentRank = cur,
                    nextRank = cur + 1,
                    isRegionSignature = true,
                ),
            )
        }

        while (result.size < targetCount && candidatePool.isNotEmpty()) {
            var totalWeight = 0
            for (i in candidatePool.indices) {
                totalWeight += candidatePool[i].rarity.draftWeight
            }
            var roll = random.nextInt(totalWeight.coerceAtLeast(1))
            var pickedIndex = 0
            for (i in candidatePool.indices) {
                roll -= candidatePool[i].rarity.draftWeight
                if (roll < 0) {
                    pickedIndex = i
                    break
                }
            }
            val picked = candidatePool.removeAt(pickedIndex)
            val cur = ranks[picked.ordinal]
            result.add(
                RegionalRelicOption(
                    id = "emanet_${picked.name}_${cur + 1}",
                    relicId = picked,
                    currentRank = cur,
                    nextRank = cur + 1,
                    isRegionSignature = false,
                ),
            )
        }
        return result
    }

    /**
     * Upgrades the selected relic by 1 rank (strictly capped at [RegionalRelicCaps.MAX_RANK]).
     * Returns true if applied, false if already maxed or invalid.
     */
    fun applyRelic(id: RegionalRelicId, player: PlayerEntity? = null): Boolean {
        val current = ranks[id.ordinal]
        if (current >= id.maxRank) return false
        ranks[id.ordinal] = (current + 1).coerceAtMost(id.maxRank)
        recompute(player)
        return true
    }

    /**
     * Recomputes all cached scalar modifiers and safely applies player Max HP delta
     * exactly once so repeated recomputations never infinitely inflate Max HP.
     */
    fun recompute(player: PlayerEntity? = null) {
        modifiers.clear()

        val talonRank = ranks[RegionalRelicId.IRON_MAW_TALON.ordinal]
        if (talonRank > 0) {
            modifiers.closeRangeBonus = RegionalRelicCatalog.closeRangeBonusForRank(talonRank)
                .coerceIn(0f, RegionalRelicCaps.MAX_CLOSE_RANGE_BONUS)
            modifiers.closeKillHeal = RegionalRelicCatalog.closeKillHealForRank(talonRank)
                .coerceIn(0f, 5f)
        }

        val frostRank = ranks[RegionalRelicId.FROSTFEATHER_SEAL.ordinal]
        if (frostRank > 0) {
            modifiers.momentumMaxSpeedBonus = RegionalRelicCatalog.momentumMaxSpeedForRank(frostRank)
                .coerceIn(0f, RegionalRelicCaps.MAX_SPEED_BONUS)
            modifiers.momentumDodgeMitigation = RegionalRelicCatalog.momentumDodgeMitForRank(frostRank)
                .coerceIn(0f, RegionalRelicCaps.MAX_DODGE_MITIGATION)
        }

        val brandRank = ranks[RegionalRelicId.CRIMSON_STEPPE_BRAND.ordinal]
        if (brandRank > 0) {
            modifiers.critChanceBonus = RegionalRelicCatalog.critChanceBonusForRank(brandRank)
                .coerceIn(0f, RegionalRelicCaps.MAX_BONUS_CRIT_CHANCE)
            modifiers.furyAttackSpeedBonus = RegionalRelicCatalog.furyAttackSpeedForRank(brandRank)
                .coerceIn(0f, RegionalRelicCaps.MAX_ATTACK_SPEED_PULSE)
        }

        val oathRank = ranks[RegionalRelicId.SHADOW_OATH_CUP.ordinal]
        if (oathRank > 0) {
            modifiers.oathMaxHpBonus = RegionalRelicCatalog.oathMaxHpBonusForRank(oathRank)
                .coerceIn(0f, 120f)
            modifiers.oathArmorBonus = RegionalRelicCatalog.oathArmorBonusForRank(oathRank)
                .coerceIn(0f, 8f)
            modifiers.oathMitigationPct = RegionalRelicCatalog.oathMitigationForRank(oathRank)
                .coerceIn(0f, RegionalRelicCaps.MAX_FLAT_MITIGATION)
            modifiers.oathSpeedPenalty = RegionalRelicCatalog.oathSpeedPenaltyForRank(oathRank)
                .coerceIn(0f, RegionalRelicCaps.MAX_SPEED_PENALTY)
        }

        val cinderRank = ranks[RegionalRelicId.CINDERHEART_ASH.ordinal]
        if (cinderRank > 0) {
            modifiers.burnDamageMult = (1f + RegionalRelicCatalog.burnDamageBonusForRank(cinderRank))
                .coerceIn(1f, RegionalRelicCaps.MAX_BURN_MULT)
            modifiers.burnDurationBonus = RegionalRelicCatalog.burnDurationBonusForRank(cinderRank)
                .coerceIn(0f, RegionalRelicCaps.MAX_BURN_DURATION_BONUS)
            modifiers.slashIgniteRatio = RegionalRelicCatalog.slashIgniteRatioForRank(cinderRank)
                .coerceIn(0f, 0.45f)
        }

        val mireRank = ranks[RegionalRelicId.MIRE_REED_TALISMAN.ordinal]
        if (mireRank > 0) {
            modifiers.areaDamageMult = (1f + RegionalRelicCatalog.mireAreaBonusForRank(mireRank))
                .coerceIn(1f, RegionalRelicCaps.MAX_AREA_DAMAGE_MULT)
            modifiers.durationMult = (1f + RegionalRelicCatalog.mireDurationBonusForRank(mireRank))
                .coerceIn(1f, RegionalRelicCaps.MAX_DURATION_MULT)
            modifiers.shieldRechargeSpeedMult = (1f + RegionalRelicCatalog.mireShieldRechargeBonusForRank(mireRank))
                .coerceIn(1f, 1.40f)
            modifiers.spiritShieldFloor = RegionalRelicCatalog.mireSpiritShieldFloorForRank(mireRank)
                .coerceIn(0f, 45f)
        }

        val skyRank = ranks[RegionalRelicId.SKY_ARROW_RUNE.ordinal]
        if (skyRank > 0) {
            modifiers.projectileDamageMult = (1f + RegionalRelicCatalog.skyProjectileDmgBonusForRank(skyRank))
                .coerceIn(1f, RegionalRelicCaps.MAX_PROJECTILE_DAMAGE_MULT)
            modifiers.projectileSpeedMult = (1f + RegionalRelicCatalog.skyProjectileSpeedBonusForRank(skyRank))
                .coerceIn(1f, RegionalRelicCaps.MAX_PROJECTILE_SPEED_MULT)
            modifiers.distantDamageBonus = RegionalRelicCatalog.skyDistantDmgBonusForRank(skyRank)
                .coerceIn(0f, RegionalRelicCaps.MAX_DISTANT_DAMAGE_BONUS)
        }

        val sealRank = ranks[RegionalRelicId.SOVEREIGNS_SEAL.ordinal]
        if (sealRank > 0) {
            modifiers.eliteBossDamageMult = (1f + RegionalRelicCatalog.sovereignEliteBossBonusForRank(sealRank))
                .coerceIn(1f, RegionalRelicCaps.MAX_ELITE_BOSS_MULT)
            modifiers.eliteHealRatio = RegionalRelicCatalog.sovereignEliteHealRatioForRank(sealRank)
                .coerceIn(0f, 0.20f)
            modifiers.eliteCooldownTrimSec = RegionalRelicCatalog.sovereignEliteCooldownTrimForRank(sealRank)
                .coerceIn(0f, 3.5f)
        }

        if (player != null) {
            val targetBonus = modifiers.oathMaxHpBonus
            val delta = targetBonus - appliedMaxHpBonus
            if (delta != 0f) {
                player.maxHp = (player.maxHp + delta).coerceAtLeast(1f)
                if (delta > 0f) {
                    player.hp = (player.hp + delta).coerceAtMost(player.maxHp)
                } else {
                    player.hp = player.hp.coerceAtMost(player.maxHp)
                }
                appliedMaxHpBonus = targetBonus
            }
            player.emanetArmorBonus = modifiers.oathArmorBonus
            player.emanetMitigationPct = modifiers.oathMitigationPct
            player.emanetSpeedPenalty = modifiers.oathSpeedPenalty
            val ratio = momentumStacks.toFloat() / RegionalRelicCaps.MOMENTUM_STACK_MAX.toFloat()
            player.emanetMomentumSpeedBonus = modifiers.momentumMaxSpeedBonus * ratio
            player.emanetDodgeMitigationPct = modifiers.momentumDodgeMitigation * ratio
        }
    }

    /**
     * Per-tick timer update for momentum stacks, fury pulse, and close-kill heal cooldown.
     * Zero allocations.
     */
    fun update(dt: Float, player: PlayerEntity) {
        if (!dt.isFinite() || dt <= 0f) return

        if (closeKillHealCooldown > 0f && closeKillHealCooldown.isFinite()) {
            closeKillHealCooldown = (closeKillHealCooldown - dt)
                .coerceIn(0f, RegionalRelicCaps.CLOSE_KILL_HEAL_COOLDOWN_SEC)
        } else {
            closeKillHealCooldown = 0f
        }
        if (furyPulseTimer > 0f && furyPulseTimer.isFinite()) {
            furyPulseTimer = (furyPulseTimer - dt)
                .coerceIn(0f, RegionalRelicCaps.FURY_PULSE_DURATION_SEC)
        } else {
            furyPulseTimer = 0f
        }

        if (modifiers.momentumMaxSpeedBonus > 0f) {
            if (!momentumBuildTimer.isFinite() || momentumBuildTimer < 0f) momentumBuildTimer = 0f
            if (!momentumDecayTimer.isFinite() || momentumDecayTimer < 0f) momentumDecayTimer = 0f
            if (player.isMoving) {
                momentumDecayTimer = 0f
                if (momentumStacks < RegionalRelicCaps.MOMENTUM_STACK_MAX) {
                    val prevStacks = momentumStacks
                    momentumBuildTimer = (momentumBuildTimer + dt)
                        .coerceAtMost(RegionalRelicCaps.MOMENTUM_STACK_INTERVAL_SEC * RegionalRelicCaps.MOMENTUM_STACK_MAX)
                    while (momentumBuildTimer >= RegionalRelicCaps.MOMENTUM_STACK_INTERVAL_SEC &&
                        momentumStacks < RegionalRelicCaps.MOMENTUM_STACK_MAX
                    ) {
                        momentumBuildTimer -= RegionalRelicCaps.MOMENTUM_STACK_INTERVAL_SEC
                        momentumStacks++
                    }
                    if (momentumStacks == RegionalRelicCaps.MOMENTUM_STACK_MAX && prevStacks < RegionalRelicCaps.MOMENTUM_STACK_MAX) {
                        momentumMaxJustReached = true
                    }
                } else {
                    momentumBuildTimer = 0f
                }
            } else if (momentumStacks > 0) {
                momentumBuildTimer = 0f
                momentumDecayTimer = (momentumDecayTimer + dt).coerceAtMost(RegionalRelicCaps.MOMENTUM_DECAY_SEC * 2f)
                if (momentumDecayTimer >= RegionalRelicCaps.MOMENTUM_DECAY_SEC) {
                    momentumDecayTimer -= RegionalRelicCaps.MOMENTUM_DECAY_SEC
                    momentumStacks = (momentumStacks - 1).coerceAtLeast(0)
                }
            } else {
                momentumBuildTimer = 0f
                momentumDecayTimer = 0f
            }
            val ratio = momentumStacks.toFloat() / RegionalRelicCaps.MOMENTUM_STACK_MAX.toFloat()
            player.emanetMomentumSpeedBonus = (modifiers.momentumMaxSpeedBonus * ratio)
                .coerceIn(0f, RegionalRelicCaps.MAX_SPEED_BONUS)
            player.emanetDodgeMitigationPct = (modifiers.momentumDodgeMitigation * ratio)
                .coerceIn(0f, RegionalRelicCaps.MAX_DODGE_MITIGATION)
        } else {
            momentumStacks = 0
            momentumBuildTimer = 0f
            momentumDecayTimer = 0f
            player.emanetMomentumSpeedBonus = 0f
            player.emanetDodgeMitigationPct = 0f
        }
    }

    /**
     * Returns combined contextual damage multiplier for a single hit based on distance
     * and whether the target is an Elite or Boss. Strictly finite and clamped.
     */
    fun computeHitDamageMultiplier(distSq: Float, isElite: Boolean, isBoss: Boolean): Float {
        var mult = 1f
        val safeDistSq = if (distSq.isFinite() && distSq >= 0f) distSq else 0f
        if (modifiers.closeRangeBonus > 0f && safeDistSq <= RegionalRelicCaps.CLOSE_RANGE_DIST_SQ) {
            mult *= (1f + modifiers.closeRangeBonus)
        }
        if (modifiers.distantDamageBonus > 0f && safeDistSq > RegionalRelicCaps.DISTANT_TARGET_DIST_SQ) {
            mult *= (1f + modifiers.distantDamageBonus)
        }
        if ((isElite || isBoss) && modifiers.eliteBossDamageMult > 1f) {
            mult *= modifiers.eliteBossDamageMult
        }
        return if (mult.isFinite()) mult.coerceIn(1f, 2.15f) else 1f
    }

    /**
     * Active cooldown multiplier from Crimson Steppe Brand's Fury Pulse.
     * Returns <= 1f when fury pulse is active (faster attacks).
     */
    fun activeAttackCooldownMultiplier(): Float {
        if (furyPulseTimer <= 0f || modifiers.furyAttackSpeedBonus <= 0f) return 1f
        return (1f / (1f + modifiers.furyAttackSpeedBonus)).coerceIn(0.75f, 1f)
    }

    /**
     * Triggered once per critical hit to start/refresh the Fury Pulse (non-stacking).
     */
    fun onCritHit(): Boolean {
        if (modifiers.furyAttackSpeedBonus <= 0f) return false
        if (furyPulseTimer <= 0f) {
            furyJustActivated = true
        }
        furyPulseTimer = RegionalRelicCaps.FURY_PULSE_DURATION_SEC
        return true
    }

    /**
     * Triggered on a close-range kill. Enforces a 1.2s cooldown so rapid kills never spam heal.
     */
    fun onCloseRangeKill(distSq: Float, player: PlayerEntity): Float {
        if (modifiers.closeKillHeal <= 0f || closeKillHealCooldown > 0f || !player.isAlive()) return 0f
        if (!player.hp.isFinite() || !player.maxHp.isFinite() || player.maxHp <= 0f) return 0f
        val safeDistSq = if (distSq.isFinite() && distSq >= 0f) distSq else Float.MAX_VALUE
        if (safeDistSq > RegionalRelicCaps.CLOSE_RANGE_DIST_SQ) return 0f
        val heal = modifiers.closeKillHeal * player.classHealingEfficiency.coerceIn(0.7f, 1.5f)
        if (!heal.isFinite() || heal <= 0f) return 0f
        val before = player.hp
        player.hp = (player.hp + heal).coerceAtMost(player.maxHp)
        closeKillHealCooldown = RegionalRelicCaps.CLOSE_KILL_HEAL_COOLDOWN_SEC
        return (player.hp - before).coerceAtLeast(0f)
    }

    /**
     * Triggered once per elite kill for Sovereign's Seal heal + skill cooldown reduction.
     */
    fun onEliteKilled(player: PlayerEntity, classAbilityController: ClassAbilityController?): Float {
        if (modifiers.eliteHealRatio <= 0f && modifiers.eliteCooldownTrimSec <= 0f) return 0f
        var healed = 0f
        if (modifiers.eliteHealRatio > 0f && player.isAlive() &&
            player.hp.isFinite() && player.maxHp.isFinite() && player.maxHp > 0f
        ) {
            val raw = player.maxHp * modifiers.eliteHealRatio * player.classHealingEfficiency.coerceIn(0.7f, 1.5f)
            if (raw.isFinite() && raw > 0f) {
                val before = player.hp
                player.hp = (player.hp + raw).coerceAtMost(player.maxHp)
                healed = (player.hp - before).coerceAtLeast(0f)
            }
        }
        if (modifiers.eliteCooldownTrimSec > 0f && classAbilityController != null) {
            classAbilityController.reduceCooldownBy(modifiers.eliteCooldownTrimSec)
        }
        return healed
    }

    /**
     * Builds an immutable snapshot list of collected relics for HUD rendering.
     */
    fun buildBadges(): List<RegionalRelicBadgeSnapshot> {
        val count = ownedRelicCount
        if (count == 0) return emptyList()
        val list = ArrayList<RegionalRelicBadgeSnapshot>(count)
        for (id in RegionalRelicId.entries) {
            val r = ranks[id.ordinal]
            if (r > 0) {
                list.add(RegionalRelicBadgeSnapshot(relicId = id, rank = r))
            }
        }
        return list
    }

    /**
     * Test/restore helper: strictly enforces 0..3 rank bounds.
     */
    fun setRankForTest(id: RegionalRelicId, rank: Int, player: PlayerEntity? = null) {
        ranks[id.ordinal] = rank.coerceIn(0, id.maxRank)
        recompute(player)
    }
}
