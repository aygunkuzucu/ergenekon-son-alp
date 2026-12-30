package com.example.ergenekon

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.renderer.EnvPropPlacement
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.renderer.RegionEnvironmentCatalog
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase21EnvironmentVisualPolishTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun allEightRegionsHaveDistinctEnvironmentThemesPalettesAndRestrainedAtmosphere() {
        val configs = RegionEnvironmentCatalog.configs
        assertEquals(8, configs.size)
        assertEquals(RegionId.entries.toSet(), configs.map { it.regionId }.toSet())

        // Every region must have distinct horizon, atmosphere, sky, floor base, and accent palettes
        assertEquals(8, configs.map { it.horizonKind }.toSet().size)
        assertEquals(8, configs.map { it.atmosphereKind }.toSet().size)
        assertEquals(8, configs.map { it.skyMidHex }.toSet().size)
        assertEquals(8, configs.map { it.floorBaseHex }.toSet().size)
        assertEquals(8, configs.map { it.wallAccentHex }.toSet().size)

        // Ensure every RegionDefinition maps 1-to-1 with its DecorationTheme
        for (region in RegionCatalog.regions) {
            val env = RegionEnvironmentCatalog.forRegion(region.id)
            assertEquals(region.decorationTheme, env.theme)
            // Atmospheric overlays must stay restrained for gameplay readability
            assertTrue("${region.id} fogAlpha too dark", env.fogAlpha in 0.0f..0.12f)
            assertTrue("${region.id} lightBeamAlpha too strong", env.lightBeamAlpha in 0.0f..0.10f)
            assertTrue("${region.id} ambientOverlayAlpha too strong", env.ambientOverlayAlpha in 0.0f..0.10f)
            assertTrue("${region.id} maxPropsPerViewport must be bounded", env.maxPropsPerViewport in 1..64)
            assertTrue("${region.id} maxAmbientParticlesPerViewport must be bounded", env.maxAmbientParticlesPerViewport in 1..64)
        }
    }

    @Test
    fun environmentAtlasBakesCrispPixelArtTilesPropsAndWallsForAllEightRegions() {
        val envAtlas = EnvironmentAtlas()
        for (regionId in RegionId.entries) {
            val sprites = envAtlas.forRegion(regionId)
            assertEquals(4, sprites.floorTiles.size)
            assertEquals(4, sprites.props.size)
            assertEquals(32, sprites.wallTile.width)
            assertEquals(32, sprites.wallTile.height)

            for (v in 0 until 4) {
                val tile = sprites.floorTiles[v]
                assertEquals(32, tile.width)
                assertEquals(32, tile.height)
                val prop = sprites.props[v]
                assertEquals(32, prop.width)
                assertEquals(32, prop.height)
            }
        }
    }

    @Test
    fun floorTileSelectionAndPropPlacementAreDeterministicBoundedAndKeepSanctuaryClear() {
        val outA = ArrayList<EnvPropPlacement>()
        val outB = ArrayList<EnvPropPlacement>()

        for (regionId in RegionId.entries) {
            val cfg = RegionEnvironmentCatalog.forRegion(regionId)

            // Floor tile variants are deterministic and cover all 4 variants
            val seenVariants = mutableSetOf<Int>()
            for (ty in -12..12) {
                for (tx in -12..12) {
                    val v1 = RegionEnvironmentCatalog.selectFloorTileVariant(tx, ty, regionId.ordinal)
                    val v2 = RegionEnvironmentCatalog.selectFloorTileVariant(tx, ty, regionId.ordinal)
                    assertEquals(v1, v2)
                    assertTrue(v1 in 0..3)
                    seenVariants.add(v1)
                }
            }
            assertEquals("Expected all 4 tile variants used in $regionId", 4, seenVariants.size)

            // Props inside huge viewport are strictly capped by maxPropsPerViewport
            val countA = RegionEnvironmentCatalog.collectVisibleProps(
                config = cfg,
                viewLeft = -GameConfig.ARENA_HALF_WIDTH,
                viewRight = GameConfig.ARENA_HALF_WIDTH,
                viewTop = -GameConfig.ARENA_HALF_HEIGHT,
                viewBottom = GameConfig.ARENA_HALF_HEIGHT,
                out = outA,
            )
            val countB = RegionEnvironmentCatalog.collectVisibleProps(
                config = cfg,
                viewLeft = -GameConfig.ARENA_HALF_WIDTH,
                viewRight = GameConfig.ARENA_HALF_WIDTH,
                viewTop = -GameConfig.ARENA_HALF_HEIGHT,
                viewBottom = GameConfig.ARENA_HALF_HEIGHT,
                out = outB,
            )
            assertEquals(countA, countB)
            assertTrue(countA in 1..cfg.maxPropsPerViewport)
            assertEquals(outA, outB)

            // Every prop must sit outside center sanctuary medallion & inside wall bounds
            val wallPad = GameConfig.ARENA_WALL_THICKNESS + 56f
            for (p in outA) {
                assertTrue(p.variant in 0..3)
                assertTrue(p.worldX >= -GameConfig.ARENA_HALF_WIDTH + wallPad)
                assertTrue(p.worldX <= GameConfig.ARENA_HALF_WIDTH - wallPad)
                assertTrue(p.worldY >= -GameConfig.ARENA_HALF_HEIGHT + wallPad)
                assertTrue(p.worldY <= GameConfig.ARENA_HALF_HEIGHT - wallPad)
                val distSq = p.worldX * p.worldX + p.worldY * p.worldY
                assertTrue("Prop intrudes on center sanctuary in $regionId", distSq >= 232f * 232f)
            }
        }
    }

    @Test
    fun ambientAnimationFollowsWorldTimeAndFreezesOnPauseGameOverAndStageClear() {
        val vm = GameViewModel(app)
        val cfg = RegionEnvironmentCatalog.forRegion(RegionId.BUZUL_YAYLASI)
        vm.startGame(RegionId.BUZUL_YAYLASI)

        val t0 = vm.engine.worldTime
        val s0 = RegionEnvironmentCatalog.computeAmbientSample(1, 2, t0, cfg)
        repeat(10) { vm.onFrame(0.03f) }
        val t1 = vm.engine.worldTime
        assertTrue(t1 > t0)
        val s1 = RegionEnvironmentCatalog.computeAmbientSample(1, 2, t1, cfg)
        assertNotEquals(s0.y, s1.y, 0.0001f)

        // Pause freezes worldTime -> ambient sample freezes identically
        vm.pauseGame()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        val pausedTime = vm.engine.worldTime
        val pausedSample = RegionEnvironmentCatalog.computeAmbientSample(1, 2, pausedTime, cfg)
        repeat(10) { vm.onFrame(0.03f) }
        assertEquals(pausedTime, vm.engine.worldTime, 0f)
        assertEquals(pausedSample, RegionEnvironmentCatalog.computeAmbientSample(1, 2, vm.engine.worldTime, cfg))

        // Resume advances worldTime again
        vm.resumeGame()
        repeat(5) { vm.onFrame(0.03f) }
        assertTrue(vm.engine.worldTime > pausedTime)

        // Game over (real transition via zero HP) freezes worldTime
        vm.engine.player.hp = 0f
        vm.onFrame(0.05f)
        assertEquals(GamePhase.GAME_OVER, vm.engine.phase)
        val overTime = vm.engine.worldTime
        val overSample = RegionEnvironmentCatalog.computeAmbientSample(1, 2, overTime, cfg)
        repeat(10) { vm.onFrame(0.03f) }
        assertEquals(overTime, vm.engine.worldTime, 0f)
        assertEquals(overSample, RegionEnvironmentCatalog.computeAmbientSample(1, 2, vm.engine.worldTime, cfg))

        // Stage clear (real transition via Mastery Trial completion) freezes worldTime
        vm.engine.setHeroClass(com.example.ergenekon.engine.classes.HeroClassId.WARRIOR, legendaryMod = null)
        vm.engine.startMasteryTrialRun(
            com.example.ergenekon.engine.classes.MasteryTrialId.WARRIOR_IRON_WALL,
            com.example.ergenekon.engine.modes.TrialDifficulty.STANDARD,
        )
        vm.engine.masteryTrialController.tick(34.98f, false, 300f, 1f)
        vm.onFrame(0.05f)
        assertEquals(GamePhase.STAGE_CLEAR, vm.engine.phase)
        val clearTime = vm.engine.worldTime
        val clearSample = RegionEnvironmentCatalog.computeAmbientSample(1, 2, clearTime, cfg)
        repeat(10) { vm.onFrame(0.03f) }
        assertEquals(clearTime, vm.engine.worldTime, 0f)
        assertEquals(clearSample, RegionEnvironmentCatalog.computeAmbientSample(1, 2, vm.engine.worldTime, cfg))

        vm.returnToMenu()
    }

    @Test
    fun environmentQueriesNeverMutateGameplayStateAndStageTransitionsStayClean() {
        val repo = com.example.ergenekon.data.SaveRepository(app)
        RegionId.entries.forEach { repo.recordRegionCleared(it) }
        val vm = GameViewModel(app)
        val envScratch = ArrayList<EnvPropPlacement>()

        for (regionId in RegionId.entries) {
            vm.startGame(regionId)
            val envCfg = RegionEnvironmentCatalog.forRegion(regionId)
            val playerX = vm.engine.player.x
            val playerY = vm.engine.player.y
            val hp = vm.engine.player.hp
            val enemiesBefore = vm.engine.enemyPool.activeCount
            val projBefore = vm.engine.weaponManager.projectilePool.activeCount

            // Query environment tiles, props, and ambient samples without altering engine state
            RegionEnvironmentCatalog.selectFloorTileVariant(3, -5, regionId.ordinal)
            RegionEnvironmentCatalog.collectVisibleProps(envCfg, -600f, 600f, -600f, 600f, envScratch)
            RegionEnvironmentCatalog.computeAmbientSample(2, -1, vm.engine.worldTime, envCfg)

            assertEquals(playerX, vm.engine.player.x, 0f)
            assertEquals(playerY, vm.engine.player.y, 0f)
            assertEquals(hp, vm.engine.player.hp, 0f)
            assertEquals(enemiesBefore, vm.engine.enemyPool.activeCount)
            assertEquals(projBefore, vm.engine.weaponManager.projectilePool.activeCount)
            assertEquals(regionId, vm.engine.currentRegion.id)

            vm.returnToMenu()
            assertEquals(0, vm.engine.enemyPool.activeCount)
            assertEquals(0, vm.engine.weaponManager.projectilePool.activeCount)
            assertFalse(vm.uiState.value.musicEnabled)
        }
    }
}
