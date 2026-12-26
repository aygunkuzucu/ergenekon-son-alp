package com.example.ergenekon.model

import androidx.compose.runtime.Immutable
import com.example.ergenekon.engine.boss.BossProfile

/**
 * The four playable ancient Turkic mythological regions introduced in Phase 4.
 * Order defines canonical progression & unlock sequence.
 */
enum class RegionId(val stageNumber: Int, val code: String) {
    KARA_ORMAN(1, "kara_orman"),
    BUZUL_YAYLASI(2, "buzul_yaylasi"),
    KIZIL_BOZKIR(3, "kizil_bozkir"),
    ERLIKIN_GOLGESI(4, "erlikin_golgesi");

    val next: RegionId?
        get() = entries.getOrNull(ordinal + 1)

    val prerequisite: RegionId?
        get() = if (ordinal == 0) null else entries[ordinal - 1]

    companion object {
        fun fromStage(stageNumber: Int): RegionId =
            entries.getOrNull((stageNumber - 1).coerceIn(0, entries.lastIndex)) ?: KARA_ORMAN

        fun fromCode(raw: String?): RegionId? =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class DecorationTheme {
    DARK_FOREST,
    FROST_HIGHLANDS,
    CRIMSON_STEPPE,
    UNDERWORLD_TEMPLE,
}

enum class HazardKind {
    CURSED_ROOTS,
    FROZEN_PATCH_AND_ERUPTION,
    DUST_FISSURE,
    SHADOW_PULSE_ZONE,
}

@Immutable
data class RegionPalette(
    val tileDarkHex: Long,
    val tileAltHex: Long,
    val tileAccentHex: Long,
    val tileGroutHex: Long,
    val wallHex: Long,
    val wallTopHex: Long,
    val runeAccentHex: Long,
    val secondaryAccentHex: Long,
    val ambientTintHex: Long,
    val ambientAlpha: Float,
)

@Immutable
data class SpawnWeight(
    val enemyType: EnemyType,
    val weight: Int,
)

@Immutable
data class HazardConfig(
    val kind: HazardKind,
    val maxActive: Int,
    val spawnIntervalSec: Float,
    val telegraphSec: Float,
    val activeSec: Float,
    val radius: Float,
    val damage: Float,
    val slowFactor: Float = 0f, // 0..0.50f movement speed reduction inside zone
    val minPlayerDist: Float = 96f,
    val maxPlayerDist: Float = 360f,
)

@Immutable
data class ChestRewardWeights(
    val hpWeight: Int,
    val xpWeight: Int,
    val itemWeight: Int,
    val goldMin: Int,
    val goldMax: Int,
)

@Immutable
data class RegionClearReward(
    val itemId: String,
    val goldAmount: Int,
    val titleTr: String,
    val titleEn: String,
) {
    fun displayTitle(language: AppLanguage): String =
        if (language == AppLanguage.TR) titleTr else titleEn
}

@Immutable
data class RegionDefinition(
    val id: RegionId,
    val stageNumber: Int,
    val nameTr: String,
    val nameEn: String,
    val subtitleTr: String,
    val subtitleEn: String,
    val bossNameTr: String,
    val bossNameEn: String,
    val bossProfile: BossProfile,
    val bossType: EnemyType,
    val difficultyStars: Int,
    val killTarget: Int,
    val bossHpMultiplier: Float,
    val palette: RegionPalette,
    val decorationTheme: DecorationTheme,
    val enemyWeights: List<SpawnWeight>,
    val eliteWeights: List<SpawnWeight>,
    val hazardConfig: HazardConfig,
    val chestWeights: ChestRewardWeights,
    val unlockRequirementTr: String,
    val unlockRequirementEn: String,
    val firstClearReward: RegionClearReward,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displaySubtitle(language: AppLanguage): String = if (language == AppLanguage.TR) subtitleTr else subtitleEn
    fun displayBossName(language: AppLanguage): String = if (language == AppLanguage.TR) bossNameTr else bossNameEn
    fun displayUnlockReq(language: AppLanguage): String =
        if (language == AppLanguage.TR) unlockRequirementTr else unlockRequirementEn
}

/**
 * Single source of truth for the four playable ancient Turkic regions.
 * Integrates directly with StageCatalog so existing stage loops stay compatible.
 */
object RegionCatalog {

    val regions: List<RegionDefinition> = listOf(
        RegionDefinition(
            id = RegionId.KARA_ORMAN,
            stageNumber = 1,
            nameTr = "KARA ORMAN",
            nameEn = "DARK FOREST",
            subtitleTr = "Lanetli Kökler ve Kadim Taşlar",
            subtitleEn = "Cursed Roots & Ancient Stones",
            bossNameTr = "DEMİR KURT",
            bossNameEn = "IRON WOLF",
            bossProfile = BossProfile.DEMIR_KURT,
            bossType = EnemyType.KARABURA,
            difficultyStars = 1,
            killTarget = 25,
            bossHpMultiplier = 9.0f,
            palette = RegionPalette(
                tileDarkHex = 0xFF0A1B18,
                tileAltHex = 0xFF0E2520,
                tileAccentHex = 0xFF133029,
                tileGroutHex = 0xFF06110F,
                wallHex = 0xFF122823,
                wallTopHex = 0xFF1C3C34,
                runeAccentHex = 0xFF22D3EE,
                secondaryAccentHex = 0xFFF2C94C,
                ambientTintHex = 0xFF064E3B,
                ambientAlpha = 0.08f,
            ),
            decorationTheme = DecorationTheme.DARK_FOREST,
            enemyWeights = listOf(
                SpawnWeight(EnemyType.KARABURA, 48),
                SpawnWeight(EnemyType.ROOT_STALKER, 32),
                SpawnWeight(EnemyType.ALKARISI, 20),
            ),
            eliteWeights = listOf(
                SpawnWeight(EnemyType.ROOT_STALKER, 55),
                SpawnWeight(EnemyType.ALKARISI, 45),
            ),
            hazardConfig = HazardConfig(
                kind = HazardKind.CURSED_ROOTS,
                maxActive = 3,
                spawnIntervalSec = 5.4f,
                telegraphSec = 1.15f,
                activeSec = 1.65f,
                radius = 58f,
                damage = 12f,
                slowFactor = 0.28f,
                minPlayerDist = 110f,
                maxPlayerDist = 330f,
            ),
            chestWeights = ChestRewardWeights(hpWeight = 40, xpWeight = 35, itemWeight = 25, goldMin = 15, goldMax = 30),
            unlockRequirementTr = "Başlangıçta Açık",
            unlockRequirementEn = "Unlocked by Default",
            firstClearReward = RegionClearReward(
                itemId = "arm_tunc_zirh",
                goldAmount = 120,
                titleTr = "Tunç Göğüslük + 120 Altın",
                titleEn = "Bronze Cuirass + 120 Gold",
            ),
        ),
        RegionDefinition(
            id = RegionId.BUZUL_YAYLASI,
            stageNumber = 2,
            nameTr = "BUZUL YAYLASI",
            nameEn = "FROSTBOUND HIGHLANDS",
            subtitleTr = "Donmuş Zirveler ve Ayaz Harabeleri",
            subtitleEn = "Frozen Peaks & Frost Ruins",
            bossNameTr = "BUZUL CADISI",
            bossNameEn = "FROST WITCH",
            bossProfile = BossProfile.BUZUL_CADISI,
            bossType = EnemyType.ALKARISI,
            difficultyStars = 2,
            killTarget = 34,
            bossHpMultiplier = 10.5f,
            palette = RegionPalette(
                tileDarkHex = 0xFF152235,
                tileAltHex = 0xFF1C2D45,
                tileAccentHex = 0xFF243A59,
                tileGroutHex = 0xFF0E1826,
                wallHex = 0xFF243852,
                wallTopHex = 0xFF395478,
                runeAccentHex = 0xFF7DD3FC,
                secondaryAccentHex = 0xFFA78BFA,
                ambientTintHex = 0xFFBAE6FD,
                ambientAlpha = 0.06f,
            ),
            decorationTheme = DecorationTheme.FROST_HIGHLANDS,
            enemyWeights = listOf(
                SpawnWeight(EnemyType.FROST_HOUND, 46),
                SpawnWeight(EnemyType.ALKARISI, 36),
                SpawnWeight(EnemyType.GULYABANI, 18),
            ),
            eliteWeights = listOf(
                SpawnWeight(EnemyType.ALKARISI, 55),
                SpawnWeight(EnemyType.FROST_HOUND, 45),
            ),
            hazardConfig = HazardConfig(
                kind = HazardKind.FROZEN_PATCH_AND_ERUPTION,
                maxActive = 4,
                spawnIntervalSec = 5.0f,
                telegraphSec = 1.25f,
                activeSec = 2.60f,
                radius = 74f,
                damage = 14f,
                slowFactor = 0.24f,
                minPlayerDist = 110f,
                maxPlayerDist = 360f,
            ),
            chestWeights = ChestRewardWeights(hpWeight = 32, xpWeight = 38, itemWeight = 30, goldMin = 25, goldMax = 45),
            unlockRequirementTr = "Kara Orman'ı Temizle",
            unlockRequirementEn = "Clear Dark Forest",
            firstClearReward = RegionClearReward(
                itemId = "wpn_gok_kilic",
                goldAmount = 200,
                titleTr = "Gök Demir Kılıç + 200 Altın",
                titleEn = "Sky-Iron Blade + 200 Gold",
            ),
        ),
        RegionDefinition(
            id = RegionId.KIZIL_BOZKIR,
            stageNumber = 3,
            nameTr = "KIZIL BOZKIR",
            nameEn = "CRIMSON STEPPE",
            subtitleTr = "Kırık Sancaklar ve Savaş Meydanı",
            subtitleEn = "Broken Banners & Warfield",
            bossNameTr = "KIZIL GULYABANİ",
            bossNameEn = "CRIMSON GHOUL",
            bossProfile = BossProfile.KIZIL_GULYABANI,
            bossType = EnemyType.GULYABANI,
            difficultyStars = 3,
            killTarget = 42,
            bossHpMultiplier = 8.4f,
            palette = RegionPalette(
                tileDarkHex = 0xFF231312,
                tileAltHex = 0xFF2E1915,
                tileAccentHex = 0xFF3C2019,
                tileGroutHex = 0xFF150B0A,
                wallHex = 0xFF381C18,
                wallTopHex = 0xFF562C22,
                runeAccentHex = 0xFFF59E0B,
                secondaryAccentHex = 0xFFE11D48,
                ambientTintHex = 0xFF92400E,
                ambientAlpha = 0.08f,
            ),
            decorationTheme = DecorationTheme.CRIMSON_STEPPE,
            enemyWeights = listOf(
                SpawnWeight(EnemyType.STEPPE_RAIDER, 44),
                SpawnWeight(EnemyType.KARABURA, 30),
                SpawnWeight(EnemyType.GULYABANI, 26),
            ),
            eliteWeights = listOf(
                SpawnWeight(EnemyType.STEPPE_RAIDER, 50),
                SpawnWeight(EnemyType.GULYABANI, 50),
            ),
            hazardConfig = HazardConfig(
                kind = HazardKind.DUST_FISSURE,
                maxActive = 3,
                spawnIntervalSec = 4.8f,
                telegraphSec = 1.10f,
                activeSec = 1.55f,
                radius = 68f,
                damage = 17f,
                slowFactor = 0.14f,
                minPlayerDist = 115f,
                maxPlayerDist = 360f,
            ),
            chestWeights = ChestRewardWeights(hpWeight = 30, xpWeight = 34, itemWeight = 36, goldMin = 35, goldMax = 60),
            unlockRequirementTr = "Buzul Yaylası'nı Temizle",
            unlockRequirementEn = "Clear Frostbound Highlands",
            firstClearReward = RegionClearReward(
                itemId = "arm_gokturk_kalkan",
                goldAmount = 320,
                titleTr = "Göktürk Pul Zırh + 320 Altın",
                titleEn = "Göktürk Scale Mail + 320 Gold",
            ),
        ),
        RegionDefinition(
            id = RegionId.ERLIKIN_GOLGESI,
            stageNumber = 4,
            nameTr = "ERLİK'İN GÖLGESİ",
            nameEn = "SHADOWS OF ERLIK",
            subtitleTr = "Yeraltı Tapınağı ve Ruh Alevleri",
            subtitleEn = "Underworld Temple & Soul Flames",
            bossNameTr = "ERLİK GÖLGESİ",
            bossNameEn = "SHADOW OF ERLIK",
            bossProfile = BossProfile.ERLIK_GOLGESI,
            bossType = EnemyType.GULYABANI,
            difficultyStars = 4,
            killTarget = 52,
            bossHpMultiplier = 10.2f,
            palette = RegionPalette(
                tileDarkHex = 0xFF140D22,
                tileAltHex = 0xFF1B122E,
                tileAccentHex = 0xFF261940,
                tileGroutHex = 0xFF0B0714,
                wallHex = 0xFF211438,
                wallTopHex = 0xFF342058,
                runeAccentHex = 0xFFC084FC,
                secondaryAccentHex = 0xFF38BDF8,
                ambientTintHex = 0xFF3B0764,
                ambientAlpha = 0.09f,
            ),
            decorationTheme = DecorationTheme.UNDERWORLD_TEMPLE,
            enemyWeights = listOf(
                SpawnWeight(EnemyType.SHADOW_WRAITH, 46),
                SpawnWeight(EnemyType.ALKARISI, 26),
                SpawnWeight(EnemyType.GULYABANI, 28),
            ),
            eliteWeights = listOf(
                SpawnWeight(EnemyType.SHADOW_WRAITH, 55),
                SpawnWeight(EnemyType.GULYABANI, 45),
            ),
            hazardConfig = HazardConfig(
                kind = HazardKind.SHADOW_PULSE_ZONE,
                maxActive = 3,
                spawnIntervalSec = 4.6f,
                telegraphSec = 1.20f,
                activeSec = 1.40f,
                radius = 76f,
                damage = 20f,
                slowFactor = 0.18f,
                minPlayerDist = 115f,
                maxPlayerDist = 350f,
            ),
            chestWeights = ChestRewardWeights(hpWeight = 28, xpWeight = 32, itemWeight = 40, goldMin = 50, goldMax = 90),
            unlockRequirementTr = "Kızıl Bozkır'ı Temizle",
            unlockRequirementEn = "Clear Crimson Steppe",
            firstClearReward = RegionClearReward(
                itemId = "tal_altin_tamga",
                goldAmount = 500,
                titleTr = "Altın Tamga Mührü + 500 Altın",
                titleEn = "Golden Tamga Seal + 500 Gold",
            ),
        ),
    )

    private val byId = regions.associateBy { it.id }

    fun get(id: RegionId): RegionDefinition = byId.getValue(id)

    fun forStage(stageNumber: Int): RegionDefinition {
        val safeStage = stageNumber.coerceAtLeast(1)
        return regions[(safeStage - 1) % regions.size]
    }

    fun isRegionUnlocked(id: RegionId, unlockedIds: Set<String>): Boolean =
        id == RegionId.KARA_ORMAN || unlockedIds.contains(id.code)

    fun defaultUnlockedIds(): Set<String> = setOf(RegionId.KARA_ORMAN.code)
}
