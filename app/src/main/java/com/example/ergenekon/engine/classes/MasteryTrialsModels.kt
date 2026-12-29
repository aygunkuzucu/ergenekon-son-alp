package com.example.ergenekon.engine.classes

import androidx.compose.runtime.Immutable
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.RegionId

/**
 * 12 mutually exclusive Legendary Skill Modifications (3 per class).
 * Only ONE modification may be equipped per class at any time.
 */
enum class LegendarySkillModId(
    val classId: HeroClassId,
    val accentHex: Long,
    val nameEn: String,
    val nameTr: String,
    val descEn: String,
    val descTr: String,
) {
    // WARRIOR — Shield Strike
    EARTHQUAKE(
        HeroClassId.WARRIOR, 0xFFF59E0B,
        "Earthquake", "Deprem",
        "+42% Shield Strike shockwave radius.",
        "Kalkan Darbesi şok dalgası menzili +%42.",
    ),
    IRON_REBOUND(
        HeroClassId.WARRIOR, 0xFF94A3B8,
        "Iron Rebound", "Demir Sekme",
        "Elite kills refund 25% of remaining cooldown.",
        "Elit öldürme kalan bekleme süresinin %25'ini iade eder.",
    ),
    ANCESTRAL_WALL(
        HeroClassId.WARRIOR, 0xFFD99B43,
        "Ancestral Wall", "Atalar Duvarı",
        "Gain +25% damage reduction for 3.0s after activation.",
        "Kullanımdan sonra 3.0 sn boyunca +%25 hasar azaltma.",
    ),

    // ARCHER — Eagle Shot
    THREE_EAGLES(
        HeroClassId.ARCHER, 0xFF10B981,
        "Three Eagles", "Üç Kartal",
        "Fires 2 additional flanking piercing arrows.",
        "2 ek delici kartal oku daha fırlatır.",
    ),
    MARKED_PREY(
        HeroClassId.ARCHER, 0xFF34D399,
        "Marked Prey", "İşaretli Av",
        "+45% Eagle Shot damage against the first target hit.",
        "İlk vurulan hedefe +%45 Kartal Atışı hasarı.",
    ),
    WIND_STEP(
        HeroClassId.ARCHER, 0xFF6EE7B7,
        "Wind Step", "Rüzgar Adımı",
        "Gain +24% move speed for 2.2s after firing.",
        "Atıştan sonra 2.2 sn boyunca +%24 hareket hızı.",
    ),

    // SHAMAN — Spirit Circle
    SPIRIT_ECHO(
        HeroClassId.SHAMAN, 0xFF22D3EE,
        "Spirit Echo", "Ruh Yankısı",
        "Adds +1.1s duration for an extra pulsing wave.",
        "Ek bir dalga için +1.1 sn süre ekler.",
    ),
    SOUL_BARRIER(
        HeroClassId.SHAMAN, 0xFF6366F1,
        "Soul Barrier", "Ruh Bariyeri",
        "+55% stronger Spirit Shield on activation (capped).",
        "Kullanımda +%55 daha güçlü Ruh Kalkanı (sınırlı).",
    ),
    ANCESTRAL_FLAME(
        HeroClassId.SHAMAN, 0xFF38BDF8,
        "Ancestral Flame", "Ata Alevi",
        "+38% Spirit Circle pulse area damage.",
        "Ruh Çemberi dalga alan hasarı +%38.",
    ),

    // BERSERKER — Blood Rush
    BLOOD_TRAIL(
        HeroClassId.BERSERKER, 0xFFDC2626,
        "Blood Trail", "Kan İzi",
        "Leaves damaging crimson bursts along the rush path.",
        "Atılım yolunda hasar veren kızıl patlamalar bırakır.",
    ),
    RAGING_HEART(
        HeroClassId.BERSERKER, 0xFFE11D48,
        "Raging Heart", "Öfkeli Kalp",
        "+12% extra rage damage cap below 30% HP (capped).",
        "%30 Can altında +%12 ek öfke hasar sınırı (sınırlı).",
    ),
    FINAL_SURGE(
        HeroClassId.BERSERKER, 0xFFFF4D6D,
        "Final Surge", "Son Hamle",
        "Elite kills refund 30% of remaining cooldown.",
        "Elit öldürme kalan bekleme süresinin %30'unu iade eder.",
    );

    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn

    companion object {
        fun fromName(raw: String?): LegendarySkillModId? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }

        fun forClass(classId: HeroClassId): List<LegendarySkillModId> =
            entries.filter { it.classId == classId }
    }
}

