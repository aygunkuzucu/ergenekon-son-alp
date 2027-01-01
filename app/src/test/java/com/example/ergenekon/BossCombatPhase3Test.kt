package com.example.ergenekon

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.boss.BossAttackState
import com.example.ergenekon.engine.boss.BossAttackType
import com.example.ergenekon.engine.boss.BossCallbacks
import com.example.ergenekon.engine.boss.BossController
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.DemirKurtConfig
import com.example.ergenekon.engine.weapons.PassiveItemId
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.StageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Deterministic Phase 3 test suite verifying DEMİR KURT (Stage 1 Boss: IRON WOLF)
 * and the reusable BossController architecture.
 */
class BossCombatPhase3Test {

    private fun newStage1Engine(seed: Int = 42): Pair<GameEngine, RecordingSoundPlayer> {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(soundEngine = sound, random = Random(seed))
        engine.startNewRun()
        return engine to sound
    }

    private fun newDirectController(
        spawnX: Float = 0f,
        spawnY: Float = -200f,
        playerX: Float = 0f,
        playerY: Float = 0f,
    ): Triple<BossController, EnemyEntity, PlayerEntity> {
        val controller = BossController(random = Random(7))
        val stage1 = StageCatalog.forStage(1)
        val boss = EnemyEntity().apply {
            active = true
            initAsBoss(nextId = 9001, stageDef = stage1, spawnX = spawnX, spawnY = spawnY)
        }
        val player = PlayerEntity().apply {
            reset()
            x = playerX
            y = playerY
        }
        assertTrue(controller.startEncounter(boss, stage1))
        return Triple(controller, boss, player)
    }

