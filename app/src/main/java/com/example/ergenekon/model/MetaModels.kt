package com.example.ergenekon.model

import androidx.compose.runtime.Immutable
import kotlin.random.Random

enum class GearSlot {
    WEAPON,
    ARMOR,
    TALISMAN,
}

enum class GearRarity(val accentHex: Long, val dropWeight: Int) {
    COMMON(0xFF94A3B8, 52),
    RARE(0xFF22D3EE, 30),
    EPIC(0xFFA855F7, 13),
    LEGENDARY(0xFFF2C94C, 5),
}

@Immutable
data class GearItemDef(
    val id: String,
    val slot: GearSlot,
    val rarity: GearRarity,
    val nameTr: String,
    val nameEn: String,
    val descTr: String,
    val descEn: String,
    val shortCode: String,
    val bonusDamage: Float = 0f,
    val bonusMaxHp: Float = 0f,
    val bonusMoveSpeed: Float = 0f,
    val bonusAttackSpeedPct: Float = 0f, // e.g. 0.10f = +10% attack speed (shorter cooldown)
    val bonusPickupRadius: Float = 0f,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn
    fun statSummary(language: AppLanguage): String {
        val parts = ArrayList<String>(3)
        if (bonusDamage > 0f) parts.add("+${bonusDamage.toInt()} ${if (language == AppLanguage.TR) "HASAR" else "DMG"}")
        if (bonusMaxHp > 0f) parts.add("+${bonusMaxHp.toInt()} ${if (language == AppLanguage.TR) "CAN" else "HP"}")
        if (bonusMoveSpeed > 0f) parts.add("+${bonusMoveSpeed.toInt()} ${if (language == AppLanguage.TR) "HIZ" else "SPD"}")
        if (bonusAttackSpeedPct > 0f) {
            val pct = (bonusAttackSpeedPct * 100f).toInt()
            parts.add("+$pct% ${if (language == AppLanguage.TR) "SAL.HIZI" else "ASPD"}")
        }
        if (bonusPickupRadius > 0f) parts.add("+${bonusPickupRadius.toInt()} ${if (language == AppLanguage.TR) "ÇEKİM" else "PULL"}")
        return parts.joinToString(" • ")
    }

    /**
     * Weighted combat power score used to detect strictly better gear upgrades
     * for inventory badges and in-run auto-equip comparisons.
     */
    fun powerScore(): Int =
        (bonusDamage * 4f +
            bonusMaxHp * 0.9f +
            bonusMoveSpeed * 1.1f +
            bonusAttackSpeedPct * 240f +
            bonusPickupRadius * 0.55f).toInt()

    fun isUpgradeOver(equipped: GearItemDef?): Boolean =
        equipped == null || (equipped.id != id && powerScore() > equipped.powerScore())
}

@Immutable
data class EquippedGear(
    val weaponId: String? = GearCatalog.STARTER_WEAPON_ID,
    val armorId: String? = null,
    val talismanId: String? = null,
) {
    fun idFor(slot: GearSlot): String? = when (slot) {
        GearSlot.WEAPON -> weaponId
        GearSlot.ARMOR -> armorId
        GearSlot.TALISMAN -> talismanId
    }

    fun withItem(item: GearItemDef): EquippedGear = when (item.slot) {
        GearSlot.WEAPON -> copy(weaponId = item.id)
        GearSlot.ARMOR -> copy(armorId = item.id)
        GearSlot.TALISMAN -> copy(talismanId = item.id)
    }

    fun withoutSlot(slot: GearSlot): EquippedGear = when (slot) {
        GearSlot.WEAPON -> copy(weaponId = null)
        GearSlot.ARMOR -> copy(armorId = null)
        GearSlot.TALISMAN -> copy(talismanId = null)
    }

    fun isEquipped(itemId: String): Boolean =
        weaponId == itemId || armorId == itemId || talismanId == itemId

    fun computeBonuses(): GearBonuses {
        var dmg = 0f
        var hp = 0f
        var spd = 0f
        var aspd = 0f
        var pull = 0f
        listOfNotNull(weaponId, armorId, talismanId).forEach { id ->
            val item = GearCatalog.findById(id) ?: return@forEach
            dmg += item.bonusDamage
            hp += item.bonusMaxHp
            spd += item.bonusMoveSpeed
            aspd += item.bonusAttackSpeedPct
            pull += item.bonusPickupRadius
        }
        return GearBonuses(
            bonusDamage = dmg,
            bonusMaxHp = hp,
            bonusMoveSpeed = spd,
            bonusAttackSpeedPct = aspd.coerceAtMost(0.45f),
            bonusPickupRadius = pull,
        )
    }

    fun hasUpgradeForSlot(slot: GearSlot, ownedItemIds: Set<String>): Boolean {
        val current = GearCatalog.findById(idFor(slot))
        val currentScore = current?.powerScore() ?: 0
        return GearCatalog.items.any { item ->
            item.slot == slot &&
                ownedItemIds.contains(item.id) &&
                item.id != current?.id &&
                item.powerScore() > currentScore
        }
    }

    fun hasAnyUpgrade(ownedItemIds: Set<String>): Boolean =
        GearSlot.entries.any { hasUpgradeForSlot(it, ownedItemIds) }
}

