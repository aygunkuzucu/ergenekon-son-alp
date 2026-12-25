package com.example.ergenekon

import com.example.ergenekon.engine.DamageText
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.ExperienceSystem
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Particle
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.WeaponSystem
import com.example.ergenekon.engine.XpGem
import com.example.ergenekon.engine.weapons.PassiveInventory
import com.example.ergenekon.engine.weapons.PassiveItemId
import com.example.ergenekon.engine.weapons.WeaponCatalog
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.engine.weapons.WeaponManager
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.UpgradeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Deterministic unit tests verifying the Phase 2 legendary weapon system,
 * 8-level progressions, passive items, status effects, treasure chests,
 * strict evolution rules, level-up selection, and object pool lifecycles.
 */
class WeaponSystemPhase2Test {

    private fun newFixture(): Fixture = Fixture()

    private class Fixture {
        val random = Random(42)
        val sound = RecordingSoundPlayer()
        val manager = WeaponManager(random)
        val player = PlayerEntity().apply { reset() }
        val enemyPool = ObjectPool(64) { EnemyEntity() }
        val gemPool = ObjectPool(64) { XpGem() }
        val particlePool = ObjectPool(128) { Particle() }
        val damageTextPool = ObjectPool(64) { DamageText() }
        val exp = ExperienceSystem(random)

        init {
            manager.reset()
        }

        fun spawnEnemy(
            id: Int,
            x: Float,
            y: Float,
            hp: Float = 120f,
            speed: Float = 100f,
            isElite: Boolean = false,
        ): EnemyEntity {
            val e = enemyPool.obtain()!!
            e.init(
                nextId = id,
                enemyType = EnemyType.KARABURA,
                spawnX = x,
                spawnY = y,
                difficultyScale = 1f,
                elite = isElite,
            )
            e.maxHp = hp
            e.hp = hp
            e.speed = speed
            e.radius = 16f
            e.contactDamage = 10f
            e.xpValue = 20
            return e
        }

        fun tick(dt: Float, elapsed: Float = 10f) = manager.update(
            dt = dt,
            elapsedSeconds = elapsed,
            player = player,
            enemyPool = enemyPool,
            gemPool = gemPool,
            particlePool = particlePool,
            damageTextPool = damageTextPool,
            experienceSystem = exp,
            soundEngine = sound,
        )
    }

    @Test
    fun catalogHasFiveUniqueWeaponsWithEightLevelsAndFivePassives() {
        assertEquals(5, WeaponCatalog.weapons.size)
        assertEquals(5, WeaponCatalog.passives.size)
        val evolvedIds = WeaponCatalog.weapons.map { it.evolution.evolvedId }.toSet()
        assertEquals(5, evolvedIds.size)

        for (w in WeaponCatalog.weapons) {
            assertEquals(8, w.maxLevel)
            assertEquals(8, w.progression.size)
            // Verify damage monotonically increases across all 8 levels
            for (i in 1 until w.progression.size) {
                assertTrue(
                    "${w.id} damage should grow from L$i to L${i + 1}",
                    w.progression[i].damage >= w.progression[i - 1].damage,
                )
            }
            assertTrue(
                "${w.id} evolved damage should exceed L8",
                w.evolution.evolvedStats.damage > w.progression.last().damage,
            )
        }
        for (p in WeaponCatalog.passives) {
            assertEquals(5, p.maxLevel)
        }
    }

    @Test
    fun resetStartsAlpWithGokKiliciLevelOne() {
        val f = newFixture()
        assertEquals(1, f.manager.ownedWeapons.size)
        val slot = f.manager.getWeaponSlot(WeaponId.GOK_KILICI)
        assertNotNull(slot)
        assertEquals(1, slot!!.level)
        assertFalse(slot.isEvolved)
    }

