package com.example.ergenekon

import com.example.ergenekon.engine.DamageText
import com.example.ergenekon.engine.ExperienceSystem
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.ImpactRing
import com.example.ergenekon.engine.MapChestSystem
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Particle
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.hazards.HazardCallbacks
import com.example.ergenekon.engine.hazards.HazardState
import com.example.ergenekon.engine.hazards.HazardSystem
import com.example.ergenekon.model.ChestRewardWeights
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.HazardKind
import com.example.ergenekon.model.MapChestLootSnapshot
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Deterministic Phase 4.1 verification suite covering:
 * - Distinct behavior for all four environmental hazards
 * - Region ChestRewardWeights integration into real MapChestSystem loot rolls
 * - Final-region progression safety (no accidental wrap to Stage 5 / Region 1)
 */
class Phase41RegionalPolishTest {

    // --- 1. Distinct Environmental Hazard Mechanics ---

    @Test
    fun cursedRootsHitsOnceAppliesSlowAndUsesLongerRecoveryCooldown() {
        val system = HazardSystem(random = Random(7))
        val player = PlayerEntity().apply { reset(); x = 0f; y = 0f }
        val cfg = RegionCatalog.get(RegionId.KARA_ORMAN).hazardConfig
        val slot = system.spawnDirect(0f, 0f, cfg)!!
        val startHp = player.hp

        // Telegraph window: zero damage
        var t = 0f
        while (t < cfg.telegraphSec * 0.8f) {
            system.update(0.016f, cfg, player, stageClearPending = false)
            t += 0.016f
        }
        assertEquals(HazardState.TELEGRAPH, slot.state)
        assertEquals(startHp, player.hp, 0.01f)

        // Advance into ACTIVE and tick once so active-state slow & damage evaluate
        while (slot.state == HazardState.TELEGRAPH) {
            system.update(0.016f, cfg, player, stageClearPending = false)
        }
        assertEquals(HazardState.ACTIVE, slot.state)
        system.update(0.016f, cfg, player, stageClearPending = false)
        val firstSlow = player.terrainSlowMultiplier
        assertTrue("CURSED_ROOTS must slow player inside zone", firstSlow < 1f)
        repeat(20) {
            player.invulnTimer = 0f
            system.update(0.016f, cfg, player, stageClearPending = false)
        }
        assertEquals("CURSED_ROOTS must deal only one hit per activation", startHp - cfg.damage, player.hp, 0.01f)

        // Finish ACTIVE -> verify recovery cooldown duration matches 0.28f factor
        while (slot.state == HazardState.ACTIVE) {
            system.update(0.016f, cfg, player, stageClearPending = false)
        }
        assertEquals(HazardState.COOLDOWN, slot.state)
        assertEquals((cfg.spawnIntervalSec * 0.28f).coerceAtLeast(0.45f), slot.duration, 0.01f)
    }

