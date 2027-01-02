package com.example.ergenekon

import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.SlashEffect
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.emanet.RegionalRelicCaps
import com.example.ergenekon.engine.emanet.RegionalRelicCatalog
import com.example.ergenekon.engine.emanet.RegionalRelicIconKind
import com.example.ergenekon.engine.emanet.RegionalRelicId
import com.example.ergenekon.engine.emanet.RegionalRelicRarity
import com.example.ergenekon.engine.emanet.RegionalRelicSystem
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Phase 29 test suite verifying all 8 Regional Relics (Bölgesel Emanetler):
 * catalog integrity, unique draft rolling, max-rank/fallback behavior,
 * single-choice lockout, pause/resume/stage-advance persistence, run resets,
 * class/weapon synergies, safety clamps, and boss defeat → relic draft → stage clear flow.
 */
class Phase29RegionalRelicsTest {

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

    private fun newEngine(seed: Int = 2929): GameEngine =
        GameEngine(soundEngine = SilentSoundPlayer(), random = Random(seed))

    private fun defeatBossAndReachRelicDraft(engine: GameEngine, region: RegionId) {
        engine.startNewRun(startRegion = region)
        engine.spawnStageBoss()
        val boss = engine.enemyPool.active.first { it.isBoss }
        boss.hp = 1f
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
        boss.x = engine.player.x + 20f
        boss.y = engine.player.y
        engine.bossController.reset()
        engine.weaponSystem.activeSlashes.toMutableList()
        engine.combatSystem.resolve(
            player = engine.player,
            slashes = listOf(slash),
            enemyPool = engine.enemyPool,
            gemPool = engine.gemPool,
            particlePool = engine.particlePool,
            damageTextPool = engine.damageTextPool,
            experienceSystem = engine.experienceSystem,
            callbacks = engine.javaClass.getDeclaredField("combatCallbacks").let {
                it.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                it.get(engine) as com.example.ergenekon.engine.CombatSystem.CombatCallbacks
            },
        )
        // Step until boss defeat timer completes and draft opens
        repeat(80) {
            if (engine.phase == GamePhase.RELIC_SELECT) return@repeat
            engine.step(0.05f)
        }
    }

    // 1. Exactly 8 relics exist, one mapped to each of the 8 campaign regions
    @Test
    fun catalog_hasEightUniqueRelicsMappedToAllEightRegions() {
        assertEquals(8, RegionalRelicId.entries.size)
        val regions = RegionalRelicId.entries.map { it.regionId }.toSet()
        assertEquals(RegionId.entries.toSet(), regions)
        val titlesTr = RegionalRelicId.entries.map { it.titleTr }.toSet()
        val titlesEn = RegionalRelicId.entries.map { it.titleEn }.toSet()
        val icons = RegionalRelicId.entries.map { it.iconKind }.toSet()
        assertEquals(8, titlesTr.size)
        assertEquals(8, titlesEn.size)
        assertEquals(8, icons.size)
    }

    // 2. Every relic has localized TR/EN name, lore, boss name, rarity, maxRank = 3, and rank 1..3 descriptions
    @Test
    fun catalog_allRelicsHaveValidLocalizedMetadataAndExactEffects() {
        for (relic in RegionalRelicId.entries) {
            assertEquals(RegionalRelicCaps.MAX_RANK, relic.maxRank)
            assertTrue(relic.localizedTitle(true).isNotBlank())
            assertTrue(relic.localizedTitle(false).isNotBlank())
            assertTrue(relic.localizedLore(true).isNotBlank())
            assertTrue(relic.localizedLore(false).isNotBlank())
            assertTrue(relic.localizedBossName(true).isNotBlank())
            assertTrue(relic.localizedBossName(false).isNotBlank())
            assertTrue(relic.rarity.draftWeight > 0)
            assertTrue(relic.iconKind != RegionalRelicIconKind.FALLBACK_TRIBUTE)
            for (rank in 1..3) {
                val tr = RegionalRelicCatalog.effectDescription(relic, rank, true)
                val en = RegionalRelicCatalog.effectDescription(relic, rank, false)
                assertTrue("$relic rank $rank TR blank", tr.isNotBlank())
                assertTrue("$relic rank $rank EN blank", en.isNotBlank())
            }
        }
    }

