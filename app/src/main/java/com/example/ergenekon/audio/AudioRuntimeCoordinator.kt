package com.example.ergenekon.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Current Android audio focus state observed by [SoundEngine].
 */
enum class AudioFocusState {
    NONE,
    GRANTED,
    LOST_TRANSIENT,
    LOST_TRANSIENT_CAN_DUCK,
    LOST_PERMANENT,
}

/**
 * Coarse active audio output route reported by Android AudioManager.
 */
enum class AudioRouteState {
    UNKNOWN,
    SPEAKER,
    WIRED_HEADSET,
    BLUETOOTH,
    OTHER,
}

/**
 * Snapshot of [SoundEngine] runtime health and mixer telemetry.
 * Constructed only on demand (never per frame). Contains only primitive
 * runtime counters — no device identifiers or user information.
 */
@Immutable
data class AudioDiagnosticsSnapshot(
    val audioTrackInitialized: Boolean,
    val audioTrackStateCode: Int,
    val activeTrackCount: Int,
    val audioRoute: AudioRouteState,
    val audioFocusState: AudioFocusState,
    val focusSessionActive: Boolean,
    val isDucked: Boolean,
    val focusRequestCount: Int,
    val focusDenialCount: Int,
    val staleCallbackRejectedCount: Int,
    val currentActiveFocusGeneration: Long,
    val lastCallbackGenerationReceived: Long,
    val lastCallbackGenerationRejected: Long,
    val sessionReplacementCount: Int,
    val obsoleteSessionCallbackCount: Int,
    val routeResetCount: Int,
    val trackCreationFailureCount: Int,
    val lastAudioErrorCode: Int,
    val mixerThreadAlive: Boolean,
    val writeErrorCount: Int,
    val partialWriteCount: Int,
    val zeroWriteRetryCount: Int,
    val trackRecreationCount: Int,
    val droppedSoundCount: Int,
    val activeVoiceCount: Int,
    val maxVoiceCapacity: Int,
    val focusListenerRegistered: Boolean,
    val routeReceiverRegistered: Boolean,
    val deviceCallbackRegistered: Boolean,
)

/**
 * Deterministic seam for audio focus management so JVM tests can exercise
 * delayed callbacks, overlapping requests, denials, and abandonment races
 * without real Android hardware.
 */
interface AudioFocusController {
    val isRegistered: Boolean
    val sessionReplacementCount: Int
        get() = 0
    fun requestFocus(): Boolean
    fun requestFocus(generation: Long): Boolean = requestFocus()
    fun abandonFocus()
}

/**
 * Platform adapter encapsulating Android's modern (API 26+ [AudioFocusRequest])
 * and legacy (API 24-25 [AudioManager.OnAudioFocusChangeListener]) focus APIs.
 * Allows deterministic JVM tests to retain and fire individual per-session
 * requests/listeners after abandonment, replacement, or release.
 */
internal interface FocusPlatformAdapter {
    val useModernFocusApi: Boolean
    fun requestModern(request: AudioFocusRequest, listener: AudioManager.OnAudioFocusChangeListener): Boolean
    fun abandonModern(request: AudioFocusRequest)
    fun requestLegacy(listener: AudioManager.OnAudioFocusChangeListener): Boolean
    fun abandonLegacy(listener: AudioManager.OnAudioFocusChangeListener)
}

