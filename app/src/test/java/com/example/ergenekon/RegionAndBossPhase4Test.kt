package com.example.ergenekon

import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.boss.BossAttackState
import com.example.ergenekon.engine.boss.BossAttackType
import com.example.ergenekon.engine.boss.BossCallbacks
import com.example.ergenekon.engine.boss.BossController
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.boss.BossZoneKind
import com.example.ergenekon.engine.boss.BuzulCadisiConfig
import com.example.ergenekon.engine.boss.ErlikGolgesiConfig
import com.example.ergenekon.engine.boss.KizilGulyabaniConfig
import com.example.ergenekon.engine.hazards.HazardState
import com.example.ergenekon.engine.hazards.HazardSystem
import com.example.ergenekon.engine.weapons.PassiveItemId
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.model.BestiaryStats
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.HazardKind
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.SaveRecord
import com.example.ergenekon.model.StageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Deterministic Phase 4 test suite verifying all 4 Ancient Regions,
 * 3 new unique 3-phase boss encounters (preserving Demir Kurt),
 * environmental hazards, bestiary tracking, localization, and regression guards.
 */
class RegionAndBossPhase4Test {

    private fun newRegionController(
        regionId: RegionId,
        spawnX: Float = 0f,
        spawnY: Float = -220f,
        playerX: Float = 0f,
        playerY: Float = 0f,
        seed: Int = 17,
    ): Triple<BossController, EnemyEntity, PlayerEntity> {
        val controller = BossController(random = Random(seed))
        val stageDef = StageCatalog.forStage(regionId.stageNumber)
        val boss = EnemyEntity().apply {
            active = true
            initAsBoss(nextId = 8000 + regionId.stageNumber, stageDef = stageDef, spawnX = spawnX, spawnY = spawnY)
        }
        val player = PlayerEntity().apply {
            reset()
            x = playerX
            y = playerY
        }
        assertTrue(controller.startEncounter(boss, stageDef))
        return Triple(controller, boss, player)
    }

    private fun stepControllerUntil(
        controller: BossController,
        player: PlayerEntity,
        maxSeconds: Float = 20f,
        dt: Float = 0.016f,
        condition: () -> Boolean,
    ): Boolean {
        var elapsed = 0f
        while (elapsed < maxSeconds) {
            if (condition()) return true
            controller.update(dt, player, stageClearPending = false)
            elapsed += dt
        }
        return condition()
    }

    // --- 1. Region Catalog & Progression Integrity ---

    @Test
    fun allFourRegionsHaveUniqueIdsNamesPalettesHazardsAndBosses() {
        val regions = RegionCatalog.regions
        assertEquals(8, regions.size)
        assertEquals(8, regions.map { it.id }.toSet().size)
        assertEquals(8, regions.map { it.nameTr }.toSet().size)
        assertEquals(8, regions.map { it.nameEn }.toSet().size)
        assertEquals(8, regions.map { it.bossProfile }.toSet().size)
        assertEquals(8, regions.map { it.hazardConfig.kind }.toSet().size)
        assertEquals(8, regions.map { it.palette.tileDarkHex }.toSet().size)
        assertEquals(8, regions.map { it.decorationTheme }.toSet().size)
        regions.forEach { region ->
            assertTrue(region.killTarget > 0)
            assertTrue(region.bossHpMultiplier > 1f)
            assertTrue(region.enemyWeights.isNotEmpty())
            assertTrue(region.eliteWeights.isNotEmpty())
            assertNotNull(GearCatalog.findById(region.firstClearReward.itemId))
            assertTrue(region.firstClearReward.goldAmount > 0)
        }
    }

