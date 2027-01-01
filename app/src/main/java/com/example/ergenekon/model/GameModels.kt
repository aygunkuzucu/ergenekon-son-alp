package com.example.ergenekon.model

import androidx.compose.runtime.Immutable
import com.example.ergenekon.engine.blessings.BlessingBadgeSnapshot
import com.example.ergenekon.engine.blessings.BlessingOption
import com.example.ergenekon.engine.blessings.SynergySnapshot
import com.example.ergenekon.engine.emanet.RegionalRelicBadgeSnapshot
import com.example.ergenekon.engine.emanet.RegionalRelicOption
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.curses.CursePhase
import com.example.ergenekon.engine.curses.RegionCurseDef
import com.example.ergenekon.engine.modes.EndlessBestRecord
import com.example.ergenekon.engine.modes.EndlessHudSnapshot
import com.example.ergenekon.engine.modes.EndlessSummarySnapshot
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialProgressSnapshot
import com.example.ergenekon.engine.modes.TrialResultSnapshot
import com.example.ergenekon.engine.classes.ClassBestRecord
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.ClassSkillHudSnapshot
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.engine.classes.MasteryTrialProgressSnapshot
import com.example.ergenekon.engine.classes.MasteryTrialResultSnapshot
import com.example.ergenekon.meta.MetaProgressionState
import com.example.ergenekon.meta.RunSummarySnapshot

enum class AppLanguage(val code: String) {
    TR("tr"),
    EN("en");

    companion object {
        fun fromCode(raw: String?): AppLanguage = when (raw?.lowercase()) {
            "tr" -> TR
            "en" -> EN
            else -> TR
        }
    }
}

enum class GamePhase {
    MAIN_MENU,
    PLAYING,
    LEVEL_UP,
    BLESSING_SELECT,
    RELIC_SELECT,
    CHEST_REWARD,
    STAGE_CLEAR,
    PAUSED,
    GAME_OVER,
}

enum class EnemyType {
    KARABURA,       // Fast shadow hound
    ALKARISI,       // Hovering turquoise steppe wraith
    GULYABANI,      // Armored iron-horned brute
    ROOT_STALKER,   // Region 1 (Kara Orman): sturdy thorny forest ambush hound
    FROST_HOUND,    // Region 2 (Buzul Yaylası): swift icy pack hunter
    STEPPE_RAIDER,  // Region 3 (Kızıl Bozkır): aggressive crimson vanguard warrior
    SHADOW_WRAITH,  // Region 4 (Erlik'in Gölgesi): relentless spectral guardian
    // Phase 9: Region 5 (Kül Dağları / Ashen Mountains)
    ASH_STALKER,
    MAGMA_BRUTE,
    EMBER_WRAITH,
    // Region 6 (Unutulmuş Bataklık / Forgotten Swamp)
    MIRE_LURKER,
    BOG_STALKER,
    PLAGUE_WRAITH,
    // Region 7 (Göklerin Tahtı / Throne of the Skies)
    STORM_SENTINEL,
    SKY_RAIDER,
    THUNDER_SPIRIT,
    // Region 8 (Erlik'in Tahtı / Throne of Erlik)
    ABYSS_GUARD,
    SOUL_DEVOURER,
    ERLIKS_CHOSEN,
}

enum class GemTier(val xpValue: Int) {
    TURQUOISE(14),
    GOLD(26),
    RADIANT(55),
}

enum class UpgradeType {
    ATTACK_DAMAGE,
    MOVE_SPEED,
    ATTACK_SPEED,
    MAX_HEALTH,
    SLASH_RANGE,
    PICKUP_MAGNET,
    WEAPON_UNLOCK,
    WEAPON_UPGRADE,
    PASSIVE_UPGRADE,
}

@Immutable
data class UpgradeOption(
    val id: String,
    val type: UpgradeType,
    val title: String,
    val subtitle: String,
    val statDelta: String,
    val rankLabel: String,
    val isCoreStat: Boolean = true,
    val targetId: String? = null,
    val accentHex: Long? = null,
    val isNew: Boolean = false,
    val isRecommended: Boolean = false,
    val isExistingUpgrade: Boolean = false,
)

@Immutable
data class WeaponBadgeSnapshot(
    val id: String,
    val displayName: String,
    val shortCode: String,
    val level: Int,
    val maxLevel: Int,
    val isEvolved: Boolean,
    val accentHex: Long,
)

@Immutable
data class PassiveBadgeSnapshot(
    val id: String,
    val displayName: String,
    val shortCode: String,
    val level: Int,
    val maxLevel: Int,
    val accentHex: Long,
)

@Immutable
data class ChestRewardSnapshot(
    val isEvolution: Boolean,
    val title: String,
    val subtitle: String,
    val baseWeaponName: String? = null,
    val passiveName: String? = null,
    val accentHex: Long = 0xFFF2C94C,
    val bonusLabel: String = "",
)