/**
 * 16 Class-Specific Mastery Trials (4 per class), each playable on 3 difficulty tiers.
 */
enum class MasteryTrialId(
    val classId: HeroClassId,
    val regionId: RegionId,
    val accentHex: Long,
) {
    // WARRIOR
    WARRIOR_IRON_WALL(HeroClassId.WARRIOR, RegionId.KARA_ORMAN, 0xFF94A3B8),
    WARRIOR_SHIELD_BREAKER(HeroClassId.WARRIOR, RegionId.BUZUL_YAYLASI, 0xFFD99B43),
    WARRIOR_LAST_GUARDIAN(HeroClassId.WARRIOR, RegionId.KIZIL_BOZKIR, 0xFFF59E0B),
    WARRIOR_UNBREAKABLE(HeroClassId.WARRIOR, RegionId.KUL_DAGLARI, 0xFFDC2626),

    // ARCHER
    ARCHER_EAGLE_EYE(HeroClassId.ARCHER, RegionId.KARA_ORMAN, 0xFF10B981),
    ARCHER_PIERCING_STORM(HeroClassId.ARCHER, RegionId.BUZUL_YAYLASI, 0xFF34D399),
    ARCHER_DISTANT_HUNTER(HeroClassId.ARCHER, RegionId.KIZIL_BOZKIR, 0xFF0F766E),
    ARCHER_PERFECT_HUNT(HeroClassId.ARCHER, RegionId.GOKLERIN_TAHTI, 0xFF6EE7B7),

    // SHAMAN
    SHAMAN_SPIRIT_WALKER(HeroClassId.SHAMAN, RegionId.KARA_ORMAN, 0xFF22D3EE),
    SHAMAN_ANCESTRAL_HEALING(HeroClassId.SHAMAN, RegionId.UNUTULMUS_BATAKLIK, 0xFF10B981),
    SHAMAN_SOUL_KEEPER(HeroClassId.SHAMAN, RegionId.ERLIKIN_GOLGESI, 0xFF6366F1),
    SHAMAN_SPIRIT_MASTER(HeroClassId.SHAMAN, RegionId.GOKLERIN_TAHTI, 0xFF67E8F9),

    // BERSERKER
    BERSERKER_BLOOD_RAGE(HeroClassId.BERSERKER, RegionId.KIZIL_BOZKIR, 0xFFE11D48),
    BERSERKER_UNSTOPPABLE(HeroClassId.BERSERKER, RegionId.KUL_DAGLARI, 0xFFDC2626),
    BERSERKER_LAST_BREATH(HeroClassId.BERSERKER, RegionId.ERLIKIN_GOLGESI, 0xFF9F1239),
    BERSERKER_RED_STORM(HeroClassId.BERSERKER, RegionId.ERLIKIN_TAHTI, 0xFFFF4D6D);

    fun rewardKey(difficulty: TrialDifficulty): String = "${name}_${difficulty.name}"

    companion object {
        fun fromName(raw: String?): MasteryTrialId? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }

        fun forClass(classId: HeroClassId): List<MasteryTrialId> =
            entries.filter { it.classId == classId }

        fun relicForClass(classId: HeroClassId): RelicId = when (classId) {
            HeroClassId.WARRIOR -> RelicId.TENGRIS_IRON_HEART
            HeroClassId.ARCHER -> RelicId.EAGLES_FEATHER
            HeroClassId.SHAMAN -> RelicId.SPIRIT_TOTEM
            HeroClassId.BERSERKER -> RelicId.CRIMSON_OATH
        }
    }
}

