package com.example.ergenekon

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.EnemySystem
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.boss.BossController
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.curses.CurseId
import com.example.ergenekon.engine.curses.CursePhase
import com.example.ergenekon.engine.curses.RegionCurseCatalog
import com.example.ergenekon.engine.hazards.HazardCallbacks
import com.example.ergenekon.engine.hazards.HazardState
import com.example.ergenekon.engine.hazards.HazardSystem
import com.example.ergenekon.meta.AchievementCatalog
import com.example.ergenekon.meta.AchievementId
import com.example.ergenekon.meta.AchievementStatus
import com.example.ergenekon.meta.MetaProgressionEngine
import com.example.ergenekon.meta.MetaProgressionState
import com.example.ergenekon.meta.RelicCatalog
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.BestiaryStats
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.HazardKind
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.StageCatalog
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class Phase9AncientLandsTest {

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
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE).edit(commit = true) { clear() }
    }

    private fun newEngine(seed: Int = 909): GameEngine =
        GameEngine(soundEngine = SilentSound(), random = Random(seed))

    // --- 1. Eight-Region Catalog & Campaign Boundaries ---

    @Test
    fun eightRegionCatalogHasUniqueIdentitiesLocalizationAndRewards() {
        val regions = RegionCatalog.regions
        assertEquals(8, regions.size)
        assertEquals(8, regions.map { it.id }.toSet().size)
        assertEquals(8, regions.map { it.stageNumber }.toSet().size)
        assertEquals(8, regions.map { it.decorationTheme }.toSet().size)
        assertEquals(8, regions.map { it.bossProfile }.toSet().size)
        assertEquals(8, regions.map { it.hazardConfig.kind }.toSet().size)
        assertEquals(8, regions.map { it.palette.tileDarkHex }.toSet().size)
        assertEquals(8, regions.map { it.nameTr }.toSet().size)
        assertEquals(8, regions.map { it.nameEn }.toSet().size)
        assertEquals(8, regions.map { it.bossNameTr }.toSet().size)
        assertEquals(8, regions.map { it.bossNameEn }.toSet().size)
        assertEquals(16, GearCatalog.items.size)

        regions.forEach { r ->
            assertTrue(r.killTarget > 0)
            assertTrue(r.bossHpMultiplier > 1f)
            assertTrue(r.firstClearReward.goldAmount > 0)
            assertNotNull("Missing first clear item for ${r.id}", GearCatalog.findById(r.firstClearReward.itemId))
            assertTrue(r.enemyWeights.isNotEmpty())
            assertTrue(r.eliteWeights.isNotEmpty())
            assertEquals(r.nameEn, StageCatalog.forStage(r.stageNumber).nameEn)
        }

        assertEquals(RegionId.KUL_DAGLARI, RegionId.ERLIKIN_GOLGESI.next)
        assertEquals(RegionId.UNUTULMUS_BATAKLIK, RegionId.KUL_DAGLARI.next)
        assertEquals(RegionId.GOKLERIN_TAHTI, RegionId.UNUTULMUS_BATAKLIK.next)
        assertEquals(RegionId.ERLIKIN_TAHTI, RegionId.GOKLERIN_TAHTI.next)
        assertNull(RegionId.ERLIKIN_TAHTI.next)
    }

    @Test
    fun sequentialAdvanceReachesRegion8AndDoesNotWrap() {
        val engine = newEngine()
        engine.startNewRun(RegionId.KARA_ORMAN)

        val expectedOrder = listOf(
            RegionId.BUZUL_YAYLASI,
            RegionId.KIZIL_BOZKIR,
            RegionId.ERLIKIN_GOLGESI,
            RegionId.KUL_DAGLARI,
            RegionId.UNUTULMUS_BATAKLIK,
            RegionId.GOKLERIN_TAHTI,
            RegionId.ERLIKIN_TAHTI,
        )
        expectedOrder.forEachIndexed { idx, expected ->
            assertTrue("Should advance to stage ${idx + 2}", engine.advanceToNextStage())
            assertEquals(idx + 2, engine.currentStage)
            assertEquals(expected, engine.currentRegion.id)
        }
        assertFalse("Must never wrap around after Region 8", engine.advanceToNextStage())
        assertEquals(8, engine.currentStage)
        assertEquals(RegionId.ERLIKIN_TAHTI, engine.currentRegion.id)
    }

    // --- 2. 12 New Enemies & Bestiary Stats ---

    @Test
    fun allTwelveNewEnemiesInitializeWithBalancedStatsAndPersistInBestiary() {
        val newTypes = listOf(
            EnemyType.ASH_STALKER,
            EnemyType.MAGMA_BRUTE,
            EnemyType.EMBER_WRAITH,
            EnemyType.MIRE_LURKER,
            EnemyType.BOG_STALKER,
            EnemyType.PLAGUE_WRAITH,
            EnemyType.STORM_SENTINEL,
            EnemyType.SKY_RAIDER,
            EnemyType.THUNDER_SPIRIT,
            EnemyType.ABYSS_GUARD,
            EnemyType.SOUL_DEVOURER,
            EnemyType.ERLIKS_CHOSEN,
        )
        val enemy = EnemyEntity()
        newTypes.forEachIndexed { idx, type ->
            enemy.init(
                nextId = idx + 1,
                enemyType = type,
                spawnX = 120f,
                spawnY = 80f,
                difficultyScale = 1f,
                elite = false,
            )
            assertEquals(type, enemy.type)
            assertTrue("HP > 0 for $type", enemy.hp > 0f)
            assertTrue("Speed > 0 for $type", enemy.speed > 0f)
            assertTrue("Damage > 0 for $type", enemy.contactDamage > 0f)
            assertTrue("Radius > 0 for $type", enemy.radius > 0f)
            assertTrue("XP > 0 for $type", enemy.xpValue > 0)
        }

        val repo = SaveRepository(context)
        val delta = BestiaryStats(
            ashStalkerKills = 2,
            magmaBruteKills = 3,
            emberWraithKills = 4,
            mireLurkerKills = 5,
            bogStalkerKills = 6,
            plagueWraithKills = 7,
            stormSentinelKills = 8,
            skyRaiderKills = 9,
            thunderSpiritKills = 10,
            abyssGuardKills = 11,
            soulDevourerKills = 12,
            erliksChosenKills = 13,
        )
        repo.grantItemsAndBestiary(emptyList(), delta)
        val loaded = repo.loadRecord().bestiaryStats
        assertEquals(2, loaded.countFor(EnemyType.ASH_STALKER))
        assertEquals(3, loaded.countFor(EnemyType.MAGMA_BRUTE))
        assertEquals(4, loaded.countFor(EnemyType.EMBER_WRAITH))
        assertEquals(5, loaded.countFor(EnemyType.MIRE_LURKER))
        assertEquals(6, loaded.countFor(EnemyType.BOG_STALKER))
        assertEquals(7, loaded.countFor(EnemyType.PLAGUE_WRAITH))
        assertEquals(8, loaded.countFor(EnemyType.STORM_SENTINEL))
        assertEquals(9, loaded.countFor(EnemyType.SKY_RAIDER))
        assertEquals(10, loaded.countFor(EnemyType.THUNDER_SPIRIT))
        assertEquals(11, loaded.countFor(EnemyType.ABYSS_GUARD))
        assertEquals(12, loaded.countFor(EnemyType.SOUL_DEVOURER))
        assertEquals(13, loaded.countFor(EnemyType.ERLIKS_CHOSEN))
        assertEquals((2..13).sum(), loaded.totalKills)
    }

    // --- 3. Four New Bosses ---

    @Test
    fun allFourNewBossesTransitionThroughThreePhasesAndCleanupOnDefeat() {
        val profileStages = listOf(
            BossProfile.KOR_EJDERHASI to 5,
            BossProfile.BATAKLIK_ANA to 6,
            BossProfile.YILDIRIM_HANI to 7,
            BossProfile.ERLIK_HAN to 8,
        )
        profileStages.forEach { (profile, stageNumber) ->
            val ctrl = BossController(random = Random(42))
            val boss = EnemyEntity().apply {
                active = true
                id = 777
                isBoss = true
                maxHp = 1000f
                hp = 1000f
                x = 180f
                y = 0f
                radius = 40f
                speed = 90f
            }
            val player = PlayerEntity().apply {
                x = 0f
                y = 0f
                maxHp = 500f
                hp = 500f
            }
            val phasesSeen = mutableListOf<BossPhase>()
            assertTrue(ctrl.startEncounter(boss, StageCatalog.forStage(stageNumber)))
            assertEquals(profile, ctrl.profile)
            assertEquals(BossPhase.PHASE_1_IRON_HUNTER, ctrl.phase)
            phasesSeen.add(ctrl.phase)

            // Drive Phase 1 -> 2
            boss.hp = 600f
            ctrl.update(0.05f, player, stageClearPending = false, enemyDamageMultiplier = 1f)
            assertEquals("Phase 2 expected for $profile", BossPhase.PHASE_2_BLOOD_MOON, ctrl.phase)
            phasesSeen.add(ctrl.phase)

            // Drive Phase 2 -> 3
            boss.hp = 250f
            ctrl.update(0.05f, player, stageClearPending = false, enemyDamageMultiplier = 1f)
            assertEquals("Phase 3 expected for $profile", BossPhase.PHASE_3_ANCIENT_FURY, ctrl.phase)
            phasesSeen.add(ctrl.phase)

            // Simulate brief combat ticks (telegraphs, attacks, projectiles, zones)
            repeat(60) {
                ctrl.update(0.05f, player, stageClearPending = false, enemyDamageMultiplier = 1.2f)
            }
            assertTrue(ctrl.projectiles.count { it.active } <= BossController.MAX_BOSS_PROJECTILES)
            assertTrue(ctrl.zones.count { it.active } <= BossController.MAX_BOSS_ZONES)

            // Defeat cleanup halts everything cleanly
            boss.hp = 0f
            ctrl.update(0.05f, player, stageClearPending = false, enemyDamageMultiplier = 1f)
            assertEquals(0, ctrl.projectiles.count { it.active })
            assertEquals(0, ctrl.zones.count { it.active })
            assertEquals(-1, ctrl.activeBossId)
            assertEquals(3, phasesSeen.size)
        }
    }

    // --- 4. Four New Regional Hazards ---

    @Test
    fun allFourNewHazardsDealZeroDamageDuringTelegraphAndRespectPoolCap() {
        val hazardRegions = listOf(
            RegionId.KUL_DAGLARI to HazardKind.LAVA_FISSURE,
            RegionId.UNUTULMUS_BATAKLIK to HazardKind.POISON_POOL_AND_ROOTS,
            RegionId.GOKLERIN_TAHTI to HazardKind.LIGHTNING_STRIKE_ZONE,
            RegionId.ERLIKIN_TAHTI to HazardKind.SOUL_DRAIN_RING,
        )
        hazardRegions.forEach { (regionId, expectedKind) ->
            val cfg = RegionCatalog.get(regionId).hazardConfig
            assertEquals(expectedKind, cfg.kind)

            val system = HazardSystem(random = Random(123))
            var hitCount = 0
            system.callbacks = object : HazardCallbacks {
                override fun onHazardHitPlayer(kind: HazardKind, damage: Float, x: Float, y: Float) {
                    hitCount++
                }
            }
            val player = PlayerEntity().apply {
                x = 200f
                y = 200f
                maxHp = 500f
                hp = 500f
            }
            val h = system.spawnDirect(player.x, player.y, cfg)
            assertNotNull("Hazard should spawn for $expectedKind", h)
            assertEquals(HazardState.TELEGRAPH, h!!.state)

            // During telegraph phase, zero hits and zero damage
            val halfTelegraph = cfg.telegraphSec * 0.4f
            system.update(halfTelegraph, cfg, player, stageClearPending = false)
            assertEquals(HazardState.TELEGRAPH, h.state)
            assertEquals("No damage allowed during telegraph for $expectedKind", 0, hitCount)
            assertEquals(500f, player.hp, 0.001f)

            // Fill pool up to MAX_HAZARDS and ensure cap is never exceeded
            repeat(HazardSystem.MAX_HAZARDS + 5) {
                system.spawnDirect(it * 40f - 100f, -200f, cfg)
            }
            assertTrue(system.activeHazardCount <= HazardSystem.MAX_HAZARDS)

            system.reset()
            assertEquals(0, system.activeHazardCount)
        }
    }

    // --- 5. Four New Regional Curses ---

    @Test
    fun allFourNewCursesWarnThenActivateAndResetCleanly() {
        assertEquals(8, RegionCurseCatalog.curses.size)
        val cases = listOf(
            RegionId.KUL_DAGLARI to CurseId.ASHEN_HEAT,
            RegionId.UNUTULMUS_BATAKLIK to CurseId.TOXIC_MIASMA,
            RegionId.GOKLERIN_TAHTI to CurseId.STORM_STATIC,
            RegionId.ERLIKIN_TAHTI to CurseId.ERLIK_DOMINION,
        )
        cases.forEach { (regionId, expectedCurse) ->
            val engine = newEngine()
            engine.startNewRun(regionId, enableCurses = true)
            assertEquals(expectedCurse, engine.regionCurseSystem.activeCurse?.id)
            assertEquals(CursePhase.WARNING, engine.regionCurseSystem.phase)
            engine.player.maxHp = 10000f
            engine.player.hp = 10000f
            repeat(150) { engine.step(0.03f) }
            assertEquals(CursePhase.ACTIVE, engine.regionCurseSystem.phase)

            // Turning curses off resets cleanly
            engine.startNewRun(regionId, enableCurses = false)
            assertEquals(CursePhase.INACTIVE, engine.regionCurseSystem.phase)
        }
    }

    // --- 6. Old 4-Region Save Migration ---

    @Test
    fun legacyFourRegionSaveMigratesSafelyWithoutDataLoss() {
        val prefs = context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putInt(SaveRepository.KEY_GOLD, 640)
            putString(
                SaveRepository.KEY_UNLOCKED_REGIONS,
                listOf(
                    RegionId.KARA_ORMAN.code,
                    RegionId.BUZUL_YAYLASI.code,
                    RegionId.KIZIL_BOZKIR.code,
                    RegionId.ERLIKIN_GOLGESI.code,
                ).joinToString(","),
            )
            putString(
                SaveRepository.KEY_COMPLETED_REGIONS,
                listOf(
                    RegionId.KARA_ORMAN.code,
                    RegionId.BUZUL_YAYLASI.code,
                    RegionId.KIZIL_BOZKIR.code,
                    RegionId.ERLIKIN_GOLGESI.code,
                ).joinToString(","),
            )
            putString(SaveRepository.KEY_CLAIMED_FIRST_CLEARS, RegionId.KARA_ORMAN.code)
            putInt(SaveRepository.KEY_META_LIFETIME_KILLS, 450)
            putInt(SaveRepository.KEY_BESTIARY_KARABURA, 88)
        }

        val repo = SaveRepository(context)
        val record = repo.loadRecord()
        assertEquals(640, record.gold)
        assertEquals(4, record.completedRegionIds.size)
        assertTrue(record.completedRegionIds.contains(RegionId.ERLIKIN_GOLGESI.code))
        assertFalse(record.meta.campaignVictoryAchieved)
        assertEquals(450, record.meta.lifetimeKills)
        assertEquals(88, record.bestiaryStats.karaburaKills)
        assertEquals(0, record.bestiaryStats.ashStalkerKills)
        assertEquals(0, record.bestiaryStats.erliksChosenKills)
    }

    // --- 7. Exact-Once Rewards, Relics, Achievements & Endgame Victory Flag ---

    @Test
    fun regions5To8RewardsAchievementsRelicsAndCampaignVictoryPersistExactOnce() {
        val repo = SaveRepository(context)
        val goldBefore = repo.loadRecord().gold

        val regions5To8 = listOf(
            RegionId.KARA_ORMAN,
            RegionId.BUZUL_YAYLASI,
            RegionId.KIZIL_BOZKIR,
            RegionId.ERLIKIN_GOLGESI,
            RegionId.KUL_DAGLARI,
            RegionId.UNUTULMUS_BATAKLIK,
            RegionId.GOKLERIN_TAHTI,
            RegionId.ERLIKIN_TAHTI,
        )
        var expectedGold = goldBefore
        regions5To8.forEach { regionId ->
            val first = repo.recordRegionCleared(regionId, bonusGold = 0)
            assertTrue("First clear should grant reward for $regionId", first.isFirstClear)
            expectedGold += first.grantedGold
            val second = repo.recordRegionCleared(regionId, bonusGold = 0)
            assertFalse("Replay must not double-grant first clear for $regionId", second.isFirstClear)
            expectedGold += second.grantedGold
        }

        val after = repo.loadRecord()
        assertEquals(expectedGold, after.gold)
        assertTrue(after.meta.campaignVictoryAchieved)
        assertEquals(8, after.completedRegionIds.size)

        // All 4 new relics unlocked via Regions 5–8 clears
        assertTrue(after.meta.unlockedRelicIds.contains(RelicId.CINDER_HEART))
        assertTrue(after.meta.unlockedRelicIds.contains(RelicId.SWAMP_CROWN))
        assertTrue(after.meta.unlockedRelicIds.contains(RelicId.THUNDER_SIGIL))
        assertTrue(after.meta.unlockedRelicIds.contains(RelicId.ERLIKS_EYE))
        assertEquals(12, RelicCatalog.relics.size)

        // All 5 new achievements completed and claimable strictly once
        val snapshots = MetaProgressionEngine.evaluateAchievements(after.meta, after.completedRegionIds)
        assertEquals(26, snapshots.size)
        val newAchievementIds = listOf(
            AchievementId.ASHEN_MOUNTAINS_CLEARED,
            AchievementId.FORGOTTEN_SWAMP_CLEARED,
            AchievementId.THRONE_OF_SKIES_CLEARED,
            AchievementId.THRONE_OF_ERLIK_CLEARED,
            AchievementId.CONQUEROR_OF_EIGHT_LANDS,
        )
        newAchievementIds.forEach { id ->
            val snap = snapshots.first { it.definition.id == id }
            assertEquals("Achievement $id should be completed", AchievementStatus.COMPLETED_UNCLAIMED, snap.status)
            val claim1 = repo.claimAchievementReward(id)
            assertTrue(claim1.claimed)
            val claim2 = repo.claimAchievementReward(id)
            assertFalse("Achievement $id must not double claim", claim2.claimed)
        }
        assertEquals(26, AchievementCatalog.achievements.size)
    }

    @Test
    fun backgroundMusicRemainsHardDisabledInPhase9() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        assertFalse(sound.isMusicEnabled)
        sound.isMusicEnabled = true
        assertFalse("Background music must stay permanently disabled", sound.isMusicEnabled)
        sound.release()
    }
}
