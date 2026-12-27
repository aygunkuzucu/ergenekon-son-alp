package com.example.ergenekon.engine.blessings

import androidx.compose.runtime.Immutable
import com.example.ergenekon.model.AppLanguage

enum class BlessingCategory(val accentHex: Long) {
    ATTACK(0xFFF59E0B),
    DEFENSE(0xFF34D399),
    UTILITY(0xFF22D3EE),
}

enum class BlessingRarity(val accentHex: Long, val weight: Int) {
    COMMON(0xFF94A3B8, 48),
    RARE(0xFF22D3EE, 30),
    EPIC(0xFFA855F7, 16),
    LEGENDARY(0xFFF2C94C, 6),
}

/**
 * The twelve data-driven Ancient Blessings grouped evenly across Attack, Defense, and Utility.
 */
enum class BlessingId(
    val category: BlessingCategory,
    val rarity: BlessingRarity,
    val maxRank: Int,
    val shortCode: String,
    val accentHex: Long,
) {
    // ATTACK
    TENGRIS_WRATH(BlessingCategory.ATTACK, BlessingRarity.RARE, 3, "TW", 0xFFF2C94C),
    EAGLES_EYE(BlessingCategory.ATTACK, BlessingRarity.COMMON, 3, "EE", 0xFFF59E0B),
    BLOOD_EDGE(BlessingCategory.ATTACK, BlessingRarity.RARE, 3, "BE", 0xFFE11D48),
    STORM_SOUL(BlessingCategory.ATTACK, BlessingRarity.EPIC, 3, "SS", 0xFF60A5FA),

    // DEFENSE
    IRON_WILL(BlessingCategory.DEFENSE, BlessingRarity.COMMON, 3, "IW", 0xFF94A3B8),
    WOLFS_INSTINCT(BlessingCategory.DEFENSE, BlessingRarity.RARE, 3, "WI", 0xFF34D399),
    ETERNAL_BREATH(BlessingCategory.DEFENSE, BlessingRarity.COMMON, 3, "EB", 0xFF4ADE80),
    SPIRIT_SHIELD(BlessingCategory.DEFENSE, BlessingRarity.EPIC, 3, "SH", 0xFF7DD3FC),

    // UTILITY
    SWIFT_WIND(BlessingCategory.UTILITY, BlessingRarity.COMMON, 3, "SW", 0xFF22D3EE),
    GOLDEN_FORTUNE(BlessingCategory.UTILITY, BlessingRarity.RARE, 3, "GF", 0xFFF2C94C),
    ANCIENT_KNOWLEDGE(BlessingCategory.UTILITY, BlessingRarity.COMMON, 3, "AK", 0xFF67E8F9),
    RELIC_RESONANCE(BlessingCategory.UTILITY, BlessingRarity.LEGENDARY, 2, "RR", 0xFFC084FC),
}

@Immutable
data class BlessingDefinition(
    val id: BlessingId,
    val category: BlessingCategory,
    val rarity: BlessingRarity,
    val maxRank: Int,
    val shortCode: String,
    val accentHex: Long,
    val nameEn: String,
    val nameTr: String,
    val descEn: String,
    val descTr: String,
    val effectLabelEn: String,
    val effectLabelTr: String,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn
    fun displayEffect(language: AppLanguage): String = if (language == AppLanguage.TR) effectLabelTr else effectLabelEn
}

@Immutable
data class BlessingOption(
    val id: BlessingId,
    val currentRank: Int,
    val nextRank: Int,
    val maxRank: Int,
    val category: BlessingCategory,
    val rarity: BlessingRarity,
    val accentHex: Long,
    val synergyHintId: SynergyId? = null,
) {
    val isUpgrade: Boolean get() = currentRank > 0
}

@Immutable
data class BlessingBadgeSnapshot(
    val id: BlessingId,
    val shortCode: String,
    val rank: Int,
    val maxRank: Int,
    val category: BlessingCategory,
    val rarity: BlessingRarity,
    val accentHex: Long,
)

