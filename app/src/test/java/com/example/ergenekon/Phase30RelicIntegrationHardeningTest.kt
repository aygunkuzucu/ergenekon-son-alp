package com.example.ergenekon

import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.engine.CombatSystem
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.SlashEffect
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.emanet.RegionalRelicCaps
import com.example.ergenekon.engine.emanet.RegionalRelicCatalog
import com.example.ergenekon.engine.emanet.RegionalRelicId
import com.example.ergenekon.engine.emanet.RegionalRelicOption
import com.example.ergenekon.engine.emanet.RegionalRelicSystem
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Phase 30 hardening test suite covering all 22 required integration, accuracy,
 * reward-flow, fallback XP queue, weapon/class matrix, HUD badge, and stability checks.
 */
class Phase30RelicIntegrationHardeningTest {

    private class SilentSoundPlayer : SoundPlayer {
        override var isEnabled: Boolean = false
        override var isMusicEnabled: Boolean = false
        override fun playSlash() {}
        override fun playHit() {}
        override fun playKill() {}
        override fun playXp() {}
        override fun playLevelUp() {}
        override fun playHurt() {}
        override fun playButton() {}
        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    private fun newEngine(seed: Int = 3030): GameEngine =
        GameEngine(soundEngine = SilentSoundPlayer(), random = Random(seed))

    private fun combatCallbacksOf(engine: GameEngine): CombatSystem.CombatCallbacks =
        engine.javaClass.getDeclaredField("combatCallbacks").let {
            it.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            it.get(engine) as CombatSystem.CombatCallbacks
        }

    private fun setPendingRelicChoicesForTest(engine: GameEngine, choices: List<RegionalRelicOption>) {
        val field = engine.javaClass.getDeclaredField("pendingRelicChoices")
        field.isAccessible = true
        field.set(engine, choices)
    }

    private fun defeatBossAndReachRelicDraft(engine: GameEngine, region: RegionId) {
        engine.startNewRun(startRegion = region)
        engine.spawnStageBoss()
        val boss = engine.enemyPool.active.first { it.isBoss }
        boss.hp = 1f
        boss.x = engine.player.x + 20f
        boss.y = engine.player.y
        engine.bossController.reset()
        val slash = SlashEffect().apply {
            init(
                originX = engine.player.x,
                originY = engine.player.y,
                slashAngle = 0f,
                slashRange = 200f,
                slashArc = 3.14f,
                slashDamage = 500f,
                slashDuration = 0.25f,
                direction = 1,
            )
        }
        engine.combatSystem.resolve(
            player = engine.player,
            slashes = listOf(slash),
            enemyPool = engine.enemyPool,
            gemPool = engine.gemPool,
            particlePool = engine.particlePool,
            damageTextPool = engine.damageTextPool,
            experienceSystem = engine.experienceSystem,
            callbacks = combatCallbacksOf(engine),
        )
        repeat(160) {
            if (engine.phase == GamePhase.RELIC_SELECT || engine.phase == GamePhase.STAGE_CLEAR) return
            engine.step(0.05f)
        }
    }

    private fun drainLevelUpsAndBlessings(engine: GameEngine): Int {
        var levelUps = 0
        var safety = 0
        while ((engine.phase == GamePhase.LEVEL_UP || engine.phase == GamePhase.BLESSING_SELECT) && safety < 40) {
            safety++
            if (engine.phase == GamePhase.LEVEL_UP) {
                levelUps++
                assertTrue("LEVEL_UP must have non-empty choices", engine.pendingChoices.isNotEmpty())
                engine.selectUpgrade(engine.pendingChoices.first())
            } else if (engine.phase == GamePhase.BLESSING_SELECT) {
                assertTrue("BLESSING_SELECT must have non-empty choices", engine.pendingBlessingChoices.isNotEmpty())
                engine.selectBlessing(engine.pendingBlessingChoices.first())
            }
        }
        return levelUps
    }