    @Test
    fun weaponProgressionAndCooldownScalingStopAtMaxLevel() {
        val f = newFixture()
        val slot = f.manager.unlockWeapon(WeaponId.ATES_OKU)
        val lv1Stats = slot.currentStats
        for (expected in 2..8) {
            assertTrue(f.manager.upgradeWeapon(WeaponId.ATES_OKU))
            assertEquals(expected, slot.level)
        }
        assertFalse(f.manager.upgradeWeapon(WeaponId.ATES_OKU))
        assertEquals(8, slot.level)
        assertTrue(slot.currentStats.damage > lv1Stats.damage)
        assertTrue(slot.currentStats.cooldown < lv1Stats.cooldown)
        assertTrue(slot.currentStats.count > lv1Stats.count)
    }

    @Test
    fun fireArrowMovesHitsAndExpiresAtMaxRange() {
        val f = newFixture()
        f.manager.ownedWeapons.clear()
        val arrowSlot = f.manager.unlockWeapon(WeaponId.ATES_OKU)
        arrowSlot.cooldownTimer = 0f

        val target = f.spawnEnemy(id = 1, x = 200f, y = 0f, hp = 200f)
        f.tick(dt = 0.016f)
        assertEquals(1, f.manager.projectilePool.activeCount)
        assertEquals(1, f.sound.arrowLaunches)

        val proj = f.manager.projectilePool.active.first()
        val startX = proj.x
        f.tick(dt = 0.1f)
        assertTrue("Projectile should move toward enemy", proj.x > startX)

        // Advance until arrow impacts the enemy
        repeat(15) { f.tick(dt = 0.05f) }
        assertTrue("Arrow should deal damage to target", target.hp < 200f)
        assertTrue("Arrow should release after impact", f.manager.projectilePool.activeCount == 0)

        // Also test range expiration with no target hit (arrow flies past maxRange)
        val farEnemy = f.spawnEnemy(id = 2, x = 400f, y = 0f, hp = 500f)
        arrowSlot.cooldownTimer = 0f
        f.tick(dt = 0.016f)
        // Move far enemy away so projectile travels until maxDistance
        farEnemy.y = 5000f
        repeat(30) { f.tick(dt = 0.05f) }
        assertEquals(0, f.manager.projectilePool.activeCount)
    }

    @Test
    fun evolvedFlameArrowPiercesMultipleTargetsAndAppliesBurnDot() {
        val f = newFixture()
        f.manager.ownedWeapons.clear()
        val arrowSlot = f.manager.unlockWeapon(WeaponId.ATES_OKU)
        arrowSlot.evolve()
        arrowSlot.cooldownTimer = 0f

        val e1 = f.spawnEnemy(id = 1, x = 140f, y = 0f, hp = 2000f)
        val e2 = f.spawnEnemy(id = 2, x = 210f, y = 0f, hp = 2000f)
        val e3 = f.spawnEnemy(id = 3, x = 280f, y = 0f, hp = 2000f)

        f.tick(dt = 0.016f)
        // Hold further volleys so we measure piercing & burn DOT from a single volley
        arrowSlot.cooldownTimer = 10f
        repeat(15) { f.tick(dt = 0.03f) }

        assertTrue("Target 1 damaged", e1.hp < 2000f && e1.hp > 0f)
        assertTrue("Target 2 pierced", e2.hp < 2000f)
        assertTrue("Target 3 pierced", e3.hp < 2000f)
        assertTrue("Burn timer should be active on flame-hit enemies", e1.burnTimer > 0f)

        val hpBeforeDot = e1.hp
        repeat(15) { f.tick(dt = 0.05f) }
        assertTrue("Burn DOT should tick damage", e1.hp < hpBeforeDot)
    }

