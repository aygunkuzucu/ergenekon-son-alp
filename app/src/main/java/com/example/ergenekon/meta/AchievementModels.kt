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
    MASTER_OF_ERGENEKON(500, 9, accentHex = 0xFFF2C94C), // 4 original regions + 5 weapon evolutions
    ASHEN_MOUNTAINS_CLEARED(280, 1, unlockRelicId = RelicId.CINDER_HEART, accentHex = 0xFFFF6B35),
    FORGOTTEN_SWAMP_CLEARED(320, 1, unlockRelicId = RelicId.SWAMP_CROWN, accentHex = 0xFF22C55E),
    THRONE_OF_SKIES_CLEARED(380, 1, unlockRelicId = RelicId.THUNDER_SIGIL, accentHex = 0xFF38BDF8),
    THRONE_OF_ERLIK_CLEARED(500, 1, unlockRelicId = RelicId.ERLIKS_EYE, accentHex = 0xFFDC2626),
    CONQUEROR_OF_EIGHT_LANDS(800, 8, accentHex = 0xFFF2C94C),
    // Phase 12: Ancestors' Trials & Endless Survival achievements
    FIRST_TRIAL_VICTORY(220, 1, accentHex = 0xFF34D399),
    ALL_FIVE_TRIALS_CLEARED(650, 5, accentHex = 0xFFF2C94C),
    ENDLESS_WAVE_10(250, 10, accentHex = 0xFF38BDF8),
    ENDLESS_WAVE_20(550, 20, accentHex = 0xFFA855F7),
    ENDLESS_BOSS_SLAYER(400, 3, accentHex = 0xFFEF4444),
    ENDLESS_SURVIVOR_10M(450, 600, accentHex = 0xFFF59E0B),
    // Phase 13: Playable Hero Classes & Mastery achievements (15 new -> total 41)
    ALL_CLASSES_UNLOCKED(320, 4, accentHex = 0xFFF2C94C),
    VICTORY_WARRIOR(180, 1, accentHex = 0xFFD99B43),
    VICTORY_ARCHER(180, 1, accentHex = 0xFF10B981),
    VICTORY_SHAMAN(180, 1, accentHex = 0xFF22D3EE),
    VICTORY_BERSERKER(180, 1, accentHex = 0xFFE11D48),
    FIRST_CLASS_MASTERED(350, 1, accentHex = 0xFFA855F7),
    ALL_CLASSES_MASTERED(900, 4, accentHex = 0xFFF2C94C),
    ELITE_WARRIOR(90, 1, accentHex = 0xFFD99B43),
    ELITE_ARCHER(90, 1, accentHex = 0xFF10B981),
    ELITE_SHAMAN(90, 1, accentHex = 0xFF22D3EE),
    ELITE_BERSERKER(90, 1, accentHex = 0xFFE11D48),
    TRIAL_WARRIOR(240, 1, accentHex = 0xFFD99B43),
    TRIAL_ARCHER(240, 1, accentHex = 0xFF10B981),
    TRIAL_SHAMAN(240, 1, accentHex = 0xFF22D3EE),
    TRIAL_BERSERKER(240, 1, accentHex = 0xFFE11D48);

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
            descEn = "Unlock all 12 Ancient Relics.",
            descTr = "12 Kadim Yadigârın tamamını aç.",
        ),
        AchievementDefinition(
            id = AchievementId.MASTER_OF_ERGENEKON,
            titleEn = "Master of Ergenekon",
            titleTr = "Ergenekon Üstadı",
            descEn = "Clear 4 regions and evolve all 5 weapons.",
            descTr = "4 bölgeyi tamamla ve 5 silahın tamamını evrimleştir.",
        ),
        AchievementDefinition(
            id = AchievementId.ASHEN_MOUNTAINS_CLEARED,
            titleEn = "Ashen Mountains Cleared",
            titleTr = "Kül Dağları Fethedildi",
            descEn = "Clear Region 5: Ashen Mountains.",
            descTr = "5. Bölge Kül Dağları'nı temizle.",
        ),
        AchievementDefinition(
            id = AchievementId.FORGOTTEN_SWAMP_CLEARED,
            titleEn = "Forgotten Swamp Cleared",
            titleTr = "Unutulmuş Bataklık Fethedildi",
            descEn = "Clear Region 6: Forgotten Swamp.",
            descTr = "6. Bölge Unutulmuş Bataklık'ı temizle.",
        ),
        AchievementDefinition(
            id = AchievementId.THRONE_OF_SKIES_CLEARED,
            titleEn = "Throne of the Skies Cleared",
            titleTr = "Göklerin Tahtı Fethedildi",
            descEn = "Clear Region 7: Throne of the Skies.",
            descTr = "7. Bölge Göklerin Tahtı'nı temizle.",
        ),
        AchievementDefinition(
            id = AchievementId.THRONE_OF_ERLIK_CLEARED,
            titleEn = "Throne of Erlik Cleared",
            titleTr = "Erlik'in Tahtı Fethedildi",
            descEn = "Defeat Erlik Han in Region 8: Throne of Erlik.",
            descTr = "8. Bölge Erlik'in Tahtı'nda Erlik Han'ı alt et.",
        ),
        AchievementDefinition(
            id = AchievementId.CONQUEROR_OF_EIGHT_LANDS,
            titleEn = "Conqueror of the Eight Lands",
            titleTr = "Sekiz Diyarın Fatihi",
            descEn = "Clear all 8 regions of the Ancient Lands campaign.",
            descTr = "Kadim Topraklar seferindeki 8 bölgenin tamamını fethet.",
        ),
        AchievementDefinition(
            id = AchievementId.FIRST_TRIAL_VICTORY,
            titleEn = "First Ancestors' Trial",
            titleTr = "İlk Ata Sınavı",
            descEn = "Complete any Ancestors' Trial.",
            descTr = "Herhangi bir Ataların Sınavı'nı tamamla.",
        ),
        AchievementDefinition(
            id = AchievementId.ALL_FIVE_TRIALS_CLEARED,
            titleEn = "Master of Trials",
            titleTr = "Sınavların Üstadı",
            descEn = "Complete all 5 distinct Ancestors' Trials.",
            descTr = "5 farklı Ataların Sınavı'nın tamamını fethet.",
        ),
        AchievementDefinition(
            id = AchievementId.ENDLESS_WAVE_10,
            titleEn = "Endless Wave 10",
            titleTr = "Sonsuz Dalga 10",
            descEn = "Reach Wave 10 in Endless Survival.",
            descTr = "Sonsuz Hayatta Kalma'da 10. dalgaya ulaş.",
        ),
        AchievementDefinition(
            id = AchievementId.ENDLESS_WAVE_20,
            titleEn = "Endless Wave 20",
            titleTr = "Sonsuz Dalga 20",
            descEn = "Reach Wave 20 in Endless Survival.",
            descTr = "Sonsuz Hayatta Kalma'da 20. dalgaya ulaş.",
        ),
        AchievementDefinition(
            id = AchievementId.ENDLESS_BOSS_SLAYER,
            titleEn = "Endless Boss Slayer",
            titleTr = "Sonsuz Boss Avcısı",
            descEn = "Defeat 3 milestone bosses in a single Endless run.",
            descTr = "Tek bir Sonsuz koşuda 3 dönüm noktası Boss'u alt et.",
        ),
        AchievementDefinition(
            id = AchievementId.ENDLESS_SURVIVOR_10M,
            titleEn = "10-Minute Survivor",
            titleTr = "10 Dakika Direniş",
            descEn = "Survive for 10 minutes in Endless Survival.",
            descTr = "Sonsuz Hayatta Kalma'da 10 dakika hayatta kal.",
        ),
        AchievementDefinition(
            id = AchievementId.ALL_CLASSES_UNLOCKED,
            titleEn = "Order of Four Alps",
            titleTr = "Dört Alp Birliği",
            descEn = "Unlock all four playable hero classes.",
            descTr = "Dört oynanabilir Alp sınıfının tamamını aç.",
        ),
        AchievementDefinition(
            id = AchievementId.VICTORY_WARRIOR,
            titleEn = "Warrior's Triumph",
            titleTr = "Savaşçı Zaferi",
            descEn = "Claim your first victory as the Warrior.",
            descTr = "Savaşçı ile ilk zaferini kazan.",
        ),
        AchievementDefinition(
            id = AchievementId.VICTORY_ARCHER,
            titleEn = "Archer's Triumph",
            titleTr = "Okçu Zaferi",
            descEn = "Claim your first victory as the Archer.",
            descTr = "Okçu ile ilk zaferini kazan.",
        ),
        AchievementDefinition(
            id = AchievementId.VICTORY_SHAMAN,
            titleEn = "Shaman's Triumph",
            titleTr = "Kam Zaferi",
            descEn = "Claim your first victory as the Shaman.",
            descTr = "Kam ile ilk zaferini kazan.",
        ),
        AchievementDefinition(
            id = AchievementId.VICTORY_BERSERKER,
            titleEn = "Berserker's Triumph",
            titleTr = "Berserker Zaferi",
            descEn = "Claim your first victory as the Berserker.",
            descTr = "Berserker ile ilk zaferini kazan.",
        ),
        AchievementDefinition(
            id = AchievementId.FIRST_CLASS_MASTERED,
            titleEn = "Master of Arms",
            titleTr = "Sınıf Ustası",
            descEn = "Reach Mastery Level 5 with any class.",
            descTr = "Herhangi bir sınıfla Ustalık Seviyesi 5'e ulaş.",
        ),
        AchievementDefinition(
            id = AchievementId.ALL_CLASSES_MASTERED,
            titleEn = "Grandmaster of Ergenekon",
            titleTr = "Ergenekon Büyük Üstadı",
            descEn = "Reach Mastery Level 5 with all four classes.",
            descTr = "Dört sınıfın tamamında Ustalık Seviyesi 5'e ulaş.",
        ),
        AchievementDefinition(
            id = AchievementId.ELITE_WARRIOR,
            titleEn = "Iron Bulwark",
            titleTr = "Demir Siper",
            descEn = "Defeat an elite enemy as the Warrior.",
            descTr = "Savaşçı ile bir elit düşman alt et.",
        ),
        AchievementDefinition(
            id = AchievementId.ELITE_ARCHER,
            titleEn = "Eagle Eye Hunter",
            titleTr = "Kartal Gözlü Avcı",
            descEn = "Defeat an elite enemy as the Archer.",
            descTr = "Okçu ile bir elit düşman alt et.",
        ),
        AchievementDefinition(
            id = AchievementId.ELITE_SHAMAN,
            titleEn = "Spirit Breaker",
            titleTr = "Ruh Kıran",
            descEn = "Defeat an elite enemy as the Shaman.",
            descTr = "Kam ile bir elit düşman alt et.",
        ),
        AchievementDefinition(
            id = AchievementId.ELITE_BERSERKER,
            titleEn = "Bloodbound Hunter",
            titleTr = "Kanlı Avcı",
            descEn = "Defeat an elite enemy as the Berserker.",
            descTr = "Berserker ile bir elit düşman alt et.",
        ),
        AchievementDefinition(
            id = AchievementId.TRIAL_WARRIOR,
            titleEn = "Warrior's Trial",
            titleTr = "Savaşçının Sınavı",
            descEn = "Complete an Ancestors' Trial as the Warrior.",
            descTr = "Savaşçı ile bir Ataların Sınavı'nı tamamla.",
        ),
        AchievementDefinition(
            id = AchievementId.TRIAL_ARCHER,
            titleEn = "Archer's Trial",
            titleTr = "Okçunun Sınavı",
            descEn = "Complete an Ancestors' Trial as the Archer.",
            descTr = "Okçu ile bir Ataların Sınavı'nı tamamla.",
        ),
        AchievementDefinition(
            id = AchievementId.TRIAL_SHAMAN,
            titleEn = "Shaman's Trial",
            titleTr = "Kam'ın Sınavı",
            descEn = "Complete an Ancestors' Trial as the Shaman.",
            descTr = "Kam ile bir Ataların Sınavı'nı tamamla.",
        ),
        AchievementDefinition(
            id = AchievementId.TRIAL_BERSERKER,
            titleEn = "Berserker's Trial",
            titleTr = "Berserker'in Sınavı",
            descEn = "Complete an Ancestors' Trial as the Berserker.",
            descTr = "Berserker ile bir Ataların Sınavı'nı tamamla.",
        ),
    )

    private val byId = achievements.associateBy { it.id }

    fun get(id: AchievementId): AchievementDefinition = byId.getValue(id)
}
