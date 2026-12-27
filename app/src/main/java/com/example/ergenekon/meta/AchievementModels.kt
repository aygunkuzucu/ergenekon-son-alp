package com.example.ergenekon.meta

import androidx.compose.runtime.Immutable
import com.example.ergenekon.model.AppLanguage

enum class AchievementId(
    val goldReward: Int,
    val targetValue: Int,
    val unlockRelicId: RelicId? = null,
    val accentHex: Long = 0xFFF2C94C,
) {
    FIRST_BLOOD(40, 1, accentHex = 0xFFF59E0B),
    FIRST_BOSS(100, 1, unlockRelicId = RelicId.BOZKURT_TOTEM, accentHex = 0xFF22D3EE),
    DARK_FOREST_CLEARED(120, 1, unlockRelicId = RelicId.ETERNAL_FLAME, accentHex = 0xFF10B981),
    FROSTBOUND_CLEARED(150, 1, unlockRelicId = RelicId.SKY_RUNE, accentHex = 0xFF7DD3FC),
    CRIMSON_STEPPE_CLEARED(180, 1, unlockRelicId = RelicId.SPIRIT_STONE, accentHex = 0xFFEF4444),
    SHADOWS_OF_ERLIK_CLEARED(240, 1, accentHex = 0xFFA855F7),
    FIRST_EVOLUTION(100, 1, unlockRelicId = RelicId.ERGENEKON_HAMMER, accentHex = 0xFFF97316),
    ALL_FIVE_EVOLUTIONS(260, 5, accentHex = 0xFFF2C94C),
    HUNTER_100(80, 100, accentHex = 0xFF94A3B8),
    SLAYER_500(200, 500, unlockRelicId = RelicId.IRON_WOLF_SIGIL, accentHex = 0xFF34D399),
    COMBO_100(140, 100, unlockRelicId = RelicId.TENGRIS_EYE, accentHex = 0xFFFBBF24),
    FIRST_CURSED_VICTORY(180, 1, unlockRelicId = RelicId.SHADOW_CROWN, accentHex = 0xFFC084FC),
    THREE_CURSED_VICTORIES(300, 3, accentHex = 0xFFA855F7),
    ALL_RELICS_UNLOCKED(250, RelicId.entries.size, accentHex = 0xFF22D3EE),
    MASTER_OF_ERGENEKON(500, 9, accentHex = 0xFFF2C94C); // 4 regions + 5 weapon evolutions

    companion object {
        fun fromName(raw: String?): AchievementId? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class AchievementStatus {
    LOCKED,
    IN_PROGRESS,
    COMPLETED_UNCLAIMED,
    CLAIMED,
}

@Immutable
data class AchievementDefinition(
    val id: AchievementId,
    val titleEn: String,
    val titleTr: String,
    val descEn: String,
    val descTr: String,
) {
    fun displayTitle(language: AppLanguage): String = if (language == AppLanguage.TR) titleTr else titleEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn
}

@Immutable
data class AchievementProgressSnapshot(
    val definition: AchievementDefinition,
    val current: Int,
    val target: Int,
    val status: AchievementStatus,
    val goldReward: Int,
    val unlockRelicId: RelicId?,
) {
    val progressRatio: Float
        get() = if (target > 0) (current.toFloat() / target.toFloat()).coerceIn(0f, 1f) else 0f
}

object AchievementCatalog {
    val achievements: List<AchievementDefinition> = listOf(
        AchievementDefinition(
            id = AchievementId.FIRST_BLOOD,
            titleEn = "First Blood",
            titleTr = "İlk Kan",
            descEn = "Defeat your first enemy.",
            descTr = "İlk düşmanını yen.",
        ),
        AchievementDefinition(
            id = AchievementId.FIRST_BOSS,
            titleEn = "First Boss Defeated",
            titleTr = "İlk Boss Zaferi",
            descEn = "Vanquish a region Boss.",
            descTr = "Bir bölge Boss'unu alt et.",
        ),
        AchievementDefinition(
            id = AchievementId.DARK_FOREST_CLEARED,
            titleEn = "Dark Forest Cleared",
            titleTr = "Kara Orman Fethedildi",
            descEn = "Clear Region 1: Dark Forest.",
            descTr = "1. Bölge Kara Orman'ı temizle.",
        ),
        AchievementDefinition(
            id = AchievementId.FROSTBOUND_CLEARED,
            titleEn = "Frostbound Highlands Cleared",
            titleTr = "Buzul Yaylası Fethedildi",
            descEn = "Clear Region 2: Frostbound Highlands.",
            descTr = "2. Bölge Buzul Yaylası'nı temizle.",
        ),
        AchievementDefinition(
            id = AchievementId.CRIMSON_STEPPE_CLEARED,
            titleEn = "Crimson Steppe Cleared",
            titleTr = "Kızıl Bozkır Fethedildi",
            descEn = "Clear Region 3: Crimson Steppe.",
            descTr = "3. Bölge Kızıl Bozkır'ı temizle.",
        ),
        AchievementDefinition(
            id = AchievementId.SHADOWS_OF_ERLIK_CLEARED,
            titleEn = "Shadows of Erlik Cleared",
            titleTr = "Erlik'in Gölgesi Fethedildi",
            descEn = "Clear Region 4: Shadows of Erlik.",
            descTr = "4. Bölge Erlik'in Gölgesi'ni temizle.",
        ),
        AchievementDefinition(
            id = AchievementId.FIRST_EVOLUTION,
            titleEn = "First Weapon Evolution",
            titleTr = "İlk Silah Evrimi",
            descEn = "Evolve any legendary weapon.",
            descTr = "Herhangi bir efsanevi silahı evrimleştir.",
        ),
        AchievementDefinition(
            id = AchievementId.ALL_FIVE_EVOLUTIONS,
            titleEn = "All Five Weapon Evolutions",
            titleTr = "Beş Silah Evrimi",
            descEn = "Evolve all five legendary weapons across your runs.",
            descTr = "Beş efsanevi silahın tamamını evrimleştir.",
        ),
        AchievementDefinition(
            id = AchievementId.HUNTER_100,
            titleEn = "100 Enemies Defeated",
            titleTr = "100 Düşman Yenildi",
            descEn = "Slay 100 enemies across all runs.",
            descTr = "Toplam 100 düşmanı alt et.",
        ),
        AchievementDefinition(
            id = AchievementId.SLAYER_500,
            titleEn = "500 Enemies Defeated",
            titleTr = "500 Düşman Yenildi",
            descEn = "Slay 500 enemies across all runs.",
            descTr = "Toplam 500 düşmanı alt et.",
        ),
        AchievementDefinition(
            id = AchievementId.COMBO_100,
            titleEn = "100 Combo",
            titleTr = "100 Kombo",
            descEn = "Reach a 100-kill combo streak.",
            descTr = "100'lük kombo serisine ulaş.",
        ),
        AchievementDefinition(
            id = AchievementId.FIRST_CURSED_VICTORY,
            titleEn = "First Cursed Victory",
            titleTr = "İlk Lanetli Zafer",
            descEn = "Clear any region with Region Curses enabled.",
            descTr = "Bölge Laneti açıkken bir bölgeyi tamamla.",
        ),
        AchievementDefinition(
            id = AchievementId.THREE_CURSED_VICTORIES,
            titleEn = "Three Cursed Victories",
            titleTr = "Üç Lanetli Zafer",
            descEn = "Achieve 3 cursed region clears.",
            descTr = "Lanetler açıkken 3 bölge tamamla.",
        ),
        AchievementDefinition(
            id = AchievementId.ALL_RELICS_UNLOCKED,
            titleEn = "All Relics Unlocked",
            titleTr = "Tüm Yadigârlar Açıldı",
            descEn = "Unlock all 8 Ancient Relics.",
            descTr = "8 Kadim Yadigârın tamamını aç.",
        ),
        AchievementDefinition(
            id = AchievementId.MASTER_OF_ERGENEKON,
            titleEn = "Master of Ergenekon",
            titleTr = "Ergenekon Üstadı",
            descEn = "Clear all 4 regions and evolve all 5 weapons.",
            descTr = "4 bölgeyi tamamla ve 5 silahın tamamını evrimleştir.",
        ),
    )

    private val byId = achievements.associateBy { it.id }

    fun get(id: AchievementId): AchievementDefinition = byId.getValue(id)
}
