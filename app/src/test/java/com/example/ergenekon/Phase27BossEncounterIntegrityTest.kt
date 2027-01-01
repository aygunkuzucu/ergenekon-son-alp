package com.example.ergenekon

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.EffectsHelper
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.ImpactRing
import com.example.ergenekon.engine.ImpactRingStyle
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Particle
import com.example.ergenekon.engine.ParticleShape
import com.example.ergenekon.engine.boss.BossEffectMotif
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.BossPresentationCatalog
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.model.ControlPreferences
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.renderer.RegionEnvironmentCatalog
import com.example.ergenekon.ui.components.JOYSTICK_DEAD_ZONE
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
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase27BossEncounterIntegrityTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE).edit(commit = true) {
            clear()
        }
    }

    private class CountingAudio : SoundPlayer {
        override var isEnabled: Boolean = true
        override var isMusicEnabled: Boolean = false
        var entranceCalls = 0
        var phaseShiftCalls = 0
        var shieldBreakCalls = 0
        var defeatCalls = 0
        var stageClearCalls = 0

        override fun playSlash() {}
        override fun playHit() {}
        override fun playKill() {}
        override fun playXp() {}
        override fun playLevelUp() {}
        override fun playHurt() {}
        override fun playButton() {}
        override fun playBossHorn() {}
        override fun playBossEntranceCue(profileOrdinal: Int) { entranceCalls++ }
        override fun playBossPhaseShift() { phaseShiftCalls++ }
        override fun playBossShieldBreak() { shieldBreakCalls++ }
        override fun playBossDefeat() { defeatCalls++ }
        override fun playStageClear() { stageClearCalls++ }
        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    @Test
    fun bossPromptFreezesAllCombatDamageMovementAndTimersAndResumesCleanly() {
        val audio = CountingAudio()
        val engine = GameEngine(audio, Random(42))
        engine.startNewRun(startRegion = RegionId.KARA_ORMAN, enableCurses = true)

        // Place an enemy right on top of the player with 0 invuln to prove ZERO damage during prompt
        val foe = engine.enemyPool.obtain()!!
        foe.init(9001, EnemyType.KARABURA, engine.player.x + 4f, engine.player.y, 1f, false)
        engine.player.invulnTimer = 0f
        engine.player.hp = 85f
        val hpBefore = engine.player.hp
        val pxBefore = engine.player.x
        val pyBefore = engine.player.y
        val foeXBefore = foe.x
        val foeYBefore = foe.y
        val elapsedBefore = engine.elapsedSeconds
        val worldTimeBefore = engine.worldTime
        val enemyCountBefore = engine.enemyPool.activeCount

        assertTrue(engine.openBossPrompt())
        assertTrue(engine.bossPromptPending)
        assertFalse("Duplicate prompt open must be rejected", engine.openBossPrompt())
        assertFalse("Class skill must be rejected during prompt", engine.activateClassSkill())

        engine.moveInputX = 1f
        engine.moveInputY = 1f
        repeat(40) {
            engine.step(0.04f)
        }

        assertEquals("Player HP must remain untouched while prompt is open", hpBefore, engine.player.hp, 0.0001f)
        assertEquals("Player X must stay frozen", pxBefore, engine.player.x, 0.0001f)
        assertEquals("Player Y must stay frozen", pyBefore, engine.player.y, 0.0001f)
        assertEquals("Enemy X must stay frozen", foeXBefore, foe.x, 0.0001f)
        assertEquals("Enemy Y must stay frozen", foeYBefore, foe.y, 0.0001f)
        assertEquals("Elapsed time must stay frozen", elapsedBefore, engine.elapsedSeconds, 0.0001f)
        assertEquals("World time must stay frozen", worldTimeBefore, engine.worldTime, 0.0001f)
        assertEquals("No new enemies may spawn while prompt is open", enemyCountBefore, engine.enemyPool.activeCount)

        // Resuming via defer keeps exact state and advances simulation
        engine.deferBossPrompt()
        assertFalse(engine.bossPromptPending)
        assertTrue(engine.bossSummonDeferred)
        assertFalse("Cannot reopen prompt after defer", engine.openBossPrompt())

        engine.step(0.04f)
        assertTrue("Elapsed time resumes cleanly after defer", engine.elapsedSeconds > elapsedBefore)
        assertFalse(engine.bossSpawned)

        // Deferred summon triggers exactly one boss
        engine.summonDeferredBoss()
        assertTrue(engine.isBossActive)
        assertFalse(engine.bossSummonDeferred)
        assertEquals(1, engine.enemyPool.active.count { it.isBoss })
        engine.summonDeferredBoss()
        assertEquals(1, engine.enemyPool.active.count { it.isBoss })
        assertEquals(1, audio.entranceCalls)
    }

    @Test
    fun bossPromptSurvivesPauseResumeMenuReturnAndRejectsInvalidPhases() {
        val vm = GameViewModel(app)
        val engine = vm.engine
        vm.startGame(RegionId.BUZUL_YAYLASI)

        assertTrue(engine.openBossPrompt())
        vm.syncHudNow()
        assertTrue(vm.uiState.value.bossConfirmPromptVisible)

        val elapsedAtPrompt = engine.elapsedSeconds
        vm.pauseGame()
        assertEquals(GamePhase.PAUSED, engine.phase)
        assertTrue("Prompt state stays pending across pause", engine.bossPromptPending)
        vm.onFrame(0.05f)
        assertEquals(elapsedAtPrompt, engine.elapsedSeconds, 0.0001f)

        vm.resumeGame()
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertTrue("Prompt remains safely visible after resume", engine.bossPromptPending)
        vm.onFrame(0.05f)
        assertEquals("Simulation remains frozen until player answers prompt", elapsedAtPrompt, engine.elapsedSeconds, 0.0001f)

        // Returning to menu clears all prompt & deferred flags cleanly
        vm.returnToMenu()
        assertFalse(engine.bossPromptPending)
        assertFalse(engine.bossSummonDeferred)
        assertFalse(vm.uiState.value.bossConfirmPromptVisible)
        assertFalse(vm.uiState.value.bossSummonAvailable)

        // Invalid phases cannot open prompt (main menu, stage clear, game over, endless)
        assertFalse(engine.openBossPrompt())
        vm.startEndless()
        assertFalse("Endless mode must never open campaign boss prompt", engine.openBossPrompt())

        vm.startGame(RegionId.KARA_ORMAN)
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        boss.hp = 1f
        boss.applyBurn(500f, 2f)
        boss.burnTickTimer = 0.01f
        repeat(60) {
            if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                return@repeat
            }
            engine.step(0.02f)
        }
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertFalse("Stage clear cannot reopen boss prompt", engine.openBossPrompt())
    }

    @Test
    fun midTickKillQuotaHaltsTrailingHazardAndContactDamage() {
        val audio = CountingAudio()
        val engine = GameEngine(audio, Random(11))
        engine.startNewRun(startRegion = RegionId.KARA_ORMAN, enableCurses = false)
        engine.player.invulnTimer = 0f
        engine.player.hp = 100f
        engine.weaponSystem.baseDamage = 500f
        engine.weaponSystem.cooldown = 0.05f

        val quota = engine.stageKillTarget
        repeat(quota) { i ->
            val e = engine.enemyPool.obtain()!!
            e.init(4000 + i, EnemyType.KARABURA, engine.player.x + 26f, engine.player.y, 1f, false)
            e.hp = 1f
            e.speed = 0f
        }
        val hpStart = engine.player.hp
        repeat(20) {
            if (engine.bossPromptPending) return@repeat
            if (engine.phase == GamePhase.LEVEL_UP && engine.pendingChoices.isNotEmpty()) {
                engine.selectUpgrade(engine.pendingChoices.first())
                return@repeat
            }
            engine.step(0.02f)
        }
        assertTrue(engine.bossPromptPending)
        val hpFrozen = engine.player.hp
        assertEquals("Quota must match stage target without duplication", quota, engine.stageKills)
        assertTrue(hpStart >= hpFrozen)
        repeat(20) { engine.step(0.04f) }
        assertEquals("No damage may leak after prompt opens", hpFrozen, engine.player.hp, 0.0001f)
    }

    @Test
    fun allEightBossMotifsProduceDistinctShapesRingStylesAndMotionWithinCaps() {
        val specs = BossPresentationCatalog.specs
        assertEquals(8, specs.size)

        val ringStyles = mutableSetOf<ImpactRingStyle>()
        val shapeSignatures = mutableSetOf<Set<ParticleShape>>()
        val motionSignatures = mutableSetOf<Triple<Boolean, Boolean, Boolean>>() // (hasGravity, hasUpdraft, hasSwirl)

        specs.forEach { spec ->
            val pPool = ObjectPool(64) { Particle() }
            val rPool = ObjectPool(16) { ImpactRing() }
            EffectsHelper.burstBossMotif(
                particlePool = pPool,
                impactRingPool = rPool,
                spec = spec,
                x = 120f,
                y = 240f,
                particleCount = spec.defeatParticleCount,
                random = Random(99),
            )

            assertTrue("${spec.motif} particle count cap", pPool.activeCount in 1..EffectsHelper.MAX_BOSS_MOTIF_PARTICLES)
            assertTrue("${spec.motif} ring pool populated", rPool.activeCount >= 1)
            val activeParticles = pPool.active
            assertTrue(activeParticles.all { it.motif == spec.motif })
            assertEquals(EffectsHelper.ringStyleForMotif(spec.motif), rPool.active.first().ringStyle)

            ringStyles.add(rPool.active.first().ringStyle)
            shapeSignatures.add(activeParticles.map { it.shape }.toSet())
            motionSignatures.add(
                Triple(
                    activeParticles.any { it.gravityY > 0f },
                    activeParticles.any { it.gravityY < 0f },
                    activeParticles.any { it.swirl != 0f },
                ),
            )

            // Verify simulation step updates positions finitely with drag/gravity/swirl
            EffectsHelper.updateParticles(0.05f, pPool)
            assertTrue(pPool.active.all { it.x.isFinite() && it.y.isFinite() && it.rotation.isFinite() })
        }

        assertEquals("Every boss must have its own unique ring geometry style", 8, ringStyles.size)
        assertTrue("Boss motifs must use diverse particle shape sets", shapeSignatures.size >= 6)
        assertTrue("Boss motifs must use diverse physics/motion profiles", motionSignatures.size >= 4)
    }

    @Test
    fun bossDefeatFollowsTimedPresentationThenDispatchesSingleStageClear() {
        val audio = CountingAudio()
        val engine = GameEngine(audio, Random(77))
        var stageClearCallbacks = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = { _ -> },
            onStageClear = { stageClearCallbacks++ },
        )
        engine.startNewRun(startRegion = RegionId.KUL_DAGLARI)
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        val spec = BossPresentationCatalog.forRegion(RegionId.KUL_DAGLARI)

        // Add lingering minion & hazard/enemy to verify instant stop during defeat presentation
        val minion = engine.enemyPool.obtain()!!
        minion.init(7777, EnemyType.ASH_STALKER, engine.player.x + 12f, engine.player.y, 1f, false)
        minion.isBossMinion = true
        val normalFoe = engine.enemyPool.obtain()!!
        normalFoe.init(7778, EnemyType.ASH_STALKER, engine.player.x + 5f, engine.player.y, 1f, false)
        engine.player.invulnTimer = 0f
        engine.player.hp = 90f

        // Kill boss via lethal burn DOT
        boss.hp = 1f
        boss.applyBurn(500f, 2f)
        boss.burnTickTimer = 0.01f
        engine.step(0.02f)

        // Immediately after kill: defeat presentation active, NOT yet STAGE_CLEAR, attacks/minions stopped
        assertTrue("bossDefeatPending must activate on zero HP", engine.bossDefeatPending)
        assertTrue("isBossDefeatActive must be true during countdown", engine.isBossDefeatActive)
        assertEquals(spec.motif, engine.bossDefeatMotif)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals("Boss defeat audio fires exact once", 1, audio.defeatCalls)
        assertEquals("Stage clear callback must wait for defeat presentation", 0, stageClearCallbacks)
        assertEquals("Boss minions must be cleared immediately", 0, engine.enemyPool.active.count { it.isBossMinion })
        assertFalse("Boss controller must stop immediately", engine.bossController.isEncounterActive)

        val frozenElapsed = engine.elapsedSeconds
        val frozenHp = engine.player.hp
        val frozenFoeX = normalFoe.x
        // Step part-way through defeat presentation: combat & HP stay frozen while timer counts down
        engine.step(0.05f)
        engine.step(0.05f)
        assertEquals(frozenElapsed, engine.elapsedSeconds, 0.0001f)
        assertEquals(frozenHp, engine.player.hp, 0.0001f)
        assertEquals(frozenFoeX, normalFoe.x, 0.0001f)
        assertEquals(GamePhase.PLAYING, engine.phase)

        // Finish defeat presentation timer -> relic draft -> exact-once Stage Clear dispatch
        repeat(30) {
            if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
            if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                return@repeat
            }
            engine.step(0.04f)
        }
        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertFalse(engine.bossDefeatPending)
        assertEquals(1, stageClearCallbacks)
        assertEquals(1, audio.stageClearCalls)
        assertEquals(1, audio.defeatCalls)

        // Extra ticks in STAGE_CLEAR must never re-dispatch rewards
        repeat(10) { engine.step(0.04f) }
        assertEquals(1, stageClearCallbacks)
        assertEquals(1, audio.stageClearCalls)
    }

    @Test
    fun endlessBossDefeatNeverTriggersCampaignStageClearAndAllowsFutureBosses() {
        val audio = CountingAudio()
        val engine = GameEngine(audio, Random(55))
        var stageClears = 0
        engine.setCallbacks(
            onGameOver = { _, _, _ -> },
            onLevelUp = { _ -> },
            onStageClear = { stageClears++ },
        )
        engine.startEndlessRun()
        engine.spawnEndlessMilestoneBoss(RegionId.KARA_ORMAN)
        val boss = engine.bossController.activeBoss!!
        boss.hp = 1f
        boss.applyBurn(500f, 2f)
        boss.burnTickTimer = 0.01f
        engine.step(0.02f)

        repeat(40) { engine.step(0.04f) }
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(0, stageClears)
        assertFalse(engine.bossDefeatPending)
        assertEquals(1, audio.defeatCalls)

        // Subsequent Endless milestone boss spawns cleanly with fresh entrance cue
        engine.spawnEndlessMilestoneBoss(RegionId.ERLIKIN_TAHTI)
        assertTrue(engine.isBossActive)
        assertEquals(BossProfile.ERLIK_HAN, engine.activeBossProfile)
        assertEquals(2, audio.entranceCalls)
    }

    @Test
    fun phaseTransitionsFireOncePerPhaseAndGrantBriefDamageGrace() {
        val audio = CountingAudio()
        val engine = GameEngine(audio, Random(21))
        engine.startNewRun(startRegion = RegionId.GOKLERIN_TAHTI)
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        engine.player.invulnTimer = 0f

        // Drop straight into Phase 2
        boss.hp = boss.maxHp * 0.55f
        engine.step(0.02f)
        assertEquals(BossPhase.PHASE_2_BLOOD_MOON, engine.bossController.phase)
        assertTrue("Phase transition grace window must be active", engine.isBossPhaseTransitioning)
        assertTrue("Boss contact damage skipped during transition", boss.bossSkipContactDamage)
        assertEquals(1, audio.phaseShiftCalls)

        // Repeated ticks at same HP do not duplicate announcement or audio
        repeat(5) { engine.step(0.02f) }
        assertEquals(1, audio.phaseShiftCalls)

        // Advance past grace window -> normal combat resumes
        repeat(15) { engine.step(0.04f) }
        assertFalse(engine.isBossPhaseTransitioning)

        // Drop into Phase 3
        boss.hp = boss.maxHp * 0.25f
        engine.step(0.02f)
        assertEquals(BossPhase.PHASE_3_ANCIENT_FURY, engine.bossController.phase)
        assertTrue(engine.isBossPhaseTransitioning)
        assertEquals(2, audio.phaseShiftCalls)

        // Direct duplicate or regressed callbacks rejected
        engine.bossController.callbacks?.onPhaseTransition(BossPhase.PHASE_2_BLOOD_MOON, boss.x, boss.y)
        engine.bossController.callbacks?.onPhaseTransition(BossPhase.PHASE_3_ANCIENT_FURY, boss.x, boss.y)
        assertEquals(2, audio.phaseShiftCalls)
    }

    @Test
    fun restartAndMenuClearAllStaleDefeatEffectsAndState() {
        val audio = CountingAudio()
        val engine = GameEngine(audio, Random(19))
        engine.startNewRun(startRegion = RegionId.UNUTULMUS_BATAKLIK)
        engine.spawnStageBoss()
        val boss = engine.bossController.activeBoss!!
        boss.hp = 1f
        boss.applyBurn(500f, 2f)
        boss.burnTickTimer = 0.01f
        engine.step(0.02f)

        assertTrue(engine.bossDefeatPending)
        assertNotNull(engine.bossDefeatMotif)
        assertTrue(engine.particlePool.activeCount > 0)

        engine.returnToMenu()
        assertFalse(engine.bossDefeatPending)
        assertEquals(0f, engine.bossDefeatTimer, 0.0001f)
        assertNull(engine.bossDefeatMotif)
        assertEquals(0, engine.particlePool.activeCount)
        assertEquals(0, engine.impactRingPool.activeCount)
        assertEquals(GamePhase.MAIN_MENU, engine.phase)

        engine.startNewRun(startRegion = RegionId.ERLIKIN_TAHTI)
        assertFalse(engine.bossDefeatPending)
        assertEquals(0f, engine.bossDefeatTimer, 0.0001f)
        assertNull(engine.bossDefeatMotif)
    }

    @Test
    fun allFourHeroClassesCanTriggerAndCompleteBossEncountersAcrossAllEightBosses() {
        val audio = CountingAudio()
        val engine = GameEngine(audio, Random(33))
        HeroClassId.entries.forEach { heroClass ->
            RegionId.entries.forEach { region ->
                engine.setHeroClass(heroClass)
                engine.startNewRun(startRegion = region)
                engine.spawnStageBoss()
                val boss = engine.bossController.activeBoss!!
                val spec = BossPresentationCatalog.forRegion(region)
                assertEquals(spec.profile, engine.activeBossProfile)
                boss.hp = 1f
                boss.applyBurn(500f, 2f)
                boss.burnTickTimer = 0.01f
                engine.step(0.02f)
                assertTrue("Defeat presentation started for $heroClass/$region", engine.bossDefeatPending)
                assertEquals(spec.motif, engine.bossDefeatMotif)
                repeat(35) {
                    if (engine.phase == GamePhase.STAGE_CLEAR) return@repeat
                    if (engine.phase == GamePhase.RELIC_SELECT && engine.pendingRelicChoices.isNotEmpty()) {
                        engine.selectRegionalRelic(engine.pendingRelicChoices.first())
                        return@repeat
                    }
                    engine.step(0.04f)
                }
                assertEquals("Stage clear reached for $heroClass/$region", GamePhase.STAGE_CLEAR, engine.phase)
            }
        }
    }

    @Test
    fun phase21To25InvariantsRemainProtected() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true, context = app)
        assertFalse(sound.isMusicEnabled)
        sound.release()
        assertEquals(8, SoftwareAudioMixer.DEFAULT_MAX_VOICES)
        assertTrue(SaveRepository(app).loadRecord().musicEnabled)
        assertTrue(GameConfig.MAX_SCREEN_SHAKE <= 12f)
        assertEquals(8, RegionEnvironmentCatalog.MAX_LIT_TORCHES)
        assertTrue(EnvironmentAtlas::class.java.simpleName.isNotEmpty())
        assertEquals(0.08f, JOYSTICK_DEAD_ZONE, 0.0001f)
        assertEquals(ControlPreferences.DEFAULT, SaveRepository(app).loadRecord().controlPreferences)
        assertFalse(SaveRepository(app).loadRecord().tutorialCompleted)
    }
}
