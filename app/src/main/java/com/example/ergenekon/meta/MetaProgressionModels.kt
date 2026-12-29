package com.example.ergenekon.meta

import androidx.compose.runtime.Immutable
import com.example.ergenekon.model.RegionId

/**
 * Immutable persisted permanent progression state stored safely inside SaveRecord.
 * Never holds temporary Phase 7 blessings or active curses.
 */
@Immutable
data class MetaProgressionState(
    val talentRanks: Map<TalentId, Int> = emptyMap(),
    val unlockedRelicIds: Set<RelicId> = emptySet(),
    val equippedRelicIds: List<RelicId> = emptyList(),
    val claimedAchievementIds: Set<AchievementId> = emptySet(),
    val totalVictories: Int = 0,
    val bossVictories: Int = 0,
    val cursedVictories: Int = 0,
    val lifetimeKills: Int = 0,
    val highestCombo: Int = 0,
    val evolvedWeaponIds: Set<String> = emptySet(),
    val totalGoldEarned: Int = 0,
    val totalGoldSpent: Int = 0,
    val achievementGoldClaimed: Int = 0,
    val campaignVictoryAchieved: Boolean = false,
    // Phase 12: Trial & Endless achievement tracking counters (persisted safely)
    val completedTrialCount: Int = 0,
    val endlessBestWave: Int = 0,
    val endlessBestBosses: Int = 0,
    val endlessBestTimeSeconds: Int = 0,
    // Phase 13: Class & mastery achievement tracking counters (persisted safely)
    val unlockedClassCount: Int = 1,
    val masteredClassCount: Int = 0,
    val classVictoryIds: Set<String> = emptySet(),
    val classEliteIds: Set<String> = emptySet(),
    val classTrialIds: Set<String> = emptySet(),
) {
    val maxRelicSlots: Int
        get() = (PermanentCaps.BASE_RELIC_SLOTS + (talentRanks[TalentId.RELIC_SLOTS] ?: 0))
            .coerceIn(PermanentCaps.BASE_RELIC_SLOTS, PermanentCaps.MAX_RELIC_SLOTS)

    val totalTalentRanks: Int
        get() = talentRanks.values.sum()

    fun rankOf(id: TalentId): Int = (talentRanks[id] ?: 0).coerceIn(0, id.maxRank)

    fun progressionLevel(completedAchievementsCount: Int): Int =
        1 + (totalTalentRanks / 3) + (unlockedRelicIds.size / 2) + (completedAchievementsCount / 2) + totalVictories
}

/**
 * Reusable runtime permanent modifier snapshot mutated in-place only on discrete
 * menu/equip/upgrade events — strictly separate from run-scoped BlessingModifiers.
 */
class PermanentModifiers {
    var globalDamageBonusPct: Float = 0f
    var evolvedDamageBonusPct: Float = 0f
    var critChanceBonusPct: Float = 0f
    var flatArmor: Float = 0f
    var maxHpBonusPct: Float = 0f
    var shieldEfficiencyPct: Float = 0f
    var regenPerSec: Float = 0f
    var moveSpeedBonusPct: Float = 0f
    var lastStandRatio: Float = 0f
    var xpBonusPct: Float = 0f
    var chestBonusPct: Float = 0f
    var goldBonusPct: Float = 0f
    var swordMasteryPct: Float = 0f
    var lightningMasteryPct: Float = 0f
    var spiritMasteryPct: Float = 0f
    var spiritDurationBonusPct: Float = 0f

    fun clear() {
        globalDamageBonusPct = 0f
        evolvedDamageBonusPct = 0f
        critChanceBonusPct = 0f
        flatArmor = 0f
        maxHpBonusPct = 0f
        shieldEfficiencyPct = 0f
        regenPerSec = 0f
        moveSpeedBonusPct = 0f
        lastStandRatio = 0f
        xpBonusPct = 0f
        chestBonusPct = 0f
        goldBonusPct = 0f
        swordMasteryPct = 0f
        lightningMasteryPct = 0f
        spiritMasteryPct = 0f
        spiritDurationBonusPct = 0f
    }

