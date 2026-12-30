package com.example.ergenekon

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.blessings.BlessingCatalog
import com.example.ergenekon.engine.classes.HeroClassCatalog
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.engine.classes.MasteryTrialCatalog
import com.example.ergenekon.engine.modes.TrialCatalog
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.ChestRewardSnapshot
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.UpgradeOption
import com.example.ergenekon.model.UpgradeType
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.viewmodel.GameViewModel
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BossBloodDark
import com.example.ui.theme.CarvedIron
import com.example.ui.theme.CharcoalStone
import com.example.ui.theme.GildedRim
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.TurquoiseGlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase23PremiumUiExperienceTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun mainMenuNavigationAndCampaignProgressTransitionsRemainConsistent() {
        val vm = GameViewModel(app)
        val initial = vm.uiState.value
        assertEquals(GamePhase.MAIN_MENU, initial.phase)
        assertTrue(initial.completedRegionIds.size <= RegionCatalog.regions.size)
        assertFalse(initial.musicEnabled)

        // Start campaign from selected region -> PLAYING
        vm.startGame(RegionId.KARA_ORMAN)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
        assertEquals(RegionId.KARA_ORMAN, vm.uiState.value.selectedRegionId)

        // Pause -> PAUSED clears screen shake cleanly
        vm.engine.bossController.callbacks?.onScreenShake(8f)
        vm.pauseGame()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        assertEquals(0f, vm.engine.screenShake, 0f)

        // Resume -> PLAYING
        vm.resumeGame()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)

        // Return to menu -> MAIN_MENU
        vm.returnToMenu()
        assertEquals(GamePhase.MAIN_MENU, vm.uiState.value.phase)
    }

    @Test
    fun allFourHeroClassesExposeCompleteLocalizedMetadataAndMods() {
        assertEquals(4, HeroClassId.entries.size)
        for (lang in AppLanguage.entries) {
            val strings = GameStrings.forLanguage(lang)
            assertTrue(strings.classSelectTitle.isNotBlank())
            assertTrue(strings.classSelectTabClasses.isNotBlank())
            assertTrue(strings.classSelectTabMastery.isNotBlank())
            assertTrue(strings.classSelectTabTrials.isNotBlank())
            assertTrue(strings.classSkillReady.isNotBlank())

            for (classId in HeroClassId.entries) {
                val def = HeroClassCatalog.get(classId)
                assertTrue("$classId name blank ($lang)", def.displayName(lang).isNotBlank())
                assertTrue("$classId role blank ($lang)", def.displayRole(lang).isNotBlank())
                assertTrue("$classId desc blank ($lang)", def.displayDesc(lang).isNotBlank())
                assertTrue("$classId passive name blank ($lang)", def.displayPassiveName(lang).isNotBlank())
                assertTrue("$classId passive desc blank ($lang)", def.displayPassiveDesc(lang).isNotBlank())
                assertTrue("$classId unlock hint blank ($lang)", def.displayUnlockCondition(lang).isNotBlank())
                assertTrue("$classId skill name blank ($lang)", def.skill.displayName(lang).isNotBlank())
                assertTrue("$classId skill desc blank ($lang)", def.skill.displayDesc(lang).isNotBlank())
                assertEquals(15, def.masteryUpgrades.size)
                for (opt in def.masteryUpgrades) {
                    assertTrue(opt.displayName(lang).isNotBlank())
                    assertTrue(opt.displayDesc(lang).isNotBlank())
                }

                val mods = LegendarySkillModId.forClass(classId)
                assertEquals(3, mods.size)
                for (mod in mods) {
                    assertTrue(mod.displayName(lang).isNotBlank())
                    assertTrue(mod.displayDesc(lang).isNotBlank())
                }

                val classTrials = MasteryTrialCatalog.forClass(classId)
                assertEquals(4, classTrials.size)
                for (trial in classTrials) {
                    assertTrue(trial.displayName(lang).isNotBlank())
                    assertTrue(trial.displayDesc(lang).isNotBlank())
                }
            }
        }
    }

    @Test
    fun turkishAndEnglishCatalogStringsRemainNonBlank() {
        for (lang in AppLanguage.entries) {
            val strings = GameStrings.forLanguage(lang)
            assertTrue(strings.playButton.isNotBlank())
            assertTrue(strings.levelUpTitle.isNotBlank())
            assertTrue(strings.levelUpHint.isNotBlank())
            assertTrue(strings.warriorHeader.isNotBlank())
            assertTrue(strings.controlsHint.isNotBlank())
            assertTrue(strings.xpSuffix.isNotBlank())
            assertTrue(strings.wavePrefix.isNotBlank())
            assertTrue(strings.closeButton.isNotBlank())

            assertEquals(8, RegionCatalog.regions.size)
            for (region in RegionCatalog.regions) {
                assertTrue(region.displayName(lang).isNotBlank())
                assertTrue(region.displaySubtitle(lang).isNotBlank())
                assertTrue(region.displayBossName(lang).isNotBlank())
            }

            assertEquals(12, BlessingCatalog.blessings.size)
            for (blessing in BlessingCatalog.blessings) {
                assertTrue(blessing.displayName(lang).isNotBlank())
                assertTrue(blessing.displayDesc(lang).isNotBlank())
                assertTrue(blessing.displayEffect(lang).isNotBlank())
            }

            assertTrue(TrialCatalog.trials.isNotEmpty())
            for (trial in TrialCatalog.trials) {
                assertTrue(trial.displayName(lang).isNotBlank())
                assertTrue(trial.displayRules(lang).isNotBlank())
                assertTrue(trial.displayObjective(lang).isNotBlank())
            }
        }
    }

    @Test
    fun rewardLocalizationPreservesOptionsWithoutMutatingSaveData() {
        val repo = SaveRepository(app)
        val before = repo.loadRecord()

        val upgrade = UpgradeOption(
            id = "atk_up",
            type = UpgradeType.ATTACK_DAMAGE,
            title = "Blade Edge",
            subtitle = "+15% Attack Damage",
            statDelta = "+15%",
            rankLabel = "Lv 1 -> 2",
            isCoreStat = true,
            isRecommended = true,
        )
        val chest = ChestRewardSnapshot(
            isEvolution = true,
            title = "Tengri's Storm",
            subtitle = "Evolved weapon",
            baseWeaponName = "Göktürk Blade",
            passiveName = "Iron Heart",
            bonusLabel = "+35% DMG",
        )

        for (lang in AppLanguage.entries) {
            val strings = GameStrings.forLanguage(lang)
            val locUpgrade = strings.localizeUpgrade(upgrade)
            assertTrue(locUpgrade.title.isNotBlank())
            assertTrue(locUpgrade.subtitle.isNotBlank())
            assertTrue(locUpgrade.isRecommended)

            val locChest = strings.localizeChest(chest)
            assertTrue(locChest.title.isNotBlank())
            assertTrue(locChest.subtitle.isNotBlank())
            assertTrue(locChest.isEvolution)
        }

        val after = repo.loadRecord()
        assertEquals(before, after)
    }

    @Test
    fun hudSnapshotReflectsCombatValuesAndActiveSkillCooldown() {
        val vm = GameViewModel(app)
        vm.startGame(RegionId.KARA_ORMAN)
        vm.onFrame(0.05f)

        val state = vm.uiState.value
        assertTrue(state.hp > 0f)
        assertTrue(state.maxHp >= state.hp)
        assertTrue(state.level >= 1)
        assertTrue(state.xpToNextLevel > 0)
        assertTrue(state.wave >= 1)
        assertTrue(state.classSkillHud.cooldownTotal > 0f)
        assertTrue(state.classSkillHud.cooldownRatio in 0f..1f)

        vm.returnToMenu()
    }

    @Test
    fun phase23ObsidianBronzePaletteMaintainsHighTextAndTrimContrast() {
        // Primary parchment text on obsidian/charcoal/carved-iron plates must exceed WCAG AA (4.5:1)
        assertTrue(contrastRatio(ParchmentWhite, ObsidianVoid) >= 12.0)
        assertTrue(contrastRatio(ParchmentWhite, CharcoalStone) >= 12.0)
        assertTrue(contrastRatio(ParchmentWhite, CarvedIron) >= 10.0)

        // Aged gold and gilded trim accents remain crisp on dark plates
        assertTrue(contrastRatio(AntiqueGold, ObsidianVoid) >= 9.0)
        assertTrue(contrastRatio(AntiqueGold, CharcoalStone) >= 9.0)
        assertTrue(contrastRatio(GildedRim, CharcoalStone) >= 6.0)

        // Turquoise XP & boss crimson backing stay clearly distinguishable
        assertTrue(contrastRatio(TurquoiseGlow, ObsidianVoid) >= 8.0)
        assertTrue(contrastRatio(ParchmentWhite, BossBloodDark) >= 11.0)
    }

    @Test
    fun phase21AndPhase22SafetyInvariantsRemainIntact() {
        val vm = GameViewModel(app)
        assertFalse(vm.uiState.value.musicEnabled)
        assertEquals(8, SoftwareAudioMixer.DEFAULT_MAX_VOICES)
        assertTrue(SaveRepository(app).loadRecord().musicEnabled)
        assertTrue(GameConfig.MAX_SCREEN_SHAKE <= 12f)

        val atlas = EnvironmentAtlas()
        val first = atlas.forRegion(RegionId.KARA_ORMAN)
        val second = atlas.forRegion(RegionId.KARA_ORMAN)
        assertSame(first, second)

        vm.returnToMenu()
    }

    private fun contrastRatio(c1: Color, c2: Color): Double {
        val l1 = relativeLuminance(c1)
        val l2 = relativeLuminance(c2)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun relativeLuminance(c: Color): Double {
        fun lin(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    }
}
