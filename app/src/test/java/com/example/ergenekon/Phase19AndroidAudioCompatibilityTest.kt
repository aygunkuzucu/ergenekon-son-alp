package com.example.ergenekon

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.AndroidAudioSystemBridge
import com.example.ergenekon.audio.AudioFocusController
import com.example.ergenekon.audio.AudioFocusState
import com.example.ergenekon.audio.AudioInterruptSink
import com.example.ergenekon.audio.AudioRouteState
import com.example.ergenekon.audio.AudioSampleSink
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPriority
import com.example.ergenekon.audio.WriteStepResult
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.FrameTimeStats
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.MasteryTrialId
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase19AndroidAudioCompatibilityTest {

    private class FakeFocusController(
        var grantNextRequest: Boolean = true,
    ) : AudioFocusController {
        var requestCount = 0
        var abandonCount = 0
        override var isRegistered: Boolean = false
            private set

        override fun requestFocus(): Boolean {
            requestCount++
            isRegistered = grantNextRequest
            return grantNextRequest
        }

        override fun abandonFocus() {
            abandonCount++
            isRegistered = false
        }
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

    // --- 1. Audio Focus, Interruption & Hard-Disabled Music ---

    @Test
    fun audioFocusLossTransientAndDuckAndGainBehaveSafely() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        val focus = FakeFocusController(grantNextRequest = true)
        sound.setAudioFocusControllerForTest(focus)

        assertFalse(sound.isMusicEnabled)
        sound.isMusicEnabled = true
        assertFalse(sound.isMusicEnabled)

        // Establish an active focus session before simulating interruptions
        sound.playButton()
        assertEquals(1, focus.requestCount)
        assertTrue(sound.hasValidAudioFocusForTest())

        // Transient loss blocks playback and records diagnostics state
        sound.onAudioFocusLost(permanent = false, canDuck = false)
        assertTrue(sound.hasFocusLossBlockForTest())
        assertEquals(AudioFocusState.LOST_TRANSIENT, sound.diagnosticsSnapshot().audioFocusState)

        // Trying to play during focus loss must NOT request focus or enqueue audio
        sound.playHurt()
        assertEquals(1, focus.requestCount)
        assertEquals(0, sound.diagnosticsSnapshot().activeVoiceCount)

        // Duck loss records LOST_TRANSIENT_CAN_DUCK
        sound.onAudioFocusLost(permanent = false, canDuck = true)
        assertEquals(AudioFocusState.LOST_TRANSIENT_CAN_DUCK, sound.diagnosticsSnapshot().audioFocusState)

        // Focus regain clears the gate without resurrecting flushed SFX
        sound.onAudioFocusRegained()
        assertFalse(sound.hasFocusLossBlockForTest())
        assertEquals(AudioFocusState.GRANTED, sound.diagnosticsSnapshot().audioFocusState)
        assertEquals(0, sound.diagnosticsSnapshot().activeVoiceCount)

        sound.release()
    }

    @Test
    fun permanentFocusLossAndPostReleaseCallsAreStrictlyBlocked() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        val focus = FakeFocusController(grantNextRequest = true)
        sound.setAudioFocusControllerForTest(focus)

        sound.onAudioFocusLost(permanent = true, canDuck = false)
        assertTrue(sound.hasFocusLossBlockForTest())
        assertEquals(AudioFocusState.LOST_PERMANENT, sound.diagnosticsSnapshot().audioFocusState)

        // Release shuts down focus and blocks all future callbacks/regains
        sound.release()
        sound.onAudioFocusRegained()
        assertTrue(sound.hasFocusLossBlockForTest())
        assertEquals(AudioFocusState.NONE, sound.diagnosticsSnapshot().audioFocusState)
        assertEquals(0, sound.diagnosticsSnapshot().activeTrackCount)
        assertFalse(sound.isMusicEnabled)

        // Repeated release is safe and idempotent
        val abandonsBefore = focus.abandonCount
        sound.release()
        assertEquals(abandonsBefore, focus.abandonCount)
        sound.playBossHorn()
        sound.playStageClear()
        assertEquals(0, focus.requestCount)
    }

    @Test
    fun routeChangesAndRepeatedInterruptionsMarkTrackResetAndUpdateDiagnostics() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val focus = FakeFocusController(grantNextRequest = true)
        sound.setAudioFocusControllerForTest(focus)

        repeat(4) {
            sound.onAudioRouteChanged(AudioRouteState.BLUETOOTH, requiresTrackReset = true)
            assertEquals(AudioRouteState.BLUETOOTH, sound.diagnosticsSnapshot().audioRoute)
            assertTrue(sound.isRouteResetPendingForTest())

            sound.pause()
            sound.onAudioFocusLost(permanent = false, canDuck = false)
            sound.onAudioFocusRegained()
            sound.resume()

            sound.onAudioRouteChanged(AudioRouteState.WIRED_HEADSET, requiresTrackReset = true)
            assertEquals(AudioRouteState.WIRED_HEADSET, sound.diagnosticsSnapshot().audioRoute)
        }

        // Route update that doesn't require reset preserves current route metadata safely
        sound.onAudioRouteChanged(AudioRouteState.SPEAKER, requiresTrackReset = false)
        assertEquals(AudioRouteState.SPEAKER, sound.diagnosticsSnapshot().audioRoute)
        sound.release()
    }

    @Test
    fun androidBridgePreventsDuplicateReceiversAndDetachesCleanly() {
        val sink = object : AudioInterruptSink {
            override fun onAudioFocusLost(permanent: Boolean, canDuck: Boolean, callbackGeneration: Long) {}
            override fun onAudioFocusRegained(callbackGeneration: Long) {}
            override fun onAudioRouteChanged(newRoute: AudioRouteState, requiresTrackReset: Boolean) {}
        }
        val bridge = AndroidAudioSystemBridge(context, sink)
        bridge.attachReceivers()
        val firstNoisyState = bridge.isNoisyReceiverRegistered
        val firstDevCbState = bridge.isDeviceCallbackRegistered

        // Attaching twice must NOT register duplicate receivers/callbacks or crash
        bridge.attachReceivers()
        assertEquals(firstNoisyState, bridge.isNoisyReceiverRegistered)
        assertEquals(firstDevCbState, bridge.isDeviceCallbackRegistered)

        // Detach twice must be strictly idempotent
        bridge.detachAndRelease()
        assertFalse(bridge.isNoisyReceiverRegistered)
        assertFalse(bridge.isDeviceCallbackRegistered)
        assertFalse(bridge.isRegistered)
        bridge.detachAndRelease()
        assertFalse(bridge.isNoisyReceiverRegistered)
    }

    // --- 2. Mixer Diagnostics Telemetry & Route Change During Partial Write ---

    @Test
    fun mixerDiagnosticsTrackPartialWritesZeroRetriesErrorsAndDroppedSounds() {
        val mixer = SoftwareAudioMixer(maxVoices = 8, chunkSamples = 6, maxZeroWriteRetries = 2)
        val pcm = shortArrayOf(10, 20, 30, 40, 50, 60)

        // Reject invalid volume -> droppedSoundCount increments
        assertFalse(mixer.enqueue(pcm, 0f, SoundPriority.NORMAL))
        assertEquals(1, mixer.droppedSoundCount)

        // Partial write increments partialWriteCount
        assertTrue(mixer.enqueue(pcm, 1f, SoundPriority.NORMAL))
        val partialResult = mixer.stepOnceForTest(AudioSampleSink { _, _, _ -> 2 })
        assertEquals(WriteStepResult.WROTE_PARTIAL, partialResult)
        assertEquals(1, mixer.partialWriteCount)

        // Simulate route change / pause flush mid-partial-write
        val staleGen = mixer.snapshotFlushGeneration()
        mixer.flushPendingAndVoices()
        assertEquals(0, mixer.pendingRemaining)
        assertEquals(WriteStepResult.STALE_FLUSH_IGNORED, mixer.commitWriteResult(staleGen, 4, 4))

        // Zero-write exhaustion increments zeroWriteRetryCount and droppedSoundCount
        assertTrue(mixer.enqueue(pcm, 1f, SoundPriority.NORMAL))
        assertEquals(WriteStepResult.RETRY_ZERO, mixer.stepOnceForTest { _, _, _ -> 0 })
        assertEquals(WriteStepResult.ZERO_RETRY_EXHAUSTED, mixer.stepOnceForTest { _, _, _ -> 0 })
        assertEquals(2, mixer.zeroWriteRetryCount)

        // Negative write error increments errorWriteCount and droppedSoundCount
        assertTrue(mixer.enqueue(pcm, 1f, SoundPriority.NORMAL))
        assertEquals(WriteStepResult.ERROR_DROPPED, mixer.stepOnceForTest { _, _, _ -> -12 })
        assertEquals(1, mixer.errorWriteCount)
        assertTrue(mixer.droppedSoundCount >= 3)
    }

    // --- 3. FrameTimeStats & RuntimeDiagnosticsSnapshot ---

    @Test
    fun frameTimeStatsAndRuntimeDiagnosticsReportAreAccurate() {
        val stats = FrameTimeStats()
        stats.recordFrameSeconds(0f)
        stats.recordFrameSeconds(-0.1f)
        stats.recordFrameSeconds(Float.NaN)
        assertEquals(0L, stats.sampleCount)

        stats.recordFrameSeconds(0.016f)
        stats.recordFrameSeconds(0.032f)
        stats.recordFrameSeconds(0.016f)
        assertEquals(3L, stats.sampleCount)
        assertEquals(16f, stats.lastFrameMs, 0.1f)
        assertEquals(32f, stats.worstFrameMs, 0.1f)
        assertTrue(stats.avgFrameMs > 15f && stats.avgFrameMs < 32f)

        val vm = GameViewModel(app)
        vm.startGame(RegionId.KARA_ORMAN)
        vm.onFrame(0.016f)
        vm.onFrame(0.025f)
        val snap = vm.getRuntimeDiagnosticsSnapshot()
        assertEquals(GameConfig.MAX_ACTIVE_ENEMIES, snap.enemies.capacity)
        assertEquals(GameConfig.MAX_ACTIVE_PROJECTILES, snap.projectiles.capacity)
        assertEquals(8, snap.audio.maxVoiceCapacity)
        assertTrue(snap.audio.activeTrackCount <= 1)
        assertTrue(snap.worstFrameMs >= 24.9f)
        val report = snap.toCompactReport()
        assertTrue(report.contains("AUDIO:"))
        assertTrue(report.contains("ROUTE:"))
        assertTrue(report.contains("POOLS:"))
        assertTrue(report.contains("FRAME ms:"))
        vm.returnToMenu()
    }

    // --- 4. Extended Long-Session Regression Across All Modes ---

    @Test
    fun extendedSessionAcrossAllClassesBossesModesAndSaturatedPoolsIsStable() {
        val repo = SaveRepository(context)
        RegionId.entries.forEach { repo.recordRegionCleared(it) }
        val goldAfterCampaign = repo.loadRecord().gold

        val vm = GameViewModel(app)
        // Re-clearing already cleared campaign regions yields zero duplicate rewards
        assertFalse(repo.recordRegionCleared(RegionId.KARA_ORMAN).isFirstClear)
        assertEquals(goldAfterCampaign, repo.loadRecord().gold)

        // All 4 hero classes + pause/resume + returnToMenu cycles
        for (classId in HeroClassId.entries) {
            vm.engine.setHeroClass(classId, ClassMasteryProgress(level = 5, xp = 5000))
            vm.startGame(RegionId.entries[classId.ordinal])
            repeat(20) { vm.onFrame(0.03f) }
            vm.pauseGame()
            assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
            vm.resumeGame()
            assertEquals(GamePhase.PLAYING, vm.uiState.value.phase)
            vm.returnToMenu()
            assertEquals(0, vm.engine.enemyPool.activeCount)
        }

        // All 8 bosses spawn uniquely & keep finite coordinates
        for (region in RegionId.entries) {
            vm.startGame(region)
            vm.engine.spawnStageBoss()
            assertTrue(vm.engine.bossSpawned)
            assertEquals(1, vm.engine.enemyPool.active.count { it.isBoss })
            repeat(25) { vm.onFrame(0.04f) }
            assertTrue(vm.engine.player.x.isFinite() && vm.engine.player.y.isFinite())
            vm.returnToMenu()
        }

        // Trial mode
        vm.startTrial(TrialId.DEMIR_IRADE, TrialDifficulty.STANDARD)
        assertEquals(GameMode.TRIAL, vm.uiState.value.gameMode)
        repeat(20) { vm.onFrame(0.03f) }
        vm.returnToMenu()

        // Mastery Trial mode
        assertTrue(vm.startMasteryTrial(MasteryTrialId.WARRIOR_IRON_WALL, TrialDifficulty.STANDARD))
        assertEquals(GameMode.MASTERY_TRIAL, vm.uiState.value.gameMode)
        repeat(20) { vm.onFrame(0.03f) }
        vm.returnToMenu()

        // High-density Endless mode with saturated enemy & projectile pools + milestone boss
        assertTrue(vm.startEndless())
        repeat(GameConfig.MAX_ACTIVE_ENEMIES + 10) {
            val e = vm.engine.enemyPool.obtain() ?: return@repeat
            e.id = 5000 + it
            e.type = EnemyType.KARABURA
            e.x = 200f + it * 5f
            e.y = 100f
            e.hp = 100f
            e.maxHp = 100f
            e.isBoss = false
            e.isElite = false
        }
        repeat(GameConfig.MAX_ACTIVE_PROJECTILES + 10) { vm.engine.weaponManager.projectilePool.obtain() }
        assertEquals(GameConfig.MAX_ACTIVE_ENEMIES, vm.engine.enemyPool.activeCount)
        assertEquals(GameConfig.MAX_ACTIVE_PROJECTILES, vm.engine.weaponManager.projectilePool.activeCount)

        vm.engine.spawnEndlessMilestoneBoss(RegionId.ERLIKIN_TAHTI)
        assertTrue(vm.engine.bossSpawned)
        assertEquals(1, vm.engine.enemyPool.active.count { it.isBoss })
        assertTrue(vm.engine.enemyPool.activeCount <= GameConfig.MAX_ACTIVE_ENEMIES)
        repeat(25) { vm.onFrame(0.03f) }
        assertTrue(vm.engine.player.x.isFinite() && vm.engine.player.y.isFinite())
        assertFalse(vm.uiState.value.musicEnabled)
        vm.returnToMenu()
    }
}