    @Test
    fun stageProgressionMatchesCanonicalRegionOrder() {
        assertEquals(RegionCatalog.get(RegionId.KARA_ORMAN).nameEn, StageCatalog.forStage(1).nameEn)
        assertEquals(RegionCatalog.get(RegionId.BUZUL_YAYLASI).nameEn, StageCatalog.forStage(2).nameEn)
        assertEquals(RegionCatalog.get(RegionId.KIZIL_BOZKIR).nameEn, StageCatalog.forStage(3).nameEn)
        assertEquals(RegionCatalog.get(RegionId.ERLIKIN_GOLGESI).nameEn, StageCatalog.forStage(4).nameEn)
        assertEquals(RegionCatalog.get(RegionId.KUL_DAGLARI).nameEn, StageCatalog.forStage(5).nameEn)
        assertEquals(RegionCatalog.get(RegionId.UNUTULMUS_BATAKLIK).nameEn, StageCatalog.forStage(6).nameEn)
        assertEquals(RegionCatalog.get(RegionId.GOKLERIN_TAHTI).nameEn, StageCatalog.forStage(7).nameEn)
        assertEquals(RegionCatalog.get(RegionId.ERLIKIN_TAHTI).nameEn, StageCatalog.forStage(8).nameEn)
        assertEquals(RegionId.BUZUL_YAYLASI, RegionId.KARA_ORMAN.next)
        assertEquals(RegionId.KIZIL_BOZKIR, RegionId.BUZUL_YAYLASI.next)
        assertEquals(RegionId.ERLIKIN_GOLGESI, RegionId.KIZIL_BOZKIR.next)
        assertEquals(RegionId.KUL_DAGLARI, RegionId.ERLIKIN_GOLGESI.next)
        assertEquals(RegionId.UNUTULMUS_BATAKLIK, RegionId.KUL_DAGLARI.next)
        assertEquals(RegionId.GOKLERIN_TAHTI, RegionId.UNUTULMUS_BATAKLIK.next)
        assertEquals(RegionId.ERLIKIN_TAHTI, RegionId.GOKLERIN_TAHTI.next)
        assertEquals(null, RegionId.ERLIKIN_TAHTI.next)
    }

    @Test
    fun lockedRegionsAreBlockedByDefaultAndOnlyRegion1IsUnlocked() {
        val defaults = RegionCatalog.defaultUnlockedIds()
        assertTrue(RegionCatalog.isRegionUnlocked(RegionId.KARA_ORMAN, defaults))
        assertFalse(RegionCatalog.isRegionUnlocked(RegionId.BUZUL_YAYLASI, defaults))
        assertFalse(RegionCatalog.isRegionUnlocked(RegionId.KIZIL_BOZKIR, defaults))
        assertFalse(RegionCatalog.isRegionUnlocked(RegionId.ERLIKIN_GOLGESI, defaults))

        val withRegion2 = defaults + RegionId.BUZUL_YAYLASI.code
        assertTrue(RegionCatalog.isRegionUnlocked(RegionId.BUZUL_YAYLASI, withRegion2))
        assertFalse(RegionCatalog.isRegionUnlocked(RegionId.KIZIL_BOZKIR, withRegion2))
    }

    @Test
    fun oldSaveDefaultsRemainBackwardCompatible() {
        val legacy = SaveRecord(bestTimeSeconds = 120, bestKills = 40, highestLevel = 5, totalRuns = 3)
        assertTrue(legacy.unlockedRegionIds.contains(RegionId.KARA_ORMAN.code))
        assertEquals(1, legacy.unlockedRegionIds.size)
        assertTrue(legacy.completedRegionIds.isEmpty())
        assertTrue(legacy.claimedFirstClearIds.isEmpty())
        assertEquals(0, legacy.gold)
        assertEquals(0, legacy.bestiaryStats.totalKills)
    }

    @Test
    fun bestiaryStatsCountsAllSevenEnemyTypesAccurately() {
        val stats = BestiaryStats(
            karaburaKills = 1,
            alkarisiKills = 2,
            gulyabaniKills = 3,
            rootStalkerKills = 4,
            frostHoundKills = 5,
            steppeRaiderKills = 6,
            shadowWraithKills = 7,
            eliteKills = 2,
        )
        assertEquals(28, stats.totalKills)
        assertEquals(4, stats.countFor(EnemyType.ROOT_STALKER))
        assertEquals(5, stats.countFor(EnemyType.FROST_HOUND))
        assertEquals(6, stats.countFor(EnemyType.STEPPE_RAIDER))
        assertEquals(7, stats.countFor(EnemyType.SHADOW_WRAITH))
        assertEquals(56, (stats + stats).totalKills)
    }

