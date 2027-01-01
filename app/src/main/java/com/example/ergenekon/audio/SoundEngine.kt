package com.example.ergenekon.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Decoupled sound interface so GameEngine can run deterministically in headless unit tests.
 */
interface SoundPlayer {
    var isEnabled: Boolean
    var isMusicEnabled: Boolean
        get() = true
        set(_) {}
    fun playSlash()
    fun playHit()
    fun playCritHit() {}
    fun playKill()
    fun playXp()
    fun playHurt()
    fun playLevelUp()
    fun playButton()
    fun playArrowLaunch() {}
    fun playArrowImpact() {}
    fun playLightning() {}
    fun playSpectralChain() {}
    fun playAxeImpact() {}
    fun playChestOpen() {}
    fun playEvolution() {}
    fun playComboMilestone(tier: Int) {}
    fun playBossHorn() {}
    fun playBossEntranceCue(profileOrdinal: Int) { playBossHorn() }
    fun playBossShieldBreak() { playBossChargeImpact() }
    fun playBossChargeWarn() {}
    fun playBossChargeImpact() {}
    fun playBossShockwave() {}
    fun playBossPounce() {}
    fun playBossPhaseShift() {}
    fun playBossDefeat() {}
    fun playStageClear() {}
    fun playShieldStrike() {}
    fun playEagleShot() {}
    fun playSpiritCircle() {}
    fun playBloodRush() {}
    fun playWarriorHeavyHit() {}
    fun playShamanShield() {}
    fun playBerserkerRage() {}
    fun playBerserkerStrike() {}
    fun setMusicContext(inBattle: Boolean) {}
    fun pause()
    fun resume()
    fun release()
}

/**
 * Centralized synthesized SFX engine for ERGENEKON – SON ALP.
 *
 * Uses a single shared MODE_STREAM AudioTrack with an 8-voice zero-allocation
 * software mixer instead of allocating dozens of per-SFX MODE_STATIC tracks.
 * This prevents Android AudioFlinger track exhaustion (status -12 / Error -20)
 * while allowing overlapping retro SFX to mix cleanly with zero click cutoffs.
 * Looping synthesized background music remains permanently disabled.
 */
