package com.example.ergenekon.engine.modes

import androidx.compose.runtime.Immutable
import com.example.ergenekon.engine.curses.CurseId
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.RegionId

enum class GameMode {
    CAMPAIGN,
    TRIAL,
    ENDLESS,
    MASTERY_TRIAL,
}

enum class TrialId(
    val regionId: RegionId,
    val accentHex: Long,
) {
    DEMIR_IRADE(RegionId.KARA_ORMAN, 0xFF94A3B8),
    KURT_AVI(RegionId.BUZUL_YAYLASI, 0xFF7DD3FC),
    RUHUN_SINAVI(RegionId.KIZIL_BOZKIR, 0xFFA855F7),
    FIRTINA_SINAVI(RegionId.GOKLERIN_TAHTI, 0xFF38BDF8),
    ERLIKIN_LANETI(RegionId.ERLIKIN_TAHTI, 0xFFE11D48);

    companion object {
        fun fromName(raw: String?): TrialId? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class TrialDifficulty(
    val tier: Int,
    val hpMult: Float,
    val dmgMult: Float,
    val speedMult: Float,
    val rewardMult: Float,
    val accentHex: Long,
    val labelEn: String,
    val labelTr: String,
) {
    STANDARD(1, 1.00f, 1.00f, 1.00f, 1.00f, 0xFF34D399, "STANDARD", "STANDART"),
    VETERAN(2, 1.28f, 1.18f, 1.08f, 1.35f, 0xFFF59E0B, "VETERAN", "GAZİ"),
    MYTHIC(3, 1.58f, 1.34f, 1.15f, 1.75f, 0xFFE11D48, "MYTHIC", "DESTANSI");

    fun displayLabel(language: AppLanguage): String =
        if (language == AppLanguage.TR) labelTr else labelEn

    companion object {
        fun fromName(raw: String?): TrialDifficulty? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

@Immutable
data class TrialDefinition(
    val id: TrialId,
    val nameEn: String,
    val nameTr: String,
    val rulesEn: String,
    val rulesTr: String,
    val restrictionBadgeEn: String,
    val restrictionBadgeTr: String,
    val objectiveEn: String,
    val objectiveTr: String,
    val targetKills: Int,
    val targetElites: Int,
    val targetSurviveSeconds: Int,
    val requiresBossDefeat: Boolean = true,
    val enemyHpMult: Float = 1f,
    val enemyDmgMult: Float = 1f,
    val enemySpeedMult: Float = 1f,
    val eliteIntervalMult: Float = 1f,
    val healMultiplier: Float = 1f,
    val hazardDamageMult: Float = 1f,
    val hazardIntervalMult: Float = 1f,
    val combinedCurses: List<CurseId> = emptyList(),
    val baseFirstClearGold: Int = 180,
    val replayGoldCap: Int = 45,
) {
    val regionId: RegionId get() = id.regionId
    val accentHex: Long get() = id.accentHex

    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayRules(language: AppLanguage): String = if (language == AppLanguage.TR) rulesTr else rulesEn
    fun displayRestrictionBadge(language: AppLanguage): String =
        if (language == AppLanguage.TR) restrictionBadgeTr else restrictionBadgeEn
    fun displayObjective(language: AppLanguage): String = if (language == AppLanguage.TR) objectiveTr else objectiveEn

    fun firstClearGoldFor(difficulty: TrialDifficulty): Int =
        kotlin.math.round(baseFirstClearGold * difficulty.rewardMult).toInt().coerceAtLeast(baseFirstClearGold)

    fun replayGoldFor(difficulty: TrialDifficulty): Int =
        kotlin.math.round(replayGoldCap * difficulty.rewardMult).toInt().coerceAtMost(85)
}

object TrialCatalog {
    val trials: List<TrialDefinition> = listOf(
        TrialDefinition(
            id = TrialId.DEMIR_IRADE,
            nameEn = "Iron Will",
            nameTr = "Demir İrade",
            rulesEn = "Enemies have +45% HP and deal +25% damage.",
            rulesTr = "Düşmanlar +%45 daha fazla cana ve +%25 daha fazla hasara sahip.",
            restrictionBadgeEn = "ENEMY +45% HP / +25% DMG",
            restrictionBadgeTr = "DÜŞMAN +%45 CAN / +%25 HASAR",
            objectiveEn = "Slay 55 foes and defeat Demir Kurt.",
            objectiveTr = "55 düşman alt et ve Demir Kurt'u yen.",
            targetKills = 55,
            targetElites = 0,
            targetSurviveSeconds = 0,
            requiresBossDefeat = true,
            enemyHpMult = 1.45f,
            enemyDmgMult = 1.25f,
            baseFirstClearGold = 180,
            replayGoldCap = 40,
        ),
        TrialDefinition(
            id = TrialId.KURT_AVI,
            nameEn = "Wolf Hunt",
            nameTr = "Kurt Avı",
            rulesEn = "Elite enemies spawn 2.4x faster with +20% HP.",
            rulesTr = "Elit düşmanlar 2.4 kat sık doğar ve +%20 daha dayanıklıdır.",
            restrictionBadgeEn = "ELITE SWARM • 2.4x RATE",
            restrictionBadgeTr = "ELİT SÜRÜSÜ • 2.4x HIZ",
            objectiveEn = "Hunt 5 elites, 45 foes, and Buzul Cadısı.",
            objectiveTr = "5 elit, 45 düşman ve Buzul Cadısı'nı alt et.",
            targetKills = 45,
            targetElites = 5,
            targetSurviveSeconds = 0,
            requiresBossDefeat = true,
            enemyHpMult = 1.20f,
            enemyDmgMult = 1.12f,
            eliteIntervalMult = 0.42f,
            baseFirstClearGold = 210,
            replayGoldCap = 45,
        ),
        TrialDefinition(
            id = TrialId.RUHUN_SINAVI,
            nameEn = "Spirit Trial",
            nameTr = "Ruhun Sınavı",
            rulesEn = "Healing reduced by 60%. Hazards deal +35% damage and strike faster.",
            rulesTr = "İyileşme %60 azalır. Tuzaklar +%35 daha güçlü ve sık tetiklenir.",
            restrictionBadgeEn = "-60% HEAL • DEADLY HAZARDS",
            restrictionBadgeTr = "-%60 ŞİFA • ÖLÜMCÜL TUZAK",
            objectiveEn = "Survive 75s, slay 45 foes, and defeat Kızıl Gulyabani.",
            objectiveTr = "75 sn dayan, 45 düşman alt et ve Kızıl Gulyabani'yi yen.",
            targetKills = 45,
            targetElites = 0,
            targetSurviveSeconds = 75,
            requiresBossDefeat = true,
            enemyHpMult = 1.18f,
            enemyDmgMult = 1.10f,
            healMultiplier = 0.40f,
            hazardDamageMult = 1.35f,
            hazardIntervalMult = 0.68f,
            baseFirstClearGold = 230,
            replayGoldCap = 45,
        ),
        TrialDefinition(
            id = TrialId.FIRTINA_SINAVI,
            nameEn = "Storm Trial",
            nameTr = "Fırtına Sınavı",
            rulesEn = "Enemies move and attack +28% faster with +15% damage.",
            rulesTr = "Düşmanlar +%28 daha hızlı hareket eder ve saldırır, +%15 hasar verir.",
            restrictionBadgeEn = "ENEMY +28% SPD / +15% DMG",
            restrictionBadgeTr = "DÜŞMAN +%28 HIZ / +%15 HASAR",
            objectiveEn = "Slay 55 foes and vanquish Gök Muhafızı.",
            objectiveTr = "55 düşman alt et ve Gök Muhafızı'nı yen.",
            targetKills = 55,
            targetElites = 0,
            targetSurviveSeconds = 0,
            requiresBossDefeat = true,
            enemyHpMult = 1.15f,
            enemyDmgMult = 1.15f,
            enemySpeedMult = 1.28f,
            baseFirstClearGold = 260,
            replayGoldCap = 50,
        ),
        TrialDefinition(
            id = TrialId.ERLIKIN_LANETI,
            nameEn = "Erlik's Curse",
            nameTr = "Erlik'in Laneti",
            rulesEn = "Multiple active curses combined with +30% enemy HP and +20% damage.",
            rulesTr = "Çoklu bölge laneti aktif; düşmanlar +%30 can ve +%20 hasarlı.",
            restrictionBadgeEn = "MULTI-CURSE • +30% HP",
            restrictionBadgeTr = "ÇOKLU LANET • +%30 CAN",
            objectiveEn = "Slay 60 foes and overthrow Erlik Han.",
            objectiveTr = "60 düşman alt et ve Erlik Han'ı devir.",
            targetKills = 60,
            targetElites = 3,
            targetSurviveSeconds = 0,
            requiresBossDefeat = true,
            enemyHpMult = 1.30f,
            enemyDmgMult = 1.20f,
            enemySpeedMult = 1.10f,
            healMultiplier = 0.65f,
            combinedCurses = listOf(
                CurseId.CURSED_GROUND,
                CurseId.BLOOD_WIND,
                CurseId.SHADOW_CORRUPTION,
                CurseId.ERLIK_DOMINION,
            ),
            baseFirstClearGold = 320,
            replayGoldCap = 55,
        ),
    )

    private val byId = trials.associateBy { it.id }

    fun get(id: TrialId): TrialDefinition = byId.getValue(id)

    fun rewardKey(trialId: TrialId, difficulty: TrialDifficulty): String =
        "${trialId.name}:${difficulty.name}"
}

@Immutable
data class TrialProgressSnapshot(
    val trialId: TrialId,
    val difficulty: TrialDifficulty,
    val kills: Int = 0,
    val killTarget: Int = 0,
    val elites: Int = 0,
    val eliteTarget: Int = 0,
    val elapsedSeconds: Int = 0,
    val surviveTargetSeconds: Int = 0,
    val bossRequired: Boolean = true,
    val bossSpawned: Boolean = false,
    val bossDefeated: Boolean = false,
) {
    val progressRatio: Float
        get() {
            var parts = 0
            var sum = 0f
            if (killTarget > 0) {
                parts++
                sum += (kills.toFloat() / killTarget).coerceIn(0f, 1f)
            }
            if (eliteTarget > 0) {
                parts++
                sum += (elites.toFloat() / eliteTarget).coerceIn(0f, 1f)
            }
            if (surviveTargetSeconds > 0) {
                parts++
                sum += (elapsedSeconds.toFloat() / surviveTargetSeconds).coerceIn(0f, 1f)
            }
            if (bossRequired) {
                parts++
                sum += if (bossDefeated) 1f else 0f
            }
            return if (parts > 0) (sum / parts).coerceIn(0f, 1f) else 0f
        }
}

@Immutable
data class TrialResultSnapshot(
    val trialId: TrialId,
    val difficulty: TrialDifficulty,
    val succeeded: Boolean,
    val elapsedSeconds: Int,
    val kills: Int,
    val eliteKills: Int,
    val bossDefeated: Boolean,
    val wasFirstClear: Boolean = false,
    val grantedGold: Int = 0,
    val isNewBestTime: Boolean = false,
)

@Immutable
data class EndlessBestRecord(
    val bestTimeSeconds: Int = 0,
    val bestWave: Int = 0,
    val bestKills: Int = 0,
    val bestEliteKills: Int = 0,
    val bestBossesDefeated: Int = 0,
    val highestLevel: Int = 1,
    val bestWeaponsEvolved: Int = 0,
    val runsCount: Int = 0,
    val claimedMilestones: Set<Int> = emptySet(),
)

@Immutable
data class EndlessHudSnapshot(
    val currentWave: Int = 1,
    val waveProgress: Float = 0f,
    val difficultyScale: Float = 1f,
    val eliteWaveActive: Boolean = false,
    val eliteWarningTimer: Float = 0f,
    val bossMilestoneBannerTimer: Float = 0f,
    val recoveryBannerTimer: Float = 0f,
    val bossesDefeated: Int = 0,
    val nextBossWave: Int = 5,
)

@Immutable
data class EndlessSummarySnapshot(
    val survivalSeconds: Int,
    val waveReached: Int,
    val kills: Int,
    val eliteKills: Int,
    val bossesDefeated: Int,
    val level: Int,
    val weaponsEvolved: Int,
    val milestoneGoldGranted: Int,
    val runCompletionGoldGranted: Int,
    val newMilestonesClaimed: List<Int> = emptyList(),
    val isNewBestTime: Boolean = false,
    val isNewBestWave: Boolean = false,
    val isNewBestKills: Boolean = false,
    val isNewBestBosses: Boolean = false,
    val bestRecord: EndlessBestRecord = EndlessBestRecord(),
)

object EndlessMilestones {
    val waveRewards: Map<Int, Int> = linkedMapOf(
        5 to 120,
        10 to 200,
        15 to 280,
        20 to 400,
    )

    const val MAX_RUN_COMPLETION_GOLD = 80
    const val GOLD_PER_WAVE_CLEARED = 5

    fun completionGoldForWave(wave: Int): Int =
        ((wave.coerceAtLeast(1) - 1) * GOLD_PER_WAVE_CLEARED).coerceIn(0, MAX_RUN_COMPLETION_GOLD)
}