    @Test
    fun localizationStringsExistForAllRegionsEnemiesAndBossTags() {
        for (strings in listOf(GameStrings.TURKISH, GameStrings.ENGLISH)) {
            assertTrue(strings.regionsButton.isNotBlank())
            assertTrue(strings.regionsTitle.isNotBlank())
            assertTrue(strings.bossShieldLabel.isNotBlank())
            assertTrue(strings.bossBurrowedTag.isNotBlank())
            assertTrue(strings.bossInvulnerableTag.isNotBlank())
            assertTrue(strings.bossEchoesFormat.format(2).contains("2"))
            EnemyType.entries.forEach { type ->
                assertTrue(strings.enemyTitle(type).isNotBlank())
                assertTrue(strings.enemyLore(type).isNotBlank())
            }
            RegionCatalog.regions.forEach { region ->
                assertTrue(region.displayName(strings.language).isNotBlank())
                assertTrue(region.displayBossName(strings.language).isNotBlank())
                assertTrue(region.displayUnlockReq(strings.language).isNotBlank())
                assertTrue(region.firstClearReward.displayTitle(strings.language).isNotBlank())
            }
        }
    }

    // --- 2. Region 1: Demir Kurt Preservation ---

    @Test
    fun region1PreservesDemirKurtProfileAndThreePhaseSystem() {
        val (controller, _, _) = newRegionController(RegionId.KARA_ORMAN)
        assertEquals(BossProfile.DEMIR_KURT, controller.profile)
        assertTrue(controller.isDemirKurtEncounter)
        assertEquals(BossPhase.PHASE_1_IRON_HUNTER, controller.phase)
    }

    // --- 3. Region 2: Buzul Cadısı (Frost Witch) ---

    @Test
    fun frostWitchStartsWithBuzulCadisiProfileAndFiresIceVolleyProjectiles() {
        val (controller, _, player) = newRegionController(RegionId.BUZUL_YAYLASI, seed = 10)
        assertEquals(BossProfile.BUZUL_CADISI, controller.profile)
        assertFalse(controller.isDemirKurtEncounter)

        var volleyFired = 0
        controller.callbacks = object : BossCallbacks {
            override fun onIceVolleyFire(x: Float, y: Float, count: Int) {
                volleyFired += count
            }
        }
        val reached = stepControllerUntil(controller, player, maxSeconds = 10f) { volleyFired > 0 }
        assertTrue("Frost Witch must fire an ice projectile volley", reached)
        assertTrue(volleyFired >= 3)
        assertTrue(controller.projectiles.any { it.active })
    }

    @Test
    fun frostWitchFrostBurstSpawnsFrozenGroundZone() {
        val (controller, _, player) = newRegionController(RegionId.BUZUL_YAYLASI, seed = 23)
        var burstCount = 0
        controller.callbacks = object : BossCallbacks {
            override fun onFrostBurstDetonate(x: Float, y: Float, radius: Float) {
                burstCount++
            }
        }
        val reached = stepControllerUntil(controller, player, maxSeconds = 18f) { burstCount > 0 }
        assertTrue("Frost Witch must execute a Frost Burst", reached)
        assertTrue(controller.zones.any { it.active && it.kind == BossZoneKind.FROZEN_PATCH })
    }

