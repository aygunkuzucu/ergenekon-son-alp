package com.example.ergenekon.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.FrameTimeStats
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.PoolUsageSnapshot
import com.example.ergenekon.engine.RuntimeDiagnosticsSnapshot
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.engine.classes.MasteryTrialId
import com.example.ergenekon.engine.classes.MasteryTrialResultSnapshot
import com.example.ergenekon.engine.modes.EndlessSummarySnapshot
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.engine.modes.TrialResultSnapshot
import com.example.ergenekon.meta.AchievementId
import com.example.ergenekon.meta.AchievementStatus
import com.example.ergenekon.meta.MetaProgressionEngine
import com.example.ergenekon.meta.PermanentModifiers
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.meta.RunSummarySnapshot
import com.example.ergenekon.meta.TalentId
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.BestiaryStats
import com.example.ergenekon.model.ChestRewardSnapshot
import com.example.ergenekon.model.ControlPreferences
import com.example.ergenekon.model.ControlSide
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.GearItemDef
import com.example.ergenekon.model.GearSlot
import com.example.ergenekon.model.JoystickSizePreset
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.TutorialStateSnapshot
import com.example.ergenekon.model.TutorialStep
import com.example.ergenekon.model.UpgradeOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

/**
 * Coordinates the decoupled GameEngine, SaveRepository (localStorage equivalent),
 * reusable SoundEngine, and publishes lightweight immutable HUD snapshots to Jetpack Compose.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val saveRepository = SaveRepository(application.applicationContext)
    private val initialRecord = saveRepository.loadRecord()
    private val soundEngine = SoundEngine(
        initialEnabled = initialRecord.soundEnabled,
        initialMusicEnabled = false,
        context = application.applicationContext,
    )
    private val frameTimeStats = FrameTimeStats()

    val engine: GameEngine = GameEngine(soundEngine)

    private val _uiState = MutableStateFlow(
        GameUiState(
            phase = GamePhase.MAIN_MENU,
            saveRecord = initialRecord,
            soundEnabled = initialRecord.soundEnabled,
            musicEnabled = false,
            language = initialRecord.language,
            ownedItemIds = initialRecord.ownedItemIds,
            equippedGear = initialRecord.equippedGear,
            bestiaryStats = initialRecord.bestiaryStats,
            selectedRegionId = RegionId.KARA_ORMAN,
            unlockedRegionIds = initialRecord.unlockedRegionIds,
            completedRegionIds = initialRecord.completedRegionIds,
            gold = initialRecord.gold,
            meta = initialRecord.meta,
            isEndlessUnlocked = saveRepository.isEndlessUnlocked(initialRecord),
            completedTrialIds = initialRecord.completedTrialIds,
            claimedTrialRewardIds = initialRecord.claimedTrialRewardIds,
            trialBestTimes = initialRecord.trialBestTimes,
            trialBestKills = initialRecord.trialBestKills,
            endlessBestRecord = initialRecord.endlessBestRecord,
            selectedClassId = initialRecord.selectedClassId,
            unlockedClassIds = initialRecord.unlockedClassIds,
            classMasteryMap = initialRecord.classMasteryMap,
            classBestRecords = initialRecord.classBestRecords,
            completedMasteryTrialIds = initialRecord.completedMasteryTrialIds,
            claimedMasteryRewardIds = initialRecord.claimedMasteryRewardIds,
            masteryTrialBestTimes = initialRecord.masteryTrialBestTimes,
            selectedLegendaryMods = initialRecord.selectedLegendaryMods,
            tutorialCompleted = initialRecord.tutorialCompleted,
            tutorialState = TutorialStateSnapshot(completed = initialRecord.tutorialCompleted),
            controlPreferences = initialRecord.controlPreferences,
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var hudSyncAccumulator = 0f
    private var mapChestToastTimer = 0f
    private val permanentModifiersScratch = PermanentModifiers()

    // Pending items & auto-equipped loadout earned inside the CURRENT un-cleared stage.
    // Permanently saved to SaveRepository ONLY when the player defeats the stage boss!
    private val pendingStageDrops = ArrayList<GearItemDef>()
    private val runCommittedDrops = ArrayList<GearItemDef>()
    private var pendingStageGold: Int = 0
    private var runTotalGoldEarned: Int = 0
    private var runKillsCommittedToMeta: Int = 0
    private var runElitesCommittedToMeta: Int = 0
    private var runBossesCommittedToMeta: Int = 0
    private var runMasteryXpEarnedInRun: Int = 0
    private var runAlreadyFinalized: Boolean = false
    private var lastClearedStageInRun: Int = -1
    private var committedBestiaryInRun: BestiaryStats = BestiaryStats()
    private val runNewlyUnlockedRelics = LinkedHashSet<RelicId>()
    private var pendingEquippedGear: EquippedGear = initialRecord.equippedGear
    private var committedOwnedIds: Set<String> = initialRecord.ownedItemIds
    private var committedEquippedGear: EquippedGear = initialRecord.equippedGear

    init {
        syncPermanentModifiers(initialRecord.meta)
        engine.setHeroClass(
            initialRecord.selectedClassId,
            initialRecord.classMasteryMap[initialRecord.selectedClassId] ?: ClassMasteryProgress(),
            initialRecord.selectedLegendaryMods[initialRecord.selectedClassId],
        )
        engine.setEquippedGear(initialRecord.equippedGear)
        engine.setOwnedItemIds(initialRecord.ownedItemIds)
        engine.setCallbacks(
            onGameOver = { timeSec, kills, level ->
                if (runAlreadyFinalized) return@setCallbacks
                runAlreadyFinalized = true

                val isTrialMode = engine.gameMode == GameMode.TRIAL
                val (_, isNewBestTimeFlag, isNewBestKillsFlag) = if (isTrialMode) {
                    val rec = saveRepository.saveBestRecordsOnly(timeSec, kills, level)
                    Triple(rec, false, false)
                } else {
                    val outcome = saveRepository.saveRunResult(timeSec, kills, level)
                    Triple(outcome.record, outcome.isNewBestTime, outcome.isNewBestKills)
                }
                val fullBestiary = engine.buildRunBestiaryDelta()
                val bestiaryDelta = fullBestiary.deltaSince(committedBestiaryInRun)
                committedBestiaryInRun = fullBestiary
                val waveReached = engine.enemySpawner.currentWave(timeSec.toFloat())
                // Save bestiary kills permanently, but DO NOT commit un-cleared stage items!
                val afterBestiary = saveRepository.grantItemsAndBestiary(
                    newItemIds = emptyList(),
                    bestiaryDelta = bestiaryDelta,
                )
                val remainingKills = (kills - runKillsCommittedToMeta).coerceAtLeast(0)
                val remainingElites = (engine.runEliteKills - runElitesCommittedToMeta).coerceAtLeast(0)
                val remainingBosses = (engine.runBossesDefeated - runBossesCommittedToMeta).coerceAtLeast(0)
                runKillsCommittedToMeta = kills
                runElitesCommittedToMeta = engine.runEliteKills
                runBossesCommittedToMeta = engine.runBossesDefeated
                val metaOutcome = saveRepository.recordRunMetaProgress(
                    killsDelta = remainingKills,
                    maxCombo = engine.maxCombo,
                    bossesDefeatedDelta = remainingBosses,
                    evolvedWeaponIds = engine.runEvolvedWeaponIds,
                    isRegionVictory = false,
                    wasCursedVictory = false,
                )
                val classOutcome = saveRepository.recordClassRunProgress(
                    classId = engine.activeHeroClassId,
                    runToken = "${engine.currentRunToken}_go",
                    timeSeconds = timeSec,
                    kills = remainingKills,
                    wave = waveReached,
                    stageCleared = lastClearedStageInRun.coerceAtLeast(0),
                    elitesKilled = remainingElites,
                    bossesDefeated = remainingBosses,
                    regionsCleared = 0,
                    isVictory = false,
                    trialCleared = false,
                    endlessWaveReached = 0,
                    totalRunKills = kills,
                )
                runMasteryXpEarnedInRun += classOutcome.masteryXpGranted
                runNewlyUnlockedRelics.addAll(metaOutcome.newlyUnlockedRelicIds)
                val updatedRecord = classOutcome.record.copy(
                    ownedItemIds = afterBestiary.ownedItemIds,
                    bestiaryStats = afterBestiary.bestiaryStats,
                )
                val achSnapshots = MetaProgressionEngine.evaluateAchievements(
                    updatedRecord.meta,
                    updatedRecord.completedRegionIds,
                )
                val progressedCount = achSnapshots.count {
                    it.status == AchievementStatus.IN_PROGRESS || it.status == AchievementStatus.COMPLETED_UNCLAIMED
                }
                val unclaimedAchGold = achSnapshots
                    .filter { it.status == AchievementStatus.COMPLETED_UNCLAIMED }
                    .sumOf { it.goldReward }
                val summary = RunSummarySnapshot(
                    survivalSeconds = timeSec,
                    totalKills = kills,
                    eliteKills = engine.runEliteKills,
                    highestLevel = level,
                    xpGained = engine.experienceSystem.totalXpEarned,
                    bossesDefeated = engine.runBossesDefeated,
                    weaponsEvolved = engine.runEvolvedWeaponIds.size,
                    regionsCleared = engine.runRegionsCleared,
                    classMasteryXpGained = runMasteryXpEarnedInRun,
                    runGoldEarned = runTotalGoldEarned,
                    achievementGoldAvailableOrClaimed = updatedRecord.meta.achievementGoldClaimed + unclaimedAchGold,
                    totalGoldSpentOnUpgrades = updatedRecord.meta.totalGoldSpent,
                    achievementsProgressedCount = progressedCount,
                    newlyUnlockedRelicIds = runNewlyUnlockedRelics.toList(),
                    isVictory = false,
                )
                // Roll back uncommitted stage drops, pending chest gold & gear back to last cleared-stage snapshot
                pendingStageDrops.clear()
                pendingStageGold = 0
                committedOwnedIds = updatedRecord.ownedItemIds
                committedEquippedGear = updatedRecord.equippedGear
                pendingEquippedGear = updatedRecord.equippedGear
                engine.setEquippedGear(updatedRecord.equippedGear)
                engine.setOwnedItemIds(updatedRecord.ownedItemIds)
                val isTrialFailure = engine.gameMode == GameMode.TRIAL
                val failedTrialResult = if (isTrialFailure) {
                    val activeTrial = engine.trialController.activeTrial
                    if (activeTrial != null) {
                        TrialResultSnapshot(
                            trialId = activeTrial.id,
                            difficulty = engine.trialController.activeDifficulty,
                            succeeded = false,
                            elapsedSeconds = timeSec,
                            kills = kills,
                            eliteKills = engine.trialController.eliteKills,
                            bossDefeated = engine.trialController.bossDefeated,
                            wasFirstClear = false,
                            grantedGold = 0,
                            isNewBestTime = false,
                        )
                    } else null
                } else null
                _uiState.update { state ->
                    state.copy(
                        phase = GamePhase.GAME_OVER,
                        saveRecord = updatedRecord,
                        meta = updatedRecord.meta,
                        gold = updatedRecord.gold,
                        tutorialState = state.tutorialState.copy(active = false),
                        isNewBestTime = isNewBestTimeFlag,
                        isNewBestKills = isNewBestKillsFlag,
                        hp = 0f,
                        elapsedSeconds = timeSec.toFloat(),
                        kills = kills,
                        level = level,
                        wave = waveReached,
                        runStats = engine.buildRunStats(),
                        ownedItemIds = updatedRecord.ownedItemIds,
                        equippedGear = updatedRecord.equippedGear,
                        bestiaryStats = updatedRecord.bestiaryStats,
                        lastDroppedItems = runCommittedDrops.toList(),
                        pendingStageItemCount = 0,
                        mapChestToast = null,
                        comboCount = 0,
                        maxCombo = engine.maxCombo,
                        comboTimerRatio = 0f,
                        comboTier = 0,
                        blessingChoices = emptyList(),
                        activeBlessings = emptyList(),
                        activeSynergies = emptyList(),
                        relicChoices = emptyList(),
                        activeRegionalRelics = emptyList(),
                        spiritShieldHp = 0f,
                        spiritShieldMaxHp = 0f,
                        wolfInstinctActive = false,
                        activeCurse = null,
                        cursePhase = engine.regionCurseSystem.phase,
                        curseWarningTimer = 0f,
                        runSummary = summary,
                        lastStandUsed = engine.player.lastStandUsedThisRun,
                        trialResult = failedTrialResult,
                        endlessSummary = null,
                        isEndlessUnlocked = saveRepository.isEndlessUnlocked(updatedRecord),
                        completedTrialIds = updatedRecord.completedTrialIds,
                        claimedTrialRewardIds = updatedRecord.claimedTrialRewardIds,
                        trialBestTimes = updatedRecord.trialBestTimes,
                        trialBestKills = updatedRecord.trialBestKills,
                        endlessBestRecord = updatedRecord.endlessBestRecord,
                        unlockedClassIds = updatedRecord.unlockedClassIds,
                        classMasteryMap = updatedRecord.classMasteryMap,
                        classBestRecords = updatedRecord.classBestRecords,
                        lastRunMasteryXp = runMasteryXpEarnedInRun,
                        classSkillHud = engine.classSkillHudSnapshot(),
                    )
                }
            },
            onLevelUp = { choices ->
                hudSyncAccumulator = 0f
                syncHudNow(overrideChoices = choices)
            },
            onChestReward = { reward ->
                hudSyncAccumulator = 0f
                syncHudNow(overrideChestReward = reward)
            },
            onMapChestLoot = { loot ->
                mapChestToastTimer = MAP_CHEST_TOAST_SEC
                if (loot.goldAmount > 0) {
                    pendingStageGold += loot.goldAmount
                }
                val item = loot.item
                val enrichedLoot = if (item != null) {
                    val currentInSlot = GearCatalog.findById(pendingEquippedGear.idFor(item.slot))
                    val isUpgrade = item.isUpgradeOver(currentInSlot)
                    if (pendingStageDrops.none { it.id == item.id }) {
                        pendingStageDrops.add(item)
                    }
                    if (isUpgrade) {
                        pendingEquippedGear = pendingEquippedGear.withItem(item)
                        engine.applyLiveGearChange(pendingEquippedGear)
                    }
                    val combinedOwned = HashSet<String>(committedOwnedIds.size + pendingStageDrops.size).apply {
                        addAll(committedOwnedIds)
                        pendingStageDrops.forEach { add(it.id) }
                    }
                    engine.setOwnedItemIds(combinedOwned)
                    loot.copy(
                        isNewItem = !committedOwnedIds.contains(item.id),
                        autoEquipped = isUpgrade,
                        isUpgrade = isUpgrade,
                    )
                } else {
                    loot
                }
                _uiState.update { state ->
                    state.copy(
                        mapChestToast = enrichedLoot,
                        equippedGear = pendingEquippedGear,
                        pendingStageItemCount = pendingStageDrops.size,
                    )
                }
                hudSyncAccumulator = 0f
                syncHudNow()
            },
            onStageClear = { clearedStage ->
                if (clearedStage <= lastClearedStageInRun || runAlreadyFinalized) return@setCallbacks
                lastClearedStageInRun = clearedStage
                val clearedRegionId = RegionId.fromStage(clearedStage)
                val regionDef = RegionCatalog.get(clearedRegionId)
                // Roll guaranteed boss/stage-clear bonus item and auto-equip if stronger
                val combinedOwnedBefore = LinkedHashSet<String>(committedOwnedIds).apply {
                    pendingStageDrops.forEach { add(it.id) }
                }
                val bonusDrop = GearCatalog.rollDrop(
                    waveReached = clearedStage + 1,
                    ownedIds = combinedOwnedBefore,
                    random = Random.Default,
                )
                if (pendingStageDrops.none { it.id == bonusDrop.id }) {
                    pendingStageDrops.add(bonusDrop)
                }

                // Record region completion, unlock next region, and grant first-clear reward STRICTLY ONCE
                val isAlreadyCleared = _uiState.value.completedRegionIds.contains(clearedRegionId.code)
                val avgChestGold = (regionDef.chestWeights.goldMin + regionDef.chestWeights.goldMax) / 2
                val baseReplayGold = if (isAlreadyCleared) {
                    kotlin.math.round(avgChestGold * 0.72f).toInt()
                } else {
                    avgChestGold
                }
                val goldMult = (engine.blessingSystem.modifiers.goldMult + engine.permanentModifiers.goldBonusPct)
                    .coerceIn(1f, 1.95f)
                val replayBonusGold = kotlin.math.round(baseReplayGold * goldMult).toInt()
                val clearOutcome = saveRepository.recordRegionCleared(
                    regionId = clearedRegionId,
                    bonusGold = replayBonusGold + pendingStageGold,
                )
                runTotalGoldEarned += clearOutcome.grantedGold
                pendingStageGold = 0

                val killsDelta = (engine.kills - runKillsCommittedToMeta).coerceAtLeast(0)
                val elitesDelta = (engine.runEliteKills - runElitesCommittedToMeta).coerceAtLeast(0)
                val bossesDelta = (engine.runBossesDefeated - runBossesCommittedToMeta).coerceAtLeast(0)
                runKillsCommittedToMeta = engine.kills
                runElitesCommittedToMeta = engine.runEliteKills
                runBossesCommittedToMeta = engine.runBossesDefeated
                val metaOutcome = saveRepository.recordRunMetaProgress(
                    killsDelta = killsDelta,
                    maxCombo = engine.maxCombo,
                    bossesDefeatedDelta = bossesDelta,
                    evolvedWeaponIds = engine.runEvolvedWeaponIds,
                    isRegionVictory = true,
                    wasCursedVictory = engine.cursesEnabled,
                )
                val classOutcome = saveRepository.recordClassRunProgress(
                    classId = engine.activeHeroClassId,
                    runToken = "${engine.currentRunToken}_sc_$clearedStage",
                    timeSeconds = engine.elapsedSeconds.toInt(),
                    kills = killsDelta,
                    wave = engine.enemySpawner.currentWave(engine.elapsedSeconds),
                    stageCleared = clearedStage,
                    elitesKilled = elitesDelta,
                    bossesDefeated = bossesDelta,
                    regionsCleared = 1,
                    isVictory = true,
                    trialCleared = false,
                    endlessWaveReached = 0,
                    totalRunKills = engine.kills,
                )
                runMasteryXpEarnedInRun += classOutcome.masteryXpGranted
                runNewlyUnlockedRelics.addAll(metaOutcome.newlyUnlockedRelicIds)

                val firstClearItem = clearOutcome.firstClearItemId?.let { GearCatalog.findById(it) }
                if (firstClearItem != null && pendingStageDrops.none { it.id == firstClearItem.id }) {
                    pendingStageDrops.add(firstClearItem)
                }

                // Auto-equip strongest dropped/first-clear items
                pendingStageDrops.forEach { drop ->
                    val currentInSlot = GearCatalog.findById(pendingEquippedGear.idFor(drop.slot))
                    if (drop.isUpgradeOver(currentInSlot)) {
                        pendingEquippedGear = pendingEquippedGear.withItem(drop)
                        engine.applyLiveGearChange(pendingEquippedGear)
                    }
                }

                // PERMANENTLY commit all items, bestiary kills, records & auto-equipped gear earned in this cleared stage!
                val fullBestiary = engine.buildRunBestiaryDelta()
                val bestiaryDelta = fullBestiary.deltaSince(committedBestiaryInRun)
                committedBestiaryInRun = fullBestiary
                val savedBestRecords = saveRepository.saveBestRecordsOnly(
                    timeSeconds = engine.elapsedSeconds.toInt(),
                    kills = engine.kills,
                    level = engine.experienceSystem.level,
                )
                val committedRecord = saveRepository.grantItemsAndBestiary(
                    newItemIds = pendingStageDrops.map { it.id },
                    bestiaryDelta = bestiaryDelta,
                )
                saveRepository.setEquippedGear(pendingEquippedGear)
                val savedSnapshot = pendingStageDrops.toList()
                savedSnapshot.forEach { item ->
                    if (runCommittedDrops.none { it.id == item.id }) {
                        runCommittedDrops.add(item)
                    }
                }
                pendingStageDrops.clear()
                committedOwnedIds = committedRecord.ownedItemIds
                committedEquippedGear = pendingEquippedGear
                engine.setOwnedItemIds(committedOwnedIds)

                val finalRecord = committedRecord.copy(
                    bestTimeSeconds = savedBestRecords.bestTimeSeconds,
                    bestKills = savedBestRecords.bestKills,
                    highestLevel = savedBestRecords.highestLevel,
                    equippedGear = pendingEquippedGear,
                    unlockedRegionIds = clearOutcome.record.unlockedRegionIds,
                    completedRegionIds = clearOutcome.record.completedRegionIds,
                    claimedFirstClearIds = clearOutcome.record.claimedFirstClearIds,
                    gold = clearOutcome.record.gold,
                    meta = classOutcome.record.meta,
                    unlockedClassIds = classOutcome.record.unlockedClassIds,
                    classMasteryMap = classOutcome.record.classMasteryMap,
                    classBestRecords = classOutcome.record.classBestRecords,
                )
                val achSnapshots = MetaProgressionEngine.evaluateAchievements(
                    finalRecord.meta,
                    finalRecord.completedRegionIds,
                )
                val progressedCount = achSnapshots.count {
                    it.status == AchievementStatus.IN_PROGRESS || it.status == AchievementStatus.COMPLETED_UNCLAIMED
                }
                val unclaimedAchGold = achSnapshots
                    .filter { it.status == AchievementStatus.COMPLETED_UNCLAIMED }
                    .sumOf { it.goldReward }
                val summary = RunSummarySnapshot(
                    survivalSeconds = engine.elapsedSeconds.toInt(),
                    totalKills = engine.kills,
                    eliteKills = engine.runEliteKills,
                    highestLevel = engine.experienceSystem.level,
                    xpGained = engine.experienceSystem.totalXpEarned,
                    bossesDefeated = engine.runBossesDefeated,
                    weaponsEvolved = engine.runEvolvedWeaponIds.size,
                    regionsCleared = engine.runRegionsCleared,
                    classMasteryXpGained = runMasteryXpEarnedInRun,
                    runGoldEarned = runTotalGoldEarned,
                    achievementGoldAvailableOrClaimed = finalRecord.meta.achievementGoldClaimed + unclaimedAchGold,
                    totalGoldSpentOnUpgrades = finalRecord.meta.totalGoldSpent,
                    achievementsProgressedCount = progressedCount,
                    newlyUnlockedRelicIds = runNewlyUnlockedRelics.toList(),
                    isVictory = true,
                )
                _uiState.update { state ->
                    state.copy(
                        phase = GamePhase.STAGE_CLEAR,
                        saveRecord = finalRecord,
                        meta = finalRecord.meta,
                        ownedItemIds = finalRecord.ownedItemIds,
                        equippedGear = pendingEquippedGear,
                        unlockedRegionIds = finalRecord.unlockedRegionIds,
                        completedRegionIds = finalRecord.completedRegionIds,
                        gold = finalRecord.gold,
                        clearedStageItems = savedSnapshot,
                        clearedStageGold = clearOutcome.grantedGold,
                        clearedStageWasFirstClear = clearOutcome.isFirstClear,
                        isCampaignFinalVictory = (clearedRegionId == RegionId.ERLIKIN_TAHTI),
                        isEndlessUnlocked = saveRepository.isEndlessUnlocked(finalRecord),
                        pendingStageItemCount = 0,
                        mapChestToast = null,
                        runSummary = summary,
                        unlockedClassIds = finalRecord.unlockedClassIds,
                        classMasteryMap = finalRecord.classMasteryMap,
                        classBestRecords = finalRecord.classBestRecords,
                        lastRunMasteryXp = runMasteryXpEarnedInRun,
                        classSkillHud = engine.classSkillHudSnapshot(),
                    )
                }
                hudSyncAccumulator = 0f
                syncHudNow()
            },
            onBlessingSelect = { choices ->
                hudSyncAccumulator = 0f
                _uiState.update { state ->
                    state.copy(
                        phase = GamePhase.BLESSING_SELECT,
                        blessingChoices = choices,
                    )
                }
                syncHudNow()
            },
            onRelicSelect = { choices ->
                hudSyncAccumulator = 0f
                _uiState.update { state ->
                    state.copy(
                        phase = GamePhase.RELIC_SELECT,
                        relicChoices = choices,
                        activeRegionalRelics = engine.regionalRelicSystem.buildBadges(),
                    )
                }
                syncHudNow()
            },
            onTrialComplete = { trialId, difficulty, timeSec, kills, eliteKills, bossDefeated ->
                if (runAlreadyFinalized) return@setCallbacks
                runAlreadyFinalized = true

                val trialOutcome = saveRepository.recordTrialCompleted(
                    trialId = trialId,
                    difficulty = difficulty,
                    timeSeconds = timeSec,
                    kills = kills,
                )
                runTotalGoldEarned += trialOutcome.grantedGold

                val fullBestiary = engine.buildRunBestiaryDelta()
                val bestiaryDelta = fullBestiary.deltaSince(committedBestiaryInRun)
                committedBestiaryInRun = fullBestiary
                val afterBestiary = saveRepository.grantItemsAndBestiary(
                    newItemIds = emptyList(),
                    bestiaryDelta = bestiaryDelta,
                )

                val remainingKills = (kills - runKillsCommittedToMeta).coerceAtLeast(0)
                val remainingElites = (eliteKills - runElitesCommittedToMeta).coerceAtLeast(0)
                val remainingBosses = (engine.runBossesDefeated - runBossesCommittedToMeta).coerceAtLeast(0)
                runKillsCommittedToMeta = kills
                runElitesCommittedToMeta = eliteKills
                runBossesCommittedToMeta = engine.runBossesDefeated
                val metaOutcome = saveRepository.recordRunMetaProgress(
                    killsDelta = remainingKills,
                    maxCombo = engine.maxCombo,
                    bossesDefeatedDelta = remainingBosses,
                    evolvedWeaponIds = engine.runEvolvedWeaponIds,
                    isRegionVictory = false,
                    wasCursedVictory = false,
                )
                val classOutcome = saveRepository.recordClassRunProgress(
                    classId = engine.activeHeroClassId,
                    runToken = "${engine.currentRunToken}_tr",
                    timeSeconds = timeSec,
                    kills = remainingKills,
                    wave = engine.enemySpawner.currentWave(timeSec.toFloat()),
                    stageCleared = 0,
                    elitesKilled = remainingElites,
                    bossesDefeated = remainingBosses,
                    regionsCleared = 0,
                    isVictory = false,
                    trialCleared = true,
                    endlessWaveReached = 0,
                    totalRunKills = kills,
                )
                runMasteryXpEarnedInRun += classOutcome.masteryXpGranted
                val updatedRecord = classOutcome.record.copy(
                    bestiaryStats = afterBestiary.bestiaryStats,
                    completedTrialIds = trialOutcome.record.completedTrialIds,
                    claimedTrialRewardIds = trialOutcome.record.claimedTrialRewardIds,
                    trialBestTimes = trialOutcome.record.trialBestTimes,
                    trialBestKills = trialOutcome.record.trialBestKills,
                    gold = trialOutcome.record.gold,
                    meta = classOutcome.record.meta.copy(
                        completedTrialCount = trialOutcome.record.completedTrialIds.size,
                        totalGoldEarned = trialOutcome.record.meta.totalGoldEarned,
                    ),
                )
                val trialResult = TrialResultSnapshot(
                    trialId = trialId,
                    difficulty = difficulty,
                    succeeded = true,
                    elapsedSeconds = timeSec,
                    kills = kills,
                    eliteKills = eliteKills,
                    bossDefeated = bossDefeated,
                    wasFirstClear = trialOutcome.wasFirstClear,
                    grantedGold = trialOutcome.grantedGold,
                    isNewBestTime = trialOutcome.isNewBestTime,
                )
                pendingStageDrops.clear()
                pendingStageGold = 0
                _uiState.update { state ->
                    state.copy(
                        phase = GamePhase.STAGE_CLEAR,
                        saveRecord = updatedRecord,
                        meta = updatedRecord.meta,
                        gold = updatedRecord.gold,
                        bestiaryStats = updatedRecord.bestiaryStats,
                        completedTrialIds = updatedRecord.completedTrialIds,
                        claimedTrialRewardIds = updatedRecord.claimedTrialRewardIds,
                        trialBestTimes = updatedRecord.trialBestTimes,
                        trialBestKills = updatedRecord.trialBestKills,
                        trialResult = trialResult,
                        isCampaignFinalVictory = false,
                        pendingStageItemCount = 0,
                        mapChestToast = null,
                        unlockedClassIds = updatedRecord.unlockedClassIds,
                        classMasteryMap = updatedRecord.classMasteryMap,
                        classBestRecords = updatedRecord.classBestRecords,
                        lastRunMasteryXp = runMasteryXpEarnedInRun,
                        classSkillHud = engine.classSkillHudSnapshot(),
                    )
                }
                hudSyncAccumulator = 0f
                syncHudNow()
            },
            onMasteryTrialComplete = { trialId, difficulty, succeeded, progressValue, targetValue, timeSec ->
                if (runAlreadyFinalized) return@setCallbacks
                runAlreadyFinalized = true

                val saveOutcome = if (succeeded) {
                    saveRepository.recordMasteryTrialCompleted(
                        trialId = trialId,
                        difficulty = difficulty,
                        timeSeconds = timeSec,
                        runToken = "${engine.currentRunToken}_mt_save",
                    )
                } else {
                    null
                }
                if (saveOutcome != null) {
                    runTotalGoldEarned += saveOutcome.grantedGold
                    saveOutcome.unlockedClassRelicId?.let { runNewlyUnlockedRelics.add(it) }
                }

                val fullBestiary = engine.buildRunBestiaryDelta()
                val bestiaryDelta = fullBestiary.deltaSince(committedBestiaryInRun)
                committedBestiaryInRun = fullBestiary
                val afterBestiary = saveRepository.grantItemsAndBestiary(
                    newItemIds = emptyList(),
                    bestiaryDelta = bestiaryDelta,
                )

                val remainingKills = (engine.kills - runKillsCommittedToMeta).coerceAtLeast(0)
                val remainingElites = (engine.runEliteKills - runElitesCommittedToMeta).coerceAtLeast(0)
                val remainingBosses = (engine.runBossesDefeated - runBossesCommittedToMeta).coerceAtLeast(0)
                runKillsCommittedToMeta = engine.kills
                runElitesCommittedToMeta = engine.runEliteKills
                runBossesCommittedToMeta = engine.runBossesDefeated
                saveRepository.recordRunMetaProgress(
                    killsDelta = remainingKills,
                    maxCombo = engine.maxCombo,
                    bossesDefeatedDelta = remainingBosses,
                    evolvedWeaponIds = engine.runEvolvedWeaponIds,
                    isRegionVictory = false,
                    wasCursedVictory = false,
                )
                val classOutcome = saveRepository.recordClassRunProgress(
                    classId = engine.activeHeroClassId,
                    runToken = "${engine.currentRunToken}_mt_xp",
                    timeSeconds = timeSec,
                    kills = remainingKills,
                    wave = engine.enemySpawner.currentWave(timeSec.toFloat()),
                    stageCleared = 0,
                    elitesKilled = remainingElites,
                    bossesDefeated = remainingBosses,
                    regionsCleared = 0,
                    isVictory = false,
                    trialCleared = false,
                    endlessWaveReached = 0,
                    totalRunKills = engine.kills,
                )
                runMasteryXpEarnedInRun += classOutcome.masteryXpGranted
                val updatedRecord = classOutcome.record.copy(
                    bestiaryStats = afterBestiary.bestiaryStats,
                )
                val mtResult = MasteryTrialResultSnapshot(
                    trialId = trialId,
                    classId = trialId.classId,
                    difficulty = difficulty,
                    succeeded = succeeded,
                    progressValue = progressValue,
                    targetValue = targetValue,
                    elapsedSeconds = timeSec,
                    wasFirstClear = saveOutcome?.wasFirstClear ?: false,
                    grantedGold = saveOutcome?.grantedGold ?: 0,
                    unlockedClassRelicId = saveOutcome?.unlockedClassRelicId,
                )
                pendingStageDrops.clear()
                pendingStageGold = 0
                _uiState.update { state ->
                    state.copy(
                        phase = if (succeeded) GamePhase.STAGE_CLEAR else GamePhase.GAME_OVER,
                        saveRecord = updatedRecord,
                        meta = updatedRecord.meta,
                        gold = updatedRecord.gold,
                        bestiaryStats = updatedRecord.bestiaryStats,
                        completedMasteryTrialIds = updatedRecord.completedMasteryTrialIds,
                        claimedMasteryRewardIds = updatedRecord.claimedMasteryRewardIds,
                        masteryTrialBestTimes = updatedRecord.masteryTrialBestTimes,
                        masteryTrialResult = mtResult,
                        trialResult = null,
                        endlessSummary = null,
                        isCampaignFinalVictory = false,
                        pendingStageItemCount = 0,
                        mapChestToast = null,
                        unlockedClassIds = updatedRecord.unlockedClassIds,
                        classMasteryMap = updatedRecord.classMasteryMap,
                        classBestRecords = updatedRecord.classBestRecords,
                        lastRunMasteryXp = runMasteryXpEarnedInRun,
                        classSkillHud = engine.classSkillHudSnapshot(),
                    )
                }
                hudSyncAccumulator = 0f
                syncHudNow()
            },
            onEndlessGameOver = { timeSec, waveReached, kills, eliteKills, bossesDefeated, level, weaponsEvolved ->
                if (runAlreadyFinalized) return@setCallbacks
                runAlreadyFinalized = true

                val endlessOutcome = saveRepository.recordEndlessResult(
                    timeSeconds = timeSec,
                    waveReached = waveReached,
                    kills = kills,
                    eliteKills = eliteKills,
                    bossesDefeated = bossesDefeated,
                    level = level,
                    weaponsEvolved = weaponsEvolved,
                )
                val fullBestiary = engine.buildRunBestiaryDelta()
                val bestiaryDelta = fullBestiary.deltaSince(committedBestiaryInRun)
                committedBestiaryInRun = fullBestiary
                val afterBestiary = saveRepository.grantItemsAndBestiary(
                    newItemIds = emptyList(),
                    bestiaryDelta = bestiaryDelta,
                )
                val remainingKills = (kills - runKillsCommittedToMeta).coerceAtLeast(0)
                val remainingElites = (eliteKills - runElitesCommittedToMeta).coerceAtLeast(0)
                val remainingBosses = (bossesDefeated - runBossesCommittedToMeta).coerceAtLeast(0)
                runKillsCommittedToMeta = kills
                runElitesCommittedToMeta = eliteKills
                runBossesCommittedToMeta = bossesDefeated
                val metaOutcome = saveRepository.recordRunMetaProgress(
                    killsDelta = remainingKills,
                    maxCombo = engine.maxCombo,
                    bossesDefeatedDelta = remainingBosses,
                    evolvedWeaponIds = engine.runEvolvedWeaponIds,
                    isRegionVictory = false,
                    wasCursedVictory = false,
                )
                val classOutcome = saveRepository.recordClassRunProgress(
                    classId = engine.activeHeroClassId,
                    runToken = "${engine.currentRunToken}_en",
                    timeSeconds = timeSec,
                    kills = remainingKills,
                    wave = waveReached,
                    stageCleared = 0,
                    elitesKilled = remainingElites,
                    bossesDefeated = remainingBosses,
                    regionsCleared = 0,
                    isVictory = false,
                    trialCleared = false,
                    endlessWaveReached = waveReached,
                    totalRunKills = kills,
                )
                runMasteryXpEarnedInRun += classOutcome.masteryXpGranted
                val updatedRecord = classOutcome.record.copy(
                    bestiaryStats = afterBestiary.bestiaryStats,
                    endlessBestRecord = endlessOutcome.record.endlessBestRecord,
                    gold = endlessOutcome.record.gold,
                    meta = classOutcome.record.meta.copy(
                        totalGoldEarned = endlessOutcome.record.meta.totalGoldEarned,
                        endlessBestWave = endlessOutcome.record.endlessBestRecord.bestWave,
                        endlessBestBosses = endlessOutcome.record.endlessBestRecord.bestBossesDefeated,
                        endlessBestTimeSeconds = endlessOutcome.record.endlessBestRecord.bestTimeSeconds,
                    ),
                )
                val endlessSummary = EndlessSummarySnapshot(
                    survivalSeconds = timeSec,
                    waveReached = waveReached,
                    kills = kills,
                    eliteKills = eliteKills,
                    bossesDefeated = bossesDefeated,
                    level = level,
                    weaponsEvolved = weaponsEvolved,
                    milestoneGoldGranted = endlessOutcome.milestoneGoldGranted,
                    runCompletionGoldGranted = endlessOutcome.runCompletionGoldGranted,
                    newMilestonesClaimed = endlessOutcome.newMilestonesClaimed,
                    isNewBestTime = endlessOutcome.isNewBestTime,
                    isNewBestWave = endlessOutcome.isNewBestWave,
                    isNewBestKills = endlessOutcome.isNewBestKills,
                    isNewBestBosses = endlessOutcome.isNewBestBosses,
                    bestRecord = endlessOutcome.record.endlessBestRecord,
                )
                pendingStageDrops.clear()
                pendingStageGold = 0
                _uiState.update { state ->
                    state.copy(
                        phase = GamePhase.GAME_OVER,
                        saveRecord = updatedRecord,
                        meta = updatedRecord.meta,
                        gold = updatedRecord.gold,
                        bestiaryStats = updatedRecord.bestiaryStats,
                        hp = 0f,
                        elapsedSeconds = timeSec.toFloat(),
                        kills = kills,
                        level = level,
                        wave = waveReached,
                        endlessBestRecord = updatedRecord.endlessBestRecord,
                        endlessSummary = endlessSummary,
                        trialResult = null,
                        runSummary = null,
                        pendingStageItemCount = 0,
                        mapChestToast = null,
                        comboCount = 0,
                        maxCombo = engine.maxCombo,
                        comboTimerRatio = 0f,
                        comboTier = 0,
                        blessingChoices = emptyList(),
                        activeBlessings = emptyList(),
                        activeSynergies = emptyList(),
                        relicChoices = emptyList(),
                        activeRegionalRelics = emptyList(),
                        spiritShieldHp = 0f,
                        spiritShieldMaxHp = 0f,
                        wolfInstinctActive = false,
                        activeCurse = null,
                        curseWarningTimer = 0f,
                        lastStandUsed = engine.player.lastStandUsedThisRun,
                        unlockedClassIds = updatedRecord.unlockedClassIds,
                        classMasteryMap = updatedRecord.classMasteryMap,
                        classBestRecords = updatedRecord.classBestRecords,
                        lastRunMasteryXp = runMasteryXpEarnedInRun,
                        classSkillHud = engine.classSkillHudSnapshot(),
                    )
                }
            },
        )
    }

    fun selectRegion(regionId: RegionId) {
        val unlocked = _uiState.value.unlockedRegionIds
        if (!RegionCatalog.isRegionUnlocked(regionId, unlocked)) return
        _uiState.update { it.copy(selectedRegionId = regionId) }
    }

    fun startGame(regionId: RegionId = _uiState.value.selectedRegionId) {
        val unlocked = _uiState.value.saveRecord.unlockedRegionIds
        val safeRegion = if (RegionCatalog.isRegionUnlocked(regionId, unlocked)) {
            regionId
        } else {
            RegionId.KARA_ORMAN
        }
        soundEngine.playButton()
        hudSyncAccumulator = 0f
        mapChestToastTimer = 0f
        pendingStageDrops.clear()
        runCommittedDrops.clear()
        pendingStageGold = 0
        runTotalGoldEarned = 0
        runKillsCommittedToMeta = 0
        runElitesCommittedToMeta = 0
        runBossesCommittedToMeta = 0
        runMasteryXpEarnedInRun = 0
        runAlreadyFinalized = false
        lastClearedStageInRun = -1
        committedBestiaryInRun = BestiaryStats()
        runNewlyUnlockedRelics.clear()
        committedOwnedIds = _uiState.value.saveRecord.ownedItemIds
        committedEquippedGear = _uiState.value.saveRecord.equippedGear
        pendingEquippedGear = committedEquippedGear
        val activeClass = _uiState.value.saveRecord.selectedClassId
        engine.setHeroClass(
            activeClass,
            _uiState.value.saveRecord.classMasteryMap[activeClass] ?: ClassMasteryProgress(),
            _uiState.value.saveRecord.selectedLegendaryMods[activeClass],
        )
        syncPermanentModifiers(_uiState.value.saveRecord.meta)
        engine.setEquippedGear(committedEquippedGear)
        engine.setOwnedItemIds(committedOwnedIds)
        engine.startNewRun(startRegion = safeRegion, enableCurses = _uiState.value.cursesEnabled)
        _uiState.update {
            it.copy(
                phase = GamePhase.PLAYING,
                selectedRegionId = safeRegion,
                isNewBestTime = false,
                isNewBestKills = false,
                upgradeChoices = emptyList(),
                chestReward = null,
                mapChestToast = null,
                lastDroppedItems = emptyList(),
                clearedStageItems = emptyList(),
                clearedStageGold = 0,
                clearedStageWasFirstClear = false,
                isCampaignFinalVictory = false,
                pendingStageItemCount = 0,
                ownedItemIds = committedOwnedIds,
                equippedGear = committedEquippedGear,
                unlockedRegionIds = unlocked,
                completedRegionIds = it.saveRecord.completedRegionIds,
                gold = it.saveRecord.gold,
                meta = it.saveRecord.meta,
                runSummary = null,
                lastStandUsed = false,
                gameMode = GameMode.CAMPAIGN,
                trialResult = null,
                endlessSummary = null,
                activeTrialProgress = null,
                activeMasteryTrialProgress = null,
                masteryTrialResult = null,
                lastRunMasteryXp = 0,
                selectedClassId = activeClass,
                classSkillHud = engine.classSkillHudSnapshot(),
                tutorialState = if (!it.tutorialCompleted) {
                    TutorialStateSnapshot(
                        active = true,
                        stepIndex = 0,
                        isReplay = false,
                        completed = false,
                    )
                } else {
                    TutorialStateSnapshot(
                        active = false,
                        stepIndex = 0,
                        isReplay = false,
                        completed = true,
                    )
                },
            )
        }
        syncHudNow()
    }

    fun startTrial(
        trialId: TrialId,
        difficulty: TrialDifficulty = TrialDifficulty.STANDARD,
    ) {
        soundEngine.playButton()
        resetRunTrackingState()
        val activeClass = _uiState.value.saveRecord.selectedClassId
        engine.setHeroClass(
            activeClass,
            _uiState.value.saveRecord.classMasteryMap[activeClass] ?: ClassMasteryProgress(),
            _uiState.value.saveRecord.selectedLegendaryMods[activeClass],
        )
        syncPermanentModifiers(_uiState.value.saveRecord.meta)
        engine.setEquippedGear(committedEquippedGear)
        engine.setOwnedItemIds(committedOwnedIds)
        engine.startTrialRun(trialId = trialId, difficulty = difficulty)
        _uiState.update {
            it.copy(
                phase = GamePhase.PLAYING,
                gameMode = GameMode.TRIAL,
                selectedRegionId = trialId.regionId,
                isNewBestTime = false,
                isNewBestKills = false,
                upgradeChoices = emptyList(),
                chestReward = null,
                mapChestToast = null,
                lastDroppedItems = emptyList(),
                clearedStageItems = emptyList(),
                clearedStageGold = 0,
                clearedStageWasFirstClear = false,
                isCampaignFinalVictory = false,
                pendingStageItemCount = 0,
                runSummary = null,
                trialResult = null,
                endlessSummary = null,
                masteryTrialResult = null,
                activeMasteryTrialProgress = null,
                lastRunMasteryXp = 0,
                lastStandUsed = false,
            )
        }
        syncHudNow()
    }

    /**
     * Strictly gated: returns false and refuses entry until the 8-region campaign is cleared.
     */
    fun startEndless(): Boolean {
        if (!saveRepository.isEndlessUnlocked(_uiState.value.saveRecord)) {
            return false
        }
        soundEngine.playButton()
        resetRunTrackingState()
        val activeClass = _uiState.value.saveRecord.selectedClassId
        engine.setHeroClass(
            activeClass,
            _uiState.value.saveRecord.classMasteryMap[activeClass] ?: ClassMasteryProgress(),
            _uiState.value.saveRecord.selectedLegendaryMods[activeClass],
        )
        syncPermanentModifiers(_uiState.value.saveRecord.meta)
        engine.setEquippedGear(committedEquippedGear)
        engine.setOwnedItemIds(committedOwnedIds)
        engine.startEndlessRun()
        _uiState.update {
            it.copy(
                phase = GamePhase.PLAYING,
                gameMode = GameMode.ENDLESS,
                selectedRegionId = RegionId.KARA_ORMAN,
                isNewBestTime = false,
                isNewBestKills = false,
                upgradeChoices = emptyList(),
                chestReward = null,
                mapChestToast = null,
                lastDroppedItems = emptyList(),
                clearedStageItems = emptyList(),
                clearedStageGold = 0,
                clearedStageWasFirstClear = false,
                isCampaignFinalVictory = false,
                pendingStageItemCount = 0,
                runSummary = null,
                trialResult = null,
                endlessSummary = null,
                masteryTrialResult = null,
                activeTrialProgress = null,
                activeMasteryTrialProgress = null,
                lastRunMasteryXp = 0,
                lastStandUsed = false,
            )
        }
        syncHudNow()
        return true
    }

    fun startMasteryTrial(
        trialId: MasteryTrialId,
        difficulty: TrialDifficulty = TrialDifficulty.STANDARD,
    ): Boolean {
        val unlocked = _uiState.value.saveRecord.unlockedClassIds
        if (!unlocked.contains(trialId.classId)) return false
        soundEngine.playButton()
        resetRunTrackingState()
        val classId = trialId.classId
        engine.setHeroClass(
            classId,
            _uiState.value.saveRecord.classMasteryMap[classId] ?: ClassMasteryProgress(),
            _uiState.value.saveRecord.selectedLegendaryMods[classId],
        )
        syncPermanentModifiers(_uiState.value.saveRecord.meta)
        engine.setEquippedGear(committedEquippedGear)
        engine.setOwnedItemIds(committedOwnedIds)
        engine.startMasteryTrialRun(trialId = trialId, difficulty = difficulty)
        _uiState.update {
            it.copy(
                phase = GamePhase.PLAYING,
                gameMode = GameMode.MASTERY_TRIAL,
                selectedRegionId = trialId.regionId,
                selectedClassId = classId,
                isNewBestTime = false,
                isNewBestKills = false,
                upgradeChoices = emptyList(),
                chestReward = null,
                mapChestToast = null,
                lastDroppedItems = emptyList(),
                clearedStageItems = emptyList(),
                clearedStageGold = 0,
                clearedStageWasFirstClear = false,
                isCampaignFinalVictory = false,
                pendingStageItemCount = 0,
                runSummary = null,
                trialResult = null,
                masteryTrialResult = null,
                endlessSummary = null,
                activeTrialProgress = null,
                activeMasteryTrialProgress = engine.currentMasteryTrialProgressSnapshot(),
                lastRunMasteryXp = 0,
                lastStandUsed = false,
                classSkillHud = engine.classSkillHudSnapshot(),
            )
        }
        syncHudNow()
        return true
    }

    fun restartCurrentMode() {
        when (engine.gameMode) {
            GameMode.TRIAL -> {
                val active = engine.trialController.activeTrial
                if (active != null) {
                    startTrial(active.id, engine.trialController.activeDifficulty)
                } else {
                    startGame()
                }
            }
            GameMode.MASTERY_TRIAL -> {
                val active = engine.masteryTrialController.activeTrial
                if (active != null) {
                    startMasteryTrial(active.id, engine.masteryTrialController.activeDifficulty)
                } else {
                    startGame()
                }
            }
            GameMode.ENDLESS -> {
                if (!startEndless()) startGame()
            }
            GameMode.CAMPAIGN -> startGame()
        }
    }

    private fun resetRunTrackingState() {
        hudSyncAccumulator = 0f
        mapChestToastTimer = 0f
        pendingStageDrops.clear()
        runCommittedDrops.clear()
        pendingStageGold = 0
        runTotalGoldEarned = 0
        runKillsCommittedToMeta = 0
        runElitesCommittedToMeta = 0
        runBossesCommittedToMeta = 0
        runMasteryXpEarnedInRun = 0
        runAlreadyFinalized = false
        lastClearedStageInRun = -1
        committedBestiaryInRun = BestiaryStats()
        runNewlyUnlockedRelics.clear()
        committedOwnedIds = _uiState.value.saveRecord.ownedItemIds
        committedEquippedGear = _uiState.value.saveRecord.equippedGear
        pendingEquippedGear = committedEquippedGear
    }

    // --- Phase 13: Hero Classes & Mastery actions ---

    fun selectHeroClass(classId: HeroClassId): Boolean {
        val updated = saveRepository.selectHeroClass(classId)
        val accepted = updated.selectedClassId == classId
        if (accepted) {
            soundEngine.playButton()
            engine.setHeroClass(
                classId,
                updated.classMasteryMap[classId] ?: ClassMasteryProgress(),
                updated.selectedLegendaryMods[classId],
            )
        }
        _uiState.update { state ->
            state.copy(
                saveRecord = updated,
                selectedClassId = updated.selectedClassId,
                unlockedClassIds = updated.unlockedClassIds,
                classMasteryMap = updated.classMasteryMap,
                classBestRecords = updated.classBestRecords,
                selectedLegendaryMods = updated.selectedLegendaryMods,
                meta = updated.meta,
                classSkillHud = engine.classSkillHudSnapshot(),
            )
        }
        return accepted
    }

    fun selectMasteryUpgrade(classId: HeroClassId, level: Int, upgradeId: String) {
        val updated = saveRepository.selectMasteryUpgrade(classId, level, upgradeId)
        soundEngine.playButton()
        if (updated.selectedClassId == classId) {
            engine.setHeroClass(
                classId,
                updated.classMasteryMap[classId] ?: ClassMasteryProgress(),
                updated.selectedLegendaryMods[classId],
            )
        }
        _uiState.update { state ->
            state.copy(
                saveRecord = updated,
                classMasteryMap = updated.classMasteryMap,
                meta = updated.meta,
                classSkillHud = engine.classSkillHudSnapshot(),
            )
        }
    }

    fun selectLegendarySkillMod(classId: HeroClassId, modId: LegendarySkillModId?) {
        val updated = saveRepository.selectLegendarySkillMod(classId, modId)
        soundEngine.playButton()
        if (updated.selectedClassId == classId) {
            engine.setHeroClass(
                classId,
                updated.classMasteryMap[classId] ?: ClassMasteryProgress(),
                updated.selectedLegendaryMods[classId],
            )
        }
        _uiState.update { state ->
            state.copy(
                saveRecord = updated,
                selectedLegendaryMods = updated.selectedLegendaryMods,
                classSkillHud = engine.classSkillHudSnapshot(),
            )
        }
    }

    fun activateClassSkill(): Boolean {
        val fired = engine.activateClassSkill()
        if (fired) {
            hudSyncAccumulator = 0f
            syncHudNow()
        }
        return fired
    }

    fun proceedToNextStage() {
        if (engine.phase != GamePhase.STAGE_CLEAR || engine.gameMode != GameMode.CAMPAIGN) return
        soundEngine.playButton()
        hudSyncAccumulator = 0f
        mapChestToastTimer = 0f
        pendingStageDrops.clear()
        pendingStageGold = 0
        val advanced = engine.advanceToNextStage()
        if (!advanced) {
            returnToMenu()
            return
        }
        val nextRegionId = RegionId.fromStage(engine.currentStage)
        _uiState.update {
            it.copy(
                phase = GamePhase.PLAYING,
                selectedRegionId = nextRegionId,
                clearedStageItems = emptyList(),
                clearedStageGold = 0,
                clearedStageWasFirstClear = false,
                isCampaignFinalVictory = false,
                pendingStageItemCount = 0,
                mapChestToast = null,
            )
        }
        syncHudNow()
    }

    fun replayFinalRegion() {
        if (engine.phase == GamePhase.PLAYING) return
        startGame(RegionId.ERLIKIN_TAHTI)
    }

    fun equipItem(item: GearItemDef) {
        val currentState = _uiState.value
        if (!currentState.ownedItemIds.contains(item.id)) return
        val nextEquipped = currentState.equippedGear.withItem(item)
        if (nextEquipped == currentState.equippedGear) return
        soundEngine.playButton()
        saveRepository.setEquippedGear(nextEquipped)
        committedEquippedGear = nextEquipped
        pendingEquippedGear = nextEquipped
        engine.setEquippedGear(nextEquipped)
        _uiState.update {
            it.copy(
                equippedGear = nextEquipped,
                saveRecord = it.saveRecord.copy(equippedGear = nextEquipped),
            )
        }
    }

    fun unequipSlot(slot: GearSlot) {
        val currentState = _uiState.value
        if (currentState.equippedGear.idFor(slot) == null) return
        soundEngine.playButton()
        val nextEquipped = currentState.equippedGear.withoutSlot(slot)
        saveRepository.setEquippedGear(nextEquipped)
        committedEquippedGear = nextEquipped
        pendingEquippedGear = nextEquipped
        engine.setEquippedGear(nextEquipped)
        _uiState.update {
            it.copy(
                equippedGear = nextEquipped,
                saveRecord = it.saveRecord.copy(equippedGear = nextEquipped),
            )
        }
    }

    fun pauseGame() {
        if (engine.phase == GamePhase.PLAYING) {
            soundEngine.playButton()
            hudSyncAccumulator = 0f
            engine.pause()
            syncHudNow()
        }
    }

    fun resumeGame() {
        if (engine.phase == GamePhase.PAUSED) {
            soundEngine.playButton()
            hudSyncAccumulator = 0f
            engine.resume()
            syncHudNow()
        }
    }

    fun confirmBossSpawn() {
        if (!engine.bossPromptPending || engine.phase != GamePhase.PLAYING || engine.bossDefeatPending) return
        soundEngine.playButton()
        hudSyncAccumulator = 0f
        engine.acceptBossPrompt()
        syncHudNow()
    }

    fun deferBossSpawn() {
        if (!engine.bossPromptPending || engine.phase != GamePhase.PLAYING || engine.bossDefeatPending) return
        soundEngine.playButton()
        hudSyncAccumulator = 0f
        engine.deferBossPrompt()
        syncHudNow()
    }

    fun summonBossNow() {
        if (!engine.bossSummonDeferred || engine.bossPromptPending || engine.isBossActive || engine.bossDefeatPending || engine.phase != GamePhase.PLAYING) return
        soundEngine.playButton()
        hudSyncAccumulator = 0f
        engine.summonDeferredBoss()
        syncHudNow()
    }

    fun returnToMenu() {
        soundEngine.playButton()
        hudSyncAccumulator = 0f
        mapChestToastTimer = 0f
        // Leaving before clearing a stage rolls back uncommitted stage drops, pending gold & gear
        pendingStageDrops.clear()
        runCommittedDrops.clear()
        pendingStageGold = 0
        lastClearedStageInRun = -1
        committedBestiaryInRun = BestiaryStats()
        runNewlyUnlockedRelics.clear()
        runMasteryXpEarnedInRun = 0
        runAlreadyFinalized = false
        pendingEquippedGear = committedEquippedGear
        syncPermanentModifiers(_uiState.value.saveRecord.meta)
        engine.setEquippedGear(committedEquippedGear)
        engine.setOwnedItemIds(committedOwnedIds)
        engine.returnToMenu()
        _uiState.update {
            it.copy(
                mapChestToast = null,
                clearedStageItems = emptyList(),
                clearedStageGold = 0,
                clearedStageWasFirstClear = false,
                isCampaignFinalVictory = false,
                isNewBestTime = false,
                isNewBestKills = false,
                pendingStageItemCount = 0,
                ownedItemIds = committedOwnedIds,
                equippedGear = committedEquippedGear,
                runSummary = null,
                lastRunMasteryXp = 0,
                gameMode = GameMode.CAMPAIGN,
                trialResult = null,
                endlessSummary = null,
                activeTrialProgress = null,
                activeMasteryTrialProgress = null,
                masteryTrialResult = null,
                isEndlessUnlocked = saveRepository.isEndlessUnlocked(it.saveRecord),
                tutorialState = it.tutorialState.copy(active = false),
            )
        }
        syncHudNow()
    }

    // --- Phase 8: Hall of Ancestors actions ---

    private fun syncPermanentModifiers(meta: com.example.ergenekon.meta.MetaProgressionState) {
        MetaProgressionEngine.computeModifiers(meta, permanentModifiersScratch)
        engine.setPermanentModifiers(permanentModifiersScratch)
    }

    fun purchaseTalent(id: TalentId): Boolean {
        val outcome = saveRepository.purchaseTalent(id)
        if (!outcome.purchased) return false
        soundEngine.playButton()
        syncPermanentModifiers(outcome.record.meta)
        _uiState.update { state ->
            state.copy(
                saveRecord = outcome.record,
                meta = outcome.record.meta,
                gold = outcome.record.gold,
            )
        }
        return true
    }

    fun toggleRelicEquip(id: RelicId): Boolean {
        val outcome = saveRepository.toggleRelicEquip(id)
        if (!outcome.changed) return false
        soundEngine.playButton()
        syncPermanentModifiers(outcome.record.meta)
        _uiState.update { state ->
            state.copy(
                saveRecord = outcome.record,
                meta = outcome.record.meta,
            )
        }
        return true
    }

    fun claimAchievement(id: AchievementId): Int {
        val outcome = saveRepository.claimAchievementReward(id)
        if (!outcome.claimed) return 0
        soundEngine.playChestOpen()
        _uiState.update { state ->
            state.copy(
                saveRecord = outcome.record,
                meta = outcome.record.meta,
                gold = outcome.record.gold,
            )
        }
        return outcome.grantedGold
    }

    fun selectUpgrade(option: UpgradeOption) {
        hudSyncAccumulator = 0f
        engine.selectUpgrade(option)
        syncHudNow()
    }

    fun selectBlessing(option: com.example.ergenekon.engine.blessings.BlessingOption) {
        hudSyncAccumulator = 0f
        engine.selectBlessing(option)
        syncHudNow()
    }

    fun selectRegionalRelic(option: com.example.ergenekon.engine.emanet.RegionalRelicOption): Boolean {
        hudSyncAccumulator = 0f
        val applied = engine.selectRegionalRelic(option)
        syncHudNow()
        return applied
    }

    fun setCursesEnabled(enabled: Boolean) {
        soundEngine.playButton()
        engine.setCursesEnabled(enabled)
        _uiState.update { it.copy(cursesEnabled = enabled) }
    }

    fun dismissChestReward() {
        hudSyncAccumulator = 0f
        engine.dismissChestReward()
        syncHudNow()
    }

    fun toggleSound() {
        val next = !soundEngine.isEnabled
        soundEngine.isEnabled = next
        saveRepository.setSoundEnabled(next)
        if (next) soundEngine.playButton()
        _uiState.update {
            it.copy(
                soundEnabled = next,
                saveRecord = it.saveRecord.copy(soundEnabled = next),
            )
        }
    }

    fun toggleMusic() {
        soundEngine.isMusicEnabled = false
        saveRepository.setMusicEnabled(false)
        _uiState.update {
            it.copy(
                musicEnabled = false,
                saveRecord = it.saveRecord.copy(musicEnabled = false),
            )
        }
    }

    fun setLanguage(language: AppLanguage) {
        if (_uiState.value.language == language) return
        soundEngine.playButton()
        saveRepository.setLanguage(language)
        _uiState.update {
            it.copy(
                language = language,
                saveRecord = it.saveRecord.copy(language = language),
            )
        }
    }

    // -------------------------------------------------------------------------
    // Phase 25: Contextual first-run tutorial controls
    // -------------------------------------------------------------------------

    fun advanceTutorial() {
        val current = _uiState.value.tutorialState
        if (!current.active) return
        soundEngine.playButton()
        if (current.isLastStep) {
            completeTutorialInternal(isReplay = current.isReplay)
        } else {
            val nextIdx = (current.stepIndex + 1).coerceAtMost(TutorialStep.entries.lastIndex)
            _uiState.update {
                it.copy(tutorialState = current.copy(stepIndex = nextIdx, active = true))
            }
        }
    }

    fun skipTutorial() {
        val current = _uiState.value.tutorialState
        if (!current.active) return
        soundEngine.playButton()
        completeTutorialInternal(isReplay = current.isReplay)
    }

    fun dismissTutorial() {
        val current = _uiState.value.tutorialState
        if (!current.active) return
        soundEngine.playButton()
        completeTutorialInternal(isReplay = current.isReplay)
    }

    fun replayTutorial() {
        val phase = _uiState.value.phase
        soundEngine.playButton()
        when (phase) {
            GamePhase.MAIN_MENU -> {
                startGame(_uiState.value.selectedRegionId)
                _uiState.update {
                    it.copy(
                        tutorialState = TutorialStateSnapshot(
                            active = true,
                            stepIndex = 0,
                            isReplay = true,
                            completed = it.tutorialCompleted,
                        ),
                    )
                }
            }
            GamePhase.PAUSED -> {
                hudSyncAccumulator = 0f
                engine.resume()
                _uiState.update {
                    it.copy(
                        tutorialState = TutorialStateSnapshot(
                            active = true,
                            stepIndex = 0,
                            isReplay = true,
                            completed = it.tutorialCompleted,
                        ),
                    )
                }
                syncHudNow()
            }
            GamePhase.PLAYING -> {
                _uiState.update {
                    it.copy(
                        tutorialState = TutorialStateSnapshot(
                            active = true,
                            stepIndex = 0,
                            isReplay = true,
                            completed = it.tutorialCompleted,
                        ),
                    )
                }
            }
            else -> {
                _uiState.update {
                    it.copy(
                        tutorialState = TutorialStateSnapshot(
                            active = false,
                            stepIndex = 0,
                            isReplay = true,
                            completed = it.tutorialCompleted,
                        ),
                    )
                }
            }
        }
    }

    private fun completeTutorialInternal(isReplay: Boolean) {
        if (!isReplay) {
            saveRepository.markTutorialCompleted()
        }
        _uiState.update { state ->
            val persistedDone = state.tutorialCompleted || !isReplay
            state.copy(
                tutorialCompleted = persistedDone,
                tutorialState = TutorialStateSnapshot(
                    active = false,
                    stepIndex = 0,
                    isReplay = false,
                    completed = persistedDone,
                ),
                saveRecord = if (persistedDone) state.saveRecord.copy(tutorialCompleted = true) else state.saveRecord,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Phase 25: Customizable touch control preferences
    // -------------------------------------------------------------------------

    fun updateControlPreferences(preferences: ControlPreferences) {
        val saved = saveRepository.setControlPreferences(preferences)
        _uiState.update {
            it.copy(
                controlPreferences = saved,
                saveRecord = it.saveRecord.copy(controlPreferences = saved),
            )
        }
    }

    fun setJoystickSize(preset: JoystickSizePreset) {
        soundEngine.playButton()
        updateControlPreferences(_uiState.value.controlPreferences.copy(joystickSize = preset))
    }

    fun setJoystickOpacity(opacity: Float) {
        updateControlPreferences(_uiState.value.controlPreferences.copy(joystickOpacity = opacity))
    }

    fun setJoystickSide(side: ControlSide) {
        soundEngine.playButton()
        updateControlPreferences(_uiState.value.controlPreferences.copy(joystickSide = side))
    }

    fun setSkillButtonSide(side: ControlSide) {
        soundEngine.playButton()
        updateControlPreferences(_uiState.value.controlPreferences.copy(skillButtonSide = side))
    }

    fun resetControlPreferences() {
        soundEngine.playButton()
        val defaults = saveRepository.resetControlPreferences()
        _uiState.update {
            it.copy(
                controlPreferences = defaults,
                saveRecord = it.saveRecord.copy(controlPreferences = defaults),
            )
        }
    }

    fun onHostPause() {
        soundEngine.pause()
        engine.moveInputX = 0f
        engine.moveInputY = 0f
        if (engine.phase == GamePhase.PLAYING) {
            hudSyncAccumulator = 0f
            engine.pause()
            syncHudNow()
        }
    }

    fun onHostResume() {
        soundEngine.resume()
        hudSyncAccumulator = 0f
    }

    fun setMovementInput(x: Float, y: Float) {
        engine.moveInputX = if (x.isFinite()) x else 0f
        engine.moveInputY = if (y.isFinite()) y else 0f
    }

    /**
     * Advances the simulation frame with clamped delta time and throttles Compose HUD
     * state updates to ~15 Hz for smooth 60 fps rendering without unnecessary recompositions.
     */
    fun onFrame(rawDt: Float) {
        if (!rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceAtMost(GameConfig.MAX_DELTA_SECONDS)
        if (engine.phase == GamePhase.PLAYING) {
            frameTimeStats.recordFrameSeconds(rawDt)
        }
        val wasBossPromptPending = engine.bossPromptPending
        engine.step(dt)
        if (engine.bossPromptPending && !wasBossPromptPending) {
            hudSyncAccumulator = 0f
            syncHudNow()
            return
        }
        if (engine.bossPromptPending) {
            // Keep toast and HUD accumulators frozen while player decides on the boss prompt
            return
        }
        if (engine.phase == GamePhase.PLAYING) {
            if (mapChestToastTimer > 0f) {
                mapChestToastTimer = (mapChestToastTimer - dt).coerceAtLeast(0f)
                if (mapChestToastTimer == 0f) {
                    _uiState.update { it.copy(mapChestToast = null) }
                }
            }
            hudSyncAccumulator += dt
            if (hudSyncAccumulator >= HUD_SYNC_INTERVAL_SEC) {
                hudSyncAccumulator = 0f
                syncHudNow()
            }
        }
    }

    fun syncHudNow(
        overrideChoices: List<UpgradeOption>? = null,
        overrideChestReward: ChestRewardSnapshot? = null,
    ) {
        _uiState.update { state ->
            state.copy(
                phase = engine.phase,
                hp = engine.player.hp,
                maxHp = engine.player.maxHp,
                xp = engine.experienceSystem.currentXp,
                xpToNextLevel = engine.experienceSystem.xpToNextLevel,
                level = engine.experienceSystem.level,
                elapsedSeconds = engine.elapsedSeconds,
                kills = engine.kills,
                wave = engine.enemySpawner.currentWave(engine.elapsedSeconds),
                activeEnemies = engine.enemyPool.activeCount,
                upgradeChoices = overrideChoices ?: engine.pendingChoices,
                weapons = engine.weaponManager.buildWeaponBadges(),
                passives = engine.weaponManager.passives.buildBadges(),
                chestReward = overrideChestReward ?: engine.pendingChestReward,
                runStats = engine.buildRunStats(),
                comboCount = engine.comboCount,
                maxCombo = engine.maxCombo,
                comboTimerRatio = engine.comboTimerRatio,
                comboTier = engine.comboTier,
                stageNumber = engine.currentStage,
                stageKills = engine.stageKills,
                stageKillTarget = engine.stageKillTarget,
                bossActive = engine.isBossActive,
                bossHp = engine.activeBossHp,
                bossMaxHp = engine.activeBossMaxHp,
                bossBannerTimer = engine.bossBannerTimer,
                bossPhase = engine.bossPhaseNumber,
                bossPhaseBannerTimer = engine.bossPhaseBannerTimer,
                bossRecovering = engine.isBossRecovering,
                bossIsDemirKurt = engine.isDemirKurtBoss,
                bossShieldActive = engine.isBossShieldActive,
                bossShieldHp = engine.bossShieldHp,
                bossShieldMaxHp = engine.bossShieldMaxHp,
                bossInvulnerable = engine.isBossInvulnerable,
                bossBurrowed = engine.isBossBurrowed,
                bossEchoCount = engine.bossEchoCount,
                bossProfile = engine.activeBossProfile,
                bossShieldBrokenFlash = engine.bossShieldBrokenFlash,
                bossConfirmPromptVisible = engine.bossPromptPending && engine.phase == GamePhase.PLAYING,
                bossSummonAvailable = engine.bossSummonDeferred && !engine.bossSpawned && engine.gameMode == GameMode.CAMPAIGN,
                unlockedRegionIds = state.saveRecord.unlockedRegionIds,
                completedRegionIds = state.saveRecord.completedRegionIds,
                gold = state.saveRecord.gold,
                blessingChoices = engine.pendingBlessingChoices,
                activeBlessings = engine.blessingSystem.buildBadges(),
                activeSynergies = engine.blessingSystem.buildSynergySnapshots(),
                relicChoices = engine.pendingRelicChoices,
                activeRegionalRelics = engine.regionalRelicSystem.buildBadges(),
                spiritShieldHp = engine.player.spiritShieldHp,
                spiritShieldMaxHp = engine.player.spiritShieldMaxHp,
                wolfInstinctActive = engine.blessingSystem.wolfInstinctTimer > 0f,
                cursesEnabled = engine.cursesEnabled,
                activeCurse = engine.regionCurseSystem.activeCurse,
                cursePhase = engine.regionCurseSystem.phase,
                curseWarningTimer = engine.regionCurseSystem.warningTimer,
                meta = state.saveRecord.meta,
                lastStandUsed = engine.player.lastStandUsedThisRun,
                gameMode = engine.gameMode,
                activeTrialProgress = if (engine.gameMode == GameMode.TRIAL) engine.currentTrialProgressSnapshot() else null,
                activeMasteryTrialProgress = if (engine.gameMode == GameMode.MASTERY_TRIAL) engine.currentMasteryTrialProgressSnapshot() else null,
                endlessHud = if (engine.gameMode == GameMode.ENDLESS) engine.currentEndlessHudSnapshot() else state.endlessHud,
                isEndlessUnlocked = saveRepository.isEndlessUnlocked(state.saveRecord),
                completedTrialIds = state.saveRecord.completedTrialIds,
                claimedTrialRewardIds = state.saveRecord.claimedTrialRewardIds,
                trialBestTimes = state.saveRecord.trialBestTimes,
                trialBestKills = state.saveRecord.trialBestKills,
                endlessBestRecord = state.saveRecord.endlessBestRecord,
                selectedClassId = state.saveRecord.selectedClassId,
                unlockedClassIds = state.saveRecord.unlockedClassIds,
                classMasteryMap = state.saveRecord.classMasteryMap,
                classBestRecords = state.saveRecord.classBestRecords,
                completedMasteryTrialIds = state.saveRecord.completedMasteryTrialIds,
                claimedMasteryRewardIds = state.saveRecord.claimedMasteryRewardIds,
                masteryTrialBestTimes = state.saveRecord.masteryTrialBestTimes,
                selectedLegendaryMods = state.saveRecord.selectedLegendaryMods,
                classSkillHud = engine.classSkillHudSnapshot(),
            )
        }
    }

    /**
     * On-demand diagnostic snapshot for debug builds (never called per frame).
     */
    fun getRuntimeDiagnosticsSnapshot(): RuntimeDiagnosticsSnapshot = RuntimeDiagnosticsSnapshot(
        audio = soundEngine.diagnosticsSnapshot(),
        enemies = PoolUsageSnapshot(engine.enemyPool.activeCount, engine.enemyPool.capacity),
        gems = PoolUsageSnapshot(engine.gemPool.activeCount, engine.gemPool.capacity),
        particles = PoolUsageSnapshot(engine.particlePool.activeCount, engine.particlePool.capacity),
        damageTexts = PoolUsageSnapshot(engine.damageTextPool.activeCount, engine.damageTextPool.capacity),
        impactRings = PoolUsageSnapshot(engine.impactRingPool.activeCount, engine.impactRingPool.capacity),
        projectiles = PoolUsageSnapshot(engine.weaponManager.projectilePool.activeCount, engine.weaponManager.projectilePool.capacity),
        lightnings = PoolUsageSnapshot(engine.weaponManager.lightningPool.activeCount, engine.weaponManager.lightningPool.capacity),
        shockwaves = PoolUsageSnapshot(engine.weaponManager.shockwavePool.activeCount, engine.weaponManager.shockwavePool.capacity),
        spectralChains = PoolUsageSnapshot(engine.weaponManager.spectralChainPool.activeCount, engine.weaponManager.spectralChainPool.capacity),
        chests = PoolUsageSnapshot(engine.weaponManager.chestPool.activeCount, engine.weaponManager.chestPool.capacity),
        mapChests = PoolUsageSnapshot(engine.mapChestSystem.pool.activeCount, engine.mapChestSystem.pool.capacity),
        lastFrameMs = frameTimeStats.lastFrameMs,
        avgFrameMs = frameTimeStats.avgFrameMs,
        worstFrameMs = frameTimeStats.worstFrameMs,
    )

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }

    companion object {
        private const val HUD_SYNC_INTERVAL_SEC = 0.066f
        private const val MAP_CHEST_TOAST_SEC = 2.8f
    }
}
