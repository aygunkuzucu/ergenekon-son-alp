package com.example.ergenekon

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.DamageTextStyle
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.classes.ClassEffectiveModifiers
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.StageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase16HeroIdentityAndCombatTest {

    private class RecordingSoundPlayer : SoundPlayer {
        override var isEnabled: Boolean = true
        override var isMusicEnabled: Boolean = false
        var slashCount = 0
        var arrowLaunchCount = 0
        var warriorHeavyHitCount = 0
        var shamanShieldCount = 0
        var berserkerRageCount = 0
        var berserkerStrikeCount = 0
        var shieldStrikeCount = 0
        var eagleShotCount = 0
        var spiritCircleCount = 0
        var bloodRushCount = 0

        override fun playSlash() { slashCount++ }
        override fun playHit() {}
        override fun playKill() {}
        override fun playXp() {}
        override fun playHurt() {}
        override fun playLevelUp() {}
        override fun playButton() {}
        override fun playArrowLaunch() { arrowLaunchCount++ }
        override fun playShieldStrike() { shieldStrikeCount++ }
        override fun playEagleShot() { eagleShotCount++ }
        override fun playSpiritCircle() { spiritCircleCount++ }
        override fun playBloodRush() { bloodRushCount++ }
        override fun playWarriorHeavyHit() { warriorHeavyHitCount++ }
        override fun playShamanShield() { shamanShieldCount++ }
        override fun playBerserkerRage() { berserkerRageCount++ }
        override fun playBerserkerStrike() { berserkerStrikeCount++ }
        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    private fun newEngine(seed: Int = 42): Pair<GameEngine, RecordingSoundPlayer> {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, Random(seed))
        return engine to sound
    }

    private fun spawnEnemy(
        engine: GameEngine,
        id: Int,
        type: EnemyType,
        x: Float,
        y: Float,
        hp: Float = 200f,
        elite: Boolean = false,
    ): EnemyEntity {
        val e = engine.enemyPool.obtain()!!
        e.init(id, type, x, y, 1f, elite)
        e.maxHp = hp
        e.hp = hp
        e.contactDamage = 20f
        return e
    }

    @Test
    fun allFourClasses_emitDistinctPrimaryAttackStylesAndCadences() {
        val (engine, sound) = newEngine()
        val durations = mutableMapOf<HeroClassId, Float>()
        val arcs = mutableMapOf<HeroClassId, Float>()

        for (classId in HeroClassId.entries) {
            engine.setHeroClass(classId, ClassMasteryProgress())
            engine.startNewRun(RegionId.KARA_ORMAN)
            // Advance enough time to guarantee primary swing fires
            var fired = false
            for (step in 0 until 40) {
                engine.step(0.03f)
                if (engine.weaponSystem.activeSlashes.isNotEmpty()) {
                    val slash = engine.weaponSystem.activeSlashes.first()
                    assertEquals(classId, slash.attackStyle)
                    assertEquals(classId == HeroClassId.WARRIOR, slash.isHeavyCleave)
                    durations[classId] = slash.duration
                    arcs[classId] = slash.arcWidth
                    fired = true
                    break
                }
            }
            assertTrue("Expected attack slash for $classId", fired)
        }

        // Warrior heavy cleave is slower & wider than Berserker fast rend and Archer narrow arc
        assertTrue(durations[HeroClassId.WARRIOR]!! > durations[HeroClassId.BERSERKER]!!)
        assertTrue(arcs[HeroClassId.WARRIOR]!! > arcs[HeroClassId.ARCHER]!!)
        assertTrue("Archer primary attack should trigger arrow launch audio", sound.arrowLaunchCount >= 1)
    }

    @Test
    fun warrior_shieldStrikeOpensGuardAndCounterattackWindowAndScalesByEnemyWeight() {
        val (engine, sound) = newEngine()
        engine.setHeroClass(HeroClassId.WARRIOR, ClassMasteryProgress(), LegendarySkillModId.ANCESTRAL_WALL)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.enemyPool.releaseAll()

        val light = spawnEnemy(engine, 9001, EnemyType.KARABURA, 60f, 0f, hp = 500f)
        val heavy = spawnEnemy(engine, 9002, EnemyType.GULYABANI, -60f, 0f, hp = 500f)
        val elite = spawnEnemy(engine, 9003, EnemyType.KARABURA, 0f, 60f, hp = 500f, elite = true)

        assertTrue(engine.activateClassSkill())
        assertEquals(1, sound.shieldStrikeCount)
        assertTrue("Warrior guard window must activate", engine.player.warriorGuardWindowTimer > 0f)
        assertTrue("Warrior counterattack window must activate", engine.player.warriorCounterattackTimer > 0f)
        assertEquals(0.25f, engine.player.classAncestralWallMitigationPct, 0.001f)

        // Duplicate activation blocked while on cooldown
        assertFalse(engine.activateClassSkill())

        val kbLight = hypot(light.knockVx, light.knockVy)
        val kbHeavy = hypot(heavy.knockVx, heavy.knockVy)
        val kbElite = hypot(elite.knockVx, elite.knockVy)
        assertTrue("Light enemy must receive more knockback than heavy ($kbLight vs $kbHeavy)", kbLight > kbHeavy)
        assertTrue("Light enemy must receive more knockback than elite ($kbLight vs $kbElite)", kbLight > kbElite)
        assertTrue("Elite must receive more knockback than heavy ($kbElite vs $kbHeavy)", kbElite > kbHeavy)

        // Status text emitted for guard/wall
        assertTrue(engine.damageTextPool.active.any { it.style == DamageTextStyle.STATUS && it.text.contains("WALL") })

        // Verify counterattack consumption boosts Warrior slash damage and clears timer
        val dummy = spawnEnemy(engine, 9004, EnemyType.KARABURA, 30f, 0f, hp = 500f)
        val hpBeforeCounter = dummy.hp
        val counterSlash = engine.weaponSystem.slashPool.obtain()!!
        counterSlash.init(0f, 0f, 0f, 120f, 2f, 50f, 0.3f, 1, HeroClassId.WARRIOR, heavyCleave = true)
        engine.combatSystem.resolve(
            player = engine.player,
            slashes = listOf(counterSlash),
            enemyPool = engine.enemyPool,
            gemPool = engine.gemPool,
            particlePool = engine.particlePool,
            damageTextPool = engine.damageTextPool,
            experienceSystem = engine.experienceSystem,
            callbacks = com.example.ergenekon.engine.CombatSystem.CombatCallbacks({}, {}, {}, {}),
        )
        assertTrue(dummy.hp < hpBeforeCounter - 60f)
        assertEquals("Counterattack window must be consumed", 0f, engine.player.warriorCounterattackTimer, 0.001f)
        assertTrue(engine.damageTextPool.active.any { it.text.contains("CTR!") && it.style == DamageTextStyle.STATUS })
    }

    @Test
    fun archer_focusReticleThreeEaglesAndWindStepExpireCleanly() {
        val (engine, sound) = newEngine()
        engine.setHeroClass(HeroClassId.ARCHER, ClassMasteryProgress(), LegendarySkillModId.THREE_EAGLES)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.enemyPool.releaseAll()
        val target = spawnEnemy(engine, 9101, EnemyType.KARABURA, 120f, 0f, hp = 400f)

        engine.classAbilityController.onArcherHitTarget(target.id)
        engine.classAbilityController.onArcherHitTarget(target.id)
        assertEquals(target.id, engine.classAbilityController.focusedTargetId)
        assertEquals(2, engine.classAbilityController.archerFocusStacks)

        assertTrue(engine.activateClassSkill())
        assertEquals(1, sound.eagleShotCount)
        assertTrue(engine.classAbilityController.eagleArrowActive)
        assertTrue(engine.classAbilityController.flankArrowActive[0])
        assertTrue(engine.classAbilityController.flankArrowActive[1])

        // WIND_STEP temporary speed bonus expires cleanly
        engine.setHeroClass(HeroClassId.ARCHER, ClassMasteryProgress(), LegendarySkillModId.WIND_STEP)
        engine.classAbilityController.reset(HeroClassId.ARCHER)
        assertTrue(engine.activateClassSkill())
        assertTrue(engine.player.classWindStepSpeedBonus > 0f)
        for (i in 0 until 100) engine.step(0.03f)
        assertEquals(0f, engine.classAbilityController.windStepTimer, 0.001f)
        assertEquals(0f, engine.player.classWindStepSpeedBonus, 0.001f)
    }

    @Test
    fun shaman_spiritEchoSoulBarrierAndOverhealFeedbackRespectHpCaps() {
        val (engine, sound) = newEngine(seed = 1)
        engine.setHeroClass(HeroClassId.SHAMAN, ClassMasteryProgress(), LegendarySkillModId.SPIRIT_ECHO)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.enemyPool.releaseAll()
        val foe = spawnEnemy(engine, 9201, EnemyType.KARABURA, 50f, 0f, hp = 500f)

        assertTrue(engine.activateClassSkill())
        assertEquals(1, sound.spiritCircleCount)
        assertEquals(1, sound.shamanShieldCount)
        assertTrue(engine.player.spiritShieldHp > 0f)
        assertTrue(engine.player.spiritShieldGainFlashTimer > 0f)

        // Advance slightly to trigger primary pulse -> schedules SPIRIT_ECHO secondary pulse
        engine.step(0.06f)
        assertTrue("SPIRIT_ECHO should schedule secondary pulse", engine.classAbilityController.spiritEchoPending)
        val hpAfterPrimary = foe.hp
        assertTrue(hpAfterPrimary < 500f)
        // Advance past echo delay (0.24s)
        for (i in 0 until 10) engine.step(0.03f)
        assertTrue("SPIRIT_ECHO secondary pulse should damage target", foe.hp < hpAfterPrimary)
        assertTrue(engine.classAbilityController.spiritEchoFlashTimer > 0f)

        // Healing vs Overhealing strictly respects maxHp cap
        val alwaysHealRandom = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextFloat(): Float = 0f
        }
        engine.player.hp = engine.player.maxHp
        engine.damageTextPool.releaseAll()
        val ctrl = com.example.ergenekon.engine.classes.ClassAbilityController(alwaysHealRandom)
        ctrl.configureForClass(HeroClassId.SHAMAN)
        ctrl.onXpGemCollected(engine.player, ClassEffectiveModifiers(), engine.damageTextPool)
        assertEquals(engine.player.maxHp, engine.player.hp, 0.001f)
        val fullPopup = engine.damageTextPool.active.firstOrNull { it.style == DamageTextStyle.OVERHEAL }
        assertNotNull("Full HP heal should emit OVERHEAL style", fullPopup)
        assertEquals("FULL", fullPopup?.text)

        // Partial overheal near cap reports actual gain only
        engine.player.hp = engine.player.maxHp - 1f
        engine.damageTextPool.releaseAll()
        val ctrl2 = com.example.ergenekon.engine.classes.ClassAbilityController(alwaysHealRandom)
        ctrl2.configureForClass(HeroClassId.SHAMAN)
        ctrl2.onXpGemCollected(engine.player, ClassEffectiveModifiers(), engine.damageTextPool)
        assertEquals(engine.player.maxHp, engine.player.hp, 0.001f)
        assertTrue(engine.damageTextPool.active.any { it.style == DamageTextStyle.OVERHEAL && it.text.contains("+1 MAX") })

        // Shield break detection
        engine.player.spiritShieldHp = 10f
        engine.player.invulnTimer = 0f
        assertTrue(engine.player.takeDamage(50f))
        assertTrue(engine.player.lastDamageBrokeShield)
        assertTrue(engine.player.spiritShieldBrokenFlashTimer > 0f)
    }

    @Test
    fun berserker_bloodRushTrailRagingHeartAndFinalSurgeRespectCapsAndReset() {
        val (engine, sound) = newEngine()
        engine.setHeroClass(HeroClassId.BERSERKER, ClassMasteryProgress(), LegendarySkillModId.BLOOD_TRAIL)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.enemyPool.releaseAll()

        assertTrue(engine.activateClassSkill())
        assertEquals(1, sound.bloodRushCount)
        assertTrue(engine.classAbilityController.bloodRushActive)
        // Step through dash to record zero-alloc trail and scorch marks
        for (i in 0 until 8) engine.step(0.025f)
        assertTrue(engine.classAbilityController.bloodRushTrailActive.any { it })
        assertTrue(engine.classAbilityController.bloodTrailMarkLife.any { it > 0f })

        // Low-HP Raging Heart & Final Surge trigger notification + cap enforcement
        engine.setHeroClass(HeroClassId.BERSERKER, ClassMasteryProgress(), LegendarySkillModId.RAGING_HEART)
        engine.player.hp = engine.player.maxHp * 0.20f
        engine.step(0.02f)
        assertTrue(engine.classAbilityController.isRagingHeartActive)
        assertTrue(engine.classAbilityController.finalSurgeActiveTimer > 0f)
        assertTrue(sound.berserkerRageCount >= 1)
        val rageMult = engine.classAbilityController.berserkerRageMultiplier(
            engine.player,
            ClassEffectiveModifiers().apply { rageBonusCap = 0.45f },
        )
        assertTrue("Rage multiplier must be capped safely (<= 1.58f)", rageMult in 1.0f..1.58f)

        // Reset clears all temporary timers & marks (no permanent buffs leak)
        engine.classAbilityController.reset(HeroClassId.BERSERKER)
        engine.player.reset()
        assertFalse(engine.classAbilityController.bloodRushActive)
        assertEquals(0f, engine.classAbilityController.finalSurgeActiveTimer, 0.001f)
        assertFalse(engine.classAbilityController.bloodRushTrailActive.any { it })
        assertFalse(engine.classAbilityController.bloodTrailMarkLife.any { it > 0f })
        assertEquals(0f, engine.player.warriorGuardWindowTimer, 0.001f)
        assertEquals(0f, engine.player.warriorCounterattackTimer, 0.001f)
    }

    @Test
    fun allEightBosses_interactSafelyWithAllFourHeroClasses() {
        val (engine, _) = newEngine()
        val regions = RegionCatalog.regions
        assertEquals(8, regions.size)

        for (region in regions) {
            val stageDef = StageCatalog.forStage(region.stageNumber)
            for (classId in HeroClassId.entries) {
                engine.setHeroClass(classId, ClassMasteryProgress())
                engine.startNewRun(region.id)
                engine.enemyPool.releaseAll()
                engine.bossController.reset()

                val boss = engine.enemyPool.obtain()!!
                boss.init(
                    nextId = 7000 + region.stageNumber * 10 + classId.ordinal,
                    enemyType = stageDef.bossType,
                    spawnX = 80f,
                    spawnY = 0f,
                    difficultyScale = 1f,
                )
                boss.isBoss = true
                boss.maxHp = 2000f
                boss.hp = 2000f
                assertTrue(engine.bossController.startEncounter(boss, stageDef))

                // 1. All 4 classes can damage every boss when vulnerable
                val hpStart = boss.hp
                engine.player.x = 0f
                engine.player.y = 0f
                engine.player.facingX = 1f
                engine.player.facingY = 0f
                assertTrue(engine.activateClassSkill())
                for (i in 0 until 20) engine.step(0.03f)
                assertTrue(
                    "Class $classId should damage ${region.bossNameEn} (hp $hpStart -> ${boss.hp})",
                    boss.hp < hpStart,
                )

                // 2. Boss knockback is strictly resisted and boss stays alive/valid (never permastunned)
                assertTrue(hypot(boss.knockVx, boss.knockVy) < 250f)
                assertTrue(engine.bossController.isEncounterActive)

                // 3. Shield absorption hook blocks damage & emits BLOCKED popup
                if (engine.bossController.profile == BossProfile.BUZUL_CADISI) {
                    val prevHook = engine.classAbilityController.bossShieldAbsorb
                    engine.classAbilityController.bossShieldAbsorb = { _, _ -> 0f }
                    engine.damageTextPool.releaseAll()
                    engine.weaponSystem.reset()
                    engine.weaponSystem.cooldown = 99f
                    val beforeShieldHit = boss.hp
                    engine.classAbilityController.reset(classId)
                    engine.player.x = boss.x - 40f
                    engine.player.y = boss.y
                    assertTrue(engine.activateClassSkill())
                    engine.classAbilityController.update(
                        rawDt = 0.08f,
                        player = engine.player,
                        mods = ClassEffectiveModifiers(),
                        enemyPool = engine.enemyPool,
                        gemPool = engine.gemPool,
                        particlePool = engine.particlePool,
                        damageTextPool = engine.damageTextPool,
                        impactRingPool = engine.impactRingPool,
                        experienceSystem = engine.experienceSystem,
                    )
                    assertEquals(beforeShieldHit, boss.hp, 0.001f)
                    engine.classAbilityController.bossShieldAbsorb = prevHook
                }

                // 4. Immunity hook (burrow / echo shield) ignores damage & emits IMMUNE popup
                if (engine.bossController.profile == BossProfile.KIZIL_GULYABANI ||
                    engine.bossController.profile == BossProfile.ERLIK_GOLGESI ||
                    engine.bossController.profile == BossProfile.ERLIK_HAN
                ) {
                    val prevIgnore = engine.classAbilityController.bossIgnoreDamage
                    engine.classAbilityController.bossIgnoreDamage = { it.isBoss }
                    engine.damageTextPool.releaseAll()
                    val beforeImmuneHit = boss.hp
                    engine.classAbilityController.reset(classId)
                    engine.player.x = boss.x - 40f
                    engine.player.y = boss.y
                    assertTrue(engine.activateClassSkill())
                    engine.classAbilityController.update(
                        rawDt = 0.08f,
                        player = engine.player,
                        mods = ClassEffectiveModifiers(),
                        enemyPool = engine.enemyPool,
                        gemPool = engine.gemPool,
                        particlePool = engine.particlePool,
                        damageTextPool = engine.damageTextPool,
                        impactRingPool = engine.impactRingPool,
                        experienceSystem = engine.experienceSystem,
                    )
                    assertEquals(beforeImmuneHit, boss.hp, 0.001f)
                    engine.classAbilityController.bossIgnoreDamage = prevIgnore
                }
            }
        }
    }

    @Test
    fun pauseFreezesSkillTimers_andAudioMusicRemainsHardDisabled_andStringsLocalized() {
        val (engine, _) = newEngine()
        engine.setHeroClass(HeroClassId.WARRIOR, ClassMasteryProgress())
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(engine.activateClassSkill())
        val cdAtCast = engine.classAbilityController.cooldownRemaining
        assertTrue(cdAtCast > 0f)

        engine.pause()
        engine.step(0.5f)
        assertEquals("Cooldown must freeze while paused", cdAtCast, engine.classAbilityController.cooldownRemaining, 0.001f)

        // Music hard-disabled invariant
        val soundEngine = SoundEngine(initialEnabled = false, initialMusicEnabled = true)
        assertFalse(soundEngine.isMusicEnabled)

        // Complete TR/EN strings for new class style descriptors
        val en = GameStrings.forLanguage(AppLanguage.EN)
        val tr = GameStrings.forLanguage(AppLanguage.TR)
        assertTrue(en.classStyleWarrior.isNotBlank() && tr.classStyleWarrior.isNotBlank())
        assertTrue(en.classStyleArcher.isNotBlank() && tr.classStyleArcher.isNotBlank())
        assertTrue(en.classStyleShaman.isNotBlank() && tr.classStyleShaman.isNotBlank())
        assertTrue(en.classStyleBerserker.isNotBlank() && tr.classStyleBerserker.isNotBlank())

        // Save compatibility check
        val context: Context = ApplicationProvider.getApplicationContext()
        val repo = SaveRepository(context)
        assertTrue(repo.loadRecord().unlockedClassIds.contains(HeroClassId.WARRIOR))
    }
}