/**
 * Balanced numerical constants and hard safety caps for Ancient Blessings & Synergies.
 * Prevents runaway scaling or immortal defense builds.
 */
object BlessingCaps {
    // Attack
    const val TENGRIS_WRATH_DMG_PER_RANK = 0.08f
    const val EAGLES_EYE_CRIT_PER_RANK = 0.06f
    const val BASE_CRIT_CHANCE = 0.14f
    const val MAX_TOTAL_CRIT_CHANCE = 0.45f
    const val BLOOD_EDGE_WOUNDED_PER_RANK = 0.14f
    const val WOUNDED_HP_RATIO_THRESHOLD = 0.50f
    const val STORM_SOUL_DMG_PER_RANK = 0.15f
    const val STORM_SOUL_RANGE_PER_RANK = 0.10f

    // Defense
    const val IRON_WILL_FLAT_ARMOR_PER_RANK = 2f
    const val IRON_WILL_MITIGATION_PER_RANK = 0.06f
    const val MAX_DAMAGE_MITIGATION_PCT = 0.45f
    const val WOLFS_INSTINCT_SPEED_BASE = 0.14f
    const val WOLFS_INSTINCT_SPEED_STEP = 0.06f
    const val WOLFS_INSTINCT_MAX_SPEED_BONUS = 0.30f
    const val WOLFS_INSTINCT_DURATION_SEC = 2.2f
    const val ETERNAL_BREATH_REGEN_PER_RANK = 1.2f
    const val MAX_REGEN_PER_SEC = 4.5f
    const val SPIRIT_SHIELD_BASE = 18f
    const val SPIRIT_SHIELD_PER_RANK = 8f
    const val SPIRIT_SHIELD_MAX_CAP = 54f // Includes synergy bonus ceiling
    const val SPIRIT_SHIELD_BASE_RECHARGE_SEC = 10.0f
    const val SPIRIT_SHIELD_RECHARGE_STEP_SEC = 1.5f
    const val SPIRIT_SHIELD_MIN_RECHARGE_SEC = 5.5f

    // Utility
    const val SWIFT_WIND_SPEED_PER_RANK = 0.07f
    const val MAX_BLESSING_SPEED_BONUS = 0.35f
    const val GOLDEN_FORTUNE_GOLD_PER_RANK = 0.20f
    const val MAX_GOLD_BONUS = 0.60f
    const val ANCIENT_KNOWLEDGE_XP_PER_RANK = 0.12f
    const val MAX_XP_BONUS = 0.36f
    const val RELIC_RESONANCE_DMG_PER_EVOLVED_PER_RANK = 0.09f
    const val RELIC_RESONANCE_CDR_PER_EVOLVED_PER_RANK = 0.04f
    const val MAX_RELIC_RESONANCE_DMG = 0.35f
    const val MAX_RELIC_RESONANCE_CDR = 0.15f

    // Combined global caps
    const val MAX_GLOBAL_DMG_BONUS = 0.85f
    const val MAX_CHAIN_DMG_BONUS = 0.70f
    const val MAX_CHAIN_RANGE_BONUS = 0.50f
    const val MAX_WOUNDED_DMG_BONUS = 0.65f
    const val MAX_SLOWED_DMG_BONUS = 0.30f
    const val MIN_COOLDOWN_MULT = 0.78f
}

/**
 * Single data-driven catalog for all 12 Ancient Blessings.
 */
