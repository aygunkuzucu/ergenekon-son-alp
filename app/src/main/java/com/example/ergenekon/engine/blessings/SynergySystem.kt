package com.example.ergenekon.engine.blessings

import androidx.compose.runtime.Immutable
import com.example.ergenekon.engine.weapons.PassiveItemId
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.engine.weapons.WeaponManager
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.GearRarity

enum class SynergyId(val accentHex: Long) {
    SKY_TEMPEST(0xFF60A5FA),
    TENGRIS_DECREE(0xFFF2C94C),
    SCORCHED_HUNT(0xFFEF4444),
    SHACKLED_BLOOD(0xFFC084FC),
    IRON_BASTION(0xFF7DD3FC),
    NOMAD_BLADE(0xFF22D3EE),
}

@Immutable
data class SynergySnapshot(
    val id: SynergyId,
    val nameEn: String,
    val nameTr: String,
    val bonusEn: String,
    val bonusTr: String,
    val accentHex: Long,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayBonus(language: AppLanguage): String = if (language == AppLanguage.TR) bonusTr else bonusEn
}

/**
 * Evaluates real, engine-applied synergies between owned/evolved weapons, passives,
 * Ancient Blessings, and equipped gear. Zero fake bonuses.
 */
object SynergySystem {

    private val snapshots: Map<SynergyId, SynergySnapshot> = mapOf(
        SynergyId.SKY_TEMPEST to SynergySnapshot(
            id = SynergyId.SKY_TEMPEST,
            nameEn = "Sky Tempest",
            nameTr = "Gök Fırtınası",
            bonusEn = "+15% Chain DMG & Range",
            bonusTr = "+%15 Zincir Hasar & Menzil",
            accentHex = 0xFF60A5FA,
        ),
        SynergyId.TENGRIS_DECREE to SynergySnapshot(
            id = SynergyId.TENGRIS_DECREE,
            nameEn = "Tengri's Decree",
            nameTr = "Tengri'nin Fermanı",
            bonusEn = "+12% All DMG",
            bonusTr = "+%12 Tüm Hasar",
            accentHex = 0xFFF2C94C,
        ),
        SynergyId.SCORCHED_HUNT to SynergySnapshot(
            id = SynergyId.SCORCHED_HUNT,
            nameEn = "Scorched Hunt",
            nameTr = "Kavurucu Av",
            bonusEn = "+8% Crit & +12% Wounded",
            bonusTr = "+%8 Kritik & +%12 Yaralıya",
            accentHex = 0xFFEF4444,
        ),
        SynergyId.SHACKLED_BLOOD to SynergySnapshot(
            id = SynergyId.SHACKLED_BLOOD,
            nameEn = "Shackled Blood",
            nameTr = "Prangalı Kan",
            bonusEn = "+14% vs Slowed Foes",
            bonusTr = "Yavaşlamışa +%14 Hasar",
            accentHex = 0xFFC084FC,
        ),
        SynergyId.IRON_BASTION to SynergySnapshot(
            id = SynergyId.IRON_BASTION,
            nameEn = "Iron Bastion",
            nameTr = "Demir Burç",
            bonusEn = "+12 Shield & -10% Recharge",
            bonusTr = "+12 Kalkan & -%10 Dolum",
            accentHex = 0xFF7DD3FC,
        ),
        SynergyId.NOMAD_BLADE to SynergySnapshot(
            id = SynergyId.NOMAD_BLADE,
            nameEn = "Nomad Blade",
            nameTr = "Göçebe Kılıcı",
            bonusEn = "-8% Cooldown & +6% SPD",
            bonusTr = "-%8 Bekleme & +%6 Hız",
            accentHex = 0xFF22D3EE,
        ),
    )

    fun snapshot(id: SynergyId): SynergySnapshot = snapshots.getValue(id)