    fun copyFrom(other: PermanentModifiers) {
        globalDamageBonusPct = other.globalDamageBonusPct
        evolvedDamageBonusPct = other.evolvedDamageBonusPct
        critChanceBonusPct = other.critChanceBonusPct
        flatArmor = other.flatArmor
        maxHpBonusPct = other.maxHpBonusPct
        shieldEfficiencyPct = other.shieldEfficiencyPct
        regenPerSec = other.regenPerSec
        moveSpeedBonusPct = other.moveSpeedBonusPct
        lastStandRatio = other.lastStandRatio
        xpBonusPct = other.xpBonusPct
        chestBonusPct = other.chestBonusPct
        goldBonusPct = other.goldBonusPct
        swordMasteryPct = other.swordMasteryPct
        lightningMasteryPct = other.lightningMasteryPct
        spiritMasteryPct = other.spiritMasteryPct
        spiritDurationBonusPct = other.spiritDurationBonusPct
    }
}

@Immutable
data class RunSummarySnapshot(
    val survivalSeconds: Int = 0,
    val totalKills: Int = 0,
    val eliteKills: Int = 0,
    val highestLevel: Int = 1,
    val xpGained: Int = 0,
    val bossesDefeated: Int = 0,
    val weaponsEvolved: Int = 0,
    val regionsCleared: Int = 0,
    val classMasteryXpGained: Int = 0,
    val runGoldEarned: Int = 0,
    val achievementGoldAvailableOrClaimed: Int = 0,
    val totalGoldSpentOnUpgrades: Int = 0,
    val achievementsProgressedCount: Int = 0,
    val newlyUnlockedRelicIds: List<RelicId> = emptyList(),
    val isVictory: Boolean = false,
)

/**
 * Pure, deterministic evaluator for permanent talent tree bonuses, equipped relic
 * bonuses, relic unlock conditions, and achievement progress/claiming.
 */
object MetaProgressionEngine {

