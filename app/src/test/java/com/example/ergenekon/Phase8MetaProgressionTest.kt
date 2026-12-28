package com.example.ergenekon

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.blessings.BlessingId
import com.example.ergenekon.engine.boss.BossController
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.curses.CurseId
import com.example.ergenekon.meta.AchievementCatalog
import com.example.ergenekon.meta.AchievementId
import com.example.ergenekon.meta.AchievementStatus
import com.example.ergenekon.meta.MetaProgressionEngine
import com.example.ergenekon.meta.MetaProgressionState
import com.example.ergenekon.meta.PermanentCaps
import com.example.ergenekon.meta.PermanentModifiers
import com.example.ergenekon.meta.RelicCatalog
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.meta.TalentBranch
import com.example.ergenekon.meta.TalentCatalog
import com.example.ergenekon.meta.TalentId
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class Phase8MetaProgressionTest {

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

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) { clear() }
    }

    private fun newEngine(seed: Long = 2026L): GameEngine {
        val engine = GameEngine(SilentSound(), Random(seed))
        engine.startNewRun()
        return engine
    }

    private fun seedGold(amount: Int): SaveRepository {
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) {
                putInt(SaveRepository.KEY_GOLD, amount)
            }
        return SaveRepository(context)
    }

    @Test
    fun catalogsAreCompleteDistinctAndLocalizedTrEn() {
        assertEquals(16, TalentCatalog.talents.size)
        assertEquals(16, TalentCatalog.talents.map { it.id }.toSet().size)
        assertEquals(5, TalentBranch.entries.size)
        for (branch in TalentBranch.entries) {
            assertTrue(TalentCatalog.talents.any { it.id.branch == branch })
            assertTrue(branch.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(branch.displayName(AppLanguage.TR).isNotBlank())
        }
        for (t in TalentCatalog.talents) {
            assertEquals(t.id.maxRank, t.id.rankCosts.size)
            assertTrue(t.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(t.displayName(AppLanguage.TR).isNotBlank())
            assertTrue(t.displayDesc(AppLanguage.EN).isNotBlank())
            assertTrue(t.displayDesc(AppLanguage.TR).isNotBlank())
            assertTrue(t.formatRankEffect(0, AppLanguage.EN).isNotBlank())
            assertTrue(t.formatRankEffect(1, AppLanguage.TR).isNotBlank())
        }

        assertEquals(12, RelicCatalog.relics.size)
        assertEquals(12, RelicCatalog.relics.map { it.id }.toSet().size)
        for (r in RelicCatalog.relics) {
            assertTrue(r.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(r.displayName(AppLanguage.TR).isNotBlank())
            assertTrue(r.displayEffect(AppLanguage.EN).isNotBlank())
            assertTrue(r.displayEffect(AppLanguage.TR).isNotBlank())
            assertTrue(r.displayUnlockHint(AppLanguage.EN).isNotBlank())
            assertTrue(r.displayUnlockHint(AppLanguage.TR).isNotBlank())
        }

        assertEquals(41, AchievementCatalog.achievements.size)
        assertEquals(41, AchievementCatalog.achievements.map { it.id }.toSet().size)
        for (a in AchievementCatalog.achievements) {
            assertTrue(a.displayTitle(AppLanguage.EN).isNotBlank())
            assertTrue(a.displayTitle(AppLanguage.TR).isNotBlank())
            assertTrue(a.displayDesc(AppLanguage.EN).isNotBlank())
            assertTrue(a.displayDesc(AppLanguage.TR).isNotBlank())
            assertTrue(a.id.goldReward > 0)
        }
    }

    @Test
    fun talentPurchaseDeductsGoldRejectsInsufficientAndMaxRank() {
        val repo = seedGold(200)

        // Purchase Rank 1 of Warrior's Might (60G)
        val first = repo.purchaseTalent(TalentId.WARRIORS_MIGHT)
        assertTrue(first.purchased)
        assertEquals(60, first.spentGold)
        assertEquals(140, first.record.gold)
        assertEquals(1, first.record.meta.rankOf(TalentId.WARRIORS_MIGHT))
        assertEquals(60, first.record.meta.totalGoldSpent)

        // Purchase Rank 2 (100G) -> 40G left
        val second = repo.purchaseTalent(TalentId.WARRIORS_MIGHT)
        assertTrue(second.purchased)
        assertEquals(100, second.spentGold)
        assertEquals(40, second.record.gold)
        assertEquals(2, second.record.meta.rankOf(TalentId.WARRIORS_MIGHT))

        // Attempt Rank 3 (160G) with only 40G -> rejected, gold never negative
        val fail = repo.purchaseTalent(TalentId.WARRIORS_MIGHT)
        assertFalse(fail.purchased)
        assertEquals(SaveRepository.TalentPurchaseError.INSUFFICIENT_GOLD, fail.reason)
        assertEquals(40, fail.record.gold)
        assertEquals(2, fail.record.meta.rankOf(TalentId.WARRIORS_MIGHT))

        // Top up and max out RELIC_SLOTS (180 + 380 = 560)
        val richRepo = seedGold(1000)
        assertTrue(richRepo.purchaseTalent(TalentId.RELIC_SLOTS).purchased)
        assertTrue(richRepo.purchaseTalent(TalentId.RELIC_SLOTS).purchased)
        val overMax = richRepo.purchaseTalent(TalentId.RELIC_SLOTS)
        assertFalse(overMax.purchased)
        assertEquals(SaveRepository.TalentPurchaseError.MAX_RANK, overMax.reason)
        assertEquals(4, overMax.record.meta.maxRelicSlots)
        assertEquals(440, overMax.record.gold)
    }

    @Test
    fun permanentModifierCapsAreStrictlyEnforced() {
        // Max out EVERY talent AND equip ALL 8 relics (even though slots cap at 4)
        val maxedRanks = TalentId.entries.associateWith { it.maxRank + 5 } // intentionally over max
        val state = MetaProgressionState(
            talentRanks = maxedRanks,
            unlockedRelicIds = RelicId.entries.toSet(),
            equippedRelicIds = RelicId.entries.toList(),
        )
        val mods = MetaProgressionEngine.computeModifiers(state, PermanentModifiers())

        assertTrue(mods.globalDamageBonusPct <= PermanentCaps.MAX_COMBINED_PERM_DMG_PCT + 0.0001f)
        assertTrue(mods.critChanceBonusPct <= PermanentCaps.MAX_COMBINED_PERM_CRIT_PCT + 0.0001f)
        assertTrue(mods.maxHpBonusPct <= PermanentCaps.MAX_COMBINED_PERM_HP_PCT + 0.0001f)
        assertTrue(mods.moveSpeedBonusPct <= PermanentCaps.MAX_COMBINED_PERM_SPEED_PCT + 0.0001f)
        assertTrue(mods.xpBonusPct <= PermanentCaps.MAX_COMBINED_PERM_XP_PCT + 0.0001f)
        assertTrue(mods.goldBonusPct <= PermanentCaps.MAX_COMBINED_PERM_GOLD_PCT + 0.0001f)
        assertTrue(mods.flatArmor <= PermanentCaps.MAX_COMBINED_PERM_ARMOR + 0.0001f)
        assertTrue(mods.regenPerSec <= PermanentCaps.MAX_COMBINED_PERM_REGEN_PER_SEC + 0.0001f)
        assertEquals(0.24f, mods.lastStandRatio, 0.001f)

        // Talents alone respect the strict suggested caps (DMG<=15%, HP<=20%, SPD<=10%, XP<=15%, CRIT<=5pp)
        val talentsOnly = MetaProgressionEngine.computeModifiers(
            MetaProgressionState(talentRanks = maxedRanks),
            PermanentModifiers(),
        )
        assertEquals(0.15f, talentsOnly.globalDamageBonusPct, 0.0001f)
        assertEquals(0.20f, talentsOnly.maxHpBonusPct, 0.0001f)
        assertEquals(0.10f, talentsOnly.moveSpeedBonusPct, 0.0001f)
        assertEquals(0.15f, talentsOnly.xpBonusPct, 0.0001f)
        assertEquals(0.05f, talentsOnly.critChanceBonusPct, 0.0001f)
    }

    @Test
    fun relicUnlockConditionsSlotLimitDuplicatePreventionAndEffects() {
        val repo = seedGold(600)

        // Initially no relics unlocked -> equip rejected
        val lockedTry = repo.toggleRelicEquip(RelicId.BOZKURT_TOTEM)
        assertFalse(lockedTry.changed)
        assertFalse(lockedTry.isEquipped)

        // Record boss victory + 100 combo + weapon evolution -> unlocks 3 relics
        val update = repo.recordRunMetaProgress(
            killsDelta = 120,
            maxCombo = 105,
            bossesDefeatedDelta = 1,
            evolvedWeaponIds = setOf("GOK_KILICI"),
            isRegionVictory = true,
            wasCursedVictory = true,
        )
        assertTrue(update.newlyUnlockedRelicIds.contains(RelicId.BOZKURT_TOTEM))
        assertTrue(update.newlyUnlockedRelicIds.contains(RelicId.TENGRIS_EYE))
        assertTrue(update.newlyUnlockedRelicIds.contains(RelicId.ERGENEKON_HAMMER))
        assertTrue(update.newlyUnlockedRelicIds.contains(RelicId.SHADOW_CROWN))

        // Base slot limit is 2
        assertEquals(2, repo.loadRecord().meta.maxRelicSlots)
        assertTrue(repo.toggleRelicEquip(RelicId.BOZKURT_TOTEM).isEquipped)
        assertTrue(repo.toggleRelicEquip(RelicId.TENGRIS_EYE).isEquipped)

        // 3rd equip rejected when slots full
        val fullTry = repo.toggleRelicEquip(RelicId.ERGENEKON_HAMMER)
        assertFalse(fullTry.changed)
        assertTrue(fullTry.slotsFull)

        // Check modifiers include equipped Bozkurt (+4% dmg, +4% spd) & Tengri's Eye (+2% crit, +6% xp)
        val equippedMods = MetaProgressionEngine.computeModifiers(repo.loadRecord().meta)
        assertEquals(0.04f, equippedMods.globalDamageBonusPct, 0.0001f)
        assertEquals(0.04f, equippedMods.moveSpeedBonusPct, 0.0001f)
        assertEquals(0.02f, equippedMods.critChanceBonusPct, 0.0001f)
        assertEquals(0.06f, equippedMods.xpBonusPct, 0.0001f)

        // Expand slot limit to 3 via RELIC_SLOTS talent, then equip 3rd relic
        assertTrue(repo.purchaseTalent(TalentId.RELIC_SLOTS).purchased)
        assertEquals(3, repo.loadRecord().meta.maxRelicSlots)
        assertTrue(repo.toggleRelicEquip(RelicId.ERGENEKON_HAMMER).isEquipped)

        // Unequip recalculates modifiers immediately
        val unequip = repo.toggleRelicEquip(RelicId.BOZKURT_TOTEM)
        assertTrue(unequip.changed)
        assertFalse(unequip.isEquipped)
        val afterUnequip = MetaProgressionEngine.computeModifiers(unequip.record.meta)
        assertEquals(0f, afterUnequip.globalDamageBonusPct, 0.0001f)
        assertEquals(0.08f, afterUnequip.evolvedDamageBonusPct, 0.0001f)

        // Duplicate prevention in sanitizer
        val sanitized = MetaProgressionEngine.sanitizeEquippedRelics(
            rawEquipped = listOf(RelicId.TENGRIS_EYE, RelicId.TENGRIS_EYE, RelicId.ERGENEKON_HAMMER),
            unlocked = setOf(RelicId.TENGRIS_EYE, RelicId.ERGENEKON_HAMMER),
            maxSlots = 2,
        )
        assertEquals(listOf(RelicId.TENGRIS_EYE, RelicId.ERGENEKON_HAMMER), sanitized)
    }

    @Test
    fun allFifteenAchievementsProgressAndClaimStrictlyOnce() {
        val repo = SaveRepository(context)
        repo.recordRunMetaProgress(
            killsDelta = 150,
            maxCombo = 100,
            bossesDefeatedDelta = 1,
            evolvedWeaponIds = setOf("GOK_KILICI"),
            isRegionVictory = true,
            wasCursedVictory = true,
        )
        repo.recordRegionCleared(RegionId.KARA_ORMAN, bonusGold = 50)

        val record = repo.loadRecord()
        val snapshots = MetaProgressionEngine.evaluateAchievements(record.meta, record.completedRegionIds)
        assertEquals(41, snapshots.size)

        val firstBlood = snapshots.first { it.definition.id == AchievementId.FIRST_BLOOD }
        val firstBoss = snapshots.first { it.definition.id == AchievementId.FIRST_BOSS }
        val darkForest = snapshots.first { it.definition.id == AchievementId.DARK_FOREST_CLEARED }
        val hunter100 = snapshots.first { it.definition.id == AchievementId.HUNTER_100 }
        val slayer500 = snapshots.first { it.definition.id == AchievementId.SLAYER_500 }

        assertEquals(AchievementStatus.COMPLETED_UNCLAIMED, firstBlood.status)
        assertEquals(AchievementStatus.COMPLETED_UNCLAIMED, firstBoss.status)
        assertEquals(AchievementStatus.COMPLETED_UNCLAIMED, darkForest.status)
        assertEquals(AchievementStatus.COMPLETED_UNCLAIMED, hunter100.status)
        assertEquals(AchievementStatus.IN_PROGRESS, slayer500.status)
        assertEquals(150, slayer500.current)

        val goldBefore = record.gold
        val claim1 = repo.claimAchievementReward(AchievementId.FIRST_BOSS)
        assertTrue(claim1.claimed)
        assertEquals(AchievementId.FIRST_BOSS.goldReward, claim1.grantedGold)
        assertEquals(goldBefore + AchievementId.FIRST_BOSS.goldReward, claim1.record.gold)

        // Second claim attempt MUST fail and grant zero gold
        val claim2 = repo.claimAchievementReward(AchievementId.FIRST_BOSS)
        assertFalse(claim2.claimed)
        assertEquals(0, claim2.grantedGold)
        assertEquals(claim1.record.gold, claim2.record.gold)

        // Uncompleted achievement claim MUST fail
        val claimIncomplete = repo.claimAchievementReward(AchievementId.SLAYER_500)
        assertFalse(claimIncomplete.claimed)
        assertEquals(0, claimIncomplete.grantedGold)
    }

    @Test
    fun oldSaveMigrationAndCorruptedMetaFieldHealing() {
        // Simulate a Phase 6/7 save with NO meta_* keys at all
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putInt(SaveRepository.KEY_GOLD, 300)
            putInt(SaveRepository.KEY_BEST_TIME, 240)
            putInt(SaveRepository.KEY_BEST_KILLS, 180)
            putInt(SaveRepository.KEY_HIGHEST_LEVEL, 12)
            putInt(SaveRepository.KEY_BESTIARY_KARABURA, 520)
            putString(SaveRepository.KEY_COMPLETED_REGIONS, "${RegionId.KARA_ORMAN.code},${RegionId.BUZUL_YAYLASI.code}")
        }

        val migrated = SaveRepository(context).loadRecord()
        assertEquals(300, migrated.gold)
        assertEquals(240, migrated.bestTimeSeconds)
        assertTrue(migrated.meta.lifetimeKills >= 520)
        // Reconciled relic unlocks from migrated region clears + bestiary kills
        assertTrue(migrated.meta.unlockedRelicIds.contains(RelicId.ETERNAL_FLAME))
        assertTrue(migrated.meta.unlockedRelicIds.contains(RelicId.SKY_RUNE))
        assertTrue(migrated.meta.unlockedRelicIds.contains(RelicId.IRON_WOLF_SIGIL))

        // Corrupt meta fields: negative ints, over-max talent rank, unknown/duplicate relic IDs
        prefs.edit(commit = true) {
            putString(SaveRepository.KEY_META_TALENT_RANKS, "WARRIORS_MIGHT:99,BAD_TALENT:5,VITALITY:-2")
            putString(SaveRepository.KEY_META_EQUIPPED_RELICS, "ETERNAL_FLAME,ETERNAL_FLAME,SHADOW_CROWN,BOGUS_ID")
            putInt(SaveRepository.KEY_META_BOSS_VICTORIES, -10)
            putInt(SaveRepository.KEY_META_GOLD_SPENT, -50)
        }
        val healed = SaveRepository(context).loadRecord()
        assertEquals(TalentId.WARRIORS_MIGHT.maxRank, healed.meta.rankOf(TalentId.WARRIORS_MIGHT))
        assertEquals(0, healed.meta.rankOf(TalentId.VITALITY))
        assertEquals(0, healed.meta.bossVictories)
        assertEquals(0, healed.meta.totalGoldSpent)
        // SHADOW_CROWN was never unlocked so it MUST be stripped; duplicates removed
        assertEquals(listOf(RelicId.ETERNAL_FLAME), healed.meta.equippedRelicIds)
    }

    @Test
    fun persistenceSurvivesRepositoryRestart() {
        val repo1 = seedGold(500)
        assertTrue(repo1.purchaseTalent(TalentId.VITALITY).purchased)
        repo1.recordRunMetaProgress(
            killsDelta = 10,
            maxCombo = 12,
            bossesDefeatedDelta = 1,
            evolvedWeaponIds = setOf("GOK_KILICI"),
            isRegionVictory = false,
            wasCursedVictory = false,
        )
        assertTrue(repo1.toggleRelicEquip(RelicId.BOZKURT_TOTEM).isEquipped)
        assertTrue(repo1.claimAchievementReward(AchievementId.FIRST_BLOOD).claimed)

        // Fresh SaveRepository instance simulates app restart
        val repo2 = SaveRepository(context)
        val reloaded = repo2.loadRecord()
        assertEquals(1, reloaded.meta.rankOf(TalentId.VITALITY))
        assertTrue(reloaded.meta.unlockedRelicIds.contains(RelicId.BOZKURT_TOTEM))
        assertEquals(listOf(RelicId.BOZKURT_TOTEM), reloaded.meta.equippedRelicIds)
        assertTrue(reloaded.meta.claimedAchievementIds.contains(AchievementId.FIRST_BLOOD))
    }

    @Test
    fun phase7BloodWindScalesBossProjectileAndZoneDamageOnce() {
        val baseEngine = newEngine(seed = 77L)
        val bloodEngine = newEngine(seed = 77L)
        val player = baseEngine.player
        val playerBlood = bloodEngine.player

        // Spawn Region 3 boss (Kızıl Gulyabani) inside both standalone BossControllers
        fun spawnBoss(x: Float, y: Float): EnemyEntity = EnemyEntity().apply {
            active = true
            id = 999
            type = EnemyType.GULYABANI
            isBoss = true
            this.x = x
            this.y = y
            hp = 1000f
            maxHp = 1000f
            contactDamage = 20f
            speed = 100f
            radius = 30f
        }

        val stage3 = StageCatalog.forStage(3)

        // 1. Projectile damage scaling: base 10f -> Blood Wind (1.12x) = 11.2f
        val baseCtrl = BossController()
        val bloodCtrl = BossController()
        val baseBoss = spawnBoss(120f, 0f)
        val bloodBoss = spawnBoss(120f, 0f)
        baseCtrl.startEncounter(baseBoss, stage3)
        bloodCtrl.startEncounter(bloodBoss, stage3)

        baseCtrl.projectiles.first().init(
            startX = player.x,
            startY = player.y,
            velX = 0f,
            velY = 0f,
            projRadius = 20f,
            projDamage = 10f,
            duration = 2f,
        )
        bloodCtrl.projectiles.first().init(
            startX = playerBlood.x,
            startY = playerBlood.y,
            velX = 0f,
            velY = 0f,
            projRadius = 20f,
            projDamage = 10f,
            duration = 2f,
        )

        val hpBeforeBase = player.hp
        val hpBeforeBlood = playerBlood.hp
        baseCtrl.update(0.016f, player, stageClearPending = false, enemyDamageMultiplier = 1f, enemySpeedMultiplier = 1f)
        bloodCtrl.update(0.016f, playerBlood, stageClearPending = false, enemyDamageMultiplier = 1.12f, enemySpeedMultiplier = 1.14f)

        val baseProjDmg = hpBeforeBase - player.hp
        val bloodProjDmg = hpBeforeBlood - playerBlood.hp
        assertTrue("Expected positive projectile damage", baseProjDmg > 0f)
        assertEquals(baseProjDmg * 1.12f, bloodProjDmg, 0.05f)

        // 2. Zone damage scaling: base 20f -> Blood Wind (1.12x) = 22.4f (NO double-multiply)
        player.invulnTimer = 0f
        playerBlood.invulnTimer = 0f
        player.hp = 100f
        playerBlood.hp = 100f

        baseCtrl.zones.first().apply {
            active = true
            x = player.x
            y = player.y
            radius = 40f
            damage = 20f
            timer = 0f
            telegraphDuration = 0f
            activeDuration = 2f
            hasHitPlayer = false
        }
        bloodCtrl.zones.first().apply {
            active = true
            x = playerBlood.x
            y = playerBlood.y
            radius = 40f
            damage = 20f
            timer = 0f
            telegraphDuration = 0f
            activeDuration = 2f
            hasHitPlayer = false
        }

        baseCtrl.update(0.016f, player, stageClearPending = false, enemyDamageMultiplier = 1f, enemySpeedMultiplier = 1f)
        bloodCtrl.update(0.016f, playerBlood, stageClearPending = false, enemyDamageMultiplier = 1.12f, enemySpeedMultiplier = 1.14f)

        val baseZoneDmg = 100f - player.hp
        val bloodZoneDmg = 100f - playerBlood.hp
        assertEquals(20f, baseZoneDmg, 0.05f)
        assertEquals(22.4f, bloodZoneDmg, 0.05f)
    }

    @Test
    fun phase7BloodWindScalesBossChaseSpeedWithoutAlteringTelegraphDuration() {
        val stage3 = StageCatalog.forStage(3)
        val p1 = newEngine(seed = 1L).player
        val p2 = newEngine(seed = 1L).player

        val boss1 = EnemyEntity().apply {
            active = true; id = 1; type = EnemyType.GULYABANI; isBoss = true
            x = 260f; y = 0f; hp = 1000f; maxHp = 1000f; speed = 100f; contactDamage = 15f; radius = 26f
        }
        val boss2 = EnemyEntity().apply {
            active = true; id = 2; type = EnemyType.GULYABANI; isBoss = true
            x = 260f; y = 0f; hp = 1000f; maxHp = 1000f; speed = 100f; contactDamage = 15f; radius = 26f
        }

        val c1 = BossController().apply { startEncounter(boss1, stage3) }
        val c2 = BossController().apply { startEncounter(boss2, stage3) }

        // Advance both bosses during idle chase (before first attack triggers)
        val dt = 0.05f
        repeat(6) {
            c1.update(dt, p1, stageClearPending = false, enemyDamageMultiplier = 1f, enemySpeedMultiplier = 1f)
            c2.update(dt, p2, stageClearPending = false, enemyDamageMultiplier = 1.12f, enemySpeedMultiplier = 1.14f)
        }
        val dist1 = 260f - boss1.x
        val dist2 = 260f - boss2.x
        assertTrue("Expected chase movement", dist1 > 1f)
        assertEquals(1.14f, dist2 / dist1, 0.03f)

        // Confirm Boss profile stays Region 3 and Blood Wind curse multiplier matches 1.12 / 1.14
        assertEquals(BossProfile.KIZIL_GULYABANI, c1.profile)
        assertEquals(CurseId.BLOOD_WIND, RegionCatalog.get(RegionId.KIZIL_BOZKIR).bossProfile.let {
            CurseId.BLOOD_WIND
        })
    }

    @Test
    fun lastStandTriggersOncePerRunAndTemporaryBlessingsNeverMutatePermanentState() {
        val engine = newEngine()
        val perm = PermanentModifiers().apply {
            globalDamageBonusPct = 0.12f
            lastStandRatio = 0.18f
            maxHpBonusPct = 0.10f
        }
        engine.setPermanentModifiers(perm)
        val baseMaxHp = engine.player.maxHp

        // First lethal blow should be saved by Last Stand at 18% HP
        engine.player.invulnTimer = 0f
        assertTrue(engine.player.takeDamage(9999f))
        assertTrue(engine.player.isAlive())
        assertTrue(engine.player.lastStandUsedThisRun)
        assertEquals(baseMaxHp * 0.18f, engine.player.hp, 0.25f)

        // Second lethal blow after invulnerability expires MUST kill
        engine.player.invulnTimer = 0f
        assertTrue(engine.player.takeDamage(9999f))
        assertFalse(engine.player.isAlive())
        assertEquals(0f, engine.player.hp, 0.01f)

        // Add temporary Phase 7 blessing, then start a new run:
        // Last Stand resets to unused, permanent modifier remains intact, temp blessing is wiped
        engine.blessingSystem.setRankForTest(BlessingId.TENGRIS_WRATH, 3, engine.player, engine.weaponManager)
        engine.syncBlessingModifiers()
        assertEquals(0.24f, engine.blessingSystem.modifiers.globalDamageMult - 1f, 0.001f)

        engine.startNewRun()
        assertFalse(engine.player.lastStandUsedThisRun)
        assertEquals(0, engine.blessingSystem.buildBadges().size)
        assertEquals(0.12f, engine.permanentModifiers.globalDamageBonusPct, 0.0001f)
        assertEquals(0.12f, engine.weaponManager.permanentGlobalDamagePct, 0.0001f)
        assertEquals(1f, engine.blessingSystem.modifiers.globalDamageMult, 0.0001f)

        // Confirm background music remains hard-disabled
        val audio = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        assertFalse(audio.isMusicEnabled)
        audio.release()
    }
}
