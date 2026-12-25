package com.example.ergenekon

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.model.BestiaryStats
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.GearCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MetaProgressionTest {

    @Test
    fun gearBonusesApplyToPlayerAndWeaponOnStartNewRun() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(42))

        // Measure baseline with empty gear
        engine.setEquippedGear(EquippedGear(weaponId = null, armorId = null, talismanId = null))
        engine.startNewRun()
        val baseDamage = engine.weaponSystem.baseDamage
        val baseMaxHp = engine.player.maxHp
        val baseSpeed = engine.player.moveSpeed
        val baseCooldown = engine.weaponSystem.cooldown
        val basePull = engine.player.pickupRadius

        // Equip high-tier items across all 3 slots
        val loaded = EquippedGear(
            weaponId = "wpn_tengri_mizragi",
            armorId = "arm_ergenekon_kagan",
            talismanId = "tal_altin_tamga",
        )
        engine.setEquippedGear(loaded)
        engine.startNewRun()

        val expected = loaded.computeBonuses()
        assertFalse(expected.isEmpty)
        assertEquals(baseDamage + expected.bonusDamage, engine.weaponSystem.baseDamage, 0.01f)
        assertEquals(baseMaxHp + expected.bonusMaxHp, engine.player.maxHp, 0.01f)
        assertEquals(engine.player.maxHp, engine.player.hp, 0.01f)
        assertTrue(engine.player.moveSpeed > baseSpeed)
        assertTrue(engine.weaponSystem.cooldown < baseCooldown)
        assertTrue(engine.player.pickupRadius > basePull)

        // Restarting a second time must NOT stack bonuses
        val dmgAfterFirst = engine.weaponSystem.baseDamage
        val hpAfterFirst = engine.player.maxHp
        engine.startNewRun()
        assertEquals(dmgAfterFirst, engine.weaponSystem.baseDamage, 0.01f)
        assertEquals(hpAfterFirst, engine.player.maxHp, 0.01f)
    }

    @Test
    fun bestiaryCountsKillsFromBothSabreAndLegendaryWeapons() {
        val engine = GameEngine(RecordingSoundPlayer(), Random(7))
        engine.setEquippedGear(EquippedGear(weaponId = null, armorId = null, talismanId = null))
        engine.startNewRun()

        // Spawn a weak Karabura right in front of Alp for a sabre kill
        val hound = engine.enemyPool.obtain()
        assertNotNull(hound)
        hound!!.init(
            nextId = 1,
            enemyType = EnemyType.KARABURA,
            spawnX = engine.player.x + 28f,
            spawnY = engine.player.y,
            difficultyScale = 1f,
            elite = false,
        )
        hound.maxHp = 10f
        hound.hp = 10f
        hound.speed = 0f
        hound.contactDamage = 0f

        repeat(40) { engine.step(0.025f) }
        val afterSabre = engine.buildRunBestiaryDelta()
        assertTrue("Expected Karabura kill counted from sabre", afterSabre.karaburaKills >= 1)

        // Use Gök Kılıcı (already unlocked at Lv 1) and spawn an elite Gulyabani in orbit range
        val gokSlot = engine.weaponManager.unlockWeapon(WeaponId.GOK_KILICI)
        val orbitR = gokSlot.currentStats.range
        val eliteBrute = engine.enemyPool.obtain()
        assertNotNull(eliteBrute)
        eliteBrute!!.init(
            nextId = 2,
            enemyType = EnemyType.GULYABANI,
            spawnX = engine.player.x + orbitR,
            spawnY = engine.player.y,
            difficultyScale = 1f,
            elite = true,
        )
        eliteBrute.maxHp = 5f
        eliteBrute.hp = 5f
        eliteBrute.speed = 0f
        eliteBrute.contactDamage = 0f

        repeat(100) { engine.step(0.025f) }
        val afterLegendary = engine.buildRunBestiaryDelta()
        assertTrue("Expected Gulyabani kill counted from legendary weapon", afterLegendary.gulyabaniKills >= 1)
        assertTrue("Expected elite kill counted", afterLegendary.eliteKills >= 1)
    }

    @Test
    fun gearRollDropReturnsValidItemAndPrefersUnowned() {
        val random = Random(1234)
        val owned = GearCatalog.defaultOwnedIds.toMutableSet()

        repeat(GearCatalog.items.size - owned.size) {
            val drop = GearCatalog.rollDrop(waveReached = 4, ownedIds = owned, random = random)
            assertNotNull(GearCatalog.findById(drop.id))
            assertFalse("Drop should prefer unowned item while unowned items remain", owned.contains(drop.id))
            owned.add(drop.id)
        }

        // Once all items are owned, drops still return valid catalog items without crashing
        val duplicateDrop = GearCatalog.rollDrop(waveReached = 6, ownedIds = owned, random = random)
        assertNotNull(GearCatalog.findById(duplicateDrop.id))
    }

    @Test
    fun saveRepositoryPersistsOwnedGearEquippedSlotsUnequipAndBestiary() {
        val context: Context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val repo = SaveRepository(context)
        val initial = repo.loadRecord()
        assertTrue(initial.ownedItemIds.containsAll(GearCatalog.defaultOwnedIds))
        assertEquals(GearCatalog.STARTER_WEAPON_ID, initial.equippedGear.weaponId)
        assertEquals(GearCatalog.STARTER_ARMOR_ID, initial.equippedGear.armorId)
        assertNull(initial.equippedGear.talismanId)

        // Grant new items + bestiary kills (invalid ID must be ignored safely)
        val updated = repo.grantItemsAndBestiary(
            newItemIds = listOf("wpn_gok_kilic", "tal_kartal_pence", "invalid_id_xyz"),
            bestiaryDelta = BestiaryStats(
                karaburaKills = 5,
                alkarisiKills = 3,
                gulyabaniKills = 2,
                eliteKills = 1,
            ),
        )
        assertTrue(updated.ownedItemIds.contains("wpn_gok_kilic"))
        assertTrue(updated.ownedItemIds.contains("tal_kartal_pence"))
        assertFalse(updated.ownedItemIds.contains("invalid_id_xyz"))
        assertEquals(10, updated.bestiaryStats.totalKills)
        assertEquals(1, updated.bestiaryStats.eliteKills)

        // Equip newly dropped items, unequip armor slot, and verify persistence across reload
        val customLoadout = EquippedGear(
            weaponId = "wpn_gok_kilic",
            armorId = null,
            talismanId = "tal_kartal_pence",
        )
        repo.setEquippedGear(customLoadout)

        val reloaded = SaveRepository(context).loadRecord()
        assertEquals("wpn_gok_kilic", reloaded.equippedGear.weaponId)
        assertNull("Unequipped armor slot must stay null after reload", reloaded.equippedGear.armorId)
        assertEquals("tal_kartal_pence", reloaded.equippedGear.talismanId)
        assertEquals(5, reloaded.bestiaryStats.karaburaKills)
        assertEquals(3, reloaded.bestiaryStats.alkarisiKills)
        assertEquals(2, reloaded.bestiaryStats.gulyabaniKills)
        assertEquals(1, reloaded.bestiaryStats.eliteKills)
    }
}
