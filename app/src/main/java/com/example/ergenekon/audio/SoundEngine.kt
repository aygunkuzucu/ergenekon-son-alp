package com.example.ergenekon.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Decoupled sound interface so GameEngine can run deterministically in headless unit tests.
 */
interface SoundPlayer {
    var isEnabled: Boolean
    fun playSlash()
    fun playHit()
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
    fun pause()
    fun resume()
    fun release()
}

/**
 * Centralized reusable synthesized SFX engine for ERGENEKON – SON ALP.
 *
 * Keeps all original synthesized retro waveforms while eliminating per-event
 * AudioTrack allocation and Thread.sleep() blocking. Each SFX pre-allocates
 * reusable MODE_STATIC AudioTrack voice(s) that are reset and replayed via
 * stop() + reloadStaticData() + play() on a single lightweight audio executor.
 */
class SoundEngine(initialEnabled: Boolean = true) : SoundPlayer {

    @Volatile
    override var isEnabled: Boolean = initialEnabled

    private val isReleased = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)
    private val sampleRate = 22050

    private val audioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ergenekon-audio").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }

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

    // Reusable voice pools per sound effect (pre-loaded static PCM buffers)
    private val slashVoices by lazy { createVoicePool(generateSlash(), volume = 0.28f, voiceCount = 2) }
    private val hitVoices by lazy { createVoicePool(generateHit(), volume = 0.24f, voiceCount = 2) }
    private val killVoices by lazy { createVoicePool(generateKill(), volume = 0.26f, voiceCount = 2) }
    private val xpVoices by lazy { createVoicePool(generateXpChime(), volume = 0.22f, voiceCount = 2) }
    private val hurtVoices by lazy { createVoicePool(generateHurt(), volume = 0.36f, voiceCount = 1) }
    private val levelUpVoices by lazy { createVoicePool(generateLevelUpHorn(), volume = 0.36f, voiceCount = 1) }
    private val buttonVoices by lazy { createVoicePool(generateButtonClick(), volume = 0.22f, voiceCount = 1) }
    private val arrowLaunchVoices by lazy { createVoicePool(generateArrowLaunch(), volume = 0.24f, voiceCount = 2) }
    private val arrowImpactVoices by lazy { createVoicePool(generateArrowImpact(), volume = 0.20f, voiceCount = 2) }
    private val lightningVoices by lazy { createVoicePool(generateLightning(), volume = 0.28f, voiceCount = 2) }
    private val spectralVoices by lazy { createVoicePool(generateSpectralChain(), volume = 0.24f, voiceCount = 1) }
    private val axeImpactVoices by lazy { createVoicePool(generateAxeImpact(), volume = 0.32f, voiceCount = 2) }
    private val chestOpenVoices by lazy { createVoicePool(generateChestOpen(), volume = 0.36f, voiceCount = 1) }
    private val evolutionVoices by lazy { createVoicePool(generateEvolutionFanfare(), volume = 0.42f, voiceCount = 1) }

    private val initializedPools = ArrayList<VoicePool>(14)

    @Volatile private var lastXpPlayNs = 0L
    @Volatile private var lastHitPlayNs = 0L
    @Volatile private var lastArrowImpactNs = 0L

    init {
        // Warm up tracks on background audio thread so first gameplay action has zero stutter
        submitSafe {
            slashVoices
            hitVoices
            killVoices
            xpVoices
            hurtVoices
            levelUpVoices
            buttonVoices
            arrowLaunchVoices
            arrowImpactVoices
            lightningVoices
            spectralVoices
            axeImpactVoices
            chestOpenVoices
            evolutionVoices
        }
    }

    override fun playSlash() {
        if (!canPlay()) return
        submitSafe { slashVoices.playNext() }
    }

    override fun playHit() {
        if (!canPlay()) return
        val now = System.nanoTime()
        if (now - lastHitPlayNs < HIT_COOLDOWN_NS) return
        lastHitPlayNs = now
        submitSafe { hitVoices.playNext() }
    }

    override fun playKill() {
        if (!canPlay()) return
        submitSafe { killVoices.playNext() }
    }

    override fun playXp() {
        if (!canPlay()) return
        val now = System.nanoTime()
        if (now - lastXpPlayNs < XP_COOLDOWN_NS) return
        lastXpPlayNs = now
        submitSafe { xpVoices.playNext() }
    }

    override fun playHurt() {
        if (!canPlay()) return
        submitSafe { hurtVoices.playNext() }
    }

    override fun playLevelUp() {
        if (!canPlay()) return
        submitSafe { levelUpVoices.playNext() }
    }

    override fun playButton() {
        if (!canPlay()) return
        submitSafe { buttonVoices.playNext() }
    }

    override fun playArrowLaunch() {
        if (!canPlay()) return
        submitSafe { arrowLaunchVoices.playNext() }
    }

    override fun playArrowImpact() {
        if (!canPlay()) return
        val now = System.nanoTime()
        if (now - lastArrowImpactNs < HIT_COOLDOWN_NS) return
        lastArrowImpactNs = now
        submitSafe { arrowImpactVoices.playNext() }
    }

    override fun playLightning() {
        if (!canPlay()) return
        submitSafe { lightningVoices.playNext() }
    }

    override fun playSpectralChain() {
        if (!canPlay()) return
        submitSafe { spectralVoices.playNext() }
    }

    override fun playAxeImpact() {
        if (!canPlay()) return
        submitSafe { axeImpactVoices.playNext() }
    }

    override fun playChestOpen() {
        if (!canPlay()) return
        submitSafe { chestOpenVoices.playNext() }
    }

    override fun playEvolution() {
        if (!canPlay()) return
        submitSafe { evolutionVoices.playNext() }
    }

    override fun pause() {
        isPaused.set(true)
        submitSafe {
            for (i in initializedPools.indices) {
                initializedPools[i].stopAll()
            }
        }
    }

    override fun resume() {
        isPaused.set(false)
    }

    override fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        isPaused.set(true)
        runCatching {
            audioExecutor.execute {
                for (i in initializedPools.indices) {
                    initializedPools[i].releaseAll()
                }
                initializedPools.clear()
            }
            audioExecutor.shutdown()
        }
    }

    private fun canPlay(): Boolean = isEnabled && !isPaused.get() && !isReleased.get()

    private fun submitSafe(block: () -> Unit) {
        if (isReleased.get()) return
        runCatching {
            audioExecutor.execute {
                if (isReleased.get()) return@execute
                runCatching(block)
            }
        }
    }

    private fun createVoicePool(pcm: ShortArray, volume: Float, voiceCount: Int): VoicePool {
        val tracks = ArrayList<AudioTrack?>(voiceCount)
        for (i in 0 until voiceCount) {
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(audioAttributes)
                    .setAudioFormat(audioFormat)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                    .also { t ->
                        t.write(pcm, 0, pcm.size)
                        t.setVolume(volume)
                    }
            }.getOrNull()
            tracks.add(track)
        }
        return VoicePool(tracks).also { initializedPools.add(it) }
    }

    private class VoicePool(private val tracks: List<AudioTrack?>) {
        private var nextIndex = 0

        fun playNext() {
            if (tracks.isEmpty()) return
            val track = tracks[nextIndex]
            nextIndex = (nextIndex + 1) % tracks.size
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) return
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.reloadStaticData()
                track.play()
            }
        }

        fun stopAll() {
            for (i in tracks.indices) {
                val track = tracks[i] ?: continue
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    runCatching {
                        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            track.stop()
                        }
                    }
                }
            }
        }

        fun releaseAll() {
            for (i in tracks.indices) {
                val track = tracks[i] ?: continue
                runCatching {
                    if (track.state == AudioTrack.STATE_INITIALIZED &&
                        track.playState == AudioTrack.PLAYSTATE_PLAYING
                    ) {
                        track.stop()
                    }
                    track.release()
                }
            }
        }
    }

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

    companion object {
        private const val HIT_COOLDOWN_NS = 55_000_000L
        private const val XP_COOLDOWN_NS = 48_000_000L
    }
}