    // 1. All 8 relic effects match displayed numerical descriptions (TR & EN)
    @Test
    fun test01_allEightRelicEffectsMatchDisplayedDescriptions() {
        for (id in RegionalRelicId.entries) {
            for (rank in 1..3) {
                val tr = RegionalRelicCatalog.effectDescription(id, rank, isTurkish = true)
                val en = RegionalRelicCatalog.effectDescription(id, rank, isTurkish = false)
                assertTrue(tr.isNotBlank() && en.isNotBlank())
                when (id) {
                    RegionalRelicId.IRON_MAW_TALON -> {
                        val pct = (RegionalRelicCatalog.closeRangeBonusForRank(rank) * 100f).toInt()
                        val heal = RegionalRelicCatalog.closeKillHealForRank(rank).toInt()
                        assertTrue(tr.contains("%$pct"))
                        assertTrue(tr.contains("+$heal"))
                        assertTrue(en.contains("+$pct%"))
                        assertTrue(en.contains("+$heal HP"))
                    }
                    RegionalRelicId.FROSTFEATHER_SEAL -> {
                        val spd = (RegionalRelicCatalog.momentumMaxSpeedForRank(rank) * 100f).toInt()
                        val mit = (RegionalRelicCatalog.momentumDodgeMitForRank(rank) * 100f).toInt()
                        assertTrue(tr.contains("%$spd") && tr.contains("%$mit"))
                        assertTrue(en.contains("+$spd%") && en.contains("+$mit%"))
                    }
                    RegionalRelicId.CRIMSON_STEPPE_BRAND -> {
                        val crit = (RegionalRelicCatalog.critChanceBonusForRank(rank) * 100f).toInt()
                        val spd = (RegionalRelicCatalog.furyAttackSpeedForRank(rank) * 100f).toInt()
                        assertTrue(tr.contains("%$crit") && tr.contains("%$spd"))
                        assertTrue(en.contains("+$crit%") && en.contains("+$spd%"))
                    }
                    RegionalRelicId.SHADOW_OATH_CUP -> {
                        val hp = RegionalRelicCatalog.oathMaxHpBonusForRank(rank).toInt()
                        val arm = RegionalRelicCatalog.oathArmorBonusForRank(rank).toInt()
                        val mit = (RegionalRelicCatalog.oathMitigationForRank(rank) * 100f).toInt()
                        val pen = (RegionalRelicCatalog.oathSpeedPenaltyForRank(rank) * 100f).toInt()
                        assertTrue(tr.contains("+$hp") && tr.contains("+$arm") && tr.contains("%$mit") && tr.contains("%$pen"))
                        assertTrue(en.contains("+$hp Max HP") && en.contains("+$arm Armor") && en.contains("+$mit%") && en.contains("-$pen%"))
                    }
                    RegionalRelicId.CINDERHEART_ASH -> {
                        val burnPct = (RegionalRelicCatalog.burnDamageBonusForRank(rank) * 100f).toInt()
                        val totalDur = RegionalRelicCaps.SLASH_IGNITE_DURATION_SEC + RegionalRelicCatalog.burnDurationBonusForRank(rank)
                        val ignitePct = (RegionalRelicCatalog.slashIgniteRatioForRank(rank) * 100f).toInt()
                        assertTrue(tr.contains("%$burnPct") && tr.contains("$totalDur") && tr.contains("%$ignitePct"))
                        assertTrue(en.contains("+$burnPct%") && en.contains("${totalDur}s") && en.contains("$ignitePct%/s"))
                        assertTrue("Cinderheart must clarify primary strikes", tr.contains("Ana vuruşlar") && en.contains("Primary strikes"))
                    }
                    RegionalRelicId.MIRE_REED_TALISMAN -> {
                        val sh = RegionalRelicCatalog.mireSpiritShieldFloorForRank(rank).toInt()
                        assertTrue("Mire Reed TR must describe shield floor", tr.contains("En az $sh Ruh Kalkanı"))
                        assertTrue("Mire Reed EN must describe shield floor", en.contains("At least $sh Spirit Shield"))
                    }
                    RegionalRelicId.SKY_ARROW_RUNE -> {
                        val dist = (RegionalRelicCatalog.skyDistantDmgBonusForRank(rank) * 100f).toInt()
                        assertTrue(tr.contains(">160 birim") && tr.contains("%$dist"))
                        assertTrue(en.contains(">160 units") && en.contains("+$dist%"))
                    }
                    RegionalRelicId.SOVEREIGNS_SEAL -> {
                        val bossPct = (RegionalRelicCatalog.sovereignEliteBossBonusForRank(rank) * 100f).toInt()
                        val cd = RegionalRelicCatalog.sovereignEliteCooldownTrimForRank(rank)
                        assertTrue(tr.contains("%$bossPct") && tr.contains("$cd"))
                        assertTrue(en.contains("+$bossPct%") && en.contains("-${cd}s"))
                    }
                }
            }
        }
    }

    // 2. Distance thresholds match displayed world units (never meters)
    @Test
    fun test02_distanceThresholdsMatchWorldUnitsWithoutMeters() {
        val talonTr = RegionalRelicCatalog.effectDescription(RegionalRelicId.IRON_MAW_TALON, 1, true)
        val talonEn = RegionalRelicCatalog.effectDescription(RegionalRelicId.IRON_MAW_TALON, 1, false)
        val skyTr = RegionalRelicCatalog.effectDescription(RegionalRelicId.SKY_ARROW_RUNE, 1, true)
        val skyEn = RegionalRelicCatalog.effectDescription(RegionalRelicId.SKY_ARROW_RUNE, 1, false)

        assertFalse("Must not use meters '140m'", talonTr.contains("140m") || talonEn.contains("140m"))
        assertTrue(talonTr.contains("140 birim") && talonEn.contains("140 units"))
        assertTrue(skyTr.contains("160 birim") && skyEn.contains("160 units"))
        assertEquals(140f, RegionalRelicCaps.CLOSE_RANGE_DIST, 0.001f)
        assertEquals(160f, RegionalRelicCaps.DISTANT_TARGET_DIST, 0.001f)
    }