    @Test
    fun lightningChainsAcrossEnemiesAndHitsEachTargetOncePerChain() {
        val f = newFixture()
        f.manager.ownedWeapons.clear()
        val boltSlot = f.manager.unlockWeapon(WeaponId.SIMSEK_MIZRAGI)
        boltSlot.level = 8 // 5 chains
        boltSlot.cooldownTimer = 0f

        val e1 = f.spawnEnemy(id = 1, x = 100f, y = 0f, hp = 500f)
        val e2 = f.spawnEnemy(id = 2, x = 170f, y = 0f, hp = 500f)
        val e3 = f.spawnEnemy(id = 3, x = 240f, y = 0f, hp = 500f)

        f.tick(dt = 0.016f)

        assertEquals(1, f.sound.lightnings)
        assertEquals(1, f.manager.lightningPool.activeCount)
        val lv8Dmg = boltSlot.currentStats.damage
        // Each enemy should be damaged at most ONCE (no duplicate hits in a single chain)
        assertEquals(500f - lv8Dmg, e1.hp, 1.0f)
        assertEquals(500f - lv8Dmg * 0.94f, e2.hp, 1.0f)
        assertEquals(500f - lv8Dmg * 0.88f, e3.hp, 1.0f)
    }

    @Test
    fun spectralChainAppliesTemporarySlowThatDecaysBackToNormal() {
        val f = newFixture()
        f.manager.ownedWeapons.clear()
        val soulSlot = f.manager.unlockWeapon(WeaponId.RUH_ZINCIRI)
        soulSlot.cooldownTimer = 0f

        val enemy = f.spawnEnemy(id = 1, x = 100f, y = 0f, hp = 400f)
        assertEquals(1f, enemy.slowMultiplier, 0.001f)

        f.tick(dt = 0.016f)
        assertTrue("Enemy should be slowed", enemy.slowMultiplier < 1f)
        assertTrue("Slow timer should be positive", enemy.slowTimer > 0f)
        assertEquals(1, f.sound.spectralChains)

        // Advance enemy slow timer past duration using EnemySystem behavior
        val engine = GameEngine(f.sound, Random(7))
        engine.startNewRun()
        val e = engine.enemyPool.obtain()!!
        e.init(99, EnemyType.KARABURA, 120f, 0f, 1f)
        e.maxHp = 500f
        e.hp = 500f
        e.applySlow(0.4f, 0.5f)
        assertEquals(0.6f, e.slowMultiplier, 0.001f)
        engine.enemySystem.update(0.6f, engine.enemyPool.active, engine.player.x, engine.player.y)
        assertEquals(1f, e.slowMultiplier, 0.001f)
        assertEquals(0f, e.slowTimer, 0.001f)
    }

    @Test
    fun heavyAxeTriggersAreaDamageAndEvolvedFormAddsStrongKnockback() {
        val f = newFixture()
        f.manager.ownedWeapons.clear()
        val axeSlot = f.manager.unlockWeapon(WeaponId.DEMIR_BALTA)
        axeSlot.cooldownTimer = 0f

        val primary = f.spawnEnemy(id = 1, x = 140f, y = 0f, hp = 600f)
        val nearby = f.spawnEnemy(id = 2, x = 165f, y = 25f, hp = 600f)
        val farAway = f.spawnEnemy(id = 3, x = 360f, y = 0f, hp = 600f)

        f.tick(dt = 0.016f)
        var sawShockwave = false
        repeat(20) {
            f.tick(dt = 0.04f)
            if (f.manager.shockwavePool.activeCount >= 1) sawShockwave = true
        }

        assertTrue("Primary target hit by axe", primary.hp < 600f)
        assertTrue("Nearby enemy hit by AoE splash", nearby.hp < 600f)
        assertEquals("Far enemy outside AoE stays unharmed", 600f, farAway.hp, 0.01f)
        assertEquals(1, f.sound.axeImpacts)
        assertTrue("Shockwave effect should spawn on impact", sawShockwave)
        assertEquals("Shockwave should recycle cleanly after expiry", 0, f.manager.shockwavePool.activeCount)

        // Compare knockback after evolving to DAĞ PARÇALAYAN
        val e2 = newFixture()
        e2.manager.ownedWeapons.clear()
        val evolvedAxe = e2.manager.unlockWeapon(WeaponId.DEMIR_BALTA)
        evolvedAxe.evolve()
        evolvedAxe.cooldownTimer = 0f
        val victim = e2.spawnEnemy(id = 10, x = 140f, y = 0f, hp = 1200f)
        e2.tick(dt = 0.016f)
        repeat(15) { e2.tick(dt = 0.04f) }
        assertTrue("Evolved axe deals heavy knockback velocity", victim.knockVx > 50f)
    }

