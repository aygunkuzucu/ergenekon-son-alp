package com.example.ergenekon.meta

import androidx.compose.runtime.Immutable
import com.example.ergenekon.model.AppLanguage

enum class TalentBranch(
    val nameEn: String,
    val nameTr: String,
    val accentHex: Long,
) {
    ATTACK("Attack", "Saldırı", 0xFFF59E0B),
    DEFENSE("Defense", "Savunma", 0xFF34D399),
    SURVIVAL("Survival", "Hayatta Kalma", 0xFF22D3EE),
    UTILITY("Utility", "Fayda", 0xFFF2C94C),
    WEAPON_MASTERY("Weapon Mastery", "Silah Ustalığı", 0xFFC084FC);

    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
}

/**
 * Sixteen permanent Ancestral Talents across five branches (15 core stat/mastery
 * talents + Relic Slot expansion). All bonuses are strictly capped so permanent
 * progression remains meaningful without trivializing combat.
 */
enum class TalentId(
    val branch: TalentBranch,
    val maxRank: Int,
    val rankCosts: IntArray,
    val accentHex: Long,
) {
    // ATTACK (global damage cap +15%, crit cap +5 pp)
    WARRIORS_MIGHT(TalentBranch.ATTACK, 5, intArrayOf(60, 100, 160, 240, 360), 0xFFF59E0B),
    CRITICAL_INSTINCT(TalentBranch.ATTACK, 5, intArrayOf(70, 120, 180, 260, 380), 0xFFF2C94C),
    ANCIENT_FURY(TalentBranch.ATTACK, 4, intArrayOf(90, 150, 230, 340), 0xFFFB7185),

    // DEFENSE (HP cap +20%)
    IRON_SKIN(TalentBranch.DEFENSE, 4, intArrayOf(65, 115, 185, 280), 0xFF94A3B8),
    VITALITY(TalentBranch.DEFENSE, 5, intArrayOf(55, 95, 155, 230, 340), 0xFF34D399),
    SPIRIT_RESILIENCE(TalentBranch.DEFENSE, 4, intArrayOf(80, 135, 210, 310), 0xFF7DD3FC),

    // SURVIVAL (move speed cap +10%)
    ETERNAL_RECOVERY(TalentBranch.SURVIVAL, 4, intArrayOf(70, 125, 195, 290), 0xFF4ADE80),
    WOLFS_AGILITY(TalentBranch.SURVIVAL, 5, intArrayOf(60, 105, 165, 245, 360), 0xFF22D3EE),
    LAST_STAND(TalentBranch.SURVIVAL, 3, intArrayOf(120, 220, 360), 0xFFE11D48),

    // UTILITY (XP cap +15%)
    ANCIENT_WISDOM(TalentBranch.UTILITY, 5, intArrayOf(55, 95, 150, 225, 330), 0xFF67E8F9),
    TREASURE_HUNTER(TalentBranch.UTILITY, 4, intArrayOf(75, 130, 205, 300), 0xFFF2C94C),
    GOLD_KEEPER(TalentBranch.UTILITY, 5, intArrayOf(65, 115, 180, 265, 385), 0xFFFBBF24),
    RELIC_SLOTS(TalentBranch.UTILITY, 2, intArrayOf(180, 380), 0xFFA855F7),

    // WEAPON MASTERY
    SWORD_MASTERY(TalentBranch.WEAPON_MASTERY, 4, intArrayOf(75, 130, 205, 310), 0xFF22D3EE),
    LIGHTNING_MASTERY(TalentBranch.WEAPON_MASTERY, 4, intArrayOf(80, 135, 215, 320), 0xFF60A5FA),
    SPIRIT_MASTERY(TalentBranch.WEAPON_MASTERY, 4, intArrayOf(80, 135, 215, 320), 0xFFC084FC);

    fun costForNextRank(currentRank: Int): Int? {
        val safeRank = currentRank.coerceAtLeast(0)
        if (safeRank >= maxRank) return null
        return rankCosts[safeRank]
    }
}

@Immutable
data class TalentDefinition(
    val id: TalentId,
    val nameEn: String,
    val nameTr: String,
    val descEn: String,
    val descTr: String,
    val perRankBonusTextEn: (Int) -> String,
    val perRankBonusTextTr: (Int) -> String,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn
    fun formatRankEffect(rank: Int, language: AppLanguage): String =
        if (language == AppLanguage.TR) perRankBonusTextTr(rank) else perRankBonusTextEn(rank)
}

/**
 * Hard permanent progression safety caps (separate from temporary Phase 7 blessings).
 */
object PermanentCaps {
    // Suggested global talent caps
    const val MAX_TALENT_DMG_PCT = 0.15f
    const val MAX_TALENT_CRIT_PCT = 0.05f
    const val MAX_TALENT_HP_PCT = 0.20f
    const val MAX_TALENT_SPEED_PCT = 0.10f
    const val MAX_TALENT_XP_PCT = 0.15f
    const val MAX_TALENT_GOLD_PCT = 0.20f
    const val MAX_TALENT_EVOLVED_DMG_PCT = 0.20f
    const val MAX_TALENT_ARMOR = 4f
    const val MAX_TALENT_SHIELD_EFFICIENCY = 0.28f
    const val MAX_TALENT_REGEN_PER_SEC = 1.0f
    const val MAX_TALENT_CHEST_BONUS_PCT = 0.40f
    const val MAX_TALENT_MASTERY_PCT = 0.16f
    const val MAX_TALENT_SPIRIT_DUR_PCT = 0.20f