private class AndroidFocusPlatformAdapter(
    private val audioManager: AudioManager,
) : FocusPlatformAdapter {
    override val useModernFocusApi: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

    override fun requestModern(request: AudioFocusRequest, listener: AudioManager.OnAudioFocusChangeListener): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    override fun abandonModern(request: AudioFocusRequest) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        audioManager.abandonAudioFocusRequest(request)
    }

    override fun requestLegacy(listener: AudioManager.OnAudioFocusChangeListener): Boolean {
        @Suppress("DEPRECATION")
        return audioManager.requestAudioFocus(
            listener,
            AudioManager.STREAM_MUSIC,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
        ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    override fun abandonLegacy(listener: AudioManager.OnAudioFocusChangeListener) {
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(listener)
    }
}

/**
 * Immutable-identity handle for a single audio focus request/session.
 * Never shared or reused across focus generations.
 */
internal class FocusSession(
    val generation: Long,
    val useModernApi: Boolean,
) {
    @Volatile var listener: AudioManager.OnAudioFocusChangeListener? = null
    @Volatile var modernRequest: AudioFocusRequest? = null
    val abandoned = AtomicBoolean(false)
    val granted = AtomicBoolean(false)
    val abandonedAfterGrant = AtomicBoolean(false)
}

/**
 * Callback target for audio focus interruptions and output route changes.
 * Optional [callbackGeneration] lets [SoundEngine] reject delayed callbacks
 * belonging to obsolete/abandoned focus requests.
 */
interface AudioInterruptSink {
    fun onAudioFocusLost(permanent: Boolean, canDuck: Boolean, callbackGeneration: Long = -1L)
    fun onAudioFocusRegained(callbackGeneration: Long = -1L)
    fun onAudioRouteChanged(newRoute: AudioRouteState, requiresTrackReset: Boolean)
}

/**
 * Android platform bridge handling:
 * - Per-session audio focus callback identity (never reading a shared mutable generation):
 *   - API 26+: creates a dedicated [AudioFocusRequest] (`USAGE_GAME` +
 *     `CONTENT_TYPE_SONIFICATION`, `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`,
 *     `setWillPauseWhenDucked(false)`) and dedicated listener closure per session.
 *     Abandons the exact [AudioFocusRequest] created for that session.
 *   - API 24-25: creates a dedicated [AudioManager.OnAudioFocusChangeListener]
 *     closure per session capturing the immutable session generation token.
 *     Abandons the exact listener created for that session.
 *   - Platform limitation note: Android's `abandonAudioFocus*` APIs are asynchronous
 *     with respect to callbacks already enqueued on a Looper/Handler; rare OEM/HAL
 *     stacks may still deliver a late event after abandonment returns. Immutable
 *     per-session generation tokens + [SoundEngine] validation provide authoritative
 *     rejection when late callbacks arrive.
 * - `ACTION_AUDIO_BECOMING_NOISY` (wired/Bluetooth headset disconnect)
 * - `AudioDeviceCallback` output route monitoring & safe recovery
 *
 * Strictly prevents duplicate listener/receiver registration and releases all
 * system hooks idempotently on shutdown without retaining old session objects.
 */
internal class AndroidAudioSystemBridge(
    context: Context,
    private val sink: AudioInterruptSink,
    private val focusPlatformAdapterOverride: FocusPlatformAdapter? = null,
) : AudioFocusController {

    private val appContext = context.applicationContext
    private val audioManager: AudioManager? =
        runCatching { appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    private val platformAdapter: FocusPlatformAdapter? =
        focusPlatformAdapterOverride ?: audioManager?.let { AndroidFocusPlatformAdapter(it) }

    private val sessionLock = Any()
    private var activeSession: FocusSession? = null
    private var nextFallbackGeneration = 0L

    private val focusGranted = AtomicBoolean(false)
    private val focusRegistered = AtomicBoolean(false)
    private val noisyReceiverRegistered = AtomicBoolean(false)
    private val deviceCallbackRegistered = AtomicBoolean(false)
    private val released = AtomicBoolean(false)
    private val sessionReplacements = AtomicInteger(0)

    private var lastReportedRoute: AudioRouteState = AudioRouteState.UNKNOWN

    override val isRegistered: Boolean
        get() = focusRegistered.get()

    override val sessionReplacementCount: Int
        get() = sessionReplacements.get()

    val isNoisyReceiverRegistered: Boolean
        get() = noisyReceiverRegistered.get()

    val isDeviceCallbackRegistered: Boolean
        get() = deviceCallbackRegistered.get()

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (released.get()) return
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                val route = queryCurrentRoute()
                lastReportedRoute = route
                sink.onAudioRouteChanged(route, requiresTrackReset = true)
            }
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            if (released.get()) return
            val next = queryCurrentRoute()
            val changed = next != lastReportedRoute
            lastReportedRoute = next
            if (changed) {
                sink.onAudioRouteChanged(next, requiresTrackReset = true)
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            if (released.get()) return
            val next = queryCurrentRoute()
            lastReportedRoute = next
            val removedOutput = removedDevices?.any { it.isSink } == true
            if (removedOutput) {
                sink.onAudioRouteChanged(next, requiresTrackReset = true)
            }
        }
    }

    fun attachReceivers() {
        if (released.get()) return
        if (noisyReceiverRegistered.compareAndSet(false, true)) {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            val ok = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.registerReceiver(becomingNoisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    appContext.registerReceiver(becomingNoisyReceiver, filter)
                }
            }.isSuccess
            if (!ok) {
                noisyReceiverRegistered.set(false)
            }
        }
        val am = audioManager ?: return
        if (deviceCallbackRegistered.compareAndSet(false, true)) {
            val ok = runCatching {
                am.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
            }.isSuccess
            if (!ok) {
                deviceCallbackRegistered.set(false)
            } else {
                lastReportedRoute = queryCurrentRoute()
            }
        }
    }

    override fun requestFocus(): Boolean {
        val gen = synchronized(sessionLock) { ++nextFallbackGeneration }
        return requestFocus(gen)
    }

    override fun requestFocus(generation: Long): Boolean {
        if (released.get() || generation <= 0L) return false

        val adapter = platformAdapter
        val alreadyActiveForGen = synchronized(sessionLock) {
            val current = activeSession
            if (current != null &&
                !current.abandoned.get() &&
                current.generation == generation &&
                current.granted.get()
            ) {
                true
            } else {
                if (generation > nextFallbackGeneration) {
                    nextFallbackGeneration = generation
                }
                false
            }
        }
        if (alreadyActiveForGen) return true

        val useModern = adapter?.useModernFocusApi == true
        val newSession = createSession(generation, useModern)

        var previousSession: FocusSession? = null
        val canProceed = synchronized(sessionLock) {
            if (released.get()) return@synchronized false
            previousSession = activeSession
            if (previousSession != null) {
                previousSession.abandoned.set(true)
                previousSession.granted.set(false)
                sessionReplacements.incrementAndGet()
            }
            activeSession = newSession
            focusGranted.set(false)
            focusRegistered.set(adapter != null)
            true
        }
        if (!canProceed) {
            newSession.abandoned.set(true)
            return false
        }

        // Always abandon any replaced session using its own isolated request/listener outside sessionLock.
        val replaced = previousSession
        if (replaced != null && adapter != null) {
            abandonSessionOnPlatform(adapter, replaced, force = false)
        }

        if (adapter == null) {
            // Fail-open when Android AudioManager service is unavailable.
            val accepted = synchronized(sessionLock) {
                if (!released.get() && activeSession === newSession && !newSession.abandoned.get()) {
                    newSession.granted.set(true)
                    focusGranted.set(true)
                    true
                } else {
                    false
                }
            }
            return accepted
        }

        val granted = runCatching {
            val listener = newSession.listener ?: return@runCatching false
            if (newSession.useModernApi) {
                val req = newSession.modernRequest ?: return@runCatching false
                adapter.requestModern(req, listener)
            } else {
                adapter.requestLegacy(listener)
            }
        }.getOrDefault(false)

        var shouldAbandonOnPlatform = false
        val accepted = synchronized(sessionLock) {
            val stillCurrent = !released.get() &&
                !newSession.abandoned.get() &&
                activeSession === newSession
            if (stillCurrent && granted) {
                newSession.granted.set(true)
                focusGranted.set(true)
                focusRegistered.set(true)
                true
            } else {
                newSession.abandoned.set(true)
                newSession.granted.set(false)
                if (activeSession === newSession) {
                    activeSession = null
                    focusGranted.set(false)
                    focusRegistered.set(false)
                }
                if (granted) {
                    shouldAbandonOnPlatform = true
                }
                false
            }
        }

        if (shouldAbandonOnPlatform) {
            abandonSessionOnPlatform(adapter, newSession, force = true)
        }
        return accepted
    }

    override fun abandonFocus() {
        val sessionToAbandon: FocusSession?
        synchronized(sessionLock) {
            sessionToAbandon = activeSession
            activeSession = null
            sessionToAbandon?.abandoned?.set(true)
            sessionToAbandon?.granted?.set(false)
            focusGranted.set(false)
            focusRegistered.set(false)
        }
        val adapter = platformAdapter ?: return
        if (sessionToAbandon != null) {
            abandonSessionOnPlatform(adapter, sessionToAbandon, force = false)
        }
    }

    private fun createSession(generation: Long, useModern: Boolean): FocusSession {
        val session = FocusSession(generation = generation, useModernApi = useModern)
        // Immutable token captured exclusively by this session's listener closure.
        val sessionGeneration = generation
        val listener = AudioManager.OnAudioFocusChangeListener { focusChange ->
            val isCurrentSession = synchronized(sessionLock) {
                !released.get() &&
                    activeSession === session &&
                    !session.abandoned.get()
            }
            when (focusChange) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    if (isCurrentSession) {
                        session.granted.set(true)
                        focusGranted.set(true)
                    }
                    // Always preserve original sessionGeneration so obsolete/post-release
                    // callbacks are deterministically rejected by SoundEngine.
                    sink.onAudioFocusRegained(callbackGeneration = sessionGeneration)
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    if (isCurrentSession) {
                        session.granted.set(false)
                        focusGranted.set(false)
                    }
                    sink.onAudioFocusLost(
                        permanent = true,
                        canDuck = false,
                        callbackGeneration = sessionGeneration,
                    )
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    if (isCurrentSession) {
                        session.granted.set(false)
                        focusGranted.set(false)
                    }
                    sink.onAudioFocusLost(
                        permanent = false,
                        canDuck = false,
                        callbackGeneration = sessionGeneration,
                    )
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    // Soft-duck policy: do not revoke session focus registration on CAN_DUCK.
                    sink.onAudioFocusLost(
                        permanent = false,
                        canDuck = true,
                        callbackGeneration = sessionGeneration,
                    )
                }
            }
        }
        session.listener = listener
        if (useModern && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            session.modernRequest = AudioFocusRequest.Builder(
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(listener)
                .build()
        }
        return session
    }

    private fun abandonSessionOnPlatform(
        adapter: FocusPlatformAdapter,
        session: FocusSession,
        force: Boolean,
    ) {
        if (!force && !session.abandonedAfterGrant.compareAndSet(false, true)) return
        if (force) {
            session.abandonedAfterGrant.set(true)
        }
        runCatching {
            if (session.useModernApi) {
                session.modernRequest?.let { adapter.abandonModern(it) }
            } else {
                session.listener?.let { adapter.abandonLegacy(it) }
            }
        }
    }

    fun queryCurrentRoute(): AudioRouteState {
        val am = audioManager ?: return AudioRouteState.UNKNOWN
        return runCatching {
            val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            var foundSpeaker = false
            var foundOther = false
            for (d in devices) {
                when (d.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    AudioDeviceInfo.TYPE_BLE_HEADSET,
                    AudioDeviceInfo.TYPE_BLE_SPEAKER,
                    -> return@runCatching AudioRouteState.BLUETOOTH
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    -> return@runCatching AudioRouteState.WIRED_HEADSET
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
                    -> foundSpeaker = true
                    else -> foundOther = true
                }
            }
            when {
                foundSpeaker -> AudioRouteState.SPEAKER
                foundOther -> AudioRouteState.OTHER
                else -> AudioRouteState.UNKNOWN
            }
        }.getOrDefault(AudioRouteState.UNKNOWN)
    }

    fun detachAndRelease() {
        if (!released.compareAndSet(false, true)) return
        abandonFocus()
        if (noisyReceiverRegistered.compareAndSet(true, false)) {
            runCatching { appContext.unregisterReceiver(becomingNoisyReceiver) }
        }
        if (deviceCallbackRegistered.compareAndSet(true, false)) {
            runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
        }
    }
}
