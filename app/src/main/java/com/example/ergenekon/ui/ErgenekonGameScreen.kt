package com.example.ergenekon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.BuildConfig
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.ControlSide
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.TutorialHighlightTarget
import com.example.ergenekon.model.resolveControlLayout
import com.example.ergenekon.renderer.GameCanvas
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.renderer.PixelSpriteAtlas
import com.example.ergenekon.ui.components.ActiveSkillButton
import com.example.ergenekon.ui.components.BestiaryOverlay
import com.example.ergenekon.ui.components.BlessingSelectOverlay
import com.example.ergenekon.ui.components.RegionalRelicInspectDialog
import com.example.ergenekon.ui.components.RegionalRelicSelectOverlay
import com.example.ergenekon.engine.emanet.RegionalRelicBadgeSnapshot
import com.example.ergenekon.ui.components.BossConfirmOverlay
import com.example.ergenekon.ui.components.ChestRewardOverlay
import com.example.ergenekon.ui.components.ClassSelectOverlay
import com.example.ergenekon.ui.components.EndlessOverlay
import com.example.ergenekon.ui.components.GameHud
import com.example.ergenekon.ui.components.GameOverOverlay
import com.example.ergenekon.ui.components.HallOfAncestorsOverlay
import com.example.ergenekon.ui.components.HeroGearOverlay
import com.example.ergenekon.ui.components.LevelUpOverlay
import com.example.ergenekon.ui.components.MainMenuOverlay
import com.example.ergenekon.ui.components.PauseOverlay
import com.example.ergenekon.ui.components.RegionSelectOverlay
import com.example.ergenekon.ui.components.SettingsOverlay
import com.example.ergenekon.ui.components.StageClearOverlay
import com.example.ergenekon.ui.components.TrialsOverlay
import com.example.ergenekon.ui.components.TutorialCard
import com.example.ergenekon.ui.components.VirtualJoystick
import com.example.ergenekon.viewmodel.GameViewModel

/**
 * Root game screen wiring the single lifecycle-bound VSync delta-time loop,
 * GameCanvas, hardware keyboard (WASD/Arrows), virtual touch joystick, HUD, and overlays.
 */
