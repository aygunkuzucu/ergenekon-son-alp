package com.example.ergenekon

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.blessings.BlessingCaps
import com.example.ergenekon.engine.blessings.BlessingCatalog
import com.example.ergenekon.engine.blessings.BlessingId
import com.example.ergenekon.engine.blessings.SynergyId
import com.example.ergenekon.engine.curses.CurseId
import com.example.ergenekon.engine.curses.CursePhase
import com.example.ergenekon.engine.curses.RegionCurseCatalog
import com.example.ergenekon.engine.curses.RegionCurseSystem
import com.example.ergenekon.engine.hazards.HazardState
import com.example.ergenekon.engine.weapons.PassiveItemId
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class AncientBlessingsPhase7Test {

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

    private fun newEngine(seed: Long = 1337L): GameEngine {
        val engine = GameEngine(SilentSound(), Random(seed))
        engine.startNewRun()
        return engine
    }

    @Test
    fun catalogHasExactlyTwelveDistinctLocalizedBlessings() {
        assertEquals(12, BlessingCatalog.blessings.size)
        assertEquals(12, BlessingCatalog.blessings.map { it.id }.toSet().size)
        assertEquals(4, BlessingCatalog.blessings.count { it.category.name == "ATTACK" })
        assertEquals(4, BlessingCatalog.blessings.count { it.category.name == "DEFENSE" })
        assertEquals(4, BlessingCatalog.blessings.count { it.category.name == "UTILITY" })

        for (def in BlessingCatalog.blessings) {
            assertTrue(def.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayName(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayDesc(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayDesc(AppLanguage.TR).isNotBlank())
            assertTrue(def.displayEffect(AppLanguage.EN).isNotBlank())
            assertTrue(def.displayEffect(AppLanguage.TR).isNotBlank())
        }
    }

    @Test
    fun attackBlessingsApplyAndRespectGlobalCaps() {
        val engine = newEngine()
        val p = engine.player
        val b = engine.blessingSystem

        // Tengri's Wrath: +8% per rank up to rank 3 = +24%
        b.setRankForTest(BlessingId.TENGRIS_WRATH, 3, p, engine.weaponManager)
        engine.syncBlessingModifiers()
        assertEquals(1.24f, b.modifiers.globalDamageMult, 0.001f)
        assertEquals(1.24f, engine.weaponManager.globalDamageMultiplier, 0.001f)

        // Eagle's Eye: +6% per rank -> +18% (14% + 18% = 32% <= 45% cap)
        b.setRankForTest(BlessingId.EAGLES_EYE, 3, p, engine.weaponManager)
        assertEquals(0.18f, b.modifiers.critChanceBonus, 0.001f)
        assertTrue(BlessingCaps.BASE_CRIT_CHANCE + b.modifiers.critChanceBonus <= BlessingCaps.MAX_TOTAL_CRIT_CHANCE + 0.0001f)

        // Blood Edge: +14% per rank vs wounded = +42%
        b.setRankForTest(BlessingId.BLOOD_EDGE, 3, p, engine.weaponManager)
        assertEquals(0.42f, b.modifiers.woundedDamageBonus, 0.001f)

        // Storm Soul: +15% chain dmg / +10% range per rank = +45% / +30%
        b.setRankForTest(BlessingId.STORM_SOUL, 3, p, engine.weaponManager)
        engine.syncBlessingModifiers()
        assertEquals(1.45f, engine.weaponManager.chainDamageMultiplier, 0.001f)
        assertEquals(1.30f, engine.weaponManager.chainRangeMultiplier, 0.001f)
    }

    @Test
    fun bloodEdgeAndTengrisWrathIncreaseActualCombatDamage() {
        // Without blessings
        val eBase = newEngine(seed = 99L)
        val enemyBase = eBase.enemyPool.obtain()!!
        enemyBase.init(1, EnemyType.GULYABANI, 40f, 0f, 1f)
        enemyBase.hp = enemyBase.maxHp * 0.4f // wounded
        enemyBase.speed = 0f
        eBase.weaponManager.ownedWeapons.clear()
        eBase.weaponSystem.cooldown = 0.01f
        val hpBeforeBase = enemyBase.hp
        repeat(15) {
            enemyBase.x = eBase.player.x + 35f
            enemyBase.y = eBase.player.y
            eBase.step(0.02f)
        }
        val baseDmgDealt = hpBeforeBase - enemyBase.hp

        // With Tengri's Wrath (rank 3) + Blood Edge (rank 3)
        val eBuff = newEngine(seed = 99L)
        eBuff.blessingSystem.setRankForTest(BlessingId.TENGRIS_WRATH, 3, eBuff.player, eBuff.weaponManager)
        eBuff.blessingSystem.setRankForTest(BlessingId.BLOOD_EDGE, 3, eBuff.player, eBuff.weaponManager)
        eBuff.syncBlessingModifiers()
        val enemyBuff = eBuff.enemyPool.obtain()!!
        enemyBuff.init(1, EnemyType.GULYABANI, 40f, 0f, 1f)
        enemyBuff.hp = enemyBuff.maxHp * 0.4f // wounded
        enemyBuff.speed = 0f
        eBuff.weaponManager.ownedWeapons.clear()
        eBuff.weaponSystem.cooldown = 0.01f
        val hpBeforeBuff = enemyBuff.hp
        repeat(15) {
            enemyBuff.x = eBuff.player.x + 35f
            enemyBuff.y = eBuff.player.y
            eBuff.step(0.02f)
        }
        val buffedDmgDealt = hpBeforeBuff - enemyBuff.hp

        assertTrue("Expected buffed damage ($buffedDmgDealt) > base damage ($baseDmgDealt)", buffedDmgDealt > baseDmgDealt * 1.4f)
    }

    @Test
    fun defenseBlessingsWorkAndHonorCaps() {
        val engine = newEngine()
        val p = engine.player
        val b = engine.blessingSystem

        // Iron Will rank 3 -> 6 flat armor, 18% DR -> 26 incoming becomes (26-6)*0.82 = 16.4
        b.setRankForTest(BlessingId.IRON_WILL, 3, p, engine.weaponManager)
        p.hp = 100f
        assertTrue(p.takeDamage(26f))
        assertEquals(83.6f, p.hp, 0.05f)

        // Spirit Shield rank 3 -> 42 shield absorbs incoming damage before HP
        p.invulnTimer = 0f
        p.hp = 100f
        b.applyBlessing(BlessingId.SPIRIT_SHIELD, p, engine.weaponManager, EquippedGear())
        b.applyBlessing(BlessingId.SPIRIT_SHIELD, p, engine.weaponManager, EquippedGear())
        b.applyBlessing(BlessingId.SPIRIT_SHIELD, p, engine.weaponManager, EquippedGear())
        assertEquals(42f, p.spiritShieldMaxHp, 0.01f)
        assertEquals(42f, p.spiritShieldHp, 0.01f)
        p.takeDamage(20f) // after Iron Will: (20-6)*0.82 = 11.48 absorbed by shield
        b.onPlayerDamaged(p)
        assertEquals(100f, p.hp, 0.01f)
        assertTrue(p.spiritShieldHp < 42f)

        // Shield recharges after calm period
        assertTrue(b.spiritShieldRechargeTimer > 0f)
        repeat(200) { b.update(0.05f, p) }
        assertEquals(42f, p.spiritShieldHp, 0.01f)

        // Wolf's Instinct triggers speed boost on hit and expires cleanly
        b.setRankForTest(BlessingId.WOLFS_INSTINCT, 3, p, engine.weaponManager)
        b.onPlayerDamaged(p)
        assertEquals(0.26f, p.wolfInstinctSpeedBonus, 0.001f)
        repeat(60) { b.update(0.05f, p) }
        assertEquals(0f, p.wolfInstinctSpeedBonus, 0.001f)

        // Eternal Breath regenerates HP safely without exceeding maxHp
        b.setRankForTest(BlessingId.ETERNAL_BREATH, 3, p, engine.weaponManager)
        p.hp = 50f
        repeat(40) { b.update(0.05f, p, curseRegenMultiplier = 1f) } // 2s * 3.6 HP/s = +7.2 HP
        assertTrue("Expected HP to regenerate above 56, got ${p.hp}", p.hp > 56f)
        assertTrue(p.hp <= p.maxHp)
        assertTrue(b.modifiers.regenPerSec <= BlessingCaps.MAX_REGEN_PER_SEC)
    }

    @Test
    fun utilityBlessingsAndRelicResonanceScaleAndCapProperly() {
        val engine = newEngine()
        val p = engine.player
        val b = engine.blessingSystem

        // Swift Wind rank 3 -> +21% move speed multiplier
        b.setRankForTest(BlessingId.SWIFT_WIND, 3, p, engine.weaponManager)
        assertEquals(1.21f, p.blessingSpeedMultiplier, 0.001f)

        // Golden Fortune rank 3 -> +60% gold bonus applied to map chest
        b.setRankForTest(BlessingId.GOLDEN_FORTUNE, 3, p, engine.weaponManager)
        assertEquals(1.60f, b.modifiers.goldMult, 0.001f)

        val chestBaseEngine = newEngine(seed = 55L)
        val chestBase = chestBaseEngine.mapChestSystem.spawnRandomChest(0f, 0f)!!
        val lootBase = chestBaseEngine.mapChestSystem.claimChest(
            chestBase, 1, chestBaseEngine.player, chestBaseEngine.experienceSystem, emptySet(),
            goldMultiplier = 1f,
        )!!

        val chestBuffEngine = newEngine(seed = 55L)
        val chestBuff = chestBuffEngine.mapChestSystem.spawnRandomChest(0f, 0f)!!
        val lootBuff = chestBuffEngine.mapChestSystem.claimChest(
            chestBuff, 1, chestBuffEngine.player, chestBuffEngine.experienceSystem, emptySet(),
            goldMultiplier = 1.60f,
        )!!
        assertTrue("Expected boosted gold ${lootBuff.goldAmount} > base ${lootBase.goldAmount}", lootBuff.goldAmount > lootBase.goldAmount)

        // Ancient Knowledge rank 3 -> +36% XP gain
        b.setRankForTest(BlessingId.ANCIENT_KNOWLEDGE, 3, p, engine.weaponManager)
        engine.syncBlessingModifiers()
        assertEquals(1.36f, engine.experienceSystem.xpGainMultiplier, 0.001f)
        engine.experienceSystem.currentXp = 0
        engine.experienceSystem.grantBonusXp(25) // 25 * 1.36 = 34
        assertEquals(34, engine.experienceSystem.currentXp)

        // Relic Resonance rank 2 with 5 evolved weapons -> hard-capped at +35% dmg, -15% CD
        b.setRankForTest(BlessingId.RELIC_RESONANCE, 2, p, engine.weaponManager)
        for (id in WeaponId.entries) {
            engine.weaponManager.unlockWeapon(id).evolve()
        }
        engine.syncBlessingModifiers()
        assertEquals(1.35f, b.modifiers.globalDamageMult, 0.001f)
        assertEquals(0.85f, b.modifiers.cooldownMult, 0.001f)
    }

    @Test
    fun choiceSystemGuaranteesThreeUniqueOptionsAndHandlesEmptyPool() {
        val engine = newEngine()
        repeat(20) {
            val choices = engine.blessingSystem.rollChoices(engine.weaponManager, EquippedGear(), count = 3)
            assertEquals(3, choices.size)
            assertEquals(3, choices.map { it.id }.toSet().size)
        }

        // Exhaust all 12 blessings to max rank
        for (id in BlessingId.entries) {
            engine.blessingSystem.setRankForTest(id, id.maxRank, engine.player, engine.weaponManager)
        }
        assertFalse(engine.blessingSystem.hasAvailableChoices())
        assertTrue(engine.blessingSystem.rollChoices(engine.weaponManager, EquippedGear(), 3).isEmpty())

        // triggerBlessingSelection safely stays in PLAYING when empty
        assertFalse(engine.triggerBlessingSelection())
        assertEquals(GamePhase.PLAYING, engine.phase)
    }

    @Test
    fun milestoneLevelOffersBlessingSelectionOnceWithoutDuplicates() {
        val engine = newEngine()
        var blessingOffers = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = {},
            onBlessingSelect = { blessingOffers++ },
        )

        // Level up to 3 directly
        engine.experienceSystem.level = 3
        engine.experienceSystem.pendingLevelUps = 1
        engine.step(0.02f)
        assertEquals(GamePhase.LEVEL_UP, engine.phase)

        engine.selectUpgrade(engine.pendingChoices.first())
        assertEquals(GamePhase.BLESSING_SELECT, engine.phase)
        assertEquals(1, blessingOffers)
        assertEquals(3, engine.pendingBlessingChoices.size)

        val picked = engine.pendingBlessingChoices.first()
        engine.selectBlessing(picked)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(1, engine.blessingSystem.getRank(picked.id))
        assertTrue(engine.pendingBlessingChoices.isEmpty())

        // Triggering another level-up at the same level 3 does NOT duplicate the milestone blessing
        engine.experienceSystem.pendingLevelUps = 1
        engine.step(0.02f)
        assertEquals(GamePhase.LEVEL_UP, engine.phase)
        engine.selectUpgrade(engine.pendingChoices.first())
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(1, blessingOffers)
    }

    @Test
    fun synergiesRequireRealOwnedWeaponsPassivesAndGear() {
        val engine = newEngine()
        val b = engine.blessingSystem
        val wm = engine.weaponManager
        val p = engine.player

        // Equip starter weapon (COMMON) and Bronze Cuirass armor (COMMON)
        val rareWeaponGear = GearCatalog.items.first { it.slot == com.example.ergenekon.model.GearSlot.WEAPON && it.rarity == com.example.ergenekon.model.GearRarity.RARE }
        val armorGear = GearCatalog.items.first { it.slot == com.example.ergenekon.model.GearSlot.ARMOR }
        val gear = EquippedGear(weaponId = rareWeaponGear.id, armorId = armorGear.id)
        engine.setEquippedGear(gear)

        assertTrue(b.getActiveSynergyIds().isEmpty())

        // 1. SKY_TEMPEST: Şimşek Mızrağı + Storm Soul + Yıldırım Mührü
        wm.unlockWeapon(WeaponId.SIMSEK_MIZRAGI)
        b.setRankForTest(BlessingId.STORM_SOUL, 1, p, wm, gear)
        assertFalse(b.isSynergyActive(SynergyId.SKY_TEMPEST))
        wm.passives.setLevelForTest(PassiveItemId.YILDIRIM_MUHRU, 1)
        engine.syncBlessingModifiers()
        assertTrue(b.isSynergyActive(SynergyId.SKY_TEMPEST))

        // 2. TENGRIS_DECREE: Evolved Gök Kılıcı + Tengri's Wrath
        b.setRankForTest(BlessingId.TENGRIS_WRATH, 1, p, wm, gear)
        assertFalse(b.isSynergyActive(SynergyId.TENGRIS_DECREE))
        wm.getWeaponSlot(WeaponId.GOK_KILICI)!!.evolve()
        engine.syncBlessingModifiers()
        assertTrue(b.isSynergyActive(SynergyId.TENGRIS_DECREE))

        // 3. SCORCHED_HUNT: Evolved Ateş Oku + Eagle's Eye
        wm.unlockWeapon(WeaponId.ATES_OKU).evolve()
        b.setRankForTest(BlessingId.EAGLES_EYE, 1, p, wm, gear)
        engine.syncBlessingModifiers()
        assertTrue(b.isSynergyActive(SynergyId.SCORCHED_HUNT))

        // 4. SHACKLED_BLOOD: Ruh Zinciri + Blood Edge + Ruh Muskası
        wm.unlockWeapon(WeaponId.RUH_ZINCIRI)
        wm.passives.setLevelForTest(PassiveItemId.RUH_MUSKASI, 1)
        b.setRankForTest(BlessingId.BLOOD_EDGE, 1, p, wm, gear)
        engine.syncBlessingModifiers()
        assertTrue(b.isSynergyActive(SynergyId.SHACKLED_BLOOD))

        // 5. IRON_BASTION: Armor equipped + Iron Will + Spirit Shield
        b.setRankForTest(BlessingId.IRON_WILL, 1, p, wm, gear)
        b.setRankForTest(BlessingId.SPIRIT_SHIELD, 1, p, wm, gear)
        engine.syncBlessingModifiers()
        assertTrue(b.isSynergyActive(SynergyId.IRON_BASTION))
        assertEquals(38f, b.modifiers.spiritShieldMax, 0.01f) // 26 base + 12 synergy

        // 6. NOMAD_BLADE: Rare+ Weapon equipped + Swift Wind + Kartal Tüyü
        wm.passives.setLevelForTest(PassiveItemId.KARTAL_TUYU, 1)
        b.setRankForTest(BlessingId.SWIFT_WIND, 1, p, wm, gear)
        engine.syncBlessingModifiers()
        assertTrue(b.isSynergyActive(SynergyId.NOMAD_BLADE))
    }

    @Test
    fun allFourRegionCursesWarnBeforeActivatingAndResetCleanly() {
        assertEquals(8, RegionCurseCatalog.curses.size)
        for (c in RegionCurseCatalog.curses) {
            assertTrue(c.displayName(AppLanguage.TR).isNotBlank())
            assertTrue(c.displayName(AppLanguage.EN).isNotBlank())
            assertTrue(c.displayDesc(AppLanguage.TR).isNotBlank())
            assertTrue(c.displayDesc(AppLanguage.EN).isNotBlank())
            assertTrue(c.displayWarning(AppLanguage.TR).isNotBlank())
            assertTrue(c.displayWarning(AppLanguage.EN).isNotBlank())
        }

        // Region 1: Dark Forest -> Cursed Ground reduces Eternal Breath regen
        val e1 = newEngine()
        e1.startNewRun(RegionId.KARA_ORMAN, enableCurses = true)
        assertEquals(CurseId.CURSED_GROUND, e1.regionCurseSystem.activeCurse?.id)
        assertEquals(CursePhase.WARNING, e1.regionCurseSystem.phase)
        assertEquals(1f, e1.regionCurseSystem.regenMultiplier, 0.001f) // Zero penalty during warning
        repeat(80) { e1.step(0.05f) }
        assertEquals(CursePhase.ACTIVE, e1.regionCurseSystem.phase)
        assertEquals(0.55f, e1.regionCurseSystem.regenMultiplier, 0.001f)

        // Region 2: Frostbound Highlands -> Frozen Breath slows player without mutating moveSpeed
        val e2 = newEngine()
        e2.startNewRun(RegionId.BUZUL_YAYLASI, enableCurses = true)
        val baseMoveSpeed = e2.player.moveSpeed
        repeat(80) { e2.step(0.05f) }
        assertEquals(CursePhase.ACTIVE, e2.regionCurseSystem.phase)
        assertEquals(0.86f, e2.player.curseSpeedMultiplier, 0.001f)
        assertEquals(baseMoveSpeed, e2.player.moveSpeed, 0.001f) // No permanent mutation!

        // Region 3: Crimson Steppe -> Blood Wind multiplies enemy speed/damage safely
        val e3 = newEngine()
        e3.startNewRun(RegionId.KIZIL_BOZKIR, enableCurses = true)
        repeat(80) { e3.step(0.05f) }
        assertEquals(CursePhase.ACTIVE, e3.regionCurseSystem.phase)
        assertEquals(1.14f, e3.regionCurseSystem.enemySpeedMultiplier, 0.001f)
        assertEquals(1.12f, e3.regionCurseSystem.enemyDamageMultiplier, 0.001f)

        // Region 4: Shadows of Erlik -> Shadow Corruption spawns telegraphed danger zone
        val e4 = newEngine()
        e4.startNewRun(RegionId.ERLIKIN_GOLGESI, enableCurses = true)
        repeat(150) {
            e4.player.hp = e4.player.maxHp
            if (e4.phase == GamePhase.LEVEL_UP && e4.pendingChoices.isNotEmpty()) {
                e4.selectUpgrade(e4.pendingChoices.first())
            }
            e4.step(0.05f)
        }
        assertEquals(CursePhase.ACTIVE, e4.regionCurseSystem.phase)
        assertTrue(
            "Expected a telegraphed shadow zone from Shadow Corruption curse",
            e4.hazardSystem.slots.any { it.state == HazardState.TELEGRAPH || it.state == HazardState.ACTIVE },
        )

        // Leaving region clears curse and restores player speed multiplier
        e2.returnToMenu()
        assertNull(e2.regionCurseSystem.activeCurse)
        assertEquals(CursePhase.INACTIVE, e2.regionCurseSystem.phase)
        assertEquals(1f, e2.player.curseSpeedMultiplier, 0.001f)
    }

    @Test
    fun pauseFreezeAndDeathRestartCleanupPreventStaleState() {
        val engine = newEngine()
        engine.startNewRun(RegionId.BUZUL_YAYLASI, enableCurses = true)
        engine.blessingSystem.setRankForTest(BlessingId.WOLFS_INSTINCT, 2, engine.player, engine.weaponManager)
        engine.blessingSystem.setRankForTest(BlessingId.SPIRIT_SHIELD, 1, engine.player, engine.weaponManager)
        engine.blessingSystem.onPlayerDamaged(engine.player)

        val warnBefore = engine.regionCurseSystem.warningTimer
        val wolfBefore = engine.blessingSystem.wolfInstinctTimer
        val shieldCdBefore = engine.blessingSystem.spiritShieldRechargeTimer

        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)
        repeat(20) { engine.step(0.05f) }
        assertEquals(warnBefore, engine.regionCurseSystem.warningTimer, 0.001f)
        assertEquals(wolfBefore, engine.blessingSystem.wolfInstinctTimer, 0.001f)
        assertEquals(shieldCdBefore, engine.blessingSystem.spiritShieldRechargeTimer, 0.001f)

        engine.resume()
        assertEquals(GamePhase.PLAYING, engine.phase)
        engine.step(0.05f)
        assertTrue(engine.regionCurseSystem.warningTimer < warnBefore)

        // Death clears curse and pending blessing choices
        engine.player.hp = 0f
        engine.step(0.05f)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertNull(engine.regionCurseSystem.activeCurse)
        assertTrue(engine.pendingBlessingChoices.isEmpty())

        // Restart resets all temporary blessings & restores clean base player stats
        engine.startNewRun(RegionId.KARA_ORMAN, enableCurses = false)
        assertEquals(0, engine.blessingSystem.totalBlessingLevels)
        assertEquals(0f, engine.player.spiritShieldMaxHp, 0.001f)
        assertEquals(0f, engine.player.flatArmor, 0.001f)
        assertEquals(1f, engine.player.blessingSpeedMultiplier, 0.001f)
        assertEquals(1f, engine.player.curseSpeedMultiplier, 0.001f)
        assertEquals(GameConfig.PLAYER_BASE_SPEED, engine.player.moveSpeed, 0.001f)
    }

    @Test
    fun saveRepositoryIgnoresTemporaryBlessingsAndLoadsOldSavesCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            clear()
            putInt(SaveRepository.KEY_BEST_TIME, 90)
            putInt(SaveRepository.KEY_BEST_KILLS, 45)
            putInt(SaveRepository.KEY_HIGHEST_LEVEL, 6)
            putInt(SaveRepository.KEY_TOTAL_RUNS, 2)
            putString(SaveRepository.KEY_LANGUAGE, "en")
        }

        val repo = SaveRepository(context)
        val record = repo.loadRecord()
        assertEquals(90, record.bestTimeSeconds)
        assertEquals(45, record.bestKills)
        assertEquals(6, record.highestLevel)
        assertEquals(AppLanguage.EN, record.language)
        assertEquals(RegionCatalog.defaultUnlockedIds(), record.unlockedRegionIds)

        // Running a game with blessings never leaks blessing keys into SharedPreferences
        val engine = newEngine()
        engine.blessingSystem.setRankForTest(BlessingId.TENGRIS_WRATH, 3, engine.player, engine.weaponManager)
        engine.blessingSystem.setRankForTest(BlessingId.SPIRIT_SHIELD, 3, engine.player, engine.weaponManager)
        repo.saveRunResult(120, 60, 8)
        assertTrue(prefs.all.keys.none { it.contains("blessing", ignoreCase = true) || it.contains("curse", ignoreCase = true) })
        assertNotNull(repo.loadRecord())
    }
}
