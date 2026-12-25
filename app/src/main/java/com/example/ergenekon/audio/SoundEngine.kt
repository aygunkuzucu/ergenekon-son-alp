package com.example.ergenekon.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight synthesized retro pixel-art SFX engine.
 * Generates short PCM waveforms in memory so zero external audio files are needed.
 */
class SoundEngine(initialEnabled: Boolean = true) {

    @Volatile
    var isEnabled: Boolean = initialEnabled

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    private val slashSamples: ShortArray by lazy { generateSlash() }
    private val hitSamples: ShortArray by lazy { generateHit() }
    private val killSamples: ShortArray by lazy { generateKill() }
    private val xpSamples: ShortArray by lazy { generateXpChime() }
    private val hurtSamples: ShortArray by lazy { generateHurt() }
    private val levelUpSamples: ShortArray by lazy { generateLevelUpHorn() }
    private val buttonSamples: ShortArray by lazy { generateButtonClick() }

    private var lastXpPlayMs = 0L
    private var lastHitPlayMs = 0L

    fun playSlash() {
        if (!isEnabled) return
        playAsync(slashSamples, volume = 0.28f)
    }

    fun playHit() {
        if (!isEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastHitPlayMs < 55L) return
        lastHitPlayMs = now
        playAsync(hitSamples, volume = 0.24f)
    }

    fun playKill() {
        if (!isEnabled) return
        playAsync(killSamples, volume = 0.26f)
    }

    fun playXp() {
        if (!isEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastXpPlayMs < 48L) return
        lastXpPlayMs = now
        playAsync(xpSamples, volume = 0.22f)
    }

    fun playHurt() {
        if (!isEnabled) return
        playAsync(hurtSamples, volume = 0.36f)
    }

    fun playLevelUp() {
        if (!isEnabled) return
        playAsync(levelUpSamples, volume = 0.36f)
    }

    fun playButton() {
        if (!isEnabled) return
        playAsync(buttonSamples, volume = 0.22f)
    }

    private fun playAsync(pcm: ShortArray, volume: Float) {
        scope.launch {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(volume)
                track.play()
                val durationMs = (pcm.size * 1000L / sampleRate) + 40L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            }
        }
    }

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
}
