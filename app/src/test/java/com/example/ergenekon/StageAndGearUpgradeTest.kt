package com.example.ergenekon

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.GearSlot
import com.example.ergenekon.model.StageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StageAndGearUpgradeTest {

    @Test
    fun gearPowerScoreAndUpgradeIndicatorsDetectBetterItemsOnly() {
        val copperDagger = GearCatalog.findById(GearCatalog.STARTER_WEAPON_ID)!!
        val skyIronBlade = GearCatalog.findById("wpn_gok_kilic")!!
        val tengriEdge = GearCatalog.findById("wpn_tengri_mizragi")!!
        val wardStone = GearCatalog.findById("tal_tas_boncuk")!!

        assertTrue(skyIronBlade.powerScore() > copperDagger.powerScore())
        assertTrue(tengriEdge.powerScore() > skyIronBlade.powerScore())
        assertTrue(skyIronBlade.isUpgradeOver(copperDagger))
        assertTrue(wardStone.isUpgradeOver(null))
        assertFalse(copperDagger.isUpgradeOver(copperDagger))
        assertFalse(copperDagger.isUpgradeOver(skyIronBlade))

        val starterLoadout = EquippedGear(
            weaponId = GearCatalog.STARTER_WEAPON_ID,
            armorId = GearCatalog.STARTER_ARMOR_ID,
            talismanId = null,
        )
        assertFalse(starterLoadout.hasAnyUpgrade(GearCatalog.defaultOwnedIds))
        assertFalse(starterLoadout.hasUpgradeForSlot(GearSlot.WEAPON, GearCatalog.defaultOwnedIds))

        val ownedWithUpgrade = GearCatalog.defaultOwnedIds + "wpn_gok_kilic"
        assertTrue(starterLoadout.hasUpgradeForSlot(GearSlot.WEAPON, ownedWithUpgrade))
        assertFalse(starterLoadout.hasUpgradeForSlot(GearSlot.ARMOR, ownedWithUpgrade))
        assertTrue(starterLoadout.hasAnyUpgrade(ownedWithUpgrade))

        val upgradedLoadout = starterLoadout.withItem(skyIronBlade)
        assertFalse(upgradedLoadout.hasUpgradeForSlot(GearSlot.WEAPON, ownedWithUpgrade))
        assertFalse(upgradedLoadout.hasAnyUpgrade(ownedWithUpgrade))
    }

    @Test
    fun applyLiveGearChangeUpdatesStatsWithoutDoubleStacking() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(11))
        val starter = EquippedGear(
            weaponId = GearCatalog.STARTER_WEAPON_ID,
            armorId = GearCatalog.STARTER_ARMOR_ID,
            talismanId = null,
        )
        engine.setEquippedGear(starter)
        engine.startNewRun()

        val initialDmg = engine.weaponSystem.baseDamage
        val initialMaxHp = engine.player.maxHp
        val initialHp = engine.player.hp
        val initialSpd = engine.player.moveSpeed
        val initialCd = engine.weaponSystem.cooldown
        val initialPull = engine.player.pickupRadius

        val upgraded = EquippedGear(
            weaponId = "wpn_gok_kilic",
            armorId = "arm_tunc_zirh",
            talismanId = "tal_tas_boncuk",
        )
        engine.applyLiveGearChange(upgraded)

        val expectedDmgDelta = 9f - 4f
        val expectedHpDelta = 32f - 15f
        assertEquals(initialDmg + expectedDmgDelta, engine.weaponSystem.baseDamage, 0.01f)
        assertEquals(initialMaxHp + expectedHpDelta, engine.player.maxHp, 0.01f)
        assertEquals(initialHp + expectedHpDelta, engine.player.hp, 0.01f)
        assertEquals(initialSpd + 6f, engine.player.moveSpeed, 0.01f)
        assertEquals(initialCd * 0.94f, engine.weaponSystem.cooldown, 0.01f)
        assertEquals(initialPull + 18f, engine.player.pickupRadius, 0.01f)

        // Applying the exact same loadout again must not double-stack any bonus
        val dmgAfterFirst = engine.weaponSystem.baseDamage
        val hpAfterFirst = engine.player.maxHp
        val cdAfterFirst = engine.weaponSystem.cooldown
        engine.applyLiveGearChange(upgraded)
        assertEquals(dmgAfterFirst, engine.weaponSystem.baseDamage, 0.001f)
        assertEquals(hpAfterFirst, engine.player.maxHp, 0.001f)
        assertEquals(cdAfterFirst, engine.weaponSystem.cooldown, 0.001f)
    }

    @Test
    fun reachingKillQuotaSpawnsBossAndDefeatingBossTriggersStageClearAndNextMap() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(42))
        var clearedStage = -1
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { stage -> clearedStage = stage },
        )
        engine.startNewRun()
        engine.weaponManager.unlockWeapon(WeaponId.GOK_KILICI)
        engine.experienceSystem.level = 5
        engine.weaponSystem.baseDamage = 500f
        engine.weaponSystem.cooldown = 0.08f
        engine.player.invulnTimer = 5f

        assertEquals(1, engine.currentStage)
        assertFalse(engine.bossSpawned)

        // Place enough low-HP enemies right beside Alp so sword slash meets stage 1 quota
        val quota = engine.stageKillTarget
        repeat(quota) { idx ->
            val enemy = engine.enemyPool.obtain()!!
            enemy.init(
                nextId = 900 + idx,
                enemyType = EnemyType.KARABURA,
                spawnX = engine.player.x + 28f,
                spawnY = engine.player.y,
                difficultyScale = 1f,
                elite = false,
            )
            enemy.hp = 1f
            enemy.speed = 0f
        }
        // Step enough frames for the automatic sabre cooldown (0.25s initial) to trigger
        repeat(18) {
            if (engine.bossPromptPending || engine.bossSpawned) return@repeat
            engine.step(0.02f)
        }

        assertTrue("Reaching kill quota should prompt before spawning the stage boss", engine.bossPromptPending)
        assertFalse("Boss must not spawn until player confirms", engine.bossSpawned)
        assertEquals(0, sound.bossHorns)

        engine.acceptBossPrompt()

        assertTrue("Confirming boss prompt should spawn the stage boss", engine.bossSpawned)
        assertTrue("Boss should be active after spawning", engine.isBossActive)
        assertEquals(1, sound.bossHorns)
        assertEquals(0, engine.weaponManager.chestPool.activeCount)

        // Defeat the boss with the next sabre slash (dismissing any level-up triggered by the wave XP)
        val boss = engine.enemyPool.active.first { it.isBoss }
        boss.x = engine.player.x + 28f
        boss.y = engine.player.y
        boss.hp = 1f
        boss.speed = 0f
        repeat(30) {
            if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
            if (engine.phase == GamePhase.LEVEL_UP && engine.pendingChoices.isNotEmpty()) {
                engine.selectUpgrade(engine.pendingChoices.first())
                return@repeat
            }
            if (engine.phase == GamePhase.BLESSING_SELECT && engine.pendingBlessingChoices.isNotEmpty()) {
                engine.selectBlessing(engine.pendingBlessingChoices.first())
                return@repeat
            }
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                return@repeat
            }
            boss.x = engine.player.x + 28f
            boss.y = engine.player.y
            engine.step(0.02f)
        }
        // Keep advancing after any queued level-ups until boss dies
        repeat(30) {
            if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
            if (engine.phase == GamePhase.LEVEL_UP && engine.pendingChoices.isNotEmpty()) {
                engine.selectUpgrade(engine.pendingChoices.first())
            } else if (engine.phase == GamePhase.BLESSING_SELECT && engine.pendingBlessingChoices.isNotEmpty()) {
                engine.selectBlessing(engine.pendingBlessingChoices.first())
            } else if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
            } else {
                boss.x = engine.player.x + 28f
                boss.y = engine.player.y
                engine.step(0.02f)
            }
        }

        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, clearedStage)
        assertEquals(1, sound.stageClears)
        assertFalse(engine.isBossActive)
        assertEquals("Defeating a boss must not drop an elite evolution chest", 0, engine.weaponManager.chestPool.activeCount)

        // Advance to stage 2 while preserving Alp's progression
        val levelBeforeAdvance = engine.experienceSystem.level
        engine.player.hp = 20f
        val expectedMinHpAfterHeal = (20f + engine.player.maxHp * GameConfig.STAGE_CLEAR_HEAL_RATIO)
            .coerceAtMost(engine.player.maxHp)
        engine.advanceToNextStage()

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(2, engine.currentStage)
        assertEquals(0, engine.stageKills)
        assertFalse(engine.bossSpawned)
        assertTrue(levelBeforeAdvance >= 5)
        assertEquals(levelBeforeAdvance, engine.experienceSystem.level)
        assertTrue((engine.weaponManager.getWeaponSlot(WeaponId.GOK_KILICI)?.level ?: 0) >= 1)
        assertEquals(expectedMinHpAfterHeal, engine.player.hp, 0.01f)
    }

    @Test
    fun bossKilledByLegendaryWeaponAlsoTriggersStageClear() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(77))
        var clearedStage = -1
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { stage -> clearedStage = stage },
        )
        engine.startNewRun()
        engine.weaponManager.unlockWeapon(WeaponId.GOK_KILICI)
        engine.weaponSystem.range = 1f // Prevent sabre from reaching boss at 65f
        engine.player.invulnTimer = 5f
        engine.spawnStageBoss()

        val boss = engine.enemyPool.active.first { it.isBoss }
        boss.hp = 1f
        boss.speed = 0f

        // Advance until orbiting Gök Kılıcı blade hits the boss
        repeat(120) {
            if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                return@repeat
            }
            boss.x = engine.player.x + 65f
            boss.y = engine.player.y
            engine.step(0.02f)
        }

        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, clearedStage)
        assertEquals(1, sound.stageClears)
        assertEquals(0, engine.weaponManager.chestPool.activeCount)
    }

    @Test
    fun stageCatalogProvidesDistinctThemesAndScalingTargets() {
        val s1 = StageCatalog.forStage(1)
        val s2 = StageCatalog.forStage(2)
        val s3 = StageCatalog.forStage(3)
        val s4 = StageCatalog.forStage(4)
        val s5 = StageCatalog.forStage(5)

        assertNotEquals(s1.nameTr, s2.nameTr)
        assertNotEquals(s2.nameTr, s3.nameTr)
        assertNotEquals(s3.nameTr, s4.nameTr)
        assertNotEquals(s1.tileDarkHex, s2.tileDarkHex)
        assertNotEquals(s2.tileDarkHex, s3.tileDarkHex)
        assertNotEquals(s3.tileDarkHex, s4.tileDarkHex)

        assertTrue(s2.killTarget > s1.killTarget)
        assertTrue(s3.killTarget > s2.killTarget)
        assertTrue(s4.killTarget > s3.killTarget)
        assertTrue(s5.killTarget > s4.killTarget)
        assertEquals(5, s5.stageNumber)
    }

    @Test
    fun levelUpChoicesAlwaysMarkExactlyOneRecommendedAndFlagExistingUpgrades() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(314))
        engine.startNewRun()

        // Core-only mode (no WeaponManager)
        repeat(8) {
            val coreChoices = engine.experienceSystem.rollUpgradeChoices(engine.player, engine.weaponSystem, null)
            assertEquals(3, coreChoices.size)
            assertEquals(
                "Exactly one core upgrade must be marked recommended",
                1,
                coreChoices.count { it.isRecommended },
            )
            assertTrue(coreChoices.all { it.isExistingUpgrade && it.rankLabel.contains("→") })
        }

        // Full weapon/passive mode across several levels
        engine.weaponManager.unlockWeapon(com.example.ergenekon.engine.weapons.WeaponId.ATES_OKU)
        repeat(10) { step ->
            engine.experienceSystem.level = 2 + step
            val choices = engine.experienceSystem.rollUpgradeChoices(
                engine.player,
                engine.weaponSystem,
                engine.weaponManager,
            )
            assertEquals(3, choices.size)
            assertEquals(
                "Exactly one choice must be marked recommended on every level-up",
                1,
                choices.count { it.isRecommended },
            )
            for (opt in choices) {
                when (opt.type) {
                    com.example.ergenekon.model.UpgradeType.WEAPON_UNLOCK -> {
                        assertTrue(opt.isNew)
                        assertFalse(opt.isExistingUpgrade)
                    }
                    com.example.ergenekon.model.UpgradeType.WEAPON_UPGRADE -> {
                        assertFalse(opt.isNew)
                        assertTrue(opt.isExistingUpgrade)
                        assertTrue(opt.rankLabel.contains("→"))
                    }
                    com.example.ergenekon.model.UpgradeType.PASSIVE_UPGRADE -> {
                        assertEquals(!opt.isNew, opt.isExistingUpgrade)
                    }
                    else -> {
                        assertTrue(opt.isExistingUpgrade)
                    }
                }
            }
        }
    }

    @Test
    fun levelUpRecommendsHealthWhenPlayerHpIsLow() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(123))
        engine.startNewRun()
        engine.experienceSystem.level = 4
        engine.player.hp = engine.player.maxHp * 0.25f

        var sawHpRecommended = false
        repeat(40) {
            val choices = engine.experienceSystem.rollUpgradeChoices(engine.player, engine.weaponSystem, null)
            val hpOpt = choices.firstOrNull { it.type == com.example.ergenekon.model.UpgradeType.MAX_HEALTH }
            if (hpOpt != null) {
                assertTrue("MAX_HEALTH must be recommended when HP is below 45%", hpOpt.isRecommended)
                sawHpRecommended = true
                return@repeat
            }
        }
        assertTrue("Expected MAX_HEALTH to appear during test rolls", sawHpRecommended)
    }

    @Test
    fun soundEngineKeepsBackgroundMusicDisabled() {
        val engine = com.example.ergenekon.audio.SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        assertFalse("Background music must stay disabled", engine.isMusicEnabled)
        engine.isMusicEnabled = true
        assertFalse("Background music must remain disabled even when toggled", engine.isMusicEnabled)
        engine.release()
    }
}
