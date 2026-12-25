package com.example.ergenekon.engine.weapons

import com.example.ergenekon.model.PassiveBadgeSnapshot

/**
 * Tracks Alp's 5 passive items (each up to level 5) and computes balanced
 * stat multipliers consumed by WeaponManager.
 */
class PassiveInventory {

    private val levels: IntArray = IntArray(PassiveItemId.entries.size)

    fun reset() {
        for (i in levels.indices) {
            levels[i] = 0
        }
    }

    fun getLevel(id: PassiveItemId): Int = levels[id.ordinal]

    fun canUpgrade(id: PassiveItemId): Boolean {
        return getLevel(id) < WeaponCatalog.getPassive(id).maxLevel
    }

    fun upgrade(id: PassiveItemId): Boolean {
        val def = WeaponCatalog.getPassive(id)
        val idx = id.ordinal
        if (levels[idx] >= def.maxLevel) return false
        levels[idx]++
        return true
    }

    fun setLevelForTest(id: PassiveItemId, level: Int) {
        val max = WeaponCatalog.getPassive(id).maxLevel
        levels[id.ordinal] = level.coerceIn(0, max)
    }

    // --- Balanced multipliers for each passive item ---

    /** GÖK TAŞI: +14% Gök Kılıcı damage per level */
    fun skyBladeDamageMult(): Float = 1f + getLevel(PassiveItemId.GOK_TASI) * 0.14f

    /** KARTAL TÜYÜ: +10% projectile speed per level */
    fun projectileSpeedMult(): Float = 1f + getLevel(PassiveItemId.KARTAL_TUYU) * 0.10f

    /** KARTAL TÜYÜ: -8% cooldown per level (faster attack frequency, capped) */
    fun attackCooldownMult(): Float = (1f - getLevel(PassiveItemId.KARTAL_TUYU) * 0.08f).coerceAtLeast(0.55f)

    /** YILDIRIM MÜHRÜ: +12% lightning damage per level */
    fun lightningDamageMult(): Float = 1f + getLevel(PassiveItemId.YILDIRIM_MUHRU) * 0.12f

    /** YILDIRIM MÜHRÜ: +14% lightning chain jump range per level */
    fun lightningRangeMult(): Float = 1f + getLevel(PassiveItemId.YILDIRIM_MUHRU) * 0.14f

    /** RUH MUSKASI: +16% spectral effect damage per level */
    fun spectralDamageMult(): Float = 1f + getLevel(PassiveItemId.RUH_MUSKASI) * 0.16f

    /** RUH MUSKASI: +16% spectral effect duration per level */
    fun spectralDurationMult(): Float = 1f + getLevel(PassiveItemId.RUH_MUSKASI) * 0.16f

    /** DEMİR BİLEZİK: +12% heavy weapon damage per level */
    fun heavyDamageMult(): Float = 1f + getLevel(PassiveItemId.DEMIR_BILEZIK) * 0.12f

    /** DEMİR BİLEZİK: +12% heavy weapon AoE radius per level */
    fun heavyAreaMult(): Float = 1f + getLevel(PassiveItemId.DEMIR_BILEZIK) * 0.12f

    fun buildBadges(): List<PassiveBadgeSnapshot> {
        val list = ArrayList<PassiveBadgeSnapshot>(PassiveItemId.entries.size)
        for (def in WeaponCatalog.passives) {
            val lvl = getLevel(def.id)
            if (lvl > 0) {
                list.add(
                    PassiveBadgeSnapshot(
                        id = def.id.name,
                        displayName = def.displayName,
                        shortCode = when (def.id) {
                            PassiveItemId.GOK_TASI -> "GT"
                            PassiveItemId.KARTAL_TUYU -> "KT"
                            PassiveItemId.YILDIRIM_MUHRU -> "YM"
                            PassiveItemId.RUH_MUSKASI -> "RM"
                            PassiveItemId.DEMIR_BILEZIK -> "DB"
                        },
                        level = lvl,
                        maxLevel = def.maxLevel,
                        accentHex = def.accentHex,
                    )
                )
            }
        }
        return list
    }
}