    private fun stepUntil(
        controller: BossController,
        boss: EnemyEntity,
        player: PlayerEntity,
        maxSeconds: Float = 15f,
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

    @Test
    fun singleBossPerStageGuardPreventsDuplicateSpawn() {
        val (engine, sound) = newStage1Engine()
        engine.spawnStageBoss()
        val firstBoss = engine.bossController.activeBoss
        assertNotNull(firstBoss)
        assertEquals(1, engine.enemyPool.active.count { it.isBoss })
        assertEquals(1, sound.bossHorns)

        // Calling spawnStageBoss again must be a strict no-op
        engine.spawnStageBoss()
        assertEquals(1, engine.enemyPool.active.count { it.isBoss })
        assertEquals(firstBoss, engine.bossController.activeBoss)
        assertEquals(1, sound.bossHorns)
    }

    @Test
    fun demirKurtStartsInPhaseOneIronHunter() {
        val (engine, _) = newStage1Engine()
        engine.spawnStageBoss()
        assertTrue(engine.isDemirKurtBoss)
        assertEquals(BossPhase.PHASE_1_IRON_HUNTER, engine.bossController.phase)
        assertEquals(1, engine.bossPhaseNumber)
        assertEquals(BossAttackState.IDLE, engine.bossController.attack.state)
    }

    @Test
    fun phaseTwoTriggersExactlyOnceAtSeventyPercentHp() {
        val (controller, boss, player) = newDirectController()
        val transitions = ArrayList<BossPhase>()
        controller.callbacks = object : BossCallbacks {
            override fun onPhaseTransition(phase: BossPhase, x: Float, y: Float) {
                transitions.add(phase)
            }
        }

        // Just above threshold -> still Phase 1
        boss.hp = boss.maxHp * 0.72f
        controller.update(0.016f, player, false)
        assertEquals(BossPhase.PHASE_1_IRON_HUNTER, controller.phase)
        assertTrue(transitions.isEmpty())

        // Cross 70% threshold -> Phase 2 once
        boss.hp = boss.maxHp * 0.69f
        controller.update(0.016f, player, false)
        assertEquals(BossPhase.PHASE_2_BLOOD_MOON, controller.phase)
        assertEquals(listOf(BossPhase.PHASE_2_BLOOD_MOON), transitions)

        // Further updates inside Phase 2 must NOT re-trigger
        controller.update(0.016f, player, false)
        boss.hp = boss.maxHp * 0.50f
        controller.update(0.016f, player, false)
        assertEquals(1, transitions.size)
    }

    @Test
    fun phaseThreeTriggersExactlyOnceAtThirtyFivePercentHp() {
        val (controller, boss, player) = newDirectController()
        val transitions = ArrayList<BossPhase>()
        controller.callbacks = object : BossCallbacks {
            override fun onPhaseTransition(phase: BossPhase, x: Float, y: Float) {
                transitions.add(phase)
            }
        }

        boss.hp = boss.maxHp * 0.60f
        controller.update(0.016f, player, false)
        assertEquals(BossPhase.PHASE_2_BLOOD_MOON, controller.phase)

        boss.hp = boss.maxHp * 0.34f
        controller.update(0.016f, player, false)
        assertEquals(BossPhase.PHASE_3_ANCIENT_FURY, controller.phase)
        assertEquals(
            listOf(BossPhase.PHASE_2_BLOOD_MOON, BossPhase.PHASE_3_ANCIENT_FURY),
            transitions,
        )

        // Repeated ticks below 35% must never re-fire Phase 3
        boss.hp = boss.maxHp * 0.15f
        controller.update(0.016f, player, false)
        controller.update(0.016f, player, false)
        assertEquals(2, transitions.size)
    }

    @Test
    fun chargeTelegraphDealsZeroDamageToPlayer() {
        val (controller, boss, player) = newDirectController(spawnX = 0f, spawnY = 0f, playerX = 10f, playerY = 0f)
        val initialHp = player.hp

        assertTrue(stepUntil(controller, boss, player) {
            controller.attack.type == BossAttackType.CHARGE && controller.attack.state == BossAttackState.TELEGRAPH
        })

        // Advance through almost the entire telegraph right beside player
        var t = 0f
        while (t < DemirKurtConfig.CHARGE_CONFIG.telegraphDuration * 0.85f) {
            controller.update(0.016f, player, false)
            assertEquals(initialHp, player.hp, 0.001f)
            t += 0.016f
        }
        assertEquals(BossAttackState.TELEGRAPH, controller.attack.state)
    }

    @Test
    fun chargeActiveHitsValidTargetOnceAndSkipsRawContactDamage() {
        val (controller, boss, player) = newDirectController(spawnX = 0f, spawnY = 0f, playerX = 160f, playerY = 0f)
        var hits = 0
        controller.callbacks = object : BossCallbacks {
            override fun onBossHitPlayer(damage: Float, hitX: Float, hitY: Float) {
                hits++
            }
        }
        val initialHp = player.hp

        assertTrue(stepUntil(controller, boss, player) {
            controller.attack.type == BossAttackType.CHARGE && controller.attack.state == BossAttackState.ACTIVE
        })
        assertTrue(boss.bossSkipContactDamage)

        // Finish active charge
        assertTrue(stepUntil(controller, boss, player, maxSeconds = 2f) {
            controller.attack.state == BossAttackState.RECOVERY
        })
        assertEquals(1, hits)
        assertEquals(initialHp - DemirKurtConfig.CHARGE_CONFIG.damage, player.hp, 0.01f)
        assertFalse(boss.bossSkipContactDamage)
    }

    @Test
    fun chargeDirectionLocksAfterEarlyTelegraphWindow() {
        val (controller, boss, player) = newDirectController(spawnX = 0f, spawnY = 0f, playerX = 250f, playerY = 0f)

        assertTrue(stepUntil(controller, boss, player) {
            controller.attack.type == BossAttackType.CHARGE && controller.attack.state == BossAttackState.TELEGRAPH
        })
        // Advance past lock ratio (0.82f)
        val lockTime = DemirKurtConfig.CHARGE_CONFIG.telegraphDuration * 0.86f
        var t = 0f
        while (t < lockTime) {
            controller.update(0.016f, player, false)
            t += 0.016f
        }
        assertTrue(controller.attack.directionLocked)
        val lockedDx = controller.attack.dirX
        val lockedDy = controller.attack.dirY

        // Player dodges hard perpendicular to the boss
        player.x = boss.x
        player.y = boss.y + 300f
        controller.update(0.016f, player, false)
        assertEquals(lockedDx, controller.attack.dirX, 0.001f)
        assertEquals(lockedDy, controller.attack.dirY, 0.001f)
    }

    @Test
    fun shockwaveTelegraphsAndDetonatesInPhaseTwoWithFairTiming() {
        val (controller, boss, player) = newDirectController(spawnX = 0f, spawnY = 0f, playerX = 95f, playerY = 0f)
        var telegraphed = 0
        var detonated = 0
        var hitCount = 0
        controller.callbacks = object : BossCallbacks {
            override fun onShockwaveTelegraph(x: Float, y: Float, radius: Float) { telegraphed++ }
            override fun onShockwaveDetonate(x: Float, y: Float, radius: Float) { detonated++ }
            override fun onBossHitPlayer(damage: Float, hitX: Float, hitY: Float) { hitCount++ }
        }
        boss.hp = boss.maxHp * 0.65f
        val startHp = player.hp

        assertTrue(stepUntil(controller, boss, player, maxSeconds = 6f) {
            controller.attack.type == BossAttackType.SHOCKWAVE && controller.attack.state == BossAttackState.TELEGRAPH
        })
        assertEquals(1, telegraphed)
        assertEquals(0, detonated)
        assertEquals(startHp, player.hp, 0.001f)

        assertTrue(stepUntil(controller, boss, player, maxSeconds = 2f) {
            controller.attack.type == BossAttackType.SHOCKWAVE && controller.attack.state == BossAttackState.ACTIVE
        })
        assertEquals(1, detonated)

        assertTrue(stepUntil(controller, boss, player, maxSeconds = 2f) {
            controller.attack.state == BossAttackState.RECOVERY
        })
        assertEquals(1, hitCount)
        assertEquals(startHp - DemirKurtConfig.SHOCKWAVE_CONFIG.damage, player.hp, 0.01f)
    }

    @Test
    fun pounceLandingMarkerMatchesActualImpactRadius() {
        val (controller, boss, player) = newDirectController(spawnX = 0f, spawnY = 0f, playerX = 340f, playerY = 0f)
        var landX = 0f
        var landY = 0f
        var landRadius = 0f
        var hitCount = 0
        controller.callbacks = object : BossCallbacks {
            override fun onPounceLand(x: Float, y: Float, radius: Float) {
                landX = x
                landY = y
                landRadius = radius
            }
            override fun onBossHitPlayer(damage: Float, hitX: Float, hitY: Float) { hitCount++ }
        }
        boss.hp = boss.maxHp * 0.30f

        assertTrue(stepUntil(controller, boss, player, maxSeconds = 6f) {
            controller.attack.type == BossAttackType.POUNCE && controller.attack.state == BossAttackState.TELEGRAPH
        })
        val markedX = controller.attack.targetX
        val markedY = controller.attack.targetY
        val markedR = controller.attack.maxRadius
        assertEquals(DemirKurtConfig.POUNCE_CONFIG.radius, markedR, 0.001f)

        // Move player just OUTSIDE the exact warning radius (beyond player radius tolerance)
        player.x = markedX + markedR + player.radius + 16f
        player.y = markedY
        assertTrue(stepUntil(controller, boss, player, maxSeconds = 3f) {
            controller.attack.state == BossAttackState.RECOVERY
        })
        assertEquals(markedX, landX, 0.01f)
        assertEquals(markedY, landY, 0.01f)
        assertEquals(markedR, landRadius, 0.01f)
        assertEquals(0, hitCount)
    }

    @Test
    fun recoveryWindowPreventsImmediateRepeatAttack() {
        val (controller, boss, player) = newDirectController(spawnX = 0f, spawnY = 0f, playerX = 220f, playerY = 0f)

        assertTrue(stepUntil(controller, boss, player, maxSeconds = 6f) {
            controller.attack.state == BossAttackState.RECOVERY
        })
        val recoveryDuration = controller.attack.duration
        assertTrue(recoveryDuration >= 0.85f)

        // Mid-recovery must stay in RECOVERY and never start another attack
        var t = 0f
        while (t < recoveryDuration * 0.45f) {
            controller.update(0.016f, player, false)
            t += 0.016f
        }
        assertEquals(BossAttackState.RECOVERY, controller.attack.state)
        assertTrue(controller.isRecovering)

        // After recovery finishes (stepped in normal frames), global delay prevents instant re-attack
        while (t < recoveryDuration + 0.05f) {
            controller.update(0.016f, player, false)
            t += 0.016f
        }
        assertEquals(BossAttackState.IDLE, controller.attack.state)
        assertTrue(controller.globalAttackDelay > 0.3f)
    }

    @Test
    fun pounceParabolicArcRaisesJumpHeightAndResetsOnLanding() {
        val (controller, boss, player) = newDirectController(spawnX = 0f, spawnY = 0f, playerX = 340f, playerY = 0f)
        boss.hp = boss.maxHp * 0.30f

        assertTrue(stepUntil(controller, boss, player, maxSeconds = 6f) {
            controller.attack.type == BossAttackType.POUNCE && controller.attack.state == BossAttackState.ACTIVE
        })
        assertTrue(boss.bossSkipContactDamage)

        // Mid-air frames reach peak height
        var airTime = 0f
        while (airTime < DemirKurtConfig.POUNCE_CONFIG.activeDuration * 0.5f) {
            controller.update(0.016f, player, false)
            airTime += 0.016f
        }
        assertTrue(controller.attack.jumpHeight > 90f)

        // Upon landing height resets to zero and contact damage flag clears
        assertTrue(stepUntil(controller, boss, player, maxSeconds = 2f) {
            controller.attack.state == BossAttackState.RECOVERY
        })
        assertEquals(0f, controller.attack.jumpHeight, 0.001f)
        assertFalse(boss.bossSkipContactDamage)
    }

    @Test
    fun bossAttacksStopImmediatelyOnDeathAndFireDefeatOnce() {
        val (controller, boss, player) = newDirectController(spawnX = 0f, spawnY = 0f, playerX = 180f, playerY = 0f)
        var defeats = 0
        controller.callbacks = object : BossCallbacks {
            override fun onBossDefeated(x: Float, y: Float) { defeats++ }
        }

        assertTrue(stepUntil(controller, boss, player, maxSeconds = 6f) {
            controller.attack.state == BossAttackState.TELEGRAPH
        })
        boss.hp = 0f
        controller.update(0.016f, player, false)
        controller.update(0.016f, player, false)
        controller.onBossDefeated()

        assertEquals(1, defeats)
        assertFalse(controller.isEncounterActive)
        assertEquals(BossAttackState.IDLE, controller.attack.state)
        assertEquals(BossAttackType.NONE, controller.attack.type)
        assertNull(controller.activeBoss)
    }

    @Test
    fun noBossDamageOccursAfterStageClear() {
        val (controller, boss, player) = newDirectController(spawnX = 0f, spawnY = 0f, playerX = 30f, playerY = 0f)
        val initialHp = player.hp
        assertTrue(stepUntil(controller, boss, player, maxSeconds = 6f) {
            controller.attack.state == BossAttackState.ACTIVE
        })

        // Trigger stageClearPending -> immediately halts encounter & deals zero damage
        controller.update(0.016f, player, stageClearPending = true)
        controller.update(0.20f, player, stageClearPending = true)
        assertEquals(initialHp, player.hp, 0.001f)
        assertFalse(controller.isEncounterActive)
    }

    @Test
    fun stageClearTriggersExactlyOnceWhenDemirKurtFalls() {
        val (engine, sound) = newStage1Engine()
        var clearCount = 0
        engine.setCallbacks(onGameOver = { _, _, _ -> }, onLevelUp = {}, onStageClear = { clearCount++ })

        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        boss.hp = 1f
        boss.x = engine.player.x + 58f
        boss.y = engine.player.y

        for (i in 0 until 45) {
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
            }
            if (engine.phase == GamePhase.STAGE_CLEAR) break
            engine.step(0.03f)
        }
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, clearCount)
        assertEquals(1, sound.bossDefeats)
        assertEquals(1, sound.stageClears)