    // Combined permanent (talent + relic) hard ceilings
    const val MAX_COMBINED_PERM_DMG_PCT = 0.22f
    const val MAX_COMBINED_PERM_CRIT_PCT = 0.07f
    const val MAX_COMBINED_PERM_HP_PCT = 0.28f
    const val MAX_COMBINED_PERM_SPEED_PCT = 0.14f
    const val MAX_COMBINED_PERM_XP_PCT = 0.21f
    const val MAX_COMBINED_PERM_GOLD_PCT = 0.30f
    const val MAX_COMBINED_PERM_EVOLVED_PCT = 0.26f
    const val MAX_COMBINED_PERM_ARMOR = 5f
    const val MAX_COMBINED_PERM_SHIELD_EFF = 0.38f
    const val MAX_COMBINED_PERM_REGEN_PER_SEC = 1.35f
    const val MAX_COMBINED_PERM_LIGHTNING_PCT = 0.24f

    const val BASE_RELIC_SLOTS = 2
    const val MAX_RELIC_SLOTS = 4
    const val LAST_STAND_INVULN_SEC = 1.6f
}

object TalentCatalog {
    val talents: List<TalentDefinition> = listOf(
        TalentDefinition(
            id = TalentId.WARRIORS_MIGHT,
            nameEn = "Warrior's Might",
            nameTr = "Savaşçı Kudreti",
            descEn = "Increases all weapon damage permanently.",
            descTr = "Tüm silah hasarını kalıcı olarak artırır.",
            perRankBonusTextEn = { r -> "+${r * 3}% Damage" },
            perRankBonusTextTr = { r -> "+%${r * 3} Hasar" },
        ),
        TalentDefinition(
            id = TalentId.CRITICAL_INSTINCT,
            nameEn = "Critical Instinct",
            nameTr = "Kritik İçgüdü",
            descEn = "Adds permanent critical strike chance.",
            descTr = "Kalıcı kritik vuruş şansı kazandırır.",
            perRankBonusTextEn = { r -> "+${r}% Crit Chance" },
            perRankBonusTextTr = { r -> "+%${r} Kritik Şansı" },
        ),
        TalentDefinition(
            id = TalentId.ANCIENT_FURY,
            nameEn = "Ancient Fury",
            nameTr = "Kadim Öfke",
            descEn = "Boosts damage dealt by evolved weapons.",
            descTr = "Evrimleşmiş silahların hasarını artırır.",
            perRankBonusTextEn = { r -> "+${r * 5}% Evolved DMG" },
            perRankBonusTextTr = { r -> "+%${r * 5} Evrim Hasarı" },
        ),
        TalentDefinition(
            id = TalentId.IRON_SKIN,
            nameEn = "Iron Skin",
            nameTr = "Demir Ten",
            descEn = "Reduces incoming damage with permanent armor.",
            descTr = "Kalıcı zırhla alınan hasarı azaltır.",
            perRankBonusTextEn = { r -> "+$r Flat Armor" },
            perRankBonusTextTr = { r -> "+$r Sabit Zırh" },
        ),
        TalentDefinition(
            id = TalentId.VITALITY,
            nameEn = "Vitality",
            nameTr = "Canlılık",
            descEn = "Raises Alp's maximum health across all runs.",
            descTr = "Alp'in maksimum canını kalıcı artırır.",
            perRankBonusTextEn = { r -> "+${r * 4}% Max HP" },
            perRankBonusTextTr = { r -> "+%${r * 4} Maks. Can" },
        ),
        TalentDefinition(
            id = TalentId.SPIRIT_RESILIENCE,
            nameEn = "Spirit Resilience",
            nameTr = "Ruh Direnci",
            descEn = "Strengthens Spirit Shield maximum capacity.",
            descTr = "Ruh Kalkanı kapasitesini güçlendirir.",
            perRankBonusTextEn = { r -> "+${r * 7}% Shield" },
            perRankBonusTextTr = { r -> "+%${r * 7} Kalkan" },
        ),
        TalentDefinition(
            id = TalentId.ETERNAL_RECOVERY,
            nameEn = "Eternal Recovery",
            nameTr = "Ebedi Şifa",
            descEn = "Adds modest passive health regeneration.",
            descTr = "Dengeli pasif can yenilenmesi sağlar.",
            perRankBonusTextEn = { r -> "+${"%.2f".format(r * 0.25f)} HP/s" },
            perRankBonusTextTr = { r -> "+${"%.2f".format(r * 0.25f)} Can/sn" },
        ),
        TalentDefinition(
            id = TalentId.WOLFS_AGILITY,
            nameEn = "Wolf's Agility",
            nameTr = "Kurt Çevikliği",
            descEn = "Permanently improves movement speed.",
            descTr = "Hareket hızını kalıcı olarak artırır.",
            perRankBonusTextEn = { r -> "+${r * 2}% Move Speed" },
            perRankBonusTextTr = { r -> "+%${r * 2} Hareket Hızı" },
        ),
        TalentDefinition(
            id = TalentId.LAST_STAND,
            nameEn = "Last Stand",
            nameTr = "Son Direniş",
            descEn = "Once per run, survive a lethal blow with brief invulnerability.",
            descTr = "Koşu başına bir kez ölümcül darbeden kurtarır.",
            perRankBonusTextEn = { r -> if (r == 0) "Locked" else "${lastStandPct(r)}% HP Save (1/run)" },
            perRankBonusTextTr = { r -> if (r == 0) "Kilitli" else "%${lastStandPct(r)} Canla Kurtar (1/koşu)" },
        ),
        TalentDefinition(
            id = TalentId.ANCIENT_WISDOM,
            nameEn = "Ancient Wisdom",
            nameTr = "Kadim Bilgelik",
            descEn = "Increases XP earned from gems and chests.",
            descTr = "Kristal ve sandıklardan kazanılan XP'yi artırır.",
            perRankBonusTextEn = { r -> "+${r * 3}% XP Gain" },
            perRankBonusTextTr = { r -> "+%${r * 3} XP Kazancı" },
        ),
        TalentDefinition(
            id = TalentId.TREASURE_HUNTER,
            nameEn = "Treasure Hunter",
            nameTr = "Hazine Avcısı",
            descEn = "Boosts healing and XP found inside map chests.",
            descTr = "Harita sandıklarındaki can ve XP ödüllerini artırır.",
            perRankBonusTextEn = { r -> "+${r * 10}% Chest Loot" },
            perRankBonusTextTr = { r -> "+%${r * 10} Sandık Ödülü" },
        ),
        TalentDefinition(
            id = TalentId.GOLD_KEEPER,
            nameEn = "Gold Keeper",
            nameTr = "Altın Muhafızı",
            descEn = "Increases Gold earned from chests and stage clears.",
            descTr = "Sandık ve bölüm sonu altın kazancını artırır.",
            perRankBonusTextEn = { r -> "+${r * 4}% Gold Gain" },
            perRankBonusTextTr = { r -> "+%${r * 4} Altın Kazancı" },
        ),
        TalentDefinition(
            id = TalentId.RELIC_SLOTS,
            nameEn = "Relic Slots",
            nameTr = "Yadigâr Yuvaları",
            descEn = "Unlocks additional equipped Ancient Relic slots (2 base, up to 4).",
            descTr = "Ek Kadim Yadigâr yuvası açar (başlangıç 2, maks. 4).",
            perRankBonusTextEn = { r -> "${PermanentCaps.BASE_RELIC_SLOTS + r} Active Slots" },
            perRankBonusTextTr = { r -> "${PermanentCaps.BASE_RELIC_SLOTS + r} Aktif Yuva" },
        ),
        TalentDefinition(
            id = TalentId.SWORD_MASTERY,
            nameEn = "Sword Mastery",
            nameTr = "Kılıç Ustalığı",
            descEn = "Boosts Sabre and Gök Kılıcı damage.",
            descTr = "Yatağan ve Gök Kılıcı hasarını artırır.",
            perRankBonusTextEn = { r -> "+${r * 4}% Sword DMG" },
            perRankBonusTextTr = { r -> "+%${r * 4} Kılıç Hasarı" },
        ),
        TalentDefinition(
            id = TalentId.LIGHTNING_MASTERY,
            nameEn = "Lightning Mastery",
            nameTr = "Yıldırım Ustalığı",
            descEn = "Boosts Şimşek Mızrağı and chain damage.",
            descTr = "Şimşek Mızrağı ve zincir hasarını artırır.",
            perRankBonusTextEn = { r -> "+${r * 4}% Lightning DMG" },
            perRankBonusTextTr = { r -> "+%${r * 4} Yıldırım Hasarı" },
        ),
        TalentDefinition(
            id = TalentId.SPIRIT_MASTERY,
            nameEn = "Spirit Weapon Mastery",
            nameTr = "Ruh Silahı Ustalığı",
            descEn = "Boosts Ruh Zinciri damage and slow duration.",
            descTr = "Ruh Zinciri hasarı ve yavaşlatma süresini artırır.",
            perRankBonusTextEn = { r -> "+${r * 4}% DMG • +${r * 5}% Dur" },
            perRankBonusTextTr = { r -> "+%${r * 4} Hasar • +%${r * 5} Süre" },
        ),
    )

    private val byId = talents.associateBy { it.id }

    fun get(id: TalentId): TalentDefinition = byId.getValue(id)

    fun lastStandPct(rank: Int): Int = when (rank) {
        1 -> 12
        2 -> 18
        3 -> 24
        else -> 0
    }

    fun lastStandRatio(rank: Int): Float = lastStandPct(rank) / 100f
}
