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
    private val baseStages = listOf(
        StageDef(
            stageNumber = 1,
            nameTr = "Ergenekon Vadisi",
            nameEn = "Ergenekon Valley",
            bossNameTr = "DEMİR KURT",
            bossNameEn = "IRON WOLF",
            bossType = EnemyType.KARABURA,
            killTarget = 25,
            bossHpMultiplier = 9.0f,
            tileDarkHex = 0xFF0B1626,
            tileAltHex = 0xFF0E1C30,
            tileAccentHex = 0xFF102238,
            tileGroutHex = 0xFF07101C,
            wallHex = 0xFF132236,
            wallTopHex = 0xFF1C324E,
            runeAccentHex = 0xFF22D3EE,
        ),
        StageDef(
            stageNumber = 2,
            nameTr = "Gök Dağı Geçidi",
            nameEn = "Sky Mountain Pass",
            bossNameTr = "BUZUL CADISI",
            bossNameEn = "GLACIER WRAITH",
            bossType = EnemyType.ALKARISI,
            killTarget = 35,
            bossHpMultiplier = 10.5f,
            tileDarkHex = 0xFF111C2D,
            tileAltHex = 0xFF16253A,
            tileAccentHex = 0xFF1D314A,
            tileGroutHex = 0xFF0A1220,
            wallHex = 0xFF1D2F47,
            wallTopHex = 0xFF2C4563,
            runeAccentHex = 0xFF7DD3FC,
        ),
        StageDef(
            stageNumber = 3,
            nameTr = "Kızıl Demir Ocağı",
            nameEn = "Crimson Forge",
            bossNameTr = "KIZIL GULYABANİ",
            bossNameEn = "CRIMSON COLOSSUS",
            bossType = EnemyType.GULYABANI,
            killTarget = 45,
            bossHpMultiplier = 8.0f,
            tileDarkHex = 0xFF1E1112,
            tileAltHex = 0xFF271516,
            tileAccentHex = 0xFF331B18,
            tileGroutHex = 0xFF12090A,
            wallHex = 0xFF2E1818,
            wallTopHex = 0xFF472522,
            runeAccentHex = 0xFFF97316,
        ),
        StageDef(
            stageNumber = 4,
            nameTr = "Erlik'in Dehlizi",
            nameEn = "Erlik's Abyss",
            bossNameTr = "ERLİK GÖLGESİ",
            bossNameEn = "SHADE OF ERLIK",
            bossType = EnemyType.GULYABANI,
            killTarget = 60,
            bossHpMultiplier = 11.5f,
            tileDarkHex = 0xFF150E24,
            tileAltHex = 0xFF1C1330,
            tileAccentHex = 0xFF261942,
            tileGroutHex = 0xFF0D0818,
            wallHex = 0xFF22163A,
            wallTopHex = 0xFF342257,
            runeAccentHex = 0xFFC084FC,
        ),
    )

    fun forStage(stageNumber: Int): StageDef {
        val safeStage = stageNumber.coerceAtLeast(1)
        if (safeStage <= baseStages.size) return baseStages[safeStage - 1]
        val template = baseStages[(safeStage - 1) % baseStages.size]
        val loop = (safeStage - 1) / baseStages.size
        return template.copy(
            stageNumber = safeStage,
            killTarget = 60 + loop * 18,
            bossHpMultiplier = template.bossHpMultiplier + loop * 3.0f,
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
) {
    val totalKills: Int get() = karaburaKills + alkarisiKills + gulyabaniKills

    fun countFor(type: EnemyType): Int = when (type) {
        EnemyType.KARABURA -> karaburaKills
        EnemyType.ALKARISI -> alkarisiKills
        EnemyType.GULYABANI -> gulyabaniKills
    }

    operator fun plus(other: BestiaryStats): BestiaryStats = BestiaryStats(
        karaburaKills = karaburaKills + other.karaburaKills,
        alkarisiKills = alkarisiKills + other.alkarisiKills,
        gulyabaniKills = gulyabaniKills + other.gulyabaniKills,
        eliteKills = eliteKills + other.eliteKills,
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
