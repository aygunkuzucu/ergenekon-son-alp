package com.example.ergenekon.meta

import androidx.compose.runtime.Immutable
import com.example.ergenekon.model.AppLanguage

enum class RelicId(val accentHex: Long) {
    BOZKURT_TOTEM(0xFF22D3EE),
    TENGRIS_EYE(0xFFF2C94C),
    ERGENEKON_HAMMER(0xFFF97316),
    ETERNAL_FLAME(0xFF10B981),
    SKY_RUNE(0xFF60A5FA),
    SPIRIT_STONE(0xFF7DD3FC),
    IRON_WOLF_SIGIL(0xFF94A3B8),
    SHADOW_CROWN(0xFFA855F7);

    companion object {
        fun fromName(raw: String?): RelicId? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

@Immutable
data class RelicDefinition(
    val id: RelicId,
    val nameEn: String,
    val nameTr: String,
    val effectEn: String,
    val effectTr: String,
    val unlockHintEn: String,
    val unlockHintTr: String,
    val accentHex: Long,
    val globalDamagePct: Float = 0f,
    val evolvedDamagePct: Float = 0f,
    val lightningDamagePct: Float = 0f,
    val critChancePct: Float = 0f,
    val maxHpPct: Float = 0f,
    val moveSpeedPct: Float = 0f,
    val flatArmor: Float = 0f,
    val shieldEfficiencyPct: Float = 0f,
    val regenPerSec: Float = 0f,
    val xpBonusPct: Float = 0f,
    val goldBonusPct: Float = 0f,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayEffect(language: AppLanguage): String = if (language == AppLanguage.TR) effectTr else effectEn
    fun displayUnlockHint(language: AppLanguage): String = if (language == AppLanguage.TR) unlockHintTr else unlockHintEn
}

object RelicCatalog {
    val relics: List<RelicDefinition> = listOf(
        RelicDefinition(
            id = RelicId.BOZKURT_TOTEM,
            nameEn = "Bozkurt Totem",
            nameTr = "Bozkurt Totemi",
            effectEn = "+4% Move Speed & +4% All Damage",
            effectTr = "+%4 Hareket Hızı ve +%4 Tüm Hasar",
            unlockHintEn = "Defeat your first Boss",
            unlockHintTr = "İlk Boss'u yen",
            accentHex = 0xFF22D3EE,
            moveSpeedPct = 0.04f,
            globalDamagePct = 0.04f,
        ),
        RelicDefinition(
            id = RelicId.TENGRIS_EYE,
            nameEn = "Tengri's Eye",
            nameTr = "Tengri'nin Gözü",
            effectEn = "+2% Crit Chance & +6% XP Gain",
            effectTr = "+%2 Kritik Şansı ve +%6 XP",
            unlockHintEn = "Reach a 100 Kill Combo",
            unlockHintTr = "100 Kombo'ya ulaş",
            accentHex = 0xFFF2C94C,
            critChancePct = 0.02f,
            xpBonusPct = 0.06f,
        ),
        RelicDefinition(
            id = RelicId.ERGENEKON_HAMMER,
            nameEn = "Ergenekon Hammer",
            nameTr = "Ergenekon Çekici",
            effectEn = "+8% Evolved Weapon Damage",
            effectTr = "+%8 Evrimleşmiş Silah Hasarı",
            unlockHintEn = "Evolve any Legendary Weapon",
            unlockHintTr = "Herhangi bir efsanevi silahı evrimleştir",
            accentHex = 0xFFF97316,
            evolvedDamagePct = 0.08f,
        ),
        RelicDefinition(
            id = RelicId.ETERNAL_FLAME,
            nameEn = "Eternal Flame",
            nameTr = "Ebedi Alev",
            effectEn = "+0.35 HP/s Regeneration",
            effectTr = "+0.35 Can/sn Yenilenme",
            unlockHintEn = "Clear Dark Forest",
            unlockHintTr = "Kara Orman'ı temizle",
            accentHex = 0xFF10B981,
            regenPerSec = 0.35f,
        ),
        RelicDefinition(
            id = RelicId.SKY_RUNE,
            nameEn = "Sky Rune",
            nameTr = "Gök Rünü",
            effectEn = "+8% Lightning & Chain Damage",
            effectTr = "+%8 Yıldırım ve Zincir Hasarı",
            unlockHintEn = "Clear Frostbound Highlands",
            unlockHintTr = "Buzul Yaylası'nı temizle",
            accentHex = 0xFF60A5FA,
            lightningDamagePct = 0.08f,
        ),
        RelicDefinition(
            id = RelicId.SPIRIT_STONE,
            nameEn = "Spirit Stone",
            nameTr = "Ruh Taşı",
            effectEn = "+1 Flat Armor & +10% Shield Capacity",
            effectTr = "+1 Sabit Zırh ve +%10 Kalkan",
            unlockHintEn = "Clear Crimson Steppe",
            unlockHintTr = "Kızıl Bozkır'ı temizle",
            accentHex = 0xFF7DD3FC,
            flatArmor = 1f,
            shieldEfficiencyPct = 0.10f,
        ),
        RelicDefinition(
            id = RelicId.IRON_WOLF_SIGIL,
            nameEn = "Iron Wolf Sigil",
            nameTr = "Demir Kurt Mührü",
            effectEn = "+8% Max HP & +4% All Damage",
            effectTr = "+%8 Maks. Can ve +%4 Tüm Hasar",
            unlockHintEn = "Defeat 500 enemies total",
            unlockHintTr = "Toplam 500 düşman yen",
            accentHex = 0xFF94A3B8,
            maxHpPct = 0.08f,
            globalDamagePct = 0.04f,
        ),
        RelicDefinition(
            id = RelicId.SHADOW_CROWN,
            nameEn = "Shadow Crown",
            nameTr = "Gölge Tacı",
            effectEn = "+10% Gold Gain & +6% Evolved DMG",
            effectTr = "+%10 Altın ve +%6 Evrim Hasarı",
            unlockHintEn = "Clear a region with Curses enabled",
            unlockHintTr = "Lanetler açıkken bir bölgeyi tamamla",
            accentHex = 0xFFA855F7,
            goldBonusPct = 0.10f,
            evolvedDamagePct = 0.06f,
        ),
    )

    private val byId = relics.associateBy { it.id }

    fun get(id: RelicId): RelicDefinition = byId.getValue(id)
}