    // 3. Draft rolls up to 3 strictly distinct options including preferred region signature
    @Test
    fun draft_rollsThreeUniqueChoicesAndIncludesRegionSignature() {
        val sys = RegionalRelicSystem(Random(42))
        val choices = sys.rollDraftChoices(preferredRegion = RegionId.BUZUL_YAYLASI, count = 3)
        assertEquals(3, choices.size)
        val ids = choices.mapNotNull { it.relicId }.toSet()
        assertEquals(3, ids.size)
        assertTrue(ids.contains(RegionalRelicId.FROSTFEATHER_SEAL))
        assertTrue(choices.first().isRegionSignature)
    }

    // 4. Draft never offers maxed relics
    @Test
    fun draft_neverOffersMaxedRelics() {
        val sys = RegionalRelicSystem(Random(77))
        sys.setRankForTest(RegionalRelicId.IRON_MAW_TALON, 3)
        sys.setRankForTest(RegionalRelicId.FROSTFEATHER_SEAL, 3)
        repeat(20) {
            val choices = sys.rollDraftChoices(preferredRegion = RegionId.KARA_ORMAN, count = 3)
            val ids = choices.mapNotNull { it.relicId }
            assertFalse(ids.contains(RegionalRelicId.IRON_MAW_TALON))
            assertFalse(ids.contains(RegionalRelicId.FROSTFEATHER_SEAL))
            assertEquals(ids.size, ids.toSet().size)
        }
    }

    // 5. Draft shrinks cleanly when fewer than 3 upgradeable relics remain
    @Test
    fun draft_shrinksSafelyWhenFewerThanThreeRelicsRemain() {
        val sys = RegionalRelicSystem(Random(99))
        RegionalRelicId.entries.drop(2).forEach { sys.setRankForTest(it, 3) }
        val choices = sys.rollDraftChoices(count = 3)
        assertEquals(2, choices.size)
        assertTrue(choices.all { !it.isFallback && it.nextRank <= 3 })
    }

    // 6. Fallback tribute offered when all 8 relics are maxed at rank 3
    @Test
    fun draft_returnsFallbackTributeWhenAllEightMaxed() {
        val sys = RegionalRelicSystem(Random(11))
        RegionalRelicId.entries.forEach { sys.setRankForTest(it, 3) }
        assertFalse(sys.hasUpgradeableRelics())
        val choices = sys.rollDraftChoices(preferredRegion = RegionId.ERLIKIN_TAHTI, count = 3)
        assertEquals(1, choices.size)
        assertTrue(choices.first().isFallback)
        assertEquals(RegionalRelicCaps.FALLBACK_OPTION_ID, choices.first().id)
    }

    // 7. Ranks strictly cap at 3 even on repeated applyRelic calls
    @Test
    fun applyRelic_capsStrictlyAtRankThree() {
        val sys = RegionalRelicSystem(Random(1))
        val player = PlayerEntity()
        assertTrue(sys.applyRelic(RegionalRelicId.CINDERHEART_ASH, player))
        assertTrue(sys.applyRelic(RegionalRelicId.CINDERHEART_ASH, player))
        assertTrue(sys.applyRelic(RegionalRelicId.CINDERHEART_ASH, player))
        assertFalse(sys.applyRelic(RegionalRelicId.CINDERHEART_ASH, player))
        assertEquals(3, sys.getRank(RegionalRelicId.CINDERHEART_ASH))
    }

    // 8. Iron Maw Talon boosts close-range damage & heals on close kill with 1.2s cooldown
    @Test
    fun ironMawTalon_boostsCloseRangeDamageAndEnforcesKillHealCooldown() {
        val sys = RegionalRelicSystem(Random(2))
        val player = PlayerEntity().apply { hp = 50f; maxHp = 100f }
        sys.applyRelic(RegionalRelicId.IRON_MAW_TALON, player)

        val closeMult = sys.computeHitDamageMultiplier(100f * 100f, isElite = false, isBoss = false)
        val farMult = sys.computeHitDamageMultiplier(200f * 200f, isElite = false, isBoss = false)
        assertEquals(1.14f, closeMult, 0.001f)
        assertEquals(1.0f, farMult, 0.001f)

        val healedFirst = sys.onCloseRangeKill(90f * 90f, player)
        val healedSecondImmediate = sys.onCloseRangeKill(90f * 90f, player)
        assertEquals(1f, healedFirst, 0.01f)
        assertEquals(0f, healedSecondImmediate, 0.01f)

        sys.update(1.25f, player)
        val healedAfterCd = sys.onCloseRangeKill(90f * 90f, player)
        assertEquals(1f, healedAfterCd, 0.01f)
    }