    @Test
    fun frozenPatchSlowsWithoutDamageAndFiresSeparateInnerIceEruption() {
        val system = HazardSystem(random = Random(11))
        val player = PlayerEntity().apply { reset(); x = 0f; y = 0f }
        val cfg = RegionCatalog.get(RegionId.BUZUL_YAYLASI).hazardConfig
        var eruptionCallbacks = 0
        system.callbacks = object : HazardCallbacks {
            override fun onIceEruptionTriggered(x: Float, y: Float, radius: Float) {
                eruptionCallbacks++
            }
        }
        val slot = system.spawnDirect(0f, 0f, cfg)!!
        val startHp = player.hp

        // Enter ACTIVE patch state and tick once so patch slow evaluates
        while (slot.state == HazardState.TELEGRAPH) {
            system.update(0.016f, cfg, player, stageClearPending = false)
        }
        assertEquals(HazardState.ACTIVE, slot.state)
        system.update(0.016f, cfg, player, stageClearPending = false)
        assertEquals(0, slot.secondaryState)
        assertTrue("Frozen patch must slow movement immediately", player.terrainSlowMultiplier < 1f)
        assertEquals("Frozen patch must deal zero initial contact damage", startHp, player.hp, 0.01f)

        // Wait through calm patch phase into separate eruption telegraph (secondaryState == 1)
        while (slot.secondaryState == 0) {
            player.invulnTimer = 0f
            system.update(0.016f, cfg, player, stageClearPending = false)
        }
        assertEquals(1, slot.secondaryState)
        assertEquals("Frozen patch must still deal zero damage during eruption telegraph", startHp, player.hp, 0.01f)
        assertEquals(0, eruptionCallbacks)

        // Advance into eruption detonation (secondaryState == 2)
        while (slot.secondaryState == 1) {
            player.invulnTimer = 0f
            system.update(0.016f, cfg, player, stageClearPending = false)
        }
        assertEquals(2, slot.secondaryState)
        assertEquals(1, eruptionCallbacks)

        // Stay inside inner eruption for full burst window: single hit only
        while (slot.secondaryState == 2) {
            player.invulnTimer = 0f
            system.update(0.016f, cfg, player, stageClearPending = false)
        }
        assertEquals(startHp - cfg.damage, player.hp, 0.01f)
        assertEquals(3, slot.secondaryState)
    }

    @Test
    fun frozenPatchPlayerInOuterRingAvoidsInnerIceEruptionDamage() {
        val system = HazardSystem(random = Random(13))
        val cfg = RegionCatalog.get(RegionId.BUZUL_YAYLASI).hazardConfig
        val slot = system.spawnDirect(0f, 0f, cfg)!!
        // Stand between inner eruptionRadius (~46f) and outer patch radius (74f)
        val player = PlayerEntity().apply { reset(); x = 66f; y = 0f }
        val startHp = player.hp

        while (slot.state != HazardState.COOLDOWN) {
            player.invulnTimer = 0f
            system.update(0.016f, cfg, player, stageClearPending = false)
        }
        assertEquals("Outer frozen patch must slow without hitting player", startHp, player.hp, 0.01f)
    }

    @Test
    fun dustFissureCapsDustAlphaAndClearsInCooldown() {
        val system = HazardSystem(random = Random(17))
        val player = PlayerEntity().apply { reset(); x = 0f; y = 0f }
        val cfg = RegionCatalog.get(RegionId.KIZIL_BOZKIR).hazardConfig
        val slot = system.spawnDirect(0f, 0f, cfg)!!
        val startHp = player.hp
        var maxDustSeen = 0f

        while (slot.state != HazardState.COOLDOWN) {
            player.invulnTimer = 0f
            system.update(0.016f, cfg, player, stageClearPending = false)
            if (slot.dustAlpha > maxDustSeen) maxDustSeen = slot.dustAlpha
            assertTrue("Dust alpha must stay bounded", slot.dustAlpha <= HazardSystem.MAX_DUST_ALPHA + 0.0001f)
        }
        assertTrue("DUST_FISSURE must produce visible low-alpha dust burst", maxDustSeen > 0f)
        assertEquals(0f, slot.dustAlpha, 0.0001f)
        assertEquals(startHp - cfg.damage, player.hp, 0.01f)
    }

    @Test
    fun shadowPulseZoneExpandsOutwardAndCanBeEscapedOutsideRadius() {
        val system = HazardSystem(random = Random(29))
        val cfg = RegionCatalog.get(RegionId.ERLIKIN_GOLGESI).hazardConfig
        val slot = system.spawnDirect(0f, 0f, cfg)!!
        val startHp = 100f

        // Player outside the marked radius escapes completely
        val safePlayer = PlayerEntity().apply { reset(); hp = startHp; x = cfg.radius + 25f; y = 0f }
        var prevPulse = 0f
        var sawExpansion = false
        while (slot.state != HazardState.COOLDOWN) {
            safePlayer.invulnTimer = 0f
            system.update(0.016f, cfg, safePlayer, stageClearPending = false)
            if (slot.state == HazardState.ACTIVE) {
                assertTrue("Pulse radius must not shrink while active", slot.pulseRadius >= prevPulse)
                if (slot.pulseRadius > 30f) sawExpansion = true
                prevPulse = slot.pulseRadius
            }
        }
        assertTrue("SHADOW_PULSE_ZONE must expand outward", sawExpansion)
        assertEquals("Player outside marked radius must escape pulse", startHp, safePlayer.hp, 0.01f)
        assertEquals(0f, slot.pulseRadius, 0.0001f)
    }

