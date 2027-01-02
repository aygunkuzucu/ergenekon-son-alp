package com.example.ergenekon.engine.emanet

import androidx.compose.ui.graphics.Color
import com.example.ergenekon.model.RegionId

/**
 * Rarity tiers for run-scoped Regional Relics (Bölgesel Emanetler).
 * Strictly separate from permanent Hall of Ancestors meta relics (`com.example.ergenekon.meta.RelicId`).
 */
enum class RegionalRelicRarity(
    val labelTr: String,
    val labelEn: String,
    val accentHex: Long,
    val draftWeight: Int,
) {
    COMMON("YAYGIN", "COMMON", 0xFF94A3B8L, 120),
    RARE("NADİR", "RARE", 0xFF38BDF8L, 95),
    EPIC("DESTANSI", "EPIC", 0xFFA855F7L, 65),
    LEGENDARY("EFSANEVİ", "LEGENDARY", 0xFFF59E0BL, 40),
    ;

    val accentColor: Color
        get() = Color(accentHex)
}

/**
 * Distinct ancient icon motifs rendered on Canvas for each Regional Relic.
 */
enum class RegionalRelicIconKind {
    TALON,
    FEATHER_SEAL,
    STEPPE_BRAND,
    OATH_CUP,
    EMBER_CORE,
    REED_TALISMAN,
    SKY_RUNE,
    SOVEREIGN_SEAL,
    FALLBACK_TRIBUTE,
}

/**
 * Eight unique run-scoped Regional Relics — one tied to each campaign region and boss.
 */
