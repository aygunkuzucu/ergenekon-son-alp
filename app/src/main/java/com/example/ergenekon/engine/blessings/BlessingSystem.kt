package com.example.ergenekon.engine.blessings

import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.weapons.WeaponManager
import com.example.ergenekon.model.EquippedGear
import kotlin.random.Random

/**
 * Reusable pre-allocated runtime modifier snapshot mutated in-place whenever
 * blessings, equipment, or synergies change (zero per-frame heap allocations).
 */
class BlessingModifiers {
    var globalDamageMult: Float = 1f
    var critChanceBonus: Float = 0f
    var woundedDamageBonus: Float = 0f
    var slowedDamageBonus: Float = 0f
    var chainDamageMult: Float = 1f
    var chainRangeMult: Float = 1f
    var cooldownMult: Float = 1f
    var flatArmor: Float = 0f
    var damageMitigationPct: Float = 0f
    var regenPerSec: Float = 0f
    var moveSpeedMult: Float = 1f
    var goldMult: Float = 1f
    var xpMult: Float = 1f
    var spiritShieldMax: Float = 0f
    var spiritShieldRechargeSec: Float = BlessingCaps.SPIRIT_SHIELD_BASE_RECHARGE_SEC
    var wolfInstinctSpeedBonus: Float = 0f

    fun clear() {
        globalDamageMult = 1f
        critChanceBonus = 0f
        woundedDamageBonus = 0f
        slowedDamageBonus = 0f
        chainDamageMult = 1f
        chainRangeMult = 1f
        cooldownMult = 1f
        flatArmor = 0f
        damageMitigationPct = 0f
        regenPerSec = 0f
        moveSpeedMult = 1f
        goldMult = 1f
        xpMult = 1f
        spiritShieldMax = 0f
        spiritShieldRechargeSec = BlessingCaps.SPIRIT_SHIELD_BASE_RECHARGE_SEC
        wolfInstinctSpeedBonus = 0f
    }
}

/**
 * Manages temporary per-run Ancient Blessings, their balanced caps, temporary
 * shield/instinct timers, and synergy evaluation.
 *
 * Intentionally NOT persisted to SaveRepository — all blessings clear cleanly on
 * run end, death, restart, or return to main menu.
 */
