package com.example.ergenekon

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.classes.ClassEffectiveModifiers
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.ClassMasterySystem
import com.example.ergenekon.engine.classes.ClassSkillId
import com.example.ergenekon.engine.classes.HeroClassCaps
import com.example.ergenekon.engine.classes.HeroClassCatalog
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.meta.AchievementCatalog
import com.example.ergenekon.meta.AchievementId
import com.example.ergenekon.meta.AchievementStatus
import com.example.ergenekon.meta.MetaProgressionEngine
import com.example.ergenekon.meta.MetaProgressionState
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.renderer.PixelSpriteAtlas
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase13ClassSystemTest {

    private class SilentSound : SoundPlayer {
        override var isEnabled: Boolean = false
        override var isMusicEnabled: Boolean = false
        override fun setMusicContext(inBattle: Boolean) {}
        override fun playSlash() {}
        override fun playHit() {}
        override fun playCritHit() {}
        override fun playComboMilestone(tier: Int) {}
        override fun playKill() {}
        override fun playXp() {}
        override fun playLevelUp() {}
        override fun playHurt() {}
        override fun playButton() {}
        override fun playArrowLaunch() {}
        override fun playArrowImpact() {}
        override fun playLightning() {}
        override fun playSpectralChain() {}
        override fun playAxeImpact() {}
        override fun playChestOpen() {}
        override fun playEvolution() {}
        override fun playBossHorn() {}
        override fun playStageClear() {}
        override fun playBossPhaseShift() {}
        override fun playBossChargeWarn() {}
        override fun playBossChargeImpact() {}
        override fun playBossShockwave() {}
        override fun playBossPounce() {}
        override fun playBossDefeat() {}
        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    private lateinit var context: Context
    private lateinit var application: Application

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        context = application
        context.getSharedPreferences("ergenekon_son_alp_save", Context.MODE_PRIVATE)
            .edit(commit = true) { clear() }
    }

    @Test
    fun allFourClassesHaveCompleteLocalizedCatalogAndMasteryTrees() {
        assertEquals(4, HeroClassCatalog.classes.size)
        val allUpgradeIds = HashSet<String>()
        for (def in HeroClassCatalog.classes) {
            assertTrue(def.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayName(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayRole(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayRole(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayDesc(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayDesc(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayPassiveName(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayPassiveName(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayPassiveDesc(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayPassiveDesc(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayUnlockCondition(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayUnlockCondition(AppLanguage.TR).isNotBlank())
            assertTrue(def.skill.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(def.skill.displayName(AppLanguage.TR).isNotBlank())
            assertTrue(def.skill.cooldownSec > 0f)
            assertEquals(15, def.masteryUpgrades.size)
            for (lvl in 1..5) {
                val opts = def.upgradesForLevel(lvl)
                assertEquals(3, opts.size)
                for (opt in opts) {
                    assertTrue("Duplicate upgrade id ${opt.id}", allUpgradeIds.add(opt.id))
                    assertTrue(opt.displayName(AppLanguage.EN).isNotBlank())
                    assertTrue(opt.displayName(AppLanguage.TR).isNotBlank())
                }
            }
        }
        assertEquals(60, allUpgradeIds.size)
    }

    @Test
    fun pixelSpriteAtlasProvidesDistinctSpritesForAllFourClasses() {
        val atlas = PixelSpriteAtlas()
        val w = atlas.heroSprites(HeroClassId.WARRIOR)
        val a = atlas.heroSprites(HeroClassId.ARCHER)
        val s = atlas.heroSprites(HeroClassId.SHAMAN)
        val b = atlas.heroSprites(HeroClassId.BERSERKER)
        assertNotEquals(w.idle, a.idle)
        assertNotEquals(w.idle, s.idle)
        assertNotEquals(w.idle, b.idle)
        assertNotEquals(a.idle, s.idle)
        assertNotEquals(a.idle, b.idle)
        assertNotEquals(s.idle, b.idle)
        assertEquals(16, w.idle.width)
        assertEquals(16, a.idle.width)
        assertEquals(16, s.idle.width)
        assertEquals(16, b.idle.width)
    }

    @Test
    fun unlockRulesKeepWarriorOpenAndGateOthersProperly() {
        val fresh = ClassMasterySystem.computeUnlockedClasses(
            existingUnlocked = emptySet(),
            meta = MetaProgressionState(),
            completedRegionCodes = emptySet(),
        )
        assertEquals(setOf(HeroClassId.WARRIOR), fresh)

        val after100Kills = ClassMasterySystem.computeUnlockedClasses(
            existingUnlocked = fresh,
            meta = MetaProgressionState(lifetimeKills = 100),
            completedRegionCodes = emptySet(),
        )
        assertTrue(after100Kills.contains(HeroClassId.ARCHER))
        assertFalse(after100Kills.contains(HeroClassId.SHAMAN))
        assertFalse(after100Kills.contains(HeroClassId.BERSERKER))

        val afterEvolved = ClassMasterySystem.computeUnlockedClasses(
            existingUnlocked = after100Kills,
            meta = MetaProgressionState(lifetimeKills = 100, evolvedWeaponIds = setOf("TENGRI_KILICI")),
            completedRegionCodes = emptySet(),
        )
        assertTrue(afterEvolved.contains(HeroClassId.SHAMAN))

        val afterCombo = ClassMasterySystem.computeUnlockedClasses(
            existingUnlocked = afterEvolved,
            meta = MetaProgressionState(highestCombo = 100),
            completedRegionCodes = emptySet(),
        )
        assertTrue(afterCombo.contains(HeroClassId.BERSERKER))

        // Locked class selection is rejected by SaveRepository
        val repo = SaveRepository(context)
        val afterReject = repo.selectHeroClass(HeroClassId.BERSERKER)
        assertEquals(HeroClassId.WARRIOR, afterReject.selectedClassId)
    }

    @Test
    fun classSwitchingDoesNotDoubleStackModifiers() {
        val engine = GameEngine(SilentSound(), Random(7))
        engine.setHeroClass(HeroClassId.WARRIOR)
        engine.startNewRun(RegionId.KARA_ORMAN)
        val warriorHp = engine.player.maxHp

        engine.setHeroClass(HeroClassId.ARCHER)
        engine.startNewRun(RegionId.KARA_ORMAN)
        val archerHp = engine.player.maxHp

        engine.setHeroClass(HeroClassId.WARRIOR)
        engine.startNewRun(RegionId.KARA_ORMAN)
        val warriorHpAgain = engine.player.maxHp

        assertTrue("Warrior should have higher maxHp than Archer", warriorHp > archerHp)
        assertEquals(warriorHp, warriorHpAgain, 0.01f)
    }

    @Test
    fun shieldStrikeDamagesAndStaggersAndRejectsDuplicateActivation() {
        val engine = GameEngine(SilentSound(), Random(11))
        engine.setHeroClass(HeroClassId.WARRIOR)
        engine.startNewRun(RegionId.KARA_ORMAN)

        val enemy = engine.enemyPool.obtain()!!
        enemy.init(1, EnemyType.GULYABANI, engine.player.x + 60f, engine.player.y, 2f)
        val hpBefore = enemy.hp

        assertTrue(engine.activateClassSkill())
        assertTrue("Enemy should take Shield Strike damage", enemy.hp < hpBefore)
        assertTrue("Enemy should be staggered/slowed", enemy.slowTimer > 0f)
        assertFalse("Duplicate activation on cooldown must fail", engine.activateClassSkill())
        assertTrue(engine.classAbilityController.cooldownRemaining > 0f)
    }

    @Test
    fun eagleShotPiercesMultipleTargetsAndRespectsCooldown() {
        val engine = GameEngine(SilentSound(), Random(12))
        engine.setHeroClass(HeroClassId.ARCHER)
        engine.startNewRun(RegionId.KARA_ORMAN)

        val e1 = engine.enemyPool.obtain()!!
        e1.init(10, EnemyType.GULYABANI, engine.player.x + 80f, engine.player.y, 1.5f)
        val e2 = engine.enemyPool.obtain()!!
        e2.init(11, EnemyType.GULYABANI, engine.player.x + 180f, engine.player.y, 1.5f)
        val hp1 = e1.hp
        val hp2 = e2.hp

        assertTrue(engine.activateClassSkill())
        assertTrue(engine.classAbilityController.eagleArrowActive)
        repeat(15) { engine.step(0.04f) }

        assertTrue("First enemy should be hit by piercing Eagle Shot", e1.hp < hp1)
        assertTrue("Second enemy behind first should also be pierced", e2.hp < hp2)
    }

    @Test
    fun spiritCirclePersistsAppliesPulseAndBloodRushClampsToArena() {
        val engine = GameEngine(SilentSound(), Random(13))
        engine.setHeroClass(HeroClassId.SHAMAN)
        engine.startNewRun(RegionId.KARA_ORMAN)
        val e = engine.enemyPool.obtain()!!
        e.init(20, EnemyType.GULYABANI, engine.player.x + 40f, engine.player.y, 1.5f)
        val hpBefore = e.hp

        assertTrue(engine.activateClassSkill())
        assertTrue(engine.classAbilityController.spiritCircleActive)
        repeat(20) { engine.step(0.05f) }
        assertTrue("Spirit Circle should damage enemy inside ring", e.hp < hpBefore)

        // Blood Rush near right wall stays inside arena bounds
        engine.setHeroClass(HeroClassId.BERSERKER)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.player.x = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 10f
        engine.moveInputX = 1f
        engine.moveInputY = 0f
        assertTrue(engine.activateClassSkill())
        repeat(10) { engine.step(0.04f) }
        assertTrue(
            "Player must stay inside arena after Blood Rush",
            engine.player.x <= GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS + 1f,
        )
    }

    @Test
    fun activeSkillFreezesDuringPauseAndCannotTriggerWhenPaused() {
        val engine = GameEngine(SilentSound(), Random(14))
        engine.setHeroClass(HeroClassId.WARRIOR)
        engine.startNewRun(RegionId.KARA_ORMAN)
        assertTrue(engine.activateClassSkill())
        val cdBefore = engine.classAbilityController.cooldownRemaining

        engine.pause()
        assertFalse(engine.activateClassSkill())
        repeat(20) { engine.step(0.05f) }
        assertEquals(cdBefore, engine.classAbilityController.cooldownRemaining, 0.0001f)

        engine.resume()
        engine.step(0.05f)
        assertTrue(engine.classAbilityController.cooldownRemaining < cdBefore)
    }

    @Test
    fun activeSkillRespectsBossImmunityAndShieldAbsorption() {
        val engine = GameEngine(SilentSound(), Random(15))
        engine.setHeroClass(HeroClassId.WARRIOR)
        engine.startNewRun(RegionId.KARA_ORMAN)

        val boss = engine.enemyPool.obtain()!!
        boss.initAsBoss(
            nextId = 999,
            stageDef = engine.currentStageDef,
            spawnX = engine.player.x + 40f,
            spawnY = engine.player.y,
        )
        val hpBefore = boss.hp

        // Simulate invulnerable boss phase
        engine.classAbilityController.bossIgnoreDamage = { it.isBoss }
        assertTrue(engine.activateClassSkill())
        assertEquals(hpBefore, boss.hp, 0.001f)

        // Reset cooldown & verify shield absorption intercepts full damage
        engine.classAbilityController.reset(HeroClassId.WARRIOR)
        engine.classAbilityController.bossIgnoreDamage = { false }
        var absorbed = 0f
        engine.classAbilityController.bossShieldAbsorb = { _, dmg ->
            absorbed += dmg
            0f
        }
        assertTrue(engine.activateClassSkill())
        assertTrue("Shield must absorb Shield Strike damage", absorbed > 0f)
        assertEquals(hpBefore, boss.hp, 0.001f)
    }

    @Test
    fun allFourClassPassivesEnforceHardCaps() {
        val engine = GameEngine(SilentSound(), Random(16))

        // Warrior: +0.5 armor per elite, capped at 3.0
        engine.setHeroClass(HeroClassId.WARRIOR)
        engine.startNewRun(RegionId.KARA_ORMAN)
        repeat(15) { engine.classAbilityController.onEliteDefeated(engine.player) }
        assertEquals(3.0f, engine.player.warriorEliteArmorBonus, 0.001f)

        // Archer: consecutive hit crit bonus capped at 0.16
        engine.setHeroClass(HeroClassId.ARCHER)
        engine.startNewRun(RegionId.KARA_ORMAN)
        repeat(10) { engine.classAbilityController.onArcherHitTarget(42) }
        assertEquals(0.16f, engine.classAbilityController.archerBonusCrit(), 0.001f)
        engine.classAbilityController.onArcherHitTarget(99)
        assertEquals(1, engine.classAbilityController.archerFocusStacks)

        // Shaman: XP crystal heal respects cooldown
        engine.setHeroClass(HeroClassId.SHAMAN)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.player.hp = 20f
        var healed = false
        repeat(80) {
            val prev = engine.player.hp
            engine.classAbilityController.onXpGemCollected(engine.player, engine.classModifiers, engine.damageTextPool)
            if (engine.player.hp > prev) healed = true
        }
        assertTrue("Shaman passive should eventually heal on XP gems", healed)
        val afterFirstHeal = engine.player.hp
        // Immediate follow-up gems must respect 6s cooldown
        repeat(40) {
            engine.classAbilityController.onXpGemCollected(engine.player, engine.classModifiers, engine.damageTextPool)
        }
        assertEquals(afterFirstHeal, engine.player.hp, 0.001f)

        // Berserker: low HP rage multiplier capped at rageBonusCap
        engine.setHeroClass(HeroClassId.BERSERKER)
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.player.hp = 1f
        val rageMult = engine.classAbilityController.berserkerRageMultiplier(engine.player, engine.classModifiers)
        assertTrue(rageMult > 1.25f)
        assertTrue(rageMult <= 1f + engine.classModifiers.rageBonusCap + 0.001f)
    }

    @Test
    fun masteryXpCurveExactOnceTokenAndSaveMigrationWorkSafely() {
        assertEquals(0, ClassMasterySystem.levelForXp(0))
        assertEquals(1, ClassMasterySystem.levelForXp(100))
        assertEquals(2, ClassMasterySystem.levelForXp(250))
        assertEquals(3, ClassMasterySystem.levelForXp(450))
        assertEquals(4, ClassMasterySystem.levelForXp(700))
        assertEquals(5, ClassMasterySystem.levelForXp(1000))

        // Corrupt prefs recovery
        val prefs = context.getSharedPreferences("ergenekon_son_alp_save", Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putString("phase13_selected_class_id", "BOGUS_CLASS")
            putString("phase13_unlocked_class_ids", "WARRIOR,UNKNOWN")
            putString("phase13_class_mastery_xp", "WARRIOR=999999999,ARCHER=-50,BAD")
        }
        val repo = SaveRepository(context)
        val recovered = repo.loadRecord()
        assertEquals(HeroClassId.WARRIOR, recovered.selectedClassId)
        assertTrue(recovered.unlockedClassIds.contains(HeroClassId.WARRIOR))
        assertEquals(ClassMasterySystem.MAX_TOTAL_MASTERY_XP, recovered.classMasteryMap[HeroClassId.WARRIOR]?.xp)
        assertEquals(0, recovered.classMasteryMap[HeroClassId.ARCHER]?.xp ?: 0)

        // Exact-once run token prevents duplicate Mastery XP grant
        val first = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "tok_unique_1",
            timeSeconds = 120,
            kills = 100,
            wave = 4,
            stageCleared = 1,
            elitesKilled = 2,
            bossesDefeated = 1,
            regionsCleared = 1,
            isVictory = true,
            trialCleared = false,
            endlessWaveReached = 0,
        )
        assertTrue(first.masteryXpGranted > 0)
        assertFalse(first.duplicatePrevented)

        val second = repo.recordClassRunProgress(
            classId = HeroClassId.WARRIOR,
            runToken = "tok_unique_1",
            timeSeconds = 120,
            kills = 100,
            wave = 4,
            stageCleared = 1,
            elitesKilled = 2,
            bossesDefeated = 1,
            regionsCleared = 1,
            isVictory = true,
            trialCleared = false,
            endlessWaveReached = 0,
        )
        assertEquals(0, second.masteryXpGranted)
        assertTrue(second.duplicatePrevented)
    }

    @Test
    fun extremeMasteryModifierStackingRespectsHardCaps() {
        val def = HeroClassCatalog.get(HeroClassId.WARRIOR)
        val allPicked = (1..5).associateWith { lvl -> def.upgradesForLevel(lvl).first().id }
        val mods = ClassEffectiveModifiers()
        ClassMasterySystem.computeClassModifiers(
            HeroClassId.WARRIOR,
            ClassMasteryProgress(xp = 1500, level = 5, selectedUpgrades = allPicked),
            mods,
        )
        assertTrue(mods.maxHpMult <= HeroClassCaps.MAX_HP_MULT)
        assertTrue(mods.armorBonus <= HeroClassCaps.MAX_ARMOR_BONUS)
        assertTrue(mods.moveSpeedMult <= HeroClassCaps.MAX_SPEED_MULT)
        assertTrue(mods.critChanceBonus <= HeroClassCaps.MAX_CRIT_BONUS)
        assertTrue(mods.skillDamageMult <= HeroClassCaps.MAX_SKILL_DMG_MULT)
    }

    @Test
    fun phase13AchievementsTotal41AndClaimStrictlyOnce() {
        assertEquals(41, AchievementCatalog.achievements.size)
        val repo = SaveRepository(context)
        // Unlock all 4 classes via region completions
        repo.recordRegionCleared(RegionId.KARA_ORMAN, bonusGold = 0)
        repo.recordRegionCleared(RegionId.BUZUL_YAYLASI, bonusGold = 0)
        repo.recordRegionCleared(RegionId.KIZIL_BOZKIR, bonusGold = 0)

        for (cid in HeroClassId.entries) {
            repo.recordClassRunProgress(
                classId = cid,
                runToken = "ach_${cid.name}",
                timeSeconds = 200,
                kills = 150,
                wave = 5,
                stageCleared = 1,
                elitesKilled = 3,
                bossesDefeated = 1,
                regionsCleared = 1,
                isVictory = true,
                trialCleared = true,
                endlessWaveReached = 0,
            )
            // Push to Mastery LV 5 (1000+ XP)
            repeat(3) { idx ->
                repo.recordClassRunProgress(
                    classId = cid,
                    runToken = "mastery_${cid.name}_$idx",
                    timeSeconds = 200,
                    kills = 200,
                    wave = 6,
                    stageCleared = 1,
                    elitesKilled = 5,
                    bossesDefeated = 2,
                    regionsCleared = 2,
                    isVictory = false,
                    trialCleared = true,
                    endlessWaveReached = 0,
                )
            }
        }

        val rec = repo.loadRecord()
        val snapshots = MetaProgressionEngine.evaluateAchievements(rec.meta, rec.completedRegionIds)
        assertEquals(41, snapshots.size)

        val phase13Ids = listOf(
            AchievementId.ALL_CLASSES_UNLOCKED,
            AchievementId.FIRST_CLASS_MASTERED,
            AchievementId.ALL_CLASSES_MASTERED,
            AchievementId.VICTORY_WARRIOR,
            AchievementId.VICTORY_ARCHER,
            AchievementId.VICTORY_SHAMAN,
            AchievementId.VICTORY_BERSERKER,
            AchievementId.ELITE_WARRIOR,
            AchievementId.ELITE_ARCHER,
            AchievementId.ELITE_SHAMAN,
            AchievementId.ELITE_BERSERKER,
            AchievementId.TRIAL_WARRIOR,
            AchievementId.TRIAL_ARCHER,
            AchievementId.TRIAL_SHAMAN,
            AchievementId.TRIAL_BERSERKER,
        )
        for (id in phase13Ids) {
            val snap = snapshots.first { it.definition.id == id }
            assertEquals("Achievement $id should be completed", AchievementStatus.COMPLETED_UNCLAIMED, snap.status)
            val c1 = repo.claimAchievementReward(id)
            assertTrue("Achievement $id must claim once", c1.claimed)
            val c2 = repo.claimAchievementReward(id)
            assertFalse("Achievement $id must not double claim", c2.claimed)
        }
    }

    @Test
    fun classesWorkInCampaignTrialsAndEndlessAndMusicRemainsDisabled() {
        val vm = GameViewModel(application)
        vm.startGame(RegionId.KARA_ORMAN)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
        assertEquals(HeroClassId.WARRIOR, vm.engine.activeHeroClassId)
        assertNotNull(vm.uiState.value.classSkillHud)

        vm.startTrial(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD)
        assertEquals(GameMode.TRIAL, vm.engine.gameMode)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)

        vm.toggleMusic()
        assertFalse("Background music must remain hard-disabled", vm.uiState.value.musicEnabled)
        val snd = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        assertFalse("SoundEngine music must remain hard-disabled", snd.isMusicEnabled)
        snd.release()
    }
}
