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
 * Centralized reusable synthesized SFX engine for ERGENEKON – SON ALP.
 *
 * Keeps all original short synthesized retro SFX while eliminating per-event
 * AudioTrack allocation and Thread.sleep() blocking. Each SFX pre-allocates
 * reusable MODE_STATIC AudioTrack voice(s) that are reset and replayed via
 * stop() + reloadStaticData() + play() on a single lightweight audio executor.
 * Looping synthesized background music has been removed per player feedback.
 */
class SoundEngine(
    initialEnabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") initialMusicEnabled: Boolean = false,
) : SoundPlayer {

    @Volatile
    override var isEnabled: Boolean = initialEnabled

    override var isMusicEnabled: Boolean
        get() = false
        set(_) {}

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
    private val bossChargeWarnVoices by lazy { createVoicePool(generateBossChargeWarn(), volume = 0.36f, voiceCount = 1) }
    private val bossChargeImpactVoices by lazy { createVoicePool(generateBossChargeImpact(), volume = 0.44f, voiceCount = 1) }
    private val bossShockwaveVoices by lazy { createVoicePool(generateBossShockwave(), volume = 0.46f, voiceCount = 1) }
    private val bossPounceVoices by lazy { createVoicePool(generateBossPounce(), volume = 0.40f, voiceCount = 1) }
    private val bossPhaseShiftVoices by lazy { createVoicePool(generateBossPhaseShift(), volume = 0.48f, voiceCount = 1) }
    private val bossDefeatVoices by lazy { createVoicePool(generateBossDefeat(), volume = 0.50f, voiceCount = 1) }
    private val stageClearVoices by lazy { createVoicePool(generateStageClearFanfare(), volume = 0.44f, voiceCount = 1) }
    private val shieldStrikeVoices by lazy { createVoicePool(generateShieldStrike(), volume = 0.42f, voiceCount = 1) }
    private val eagleShotVoices by lazy { createVoicePool(generateEagleShot(), volume = 0.36f, voiceCount = 1) }
    private val spiritCircleVoices by lazy { createVoicePool(generateSpiritCircle(), volume = 0.34f, voiceCount = 1) }
    private val bloodRushVoices by lazy { createVoicePool(generateBloodRush(), volume = 0.38f, voiceCount = 1) }
    private val warriorHeavyHitVoices by lazy { createVoicePool(generateWarriorHeavyHit(), volume = 0.34f, voiceCount = 2) }
    private val shamanShieldVoices by lazy { createVoicePool(generateShamanShield(), volume = 0.34f, voiceCount = 1) }
    private val berserkerRageVoices by lazy { createVoicePool(generateBerserkerRage(), volume = 0.40f, voiceCount = 1) }
    private val berserkerStrikeVoices by lazy { createVoicePool(generateBerserkerStrike(), volume = 0.32f, voiceCount = 2) }

    private val initializedPools = ArrayList<VoicePool>(32)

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
            bossChargeWarnVoices
            bossChargeImpactVoices
            bossShockwaveVoices
            bossPounceVoices
            bossPhaseShiftVoices
            bossDefeatVoices
            stageClearVoices
            shieldStrikeVoices
            eagleShotVoices
            spiritCircleVoices
            bloodRushVoices
            warriorHeavyHitVoices
            shamanShieldVoices
            berserkerRageVoices
            berserkerStrikeVoices
        }
    }

    override fun playSlash() {
        if (!canPlay() || !acquireCooldown(SLASH_COOLDOWN_NS, lastSlashPlayNs) { lastSlashPlayNs = it }) return
        submitSafe { slashVoices.playNext() }
    }

    override fun playHit() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastHitPlayNs) { lastHitPlayNs = it }) return
        submitSafe { hitVoices.playNext() }
    }

    override fun playCritHit() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastCritPlayNs) { lastCritPlayNs = it }) return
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

    override fun playBossChargeWarn() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBossChargeWarnNs) { lastBossChargeWarnNs = it }) return
        submitSafe { bossChargeWarnVoices.playNext() }
    }

    override fun playBossChargeImpact() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBossChargeImpactNs) { lastBossChargeImpactNs = it }) return
        submitSafe { bossChargeImpactVoices.playNext() }
    }

    override fun playBossShockwave() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBossShockwaveNs) { lastBossShockwaveNs = it }) return
        submitSafe { bossShockwaveVoices.playNext() }
    }

    override fun playBossPounce() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBossPounceNs) { lastBossPounceNs = it }) return
        submitSafe { bossPounceVoices.playNext() }
    }

    override fun playBossPhaseShift() {
        if (!canPlay()) return
        submitSafe { bossPhaseShiftVoices.playNext() }
    }

    override fun playBossDefeat() {
        if (!canPlay()) return
        submitSafe { bossDefeatVoices.playNext() }
    }

    override fun playShieldStrike() {
        if (!canPlay()) return
        submitSafe { shieldStrikeVoices.playNext() }
    }

    override fun playEagleShot() {
        if (!canPlay()) return
        submitSafe { eagleShotVoices.playNext() }
    }

    override fun playSpiritCircle() {
        if (!canPlay()) return
        submitSafe { spiritCircleVoices.playNext() }
    }

    override fun playBloodRush() {
        if (!canPlay()) return
        submitSafe { bloodRushVoices.playNext() }
    }

    override fun playWarriorHeavyHit() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastWarriorHeavyHitNs) { lastWarriorHeavyHitNs = it }) return
        submitSafe { warriorHeavyHitVoices.playNext() }
    }

    override fun playShamanShield() {
        if (!canPlay()) return
        submitSafe { shamanShieldVoices.playNext() }
    }

    override fun playBerserkerRage() {
        if (!canPlay() || !acquireCooldown(BOSS_CUE_COOLDOWN_NS, lastBerserkerRageNs) { lastBerserkerRageNs = it }) return
        submitSafe { berserkerRageVoices.playNext() }
    }

    override fun playBerserkerStrike() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastBerserkerStrikeNs) { lastBerserkerStrikeNs = it }) return
        submitSafe { berserkerStrikeVoices.playNext() }
    }

    override fun playStageClear() {
        if (!canPlay()) return
        submitSafe { stageClearVoices.playNext() }
    }

    override fun setMusicContext(inBattle: Boolean) {
        inBattleMusic = inBattle
    }

    override fun playKill() {
        if (!canPlay() || !acquireCooldown(KILL_COOLDOWN_NS, lastKillPlayNs) { lastKillPlayNs = it }) return
        submitSafe { killVoices.playNext() }
    }

    override fun playXp() {
        if (!canPlay() || !acquireCooldown(XP_COOLDOWN_NS, lastXpPlayNs) { lastXpPlayNs = it }) return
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
        if (!canPlay() || !acquireCooldown(BUTTON_COOLDOWN_NS, lastButtonPlayNs) { lastButtonPlayNs = it }) return
        submitSafe { buttonVoices.playNext() }
    }

    override fun playArrowLaunch() {
        if (!canPlay() || !acquireCooldown(WEAPON_COOLDOWN_NS, lastArrowLaunchNs) { lastArrowLaunchNs = it }) return
        submitSafe { arrowLaunchVoices.playNext() }
    }

    override fun playArrowImpact() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastArrowImpactNs) { lastArrowImpactNs = it }) return
        submitSafe { arrowImpactVoices.playNext() }
    }

    override fun playLightning() {
        if (!canPlay() || !acquireCooldown(WEAPON_COOLDOWN_NS, lastLightningNs) { lastLightningNs = it }) return
        submitSafe { lightningVoices.playNext() }
    }

    override fun playSpectralChain() {
        if (!canPlay() || !acquireCooldown(WEAPON_COOLDOWN_NS, lastSpectralNs) { lastSpectralNs = it }) return
        submitSafe { spectralVoices.playNext() }
    }

    override fun playAxeImpact() {
        if (!canPlay() || !acquireCooldown(HIT_COOLDOWN_NS, lastAxeImpactNs) { lastAxeImpactNs = it }) return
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
        private const val HIT_COOLDOWN_NS = 55_000_000L
        private const val XP_COOLDOWN_NS = 48_000_000L
        private const val KILL_COOLDOWN_NS = 65_000_000L
        private const val SLASH_COOLDOWN_NS = 75_000_000L
        private const val WEAPON_COOLDOWN_NS = 80_000_000L
        private const val BOSS_CUE_COOLDOWN_NS = 120_000_000L
        private const val BUTTON_COOLDOWN_NS = 50_000_000L
    }
}