@Composable
fun ErgenekonGameScreen(viewModel: GameViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val atlas = remember { PixelSpriteAtlas() }
    val envAtlas = remember { EnvironmentAtlas() }
    var showGearOverlay by rememberSaveable { mutableStateOf(false) }
    var showBestiaryOverlay by rememberSaveable { mutableStateOf(false) }
    var showRegionsOverlay by rememberSaveable { mutableStateOf(false) }
    var showHallOverlay by rememberSaveable { mutableStateOf(false) }
    var showTrialsOverlay by rememberSaveable { mutableStateOf(false) }
    var showEndlessOverlay by rememberSaveable { mutableStateOf(false) }
    var showClassSelectOverlay by rememberSaveable { mutableStateOf(false) }
    var showSettingsOverlay by rememberSaveable { mutableStateOf(false) }
    var inspectedRelic by remember { mutableStateOf<RegionalRelicBadgeSnapshot?>(null) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val currentPhase by rememberUpdatedState(state.phase)
    val focusRequester = remember { FocusRequester() }

    // Track hardware keyboard directional state (for Chromebook / desktop emulator / keyboard)
    val pressedKeys = remember { HashSet<Key>() }
    var joystickX by remember { mutableStateOf(0f) }
    var joystickY by remember { mutableStateOf(0f) }

    fun pushCombinedMovement() {
        var kx = 0f
        var ky = 0f
        if (pressedKeys.contains(Key.A) || pressedKeys.contains(Key.DirectionLeft)) kx -= 1f
        if (pressedKeys.contains(Key.D) || pressedKeys.contains(Key.DirectionRight)) kx += 1f
        if (pressedKeys.contains(Key.W) || pressedKeys.contains(Key.DirectionUp)) ky -= 1f
        if (pressedKeys.contains(Key.S) || pressedKeys.contains(Key.DirectionDown)) ky += 1f

        val finalX = if (kx != 0f || ky != 0f) kx else joystickX
        val finalY = if (kx != 0f || ky != 0f) ky else joystickY
        viewModel.setMovementInput(finalX, finalY)
    }

    // Back button behavior for sub-screens and overlays
    BackHandler(
        enabled = state.phase != GamePhase.MAIN_MENU ||
            showGearOverlay ||
            showBestiaryOverlay ||
            showRegionsOverlay ||
            showHallOverlay ||
            showTrialsOverlay ||
            showEndlessOverlay ||
            showClassSelectOverlay ||
            showSettingsOverlay ||
            inspectedRelic != null,
    ) {
        when {
            inspectedRelic != null -> {
                inspectedRelic = null
                if (state.phase == GamePhase.PAUSED && !showSettingsOverlay) {
                    viewModel.resumeGame()
                }
            }
            showSettingsOverlay -> showSettingsOverlay = false
            showGearOverlay -> showGearOverlay = false
            showBestiaryOverlay -> showBestiaryOverlay = false
            showRegionsOverlay -> showRegionsOverlay = false
            showHallOverlay -> showHallOverlay = false
            showTrialsOverlay -> showTrialsOverlay = false
            showEndlessOverlay -> showEndlessOverlay = false
            showClassSelectOverlay -> showClassSelectOverlay = false
            state.bossConfirmPromptVisible -> viewModel.deferBossSpawn()
            state.phase == GamePhase.PLAYING -> viewModel.pauseGame()
            state.phase == GamePhase.PAUSED -> viewModel.resumeGame()
            state.phase == GamePhase.GAME_OVER -> viewModel.returnToMenu()
            state.phase == GamePhase.LEVEL_UP -> Unit // Player picks one blessing to continue
            state.phase == GamePhase.BLESSING_SELECT -> Unit // Player chooses one Ancient Blessing
            state.phase == GamePhase.RELIC_SELECT -> Unit // Player chooses one Regional Relic
            state.phase == GamePhase.CHEST_REWARD -> viewModel.dismissChestReward()
            state.phase == GamePhase.STAGE_CLEAR -> Unit // Player chooses next map or menu
            state.phase == GamePhase.MAIN_MENU -> Unit
        }
    }

    // Auto-pause game and audio when the host leaves foreground; resume timing cleanly on return
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onHostPause()
                Lifecycle.Event.ON_RESUME -> viewModel.onHostResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun closeAllSubOverlays() {
        showGearOverlay = false
        showBestiaryOverlay = false
        showRegionsOverlay = false
        showHallOverlay = false
        showTrialsOverlay = false
        showEndlessOverlay = false
        showClassSelectOverlay = false
        showSettingsOverlay = false
    }

    // Clear stale input, auto-close incompatible sub-overlays, and request focus on PLAYING
    LaunchedEffect(state.phase) {
        if (state.phase == GamePhase.PLAYING) {
            closeAllSubOverlays()
            runCatching { focusRequester.requestFocus() }
        } else {
            if (state.phase != GamePhase.MAIN_MENU) {
                showGearOverlay = false
                showBestiaryOverlay = false
                showRegionsOverlay = false
                showTrialsOverlay = false
                showEndlessOverlay = false
                showClassSelectOverlay = false
                if (state.phase != GamePhase.PAUSED) {
                    showSettingsOverlay = false
                }
                if (state.phase != GamePhase.STAGE_CLEAR && state.phase != GamePhase.GAME_OVER) {
                    showHallOverlay = false
                }
            }
            pressedKeys.clear()
            joystickX = 0f
            joystickY = 0f
            viewModel.setMovementInput(0f, 0f)
        }
    }

    LaunchedEffect(state.phase, state.activeRegionalRelics.isEmpty()) {
        if (state.phase != GamePhase.PLAYING && state.phase != GamePhase.PAUSED) {
            inspectedRelic = null
        } else if (state.activeRegionalRelics.isEmpty()) {
            inspectedRelic = null
        }
    }

    LaunchedEffect(state.bossConfirmPromptVisible) {
        if (state.bossConfirmPromptVisible) {
            pressedKeys.clear()
            joystickX = 0f
            joystickY = 0f
            viewModel.setMovementInput(0f, 0f)
        }
    }

    // Single lifecycle-scoped VSync delta-time loop: pauses strictly in background and
    // resets lastNanos to 0L on every resume so extreme dt spikes can never happen.
    // Avoids unnecessary 60Hz canvas redraws while the simulation is frozen in overlays.
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = 0L
            var lastFrozenPhase: GamePhase? = null
            while (true) {
                withFrameNanos { nowNanos ->
                    if (lastNanos != 0L && nowNanos > lastNanos) {
                        val dt = (nowNanos - lastNanos) / 1_000_000_000f
                        viewModel.onFrame(dt)
                    }
                    lastNanos = nowNanos
                    val activePhase = currentPhase
                    val isAnimatedPhase = activePhase == GamePhase.PLAYING || activePhase == GamePhase.MAIN_MENU
                    if (isAnimatedPhase) {
                        lastFrozenPhase = null
                        frameTick = nowNanos
                    } else if (lastFrozenPhase != activePhase) {
                        lastFrozenPhase = activePhase
                        frameTick = nowNanos
                    }
                }
            }
        }
    }

    val gameStrings = remember(state.language) { GameStrings.forLanguage(state.language) }

    CompositionLocalProvider(LocalGameStrings provides gameStrings) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                val isDown = event.type == KeyEventType.KeyDown
                val isUp = event.type == KeyEventType.KeyUp
                when (event.key) {
                    Key.W, Key.A, Key.S, Key.D,
                    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight,
                    -> {
                        if (!state.bossConfirmPromptVisible) {
                            if (isDown) pressedKeys.add(event.key)
                            else if (isUp) pressedKeys.remove(event.key)
                            pushCombinedMovement()
                        }
                        true
                    }
                    Key.Escape, Key.P -> {
                        if (isDown) {
                            if (state.phase == GamePhase.PLAYING) viewModel.pauseGame()
                            else if (state.phase == GamePhase.PAUSED) viewModel.resumeGame()
                        }
                        true
                    }
                    else -> false
                }
            },
    ) {
        // Live pixel-art world rendered beneath HUD & overlays
        GameCanvas(
            engine = viewModel.engine,
            frameTick = frameTick,
            modifier = Modifier.fillMaxSize(),
            atlas = atlas,
            envAtlas = envAtlas,
        )

        when (state.phase) {
            GamePhase.MAIN_MENU -> {
                MainMenuOverlay(
                    state = state,
                    atlas = atlas,
                    onPlayClick = {
                        closeAllSubOverlays()
                        viewModel.startGame(state.selectedRegionId)
                    },
                    onSoundToggle = { viewModel.toggleSound() },
                    onLanguageSelect = { viewModel.setLanguage(it) },
                    onOpenGear = {
                        closeAllSubOverlays()
                        showGearOverlay = true
                    },
                    onOpenBestiary = {
                        closeAllSubOverlays()
                        showBestiaryOverlay = true
                    },
                    onOpenRegions = {
                        closeAllSubOverlays()
                        showRegionsOverlay = true
                    },
                    onOpenHallOfAncestors = {
                        closeAllSubOverlays()
                        showHallOverlay = true
                    },
                    onOpenTrials = {
                        closeAllSubOverlays()
                        showTrialsOverlay = true
                    },
                    onOpenEndless = {
                        closeAllSubOverlays()
                        showEndlessOverlay = true
                    },
                    onOpenClasses = {
                        closeAllSubOverlays()
                        showClassSelectOverlay = true
                    },
                    onOpenSettings = {
                        closeAllSubOverlays()
                        showSettingsOverlay = true
                    },
                )
                if (showGearOverlay) {
                    HeroGearOverlay(
                        atlas = atlas,
                        ownedItemIds = state.ownedItemIds,
                        equippedGear = state.equippedGear,
                        onEquip = { viewModel.equipItem(it) },
                        onUnequip = { viewModel.unequipSlot(it) },
                        onClose = { showGearOverlay = false },
                    )
                }
                if (showBestiaryOverlay) {
                    BestiaryOverlay(
                        atlas = atlas,
                        stats = state.bestiaryStats,
                        onClose = { showBestiaryOverlay = false },
                    )
                }
                if (showRegionsOverlay) {
                    RegionSelectOverlay(
                        selectedRegionId = state.selectedRegionId,
                        unlockedRegionIds = state.unlockedRegionIds,
                        completedRegionIds = state.completedRegionIds,
                        claimedFirstClearIds = state.saveRecord.claimedFirstClearIds,
                        gold = state.gold,
                        cursesEnabled = state.cursesEnabled,
                        envAtlas = envAtlas,
                        onToggleCurses = { viewModel.setCursesEnabled(it) },
                        onSelectAndEnter = { regionId ->
                            viewModel.selectRegion(regionId)
                            showRegionsOverlay = false
                            viewModel.startGame(regionId)
                        },
                        onClose = { showRegionsOverlay = false },
                    )
                }
                if (showHallOverlay) {
                    HallOfAncestorsOverlay(
                        meta = state.meta,
                        gold = state.gold,
                        completedRegionIds = state.completedRegionIds,
                        onPurchaseTalent = { viewModel.purchaseTalent(it) },
                        onToggleRelicEquip = { viewModel.toggleRelicEquip(it) },
                        onClaimAchievement = { viewModel.claimAchievement(it) },
                        onClose = { showHallOverlay = false },
                    )
                }
                if (showTrialsOverlay) {
                    TrialsOverlay(
                        completedTrialIds = state.completedTrialIds,
                        claimedTrialRewardIds = state.claimedTrialRewardIds,
                        trialBestTimes = state.trialBestTimes,
                        gold = state.gold,
                        onStartTrial = { trialId, difficulty ->
                            showTrialsOverlay = false
                            viewModel.startTrial(trialId, difficulty)
                        },
                        onClose = { showTrialsOverlay = false },
                    )
                }
                if (showEndlessOverlay) {
                    EndlessOverlay(
                        isUnlocked = state.isEndlessUnlocked,
                        bestRecord = state.endlessBestRecord,
                        onStartEndless = {
                            if (viewModel.startEndless()) {
                                showEndlessOverlay = false
                            }
                        },
                        onClose = { showEndlessOverlay = false },
                    )
                }
                if (showClassSelectOverlay) {
                    ClassSelectOverlay(
                        atlas = atlas,
                        selectedClassId = state.selectedClassId,
                        unlockedClassIds = state.unlockedClassIds,
                        classMasteryMap = state.classMasteryMap,
                        classBestRecords = state.classBestRecords,
                        selectedLegendaryMods = state.selectedLegendaryMods,
                        completedMasteryTrialIds = state.completedMasteryTrialIds,
                        claimedMasteryRewardIds = state.claimedMasteryRewardIds,
                        masteryTrialBestTimes = state.masteryTrialBestTimes,
                        unlockedRelicIds = state.meta.unlockedRelicIds,
                        onSelectClass = { viewModel.selectHeroClass(it) },
                        onSelectMasteryUpgrade = { classId, level, optId ->
                            viewModel.selectMasteryUpgrade(classId, level, optId)
                        },
                        onSelectLegendaryMod = { classId, modId ->
                            viewModel.selectLegendarySkillMod(classId, modId)
                        },
                        onStartMasteryTrial = { trialId, diff ->
                            if (viewModel.startMasteryTrial(trialId, diff)) {
                                showClassSelectOverlay = false
                            }
                        },
                        onClose = { showClassSelectOverlay = false },
                    )
                }
                if (showSettingsOverlay) {
                    SettingsOverlay(
                        state = state,
                        onClose = { showSettingsOverlay = false },
                        onLanguageSelect = { viewModel.setLanguage(it) },
                        onSoundToggle = { viewModel.toggleSound() },
                        onJoystickSizeChange = { viewModel.setJoystickSize(it) },
                        onJoystickOpacityChange = { viewModel.setJoystickOpacity(it) },
                        onJoystickSideChange = { viewModel.setJoystickSide(it) },
                        onSkillSideChange = { viewModel.setSkillButtonSide(it) },
                        onResetControls = { viewModel.resetControlPreferences() },
                        onReplayTutorial = { viewModel.replayTutorial() },
                    )
                }
            }

            GamePhase.PLAYING -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val layout = resolveControlLayout(
                        viewportWidthDp = maxWidth.value,
                        preferences = state.controlPreferences,
                    )
                    val joyAlign = if (layout.joystickSide == ControlSide.LEFT) {
                        Alignment.BottomStart
                    } else {
                        Alignment.BottomEnd
                    }
                    val skillAlign = if (layout.skillButtonSide == ControlSide.LEFT) {
                        Alignment.BottomStart
                    } else {
                        Alignment.BottomEnd
                    }
                    val highlightTarget = state.tutorialState.highlightTarget

                    GameHud(
                        state = state,
                        onPauseClick = { viewModel.pauseGame() },
                        onSoundToggle = { viewModel.toggleSound() },
                        onSummonBossClick = { viewModel.summonBossNow() },
                        onInspectRelic = { badge ->
                            inspectedRelic = badge
                            viewModel.pauseGame()
                        },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    if (state.tutorialState.active && !state.bossConfirmPromptVisible) {
                        TutorialCard(
                            tutorialState = state.tutorialState,
                            onContinue = { viewModel.advanceTutorial() },
                            onSkip = { viewModel.skipTutorial() },
                            onClose = { viewModel.dismissTutorial() },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = when {
                                        state.bossActive -> 168.dp
                                        state.bossSummonAvailable -> 174.dp
                                        else -> 118.dp
                                    },
                                ),
                        )
                    }

                    VirtualJoystick(
                        onDirectionChanged = { x, y ->
                            joystickX = x
                            joystickY = y
                            pushCombinedMovement()
                        },
                        joystickSize = layout.joystickSizeDp.dp,
                        opacity = state.controlPreferences.joystickOpacity,
                        highlighted = highlightTarget == TutorialHighlightTarget.JOYSTICK,
                        enabled = !state.bossConfirmPromptVisible,
                        modifier = Modifier
                            .align(joyAlign)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(
                                start = if (layout.joystickSide == ControlSide.LEFT) layout.sidePadDp.dp else 0.dp,
                                end = if (layout.joystickSide == ControlSide.RIGHT) layout.sidePadDp.dp else 0.dp,
                                bottom = layout.joystickBottomOffsetDp.dp,
                            ),
                    )

                    ActiveSkillButton(
                        hud = state.classSkillHud,
                        onActivate = { viewModel.activateClassSkill() },
                        buttonSize = layout.skillSizeDp.dp,
                        highlighted = highlightTarget == TutorialHighlightTarget.SKILL_BUTTON,
                        enabled = !state.bossConfirmPromptVisible,
                        modifier = Modifier
                            .align(skillAlign)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(
                                start = if (layout.skillButtonSide == ControlSide.LEFT) (layout.sidePadDp + 4f).dp else 0.dp,
                                end = if (layout.skillButtonSide == ControlSide.RIGHT) (layout.sidePadDp + 4f).dp else 0.dp,
                                bottom = layout.skillBottomOffsetDp.dp,
                            ),
                    )

                    if (state.bossConfirmPromptVisible) {
                        BossConfirmOverlay(
                            stageNumber = state.stageNumber,
                            onConfirm = { viewModel.confirmBossSpawn() },
                            onDefer = { viewModel.deferBossSpawn() },
                        )
                    }
                }
            }

            GamePhase.LEVEL_UP -> {
                GameHud(
                    state = state,
                    onPauseClick = {},
                    onSoundToggle = { viewModel.toggleSound() },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                LevelUpOverlay(
                    level = state.level,
                    choices = state.upgradeChoices,
                    onSelectUpgrade = { viewModel.selectUpgrade(it) },
                )
            }

            GamePhase.BLESSING_SELECT -> {
                GameHud(
                    state = state,
                    onPauseClick = {},
                    onSoundToggle = { viewModel.toggleSound() },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                BlessingSelectOverlay(
                    level = state.level,
                    choices = state.blessingChoices,
                    onSelectBlessing = { viewModel.selectBlessing(it) },
                )
            }

            GamePhase.RELIC_SELECT -> {
                GameHud(
                    state = state,
                    onPauseClick = {},
                    onSoundToggle = { viewModel.toggleSound() },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                RegionalRelicSelectOverlay(
                    stageNumber = state.stageNumber,
                    choices = state.relicChoices,
                    onSelectRelic = { viewModel.selectRegionalRelic(it) },
                )
            }

            GamePhase.CHEST_REWARD -> {
                GameHud(
                    state = state,
                    onPauseClick = {},
                    onSoundToggle = { viewModel.toggleSound() },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                val reward = state.chestReward
                if (reward != null) {
                    ChestRewardOverlay(
                        reward = reward,
                        onClaim = { viewModel.dismissChestReward() },
                    )
                } else {
                    LaunchedEffect(state.phase) {
                        viewModel.dismissChestReward()
                    }
                }
            }

            GamePhase.STAGE_CLEAR -> {
                StageClearOverlay(
                    state = state,
                    onNextStage = { viewModel.proceedToNextStage() },
                    onMainMenu = {
                        showHallOverlay = false
                        viewModel.returnToMenu()
                    },
                    onOpenHallOfAncestors = { showHallOverlay = true },
                    onReplayFinalRegion = {
                        showHallOverlay = false
                        viewModel.replayFinalRegion()
                    },
                )
                if (showHallOverlay) {
                    HallOfAncestorsOverlay(
                        meta = state.meta,
                        gold = state.gold,
                        completedRegionIds = state.completedRegionIds,
                        onPurchaseTalent = { viewModel.purchaseTalent(it) },
                        onToggleRelicEquip = { viewModel.toggleRelicEquip(it) },
                        onClaimAchievement = { viewModel.claimAchievement(it) },
                        onClose = { showHallOverlay = false },
                    )
                }
            }

            GamePhase.PAUSED -> {
                GameHud(
                    state = state,
                    onPauseClick = { viewModel.resumeGame() },
                    onSoundToggle = { viewModel.toggleSound() },
                    onInspectRelic = { badge -> inspectedRelic = badge },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                PauseOverlay(
                    state = state,
                    onResume = { viewModel.resumeGame() },
                    onRestart = { viewModel.restartCurrentMode() },
                    onMainMenu = { viewModel.returnToMenu() },
                    onSoundToggle = { viewModel.toggleSound() },
                    onLanguageSelect = { viewModel.setLanguage(it) },
                    onOpenSettings = { showSettingsOverlay = true },
                    debugDiagnosticsProvider = if (BuildConfig.DEBUG) {
                        { viewModel.getRuntimeDiagnosticsSnapshot().toCompactReport() }
                    } else {
                        null
                    },
                )
                if (showSettingsOverlay) {
                    SettingsOverlay(
                        state = state,
                        onClose = { showSettingsOverlay = false },
                        onLanguageSelect = { viewModel.setLanguage(it) },
                        onSoundToggle = { viewModel.toggleSound() },
                        onJoystickSizeChange = { viewModel.setJoystickSize(it) },
                        onJoystickOpacityChange = { viewModel.setJoystickOpacity(it) },
                        onJoystickSideChange = { viewModel.setJoystickSide(it) },
                        onSkillSideChange = { viewModel.setSkillButtonSide(it) },
                        onResetControls = { viewModel.resetControlPreferences() },
                        onReplayTutorial = {
                            showSettingsOverlay = false
                            viewModel.replayTutorial()
                        },
                    )
                }
            }

            GamePhase.GAME_OVER -> {
                GameOverOverlay(
                    state = state,
                    onRestart = { viewModel.restartCurrentMode() },
                    onMainMenu = {
                        showHallOverlay = false
                        viewModel.returnToMenu()
                    },
                    onOpenHallOfAncestors = { showHallOverlay = true },
                )
                if (showHallOverlay) {
                    HallOfAncestorsOverlay(
                        meta = state.meta,
                        gold = state.gold,
                        completedRegionIds = state.completedRegionIds,
                        onPurchaseTalent = { viewModel.purchaseTalent(it) },
                        onToggleRelicEquip = { viewModel.toggleRelicEquip(it) },
                        onClaimAchievement = { viewModel.claimAchievement(it) },
                        onClose = { showHallOverlay = false },
                    )
                }
            }
        }

        val activeInspectedRelic = inspectedRelic
        if (activeInspectedRelic != null) {
            RegionalRelicInspectDialog(
                badge = activeInspectedRelic,
                onDismiss = {
                    inspectedRelic = null
                    if (state.phase == GamePhase.PAUSED && !showSettingsOverlay) {
                        viewModel.resumeGame()
                    }
                },
            )
        }
    }
    }
}
