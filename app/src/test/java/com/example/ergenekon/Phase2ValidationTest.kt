package com.example.ergenekon

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.CombatSystem
import com.example.ergenekon.engine.DamageText
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.ExperienceSystem
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Particle
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.WeaponSystem
import com.example.ergenekon.engine.XpGem
import com.example.ergenekon.engine.weapons.EvolvedWeaponId
import com.example.ergenekon.engine.weapons.PassiveItemId
import com.example.ergenekon.engine.weapons.ProjectileKind
import com.example.ergenekon.engine.weapons.WeaponCatalog
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.engine.weapons.WeaponManager
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.UpgradeOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Phase 2.1 targeted validation tests covering passive effect scoping,
 * elite chest drop guarantees/cooldown/chance/pool cap, all five evolutions
 * and their distinct post-evolution behaviors, and the CHEST_REWARD -> LEVEL_UP queue flow.
 */
class Phase2ValidationTest {

    private class ScriptedRandom(private val floatValue: Float) : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextFloat(): Float = floatValue
        override fun nextInt(until: Int): Int = 0
    }

    private fun spawnConfiguredEnemy(
        pool: ObjectPool<EnemyEntity>,
        id: Int,
        x: Float,
        y: Float,
        hp: Float,
        elite: Boolean = false,
    ): EnemyEntity {
        val e = pool.obtain()!!
        e.init(id, EnemyType.KARABURA, x, y, difficultyScale = 1f, elite = elite)
        e.maxHp = hp
        e.hp = hp
        e.radius = 16f
        e.speed = 0f
        e.contactDamage = 0f
        return e
    }

    // -------------------------------------------------------------------------
    // 1. Passive effect scoping
    // -------------------------------------------------------------------------

    @Test
    fun bozkurtAleviBurnDurationIgnoresRuhMuskasiWhileRuhZinciriUsesIt() {
        val sound = RecordingSoundPlayer()
        val player = PlayerEntity().apply { reset() }
        val exp = ExperienceSystem(Random(1))

        // Measure Bozkurt'un Alevi burn duration with RUH_MUSKASI Lv 0 vs Lv 5
        val burnTimers = mutableListOf<Float>()
        for (ruhLevel in listOf(0, 5)) {
            val manager = WeaponManager(Random(1)).apply { reset() }
            manager.ownedWeapons.clear()
            manager.passives.setLevelForTest(PassiveItemId.RUH_MUSKASI, ruhLevel)
            val bow = manager.unlockWeapon(WeaponId.ATES_OKU)
            bow.evolve()
            bow.cooldownTimer = 0f

            val enemies = ObjectPool(8) { EnemyEntity() }
            val gems = ObjectPool(8) { XpGem() }
            val particles = ObjectPool(16) { Particle() }
            val texts = ObjectPool(16) { DamageText() }
            val target = spawnConfiguredEnemy(enemies, 1, 120f, 0f, hp = 2000f)

            manager.update(0.016f, 10f, player, enemies, gems, particles, texts, exp, sound)
            bow.cooldownTimer = 10f
            // Advance just until first impact (single tick of 0.05s advances ~38px; 3 ticks hits 120px)
            var hit = false
            var attempts = 0
            while (!hit && attempts < 10) {
                manager.update(0.02f, 10f, player, enemies, gems, particles, texts, exp, sound)
                if (target.burnTimer > 0f) hit = true
                attempts++
            }
            assertTrue("Expected flame arrow to ignite target", hit)
            burnTimers.add(target.burnTimer)
        }
        val expectedBurn = WeaponCatalog.getWeapon(WeaponId.ATES_OKU).evolution.evolvedStats.effectDuration
        assertEquals(expectedBurn, burnTimers[0], 0.05f)
        assertEquals("Ruh Muskası must NOT extend Bozkurt'un Alevi burn duration", burnTimers[0], burnTimers[1], 0.05f)

        // Contrast: RUH_ZINCIRI slow duration MUST scale with RUH_MUSKASI
        val slowTimers = mutableListOf<Float>()
        for (ruhLevel in listOf(0, 5)) {
            val manager = WeaponManager(Random(1)).apply { reset() }
            manager.ownedWeapons.clear()
            manager.passives.setLevelForTest(PassiveItemId.RUH_MUSKASI, ruhLevel)
            val chain = manager.unlockWeapon(WeaponId.RUH_ZINCIRI)
            chain.cooldownTimer = 0f

            val enemies = ObjectPool(8) { EnemyEntity() }
            val gems = ObjectPool(8) { XpGem() }
            val particles = ObjectPool(16) { Particle() }
            val texts = ObjectPool(16) { DamageText() }
            val target = spawnConfiguredEnemy(enemies, 1, 90f, 0f, hp = 2000f)

            manager.update(0.016f, 10f, player, enemies, gems, particles, texts, exp, sound)
            slowTimers.add(target.slowTimer)
        }
        assertTrue("Ruh Muskası must increase Ruh Zinciri slow duration", slowTimers[1] > slowTimers[0] * 1.6f)
    }

    // -------------------------------------------------------------------------
    // 2. Elite chest drops, chance, cooldown, pool cap & non-corruption
    // -------------------------------------------------------------------------

    @Test
    fun firstEliteKillGuaranteesChestEvenWithUnfavorableChance() {
        val manager = WeaponManager(ScriptedRandom(0.999f)).apply { reset() }
        val dropped = manager.maybeSpawnChestFromElite(50f, 60f, elapsedSeconds = 5f)
        assertTrue("First elite kill must guarantee a chest", dropped)
        assertEquals(1, manager.chestPool.activeCount)
    }

    @Test
    fun sabreAndLegendaryWeaponKillsTriggerEliteChestDrops() {
        // A. Sabre kill via CombatSystem.resolve
        val sound = RecordingSoundPlayer()
        val player = PlayerEntity().apply { reset() }
        val exp = ExperienceSystem(Random(2))
        val ws = WeaponSystem().apply { reset() }
        val enemies = ObjectPool(16) { EnemyEntity() }
        val gems = ObjectPool(16) { XpGem() }
        val particles = ObjectPool(32) { Particle() }
        val texts = ObjectPool(16) { DamageText() }
        val combat = CombatSystem(ScriptedRandom(0.999f))
        val managerForSabre = WeaponManager(ScriptedRandom(0.999f)).apply { reset() }

        spawnConfiguredEnemy(enemies, 1, player.x + 24f, player.y, hp = 5f, elite = true)
        ws.update(0.3f, player, enemies.active) {}
        val sabreKills = combat.resolve(
            player = player,
            slashes = ws.activeSlashes,
            enemyPool = enemies,
            gemPool = gems,
            particlePool = particles,
            damageTextPool = texts,
            experienceSystem = exp,
            callbacks = CombatSystem.CombatCallbacks(
                onEnemyHit = {},
                onEnemyKilled = {},
                onPlayerHurt = {},
                onScreenShake = {},
                onEliteKilled = { ex, ey -> managerForSabre.maybeSpawnChestFromElite(ex, ey, 12f) },
            ),
        )
        assertEquals(1, sabreKills)
        assertEquals("Sabre elite kill should spawn a chest", 1, managerForSabre.chestPool.activeCount)

        // B. Legendary weapon kill via WeaponManager (Şimşek Mızrağı)
        val managerForWeapon = WeaponManager(ScriptedRandom(0.999f)).apply { reset() }
        managerForWeapon.ownedWeapons.clear()
        val spear = managerForWeapon.unlockWeapon(WeaponId.SIMSEK_MIZRAGI)
        spear.cooldownTimer = 0f
        val weaponEnemies = ObjectPool(16) { EnemyEntity() }
        spawnConfiguredEnemy(weaponEnemies, 2, player.x + 120f, player.y, hp = 5f, elite = true)

        val weaponKills = managerForWeapon.update(0.016f, 15f, player, weaponEnemies, gems, particles, texts, exp, sound)
        assertEquals(1, weaponKills)
        assertEquals("Legendary weapon elite kill should spawn a chest", 1, managerForWeapon.chestPool.activeCount)
    }

    @Test
    fun subsequentEliteDropsRespectCooldownChanceAndPoolCapWithoutCorruptingPool() {
        var nextRoll = 0.99f
        val dynamicRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextFloat(): Float = nextRoll
            override fun nextInt(until: Int): Int = 0
        }
        val manager = WeaponManager(dynamicRng).apply { reset() }
        val player = PlayerEntity().apply { reset() }
        val exp = ExperienceSystem(Random(1))
        val sound = RecordingSoundPlayer()

        // First elite always drops at t=10
        assertTrue(manager.maybeSpawnChestFromElite(10f, 10f, elapsedSeconds = 10f))
        assertEquals(1, manager.chestPool.activeCount)

        // Inside cooldown (t=20 < 10 + 28) -> fails even with favorable roll
        nextRoll = 0.0f
        assertFalse(manager.maybeSpawnChestFromElite(20f, 20f, elapsedSeconds = 20f))
        assertEquals(1, manager.chestPool.activeCount)

        // After cooldown (t=40 >= 10 + 28), unfavorable roll (> CHEST_DROP_CHANCE_ELITE) -> fails cleanly
        nextRoll = GameConfig.CHEST_DROP_CHANCE_ELITE + 0.1f
        assertFalse(manager.maybeSpawnChestFromElite(30f, 30f, elapsedSeconds = 40f))
        assertEquals(1, manager.chestPool.activeCount)

        // After cooldown with favorable roll -> drops chest #2 and #3
        nextRoll = GameConfig.CHEST_DROP_CHANCE_ELITE - 0.1f
        assertTrue(manager.maybeSpawnChestFromElite(40f, 40f, elapsedSeconds = 40f))
        assertTrue(manager.maybeSpawnChestFromElite(50f, 50f, elapsedSeconds = 75f))
        assertEquals(GameConfig.MAX_ACTIVE_CHESTS, manager.chestPool.activeCount)

        // Exceeding MAX_ACTIVE_CHESTS fails cleanly and does not corrupt active chests
        assertFalse(manager.maybeSpawnChestFromElite(60f, 60f, elapsedSeconds = 120f))
        assertEquals(GameConfig.MAX_ACTIVE_CHESTS, manager.chestPool.activeCount)

        // Every active chest can be claimed exactly once; second claim returns null
        val snapshot = manager.chestPool.active.toList()
        for (chest in snapshot) {
            assertNotNull(manager.claimChestReward(chest, player, exp, sound))
            assertNull(manager.claimChestReward(chest, player, exp, sound))
        }
        assertEquals(0, manager.chestPool.activeCount)
    }

    // -------------------------------------------------------------------------
    // 3. All five evolutions + strict eligibility + distinct combat behaviors
    // -------------------------------------------------------------------------

    @Test
    fun allFiveEvolutionsRequireStrictEligibilityChestAndPreserveOtherWeapons() {
        val player = PlayerEntity().apply { reset() }
        val exp = ExperienceSystem(Random(3))
        val sound = RecordingSoundPlayer()

        for (def in WeaponCatalog.weapons) {
            val manager = WeaponManager(Random(3)).apply { reset() }
            manager.ownedWeapons.clear()

            val otherWeaponId = WeaponId.entries.first { it != def.id }
            val otherSlot = manager.unlockWeapon(otherWeaponId).apply { level = 4 }
            val targetSlot = manager.unlockWeapon(def.id)
            val reqPassive = def.evolution.requiredPassiveId

            // Base Lv 7 + Passive Lv 5 -> ineligible
            targetSlot.level = 7
            manager.passives.setLevelForTest(reqPassive, 5)
            assertFalse("${def.id} must not evolve at Lv7/P5", manager.isEvolutionEligible(def.id))

            // Base Lv 8 + Passive Lv 4 -> ineligible
            targetSlot.level = 8
            manager.passives.setLevelForTest(reqPassive, 4)
            assertFalse("${def.id} must not evolve at Lv8/P4", manager.isEvolutionEligible(def.id))

            // Base Lv 8 + Passive Lv 5 -> eligible, but NOT evolved before opening a chest
            manager.passives.setLevelForTest(reqPassive, 5)
            assertTrue("${def.id} should be eligible at Lv8/P5", manager.isEvolutionEligible(def.id))
            assertFalse("${def.id} must not evolve before opening a chest", targetSlot.isEvolved)

            // Opening a chest evolves ONLY the eligible weapon and preserves others
            val chest = manager.spawnChest(player.x, player.y)!!
            val reward = manager.claimChestReward(chest, player, exp, sound)
            assertNotNull(reward)
            assertTrue(reward!!.isEvolution)
            assertEquals(def.evolution.displayName, reward.title)
            assertTrue(targetSlot.isEvolved)
            assertEquals(4, otherSlot.level)
            assertFalse(otherSlot.isEvolved)
            assertNull("Chest cannot grant reward twice", manager.claimChestReward(chest, player, exp, sound))

            // Verify distinct evolved combat behavior per weapon
            verifyEvolvedBehavior(def.evolution.evolvedId, manager, targetSlot.definition.id, player, exp, sound)
        }
    }

    private fun verifyEvolvedBehavior(
        evolvedId: EvolvedWeaponId,
        manager: WeaponManager,
        baseId: WeaponId,
        player: PlayerEntity,
        exp: ExperienceSystem,
        sound: RecordingSoundPlayer,
    ) {
        val slot = manager.getWeaponSlot(baseId)!!
        manager.ownedWeapons.removeAll { it.definition.id != baseId }
        val enemies = ObjectPool(16) { EnemyEntity() }
        val gems = ObjectPool(16) { XpGem() }
        val particles = ObjectPool(32) { Particle() }
        val texts = ObjectPool(16) { DamageText() }

        when (evolvedId) {
            EvolvedWeaponId.TENGRININ_GAZABI -> {
                assertEquals(6, slot.currentStats.count)
                slot.secondaryTimer = 0f
                manager.update(0.016f, 20f, player, enemies, gems, particles, texts, exp, sound)
                assertTrue("Tengri'nin Gazabı should spawn expanding shockwave", manager.shockwavePool.activeCount >= 1)
            }
            EvolvedWeaponId.BOZKURTUN_ALEVI -> {
                spawnConfiguredEnemy(enemies, 1, player.x + 160f, player.y, hp = 1500f)
                slot.cooldownTimer = 0f
                manager.update(0.016f, 20f, player, enemies, gems, particles, texts, exp, sound)
                assertEquals(5, manager.projectilePool.activeCount)
                val arrow = manager.projectilePool.active.first()
                assertEquals(ProjectileKind.FLAME_ARROW, arrow.kind)
                assertEquals(4, arrow.pierceRemaining)
                assertTrue(arrow.burnDuration > 0f)
            }
            EvolvedWeaponId.YILDIRIM_FIRTINASI -> {
                spawnConfiguredEnemy(enemies, 1, player.x + 120f, player.y, hp = 1500f)
                slot.cooldownTimer = 0f
                manager.update(0.016f, 20f, player, enemies, gems, particles, texts, exp, sound)
                assertEquals(9, slot.currentStats.count)
                assertTrue(manager.lightningPool.active.first().isEvolved)
                assertTrue("Yıldırım Fırtınası should trigger storm shockwave", manager.shockwavePool.activeCount >= 1)
            }
            EvolvedWeaponId.ERLIKIN_PRANGASI -> {
                val enemy = spawnConfiguredEnemy(enemies, 1, player.x + 110f, player.y, hp = 1500f)
                slot.cooldownTimer = 0f
                manager.update(0.016f, 20f, player, enemies, gems, particles, texts, exp, sound)
                assertEquals(7, slot.currentStats.count)
                assertTrue("Erlik'in Prangası must slow enemy", enemy.slowTimer > 0f && enemy.slowMultiplier < 0.5f)
                assertTrue("Erlik'in Prangası must apply periodic wither/burn DOT", enemy.burnTimer > 0f && enemy.burnDps > 0f)
            }
            EvolvedWeaponId.DAG_PARCALAYAN -> {
                val victim = spawnConfiguredEnemy(enemies, 1, player.x + 120f, player.y, hp = 2000f)
                slot.cooldownTimer = 0f
                manager.update(0.016f, 20f, player, enemies, gems, particles, texts, exp, sound)
                assertEquals(3, manager.projectilePool.activeCount)
                assertEquals(ProjectileKind.MOUNTAIN_AXE, manager.projectilePool.active.first().kind)
                slot.cooldownTimer = 10f
                var sawWave = false
                repeat(15) {
                    manager.update(0.04f, 20f, player, enemies, gems, particles, texts, exp, sound)
                    if (manager.shockwavePool.activeCount >= 1) sawWave = true
                }
                assertTrue("Dağ Parçalayan must spawn massive impact shockwave", sawWave)
                assertTrue("Dağ Parçalayan must inflict strong knockback", victim.knockVx > 100f)
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. Chest reward + pending level-up queue flow
    // -------------------------------------------------------------------------

    @Test
    fun chestRewardFreezesTimeThenDrainsAllPendingLevelUpsBeforeResuming() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(9))
        val levelUpBatches = mutableListOf<List<UpgradeOption>>()
        var chestNotifications = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = { choices -> levelUpBatches.add(choices) },
            onChestReward = { chestNotifications++ },
        )

        engine.startNewRun()
        assertEquals(GamePhase.PLAYING, engine.phase)

        // Queue 2 pending level-ups AND place a chest right on Alp
        engine.experienceSystem.pendingLevelUps = 2
        engine.weaponManager.spawnChest(engine.player.x, engine.player.y)

        // Tick -> chest opens first, enters CHEST_REWARD
        engine.step(0.016f)
        assertEquals(GamePhase.CHEST_REWARD, engine.phase)
        assertEquals(1, chestNotifications)
        assertNotNull(engine.pendingChestReward)
        assertEquals(2, engine.experienceSystem.pendingLevelUps)

        // Simulation time stays frozen while CHEST_REWARD is open
        val frozenTime = engine.elapsedSeconds
        engine.step(0.2f)
        assertEquals(frozenTime, engine.elapsedSeconds, 0.0001f)

        // Dismiss chest -> opens first pending level-up
        engine.dismissChestReward()
        assertNull(engine.pendingChestReward)
        assertEquals(GamePhase.LEVEL_UP, engine.phase)
        assertEquals(1, levelUpBatches.size)
        assertEquals(1, engine.experienceSystem.pendingLevelUps)

        // Pick first upgrade -> opens second pending level-up
        val firstChoice = engine.pendingChoices.first()
        engine.selectUpgrade(firstChoice)
        assertEquals(GamePhase.LEVEL_UP, engine.phase)
        assertEquals(2, levelUpBatches.size)
        assertEquals(0, engine.experienceSystem.pendingLevelUps)

        // Pick second upgrade -> resumes PLAYING cleanly with no rewards lost
        val secondChoice = engine.pendingChoices.first()
        engine.selectUpgrade(secondChoice)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertTrue(engine.pendingChoices.isEmpty())

        // Simulation time resumes advancing
        engine.step(0.05f)
        assertTrue(engine.elapsedSeconds > frozenTime)
    }
}