enum class RegionalRelicId(
    val regionId: RegionId,
    val bossNameTr: String,
    val bossNameEn: String,
    val titleTr: String,
    val titleEn: String,
    val loreTr: String,
    val loreEn: String,
    val rarity: RegionalRelicRarity,
    val iconKind: RegionalRelicIconKind,
    val maxRank: Int = RegionalRelicCaps.MAX_RANK,
) {
    IRON_MAW_TALON(
        regionId = RegionId.KARA_ORMAN,
        bossNameTr = "Demir Kurt",
        bossNameEn = "Iron Wolf",
        titleTr = "Demir Çene Pençesi",
        titleEn = "Iron Maw Talon",
        loreTr = "Kara Orman'ın ilk alfa kurdunun kırılmaz pençesi; yakın çarpışmada kanla bilenir.",
        loreEn = "The unbreakable claw of the Dark Forest's first alpha wolf; honed by close-range steel.",
        rarity = RegionalRelicRarity.RARE,
        iconKind = RegionalRelicIconKind.TALON,
    ),
    FROSTFEATHER_SEAL(
        regionId = RegionId.BUZUL_YAYLASI,
        bossNameTr = "Buzul Cadısı",
        bossNameEn = "Frost Witch",
        titleTr = "Ayaz Tüyü Mührü",
        titleEn = "Frostfeather Seal",
        loreTr = "Buzul rüzgârından dokunmuş bu mühür, durmayan yolcunun adımını fırtınaya çevirir.",
        loreEn = "Woven from glacial winds, this seal turns relentless footing into a cutting gale.",
        rarity = RegionalRelicRarity.RARE,
        iconKind = RegionalRelicIconKind.FEATHER_SEAL,
    ),
    CRIMSON_STEPPE_BRAND(
        regionId = RegionId.KIZIL_BOZKIR,
        bossNameTr = "Kızıl Gulyabani",
        bossNameEn = "Crimson Ghoul",
        titleTr = "Kızıl Bozkır Damgası",
        titleEn = "Crimson Steppe Brand",
        loreTr = "Bozkırın kızıl kumlarında kızdırılan bu tamga, isabetli her darbeyi öfke kıvılcımına dönüştürür.",
        loreEn = "Forged in crimson steppe sands, this tamga ignites every critical blow into battle fury.",
        rarity = RegionalRelicRarity.COMMON,
        iconKind = RegionalRelicIconKind.STEPPE_BRAND,
    ),
    SHADOW_OATH_CUP(
        regionId = RegionId.ERLIKIN_GOLGESI,
        bossNameTr = "Erlik Gölgesi",
        bossNameEn = "Shadow of Erlik",
        titleTr = "Gölge Yemin Kadehi",
        titleEn = "Shadow Oath Cup",
        loreTr = "Yeraltı gölgesine verilen ağır bir yemin; bedeni taş gibi sertleştirir ama adımları ağırlaştırır.",
        loreEn = "A solemn oath to the underworld shadow; hardens the body like stone at the cost of weight.",
        rarity = RegionalRelicRarity.EPIC,
        iconKind = RegionalRelicIconKind.OATH_CUP,
    ),
    CINDERHEART_ASH(
        regionId = RegionId.KUL_DAGLARI,
        bossNameTr = "Kor Ejderhası",
        bossNameEn = "Ember Dragon",
        titleTr = "Kor Kalp Külü",
        titleEn = "Cinderheart Ash",
        loreTr = "Ejderhanın sönmeyen közünden alınan kül, çeliğe değen her düşmanın zırhını kavurur.",
        loreEn = "Ash drawn from a dragon's undying core; chars every foe touched by your steel.",
        rarity = RegionalRelicRarity.EPIC,
        iconKind = RegionalRelicIconKind.EMBER_CORE,
    ),
    MIRE_REED_TALISMAN(
        regionId = RegionId.UNUTULMUS_BATAKLIK,
        bossNameTr = "Bataklık Ana",
        bossNameEn = "Bog Mother",
        titleTr = "Sisli Kamış Tılsımı",
        titleEn = "Mire Reed Talisman",
        loreTr = "Unutulmuş bataklığın kamışlarından örülen bu tılsım, ruh bağlarını ve alan tılsımlarını besler.",
        loreEn = "Braided from reeds of the forgotten mire, feeding spirit wards and ritual fields alike.",
        rarity = RegionalRelicRarity.RARE,
        iconKind = RegionalRelicIconKind.REED_TALISMAN,
    ),
    SKY_ARROW_RUNE(
        regionId = RegionId.GOKLERIN_TAHTI,
        bossNameTr = "Yıldırım Han",
        bossNameEn = "Thunder Khan",
        titleTr = "Gök Oku Rünü",
        titleEn = "Sky Arrow Rune",
        loreTr = "Göklerin tahtından düşen bu rün, uzağa savrulan her oku ve mızrağı şimşek gibi hızlandırır.",
        loreEn = "Fallen from the throne of the skies, accelerating every distant shot like lightning.",
        rarity = RegionalRelicRarity.LEGENDARY,
        iconKind = RegionalRelicIconKind.SKY_RUNE,
    ),
    SOVEREIGNS_SEAL(
        regionId = RegionId.ERLIKIN_TAHTI,
        bossNameTr = "Erlik Han",
        bossNameEn = "Erlik Khan",
        titleTr = "Hanlık Mührü",
        titleEn = "Sovereign's Seal",
        loreTr = "Kırılan karanlık tahttan sökülen kadim mühür; seçkin düşmanları ve başbuğları hedef alır.",
        loreEn = "Prized from the shattered throne; punishes elite champions and sovereign foes.",
        rarity = RegionalRelicRarity.LEGENDARY,
        iconKind = RegionalRelicIconKind.SOVEREIGN_SEAL,
    ),
    ;

    fun localizedTitle(isTurkish: Boolean): String = if (isTurkish) titleTr else titleEn
    fun localizedLore(isTurkish: Boolean): String = if (isTurkish) loreTr else loreEn
    fun localizedBossName(isTurkish: Boolean): String = if (isTurkish) bossNameTr else bossNameEn
}

/**
 * Strict numerical caps and constants preventing runaway scaling or invalid math.
 */
object RegionalRelicCaps {
    const val MAX_RANK: Int = 3
    const val DEFAULT_DRAFT_COUNT: Int = 3

    // Iron Maw Talon (close-range)
    const val CLOSE_RANGE_DIST: Float = 140f
    const val CLOSE_RANGE_DIST_SQ: Float = CLOSE_RANGE_DIST * CLOSE_RANGE_DIST
    const val CLOSE_KILL_HEAL_COOLDOWN_SEC: Float = 1.2f

    // Frostfeather Seal (movement momentum)
    const val MOMENTUM_STACK_MAX: Int = 3
    const val MOMENTUM_STACK_INTERVAL_SEC: Float = 0.40f
    const val MOMENTUM_DECAY_SEC: Float = 0.35f

    // Crimson Steppe Brand (crit fury pulse)
    const val FURY_PULSE_DURATION_SEC: Float = 2.5f

    // Cinderheart Ash (burn DOT)
    const val SLASH_IGNITE_DURATION_SEC: Float = 2.4f

    // Sky Arrow Rune (distant precision)
    const val DISTANT_TARGET_DIST: Float = 160f
    const val DISTANT_TARGET_DIST_SQ: Float = DISTANT_TARGET_DIST * DISTANT_TARGET_DIST