    @Test
    fun frostWitchIceShieldAbsorbsDamageBreaksAndStunsBoss() {
        val (controller, boss, player) = newRegionController(RegionId.BUZUL_YAYLASI, seed = 31)
        var shieldActivated = false
        var shieldBroken = false
        controller.callbacks = object : BossCallbacks {
            override fun onIceShieldActivated(x: Float, y: Float, shieldHp: Float) {
                shieldActivated = true
            }
            override fun onIceShieldBroken(x: Float, y: Float) {
                shieldBroken = true
            }
        }

        // Ice Shield activates in Phase 2/3 when boss HP drops to <= 70%
        boss.hp = boss.maxHp * 0.65f
        val activated = stepControllerUntil(controller, player, maxSeconds = 20f) { shieldActivated && controller.isShieldActive }
        assertTrue("Frost Witch must activate her breakable ice shield", activated)

        val hpBefore = controller.shieldHp
        assertTrue(hpBefore > 0f)
        val absorbedOverflow = controller.absorbShieldDamage(boss, hpBefore * 0.4f)
        assertEquals(0f, absorbedOverflow, 0.01f)
        assertTrue(controller.isShieldActive)

        val overflow = controller.absorbShieldDamage(boss, controller.shieldHp + 25f)
        assertEquals(25f, overflow, 0.1f)
        assertFalse(controller.isShieldActive)
        assertTrue(shieldBroken)
        assertTrue(controller.isRecovering)
        assertEquals(BossAttackState.RECOVERY, controller.attack.state)
    }

    @Test
    fun frostWitchTransitionsPhasesExactlyOnce() {
        val (controller, boss, player) = newRegionController(RegionId.BUZUL_YAYLASI)
        val phases = ArrayList<BossPhase>()
        controller.callbacks = object : BossCallbacks {
            override fun onPhaseTransition(phase: BossPhase, x: Float, y: Float) {
                phases.add(phase)
            }
        }
        boss.hp = boss.maxHp * 0.65f
        controller.update(0.016f, player, false)
        controller.update(0.016f, player, false)
        boss.hp = boss.maxHp * 0.30f
        controller.update(0.016f, player, false)
        controller.update(0.016f, player, false)
        assertEquals(listOf(BossPhase.PHASE_2_BLOOD_MOON, BossPhase.PHASE_3_ANCIENT_FURY), phases)
    }

    // --- 4. Region 3: Kızıl Gulyabani (Crimson Ghoul) ---

    @Test
    fun crimsonGhoulBurrowsUndergroundInvulnerableThenSlamsAndRecovers() {
        val (controller, boss, player) = newRegionController(RegionId.KIZIL_BOZKIR, seed = 41)
        assertEquals(BossProfile.KIZIL_GULYABANI, controller.profile)

        var burrowed = false
        var slammed = false
        controller.callbacks = object : BossCallbacks {
            override fun onBurrowStart(x: Float, y: Float) { burrowed = true }
            override fun onBurrowSlam(x: Float, y: Float, radius: Float) { slammed = true }
        }

        val enteredBurrow = stepControllerUntil(controller, player, maxSeconds = 18f) { burrowed && controller.isBurrowed }
        assertTrue("Crimson Ghoul must burrow underground", enteredBurrow)
        assertTrue("Burrowed boss must ignore incoming damage", controller.shouldIgnoreDamage(boss))

        val finishedSlam = stepControllerUntil(controller, player, maxSeconds = 8f) { slammed && !controller.isBurrowed }
        assertTrue("Crimson Ghoul must emerge with a slam", finishedSlam)
        assertFalse("Emerged boss must take damage again", controller.shouldIgnoreDamage(boss))
        assertTrue(controller.isRecovering)
    }

    @Test
    fun crimsonGhoulExecutesHeavyArcCleaveAttack() {
        val (controller, _, player) = newRegionController(RegionId.KIZIL_BOZKIR, playerX = 0f, playerY = -120f, seed = 11)
        var cleaveCount = 0
        controller.callbacks = object : BossCallbacks {
            override fun onCleaveImpact(x: Float, y: Float, dirX: Float, dirY: Float) {
                cleaveCount++
            }
        }
        val reached = stepControllerUntil(controller, player, maxSeconds = 16f) { cleaveCount > 0 }
        assertTrue("Crimson Ghoul must execute Heavy Arc Cleave", reached)
    }

