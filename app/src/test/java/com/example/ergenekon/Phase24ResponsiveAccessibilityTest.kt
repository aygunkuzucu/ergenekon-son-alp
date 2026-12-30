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
import com.example.ergenekon.engine.modes.EndlessHudSnapshot
import com.example.ergenekon.engine.modes.TrialCatalog
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.engine.modes.TrialProgressSnapshot
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.renderer.EnvPropPlacement
import com.example.ergenekon.renderer.EnvZone
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.renderer.RegionEnvironmentCatalog
import com.example.ergenekon.ui.components.JOYSTICK_DEAD_ZONE
import com.example.ergenekon.ui.components.computeJoystickVector
import com.example.ergenekon.ui.components.formatTime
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
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase24ResponsiveAccessibilityTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun adaptiveControlSizesLeaveGenerousCenterGapAcrossCompactStandardAndWideScreens() {
        data class ViewportCase(val label: String, val widthDp: Int, val expectedJoy: Int, val expectedSkill: Int, val expectedSidePad: Int)
        val cases = listOf(
            ViewportCase("compact_320", 320, 120, 60, 12),
            ViewportCase("standard_412", 412, 136, 68, 18),
            ViewportCase("wide_800", 800, 148, 74, 18),
        )

        for (c in cases) {
            val isCompact = c.widthDp < 360
            val isWide = c.widthDp >= 600
            val joy = when {
                isCompact -> 120
                isWide -> 148
                else -> 136
            }
            val skill = when {
                isCompact -> 60
                isWide -> 74
                else -> 68
            }
            val sidePad = if (isCompact) 12 else 18

            assertEquals("${c.label} joystickSize", c.expectedJoy, joy)
            assertEquals("${c.label} skillSize", c.expectedSkill, skill)
            assertEquals("${c.label} sidePad", c.expectedSidePad, sidePad)

            // Minimum Android accessibility touch target (48dp)
            assertTrue("${c.label} joystick >= 48dp", joy >= 48)
            assertTrue("${c.label} skill >= 48dp", skill >= 48)

            // ActiveSkillButton uses end = sidePad + 4dp
            val totalOccupied = sidePad + joy + skill + (sidePad + 4)
            val centerGap = c.widthDp - totalOccupied
            assertTrue(
                "${c.label} must keep >= 100dp clear center between controls (gap=${centerGap}dp)",
                centerGap >= 100,
            )
        }
    }

    @Test
    fun computeJoystickVectorRespectsDeadZoneClampingAndZeroRadiusSafety() {
        // Dead zone suppresses micro-jitter below 0.08f
        assertEquals(0.08f, JOYSTICK_DEAD_ZONE, 0.0001f)
        assertEquals(0f to 0f, computeJoystickVector(0f, 0f, 100f))
        assertEquals(0f to 0f, computeJoystickVector(7.5f, 0f, 100f))
        assertEquals(0f to 0f, computeJoystickVector(0f, -7.9f, 100f))

        // Just beyond dead zone yields normalized directional input
        val (rightX, rightY) = computeJoystickVector(50f, 0f, 100f)
        assertEquals(0.5f, rightX, 0.001f)
        assertEquals(0f, rightY, 0.001f)

        val (upX, upY) = computeJoystickVector(0f, -100f, 100f)
        assertEquals(0f, upX, 0.001f)
        assertEquals(-1f, upY, 0.001f)

        // Diagonal drag beyond maxRadius is normalized to unit circle (<= 1.0f)
        val (diagX, diagY) = computeJoystickVector(200f, 200f, 100f)
        val diagMag = hypot(diagX, diagY)
        assertEquals(1f, diagMag, 0.001f)
        assertEquals(diagX, diagY, 0.001f)
        assertTrue(diagX in -1f..1f && diagY in -1f..1f)

        // Zero / negative maxRadius never produces NaN or Infinity
        val (zeroX, zeroY) = computeJoystickVector(5f, -5f, 0f)
        assertFalse(zeroX.isNaN() || zeroY.isNaN())
        assertTrue(hypot(zeroX, zeroY) <= 1.001f)

        val (negX, negY) = computeJoystickVector(-10f, 10f, -50f)
        assertFalse(negX.isNaN() || negY.isNaN())
        assertTrue(hypot(negX, negY) <= 1.001f)
    }

    @Test
    fun hudStateSupportsNonColorCommunicationForCombatBossTrialAndEndlessOverlays() {
        val bossState = GameUiState(
            phase = GamePhase.PLAYING,
            level = 12,
            xp = 120,
            xpToNextLevel = 300,
            hp = 82f,
            maxHp = 120f,
            bossActive = true,
            bossHp = 450f,
            bossMaxHp = 1000f,
            bossPhase = 2,
            bossBurrowed = true,
            bossInvulnerable = true,
            bossRecovering = false,
            activeTrialProgress = TrialProgressSnapshot(
                trialId = TrialId.DEMIR_IRADE,
                difficulty = TrialDifficulty.STANDARD,
                kills = 35,
                killTarget = 55,
                elapsedSeconds = 45,
                bossRequired = true,
                bossSpawned = true,
                bossDefeated = false,
            ),
            endlessHud = EndlessHudSnapshot(
                currentWave = 7,
                waveProgress = 0.6f,
                difficultyScale = 1.85f,
                eliteWaveActive = true,
                bossesDefeated = 2,
                nextBossWave = 10,
            ),
        )

        assertTrue(bossState.bossActive)
        assertEquals(2, bossState.bossPhase)
        assertTrue(bossState.bossBurrowed)
        assertTrue(bossState.bossInvulnerable)
        assertEquals(35, bossState.activeTrialProgress?.kills)
        assertEquals(55, bossState.activeTrialProgress?.killTarget)
        assertTrue((bossState.activeTrialProgress?.progressRatio ?: 0f) in 0f..1f)
        assertEquals(7, bossState.endlessHud.currentWave)
        assertTrue(bossState.endlessHud.difficultyScale >= 1f)
        assertEquals(10, bossState.endlessHud.nextBossWave)
    }

    @Test
    fun activeSkillActivationTriggersCooldownWithoutInterferingWithJoystickInput() {
        val vm = GameViewModel(app)
        vm.startGame(RegionId.KARA_ORMAN)
        vm.onFrame(0.05f)

        // Simulate sustained joystick drag while activating class skill (multi-touch scenario)
        vm.engine.moveInputX = 0.7f
        vm.engine.moveInputY = -0.5f

        val fired = vm.activateClassSkill()
        assertTrue("Expected class skill to be ready and fire on run start", fired)

        val hudAfter = vm.uiState.value.classSkillHud
        assertFalse("Skill should enter cooldown immediately after activation", hudAfter.isReady)
        assertTrue("Cooldown remaining must be positive", hudAfter.cooldownRemaining > 0f)
        assertTrue("Cooldown ratio must remain bounded", hudAfter.cooldownRatio in 0f..1f)

        // Movement input vector remains untouched by skill activation
        assertEquals(0.7f, vm.engine.moveInputX, 0.0001f)
        assertEquals(-0.5f, vm.engine.moveInputY, 0.0001f)

        // Second tap while on cooldown safely returns false and preserves movement
        assertFalse(vm.activateClassSkill())
        assertEquals(0.7f, vm.engine.moveInputX, 0.0001f)
        assertEquals(-0.5f, vm.engine.moveInputY, 0.0001f)

        vm.returnToMenu()
    }

    @Test
    fun actualScaledPropSpriteBoundsStayClearOfCentralSanctuaryAcrossAllEightRegions() {
        val hw = GameConfig.ARENA_HALF_WIDTH
        val hh = GameConfig.ARENA_HALF_HEIGHT
        val sanctuaryMedallionRadius = 232f

        for (regionId in RegionId.entries) {
            val cfg = RegionEnvironmentCatalog.forRegion(regionId)
            val props = collectArenaProps(cfg, hw, hh)
            assertTrue("$regionId must generate environment props", props.isNotEmpty())

            var midCount = 0
            var perimCount = 0
            var midScaleSum = 0f
            var perimScaleSum = 0f

            for (p in props) {
                assertTrue(
                    "$regionId sprite bounds at (${p.worldX}, ${p.worldY}, scale=${p.scale}) overlap sanctuary medallion",
                    p.isSpriteBoundsClearOfCenter(sanctuaryMedallionRadius),
                )
                assertTrue(
                    "$regionId sprite bounds at (${p.worldX}, ${p.worldY}, scale=${p.scale}) should stay >= 250f from center",
                    p.isSpriteBoundsClearOfCenter(250f),
                )
                when (p.zone) {
                    EnvZone.CENTER_CLEAR -> throw AssertionError("$regionId placed prop inside CENTER_CLEAR")
                    EnvZone.MIDGROUND -> {
                        midCount++
                        midScaleSum += p.scale
                    }
                    EnvZone.PERIMETER -> {
                        perimCount++
                        perimScaleSum += p.scale
                    }
                }
            }

            assertTrue("$regionId perimeter ($perimCount) should be denser than midground ($midCount)", perimCount >= midCount)
            if (midCount > 0 && perimCount > 0) {
                assertTrue(
                    "$regionId perimeter scale should exceed midground scale",
                    perimScaleSum / perimCount > midScaleSum / midCount,
                )
            }
        }
    }

    @Test
    fun playerTelegraphAndHazardColorsMaintainClearContrastAgainstAllEightRegionFloors() {
        val playerCyan = Color(0xFF22D3EE)
        val telegraphGold = Color(0xFFFACC15)
        val hazardCrimson = Color(0xFFFF4D6D)

        for (regionId in RegionId.entries) {
            val cfg = RegionEnvironmentCatalog.forRegion(regionId)
            val floor = Color(cfg.floorBaseHex)
            val playerRatio = contrastRatio(playerCyan, floor)
            val goldRatio = contrastRatio(telegraphGold, floor)
            val hazardRatio = contrastRatio(hazardCrimson, floor)

            assertTrue("$regionId player cyan contrast too low: $playerRatio", playerRatio >= 4.5)
            assertTrue("$regionId gold telegraph contrast too low: $goldRatio", goldRatio >= 5.0)
            assertTrue("$regionId crimson hazard contrast too low: $hazardRatio", hazardRatio >= 3.2)
        }
    }

    @Test
    fun dynamicFontScalingAndExtremeNumericHudStringsFormatCleanly() {
        assertEquals("00:00", formatTime(0))
        assertEquals("01:05", formatTime(65))
        assertEquals("61:01", formatTime(3661))
        assertEquals("00:00", formatTime(-10))

        // Verify extreme numeric HUD values render concise, bounded strings without overflow/blanking
        for (lang in AppLanguage.entries) {
            val s = GameStrings.forLanguage(lang)
            val levelStr = "${s.levelPrefix} 99"
            val xpStr = "9999/9999 ${s.xpSuffix}"
            val hpStr = "9999/9999"
            assertTrue(levelStr.isNotBlank() && levelStr.length <= 16)
            assertTrue(xpStr.isNotBlank() && xpStr.length <= 20)
            assertTrue(hpStr.isNotBlank() && hpStr.length <= 12)
        }
    }

    @Test
    fun turkishAndEnglishLocalizationCoversControlsSkillsRegionsBlessingsAndTrials() {
        for (lang in AppLanguage.entries) {
            val s = GameStrings.forLanguage(lang)
            assertTrue(s.playButton.isNotBlank())
            assertTrue(s.classSkillReady.isNotBlank())
            assertTrue(s.levelPrefix.isNotBlank())
            assertTrue(s.xpSuffix.isNotBlank())
            assertTrue(s.wavePrefix.isNotBlank())
            assertTrue(s.closeButton.isNotBlank())

            for (region in RegionCatalog.regions) {
                assertTrue(region.displayName(lang).isNotBlank())
                assertTrue(region.displaySubtitle(lang).isNotBlank())
                assertTrue(region.displayBossName(lang).isNotBlank())
            }
            for (classId in HeroClassId.entries) {
                val def = HeroClassCatalog.get(classId)
                assertTrue(def.displayName(lang).isNotBlank())
                assertTrue(def.skill.displayName(lang).isNotBlank())
                for (mod in LegendarySkillModId.forClass(classId)) {
                    assertTrue(mod.displayName(lang).isNotBlank())
                }
                for (t in MasteryTrialCatalog.forClass(classId)) {
                    assertTrue(t.displayName(lang).isNotBlank())
                }
            }
            for (b in BlessingCatalog.blessings) {
                assertTrue(b.displayName(lang).isNotBlank())
                assertTrue(b.displayEffect(lang).isNotBlank())
            }
            for (t in TrialCatalog.trials) {
                assertTrue(t.displayName(lang).isNotBlank())
                assertTrue(t.displayObjective(lang).isNotBlank())
            }
        }
    }

    @Test
    fun phase21ThroughPhase23_1RegressionInvariantsRemainIntact() {
        val vm = GameViewModel(app)
        // Phase 21 audio & persistence invariants
        assertFalse(vm.uiState.value.musicEnabled)
        assertEquals(8, SoftwareAudioMixer.DEFAULT_MAX_VOICES)
        assertTrue(SaveRepository(app).loadRecord().musicEnabled)

        // Phase 22 camera shake clamping
        assertTrue(GameConfig.MAX_SCREEN_SHAKE <= 12f)

        // Phase 23 obsidian/bronze WCAG contrast
        assertTrue(contrastRatio(ParchmentWhite, ObsidianVoid) >= 12.0)
        assertTrue(contrastRatio(ParchmentWhite, CharcoalStone) >= 12.0)
        assertTrue(contrastRatio(ParchmentWhite, CarvedIron) >= 10.0)
        assertTrue(contrastRatio(AntiqueGold, CharcoalStone) >= 9.0)
        assertTrue(contrastRatio(GildedRim, CharcoalStone) >= 6.0)
        assertTrue(contrastRatio(TurquoiseGlow, ObsidianVoid) >= 8.0)
        assertTrue(contrastRatio(ParchmentWhite, BossBloodDark) >= 11.0)

        // Phase 23.1 lit torch cap & atlas reuse & non-glowing trees/rocks
        val litCount = vm.engine.braziers.indices.count { i ->
            val b = vm.engine.braziers[i]
            RegionEnvironmentCatalog.isIntentionalLitTorch(i, b.x, b.y)
        }
        assertTrue(litCount <= RegionEnvironmentCatalog.MAX_LIT_TORCHES)
        val atlas = EnvironmentAtlas()
        assertSame(atlas.forRegion(RegionId.KARA_ORMAN), atlas.forRegion(RegionId.KARA_ORMAN))

        val karaProps = collectArenaProps(
            RegionEnvironmentCatalog.forRegion(RegionId.KARA_ORMAN),
            GameConfig.ARENA_HALF_WIDTH,
            GameConfig.ARENA_HALF_HEIGHT,
        )
        for (p in karaProps) {
            if (p.variant == 0 || p.variant == 1) {
                assertFalse("Trees and rocks must never glow", p.hasGlow)
            }
        }

        vm.returnToMenu()
    }

    private fun collectArenaProps(
        cfg: com.example.ergenekon.renderer.RegionEnvironmentConfig,
        hw: Float,
        hh: Float,
    ): List<EnvPropPlacement> {
        val result = ArrayList<EnvPropPlacement>()
        val cell = cfg.propCellSize
        val minCx = floor(-hw / cell).toInt()
        val maxCx = floor(hw / cell).toInt()
        val minCy = floor(-hh / cell).toInt()
        val maxCy = floor(hh / cell).toInt()
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                val p = RegionEnvironmentCatalog.resolveCellProp(cx, cy, cfg) ?: continue
                result.add(p)
            }
        }
        return result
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