    // Global safety clamps
    const val MAX_BONUS_CRIT_CHANCE: Float = 0.20f
    const val MAX_SPEED_BONUS: Float = 0.16f
    const val MAX_SPEED_PENALTY: Float = 0.12f
    const val MAX_DODGE_MITIGATION: Float = 0.14f
    const val MAX_FLAT_MITIGATION: Float = 0.20f
    const val MAX_ATTACK_SPEED_PULSE: Float = 0.24f
    const val MAX_BURN_MULT: Float = 1.70f
    const val MAX_BURN_DURATION_BONUS: Float = 2.0f
    const val MAX_PROJECTILE_DAMAGE_MULT: Float = 1.45f
    const val MAX_PROJECTILE_SPEED_MULT: Float = 1.30f
    const val MAX_DISTANT_DAMAGE_BONUS: Float = 0.32f
    const val MAX_AREA_DAMAGE_MULT: Float = 1.45f
    const val MAX_DURATION_MULT: Float = 1.40f
    const val MAX_ELITE_BOSS_MULT: Float = 1.40f
    const val MAX_CLOSE_RANGE_BONUS: Float = 0.38f

    // Fallback tribute when all 8 relics are maxed at rank 3
    const val FALLBACK_HEAL_RATIO: Float = 0.50f
    const val FALLBACK_XP_BONUS: Float = 180f
    const val FALLBACK_OPTION_ID: String = "emanet_fallback_tribute"
}

/**
 * Exact numerical descriptions and catalog helpers for all 8 Regional Relics.
 */
object RegionalRelicCatalog {

    val all: List<RegionalRelicId> = RegionalRelicId.entries

    fun forRegion(regionId: RegionId): RegionalRelicId =
        RegionalRelicId.entries.first { it.regionId == regionId }