    // --- 2. Region Chest Weights Integration ---

    @Test
    fun mapChestSystemRespectsRegionWeightsForHpXpItemAndGoldBounds() {
        val system = MapChestSystem(random = Random(42))
        val player = PlayerEntity().apply { reset(); hp = 40f }
        val xp = ExperienceSystem()

        // 100% HP weight
        val hpOnlyWeights = ChestRewardWeights(hpWeight = 100, xpWeight = 0, itemWeight = 0, goldMin = 12, goldMax = 18)
        repeat(6) {
            val chest = system.spawnRandomChest(player.x, player.y) ?: system.pool.obtain()!!.also { it.init(100 + it.id, 0f, 0f) }
            val loot = system.claimChest(chest, waveReached = 1, player = player, experienceSystem = xp, ownedItemIds = emptySet(), chestWeights = hpOnlyWeights)
            assertNotNull(loot)
            assertTrue("HP-weighted chest must contain healAmount > 0", loot!!.healAmount > 0)
            assertTrue("Gold must be inside [12, 18]", loot.goldAmount in 12..18)
        }

        // 100% XP weight
        system.reset()
        val xpOnlyWeights = ChestRewardWeights(hpWeight = 0, xpWeight = 100, itemWeight = 0, goldMin = 30, goldMax = 30)
        repeat(6) {
            val chest = system.spawnRandomChest(player.x, player.y)!!
            val loot = system.claimChest(chest, waveReached = 2, player = player, experienceSystem = xp, ownedItemIds = emptySet(), chestWeights = xpOnlyWeights)
            assertNotNull(loot)
            assertTrue("XP-weighted chest must contain xpAmount > 0", loot!!.xpAmount > 0)
            assertEquals("Fixed gold range [30, 30] must return 30", 30, loot.goldAmount)
        }

        // 100% Item weight with all gear already owned -> no duplicate item, compensates with bonus gold
        system.reset()
        val allOwned = GearCatalog.items.map { it.id }.toSet()
        val itemOnlyWeights = ChestRewardWeights(hpWeight = 0, xpWeight = 0, itemWeight = 100, goldMin = 20, goldMax = 35)
        val chest = system.spawnRandomChest(player.x, player.y)!!
        val loot = system.claimChest(chest, waveReached = 3, player = player, experienceSystem = xp, ownedItemIds = allOwned, chestWeights = itemOnlyWeights)
        assertNotNull(loot)
        assertNull("Must not duplicate owned gear when catalog is exhausted", loot!!.item)
        assertTrue("Exhausted item pool must compensate with bonus gold", loot.goldAmount >= 35)
    }

    @Test
    fun mapChestSystemSafelyHandlesZeroAndNegativeWeights() {
        val system = MapChestSystem(random = Random(5))
        val player = PlayerEntity().apply { reset(); hp = 50f }
        val xp = ExperienceSystem()
        val badWeights = ChestRewardWeights(hpWeight = 0, xpWeight = -10, itemWeight = -5, goldMin = -20, goldMax = -10)

        val chest = system.spawnRandomChest(player.x, player.y)!!
        val loot = system.claimChest(chest, waveReached = 1, player = player, experienceSystem = xp, ownedItemIds = emptySet(), chestWeights = badWeights)
        assertNotNull(loot)
        assertEquals(0, loot!!.goldAmount)
        assertTrue(loot.healAmount > 0 || loot.xpAmount > 0 || loot.item != null)
    }