    @Test
    fun crimsonGhoulSummonRequestsRespectMaxMinionCap() {
        val (controller, boss, player) = newRegionController(RegionId.KIZIL_BOZKIR, seed = 55)
        var summonSeen = false
        var capReceived = 0
        var countReceived = 0
        controller.callbacks = object : BossCallbacks {
            override fun onSummonMinions(type: EnemyType, count: Int, maxCap: Int, originX: Float, originY: Float) {
                summonSeen = true
                countReceived = count
                capReceived = maxCap
            }
        }
        // Minion summon unlocks in Phase 2/3 when boss HP drops to <= 70%
        boss.hp = boss.maxHp * 0.65f
        val reached = stepControllerUntil(controller, player, maxSeconds = 22f) { summonSeen }
        assertTrue("Crimson Ghoul must request minion summon", reached)
        assertEquals(KizilGulyabaniConfig.MAX_ACTIVE_MINIONS, capReceived)
        assertTrue(countReceived in 1..KizilGulyabaniConfig.MAX_ACTIVE_MINIONS)
    }

    @Test
    fun crimsonGhoulTransitionsPhasesExactlyOnce() {
        val (controller, boss, player) = newRegionController(RegionId.KIZIL_BOZKIR)
        val phases = ArrayList<BossPhase>()
        controller.callbacks = object : BossCallbacks {
            override fun onPhaseTransition(phase: BossPhase, x: Float, y: Float) {
                phases.add(phase)
            }
        }
        boss.hp = boss.maxHp * 0.68f
        controller.update(0.016f, player, false)
        boss.hp = boss.maxHp * 0.34f
        controller.update(0.016f, player, false)
        boss.hp = boss.maxHp * 0.20f
        controller.update(0.016f, player, false)
        assertEquals(listOf(BossPhase.PHASE_2_BLOOD_MOON, BossPhase.PHASE_3_ANCIENT_FURY), phases)
    }

    // --- 5. Region 4: Erlik Gölgesi (Shadow of Erlik) ---

    @Test
    fun erlikSummonsSpectralEchoesAndBecomesInvulnerableUntilEchoesBreak() {
        val (controller, boss, player) = newRegionController(RegionId.ERLIKIN_GOLGESI, seed = 66)
        assertEquals(BossProfile.ERLIK_GOLGESI, controller.profile)

        var summonedEchoes = false
        var echoBroken = false
        controller.callbacks = object : BossCallbacks {
            override fun onSummonEchoes(type: EnemyType, count: Int, maxCap: Int, originX: Float, originY: Float) {
                summonedEchoes = true
                assertEquals(ErlikGolgesiConfig.MAX_ACTIVE_ECHOES, maxCap)
                controller.syncEchoCount(count)
            }
            override fun onEchoShieldBroken(x: Float, y: Float) {
                echoBroken = true
            }
        }

        // Echo summon & linked invulnerability trigger in Phase 2/3 when HP <= 70%
        boss.hp = boss.maxHp * 0.65f
        val reached = stepControllerUntil(controller, player, maxSeconds = 18f) { summonedEchoes && controller.isInvulnerable }
        assertTrue("Erlik must summon spectral echoes and gain controlled invulnerability", reached)
        assertTrue(controller.shouldIgnoreDamage(boss))

        // Destroying echoes breaks invulnerability and stuns the boss!
        controller.syncEchoCount(1)
        assertTrue("Still invulnerable while 1 echo remains", controller.isInvulnerable)
        controller.syncEchoCount(0)
        assertFalse("Invulnerability must shatter when all echoes fall", controller.isInvulnerable)
        assertFalse(controller.shouldIgnoreDamage(boss))
        assertTrue(echoBroken)
        assertTrue(controller.isRecovering)
    }

    @Test
    fun erlikCastsTelegraphedShadowJudgmentRings() {
        val (controller, _, player) = newRegionController(RegionId.ERLIKIN_GOLGESI, seed = 77)
        var detonated = false
        controller.callbacks = object : BossCallbacks {
            override fun onShadowJudgmentDetonate(x: Float, y: Float, radius: Float) {
                detonated = true
            }
        }
        val reached = stepControllerUntil(controller, player, maxSeconds = 16f) { detonated }
        assertTrue("Erlik must detonate Shadow Judgment rings", reached)
    }

