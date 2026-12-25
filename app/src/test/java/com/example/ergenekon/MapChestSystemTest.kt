package com.example.ergenekon

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.DamageText
import com.example.ergenekon.engine.ExperienceSystem
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.ImpactRing
import com.example.ergenekon.engine.MapChestSystem
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Particle
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.MapChestArchetype
import com.example.ergenekon.model.MapChestLootSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class MapChestSystemTest {

    @Test
    fun resetSpawnsInitialMapChestsWithinArenaBoundsAndAwayFromPlayer() {
        val system = MapChestSystem(Random(42))
        system.reset(playerX = 0f, playerY = 0f)

        assertEquals(GameConfig.MAP_CHEST_INITIAL_COUNT, system.pool.activeCount)

        val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - GameConfig.MAP_CHEST_WALL_MARGIN
        val maxY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - GameConfig.MAP_CHEST_WALL_MARGIN

        system.pool.active.forEach { chest ->
            assertTrue("Chest should be active", chest.active)
            assertTrue("Chest X inside bounds", chest.x in -maxX..maxX)
            assertTrue("Chest Y inside bounds", chest.y in -maxY..maxY)
            assertTrue(
                "Chest should spawn away from player",
                hypot(chest.x, chest.y) >= GameConfig.MAP_CHEST_MIN_PLAYER_DIST,
            )
        }
    }

    @Test
    fun tenConsecutiveChestsNeverRepeatArchetypeOrSignature() {
        val system = MapChestSystem(Random(12345))
        val player = PlayerEntity().apply { reset() }
        val xp = ExperienceSystem(Random(12345)).apply { reset() }
        val seenSignatures = HashSet<String>()
        var lastArchetype: MapChestArchetype? = null

        system.reset(player.x, player.y)
        repeat(10) {
            val chest = system.pool.active.firstOrNull()
                ?: system.spawnRandomChest(player.x, player.y)
            assertNotNull("Should have an active chest to claim", chest)
            val loot = system.claimChest(
                chest = chest!!,
                waveReached = 3,
                player = player,
                experienceSystem = xp,
                ownedItemIds = GearCatalog.defaultOwnedIds,
            )
            assertNotNull("Claim should produce loot", loot)
            val result = loot!!
            assertNotEquals(
                "Consecutive chest must never share the same archetype",
                lastArchetype,
                result.archetype,
            )
            assertTrue(
                "Every chest loot signature in a run must be unique (duplicate: ${result.signature})",
                seenSignatures.add(result.signature),
            )
            lastArchetype = result.archetype
        }
        assertEquals(10, seenSignatures.size)
    }

    @Test
    fun chestCannotBeClaimedTwiceAndAppliesHpAndXpOnce() {
        val system = MapChestSystem(Random(7))
        val player = PlayerEntity().apply {
            reset()
            hp = 40f
        }
        val xp = ExperienceSystem(Random(7)).apply { reset() }

        system.reset(player.x, player.y)
        val chest = system.pool.active.first()
        val firstLoot = system.claimChest(
            chest = chest,
            waveReached = 2,
            player = player,
            experienceSystem = xp,
            ownedItemIds = GearCatalog.defaultOwnedIds,
        )
        assertNotNull(firstLoot)
        val hpAfterFirst = player.hp
        val xpAfterFirst = xp.currentXp
        val levelAfterFirst = xp.level
        val pendingAfterFirst = xp.pendingLevelUps

        val secondLoot = system.claimChest(
            chest = chest,
            waveReached = 2,
            player = player,
            experienceSystem = xp,
            ownedItemIds = GearCatalog.defaultOwnedIds,
        )
        assertNull("Second claim on same chest must return null", secondLoot)
        assertEquals(hpAfterFirst, player.hp, 0.001f)
        assertEquals(xpAfterFirst, xp.currentXp)
        assertEquals(levelAfterFirst, xp.level)
        assertEquals(pendingAfterFirst, xp.pendingLevelUps)
    }

    @Test
    fun mapChestSystemReplenishesUpToCapOverTimeWithoutAffectingEliteChestPool() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(99))
        engine.startNewRun()
        assertEquals(0, engine.weaponManager.chestPool.activeCount)
        assertEquals(GameConfig.MAP_CHEST_INITIAL_COUNT, engine.mapChestSystem.pool.activeCount)

        val particles = ObjectPool(64) { Particle() }
        val texts = ObjectPool(32) { DamageText() }
        val rings = ObjectPool(16) { ImpactRing() }

        // Advance past several spawn intervals; pool must cap at MAX_ACTIVE_MAP_CHESTS
        repeat(6) {
            engine.mapChestSystem.update(
                dt = GameConfig.MAP_CHEST_SPAWN_INTERVAL_SEC,
                elapsedSeconds = it * GameConfig.MAP_CHEST_SPAWN_INTERVAL_SEC,
                waveReached = 2,
                player = engine.player,
                experienceSystem = engine.experienceSystem,
                ownedItemIds = GearCatalog.defaultOwnedIds,
                particlePool = particles,
                damageTextPool = texts,
                impactRingPool = rings,
                soundEngine = sound,
                onLootOpened = {},
            )
        }
        assertEquals(GameConfig.MAX_ACTIVE_MAP_CHESTS, engine.mapChestSystem.pool.activeCount)
        assertEquals("Elite chest pool must remain completely untouched", 0, engine.weaponManager.chestPool.activeCount)
    }

    @Test
    fun gameEngineTriggersMapChestLootCallbackOnPickup() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(2025))
        var receivedLoot: MapChestLootSnapshot? = null
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onChestReward = {},
            onMapChestLoot = { loot -> receivedLoot = loot },
        )
        engine.startNewRun()

        val initialCount = engine.mapChestSystem.pool.activeCount
        assertTrue(initialCount >= 1)

        // Move player right onto the first map supply chest and step one frame
        val target = engine.mapChestSystem.pool.active.first()
        engine.player.x = target.x
        engine.player.y = target.y
        engine.step(0.016f)

        assertNotNull("Picking up a map chest should invoke onMapChestLoot callback", receivedLoot)
        assertEquals(initialCount - 1, engine.mapChestSystem.pool.activeCount)
        val loot = receivedLoot!!
        assertTrue(
            "Every map chest must grant at least one reward (HP, XP, or item)",
            loot.healAmount > 0 || loot.xpAmount > 0 || loot.item != null,
        )
    }
}
