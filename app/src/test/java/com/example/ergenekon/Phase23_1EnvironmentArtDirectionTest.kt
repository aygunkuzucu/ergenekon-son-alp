package com.example.ergenekon

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.renderer.EnvPropPlacement
import com.example.ergenekon.renderer.EnvZone
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.renderer.RegionEnvironmentCatalog
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase23_1EnvironmentArtDirectionTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun treesAndRocksNeverGlowAndGlowAlphasStayRestrainedAcrossAllRegions() {
        val hw = GameConfig.ARENA_HALF_WIDTH
        val hh = GameConfig.ARENA_HALF_HEIGHT
        val scratch = ArrayList<EnvPropPlacement>(64)

        for (regionId in RegionId.entries) {
            val cfg = RegionEnvironmentCatalog.forRegion(regionId)
            // Tight Phase 23.1 glow alpha caps (soft feathered radial gradients only)
            assertTrue("$regionId glowOuterHex too bright", alphaFraction(cfg.glowOuterHex) <= 0.10f)
            assertTrue("$regionId glowInnerHex too bright", alphaFraction(cfg.glowInnerHex) <= 0.18f)
            assertTrue("$regionId fogAlpha too high", cfg.fogAlpha <= 0.085f)
            assertTrue("$regionId lightBeamAlpha too high", cfg.lightBeamAlpha <= 0.075f)

            val allProps = collectArenaProps(cfg, hw, hh)
            assertTrue("$regionId should populate arena props", allProps.isNotEmpty())

            var glowCount = 0
            for (p in allProps) {
                if (p.variant == 0 || p.variant == 1) {
                    assertFalse(
                        "$regionId variant ${p.variant} (tree/rock) must never have permanent radial glow",
                        p.hasGlow,
                    )
                }
                if (regionId == RegionId.KIZIL_BOZKIR) {
                    assertFalse("Red steppe non-magical props must not emit radial glow", p.hasGlow)
                }
                if (p.hasGlow) {
                    glowCount++
                    assertTrue("$regionId glow radius too large: ${p.glowRadius}", p.glowRadius <= 40f)
                }
            }

            // Glowing props must remain a clear minority across the entire world
            val glowRatio = glowCount.toFloat() / allProps.size.toFloat()
            assertTrue(
                "$regionId has too many glowing props: $glowCount / ${allProps.size} ($glowRatio)",
                glowRatio <= 0.30f,
            )

            // Verify collectVisibleProps respects per-viewport cap
            val visible = RegionEnvironmentCatalog.collectVisibleProps(
                cfg,
                viewLeft = -hw,
                viewRight = hw,
                viewTop = -hh,
                viewBottom = hh,
                out = scratch,
            )
            assertTrue(visible <= cfg.maxPropsPerViewport)
        }
    }

    @Test
    fun litTorchesAreStrictlyCappedAndSymmetricallyPlaced() {
        val vm = GameViewModel(app)
        val braziers = vm.engine.braziers
        assertEquals(20, braziers.size)

        var litInner = 0
        var litOuter = 0
        for (i in braziers.indices) {
            val b = braziers[i]
            if (RegionEnvironmentCatalog.isIntentionalLitTorch(i, b.x, b.y)) {
                val r2 = b.x * b.x + b.y * b.y
                assertTrue(
                    "Torch must never sit inside central clear radius",
                    r2 >= RegionEnvironmentCatalog.CENTER_CLEAR_RADIUS * RegionEnvironmentCatalog.CENTER_CLEAR_RADIUS,
                )
                if (r2 < 520f * 520f) litInner++ else litOuter++
            }
        }

        val totalLit = litInner + litOuter
        assertEquals(4, litInner)
        assertEquals(4, litOuter)
        assertTrue(totalLit <= RegionEnvironmentCatalog.MAX_LIT_TORCHES)
        vm.returnToMenu()
    }

    @Test
    fun centralArenaIsStrictlyClearAndPerimeterIsDenserAndLargerThanMidground() {
        val hw = GameConfig.ARENA_HALF_WIDTH
        val hh = GameConfig.ARENA_HALF_HEIGHT
        val kara = RegionEnvironmentCatalog.forRegion(RegionId.KARA_ORMAN)
        val props = collectArenaProps(kara, hw, hh)

        var centerCount = 0
        var midCount = 0
        var perimeterCount = 0
        var midScaleSum = 0f
        var perimeterScaleSum = 0f

        for (p in props) {
            val r2 = p.worldX * p.worldX + p.worldY * p.worldY
            assertTrue(
                "No prop may intrude into CENTER_CLEAR_RADIUS (${p.worldX}, ${p.worldY})",
                r2 >= RegionEnvironmentCatalog.CENTER_CLEAR_RADIUS * RegionEnvironmentCatalog.CENTER_CLEAR_RADIUS,
            )
            when (p.zone) {
                EnvZone.CENTER_CLEAR -> centerCount++
                EnvZone.MIDGROUND -> {
                    midCount++
                    midScaleSum += p.scale
                }
                EnvZone.PERIMETER -> {
                    perimeterCount++
                    perimeterScaleSum += p.scale
                }
            }
        }

        assertEquals(0, centerCount)
        assertTrue("Expected midground outcrops", midCount > 0)
        assertTrue("Expected dense perimeter forest framing", perimeterCount > midCount)
        val avgMidScale = midScaleSum / midCount
        val avgPerimScale = perimeterScaleSum / perimeterCount
        assertTrue(
            "Perimeter trees/structures should silhouette taller than midground props ($avgPerimScale vs $avgMidScale)",
            avgPerimScale > avgMidScale,
        )
    }

    @Test
    fun compositionAndAtlasAreDeterministicAndBounded() {
        val cfg = RegionEnvironmentCatalog.forRegion(RegionId.KARA_ORMAN)
        val firstRun = collectArenaProps(cfg, GameConfig.ARENA_HALF_WIDTH, GameConfig.ARENA_HALF_HEIGHT)
        val secondRun = collectArenaProps(cfg, GameConfig.ARENA_HALF_WIDTH, GameConfig.ARENA_HALF_HEIGHT)
        assertEquals(firstRun, secondRun)

        // Floor macro-patch selection is deterministic and uses all 4 tile variants
        val variantsSeen = HashSet<Int>()
        for (ty in -16..16) {
            for (tx in -16..16) {
                val v1 = RegionEnvironmentCatalog.selectFloorTileVariant(tx, ty, RegionId.KARA_ORMAN.ordinal)
                val v2 = RegionEnvironmentCatalog.selectFloorTileVariant(tx, ty, RegionId.KARA_ORMAN.ordinal)
                assertEquals(v1, v2)
                assertTrue(v1 in 0..3)
                variantsSeen.add(v1)
            }
        }
        assertEquals(4, variantsSeen.size)

        // EnvironmentAtlas stays shared & immutable per region
        val atlas = EnvironmentAtlas()
        assertSame(atlas.forRegion(RegionId.KARA_ORMAN), atlas.forRegion(RegionId.KARA_ORMAN))
    }

    @Test
    fun allEightRegionsHaveDistinctVisualIdentity() {
        val configs = RegionEnvironmentCatalog.configs
        assertEquals(8, configs.size)
        assertEquals(8, configs.map { it.horizonKind }.toSet().size)
        assertEquals(8, configs.map { it.atmosphereKind }.toSet().size)
        assertEquals(8, configs.map { it.floorBaseHex }.toSet().size)
        assertEquals(8, configs.map { it.skyMidHex }.toSet().size)
    }

    @Test
    fun environmentQueriesDoNotMutateGameplayOrSaveDataAndFreezeWhenPaused() {
        val repo = SaveRepository(app)
        val saveBefore = repo.loadRecord()
        val vm = GameViewModel(app)
        vm.startGame(RegionId.KARA_ORMAN)
        vm.onFrame(0.05f)
        vm.pauseGame()
        assertEquals(GamePhase.PAUSED, vm.engine.phase)

        val timeAtPause = vm.engine.worldTime
        val hpAtPause = vm.engine.player.hp
        val pxAtPause = vm.engine.player.x
        val pyAtPause = vm.engine.player.y

        val cfg = RegionEnvironmentCatalog.forRegion(RegionId.KARA_ORMAN)
        val scratch = ArrayList<EnvPropPlacement>(64)
        RegionEnvironmentCatalog.collectVisibleProps(cfg, -600f, 600f, -600f, 600f, scratch)
        val sampleA = RegionEnvironmentCatalog.computeAmbientSample(1, 2, vm.engine.worldTime, cfg)

        // Stepping while paused must keep worldTime & ambient animation completely frozen
        vm.onFrame(0.25f)
        val sampleB = RegionEnvironmentCatalog.computeAmbientSample(1, 2, vm.engine.worldTime, cfg)

        assertEquals(timeAtPause, vm.engine.worldTime, 0f)
        assertEquals(sampleA, sampleB)
        assertEquals(hpAtPause, vm.engine.player.hp, 0f)
        assertEquals(pxAtPause, vm.engine.player.x, 0f)
        assertEquals(pyAtPause, vm.engine.player.y, 0f)
        assertEquals(saveBefore, repo.loadRecord())

        vm.returnToMenu()
    }

    private fun collectArenaProps(
        cfg: com.example.ergenekon.renderer.RegionEnvironmentConfig,
        hw: Float,
        hh: Float,
    ): List<EnvPropPlacement> {
        val result = ArrayList<EnvPropPlacement>()
        val cell = cfg.propCellSize
        val minCx = kotlin.math.floor(-hw / cell).toInt()
        val maxCx = kotlin.math.floor(hw / cell).toInt()
        val minCy = kotlin.math.floor(-hh / cell).toInt()
        val maxCy = kotlin.math.floor(hh / cell).toInt()
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                val p = RegionEnvironmentCatalog.resolveCellProp(cx, cy, cfg) ?: continue
                result.add(p)
            }
        }
        return result
    }

    private fun alphaFraction(argb: Long): Float = ((argb shr 24) and 0xFF) / 255f
}