    // 9. Frostfeather Seal builds 3 momentum stacks while moving and decays when still
    @Test
    fun frostfeatherSeal_buildsAndDecaysMomentumStacks() {
        val sys = RegionalRelicSystem(Random(3))
        val player = PlayerEntity().apply { isMoving = true }
        sys.applyRelic(RegionalRelicId.FROSTFEATHER_SEAL, player)

        sys.update(1.25f, player)
        assertEquals(3, sys.momentumStacks)
        assertEquals(0.06f, player.emanetMomentumSpeedBonus, 0.001f)
        assertEquals(0.05f, player.emanetDodgeMitigationPct, 0.001f)

        player.isMoving = false
        sys.update(0.40f, player)
        assertEquals(2, sys.momentumStacks)
    }

    // 10. Crimson Steppe Brand grants crit chance and non-stacking Fury Pulse attack speed
    @Test
    fun crimsonSteppeBrand_triggersAndRefreshesNonStackingFuryPulse() {
        val sys = RegionalRelicSystem(Random(4))
        val player = PlayerEntity()
        sys.applyRelic(RegionalRelicId.CRIMSON_STEPPE_BRAND, player)
        assertEquals(0.07f, sys.modifiers.critChanceBonus, 0.001f)
        assertEquals(1f, sys.activeAttackCooldownMultiplier(), 0.001f)

        assertTrue(sys.onCritHit())
        assertEquals(2.5f, sys.furyPulseTimer, 0.001f)
        assertTrue(sys.activeAttackCooldownMultiplier() < 0.92f)

        sys.update(1.0f, player)
        assertTrue(sys.onCritHit())
        assertEquals(2.5f, sys.furyPulseTimer, 0.001f) // refreshed, not stacked
    }

    // 11. Shadow Oath Cup adds Max HP/armor/mitigation with speed penalty, applied once per recompute
    @Test
    fun shadowOathCup_appliesDeltaHpOnceAndEnforcesSpeedTradeOff() {
        val sys = RegionalRelicSystem(Random(5))
        val player = PlayerEntity().apply { maxHp = 100f; hp = 100f }
        sys.applyRelic(RegionalRelicId.SHADOW_OATH_CUP, player)
        assertEquals(135f, player.maxHp, 0.01f)
        assertEquals(2f, player.emanetArmorBonus, 0.01f)
        assertEquals(0.08f, player.emanetMitigationPct, 0.001f)
        assertEquals(0.05f, player.emanetSpeedPenalty, 0.001f)

        // Repeated recomputations must never inflate maxHp infinitely
        repeat(10) { sys.recompute(player) }
        assertEquals(135f, player.maxHp, 0.01f)

        sys.resetRun(player)
        assertEquals(100f, player.maxHp, 0.01f)
        assertEquals(0f, player.emanetArmorBonus, 0.001f)
        assertEquals(0f, player.emanetSpeedPenalty, 0.001f)
    }

    // 12. Cinderheart Ash empowers burn damage, duration, and slash ignite ratio
    @Test
    fun cinderheartAsh_scalesBurnAndAppliesSlashIgnite() {
        val sys = RegionalRelicSystem(Random(6))
        val player = PlayerEntity()
        sys.setRankForTest(RegionalRelicId.CINDERHEART_ASH, 3, player)
        assertEquals(1.65f, sys.modifiers.burnDamageMult, 0.001f)
        assertEquals(1.8f, sys.modifiers.burnDurationBonus, 0.001f)
        assertEquals(0.35f, sys.modifiers.slashIgniteRatio, 0.001f)
    }

    // 13. Mire Reed Talisman grants Spirit Shield floor and faster recharge even without blessing
    @Test
    fun mireReedTalisman_providesSpiritShieldFloorAndFasterRecharge() {
        val engine = newEngine(13)
        engine.startNewRun(RegionId.UNUTULMUS_BATAKLIK)
        assertEquals(0f, engine.player.spiritShieldMaxHp, 0.001f)

        engine.regionalRelicSystem.applyRelic(RegionalRelicId.MIRE_REED_TALISMAN, engine.player)
        engine.syncRegionalRelicModifiers()
        assertEquals(15f, engine.player.spiritShieldMaxHp, 0.01f)
        assertTrue(engine.blessingSystem.modifiers.spiritShieldRechargeSec < 9f)
        assertTrue(engine.weaponManager.emanetAreaDamageMult > 1.15f)
        assertTrue(engine.weaponManager.emanetDurationMult > 1.10f)
    }

