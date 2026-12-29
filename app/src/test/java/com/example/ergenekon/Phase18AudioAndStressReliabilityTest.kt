package com.example.ergenekon

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.AudioSampleSink
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.audio.SoundPriority
import com.example.ergenekon.audio.WriteStepResult
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class Phase18AudioAndStressReliabilityTest {

    private class SilentSound : SoundPlayer {
        override var isEnabled: Boolean = false
        override var isMusicEnabled: Boolean = false
        override fun playSlash() {}
        override fun playHit() {}
        override fun playKill() {}
        override fun playXp() {}
        override fun playHurt() {}
        override fun playLevelUp() {}
        override fun playButton() {}
        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    private lateinit var app: Application
    private lateinit var context: Context

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        context = app.applicationContext
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) { clear() }
    }

    private fun newEngine(seed: Int = 1818): GameEngine =
        GameEngine(soundEngine = SilentSound(), random = Random(seed))

    private fun fillEnemyPool(engine: GameEngine, count: Int = GameConfig.MAX_ACTIVE_ENEMIES) {
        var idx = 0
        while (idx < count) {
            val e = engine.enemyPool.obtain() ?: break
            e.id = 1000 + idx
            e.type = EnemyType.KARABURA
            e.x = 120f + idx * 8f
            e.y = 80f + (idx % 5) * 20f
            e.hp = 100f
            e.maxHp = 100f
            e.isBoss = false
            e.isElite = false
            idx++
        }
    }

    // --- 1. SoftwareAudioMixer Deterministic Unit Tests ---

    @Test
    fun mixerMixesEightSimultaneousVoicesWithExactSum() {
        val mixer = SoftwareAudioMixer(maxVoices = 8, chunkSamples = 4, maxZeroWriteRetries = 4)
        for (i in 0 until 8) {
            val pcm = ShortArray(4) { 100 }
            assertTrue(mixer.enqueue(pcm, volume = 1f, priority = SoundPriority.NORMAL))
        }
        assertEquals(8, mixer.activeVoiceCount())

        val captured = ShortArray(4)
        val result = mixer.stepOnceForTest { buf, off, cnt ->
            buf.copyInto(captured, 0, off, off + cnt)
            cnt
        }
        assertEquals(WriteStepResult.WROTE_COMPLETE, result)
        for (s in captured) {
            assertEquals(800.toShort(), s)
        }
        // All 4-sample voices finished cleanly and released their slots
        assertEquals(0, mixer.activeVoiceCount())
        assertFalse(mixer.hasPendingSamples())
    }

    @Test
    fun mixerProtectsHighPriorityVoiceFromLowPrioritySpamAndReplacesOldestSameTier() {
        val mixer = SoftwareAudioMixer(maxVoices = 8, chunkSamples = 4, maxZeroWriteRetries = 4)
        val criticalPcm = ShortArray(8) { 4000 }
        val lowPcm = ShortArray(8) { 100 }

        // Occupy all 8 slots with CRITICAL boss/stage-clear cues
        repeat(8) {
            assertTrue(mixer.enqueue(criticalPcm, volume = 1f, priority = SoundPriority.CRITICAL))
        }
        assertEquals(8, mixer.activeVoiceCount())

        // Incoming LOW/NORMAL/HIGH sounds must be rejected so critical cues aren't cut off
        assertFalse(mixer.enqueue(lowPcm, volume = 1f, priority = SoundPriority.LOW))
        assertFalse(mixer.enqueue(lowPcm, volume = 1f, priority = SoundPriority.NORMAL))
        assertFalse(mixer.enqueue(lowPcm, volume = 1f, priority = SoundPriority.HIGH))

        // First chunk still reflects all 8 CRITICAL voices (8 * 4000 = 32000)
        assertTrue(mixer.mixNextChunkIfNeeded())
        assertEquals(32000.toShort(), mixer.peekSample(0))

        // Same-priority CRITICAL replaces the oldest CRITICAL voice safely
        assertTrue(mixer.enqueue(ShortArray(4) { -1000 }, volume = 1f, priority = SoundPriority.CRITICAL))
        assertEquals(8, mixer.activeVoiceCount())
    }

    @Test
    fun mixerClipsPositiveAndNegativeOverflowSafely() {
        val mixer = SoftwareAudioMixer(maxVoices = 8, chunkSamples = 4, maxZeroWriteRetries = 4)
        val maxPos = ShortArray(4) { 25000 }
        val maxNeg = ShortArray(4) { -25000 }
        assertTrue(mixer.enqueue(maxPos, 1f, SoundPriority.NORMAL))
        assertTrue(mixer.enqueue(maxPos, 1f, SoundPriority.NORMAL))

        assertTrue(mixer.mixNextChunkIfNeeded())
        for (i in 0 until 4) {
            assertEquals(Short.MAX_VALUE, mixer.peekSample(i))
        }
        mixer.flushPendingAndVoices()

        assertTrue(mixer.enqueue(maxNeg, 1f, SoundPriority.NORMAL))
        assertTrue(mixer.enqueue(maxNeg, 1f, SoundPriority.NORMAL))
        assertTrue(mixer.mixNextChunkIfNeeded())
        for (i in 0 until 4) {
            assertEquals(Short.MIN_VALUE, mixer.peekSample(i))
        }
    }

    @Test
    fun mixerPreservesUnwrittenSamplesAcrossPartialWritesWithoutOverwritingBuffer() {
        val mixer = SoftwareAudioMixer(maxVoices = 8, chunkSamples = 6, maxZeroWriteRetries = 4)
        val pcm1 = shortArrayOf(10, 20, 30, 40, 50, 60)
        val pcm2 = shortArrayOf(999, 999, 999, 999, 999, 999)
        assertTrue(mixer.enqueue(pcm1, 1f, SoundPriority.NORMAL))

        val received = ArrayList<Short>()
        val writeSteps = intArrayOf(2, 1, 3)
        var stepIdx = 0
        val sink = AudioSampleSink { buf, off, cnt ->
            val take = minOf(cnt, writeSteps[stepIdx++])
            for (i in 0 until take) {
                received.add(buf[off + i])
            }
            take
        }

        // First partial write: 2 of 6 samples
        assertEquals(WriteStepResult.WROTE_PARTIAL, mixer.stepOnceForTest(sink))
        assertEquals(2, mixer.pendingOffset)
        assertEquals(4, mixer.pendingRemaining)

        // Enqueue another loud sound while chunk 1 still has unwritten samples
        assertTrue(mixer.enqueue(pcm2, 1f, SoundPriority.HIGH))

        // Second partial write: must continue chunk 1 at offset 2 without pcm2 overwriting it!
        assertEquals(WriteStepResult.WROTE_PARTIAL, mixer.stepOnceForTest(sink))
        assertEquals(3, mixer.pendingOffset)
        assertEquals(3, mixer.pendingRemaining)

        // Third partial write finishes chunk 1 cleanly
        assertEquals(WriteStepResult.WROTE_COMPLETE, mixer.stepOnceForTest(sink))
        assertEquals(0, mixer.pendingOffset)
        assertEquals(0, mixer.pendingRemaining)
        assertEquals(pcm1.toList(), received)

        // Only AFTER chunk 1 finishes does the next mix pick up pcm2
        val nextReceived = ShortArray(6)
        assertEquals(
            WriteStepResult.WROTE_COMPLETE,
            mixer.stepOnceForTest { buf, off, cnt ->
                buf.copyInto(nextReceived, 0, off, off + cnt)
                cnt
            }
        )
        assertEquals(pcm2.toList(), nextReceived.toList())
    }

    @Test
    fun mixerBoundsZeroWriteRetriesAndRecoversFromNegativeErrors() {
        val mixer = SoftwareAudioMixer(maxVoices = 8, chunkSamples = 4, maxZeroWriteRetries = 3)
        assertTrue(mixer.enqueue(ShortArray(4) { 500 }, 1f, SoundPriority.NORMAL))

        val zeroSink = AudioSampleSink { _, _, _ -> 0 }
        assertEquals(WriteStepResult.RETRY_ZERO, mixer.stepOnceForTest(zeroSink))
        assertEquals(1, mixer.zeroWriteCount)
        assertEquals(WriteStepResult.RETRY_ZERO, mixer.stepOnceForTest(zeroSink))
        assertEquals(2, mixer.zeroWriteCount)
        // 3rd consecutive zero write exhausts retry limit and drops pending chunk safely
        assertEquals(WriteStepResult.ZERO_RETRY_EXHAUSTED, mixer.stepOnceForTest(zeroSink))
        assertEquals(0, mixer.pendingRemaining)
        assertEquals(0, mixer.zeroWriteCount)

        // Negative AudioTrack error code drops pending chunk cleanly
        assertTrue(mixer.enqueue(ShortArray(4) { 700 }, 1f, SoundPriority.NORMAL))
        val errorSink = AudioSampleSink { _, _, _ -> -12 }
        assertEquals(WriteStepResult.ERROR_DROPPED, mixer.stepOnceForTest(errorSink))
        assertEquals(0, mixer.pendingRemaining)
        assertEquals(0, mixer.pendingOffset)

        // Stale write result after pause/flush is ignored completely
        assertTrue(mixer.enqueue(ShortArray(4) { 900 }, 1f, SoundPriority.NORMAL))
        assertTrue(mixer.mixNextChunkIfNeeded())
        val staleGen = mixer.snapshotFlushGeneration()
        mixer.flushPendingAndVoices()
        assertEquals(
            WriteStepResult.STALE_FLUSH_IGNORED,
            mixer.commitWriteResult(staleGen, 4, 4),
        )
        assertEquals(0, mixer.pendingRemaining)
    }

    @Test
    fun mixerHasFixedCapacityAndZeroBufferGrowthOverStressLoop() {
        val mixer = SoftwareAudioMixer(maxVoices = 8, chunkSamples = 16, maxZeroWriteRetries = 4)
        val pcm = ShortArray(32) { i -> (i * 100).toShort() }
        val sink = AudioSampleSink { _, _, cnt -> cnt }

        for (i in 0 until 1_000) {
            mixer.enqueue(pcm, volume = 0.5f, priority = if (i % 7 == 0) SoundPriority.CRITICAL else SoundPriority.LOW)
            mixer.stepOnceForTest(sink)
            assertTrue(mixer.activeVoiceCount() <= 8)
        }
        assertEquals(8, mixer.voiceBufferCapacity())
        assertEquals(16, mixer.mixBufferCapacity())
    }

    @Test
    fun mixerRejectsInvalidVolumeAndEmptyPcmSafely() {
        val mixer = SoftwareAudioMixer()
        assertFalse(mixer.enqueue(ShortArray(0), 1f))
        assertFalse(mixer.enqueue(ShortArray(4) { 100 }, 0f))
        assertFalse(mixer.enqueue(ShortArray(4) { 100 }, -0.5f))
        assertFalse(mixer.enqueue(ShortArray(4) { 100 }, Float.NaN))
        assertFalse(mixer.enqueue(ShortArray(4) { 100 }, Float.POSITIVE_INFINITY))
        assertEquals(0, mixer.activeVoiceCount())
    }

    @Test
    fun soundEngineLifecycleRemainsSafeAndMusicHardDisabled() {
        val engine = SoundEngine(initialEnabled = false, initialMusicEnabled = true)
        assertFalse(engine.isMusicEnabled)
        engine.isMusicEnabled = true
        assertFalse(engine.isMusicEnabled)

        repeat(5) {
            engine.pause()
            engine.resume()
        }
        engine.playBossHorn()
        engine.playStageClear()
        engine.playHit()
        engine.playXp()
        engine.release()
        engine.release()
        // Calls after release must be safe no-ops
        engine.resume()
        engine.playButton()
        engine.pause()
        assertFalse(engine.isMusicEnabled)
    }

    // --- 2. Long-Session Object Pool & Boss Spawn Safety ---

    @Test
    fun bossSpawnsEvenWhenEnemyPoolIsCompletelySaturatedWithoutExceedingCapacity() {
        val engine = newEngine()
        engine.startNewRun(RegionId.KARA_ORMAN)
        fillEnemyPool(engine, GameConfig.MAX_ACTIVE_ENEMIES)
        assertEquals(GameConfig.MAX_ACTIVE_ENEMIES, engine.enemyPool.activeCount)

        engine.spawnStageBoss()
        assertTrue("Boss must spawn by evicting farthest regular enemy", engine.bossSpawned)
        assertTrue(engine.enemyPool.activeCount <= GameConfig.MAX_ACTIVE_ENEMIES)
        assertEquals(1, engine.enemyPool.active.count { it.isBoss })

        // Calling spawnStageBoss again must NOT spawn a duplicate boss
        engine.spawnStageBoss()
        assertEquals(1, engine.enemyPool.active.count { it.isBoss })
    }

    @Test
    fun endlessMilestoneBossSpawnsUnderFullEnemyPoolWithoutDuplicates() {
        val engine = newEngine()
        engine.startEndlessRun()
        fillEnemyPool(engine, GameConfig.MAX_ACTIVE_ENEMIES)
        assertEquals(GameConfig.MAX_ACTIVE_ENEMIES, engine.enemyPool.activeCount)

        engine.spawnEndlessMilestoneBoss(RegionId.KIZIL_BOZKIR)
        assertTrue(engine.bossSpawned)
        assertEquals(1, engine.enemyPool.active.count { it.isBoss })
        assertTrue(engine.enemyPool.activeCount <= GameConfig.MAX_ACTIVE_ENEMIES)

        engine.spawnEndlessMilestoneBoss(RegionId.KUL_DAGLARI)
        assertEquals(1, engine.enemyPool.active.count { it.isBoss })
    }

    @Test
    fun repeatedPoolExhaustionAndRunResetsLeakZeroEntities() {
        val engine = newEngine()
        for (cycle in 0 until 6) {
            engine.startNewRun(RegionId.entries[cycle % RegionId.entries.size])
            // Saturate every fixed pool completely
            repeat(GameConfig.MAX_ACTIVE_ENEMIES + 20) { engine.enemyPool.obtain() }
            repeat(GameConfig.MAX_ACTIVE_GEMS + 20) { engine.gemPool.obtain() }
            repeat(GameConfig.MAX_ACTIVE_PARTICLES + 20) { engine.particlePool.obtain() }
            repeat(GameConfig.MAX_ACTIVE_DAMAGE_TEXTS + 20) { engine.damageTextPool.obtain() }
            repeat(GameConfig.MAX_ACTIVE_PROJECTILES + 20) { engine.weaponManager.projectilePool.obtain() }

            assertEquals(GameConfig.MAX_ACTIVE_ENEMIES, engine.enemyPool.activeCount)
            assertEquals(GameConfig.MAX_ACTIVE_GEMS, engine.gemPool.activeCount)
            assertEquals(GameConfig.MAX_ACTIVE_PARTICLES, engine.particlePool.activeCount)
            assertEquals(GameConfig.MAX_ACTIVE_DAMAGE_TEXTS, engine.damageTextPool.activeCount)
            assertEquals(GameConfig.MAX_ACTIVE_PROJECTILES, engine.weaponManager.projectilePool.activeCount)

            engine.returnToMenu()
            assertEquals(0, engine.enemyPool.activeCount)
            assertEquals(0, engine.gemPool.activeCount)
            assertEquals(0, engine.particlePool.activeCount)
            assertEquals(0, engine.damageTextPool.activeCount)
            assertEquals(0, engine.impactRingPool.activeCount)
            assertEquals(0, engine.weaponManager.projectilePool.activeCount)
            assertEquals(0, engine.weaponManager.lightningPool.activeCount)
            assertEquals(0, engine.weaponManager.shockwavePool.activeCount)
            assertEquals(0, engine.weaponManager.spectralChainPool.activeCount)
            assertEquals(0, engine.weaponManager.chestPool.activeCount)
            assertEquals(0, engine.mapChestSystem.pool.activeCount)
        }
    }

    // --- 3. Combat Stress Across All 4 Classes & All 8 Bosses ---

    @Test
    fun allFourHeroClassesWithLegendaryModsSurviveLongStressStepAndClearOnTransition() {
        val modPairs = listOf(
            HeroClassId.WARRIOR to LegendarySkillModId.ANCESTRAL_WALL,
            HeroClassId.ARCHER to LegendarySkillModId.THREE_EAGLES,
            HeroClassId.SHAMAN to LegendarySkillModId.SPIRIT_ECHO,
            HeroClassId.BERSERKER to LegendarySkillModId.FINAL_SURGE,
        )
        for ((classId, modId) in modPairs) {
            val engine = newEngine(seed = classId.ordinal + 400)
            engine.setHeroClass(classId, ClassMasteryProgress(level = 5, xp = 5000), modId)
            engine.startNewRun(RegionId.KIZIL_BOZKIR)

            // Seed enemies near player
            fillEnemyPool(engine, 24)
            engine.activateClassSkill()
            repeat(80) {
                engine.step(0.05f)
            }
            assertTrue(engine.player.x.isFinite() && engine.player.y.isFinite())
            assertTrue(engine.enemyPool.activeCount <= GameConfig.MAX_ACTIVE_ENEMIES)

            // Pause freezes timers and state
            engine.pause()
            val frozenSec = engine.elapsedSeconds
            repeat(10) { engine.step(0.1f) }
            assertEquals(frozenSec, engine.elapsedSeconds, 0.0001f)
            engine.resume()

            // Return to menu clears all active effects cleanly
            engine.returnToMenu()
            assertEquals(GamePhase.MAIN_MENU, engine.phase)
            assertFalse(engine.bossController.isEncounterActive)
            assertEquals(0, engine.enemyPool.activeCount)
        }
    }

    @Test
    fun allEightBossEncountersSpawnUpdateAndCleanUpWithoutErrors() {
        val engine = newEngine()
        for (region in RegionId.entries) {
            engine.startNewRun(region)
            engine.spawnStageBoss()
            assertTrue("${region.name} boss should spawn", engine.bossSpawned)
            assertTrue("${region.name} bossController should be active", engine.bossController.isEncounterActive)
            repeat(60) {
                engine.step(0.05f)
            }
            assertTrue(engine.player.x.isFinite() && engine.player.y.isFinite())
            engine.returnToMenu()
            assertFalse(engine.bossSpawned)
            assertFalse(engine.bossController.isEncounterActive)
            assertEquals(0, engine.enemyPool.activeCount)
        }
    }

    @Test
    fun regionAdvanceClearsAllTransientChestsEffectsAndHazards() {
        val engine = newEngine()
        engine.startNewRun(RegionId.KARA_ORMAN)
        engine.weaponManager.chestPool.obtain()
        engine.impactRingPool.obtain()
        engine.particlePool.obtain()
        assertEquals(1, engine.weaponManager.chestPool.activeCount)

        assertTrue(engine.advanceToNextStage())
        assertEquals(2, engine.currentStage)
        assertEquals(0, engine.weaponManager.chestPool.activeCount)
        assertEquals(0, engine.impactRingPool.activeCount)
        assertEquals(0, engine.particlePool.activeCount)
        assertEquals(0, engine.enemyPool.activeCount)
    }

    // --- 4. Save, Lifecycle & High-Wave Endless Regression ---

    @Test
    fun saveAndViewModelStressCycleNeverDuplicatesRewardsOrLosesProgress() {
        val repo = SaveRepository(context)
        RegionId.entries.forEach { repo.recordRegionCleared(it) }
        val goldBeforeReplays = repo.loadRecord().gold

        // Replaying already-cleared regions grants 0 duplicate first-clear gold
        RegionId.entries.forEach {
            val out = repo.recordRegionCleared(it)
            assertFalse(out.isFirstClear)
            assertEquals(0, out.grantedGold)
        }
        assertEquals(goldBeforeReplays, repo.loadRecord().gold)

        // Trial reward exact-once check
        val t1 = repo.recordTrialCompleted(TrialId.KURT_AVI, TrialDifficulty.STANDARD, 140, 80)
        val t2 = repo.recordTrialCompleted(TrialId.KURT_AVI, TrialDifficulty.STANDARD, 130, 85)
        assertTrue(t1.wasFirstClear)
        assertFalse(t2.wasFirstClear)
        assertTrue(t2.isNewBestTime)

        // Process recreation via fresh GameViewModel preserves all unlocked state
        val vm = GameViewModel(app)
        assertTrue(vm.uiState.value.isEndlessUnlocked)
        assertTrue(vm.startEndless())
        assertEquals(GameMode.ENDLESS, vm.engine.gameMode)

        // Long simulated Endless wave progression never crashes or drops finite bounds
        repeat(120) {
            vm.engine.step(0.1f)
        }
        assertTrue(vm.engine.elapsedSeconds.isFinite())
        assertNotNull(vm.uiState.value.saveRecord)
        assertFalse(vm.uiState.value.musicEnabled)
    }
}