class SoundEngine(
    initialEnabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") initialMusicEnabled: Boolean = false,
    context: Context? = null,
) : SoundPlayer, AudioInterruptSink {

    @Volatile
    override var isEnabled: Boolean = initialEnabled

    override var isMusicEnabled: Boolean
        get() = false
        set(_) {}

    @Volatile
    private var inBattleMusic: Boolean = false

    private val isReleased = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)
    private val isFocusLost = AtomicBoolean(false)
    private val hasAudioFocus = AtomicBoolean(false)
    private val focusSessionActive = AtomicBoolean(false)
    private val focusRequestInFlight = AtomicBoolean(false)
    private val isDucked = AtomicBoolean(false)
    private val focusGeneration = AtomicLong(0L)
    private val activeFocusGeneration = AtomicLong(0L)
    private val trackGeneration = AtomicLong(0L)
    private val pendingRouteReset = AtomicBoolean(false)
    private val activeTrackCount = AtomicInteger(0)
    private val trackRecreationCount = AtomicInteger(0)
    private val trackCreationFailureCount = AtomicInteger(0)
    private val routeResetCount = AtomicInteger(0)
    private val focusRequestCount = AtomicInteger(0)
    private val focusDenialCount = AtomicInteger(0)
    private val staleCallbackRejectedCount = AtomicInteger(0)
    private val obsoleteSessionCallbackCount = AtomicInteger(0)
    private val lastCallbackGenerationReceived = AtomicLong(0L)
    private val lastCallbackGenerationRejected = AtomicLong(0L)
    private val lastAudioErrorCode = AtomicInteger(0)
    private val currentTrackStateCode = AtomicInteger(AudioTrack.STATE_UNINITIALIZED)
    private val trackInitialized = AtomicBoolean(false)
    @Volatile private var currentRoute: AudioRouteState = AudioRouteState.UNKNOWN
    @Volatile private var currentFocusState: AudioFocusState = AudioFocusState.NONE
    private val sampleRate = 22050

    private val focusLock = Any()

    private val androidBridge: AndroidAudioSystemBridge? = context?.let { ctx ->
        AndroidAudioSystemBridge(ctx, this).also { bridge ->
            bridge.attachReceivers()
            currentRoute = bridge.queryCurrentRoute()
        }
    }
    @Volatile
    private var focusController: AudioFocusController? = androidBridge

    // Single shared software mixer state (guarded by mixLock)
    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private val mixLock = Object()
    private val mixer = SoftwareAudioMixer(
        maxVoices = MAX_ACTIVE_VOICES,
        chunkSamples = CHUNK_SAMPLES,
        maxZeroWriteRetries = MAX_ZERO_WRITE_RETRIES,
    )
    private var mixerStarted = false
    private var mixerThread: Thread? = null
    private var needsPauseFlush = false

    // Accessed exclusively by mixerThread
    private var audioTrack: AudioTrack? = null
    private var nextTrackRetryNs = 0L
    private var hasEverCreatedTrack = false

    private val audioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    private val audioFormat: AudioFormat by lazy {
        AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
    }

    // Lazily cached synthesized PCM clips (no AudioTrack per clip)
    private val slashClip by lazy { SoundClip(generateSlash(), volume = 0.30f, priority = SoundPriority.NORMAL) }
    private val hitClip by lazy { SoundClip(generateHit(), volume = 0.28f, priority = SoundPriority.LOW) }
    private val critHitClip by lazy { SoundClip(generateCritHit(), volume = 0.36f, priority = SoundPriority.NORMAL) }
    private val killClip by lazy { SoundClip(generateKill(), volume = 0.28f, priority = SoundPriority.NORMAL) }
    private val xpClip by lazy { SoundClip(generateXpChime(), volume = 0.22f, priority = SoundPriority.LOW) }
    private val hurtClip by lazy { SoundClip(generateHurt(), volume = 0.38f, priority = SoundPriority.HIGH) }
    private val levelUpClip by lazy { SoundClip(generateLevelUpHorn(), volume = 0.38f, priority = SoundPriority.CRITICAL) }
    private val buttonClip by lazy { SoundClip(generateButtonClick(), volume = 0.22f, priority = SoundPriority.NORMAL) }
    private val arrowLaunchClip by lazy { SoundClip(generateArrowLaunch(), volume = 0.24f, priority = SoundPriority.NORMAL) }
    private val arrowImpactClip by lazy { SoundClip(generateArrowImpact(), volume = 0.22f, priority = SoundPriority.LOW) }
    private val lightningClip by lazy { SoundClip(generateLightning(), volume = 0.30f, priority = SoundPriority.NORMAL) }
    private val spectralClip by lazy { SoundClip(generateSpectralChain(), volume = 0.24f, priority = SoundPriority.NORMAL) }
    private val axeImpactClip by lazy { SoundClip(generateAxeImpact(), volume = 0.34f, priority = SoundPriority.NORMAL) }
    private val chestOpenClip by lazy { SoundClip(generateChestOpen(), volume = 0.36f, priority = SoundPriority.HIGH) }
    private val evolutionClip by lazy { SoundClip(generateEvolutionFanfare(), volume = 0.42f, priority = SoundPriority.CRITICAL) }
    private val comboClip by lazy { SoundClip(generateComboMilestone(), volume = 0.38f, priority = SoundPriority.HIGH) }
    private val bossHornClip by lazy { SoundClip(generateBossHorn(), volume = 0.48f, priority = SoundPriority.CRITICAL) }
    private val bossChargeWarnClip by lazy { SoundClip(generateBossChargeWarn(), volume = 0.36f, priority = SoundPriority.HIGH) }
    private val bossChargeImpactClip by lazy { SoundClip(generateBossChargeImpact(), volume = 0.44f, priority = SoundPriority.HIGH) }
    private val bossShockwaveClip by lazy { SoundClip(generateBossShockwave(), volume = 0.46f, priority = SoundPriority.HIGH) }
    private val bossPounceClip by lazy { SoundClip(generateBossPounce(), volume = 0.40f, priority = SoundPriority.HIGH) }
    private val bossPhaseShiftClip by lazy { SoundClip(generateBossPhaseShift(), volume = 0.48f, priority = SoundPriority.CRITICAL) }
    private val bossDefeatClip by lazy { SoundClip(generateBossDefeat(), volume = 0.50f, priority = SoundPriority.CRITICAL) }
    private val stageClearClip by lazy { SoundClip(generateStageClearFanfare(), volume = 0.44f, priority = SoundPriority.CRITICAL) }
    private val shieldStrikeClip by lazy { SoundClip(generateShieldStrike(), volume = 0.42f, priority = SoundPriority.HIGH) }
    private val eagleShotClip by lazy { SoundClip(generateEagleShot(), volume = 0.36f, priority = SoundPriority.HIGH) }
    private val spiritCircleClip by lazy { SoundClip(generateSpiritCircle(), volume = 0.34f, priority = SoundPriority.HIGH) }
    private val bloodRushClip by lazy { SoundClip(generateBloodRush(), volume = 0.38f, priority = SoundPriority.HIGH) }
    private val warriorHeavyHitClip by lazy { SoundClip(generateWarriorHeavyHit(), volume = 0.34f, priority = SoundPriority.NORMAL) }
    private val shamanShieldClip by lazy { SoundClip(generateShamanShield(), volume = 0.34f, priority = SoundPriority.HIGH) }
    private val berserkerRageClip by lazy { SoundClip(generateBerserkerRage(), volume = 0.40f, priority = SoundPriority.HIGH) }
    private val berserkerStrikeClip by lazy { SoundClip(generateBerserkerStrike(), volume = 0.32f, priority = SoundPriority.NORMAL) }

    @Volatile private var lastXpPlayNs = 0L
    @Volatile private var lastHitPlayNs = 0L
    @Volatile private var lastCritPlayNs = 0L
    @Volatile private var lastArrowImpactNs = 0L
    @Volatile private var lastKillPlayNs = 0L
    @Volatile private var lastSlashPlayNs = 0L
    @Volatile private var lastArrowLaunchNs = 0L
    @Volatile private var lastLightningNs = 0L
    @Volatile private var lastSpectralNs = 0L
    @Volatile private var lastAxeImpactNs = 0L
    @Volatile private var lastBossChargeWarnNs = 0L
    @Volatile private var lastBossChargeImpactNs = 0L
    @Volatile private var lastBossShockwaveNs = 0L
    @Volatile private var lastBossPounceNs = 0L
    @Volatile private var lastButtonPlayNs = 0L
    @Volatile private var lastWarriorHeavyHitNs = 0L
    @Volatile private var lastBerserkerStrikeNs = 0L
    @Volatile private var lastBerserkerRageNs = 0L

    override fun playSlash() {
        if (!canPlay() || !acquireCooldown(SLASH_COOLDOWN_NS, lastSlashPlayNs) { lastSlashPlayNs = it }) return
        enqueueClip(slashClip)
    }

    override fun playHit() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastHitPlayNs) { lastHitPlayNs = it }) return
        enqueueClip(hitClip)
    }

    override fun playCritHit() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastCritPlayNs) { lastCritPlayNs = it }) return
        enqueueClip(critHitClip)
    }

    override fun playComboMilestone(tier: Int) {
        if (!canPlay()) return
        enqueueClip(comboClip)
    }

    override fun playBossHorn() {
        if (!canPlay()) return
        enqueueClip(bossHornClip)
    }

    override fun playBossEntranceCue(profileOrdinal: Int) {
        if (!canPlay()) return
        enqueueClip(bossHornClip)
        when (profileOrdinal) {
            1 -> enqueueClip(shamanShieldClip)   // Buzul Cadısı crystalline resonance
            2 -> enqueueClip(axeImpactClip)      // Kızıl Gulyabani heavy earth thud
            3 -> enqueueClip(spectralClip)       // Erlik Gölgesi spectral chime
            4 -> enqueueClip(bossShockwaveClip)  // Kor Ejderhası volcanic rumble
            5 -> enqueueClip(spiritCircleClip)   // Bataklık Ana eerie mire hum
            6 -> enqueueClip(lightningClip)      // Yıldırım Han storm crack
            7 -> enqueueClip(berserkerRageClip)  // Erlik Han monumental roar
            else -> Unit                         // Demir Kurt pure ancient horn
        }
    }

    override fun playBossShieldBreak() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBossChargeImpactNs) { lastBossChargeImpactNs = it }) return
        enqueueClip(bossChargeImpactClip)
        enqueueClip(critHitClip)
    }

    override fun playBossChargeWarn() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBossChargeWarnNs) { lastBossChargeWarnNs = it }) return
        enqueueClip(bossChargeWarnClip)
    }

    override fun playBossChargeImpact() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBossChargeImpactNs) { lastBossChargeImpactNs = it }) return
        enqueueClip(bossChargeImpactClip)
    }

    override fun playBossShockwave() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBossShockwaveNs) { lastBossShockwaveNs = it }) return
        enqueueClip(bossShockwaveClip)
    }

    override fun playBossPounce() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBossPounceNs) { lastBossPounceNs = it }) return
        enqueueClip(bossPounceClip)
    }

    override fun playBossPhaseShift() {
        if (!canPlay()) return
        enqueueClip(bossPhaseShiftClip)
    }

    override fun playBossDefeat() {
        if (!canPlay()) return
        enqueueClip(bossDefeatClip)
    }

    override fun playShieldStrike() {
        if (!canPlay()) return
        enqueueClip(shieldStrikeClip)
    }

    override fun playEagleShot() {
        if (!canPlay()) return
        enqueueClip(eagleShotClip)
    }

    override fun playSpiritCircle() {
        if (!canPlay()) return
        enqueueClip(spiritCircleClip)
    }

    override fun playBloodRush() {
        if (!canPlay()) return
        enqueueClip(bloodRushClip)
    }

    override fun playWarriorHeavyHit() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastWarriorHeavyHitNs) { lastWarriorHeavyHitNs = it }) return
        enqueueClip(warriorHeavyHitClip)
    }

    override fun playShamanShield() {
        if (!canPlay()) return
        enqueueClip(shamanShieldClip)
    }

    override fun playBerserkerRage() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBerserkerRageNs) { lastBerserkerRageNs = it }) return
        enqueueClip(berserkerRageClip)
    }

    override fun playBerserkerStrike() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastBerserkerStrikeNs) { lastBerserkerStrikeNs = it }) return
        enqueueClip(berserkerStrikeClip)
    }

    override fun playStageClear() {
        if (!canPlay()) return
        enqueueClip(stageClearClip)
    }

    override fun setMusicContext(inBattle: Boolean) {
        inBattleMusic = inBattle
    }

    override fun playKill() {
        if (!canPlay() || !acquireCooldown(KILL_COOLDOWN_NS, lastKillPlayNs) { lastKillPlayNs = it }) return
        enqueueClip(killClip)
    }

    override fun playXp() {
        if (!canPlay() || !acquireCooldown(XP_COOLDOWN_NS, lastXpPlayNs) { lastXpPlayNs = it }) return
        enqueueClip(xpClip)
    }

    override fun playHurt() {
        if (!canPlay()) return
        enqueueClip(hurtClip)
    }

    override fun playLevelUp() {
        if (!canPlay()) return
        enqueueClip(levelUpClip)
    }

    override fun playButton() {
        if (!canPlay() || !acquireCooldown(BUTTON_COOLDOWN_NS, lastButtonPlayNs) { lastButtonPlayNs = it }) return
        enqueueClip(buttonClip)
    }

    override fun playArrowLaunch() {
        if (!canPlay() || !acquireCooldown(WEAPON_COOLDOWN_NS, lastArrowLaunchNs) { lastArrowLaunchNs = it }) return
        enqueueClip(arrowLaunchClip)
    }

    override fun playArrowImpact() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastArrowImpactNs) { lastArrowImpactNs = it }) return
        enqueueClip(arrowImpactClip)
    }

    override fun playLightning() {
        if (!canPlay() || !acquireCooldown(WEAPON_COOLDOWN_NS, lastLightningNs) { lastLightningNs = it }) return
        enqueueClip(lightningClip)
    }

    override fun playSpectralChain() {
        if (!canPlay() || !acquireCooldown(WEAPON_COOLDOWN_NS, lastSpectralNs) { lastSpectralNs = it }) return
        enqueueClip(spectralClip)
    }

    override fun playAxeImpact() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastAxeImpactNs) { lastAxeImpactNs = it }) return
        enqueueClip(axeImpactClip)
    }

    override fun playChestOpen() {
        if (!canPlay()) return
        enqueueClip(chestOpenClip)
    }

    override fun playEvolution() {
        if (!canPlay()) return
        enqueueClip(evolutionClip)
    }

    override fun onAudioFocusLost(permanent: Boolean, canDuck: Boolean, callbackGeneration: Long) {
        if (callbackGeneration >= 0L) {
            lastCallbackGenerationReceived.set(callbackGeneration)
        }
        val rejected = synchronized(focusLock) {
            if (isReleased.get()) {
                if (callbackGeneration >= 0L) {
                    lastCallbackGenerationRejected.set(callbackGeneration)
                }
                staleCallbackRejectedCount.incrementAndGet()
                obsoleteSessionCallbackCount.incrementAndGet()
                return@synchronized true
            }
            val currentGen = activeFocusGeneration.get()
            if (callbackGeneration >= 0L && (callbackGeneration == 0L || callbackGeneration != currentGen)) {
                lastCallbackGenerationRejected.set(callbackGeneration)
                staleCallbackRejectedCount.incrementAndGet()
                obsoleteSessionCallbackCount.incrementAndGet()
                return@synchronized true
            }
            if (callbackGeneration < 0L && isPaused.get() && !focusSessionActive.get()) {
                staleCallbackRejectedCount.incrementAndGet()
                obsoleteSessionCallbackCount.incrementAndGet()
                return@synchronized true
            }

            if (canDuck && !permanent) {
                // Explicit soft-duck policy: keep playback alive at attenuated volume.
                // Do not treat ducking as a full focus loss or flush active cues.
                isDucked.set(true)
                currentFocusState = AudioFocusState.LOST_TRANSIENT_CAN_DUCK
                synchronized(mixLock) {
                    mixer.setOutputVolumeScale(DUCK_VOLUME_SCALE)
                }
                return@synchronized false
            }

            isDucked.set(false)
            hasAudioFocus.set(false)
            isFocusLost.set(true)
            if (permanent) {
                focusSessionActive.set(false)
                activeFocusGeneration.set(0L)
                focusGeneration.incrementAndGet()
                currentFocusState = AudioFocusState.LOST_PERMANENT
            } else {
                // Keep focusSessionActive=true during transient loss so matching GAIN can restore playability.
                currentFocusState = AudioFocusState.LOST_TRANSIENT
            }
            false
        }
        if (rejected) return
        if (!canDuck || permanent) {
            synchronized(mixLock) {
                mixer.setOutputVolumeScale(1f)
                mixer.flushPendingAndVoices()
                needsPauseFlush = true
                mixLock.notifyAll()
            }
        }
    }

    override fun onAudioFocusRegained(callbackGeneration: Long) {
        if (callbackGeneration >= 0L) {
            lastCallbackGenerationReceived.set(callbackGeneration)
        }
        synchronized(focusLock) {
            if (isReleased.get() || isPaused.get() || !focusSessionActive.get()) {
                if (callbackGeneration >= 0L) {
                    lastCallbackGenerationRejected.set(callbackGeneration)
                }
                staleCallbackRejectedCount.incrementAndGet()
                obsoleteSessionCallbackCount.incrementAndGet()
                return
            }
            val currentGen = activeFocusGeneration.get()
            if (callbackGeneration >= 0L && (callbackGeneration == 0L || callbackGeneration != currentGen)) {
                lastCallbackGenerationRejected.set(callbackGeneration)
                staleCallbackRejectedCount.incrementAndGet()
                obsoleteSessionCallbackCount.incrementAndGet()
                return
            }
            isDucked.set(false)
            hasAudioFocus.set(true)
            isFocusLost.set(false)
            currentFocusState = AudioFocusState.GRANTED
        }
        synchronized(mixLock) {
            mixer.setOutputVolumeScale(1f)
        }
        // Never resume flushed old SFX automatically — wait for fresh sounds
    }

    override fun onAudioRouteChanged(newRoute: AudioRouteState, requiresTrackReset: Boolean) {
        currentRoute = newRoute
        if (requiresTrackReset) {
            routeResetCount.incrementAndGet()
            trackGeneration.incrementAndGet()
            pendingRouteReset.set(true)
            synchronized(mixLock) {
                mixer.flushPendingAndVoices()
                needsPauseFlush = true
                mixLock.notifyAll()
            }
        }
    }

    override fun pause() {
        isPaused.set(true)
        abandonFocusIfHeld()
        synchronized(mixLock) {
            mixer.setOutputVolumeScale(1f)
            mixer.flushPendingAndVoices()
            needsPauseFlush = true
            mixLock.notifyAll()
        }
    }

    override fun resume() {
        if (isReleased.get()) return
        synchronized(focusLock) {
            isPaused.set(false)
            isFocusLost.set(false)
            isDucked.set(false)
            // Keep hasAudioFocus as-is (false after pause) so next fresh playback must re-acquire focus.
        }
        synchronized(mixLock) {
            mixer.setOutputVolumeScale(1f)
            mixLock.notifyAll()
        }
    }

    override fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        isPaused.set(true)
        synchronized(focusLock) {
            isFocusLost.set(true)
            isDucked.set(false)
            hasAudioFocus.set(false)
            focusSessionActive.set(false)
            activeFocusGeneration.set(0L)
            focusGeneration.incrementAndGet()
            currentFocusState = AudioFocusState.NONE
        }
        trackGeneration.incrementAndGet()
        androidBridge?.detachAndRelease()
        if (focusController !== androidBridge) {
            focusController?.abandonFocus()
        }
        synchronized(mixLock) {
            mixer.setOutputVolumeScale(1f)
            mixer.flushPendingAndVoices()
            needsPauseFlush = true
            mixLock.notifyAll()
        }
    }

    fun diagnosticsSnapshot(): AudioDiagnosticsSnapshot {
        val activeVoices: Int
        val writeErr: Int
        val partial: Int
        val zeroRetry: Int
        val dropped: Int
        val thrAlive: Boolean
        synchronized(mixLock) {
            activeVoices = mixer.activeVoiceCount()
            writeErr = mixer.errorWriteCount
            partial = mixer.partialWriteCount
            zeroRetry = mixer.zeroWriteRetryCount
            dropped = mixer.droppedSoundCount
            thrAlive = mixerThread?.isAlive == true
        }
        return AudioDiagnosticsSnapshot(
            audioTrackInitialized = trackInitialized.get(),
            audioTrackStateCode = currentTrackStateCode.get(),
            activeTrackCount = activeTrackCount.get(),
            audioRoute = currentRoute,
            audioFocusState = currentFocusState,
            focusSessionActive = focusSessionActive.get(),
            isDucked = isDucked.get(),
            focusRequestCount = focusRequestCount.get(),
            focusDenialCount = focusDenialCount.get(),
            staleCallbackRejectedCount = staleCallbackRejectedCount.get(),
            currentActiveFocusGeneration = activeFocusGeneration.get(),
            lastCallbackGenerationReceived = lastCallbackGenerationReceived.get(),
            lastCallbackGenerationRejected = lastCallbackGenerationRejected.get(),
            sessionReplacementCount = focusController?.sessionReplacementCount ?: 0,
            obsoleteSessionCallbackCount = obsoleteSessionCallbackCount.get(),
            routeResetCount = routeResetCount.get(),
            trackCreationFailureCount = trackCreationFailureCount.get(),
            lastAudioErrorCode = lastAudioErrorCode.get(),
            mixerThreadAlive = thrAlive,
            writeErrorCount = writeErr,
            partialWriteCount = partial,
            zeroWriteRetryCount = zeroRetry,
            trackRecreationCount = trackRecreationCount.get(),
            droppedSoundCount = dropped,
            activeVoiceCount = activeVoices,
            maxVoiceCapacity = MAX_ACTIVE_VOICES,
            focusListenerRegistered = focusController?.isRegistered == true,
            routeReceiverRegistered = androidBridge?.isNoisyReceiverRegistered == true,
            deviceCallbackRegistered = androidBridge?.isDeviceCallbackRegistered == true,
        )
    }

    internal fun setAudioFocusControllerForTest(controller: AudioFocusController?) {
        focusController = controller
    }

    internal fun hasFocusLossBlockForTest(): Boolean = isFocusLost.get()

    internal fun hasValidAudioFocusForTest(): Boolean = hasAudioFocus.get() && focusSessionActive.get()

    internal fun activeFocusGenerationForTest(): Long = activeFocusGeneration.get()

    internal fun isRouteResetPendingForTest(): Boolean = pendingRouteReset.get()

    internal fun currentOutputVolumeScaleForTest(): Float = synchronized(mixLock) { mixer.outputVolumeScale }

    private fun canPlay(): Boolean =
        isEnabled && !isPaused.get() && !isReleased.get() && !isFocusLost.get()

    private fun ensureFocusForPlayback(): Boolean {
        if (isFocusLost.get() || isPaused.get() || isReleased.get()) return false
        val controller = focusController ?: return true
        if (hasAudioFocus.get() && focusSessionActive.get()) return true
        if (!focusRequestInFlight.compareAndSet(false, true)) {
            return false // non-blocking suppression of overlapping focus requests
        }
        val gen: Long
        synchronized(focusLock) {
            if (isReleased.get() || isPaused.get() || isFocusLost.get()) {
                focusRequestInFlight.set(false)
                return false
            }
            if (hasAudioFocus.get() && focusSessionActive.get()) {
                focusRequestInFlight.set(false)
                return true
            }
            gen = focusGeneration.incrementAndGet()
            activeFocusGeneration.set(gen)
            focusSessionActive.set(true)
            focusRequestCount.incrementAndGet()
        }
        val granted = try {
            controller.requestFocus(gen)
        } finally {
            focusRequestInFlight.set(false)
        }
        var shouldAbandonLateGrant = false
        val validGrant: Boolean
        synchronized(focusLock) {
            val stillCurrent = !isReleased.get() && !isPaused.get() && activeFocusGeneration.get() == gen
            if (stillCurrent) {
                if (granted) {
                    hasAudioFocus.set(true)
                    isFocusLost.set(false)
                    isDucked.set(false)
                    currentFocusState = AudioFocusState.GRANTED
                    validGrant = true
                } else {
                    hasAudioFocus.set(false)
                    focusSessionActive.set(false)
                    activeFocusGeneration.set(0L)
                    focusDenialCount.incrementAndGet()
                    currentFocusState = AudioFocusState.LOST_TRANSIENT
                    validGrant = false
                }
            } else {
                if (granted) {
                    lastCallbackGenerationRejected.set(gen)
                    staleCallbackRejectedCount.incrementAndGet()
                    obsoleteSessionCallbackCount.incrementAndGet()
                    shouldAbandonLateGrant = true
                }
                validGrant = false
            }
        }
        if (shouldAbandonLateGrant) {
            controller.abandonFocus()
        }
        return validGrant
    }

    private fun abandonFocusIfHeld() {
        val shouldAbandon: Boolean
        synchronized(focusLock) {
            isDucked.set(false)
            val wasHeld = hasAudioFocus.getAndSet(false)
            val wasSessionActive = focusSessionActive.getAndSet(false)
            activeFocusGeneration.set(0L)
            focusGeneration.incrementAndGet()
            if (currentFocusState == AudioFocusState.GRANTED ||
                currentFocusState == AudioFocusState.LOST_TRANSIENT_CAN_DUCK
            ) {
                currentFocusState = AudioFocusState.NONE
            }
            shouldAbandon = wasHeld || wasSessionActive || focusController?.isRegistered == true
        }
        if (shouldAbandon) {
            focusController?.abandonFocus()
        }
    }

    private inline fun acquireCooldown(
        cooldownNs: Long,
        lastPlayNs: Long,
        update: (Long) -> Unit,
    ): Boolean {
        val now = System.nanoTime()
        if (lastPlayNs != 0L && now - lastPlayNs < cooldownNs) return false
        update(now)
        return true
    }

    private fun enqueueClip(clip: SoundClip) {
        if (!canPlay() || !ensureFocusForPlayback()) return
        synchronized(mixLock) {
            if (!canPlay()) return
            if (mixer.enqueue(clip.pcm, clip.volume, clip.priority)) {
                ensureMixerStartedLocked()
                mixLock.notifyAll()
            }
        }
    }

    private fun ensureMixerStartedLocked() {
        if (mixerStarted || isReleased.get()) return
        mixerStarted = true
        val t = Thread(::mixerLoop, "ergenekon-audio").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
        mixerThread = t
        runCatching { t.start() }.onFailure {
            mixerStarted = false
            mixerThread = null
        }
    }

    private fun mixerLoop() {
        try {
            while (!isReleased.get()) {
                var shouldPauseFlush = false
                var hasData = false
                var writeGen = 0
                var writeOffset = 0
                var writeRemaining = 0

                synchronized(mixLock) {
                    while (!isReleased.get()) {
                        if (needsPauseFlush) {
                            needsPauseFlush = false
                            shouldPauseFlush = true
                            break
                        }
                        if (isPaused.get() || !isEnabled ||
                            (!mixer.hasPendingSamples() && !mixer.hasActiveVoices())
                        ) {
                            shouldPauseFlush = true
                            if (audioTrack != null) break
                            runCatching { mixLock.wait() }
                            continue
                        }
                        if (mixer.mixNextChunkIfNeeded()) {
                            hasData = true
                            writeGen = mixer.snapshotFlushGeneration()
                            writeOffset = mixer.snapshotPendingOffset()
                            writeRemaining = mixer.snapshotPendingRemaining()
                        }
                        break
                    }
                }

                if (isReleased.get()) break

                if (pendingRouteReset.compareAndSet(true, false)) {
                    releaseAudioTrack()
                    nextTrackRetryNs = 0L
                }

                if (shouldPauseFlush && !hasData) {
                    pauseAndFlushTrack()
                    synchronized(mixLock) {
                        while (!isReleased.get() &&
                            !needsPauseFlush &&
                            !pendingRouteReset.get() &&
                            (isPaused.get() || !isEnabled || isFocusLost.get() ||
                                (!mixer.hasPendingSamples() && !mixer.hasActiveVoices()))
                        ) {
                            runCatching { mixLock.wait() }
                        }
                    }
                    continue
                }

                if (shouldPauseFlush) {
                    pauseAndFlushTrack()
                }

                if (hasData) {
                    val track = ensureAudioTrack()
                    if (track == null) {
                        // Drop queued audio gently and sleep briefly until retry backoff expires
                        synchronized(mixLock) {
                            mixer.flushPendingAndVoices()
                            val waitMs = ((nextTrackRetryNs - System.nanoTime()) / 1_000_000L)
                                .coerceIn(10L, TRACK_BACKOFF_WAIT_MAX_MS)
                            if (!isReleased.get() && !needsPauseFlush) {
                                runCatching { mixLock.wait(waitMs) }
                            }
                        }
                        continue
                    }

                    val activeTrackGen = trackGeneration.get()
                    val mixBuf = mixer.internalMixBuffer()
                    val written = runCatching {
                        if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            track.play()
                        }
                        track.write(mixBuf, writeOffset, writeRemaining, AudioTrack.WRITE_BLOCKING)
                    }.getOrElse {
                        AudioTrack.ERROR_INVALID_OPERATION
                    }

                    if (written < 0) {
                        lastAudioErrorCode.set(written)
                    }

                    // If a route reset happened mid-write, never commit stale state against the new track.
                    if (trackGeneration.get() != activeTrackGen || pendingRouteReset.get()) {
                        continue
                    }

                    var waitForRetryMs = 0L
                    var shouldResetTrack = false
                    synchronized(mixLock) {
                        when (mixer.commitWriteResult(writeGen, writeRemaining, written)) {
                            WriteStepResult.RETRY_ZERO -> {
                                waitForRetryMs = ZERO_WRITE_WAIT_MS
                            }
                            WriteStepResult.ZERO_RETRY_EXHAUSTED,
                            WriteStepResult.ERROR_DROPPED,
                            -> {
                                mixer.flushPendingAndVoices()
                                shouldResetTrack = true
                            }
                            WriteStepResult.WROTE_PARTIAL,
                            WriteStepResult.WROTE_COMPLETE,
                            WriteStepResult.STALE_FLUSH_IGNORED,
                            WriteStepResult.IDLE,
                            -> Unit
                        }
                    }

                    if (shouldResetTrack) {
                        releaseAudioTrack()
                        nextTrackRetryNs = System.nanoTime() + TRACK_RETRY_BACKOFF_NS
                    } else if (waitForRetryMs > 0L) {
                        synchronized(mixLock) {
                            if (!isReleased.get() && !needsPauseFlush && !isPaused.get() && !pendingRouteReset.get()) {
                                runCatching { mixLock.wait(waitForRetryMs) }
                            }
                        }
                    }
                }
            }
        } finally {
            releaseAudioTrack()
        }
    }

    private fun ensureAudioTrack(): AudioTrack? {
        val existing = audioTrack
        if (existing != null && existing.state == AudioTrack.STATE_INITIALIZED) {
            return existing
        }
        if (existing != null) {
            releaseAudioTrack()
        }
        val now = System.nanoTime()
        if (nextTrackRetryNs != 0L && now < nextTrackRetryNs) {
            return null
        }
        val minBuf = runCatching {
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        }.getOrDefault(0)
        val bufferSize = maxOf(
            if (minBuf > 0) minBuf else DEFAULT_MIN_BUFFER_BYTES,
            CHUNK_SAMPLES * 2 * 2,
        )
        val created = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(audioFormat)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferSize)
                .build()
        }.getOrNull()
        if (created == null || created.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { created?.release() }
            trackCreationFailureCount.incrementAndGet()
            lastAudioErrorCode.set(created?.state ?: AudioTrack.ERROR_INVALID_OPERATION)
            trackInitialized.set(false)
            currentTrackStateCode.set(created?.state ?: AudioTrack.STATE_UNINITIALIZED)
            activeTrackCount.set(0)
            nextTrackRetryNs = now + TRACK_RETRY_BACKOFF_NS
            return null
        }
        nextTrackRetryNs = 0L
        audioTrack = created
        activeTrackCount.set(1)
        trackInitialized.set(true)
        currentTrackStateCode.set(created.state)
        if (hasEverCreatedTrack) {
            trackRecreationCount.incrementAndGet()
        } else {
            hasEverCreatedTrack = true
        }
        return created
    }

    private fun pauseAndFlushTrack() {
        val track = audioTrack ?: return
        runCatching {
            if (track.state == AudioTrack.STATE_INITIALIZED &&
                track.playState == AudioTrack.PLAYSTATE_PLAYING
            ) {
                track.pause()
                track.flush()
            }
        }
    }

    private fun releaseAudioTrack() {
        val track = audioTrack ?: return
        audioTrack = null
        activeTrackCount.set(0)
        trackInitialized.set(false)
        currentTrackStateCode.set(AudioTrack.STATE_UNINITIALIZED)
        runCatching {
            if (track.state == AudioTrack.STATE_INITIALIZED &&
                track.playState != AudioTrack.PLAYSTATE_STOPPED
            ) {
                track.stop()
            }
        }
        runCatching { track.release() }
    }

    private class SoundClip(
        val pcm: ShortArray,
        val volume: Float,
        val priority: SoundPriority,
    )

    // --- Existing synthesized retro PCM waveforms preserved verbatim ---

    private fun generateSlash(): ShortArray {
        val count = (sampleRate * 0.14f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = (1f - p) * (1f - p)
            val noise = (Random.nextFloat() * 2f - 1f) * 0.55f
            val sweepFreq = 540f - 360f * p
            val tone = sin(2.0 * PI * sweepFreq * t).toFloat() * 0.45f
            ((noise + tone) * env * Short.MAX_VALUE * 0.65f).toInt().toShort()
        }
    }

    private fun generateHit(): ShortArray {
        val count = (sampleRate * 0.06f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 6.0).toFloat()
            val sq = if (sin(2.0 * PI * (190f - 90f * p) * t) > 0) 0.7f else -0.7f
            (sq * env * Short.MAX_VALUE * 0.55f).toInt().toShort()
        }
    }

    private fun generateKill(): ShortArray {
        val count = (sampleRate * 0.13f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = (1f - p)
            val freq = 260f - 160f * p
            val wave = sin(2.0 * PI * freq * t).toFloat() * 0.6f +
                (Random.nextFloat() * 2f - 1f) * 0.3f
            (wave * env * Short.MAX_VALUE * 0.55f).toInt().toShort()
        }
    }

    private fun generateXpChime(): ShortArray {
        val count = (sampleRate * 0.10f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 4.5).toFloat()
            val freq = if (p < 0.45f) 784f else 1046f
            val wave = sin(2.0 * PI * freq * t).toFloat()
            (wave * env * Short.MAX_VALUE * 0.55f).toInt().toShort()
        }
    }

    private fun generateHurt(): ShortArray {
        val count = (sampleRate * 0.20f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = (1f - p)
            val freq = 140f - 70f * p
            val saw = (2f * ((t * freq) % 1f) - 1f)
            val grit = (Random.nextFloat() * 2f - 1f) * 0.25f
            ((saw * 0.7f + grit) * env * Short.MAX_VALUE * 0.65f).toInt().toShort()
        }
    }

    private fun generateLevelUpHorn(): ShortArray {
        // Ascending Turkic pentatonic triad (D4 -> A4 -> D5 -> E5)
        val notes = floatArrayOf(293.66f, 440f, 587.33f, 659.25f)
        val noteLen = (sampleRate * 0.11f).toInt()
        val tail = (sampleRate * 0.18f).toInt()
        val total = notes.size * noteLen + tail
        return ShortArray(total) { i ->
            val noteIndex = (i / noteLen).coerceAtMost(notes.lastIndex)
            val local = i - noteIndex * noteLen
            val env = if (noteIndex == notes.lastIndex) {
                (1f - local.toFloat() / (noteLen + tail)).coerceAtLeast(0f)
            } else {
                1f - (local.toFloat() / noteLen) * 0.25f
            }
            val t = i.toFloat() / sampleRate
            val f = notes[noteIndex]
            val wave = sin(2.0 * PI * f * t).toFloat() * 0.6f +
                sin(2.0 * PI * f * 2.0 * t).toFloat() * 0.25f
            (wave * env * Short.MAX_VALUE * 0.6f).toInt().toShort()
        }
    }

    private fun generateButtonClick(): ShortArray {
        val count = (sampleRate * 0.05f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = 1f - p
            val wave = sin(2.0 * PI * 520f * t).toFloat()
            (wave * env * Short.MAX_VALUE * 0.45f).toInt().toShort()
        }
    }

    private fun generateArrowLaunch(): ShortArray {
        val count = (sampleRate * 0.09f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = (1f - p) * (1f - p * 0.4f)
            val noise = (Random.nextFloat() * 2f - 1f) * 0.6f
            val whistle = sin(2.0 * PI * (980f - 520f * p) * t).toFloat() * 0.35f
            ((noise + whistle) * env * Short.MAX_VALUE * 0.5f).toInt().toShort()
        }
    }

    private fun generateArrowImpact(): ShortArray {
        val count = (sampleRate * 0.05f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 7.5).toFloat()
            val thump = sin(2.0 * PI * (310f - 180f * p) * t).toFloat() * 0.7f
            (thump * env * Short.MAX_VALUE * 0.5f).toInt().toShort()
        }
    }

    private fun generateLightning(): ShortArray {
        val count = (sampleRate * 0.19f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 4.2).toFloat()
            val crackle = (Random.nextFloat() * 2f - 1f) * 0.65f
            val zap = if (sin(2.0 * PI * (1200f - 950f * p) * t) > 0) 0.45f else -0.45f
            ((crackle + zap) * env * Short.MAX_VALUE * 0.62f).toInt().toShort()
        }
    }

    private fun generateSpectralChain(): ShortArray {
        val count = (sampleRate * 0.22f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = sin(p * PI).toFloat()
            val shimmer = sin(2.0 * PI * (330f + sin(t * 48f) * 55f) * t).toFloat() * 0.55f +
                sin(2.0 * PI * 495f * t).toFloat() * 0.35f
            (shimmer * env * Short.MAX_VALUE * 0.55f).toInt().toShort()
        }
    }

    private fun generateAxeImpact(): ShortArray {
        val count = (sampleRate * 0.20f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 3.8).toFloat()
            val boom = sin(2.0 * PI * (125f - 75f * p) * t).toFloat() * 0.75f
            val clang = (Random.nextFloat() * 2f - 1f) * 0.35f * exp(-p * 7.0).toFloat()
            ((boom + clang) * env * Short.MAX_VALUE * 0.72f).toInt().toShort()
        }
    }

    private fun generateChestOpen(): ShortArray {
        val notes = floatArrayOf(392f, 493.88f, 587.33f, 783.99f)
        val noteLen = (sampleRate * 0.09f).toInt()
        val tail = (sampleRate * 0.16f).toInt()
        val total = notes.size * noteLen + tail
        return ShortArray(total) { i ->
            val idx = (i / noteLen).coerceAtMost(notes.lastIndex)
            val local = i - idx * noteLen
            val env = (1f - local.toFloat() / (if (idx == notes.lastIndex) noteLen + tail else noteLen)).coerceAtLeast(0f)
            val t = i.toFloat() / sampleRate
            val f = notes[idx]
            val wave = sin(2.0 * PI * f * t).toFloat() * 0.65f + sin(2.0 * PI * f * 2f * t).toFloat() * 0.25f
            (wave * env * Short.MAX_VALUE * 0.58f).toInt().toShort()
        }
    }

    private fun generateEvolutionFanfare(): ShortArray {
        // Dramatic ancient Turkic ascending mythic fanfare (D4 -> F4 -> A4 -> D5 -> E5 -> A5)
        val notes = floatArrayOf(293.66f, 349.23f, 440f, 587.33f, 659.25f, 880f)
        val noteLen = (sampleRate * 0.11f).toInt()
        val tail = (sampleRate * 0.32f).toInt()
        val total = notes.size * noteLen + tail
        return ShortArray(total) { i ->
            val idx = (i / noteLen).coerceAtMost(notes.lastIndex)
            val local = i - idx * noteLen
            val env = if (idx == notes.lastIndex) {
                (1f - local.toFloat() / (noteLen + tail)).coerceAtLeast(0f)
            } else {
                1f - (local.toFloat() / noteLen) * 0.18f
            }
            val t = i.toFloat() / sampleRate
            val f = notes[idx]
            val wave = sin(2.0 * PI * f * t).toFloat() * 0.52f +
                sin(2.0 * PI * f * 1.5f * t).toFloat() * 0.26f +
                sin(2.0 * PI * f * 2f * t).toFloat() * 0.22f
            (wave * env * Short.MAX_VALUE * 0.66f).toInt().toShort()
        }
    }

    private fun generateCritHit(): ShortArray {
        val count = (sampleRate * 0.11f).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 5.0).toFloat()
            val thump = sin(2.0 * PI * (240f - 130f * p) * t).toFloat() * 0.55f
            val ring = sin(2.0 * PI * 1180f * t).toFloat() * 0.35f +
                sin(2.0 * PI * 1770f * t).toFloat() * 0.2f
            val snap = (Random.nextFloat() * 2f - 1f) * 0.35f * exp(-p * 12.0).toFloat()
            ((thump + ring + snap) * env * Short.MAX_VALUE * 0.72f).toInt().toShort()
        }
    }

    private fun generateComboMilestone(): ShortArray {
        // Punchy heroic Turkic D-power chord surge
        val count = (sampleRate * 0.36f).toInt()
        val notes = floatArrayOf(293.66f, 440f, 587.33f, 880f)
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / count
            val env = (if (p < 0.06f) p / 0.06f else exp(-(p - 0.06f) * 3.8).toFloat()).coerceIn(0f, 1f)
            var sum = 0f
            for (n in notes.indices) {
                val enter = n * 0.05f
                if (p >= enter) {
                    val localEnv = exp(-(p - enter) * 3.4).toFloat()
                    sum += sin(2.0 * PI * notes[n] * t).toFloat() * 0.32f * localEnv
                }
            }
            (sum.coerceIn(-1f, 1f) * env * Short.MAX_VALUE * 0.72f).toInt().toShort()
        }
    }

    private fun generateBossHorn(): ShortArray {
        // Deep ominous ancient bronze war-horn (D2 + A2 + subtle D3 fifth swell)
        val count = (sampleRate * 1.15f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = when {
                p < 0.14f -> (p / 0.14f) * (p / 0.14f)
                p > 0.72f -> ((1f - p) / 0.28f).coerceAtLeast(0f)
                else -> 1f
            }
            val brassD2 = sin(2.0 * PI * 73.42 * t) * 0.48 +
                sin(2.0 * PI * 146.83 * t) * 0.26 +
                sin(2.0 * PI * 220.25 * t) * 0.14
            val detuned = sin(2.0 * PI * 73.92 * t) * 0.22 +
                sin(2.0 * PI * 110.0 * t) * 0.18
            val grit = kotlin.math.tanh((brassD2 + detuned) * 1.45).toFloat()
            (grit * env * Short.MAX_VALUE * 0.80f).toInt().toShort()
        }
    }

    private fun generateStageClearFanfare(): ShortArray {
        // Triumphant heroic Turkic victory chord progression (D4 -> G4 -> A4 -> D5 -> F#5/A5)
        val notes = floatArrayOf(293.66f, 392.00f, 440.00f, 587.33f, 659.25f, 880.00f)
        val noteLen = (sampleRate * 0.13f).toInt()
        val tail = (sampleRate * 0.48f).toInt()
        val total = notes.size * noteLen + tail
        return ShortArray(total) { i ->
            val idx = (i / noteLen).coerceAtMost(notes.lastIndex)
            val local = i - idx * noteLen
            val env = if (idx == notes.lastIndex) {
                exp(-(local.toDouble() / (noteLen + tail)) * 3.0).toFloat()
            } else {
                1f - (local.toFloat() / noteLen) * 0.14f
            }
            val t = i.toDouble() / sampleRate
            val f = notes[idx].toDouble()
            val wave = sin(2.0 * PI * f * t) * 0.46 +
                sin(2.0 * PI * f * 1.5 * t) * 0.24 +
                sin(2.0 * PI * f * 2.0 * t) * 0.22 +
                sin(2.0 * PI * f * 3.0 * t) * 0.08
            (kotlin.math.tanh(wave * 1.2).toFloat() * env * Short.MAX_VALUE * 0.72f).toInt().toShort()
        }
    }

    private fun generateBossChargeWarn(): ShortArray {
        // Tense rising metallic wolf snarl / warning sweep
        val count = (sampleRate * 0.34f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = sin(p * PI).toFloat() * (0.75f + 0.25f * p)
            val freq = 140.0 + 260.0 * p * p
            val growl = sin(2.0 * PI * freq * t) * 0.52 +
                sin(2.0 * PI * freq * 0.5 * t) * 0.28 +
                (Random.nextFloat() * 2f - 1f) * 0.18
            (kotlin.math.tanh(growl * 1.4).toFloat() * env * Short.MAX_VALUE * 0.65f).toInt().toShort()
        }
    }

    private fun generateBossChargeImpact(): ShortArray {
        // Heavy iron ram thud + clang
        val count = (sampleRate * 0.22f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 5.2).toFloat()
            val sub = sin(2.0 * PI * (120.0 - 75.0 * p) * t) * 0.72
            val clang = (Random.nextFloat() * 2f - 1f) * 0.42 * exp(-p * 9.0)
            (kotlin.math.tanh((sub + clang) * 1.5).toFloat() * env * Short.MAX_VALUE * 0.78f).toInt().toShort()
        }
    }

    private fun generateBossShockwave(): ShortArray {
        // Deep seismic bass drop ring
        val count = (sampleRate * 0.42f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 3.4).toFloat()
            val freq = 150.0 * exp(-p * 1.8) + 42.0
            val boom = sin(2.0 * PI * freq * t) * 0.75 +
                sin(2.0 * PI * freq * 2.0 * t) * 0.18 +
                (Random.nextFloat() * 2f - 1f) * 0.28 * exp(-p * 6.5)
            (kotlin.math.tanh(boom * 1.4).toFloat() * env * Short.MAX_VALUE * 0.80f).toInt().toShort()
        }
    }

    private fun generateBossPounce(): ShortArray {
        // Quick heavy leaping whoosh
        val count = (sampleRate * 0.24f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = sin(p * PI).toFloat()
            val freq = 190.0 + 180.0 * sin(p * PI)
            val whoosh = (Random.nextFloat() * 2f - 1f) * 0.42 +
                sin(2.0 * PI * freq * t) * 0.46
            (whoosh.toFloat() * env * Short.MAX_VALUE * 0.64f).toInt().toShort()
        }
    }

    private fun generateBossPhaseShift(): ShortArray {
        // Dramatic ominous ancient wolf roar chord (D2 + F2 + A2 swell)
        val count = (sampleRate * 0.68f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = when {
                p < 0.12f -> p / 0.12f
                p > 0.65f -> ((1f - p) / 0.35f).coerceAtLeast(0f)
                else -> 1f
            }
            val chord = sin(2.0 * PI * 73.42 * t) * 0.42 +
                sin(2.0 * PI * 87.31 * t) * 0.26 +
                sin(2.0 * PI * 146.83 * t) * 0.24 +
                sin(2.0 * PI * 220.0 * t) * 0.14
            (kotlin.math.tanh(chord * 1.55).toFloat() * env * Short.MAX_VALUE * 0.78f).toInt().toShort()
        }
    }

    private fun generateBossDefeat(): ShortArray {
        // Monumental crashing defeat burst
        val count = (sampleRate * 0.80f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 2.6).toFloat()
            val drop = sin(2.0 * PI * (180.0 * exp(-p * 2.2) + 38.0) * t) * 0.65
            val harmonic = sin(2.0 * PI * 293.66 * t) * 0.22 * exp(-p * 4.0)
            val rumble = (Random.nextFloat() * 2f - 1f) * 0.30 * exp(-p * 3.8)
            (kotlin.math.tanh((drop + harmonic + rumble) * 1.4).toFloat() * env * Short.MAX_VALUE * 0.82f).toInt().toShort()
        }
    }

    private fun generateShieldStrike(): ShortArray {
        val count = (sampleRate * 0.28f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 5.2).toFloat()
            val thump = sin(2.0 * PI * (150.0 - 95.0 * p) * t) * 0.65
            val clang = sin(2.0 * PI * 620.0 * t) * 0.28 * exp(-p * 8.0) +
                (Random.nextFloat() * 2f - 1f) * 0.22 * exp(-p * 11.0)
            (kotlin.math.tanh((thump + clang) * 1.35).toFloat() * env * Short.MAX_VALUE * 0.78f).toInt().toShort()
        }
    }

    private fun generateEagleShot(): ShortArray {
        val count = (sampleRate * 0.22f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 4.5).toFloat()
            val whistle = sin(2.0 * PI * (1200.0 - 700.0 * p) * t) * 0.45
            val snap = (Random.nextFloat() * 2f - 1f) * 0.40 * exp(-p * 14.0)
            ((whistle + snap).toFloat() * env * Short.MAX_VALUE * 0.70f).toInt().toShort()
        }
    }

    private fun generateSpiritCircle(): ShortArray {
        val count = (sampleRate * 0.42f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = sin(p * PI).toFloat()
            val chime = sin(2.0 * PI * 392.0 * t) * 0.36 +
                sin(2.0 * PI * 587.33 * t) * 0.28 +
                sin(2.0 * PI * 783.99 * t) * 0.20
            (chime.toFloat() * env * Short.MAX_VALUE * 0.64f).toInt().toShort()
        }
    }

    private fun generateBloodRush(): ShortArray {
        val count = (sampleRate * 0.24f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = sin(p * PI).toFloat()
            val growl = sin(2.0 * PI * (110.0 + 140.0 * p) * t) * 0.50
            val rush = (Random.nextFloat() * 2f - 1f) * 0.44
            (kotlin.math.tanh((growl + rush) * 1.25).toFloat() * env * Short.MAX_VALUE * 0.72f).toInt().toShort()
        }
    }

    private fun generateWarriorHeavyHit(): ShortArray {
        // Low iron thud + metallic ring for Warrior heavy sword cleave impact
        val count = (sampleRate * 0.16f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 6.8).toFloat()
            val thud = sin(2.0 * PI * (128.0 - 52.0 * p) * t) * 0.62
            val clang = sin(2.0 * PI * 410.0 * t) * 0.24 * exp(-p * 9.5) +
                (Random.nextFloat() * 2f - 1f) * 0.18 * exp(-p * 12.0)
            (kotlin.math.tanh((thud + clang) * 1.3).toFloat() * env * Short.MAX_VALUE * 0.72f).toInt().toShort()
        }
    }

    private fun generateShamanShield(): ShortArray {
        // Rising harmonic turquoise ward chime for Soul Barrier activation
        val count = (sampleRate * 0.30f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = sin(p * PI).toFloat() * exp(-p * 1.8).toFloat()
            val tone = sin(2.0 * PI * (523.25 + 160.0 * p) * t) * 0.42 +
                sin(2.0 * PI * 783.99 * t) * 0.28 +
                sin(2.0 * PI * 1046.5 * t) * 0.16
            (tone.toFloat() * env * Short.MAX_VALUE * 0.62f).toInt().toShort()
        }
    }

    private fun generateBerserkerRage(): ShortArray {
        // Ferocious low brass-like surge growl for Final Surge / Raging Heart
        val count = (sampleRate * 0.28f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = sin(p * PI).toFloat()
            val sub = sin(2.0 * PI * (92.0 + 48.0 * p) * t) * 0.56
            val grit = sin(2.0 * PI * 184.0 * t) * 0.28 + (Random.nextFloat() * 2f - 1f) * 0.20
            (kotlin.math.tanh((sub + grit) * 1.45).toFloat() * env * Short.MAX_VALUE * 0.76f).toInt().toShort()
        }
    }

    private fun generateBerserkerStrike(): ShortArray {
        // Crisp aggressive fast slash-rend impact
        val count = (sampleRate * 0.11f).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toFloat() / count
            val env = exp(-p * 8.2).toFloat()
            val bite = sin(2.0 * PI * (240.0 - 110.0 * p) * t) * 0.52
            val tear = (Random.nextFloat() * 2f - 1f) * 0.36 * exp(-p * 9.0)
            (kotlin.math.tanh((bite + tear) * 1.25).toFloat() * env * Short.MAX_VALUE * 0.68f).toInt().toShort()
        }
    }

    companion object {
        private const val MAX_ACTIVE_VOICES = SoftwareAudioMixer.DEFAULT_MAX_VOICES
        private const val CHUNK_SAMPLES = SoftwareAudioMixer.DEFAULT_CHUNK_SAMPLES
        private const val MAX_ZERO_WRITE_RETRIES = SoftwareAudioMixer.DEFAULT_MAX_ZERO_WRITE_RETRIES
        private const val ZERO_WRITE_WAIT_MS = 2L
        private const val TRACK_BACKOFF_WAIT_MAX_MS = 250L
        private const val DEFAULT_MIN_BUFFER_BYTES = 4096
        private const val TRACK_RETRY_BACKOFF_NS = 1_000_000_000L
        private const val DUCK_VOLUME_SCALE = 0.35f

        private const val HIT_COOLDOWN_NS = 55_000_000L
        private const val XP_COOLDOWN_NS = 48_000_000L
        private const val KILL_COOLDOWN_NS = 65_000_000L
        private const val SLASH_COOLDOWN_NS = 75_000_000L
        private const val WEAPON_COOLDOWN_NS = 80_000_000L
        private const val BOSS_CUE_COOLDOWN_NS = 120_000_000L
        private const val BUTTON_COOLDOWN_NS = 50_000_000L
    }
}
