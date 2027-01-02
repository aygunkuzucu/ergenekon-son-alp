package com.example.ergenekon.engine

import androidx.compose.ui.graphics.Color
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.blessings.BlessingOption
import com.example.ergenekon.engine.blessings.BlessingSystem
import com.example.ergenekon.engine.emanet.RegionalRelicCaps
import com.example.ergenekon.engine.emanet.RegionalRelicOption
import com.example.ergenekon.engine.emanet.RegionalRelicSystem
import com.example.ergenekon.engine.boss.BossCallbacks
import com.example.ergenekon.engine.boss.BossController
import com.example.ergenekon.engine.boss.BossEffectMotif
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.BossPresentationCatalog
import com.example.ergenekon.engine.boss.BossPresentationSpec
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.boss.DemirKurtConfig
import com.example.ergenekon.engine.curses.RegionCurseSystem
import com.example.ergenekon.engine.hazards.HazardCallbacks
import com.example.ergenekon.engine.hazards.HazardSystem
import com.example.ergenekon.engine.modes.EndlessDirector
import com.example.ergenekon.engine.modes.EndlessHudSnapshot
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialController
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.engine.modes.TrialProgressSnapshot
import com.example.ergenekon.engine.classes.ClassAbilityController
import com.example.ergenekon.engine.classes.ClassEffectiveModifiers
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.ClassMasterySystem
import com.example.ergenekon.engine.classes.ClassSkillHudSnapshot
import com.example.ergenekon.engine.classes.ClassSkillId
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.engine.classes.MasteryTrialController
import com.example.ergenekon.engine.classes.MasteryTrialId
import com.example.ergenekon.engine.classes.MasteryTrialProgressSnapshot
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.engine.weapons.WeaponManager
import com.example.ergenekon.meta.PermanentModifiers
import com.example.ergenekon.model.ArenaBrazier
import com.example.ergenekon.model.ArenaObelisk
import com.example.ergenekon.model.BestiaryStats
import com.example.ergenekon.model.ChestRewardSnapshot
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.FloorRune
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GearBonuses
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.HazardKind
import com.example.ergenekon.model.MapChestLootSnapshot
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionDefinition
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.RunStatsSnapshot
import com.example.ergenekon.model.StageCatalog
import com.example.ergenekon.model.StageDef
import com.example.ergenekon.model.UpgradeOption
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import java.util.UUID

/**
 * Decoupled 2D game simulation engine for ERGENEKON – SON ALP.
 * Coordinates Player, EnemySystem, EnemySpawner, WeaponSystem, CombatSystem,
 * ExperienceSystem, Camera smoothing, Arena landmarks, and pooled visual effects.
 */