enum class MasteryObjectiveType {
    SURVIVE_TIME,
    DEFEAT_ELITES,
    DEFEAT_BOSS,
    CONSECUTIVE_CRITS,
    PIERCE_HITS,
    DISTANT_SURVIVE,
    CIRCLE_ACTIVE_TIME,
    RESTORE_HEALTH,
    HAZARD_SURVIVE_TIME,
    LOW_HP_DAMAGE,
    LOW_HP_SURVIVE_TIME,
}

@Immutable
data class MasteryTrialDefinition(
    val id: MasteryTrialId,
    val nameEn: String,
    val nameTr: String,
    val descEn: String,
    val descTr: String,
    val objectiveType: MasteryObjectiveType,
    val baseTarget: Int,
    val baseGoldReward: Int,
    val enemyDmgMult: Float = 1.0f,
    val enemyHpMult: Float = 1.0f,
    val eliteSpawnBonus: Float = 1.0f,
    val enableHazards: Boolean = false,
    val spawnsBoss: Boolean = false,
    val bossKillsThreshold: Int = 18,
    val timeLimitSec: Float = 120f,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn

    fun targetFor(difficulty: TrialDifficulty): Int = when (objectiveType) {
        MasteryObjectiveType.DEFEAT_BOSS -> 1
        MasteryObjectiveType.SURVIVE_TIME,
        MasteryObjectiveType.DISTANT_SURVIVE,
        MasteryObjectiveType.CIRCLE_ACTIVE_TIME,
        MasteryObjectiveType.HAZARD_SURVIVE_TIME,
        MasteryObjectiveType.LOW_HP_SURVIVE_TIME ->
            (baseTarget * (1f + (difficulty.tier - 1) * 0.25f)).toInt().coerceAtLeast(baseTarget)
        else ->
            (baseTarget * (1f + (difficulty.tier - 1) * 0.35f)).toInt().coerceAtLeast(baseTarget)
    }

    fun goldRewardFor(difficulty: TrialDifficulty): Int =
        (baseGoldReward * difficulty.rewardMult).toInt().coerceAtLeast(baseGoldReward)

    fun unitLabel(language: AppLanguage): String = when (objectiveType) {
        MasteryObjectiveType.SURVIVE_TIME,
        MasteryObjectiveType.DISTANT_SURVIVE,
        MasteryObjectiveType.CIRCLE_ACTIVE_TIME,
        MasteryObjectiveType.HAZARD_SURVIVE_TIME,
        MasteryObjectiveType.LOW_HP_SURVIVE_TIME -> if (language == AppLanguage.TR) "sn" else "s"
        MasteryObjectiveType.DEFEAT_ELITES -> if (language == AppLanguage.TR) "elit" else "elites"
        MasteryObjectiveType.DEFEAT_BOSS -> "boss"
        MasteryObjectiveType.CONSECUTIVE_CRITS -> if (language == AppLanguage.TR) "kritik" else "crits"
        MasteryObjectiveType.PIERCE_HITS -> if (language == AppLanguage.TR) "vuruş" else "hits"
        MasteryObjectiveType.RESTORE_HEALTH -> if (language == AppLanguage.TR) "Can" else "HP"
        MasteryObjectiveType.LOW_HP_DAMAGE -> if (language == AppLanguage.TR) "hsr" else "dmg"
    }

    fun formatProgress(current: Int, target: Int, language: AppLanguage): String =
        "$current / $target ${unitLabel(language)}"
}