    @Test
    fun passiveInventoryScalesMultipliersAndCapsAtFive() {
        val inv = PassiveInventory()
        inv.reset()
        assertEquals(1f, inv.skyBladeDamageMult(), 0.001f)
        repeat(7) { inv.upgrade(PassiveItemId.GOK_TASI) }
        assertEquals(5, inv.getLevel(PassiveItemId.GOK_TASI))
        assertFalse(inv.canUpgrade(PassiveItemId.GOK_TASI))
        assertEquals(1.70f, inv.skyBladeDamageMult(), 0.001f)

        repeat(5) { inv.upgrade(PassiveItemId.KARTAL_TUYU) }
        assertTrue(inv.attackCooldownMult() in 0.55f..0.61f)
        assertEquals(1.50f, inv.projectileSpeedMult(), 0.001f)

        repeat(5) { inv.upgrade(PassiveItemId.YILDIRIM_MUHRU) }
        assertEquals(1.60f, inv.lightningDamageMult(), 0.001f)
        assertEquals(1.70f, inv.lightningRangeMult(), 0.001f)

        repeat(5) { inv.upgrade(PassiveItemId.RUH_MUSKASI) }
        assertEquals(1.80f, inv.spectralDurationMult(), 0.001f)

        repeat(5) { inv.upgrade(PassiveItemId.DEMIR_BILEZIK) }
        assertEquals(1.60f, inv.heavyAreaMult(), 0.001f)
    }

    @Test
    fun evolutionRequiresStrictBaseLevelEightAndPassiveLevelFive() {
        val f = newFixture()
        val slot = f.manager.getWeaponSlot(WeaponId.GOK_KILICI)!!

        // Level 7 weapon + Level 5 passive -> NOT eligible
        slot.level = 7
        f.manager.passives.setLevelForTest(PassiveItemId.GOK_TASI, 5)
        assertFalse(f.manager.isEvolutionEligible(WeaponId.GOK_KILICI))

        // Level 8 weapon + Level 4 passive -> NOT eligible
        slot.level = 8
        f.manager.passives.setLevelForTest(PassiveItemId.GOK_TASI, 4)
        assertFalse(f.manager.isEvolutionEligible(WeaponId.GOK_KILICI))

        // Level 8 weapon + Level 5 passive -> ELIGIBLE
        f.manager.passives.setLevelForTest(PassiveItemId.GOK_TASI, 5)
        assertTrue(f.manager.isEvolutionEligible(WeaponId.GOK_KILICI))
        assertEquals(1, f.manager.findEligibleEvolutions().size)
    }

