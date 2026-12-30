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
import java.util.concurrent.atomic.AtomicLong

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
 * Constructed only on demand (never per frame).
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
    fun requestFocus(): Boolean
    fun requestFocus(generation: Long): Boolean = requestFocus()
    fun abandonFocus()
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
 * - Audio focus with explicit generation tracking:
 *   - API 26+: [AudioFocusRequest] (`USAGE_GAME` + `CONTENT_TYPE_SONIFICATION`,
 *     `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, `setWillPauseWhenDucked(false)`).
 *     The OS automatically ducks when appropriate without interrupting SFX.
 *   - API 24-25: legacy `AudioManager.requestAudioFocus(..., STREAM_MUSIC,
 *     AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)`. Any delivered
 *     `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK` callback applies soft volume ducking
 *     consistently rather than flushing/muting gameplay SFX.
 * - `ACTION_AUDIO_BECOMING_NOISY` (wired/Bluetooth headset disconnect)
 * - `AudioDeviceCallback` output route monitoring & safe recovery
 *
 * Strictly prevents duplicate listener/receiver registration and releases all
 * system hooks idempotently on shutdown.
 */
internal class AndroidAudioSystemBridge(
    context: Context,
    private val sink: AudioInterruptSink,
) : AudioFocusController {

    private val appContext = context.applicationContext
    private val audioManager: AudioManager? =
        runCatching { appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()

    private val focusGranted = AtomicBoolean(false)
    private val focusRegistered = AtomicBoolean(false)
    private val noisyReceiverRegistered = AtomicBoolean(false)
    private val deviceCallbackRegistered = AtomicBoolean(false)
    private val released = AtomicBoolean(false)
    private val registeredFocusGeneration = AtomicLong(0L)

    private var focusRequest: AudioFocusRequest? = null
    private var lastReportedRoute: AudioRouteState = AudioRouteState.UNKNOWN

    override val isRegistered: Boolean
        get() = focusRegistered.get()

    val isNoisyReceiverRegistered: Boolean
        get() = noisyReceiverRegistered.get()

    val isDeviceCallbackRegistered: Boolean
        get() = deviceCallbackRegistered.get()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (released.get()) return@OnAudioFocusChangeListener
        val gen = registeredFocusGeneration.get()
        if (gen <= 0L) return@OnAudioFocusChangeListener
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                focusGranted.set(true)
                sink.onAudioFocusRegained(callbackGeneration = gen)
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                focusGranted.set(false)
                sink.onAudioFocusLost(permanent = true, canDuck = false, callbackGeneration = gen)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                focusGranted.set(false)
                sink.onAudioFocusLost(permanent = false, canDuck = false, callbackGeneration = gen)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Soft-duck policy: keep focus registration active so GAIN restores 100% volume.
                sink.onAudioFocusLost(permanent = false, canDuck = true, callbackGeneration = gen)
            }
        }
    }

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

    override fun requestFocus(): Boolean = requestFocus(registeredFocusGeneration.incrementAndGet())

    override fun requestFocus(generation: Long): Boolean {
        if (released.get() || generation <= 0L) return false
        if (focusGranted.get() && registeredFocusGeneration.get() == generation) return true
        val am = audioManager ?: run {
            registeredFocusGeneration.set(generation)
            focusGranted.set(true)
            return true // fail-open if platform service unavailable
        }

        registeredFocusGeneration.set(generation)
        val granted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = focusRequest ?: AudioFocusRequest.Builder(
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(focusListener)
                    .build()
                    .also { focusRequest = it }
                focusRegistered.set(true)
                am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                focusRegistered.set(true)
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        }.getOrDefault(false)

        if (registeredFocusGeneration.get() == generation && !released.get()) {
            focusGranted.set(granted)
            if (!granted) {
                registeredFocusGeneration.set(0L)
            }
        } else {
            // Focus was abandoned or superseded while requestAudioFocus was executing.
            focusGranted.set(false)
            if (granted) {
                abandonPlatformFocus(am)
            }
            return false
        }
        return granted
    }

    override fun abandonFocus() {
        registeredFocusGeneration.set(0L)
        focusGranted.set(false)
        if (!focusRegistered.compareAndSet(true, false)) return
        val am = audioManager ?: return
        abandonPlatformFocus(am)
    }

    private fun abandonPlatformFocus(am: AudioManager) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusListener)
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