object MasteryTrialCatalog {
    val trials: List<MasteryTrialDefinition> = listOf(
        // WARRIOR (4)
        MasteryTrialDefinition(
            id = MasteryTrialId.WARRIOR_IRON_WALL,
            nameEn = "Iron Wall", nameTr = "Demir Duvar",
            descEn = "Survive a high-damage enemy assault.",
            descTr = "Yüksek hasarlı düşman saldırısında hayatta kal.",
            objectiveType = MasteryObjectiveType.SURVIVE_TIME,
            baseTarget = 35, baseGoldReward = 140,
            enemyDmgMult = 1.35f, enemyHpMult = 1.15f, timeLimitSec = 90f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.WARRIOR_SHIELD_BREAKER,
            nameEn = "Shield Breaker", nameTr = "Kalkan Kıran",
            descEn = "Stagger and defeat elite enemies.",
            descTr = "Elit düşmanları sarsıp alt et.",
            objectiveType = MasteryObjectiveType.DEFEAT_ELITES,
            baseTarget = 3, baseGoldReward = 160,
            eliteSpawnBonus = 2.6f, enemyHpMult = 1.15f, timeLimitSec = 120f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.WARRIOR_LAST_GUARDIAN,
            nameEn = "Last Guardian", nameTr = "Son Muhafız",
            descEn = "Defeat a regional boss without falling.",
            descTr = "Düşmeden bir bölge boss'unu yen.",
            objectiveType = MasteryObjectiveType.DEFEAT_BOSS,
            baseTarget = 1, baseGoldReward = 210,
            spawnsBoss = true, bossKillsThreshold = 14, enemyHpMult = 1.18f, timeLimitSec = 180f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.WARRIOR_UNBREAKABLE,
            nameEn = "Unbreakable", nameTr = "Kırılmaz",
            descEn = "Survive relentless boosted-damage waves.",
            descTr = "Arttırılmış hasarlı dalgalarda ayakta kal.",
            objectiveType = MasteryObjectiveType.SURVIVE_TIME,
            baseTarget = 45, baseGoldReward = 240,
            enemyDmgMult = 1.55f, enemyHpMult = 1.25f, eliteSpawnBonus = 1.8f, timeLimitSec = 120f,
        ),

        // ARCHER (4)
        MasteryTrialDefinition(
            id = MasteryTrialId.ARCHER_EAGLE_EYE,
            nameEn = "Eagle Eye", nameTr = "Kartal Gözü",
            descEn = "Land critical hits with steppe precision.",
            descTr = "Bozkır nişancılığıyla kritik vuruşlar yap.",
            objectiveType = MasteryObjectiveType.CONSECUTIVE_CRITS,
            baseTarget = 6, baseGoldReward = 140,
            enemyHpMult = 1.15f, timeLimitSec = 120f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.ARCHER_PIERCING_STORM,
            nameEn = "Piercing Storm", nameTr = "Delici Fırtına",
            descEn = "Hit enemies with Eagle Shot piercing strikes.",
            descTr = "Kartal Atışı delici oklarıyla düşmanları vur.",
            objectiveType = MasteryObjectiveType.PIERCE_HITS,
            baseTarget = 8, baseGoldReward = 165,
            enemyHpMult = 1.10f, timeLimitSec = 120f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.ARCHER_DISTANT_HUNTER,
            nameEn = "Distant Hunter", nameTr = "Uzak Avcı",
            descEn = "Keep enemies at least 150 units away while surviving.",
            descTr = "Hayatta kalırken düşmanları en az 150 birim uzakta tut.",
            objectiveType = MasteryObjectiveType.DISTANT_SURVIVE,
            baseTarget = 25, baseGoldReward = 185,
            enemyDmgMult = 1.20f, timeLimitSec = 110f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.ARCHER_PERFECT_HUNT,
            nameEn = "Perfect Hunt", nameTr = "Kusursuz Av",
            descEn = "Defeat a fierce boss with the Archer.",
            descTr = "Okçu ile güçlü bir boss'u alt et.",
            objectiveType = MasteryObjectiveType.DEFEAT_BOSS,
            baseTarget = 1, baseGoldReward = 230,
            spawnsBoss = true, bossKillsThreshold = 14, enemyHpMult = 1.22f, timeLimitSec = 180f,
        ),

        // SHAMAN (4)
        MasteryTrialDefinition(
            id = MasteryTrialId.SHAMAN_SPIRIT_WALKER,
            nameEn = "Spirit Walker", nameTr = "Ruh Yürüyeni",
            descEn = "Keep Spirit Circle active during battle.",
            descTr = "Savaşta Ruh Çemberi'ni aktif tut.",
            objectiveType = MasteryObjectiveType.CIRCLE_ACTIVE_TIME,
            baseTarget = 10, baseGoldReward = 145,
            enemyHpMult = 1.10f, timeLimitSec = 120f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.SHAMAN_ANCESTRAL_HEALING,
            nameEn = "Ancestral Healing", nameTr = "Ata Şifası",
            descEn = "Restore health using spirits and shrines.",
            descTr = "Ruhlarla ve iksirlerle can yenile.",
            objectiveType = MasteryObjectiveType.RESTORE_HEALTH,
            baseTarget = 24, baseGoldReward = 170,
            enemyDmgMult = 1.18f, timeLimitSec = 120f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.SHAMAN_SOUL_KEEPER,
            nameEn = "Soul Keeper", nameTr = "Ruh Bekçisi",
            descEn = "Endure dark hazard encounters.",
            descTr = "Karanlık tehlike alanlarına dayan.",
            objectiveType = MasteryObjectiveType.HAZARD_SURVIVE_TIME,
            baseTarget = 32, baseGoldReward = 195,
            enableHazards = true, enemyDmgMult = 1.22f, timeLimitSec = 110f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.SHAMAN_SPIRIT_MASTER,
            nameEn = "Spirit Master", nameTr = "Ruh Ustası",
            descEn = "Defeat a boss while channeling Spirit magic.",
            descTr = "Ruh büyüsüyle bir boss'u alt et.",
            objectiveType = MasteryObjectiveType.DEFEAT_BOSS,
            baseTarget = 1, baseGoldReward = 235,
            spawnsBoss = true, bossKillsThreshold = 14, enemyHpMult = 1.20f, timeLimitSec = 180f,
        ),

        // BERSERKER (4)
        MasteryTrialDefinition(
            id = MasteryTrialId.BERSERKER_BLOOD_RAGE,
            nameEn = "Blood Rage", nameTr = "Kan Öfkesi",
            descEn = "Deal heavy damage while at or below 40% HP.",
            descTr = "%40 Can veya altındayken yoğun hasar ver.",
            objectiveType = MasteryObjectiveType.LOW_HP_DAMAGE,
            baseTarget = 220, baseGoldReward = 150,
            enemyDmgMult = 1.15f, timeLimitSec = 120f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.BERSERKER_UNSTOPPABLE,
            nameEn = "Unstoppable", nameTr = "Durdurulamaz",
            descEn = "Crush elite foes through relentless fury.",
            descTr = "Öfkeli saldırılarla elit düşmanları ez.",
            objectiveType = MasteryObjectiveType.DEFEAT_ELITES,
            baseTarget = 4, baseGoldReward = 175,
            eliteSpawnBonus = 2.8f, enemyDmgMult = 1.15f, timeLimitSec = 120f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.BERSERKER_LAST_BREATH,
            nameEn = "Last Breath", nameTr = "Son Nefes",
            descEn = "Survive while at or below 45% HP.",
            descTr = "%45 Can veya altındayken hayatta kal.",
            objectiveType = MasteryObjectiveType.LOW_HP_SURVIVE_TIME,
            baseTarget = 12, baseGoldReward = 200,
            enemyDmgMult = 1.25f, timeLimitSec = 120f,
        ),
        MasteryTrialDefinition(
            id = MasteryTrialId.BERSERKER_RED_STORM,
            nameEn = "Red Storm", nameTr = "Kızıl Fırtına",
            descEn = "Complete a fierce boss encounter as Berserker.",
            descTr = "Bozkır Savaşçısı ile boss savaşını tamamla.",
            objectiveType = MasteryObjectiveType.DEFEAT_BOSS,
            baseTarget = 1, baseGoldReward = 245,
            spawnsBoss = true, bossKillsThreshold = 14, enemyHpMult = 1.25f, timeLimitSec = 180f,
        ),
    )