class BlessingSystem(
    private val random: Random = Random.Default,
) {
    private val ranks = IntArray(BlessingId.entries.size)
    val modifiers = BlessingModifiers()
    private val activeSynergyIds = ArrayList<SynergyId>(SynergyId.entries.size)
    private val synergyFlags = BooleanArray(SynergyId.entries.size)

    // Temporary runtime timers (reset on run start, death, menu, stage clear transition)
    var wolfInstinctTimer: Float = 0f
        private set
    var spiritShieldRechargeTimer: Float = 0f
        private set
    private var regenRemainder: Float = 0f

    // Phase 29: Optional Regional Relic (Mire Reed Talisman) contributions
    var shieldFloorFromRelic: Float = 0f
    var shieldRechargeSpeedMult: Float = 1f

    // Reusable scratch list for candidate generation
    private val candidatePool = ArrayList<BlessingId>(BlessingId.entries.size)

    val totalBlessingLevels: Int
        get() {
            var sum = 0
            for (i in ranks.indices) sum += ranks[i]
            return sum
        }

    fun getRank(id: BlessingId): Int = ranks[id.ordinal]

    fun isSynergyActive(id: SynergyId): Boolean = synergyFlags[id.ordinal]

    fun getActiveSynergyIds(): List<SynergyId> = activeSynergyIds

    fun resetRun() {
        for (i in ranks.indices) ranks[i] = 0
        for (i in synergyFlags.indices) synergyFlags[i] = false
        activeSynergyIds.clear()
        modifiers.clear()
        wolfInstinctTimer = 0f
        spiritShieldRechargeTimer = 0f
        regenRemainder = 0f
        shieldFloorFromRelic = 0f
        shieldRechargeSpeedMult = 1f
    }

    /**
     * Resets volatile combat timers between stages while preserving run blessings.
     */
    fun resetStageTimers(player: PlayerEntity) {
        wolfInstinctTimer = 0f
        spiritShieldRechargeTimer = 0f
        regenRemainder = 0f
        if (modifiers.spiritShieldMax > 0f) {
            player.spiritShieldMaxHp = modifiers.spiritShieldMax
            player.spiritShieldHp = modifiers.spiritShieldMax
        } else {
            player.spiritShieldMaxHp = 0f
            player.spiritShieldHp = 0f
        }
        player.wolfInstinctSpeedBonus = 0f
    }

    fun hasAvailableChoices(): Boolean {
        for (id in BlessingId.entries) {
            if (ranks[id.ordinal] < id.maxRank) return true
        }
        return false
    }

    /**
     * Rolls up to [count] strictly distinct eligible blessing choices weighted by rarity.
     * Safely returns empty or smaller list if candidate pool is exhausted.
     */
    fun rollChoices(
        weaponManager: WeaponManager? = null,
        equippedGear: EquippedGear = EquippedGear(),
        count: Int = 3,
    ): List<BlessingOption> {
        val targetCount = count.coerceAtLeast(0)
        if (targetCount == 0) return emptyList()

        candidatePool.clear()
        for (id in BlessingId.entries) {
            if (ranks[id.ordinal] < id.maxRank) {
                candidatePool.add(id)
            }
        }
        if (candidatePool.isEmpty()) return emptyList()

        val result = ArrayList<BlessingOption>(minOf(targetCount, candidatePool.size))
        while (result.size < targetCount && candidatePool.isNotEmpty()) {
            var totalWeight = 0
            for (i in candidatePool.indices) {
                totalWeight += candidatePool[i].rarity.weight
            }
            var roll = random.nextInt(totalWeight.coerceAtLeast(1))
            var pickedIndex = 0
            for (i in candidatePool.indices) {
                roll -= candidatePool[i].rarity.weight
                if (roll < 0) {
                    pickedIndex = i
                    break
                }
            }
            val picked = candidatePool.removeAt(pickedIndex)
            val currentRank = ranks[picked.ordinal]
            val hint = SynergySystem.findPotentialSynergy(picked, this, weaponManager, equippedGear)
            result.add(
                BlessingOption(
                    id = picked,
                    currentRank = currentRank,
                    nextRank = (currentRank + 1).coerceAtMost(picked.maxRank),
                    maxRank = picked.maxRank,
                    category = picked.category,
                    rarity = picked.rarity,
                    accentHex = picked.accentHex,
                    synergyHintId = hint,
                )
            )
        }
        return result
    }

    /**
     * Grants one rank of the selected blessing up to its max rank.
     * Returns true if applied, false if already maxed.
     */
    fun applyBlessing(
        id: BlessingId,
        player: PlayerEntity,
        weaponManager: WeaponManager?,
        equippedGear: EquippedGear,
    ): Boolean {
        val idx = id.ordinal
        if (ranks[idx] >= id.maxRank) return false
        val oldShieldMax = modifiers.spiritShieldMax
        ranks[idx]++
        recompute(player, weaponManager, equippedGear)
        if (id == BlessingId.SPIRIT_SHIELD && modifiers.spiritShieldMax > oldShieldMax) {
            val delta = modifiers.spiritShieldMax - oldShieldMax
            player.spiritShieldHp = (player.spiritShieldHp + delta).coerceAtMost(modifiers.spiritShieldMax)
        }
        return true
    }

    /**
     * Direct rank setter for deterministic unit testing.
     */
    fun setRankForTest(
        id: BlessingId,
        rank: Int,
        player: PlayerEntity,
        weaponManager: WeaponManager? = null,
        equippedGear: EquippedGear = EquippedGear(),
    ) {
        ranks[id.ordinal] = rank.coerceIn(0, id.maxRank)
        recompute(player, weaponManager, equippedGear)
        if (modifiers.spiritShieldMax > 0f && player.spiritShieldHp <= 0f) {
            player.spiritShieldHp = modifiers.spiritShieldMax
        }
    }

    /**
     * Recomputes all blessing bonuses and active real synergies into the reused [modifiers] object.
     * Call on discrete events (blessing pick, weapon evolve, passive upgrade, gear swap) — never per frame.
     */
    fun recompute(
        player: PlayerEntity,
        weaponManager: WeaponManager?,
        equippedGear: EquippedGear,
    ) {
        val m = modifiers
        m.clear()

        val wrathRank = getRank(BlessingId.TENGRIS_WRATH)
        val eagleRank = getRank(BlessingId.EAGLES_EYE)
        val bloodRank = getRank(BlessingId.BLOOD_EDGE)
        val stormRank = getRank(BlessingId.STORM_SOUL)
        val ironRank = getRank(BlessingId.IRON_WILL)
        val wolfRank = getRank(BlessingId.WOLFS_INSTINCT)
        val breathRank = getRank(BlessingId.ETERNAL_BREATH)
        val shieldRank = getRank(BlessingId.SPIRIT_SHIELD)
        val swiftRank = getRank(BlessingId.SWIFT_WIND)
        val goldRank = getRank(BlessingId.GOLDEN_FORTUNE)
        val xpRank = getRank(BlessingId.ANCIENT_KNOWLEDGE)
        val relicRank = getRank(BlessingId.RELIC_RESONANCE)

        var evolvedCount = 0
        if (weaponManager != null) {
            val weapons = weaponManager.ownedWeapons
            for (i in weapons.indices) {
                if (weapons[i].isEvolved) evolvedCount++
            }
        }

        // Base blessing bonuses
        var globalDmgBonus = wrathRank * BlessingCaps.TENGRIS_WRATH_DMG_PER_RANK
        val relicDmgBonus = (evolvedCount * relicRank * BlessingCaps.RELIC_RESONANCE_DMG_PER_EVOLVED_PER_RANK)
            .coerceAtMost(BlessingCaps.MAX_RELIC_RESONANCE_DMG)
        globalDmgBonus += relicDmgBonus

        var critBonus = eagleRank * BlessingCaps.EAGLES_EYE_CRIT_PER_RANK
        var woundedBonus = bloodRank * BlessingCaps.BLOOD_EDGE_WOUNDED_PER_RANK
        var slowedBonus = 0f
        var chainDmgBonus = stormRank * BlessingCaps.STORM_SOUL_DMG_PER_RANK
        var chainRngBonus = stormRank * BlessingCaps.STORM_SOUL_RANGE_PER_RANK
        var cdrBonus = (evolvedCount * relicRank * BlessingCaps.RELIC_RESONANCE_CDR_PER_EVOLVED_PER_RANK)
            .coerceAtMost(BlessingCaps.MAX_RELIC_RESONANCE_CDR)
        var speedBonus = swiftRank * BlessingCaps.SWIFT_WIND_SPEED_PER_RANK
        var shieldMax = if (shieldRank > 0) {
            BlessingCaps.SPIRIT_SHIELD_BASE + shieldRank * BlessingCaps.SPIRIT_SHIELD_PER_RANK
        } else {
            0f
        }
        var shieldRecharge = if (shieldRank > 0) {
            (BlessingCaps.SPIRIT_SHIELD_BASE_RECHARGE_SEC - (shieldRank - 1) * BlessingCaps.SPIRIT_SHIELD_RECHARGE_STEP_SEC)
                .coerceAtLeast(BlessingCaps.SPIRIT_SHIELD_MIN_RECHARGE_SEC)
        } else {
            BlessingCaps.SPIRIT_SHIELD_BASE_RECHARGE_SEC
        }

        // Real engine-verified synergies
        SynergySystem.evaluate(this, weaponManager, equippedGear, synergyFlags, activeSynergyIds)
        if (synergyFlags[SynergyId.SKY_TEMPEST.ordinal]) {
            chainDmgBonus += 0.15f
            chainRngBonus += 0.15f
        }
        if (synergyFlags[SynergyId.TENGRIS_DECREE.ordinal]) {
            globalDmgBonus += 0.12f
        }
        if (synergyFlags[SynergyId.SCORCHED_HUNT.ordinal]) {
            critBonus += 0.08f
            woundedBonus += 0.12f
        }
        if (synergyFlags[SynergyId.SHACKLED_BLOOD.ordinal]) {
            slowedBonus += 0.14f
        }
        if (synergyFlags[SynergyId.IRON_BASTION.ordinal] && shieldMax > 0f) {
            shieldMax += 12f
            shieldRecharge = (shieldRecharge * 0.90f).coerceAtLeast(BlessingCaps.SPIRIT_SHIELD_MIN_RECHARGE_SEC)
        }
        if (synergyFlags[SynergyId.NOMAD_BLADE.ordinal]) {
            cdrBonus += 0.08f
            speedBonus += 0.06f
        }

        // Enforce strict global caps so no build breaks game balance
        val maxAllowedCritBonus = (BlessingCaps.MAX_TOTAL_CRIT_CHANCE - BlessingCaps.BASE_CRIT_CHANCE).coerceAtLeast(0f)
        m.globalDamageMult = 1f + globalDmgBonus.coerceIn(0f, BlessingCaps.MAX_GLOBAL_DMG_BONUS)
        m.critChanceBonus = critBonus.coerceIn(0f, maxAllowedCritBonus)
        m.woundedDamageBonus = woundedBonus.coerceIn(0f, BlessingCaps.MAX_WOUNDED_DMG_BONUS)
        m.slowedDamageBonus = slowedBonus.coerceIn(0f, BlessingCaps.MAX_SLOWED_DMG_BONUS)
        m.chainDamageMult = 1f + chainDmgBonus.coerceIn(0f, BlessingCaps.MAX_CHAIN_DMG_BONUS)
        m.chainRangeMult = 1f + chainRngBonus.coerceIn(0f, BlessingCaps.MAX_CHAIN_RANGE_BONUS)
        m.cooldownMult = (1f - cdrBonus).coerceIn(BlessingCaps.MIN_COOLDOWN_MULT, 1f)
        m.flatArmor = (ironRank * BlessingCaps.IRON_WILL_FLAT_ARMOR_PER_RANK).coerceAtLeast(0f)
        m.damageMitigationPct = (ironRank * BlessingCaps.IRON_WILL_MITIGATION_PER_RANK)
            .coerceIn(0f, BlessingCaps.MAX_DAMAGE_MITIGATION_PCT)
        m.regenPerSec = (breathRank * BlessingCaps.ETERNAL_BREATH_REGEN_PER_RANK)
            .coerceIn(0f, BlessingCaps.MAX_REGEN_PER_SEC)
        m.moveSpeedMult = 1f + speedBonus.coerceIn(0f, BlessingCaps.MAX_BLESSING_SPEED_BONUS)
        m.goldMult = 1f + (goldRank * BlessingCaps.GOLDEN_FORTUNE_GOLD_PER_RANK)
            .coerceIn(0f, BlessingCaps.MAX_GOLD_BONUS)
        m.xpMult = 1f + (xpRank * BlessingCaps.ANCIENT_KNOWLEDGE_XP_PER_RANK)
            .coerceIn(0f, BlessingCaps.MAX_XP_BONUS)
        val shieldEffMult = 1f + (if (player.permanentShieldEffectiveness.isFinite()) player.permanentShieldEffectiveness.coerceIn(0f, 0.38f) else 0f)
        val relicShieldFloor = if (shieldFloorFromRelic.isFinite()) shieldFloorFromRelic.coerceIn(0f, 45f) else 0f
        val combinedShield = maxOf(shieldMax, relicShieldFloor)
        m.spiritShieldMax = if (combinedShield > 0f) {
            (combinedShield.coerceIn(0f, BlessingCaps.SPIRIT_SHIELD_MAX_CAP) * shieldEffMult).coerceAtMost(75f)
        } else {
            0f
        }
        val safeRechargeMult = if (shieldRechargeSpeedMult.isFinite()) shieldRechargeSpeedMult.coerceIn(1f, 1.40f) else 1f
        m.spiritShieldRechargeSec = (shieldRecharge / safeRechargeMult).coerceAtLeast(1.8f)
        m.wolfInstinctSpeedBonus = if (wolfRank > 0) {
            (BlessingCaps.WOLFS_INSTINCT_SPEED_BASE + (wolfRank - 1) * BlessingCaps.WOLFS_INSTINCT_SPEED_STEP)
                .coerceIn(0f, BlessingCaps.WOLFS_INSTINCT_MAX_SPEED_BONUS)
        } else {
            0f
        }

        // Sync non-mutating runtime fields onto PlayerEntity
        player.blessingSpeedMultiplier = m.moveSpeedMult
        player.flatArmor = m.flatArmor
        player.damageMitigationPct = m.damageMitigationPct
        player.spiritShieldMaxHp = m.spiritShieldMax
        if (player.spiritShieldHp > m.spiritShieldMax) {
            player.spiritShieldHp = m.spiritShieldMax
        }
    }

    /**
     * Called when Alp takes real damage (HP or Spirit Shield) to trigger Wolf's Instinct
     * and reset the calm recharge timer for Spirit Shield.
     */
    fun onPlayerDamaged(player: PlayerEntity) {
        if (modifiers.wolfInstinctSpeedBonus > 0f) {
            wolfInstinctTimer = BlessingCaps.WOLFS_INSTINCT_DURATION_SEC
            player.wolfInstinctSpeedBonus = modifiers.wolfInstinctSpeedBonus
        }
        if (modifiers.spiritShieldMax > 0f) {
            spiritShieldRechargeTimer = modifiers.spiritShieldRechargeSec
        }
    }

    /**
     * Zero-allocation per-frame tick driven by GameEngine.step().
     */
    fun update(
        dt: Float,
        player: PlayerEntity,
        curseRegenMultiplier: Float = 1f,
    ) {
        if (!dt.isFinite() || dt <= 0f || !player.isAlive()) return

        // 1. Wolf's Instinct temporary speed burst
        if (wolfInstinctTimer > 0f) {
            wolfInstinctTimer = (wolfInstinctTimer - dt).coerceAtLeast(0f)
            player.wolfInstinctSpeedBonus = if (wolfInstinctTimer > 0f) {
                modifiers.wolfInstinctSpeedBonus
            } else {
                0f
            }
        } else if (player.wolfInstinctSpeedBonus != 0f) {
            player.wolfInstinctSpeedBonus = 0f
        }

        // 2. Eternal Breath controlled health regeneration (respects Dark Forest Cursed Ground)
        if (modifiers.regenPerSec > 0f && player.hp < player.maxHp) {
            val safeRegenMult = if (curseRegenMultiplier.isFinite()) curseRegenMultiplier.coerceIn(0.25f, 1.0f) else 1f
            regenRemainder += modifiers.regenPerSec * safeRegenMult * dt
            if (regenRemainder >= 0.25f) {
                val heal = regenRemainder
                regenRemainder = 0f
                player.hp = (player.hp + heal).coerceAtMost(player.maxHp)
            }
        } else {
            regenRemainder = 0f
        }

        // 3. Spirit Shield regeneration after avoiding damage
        if (modifiers.spiritShieldMax > 0f && player.spiritShieldHp < modifiers.spiritShieldMax) {
            if (spiritShieldRechargeTimer > 0f) {
                spiritShieldRechargeTimer = (spiritShieldRechargeTimer - dt).coerceAtLeast(0f)
            } else {
                player.spiritShieldHp = modifiers.spiritShieldMax
                player.spiritShieldGainFlashTimer = 0.40f
            }
        }
    }

    fun buildBadges(): List<BlessingBadgeSnapshot> {
        val list = ArrayList<BlessingBadgeSnapshot>(BlessingId.entries.size)
        for (id in BlessingId.entries) {
            val r = ranks[id.ordinal]
            if (r > 0) {
                list.add(
                    BlessingBadgeSnapshot(
                        id = id,
                        shortCode = id.shortCode,
                        rank = r,
                        maxRank = id.maxRank,
                        category = id.category,
                        rarity = id.rarity,
                        accentHex = id.accentHex,
                    )
                )
            }
        }
        return list
    }

    fun buildSynergySnapshots(): List<SynergySnapshot> {
        if (activeSynergyIds.isEmpty()) return emptyList()
        val list = ArrayList<SynergySnapshot>(activeSynergyIds.size)
        for (i in activeSynergyIds.indices) {
            list.add(SynergySystem.snapshot(activeSynergyIds[i]))
        }
        return list
    }
}