class GameEngine(
    private val soundEngine: SoundPlayer,
    private val random: Random = Random.Default,
) {
    val player = PlayerEntity()
    val enemySystem = EnemySystem()
    val enemySpawner = EnemySpawner(random = random)
    val weaponSystem = WeaponSystem()
    val weaponManager = WeaponManager(random = random)
    val mapChestSystem = MapChestSystem(random = random)
    val bossController = BossController(random = random)
    val hazardSystem = HazardSystem(random = random)
    val combatSystem = CombatSystem(random = random)
    val experienceSystem = ExperienceSystem(random = random)
    val blessingSystem = BlessingSystem(random = random)
    val regionalRelicSystem = RegionalRelicSystem(random = random)
    val regionCurseSystem = RegionCurseSystem()
    // Phase 12: Replayable game modes (zero-allocation directors)
    var gameMode: GameMode = GameMode.CAMPAIGN
        private set
    val trialController = TrialController()
    val endlessDirector = EndlessDirector()
    private var endlessBossActiveRegionId: RegionId? = null
    private var shadowZoneTimerTrial: Float = 6.5f
    var blessingMilestonesEnabled: Boolean = true
    var cursesEnabled: Boolean = false
        private set
    private var lastOfferedBlessingLevel: Int = 0
    private var currentEquippedGear: EquippedGear = EquippedGear()

    // Phase 8: Strictly separate permanent Hall of Ancestors modifiers (reused in-place)
    val permanentModifiers = PermanentModifiers()
    private var permanentRegenRemainder: Float = 0f
    var runBossesDefeated: Int = 0
        private set
    var runRegionsCleared: Int = 0
        private set
    val runEvolvedWeaponIds: LinkedHashSet<String> = LinkedHashSet()

    // Phase 13: Playable Hero Classes, Mastery modifiers & zero-allocation Active Skill controller
    var activeHeroClassId: HeroClassId = HeroClassId.WARRIOR
        private set
    var activeLegendaryMod: LegendarySkillModId? = null
        private set
    val classModifiers = ClassEffectiveModifiers()
    val classAbilityController = ClassAbilityController(random = random)
    val masteryTrialController = MasteryTrialController()
    private var masteryTrialCompleteDispatched: Boolean = false
    private var shadowZoneTimerMastery: Float = 6.5f
    var currentRunToken: String = ""
        private set
    private var runSequenceCounter: Long = 0L

    val enemyPool = ObjectPool(GameConfig.MAX_ACTIVE_ENEMIES) { EnemyEntity() }
    val gemPool = ObjectPool(GameConfig.MAX_ACTIVE_GEMS) { XpGem() }
    val particlePool = ObjectPool(GameConfig.MAX_ACTIVE_PARTICLES) { Particle() }
    val damageTextPool = ObjectPool(GameConfig.MAX_ACTIVE_DAMAGE_TEXTS) { DamageText() }
    val impactRingPool = ObjectPool(MAX_IMPACT_RINGS) { ImpactRing() }

    // Camera state smoothly tracks Alp with subtle screen shake
    var cameraX: Float = 0f
    var cameraY: Float = 0f
    var screenShake: Float = 0f
    var worldTime: Float = 0f

    // Action combat feel: brief hitstop & radial impact flash
    var hitstopTimer: Float = 0f
        private set
    private var hitstopCooldown: Float = 0f
    var impactFlashAlpha: Float = 0f
        private set
    var impactFlashColor: Color = COLOR_GOLD
        private set

    // Combo system
    var comboCount: Int = 0
        private set
    var maxCombo: Int = 0
        private set
    var comboTimer: Float = 0f
        private set
    val comboTimerRatio: Float
        get() = (comboTimer / COMBO_DURATION_SEC).coerceIn(0f, 1f)
    val comboTier: Int
        get() = computeComboTier(comboCount)
    val comboDamageMultiplier: Float
        get() = 1f + comboTier * 0.05f

    // Run metrics
    var elapsedSeconds: Float = 0f
    var kills: Int = 0
    private var runKaraburaKills: Int = 0
    private var runAlkarisiKills: Int = 0
    private var runGulyabaniKills: Int = 0
    private var runRootStalkerKills: Int = 0
    private var runFrostHoundKills: Int = 0
    private var runSteppeRaiderKills: Int = 0
    private var runShadowWraithKills: Int = 0
    private var runAshStalkerKills: Int = 0
    private var runMagmaBruteKills: Int = 0
    private var runEmberWraithKills: Int = 0
    private var runMireLurkerKills: Int = 0
    private var runBogStalkerKills: Int = 0
    private var runPlagueWraithKills: Int = 0
    private var runStormSentinelKills: Int = 0
    private var runSkyRaiderKills: Int = 0
    private var runThunderSpiritKills: Int = 0
    private var runAbyssGuardKills: Int = 0
    private var runSoulDevourerKills: Int = 0
    private var runErliksChosenKills: Int = 0
    var runEliteKills: Int = 0
        private set
    private var equippedBonuses: GearBonuses = GearBonuses()
    private var ownedItemIdsSnapshot: Set<String> = GearCatalog.defaultOwnedIds

    // Multi-stage progression & Boss fight state
    var currentStage: Int = 1
        private set
    val currentStageDef: StageDef
        get() = StageCatalog.forStage(currentStage)
    val currentRegion: RegionDefinition
        get() = RegionCatalog.forStage(currentStage)
    var stageKills: Int = 0
        private set
    val stageKillTarget: Int
        get() = currentStageDef.killTarget
    var bossSpawned: Boolean = false
        private set
    var bossPromptPending: Boolean = false
        private set
    var bossSummonDeferred: Boolean = false
        private set
    var activeBossHp: Float = 0f
        private set
    var activeBossMaxHp: Float = 0f
        private set
    var bossBannerTimer: Float = 0f
        private set
    private var stageClearPending: Boolean = false
    private var stageClearDispatched: Boolean = false
    var bossDefeatPending: Boolean = false
        private set
    private var bossDefeatDispatched: Boolean = false
    private var bossDefeatShouldClearStage: Boolean = false
    var bossDefeatTotalDuration: Float = 0f
        private set
    var bossDefeatMotif: BossEffectMotif? = null
        private set
    val isBossDefeatActive: Boolean
        get() = bossDefeatPending && bossDefeatTimer > 0f
    val isBossPhaseTransitioning: Boolean
        get() = bossController.isPhaseTransitioning
    val isBossActive: Boolean
        get() = bossSpawned && activeBossHp > 0f && !stageClearPending && !bossDefeatPending
    val bossPhaseNumber: Int
        get() = bossController.phase.number
    val bossPhaseBannerTimer: Float
        get() = bossController.phaseBannerTimer
    val isBossRecovering: Boolean
        get() = bossController.isRecovering
    val isDemirKurtBoss: Boolean
        get() = bossController.isDemirKurtEncounter
    val isBossShieldActive: Boolean
        get() = bossController.isShieldActive
    val bossShieldHp: Float
        get() = bossController.shieldHp
    val bossShieldMaxHp: Float
        get() = bossController.shieldMaxHp
    val isBossBurrowed: Boolean
        get() = bossController.isBurrowed
    val isBossInvulnerable: Boolean
        get() = bossController.isInvulnerable
    val bossEchoCount: Int
        get() = bossController.activeEchoCount
    val activeBossProfile: BossProfile
        get() = bossController.profile
    var bossEntranceDispatched: Boolean = false
        private set
    var bossDefeatTimer: Float = 0f
        private set
    var bossDefeatX: Float = 0f
        private set
    var bossDefeatY: Float = 0f
        private set
    var bossShieldBrokenFlash: Float = 0f
        private set
    private var bossLastPhaseAnnounced: Int = 1
    private var bossBlockedFeedbackCooldown: Float = 0f

    var phase: GamePhase = GamePhase.MAIN_MENU
        private set
    var pendingChoices: List<UpgradeOption> = emptyList()
        private set
    var pendingBlessingChoices: List<BlessingOption> = emptyList()
        private set
    var pendingRelicChoices: List<RegionalRelicOption> = emptyList()
        private set
    private var relicDraftShownForStage: Boolean = false
    private var relicDraftClaimedForStage: Boolean = false
    private var pendingStageClearAfterLevelUps: Boolean = false
    var pendingChestReward: ChestRewardSnapshot? = null
        private set

    // Movement input vector (-1..1) fed by virtual joystick or hardware WASD/arrows
    var moveInputX: Float = 0f
    var moveInputY: Float = 0f

    // Deterministic ancient Turkic valley landmarks
    val braziers: List<ArenaBrazier> = buildBraziers()
    val obelisks: List<ArenaObelisk> = buildObelisks()
    val floorRunes: List<FloorRune> = buildFloorRunes()

    private var onGameOverCallback: ((timeSeconds: Int, kills: Int, level: Int) -> Unit)? = null
    private var onLevelUpCallback: ((choices: List<UpgradeOption>) -> Unit)? = null
    private var onChestRewardCallback: ((reward: ChestRewardSnapshot) -> Unit)? = null
    private var onMapChestLootCallback: ((loot: MapChestLootSnapshot) -> Unit)? = null
    private var onStageClearCallback: ((stageNumber: Int) -> Unit)? = null
    private var onBlessingSelectCallback: ((choices: List<BlessingOption>) -> Unit)? = null
    private var onRelicSelectCallback: ((choices: List<RegionalRelicOption>) -> Unit)? = null
    private var onTrialCompleteCallback: ((trialId: TrialId, difficulty: TrialDifficulty, timeSeconds: Int, kills: Int, eliteKills: Int, bossDefeated: Boolean) -> Unit)? = null
    private var onMasteryTrialCompleteCallback: ((trialId: MasteryTrialId, difficulty: TrialDifficulty, succeeded: Boolean, progressValue: Int, targetValue: Int, timeSeconds: Int) -> Unit)? = null
    private var onEndlessGameOverCallback: ((timeSeconds: Int, wave: Int, kills: Int, eliteKills: Int, bossesDefeated: Int, level: Int, weaponsEvolved: Int) -> Unit)? = null
    private var gameOverDispatched: Boolean = false
    private var trialCompleteDispatched: Boolean = false

    // Pre-allocated callbacks object to avoid allocating every frame inside step()
    private val combatCallbacks = CombatSystem.CombatCallbacks(
        onEnemyHit = {
            if (activeHeroClassId != HeroClassId.WARRIOR && activeHeroClassId != HeroClassId.BERSERKER) {
                soundEngine.playHit()
            }
        },
        onEnemyKilled = { soundEngine.playKill() },
        onPlayerHurt = {
            blessingSystem.onPlayerDamaged(player)
            soundEngine.playHurt()
            triggerImpactFlash(COLOR_CRIMSON, 0.32f)
        },
        onScreenShake = { amount -> triggerScreenShake(amount) },
        onEliteKilled = { ex, ey ->
            classAbilityController.onEliteDefeated(player)
            handleEliteKillRelicReward()
            weaponManager.maybeSpawnChestFromElite(ex, ey, elapsedSeconds)
            triggerImpactFlash(COLOR_GOLD, 0.28f)
        },
        onBossKilled = { _, _ ->
            markBossDefeated()
        },
        onEnemyKilledWithInfo = { type, isElite ->
            recordBestiaryKill(type, isElite)
            recordComboKill()
        },
        onCritHit = {
            if (gameMode == GameMode.MASTERY_TRIAL) {
                masteryTrialController.recordCritHit()
            }
            if (regionalRelicSystem.onCritHit()) {
                weaponSystem.attackSpeedCooldownMultiplier = regionalRelicSystem.activeAttackCooldownMultiplier()
                if (regionalRelicSystem.furyJustActivated) {
                    regionalRelicSystem.furyJustActivated = false
                    impactRingPool.obtain()?.init(player.x, player.y, 12f, 52f, 3.5f, 0.22f, COLOR_CRIMSON, false)
                }
            }
            soundEngine.playCritHit()
            triggerImpactFlash(COLOR_GOLD, 0.14f)
        },
        onWarriorHeavyHit = { soundEngine.playWarriorHeavyHit() },
        onBerserkerStrike = { soundEngine.playBerserkerStrike() },
        onImpactRing = { x, y, fromR, toR, width, life, color, crossFlash ->
            impactRingPool.obtain()?.init(x, y, fromR, toR, width, life, color, crossFlash)
        },
        onHitstop = { duration -> requestHitstop(duration) },
        comboDamageMultiplier = { comboDamageMultiplier },
        bossIgnoreDamage = { enemy ->
            val ignored = bossController.shouldIgnoreDamage(enemy)
            if (ignored) emitBossBlockedFeedback(enemy)
            ignored
        },
        bossShieldAbsorb = { enemy, dmg -> bossController.absorbShieldDamage(enemy, dmg) },
        critChanceBonus = {
            blessingSystem.modifiers.critChanceBonus +
                permanentModifiers.critChanceBonusPct +
                classModifiers.critChanceBonus +
                classAbilityController.archerBonusCrit() +
                regionalRelicSystem.modifiers.critChanceBonus
        },
        globalDamageMultiplier = {
            blessingSystem.modifiers.globalDamageMult *
                (1f + permanentModifiers.globalDamageBonusPct + permanentModifiers.swordMasteryPct) *
                classModifiers.meleeDamageMult *
                classAbilityController.berserkerRageMultiplier(player, classModifiers)
        },
        woundedDamageBonus = { blessingSystem.modifiers.woundedDamageBonus },
        slowedDamageBonus = { blessingSystem.modifiers.slowedDamageBonus },
        enemyContactDamageMultiplier = { effectiveEnemyDamageMultiplier() },
        onTargetHit = { enemyId -> classAbilityController.onArcherHitTarget(enemyId) },
        relicHitDamageMultiplier = { distSq, isElite, isBoss ->
            regionalRelicSystem.computeHitDamageMultiplier(distSq, isElite, isBoss)
        },
        onRelicSlashHit = { enemy, hitDamage ->
            val igniteRatio = regionalRelicSystem.modifiers.slashIgniteRatio
            if (igniteRatio > 0f && enemy.active && enemy.hp > 0f && hitDamage.isFinite() && hitDamage > 0f) {
                // Store raw burn DPS; WeaponManager.updateBurns applies emanetBurnDamageMult once.
                val burnDps = hitDamage * igniteRatio
                val burnDur = RegionalRelicCaps.SLASH_IGNITE_DURATION_SEC + regionalRelicSystem.modifiers.burnDurationBonus
                enemy.applyBurn(burnDps, burnDur)
                EffectsHelper.burstParticles(
                    particlePool, enemy.x, enemy.y - 6f, count = 2,
                    speedMin = 28f, speedMax = 75f,
                    colorA = COLOR_AMBER, colorB = COLOR_GOLD, size = 3.5f, random = random,
                )
            }
        },
        onRelicCloseKill = { distSq ->
            val healed = regionalRelicSystem.onCloseRangeKill(distSq, player)
            if (healed >= 1f) {
                damageTextPool.obtain()?.init(
                    spawnX = player.x,
                    spawnY = player.y - 26f,
                    valueText = "+${healed.toInt()}",
                    tint = COLOR_TURQUOISE,
                    crit = false,
                    random = random,
                )
            }
        },
    )

    init {
        weaponManager.onScreenShake = { amount -> triggerScreenShake(amount) }
        weaponManager.onEnemyKilledWithInfo = { type, isElite ->
            recordBestiaryKill(type, isElite)
            recordComboKill()
        }
        weaponManager.onEliteKilled = { _, _ ->
            classAbilityController.onEliteDefeated(player)
            handleEliteKillRelicReward()
            triggerImpactFlash(COLOR_GOLD, 0.28f)
        }
        weaponManager.onBossKilled = { _, _ ->
            markBossDefeated()
        }
        weaponManager.onWeaponEvolved = { id: WeaponId ->
            runEvolvedWeaponIds.add(id.name)
            syncBlessingModifiers()
        }
        weaponManager.bossIgnoreDamage = { enemy ->
            val ignored = bossController.shouldIgnoreDamage(enemy)
            if (ignored) emitBossBlockedFeedback(enemy)
            ignored
        }
        weaponManager.bossShieldAbsorb = { enemy, dmg -> bossController.absorbShieldDamage(enemy, dmg) }
        classAbilityController.onScreenShake = { amount -> triggerScreenShake(amount) }
        classAbilityController.onEnemyKilledWithInfo = { type, isElite ->
            recordBestiaryKill(type, isElite)
            recordComboKill()
        }
        classAbilityController.onEliteKilled = { ex, ey ->
            classAbilityController.onEliteDefeated(player)
            handleEliteKillRelicReward()
            weaponManager.maybeSpawnChestFromElite(ex, ey, elapsedSeconds)
            triggerImpactFlash(COLOR_GOLD, 0.28f)
        }
        classAbilityController.onBossKilled = { _, _ -> markBossDefeated() }
        classAbilityController.bossIgnoreDamage = { enemy ->
            val ignored = bossController.shouldIgnoreDamage(enemy)
            if (ignored) emitBossBlockedFeedback(enemy)
            ignored
        }
        classAbilityController.bossShieldAbsorb = { enemy, dmg -> bossController.absorbShieldDamage(enemy, dmg) }
        classAbilityController.globalDamageSupplier = {
            blessingSystem.modifiers.globalDamageMult *
                (1f + permanentModifiers.globalDamageBonusPct) *
                classAbilityController.berserkerRageMultiplier(player, classModifiers)
        }
        classAbilityController.regenMultiplierSupplier = { effectiveRegenMultiplier() }
        classAbilityController.onPierceHit = {
            if (gameMode == GameMode.MASTERY_TRIAL) {
                masteryTrialController.recordPierceHit()
            }
        }
        classAbilityController.onHealthRestored = { amount ->
            if (gameMode == GameMode.MASTERY_TRIAL) {
                masteryTrialController.recordHealthRestored(amount)
            }
        }
        classAbilityController.onLowHpDamage = { amount ->
            if (gameMode == GameMode.MASTERY_TRIAL) {
                masteryTrialController.recordLowHpDamage(amount)
            }
        }
        classAbilityController.onPlaySkillSound = { skillId ->
            when (skillId) {
                ClassSkillId.SHIELD_STRIKE -> soundEngine.playShieldStrike()
                ClassSkillId.EAGLE_SHOT -> soundEngine.playEagleShot()
                ClassSkillId.SPIRIT_CIRCLE -> soundEngine.playSpiritCircle()
                ClassSkillId.BLOOD_RUSH -> soundEngine.playBloodRush()
            }
        }
        classAbilityController.onPlayShamanShieldSound = { soundEngine.playShamanShield() }
        classAbilityController.onPlayBerserkerRageSound = { soundEngine.playBerserkerRage() }
        hazardSystem.callbacks = object : HazardCallbacks {
            override fun onHazardActivated(kind: HazardKind, x: Float, y: Float, radius: Float) {
                val color = when (kind) {
                    HazardKind.CURSED_ROOTS -> Color(0xFF10B981)
                    HazardKind.FROZEN_PATCH_AND_ERUPTION -> Color(0xFF7DD3FC)
                    HazardKind.DUST_FISSURE -> Color(0xFFF97316)
                    HazardKind.SHADOW_PULSE_ZONE -> Color(0xFFA855F7)
                    HazardKind.LAVA_FISSURE -> Color(0xFFFF6B35)
                    HazardKind.POISON_POOL_AND_ROOTS -> Color(0xFF22C55E)
                    HazardKind.LIGHTNING_STRIKE_ZONE -> Color(0xFF38BDF8)
                    HazardKind.SOUL_DRAIN_RING -> Color(0xFFDC2626)
                }
                impactRingPool.obtain()?.init(x, y, 14f, radius, 6f, 0.34f, color, false)
            }

            override fun onHazardHitPlayer(kind: HazardKind, damage: Float, x: Float, y: Float) {
                damageTextPool.obtain()?.init(
                    spawnX = player.x,
                    spawnY = player.y - 24f,
                    valueText = "-${damage.toInt()}",
                    tint = COLOR_CRIMSON_GOLD,
                    crit = true,
                    random = random,
                )
                blessingSystem.onPlayerDamaged(player)
                soundEngine.playHurt()
                triggerImpactFlash(COLOR_CRIMSON, 0.28f)
                triggerScreenShake(5.5f)
            }
        }
        bossController.callbacks = object : BossCallbacks {
            override fun onPhaseTransition(phase: BossPhase, x: Float, y: Float) {
                if (phase.number <= bossLastPhaseAnnounced || bossDefeatDispatched || stageClearPending) return
                bossLastPhaseAnnounced = phase.number
                val spec = BossPresentationCatalog.forProfile(bossController.profile)
                val flashColor = Color(spec.flashColorHex)
                EffectsHelper.burstBossMotif(
                    particlePool = particlePool,
                    impactRingPool = impactRingPool,
                    spec = spec,
                    x = x,
                    y = y,
                    particleCount = spec.phaseParticleCount,
                    speedScale = 1.05f,
                    sizeScale = 1.05f,
                    primaryRingEndRadius = 220f,
                    secondaryRingEndRadius = 145f,
                    ringWidth = 10f,
                    ringDuration = 0.50f,
                    includeRings = true,
                    random = random,
                )
                triggerImpactFlash(flashColor, spec.phaseFlashAlpha)
                triggerScreenShake(spec.phaseShiftShake)
                soundEngine.playBossPhaseShift()
            }

            override fun onChargeTelegraph(x: Float, y: Float, dirX: Float, dirY: Float) {
                soundEngine.playBossChargeWarn()
            }

            override fun onChargeStart(x: Float, y: Float, dirX: Float, dirY: Float) {
                impactRingPool.obtain()?.init(x, y, 16f, 80f, 5f, 0.24f, COLOR_CRIMSON, false)
            }

            override fun onChargeImpact(x: Float, y: Float) {
                impactRingPool.obtain()?.init(x, y, 14f, 96f, 6.5f, 0.28f, COLOR_GOLD, true)
                EffectsHelper.burstParticles(
                    pool = particlePool,
                    x = x,
                    y = y,
                    count = DemirKurtConfig.PARTICLES_CHARGE_IMPACT,
                    speedMin = 70f,
                    speedMax = 240f,
                    colorA = COLOR_GOLD,
                    colorB = COLOR_CRIMSON,
                    size = 5.5f,
                    random = random,
                )
                soundEngine.playBossChargeImpact()
            }

            override fun onShockwaveTelegraph(x: Float, y: Float, radius: Float) {
                soundEngine.playBossChargeWarn()
            }

            override fun onShockwaveDetonate(x: Float, y: Float, radius: Float) {
                impactRingPool.obtain()?.init(x, y, 22f, radius, 9f, 0.42f, COLOR_CRIMSON, true)
                EffectsHelper.burstParticles(
                    pool = particlePool,
                    x = x,
                    y = y,
                    count = DemirKurtConfig.PARTICLES_SHOCKWAVE,
                    speedMin = 100f,
                    speedMax = 290f,
                    colorA = COLOR_CRIMSON,
                    colorB = COLOR_GOLD,
                    size = 6.5f,
                    random = random,
                )
                soundEngine.playBossShockwave()
            }

            override fun onPounceTelegraph(targetX: Float, targetY: Float, radius: Float) {
                soundEngine.playBossChargeWarn()
            }

            override fun onPounceLaunch(x: Float, y: Float) {
                impactRingPool.obtain()?.init(x, y, 18f, 90f, 5f, 0.26f, COLOR_GOLD, false)
                soundEngine.playBossPounce()
            }

            override fun onPounceLand(x: Float, y: Float, radius: Float) {
                impactRingPool.obtain()?.init(x, y, 18f, radius, 10f, 0.38f, COLOR_GOLD, true)
                EffectsHelper.burstParticles(
                    pool = particlePool,
                    x = x,
                    y = y,
                    count = DemirKurtConfig.PARTICLES_POUNCE_IMPACT,
                    speedMin = 110f,
                    speedMax = 310f,
                    colorA = COLOR_GOLD,
                    colorB = COLOR_CRIMSON,
                    size = 7f,
                    random = random,
                )
                soundEngine.playBossShockwave()
            }

            override fun onBossHitPlayer(damage: Float, hitX: Float, hitY: Float) {
                damageTextPool.obtain()?.init(
                    spawnX = player.x,
                    spawnY = player.y - 24f,
                    valueText = "-${damage.toInt()}",
                    tint = COLOR_CRIMSON_GOLD,
                    crit = true,
                    random = random,
                )
                EffectsHelper.burstParticles(
                    pool = particlePool,
                    x = player.x,
                    y = player.y,
                    count = 12,
                    speedMin = 70f,
                    speedMax = 210f,
                    colorA = COLOR_CRIMSON,
                    colorB = COLOR_GOLD,
                    size = 5.5f,
                    random = random,
                )
                blessingSystem.onPlayerDamaged(player)
                soundEngine.playHurt()
                triggerImpactFlash(COLOR_CRIMSON, 0.36f)
            }

            override fun onIceVolleyFire(x: Float, y: Float, count: Int) {
                impactRingPool.obtain()?.init(x, y, 18f, 96f, 5.5f, 0.28f, COLOR_ICE, false)
                soundEngine.playArrowLaunch()
            }

            override fun onFrostBurstDetonate(x: Float, y: Float, radius: Float) {
                impactRingPool.obtain()?.init(x, y, 20f, radius, 9f, 0.42f, COLOR_ICE, true)
                EffectsHelper.burstParticles(
                    particlePool, x, y, count = 20, speedMin = 80f, speedMax = 260f,
                    colorA = COLOR_ICE, colorB = COLOR_TURQUOISE, size = 6f, random = random,
                )
                soundEngine.playBossShockwave()
            }

            override fun onIceShieldActivated(x: Float, y: Float, shieldHp: Float) {
                impactRingPool.obtain()?.init(x, y, 24f, 110f, 7f, 0.42f, COLOR_ICE, true)
                soundEngine.playBossPhaseShift()
            }

            override fun onIceShieldBroken(x: Float, y: Float) {
                bossShieldBrokenFlash = 0.65f
                val spec = BossPresentationCatalog.forProfile(bossController.profile)
                EffectsHelper.burstBossMotif(
                    particlePool = particlePool,
                    impactRingPool = impactRingPool,
                    spec = spec,
                    x = x,
                    y = y,
                    particleCount = 24,
                    speedScale = 1.12f,
                    sizeScale = 1.08f,
                    primaryRingEndRadius = 175f,
                    secondaryRingEndRadius = 125f,
                    ringWidth = 10f,
                    ringDuration = 0.48f,
                    includeRings = true,
                    random = random,
                )
                triggerImpactFlash(Color(spec.secondaryColorHex), 0.24f)
                soundEngine.playBossShieldBreak()
            }

            override fun onBurrowStart(x: Float, y: Float) {
                impactRingPool.obtain()?.init(x, y, 16f, 88f, 6f, 0.34f, COLOR_CRIMSON, false)
                soundEngine.playBossChargeWarn()
            }

            override fun onBurrowSlam(x: Float, y: Float, radius: Float) {
                impactRingPool.obtain()?.init(x, y, 20f, radius, 11f, 0.42f, COLOR_CRIMSON, true)
                EffectsHelper.burstParticles(
                    particlePool, x, y, count = 26, speedMin = 100f, speedMax = 300f,
                    colorA = COLOR_CRIMSON, colorB = COLOR_GOLD, size = 7f, random = random,
                )
                soundEngine.playBossShockwave()
            }

            override fun onCleaveImpact(x: Float, y: Float, dirX: Float, dirY: Float) {
                impactRingPool.obtain()?.init(x, y, 22f, 130f, 7.5f, 0.30f, COLOR_CRIMSON, true)
                soundEngine.playBossChargeImpact()
            }

            override fun onSummonMinions(type: EnemyType, count: Int, maxCap: Int, originX: Float, originY: Float) {
                spawnBossHelpers(type, count, maxCap, originX, originY, isEcho = false)
                soundEngine.playBossPhaseShift()
            }

            override fun onSummonEchoes(type: EnemyType, count: Int, maxCap: Int, originX: Float, originY: Float) {
                spawnBossHelpers(type, count, maxCap, originX, originY, isEcho = true)
                bossController.syncEchoCount(countActiveBossEchoes())
                soundEngine.playBossPhaseShift()
            }

            override fun onShadowJudgmentDetonate(x: Float, y: Float, radius: Float) {
                impactRingPool.obtain()?.init(x, y, 18f, radius, 10f, 0.42f, Color(0xFFA855F7), true)
                EffectsHelper.burstParticles(
                    particlePool, x, y, count = 22, speedMin = 90f, speedMax = 270f,
                    colorA = Color(0xFFA855F7), colorB = COLOR_GOLD, size = 6.5f, random = random,
                )
                soundEngine.playBossShockwave()
            }

            override fun onEchoShieldBroken(x: Float, y: Float) {
                bossShieldBrokenFlash = 0.65f
                val spec = BossPresentationCatalog.forProfile(bossController.profile)
                EffectsHelper.burstBossMotif(
                    particlePool = particlePool,
                    impactRingPool = impactRingPool,
                    spec = spec,
                    x = x,
                    y = y,
                    particleCount = 26,
                    speedScale = 1.15f,
                    sizeScale = 1.1f,
                    primaryRingEndRadius = 190f,
                    secondaryRingEndRadius = 132f,
                    ringWidth = 11f,
                    ringDuration = 0.50f,
                    includeRings = true,
                    random = random,
                )
                triggerImpactFlash(Color(spec.primaryColorHex), 0.26f)
                soundEngine.playBossShieldBreak()
            }

            override fun onLavaEruptionDetonate(x: Float, y: Float, radius: Float) {
                impactRingPool.obtain()?.init(x, y, 16f, radius, 9.5f, 0.38f, Color(0xFFF97316), true)
                EffectsHelper.burstParticles(
                    particlePool, x, y, count = 18, speedMin = 80f, speedMax = 240f,
                    colorA = Color(0xFFF97316), colorB = Color(0xFFEF4444), size = 6.2f, random = random,
                )
                soundEngine.playBossShockwave()
            }

            override fun onRootImprisonmentDetonate(x: Float, y: Float, radius: Float) {
                impactRingPool.obtain()?.init(x, y, 18f, radius, 8.5f, 0.36f, Color(0xFF4ADE80), true)
                EffectsHelper.burstParticles(
                    particlePool, x, y, count = 16, speedMin = 70f, speedMax = 200f,
                    colorA = Color(0xFF4ADE80), colorB = Color(0xFF15803D), size = 5.8f, random = random,
                )
                soundEngine.playBossShockwave()
            }

            override fun onLightningMarkerDetonate(x: Float, y: Float, radius: Float) {
                impactRingPool.obtain()?.init(x, y, 14f, radius, 10f, 0.32f, Color(0xFF38BDF8), true)
                EffectsHelper.burstParticles(
                    particlePool, x, y, count = 20, speedMin = 110f, speedMax = 280f,
                    colorA = Color(0xFFE0F2FE), colorB = Color(0xFF38BDF8), size = 6.0f, random = random,
                )
                soundEngine.playBossChargeImpact()
            }

            override fun onCitadelJudgmentDetonate(x: Float, y: Float, radius: Float) {
                impactRingPool.obtain()?.init(x, y, 20f, radius, 11f, 0.44f, Color(0xFFE11D48), true)
                EffectsHelper.burstParticles(
                    particlePool, x, y, count = 24, speedMin = 95f, speedMax = 275f,
                    colorA = Color(0xFFE11D48), colorB = Color(0xFFC084FC), size = 6.5f, random = random,
                )
                soundEngine.playBossShockwave()
            }

            override fun onBossDefeated(x: Float, y: Float) {
                val spec = BossPresentationCatalog.forProfile(bossController.profile)
                val safeDelay = spec.defeatVictoryDelaySec.coerceIn(0.50f, 0.85f)
                bossDefeatTimer = safeDelay
                bossDefeatTotalDuration = safeDelay
                bossDefeatX = x
                bossDefeatY = y
                bossDefeatMotif = spec.motif
                EffectsHelper.burstBossMotif(
                    particlePool = particlePool,
                    impactRingPool = impactRingPool,
                    spec = spec,
                    x = x,
                    y = y,
                    particleCount = spec.defeatParticleCount,
                    speedScale = 1.12f,
                    sizeScale = 1.15f,
                    primaryRingEndRadius = 250f,
                    secondaryRingEndRadius = 165f,
                    ringWidth = 11f,
                    ringDuration = 0.58f,
                    includeRings = true,
                    random = random,
                )
                triggerImpactFlash(Color(spec.flashColorHex), spec.defeatFlashAlpha)
                triggerScreenShake(spec.defeatShake)
                soundEngine.playBossDefeat()
            }

            override fun onScreenShake(amount: Float) {
                triggerScreenShake(amount)
            }
        }
    }

    private fun spawnBossHelpers(
        type: EnemyType,
        count: Int,
        maxCap: Int,
        originX: Float,
        originY: Float,
        isEcho: Boolean,
    ) {
        val currentHelpers = if (isEcho) countActiveBossEchoes() else countActiveBossMinions()
        val allowed = (maxCap - currentHelpers).coerceAtLeast(0).coerceAtMost(count)
        if (allowed <= 0) return
        val margin = GameConfig.ARENA_WALL_THICKNESS + 36f
        val stageScale = (1f + (currentStage - 1) * 0.16f).coerceAtLeast(1f)
        for (i in 0 until allowed) {
            val e = enemyPool.obtain() ?: break
            val ang = (2f * PI.toFloat() * i / allowed) + random.nextFloat() * 0.6f
            val dist = 110f + random.nextFloat() * 45f
            val sx = (originX + cos(ang) * dist).coerceIn(
                -GameConfig.ARENA_HALF_WIDTH + margin,
                GameConfig.ARENA_HALF_WIDTH - margin,
            )
            val sy = (originY + sin(ang) * dist).coerceIn(
                -GameConfig.ARENA_HALF_HEIGHT + margin,
                GameConfig.ARENA_HALF_HEIGHT - margin,
            )
            e.init(
                nextId = enemySpawner.allocateBossId(),
                enemyType = type,
                spawnX = sx,
                spawnY = sy,
                difficultyScale = stageScale,
                elite = false,
            )
            if (isEcho) {
                e.isBossEcho = true
                e.maxHp = (e.maxHp * 1.15f)
                e.hp = e.maxHp
            } else {
                e.isBossMinion = true
            }
            impactRingPool.obtain()?.init(sx, sy, 8f, 44f, 4f, 0.28f, COLOR_GOLD, false)
        }
    }

    private fun countActiveBossEchoes(): Int {
        var count = 0
        val active = enemyPool.active
        for (i in active.indices) {
            val e = active[i]
            if (e.active && e.hp > 0f && e.isBossEcho) count++
        }
        return count
    }

    private fun countActiveBossMinions(): Int {
        var count = 0
        val active = enemyPool.active
        for (i in active.indices) {
            val e = active[i]
            if (e.active && e.hp > 0f && e.isBossMinion) count++
        }
        return count
    }

    private fun markBossDefeated() {
        if (bossDefeatDispatched) return
        bossDefeatDispatched = true
        val defeatingProfile = bossController.profile
        val spec = BossPresentationCatalog.forProfile(defeatingProfile)
        bossController.onBossDefeated()
        hazardSystem.stopAndClear()
        // Release lingering boss echoes/minions immediately when the boss falls
        val active = enemyPool.active
        for (i in active.lastIndex downTo 0) {
            val e = active[i]
            if (e.isBossEcho || e.isBossMinion) {
                enemyPool.releaseAtActiveIndex(i)
            }
        }
        runBossesDefeated++
        activeBossHp = 0f
        activeBossMaxHp = 0f
        bossBannerTimer = 0f
        bossSpawned = false
        bossPromptPending = false
        bossSummonDeferred = false
        bossEntranceDispatched = false
        bossLastPhaseAnnounced = 1
        bossShieldBrokenFlash = 0f
        bossBlockedFeedbackCooldown = 0f
        moveInputX = 0f
        moveInputY = 0f
        val safeDelay = spec.defeatVictoryDelaySec.coerceIn(0.50f, 0.85f)
        if (bossDefeatTimer <= 0f) {
            bossDefeatTimer = safeDelay
            bossDefeatTotalDuration = safeDelay
            bossDefeatMotif = spec.motif
        }

        when (gameMode) {
            GameMode.ENDLESS -> {
                endlessBossActiveRegionId = null
                bossDefeatPending = false
                bossDefeatShouldClearStage = false
                // Endless milestone boss never triggers campaign stage-clear; allow replacement boss later
                bossDefeatDispatched = false
                val shouldHeal = endlessDirector.onBossDefeated()
                if (shouldHeal && player.isAlive()) {
                    val healAmount = player.maxHp * EndlessDirector.RECOVERY_HEAL_RATIO
                    player.hp = (player.hp + healAmount).coerceAtMost(player.maxHp)
                    impactRingPool.obtain()?.init(player.x, player.y, 18f, 150f, 8f, 0.50f, COLOR_TURQUOISE, true)
                    damageTextPool.obtain()?.init(
                        spawnX = player.x,
                        spawnY = player.y - 36f,
                        valueText = "+${healAmount.toInt()} HP",
                        tint = COLOR_TURQUOISE,
                        crit = true,
                        random = random,
                    )
                    soundEngine.playStageClear()
                }
            }
            GameMode.TRIAL -> {
                trialController.markBossDefeated()
                if (trialController.completed) {
                    bossDefeatPending = true
                    bossDefeatShouldClearStage = true
                } else {
                    bossDefeatPending = false
                    bossDefeatShouldClearStage = false
                }
            }
            GameMode.MASTERY_TRIAL -> {
                masteryTrialController.recordBossDefeated()
                if (masteryTrialController.completed) {
                    bossDefeatPending = true
                    bossDefeatShouldClearStage = true
                } else {
                    bossDefeatPending = false
                    bossDefeatShouldClearStage = false
                }
            }
            GameMode.CAMPAIGN -> {
                bossSpawned = true
                runRegionsCleared++
                bossDefeatPending = true
                bossDefeatShouldClearStage = true
            }
        }
    }

    private fun effectiveEnemyHpMultiplier(): Float = when (gameMode) {
        GameMode.TRIAL -> trialController.enemyHpMultiplier
        GameMode.MASTERY_TRIAL -> masteryTrialController.enemyHpMultiplier
        GameMode.ENDLESS -> endlessDirector.enemyHpMultiplier
        GameMode.CAMPAIGN -> 1f
    }

    private fun effectiveEnemyDamageMultiplier(): Float {
        val base = regionCurseSystem.enemyDamageMultiplier
        return when (gameMode) {
            GameMode.TRIAL -> (base * trialController.enemyDamageMultiplier).coerceIn(0.5f, 2.6f)
            GameMode.MASTERY_TRIAL -> (base * masteryTrialController.enemyDamageMultiplier).coerceIn(0.5f, 2.4f)
            GameMode.ENDLESS -> (base * endlessDirector.enemyDamageMultiplier).coerceIn(0.5f, 2.8f)
            GameMode.CAMPAIGN -> base
        }
    }

    private fun effectiveBossDamageMultiplier(): Float {
        val base = regionCurseSystem.enemyDamageMultiplier
        return when (gameMode) {
            GameMode.TRIAL -> (base * trialController.enemyDamageMultiplier).coerceIn(0.5f, 2.3f)
            GameMode.MASTERY_TRIAL -> (base * masteryTrialController.enemyDamageMultiplier).coerceIn(0.5f, 2.2f)
            GameMode.ENDLESS -> (base * endlessDirector.bossDamageScaleMultiplier).coerceIn(0.5f, 2.2f)
            GameMode.CAMPAIGN -> base
        }
    }

    private fun effectiveEnemySpeedMultiplier(): Float {
        val base = regionCurseSystem.enemySpeedMultiplier
        return when (gameMode) {
            GameMode.TRIAL -> (base * trialController.enemySpeedMultiplier).coerceIn(0.6f, 1.45f)
            GameMode.MASTERY_TRIAL -> (base * masteryTrialController.enemySpeedMultiplier).coerceIn(0.6f, 1.40f)
            GameMode.ENDLESS -> (base * endlessDirector.enemySpeedMultiplier).coerceIn(0.6f, 1.40f)
            GameMode.CAMPAIGN -> base
        }
    }

    private fun effectiveRegenMultiplier(): Float {
        val base = regionCurseSystem.regenMultiplier
        return if (gameMode == GameMode.TRIAL) {
            (base * trialController.healMultiplier).coerceIn(0.25f, 1.0f)
        } else {
            base
        }
    }

    fun currentEndlessHudSnapshot(): EndlessHudSnapshot = endlessDirector.buildHudSnapshot()

    fun currentTrialProgressSnapshot(): TrialProgressSnapshot? = trialController.buildProgressSnapshot()

    fun currentMasteryTrialProgressSnapshot(): MasteryTrialProgressSnapshot? = masteryTrialController.snapshot()

    fun setEquippedGear(equipped: EquippedGear) {
        currentEquippedGear = equipped
        equippedBonuses = equipped.computeBonuses()
        syncBlessingModifiers()
    }

    /**
     * Applies an in-run auto-equip gear upgrade immediately without restarting the run
     * or double-stacking existing bonuses.
     */
    fun applyLiveGearChange(newEquipped: EquippedGear) {
        val oldB = equippedBonuses
        currentEquippedGear = newEquipped
        val newB = newEquipped.computeBonuses()
        equippedBonuses = newB
        syncBlessingModifiers()

        val deltaDmg = newB.bonusDamage - oldB.bonusDamage
        if (deltaDmg != 0f) {
            weaponSystem.baseDamage = (weaponSystem.baseDamage + deltaDmg).coerceAtLeast(GameConfig.WEAPON_BASE_DAMAGE)
        }
        val deltaHp = newB.bonusMaxHp - oldB.bonusMaxHp
        if (deltaHp != 0f) {
            player.maxHp = (player.maxHp + deltaHp).coerceAtLeast(GameConfig.PLAYER_BASE_MAX_HP)
            player.hp = (player.hp + if (deltaHp > 0f) deltaHp else 0f).coerceAtMost(player.maxHp)
        }
        val deltaSpd = newB.bonusMoveSpeed - oldB.bonusMoveSpeed
        if (deltaSpd != 0f) {
            player.moveSpeed = (player.moveSpeed + deltaSpd).coerceIn(120f, 380f)
        }
        val oldMult = (1f - oldB.bonusAttackSpeedPct).coerceAtLeast(0.45f)
        val newMult = (1f - newB.bonusAttackSpeedPct).coerceAtLeast(0.45f)
        if (oldMult != newMult) {
            weaponSystem.cooldown = (weaponSystem.cooldown / oldMult * newMult)
                .coerceAtLeast(GameConfig.WEAPON_MIN_COOLDOWN)
        }
        val deltaPull = newB.bonusPickupRadius - oldB.bonusPickupRadius
        if (deltaPull != 0f) {
            player.pickupRadius = (player.pickupRadius + deltaPull).coerceIn(60f, 280f)
        }
    }

    /**
     * Recomputes Ancient Blessing bonuses & real synergies and pushes scalar floats
     * to WeaponManager, ExperienceSystem, and PlayerEntity (zero per-frame allocation).
     */
    fun syncBlessingModifiers() {
        blessingSystem.shieldFloorFromRelic = regionalRelicSystem.modifiers.spiritShieldFloor
        blessingSystem.shieldRechargeSpeedMult = regionalRelicSystem.modifiers.shieldRechargeSpeedMult
        blessingSystem.recompute(player, weaponManager, currentEquippedGear)
        val m = blessingSystem.modifiers
        weaponManager.globalDamageMultiplier = m.globalDamageMult
        weaponManager.cooldownMultiplier = m.cooldownMult
        weaponManager.chainDamageMultiplier = m.chainDamageMult
        weaponManager.chainRangeMultiplier = m.chainRangeMult
        weaponManager.woundedDamageBonus = m.woundedDamageBonus
        weaponManager.slowedDamageBonus = m.slowedDamageBonus
        experienceSystem.xpGainMultiplier = m.xpMult
    }

    /**
     * Recomputes run-scoped Regional Relic modifiers and pushes cached scalars
     * to WeaponManager, WeaponSystem, BlessingSystem, and PlayerEntity (zero allocs).
     */
    fun syncRegionalRelicModifiers() {
        regionalRelicSystem.recompute(player)
        val r = regionalRelicSystem.modifiers
        weaponManager.emanetProjectileDamageMult = r.projectileDamageMult
        weaponManager.emanetProjectileSpeedMult = r.projectileSpeedMult
        weaponManager.emanetAreaDamageMult = r.areaDamageMult
        weaponManager.emanetDurationMult = r.durationMult
        weaponManager.emanetBurnDamageMult = r.burnDamageMult
        weaponManager.emanetBurnDurationBonus = r.burnDurationBonus
        weaponManager.emanetDistantDamageBonus = r.distantDamageBonus
        weaponManager.emanetEliteBossDamageMult = r.eliteBossDamageMult
        classAbilityController.emanetAreaDamageMult = r.areaDamageMult
        classAbilityController.emanetDurationMult = r.durationMult
        weaponSystem.attackSpeedCooldownMultiplier = regionalRelicSystem.activeAttackCooldownMultiplier()
        syncBlessingModifiers()
    }

    private fun handleEliteKillRelicReward() {
        val healed = regionalRelicSystem.onEliteKilled(player, classAbilityController)
        val trimmed = regionalRelicSystem.modifiers.eliteCooldownTrimSec > 0f
        if (healed >= 1f) {
            damageTextPool.obtain()?.init(
                spawnX = player.x,
                spawnY = player.y - 34f,
                valueText = "+${healed.toInt()}",
                tint = COLOR_GOLD,
                crit = false,
                random = random,
            )
        }
        if (healed >= 1f || trimmed) {
            impactRingPool.obtain()?.init(player.x, player.y, 12f, 58f, 3.5f, 0.26f, COLOR_GOLD, false)
        }
    }

    /**
     * Pushes strictly separate permanent Hall of Ancestors modifiers into the engine
     * without touching run-scoped Ancient Blessings.
     */
    fun setPermanentModifiers(mods: PermanentModifiers) {
        permanentModifiers.copyFrom(mods)
        player.permanentArmor = mods.flatArmor
        player.permanentSpeedBonusPct = mods.moveSpeedBonusPct
        player.permanentShieldEffectiveness = mods.shieldEfficiencyPct
        player.lastStandRatio = mods.lastStandRatio
        experienceSystem.permanentXpBonusPct = mods.xpBonusPct
        weaponManager.permanentGlobalDamagePct = mods.globalDamageBonusPct
        weaponManager.permanentEvolvedDamagePct = mods.evolvedDamageBonusPct
        weaponManager.permanentSwordDamagePct = mods.swordMasteryPct
        weaponManager.permanentLightningDamagePct = mods.lightningMasteryPct
        weaponManager.permanentSpiritDamagePct = mods.spiritMasteryPct
        weaponManager.permanentSpiritDurationPct = mods.spiritDurationBonusPct
        syncBlessingModifiers()
    }

    /**
     * Configures the active playable Hero Class & permanent mastery modifiers
     * without polluting temporary blessings or Hall of Ancestors permanents.
     */
    fun setHeroClass(
        classId: HeroClassId,
        mastery: ClassMasteryProgress = ClassMasteryProgress(),
        legendaryMod: LegendarySkillModId? = activeLegendaryMod,
    ) {
        activeHeroClassId = classId
        activeLegendaryMod = legendaryMod?.takeIf { it.classId == classId }
        ClassMasterySystem.computeClassModifiers(classId, mastery, classModifiers)
        player.classHpMultiplier = classModifiers.maxHpMult
        player.classArmorBonus = classModifiers.armorBonus
        player.classSpeedMultiplier = classModifiers.moveSpeedMult
        player.classHealingEfficiency = classModifiers.healingEfficiencyMult
        player.classLowHpMitigationPct = classModifiers.lowHpMitigationPct
        weaponManager.classProjectileDamageMult = classModifiers.projectileDamageMult
        weaponManager.classProjectileSpeedMult = classModifiers.projectileSpeedMult
        weaponManager.classAreaDamageMult = classModifiers.areaDamageMult
        weaponManager.classEffectDurationMult = classModifiers.effectDurationMult
        weaponManager.classAttackCooldownMult = classModifiers.attackCooldownMult
        weaponSystem.activeClassStyle = classId
        classAbilityController.configureForClass(classId, activeLegendaryMod)
    }

    /**
     * Triggers the equipped class's active skill if gameplay is actively running.
     * Strictly rejects activation during pause, overlays, stage clear, or game over.
     */
    fun activateClassSkill(): Boolean {
        if (phase != GamePhase.PLAYING || stageClearPending || bossPromptPending || bossDefeatPending) return false
        return classAbilityController.activateSkill(
            player = player,
            mods = classModifiers,
            enemyPool = enemyPool,
            gemPool = gemPool,
            particlePool = particlePool,
            damageTextPool = damageTextPool,
            impactRingPool = impactRingPool,
            experienceSystem = experienceSystem,
        )
    }

    fun classSkillHudSnapshot(): ClassSkillHudSnapshot =
        classAbilityController.buildHudSnapshot(player, classModifiers)

    fun setCursesEnabled(enabled: Boolean) {
        cursesEnabled = enabled
    }

    fun setOwnedItemIds(ids: Set<String>) {
        ownedItemIdsSnapshot = ids
    }

    fun buildRunBestiaryDelta(): BestiaryStats = BestiaryStats(
        karaburaKills = runKaraburaKills,
        alkarisiKills = runAlkarisiKills,
        gulyabaniKills = runGulyabaniKills,
        rootStalkerKills = runRootStalkerKills,
        frostHoundKills = runFrostHoundKills,
        steppeRaiderKills = runSteppeRaiderKills,
        shadowWraithKills = runShadowWraithKills,
        ashStalkerKills = runAshStalkerKills,
        magmaBruteKills = runMagmaBruteKills,
        emberWraithKills = runEmberWraithKills,
        mireLurkerKills = runMireLurkerKills,
        bogStalkerKills = runBogStalkerKills,
        plagueWraithKills = runPlagueWraithKills,
        stormSentinelKills = runStormSentinelKills,
        skyRaiderKills = runSkyRaiderKills,
        thunderSpiritKills = runThunderSpiritKills,
        abyssGuardKills = runAbyssGuardKills,
        soulDevourerKills = runSoulDevourerKills,
        erliksChosenKills = runErliksChosenKills,
        eliteKills = runEliteKills,
    )

    private fun recordBestiaryKill(type: EnemyType, isElite: Boolean) {
        when (type) {
            EnemyType.KARABURA -> runKaraburaKills++
            EnemyType.ALKARISI -> runAlkarisiKills++
            EnemyType.GULYABANI -> runGulyabaniKills++
            EnemyType.ROOT_STALKER -> runRootStalkerKills++
            EnemyType.FROST_HOUND -> runFrostHoundKills++
            EnemyType.STEPPE_RAIDER -> runSteppeRaiderKills++
            EnemyType.SHADOW_WRAITH -> runShadowWraithKills++
            EnemyType.ASH_STALKER -> runAshStalkerKills++
            EnemyType.MAGMA_BRUTE -> runMagmaBruteKills++
            EnemyType.EMBER_WRAITH -> runEmberWraithKills++
            EnemyType.MIRE_LURKER -> runMireLurkerKills++
            EnemyType.BOG_STALKER -> runBogStalkerKills++
            EnemyType.PLAGUE_WRAITH -> runPlagueWraithKills++
            EnemyType.STORM_SENTINEL -> runStormSentinelKills++
            EnemyType.SKY_RAIDER -> runSkyRaiderKills++
            EnemyType.THUNDER_SPIRIT -> runThunderSpiritKills++
            EnemyType.ABYSS_GUARD -> runAbyssGuardKills++
            EnemyType.SOUL_DEVOURER -> runSoulDevourerKills++
            EnemyType.ERLIKS_CHOSEN -> runErliksChosenKills++
        }
        if (isElite) {
            runEliteKills++
            if (gameMode == GameMode.ENDLESS) {
                endlessDirector.onEliteDefeated()
            }
        }
    }

    private fun recordComboKill() {
        val prevTier = comboTier
        comboCount++
        if (comboCount > maxCombo) maxCombo = comboCount
        comboTimer = COMBO_DURATION_SEC
        val newTier = computeComboTier(comboCount)
        if (newTier > prevTier) {
            val tierColor = when (newTier) {
                1 -> COLOR_TURQUOISE
                2 -> COLOR_AMBER
                3 -> COLOR_GOLD
                else -> COLOR_CRIMSON_GOLD
            }
            impactRingPool.obtain()?.init(
                spawnX = player.x,
                spawnY = player.y,
                fromRadius = 18f,
                toRadius = 128f + newTier * 18f,
                width = 6f + newTier,
                life = 0.36f,
                tint = tierColor,
                crossFlash = true,
            )
            EffectsHelper.burstParticles(
                pool = particlePool,
                x = player.x,
                y = player.y,
                count = 16 + newTier * 4,
                speedMin = 95f,
                speedMax = 260f,
                colorA = tierColor,
                colorB = COLOR_ICE,
                size = 6f,
            )
            damageTextPool.obtain()?.init(
                spawnX = player.x,
                spawnY = player.y - 34f,
                valueText = "${comboCount}x!",
                tint = tierColor,
                crit = true,
            )
            triggerScreenShake(5.2f + newTier * 1.1f)
            triggerImpactFlash(tierColor, 0.24f)
            soundEngine.playComboMilestone(newTier)
        }
    }

    private fun requestHitstop(duration: Float) {
        if (hitstopCooldown > 0f) return
        hitstopTimer = maxOf(hitstopTimer, duration.coerceIn(0f, MAX_HITSTOP_SEC))
        hitstopCooldown = HITSTOP_COOLDOWN_SEC
    }

    private fun triggerImpactFlash(color: Color, alpha: Float) {
        impactFlashColor = color
        impactFlashAlpha = maxOf(impactFlashAlpha, alpha.coerceIn(0f, 0.45f))
    }

    fun setCallbacks(
        onGameOver: (timeSeconds: Int, kills: Int, level: Int) -> Unit,
        onLevelUp: (choices: List<UpgradeOption>) -> Unit,
        onChestReward: (reward: ChestRewardSnapshot) -> Unit = {},
        onMapChestLoot: (loot: MapChestLootSnapshot) -> Unit = {},
        onStageClear: (stageNumber: Int) -> Unit = {},
        onBlessingSelect: (choices: List<BlessingOption>) -> Unit = {},
        onRelicSelect: (choices: List<RegionalRelicOption>) -> Unit = {},
        onTrialComplete: (trialId: TrialId, difficulty: TrialDifficulty, timeSeconds: Int, kills: Int, eliteKills: Int, bossDefeated: Boolean) -> Unit = { _, _, _, _, _, _ -> },
        onMasteryTrialComplete: (trialId: MasteryTrialId, difficulty: TrialDifficulty, succeeded: Boolean, progressValue: Int, targetValue: Int, timeSeconds: Int) -> Unit = { _, _, _, _, _, _ -> },
        onEndlessGameOver: (timeSeconds: Int, wave: Int, kills: Int, eliteKills: Int, bossesDefeated: Int, level: Int, weaponsEvolved: Int) -> Unit = { _, _, _, _, _, _, _ -> },
    ) {
        onGameOverCallback = onGameOver
        onLevelUpCallback = onLevelUp
        onChestRewardCallback = onChestReward
        onMapChestLootCallback = onMapChestLoot
        onStageClearCallback = onStageClear
        onBlessingSelectCallback = onBlessingSelect
        onRelicSelectCallback = onRelicSelect
        onTrialCompleteCallback = onTrialComplete
        onMasteryTrialCompleteCallback = onMasteryTrialComplete
        onEndlessGameOverCallback = onEndlessGameOver
    }

    fun startNewRun(
        startRegion: RegionId = RegionId.KARA_ORMAN,
        enableCurses: Boolean = cursesEnabled,
    ) {
        gameMode = GameMode.CAMPAIGN
        trialController.clear()
        masteryTrialController.clear()
        endlessDirector.reset()
        endlessBossActiveRegionId = null
        shadowZoneTimerTrial = 6.5f
        shadowZoneTimerMastery = 6.5f
        trialCompleteDispatched = false
        masteryTrialCompleteDispatched = false
        cursesEnabled = enableCurses
        currentStage = startRegion.stageNumber
        stageKills = 0
        bossSpawned = false
        bossPromptPending = false
        bossSummonDeferred = false
        activeBossHp = 0f
        activeBossMaxHp = 0f
        bossBannerTimer = 0f
        bossEntranceDispatched = false
        bossDefeatTimer = 0f
        bossDefeatTotalDuration = 0f
        bossDefeatX = 0f
        bossDefeatY = 0f
        bossDefeatMotif = null
        bossDefeatPending = false
        bossDefeatDispatched = false
        bossDefeatShouldClearStage = false
        bossShieldBrokenFlash = 0f
        bossLastPhaseAnnounced = 1
        bossBlockedFeedbackCooldown = 0f
        stageClearPending = false
        stageClearDispatched = false

        runSequenceCounter++
        currentRunToken = "run_${UUID.randomUUID()}"
        player.reset()
        classAbilityController.reset(activeHeroClassId)
        enemySpawner.reset()
        weaponSystem.reset()
        weaponSystem.activeClassStyle = activeHeroClassId
        weaponManager.reset()
        bossController.reset()
        hazardSystem.reset()
        experienceSystem.reset()
        blessingSystem.resetRun()
        regionalRelicSystem.resetRun(player)
        pendingRelicChoices = emptyList()
        relicDraftShownForStage = false
        relicDraftClaimedForStage = false
        pendingStageClearAfterLevelUps = false
        lastOfferedBlessingLevel = 0
        syncRegionalRelicModifiers()
        regionCurseSystem.startForRegion(startRegion, cursesEnabled, player)
        applyEquippedGearBonuses()
        mapChestSystem.reset(player.x, player.y)
        enemyPool.releaseAll()
        gemPool.releaseAll()
        particlePool.releaseAll()
        damageTextPool.releaseAll()
        impactRingPool.releaseAll()

        cameraX = 0f
        cameraY = 0f
        screenShake = 0f
        hitstopTimer = 0f
        hitstopCooldown = 0f
        impactFlashAlpha = 0f
        comboCount = 0
        maxCombo = 0
        comboTimer = 0f
        elapsedSeconds = 0f
        kills = 0
        runKaraburaKills = 0
        runAlkarisiKills = 0
        runGulyabaniKills = 0
        runRootStalkerKills = 0
        runFrostHoundKills = 0
        runSteppeRaiderKills = 0
        runShadowWraithKills = 0
        runAshStalkerKills = 0
        runMagmaBruteKills = 0
        runEmberWraithKills = 0
        runMireLurkerKills = 0
        runBogStalkerKills = 0
        runPlagueWraithKills = 0
        runStormSentinelKills = 0
        runSkyRaiderKills = 0
        runThunderSpiritKills = 0
        runAbyssGuardKills = 0
        runSoulDevourerKills = 0
        runErliksChosenKills = 0
        runEliteKills = 0
        runBossesDefeated = 0
        runRegionsCleared = 0
        runEvolvedWeaponIds.clear()
        permanentRegenRemainder = 0f
        moveInputX = 0f
        moveInputY = 0f
        pendingChoices = emptyList()
        pendingBlessingChoices = emptyList()
        pendingChestReward = null
        gameOverDispatched = false
        phase = GamePhase.PLAYING
        soundEngine.setMusicContext(inBattle = true)
    }

    /**
     * Starts an Ancestors' Trial run reusing the campaign engine, enemies, bosses, and hazards.
     */
    fun startTrialRun(
        trialId: TrialId,
        difficulty: TrialDifficulty = TrialDifficulty.STANDARD,
    ) {
        val trialDef = com.example.ergenekon.engine.modes.TrialCatalog.get(trialId)
        startNewRun(startRegion = trialDef.regionId, enableCurses = false)
        gameMode = GameMode.TRIAL
        trialController.start(trialId, difficulty)
        shadowZoneTimerTrial = RegionCurseSystem.SHADOW_ZONE_FIRST_DELAY_SEC
    }

    /**
     * Starts a Phase 14 Class-Specific Mastery Trial run reusing the campaign engine.
     */
    fun startMasteryTrialRun(
        trialId: MasteryTrialId,
        difficulty: TrialDifficulty = TrialDifficulty.STANDARD,
    ) {
        startNewRun(startRegion = trialId.regionId, enableCurses = false)
        gameMode = GameMode.MASTERY_TRIAL
        masteryTrialController.start(trialId, difficulty)
        shadowZoneTimerMastery = RegionCurseSystem.SHADOW_ZONE_FIRST_DELAY_SEC
    }

    /**
     * Starts an Endless Survival run reusing the campaign engine with the EndlessDirector.
     */
    fun startEndlessRun() {
        startNewRun(startRegion = RegionId.KARA_ORMAN, enableCurses = false)
        gameMode = GameMode.ENDLESS
        endlessDirector.start()
        endlessBossActiveRegionId = null
    }

    /**
     * Advances to the next themed map after defeating the current stage boss,
     * preserving Alp's level, XP, weapons, passives, and equipped gear.
     * Returns false without wrapping if already on the final campaign region (Region 8).
     */
    fun advanceToNextStage(): Boolean {
        if (currentStage >= RegionCatalog.regions.size) {
            return false
        }
        currentStage++
        stageKills = 0
        bossSpawned = false
        bossPromptPending = false
        bossSummonDeferred = false
        activeBossHp = 0f
        activeBossMaxHp = 0f
        bossBannerTimer = 0f
        bossEntranceDispatched = false
        bossDefeatTimer = 0f
        bossDefeatTotalDuration = 0f
        bossDefeatX = 0f
        bossDefeatY = 0f
        bossDefeatMotif = null
        bossDefeatPending = false
        bossDefeatDispatched = false
        bossDefeatShouldClearStage = false
        bossShieldBrokenFlash = 0f
        bossLastPhaseAnnounced = 1
        bossBlockedFeedbackCooldown = 0f
        stageClearPending = false
        stageClearDispatched = false
        bossController.reset()
        hazardSystem.reset()
        classAbilityController.clearActiveEffectsOnTransition()
        blessingSystem.resetStageTimers(player)
        regionalRelicSystem.resetStageTimers(player)
        pendingRelicChoices = emptyList()
        relicDraftShownForStage = false
        relicDraftClaimedForStage = false
        pendingStageClearAfterLevelUps = false
        syncRegionalRelicModifiers()
        regionCurseSystem.startForRegion(currentRegion.id, cursesEnabled, player)

        enemyPool.releaseAll()
        gemPool.releaseAll()
        particlePool.releaseAll()
        damageTextPool.releaseAll()
        impactRingPool.releaseAll()
        weaponManager.releaseVisualsOnly()
        weaponSystem.releaseAllSlashes()

        player.x = 0f
        player.y = 0f
        player.vx = 0f
        player.vy = 0f
        player.isMoving = false
        player.hp = (player.hp + player.maxHp * GameConfig.STAGE_CLEAR_HEAL_RATIO).coerceAtMost(player.maxHp)
        player.invulnTimer = 1.2f
        cameraX = 0f
        cameraY = 0f
        screenShake = 0f
        hitstopTimer = 0f
        hitstopCooldown = 0f
        impactFlashAlpha = 0f
        permanentRegenRemainder = 0f
        moveInputX = 0f
        moveInputY = 0f
        pendingChoices = emptyList()
        pendingBlessingChoices = emptyList()
        pendingChestReward = null
        mapChestSystem.reset(0f, 0f)
        phase = GamePhase.PLAYING
        soundEngine.setMusicContext(inBattle = true)
        return true
    }

    /**
     * Obtains a slot from [enemyPool] for a boss. If the pool is completely saturated
     * during high-density Endless or campaign waves, evicts the farthest non-boss
     * regular enemy (falling back to any non-boss enemy) so a boss milestone is
     * never silently dropped.
     */
    private fun obtainBossEntity(): EnemyEntity? {
        enemyPool.obtain()?.let { return it }
        val active = enemyPool.active
        var fallbackIdx = -1
        var fallbackDistSq = -1f
        var bestIdx = -1
        var bestDistSq = -1f
        for (i in active.indices) {
            val e = active[i]
            if (!e.active || e.isBoss) continue
            val dx = e.x - player.x
            val dy = e.y - player.y
            val distSq = dx * dx + dy * dy
            if (distSq > fallbackDistSq) {
                fallbackDistSq = distSq
                fallbackIdx = i
            }
            if (!e.isElite && distSq > bestDistSq) {
                bestDistSq = distSq
                bestIdx = i
            }
        }
        val evictIdx = if (bestIdx >= 0) bestIdx else fallbackIdx
        if (evictIdx < 0) return null
        enemyPool.releaseAtActiveIndex(evictIdx)
        return enemyPool.obtain()
    }

    fun spawnStageBoss() {
        if (bossSpawned || stageClearPending || bossDefeatPending || bossDefeatDispatched || bossController.isEncounterActive) return
        val boss = obtainBossEntity() ?: return
        val stageDef = currentStageDef
        val angle = kotlin.math.PI.toFloat() * 1.5f
        val dist = 340f
        val bx = (player.x + cos(angle) * dist).coerceIn(
            -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + 60f,
            GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 60f,
        )
        val by = (player.y + sin(angle) * dist).coerceIn(
            -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + 60f,
            GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 60f,
        )
        boss.initAsBoss(
            nextId = enemySpawner.allocateBossId(),
            stageDef = stageDef,
            spawnX = bx,
            spawnY = by,
        )
        bossController.startEncounter(boss, stageDef)
        bossSpawned = true
        bossPromptPending = false
        bossSummonDeferred = false
        bossDefeatPending = false
        bossDefeatDispatched = false
        bossDefeatShouldClearStage = false
        bossDefeatTimer = 0f
        bossDefeatTotalDuration = 0f
        bossDefeatMotif = null
        activeBossHp = boss.hp
        activeBossMaxHp = boss.maxHp
        bossBannerTimer = GameConfig.BOSS_BANNER_DURATION_SEC
        playUniqueBossEntranceEffects(BossPresentationCatalog.forProfile(bossController.profile), bx, by)
    }

    /**
     * Deterministically opens the pre-boss confirmation prompt and freezes active gameplay.
     * Rejects duplicate opens and invalid phases (non-Campaign, pause, defeat, stage clear, game over).
     */
    fun openBossPrompt(): Boolean {
        if (gameMode != GameMode.CAMPAIGN ||
            phase != GamePhase.PLAYING ||
            bossSpawned ||
            stageClearPending ||
            bossDefeatPending ||
            bossDefeatDispatched ||
            bossPromptPending ||
            bossSummonDeferred ||
            bossController.isEncounterActive
        ) {
            return false
        }
        bossPromptPending = true
        moveInputX = 0f
        moveInputY = 0f
        screenShake = 0f
        return true
    }

    fun acceptBossPrompt() {
        if (!bossPromptPending || phase != GamePhase.PLAYING || gameMode != GameMode.CAMPAIGN) return
        if (bossSpawned || stageClearPending || bossDefeatPending || bossDefeatDispatched) {
            bossPromptPending = false
            return
        }
        bossPromptPending = false
        bossSummonDeferred = false
        spawnStageBoss()
    }

    fun deferBossPrompt() {
        if (!bossPromptPending || phase != GamePhase.PLAYING || gameMode != GameMode.CAMPAIGN) return
        if (bossSpawned || stageClearPending || bossDefeatPending || bossDefeatDispatched) {
            bossPromptPending = false
            return
        }
        bossPromptPending = false
        bossSummonDeferred = true
    }

    fun summonDeferredBoss() {
        if (gameMode != GameMode.CAMPAIGN ||
            phase != GamePhase.PLAYING ||
            !bossSummonDeferred ||
            bossPromptPending ||
            bossSpawned ||
            stageClearPending ||
            bossDefeatPending ||
            bossDefeatDispatched ||
            bossController.isEncounterActive
        ) return
        bossSummonDeferred = false
        bossPromptPending = false
        spawnStageBoss()
    }

    fun spawnEndlessMilestoneBoss(regionId: RegionId) {
        if (bossSpawned || stageClearPending || bossDefeatPending || bossController.isEncounterActive) return
        val boss = obtainBossEntity() ?: return
        val stageDef = StageCatalog.forStage(regionId.stageNumber)
        val angle = kotlin.math.PI.toFloat() * 1.5f
        val dist = 340f
        val bx = (player.x + cos(angle) * dist).coerceIn(
            -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + 60f,
            GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 60f,
        )
        val by = (player.y + sin(angle) * dist).coerceIn(
            -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + 60f,
            GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 60f,
        )
        boss.initAsBoss(
            nextId = enemySpawner.allocateBossId(),
            stageDef = stageDef,
            spawnX = bx,
            spawnY = by,
        )
        val hpMult = endlessDirector.bossHpScaleMultiplier
        boss.maxHp = (boss.maxHp * hpMult).coerceAtLeast(1f)
        boss.hp = boss.maxHp
        bossController.startEncounter(boss, stageDef)
        endlessBossActiveRegionId = regionId
        bossSpawned = true
        bossDefeatPending = false
        bossDefeatDispatched = false
        bossDefeatShouldClearStage = false
        bossEntranceDispatched = false
        activeBossHp = boss.hp
        activeBossMaxHp = boss.maxHp
        bossBannerTimer = GameConfig.BOSS_BANNER_DURATION_SEC
        playUniqueBossEntranceEffects(BossPresentationCatalog.forProfile(bossController.profile), bx, by)
    }

    private fun playUniqueBossEntranceEffects(spec: BossPresentationSpec, bx: Float, by: Float) {
        if (bossEntranceDispatched) return
        bossEntranceDispatched = true
        bossLastPhaseAnnounced = 1
        triggerScreenShake(spec.entranceShake)
        triggerImpactFlash(Color(spec.flashColorHex), spec.entranceFlashAlpha)
        EffectsHelper.burstBossMotif(
            particlePool = particlePool,
            impactRingPool = impactRingPool,
            spec = spec,
            x = bx,
            y = by,
            particleCount = spec.entranceParticleCount,
            speedScale = 1.0f,
            sizeScale = 1.0f,
            primaryRingEndRadius = 175f,
            secondaryRingEndRadius = 115f,
            ringWidth = 9f,
            ringDuration = 0.48f,
            includeRings = true,
            random = random,
        )
        soundEngine.playBossEntranceCue(spec.profile.ordinal)
    }

    fun emitBossBlockedFeedback(enemy: EnemyEntity) {
        if (bossBlockedFeedbackCooldown > 0f) return
        bossBlockedFeedbackCooldown = 0.40f
        val isBurrow = bossController.isBurrowed
        val tint = if (isBurrow) Color(0xFFF59E0B) else Color(0xFFC084FC)
        impactRingPool.obtain()?.init(enemy.x, enemy.y, 18f, 58f, 3.5f, 0.22f, tint, false)
        damageTextPool.obtain()?.init(
            spawnX = enemy.x,
            spawnY = enemy.y - 34f,
            valueText = if (isBurrow) "DIG" else "BLOCK",
            tint = tint,
            crit = false,
            random = random,
        )
        soundEngine.playShieldStrike()
    }

    private fun applyEquippedGearBonuses() {
        val b = equippedBonuses
        if (b.bonusDamage > 0f) {
            weaponSystem.baseDamage += b.bonusDamage
        }
        val hpBase = GameConfig.PLAYER_BASE_MAX_HP + b.bonusMaxHp
        val hpMult = (1f + permanentModifiers.maxHpBonusPct.coerceIn(0f, 0.28f)) *
            classModifiers.maxHpMult.coerceIn(0.78f, 1.45f)
        player.maxHp = (hpBase * hpMult).coerceAtLeast(60f)
        player.hp = player.maxHp
        if (b.bonusMoveSpeed > 0f) {
            player.moveSpeed = (player.moveSpeed + b.bonusMoveSpeed).coerceAtMost(380f)
        }
        if (b.bonusAttackSpeedPct > 0f) {
            weaponSystem.cooldown = (weaponSystem.cooldown * (1f - b.bonusAttackSpeedPct))
                .coerceAtLeast(GameConfig.WEAPON_MIN_COOLDOWN)
        }
        weaponSystem.cooldown = (weaponSystem.cooldown * classModifiers.attackCooldownMult)
            .coerceAtLeast(GameConfig.WEAPON_MIN_COOLDOWN)
        if (b.bonusPickupRadius > 0f) {
            player.pickupRadius = (player.pickupRadius + b.bonusPickupRadius).coerceAtMost(280f)
        }
    }

    fun returnToMenu() {
        enemyPool.releaseAll()
        gemPool.releaseAll()
        particlePool.releaseAll()
        damageTextPool.releaseAll()
        impactRingPool.releaseAll()
        weaponSystem.reset()
        weaponSystem.activeClassStyle = activeHeroClassId
        weaponManager.releaseVisualsOnly()
        mapChestSystem.releaseVisualsOnly()
        pendingChoices = emptyList()
        pendingBlessingChoices = emptyList()
        pendingRelicChoices = emptyList()
        relicDraftShownForStage = false
        relicDraftClaimedForStage = false
        pendingStageClearAfterLevelUps = false
        pendingChestReward = null
        moveInputX = 0f
        moveInputY = 0f
        screenShake = 0f
        hitstopTimer = 0f
        hitstopCooldown = 0f
        impactFlashAlpha = 0f
        comboCount = 0
        comboTimer = 0f
        currentStage = 1
        stageKills = 0
        bossSpawned = false
        bossPromptPending = false
        bossSummonDeferred = false
        activeBossHp = 0f
        activeBossMaxHp = 0f
        bossBannerTimer = 0f
        bossEntranceDispatched = false
        bossDefeatTimer = 0f
        bossDefeatTotalDuration = 0f
        bossDefeatX = 0f
        bossDefeatY = 0f
        bossDefeatMotif = null
        bossDefeatPending = false
        bossDefeatDispatched = false
        bossDefeatShouldClearStage = false
        bossShieldBrokenFlash = 0f
        bossLastPhaseAnnounced = 1
        bossBlockedFeedbackCooldown = 0f
        stageClearPending = false
        stageClearDispatched = false
        lastOfferedBlessingLevel = 0
        blessingSystem.resetRun()
        regionalRelicSystem.resetRun(player)
        syncRegionalRelicModifiers()
        regionCurseSystem.clear(player)
        bossController.reset()
        hazardSystem.stopAndClear()
        trialController.clear()
        masteryTrialController.clear()
        endlessDirector.reset()
        classAbilityController.clearActiveEffectsOnTransition()
        endlessBossActiveRegionId = null
        gameMode = GameMode.CAMPAIGN
        gameOverDispatched = false
        trialCompleteDispatched = false
        masteryTrialCompleteDispatched = false
        phase = GamePhase.MAIN_MENU
        soundEngine.setMusicContext(inBattle = false)
    }

    fun pause() {
        if (phase == GamePhase.PLAYING) {
            moveInputX = 0f
            moveInputY = 0f
            screenShake = 0f
            phase = GamePhase.PAUSED
        }
    }

    private fun triggerScreenShake(amount: Float) {
        if (!amount.isFinite() || amount <= 0f) return
        screenShake = maxOf(screenShake, amount).coerceIn(0f, GameConfig.MAX_SCREEN_SHAKE)
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun dismissChestReward() {
        if (phase != GamePhase.CHEST_REWARD) return
        soundEngine.playButton()
        pendingChestReward = null
        syncBlessingModifiers() // Evolution may activate Relic Resonance or weapon synergies
        if (experienceSystem.pendingLevelUps > 0) {
            experienceSystem.pendingLevelUps--
            val rolled = experienceSystem.rollUpgradeChoices(player, weaponSystem, weaponManager)
            if (rolled.isNotEmpty()) {
                pendingChoices = rolled
                phase = GamePhase.LEVEL_UP
                soundEngine.playLevelUp()
                onLevelUpCallback?.invoke(pendingChoices)
            } else {
                pendingChoices = emptyList()
                phase = GamePhase.PLAYING
            }
        } else {
            phase = GamePhase.PLAYING
        }
    }

    fun selectUpgrade(option: UpgradeOption) {
        if (phase != GamePhase.LEVEL_UP) return
        if (pendingChoices.none { it.id == option.id }) return

        experienceSystem.applyUpgrade(option, player, weaponSystem, weaponManager)
        syncBlessingModifiers() // Passive/weapon upgrades may activate real synergies
        impactRingPool.obtain()?.init(player.x, player.y, 16f, 138f, 7f, 0.44f, COLOR_GOLD, true)
        triggerImpactFlash(COLOR_GOLD, 0.22f)
        soundEngine.playButton()
        if (experienceSystem.pendingLevelUps > 0) {
            experienceSystem.pendingLevelUps--
            val rolled = experienceSystem.rollUpgradeChoices(player, weaponSystem, weaponManager)
            if (rolled.isNotEmpty()) {
                pendingChoices = rolled
                onLevelUpCallback?.invoke(pendingChoices)
            } else {
                pendingChoices = emptyList()
                completePostLevelUpTransition()
            }
        } else {
            val dueBlessingMilestone =
                (experienceSystem.level / BLESSING_MILESTONE_INTERVAL) * BLESSING_MILESTONE_INTERVAL
            if (blessingMilestonesEnabled &&
                dueBlessingMilestone >= BLESSING_MILESTONE_INTERVAL &&
                dueBlessingMilestone > lastOfferedBlessingLevel &&
                blessingSystem.hasAvailableChoices()
            ) {
                pendingChoices = emptyList()
                lastOfferedBlessingLevel = dueBlessingMilestone
                triggerBlessingSelection()
            } else {
                pendingChoices = emptyList()
                completePostLevelUpTransition()
            }
        }
    }

    private fun completePostLevelUpTransition() {
        if (pendingStageClearAfterLevelUps) {
            pendingStageClearAfterLevelUps = false
            finishStageClearTransition()
        } else {
            phase = GamePhase.PLAYING
        }
    }

    /**
     * Pauses gameplay and presents up to 3 distinct Ancient Blessing choices.
     * Safely stays in PLAYING if no eligible blessings remain.
     */
    fun triggerBlessingSelection(): Boolean {
        val rolled = blessingSystem.rollChoices(
            weaponManager = weaponManager,
            equippedGear = currentEquippedGear,
            count = 3,
        )
        if (rolled.isEmpty()) {
            pendingBlessingChoices = emptyList()
            completePostLevelUpTransition()
            return false
        }
        moveInputX = 0f
        moveInputY = 0f
        pendingBlessingChoices = rolled
        phase = GamePhase.BLESSING_SELECT
        soundEngine.playLevelUp()
        onBlessingSelectCallback?.invoke(rolled)
        return true
    }

    fun selectBlessing(option: BlessingOption) {
        if (phase != GamePhase.BLESSING_SELECT) return
        if (pendingBlessingChoices.none { it.id == option.id }) return

        val applied = blessingSystem.applyBlessing(option.id, player, weaponManager, currentEquippedGear)
        if (applied) {
            syncBlessingModifiers()
        }
        soundEngine.playButton()
        pendingBlessingChoices = emptyList()
        if (experienceSystem.pendingLevelUps > 0) {
            experienceSystem.pendingLevelUps--
            val rolled = experienceSystem.rollUpgradeChoices(player, weaponSystem, weaponManager)
            if (rolled.isNotEmpty()) {
                pendingChoices = rolled
                phase = GamePhase.LEVEL_UP
                onLevelUpCallback?.invoke(pendingChoices)
            } else {
                pendingChoices = emptyList()
                completePostLevelUpTransition()
            }
        } else {
            completePostLevelUpTransition()
        }
    }

    /**
     * Opens the post-boss Regional Relic (Bölgesel Emanetler) reward draft for the
     * current campaign stage exactly once. Simulation stays paused in RELIC_SELECT.
     */
    fun triggerRegionalRelicDraft(): Boolean {
        if (relicDraftShownForStage || relicDraftClaimedForStage || stageClearDispatched) return false
        if (phase == GamePhase.STAGE_CLEAR || phase == GamePhase.GAME_OVER || phase == GamePhase.MAIN_MENU) return false
        val rolled = regionalRelicSystem.rollDraftChoices(
            preferredRegion = currentRegion.id,
            count = RegionalRelicCaps.DEFAULT_DRAFT_COUNT,
        )
        if (rolled.isEmpty()) return false
        relicDraftShownForStage = true
        moveInputX = 0f
        moveInputY = 0f
        pendingRelicChoices = rolled
        phase = GamePhase.RELIC_SELECT
        soundEngine.playLevelUp()
        onRelicSelectCallback?.invoke(rolled)
        return true
    }

    /**
     * Applies the player's chosen Regional Relic (or fallback tribute when all 8 are maxed)
     * with strict pre-validation and single-choice lockout, then drains any fallback XP
     * level-ups before completing the stage-clear transition cleanly.
     */
    fun selectRegionalRelic(option: RegionalRelicOption): Boolean {
        if (phase != GamePhase.RELIC_SELECT || relicDraftClaimedForStage) return false
        if (pendingRelicChoices.none { it.id == option.id }) return false

        // Validate candidate strictly BEFORE mutating claim flag, HP, XP, or choices.
        if (!option.isFallback) {
            val id = option.relicId ?: return false
            if (!regionalRelicSystem.canApplyRelic(id)) return false
        }

        relicDraftClaimedForStage = true
        if (option.isFallback) {
            val heal = (player.maxHp * RegionalRelicCaps.FALLBACK_HEAL_RATIO).coerceAtLeast(0f)
            if (player.isAlive() && player.hp.isFinite() && player.maxHp.isFinite()) {
                player.hp = (player.hp + heal).coerceAtMost(player.maxHp)
            }
            experienceSystem.grantBonusXp(RegionalRelicCaps.FALLBACK_XP_BONUS.toInt())
        } else {
            val id = option.relicId ?: run {
                relicDraftClaimedForStage = false
                return false
            }
            val prevShieldMax = player.spiritShieldMaxHp
            if (!regionalRelicSystem.applyRelic(id, player)) {
                relicDraftClaimedForStage = false
                return false
            }
            syncRegionalRelicModifiers()
            if (player.spiritShieldMaxHp > prevShieldMax) {
                player.spiritShieldGainFlashTimer = 0.45f
            }
        }
        impactRingPool.obtain()?.init(player.x, player.y, 16f, 118f, 6f, 0.38f, COLOR_GOLD, true)
        soundEngine.playEvolution()
        pendingRelicChoices = emptyList()

        val shouldDrainPendingLevelUps = experienceSystem.pendingLevelUps > 0 &&
            (option.isFallback || currentStage >= RegionCatalog.regions.size)
        if (shouldDrainPendingLevelUps) {
            experienceSystem.pendingLevelUps--
            val rolled = experienceSystem.rollUpgradeChoices(player, weaponSystem, weaponManager)
            if (rolled.isNotEmpty()) {
                pendingStageClearAfterLevelUps = true
                pendingChoices = rolled
                phase = GamePhase.LEVEL_UP
                soundEngine.playLevelUp()
                onLevelUpCallback?.invoke(rolled)
                return true
            }
        }
        pendingStageClearAfterLevelUps = false
        finishStageClearTransition()
        return true
    }

    /**
     * Advances the entire simulation by deltaTime (clamped & guarded against NaN/Inf/negative spikes).
     */
    fun step(rawDt: Float) {
        if (!rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_DELTA_SECONDS)

        if (phase != GamePhase.PLAYING) {
            // Subtle idle camera drift only on main menu; freeze time completely while paused/level-up/game-over
            if (phase == GamePhase.MAIN_MENU) {
                worldTime += dt
                cameraX = sin(worldTime * 0.25f) * 32f
                cameraY = cos(worldTime * 0.2f) * 20f
            }
            return
        }

        if (bossPromptPending) {
            // Freeze combat, hazards, spawn timers, projectiles, and player damage while deciding
            return
        }

        if (impactFlashAlpha > 0f) {
            impactFlashAlpha = (impactFlashAlpha - dt * 1.9f).coerceAtLeast(0f)
        }

        // Timed Boss Defeat Presentation: freeze all combat/damage safely while defeat motif plays out
        if (bossDefeatPending) {
            worldTime += dt
            if (screenShake > 0f) {
                screenShake = (screenShake - dt * 26f).coerceIn(0f, GameConfig.MAX_SCREEN_SHAKE)
            }
            if (bossDefeatTimer > 0f) {
                bossDefeatTimer = (bossDefeatTimer - dt).coerceAtLeast(0f)
            }
            EffectsHelper.updateParticles(dt, particlePool)
            EffectsHelper.updateImpactRings(dt, impactRingPool)
            EffectsHelper.updateDamageTexts(dt, damageTextPool)
            if (bossDefeatTimer <= 0f) {
                bossDefeatPending = false
                if (bossDefeatShouldClearStage) {
                    bossDefeatShouldClearStage = false
                    stageClearPending = true
                    dispatchStageClearIfPending()
                }
            }
            return
        }

        worldTime += dt
        if (hitstopCooldown > 0f) {
            hitstopCooldown = (hitstopCooldown - dt).coerceAtLeast(0f)
        }
        // Brief action hitstop freezes world entities for crisp impact feel while keeping VFX alive
        if (hitstopTimer > 0f) {
            hitstopTimer = (hitstopTimer - dt).coerceAtLeast(0f)
            EffectsHelper.updateParticles(dt * 0.45f, particlePool)
            EffectsHelper.updateImpactRings(dt, impactRingPool)
            return
        }

        elapsedSeconds += dt
        if (comboTimer > 0f) {
            comboTimer = (comboTimer - dt).coerceAtLeast(0f)
            if (comboTimer == 0f) {
                comboCount = 0
            }
        }

        if (bossBannerTimer > 0f) {
            bossBannerTimer = (bossBannerTimer - dt).coerceAtLeast(0f)
        }
        if (bossDefeatTimer > 0f) {
            bossDefeatTimer = (bossDefeatTimer - dt).coerceAtLeast(0f)
        }
        if (bossShieldBrokenFlash > 0f) {
            bossShieldBrokenFlash = (bossShieldBrokenFlash - dt).coerceAtLeast(0f)
        }
        if (bossBlockedFeedbackCooldown > 0f) {
            bossBlockedFeedbackCooldown = (bossBlockedFeedbackCooldown - dt).coerceAtLeast(0f)
        }

        // 1. Evaluate active game mode directors, hazards & curses before movement
        if (gameMode == GameMode.TRIAL) {
            trialController.update(dt)
            if (trialController.spawnsShadowZones && !stageClearPending && player.isAlive()) {
                shadowZoneTimerTrial -= dt
                if (shadowZoneTimerTrial <= 0f) {
                    shadowZoneTimerTrial = RegionCurseSystem.SHADOW_ZONE_INTERVAL_SEC
                    val offsetX = if (player.x >= 0f) -130f else 130f
                    val offsetY = if (player.y >= 0f) -110f else 110f
                    hazardSystem.spawnDirect(
                        x = player.x + offsetX,
                        y = player.y + offsetY,
                        config = RegionCurseSystem.SHADOW_CORRUPTION_HAZARD,
                    )
                }
            }
        } else if (gameMode == GameMode.MASTERY_TRIAL) {
            var nearestDist = Float.MAX_VALUE
            val active = enemyPool.active
            for (i in 0 until active.size) {
                val e = active[i]
                if (!e.active) continue
                val d = kotlin.math.hypot(e.x - player.x, e.y - player.y)
                if (d < nearestDist) nearestDist = d
            }
            val hpRatio = if (player.maxHp > 0f) (player.hp / player.maxHp).coerceIn(0f, 1f) else 1f
            masteryTrialController.tick(
                dt = dt,
                spiritCircleActive = classAbilityController.spiritCircleActive,
                nearestEnemyDist = nearestDist,
                playerHpRatio = hpRatio,
            )
            if (masteryTrialController.hazardsForcedOn && !stageClearPending && player.isAlive()) {
                shadowZoneTimerMastery -= dt
                if (shadowZoneTimerMastery <= 0f) {
                    shadowZoneTimerMastery = RegionCurseSystem.SHADOW_ZONE_INTERVAL_SEC
                    val offsetX = if (player.x >= 0f) -130f else 130f
                    val offsetY = if (player.y >= 0f) -110f else 110f
                    hazardSystem.spawnDirect(
                        x = player.x + offsetX,
                        y = player.y + offsetY,
                        config = RegionCurseSystem.SHADOW_CORRUPTION_HAZARD,
                    )
                }
            }
            if (masteryTrialController.completed) {
                stageClearPending = true
            } else if (masteryTrialController.failed) {
                player.hp = 0f
                finalizeGameOver()
                return
            }
        } else if (gameMode == GameMode.ENDLESS) {
            endlessDirector.update(dt)
            val milestoneRegion = endlessDirector.consumePendingBossMilestoneRegion()
            if (milestoneRegion != null && !bossSpawned && !stageClearPending) {
                spawnEndlessMilestoneBoss(milestoneRegion)
            }
        }

        val hpBeforePassiveStep = player.hp
        val hazDmgMult = if (gameMode == GameMode.TRIAL) trialController.hazardDamageMultiplier else 1f
        val hazIntMult = if (gameMode == GameMode.TRIAL) trialController.hazardIntervalMultiplier else 1f
        hazardSystem.update(
            rawDt = dt,
            config = currentRegion.hazardConfig,
            player = player,
            stageClearPending = stageClearPending,
            damageMultiplier = hazDmgMult,
            intervalMultiplier = hazIntMult,
        )
        regionCurseSystem.update(dt, player, hazardSystem, stageClearPending)
        val regenMult = effectiveRegenMultiplier()
        blessingSystem.update(dt, player, regenMult)
        regionalRelicSystem.update(dt, player)
        if (regionalRelicSystem.momentumMaxJustReached) {
            regionalRelicSystem.momentumMaxJustReached = false
            impactRingPool.obtain()?.init(player.x, player.y, 10f, 44f, 3f, 0.24f, COLOR_TURQUOISE, false)
        }
        weaponSystem.attackSpeedCooldownMultiplier = regionalRelicSystem.activeAttackCooldownMultiplier()
        // Permanent Eternal Recovery / Eternal Flame regen (respects Cursed Ground & Spirit Trial)
        if (permanentModifiers.regenPerSec > 0f && player.isAlive() && player.hp < player.maxHp) {
            val safeRegenMult = regenMult.coerceIn(0.25f, 1.0f)
            permanentRegenRemainder += permanentModifiers.regenPerSec * safeRegenMult * dt
            if (permanentRegenRemainder >= 0.25f) {
                val heal = permanentRegenRemainder
                permanentRegenRemainder = 0f
                player.hp = (player.hp + heal).coerceAtMost(player.maxHp)
            }
        } else {
            permanentRegenRemainder = 0f
        }
        // Surface Last Stand activation feedback once
        if (player.lastStandTriggeredJustNow) {
            player.lastStandTriggeredJustNow = false
            triggerImpactFlash(COLOR_GOLD, 0.42f)
            triggerScreenShake(10f)
            impactRingPool.obtain()?.init(player.x, player.y, 16f, 130f, 8f, 0.48f, COLOR_GOLD, true)
            damageTextPool.obtain()?.init(
                spawnX = player.x,
                spawnY = player.y - 36f,
                valueText = "LAST STAND!",
                tint = COLOR_GOLD,
                crit = true,
                random = random,
            )
            soundEngine.playEvolution()
        }

        // 2. Update player movement & bounds
        player.update(dt, moveInputX, moveInputY)

        // 3. Spawn continuous region-weighted waves around player (mode-aware scaling & caps)
        val spawnCap = when (gameMode) {
            GameMode.ENDLESS -> endlessDirector.recommendedSpawnCap(bossSpawned)
            else -> if (bossSpawned) GameConfig.BOSS_MAX_ESCORT_ENEMIES else GameConfig.MAX_ACTIVE_ENEMIES
        }
        val stageProgress = if (stageKillTarget > 0) (stageKills.toFloat() / stageKillTarget).coerceIn(0f, 1f) else 0f
        val spawnIntervalMult = when (gameMode) {
            GameMode.ENDLESS -> endlessDirector.spawnIntervalMultiplier
            GameMode.CAMPAIGN -> EnemySpawner.campaignSpawnIntervalMultiplier(currentStage, stageProgress)
            else -> 1f
        }
        val eliteIntervalSec = when (gameMode) {
            GameMode.TRIAL -> (GameConfig.ELITE_SPAWN_INTERVAL_SEC * trialController.eliteIntervalMultiplier).coerceAtLeast(6f)
            GameMode.MASTERY_TRIAL -> (GameConfig.ELITE_SPAWN_INTERVAL_SEC / masteryTrialController.eliteSpawnMultiplier.coerceAtLeast(1f)).coerceAtLeast(6f)
            GameMode.ENDLESS -> endlessDirector.eliteIntervalSec
            GameMode.CAMPAIGN -> EnemySpawner.campaignEliteIntervalSec(currentStage)
        }
        val waveOverride = if (gameMode == GameMode.ENDLESS) endlessDirector.currentWave else -1
        val spawnRegion = if (gameMode == GameMode.ENDLESS) {
            RegionCatalog.get(endlessDirector.regionThemeForCurrentWave())
        } else {
            currentRegion
        }
        enemySpawner.update(
            dt = dt,
            elapsedSeconds = elapsedSeconds,
            playerX = player.x,
            playerY = player.y,
            enemyPool = enemyPool,
            maxActiveCap = spawnCap,
            region = spawnRegion,
            enemyHpMultiplier = effectiveEnemyHpMultiplier(),
            spawnIntervalMultiplier = spawnIntervalMult,
            eliteIntervalSecOverride = eliteIntervalSec,
            waveOverride = waveOverride,
        )

        // 4. Update enemy chase AI (normal enemies) & dedicated Boss combat controller
        val enemySpdMult = effectiveEnemySpeedMultiplier()
        enemySystem.update(dt, enemyPool.active, player.x, player.y, speedMultiplier = enemySpdMult)
        if (bossSpawned && !stageClearPending) {
            bossController.syncEchoCount(countActiveBossEchoes())
            bossController.update(
                rawDt = dt,
                player = player,
                stageClearPending = stageClearPending,
                enemyDamageMultiplier = effectiveBossDamageMultiplier(),
                enemySpeedMultiplier = enemySpdMult,
            )
        }

        // 4. Update automatic class-styled primary weapon attack
        weaponSystem.update(dt, player, enemyPool.active) {
            if (activeHeroClassId == HeroClassId.ARCHER) {
                soundEngine.playArrowLaunch()
            } else {
                soundEngine.playSlash()
            }
        }

        // 5. Resolve combat hits, enemy deaths, XP drops, and contact damage
        val killsDelta = combatSystem.resolve(
            player = player,
            slashes = weaponSystem.activeSlashes,
            enemyPool = enemyPool,
            gemPool = gemPool,
            particlePool = particlePool,
            damageTextPool = damageTextPool,
            experienceSystem = experienceSystem,
            callbacks = combatCallbacks,
        )
        kills += killsDelta

        // 5b. Update all 5 legendary weapons, projectiles, status DOTs & treasure chests
        val weaponKills = weaponManager.update(
            dt = dt,
            elapsedSeconds = elapsedSeconds,
            player = player,
            enemyPool = enemyPool,
            gemPool = gemPool,
            particlePool = particlePool,
            damageTextPool = damageTextPool,
            experienceSystem = experienceSystem,
            soundEngine = soundEngine,
        )
        kills += weaponKills
        // 5b2. Update active hero class skill effects (zero allocations, frozen while paused)
        val skillKills = classAbilityController.update(
            rawDt = dt,
            player = player,
            mods = classModifiers,
            enemyPool = enemyPool,
            gemPool = gemPool,
            particlePool = particlePool,
            damageTextPool = damageTextPool,
            impactRingPool = impactRingPool,
            experienceSystem = experienceSystem,
        )
        kills += skillKills
        val totalNewKills = killsDelta + weaponKills + skillKills
        if (totalNewKills > 0) {
            when (gameMode) {
                GameMode.CAMPAIGN -> {
                    if (!bossSpawned && !stageClearPending && !bossDefeatPending) {
                        stageKills += totalNewKills
                        if (stageKills >= stageKillTarget && !bossPromptPending && !bossSummonDeferred) {
                            if (openBossPrompt()) {
                                // Immediately halt remainder of this frame so no post-quota hazard/contact damage leaks
                                return
                            }
                        }
                    }
                }
                GameMode.TRIAL -> {
                    val elitesDelta = (runEliteKills - trialController.eliteKills).coerceAtLeast(0)
                    trialController.recordKills(totalNewKills, elitesDelta)
                    stageKills += totalNewKills
                }
                GameMode.MASTERY_TRIAL -> {
                    val elitesDelta = (runEliteKills - masteryTrialController.elitesKilled).coerceAtLeast(0)
                    masteryTrialController.recordKills(totalNewKills, elitesDelta)
                    if (player.maxHp > 0f && player.hp / player.maxHp <= 0.40f) {
                        masteryTrialController.recordLowHpDamage(weaponSystem.baseDamage * totalNewKills)
                    }
                    stageKills += totalNewKills
                    if (masteryTrialController.completed) {
                        stageClearPending = true
                    }
                }
                GameMode.ENDLESS -> {
                    stageKills += totalNewKills
                }
            }
        }
        if (gameMode == GameMode.TRIAL && trialController.shouldSpawnBoss() && !bossSpawned && !stageClearPending) {
            spawnStageBoss()
            if (bossSpawned) {
                trialController.markBossSpawned()
            }
        }
        if (gameMode == GameMode.MASTERY_TRIAL && masteryTrialController.shouldSpawnBoss() && !bossSpawned && !stageClearPending) {
            spawnStageBoss()
            if (bossSpawned) {
                masteryTrialController.markBossSpawned()
            }
        }
        // Keep active boss HP synced directly from BossController without scanning enemyPool
        if (bossSpawned && !stageClearPending) {
            val b = bossController.activeBoss
            if (b != null && b.active && b.isBoss && b.hp > 0f) {
                activeBossHp = b.hp
                activeBossMaxHp = b.maxHp
            } else {
                activeBossHp = 0f
            }
        }
        val chestReward = weaponManager.lastClaimedChestReward

        // 5c. Update random valley supply chests (HP / XP / Gear with anti-repeat guarantee)
        val hpBeforeChest = player.hp
        mapChestSystem.update(
            dt = dt,
            elapsedSeconds = elapsedSeconds,
            waveReached = if (gameMode == GameMode.ENDLESS) endlessDirector.currentWave else enemySpawner.currentWave(elapsedSeconds),
            player = player,
            experienceSystem = experienceSystem,
            ownedItemIds = ownedItemIdsSnapshot,
            particlePool = particlePool,
            damageTextPool = damageTextPool,
            impactRingPool = impactRingPool,
            soundEngine = soundEngine,
            chestWeights = currentRegion.chestWeights,
            goldMultiplier = (blessingSystem.modifiers.goldMult + permanentModifiers.goldBonusPct).coerceIn(1f, 1.95f),
            chestBonusMultiplier = (1f + permanentModifiers.chestBonusPct).coerceIn(1f, 1.45f),
            onLootOpened = { loot ->
                onMapChestLootCallback?.invoke(loot)
            },
        )
        // Enforce Spirit Trial healing reduction on supply chest heals
        if (gameMode == GameMode.TRIAL && player.hp > hpBeforeChest && trialController.healMultiplier < 1f) {
            val rawGain = player.hp - hpBeforeChest
            player.hp = (hpBeforeChest + rawGain * trialController.healMultiplier).coerceAtMost(player.maxHp)
        }

        // Track non-skill healing (regen, supply chests) before XP gem collection
        // so Shaman XP gem heals counted via ClassAbilityController.onHealthRestored are never double-counted.
        if (gameMode == GameMode.MASTERY_TRIAL && player.hp > hpBeforePassiveStep) {
            masteryTrialController.recordHealthRestored(player.hp - hpBeforePassiveStep)
            if (masteryTrialController.completed) {
                stageClearPending = true
            }
        }

        // 6. Update XP gems magnetic pull & collection
        experienceSystem.updateGems(dt, player, gemPool) {
            classAbilityController.onXpGemCollected(player, classModifiers, damageTextPool)
            soundEngine.playXp()
        }
        if (gameMode == GameMode.MASTERY_TRIAL && masteryTrialController.completed) {
            stageClearPending = true
        }

        // 7. Update pooled visual effects
        EffectsHelper.updateParticles(dt, particlePool)
        EffectsHelper.updateDamageTexts(dt, damageTextPool)
        EffectsHelper.updateImpactRings(dt, impactRingPool)

        // 8. Smoothly follow player with camera (finite-guarded & arena-bounded) + decay shake
        val lerp = (1f - kotlin.math.exp(-GameConfig.CAMERA_LERP_SPEED * dt)).coerceIn(0f, 1f)
        val targetCamX = if (player.x.isFinite()) player.x else 0f
        val targetCamY = if (player.y.isFinite()) player.y else 0f
        val safeCamX = if (cameraX.isFinite()) cameraX else targetCamX
        val safeCamY = if (cameraY.isFinite()) cameraY else targetCamY
        val maxCamX = GameConfig.ARENA_HALF_WIDTH + 120f
        val maxCamY = GameConfig.ARENA_HALF_HEIGHT + 120f
        cameraX = (safeCamX + (targetCamX - safeCamX) * lerp).coerceIn(-maxCamX, maxCamX)
        cameraY = (safeCamY + (targetCamY - safeCamY) * lerp).coerceIn(-maxCamY, maxCamY)
        if (screenShake > 0f) {
            screenShake = (screenShake - dt * 26f).coerceIn(0f, GameConfig.MAX_SCREEN_SHAKE)
        }

        // 9. Check Game Over (guarded against duplicate dispatch, boss defeat presentation, and same-tick mastery completion)
        if (!player.isAlive() && !bossDefeatPending && !(gameMode == GameMode.MASTERY_TRIAL && masteryTrialController.completed)) {
            finalizeGameOver()
            return
        }

        // 9a. Check immediate boss defeat presentation transition started mid-tick
        if (bossDefeatPending) {
            return
        }

        // 9b. Check Stage Clear / Trial Victory (exact-once dispatch)
        if (stageClearPending) {
            dispatchStageClearIfPending()
            return
        }

        // 9b. Check Treasure Chest / Weapon Evolution Reward
        if (chestReward != null) {
            moveInputX = 0f
            moveInputY = 0f
            pendingChestReward = chestReward
            phase = GamePhase.CHEST_REWARD
            onChestRewardCallback?.invoke(chestReward)
            return
        }

        // 10. Check Level Up (pause game and show 3 choices)
        if (experienceSystem.pendingLevelUps > 0) {
            moveInputX = 0f
            moveInputY = 0f
            experienceSystem.pendingLevelUps--
            val rolled = experienceSystem.rollUpgradeChoices(player, weaponSystem, weaponManager)
            if (rolled.isNotEmpty()) {
                pendingChoices = rolled
                phase = GamePhase.LEVEL_UP
                soundEngine.playLevelUp()
                onLevelUpCallback?.invoke(pendingChoices)
            } else {
                pendingChoices = emptyList()
            }
        }
    }

    private fun dispatchStageClearIfPending() {
        stageClearPending = false
        if (stageClearDispatched) return
        if (gameMode == GameMode.CAMPAIGN && !relicDraftShownForStage && !relicDraftClaimedForStage) {
            if (triggerRegionalRelicDraft()) {
                return
            }
        }
        finishStageClearTransition()
    }

    private fun finishStageClearTransition() {
        stageClearPending = false
        pendingStageClearAfterLevelUps = false
        if (stageClearDispatched) return
        stageClearDispatched = true
        bossPromptPending = false
        bossSummonDeferred = false
        bossDefeatPending = false
        bossDefeatShouldClearStage = false
        bossDefeatTimer = 0f
        bossDefeatTotalDuration = 0f
        bossDefeatMotif = null
        pendingRelicChoices = emptyList()
        moveInputX = 0f
        moveInputY = 0f
        screenShake = 0f
        hazardSystem.stopAndClear()
        classAbilityController.clearActiveEffectsOnTransition()
        regionCurseSystem.clear(player)
        phase = GamePhase.STAGE_CLEAR
        soundEngine.playStageClear()
        soundEngine.setMusicContext(inBattle = false)
        if (gameMode == GameMode.TRIAL) {
            val activeTrial = trialController.activeTrial
            if (activeTrial != null && !trialCompleteDispatched) {
                trialCompleteDispatched = true
                onTrialCompleteCallback?.invoke(
                    activeTrial.id,
                    trialController.activeDifficulty,
                    elapsedSeconds.toInt(),
                    kills,
                    runEliteKills,
                    trialController.bossDefeated,
                )
            }
        } else if (gameMode == GameMode.MASTERY_TRIAL) {
            val snap = masteryTrialController.snapshot()
            if (snap != null && !masteryTrialCompleteDispatched) {
                masteryTrialCompleteDispatched = true
                onMasteryTrialCompleteCallback?.invoke(
                    snap.trialId,
                    snap.difficulty,
                    true,
                    snap.currentValue,
                    snap.targetValue,
                    elapsedSeconds.toInt(),
                )
            }
        } else {
            onStageClearCallback?.invoke(currentStage)
        }
    }

    fun buildRunStats(): RunStatsSnapshot = RunStatsSnapshot(
        damageLevel = player.damageRank,
        speedLevel = player.speedRank,
        attackSpeedLevel = player.attackSpeedRank,
        currentDamage = weaponSystem.baseDamage.toInt(),
        currentMoveSpeed = player.moveSpeed.toInt(),
        currentAttacksPerSec = if (weaponSystem.cooldown > 0f) 1f / weaponSystem.cooldown else 1f,
    )

    private fun buildBraziers(): List<ArenaBrazier> {
        val list = ArrayList<ArenaBrazier>()
        val ringR = 390f
        for (i in 0 until GameConfig.BRAZIER_RING_COUNT) {
            val angle = (i.toFloat() / GameConfig.BRAZIER_RING_COUNT) * (2f * PI.toFloat())
            list.add(
                ArenaBrazier(
                    x = cos(angle) * ringR,
                    y = sin(angle) * ringR,
                    flickerOffset = i * 1.17f,
                )
            )
        }
        // Outer sanctuary braziers
        val outerR = 840f
        for (i in 0 until 8) {
            val angle = (i.toFloat() / 8f) * (2f * PI.toFloat()) + 0.39f
            list.add(
                ArenaBrazier(
                    x = cos(angle) * outerR,
                    y = sin(angle) * outerR,
                    flickerOffset = i * 0.91f + 2f,
                )
            )
        }
        return list
    }

    private fun buildObelisks(): List<ArenaObelisk> {
        val list = ArrayList<ArenaObelisk>()
        val r = 640f
        for (i in 0 until GameConfig.OBELISK_COUNT) {
            val angle = (i.toFloat() / GameConfig.OBELISK_COUNT) * (2f * PI.toFloat()) + 0.2f
            list.add(
                ArenaObelisk(
                    x = cos(angle) * r,
                    y = sin(angle) * r,
                    variant = i % 3,
                )
            )
        }
        return list
    }

    private fun finalizeGameOver() {
        moveInputX = 0f
        moveInputY = 0f
        screenShake = 0f
        hazardSystem.stopAndClear()
        bossController.clearActiveProjectilesAndZones()
        classAbilityController.clearActiveEffectsOnTransition()
        regionCurseSystem.clear(player)
        pendingBlessingChoices = emptyList()
        pendingChestReward = null
        bossPromptPending = false
        bossSummonDeferred = false
        bossDefeatPending = false
        bossDefeatShouldClearStage = false
        bossDefeatTimer = 0f
        bossDefeatTotalDuration = 0f
        bossDefeatMotif = null
        stageClearPending = false
        phase = GamePhase.GAME_OVER
        soundEngine.setMusicContext(inBattle = false)
        if (!gameOverDispatched) {
            gameOverDispatched = true
            when (gameMode) {
                GameMode.ENDLESS -> {
                    onEndlessGameOverCallback?.invoke(
                        elapsedSeconds.toInt(),
                        endlessDirector.currentWave,
                        kills,
                        runEliteKills,
                        endlessDirector.bossesDefeated,
                        experienceSystem.level,
                        runEvolvedWeaponIds.size,
                    )
                }
                GameMode.TRIAL -> {
                    trialController.markFailed()
                    onGameOverCallback?.invoke(
                        elapsedSeconds.toInt(),
                        kills,
                        experienceSystem.level,
                    )
                }
                GameMode.MASTERY_TRIAL -> {
                    masteryTrialController.markFailed()
                    val snap = masteryTrialController.snapshot()
                    if (snap != null && !masteryTrialCompleteDispatched) {
                        masteryTrialCompleteDispatched = true
                        onMasteryTrialCompleteCallback?.invoke(
                            snap.trialId,
                            snap.difficulty,
                            false,
                            snap.currentValue,
                            snap.targetValue,
                            elapsedSeconds.toInt(),
                        )
                    }
                    onGameOverCallback?.invoke(
                        elapsedSeconds.toInt(),
                        kills,
                        experienceSystem.level,
                    )
                }
                GameMode.CAMPAIGN -> {
                    onGameOverCallback?.invoke(
                        elapsedSeconds.toInt(),
                        kills,
                        experienceSystem.level,
                    )
                }
            }
        }
    }

    private fun buildFloorRunes(): List<FloorRune> {
        val list = ArrayList<FloorRune>()
        var idx = 0
        for (gy in -3..3) {
            for (gx in -3..3) {
                if (gx == 0 && gy == 0) continue
                if ((gx + gy) % 2 != 0) continue
                list.add(
                    FloorRune(
                        x = gx * 320f,
                        y = gy * 320f,
                        symbolIndex = idx % 4,
                        scale = if (idx % 3 == 0) 1.2f else 0.9f,
                    )
                )
                idx++
            }
        }
        return list
    }

    companion object {
        const val MAX_IMPACT_RINGS = 64
        const val COMBO_DURATION_SEC = 3.2f
        const val BLESSING_MILESTONE_INTERVAL = 3
        private const val MAX_HITSTOP_SEC = 0.036f
        private const val HITSTOP_COOLDOWN_SEC = 0.16f

        private val COLOR_TURQUOISE = Color(0xFF22D3EE)
        private val COLOR_AMBER = Color(0xFFF59E0B)
        private val COLOR_GOLD = Color(0xFFF2C94C)
        private val COLOR_CRIMSON = Color(0xFFE11D48)
        private val COLOR_CRIMSON_GOLD = Color(0xFFFF4D6D)
        private val COLOR_ICE = Color(0xFFE2F9FF)

        fun computeComboTier(combo: Int): Int = when {
            combo >= 50 -> 4
            combo >= 30 -> 3
            combo >= 15 -> 2
            combo >= 5 -> 1
            else -> 0
        }
    }
}