    private val byId = trials.associateBy { it.id }

    fun get(id: MasteryTrialId): MasteryTrialDefinition = byId.getValue(id)

    fun forClass(classId: HeroClassId): List<MasteryTrialDefinition> =
        trials.filter { it.id.classId == classId }
}

@Immutable
data class MasteryTrialProgressSnapshot(
    val trialId: MasteryTrialId,
    val difficulty: TrialDifficulty,
    val currentValue: Int,
    val targetValue: Int,
    val elapsedSeconds: Float,
    val timeLimitSeconds: Float,
    val completed: Boolean = false,
    val failed: Boolean = false,
) {
    val ratio: Float
        get() = if (targetValue > 0) (currentValue.toFloat() / targetValue.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class MasteryTrialResultSnapshot(
    val trialId: MasteryTrialId,
    val classId: HeroClassId,
    val difficulty: TrialDifficulty,
    val succeeded: Boolean,
    val progressValue: Int,
    val targetValue: Int,
    val elapsedSeconds: Int,
    val wasFirstClear: Boolean,
    val grantedGold: Int,
    val unlockedClassRelicId: RelicId? = null,
)

/**
 * Deterministic runtime tracker for an active Class Mastery Trial.
 * Zero per-frame allocations.
 */
class MasteryTrialController {
    var activeTrial: MasteryTrialDefinition? = null
        private set
    var activeDifficulty: TrialDifficulty = TrialDifficulty.STANDARD
        private set
    var targetValue: Int = 1
        private set
    var progressFloat: Float = 0f
        private set
    var elapsedSeconds: Float = 0f
        private set
    var kills: Int = 0
        private set
    var elitesKilled: Int = 0
        private set
    var bossSpawned: Boolean = false
        private set
    var bossDefeated: Boolean = false
        private set
    var completed: Boolean = false
        private set
    var failed: Boolean = false
        private set

    val isActive: Boolean get() = activeTrial != null
    val enemyDamageMultiplier: Float
        get() = (activeTrial?.enemyDmgMult ?: 1f) * activeDifficulty.dmgMult
    val enemyHpMultiplier: Float
        get() = (activeTrial?.enemyHpMult ?: 1f) * activeDifficulty.hpMult
    val enemySpeedMultiplier: Float
        get() = activeDifficulty.speedMult
    val eliteSpawnMultiplier: Float
        get() = activeTrial?.eliteSpawnBonus ?: 1f
    val hazardsForcedOn: Boolean
        get() = activeTrial?.enableHazards == true

    fun start(trialId: MasteryTrialId, difficulty: TrialDifficulty) {
        val def = MasteryTrialCatalog.get(trialId)
        activeTrial = def
        activeDifficulty = difficulty
        targetValue = def.targetFor(difficulty)
        progressFloat = 0f
        elapsedSeconds = 0f
        kills = 0
        elitesKilled = 0
        bossSpawned = false
        bossDefeated = false
        completed = false
        failed = false
    }

    fun clear() {
        activeTrial = null
        progressFloat = 0f
        elapsedSeconds = 0f
        kills = 0
        elitesKilled = 0
        bossSpawned = false
        bossDefeated = false
        completed = false
        failed = false
    }

    fun shouldSpawnBoss(): Boolean {
        val def = activeTrial ?: return false
        return def.spawnsBoss && !bossSpawned && !completed && !failed && kills >= def.bossKillsThreshold
    }

    fun markBossSpawned() {
        bossSpawned = true
    }

    fun recordKills(killsDelta: Int, elitesDelta: Int) {
        if (activeTrial == null || completed || failed) return
        kills += killsDelta.coerceAtLeast(0)
        elitesKilled += elitesDelta.coerceAtLeast(0)
        if (activeTrial?.objectiveType == MasteryObjectiveType.DEFEAT_ELITES) {
            progressFloat = elitesKilled.toFloat()
            checkCompletion()
        }
    }

    fun recordBossDefeated() {
        if (activeTrial == null || completed || failed) return
        bossDefeated = true
        if (activeTrial?.objectiveType == MasteryObjectiveType.DEFEAT_BOSS) {
            progressFloat = 1f
            completed = true
        }
    }

    fun recordCritHit() {
        if (activeTrial?.objectiveType != MasteryObjectiveType.CONSECUTIVE_CRITS || completed || failed) return
        progressFloat += 1f
        checkCompletion()
    }

    fun recordPierceHit() {
        if (activeTrial?.objectiveType != MasteryObjectiveType.PIERCE_HITS || completed || failed) return
        progressFloat += 1f
        checkCompletion()
    }

    fun recordHealthRestored(amount: Float) {
        if (activeTrial?.objectiveType != MasteryObjectiveType.RESTORE_HEALTH || completed || failed) return
        if (amount > 0f && amount.isFinite()) {
            progressFloat += amount
            checkCompletion()
        }
    }

    fun recordLowHpDamage(amount: Float) {
        if (activeTrial?.objectiveType != MasteryObjectiveType.LOW_HP_DAMAGE || completed || failed) return
        if (amount > 0f && amount.isFinite()) {
            progressFloat += amount
            checkCompletion()
        }
    }

    fun tick(
        dt: Float,
        spiritCircleActive: Boolean,
        nearestEnemyDist: Float,
        playerHpRatio: Float,
    ) {
        val def = activeTrial ?: return
        if (completed || failed || dt <= 0f || !dt.isFinite()) return
        elapsedSeconds += dt

        when (def.objectiveType) {
            MasteryObjectiveType.SURVIVE_TIME -> progressFloat += dt
            MasteryObjectiveType.HAZARD_SURVIVE_TIME -> progressFloat += dt
            MasteryObjectiveType.DISTANT_SURVIVE -> {
                if (nearestEnemyDist >= 150f) progressFloat += dt
            }
            MasteryObjectiveType.CIRCLE_ACTIVE_TIME -> {
                if (spiritCircleActive) progressFloat += dt
            }
            MasteryObjectiveType.LOW_HP_SURVIVE_TIME -> {
                if (playerHpRatio <= 0.45f) progressFloat += dt
            }
            else -> Unit
        }
        checkCompletion()
        if (!completed && def.timeLimitSec > 0f && elapsedSeconds >= def.timeLimitSec) {
            failed = true
        }
    }

    fun markFailed() {
        if (activeTrial != null && !completed) {
            failed = true
        }
    }

    private fun checkCompletion() {
        if (progressFloat + 0.001f >= targetValue.toFloat()) {
            progressFloat = targetValue.toFloat()
            completed = true
        }
    }

    fun snapshot(): MasteryTrialProgressSnapshot? {
        val def = activeTrial ?: return null
        return MasteryTrialProgressSnapshot(
            trialId = def.id,
            difficulty = activeDifficulty,
            currentValue = progressFloat.toInt().coerceIn(0, targetValue),
            targetValue = targetValue,
            elapsedSeconds = elapsedSeconds,
            timeLimitSeconds = def.timeLimitSec,
            completed = completed,
            failed = failed,
        )
    }
}
