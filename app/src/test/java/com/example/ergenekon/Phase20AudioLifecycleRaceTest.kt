package com.example.ergenekon

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.audio.AudioFocusController
import com.example.ergenekon.audio.AudioFocusState
import com.example.ergenekon.audio.AudioRouteState
import com.example.ergenekon.audio.SoftwareAudioMixer
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.audio.SoundPriority
import com.example.ergenekon.audio.WriteStepResult
import com.example.ergenekon.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase20AudioLifecycleRaceTest {

    private class RaceFocusController(
        var grantNextRequest: Boolean = true,
        private val onRequest: ((generation: Long) -> Unit)? = null,
    ) : AudioFocusController {
        val requestCount = AtomicInteger(0)
        val abandonCount = AtomicInteger(0)
        val lastRequestedGeneration = java.util.concurrent.atomic.AtomicLong(0L)
        @Volatile
        private var registered = false

        override val isRegistered: Boolean
            get() = registered

        override fun requestFocus(): Boolean = requestFocus(lastRequestedGeneration.get().coerceAtLeast(1L))

        override fun requestFocus(generation: Long): Boolean {
            requestCount.incrementAndGet()
            lastRequestedGeneration.set(generation)
            onRequest?.invoke(generation)
            registered = grantNextRequest
            return grantNextRequest
        }

        override fun abandonFocus() {
            abandonCount.incrementAndGet()
            registered = false
        }
    }

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun delayedAudioFocusGainAfterPauseIsRejectedAndResumeRequiresFreshFocus() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        val focus = RaceFocusController(grantNextRequest = true)
        sound.setAudioFocusControllerForTest(focus)

        sound.playButton()
        val firstGen = sound.activeFocusGenerationForTest()
        assertTrue(firstGen > 0L)
        assertTrue(sound.hasValidAudioFocusForTest())
        assertEquals(1, focus.requestCount.get())

        // Pause abandons focus and invalidates firstGen
        sound.pause()
        assertEquals(1, focus.abandonCount.get())
        assertFalse(sound.hasValidAudioFocusForTest())
        assertEquals(0L, sound.activeFocusGenerationForTest())

        // Delayed AUDIOFOCUS_GAIN for obsolete generation while paused MUST be rejected
        sound.onAudioFocusRegained(callbackGeneration = firstGen)
        assertFalse(sound.hasValidAudioFocusForTest())
        assertEquals(1, sound.diagnosticsSnapshot().staleCallbackRejectedCount)

        // Resume must NOT restore stale focus either
        sound.resume()
        assertFalse(sound.hasValidAudioFocusForTest())

        // Delayed AUDIOFOCUS_GAIN arriving even after resume (before fresh request) MUST be rejected
        sound.onAudioFocusRegained(callbackGeneration = firstGen)
        assertFalse(sound.hasValidAudioFocusForTest())
        assertEquals(2, sound.diagnosticsSnapshot().staleCallbackRejectedCount)

        // Next fresh SFX triggers a brand-new focus request with a higher generation
        sound.playHurt()
        val secondGen = sound.activeFocusGenerationForTest()
        assertTrue(secondGen > firstGen)
        assertEquals(2, focus.requestCount.get())
        assertTrue(sound.hasValidAudioFocusForTest())

        // Obsolete firstGen callback arriving now MUST still be ignored without harming secondGen
        sound.onAudioFocusLost(permanent = true, canDuck = false, callbackGeneration = firstGen)
        assertTrue(sound.hasValidAudioFocusForTest())
        assertEquals(secondGen, sound.activeFocusGenerationForTest())
        assertEquals(3, sound.diagnosticsSnapshot().staleCallbackRejectedCount)
        assertFalse(sound.isMusicEnabled)

        sound.release()
    }

    @Test
    fun delayedCallbacksAfterReleaseAreRejected() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val focus = RaceFocusController(grantNextRequest = true)
        sound.setAudioFocusControllerForTest(focus)

        sound.playLevelUp()
        val gen = sound.activeFocusGenerationForTest()
        assertTrue(gen > 0L)

        sound.release()
        assertFalse(sound.hasValidAudioFocusForTest())

        sound.onAudioFocusRegained(callbackGeneration = gen)
        sound.onAudioFocusLost(permanent = false, canDuck = true, callbackGeneration = gen)
        sound.onAudioFocusLost(permanent = true, canDuck = false, callbackGeneration = gen)

        val diag = sound.diagnosticsSnapshot()
        assertEquals(3, diag.staleCallbackRejectedCount)
        assertEquals(AudioFocusState.NONE, diag.audioFocusState)
        assertFalse(diag.focusSessionActive)
        assertFalse(diag.isDucked)
        assertEquals(0, diag.activeTrackCount)
    }

    @Test
    fun overlappingConcurrentFocusRequestsAreSuppressedNonBlockingly() {
        val enteredRequest = CountDownLatch(1)
        val allowFinish = CountDownLatch(1)
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val focus = RaceFocusController(grantNextRequest = true) {
            enteredRequest.countDown()
            allowFinish.await(2, TimeUnit.SECONDS)
        }
        sound.setAudioFocusControllerForTest(focus)

        val executor = Executors.newFixedThreadPool(2)
        try {
            val first = executor.submit { sound.playHurt() }
            assertTrue(enteredRequest.await(2, TimeUnit.SECONDS))

            // Second call while first request is in flight must return quickly without requesting focus again
            val startNs = System.nanoTime()
            sound.playLevelUp()
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            assertTrue("Overlapping focus request should not block", elapsedMs < 500L)
            assertEquals(1, focus.requestCount.get())

            allowFinish.countDown()
            first.get(2, TimeUnit.SECONDS)
        } finally {
            allowFinish.countDown()
            executor.shutdownNow()
        }

        assertEquals(1, sound.diagnosticsSnapshot().focusRequestCount)
        assertTrue(sound.hasValidAudioFocusForTest())
        sound.release()
    }

    @Test
    fun pauseDuringInFlightFocusRequestAbandonsLateGrant() {
        val enteredRequest = CountDownLatch(1)
        val allowFinish = CountDownLatch(1)
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val focus = RaceFocusController(grantNextRequest = true) {
            enteredRequest.countDown()
            allowFinish.await(2, TimeUnit.SECONDS)
        }
        sound.setAudioFocusControllerForTest(focus)

        val executor = Executors.newSingleThreadExecutor()
        try {
            val future = executor.submit { sound.playBossHorn() }
            assertTrue(enteredRequest.await(2, TimeUnit.SECONDS))

            // Pause while requestFocus() is executing
            sound.pause()
            allowFinish.countDown()
            future.get(2, TimeUnit.SECONDS)
        } finally {
            allowFinish.countDown()
            executor.shutdownNow()
        }

        assertFalse(sound.hasValidAudioFocusForTest())
        assertTrue(focus.abandonCount.get() >= 2)
        assertEquals(1, sound.diagnosticsSnapshot().staleCallbackRejectedCount)
        sound.release()
    }

    @Test
    fun focusDenialBlocksPlaybackIncrementsCounterAndAllowsLaterRetry() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val focus = RaceFocusController(grantNextRequest = false)
        sound.setAudioFocusControllerForTest(focus)

        sound.playHurt()
        val deniedDiag = sound.diagnosticsSnapshot()
        assertFalse(sound.hasValidAudioFocusForTest())
        assertEquals(1, deniedDiag.focusRequestCount)
        assertEquals(1, deniedDiag.focusDenialCount)
        assertEquals(AudioFocusState.LOST_TRANSIENT, deniedDiag.audioFocusState)
        assertEquals(0, deniedDiag.activeVoiceCount)

        // Subsequent retry succeeds once platform grants focus again
        focus.grantNextRequest = true
        sound.playLevelUp()
        val grantedDiag = sound.diagnosticsSnapshot()
        assertTrue(sound.hasValidAudioFocusForTest())
        assertEquals(2, grantedDiag.focusRequestCount)
        assertEquals(1, grantedDiag.focusDenialCount)
        assertEquals(AudioFocusState.GRANTED, grantedDiag.audioFocusState)
        sound.release()
    }

    @Test
    fun softDuckScalesVolumeWithoutFlushingAndGainRestoresWithoutResurrectingFlushedAudio() {
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = false)
        val focus = RaceFocusController(grantNextRequest = true)
        sound.setAudioFocusControllerForTest(focus)

        sound.playStageClear()
        val gen = sound.activeFocusGenerationForTest()
        assertEquals(1f, sound.currentOutputVolumeScaleForTest(), 0.001f)

        // Soft duck reduces mixer output volume to 0.35f without blocking playback
        sound.onAudioFocusLost(permanent = false, canDuck = true, callbackGeneration = gen)
        val duckDiag = sound.diagnosticsSnapshot()
        assertTrue(duckDiag.isDucked)
        assertFalse(sound.hasFocusLossBlockForTest())
        assertEquals(AudioFocusState.LOST_TRANSIENT_CAN_DUCK, duckDiag.audioFocusState)
        assertEquals(0.35f, sound.currentOutputVolumeScaleForTest(), 0.001f)

        // Verify SoftwareAudioMixer actually applies outputVolumeScale without allocations
        val mixer = SoftwareAudioMixer(maxVoices = 4, chunkSamples = 4)
        mixer.setOutputVolumeScale(0.35f)
        assertTrue(mixer.enqueue(shortArrayOf(1000, 1000, 1000, 1000), volume = 1f, priority = SoundPriority.NORMAL))
        assertTrue(mixer.mixNextChunkIfNeeded())
        assertEquals(350, mixer.peekSample(0).toInt())

        // Focus regain restores full volume scale
        sound.onAudioFocusRegained(callbackGeneration = gen)
        assertFalse(sound.diagnosticsSnapshot().isDucked)
        assertEquals(1f, sound.currentOutputVolumeScaleForTest(), 0.001f)
        assertEquals(AudioFocusState.GRANTED, sound.diagnosticsSnapshot().audioFocusState)

        // Full transient loss flushes queued cues; regain MUST NOT resurrect them
        sound.playBossDefeat()
        sound.onAudioFocusLost(permanent = false, canDuck = false, callbackGeneration = gen)
        assertTrue(sound.hasFocusLossBlockForTest())
        assertEquals(0, sound.diagnosticsSnapshot().activeVoiceCount)
        sound.onAudioFocusRegained(callbackGeneration = gen)
        assertFalse(sound.hasFocusLossBlockForTest())
        assertEquals(0, sound.diagnosticsSnapshot().activeVoiceCount)

        sound.release()
    }

    @Test
    fun routeResetGenerationAndDiagnosticsCountersAndSingleMixerThread() {
        val threadsBefore = Thread.getAllStackTraces().keys.count { it.name == "ergenekon-audio" }
        val sound = SoundEngine(initialEnabled = true, initialMusicEnabled = true)
        val focus = RaceFocusController(grantNextRequest = true)
        sound.setAudioFocusControllerForTest(focus)

        sound.playSlash()
        sound.playKill()
        sound.playButton()
        sound.pause()
        sound.resume()
        sound.playHurt()

        // Only a single ergenekon-audio daemon thread may be created for this SoundEngine instance
        val threadsAfter = Thread.getAllStackTraces().keys.count { it.name == "ergenekon-audio" }
        assertTrue(
            "Expected at most 1 new ergenekon-audio thread for this instance, delta=${threadsAfter - threadsBefore}",
            threadsAfter - threadsBefore <= 1,
        )

        // Route reset increments routeResetCount and marks pending reset safely
        repeat(3) {
            sound.onAudioRouteChanged(AudioRouteState.BLUETOOTH, requiresTrackReset = true)
            sound.onAudioRouteChanged(AudioRouteState.WIRED_HEADSET, requiresTrackReset = true)
        }
        // Metadata-only route change must NOT increment reset count
        sound.onAudioRouteChanged(AudioRouteState.SPEAKER, requiresTrackReset = false)

        val diag = sound.diagnosticsSnapshot()
        assertEquals(6, diag.routeResetCount)
        assertEquals(AudioRouteState.SPEAKER, diag.audioRoute)
        assertTrue(diag.activeTrackCount <= 1)
        assertFalse(sound.isMusicEnabled)

        // Partial write invalidated by flush returns STALE_FLUSH_IGNORED
        val mixer = SoftwareAudioMixer(maxVoices = 8, chunkSamples = 8)
        assertTrue(mixer.enqueue(shortArrayOf(10, 20, 30, 40, 50, 60, 70, 80), 1f, SoundPriority.NORMAL))
        assertEquals(WriteStepResult.WROTE_PARTIAL, mixer.stepOnceForTest { _, _, _ -> 3 })
        val staleGen = mixer.snapshotFlushGeneration()
        mixer.flushPendingAndVoices()
        assertEquals(WriteStepResult.STALE_FLUSH_IGNORED, mixer.commitWriteResult(staleGen, 5, 5))

        // Verify compact diagnostics report includes all Phase 20 fields
        val vm = GameViewModel(app)
        val report = vm.getRuntimeDiagnosticsSnapshot().toCompactReport()
        assertTrue(report.contains("thr="))
        assertTrue(report.contains("resets="))
        assertTrue(report.contains("duck="))
        assertTrue(report.contains("sess="))
        assertTrue(report.contains("req="))
        assertTrue(report.contains("deny="))
        assertTrue(report.contains("stale="))
        assertTrue(report.contains("fail="))
        assertTrue(report.contains("lastErr="))
        vm.returnToMenu()

        sound.release()
        val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500L)
        while (sound.diagnosticsSnapshot().mixerThreadAlive && System.nanoTime() < deadlineNs) {
            Thread.sleep(10L)
        }
        assertFalse(sound.diagnosticsSnapshot().mixerThreadAlive)
    }
}