enum class MapChestArchetype {
    HP_ONLY,
    XP_ONLY,
    ITEM_ONLY,
    HP_XP,
    HP_ITEM,
    XP_ITEM,
    JACKPOT_ALL,
}

@Immutable
data class MapChestLootSnapshot(
    val chestId: Int,
    val archetype: MapChestArchetype,
    val healAmount: Int = 0,
    val xpAmount: Int = 0,
    val goldAmount: Int = 0,
    val item: GearItemDef? = null,
    val isNewItem: Boolean = false,
    val autoEquipped: Boolean = false,
    val isUpgrade: Boolean = false,
    val signature: String,
)

@Immutable
data class SaveRecord(
    val bestTimeSeconds: Int = 0,
    val bestKills: Int = 0,
    val highestLevel: Int = 1,
    val totalRuns: Int = 0,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.TR,
    val ownedItemIds: Set<String> = GearCatalog.defaultOwnedIds,
    val equippedGear: EquippedGear = EquippedGear(),
    val bestiaryStats: BestiaryStats = BestiaryStats(),
    val unlockedRegionIds: Set<String> = RegionCatalog.defaultUnlockedIds(),
    val completedRegionIds: Set<String> = emptySet(),
    val claimedFirstClearIds: Set<String> = emptySet(),
    val gold: Int = 0,
    val meta: MetaProgressionState = MetaProgressionState(),
    // Phase 12: Ancestors' Trials & Endless Survival persistence
    val completedTrialIds: Set<String> = emptySet(),
    val claimedTrialRewardIds: Set<String> = emptySet(),
    val trialBestTimes: Map<String, Int> = emptyMap(),
    val trialBestKills: Map<String, Int> = emptyMap(),
    val endlessBestRecord: EndlessBestRecord = EndlessBestRecord(),
    // Phase 13: Playable Hero Classes & Mastery persistence
    val selectedClassId: HeroClassId = HeroClassId.WARRIOR,
    val unlockedClassIds: Set<HeroClassId> = setOf(HeroClassId.WARRIOR),
    val classMasteryMap: Map<HeroClassId, ClassMasteryProgress> = emptyMap(),
    val classBestRecords: Map<HeroClassId, ClassBestRecord> = emptyMap(),
    // Phase 14: Mastery Trials, Legendary Skill Mods & Token Ledger
    val completedMasteryTrialIds: Set<String> = emptySet(),
    val claimedMasteryRewardIds: Set<String> = emptySet(),
    val masteryTrialBestTimes: Map<String, Int> = emptyMap(),
    val selectedLegendaryMods: Map<HeroClassId, LegendarySkillModId> = emptyMap(),
    val processedClassTokens: List<String> = emptyList(),
    // Phase 25: First-run tutorial completion & control customization persistence
    val tutorialCompleted: Boolean = false,
    val controlPreferences: ControlPreferences = ControlPreferences.DEFAULT,
)

@Immutable
data class RunStatsSnapshot(
    val damageLevel: Int = 1,
    val speedLevel: Int = 1,
    val attackSpeedLevel: Int = 1,
    val currentDamage: Int = 26,
    val currentMoveSpeed: Int = 205,
    val currentAttacksPerSec: Float = 1.28f,
)