@Immutable
data class StageDef(
    val stageNumber: Int,
    val nameTr: String,
    val nameEn: String,
    val bossNameTr: String,
    val bossNameEn: String,
    val bossType: EnemyType,
    val killTarget: Int,
    val bossHpMultiplier: Float,
    val tileDarkHex: Long,
    val tileAltHex: Long,
    val tileAccentHex: Long,
    val tileGroutHex: Long,
    val wallHex: Long,
    val wallTopHex: Long,
    val runeAccentHex: Long,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayBossName(language: AppLanguage): String = if (language == AppLanguage.TR) bossNameTr else bossNameEn
}

object StageCatalog {
    fun forStage(stageNumber: Int): StageDef {
        val safeStage = stageNumber.coerceAtLeast(1)
        val region = RegionCatalog.forStage(safeStage)
        val loop = (safeStage - 1) / RegionCatalog.regions.size
        return StageDef(
            stageNumber = safeStage,
            nameTr = region.nameTr,
            nameEn = region.nameEn,
            bossNameTr = region.bossNameTr,
            bossNameEn = region.bossNameEn,
            bossType = region.bossType,
            killTarget = if (loop == 0) region.killTarget else 52 + loop * 16,
            bossHpMultiplier = region.bossHpMultiplier + loop * 3.0f,
            tileDarkHex = region.palette.tileDarkHex,
            tileAltHex = region.palette.tileAltHex,
            tileAccentHex = region.palette.tileAccentHex,
            tileGroutHex = region.palette.tileGroutHex,
            wallHex = region.palette.wallHex,
            wallTopHex = region.palette.wallTopHex,
            runeAccentHex = region.palette.runeAccentHex,
        )
    }
}

data class GearBonuses(
    val bonusDamage: Float = 0f,
    val bonusMaxHp: Float = 0f,
    val bonusMoveSpeed: Float = 0f,
    val bonusAttackSpeedPct: Float = 0f,
    val bonusPickupRadius: Float = 0f,
) {
    val isEmpty: Boolean
        get() = bonusDamage == 0f && bonusMaxHp == 0f && bonusMoveSpeed == 0f &&
            bonusAttackSpeedPct == 0f && bonusPickupRadius == 0f
}