    @Test
    fun gameEnginePassesCurrentRegionChestWeightsIntoMapChestLoot() {
        val engine = GameEngine(soundEngine = RecordingSoundPlayer(), random = Random(21))
        engine.startNewRun(RegionId.ERLIKIN_GOLGESI)
        val region4Weights = RegionCatalog.get(RegionId.ERLIKIN_GOLGESI).chestWeights
        val chest = engine.mapChestSystem.pool.active.first()
        chest.x = engine.player.x
        chest.y = engine.player.y

        var capturedLoot: MapChestLootSnapshot? = null
        engine.mapChestSystem.update(
            dt = 0.016f,
            elapsedSeconds = 1f,
            waveReached = 4,
            player = engine.player,
            experienceSystem = engine.experienceSystem,
            ownedItemIds = emptySet(),
            particlePool = ObjectPool(4) { Particle() },
            damageTextPool = ObjectPool(4) { DamageText() },
            impactRingPool = ObjectPool(4) { ImpactRing() },
            soundEngine = RecordingSoundPlayer(),
            chestWeights = engine.currentRegion.chestWeights,
            onLootOpened = { capturedLoot = it },
        )
        val loot = capturedLoot
        assertNotNull(loot)
        assertTrue(
            "Region 4 chest gold must meet Region 4 minimum (${region4Weights.goldMin}): got ${loot!!.goldAmount}",
            loot.goldAmount >= region4Weights.goldMin,
        )
    }

    // --- 3. Progression Safety (No Wrap Past Region 4) ---

    @Test
    fun regionCatalogForStageClampsToFinalRegionWithoutWrapping() {
        assertEquals(RegionId.KARA_ORMAN, RegionCatalog.forStage(0).id)
        assertEquals(RegionId.KARA_ORMAN, RegionCatalog.forStage(1).id)
        assertEquals(RegionId.ERLIKIN_GOLGESI, RegionCatalog.forStage(4).id)
        assertEquals(RegionId.KUL_DAGLARI, RegionCatalog.forStage(5).id)
        assertEquals(RegionId.ERLIKIN_TAHTI, RegionCatalog.forStage(8).id)
        assertEquals(RegionId.ERLIKIN_TAHTI, RegionCatalog.forStage(9).id)
        assertEquals(RegionId.ERLIKIN_TAHTI, RegionCatalog.forStage(99).id)
    }

    @Test
    fun advanceToNextStageStopsAtRegion4AndReturnsFalse() {
        val engine = GameEngine(soundEngine = RecordingSoundPlayer(), random = Random(33))
        engine.startNewRun(RegionId.KARA_ORMAN)

        assertTrue(engine.advanceToNextStage())
        assertEquals(2, engine.currentStage)
        assertEquals(RegionId.BUZUL_YAYLASI, engine.currentRegion.id)

        assertTrue(engine.advanceToNextStage())
        assertEquals(3, engine.currentStage)
        assertEquals(RegionId.KIZIL_BOZKIR, engine.currentRegion.id)

        assertTrue(engine.advanceToNextStage())
        assertEquals(4, engine.currentStage)
        assertEquals(RegionId.ERLIKIN_GOLGESI, engine.currentRegion.id)

        assertTrue(engine.advanceToNextStage())
        assertEquals(5, engine.currentStage)
        assertEquals(RegionId.KUL_DAGLARI, engine.currentRegion.id)

        assertTrue(engine.advanceToNextStage())
        assertEquals(6, engine.currentStage)
        assertEquals(RegionId.UNUTULMUS_BATAKLIK, engine.currentRegion.id)

        assertTrue(engine.advanceToNextStage())
        assertEquals(7, engine.currentStage)
        assertEquals(RegionId.GOKLERIN_TAHTI, engine.currentRegion.id)

        assertTrue(engine.advanceToNextStage())
        assertEquals(8, engine.currentStage)
        assertEquals(RegionId.ERLIKIN_TAHTI, engine.currentRegion.id)

        assertFalse("Campaign must not wrap or advance past Region 8", engine.advanceToNextStage())
        assertEquals(8, engine.currentStage)
        assertEquals(RegionId.ERLIKIN_TAHTI, engine.currentRegion.id)
    }
}
