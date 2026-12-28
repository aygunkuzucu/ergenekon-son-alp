package com.example.ergenekon.engine.classes

import androidx.compose.runtime.Immutable
import com.example.ergenekon.meta.MetaProgressionState
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.RegionId

enum class HeroClassId(
    val accentHex: Long,
    val secondaryHex: Long,
    val skillAccentHex: Long,
) {
    WARRIOR(0xFFD99B43, 0xFF9F1239, 0xFFF2C94C),
    ARCHER(0xFF10B981, 0xFF0F766E, 0xFF34D399),
    SHAMAN(0xFF22D3EE, 0xFF4F46E5, 0xFF67E8F9),
    BERSERKER(0xFFE11D48, 0xFF7F1D1D, 0xFFFF4D6D);

    companion object {
        fun fromName(raw: String?): HeroClassId? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class ClassSkillId {
    SHIELD_STRIKE,
    EAGLE_SHOT,
    SPIRIT_CIRCLE,
    BLOOD_RUSH,
}

enum class MasteryStatType {
    FLAT_ARMOR,
    MAX_HP_PCT,
    SKILL_DAMAGE_PCT,
    CRIT_CHANCE_PCT,
    PROJECTILE_DAMAGE_PCT,
    PROJECTILE_SPEED_PCT,
    SKILL_DURATION_PCT,
    AREA_DAMAGE_PCT,
    HEAL_EFFICIENCY_PCT,
    RAGE_CAP_PCT,
    ATTACK_SPEED_PCT,
    LOW_HP_MITIGATION_PCT,
}

@Immutable
data class ClassBaseStats(
    val maxHpMult: Float = 1f,
    val armorBonus: Float = 0f,
    val moveSpeedMult: Float = 1f,
    val meleeDamageMult: Float = 1f,
    val projectileDamageMult: Float = 1f,
    val areaDamageMult: Float = 1f,
    val effectDurationMult: Float = 1f,
    val attackCooldownMult: Float = 1f,
    val critChanceBonus: Float = 0f,
    val healingEfficiencyMult: Float = 1f,
)

@Immutable
data class ClassSkillDefinition(
    val id: ClassSkillId,
    val nameEn: String,
    val nameTr: String,
    val descEn: String,
    val descTr: String,
    val cooldownSec: Float,
    val baseDamage: Float,
    val range: Float,
    val durationSec: Float,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn
}

@Immutable
data class MasteryUpgradeOption(
    val id: String,
    val level: Int,
    val nameEn: String,
    val nameTr: String,
    val descEn: String,
    val descTr: String,
    val statType: MasteryStatType,
    val bonusValue: Float,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn
}

@Immutable
data class HeroClassDefinition(
    val id: HeroClassId,
    val nameEn: String,
    val nameTr: String,
    val roleEn: String,
    val roleTr: String,
    val descEn: String,
    val descTr: String,
    val passiveNameEn: String,
    val passiveNameTr: String,
    val passiveDescEn: String,
    val passiveDescTr: String,
    val unlockConditionEn: String,
    val unlockConditionTr: String,
    val stats: ClassBaseStats,
    val skill: ClassSkillDefinition,
    val masteryUpgrades: List<MasteryUpgradeOption>, // 5 levels * 3 options = 15
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayRole(language: AppLanguage): String = if (language == AppLanguage.TR) roleTr else roleEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn
    fun displayPassiveName(language: AppLanguage): String = if (language == AppLanguage.TR) passiveNameTr else passiveNameEn
    fun displayPassiveDesc(language: AppLanguage): String = if (language == AppLanguage.TR) passiveDescTr else passiveDescEn
    fun displayUnlockCondition(language: AppLanguage): String =
        if (language == AppLanguage.TR) unlockConditionTr else unlockConditionEn

    fun upgradesForLevel(level: Int): List<MasteryUpgradeOption> =
        masteryUpgrades.filter { it.level == level }
}

@Immutable
data class ClassMasteryProgress(
    val xp: Int = 0,
    val level: Int = 0, // 0..5
    val selectedUpgrades: Map<Int, String> = emptyMap(), // masteryLevel (1..5) -> optionId
) {
    val isMastered: Boolean get() = level >= HeroClassCaps.MAX_MASTERY_LEVEL
}

@Immutable
data class ClassBestRecord(
    val bestTimeSeconds: Int = 0,
    val bestKills: Int = 0,
    val bestWave: Int = 0,
    val bestStageCleared: Int = 0,
    val victories: Int = 0,
    val elitesKilled: Int = 0,
    val trialsCompleted: Int = 0,
)

@Immutable
data class ClassSkillHudSnapshot(
    val classId: HeroClassId = HeroClassId.WARRIOR,
    val skillId: ClassSkillId = ClassSkillId.SHIELD_STRIKE,
    val cooldownRemaining: Float = 0f,
    val cooldownTotal: Float = 7f,
    val isActive: Boolean = false,
    val passiveStacks: Int = 0,
    val passiveLabel: String = "",
) {
    val cooldownRatio: Float
        get() = if (cooldownTotal > 0f) (cooldownRemaining / cooldownTotal).coerceIn(0f, 1f) else 0f
    val isReady: Boolean get() = cooldownRemaining <= 0.01f
}

/**
 * Hard safety caps preventing extreme stacking when class bonuses combine with
 * mastery, talents, relics, blessings, and weapon passives.
 */
object HeroClassCaps {
    const val MAX_MASTERY_LEVEL = 5
    const val MIN_HP_MULT = 0.78f
    const val MAX_HP_MULT = 1.45f
    const val MIN_ARMOR_BONUS = -2.0f
    const val MAX_ARMOR_BONUS = 6.5f
    const val MIN_SPEED_MULT = 0.90f
    const val MAX_SPEED_MULT = 1.24f
    const val MIN_COOLDOWN_MULT = 0.72f
    const val MAX_COOLDOWN_MULT = 1.15f
    const val MAX_MELEE_DMG_MULT = 1.38f
    const val MAX_PROJECTILE_DMG_MULT = 1.42f
    const val MAX_AREA_DMG_MULT = 1.42f
    const val MAX_DURATION_MULT = 1.50f
    const val MAX_CRIT_BONUS = 0.18f
    const val MAX_HEAL_EFFICIENCY = 1.45f
    const val MAX_SKILL_DMG_MULT = 1.55f
    const val MAX_SKILL_DURATION_MULT = 1.45f
    const val MAX_PROJECTILE_SPEED_MULT = 1.35f
    const val MAX_RAGE_BONUS_CAP = 0.45f
    const val MAX_LOW_HP_MITIGATION = 0.22f

    // Passive caps
    const val WARRIOR_ARMOR_PER_ELITE = 0.5f
    const val WARRIOR_MAX_ELITE_ARMOR = 3.0f
    const val ARCHER_CRIT_PER_STACK = 0.04f
    const val ARCHER_MAX_STACKS = 4 // +16% max
    const val SHAMAN_HEAL_CHANCE = 0.14f
    const val SHAMAN_HEAL_RATIO = 0.035f
    const val SHAMAN_HEAL_COOLDOWN_SEC = 6.0f
    const val BERSERKER_BASE_RAGE_CAP = 0.35f
}

/**
 * Reusable zero-allocation runtime modifier snapshot recomputed only on discrete
 * class selection, mastery upgrade, or run-start events.
 */
class ClassEffectiveModifiers {
    var classId: HeroClassId = HeroClassId.WARRIOR
    var maxHpMult: Float = 1f
    var armorBonus: Float = 0f
    var moveSpeedMult: Float = 1f
    var meleeDamageMult: Float = 1f
    var projectileDamageMult: Float = 1f
    var areaDamageMult: Float = 1f
    var effectDurationMult: Float = 1f
    var attackCooldownMult: Float = 1f
    var critChanceBonus: Float = 0f
    var healingEfficiencyMult: Float = 1f
    var skillDamageMult: Float = 1f
    var skillDurationMult: Float = 1f
    var projectileSpeedMult: Float = 1f
    var rageBonusCap: Float = HeroClassCaps.BERSERKER_BASE_RAGE_CAP
    var lowHpMitigationPct: Float = 0f

    fun clearToDefault() {
        classId = HeroClassId.WARRIOR
        maxHpMult = 1f
        armorBonus = 0f
        moveSpeedMult = 1f
        meleeDamageMult = 1f
        projectileDamageMult = 1f
        areaDamageMult = 1f
        effectDurationMult = 1f
        attackCooldownMult = 1f
        critChanceBonus = 0f
        healingEfficiencyMult = 1f
        skillDamageMult = 1f
        skillDurationMult = 1f
        projectileSpeedMult = 1f
        rageBonusCap = HeroClassCaps.BERSERKER_BASE_RAGE_CAP
        lowHpMitigationPct = 0f
    }

    fun copyFrom(other: ClassEffectiveModifiers) {
        classId = other.classId
        maxHpMult = other.maxHpMult
        armorBonus = other.armorBonus
        moveSpeedMult = other.moveSpeedMult
        meleeDamageMult = other.meleeDamageMult
        projectileDamageMult = other.projectileDamageMult
        areaDamageMult = other.areaDamageMult
        effectDurationMult = other.effectDurationMult
        attackCooldownMult = other.attackCooldownMult
        critChanceBonus = other.critChanceBonus
        healingEfficiencyMult = other.healingEfficiencyMult
        skillDamageMult = other.skillDamageMult
        skillDurationMult = other.skillDurationMult
        projectileSpeedMult = other.projectileSpeedMult
        rageBonusCap = other.rageBonusCap
        lowHpMitigationPct = other.lowHpMitigationPct
    }
}

object HeroClassCatalog {

    private fun warriorMastery(): List<MasteryUpgradeOption> = buildList {
        val armorVals = listOf(0.5f, 0.5f, 0.5f, 0.7f, 0.8f)
        val skillVals = listOf(0.08f, 0.09f, 0.10f, 0.10f, 0.12f)
        val hpVals = listOf(0.03f, 0.03f, 0.04f, 0.04f, 0.05f)
        for (lvl in 1..5) {
            add(MasteryUpgradeOption("war_armor_$lvl", lvl, "Iron Bulwark $lvl", "Demir Siper $lvl", "+${armorVals[lvl - 1]} Armor", "+${armorVals[lvl - 1]} Zırh", MasteryStatType.FLAT_ARMOR, armorVals[lvl - 1]))
            add(MasteryUpgradeOption("war_shock_$lvl", lvl, "Quaking Shield $lvl", "Sarsıcı Kalkan $lvl", "+${(skillVals[lvl - 1] * 100).toInt()}% Shield Strike dmg", "+%${(skillVals[lvl - 1] * 100).toInt()} Kalkan Darbesi", MasteryStatType.SKILL_DAMAGE_PCT, skillVals[lvl - 1]))
            add(MasteryUpgradeOption("war_hp_$lvl", lvl, "Oath of Endurance $lvl", "Metanet Yemini $lvl", "+${(hpVals[lvl - 1] * 100).toInt()}% Max HP", "+%${(hpVals[lvl - 1] * 100).toInt()} Azami Can", MasteryStatType.MAX_HP_PCT, hpVals[lvl - 1]))
        }
    }

    private fun archerMastery(): List<MasteryUpgradeOption> = buildList {
        val critVals = listOf(0.015f, 0.015f, 0.02f, 0.02f, 0.02f)
        val pierceVals = listOf(0.06f, 0.07f, 0.08f, 0.08f, 0.10f)
        val spdVals = listOf(0.05f, 0.06f, 0.06f, 0.07f, 0.08f)
        for (lvl in 1..5) {
            add(MasteryUpgradeOption("arc_crit_$lvl", lvl, "Hawkeye Focus $lvl", "Şahin Gözü $lvl", "+${"%.1f".format(critVals[lvl - 1] * 100)}% Crit chance", "+%${"%.1f".format(critVals[lvl - 1] * 100)} Kritik", MasteryStatType.CRIT_CHANCE_PCT, critVals[lvl - 1]))
            add(MasteryUpgradeOption("arc_pierce_$lvl", lvl, "Piercing Shaft $lvl", "Delici Ok $lvl", "+${(pierceVals[lvl - 1] * 100).toInt()}% Eagle Shot & proj dmg", "+%${(pierceVals[lvl - 1] * 100).toInt()} Kartal Atışı & ok", MasteryStatType.PROJECTILE_DAMAGE_PCT, pierceVals[lvl - 1]))
            add(MasteryUpgradeOption("arc_spd_$lvl", lvl, "Steppe Wind $lvl", "Bozkır Rüzgarı $lvl", "+${(spdVals[lvl - 1] * 100).toInt()}% Projectile speed", "+%${(spdVals[lvl - 1] * 100).toInt()} Ok hızı", MasteryStatType.PROJECTILE_SPEED_PCT, spdVals[lvl - 1]))
        }
    }

    private fun shamanMastery(): List<MasteryUpgradeOption> = buildList {
        val durVals = listOf(0.07f, 0.08f, 0.09f, 0.09f, 0.10f)
        val areaVals = listOf(0.06f, 0.07f, 0.08f, 0.08f, 0.09f)
        val healVals = listOf(0.04f, 0.05f, 0.05f, 0.05f, 0.06f)
        for (lvl in 1..5) {
            add(MasteryUpgradeOption("sha_dur_$lvl", lvl, "Eternal Circle $lvl", "Ebedi Çember $lvl", "+${(durVals[lvl - 1] * 100).toInt()}% Spirit field duration", "+%${(durVals[lvl - 1] * 100).toInt()} Ruh çemberi süresi", MasteryStatType.SKILL_DURATION_PCT, durVals[lvl - 1]))
            add(MasteryUpgradeOption("sha_area_$lvl", lvl, "Ancestral Pulse $lvl", "Ata Nabzı $lvl", "+${(areaVals[lvl - 1] * 100).toInt()}% Area damage", "+%${(areaVals[lvl - 1] * 100).toInt()} Alan hasarı", MasteryStatType.AREA_DAMAGE_PCT, areaVals[lvl - 1]))
            add(MasteryUpgradeOption("sha_heal_$lvl", lvl, "Sacred Dew $lvl", "Kutsal Şifa $lvl", "+${(healVals[lvl - 1] * 100).toInt()}% Healing efficiency", "+%${(healVals[lvl - 1] * 100).toInt()} Şifa verimi", MasteryStatType.HEAL_EFFICIENCY_PCT, healVals[lvl - 1]))
        }
    }

    private fun berserkerMastery(): List<MasteryUpgradeOption> = buildList {
        val rageVals = listOf(0.02f, 0.02f, 0.02f, 0.02f, 0.02f)
        val atkVals = listOf(0.02f, 0.025f, 0.025f, 0.03f, 0.03f)
        val resVals = listOf(0.03f, 0.04f, 0.04f, 0.05f, 0.05f)
        for (lvl in 1..5) {
            add(MasteryUpgradeOption("ber_rage_$lvl", lvl, "Crimson Fury $lvl", "Kızıl Öfke $lvl", "+${(rageVals[lvl - 1] * 100).toInt()}% Max rage dmg cap", "+%${(rageVals[lvl - 1] * 100).toInt()} Öfke sınırı", MasteryStatType.RAGE_CAP_PCT, rageVals[lvl - 1]))
            add(MasteryUpgradeOption("ber_spd_$lvl", lvl, "Relentless Cleave $lvl", "Amansız Kesik $lvl", "+${"%.1f".format(atkVals[lvl - 1] * 100)}% Attack speed", "+%${"%.1f".format(atkVals[lvl - 1] * 100)} Saldırı hızı", MasteryStatType.ATTACK_SPEED_PCT, atkVals[lvl - 1]))
            add(MasteryUpgradeOption("ber_res_$lvl", lvl, "Defiant Blood $lvl", "Yılmaz Kan $lvl", "+${(resVals[lvl - 1] * 100).toInt()}% Low-HP mitigation", "+%${(resVals[lvl - 1] * 100).toInt()} Düşük can direnci", MasteryStatType.LOW_HP_MITIGATION_PCT, resVals[lvl - 1]))
        }
    }

    val classes: List<HeroClassDefinition> = listOf(
        HeroClassDefinition(
            id = HeroClassId.WARRIOR,
            nameEn = "Warrior",
            nameTr = "Savaşçı",
            roleEn = "Vanguard",
            roleTr = "Öncü Muhafız",
            descEn = "Durable frontline Alp with high HP, sturdy armor, and commanding melee strikes.",
            descTr = "Yüksek can, sağlam zırh ve güçlü yakın dövüş darbeleriyle cephenin sarsılmaz Alp'i.",
            passiveNameEn = "Slayer's Guard",
            passiveNameTr = "Fatih Kalkanı",
            passiveDescEn = "Gain +0.5 armor per defeated elite enemy (up to +3.0 per run).",
            passiveDescTr = "Yenilen her elit düşmandan +0.5 zırh kazan (koşu başına en fazla +3.0).",
            unlockConditionEn = "Available from the start",
            unlockConditionTr = "Başlangıçtan itibaren açık",
            stats = ClassBaseStats(
                maxHpMult = 1.25f,
                armorBonus = 2.5f,
                moveSpeedMult = 0.95f,
                meleeDamageMult = 1.12f,
            ),
            skill = ClassSkillDefinition(
                id = ClassSkillId.SHIELD_STRIKE,
                nameEn = "Shield Strike",
                nameTr = "Kalkan Darbesi",
                descEn = "Unleashes a short-range shockwave that damages and staggers nearby foes.",
                descTr = "Yakındaki düşmanlara hasar veren ve onları kısa süre sersemleten şok dalgası.",
                cooldownSec = 7.0f,
                baseDamage = 48f,
                range = 150f,
                durationSec = 0.45f,
            ),
            masteryUpgrades = warriorMastery(),
        ),
        HeroClassDefinition(
            id = HeroClassId.ARCHER,
            nameEn = "Archer",
            nameTr = "Okçu",
            roleEn = "Skirmisher",
            roleTr = "Keskin Nişancı",
            descEn = "Swift steppe marksman excelling in critical hits, agility, and piercing arrows.",
            descTr = "Hızı, kritik vuruşları ve delici oklarıyla düşmanı uzaktan avlayan çevik nişancı.",
            passiveNameEn = "Focused Hunt",
            passiveNameTr = "Odaklı Av",
            passiveDescEn = "Consecutive hits on the same foe grant +4% crit chance per stack (max +16%).",
            passiveDescTr = "Aynı hedefe ardışık isabetler yığın başına +%4 kritik verir (en fazla +%16).",
            unlockConditionEn = "Slay 100 foes OR clear Dark Forest",
            unlockConditionTr = "100 düşman alt et VEYA Kara Orman'ı temizle",
            stats = ClassBaseStats(
                maxHpMult = 0.85f,
                moveSpeedMult = 1.14f,
                projectileDamageMult = 1.20f,
                critChanceBonus = 0.08f,
            ),
            skill = ClassSkillDefinition(
                id = ClassSkillId.EAGLE_SHOT,
                nameEn = "Eagle Shot",
                nameTr = "Kartal Atışı",
                descEn = "Fires a blazing piercing arrow straight through multiple enemies.",
                descTr = "Birden fazla düşmanı delip geçen güçlü ve hızlı bir ok fırlatır.",
                cooldownSec = 6.0f,
                baseDamage = 64f,
                range = 520f,
                durationSec = 0.90f,
            ),
            masteryUpgrades = archerMastery(),
        ),
        HeroClassDefinition(
            id = HeroClassId.SHAMAN,
            nameEn = "Shaman",
            nameTr = "Kam",
            roleEn = "Spirit Binder",
            roleTr = "Ruh Bağıcısı",
            descEn = "Mystic guardian commanding longer spirit effects, area control, and restorative power.",
            descTr = "Uzun süreli ruh etkileri, alan kontrolü ve şifa gücüyle savaşan kadim Kam.",
            passiveNameEn = "Crystal Grace",
            passiveNameTr = "Ruh Lütfu",
            passiveDescEn = "Collecting XP crystals has a 14% chance to restore 3.5% HP (6s cooldown).",
            passiveDescTr = "XP kristalleri toplamak %14 şansla %3,5 can yeniler (6 sn bekleme).",
            unlockConditionEn = "Clear Frostbound Highlands OR evolve 1 weapon",
            unlockConditionTr = "Buzul Yaylası'nı temizle VEYA 1 silah evrimleştir",
            stats = ClassBaseStats(
                areaDamageMult = 1.18f,
                effectDurationMult = 1.22f,
                healingEfficiencyMult = 1.20f,
            ),
            skill = ClassSkillDefinition(
                id = ClassSkillId.SPIRIT_CIRCLE,
                nameEn = "Spirit Circle",
                nameTr = "Ruh Çemberi",
                descEn = "Summons a spirit ring that pulses area damage and grants limited protection.",
                descTr = "Düşmanlara alan hasarı veren ve sınırlı koruma sağlayan bir ruh çemberi açar.",
                cooldownSec = 10.0f,
                baseDamage = 26f,
                range = 175f,
                durationSec = 4.2f,
            ),
            masteryUpgrades = shamanMastery(),
        ),
        HeroClassDefinition(
            id = HeroClassId.BERSERKER,
            nameEn = "Berserker",
            nameTr = "Berserker",
            roleEn = "Warborn",
            roleTr = "Savaş Çılgını",
            descEn = "Relentless attacker trading armor for ferocious attack speed and low-health fury.",
            descTr = "Zırhtan feragat edip yüksek saldırı hızı ve düşük can öfkesiyle saldıran savaşçı.",
            passiveNameEn = "Blood Fury",
            passiveNameTr = "Kan Öfkesi",
            passiveDescEn = "Damage rises as health drops, reaching a strict cap of +35% at low HP.",
            passiveDescTr = "Can azaldıkça hasar artar; düşük canda en fazla +%35 sınırına ulaşır.",
            unlockConditionEn = "Slay 250 foes, clear Crimson Steppe, OR reach 100 combo",
            unlockConditionTr = "250 düşman alt et, Kızıl Bozkır'ı temizle VEYA 100 kombo yap",
            stats = ClassBaseStats(
                maxHpMult = 1.05f,
                armorBonus = -1.5f,
                meleeDamageMult = 1.15f,
                attackCooldownMult = 0.84f,
            ),
            skill = ClassSkillDefinition(
                id = ClassSkillId.BLOOD_RUSH,
                nameEn = "Blood Rush",
                nameTr = "Kanlı Hücum",
                descEn = "Lunges forward in a fierce charge, cleaving enemies along the path.",
                descTr = "Öne doğru şiddetle atılarak yol üzerindeki tüm düşmanlara hasar verir.",
                cooldownSec = 6.5f,
                baseDamage = 58f,
                range = 210f,
                durationSec = 0.24f,
            ),
            masteryUpgrades = berserkerMastery(),
        ),
    )

    private val byId = classes.associateBy { it.id }

    fun get(id: HeroClassId): HeroClassDefinition = byId.getValue(id)

    fun findUpgrade(classId: HeroClassId, upgradeId: String?): MasteryUpgradeOption? {
        if (upgradeId.isNullOrBlank()) return null
        return get(classId).masteryUpgrades.firstOrNull { it.id == upgradeId }
    }
}

object ClassMasterySystem {
    val LEVEL_XP_THRESHOLDS: IntArray = intArrayOf(100, 250, 450, 700, 1000)

    const val XP_PER_KILL_DIVISOR = 10
    const val XP_PER_ELITE = 18
    const val XP_PER_BOSS = 65
    const val XP_PER_REGION_CLEAR = 90
    const val XP_PER_TRIAL_CLEAR = 110
    const val XP_PER_ENDLESS_WAVE = 12
    const val MAX_MASTERY_XP_PER_RUN = 450
    const val MAX_TOTAL_MASTERY_XP = 99_999

    fun levelForXp(xp: Int): Int {
        val safeXp = xp.coerceAtLeast(0)
        var level = 0
        for (i in LEVEL_XP_THRESHOLDS.indices) {
            if (safeXp >= LEVEL_XP_THRESHOLDS[i]) level = i + 1 else break
        }
        return level.coerceIn(0, HeroClassCaps.MAX_MASTERY_LEVEL)
    }

    fun nextLevelXp(currentLevel: Int): Int {
        val idx = currentLevel.coerceIn(0, LEVEL_XP_THRESHOLDS.lastIndex)
        return LEVEL_XP_THRESHOLDS[idx]
    }

    fun calculateRunMasteryXp(
        kills: Int,
        elitesKilled: Int,
        bossesDefeated: Int,
        regionsCleared: Int,
        trialCleared: Boolean,
        endlessWaveReached: Int,
    ): Int {
        val raw = (kills.coerceAtLeast(0) / XP_PER_KILL_DIVISOR) +
            elitesKilled.coerceAtLeast(0) * XP_PER_ELITE +
            bossesDefeated.coerceAtLeast(0) * XP_PER_BOSS +
            regionsCleared.coerceAtLeast(0) * XP_PER_REGION_CLEAR +
            (if (trialCleared) XP_PER_TRIAL_CLEAR else 0) +
            (endlessWaveReached.coerceAtLeast(1) - 1) * XP_PER_ENDLESS_WAVE
        return raw.coerceIn(0, MAX_MASTERY_XP_PER_RUN)
    }

    fun computeUnlockedClasses(
        existingUnlocked: Set<HeroClassId>,
        meta: MetaProgressionState,
        completedRegionCodes: Set<String>,
    ): Set<HeroClassId> {
        val result = LinkedHashSet<HeroClassId>(existingUnlocked)
        result.add(HeroClassId.WARRIOR) // Never lock out original Warrior experience
        if (meta.lifetimeKills >= 100 || completedRegionCodes.contains(RegionId.KARA_ORMAN.code)) {
            result.add(HeroClassId.ARCHER)
        }
        if (completedRegionCodes.contains(RegionId.BUZUL_YAYLASI.code) || meta.evolvedWeaponIds.isNotEmpty()) {
            result.add(HeroClassId.SHAMAN)
        }
        if (
            meta.lifetimeKills >= 250 ||
            completedRegionCodes.contains(RegionId.KIZIL_BOZKIR.code) ||
            meta.highestCombo >= 100
        ) {
            result.add(HeroClassId.BERSERKER)
        }
        return result
    }

    fun sanitizeMasteryMap(raw: Map<HeroClassId, ClassMasteryProgress>): Map<HeroClassId, ClassMasteryProgress> {
        val clean = LinkedHashMap<HeroClassId, ClassMasteryProgress>()
        for (id in HeroClassId.entries) {
            val prev = raw[id] ?: ClassMasteryProgress()
            val safeXp = prev.xp.coerceIn(0, MAX_TOTAL_MASTERY_XP)
            val safeLvl = levelForXp(safeXp)
            val validChoices = LinkedHashMap<Int, String>()
            for ((lvl, optId) in prev.selectedUpgrades) {
                if (lvl !in 1..safeLvl) continue
                val opt = HeroClassCatalog.findUpgrade(id, optId) ?: continue
                if (opt.level == lvl) {
                    validChoices[lvl] = opt.id
                }
            }
            clean[id] = ClassMasteryProgress(
                xp = safeXp,
                level = safeLvl,
                selectedUpgrades = validChoices,
            )
        }
        return clean
    }

    fun computeClassModifiers(
        classId: HeroClassId,
        mastery: ClassMasteryProgress,
        out: ClassEffectiveModifiers = ClassEffectiveModifiers(),
    ): ClassEffectiveModifiers {
        out.clearToDefault()
        val def = HeroClassCatalog.get(classId)
        val s = def.stats

        var hpMult = s.maxHpMult
        var armor = s.armorBonus
        var speedMult = s.moveSpeedMult
        var meleeMult = s.meleeDamageMult
        var projMult = s.projectileDamageMult
        var areaMult = s.areaDamageMult
        var durMult = s.effectDurationMult
        var cdMult = s.attackCooldownMult
        var critBonus = s.critChanceBonus
        var healEff = s.healingEfficiencyMult
        var skillDmgMult = 1f
        var skillDurMult = 1f
        var projSpeedMult = 1f
        var rageCap = HeroClassCaps.BERSERKER_BASE_RAGE_CAP
        var lowHpMit = 0f

        val unlockedLvl = mastery.level.coerceIn(0, HeroClassCaps.MAX_MASTERY_LEVEL)
        for ((lvl, optId) in mastery.selectedUpgrades) {
            if (lvl !in 1..unlockedLvl) continue
            val opt = HeroClassCatalog.findUpgrade(classId, optId) ?: continue
            if (opt.level != lvl) continue
            when (opt.statType) {
                MasteryStatType.FLAT_ARMOR -> armor += opt.bonusValue
                MasteryStatType.MAX_HP_PCT -> hpMult += opt.bonusValue
                MasteryStatType.SKILL_DAMAGE_PCT -> skillDmgMult += opt.bonusValue
                MasteryStatType.CRIT_CHANCE_PCT -> critBonus += opt.bonusValue
                MasteryStatType.PROJECTILE_DAMAGE_PCT -> {
                    projMult += opt.bonusValue
                    skillDmgMult += opt.bonusValue * 0.7f
                }
                MasteryStatType.PROJECTILE_SPEED_PCT -> projSpeedMult += opt.bonusValue
                MasteryStatType.SKILL_DURATION_PCT -> skillDurMult += opt.bonusValue
                MasteryStatType.AREA_DAMAGE_PCT -> {
                    areaMult += opt.bonusValue
                    skillDmgMult += opt.bonusValue * 0.6f
                }
                MasteryStatType.HEAL_EFFICIENCY_PCT -> healEff += opt.bonusValue
                MasteryStatType.RAGE_CAP_PCT -> rageCap += opt.bonusValue
                MasteryStatType.ATTACK_SPEED_PCT -> cdMult -= opt.bonusValue
                MasteryStatType.LOW_HP_MITIGATION_PCT -> lowHpMit += opt.bonusValue
            }
        }

        out.classId = classId
        out.maxHpMult = hpMult.coerceIn(HeroClassCaps.MIN_HP_MULT, HeroClassCaps.MAX_HP_MULT)
        out.armorBonus = armor.coerceIn(HeroClassCaps.MIN_ARMOR_BONUS, HeroClassCaps.MAX_ARMOR_BONUS)
        out.moveSpeedMult = speedMult.coerceIn(HeroClassCaps.MIN_SPEED_MULT, HeroClassCaps.MAX_SPEED_MULT)
        out.meleeDamageMult = meleeMult.coerceIn(0.85f, HeroClassCaps.MAX_MELEE_DMG_MULT)
        out.projectileDamageMult = projMult.coerceIn(0.85f, HeroClassCaps.MAX_PROJECTILE_DMG_MULT)
        out.areaDamageMult = areaMult.coerceIn(0.85f, HeroClassCaps.MAX_AREA_DMG_MULT)
        out.effectDurationMult = durMult.coerceIn(0.85f, HeroClassCaps.MAX_DURATION_MULT)
        out.attackCooldownMult = cdMult.coerceIn(HeroClassCaps.MIN_COOLDOWN_MULT, HeroClassCaps.MAX_COOLDOWN_MULT)
        out.critChanceBonus = critBonus.coerceIn(0f, HeroClassCaps.MAX_CRIT_BONUS)
        out.healingEfficiencyMult = healEff.coerceIn(0.80f, HeroClassCaps.MAX_HEAL_EFFICIENCY)
        out.skillDamageMult = skillDmgMult.coerceIn(0.85f, HeroClassCaps.MAX_SKILL_DMG_MULT)
        out.skillDurationMult = skillDurMult.coerceIn(0.85f, HeroClassCaps.MAX_SKILL_DURATION_MULT)
        out.projectileSpeedMult = projSpeedMult.coerceIn(0.90f, HeroClassCaps.MAX_PROJECTILE_SPEED_MULT)
        out.rageBonusCap = rageCap.coerceIn(HeroClassCaps.BERSERKER_BASE_RAGE_CAP, HeroClassCaps.MAX_RAGE_BONUS_CAP)
        out.lowHpMitigationPct = lowHpMit.coerceIn(0f, HeroClassCaps.MAX_LOW_HP_MITIGATION)
        return out
    }
}