    /**
     * Computes strictly capped permanent modifiers from talent ranks and equipped relics.
     */
    fun computeModifiers(
        meta: MetaProgressionState,
        out: PermanentModifiers = PermanentModifiers(),
    ): PermanentModifiers {
        out.clear()

        // 1. Talent contributions (individually capped)
        var dmg = (meta.rankOf(TalentId.WARRIORS_MIGHT) * 0.03f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_DMG_PCT)
        var crit = (meta.rankOf(TalentId.CRITICAL_INSTINCT) * 0.01f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_CRIT_PCT)
        var evolved = (meta.rankOf(TalentId.ANCIENT_FURY) * 0.05f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_EVOLVED_DMG_PCT)
        var armor = (meta.rankOf(TalentId.IRON_SKIN) * 1f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_ARMOR)
        var maxHp = (meta.rankOf(TalentId.VITALITY) * 0.04f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_HP_PCT)
        var shieldEff = (meta.rankOf(TalentId.SPIRIT_RESILIENCE) * 0.07f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_SHIELD_EFFICIENCY)
        var regen = (meta.rankOf(TalentId.ETERNAL_RECOVERY) * 0.25f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_REGEN_PER_SEC)
        var speed = (meta.rankOf(TalentId.WOLFS_AGILITY) * 0.02f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_SPEED_PCT)
        val lastStand = TalentCatalog.lastStandRatio(meta.rankOf(TalentId.LAST_STAND))
        var xp = (meta.rankOf(TalentId.ANCIENT_WISDOM) * 0.03f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_XP_PCT)
        val chestBonus = (meta.rankOf(TalentId.TREASURE_HUNTER) * 0.10f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_CHEST_BONUS_PCT)
        var gold = (meta.rankOf(TalentId.GOLD_KEEPER) * 0.04f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_GOLD_PCT)
        val sword = (meta.rankOf(TalentId.SWORD_MASTERY) * 0.04f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_MASTERY_PCT)
        var lightning = (meta.rankOf(TalentId.LIGHTNING_MASTERY) * 0.04f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_MASTERY_PCT)
        val spirit = (meta.rankOf(TalentId.SPIRIT_MASTERY) * 0.04f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_MASTERY_PCT)
        val spiritDur = (meta.rankOf(TalentId.SPIRIT_MASTERY) * 0.05f)
            .coerceIn(0f, PermanentCaps.MAX_TALENT_SPIRIT_DUR_PCT)

        // 2. Equipped Ancient Relics (strictly limited to unlocked & within slot limit, deduplicated)
        val allowedSlots = meta.maxRelicSlots
        val seen = HashSet<RelicId>(allowedSlots)
        for (relicId in meta.equippedRelicIds) {
            if (seen.size >= allowedSlots) break
            if (!meta.unlockedRelicIds.contains(relicId)) continue
            if (!seen.add(relicId)) continue
            val def = RelicCatalog.get(relicId)
            dmg += def.globalDamagePct
            evolved += def.evolvedDamagePct
            lightning += def.lightningDamagePct
            crit += def.critChancePct
            maxHp += def.maxHpPct
            speed += def.moveSpeedPct
            armor += def.flatArmor
            shieldEff += def.shieldEfficiencyPct
            regen += def.regenPerSec
            xp += def.xpBonusPct
            gold += def.goldBonusPct
        }

        // 3. Enforce strict combined permanent safety caps
        out.globalDamageBonusPct = dmg.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_DMG_PCT)
        out.evolvedDamageBonusPct = evolved.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_EVOLVED_PCT)
        out.critChanceBonusPct = crit.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_CRIT_PCT)
        out.flatArmor = armor.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_ARMOR)
        out.maxHpBonusPct = maxHp.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_HP_PCT)
        out.shieldEfficiencyPct = shieldEff.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_SHIELD_EFF)
        out.regenPerSec = regen.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_REGEN_PER_SEC)
        out.moveSpeedBonusPct = speed.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_SPEED_PCT)
        out.lastStandRatio = lastStand.coerceIn(0f, 0.24f)
        out.xpBonusPct = xp.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_XP_PCT)
        out.chestBonusPct = chestBonus.coerceIn(0f, PermanentCaps.MAX_TALENT_CHEST_BONUS_PCT)
        out.goldBonusPct = gold.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_GOLD_PCT)
        out.swordMasteryPct = sword.coerceIn(0f, PermanentCaps.MAX_TALENT_MASTERY_PCT)
        out.lightningMasteryPct = lightning.coerceIn(0f, PermanentCaps.MAX_COMBINED_PERM_LIGHTNING_PCT)
        out.spiritMasteryPct = spirit.coerceIn(0f, PermanentCaps.MAX_TALENT_MASTERY_PCT)
        out.spiritDurationBonusPct = spiritDur.coerceIn(0f, PermanentCaps.MAX_TALENT_SPIRIT_DUR_PCT)
        return out
    }

    /**
     * Evaluates which relics qualify to be unlocked from permanent stats & cleared regions.
     */
    fun computeUnlockedRelics(
        meta: MetaProgressionState,
        completedRegionCodes: Set<String>,
    ): Set<RelicId> {
        val result = LinkedHashSet<RelicId>(meta.unlockedRelicIds)
        if (meta.bossVictories >= 1) result.add(RelicId.BOZKURT_TOTEM)
        if (meta.highestCombo >= 100) result.add(RelicId.TENGRIS_EYE)
        if (meta.evolvedWeaponIds.isNotEmpty()) result.add(RelicId.ERGENEKON_HAMMER)
        if (completedRegionCodes.contains(RegionId.KARA_ORMAN.code)) result.add(RelicId.ETERNAL_FLAME)
        if (completedRegionCodes.contains(RegionId.BUZUL_YAYLASI.code)) result.add(RelicId.SKY_RUNE)
        if (completedRegionCodes.contains(RegionId.KIZIL_BOZKIR.code)) result.add(RelicId.SPIRIT_STONE)
        if (meta.lifetimeKills >= 500) result.add(RelicId.IRON_WOLF_SIGIL)
        if (meta.cursedVictories >= 1) result.add(RelicId.SHADOW_CROWN)
        if (completedRegionCodes.contains(RegionId.KUL_DAGLARI.code)) result.add(RelicId.CINDER_HEART)
        if (completedRegionCodes.contains(RegionId.UNUTULMUS_BATAKLIK.code)) result.add(RelicId.SWAMP_CROWN)
        if (completedRegionCodes.contains(RegionId.GOKLERIN_TAHTI.code)) result.add(RelicId.THUNDER_SIGIL)
        if (completedRegionCodes.contains(RegionId.ERLIKIN_TAHTI.code)) result.add(RelicId.ERLIKS_EYE)
        return result
    }

    /**
     * Builds full progress & status snapshots for all 20 achievements.
     */
    fun evaluateAchievements(
        meta: MetaProgressionState,
        completedRegionCodes: Set<String>,
    ): List<AchievementProgressSnapshot> {
        val allUnlockedRelics = computeUnlockedRelics(meta, completedRegionCodes)
        val regionClearsCount = RegionId.entries.count { completedRegionCodes.contains(it.code) }
        val evolvedCount = meta.evolvedWeaponIds.size.coerceAtMost(5)

        return AchievementCatalog.achievements.map { def ->
            val current = when (def.id) {
                AchievementId.FIRST_BLOOD -> meta.lifetimeKills.coerceAtMost(1)
                AchievementId.FIRST_BOSS -> meta.bossVictories.coerceAtMost(1)
                AchievementId.DARK_FOREST_CLEARED -> if (completedRegionCodes.contains(RegionId.KARA_ORMAN.code)) 1 else 0
                AchievementId.FROSTBOUND_CLEARED -> if (completedRegionCodes.contains(RegionId.BUZUL_YAYLASI.code)) 1 else 0
                AchievementId.CRIMSON_STEPPE_CLEARED -> if (completedRegionCodes.contains(RegionId.KIZIL_BOZKIR.code)) 1 else 0
                AchievementId.SHADOWS_OF_ERLIK_CLEARED -> if (completedRegionCodes.contains(RegionId.ERLIKIN_GOLGESI.code)) 1 else 0
                AchievementId.FIRST_EVOLUTION -> evolvedCount.coerceAtMost(1)
                AchievementId.ALL_FIVE_EVOLUTIONS -> evolvedCount
                AchievementId.HUNTER_100 -> meta.lifetimeKills.coerceAtMost(100)
                AchievementId.SLAYER_500 -> meta.lifetimeKills.coerceAtMost(500)
                AchievementId.COMBO_100 -> meta.highestCombo.coerceAtMost(100)
                AchievementId.FIRST_CURSED_VICTORY -> meta.cursedVictories.coerceAtMost(1)
                AchievementId.THREE_CURSED_VICTORIES -> meta.cursedVictories.coerceAtMost(3)
                AchievementId.ALL_RELICS_UNLOCKED -> allUnlockedRelics.size
                AchievementId.MASTER_OF_ERGENEKON -> (regionClearsCount + evolvedCount).coerceAtMost(9)
                AchievementId.ASHEN_MOUNTAINS_CLEARED -> if (completedRegionCodes.contains(RegionId.KUL_DAGLARI.code)) 1 else 0
                AchievementId.FORGOTTEN_SWAMP_CLEARED -> if (completedRegionCodes.contains(RegionId.UNUTULMUS_BATAKLIK.code)) 1 else 0
                AchievementId.THRONE_OF_SKIES_CLEARED -> if (completedRegionCodes.contains(RegionId.GOKLERIN_TAHTI.code)) 1 else 0
                AchievementId.THRONE_OF_ERLIK_CLEARED -> if (completedRegionCodes.contains(RegionId.ERLIKIN_TAHTI.code)) 1 else 0
                AchievementId.CONQUEROR_OF_EIGHT_LANDS -> regionClearsCount.coerceAtMost(8)
                AchievementId.FIRST_TRIAL_VICTORY -> meta.completedTrialCount.coerceAtMost(1)
                AchievementId.ALL_FIVE_TRIALS_CLEARED -> meta.completedTrialCount.coerceAtMost(5)
                AchievementId.ENDLESS_WAVE_10 -> meta.endlessBestWave.coerceAtMost(10)
                AchievementId.ENDLESS_WAVE_20 -> meta.endlessBestWave.coerceAtMost(20)
                AchievementId.ENDLESS_BOSS_SLAYER -> meta.endlessBestBosses.coerceAtMost(3)
                AchievementId.ENDLESS_SURVIVOR_10M -> meta.endlessBestTimeSeconds.coerceAtMost(600)
                AchievementId.ALL_CLASSES_UNLOCKED -> meta.unlockedClassCount.coerceAtMost(4)
                AchievementId.VICTORY_WARRIOR -> if (meta.classVictoryIds.contains("WARRIOR")) 1 else 0
                AchievementId.VICTORY_ARCHER -> if (meta.classVictoryIds.contains("ARCHER")) 1 else 0
                AchievementId.VICTORY_SHAMAN -> if (meta.classVictoryIds.contains("SHAMAN")) 1 else 0
                AchievementId.VICTORY_BERSERKER -> if (meta.classVictoryIds.contains("BERSERKER")) 1 else 0
                AchievementId.FIRST_CLASS_MASTERED -> meta.masteredClassCount.coerceAtMost(1)
                AchievementId.ALL_CLASSES_MASTERED -> meta.masteredClassCount.coerceAtMost(4)
                AchievementId.ELITE_WARRIOR -> if (meta.classEliteIds.contains("WARRIOR")) 1 else 0
                AchievementId.ELITE_ARCHER -> if (meta.classEliteIds.contains("ARCHER")) 1 else 0
                AchievementId.ELITE_SHAMAN -> if (meta.classEliteIds.contains("SHAMAN")) 1 else 0
                AchievementId.ELITE_BERSERKER -> if (meta.classEliteIds.contains("BERSERKER")) 1 else 0
                AchievementId.TRIAL_WARRIOR -> if (meta.classTrialIds.contains("WARRIOR")) 1 else 0
                AchievementId.TRIAL_ARCHER -> if (meta.classTrialIds.contains("ARCHER")) 1 else 0
                AchievementId.TRIAL_SHAMAN -> if (meta.classTrialIds.contains("SHAMAN")) 1 else 0
                AchievementId.TRIAL_BERSERKER -> if (meta.classTrialIds.contains("BERSERKER")) 1 else 0
            }
            val target = def.id.targetValue
            val status = when {
                meta.claimedAchievementIds.contains(def.id) -> AchievementStatus.CLAIMED
                current >= target -> AchievementStatus.COMPLETED_UNCLAIMED
                current > 0 -> AchievementStatus.IN_PROGRESS
                else -> AchievementStatus.LOCKED
            }
            AchievementProgressSnapshot(
                definition = def,
                current = current,
                target = target,
                status = status,
                goldReward = def.id.goldReward,
                unlockRelicId = def.id.unlockRelicId,
            )
        }
    }

    /**
     * Validates and sanitizes a persisted map of talent ranks against defined max ranks.
     */
    fun sanitizeTalentRanks(raw: Map<TalentId, Int>): Map<TalentId, Int> {
        if (raw.isEmpty()) return emptyMap()
        val clean = LinkedHashMap<TalentId, Int>()
        for ((id, rank) in raw) {
            val clamped = rank.coerceIn(0, id.maxRank)
            if (clamped > 0) clean[id] = clamped
        }
        return clean
    }

    /**
     * Sanitizes equipped relics against unlocked set, deduplicates, and enforces slot cap.
     */
    fun sanitizeEquippedRelics(
        rawEquipped: Collection<RelicId>,
        unlocked: Set<RelicId>,
        maxSlots: Int,
    ): List<RelicId> {
        val safeCap = maxSlots.coerceIn(PermanentCaps.BASE_RELIC_SLOTS, PermanentCaps.MAX_RELIC_SLOTS)
        val result = ArrayList<RelicId>(safeCap)
        for (id in rawEquipped) {
            if (result.size >= safeCap) break
            if (unlocked.contains(id) && !result.contains(id)) {
                result.add(id)
            }
        }
        return result
    }
}