    fun closeRangeBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.14f
        2 -> 0.24f
        3 -> 0.34f
        else -> 0f
    }

    fun closeKillHealForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 1f
        2 -> 2f
        3 -> 3f
        else -> 0f
    }

    fun momentumSpeedPerStackForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.02f   // max 3 stacks = +6%
        2 -> 0.033f  // max 3 stacks = +10% (clamped)
        3 -> 0.047f  // max 3 stacks = +14% (clamped)
        else -> 0f
    }

    fun momentumMaxSpeedForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.06f
        2 -> 0.10f
        3 -> 0.14f
        else -> 0f
    }

    fun momentumDodgeMitForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.05f
        2 -> 0.08f
        3 -> 0.12f
        else -> 0f
    }

    fun critChanceBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.07f
        2 -> 0.12f
        3 -> 0.17f
        else -> 0f
    }

    fun furyAttackSpeedForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.10f
        2 -> 0.16f
        3 -> 0.22f
        else -> 0f
    }

    fun oathMaxHpBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 35f
        2 -> 60f
        3 -> 90f
        else -> 0f
    }

    fun oathArmorBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 2f
        2 -> 4f
        3 -> 6f
        else -> 0f
    }

    fun oathMitigationForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.08f
        2 -> 0.13f
        3 -> 0.18f
        else -> 0f
    }

    fun oathSpeedPenaltyForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.05f
        2 -> 0.08f
        3 -> 0.10f
        else -> 0f
    }

    fun burnDamageBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.25f
        2 -> 0.45f
        3 -> 0.65f
        else -> 0f
    }

    fun burnDurationBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.6f
        2 -> 1.2f
        3 -> 1.8f
        else -> 0f
    }

    fun slashIgniteRatioForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.18f
        2 -> 0.26f
        3 -> 0.35f
        else -> 0f
    }

    fun mireAreaBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.18f
        2 -> 0.30f
        3 -> 0.42f
        else -> 0f
    }

    fun mireDurationBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.15f
        2 -> 0.25f
        3 -> 0.35f
        else -> 0f
    }

    fun mireShieldRechargeBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.12f
        2 -> 0.20f
        3 -> 0.28f
        else -> 0f
    }

    fun mireSpiritShieldFloorForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 15f
        2 -> 26f
        3 -> 38f
        else -> 0f
    }

    fun skyProjectileDmgBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.16f
        2 -> 0.28f
        3 -> 0.40f
        else -> 0f
    }

    fun skyProjectileSpeedBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.10f
        2 -> 0.18f
        3 -> 0.26f
        else -> 0f
    }

    fun skyDistantDmgBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.12f
        2 -> 0.20f
        3 -> 0.28f
        else -> 0f
    }

    fun sovereignEliteBossBonusForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.15f
        2 -> 0.25f
        3 -> 0.36f
        else -> 0f
    }

    fun sovereignEliteHealRatioForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 0.06f
        2 -> 0.10f
        3 -> 0.14f
        else -> 0f
    }

    fun sovereignEliteCooldownTrimForRank(rank: Int): Float = when (rank.coerceIn(0, 3)) {
        1 -> 1.2f
        2 -> 2.0f
        3 -> 2.8f
        else -> 0f
    }

    fun effectDescription(id: RegionalRelicId, rank: Int, isTurkish: Boolean): String {
        val r = rank.coerceIn(1, 3)
        return when (id) {
            RegionalRelicId.IRON_MAW_TALON -> {
                val pct = (closeRangeBonusForRank(r) * 100f).toInt()
                val heal = closeKillHealForRank(r).toInt()
                if (isTurkish) {
                    "Yakın mesafe (≤140 birim) hasarı +%$pct; yakın infazda +$heal Can (1.2 sn bekleme)."
                } else {
                    "Close-range (≤140 units) damage +$pct%; close kills restore +$heal HP (1.2s cooldown)."
                }
            }
            RegionalRelicId.FROSTFEATHER_SEAL -> {
                val spd = (momentumMaxSpeedForRank(r) * 100f).toInt()
                val mit = (momentumDodgeMitForRank(r) * 100f).toInt()
                if (isTurkish) {
                    "Hareket ederken 3 ivme yükü: en fazla +%$spd hız ve +%$mit kaçınma direnci."
                } else {
                    "While moving, build 3 momentum stacks: up to +$spd% speed & +$mit% dodge mitigation."
                }
            }
            RegionalRelicId.CRIMSON_STEPPE_BRAND -> {
                val crit = (critChanceBonusForRank(r) * 100f).toInt()
                val spd = (furyAttackSpeedForRank(r) * 100f).toInt()
                if (isTurkish) {
                    "Kritik şansı +%$crit. Kritik vuruşlar 2.5 sn boyunca +%$spd saldırı hızı verir."
                } else {
                    "Crit chance +$crit%. Critical hits grant +$spd% attack speed for 2.5s."
                }
            }
            RegionalRelicId.SHADOW_OATH_CUP -> {
                val hp = oathMaxHpBonusForRank(r).toInt()
                val arm = oathArmorBonusForRank(r).toInt()
                val mit = (oathMitigationForRank(r) * 100f).toInt()
                val pen = (oathSpeedPenaltyForRank(r) * 100f).toInt()
                if (isTurkish) {
                    "+$hp Azami Can, +$arm Zırh, +%$mit direnç. Bedel: -%$pen hareket hızı."
                } else {
                    "+$hp Max HP, +$arm Armor, +$mit% mitigation. Cost: -$pen% move speed."
                }
            }
            RegionalRelicId.CINDERHEART_ASH -> {
                val burnPct = (burnDamageBonusForRank(r) * 100f).toInt()
                val burnDur = burnDurationBonusForRank(r)
                val ignitePct = (slashIgniteRatioForRank(r) * 100f).toInt()
                val totalDur = RegionalRelicCaps.SLASH_IGNITE_DURATION_SEC + burnDur
                if (isTurkish) {
                    "Yanma hasarı +%$burnPct ve süresi +${burnDur} sn. Ana vuruşlar ${totalDur} sn (%$ignitePct/sn) yakar."
                } else {
                    "Burn damage +$burnPct% and duration +${burnDur}s. Primary strikes ignite for ${totalDur}s ($ignitePct%/s)."
                }
            }
            RegionalRelicId.MIRE_REED_TALISMAN -> {
                val area = (mireAreaBonusForRank(r) * 100f).toInt()
                val dur = (mireDurationBonusForRank(r) * 100f).toInt()
                val sh = mireSpiritShieldFloorForRank(r).toInt()
                val rech = (mireShieldRechargeBonusForRank(r) * 100f).toInt()
                if (isTurkish) {
                    "Alan/ruh hasarı +%$area, etki süresi +%$dur. En az $sh Ruh Kalkanı (+%$rech dolum)."
                } else {
                    "Area/spirit damage +$area%, duration +$dur%. At least $sh Spirit Shield (+$rech% recharge)."
                }
            }
            RegionalRelicId.SKY_ARROW_RUNE -> {
                val pdmg = (skyProjectileDmgBonusForRank(r) * 100f).toInt()
                val pspd = (skyProjectileSpeedBonusForRank(r) * 100f).toInt()
                val dist = (skyDistantDmgBonusForRank(r) * 100f).toInt()
                if (isTurkish) {
                    "Mermi hasarı +%$pdmg, hızı +%$pspd. Uzak hedeflere (>160 birim) +%$dist hasar."
                } else {
                    "Projectile damage +$pdmg%, speed +$pspd%. Distant foes (>160 units) take +$dist% damage."
                }
            }
            RegionalRelicId.SOVEREIGNS_SEAL -> {
                val bossPct = (sovereignEliteBossBonusForRank(r) * 100f).toInt()
                val healPct = (sovereignEliteHealRatioForRank(r) * 100f).toInt()
                val cd = sovereignEliteCooldownTrimForRank(r)
                if (isTurkish) {
                    "Seçkin ve başbuğlara +%$bossPct hasar. Seçkin infazı: %$healPct can, -${cd} sn yetenek bekleme."
                } else {
                    "+$bossPct% vs Elites & Bosses. Elite kill: heal $healPct% HP, -${cd}s skill cooldown."
                }
            }
        }
    }
}