@Immutable
data class BestiaryStats(
    val karaburaKills: Int = 0,
    val alkarisiKills: Int = 0,
    val gulyabaniKills: Int = 0,
    val eliteKills: Int = 0,
    val rootStalkerKills: Int = 0,
    val frostHoundKills: Int = 0,
    val steppeRaiderKills: Int = 0,
    val shadowWraithKills: Int = 0,
    val ashStalkerKills: Int = 0,
    val magmaBruteKills: Int = 0,
    val emberWraithKills: Int = 0,
    val mireLurkerKills: Int = 0,
    val bogStalkerKills: Int = 0,
    val plagueWraithKills: Int = 0,
    val stormSentinelKills: Int = 0,
    val skyRaiderKills: Int = 0,
    val thunderSpiritKills: Int = 0,
    val abyssGuardKills: Int = 0,
    val soulDevourerKills: Int = 0,
    val erliksChosenKills: Int = 0,
) {
    val totalKills: Int
        get() = karaburaKills + alkarisiKills + gulyabaniKills +
            rootStalkerKills + frostHoundKills + steppeRaiderKills + shadowWraithKills +
            ashStalkerKills + magmaBruteKills + emberWraithKills +
            mireLurkerKills + bogStalkerKills + plagueWraithKills +
            stormSentinelKills + skyRaiderKills + thunderSpiritKills +
            abyssGuardKills + soulDevourerKills + erliksChosenKills

    fun countFor(type: EnemyType): Int = when (type) {
        EnemyType.KARABURA -> karaburaKills
        EnemyType.ALKARISI -> alkarisiKills
        EnemyType.GULYABANI -> gulyabaniKills
        EnemyType.ROOT_STALKER -> rootStalkerKills
        EnemyType.FROST_HOUND -> frostHoundKills
        EnemyType.STEPPE_RAIDER -> steppeRaiderKills
        EnemyType.SHADOW_WRAITH -> shadowWraithKills
        EnemyType.ASH_STALKER -> ashStalkerKills
        EnemyType.MAGMA_BRUTE -> magmaBruteKills
        EnemyType.EMBER_WRAITH -> emberWraithKills
        EnemyType.MIRE_LURKER -> mireLurkerKills
        EnemyType.BOG_STALKER -> bogStalkerKills
        EnemyType.PLAGUE_WRAITH -> plagueWraithKills
        EnemyType.STORM_SENTINEL -> stormSentinelKills
        EnemyType.SKY_RAIDER -> skyRaiderKills
        EnemyType.THUNDER_SPIRIT -> thunderSpiritKills
        EnemyType.ABYSS_GUARD -> abyssGuardKills
        EnemyType.SOUL_DEVOURER -> soulDevourerKills
        EnemyType.ERLIKS_CHOSEN -> erliksChosenKills
    }

    operator fun plus(other: BestiaryStats): BestiaryStats = BestiaryStats(
        karaburaKills = karaburaKills + other.karaburaKills,
        alkarisiKills = alkarisiKills + other.alkarisiKills,
        gulyabaniKills = gulyabaniKills + other.gulyabaniKills,
        eliteKills = eliteKills + other.eliteKills,
        rootStalkerKills = rootStalkerKills + other.rootStalkerKills,
        frostHoundKills = frostHoundKills + other.frostHoundKills,
        steppeRaiderKills = steppeRaiderKills + other.steppeRaiderKills,
        shadowWraithKills = shadowWraithKills + other.shadowWraithKills,
        ashStalkerKills = ashStalkerKills + other.ashStalkerKills,
        magmaBruteKills = magmaBruteKills + other.magmaBruteKills,
        emberWraithKills = emberWraithKills + other.emberWraithKills,
        mireLurkerKills = mireLurkerKills + other.mireLurkerKills,
        bogStalkerKills = bogStalkerKills + other.bogStalkerKills,
        plagueWraithKills = plagueWraithKills + other.plagueWraithKills,
        stormSentinelKills = stormSentinelKills + other.stormSentinelKills,
        skyRaiderKills = skyRaiderKills + other.skyRaiderKills,
        thunderSpiritKills = thunderSpiritKills + other.thunderSpiritKills,
        abyssGuardKills = abyssGuardKills + other.abyssGuardKills,
        soulDevourerKills = soulDevourerKills + other.soulDevourerKills,
        erliksChosenKills = erliksChosenKills + other.erliksChosenKills,
    )

    fun deltaSince(previous: BestiaryStats): BestiaryStats = BestiaryStats(
        karaburaKills = (karaburaKills - previous.karaburaKills).coerceAtLeast(0),
        alkarisiKills = (alkarisiKills - previous.alkarisiKills).coerceAtLeast(0),
        gulyabaniKills = (gulyabaniKills - previous.gulyabaniKills).coerceAtLeast(0),
        eliteKills = (eliteKills - previous.eliteKills).coerceAtLeast(0),
        rootStalkerKills = (rootStalkerKills - previous.rootStalkerKills).coerceAtLeast(0),
        frostHoundKills = (frostHoundKills - previous.frostHoundKills).coerceAtLeast(0),
        steppeRaiderKills = (steppeRaiderKills - previous.steppeRaiderKills).coerceAtLeast(0),
        shadowWraithKills = (shadowWraithKills - previous.shadowWraithKills).coerceAtLeast(0),
        ashStalkerKills = (ashStalkerKills - previous.ashStalkerKills).coerceAtLeast(0),
        magmaBruteKills = (magmaBruteKills - previous.magmaBruteKills).coerceAtLeast(0),
        emberWraithKills = (emberWraithKills - previous.emberWraithKills).coerceAtLeast(0),
        mireLurkerKills = (mireLurkerKills - previous.mireLurkerKills).coerceAtLeast(0),
        bogStalkerKills = (bogStalkerKills - previous.bogStalkerKills).coerceAtLeast(0),
        plagueWraithKills = (plagueWraithKills - previous.plagueWraithKills).coerceAtLeast(0),
        stormSentinelKills = (stormSentinelKills - previous.stormSentinelKills).coerceAtLeast(0),
        skyRaiderKills = (skyRaiderKills - previous.skyRaiderKills).coerceAtLeast(0),
        thunderSpiritKills = (thunderSpiritKills - previous.thunderSpiritKills).coerceAtLeast(0),
        abyssGuardKills = (abyssGuardKills - previous.abyssGuardKills).coerceAtLeast(0),
        soulDevourerKills = (soulDevourerKills - previous.soulDevourerKills).coerceAtLeast(0),
        erliksChosenKills = (erliksChosenKills - previous.erliksChosenKills).coerceAtLeast(0),
    )
}