    @Test
    fun erlikTransitionsPhasesExactlyOnce() {
        val (controller, boss, player) = newRegionController(RegionId.ERLIKIN_GOLGESI)
        val phases = ArrayList<BossPhase>()
        controller.callbacks = object : BossCallbacks {
            override fun onPhaseTransition(phase: BossPhase, x: Float, y: Float) {
                phases.add(phase)
            }
        }
        boss.hp = boss.maxHp * 0.69f
        controller.update(0.016f, player, false)
        boss.hp = boss.maxHp * 0.25f
        controller.update(0.016f, player, false)
        controller.update(0.016f, player, false)
        assertEquals(listOf(BossPhase.PHASE_2_BLOOD_MOON, BossPhase.PHASE_3_ANCIENT_FURY), phases)
    }

    // --- 6. Boss Diversity & Death Cleanup ---

    @Test
    fun allFourBossesUseDisjointSignatureAttackSets() {
        fun collectAttacks(regionId: RegionId, seed: Int): Set<BossAttackType> {
            val (c, _, p) = newRegionController(regionId, seed = seed)
            val seen = HashSet<BossAttackType>()
            var t = 0f
            while (t < 24f) {
                c.update(0.032f, p, false)
                if (c.attack.type != BossAttackType.NONE) seen.add(c.attack.type)
                t += 0.032f
            }
            return seen
        }
        val s1 = collectAttacks(RegionId.KARA_ORMAN, 1)
        val s2 = collectAttacks(RegionId.BUZUL_YAYLASI, 2)
        val s3 = collectAttacks(RegionId.KIZIL_BOZKIR, 3)
        val s4 = collectAttacks(RegionId.ERLIKIN_GOLGESI, 4)
        assertTrue(s1.isNotEmpty() && s2.isNotEmpty() && s3.isNotEmpty() && s4.isNotEmpty())
        assertTrue(s1.intersect(s2).isEmpty())
        assertTrue(s2.intersect(s3).isEmpty())
        assertTrue(s3.intersect(s4).isEmpty())
        assertTrue(s1.intersect(s4).isEmpty())
    }

    @Test
    fun bossDeathHaltsAllAttacksClearsStateAndFiresCallbackOnce() {
        val (controller, boss, player) = newRegionController(RegionId.BUZUL_YAYLASI, seed = 10)
        var defeatCount = 0
        controller.callbacks = object : BossCallbacks {
            override fun onBossDefeated(x: Float, y: Float) { defeatCount++ }
        }
        stepControllerUntil(controller, player, maxSeconds = 10f) { controller.projectiles.any { it.active } }
        boss.hp = 0f
        controller.onBossDefeated()
        controller.onBossDefeated()

        assertEquals(1, defeatCount)
        assertFalse(controller.isEncounterActive)
        assertFalse(controller.isShieldActive)
        assertFalse(controller.isBurrowed)
        assertFalse(controller.isInvulnerable)
        assertEquals(BossAttackType.NONE, controller.attack.type)
        assertTrue(controller.projectiles.none { it.active })
        assertTrue(controller.zones.none { it.active })
    }

    // --- 7. Environmental Hazards ---

    @Test
    fun hazardsDealZeroDamageDuringTelegraphAndSingleHitWhenActive() {
        val hazardSystem = HazardSystem(random = Random(9))
        val player = PlayerEntity().apply { reset(); x = 0f; y = 0f }
        for (region in RegionCatalog.regions) {
            hazardSystem.reset()
            player.reset()
            val cfg = region.hazardConfig
            val slot = hazardSystem.spawnDirect(0f, 0f, cfg)
            assertNotNull(slot)
            val startHp = player.hp

            // Step through most of telegraph window -> strictly ZERO damage
            val safeTelegraphTime = cfg.telegraphSec * 0.7f
            var t = 0f
            while (t < safeTelegraphTime) {
                hazardSystem.update(0.016f, cfg, player, stageClearPending = false)
                t += 0.016f
            }
            assertEquals("Zero telegraph damage for ${cfg.kind}", startHp, player.hp, 0.01f)
            assertEquals(HazardState.TELEGRAPH, slot!!.state)

            // Step into active window -> hits ONCE even if player stays inside
            t = 0f
            while (t < cfg.activeSec * 0.85f) {
                player.invulnTimer = 0f
                hazardSystem.update(0.016f, cfg, player, stageClearPending = false)
                t += 0.016f
            }
            assertEquals("Single hit per activation for ${cfg.kind}", startHp - cfg.damage, player.hp, 0.01f)
        }
    }