object BlessingCatalog {
    val blessings: List<BlessingDefinition> = listOf(
        // ATTACK
        BlessingDefinition(
            id = BlessingId.TENGRIS_WRATH,
            category = BlessingCategory.ATTACK,
            rarity = BlessingRarity.RARE,
            maxRank = 3,
            shortCode = "TW",
            accentHex = 0xFFF2C94C,
            nameEn = "Tengri's Wrath",
            nameTr = "Tengri'nin Öfkesi",
            descEn = "Sky power empowers every blade and ancient weapon.",
            descTr = "Gök gücü tüm kılıçlarını ve kadim silahlarını güçlendirir.",
            effectLabelEn = "+8% All DMG / rank",
            effectLabelTr = "+%8 Tüm Hasar / seviye",
        ),
        BlessingDefinition(
            id = BlessingId.EAGLES_EYE,
            category = BlessingCategory.ATTACK,
            rarity = BlessingRarity.COMMON,
            maxRank = 3,
            shortCode = "EE",
            accentHex = 0xFFF59E0B,
            nameEn = "Eagle's Eye",
            nameTr = "Kartal Gözü",
            descEn = "Sharpened focus strikes vital points more frequently.",
            descTr = "Keskin odak, kritik vuruş şansını artırır.",
            effectLabelEn = "+6% Crit Chance (cap 45%)",
            effectLabelTr = "+%6 Kritik Şansı (maks %45)",
        ),
        BlessingDefinition(
            id = BlessingId.BLOOD_EDGE,
            category = BlessingCategory.ATTACK,
            rarity = BlessingRarity.RARE,
            maxRank = 3,
            shortCode = "BE",
            accentHex = 0xFFE11D48,
            nameEn = "Blood Edge",
            nameTr = "Kanlı Ağız",
            descEn = "Deal heavier blows to enemies below 50% health.",
            descTr = "Canı %50 altındaki düşmanlara daha ağır hasar verir.",
            effectLabelEn = "+14% vs Wounded / rank",
            effectLabelTr = "Yaralıya +%14 / seviye",
        ),
        BlessingDefinition(
            id = BlessingId.STORM_SOUL,
            category = BlessingCategory.ATTACK,
            rarity = BlessingRarity.EPIC,
            maxRank = 3,
            shortCode = "SS",
            accentHex = 0xFF60A5FA,
            nameEn = "Storm Soul",
            nameTr = "Fırtına Ruhu",
            descEn = "Amplifies chain lightning damage and leap distance.",
            descTr = "Zincir yıldırım hasarını ve sıçrama menzilini artırır.",
            effectLabelEn = "+15% Chain DMG, +10% Range",
            effectLabelTr = "+%15 Zincir Hasar, +%10 Menzil",
        ),

        // DEFENSE
        BlessingDefinition(
            id = BlessingId.IRON_WILL,
            category = BlessingCategory.DEFENSE,
            rarity = BlessingRarity.COMMON,
            maxRank = 3,
            shortCode = "IW",
            accentHex = 0xFF94A3B8,
            nameEn = "Iron Will",
            nameTr = "Demir İrade",
            descEn = "Hardened resolve absorbs flat and percent incoming damage.",
            descTr = "Çelik irade gelen hasarı sabit ve oransal olarak azaltır.",
            effectLabelEn = "+2 Armor & +6% DR / rank",
            effectLabelTr = "+2 Zırh ve +%6 Azaltma",
        ),
        BlessingDefinition(
            id = BlessingId.WOLFS_INSTINCT,
            category = BlessingCategory.DEFENSE,
            rarity = BlessingRarity.RARE,
            maxRank = 3,
            shortCode = "WI",
            accentHex = 0xFF34D399,
            nameEn = "Wolf's Instinct",
            nameTr = "Bozkurt İçgüdüsü",
            descEn = "Taking damage grants a brief burst of movement speed.",
            descTr = "Hasar aldığında kısa süreli hareket hızı kazandırır.",
            effectLabelEn = "+14/20/26% SPD (2.2s)",
            effectLabelTr = "+%14/20/26 Hız (2.2sn)",
        ),
        BlessingDefinition(
            id = BlessingId.ETERNAL_BREATH,
            category = BlessingCategory.DEFENSE,
            rarity = BlessingRarity.COMMON,
            maxRank = 3,
            shortCode = "EB",
            accentHex = 0xFF4ADE80,
            nameEn = "Eternal Breath",
            nameTr = "Ebedi Nefes",
            descEn = "Steady ancestral vitality restores health over time.",
            descTr = "Kadim yaşam nefesi zamanla canını yeniler.",
            effectLabelEn = "+1.2 HP/s / rank",
            effectLabelTr = "+1.2 Can/sn / seviye",
        ),
        BlessingDefinition(
            id = BlessingId.SPIRIT_SHIELD,
            category = BlessingCategory.DEFENSE,
            rarity = BlessingRarity.EPIC,
            maxRank = 3,
            shortCode = "SH",
            accentHex = 0xFF7DD3FC,
            nameEn = "Spirit Shield",
            nameTr = "Ruh Kalkanı",
            descEn = "Regenerating spectral barrier absorbs hits after calm moments.",
            descTr = "Sakin anlarda dolan ruhsal kalkan gelen darbeleri emer.",
            effectLabelEn = "26/34/42 Shield Barrier",
            effectLabelTr = "26/34/42 Kalkan Bariyeri",
        ),

        // UTILITY
        BlessingDefinition(
            id = BlessingId.SWIFT_WIND,
            category = BlessingCategory.UTILITY,
            rarity = BlessingRarity.COMMON,
            maxRank = 3,
            shortCode = "SW",
            accentHex = 0xFF22D3EE,
            nameEn = "Swift Wind",
            nameTr = "Hızlı Rüzgar",
            descEn = "Steppe gales boost Alp's agility and repositioning.",
            descTr = "Bozkır rüzgarı Alp'in hızını ve çevikliğini artırır.",
            effectLabelEn = "+7% Move SPD / rank",
            effectLabelTr = "+%7 Hareket Hızı / seviye",
        ),
        BlessingDefinition(
            id = BlessingId.GOLDEN_FORTUNE,
            category = BlessingCategory.UTILITY,
            rarity = BlessingRarity.RARE,
            maxRank = 3,
            shortCode = "GF",
            accentHex = 0xFFF2C94C,
            nameEn = "Golden Fortune",
            nameTr = "Altın Talih",
            descEn = "Boosts gold from map chests and stage replay bonuses.",
            descTr = "Harita sandıkları ve tekrar bölüm altınını artırır.",
            effectLabelEn = "+20% Gold Bonus / rank",
            effectLabelTr = "+%20 Altın Bonusu / seviye",
        ),
        BlessingDefinition(
            id = BlessingId.ANCIENT_KNOWLEDGE,
            category = BlessingCategory.UTILITY,
            rarity = BlessingRarity.COMMON,
            maxRank = 3,
            shortCode = "AK",
            accentHex = 0xFF67E8F9,
            nameEn = "Ancient Knowledge",
            nameTr = "Kadim Bilgi",
            descEn = "Ancestral runes unlock more experience from every drop.",
            descTr = "Kadim rünler kazanılan tüm tecrübe puanını artırır.",
            effectLabelEn = "+12% XP Gain / rank",
            effectLabelTr = "+%12 XP Kazanımı / seviye",
        ),
        BlessingDefinition(
            id = BlessingId.RELIC_RESONANCE,
            category = BlessingCategory.UTILITY,
            rarity = BlessingRarity.LEGENDARY,
            maxRank = 2,
            shortCode = "RR",
            accentHex = 0xFFC084FC,
            nameEn = "Relic Resonance",
            nameTr = "Kalıntı Yankısı",
            descEn = "Each evolved weapon amplifies damage and attack rhythm.",
            descTr = "Her evrimleşmiş silah hasarını ve saldırı hızını artırır.",
            effectLabelEn = "+9% DMG / -4% CD per Evo",
            effectLabelTr = "Evrim başına +%9 Hsr/-%4 Hız",
        ),
    )

    private val byId = blessings.associateBy { it.id }

    fun get(id: BlessingId): BlessingDefinition = byId.getValue(id)
}