/**
 * Handcrafted catalog of 12 ancient Turkic equippable items across 3 slots × 4 rarities.
 */
object GearCatalog {
    const val STARTER_WEAPON_ID = "wpn_bakir_hancer"
    const val STARTER_ARMOR_ID = "arm_bozkir_yelek"

    val defaultOwnedIds: Set<String> = setOf(STARTER_WEAPON_ID, STARTER_ARMOR_ID)

    val items: List<GearItemDef> = listOf(
        // WEAPONS (4)
        GearItemDef(
            id = STARTER_WEAPON_ID,
            slot = GearSlot.WEAPON,
            rarity = GearRarity.COMMON,
            nameTr = "Bakır Hançer",
            nameEn = "Copper Dagger",
            descTr = "Ergenekon ocağından çıkma ilk alp bıçağı.",
            descEn = "An initiate's first blade forged in Ergenekon.",
            shortCode = "BH",
            bonusDamage = 4f,
        ),
        GearItemDef(
            id = "wpn_gok_kilic",
            slot = GearSlot.WEAPON,
            rarity = GearRarity.RARE,
            nameTr = "Gök Demir Kılıç",
            nameEn = "Sky-Iron Blade",
            descTr = "Turkuaz rünlerle işlenmiş keskin bozkır kılıcı.",
            descEn = "Steppe sabre etched with glowing turquoise runes.",
            shortCode = "GD",
            bonusDamage = 9f,
            bonusAttackSpeedPct = 0.06f,
        ),
        GearItemDef(
            id = "wpn_bozkurt_yatagan",
            slot = GearSlot.WEAPON,
            rarity = GearRarity.EPIC,
            nameTr = "Bozkurt Yatağanı",
            nameEn = "Grey Wolf Yatagan",
            descTr = "Kurt uluması gibi hızla kesen kadim savaş kılıcı.",
            descEn = "Ancestral war blade that strikes with lupine speed.",
            shortCode = "BY",
            bonusDamage = 15f,
            bonusAttackSpeedPct = 0.12f,
        ),
        GearItemDef(
            id = "wpn_tengri_mizragi",
            slot = GearSlot.WEAPON,
            rarity = GearRarity.LEGENDARY,
            nameTr = "Tengri'nin Yalını",
            nameEn = "Edge of Tengri",
            descTr = "Gökyüzü yıldırımından dövülmüş efsanevi silah.",
            descEn = "Mythic weapon hammered from fallen sky lightning.",
            shortCode = "TY",
            bonusDamage = 24f,
            bonusAttackSpeedPct = 0.18f,
        ),

        // ARMORS (4)
        GearItemDef(
            id = STARTER_ARMOR_ID,
            slot = GearSlot.ARMOR,
            rarity = GearRarity.COMMON,
            nameTr = "Bozkır Deri Yelek",
            nameEn = "Steppe Leather Vest",
            descTr = "Hafif ve sağlam geleneksel avcı zırhı.",
            descEn = "Light and rugged hide armor of steppe hunters.",
            shortCode = "BD",
            bonusMaxHp = 15f,
        ),
        GearItemDef(
            id = "arm_tunc_zirh",
            slot = GearSlot.ARMOR,
            rarity = GearRarity.RARE,
            nameTr = "Tunç Göğüslük",
            nameEn = "Bronze Cuirass",
            descTr = "Kara pençelere karşı dayanıklı döküm zırh.",
            descEn = "Cast bronze chestplate built against shadow claws.",
            shortCode = "TG",
            bonusMaxHp = 32f,
            bonusMoveSpeed = 6f,
        ),
        GearItemDef(
            id = "arm_gokturk_kalkan",
            slot = GearSlot.ARMOR,
            rarity = GearRarity.EPIC,
            nameTr = "Göktürk Pul Zırh",
            nameEn = "Göktürk Scale Mail",
            descTr = "Mavi çelik pullarıyla darbeleri sönümler.",
            descEn = "Overlapping blue-steel scales deflect heavy blows.",
            shortCode = "GP",
            bonusMaxHp = 55f,
            bonusMoveSpeed = 12f,
        ),
        GearItemDef(
            id = "arm_ergenekon_kagan",
            slot = GearSlot.ARMOR,
            rarity = GearRarity.LEGENDARY,
            nameTr = "Kağan'ın Çeliği",
            nameEn = "Khagan's Plate",
            descTr = "Altın tamgalı efsanevi Ergenekon muhafız zırhı.",
            descEn = "Gold-inlaid legendary armor of the valley wardens.",
            shortCode = "KC",
            bonusMaxHp = 85f,
            bonusMoveSpeed = 18f,
        ),

        // TALISMANS (4)
        GearItemDef(
            id = "tal_tas_boncuk",
            slot = GearSlot.TALISMAN,
            rarity = GearRarity.COMMON,
            nameTr = "Nazar Taşı",
            nameEn = "Ward Stone",
            descTr = "Kristalleri yaklaştıran sade mavi muska.",
            descEn = "Simple azure charm that pulls nearby shards closer.",
            shortCode = "NT",
            bonusPickupRadius = 18f,
        ),
        GearItemDef(
            id = "tal_kartal_pence",
            slot = GearSlot.TALISMAN,
            rarity = GearRarity.RARE,
            nameTr = "Kartal Pençesi",
            nameEn = "Eagle Talon",
            descTr = "Hızlı koşu ve keskin saldırı gücü verir.",
            descEn = "Grants swift footing and keener battle focus.",
            shortCode = "KP",
            bonusMoveSpeed = 16f,
            bonusPickupRadius = 28f,
        ),
        GearItemDef(
            id = "tal_samani_muska",
            slot = GearSlot.TALISMAN,
            rarity = GearRarity.EPIC,
            nameTr = "Şaman Muskası",
            nameEn = "Shaman Amulet",
            descTr = "Ataların ruhlarıyla hız ve çekim gücü taşır.",
            descEn = "Carries ancestral spirits for haste and pull reach.",
            shortCode = "SM",
            bonusDamage = 6f,
            bonusAttackSpeedPct = 0.09f,
            bonusPickupRadius = 40f,
        ),
        GearItemDef(
            id = "tal_altin_tamga",
            slot = GearSlot.TALISMAN,
            rarity = GearRarity.LEGENDARY,
            nameTr = "Altın Tamga Mührü",
            nameEn = "Golden Tamga Seal",
            descTr = "Ergenekon soyunun en kutsal kadim tılsımı.",
            descEn = "Most sacred relic seal of the Ergenekon lineage.",
            shortCode = "AT",
            bonusDamage = 12f,
            bonusMaxHp = 30f,
            bonusMoveSpeed = 18f,
            bonusPickupRadius = 56f,
        ),
        // Phase 9: Region 5-8 First-Clear Regional Rewards
        GearItemDef(
            id = "wpn_kul_ejder_kilici",
            slot = GearSlot.WEAPON,
            rarity = GearRarity.LEGENDARY,
            nameTr = "Kor Ejder Kılıcı",
            nameEn = "Cinder Wyrm Blade",
            descTr = "Kül Dağları'nın lav ocağında dövülmüş kor çelik yatağan.",
            descEn = "Magma-forged sabre tempered in the Ashen Mountains.",
            shortCode = "KE",
            bonusDamage = 17f,
            bonusAttackSpeedPct = 0.12f,
        ),
        GearItemDef(
            id = "tal_bataklik_muska",
            slot = GearSlot.TALISMAN,
            rarity = GearRarity.EPIC,
            nameTr = "Bataklık Muskası",
            nameEn = "Mire Ward Amulet",
            descTr = "Unutulmuş Bataklık sislerinden koruyan kadim zümrüt tılsım.",
            descEn = "Emerald charm shielding against forgotten swamp miasma.",
            shortCode = "BM",
            bonusMaxHp = 45f,
            bonusMoveSpeed = 22f,
            bonusPickupRadius = 55f,
        ),
        GearItemDef(
            id = "arm_gok_zirhi",
            slot = GearSlot.ARMOR,
            rarity = GearRarity.LEGENDARY,
            nameTr = "Fırtına Zırhı",
            nameEn = "Stormforged Aegis",
            descTr = "Göklerin Tahtı'ndan inme yıldırım rünlü göğüslük.",
            descEn = "Thunder-etched breastplate forged atop the Throne of the Skies.",
            shortCode = "FZ",
            bonusDamage = 6f,
            bonusMaxHp = 95f,
            bonusMoveSpeed = 24f,
        ),
        GearItemDef(
            id = "tal_erlik_tac_muhru",
            slot = GearSlot.TALISMAN,
            rarity = GearRarity.LEGENDARY,
            nameTr = "Erlik Taç Mührü",
            nameEn = "Crown Seal of Erlik",
            descTr = "Yeraltı efendisinin tahtından alınan nihai egemenlik mührü.",
            descEn = "Final sovereign seal claimed from the Throne of Erlik.",
            shortCode = "EM",
            bonusDamage = 14f,
            bonusMaxHp = 60f,
            bonusAttackSpeedPct = 0.12f,
            bonusPickupRadius = 60f,
        ),
    )