@Immutable
data class GameUiState(
    val phase: GamePhase = GamePhase.MAIN_MENU,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val xp: Int = 0,
    val xpToNextLevel: Int = 45,
    val level: Int = 1,
    val elapsedSeconds: Float = 0f,
    val kills: Int = 0,
    val wave: Int = 1,
    val activeEnemies: Int = 0,
    val upgradeChoices: List<UpgradeOption> = emptyList(),
    val weapons: List<WeaponBadgeSnapshot> = emptyList(),
    val passives: List<PassiveBadgeSnapshot> = emptyList(),
    val chestReward: ChestRewardSnapshot? = null,
    val saveRecord: SaveRecord = SaveRecord(),
    val isNewBestTime: Boolean = false,
    val isNewBestKills: Boolean = false,
    val runStats: RunStatsSnapshot = RunStatsSnapshot(),
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.TR,
    val ownedItemIds: Set<String> = GearCatalog.defaultOwnedIds,
    val equippedGear: EquippedGear = EquippedGear(),
    val bestiaryStats: BestiaryStats = BestiaryStats(),
    val lastDroppedItems: List<GearItemDef> = emptyList(),
    val comboCount: Int = 0,
    val maxCombo: Int = 0,
    val comboTimerRatio: Float = 0f,
    val comboTier: Int = 0,
    val mapChestToast: MapChestLootSnapshot? = null,
    // Multi-stage progression & Boss state
    val stageNumber: Int = 1,
    val stageKills: Int = 0,
    val stageKillTarget: Int = 25,
    val bossActive: Boolean = false,
    val bossHp: Float = 0f,
    val bossMaxHp: Float = 0f,
    val bossBannerTimer: Float = 0f,
    val bossPhase: Int = 1,
    val bossPhaseBannerTimer: Float = 0f,
    val bossRecovering: Boolean = false,
    val bossIsDemirKurt: Boolean = false,
    val bossShieldActive: Boolean = false,
    val bossShieldHp: Float = 0f,
    val bossShieldMaxHp: Float = 0f,
    val bossInvulnerable: Boolean = false,
    val bossBurrowed: Boolean = false,
    val bossEchoCount: Int = 0,
    val bossProfile: BossProfile = BossProfile.DEMIR_KURT,
    val bossShieldBrokenFlash: Float = 0f,
    val bossConfirmPromptVisible: Boolean = false,
    val bossSummonAvailable: Boolean = false,
    val selectedRegionId: RegionId = RegionId.KARA_ORMAN,
    val unlockedRegionIds: Set<String> = RegionCatalog.defaultUnlockedIds(),
    val completedRegionIds: Set<String> = emptySet(),
    val gold: Int = 0,
    val clearedStageItems: List<GearItemDef> = emptyList(),
    val clearedStageGold: Int = 0,
    val clearedStageWasFirstClear: Boolean = false,
    val pendingStageItemCount: Int = 0,
    // Phase 7: Ancient Blessings, Synergies & Optional Region Curses (run-scoped, never permanently saved)
    val blessingChoices: List<BlessingOption> = emptyList(),
    val activeBlessings: List<BlessingBadgeSnapshot> = emptyList(),
    val activeSynergies: List<SynergySnapshot> = emptyList(),
    val spiritShieldHp: Float = 0f,
    val spiritShieldMaxHp: Float = 0f,
    val wolfInstinctActive: Boolean = false,
    val cursesEnabled: Boolean = false,
    val activeCurse: RegionCurseDef? = null,
    val cursePhase: CursePhase = CursePhase.INACTIVE,
    val curseWarningTimer: Float = 0f,
    // Phase 8: Permanent Hall of Ancestors & Run Summary state
    val meta: MetaProgressionState = MetaProgressionState(),
    val runSummary: RunSummarySnapshot? = null,
    val lastStandUsed: Boolean = false,
    // Phase 9: Eight-region campaign completion state
    val isCampaignFinalVictory: Boolean = false,
    // Phase 12: Game mode, Ancestors' Trials, and Endless Survival HUD/summary state
    val gameMode: GameMode = GameMode.CAMPAIGN,
    val isEndlessUnlocked: Boolean = false,
    val completedTrialIds: Set<String> = emptySet(),
    val claimedTrialRewardIds: Set<String> = emptySet(),
    val trialBestTimes: Map<String, Int> = emptyMap(),
    val trialBestKills: Map<String, Int> = emptyMap(),
    val activeTrialProgress: TrialProgressSnapshot? = null,
    val trialResult: TrialResultSnapshot? = null,
    val endlessBestRecord: EndlessBestRecord = EndlessBestRecord(),
    val endlessHud: EndlessHudSnapshot = EndlessHudSnapshot(),
    val endlessSummary: EndlessSummarySnapshot? = null,
    // Phase 13: Active Hero Class, mastery & skill HUD state
    val selectedClassId: HeroClassId = HeroClassId.WARRIOR,
    val unlockedClassIds: Set<HeroClassId> = setOf(HeroClassId.WARRIOR),
    val classMasteryMap: Map<HeroClassId, ClassMasteryProgress> = emptyMap(),
    val classBestRecords: Map<HeroClassId, ClassBestRecord> = emptyMap(),
    val classSkillHud: ClassSkillHudSnapshot = ClassSkillHudSnapshot(),
    val lastRunMasteryXp: Int = 0,
    // Phase 14: Mastery Trials & Legendary Skill Mods UI state
    val completedMasteryTrialIds: Set<String> = emptySet(),
    val claimedMasteryRewardIds: Set<String> = emptySet(),
    val masteryTrialBestTimes: Map<String, Int> = emptyMap(),
    val selectedLegendaryMods: Map<HeroClassId, LegendarySkillModId> = emptyMap(),
    val activeMasteryTrialProgress: MasteryTrialProgressSnapshot? = null,
    val masteryTrialResult: MasteryTrialResultSnapshot? = null,
    // Phase 25: Onboarding tutorial & control customization runtime state
    val tutorialCompleted: Boolean = false,
    val tutorialState: TutorialStateSnapshot = TutorialStateSnapshot(),
    val controlPreferences: ControlPreferences = ControlPreferences.DEFAULT,
    // Phase 29: Run-scoped Regional Relics (Bölgesel Emanetler)
    val relicChoices: List<RegionalRelicOption> = emptyList(),
    val activeRegionalRelics: List<RegionalRelicBadgeSnapshot> = emptyList(),
)

data class ArenaBrazier(
    val x: Float,
    val y: Float,
    val flickerOffset: Float,
)

data class ArenaObelisk(
    val x: Float,
    val y: Float,
    val variant: Int,
)

data class FloorRune(
    val x: Float,
    val y: Float,
    val symbolIndex: Int,
    val scale: Float,
)