    /**
     * Populates [flagsOut] and [activeIdsOut] in-place without allocating lists.
     */
    fun evaluate(
        blessings: BlessingSystem,
        weaponManager: WeaponManager?,
        equippedGear: EquippedGear,
        flagsOut: BooleanArray,
        activeIdsOut: MutableList<SynergyId>,
    ) {
        for (i in flagsOut.indices) flagsOut[i] = false
        activeIdsOut.clear()

        val lightningSlot = weaponManager?.getWeaponSlot(WeaponId.SIMSEK_MIZRAGI)
        val skyBladeSlot = weaponManager?.getWeaponSlot(WeaponId.GOK_KILICI)
        val fireArrowSlot = weaponManager?.getWeaponSlot(WeaponId.ATES_OKU)
        val soulChainSlot = weaponManager?.getWeaponSlot(WeaponId.RUH_ZINCIRI)
        val passives = weaponManager?.passives

        val equippedArmor = equippedGear.armorId?.let { GearCatalog.findById(it) }
        val equippedWeapon = equippedGear.weaponId?.let { GearCatalog.findById(it) }

        if (lightningSlot != null &&
            blessings.getRank(BlessingId.STORM_SOUL) > 0 &&
            (passives?.getLevel(PassiveItemId.YILDIRIM_MUHRU) ?: 0) > 0
        ) {
            mark(SynergyId.SKY_TEMPEST, flagsOut, activeIdsOut)
        }

        if (skyBladeSlot != null &&
            skyBladeSlot.isEvolved &&
            blessings.getRank(BlessingId.TENGRIS_WRATH) > 0
        ) {
            mark(SynergyId.TENGRIS_DECREE, flagsOut, activeIdsOut)
        }

        if (fireArrowSlot != null &&
            fireArrowSlot.isEvolved &&
            blessings.getRank(BlessingId.EAGLES_EYE) > 0
        ) {
            mark(SynergyId.SCORCHED_HUNT, flagsOut, activeIdsOut)
        }

        if (soulChainSlot != null &&
            blessings.getRank(BlessingId.BLOOD_EDGE) > 0 &&
            (passives?.getLevel(PassiveItemId.RUH_MUSKASI) ?: 0) > 0
        ) {
            mark(SynergyId.SHACKLED_BLOOD, flagsOut, activeIdsOut)
        }

        if (equippedArmor != null &&
            blessings.getRank(BlessingId.IRON_WILL) > 0 &&
            blessings.getRank(BlessingId.SPIRIT_SHIELD) > 0
        ) {
            mark(SynergyId.IRON_BASTION, flagsOut, activeIdsOut)
        }

        if (equippedWeapon != null &&
            equippedWeapon.rarity.ordinal >= GearRarity.RARE.ordinal &&
            blessings.getRank(BlessingId.SWIFT_WIND) > 0 &&
            (passives?.getLevel(PassiveItemId.KARTAL_TUYU) ?: 0) > 0
        ) {
            mark(SynergyId.NOMAD_BLADE, flagsOut, activeIdsOut)
        }
    }

    /**
     * Checks if selecting [blessingId] would activate (or further strengthen) a real synergy
     * based on the player's currently owned weapons, passives, blessings, and gear.
     */
    fun findPotentialSynergy(
        blessingId: BlessingId,
        blessings: BlessingSystem,
        weaponManager: WeaponManager?,
        equippedGear: EquippedGear,
    ): SynergyId? {
        val passives = weaponManager?.passives
        val equippedArmor = equippedGear.armorId?.let { GearCatalog.findById(it) }
        val equippedWeapon = equippedGear.weaponId?.let { GearCatalog.findById(it) }

        return when (blessingId) {
            BlessingId.STORM_SOUL -> {
                if (weaponManager?.getWeaponSlot(WeaponId.SIMSEK_MIZRAGI) != null &&
                    (passives?.getLevel(PassiveItemId.YILDIRIM_MUHRU) ?: 0) > 0
                ) SynergyId.SKY_TEMPEST else null
            }
            BlessingId.TENGRIS_WRATH -> {
                if (weaponManager?.getWeaponSlot(WeaponId.GOK_KILICI)?.isEvolved == true) {
                    SynergyId.TENGRIS_DECREE
                } else null
            }
            BlessingId.EAGLES_EYE -> {
                if (weaponManager?.getWeaponSlot(WeaponId.ATES_OKU)?.isEvolved == true) {
                    SynergyId.SCORCHED_HUNT
                } else null
            }
            BlessingId.BLOOD_EDGE -> {
                if (weaponManager?.getWeaponSlot(WeaponId.RUH_ZINCIRI) != null &&
                    (passives?.getLevel(PassiveItemId.RUH_MUSKASI) ?: 0) > 0
                ) SynergyId.SHACKLED_BLOOD else null
            }
            BlessingId.IRON_WILL -> {
                if (equippedArmor != null && blessings.getRank(BlessingId.SPIRIT_SHIELD) > 0) {
                    SynergyId.IRON_BASTION
                } else null
            }
            BlessingId.SPIRIT_SHIELD -> {
                if (equippedArmor != null && blessings.getRank(BlessingId.IRON_WILL) > 0) {
                    SynergyId.IRON_BASTION
                } else null
            }
            BlessingId.SWIFT_WIND -> {
                if (equippedWeapon != null &&
                    equippedWeapon.rarity.ordinal >= GearRarity.RARE.ordinal &&
                    (passives?.getLevel(PassiveItemId.KARTAL_TUYU) ?: 0) > 0
                ) SynergyId.NOMAD_BLADE else null
            }
            else -> null
        }
    }

    private fun mark(
        id: SynergyId,
        flagsOut: BooleanArray,
        activeIdsOut: MutableList<SynergyId>,
    ) {
        flagsOut[id.ordinal] = true
        activeIdsOut.add(id)
    }
}