    // 14. Sky Arrow Rune buffs projectile damage/speed and distant target multiplier
    @Test
    fun skyArrowRune_boostsProjectilesAndDistantHitsOnly() {
        val sys = RegionalRelicSystem(Random(8))
        val player = PlayerEntity()
        sys.applyRelic(RegionalRelicId.SKY_ARROW_RUNE, player)
        assertEquals(1.16f, sys.modifiers.projectileDamageMult, 0.001f)
        assertEquals(1.10f, sys.modifiers.projectileSpeedMult, 0.001f)

        assertEquals(1.0f, sys.computeHitDamageMultiplier(120f * 120f, false, false), 0.001f)
        assertEquals(1.12f, sys.computeHitDamageMultiplier(200f * 200f, false, false), 0.001f)
    }

    // 15. Sovereign's Seal amplifies Elite/Boss damage, heals & trims cooldown on elite kill
    @Test
    fun sovereignsSeal_empowersBossDamageAndTrimsSkillCooldownOnEliteKill() {
        val engine = newEngine(15)
        engine.startNewRun(RegionId.ERLIKIN_TAHTI)
        engine.regionalRelicSystem.applyRelic(RegionalRelicId.SOVEREIGNS_SEAL, engine.player)
        engine.syncRegionalRelicModifiers()

        val normalMult = engine.regionalRelicSystem.computeHitDamageMultiplier(50f * 50f, false, false)
        val eliteMult = engine.regionalRelicSystem.computeHitDamageMultiplier(50f * 50f, true, false)
        val bossMult = engine.regionalRelicSystem.computeHitDamageMultiplier(50f * 50f, false, true)
        assertEquals(1.0f, normalMult, 0.001f)
        assertEquals(1.15f, eliteMult, 0.001f)
        assertEquals(1.15f, bossMult, 0.001f)

        engine.player.hp = 50f
        assertTrue(engine.activateClassSkill())
        val cdBefore = engine.classSkillHudSnapshot().cooldownRemaining
        assertTrue(cdBefore > 1.2f)
        val healed = engine.regionalRelicSystem.onEliteKilled(engine.player, engine.classAbilityController)
        assertTrue(healed > 0f)
        val cdAfter = engine.classSkillHudSnapshot().cooldownRemaining
        assertEquals(cdBefore - 1.2f, cdAfter, 0.05f)
    }

    // 16. All 4 hero classes can equip and sync Regional Relics safely without NaN/Inf
    @Test
    fun allHeroClasses_syncRegionalRelicsWithoutInvalidValues() {
        for (hero in HeroClassId.entries) {
            val engine = newEngine(20 + hero.ordinal)
            engine.setHeroClass(hero)
            engine.startNewRun(RegionId.KARA_ORMAN)
            RegionalRelicId.entries.forEach { engine.regionalRelicSystem.applyRelic(it, engine.player) }
            engine.syncRegionalRelicModifiers()
            engine.regionalRelicSystem.update(0.05f, engine.player)
            engine.player.update(0.05f, 1f, 0f)

            assertTrue(engine.player.x.isFinite() && engine.player.y.isFinite())
            assertTrue(engine.player.maxHp.isFinite() && engine.player.maxHp > 0f)
            assertTrue(engine.weaponManager.emanetProjectileDamageMult.isFinite())
            assertTrue(engine.weaponManager.emanetAreaDamageMult.isFinite())
            assertTrue(engine.weaponManager.emanetBurnDamageMult.isFinite())
            assertTrue(engine.weaponManager.emanetEliteBossDamageMult.isFinite())
        }
    }

    // 17. Post-boss draft pauses simulation, prevents double selection, then clears stage cleanly
    @Test
    fun bossDefeatFlow_opensRelicDraftEnforcesSingleChoiceThenStageClear() {
        val engine = newEngine(17)
        var stageClearCount = 0
        var relicDraftCount = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { stageClearCount++ },
            onRelicSelect = { relicDraftCount++ },
        )

        defeatBossAndReachRelicDraft(engine, RegionId.KARA_ORMAN)
        assertEquals(GamePhase.RELIC_SELECT, engine.phase)
        assertEquals(1, relicDraftCount)
        assertEquals(0, stageClearCount)
        assertEquals(3, engine.pendingRelicChoices.size)

        val elapsedBefore = engine.elapsedSeconds
        repeat(10) { engine.step(0.05f) }
        assertEquals("Simulation must stay frozen in RELIC_SELECT", elapsedBefore, engine.elapsedSeconds, 0.0001f)