    @Test
    fun hazardsNeverSpawnDirectlyOnPlayer() {
        val hazardSystem = HazardSystem(random = Random(123))
        val player = PlayerEntity().apply { reset(); x = 100f; y = -60f }
        val cfg = RegionCatalog.get(RegionId.KARA_ORMAN).hazardConfig
        hazardSystem.reset(initialDelaySec = 0.4f)
        var t = 0f
        while (t < 8f) {
            hazardSystem.update(0.032f, cfg, player, stageClearPending = false)
            t += 0.032f
        }
        val spawned = hazardSystem.slots.filter { it.state != HazardState.INACTIVE }
        assertTrue(spawned.isNotEmpty())
        spawned.forEach { h ->
            val d = hypot(h.x - player.x, h.y - player.y)
            assertTrue("Hazard spawned too close: $d", d >= cfg.radius + player.radius)
        }
    }

    @Test
    fun hazardSlowUsesTerrainSlowMultiplierWithoutMutatingBaseMoveSpeed() {
        val hazardSystem = HazardSystem(random = Random(5))
        val player = PlayerEntity().apply { reset(); x = 0f; y = 0f }
        val baseSpeed = player.moveSpeed
        val cfg = RegionCatalog.get(RegionId.BUZUL_YAYLASI).hazardConfig
        hazardSystem.spawnDirect(0f, 0f, cfg)
        var t = 0f
        while (t < cfg.telegraphSec + 0.12f) {
            hazardSystem.update(0.016f, cfg, player, stageClearPending = false)
            t += 0.016f
        }
        assertTrue(player.terrainSlowMultiplier < 1f)
        assertEquals(baseSpeed, player.moveSpeed, 0.01f)

        // Exiting the hazard restores terrainSlowMultiplier to 1f
        player.x = 500f
        hazardSystem.update(0.016f, cfg, player, stageClearPending = false)
        assertEquals(1f, player.terrainSlowMultiplier, 0.01f)
    }

    @Test
    fun hazardSystemStopsAndClearsOnStageClearAndPause() {
        val hazardSystem = HazardSystem(random = Random(12))
        val player = PlayerEntity().apply { reset(); x = 0f; y = 0f }
        val cfg = RegionCatalog.get(RegionId.KIZIL_BOZKIR).hazardConfig
        val slot = hazardSystem.spawnDirect(150f, 0f, cfg)!!
        val initialTimer = slot.timer

        // stageClearPending freezes hazard updates
        hazardSystem.update(0.032f, cfg, player, stageClearPending = true)
        assertEquals(initialTimer, slot.timer, 0.001f)

        // stopAndClear releases all slots
        hazardSystem.stopAndClear()
        assertEquals(0, hazardSystem.activeHazardCount)
    }

    // --- 8. Full GameEngine Integration & Regressions ---

    @Test
    fun startNewRunAcceptsAllFourRegionsAndLoadsCorrectBoss() {
        for (region in RegionCatalog.regions) {
            val engine = GameEngine(soundEngine = RecordingSoundPlayer(), random = Random(99))
            engine.startNewRun(startRegion = region.id)
            assertEquals(region.stageNumber, engine.currentStage)
            assertEquals(region.id, engine.currentRegion.id)
            assertEquals(region.killTarget, engine.stageKillTarget)
            engine.spawnStageBoss()
            assertEquals(region.bossProfile, engine.bossController.profile)
        }
    }

    @Test
    fun pauseFreezesBossAndHazardsCompletely() {
        val engine = GameEngine(soundEngine = RecordingSoundPlayer(), random = Random(19))
        engine.startNewRun(RegionId.BUZUL_YAYLASI)
        engine.spawnStageBoss()
        val cfg = engine.currentRegion.hazardConfig
        val h = engine.hazardSystem.spawnDirect(200f, 0f, cfg)!!
        engine.pause()
        val tBoss = engine.bossController.attack.timer
        val tHaz = h.timer
        repeat(10) { engine.step(0.032f) }
        assertEquals(GamePhase.PAUSED, engine.phase)
        assertEquals(tBoss, engine.bossController.attack.timer, 0.0001f)
        assertEquals(tHaz, h.timer, 0.0001f)
    }

