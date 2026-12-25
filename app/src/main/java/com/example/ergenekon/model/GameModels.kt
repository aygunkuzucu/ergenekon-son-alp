package com.example.ergenekon.model

import androidx.compose.runtime.Immutable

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
    CHEST_REWARD,
    PAUSED,
    GAME_OVER,
}

enum class EnemyType {
    KARABURA,   // Fast shadow hound
    ALKARISI,   // Hovering turquoise steppe wraith
    GULYABANI,  // Armored iron-horned brute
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

@Immutable
data class SaveRecord(
    val bestTimeSeconds: Int = 0,
    val bestKills: Int = 0,
    val highestLevel: Int = 1,
    val totalRuns: Int = 0,
    val soundEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.TR,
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
    val language: AppLanguage = AppLanguage.TR,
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