        val firstChoice = engine.pendingRelicChoices.first()
        assertTrue(engine.selectRegionalRelic(firstChoice))
        assertFalse("Second selection must be rejected", engine.selectRegionalRelic(firstChoice))
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, stageClearCount)
        assertEquals(1, engine.regionalRelicSystem.ownedRelicCount)
    }

    // 18. Pause/resume & advanceToNextStage preserve collected relics; startNewRun & returnToMenu reset them
    @Test
    fun persistenceRules_preserveAcrossStageAdvanceAndResetOnNewRunOrMenu() {
        val engine = newEngine(18)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.regionalRelicSystem.applyRelic(RegionalRelicId.IRON_MAW_TALON, engine.player)
        engine.syncRegionalRelicModifiers()

        engine.pause()
        engine.resume()
        assertEquals(1, engine.regionalRelicSystem.getRank(RegionalRelicId.IRON_MAW_TALON))

        assertTrue(engine.advanceToNextStage())
        assertEquals(2, engine.currentStage)
        assertEquals(1, engine.regionalRelicSystem.getRank(RegionalRelicId.IRON_MAW_TALON))

        engine.returnToMenu()
        assertEquals(0, engine.regionalRelicSystem.ownedRelicCount)
        assertTrue(engine.pendingRelicChoices.isEmpty())

        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.regionalRelicSystem.applyRelic(RegionalRelicId.SKY_ARROW_RUNE, engine.player)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertEquals(0, engine.regionalRelicSystem.ownedRelicCount)
    }

    // 19. Fallback tribute heals 50% max HP and grants bonus XP cleanly when all 8 relics are maxed
    @Test
    fun fallbackTribute_healsAndGrantsXpWhenAllRelicsMaxed() {
        val engine = newEngine(19)
        var stageClearCount = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onStageClear = { stageClearCount++ },
        )
        engine.startNewRun(RegionId.ERLIKIN_TAHTI)
        RegionalRelicId.entries.forEach { engine.regionalRelicSystem.setRankForTest(it, 3, engine.player) }
        engine.player.hp = engine.player.maxHp * 0.25f
        val xpBefore = engine.experienceSystem.totalXpEarned
        val hpBefore = engine.player.hp

        assertTrue(engine.triggerRegionalRelicDraft())
        assertEquals(GamePhase.RELIC_SELECT, engine.phase)
        assertEquals(1, engine.pendingRelicChoices.size)
        val fallback = engine.pendingRelicChoices.first()
        assertTrue(fallback.isFallback)

        assertTrue(engine.selectRegionalRelic(fallback))
        var levelUpsPresented = 0
        while (engine.phase == GamePhase.LEVEL_UP) {
            levelUpsPresented++
            assertTrue(engine.pendingChoices.isNotEmpty())
            engine.selectUpgrade(engine.pendingChoices.first())
            if (engine.phase == GamePhase.BLESSING_SELECT) {
                engine.selectBlessing(engine.pendingBlessingChoices.first())
            }
        }
        assertTrue("Fallback 180 XP at level 1 must present queued level-ups", levelUpsPresented > 0)
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertEquals(1, stageClearCount)
        assertTrue(engine.player.hp > hpBefore)
        assertTrue(engine.experienceSystem.totalXpEarned >= xpBefore + RegionalRelicCaps.FALLBACK_XP_BONUS.toInt())
    }

    // 20. HUD badges list reflects exact owned relics & ranks; player speed/mitigation remain safely clamped
    @Test
    fun hudBadgesAndClamps_remainBoundedUnderExtremeStacking() {
        val sys = RegionalRelicSystem(Random(20))
        val player = PlayerEntity().apply { hp = 100f; maxHp = 100f; damageMitigationPct = 0.45f }
        RegionalRelicId.entries.forEach { sys.setRankForTest(it, 3, player) }
        player.isMoving = true
        sys.update(2.0f, player)

        val badges = sys.buildBadges()
        assertEquals(8, badges.size)
        assertTrue(badges.all { it.rank == 3 })

        // Extreme mitigation must still deal >= 1 damage and never turn negative/heal
        val hpBefore = player.hp
        assertTrue(player.takeDamage(10f))
        assertTrue(player.hp < hpBefore)
        assertTrue(player.hp >= 0f)

        // Speed must stay clamped inside PlayerEntity bounds (85..440)
        player.update(0.1f, 1f, 0f)
        val speed = kotlin.math.hypot(player.vx, player.vy)
        assertTrue(speed in 85f..440f)
        assertNotNull(RegionalRelicRarity.LEGENDARY.accentColor)
    }
}