    // 3. Invalid relic options are rejected safely without crash or corruption
    @Test
    fun test03_invalidRelicOptionsRejectedSafely() {
        val engine = newEngine(303)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(engine.triggerRegionalRelicDraft())
        assertEquals(GamePhase.RELIC_SELECT, engine.phase)

        val unknownOption = RegionalRelicOption(id = "invalid_unknown_id", relicId = RegionalRelicId.IRON_MAW_TALON)
        assertFalse(engine.selectRegionalRelic(unknownOption))

        val malformedOption = RegionalRelicOption(id = "malformed_null_relic", relicId = null, isFallback = false)
        setPendingRelicChoicesForTest(engine, listOf(malformedOption))
        assertFalse(engine.selectRegionalRelic(malformedOption))
        assertEquals(GamePhase.RELIC_SELECT, engine.phase)
        assertEquals(0, engine.regionalRelicSystem.ownedRelicCount)
    }

    // 4. Rejected selection does NOT consume the valid reward
    @Test
    fun test04_rejectedSelectionDoesNotConsumeValidReward() {
        val engine = newEngine(304)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(engine.triggerRegionalRelicDraft())
        val valid = engine.pendingRelicChoices.first()
        val malformed = RegionalRelicOption(id = "bad_null", relicId = null, isFallback = false)
        setPendingRelicChoicesForTest(engine, listOf(malformed, valid))

        assertFalse("Malformed choice must fail safely", engine.selectRegionalRelic(malformed))
        assertEquals("Phase must remain RELIC_SELECT", GamePhase.RELIC_SELECT, engine.phase)
        assertTrue("Valid choice must still succeed after rejection", engine.selectRegionalRelic(valid))
        assertEquals(1, engine.regionalRelicSystem.ownedRelicCount)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
    }

    // 5. Repeated selection grants strictly one reward
    @Test
    fun test05_repeatedSelectionGrantsExactlyOneReward() {
        val engine = newEngine(305)
        var clearCalls = 0
        engine.setCallbacks(onGameOver = { _, _, _ -> }, onLevelUp = {}, onStageClear = { clearCalls++ })
        engine.startNewRun(RegionId.BUZUL_YAYLASI)
        assertTrue(engine.triggerRegionalRelicDraft())
        val choice = engine.pendingRelicChoices.first()
        assertTrue(engine.selectRegionalRelic(choice))
        assertFalse(engine.selectRegionalRelic(choice))
        assertFalse(engine.selectRegionalRelic(choice))
        assertEquals(1, engine.regionalRelicSystem.totalRelicLevels)
        assertEquals(1, clearCalls)
    }

    // 6. Boss defeat opens exactly one relic draft
    @Test
    fun test06_bossDefeatOpensExactlyOneRelicDraft() {
        val engine = newEngine(306)
        var draftCount = 0
        engine.setCallbacks(onGameOver = { _, _, _ -> }, onLevelUp = {}, onRelicSelect = { draftCount++ })
        defeatBossAndReachRelicDraft(engine, RegionId.KIZIL_BOZKIR)
        assertEquals(GamePhase.RELIC_SELECT, engine.phase)
        assertEquals(1, draftCount)
        assertFalse("Cannot reopen draft for same stage", engine.triggerRegionalRelicDraft())
        assertEquals(1, draftCount)
    }

    // 7. Fallback 180 XP produces exact expected pendingLevelUps count
    @Test
    fun test07_fallbackXpCreatesExactExpectedPendingLevelUps() {
        val engine = newEngine(307)
        engine.startNewRun(RegionId.KARA_ORMAN)
        val simXp = engine.experienceSystem.let {
            val copy = com.example.ergenekon.engine.ExperienceSystem()
            copy.xpGainMultiplier = it.xpGainMultiplier
            copy.permanentXpBonusPct = it.permanentXpBonusPct
            copy.grantBonusXp(RegionalRelicCaps.FALLBACK_XP_BONUS.toInt())
            copy.pendingLevelUps
        }
        assertTrue("180 XP at level 1 should grant at least 1 level-up", simXp > 0)

        RegionalRelicId.entries.forEach { engine.regionalRelicSystem.setRankForTest(it, 3, engine.player) }
        assertTrue(engine.triggerRegionalRelicDraft())
        val fallback = engine.pendingRelicChoices.single()
        assertTrue(fallback.isFallback)
        assertTrue(engine.selectRegionalRelic(fallback))
        assertEquals(GamePhase.LEVEL_UP, engine.phase)
        // One level-up already popped into pendingChoices, the rest stay queued.
        assertEquals(simXp - 1, engine.experienceSystem.pendingLevelUps)
    }

    // 8. Pending level-ups survive stage transitions cleanly
    @Test
    fun test08_pendingLevelUpsSurviveStageTransitionCleanly() {
        val engine = newEngine(308)
        engine.startNewRun(RegionId.KARA_ORMAN)
        RegionalRelicId.entries.forEach { engine.regionalRelicSystem.setRankForTest(it, 3, engine.player) }
        assertTrue(engine.triggerRegionalRelicDraft())
        val fallback = engine.pendingRelicChoices.single()
        val levelBefore = engine.experienceSystem.level
        assertTrue(engine.selectRegionalRelic(fallback))

        val presented = drainLevelUpsAndBlessings(engine)
        assertTrue(presented > 0)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertTrue(engine.experienceSystem.level > levelBefore)
        val levelAfterClear = engine.experienceSystem.level
        assertTrue(engine.advanceToNextStage())
        assertEquals(2, engine.currentStage)
        assertEquals(levelAfterClear, engine.experienceSystem.level)
        assertEquals(0, engine.experienceSystem.pendingLevelUps)
    }