    @Test
    fun treasureChestGrantsRewardExactlyOnceEvolvesAndPreservesOtherWeapons() {
        val f = newFixture()
        val gokSlot = f.manager.getWeaponSlot(WeaponId.GOK_KILICI)!!
        gokSlot.level = 8
        f.manager.passives.setLevelForTest(PassiveItemId.GOK_TASI, 5)
        val axeSlot = f.manager.unlockWeapon(WeaponId.DEMIR_BALTA)
        axeSlot.level = 3

        val chest = f.manager.spawnChest(f.player.x + 10f, f.player.y)!!
        val reward1 = f.manager.claimChestReward(chest, f.player, f.exp, f.sound)
        assertNotNull(reward1)
        assertTrue(reward1!!.isEvolution)
        assertEquals("TENGRİ'NİN GAZABI", reward1.title)
        assertTrue(gokSlot.isEvolved)
        assertEquals(1, f.sound.evolutions)

        // Other owned weapon must remain intact
        assertEquals(3, f.manager.getWeaponSlot(WeaponId.DEMIR_BALTA)?.level)
        assertFalse(f.manager.getWeaponSlot(WeaponId.DEMIR_BALTA)!!.isEvolved)

        // Claiming the same chest again MUST return null (granted exactly once)
        val reward2 = f.manager.claimChestReward(chest, f.player, f.exp, f.sound)
        assertNull(reward2)
        assertEquals(1, f.sound.evolutions)
        assertEquals(0, f.manager.chestPool.activeCount)

        // Ineligible chest gives a normal reward (heals & upgrades or grants XP)
        f.player.hp = 40f
        val normalChest = f.manager.spawnChest(0f, 0f)!!
        val normalReward = f.manager.claimChestReward(normalChest, f.player, f.exp, f.sound)
        assertNotNull(normalReward)
        assertFalse(normalReward!!.isEvolution)
        assertEquals(1, f.sound.chestOpens)
        assertTrue("Player should be healed by normal chest", f.player.hp > 40f)
    }

    @Test
    fun levelUpChoicesExcludeMaxedItemsAndHaveNoDuplicates() {
        val f = newFixture()
        val ws = WeaponSystem().apply { reset() }
        // Max out Gök Kılıcı and Gök Taşı
        f.manager.getWeaponSlot(WeaponId.GOK_KILICI)!!.level = 8
        f.manager.passives.setLevelForTest(PassiveItemId.GOK_TASI, 5)

        val choices = f.exp.rollUpgradeChoices(f.player, ws, f.manager)
        assertEquals(3, choices.size)
        assertEquals(3, choices.map { it.id }.toSet().size)

        // Ensure maxed weapon/passive never appear
        assertTrue(choices.none { it.targetId == WeaponId.GOK_KILICI.name && it.type == UpgradeType.WEAPON_UPGRADE })
        assertTrue(choices.none { it.targetId == PassiveItemId.GOK_TASI.name && it.type == UpgradeType.PASSIVE_UPGRADE })
    }

    @Test
    fun gameEnginePausesOnChestPickupAndResumesCleanly() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(123))
        engine.startNewRun()
        assertEquals(GamePhase.PLAYING, engine.phase)

        engine.weaponManager.spawnChest(engine.player.x, engine.player.y)
        engine.step(0.016f)
        assertEquals(GamePhase.CHEST_REWARD, engine.phase)
        assertNotNull(engine.pendingChestReward)

        // Time must stay frozen during CHEST_REWARD
        val frozenTime = engine.elapsedSeconds
        engine.step(0.1f)
        assertEquals(frozenTime, engine.elapsedSeconds, 0.0001f)

        engine.dismissChestReward()
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertNull(engine.pendingChestReward)
    }

    @Test
    fun objectPoolsReleaseCleanlyOnMenuReturn() {
        val f = newFixture()
        f.manager.spawnChest(10f, 10f)
        f.manager.projectilePool.obtain()?.apply { x = 5f }
        f.manager.lightningPool.obtain()?.start(false)
        f.manager.shockwavePool.obtain()?.init(0f, 0f, 100f, 0.5f, 0xFF22D3EE, 0xFFF2C94C)
        f.manager.spectralChainPool.obtain()?.init(0f, 0f, 50f, 50f, 120f, false)

        f.manager.releaseVisualsOnly()
        assertEquals(0, f.manager.chestPool.activeCount)
        assertEquals(0, f.manager.projectilePool.activeCount)
        assertEquals(0, f.manager.lightningPool.activeCount)
        assertEquals(0, f.manager.shockwavePool.activeCount)
        assertEquals(0, f.manager.spectralChainPool.activeCount)
    }
}