        // Further ticks in STAGE_CLEAR must not re-fire
        engine.step(0.03f)
        engine.step(0.03f)
        assertEquals(1, clearCount)
    }

    @Test
    fun sabreDamagesDemirKurtAndTriggersPhaseTwo() {
        val (engine, sound) = newStage1Engine()
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        boss.hp = boss.maxHp * 0.71f
        boss.x = engine.player.x + 62f
        boss.y = engine.player.y

        val hpBefore = boss.hp
        for (i in 0 until 35) {
            engine.step(0.03f)
            if (engine.phase == GamePhase.LEVEL_UP) engine.selectUpgrade(engine.pendingChoices.first())
            if (engine.phase == GamePhase.BLESSING_SELECT) engine.selectBlessing(engine.pendingBlessingChoices.first())
            if (boss.hp < hpBefore * 0.99f && engine.bossController.phase == BossPhase.PHASE_2_BLOOD_MOON) break
        }
        assertTrue(boss.hp < hpBefore)
        assertEquals(BossPhase.PHASE_2_BLOOD_MOON, engine.bossController.phase)
        assertEquals(1, sound.bossPhaseShifts)
    }

    @Test
    fun legendaryWeaponDamagesDemirKurt() {
        val (engine, _) = newStage1Engine()
        engine.weaponManager.unlockWeapon(WeaponId.GOK_KILICI)
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        val startHp = boss.hp
        val orbitR = engine.weaponManager.getWeaponSlot(WeaponId.GOK_KILICI)!!.currentStats.range

        for (i in 0 until 60) {
            boss.x = engine.player.x + orbitR
            boss.y = engine.player.y
            engine.step(0.03f)
            if (boss.hp < startHp) break
        }
        assertTrue("Expected Gök Kılıcı to damage Demir Kurt", boss.hp < startHp)
    }

    @Test
    fun weaponEvolutionStillWorksDuringBossEncounter() {
        val (engine, _) = newStage1Engine()
        val wm = engine.weaponManager
        wm.unlockWeapon(WeaponId.GOK_KILICI)
        repeat(7) { wm.upgradeWeapon(WeaponId.GOK_KILICI) }
        repeat(5) { wm.passives.upgrade(PassiveItemId.GOK_TASI) }
        engine.spawnStageBoss()

        val chest = wm.chestPool.obtain()!!
        chest.init(chestId = 777, spawnX = engine.player.x, spawnY = engine.player.y)
        engine.step(0.016f)

        assertEquals(GamePhase.CHEST_REWARD, engine.phase)
        assertTrue(wm.getWeaponSlot(WeaponId.GOK_KILICI)!!.isEvolved)
    }

    @Test
    fun pauseFreezesBossTimersAndResumeProducesNoDtSpike() {
        val (engine, _) = newStage1Engine()
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!

        // Advance into charge telegraph
        for (i in 0 until 150) {
            engine.step(0.016f)
            if (engine.bossController.attack.state == BossAttackState.TELEGRAPH) break
        }
        assertEquals(BossAttackState.TELEGRAPH, engine.bossController.attack.state)
        val timerBeforePause = engine.bossController.attack.timer
        val bossXBeforePause = boss.x

        engine.pause()
        // Huge elapsed time while paused must not advance boss
        engine.step(5.0f)
        engine.step(5.0f)
        assertEquals(timerBeforePause, engine.bossController.attack.timer, 0.0001f)
        assertEquals(bossXBeforePause, boss.x, 0.0001f)

        // Resume with a clamped large frame dt -> must NOT skip straight past attack
        engine.resume()
        engine.step(10.0f)
        val delta = engine.bossController.attack.timer - timerBeforePause
        assertTrue("Expected clamped dt advance, got $delta", delta <= GameConfig.MAX_DELTA_SECONDS + 0.001f)
    }

    @Test
    fun restartClearsAllBossStateAndPhases() {
        val (engine, _) = newStage1Engine()
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        boss.hp = boss.maxHp * 0.20f
        engine.step(0.016f)
        assertEquals(BossPhase.PHASE_3_ANCIENT_FURY, engine.bossController.phase)

        engine.startNewRun()
        assertFalse(engine.bossSpawned)
        assertFalse(engine.isBossActive)
        assertEquals(0f, engine.activeBossHp, 0.001f)
        assertEquals(BossPhase.PHASE_1_IRON_HUNTER, engine.bossController.phase)
        assertEquals(BossAttackState.IDLE, engine.bossController.attack.state)
        assertNull(engine.bossController.activeBoss)
    }

    @Test
    fun controlledSlowResistanceAppliesToDemirKurt() {
        val stage1 = StageCatalog.forStage(1)
        val normal = EnemyEntity().apply {
            active = true
            init(1, stage1.bossType, 0f, 0f, 1f)
            applySlow(0.50f, 2f)
        }
        val boss = EnemyEntity().apply {
            active = true
            initAsBoss(2, stage1, 0f, 0f)
            applySlow(0.50f, 2f)
        }
        // Normal takes full 50% slow (mult = 0.50); boss takes 50% of 50% = 25% slow (mult = 0.75)
        assertEquals(0.50f, normal.slowMultiplier, 0.001f)
        assertEquals(0.75f, boss.slowMultiplier, 0.001f)
    }

    @Test
    fun chargeClampsCleanlyAtArenaWallAndEntersRecovery() {
        val wallEdge = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 60f
        val (controller, boss, player) = newDirectController(
            spawnX = wallEdge - 40f,
            spawnY = 0f,
            playerX = wallEdge + 20f,
            playerY = 0f,
        )
        var wallImpacts = 0
        controller.callbacks = object : BossCallbacks {
            override fun onChargeImpact(x: Float, y: Float) { wallImpacts++ }
        }

        assertTrue(stepUntil(controller, boss, player, maxSeconds = 6f) {
            controller.attack.type == BossAttackType.CHARGE && controller.attack.state == BossAttackState.ACTIVE
        })
        assertTrue(stepUntil(controller, boss, player, maxSeconds = 2f) {
            controller.attack.state == BossAttackState.RECOVERY
        })
        val maxAllowedX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - boss.radius
        assertTrue(abs(boss.x) <= maxAllowedX + 0.01f)
        assertTrue(wallImpacts >= 1)
    }

    @Test
    fun bossControllerHandlesZeroNegativeAndNonFiniteDtSafely() {
        val (controller, boss, player) = newDirectController()
        val x0 = boss.x
        val y0 = boss.y
        controller.update(0f, player, false)
        controller.update(-1f, player, false)
        controller.update(Float.NaN, player, false)
        controller.update(Float.POSITIVE_INFINITY, player, false)
        assertEquals(x0, boss.x, 0.0001f)
        assertEquals(y0, boss.y, 0.0001f)
        assertTrue(hypot(boss.x, boss.y).isFinite())
    }
}