    // 9. Multiple pending level-ups presented exactly once each
    @Test
    fun test09_multiplePendingLevelUpsPresentedOnceEach() {
        val engine = newEngine(309)
        var callbackCount = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = { callbackCount++ },
            onStageClear = {},
        )
        engine.startNewRun(RegionId.KARA_ORMAN)
        RegionalRelicId.entries.forEach { engine.regionalRelicSystem.setRankForTest(it, 3, engine.player) }
        val startLevel = engine.experienceSystem.level
        assertTrue(engine.triggerRegionalRelicDraft())
        assertTrue(engine.selectRegionalRelic(engine.pendingRelicChoices.single()))
        val expectedLevelUps = engine.experienceSystem.level - startLevel
        assertTrue("Expected multiple level-ups from 180 XP at lvl 1", expectedLevelUps >= 2)

        val drained = drainLevelUpsAndBlessings(engine)
        assertEquals(expectedLevelUps, drained)
        assertEquals(expectedLevelUps, callbackCount)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
    }

    // 10. Final campaign completion (Region 8) does NOT discard pending fallback XP progression
    @Test
    fun test10_regionEightCompletionPreservesFallbackProgression() {
        val engine = newEngine(310)
        var stageClears = 0
        engine.setCallbacks(onGameOver = { _, _, _ -> }, onLevelUp = {}, onStageClear = { stageClears++ })
        engine.startNewRun(RegionId.ERLIKIN_TAHTI)
        RegionalRelicId.entries.forEach { engine.regionalRelicSystem.setRankForTest(it, 3, engine.player) }
        val xpBefore = engine.experienceSystem.totalXpEarned

        assertTrue(engine.triggerRegionalRelicDraft())
        assertTrue(engine.selectRegionalRelic(engine.pendingRelicChoices.single()))
        assertEquals("Region 8 must enter LEVEL_UP before final STAGE_CLEAR", GamePhase.LEVEL_UP, engine.phase)
        assertEquals(0, stageClears)

        val drained = drainLevelUpsAndBlessings(engine)
        assertTrue(drained > 0)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, stageClears)
        assertEquals(xpBefore + RegionalRelicCaps.FALLBACK_XP_BONUS.toInt(), engine.experienceSystem.totalXpEarned)
        assertEquals(0, engine.experienceSystem.pendingLevelUps)
    }

    // 11. Sky Arrow Rune affects projectile damage, speed, AND distant-target bonus from firing origin
    @Test
    fun test11_skyArrowRuneScalesDamageSpeedAndOriginDistance() {
        // Baseline (no relic)
        val baseEngine = newEngine(311)
        baseEngine.startNewRun(RegionId.KARA_ORMAN)
        baseEngine.weaponManager.unlockWeapon(WeaponId.ATES_OKU)
        val baseTarget = baseEngine.enemyPool.obtain()!!
        baseTarget.init(1, EnemyType.KARABURA, baseEngine.player.x + 220f, baseEngine.player.y, 1f)
        baseTarget.hp = 5000f
        baseTarget.maxHp = 5000f
        repeat(30) {
            if (baseEngine.weaponManager.projectilePool.active.isNotEmpty()) return@repeat
            baseEngine.weaponManager.update(
                0.05f, 1f, baseEngine.player, baseEngine.enemyPool, baseEngine.gemPool,
                baseEngine.particlePool, baseEngine.damageTextPool, baseEngine.experienceSystem, SilentSoundPlayer(),
            )
        }
        val baseProj = baseEngine.weaponManager.projectilePool.active.first()
        val baseSpeed = hypot(baseProj.vx, baseProj.vy)
        val baseDmgField = baseProj.damage
        repeat(40) {
            if (baseEngine.weaponManager.projectilePool.active.isEmpty()) return@repeat
            baseEngine.weaponManager.update(
                0.02f, 1f, baseEngine.player, baseEngine.enemyPool, baseEngine.gemPool,
                baseEngine.particlePool, baseEngine.damageTextPool, baseEngine.experienceSystem, SilentSoundPlayer(),
            )
        }
        val baseHitDealt = 5000f - baseTarget.hp

        // With Sky Arrow Rune rank 3 (+30% proj dmg, +24% proj speed, +28% distant >160 units)
        val runeEngine = newEngine(311)
        runeEngine.startNewRun(RegionId.KARA_ORMAN)
        runeEngine.regionalRelicSystem.setRankForTest(RegionalRelicId.SKY_ARROW_RUNE, 3, runeEngine.player)
        runeEngine.syncRegionalRelicModifiers()
        runeEngine.weaponManager.unlockWeapon(WeaponId.ATES_OKU)
        val runeTarget = runeEngine.enemyPool.obtain()!!
        runeTarget.init(1, EnemyType.KARABURA, runeEngine.player.x + 220f, runeEngine.player.y, 1f)
        runeTarget.hp = 5000f
        runeTarget.maxHp = 5000f
        repeat(30) {
            if (runeEngine.weaponManager.projectilePool.active.isNotEmpty()) return@repeat
            runeEngine.weaponManager.update(
                0.05f, 1f, runeEngine.player, runeEngine.enemyPool, runeEngine.gemPool,
                runeEngine.particlePool, runeEngine.damageTextPool, runeEngine.experienceSystem, SilentSoundPlayer(),
            )
        }
        val runeProj = runeEngine.weaponManager.projectilePool.active.first()
        val runeSpeed = hypot(runeProj.vx, runeProj.vy)
        val expectedSpeedMult = 1f + RegionalRelicCatalog.skyProjectileSpeedBonusForRank(3)
        val expectedDmgMult = 1f + RegionalRelicCatalog.skyProjectileDmgBonusForRank(3)
        assertEquals(baseEngine.player.x, runeProj.originX, 0.01f)
        assertEquals(baseSpeed * expectedSpeedMult, runeSpeed, 1.5f)
        assertEquals(baseDmgField * expectedDmgMult, runeProj.damage, 0.5f)
        repeat(40) {
            if (runeEngine.weaponManager.projectilePool.active.isEmpty()) return@repeat
            runeEngine.weaponManager.update(
                0.02f, 1f, runeEngine.player, runeEngine.enemyPool, runeEngine.gemPool,
                runeEngine.particlePool, runeEngine.damageTextPool, runeEngine.experienceSystem, SilentSoundPlayer(),
            )
        }
        val runeHitDealt = 5000f - runeTarget.hp
        val expectedDistantMult = 1f + RegionalRelicCatalog.skyDistantDmgBonusForRank(3)
        assertTrue(
            "Distant arrow hit must include both projectile and origin-distant bonuses",
            runeHitDealt >= baseHitDealt * expectedDmgMult * expectedDistantMult * 0.96f,
        )
    }

    // 12. Mire Reed boosts spirit circle / spirit chain duration without extending Fire Arrow burn duration
    @Test
    fun test12_mireReedScopesDurationToSpiritWithoutFireArrowSpillover() {
        val baseEngine = newEngine(312)
        baseEngine.setHeroClass(HeroClassId.SHAMAN)
        baseEngine.startNewRun(RegionId.UNUTULMUS_BATAKLIK)
        baseEngine.weaponManager.unlockWeapon(WeaponId.ATES_OKU)
        val bEnemy = baseEngine.enemyPool.obtain()!!.apply {
            init(1, EnemyType.KARABURA, baseEngine.player.x + 120f, baseEngine.player.y, 1f)
            hp = 5000f; maxHp = 5000f
        }
        assertTrue(baseEngine.activateClassSkill())
        val baseCircleDur = baseEngine.classAbilityController.spiritCircleMaxLife
        repeat(30) {
            if (baseEngine.weaponManager.projectilePool.active.isNotEmpty()) return@repeat
            baseEngine.weaponManager.update(
                0.05f, 1f, baseEngine.player, baseEngine.enemyPool, baseEngine.gemPool,
                baseEngine.particlePool, baseEngine.damageTextPool, baseEngine.experienceSystem, SilentSoundPlayer(),
            )
        }
        val baseArrowBurnDur = baseEngine.weaponManager.projectilePool.active.first().burnDuration

        val mireEngine = newEngine(312)
        mireEngine.setHeroClass(HeroClassId.SHAMAN)
        mireEngine.startNewRun(RegionId.UNUTULMUS_BATAKLIK)
        mireEngine.regionalRelicSystem.setRankForTest(RegionalRelicId.MIRE_REED_TALISMAN, 3, mireEngine.player)
        mireEngine.syncRegionalRelicModifiers()
        mireEngine.weaponManager.unlockWeapon(WeaponId.ATES_OKU)
        val mEnemy = mireEngine.enemyPool.obtain()!!.apply {
            init(1, EnemyType.KARABURA, mireEngine.player.x + 120f, mireEngine.player.y, 1f)
            hp = 5000f; maxHp = 5000f
        }
        assertTrue(mireEngine.activateClassSkill())
        val mireCircleDur = mireEngine.classAbilityController.spiritCircleMaxLife
        repeat(30) {
            if (mireEngine.weaponManager.projectilePool.active.isNotEmpty()) return@repeat
            mireEngine.weaponManager.update(
                0.05f, 1f, mireEngine.player, mireEngine.enemyPool, mireEngine.gemPool,
                mireEngine.particlePool, mireEngine.damageTextPool, mireEngine.experienceSystem, SilentSoundPlayer(),
            )
        }
        val mireArrowBurnDur = mireEngine.weaponManager.projectilePool.active.first().burnDuration

        assertTrue("Mire Reed must extend Shaman Spirit Circle duration", mireCircleDur > baseCircleDur * 1.25f)
        assertEquals("Mire Reed must NOT extend Fire Arrow burn duration", baseArrowBurnDur, mireArrowBurnDur, 0.001f)
        assertTrue(bEnemy.active && mEnemy.active)
    }

    // 13. Cinderheart Ash does NOT double-multiply slash ignite burn damage
    @Test
    fun test13_cinderheartAshAppliesBurnMultiplierOnlyOnce() {
        val engine = newEngine(313)
        engine.startNewRun(RegionId.KUL_DAGLARI)
        engine.regionalRelicSystem.setRankForTest(RegionalRelicId.CINDERHEART_ASH, 3, engine.player)
        engine.syncRegionalRelicModifiers()

        val enemy = engine.enemyPool.obtain()!!
        enemy.init(1, EnemyType.KARABURA, engine.player.x + 25f, engine.player.y, 1f)
        enemy.hp = 5000f
        enemy.maxHp = 5000f

        val cb = combatCallbacksOf(engine)
        val hitDmg = 100f
        cb.onRelicSlashHit(enemy, hitDmg)

        val expectedRawDps = hitDmg * RegionalRelicCatalog.slashIgniteRatioForRank(3)
        assertEquals("Stored burnDps must be raw (not pre-multiplied)", expectedRawDps, enemy.burnDps, 0.05f)
        val expectedDur = RegionalRelicCaps.SLASH_IGNITE_DURATION_SEC + RegionalRelicCatalog.burnDurationBonusForRank(3)
        assertEquals(expectedDur, enemy.burnTimer, 0.05f)

        val hpBeforeTick = enemy.hp
        enemy.burnTickTimer = 0.01f
        engine.weaponManager.update(
            0.02f, 1f, engine.player, engine.enemyPool, engine.gemPool,
            engine.particlePool, engine.damageTextPool, engine.experienceSystem, SilentSoundPlayer(),
        )
        val tickDealt = hpBeforeTick - enemy.hp
        val expectedTick = expectedRawDps * 0.42f * engine.regionalRelicSystem.modifiers.burnDamageMult
        assertEquals("Burn tick must apply burnDamageMult exactly once", expectedTick, tickDealt, 1.5f)
    }

    // 14. Sovereign's Seal elite kill bonus executes once on slash, weapon, and skill kills
    @Test
    fun test14_sovereignsSealEliteKillBonusFiresOnceAcrossAllSources() {
        // Slash elite kill
        val eSlash = newEngine(314)
        eSlash.startNewRun(RegionId.ERLIKIN_TAHTI)
        eSlash.regionalRelicSystem.setRankForTest(RegionalRelicId.SOVEREIGNS_SEAL, 2, eSlash.player)
        eSlash.syncRegionalRelicModifiers()
        eSlash.player.hp = 40f
        assertTrue(eSlash.activateClassSkill())
        val cdSlashBefore = eSlash.classSkillHudSnapshot().cooldownRemaining
        val eliteS = eSlash.enemyPool.obtain()!!.apply {
            init(1, EnemyType.KARABURA, eSlash.player.x + 20f, eSlash.player.y, 1f, elite = true)
            hp = 1f; maxHp = 100f
        }
        val slash = SlashEffect().apply {
            active = true
            init(eSlash.player.x, eSlash.player.y, 0f, 180f, 3.14f, 200f, 0.25f, 1)
        }
        eSlash.combatSystem.resolve(
            eSlash.player, listOf(slash), eSlash.enemyPool, eSlash.gemPool,
            eSlash.particlePool, eSlash.damageTextPool, eSlash.experienceSystem, combatCallbacksOf(eSlash),
        )
        assertFalse(eliteS.active)
        assertEquals(cdSlashBefore - 2.0f, eSlash.classSkillHudSnapshot().cooldownRemaining, 0.05f)
        assertTrue(eSlash.player.hp > 40f)

        // Weapon elite kill
        val eWep = newEngine(314)
        eWep.startNewRun(RegionId.ERLIKIN_TAHTI)
        eWep.regionalRelicSystem.setRankForTest(RegionalRelicId.SOVEREIGNS_SEAL, 2, eWep.player)
        eWep.syncRegionalRelicModifiers()
        eWep.player.hp = 40f
        assertTrue(eWep.activateClassSkill())
        val cdWepBefore = eWep.classSkillHudSnapshot().cooldownRemaining
        eWep.weaponManager.unlockWeapon(WeaponId.ATES_OKU)
        val eliteW = eWep.enemyPool.obtain()!!.apply {
            init(2, EnemyType.KARABURA, eWep.player.x + 80f, eWep.player.y, 1f, elite = true)
            hp = 1f; maxHp = 100f
        }
        repeat(20) {
            if (!eliteW.active) return@repeat
            eWep.weaponManager.update(
                0.02f, 1f, eWep.player, eWep.enemyPool, eWep.gemPool,
                eWep.particlePool, eWep.damageTextPool, eWep.experienceSystem, SilentSoundPlayer(),
            )
        }
        assertFalse("Weapon must kill elite", eliteW.active)
        assertEquals("Weapon elite kill must trim CD once", cdWepBefore - 2.0f, eWep.classSkillHudSnapshot().cooldownRemaining, 0.1f)
        assertTrue("Weapon elite kill must heal once", eWep.player.hp > 40f)

        // Skill elite kill
        val eSkill = newEngine(314)
        eSkill.setHeroClass(HeroClassId.WARRIOR)
        eSkill.startNewRun(RegionId.ERLIKIN_TAHTI)
        eSkill.regionalRelicSystem.setRankForTest(RegionalRelicId.SOVEREIGNS_SEAL, 2, eSkill.player)
        eSkill.syncRegionalRelicModifiers()
        eSkill.player.hp = 40f
        val eliteK = eSkill.enemyPool.obtain()!!.apply {
            init(3, EnemyType.KARABURA, eSkill.player.x + 24f, eSkill.player.y, 1f, elite = true)
            hp = 1f; maxHp = 100f
        }
        assertTrue(eSkill.activateClassSkill())
        assertFalse("Warrior Shield Strike must kill elite", eliteK.active)
        assertTrue("Skill elite kill must heal once", eSkill.player.hp > 40f)
        assertTrue("Skill elite kill must trim cooldown", eSkill.classSkillHudSnapshot().cooldownRemaining < eSkill.classSkillHudSnapshot().cooldownTotal - 1.5f)
    }

    // 15. All 4 hero classes work cleanly with representative relic builds
    @Test
    fun test15_allFourHeroClassesIntegrationMatrix() {
        val classBuilds = mapOf(
            HeroClassId.WARRIOR to listOf(RegionalRelicId.SHADOW_OATH_CUP, RegionalRelicId.IRON_MAW_TALON),
            HeroClassId.ARCHER to listOf(RegionalRelicId.SKY_ARROW_RUNE, RegionalRelicId.CRIMSON_STEPPE_BRAND),
            HeroClassId.SHAMAN to listOf(RegionalRelicId.MIRE_REED_TALISMAN, RegionalRelicId.CINDERHEART_ASH),
            HeroClassId.BERSERKER to listOf(RegionalRelicId.FROSTFEATHER_SEAL, RegionalRelicId.SOVEREIGNS_SEAL),
        )
        for ((hero, relics) in classBuilds) {
            val engine = newEngine(315 + hero.ordinal)
            engine.setHeroClass(hero)
            engine.startNewRun(RegionId.KARA_ORMAN)
            relics.forEach { engine.regionalRelicSystem.applyRelic(it, engine.player) }
            engine.syncRegionalRelicModifiers()
            engine.player.isMoving = true
            repeat(30) { engine.step(0.05f) }
            assertTrue(engine.player.hp.isFinite() && engine.player.maxHp.isFinite())
            assertTrue(engine.classAbilityController.emanetAreaDamageMult.isFinite())
            assertTrue(engine.classAbilityController.emanetDurationMult.isFinite())
            assertTrue(engine.weaponManager.emanetProjectileDamageMult.isFinite())
        }
    }

    // 16. HUD inventory badges handle 0, 1, 4, and 8 relics
    @Test
    fun test16_hudInventorySupportsZeroOneFourEightRelics() {
        val sys = RegionalRelicSystem(Random(316))
        assertTrue("0 relics returns empty list", sys.buildBadges().isEmpty())

        sys.applyRelic(RegionalRelicId.IRON_MAW_TALON)
        assertEquals(1, sys.buildBadges().size)

        listOf(
            RegionalRelicId.FROSTFEATHER_SEAL,
            RegionalRelicId.CRIMSON_STEPPE_BRAND,
            RegionalRelicId.SHADOW_OATH_CUP,
        ).forEach { sys.applyRelic(it) }
        assertEquals(4, sys.buildBadges().size)

        RegionalRelicId.entries.forEach { sys.setRankForTest(it, 2) }
        val eight = sys.buildBadges()
        assertEquals(8, eight.size)
        assertTrue(eight.all { it.rank == 2 })
    }

    // 17. Relic overlay / pause freezes background combat input & timers
    @Test
    fun test17_relicOverlayAndPauseFreezeCombatSimulation() {
        val engine = newEngine(317)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(engine.triggerRegionalRelicDraft())
        val elapsed0 = engine.elapsedSeconds
        val x0 = engine.player.x
        engine.moveInputX = 1f
        repeat(20) { engine.step(0.05f) }
        assertEquals(elapsed0, engine.elapsedSeconds, 0.0001f)
        assertEquals(x0, engine.player.x, 0.0001f)
        assertFalse("Skill cannot fire in RELIC_SELECT", engine.activateClassSkill())
    }

    // 18. Run reset clears relic ranks, timers, AND WeaponManager.emanet* scalars
    @Test
    fun test18_runResetClearsRelicsTimersAndWeaponManagerModifiers() {
        val engine = newEngine(318)
        engine.startNewRun(RegionId.KARA_ORMAN)
        RegionalRelicId.entries.forEach { engine.regionalRelicSystem.setRankForTest(it, 3, engine.player) }
        engine.syncRegionalRelicModifiers()
        engine.player.isMoving = true
        engine.regionalRelicSystem.update(2.0f, engine.player)
        engine.regionalRelicSystem.onCritHit()

        engine.weaponManager.reset()
        assertEquals(1f, engine.weaponManager.emanetProjectileDamageMult, 0.0001f)
        assertEquals(1f, engine.weaponManager.emanetProjectileSpeedMult, 0.0001f)
        assertEquals(1f, engine.weaponManager.emanetAreaDamageMult, 0.0001f)
        assertEquals(1f, engine.weaponManager.emanetDurationMult, 0.0001f)
        assertEquals(1f, engine.weaponManager.emanetBurnDamageMult, 0.0001f)
        assertEquals(0f, engine.weaponManager.emanetBurnDurationBonus, 0.0001f)
        assertEquals(0f, engine.weaponManager.emanetDistantDamageBonus, 0.0001f)
        assertEquals(1f, engine.weaponManager.emanetEliteBossDamageMult, 0.0001f)

        engine.returnToMenu()
        assertEquals(0, engine.regionalRelicSystem.ownedRelicCount)
        assertEquals(0, engine.regionalRelicSystem.momentumStacks)
        assertEquals(0f, engine.regionalRelicSystem.furyPulseTimer, 0.0001f)
        assertEquals(1f, engine.classAbilityController.emanetAreaDamageMult, 0.0001f)
        assertEquals(1f, engine.classAbilityController.emanetDurationMult, 0.0001f)
    }

    // 19. Pause / resume preserves relic ranks and volatile timers
    @Test
    fun test19_pauseResumePreservesRelicStateAndTimers() {
        val engine = newEngine(319)
        engine.startNewRun(RegionId.BUZUL_YAYLASI)
        engine.regionalRelicSystem.setRankForTest(RegionalRelicId.FROSTFEATHER_SEAL, 2, engine.player)
        engine.regionalRelicSystem.setRankForTest(RegionalRelicId.CRIMSON_STEPPE_BRAND, 2, engine.player)
        engine.syncRegionalRelicModifiers()
        engine.player.isMoving = true
        engine.regionalRelicSystem.update(1.5f, engine.player)
        engine.regionalRelicSystem.onCritHit()
        val stacksBefore = engine.regionalRelicSystem.momentumStacks
        val furyBefore = engine.regionalRelicSystem.furyPulseTimer

        engine.pause()
        repeat(10) { engine.step(0.05f) }
        engine.resume()

        assertEquals(stacksBefore, engine.regionalRelicSystem.momentumStacks)
        assertEquals(furyBefore, engine.regionalRelicSystem.furyPulseTimer, 0.0001f)
        assertEquals(2, engine.regionalRelicSystem.getRank(RegionalRelicId.FROSTFEATHER_SEAL))
    }

    // 20. Long-run relic simulation stays finite and bounded
    @Test
    fun test20_longRunRelicSimulationStaysFiniteAndBounded() {
        val sys = RegionalRelicSystem(Random(320))
        val player = PlayerEntity().apply { hp = 100f; maxHp = 100f }
        RegionalRelicId.entries.forEach { sys.setRankForTest(it, 3, player) }
        for (i in 0 until 5000) {
            player.isMoving = (i / 40) % 2 == 0
            sys.update(0.016f, player)
            if (i % 90 == 0) sys.onCritHit()
            if (i % 120 == 0) sys.onCloseRangeKill(5000f, player)
            assertTrue(sys.momentumStacks in 0..RegionalRelicCaps.MOMENTUM_STACK_MAX)
            assertTrue(sys.furyPulseTimer in 0f..RegionalRelicCaps.FURY_PULSE_DURATION_SEC)
            assertTrue(player.emanetMomentumSpeedBonus.isFinite())
            assertTrue(player.emanetDodgeMitigationPct.isFinite())
            assertTrue(player.hp.isFinite() && player.hp <= player.maxHp)
        }
    }

    // 21. Audio invariants remain intact
    @Test
    fun test21_audioAndSafetyInvariantsIntact() {
        assertEquals(8, SoftwareAudioMixer.DEFAULT_MAX_VOICES)
        val silent = SilentSoundPlayer()
        assertFalse(silent.isMusicEnabled)
        assertTrue(abs(RegionalRelicCaps.CLOSE_RANGE_DIST_SQ - 140f * 140f) < 0.01f)
        assertTrue(abs(RegionalRelicCaps.DISTANT_TARGET_DIST_SQ - 160f * 160f) < 0.01f)
    }

    // 22. Existing boss defeat & STAGE_CLEAR flow remains accurate across normal picks
    @Test
    fun test22_bossDefeatAndStageClearFlowRemainsAccurate() {
        val engine = newEngine(322)
        var clears = 0
        engine.setCallbacks(onGameOver = { _, _, _ -> }, onLevelUp = {}, onStageClear = { clears++ })
        defeatBossAndReachRelicDraft(engine, RegionId.KARA_ORMAN)
        assertEquals(GamePhase.RELIC_SELECT, engine.phase)
        val pick = engine.pendingRelicChoices.first { it.isRegionSignature }
        assertEquals(RegionalRelicId.IRON_MAW_TALON, pick.relicId)
        assertTrue(engine.selectRegionalRelic(pick))
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, clears)
        assertEquals(1, engine.regionalRelicSystem.getRank(RegionalRelicId.IRON_MAW_TALON))
        assertTrue(engine.advanceToNextStage())
        assertEquals(2, engine.currentStage)
    }
}