    private val byId = items.associateBy { it.id }

    fun findById(id: String?): GearItemDef? = id?.let { byId[it] }

    /**
     * Rolls an end-of-stage / wave-clear item drop scaled by wave reached.
     * Higher waves improve rarity odds and prefer unowned items when available.
     */
    fun rollDrop(waveReached: Int, ownedIds: Set<String>, random: Random): GearItemDef {
        val safeWave = waveReached.coerceAtLeast(1)
        val roll = random.nextInt(100)
        val bonusLuck = ((safeWave - 1) * 5).coerceAtMost(35)
        val targetRarity = when {
            roll + bonusLuck >= 96 -> GearRarity.LEGENDARY
            roll + bonusLuck >= 80 -> GearRarity.EPIC
            roll + bonusLuck >= 48 -> GearRarity.RARE
            else -> GearRarity.COMMON
        }

        val matchingRarity = items.filter { it.rarity == targetRarity }
        val unownedSameRarity = matchingRarity.filterNot { ownedIds.contains(it.id) }
        val pool = when {
            unownedSameRarity.isNotEmpty() -> unownedSameRarity
            items.any { !ownedIds.contains(it.id) } -> items.filterNot { ownedIds.contains(it.id) }
            matchingRarity.isNotEmpty() -> matchingRarity
            else -> items
        }
        return pool[random.nextInt(pool.size)]
    }
}
