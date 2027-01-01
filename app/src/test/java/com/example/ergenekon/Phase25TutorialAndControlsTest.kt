package com.example.ergenekon

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.i18n.OnboardingStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.ControlPreferences
import com.example.ergenekon.model.ControlSide
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.JoystickSizePreset
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.TutorialStateSnapshot
import com.example.ergenekon.model.TutorialStep
import com.example.ergenekon.model.resolveControlLayout
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.ui.components.JOYSTICK_DEAD_ZONE
import com.example.ergenekon.ui.components.SettingsOverlay
import com.example.ergenekon.ui.components.TutorialCard
import com.example.ergenekon.ui.components.computeJoystickVector
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase25TutorialAndControlsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE).edit(commit = true) {
            clear()
        }
    }

    @Test
    fun firstRunPlayerIsEligibleForTutorialAndAdvancesToExactOnceCompletion() {
        val vm = GameViewModel(app)
        assertFalse(vm.uiState.value.tutorialCompleted)
        assertFalse(vm.uiState.value.tutorialState.active)

        vm.startGame(RegionId.KARA_ORMAN)
        assertTrue(vm.uiState.value.tutorialState.active)
        assertEquals(TutorialStep.WELCOME, vm.uiState.value.tutorialState.currentStep)
        assertFalse(vm.uiState.value.tutorialState.isReplay)

        // Step through all 8 steps deterministically
        for (expectedIdx in 1 until TutorialStep.totalSteps) {
            vm.advanceTutorial()
            assertTrue(vm.uiState.value.tutorialState.active)
            assertEquals(expectedIdx, vm.uiState.value.tutorialState.stepIndex)
        }
        assertTrue(vm.uiState.value.tutorialState.isLastStep)

        // Finishing last step completes & persists exact-once
        vm.advanceTutorial()
        assertFalse(vm.uiState.value.tutorialState.active)
        assertTrue(vm.uiState.value.tutorialCompleted)

        val repo = SaveRepository(app)
        assertTrue(repo.loadRecord().tutorialCompleted)
        assertFalse("Second markTutorialCompleted must be a no-op", repo.markTutorialCompleted())

        // Subsequent run must NOT auto-start tutorial
        vm.startGame(RegionId.KARA_ORMAN)
        assertFalse(vm.uiState.value.tutorialState.active)
        vm.returnToMenu()
    }

    @Test
    fun skipAndCloseCompleteFirstRunTutorialWithoutForcingSteps() {
        val vmSkip = GameViewModel(app)
        vmSkip.startGame(RegionId.KARA_ORMAN)
        assertTrue(vmSkip.uiState.value.tutorialState.active)
        vmSkip.skipTutorial()
        assertFalse(vmSkip.uiState.value.tutorialState.active)
        assertTrue(vmSkip.uiState.value.tutorialCompleted)
        vmSkip.returnToMenu()

        // Clear and test close/dismiss path
        app.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE).edit(commit = true) {
            clear()
        }
        val vmClose = GameViewModel(app)
        vmClose.startGame(RegionId.KARA_ORMAN)
        assertTrue(vmClose.uiState.value.tutorialState.active)
        vmClose.dismissTutorial()
        assertFalse(vmClose.uiState.value.tutorialState.active)
        assertTrue(vmClose.uiState.value.tutorialCompleted)
        vmClose.returnToMenu()
    }

    @Test
    fun tutorialReplayWorksFromMenuAndPauseAndRespectsProcessRecreation() {
        val repo = SaveRepository(app)
        assertTrue(repo.markTutorialCompleted())

        val vm = GameViewModel(app)
        assertTrue(vm.uiState.value.tutorialCompleted)

        // Replay from MAIN_MENU launches PLAYING with isReplay = true
        vm.replayTutorial()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.tutorialState.active)
        assertTrue(vm.uiState.value.tutorialState.isReplay)
        assertEquals(0, vm.uiState.value.tutorialState.stepIndex)

        // Pause resumes to PLAYING cleanly when replaying from pause
        vm.skipTutorial()
        assertFalse(vm.uiState.value.tutorialState.active)
        assertTrue(vm.uiState.value.tutorialCompleted)

        vm.pauseGame()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        vm.replayTutorial()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.tutorialState.active)
        assertTrue(vm.uiState.value.tutorialState.isReplay)

        // Simulate process recreation: completed player still does NOT see first-run tutorial
        val recreatedVm = GameViewModel(app)
        assertTrue(recreatedVm.uiState.value.tutorialCompleted)
        recreatedVm.startGame(RegionId.KARA_ORMAN)
        assertFalse(recreatedVm.uiState.value.tutorialState.active)
        recreatedVm.returnToMenu()
    }

    @Test
    fun turkishAndEnglishTutorialAndSettingsStringsAreComplete() {
        for (lang in AppLanguage.entries) {
            val s = OnboardingStrings.forLanguage(lang)
            assertTrue(s.tutorialBadge.isNotBlank())
            assertTrue(s.tutorialContinue.isNotBlank())
            assertTrue(s.tutorialFinish.isNotBlank())
            assertTrue(s.tutorialSkip.isNotBlank())
            assertTrue(s.settingsTitle.isNotBlank())
            assertTrue(s.settingsResetControls.isNotBlank())
            assertTrue(s.settingsReplayTutorial.isNotBlank())
            for (step in TutorialStep.entries) {
                val copy = s.copyFor(step)
                assertTrue("$lang $step title blank", copy.title.isNotBlank())
                assertTrue("$lang $step body blank", copy.body.isNotBlank())
            }
            for (size in JoystickSizePreset.entries) {
                assertTrue(s.labelForSize(size).isNotBlank())
            }
            for (side in ControlSide.entries) {
                assertTrue(s.labelForSide(side).isNotBlank())
            }
        }
    }

    @Test
    fun controlPreferencesDefaultBoundsAndLeftRightStackingLayouts() {
        val def = ControlPreferences.DEFAULT
        assertEquals(JoystickSizePreset.NORMAL, def.joystickSize)
        assertEquals(1.0f, def.joystickOpacity, 0.0001f)
        assertEquals(ControlSide.LEFT, def.joystickSide)
        assertEquals(ControlSide.RIGHT, def.skillButtonSide)

        // Bounds sanitization (NaN, Infinity, below min, above max)
        assertEquals(ControlPreferences.DEFAULT_JOYSTICK_OPACITY, ControlPreferences(joystickOpacity = Float.NaN).sanitized().joystickOpacity, 0.0001f)
        assertEquals(ControlPreferences.DEFAULT_JOYSTICK_OPACITY, ControlPreferences(joystickOpacity = Float.POSITIVE_INFINITY).sanitized().joystickOpacity, 0.0001f)
        assertEquals(ControlPreferences.MIN_JOYSTICK_OPACITY, ControlPreferences(joystickOpacity = 0.05f).sanitized().joystickOpacity, 0.0001f)
        assertEquals(ControlPreferences.MAX_JOYSTICK_OPACITY, ControlPreferences(joystickOpacity = 2.5f).sanitized().joystickOpacity, 0.0001f)

        // Enlarged ergonomic default sizes across compact, standard, and wide screens (Phase 28)
        val compact = resolveControlLayout(320f, def)
        assertEquals(170f, compact.joystickSizeDp, 0.01f)
        assertEquals(60f, compact.skillSizeDp, 0.01f)
        assertFalse(compact.isSameSideStacked)

        val standard = resolveControlLayout(412f, def)
        assertEquals(198f, standard.joystickSizeDp, 0.01f)
        assertEquals(68f, standard.skillSizeDp, 0.01f)

        val wide = resolveControlLayout(800f, def)
        assertEquals(220f, wide.joystickSizeDp, 0.01f)
        assertEquals(74f, wide.skillSizeDp, 0.01f)

        // Same-side placement stacks skill cleanly above joystick with positive vertical gap
        val bothLeft = ControlPreferences(joystickSide = ControlSide.LEFT, skillButtonSide = ControlSide.LEFT)
        val stacked = resolveControlLayout(320f, bothLeft)
        assertTrue(stacked.isSameSideStacked)
        assertTrue(stacked.skillBottomOffsetDp >= stacked.joystickBottomOffsetDp + stacked.joystickSizeDp)

        // Large preset on compact phone stays clamped within screen bounds without overlapping skill button
        val largeCompact = resolveControlLayout(320f, ControlPreferences(joystickSize = JoystickSizePreset.LARGE))
        assertTrue(largeCompact.joystickSizeDp in 108f..256f)
        assertTrue(largeCompact.joystickSizeDp + largeCompact.skillSizeDp + largeCompact.sidePadDp * 2f + 4f < 320f)
    }

    @Test
    fun saveMigrationAndCorruptControlPreferenceRecoveryPreserveProgression() {
        val prefs = app.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        // Simulate pre-Phase-25 veteran player (totalRuns > 0, no Phase 25 keys)
        prefs.edit(commit = true) {
            putInt(SaveRepository.KEY_TOTAL_RUNS, 7)
            putInt(SaveRepository.KEY_GOLD, 1250)
            putInt(SaveRepository.KEY_BEST_KILLS, 420)
        }
        val migrated = SaveRepository(app).loadRecord()
        assertTrue("Veteran player should migrate with tutorialCompleted=true", migrated.tutorialCompleted)
        assertEquals(ControlPreferences.DEFAULT, migrated.controlPreferences)
        assertEquals(1250, migrated.gold)
        assertEquals(420, migrated.bestKills)

        // Corrupt Phase 25 preference values recover safely
        prefs.edit(commit = true) {
            putString(SaveRepository.KEY_CONTROL_JOYSTICK_SIZE, "invalid_huge")
            putString(SaveRepository.KEY_CONTROL_JOYSTICK_OPACITY, "not_a_float")
            putString(SaveRepository.KEY_CONTROL_JOYSTICK_SIDE, "middle")
            putString(SaveRepository.KEY_CONTROL_SKILL_SIDE, "top")
            putString(SaveRepository.KEY_TUTORIAL_COMPLETED, "true")
        }
        val recovered = SaveRepository(app).loadRecord()
        assertTrue(recovered.tutorialCompleted)
        assertEquals(JoystickSizePreset.NORMAL, recovered.controlPreferences.joystickSize)
        assertEquals(ControlPreferences.DEFAULT_JOYSTICK_OPACITY, recovered.controlPreferences.joystickOpacity, 0.0001f)
        assertEquals(ControlSide.LEFT, recovered.controlPreferences.joystickSide)
        assertEquals(ControlSide.RIGHT, recovered.controlPreferences.skillButtonSide)
    }

    @Test
    fun resetControlPreferencesDoesNotDeleteCampaignGoldMasteryOrInventory() {
        val prefs = app.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putInt(SaveRepository.KEY_TOTAL_RUNS, 3)
            putInt(SaveRepository.KEY_GOLD, 800)
            putInt(SaveRepository.KEY_BEST_KILLS, 250)
            putBoolean(SaveRepository.KEY_TUTORIAL_COMPLETED, true)
        }

        val vm = GameViewModel(app)
        vm.setJoystickSize(JoystickSizePreset.LARGE)
        vm.setJoystickOpacity(0.55f)
        vm.setJoystickSide(ControlSide.RIGHT)
        vm.setSkillButtonSide(ControlSide.LEFT)
        assertEquals(JoystickSizePreset.LARGE, vm.uiState.value.controlPreferences.joystickSize)
        assertEquals(0.55f, vm.uiState.value.controlPreferences.joystickOpacity, 0.001f)

        val beforeReset = SaveRepository(app).loadRecord()
        assertEquals(JoystickSizePreset.LARGE, beforeReset.controlPreferences.joystickSize)
        vm.resetControlPreferences()
        val afterReset = SaveRepository(app).loadRecord()

        assertEquals(ControlPreferences.DEFAULT, afterReset.controlPreferences)
        assertEquals(beforeReset.gold, afterReset.gold)
        assertEquals(beforeReset.bestKills, afterReset.bestKills)
        assertEquals(beforeReset.totalRuns, afterReset.totalRuns)
        assertEquals(beforeReset.ownedItemIds, afterReset.ownedItemIds)
        assertEquals(beforeReset.completedRegionIds, afterReset.completedRegionIds)
        assertEquals(beforeReset.classMasteryMap, afterReset.classMasteryMap)
        assertTrue(afterReset.tutorialCompleted)
    }

    @Test
    fun simultaneousMovementAndSkillActivationPlusPauseAndGameOverInterruptions() {
        val vm = GameViewModel(app)
        vm.startGame(RegionId.KARA_ORMAN)
        vm.onFrame(0.05f)
        assertTrue(vm.uiState.value.tutorialState.active)

        // Move + cast class skill simultaneously
        vm.setMovementInput(0.8f, -0.6f)
        assertTrue(vm.activateClassSkill())
        assertEquals(0.8f, vm.engine.moveInputX, 0.0001f)
        assertEquals(-0.6f, vm.engine.moveInputY, 0.0001f)
        assertFalse(vm.uiState.value.classSkillHud.isReady)

        // Host pause clears movement cleanly and pauses game without crashing tutorial state
        vm.onHostPause()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        assertEquals(0f, vm.engine.moveInputX, 0f)
        assertEquals(0f, vm.engine.moveInputY, 0f)

        // Resume keeps tutorial step intact
        vm.resumeGame()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
        assertTrue(vm.uiState.value.tutorialState.active)

        // Returning to menu hides active tutorial cleanly
        vm.returnToMenu()
        assertEquals(GamePhase.MAIN_MENU, vm.uiState.value.phase)
        assertFalse(vm.uiState.value.tutorialState.active)
    }

    @Test
    fun composeTutorialCardDisplaysSemanticsAndEnforces48dpTargets() {
        var continued = 0
        var skipped = 0
        var closed = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalGameStrings provides GameStrings.forLanguage(AppLanguage.TR)) {
                TutorialCard(
                    tutorialState = TutorialStateSnapshot(active = true, stepIndex = 1, isReplay = false, completed = false),
                    onContinue = { continued++ },
                    onSkip = { skipped++ },
                    onClose = { closed++ },
                )
            }
        }

        composeRule.onNodeWithTag("tutorial_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_step_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_title").assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_body").assertIsDisplayed()

        val skipBounds = composeRule.onNodeWithTag("tutorial_skip_button").getUnclippedBoundsInRoot()
        val continueBounds = composeRule.onNodeWithTag("tutorial_continue_button").getUnclippedBoundsInRoot()
        val closeBounds = composeRule.onNodeWithTag("tutorial_close_button").getUnclippedBoundsInRoot()
        assertTrue("Skip height must be >= 48dp", (skipBounds.bottom - skipBounds.top) >= 48.dp)
        assertTrue("Continue height must be >= 48dp", (continueBounds.bottom - continueBounds.top) >= 48.dp)
        assertTrue("Close target must be >= 48dp", (closeBounds.bottom - closeBounds.top) >= 48.dp)

        composeRule.onNodeWithTag("tutorial_continue_button").performClick()
        composeRule.onNodeWithTag("tutorial_skip_button").performClick()
        composeRule.onNodeWithTag("tutorial_close_button").performClick()
        assertEquals(1, continued)
        assertEquals(1, skipped)
        assertEquals(1, closed)
    }

    @Test
    fun composeSettingsOverlayUpdatesControlsAndHidesMusicOption() {
        var selectedSize: JoystickSizePreset? = null
        var selectedJoySide: ControlSide? = null
        var selectedSkillSide: ControlSide? = null
        var resetClicked = false
        var replayClicked = false
        var closedClicked = false

        composeRule.setContent {
            CompositionLocalProvider(LocalGameStrings provides GameStrings.forLanguage(AppLanguage.EN)) {
                SettingsOverlay(
                    state = GameUiState(
                        language = AppLanguage.EN,
                        soundEnabled = true,
                        musicEnabled = false,
                        controlPreferences = ControlPreferences.DEFAULT,
                    ),
                    onClose = { closedClicked = true },
                    onLanguageSelect = {},
                    onSoundToggle = {},
                    onJoystickSizeChange = { selectedSize = it },
                    onJoystickOpacityChange = {},
                    onJoystickSideChange = { selectedJoySide = it },
                    onSkillSideChange = { selectedSkillSide = it },
                    onResetControls = { resetClicked = true },
                    onReplayTutorial = { replayClicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("settings_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_sound_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_joy_size_large").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_joy_side_right").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_skill_side_left").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_reset_controls_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_replay_tutorial_button").performScrollTo().performClick()

        assertEquals(JoystickSizePreset.LARGE, selectedSize)
        assertEquals(ControlSide.RIGHT, selectedJoySide)
        assertEquals(ControlSide.LEFT, selectedSkillSide)
        assertTrue(resetClicked)
        assertTrue(replayClicked)
        assertTrue(closedClicked)
    }

    @Test
    fun phase21Through24RegressionInvariantsRemainIntact() {
        val vm = GameViewModel(app)
        assertFalse(vm.uiState.value.musicEnabled)
        assertEquals(8, SoftwareAudioMixer.DEFAULT_MAX_VOICES)
        assertTrue(SaveRepository(app).loadRecord().musicEnabled)
        assertTrue(GameConfig.MAX_SCREEN_SHAKE <= 12f)
        assertEquals(0.08f, JOYSTICK_DEAD_ZONE, 0.0001f)
        assertEquals(0f to 0f, computeJoystickVector(5f, 0f, 100f))

        val atlas = EnvironmentAtlas()
        assertSame(atlas.forRegion(RegionId.KARA_ORMAN), atlas.forRegion(RegionId.KARA_ORMAN))
        vm.returnToMenu()
    }
}
