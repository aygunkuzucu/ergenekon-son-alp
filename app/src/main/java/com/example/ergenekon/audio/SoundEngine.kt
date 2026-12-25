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
    fun playStageClear() {}
    fun setMusicContext(inBattle: Boolean) {}
    fun pause()
    fun resume()
    fun release()
}

/**
 * Centralized reusable synthesized SFX & BGM engine for ERGENEKON – SON ALP.
 *
 * Keeps all original synthesized retro waveforms while eliminating per-event
 * AudioTrack allocation and Thread.sleep() blocking. Each SFX pre-allocates
 * reusable MODE_STATIC AudioTrack voice(s) that are reset and replayed via
 * stop() + reloadStaticData() + play() on a single lightweight audio executor.
 * Background music uses a seamless synthesized Turkic pentatonic loop with
 * independent toggle control.
 */
class SoundEngine(
    initialEnabled: Boolean = true,
    initialMusicEnabled: Boolean = true,
) : SoundPlayer {

    @Volatile
    override var isEnabled: Boolean = initialEnabled

    @Volatile
    override var isMusicEnabled: Boolean = initialMusicEnabled
        set(value) {
            if (field == value) return
            field = value
            submitSafe { syncMusicState() }
        }

    @Volatile
    private var inBattleMusic: Boolean = false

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

    private val musicAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
    private val slashVoices by lazy { createVoicePool(generateSlash(), volume = 0.30f, voiceCount = 2) }
    private val hitVoices by lazy { createVoicePool(generateHit(), volume = 0.28f, voiceCount = 2) }
    private val critHitVoices by lazy { createVoicePool(generateCritHit(), volume = 0.36f, voiceCount = 2) }
    private val killVoices by lazy { createVoicePool(generateKill(), volume = 0.28f, voiceCount = 2) }
    private val xpVoices by lazy { createVoicePool(generateXpChime(), volume = 0.22f, voiceCount = 2) }
    private val hurtVoices by lazy { createVoicePool(generateHurt(), volume = 0.38f, voiceCount = 1) }
    private val levelUpVoices by lazy { createVoicePool(generateLevelUpHorn(), volume = 0.38f, voiceCount = 1) }
    private val buttonVoices by lazy { createVoicePool(generateButtonClick(), volume = 0.22f, voiceCount = 1) }
    private val arrowLaunchVoices by lazy { createVoicePool(generateArrowLaunch(), volume = 0.24f, voiceCount = 2) }
    private val arrowImpactVoices by lazy { createVoicePool(generateArrowImpact(), volume = 0.22f, voiceCount = 2) }
    private val lightningVoices by lazy { createVoicePool(generateLightning(), volume = 0.30f, voiceCount = 2) }
    private val spectralVoices by lazy { createVoicePool(generateSpectralChain(), volume = 0.24f, voiceCount = 1) }
    private val axeImpactVoices by lazy { createVoicePool(generateAxeImpact(), volume = 0.34f, voiceCount = 2) }
    private val chestOpenVoices by lazy { createVoicePool(generateChestOpen(), volume = 0.36f, voiceCount = 1) }
    private val evolutionVoices by lazy { createVoicePool(generateEvolutionFanfare(), volume = 0.42f, voiceCount = 1) }
    private val comboVoices by lazy { createVoicePool(generateComboMilestone(), volume = 0.38f, voiceCount = 1) }
    private val bossHornVoices by lazy { createVoicePool(generateBossHorn(), volume = 0.48f, voiceCount = 1) }
    private val stageClearVoices by lazy { createVoicePool(generateStageClearFanfare(), volume = 0.44f, voiceCount = 1) }

    // Seamless looping ancient Turkic steppe background music tracks
    private var menuMusicTrack: AudioTrack? = null
    private var battleMusicTrack: AudioTrack? = null
    private var musicPrepared = false

    private val initializedPools = ArrayList<VoicePool>(18)

    @Volatile private var lastXpPlayNs = 0L
    @Volatile private var lastHitPlayNs = 0L
    @Volatile private var lastCritPlayNs = 0L
    @Volatile private var lastArrowImpactNs = 0L

    init {
        // Warm up tracks on background audio thread so first gameplay action has zero stutter
        submitSafe {
            slashVoices
            hitVoices
            critHitVoices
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
            comboVoices
            bossHornVoices
            stageClearVoices
            prepareMusicTracks()
            syncMusicState()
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

    override fun playCritHit() {
        if (!canPlay()) return
        val now = System.nanoTime()
        if (now - lastCritPlayNs < HIT_COOLDOWN_NS) return
        lastCritPlayNs = now
        submitSafe { critHitVoices.playNext() }
    }

    override fun playComboMilestone(tier: Int) {
        if (!canPlay()) return
        submitSafe { comboVoices.playNext() }
    }

    override fun playBossHorn() {
        if (!canPlay()) return
        submitSafe { bossHornVoices.playNext() }
    }

    override fun playStageClear() {
        if (!canPlay()) return
        submitSafe { stageClearVoices.playNext() }
    }

    override fun setMusicContext(inBattle: Boolean) {
        if (inBattleMusic == inBattle) return
        inBattleMusic = inBattle
        submitSafe { syncMusicState() }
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
            pauseMusicTrack(menuMusicTrack)
            pauseMusicTrack(battleMusicTrack)
        }
    }

    override fun resume() {
        isPaused.set(false)
        submitSafe { syncMusicState() }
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
                releaseMusicTrack(menuMusicTrack)
                releaseMusicTrack(battleMusicTrack)
                menuMusicTrack = null
                battleMusicTrack = null
            }
            audioExecutor.shutdown()
        }
    }

    private fun prepareMusicTracks() {
        if (musicPrepared) return
        musicPrepared = true
        menuMusicTrack = createLoopingMusicTrack(generateEpicSteppeMusic(inBattle = false), volume = 0.34f)
        battleMusicTrack = createLoopingMusicTrack(generateEpicSteppeMusic(inBattle = true), volume = 0.38f)
    }

    private fun createLoopingMusicTrack(pcm: ShortArray, volume: Float): AudioTrack? = runCatching {
        AudioTrack.Builder()
            .setAudioAttributes(musicAttributes)
            .setAudioFormat(audioFormat)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
            .also { t ->
                t.write(pcm, 0, pcm.size)
                t.setLoopPoints(0, pcm.size, -1)
                t.setVolume(volume)
            }
    }.getOrNull()

    private fun syncMusicState() {
        if (!musicPrepared || isReleased.get()) return
        val shouldPlay = isMusicEnabled && !isPaused.get()
        if (!shouldPlay) {
            pauseMusicTrack(menuMusicTrack)
            pauseMusicTrack(battleMusicTrack)
            return
        }
        val active = if (inBattleMusic) battleMusicTrack else menuMusicTrack
        val inactive = if (inBattleMusic) menuMusicTrack else battleMusicTrack
        pauseMusicTrack(inactive)
        if (active != null && active.state == AudioTrack.STATE_INITIALIZED) {
            runCatching {
                if (active.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    active.play()
                }
            }
        }
    }

    private fun pauseMusicTrack(track: AudioTrack?) {
        if (track == null || track.state != AudioTrack.STATE_INITIALIZED) return
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
            }
        }
    }

    private fun releaseMusicTrack(track: AudioTrack?) {
        if (track == null) return
        runCatching {
            if (track.state == AudioTrack.STATE_INITIALIZED &&
                track.playState == AudioTrack.PLAYSTATE_PLAYING
            ) {
                track.stop()
            }
            track.release()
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

    /**
     * Synthesizes a lush, royalty-free 16-second epic Turkic steppe soundtrack loop.
     * Features:
     *  - Warm detuned bowed string drone (yaylı tanbur / cello fifths)
     *  - Karplus-Strong physically modeled plucked kopuz / dombra strings
     *  - Expressive ney flute (menu) or heroic kemençe lead (battle) with vibrato & portamento
     *  - Deep war davul, bendir rim slaps & shaker rhythm (battle)
     *  - Mountain-valley multi-tap echo delay + warm soft-clipping limiter
     */
    private fun generateEpicSteppeMusic(inBattle: Boolean): ShortArray {
        val durationSec = 16.0
        val total = (sampleRate * durationSec).toInt()
        val dry = FloatArray(total)
        val rng = Random(if (inBattle) 1453 else 1071)

        // 1. Expressive D minor / Dorian heroic melodies (32 half-second beats for menu, 64 quarter-second beats for battle)
        val menuLead = floatArrayOf(
            293.66f, 0f, 349.23f, 392.00f, 440.00f, 440.00f, 392.00f, 0f,
            349.23f, 329.63f, 293.66f, 0f, 261.63f, 293.66f, 329.63f, 0f,
            440.00f, 0f, 523.25f, 440.00f, 392.00f, 349.23f, 392.00f, 0f,
            349.23f, 329.63f, 293.66f, 329.63f, 293.66f, 293.66f, 0f, 0f,
        )
        val menuPlucks = floatArrayOf(
            146.83f, 220.00f, 293.66f, 220.00f, 174.61f, 220.00f, 261.63f, 220.00f,
            130.81f, 196.00f, 261.63f, 196.00f, 146.83f, 220.00f, 293.66f, 220.00f,
            174.61f, 261.63f, 349.23f, 261.63f, 196.00f, 246.94f, 293.66f, 246.94f,
            164.81f, 220.00f, 329.63f, 220.00f, 146.83f, 220.00f, 293.66f, 220.00f,
        )

        val battleLead = floatArrayOf(
            293.66f, 0f, 293.66f, 349.23f, 392.00f, 0f, 440.00f, 0f,
            523.25f, 0f, 440.00f, 392.00f, 349.23f, 0f, 392.00f, 0f,
            440.00f, 0f, 440.00f, 523.25f, 587.33f, 0f, 523.25f, 440.00f,
            392.00f, 0f, 349.23f, 329.63f, 293.66f, 0f, 0f, 0f,
            587.33f, 0f, 523.25f, 440.00f, 392.00f, 0f, 440.00f, 523.25f,
            587.33f, 0f, 659.25f, 587.33f, 523.25f, 0f, 440.00f, 0f,
            349.23f, 0f, 392.00f, 440.00f, 523.25f, 440.00f, 392.00f, 349.23f,
            329.63f, 0f, 349.23f, 329.63f, 293.66f, 0f, 0f, 0f,
        )
        val battleBassRoots = floatArrayOf(
            73.42f, 73.42f, 87.31f, 98.00f, 110.00f, 110.00f, 87.31f, 82.41f,
        ) // 2 sec per chord bar

        // Layer A: Bowed string drone (warm D2/A2/root pad moving smoothly across bars)
        val barLen = total / 8
        var lpState = 0f
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            val barIdx = (i / barLen).coerceAtMost(7)
            val root = if (inBattle) battleBassRoots[barIdx].toDouble() else {
                when (barIdx) {
                    0, 3, 7 -> 73.42
                    1, 4 -> 87.31
                    2 -> 65.41
                    5 -> 98.00
                    else -> 82.41
                }
            }
            val fifth = root * 1.4983
            val oct = root * 2.0
            val swell = 0.78f + 0.22f * sin(2.0 * PI * 0.125 * t).toFloat()
            val sawLike =
                sin(2.0 * PI * root * t) * 0.42 +
                    sin(2.0 * PI * (root * 1.003) * t) * 0.20 +
                    sin(2.0 * PI * fifth * t) * 0.24 +
                    sin(2.0 * PI * oct * t) * 0.12 +
                    sin(2.0 * PI * (root * 3.0) * t) * 0.05
            // Gentle one-pole low-pass filter for silky bowed warmth
            lpState += (sawLike.toFloat() - lpState) * (if (inBattle) 0.18f else 0.12f)
            dry[i] += lpState * swell * (if (inBattle) 0.26f else 0.34f)
        }

        // Layer B: Karplus-Strong plucked kopuz / dombra strings
        if (inBattle) {
            val sixteenthLen = total / 64
            for (s in 0 until 64) {
                val barIdx = (s / 8).coerceAtMost(7)
                val root = battleBassRoots[barIdx] * 2f
                val freq = when (s % 4) {
                    0 -> root
                    2 -> root * 1.5f
                    3 -> root * 1.2f
                    else -> if (s % 8 == 1) root else 0f
                }
                if (freq > 0f) {
                    val accent = when (s % 4) {
                        0 -> 0.30f
                        2 -> 0.21f
                        3 -> 0.18f
                        else -> 0.12f
                    }
                    mixKarplusPluck(dry, s * sixteenthLen, (sixteenthLen * 2.2f).toInt(), freq, accent, 0.992f, rng)
                }
            }
        } else {
            val pluckStep = total / menuPlucks.size
            for (s in menuPlucks.indices) {
                mixKarplusPluck(dry, s * pluckStep, (pluckStep * 3.0f).toInt(), menuPlucks[s], 0.24f, 0.995f, rng)
            }
        }

        // Layer C: Expressive lead melody (ney flute in menu, heroic kemençe in battle)
        val leadNotes = if (inBattle) battleLead else menuLead
        val leadStep = total / leadNotes.size
        var prevFreq = leadNotes.firstOrNull { it > 0f } ?: 293.66f
        for (idx in leadNotes.indices) {
            val freq = leadNotes[idx]
            if (freq <= 0f) continue
            // Hold into following rests for lush legato phrasing
            var holdSteps = 1
            while (idx + holdSteps < leadNotes.size && leadNotes[idx + holdSteps] == 0f && holdSteps < 2) {
                holdSteps++
            }
            val start = idx * leadStep
            val len = (holdSteps * leadStep).coerceAtMost(total - start)
            val glideStart = prevFreq
            prevFreq = freq
            for (j in 0 until len) {
                val p = j.toFloat() / len
                val t = (start + j).toDouble() / sampleRate
                val glide = (j.toFloat() / (sampleRate * 0.032f)).coerceIn(0f, 1f)
                val baseF = glideStart + (freq - glideStart) * glide
                val vib = sin(2.0 * PI * (if (inBattle) 5.6 else 4.8) * t) *
                    (if (inBattle) 2.2 else 1.8) * (p.coerceAtMost(0.35f) / 0.35f)
                val curF = (baseF + vib).coerceAtLeast(60.0)
                val env = when {
                    p < 0.07f -> p / 0.07f
                    p > 0.78f -> ((1f - p) / 0.22f).coerceAtLeast(0f)
                    else -> 1f
                }
                val tone = if (inBattle) {
                    // Rich bowed kemençe timbre
                    (sin(2.0 * PI * curF * t) * 0.56 +
                        sin(2.0 * PI * curF * 2.0 * t) * 0.26 +
                        sin(2.0 * PI * curF * 3.0 * t) * 0.12 +
                        sin(2.0 * PI * curF * 4.0 * t) * 0.05).toFloat()
                } else {
                    // Airy haunting ney flute with gentle breath noise
                    val breath = (rng.nextFloat() * 2f - 1f) * 0.06f * (1f - p * 0.5f)
                    (sin(2.0 * PI * curF * t) * 0.72 +
                        sin(2.0 * PI * curF * 2.0 * t) * 0.16).toFloat() + breath
                }
                dry[start + j] += tone * env * (if (inBattle) 0.25f else 0.28f)
            }
        }

        // Layer D: Epic war davul, bendir slaps & metallic shaker pulse
        val beatLen = if (inBattle) total / 64 else total / 16
        val beatCount = if (inBattle) 64 else 16
        for (b in 0 until beatCount) {
            val start = b * beatLen
            if (inBattle) {
                // Driving epic 8-beat war drum groove
                when (b % 8) {
                    0, 3, 6 -> mixDavulHit(dry, start, (beatLen * 1.4f).toInt(), 96f, 40f, 0.42f, rng, snappy = false)
                    4 -> mixDavulHit(dry, start, (beatLen * 1.1f).toInt(), 135f, 58f, 0.36f, rng, snappy = true)
                    2, 7 -> mixBendirRim(dry, start, (beatLen * 0.55f).toInt(), 0.20f, rng)
                    else -> Unit
                }
                // Crisp subtle shaker on every upbeat
                if (b % 2 == 1) {
                    mixShaker(dry, start, (beatLen * 0.35f).toInt(), 0.09f, rng)
                }
            } else if (b % 4 == 0 || b % 4 == 2) {
                mixDavulHit(dry, start, (beatLen * 0.85f).toInt(), 76f, 38f, 0.18f, rng, snappy = false)
            }
        }

        // Layer E: Valley multi-tap echo delay for cinematic depth + smooth soft limiter + seamless crossfade
        val delay1 = (sampleRate * 0.375f).toInt()
        val delay2 = (sampleRate * 0.625f).toInt()
        val out = ShortArray(total)
        for (i in 0 until total) {
            val i1 = (i - delay1 + total) % total
            val i2 = (i - delay2 + total) % total
            val wet = dry[i] + dry[i1] * (if (inBattle) 0.18f else 0.28f) + dry[i2] * (if (inBattle) 0.10f else 0.17f)
            val loopFade = when {
                i < 660 -> i / 660f
                i > total - 660 -> (total - i) / 660f
                else -> 1f
            }
            val warmLimited = kotlin.math.tanh(wet.toDouble() * 1.15).toFloat() * loopFade * (if (inBattle) 0.78f else 0.70f)
            out[i] = (warmLimited.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun mixKarplusPluck(
        buffer: FloatArray,
        start: Int,
        length: Int,
        freq: Float,
        gain: Float,
        decay: Float,
        rng: Random,
    ) {
        if (start >= buffer.size || freq <= 40f) return
        val period = (sampleRate / freq).toInt().coerceIn(8, 1024)
        val ring = FloatArray(period) { rng.nextFloat() * 2f - 1f }
        // Smooth initial burst slightly so it sounds like a warm wooden kopuz pick
        for (k in 1 until period) {
            ring[k] = 0.55f * ring[k] + 0.45f * ring[k - 1]
        }
        var idx = 0
        val end = (start + length).coerceAtMost(buffer.size)
        for (i in start until end) {
            val cur = ring[idx]
            val next = ring[(idx + 1) % period]
            ring[idx] = (cur + next) * 0.5f * decay
            buffer[i] += cur * gain
            idx = (idx + 1) % period
        }
    }

    private fun mixDavulHit(
        buffer: FloatArray,
        start: Int,
        length: Int,
        fStart: Float,
        fEnd: Float,
        gain: Float,
        rng: Random,
        snappy: Boolean,
    ) {
        val end = (start + length).coerceAtMost(buffer.size)
        var phase = 0.0
        for (i in start until end) {
            val t = (i - start).toFloat() / sampleRate
            val p = (i - start).toFloat() / length.coerceAtLeast(1)
            val freq = fEnd + (fStart - fEnd) * exp(-t * 22.0).toFloat()
            phase += 2.0 * PI * freq / sampleRate
            val body = sin(phase).toFloat() * exp(-t * (if (snappy) 11.0 else 7.5)).toFloat()
            val attackNoise = (rng.nextFloat() * 2f - 1f) *
                exp(-t * (if (snappy) 32.0 else 48.0)).toFloat() * (if (snappy) 0.42f else 0.16f)
            buffer[i] += (body + attackNoise) * gain * (1f - p * 0.25f)
        }
    }

    private fun mixBendirRim(buffer: FloatArray, start: Int, length: Int, gain: Float, rng: Random) {
        val end = (start + length).coerceAtMost(buffer.size)
        for (i in start until end) {
            val t = (i - start).toFloat() / sampleRate
            val env = exp(-t * 28.0).toFloat()
            val tone = sin(2.0 * PI * 320.0 * t).toFloat() * 0.45f
            val snap = (rng.nextFloat() * 2f - 1f) * 0.55f
            buffer[i] += (tone + snap) * env * gain
        }
    }

    private fun mixShaker(buffer: FloatArray, start: Int, length: Int, gain: Float, rng: Random) {
        val end = (start + length).coerceAtMost(buffer.size)
        var prev = 0f
        for (i in start until end) {
            val p = (i - start).toFloat() / length.coerceAtLeast(1)
            val env = sin(p * PI).toFloat() * (1f - p * 0.4f)
            val white = rng.nextFloat() * 2f - 1f
            val hp = white - prev
            prev = white
            buffer[i] += hp * env * gain
        }
    }

    companion object {
        private const val HIT_COOLDOWN_NS = 55_000_000L
        private const val XP_COOLDOWN_NS = 48_000_000L
    }
}
