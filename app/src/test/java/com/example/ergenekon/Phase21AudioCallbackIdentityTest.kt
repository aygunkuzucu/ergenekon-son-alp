package com.example.ergenekon

import android.app.Application
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.AndroidAudioSystemBridge
import com.example.ergenekon.audio.AudioFocusState
import com.example.ergenekon.audio.AudioRouteState
import com.example.ergenekon.audio.FocusPlatformAdapter
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPriority
import com.example.ergenekon.audio.WriteStepResult
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase21AudioCallbackIdentityTest {

    private class RecordingPlatformAdapter(
        override val useModernFocusApi: Boolean,
        var grantNextRequest: Boolean = true,
        private val onBeforeGrant: ((index: Int) -> Unit)? = null,
    ) : FocusPlatformAdapter {
        val modernRequests = CopyOnWriteArrayList<AudioFocusRequest>()
        val modernListeners = CopyOnWriteArrayList<AudioManager.OnAudioFocusChangeListener>()
        val abandonedModernRequests = CopyOnWriteArrayList<AudioFocusRequest>()
        val legacyListeners = CopyOnWriteArrayList<AudioManager.OnAudioFocusChangeListener>()
        val abandonedLegacyListeners = CopyOnWriteArrayList<AudioManager.OnAudioFocusChangeListener>()
        val lastRequestGranted = AtomicBoolean(false)

        override fun requestModern(
            request: AudioFocusRequest,
            listener: AudioManager.OnAudioFocusChangeListener,
        ): Boolean {
            val idx = modernRequests.size
            modernRequests.add(request)
            modernListeners.add(listener)
            onBeforeGrant?.invoke(idx)
            val result = grantNextRequest
            lastRequestGranted.set(result)
            return result
        }

        override fun abandonModern(request: AudioFocusRequest) {
            abandonedModernRequests.add(request)
        }

        override fun requestLegacy(listener: AudioManager.OnAudioFocusChangeListener): Boolean {
            val idx = legacyListeners.size
            legacyListeners.add(listener)
            onBeforeGrant?.invoke(idx)
            val result = grantNextRequest
            lastRequestGranted.set(result)
            return result
        }

        override fun abandonLegacy(listener: AudioManager.OnAudioFocusChangeListener) {
            abandonedLegacyListeners.add(listener)
        }

        fun deliverFocusChange(sessionIndex: Int, focusChange: Int) {
            if (useModernFocusApi) {
                modernListeners[sessionIndex].onAudioFocusChange(focusChange)
            } else {
                legacyListeners[sessionIndex].onAudioFocusChange(focusChange)
            }
        }
    }

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    // --- 1. Exact 10-step callback identity sequence (Modern API 26+) ---

    @Test
    fun modernApiIsolatesPerSessionRequestIdentityThroughFullSequence() {
        runExactTenStepSequence(useModernApi = true)
    }

    // --- 2. Exact 10-step callback identity sequence (Legacy API 24-25) ---

    @Test
    fun legacyApiIsolatesPerSessionListenerIdentityThroughFullSequence() {
        runExactTenStepSequence(useModernApi = false)
    }

    private fun runExactTenStepSequence(useModernApi: Boolean) {
        val adapter = RecordingPlatformAdapter(useModernFocusApi = useModernApi, grantNextRequest = true)
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        val bridge = AndroidAudioSystemBridge(app, sound, focusPlatformAdapterOverride = adapter)
        sound.setAudioFocusControllerForTest(bridge)

        // 1. Session A requests focus
        sound.playSlash()
        val genA = sound.activeFocusGenerationForTest()
        assertTrue(genA > 0L)
        assertTrue(sound.hasValidAudioFocusForTest())
        assertTrue(bridge.isRegistered)

        // 2. Session A is abandoned
        sound.pause()
        assertFalse(bridge.isRegistered)
        if (useModernApi) {
            assertEquals(1, adapter.abandonedModernRequests.size)
            assertTrue(adapter.abandonedModernRequests[0] === adapter.modernRequests[0])
        } else {
            assertEquals(1, adapter.abandonedLegacyListeners.size)
            assertTrue(adapter.abandonedLegacyListeners[0] === adapter.legacyListeners[0])
        }

        // 3. Session B requests focus
        sound.resume()
        sound.playHurt()
        val genB = sound.activeFocusGenerationForTest()
        assertTrue(genB > genA)
        assertTrue(sound.hasValidAudioFocusForTest())
        assertTrue(bridge.isRegistered)

        // Verify distinct session objects were created (no listener/request reuse)
        if (useModernApi) {
            assertEquals(2, adapter.modernRequests.size)
            assertNotSame(adapter.modernRequests[0], adapter.modernRequests[1])
            assertNotSame(
                adapter.modernListeners[0],
                adapter.modernListeners[1],
            )
        } else {
            assertEquals(2, adapter.legacyListeners.size)
            assertNotSame(adapter.legacyListeners[0], adapter.legacyListeners[1])
        }

        // 4. Delayed GAIN from A arrives -> retains genA, rejected by SoundEngine
        adapter.deliverFocusChange(0, AudioManager.AUDIOFOCUS_GAIN)
        var diag = sound.diagnosticsSnapshot()
        assertEquals(genA, diag.lastCallbackGenerationReceived)
        assertEquals(genA, diag.lastCallbackGenerationRejected)
        assertEquals(genB, diag.currentActiveFocusGeneration)
        assertEquals(1, diag.staleCallbackRejectedCount)
        assertEquals(1, diag.obsoleteSessionCallbackCount)

        // 5. Delayed LOSS & CAN_DUCK from A arrive -> retain genA, rejected
        adapter.deliverFocusChange(0, AudioManager.AUDIOFOCUS_LOSS)
        adapter.deliverFocusChange(0, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        diag = sound.diagnosticsSnapshot()
        assertEquals(genA, diag.lastCallbackGenerationReceived)
        assertEquals(genA, diag.lastCallbackGenerationRejected)
        assertEquals(3, diag.staleCallbackRejectedCount)
        assertEquals(3, diag.obsoleteSessionCallbackCount)

        // 6. Session B remains completely unaffected
        assertTrue(sound.hasValidAudioFocusForTest())
        assertFalse(sound.hasFocusLossBlockForTest())
        assertFalse(diag.isDucked)
        assertEquals(1f, sound.currentOutputVolumeScaleForTest(), 0.001f)
        assertEquals(AudioFocusState.GRANTED, diag.audioFocusState)

        // 7. GAIN from B is accepted
        adapter.deliverFocusChange(1, AudioManager.AUDIOFOCUS_GAIN)
        diag = sound.diagnosticsSnapshot()
        assertEquals(genB, diag.lastCallbackGenerationReceived)
        assertEquals(3, diag.staleCallbackRejectedCount)
        assertEquals(AudioFocusState.GRANTED, diag.audioFocusState)

        // 8. LOSS from B is handled correctly
        adapter.deliverFocusChange(1, AudioManager.AUDIOFOCUS_LOSS)
        diag = sound.diagnosticsSnapshot()
        assertTrue(sound.hasFocusLossBlockForTest())
        assertFalse(sound.hasValidAudioFocusForTest())
        assertEquals(AudioFocusState.LOST_PERMANENT, diag.audioFocusState)
        assertEquals(0, diag.activeVoiceCount)

        // 9. Release occurs
        sound.release()
        bridge.detachAndRelease()
        if (useModernApi) {
            assertEquals(2, adapter.abandonedModernRequests.size)
            assertTrue(adapter.abandonedModernRequests[1] === adapter.modernRequests[1])
        } else {
            assertEquals(2, adapter.abandonedLegacyListeners.size)
            assertTrue(adapter.abandonedLegacyListeners[1] === adapter.legacyListeners[1])
        }

        // 10. Delayed callbacks from both A and B are rejected after release
        adapter.deliverFocusChange(0, AudioManager.AUDIOFOCUS_GAIN)
        adapter.deliverFocusChange(1, AudioManager.AUDIOFOCUS_GAIN)
        adapter.deliverFocusChange(1, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        diag = sound.diagnosticsSnapshot()
        assertEquals(6, diag.staleCallbackRejectedCount)
        assertEquals(6, diag.obsoleteSessionCallbackCount)
        assertEquals(AudioFocusState.NONE, diag.audioFocusState)
        assertFalse(diag.focusSessionActive)
        assertFalse(diag.isDucked)
        assertEquals(0, diag.activeTrackCount)
        assertFalse(sound.isMusicEnabled)
    }

    // --- 3. Stale CAN_DUCK / GAIN cannot alter active session duck volume ---

    @Test
    fun staleDuckAndGainFromOldSessionCannotAlterActiveSessionVolume() {
        val adapter = RecordingPlatformAdapter(useModernFocusApi = true, grantNextRequest = true)
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val bridge = AndroidAudioSystemBridge(app, sound, focusPlatformAdapterOverride = adapter)
        sound.setAudioFocusControllerForTest(bridge)

        // Session A -> abandon -> Session B
        sound.playStageClear()
        val genA = sound.activeFocusGenerationForTest()
        sound.pause()
        sound.resume()
        sound.playBossHorn()
        val genB = sound.activeFocusGenerationForTest()
        assertTrue(genB > genA)

        // Stale CAN_DUCK from A must NOT duck B
        adapter.deliverFocusChange(0, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertFalse(sound.diagnosticsSnapshot().isDucked)
        assertEquals(1f, sound.currentOutputVolumeScaleForTest(), 0.001f)

        // Legitimate CAN_DUCK from B soft-ducks to 0.35f without flushing
        adapter.deliverFocusChange(1, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertTrue(sound.diagnosticsSnapshot().isDucked)
        assertFalse(sound.hasFocusLossBlockForTest())
        assertEquals(0.35f, sound.currentOutputVolumeScaleForTest(), 0.001f)

        // Stale GAIN from A must NOT unduck B
        adapter.deliverFocusChange(0, AudioManager.AUDIOFOCUS_GAIN)
        assertTrue(sound.diagnosticsSnapshot().isDucked)
        assertEquals(0.35f, sound.currentOutputVolumeScaleForTest(), 0.001f)

        // Legitimate GAIN from B restores 1.0f
        adapter.deliverFocusChange(1, AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(sound.diagnosticsSnapshot().isDucked)
        assertEquals(1f, sound.currentOutputVolumeScaleForTest(), 0.001f)

        // Transient full loss on B flushes pending cues; regain must NOT resurrect them
        sound.playBossDefeat()
        adapter.deliverFocusChange(1, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertTrue(sound.hasFocusLossBlockForTest())
        assertEquals(0, sound.diagnosticsSnapshot().activeVoiceCount)
        adapter.deliverFocusChange(1, AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(sound.hasFocusLossBlockForTest())
        assertEquals(0, sound.diagnosticsSnapshot().activeVoiceCount)

        sound.release()
        bridge.detachAndRelease()
    }

    // --- 4. Pause & Release during in-flight request ---

    @Test
    fun pauseDuringInFlightRequestAbandonsExactModernRequest() {
        val entered = CountDownLatch(1)
        val proceed = CountDownLatch(1)
        val adapter = RecordingPlatformAdapter(
            useModernFocusApi = true,
            grantNextRequest = true,
            onBeforeGrant = {
                entered.countDown()
                proceed.await(2, TimeUnit.SECONDS)
            },
        )
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val bridge = AndroidAudioSystemBridge(app, sound, focusPlatformAdapterOverride = adapter)
        sound.setAudioFocusControllerForTest(bridge)

        val executor = Executors.newSingleThreadExecutor()
        try {
            val task = executor.submit { sound.playHurt() }
            assertTrue(entered.await(2, TimeUnit.SECONDS))

            sound.pause()
            proceed.countDown()
            task.get(2, TimeUnit.SECONDS)
        } finally {
            proceed.countDown()
            executor.shutdownNow()
        }

        assertFalse(sound.hasValidAudioFocusForTest())
        assertFalse(bridge.isRegistered)
        assertEquals(1, adapter.modernRequests.size)
        assertTrue(adapter.abandonedModernRequests.any { it === adapter.modernRequests[0] })

        // Late callback from that abandoned in-flight request must be rejected
        adapter.deliverFocusChange(0, AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(sound.hasValidAudioFocusForTest())
        assertTrue(sound.diagnosticsSnapshot().staleCallbackRejectedCount >= 1)

        sound.release()
        bridge.detachAndRelease()
    }

    @Test
    fun releaseDuringInFlightRequestAbandonsExactLegacyListener() {
        val entered = CountDownLatch(1)
        val proceed = CountDownLatch(1)
        val adapter = RecordingPlatformAdapter(
            useModernFocusApi = false,
            grantNextRequest = true,
            onBeforeGrant = {
                entered.countDown()
                proceed.await(2, TimeUnit.SECONDS)
            },
        )
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val bridge = AndroidAudioSystemBridge(app, sound, focusPlatformAdapterOverride = adapter)
        sound.setAudioFocusControllerForTest(bridge)

        val executor = Executors.newSingleThreadExecutor()
        try {
            val task = executor.submit { sound.playLevelUp() }
            assertTrue(entered.await(2, TimeUnit.SECONDS))

            sound.release()
            bridge.detachAndRelease()
            proceed.countDown()
            task.get(2, TimeUnit.SECONDS)
        } finally {
            proceed.countDown()
            executor.shutdownNow()
        }

        assertFalse(sound.hasValidAudioFocusForTest())
        assertEquals(1, adapter.legacyListeners.size)
        assertTrue(adapter.abandonedLegacyListeners.any { it === adapter.legacyListeners[0] })

        adapter.deliverFocusChange(0, AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(sound.hasValidAudioFocusForTest())
        assertEquals(AudioFocusState.NONE, sound.diagnosticsSnapshot().audioFocusState)
        assertTrue(sound.diagnosticsSnapshot().obsoleteSessionCallbackCount >= 1)
    }

    // --- 5. Overlapping requests, denial/retry & rapid session replacement ---

    @Test
    fun overlappingRequestsSuppressedAndDenialRetriesCleanly() {
        val entered = CountDownLatch(1)
        val proceed = CountDownLatch(1)
        val adapter = RecordingPlatformAdapter(
            useModernFocusApi = true,
            grantNextRequest = false,
            onBeforeGrant = { idx ->
                if (idx == 0) {
                    entered.countDown()
                    proceed.await(2, TimeUnit.SECONDS)
                }
            },
        )
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val bridge = AndroidAudioSystemBridge(app, sound, focusPlatformAdapterOverride = adapter)
        sound.setAudioFocusControllerForTest(bridge)

        val executor = Executors.newSingleThreadExecutor()
        try {
            val first = executor.submit { sound.playHurt() }
            assertTrue(entered.await(2, TimeUnit.SECONDS))

            // Overlapping request must not block or create a second request
            sound.playLevelUp()
            assertEquals(1, adapter.modernRequests.size)

            proceed.countDown()
            first.get(2, TimeUnit.SECONDS)
        } finally {
            proceed.countDown()
            executor.shutdownNow()
        }

        assertFalse(sound.hasValidAudioFocusForTest())
        assertEquals(1, sound.diagnosticsSnapshot().focusDenialCount)
        assertEquals(AudioFocusState.LOST_TRANSIENT, sound.diagnosticsSnapshot().audioFocusState)

        // Retry succeeds with a fresh session object
        adapter.grantNextRequest = true
        sound.playChestOpen()
        assertTrue(sound.hasValidAudioFocusForTest())
        assertEquals(2, adapter.modernRequests.size)
        assertNotSame(adapter.modernRequests[0], adapter.modernRequests[1])

        // Rapid direct replacement on the bridge increments sessionReplacementCount and abandons previous
        assertTrue(bridge.requestFocus(99L))
        assertEquals(1, bridge.sessionReplacementCount)
        assertEquals(3, adapter.modernRequests.size)
        assertTrue(adapter.abandonedModernRequests.any { it === adapter.modernRequests[1] })

        // Rapid abandon/re-request cycles remain clean and bounded
        repeat(6) {
            sound.pause()
            sound.resume()
            sound.playHurt()
        }
        assertTrue(sound.hasValidAudioFocusForTest())
        // Stale callbacks from earliest session are still rejected
        adapter.deliverFocusChange(0, AudioManager.AUDIOFOCUS_GAIN)
        assertTrue(sound.diagnosticsSnapshot().staleCallbackRejectedCount >= 1)

        sound.release()
        bridge.detachAndRelease()
    }

    // --- 6. Route reset, mixer safety, diagnostics & thread bounds ---

    @Test
    fun routeResetDuringPendingWriteAndDiagnosticsAndSingleMixerThread() {
        val threadsBefore = Thread.getAllStackTraces().keys.count { it.name == "ergenekon-audio" }
        val adapter = RecordingPlatformAdapter(useModernFocusApi = true, grantNextRequest = true)
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        val bridge = AndroidAudioSystemBridge(app, sound, focusPlatformAdapterOverride = adapter)
        sound.setAudioFocusControllerForTest(bridge)

        sound.playSlash()
        sound.playKill()
        val threadsAfter = Thread.getAllStackTraces().keys.count { it.name == "ergenekon-audio" }
        assertTrue(
            "Expected at most 1 new ergenekon-audio thread for this instance, delta=${threadsAfter - threadsBefore}",
            threadsAfter - threadsBefore <= 1,
        )

        // Route reset during pending partial write invalidates stale write completion
        val mixer = SoftwareAudioMixer(maxVoices = 8, chunkSamples = 8, maxZeroWriteRetries = 2)
        mixer.setOutputVolumeScale(Float.NaN)
        assertEquals(1f, mixer.outputVolumeScale, 0.001f)
        mixer.setOutputVolumeScale(2.5f)
        assertEquals(1f, mixer.outputVolumeScale, 0.001f)
        mixer.setOutputVolumeScale(-0.5f)
        assertEquals(0f, mixer.outputVolumeScale, 0.001f)
        mixer.setOutputVolumeScale(0.35f)
        assertTrue(mixer.enqueue(shortArrayOf(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000), 1f, SoundPriority.NORMAL))
        assertEquals(WriteStepResult.WROTE_PARTIAL, mixer.stepOnceForTest { _, _, _ -> 3 })
        assertEquals(350, mixer.peekSample(0).toInt())
        val staleGen = mixer.snapshotFlushGeneration()
        mixer.flushPendingAndVoices()
        assertEquals(WriteStepResult.STALE_FLUSH_IGNORED, mixer.commitWriteResult(staleGen, 5, 5))

        // Bounded zero-write retry & negative-write recovery
        assertTrue(mixer.enqueue(shortArrayOf(10, 20, 30, 40, 50, 60, 70, 80), 1f, SoundPriority.HIGH))
        assertEquals(WriteStepResult.RETRY_ZERO, mixer.stepOnceForTest { _, _, _ -> 0 })
        assertEquals(WriteStepResult.ZERO_RETRY_EXHAUSTED, mixer.stepOnceForTest { _, _, _ -> 0 })
        assertTrue(mixer.enqueue(shortArrayOf(10, 20, 30, 40, 50, 60, 70, 80), 1f, SoundPriority.CRITICAL))
        assertEquals(WriteStepResult.ERROR_DROPPED, mixer.stepOnceForTest { _, _, _ -> -12 })

        sound.onAudioRouteChanged(AudioRouteState.BLUETOOTH, requiresTrackReset = true)
        assertTrue(sound.isRouteResetPendingForTest())
        assertEquals(1, sound.diagnosticsSnapshot().routeResetCount)
        assertTrue(sound.diagnosticsSnapshot().activeTrackCount <= 1)
        assertFalse(sound.isMusicEnabled)

        val vm = GameViewModel(app)
        val report = vm.getRuntimeDiagnosticsSnapshot().toCompactReport()
        assertTrue(report.contains("gen="))
        assertTrue(report.contains("rx="))
        assertTrue(report.contains("rej="))
        assertTrue(report.contains("repl="))
        assertTrue(report.contains("obs="))
        vm.returnToMenu()

        sound.release()
        bridge.detachAndRelease()
        val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500L)
        while (sound.diagnosticsSnapshot().mixerThreadAlive && System.nanoTime() < deadlineNs) {
            Thread.sleep(10L)
        }
        assertFalse(sound.diagnosticsSnapshot().mixerThreadAlive)
    }
}