    @Test
    fun weaponsEvolutionsMapChestsAndGearWorkInLaterRegions() {
        val engine = GameEngine(soundEngine = RecordingSoundPlayer(), random = Random(42))
        val equipped = EquippedGear(
            weaponId = "wpn_gok_kilic",
            armorId = "arm_tunc_zirh",
            talismanId = "tal_tas_boncuk",
        )
        engine.setEquippedGear(equipped)
        engine.startNewRun(RegionId.KIZIL_BOZKIR)
        assertTrue(engine.player.maxHp > 100f)
        assertTrue(engine.mapChestSystem.pool.active.isNotEmpty())

        // Verify evolution pipeline still works cleanly in Region 3
        val wm = engine.weaponManager
        wm.unlockWeapon(WeaponId.GOK_KILICI)
        repeat(7) { wm.upgradeWeapon(WeaponId.GOK_KILICI) }
        repeat(5) { wm.passives.upgrade(PassiveItemId.GOK_TASI) }
        val chest = wm.chestPool.obtain()!!
        chest.init(chestId = 999, spawnX = engine.player.x, spawnY = engine.player.y)
        engine.step(0.016f)
        assertEquals(GamePhase.CHEST_REWARD, engine.phase)
        assertTrue(wm.getWeaponSlot(WeaponId.GOK_KILICI)!!.isEvolved)
    }

    @Test
    fun stageClearStopsHazardsAndBossAndTriggersCallbackOnce() {
        val engine = GameEngine(soundEngine = RecordingSoundPlayer(), random = Random(3))
        var stageClears = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onChestReward = {},
            onMapChestLoot = {},
            onStageClear = { stageClears++ },
        )
        engine.startNewRun(RegionId.BUZUL_YAYLASI)
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        engine.hazardSystem.spawnDirect(200f, 150f, engine.currentRegion.hazardConfig)
        assertTrue(engine.hazardSystem.activeHazardCount > 0)

        // Kill boss via Gök Kılıcı damage loop (real combat path)
        val orbitR = engine.weaponManager.getWeaponSlot(WeaponId.GOK_KILICI)!!.currentStats.range
        engine.weaponSystem.baseDamage = boss.hp + 500f
        var t = 0f
        while (t < 6.0f && stageClears == 0) {
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                break
            }
            if (boss.active && boss.hp > 0f) {
                boss.x = engine.player.x + orbitR
                boss.y = engine.player.y
            }
            engine.step(0.032f)
            t += 0.032f
        }
        assertEquals(1, stageClears)
        assertEquals(0, engine.hazardSystem.activeHazardCount)
        assertFalse(engine.isBossActive)
    }

    @Test
    fun weaponsDamageAllFourRegionBossesNormallyWhenNotProtected() {
        for (region in RegionCatalog.regions) {
            val engine = GameEngine(soundEngine = RecordingSoundPlayer(), random = Random(7))
            engine.startNewRun(region.id)
            engine.spawnStageBoss()
            val boss = engine.bossController.activeBoss!!
            val hpBefore = boss.hp
            val orbitR = engine.weaponManager.getWeaponSlot(WeaponId.GOK_KILICI)!!.currentStats.range
            for (i in 0 until 60) {
                boss.x = engine.player.x + orbitR
                boss.y = engine.player.y
                engine.step(0.03f)
                if (boss.hp < hpBefore) break
            }
            assertTrue("Weapon must damage ${region.bossNameEn}", boss.hp < hpBefore)
        }
    }

    @Test
    fun soundEngineBackgroundMusicRemainsDisabled() {
        val sound = com.example.ergenekon.audio.SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        try {
            sound.isMusicEnabled = true
            sound.setMusicContext(inBattle = true)
            assertFalse(sound.isMusicEnabled)
        } finally {
            sound.release()
        }
    }
}