/**
 * Draft card presented after defeating a campaign boss.
 * Supports a safe fallback tribute card when all 8 relics are already maxed at rank 3.
 */
data class RegionalRelicOption(
    val id: String,
    val relicId: RegionalRelicId? = null,
    val currentRank: Int = 0,
    val nextRank: Int = 1,
    val isRegionSignature: Boolean = false,
    val isFallback: Boolean = false,
    val fallbackTitleTr: String = "Kadim Haraç",
    val fallbackTitleEn: String = "Ancient Tribute",
    val fallbackDescTr: String = "Tüm emanetler azami seviyede. %50 Can yenilenir ve +180 Tecrübe kazanılır.",
    val fallbackDescEn: String = "All relics are maxed. Restore 50% HP and gain +180 XP.",
) {
    val isNew: Boolean get() = !isFallback && currentRank == 0
}

/**
 * Immutable lightweight HUD snapshot for collected Regional Relics.
 */
data class RegionalRelicBadgeSnapshot(
    val relicId: RegionalRelicId,
    val rank: Int,
)

/**
 * Reusable pre-allocated scalar modifier struct mutated in-place when relics change
 * (zero per-frame heap allocations).
 */
class RegionalRelicModifiers {
    // Iron Maw Talon
    var closeRangeBonus: Float = 0f
    var closeKillHeal: Float = 0f

    // Frostfeather Seal
    var momentumMaxSpeedBonus: Float = 0f
    var momentumDodgeMitigation: Float = 0f

    // Crimson Steppe Brand
    var critChanceBonus: Float = 0f
    var furyAttackSpeedBonus: Float = 0f

    // Shadow Oath Cup
    var oathMaxHpBonus: Float = 0f
    var oathArmorBonus: Float = 0f
    var oathMitigationPct: Float = 0f
    var oathSpeedPenalty: Float = 0f

    // Cinderheart Ash
    var burnDamageMult: Float = 1f
    var burnDurationBonus: Float = 0f
    var slashIgniteRatio: Float = 0f

    // Mire Reed Talisman
    var areaDamageMult: Float = 1f
    var durationMult: Float = 1f
    var shieldRechargeSpeedMult: Float = 1f
    var spiritShieldFloor: Float = 0f

    // Sky Arrow Rune
    var projectileDamageMult: Float = 1f
    var projectileSpeedMult: Float = 1f
    var distantDamageBonus: Float = 0f

    // Sovereign's Seal
    var eliteBossDamageMult: Float = 1f
    var eliteHealRatio: Float = 0f
    var eliteCooldownTrimSec: Float = 0f

    fun clear() {
        closeRangeBonus = 0f
        closeKillHeal = 0f
        momentumMaxSpeedBonus = 0f
        momentumDodgeMitigation = 0f
        critChanceBonus = 0f
        furyAttackSpeedBonus = 0f
        oathMaxHpBonus = 0f
        oathArmorBonus = 0f
        oathMitigationPct = 0f
        oathSpeedPenalty = 0f
        burnDamageMult = 1f
        burnDurationBonus = 0f
        slashIgniteRatio = 0f
        areaDamageMult = 1f
        durationMult = 1f
        shieldRechargeSpeedMult = 1f
        spiritShieldFloor = 0f
        projectileDamageMult = 1f
        projectileSpeedMult = 1f
        distantDamageBonus = 0f
        eliteBossDamageMult = 1f
        eliteHealRatio = 0f
        eliteCooldownTrimSec = 0f
    }
}
