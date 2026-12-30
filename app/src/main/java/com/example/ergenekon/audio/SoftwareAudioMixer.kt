package com.example.ergenekon.audio

/**
 * Priority tiers for fixed-slot voice replacement in [SoftwareAudioMixer].
 * Higher-priority combat/boss/progression cues are protected from being cut off
 * by frequent low-priority impact or pickup sounds.
 */
enum class SoundPriority(val level: Int) {
    LOW(0),
    NORMAL(1),
    HIGH(2),
    CRITICAL(3),
}

/**
 * Outcome of a single non-allocating write attempt from [SoftwareAudioMixer]
 * to an [AudioSampleSink].
 */
enum class WriteStepResult {
    IDLE,
    WROTE_PARTIAL,
    WROTE_COMPLETE,
    RETRY_ZERO,
    ERROR_DROPPED,
    ZERO_RETRY_EXHAUSTED,
    STALE_FLUSH_IGNORED,
}

/**
 * Minimal hardware/test seam matching `AudioTrack.write(short[], int, int, int)`.
 */
fun interface AudioSampleSink {
    fun write(buffer: ShortArray, offset: Int, count: Int): Int
}

/**
 * Fixed-buffer, zero-per-chunk-allocation 8-voice software PCM mixer.
 *
 * Thread-safety contract:
 * - State mutation methods ([enqueue], [mixNextChunkIfNeeded], [commitWriteResult],
 *   [flushPendingOnly], [flushPendingAndVoices], etc.) must be called under the
 *   caller's lock.
 * - [AudioSampleSink.write] may run outside the lock on the single audio thread;
 *   [flushGeneration] prevents stale write completions from corrupting post-pause
 *   or post-flush mixer state, and [mixBuffer] is never overwritten while
 *   [pendingRemaining] > 0.
 */
class SoftwareAudioMixer(
    val maxVoices: Int = DEFAULT_MAX_VOICES,
    val chunkSamples: Int = DEFAULT_CHUNK_SAMPLES,
    val maxZeroWriteRetries: Int = DEFAULT_MAX_ZERO_WRITE_RETRIES,
) {
    init {
        require(maxVoices > 0) { "maxVoices must be > 0" }
        require(chunkSamples > 0) { "chunkSamples must be > 0" }
        require(maxZeroWriteRetries > 0) { "maxZeroWriteRetries must be > 0" }
    }

    private val voices = Array(maxVoices) { ActiveVoice() }
    private val accumBuffer = IntArray(chunkSamples)
    private val mixBuffer = ShortArray(chunkSamples)
    private var voiceSeq = 0L

    var pendingOffset: Int = 0
        private set
    var pendingRemaining: Int = 0
        private set
    var zeroWriteCount: Int = 0
        private set
    var flushGeneration: Int = 0
        private set
    var partialWriteCount: Int = 0
        private set
    var zeroWriteRetryCount: Int = 0
        private set
    var errorWriteCount: Int = 0
        private set
    var droppedSoundCount: Int = 0
        private set
    var outputVolumeScale: Float = 1f
        private set

    fun setOutputVolumeScale(scale: Float) {
        outputVolumeScale = if (scale.isFinite()) scale.coerceIn(0f, 1f) else 1f
    }

    fun hasActiveVoices(): Boolean {
        for (i in voices.indices) {
            if (voices[i].active) return true
        }
        return false
    }

    fun hasPendingSamples(): Boolean = pendingRemaining > 0

    fun activeVoiceCount(): Int {
        var count = 0
        for (i in voices.indices) {
            if (voices[i].active) count++
        }
        return count
    }

    fun voiceBufferCapacity(): Int = voices.size

    fun mixBufferCapacity(): Int = mixBuffer.size

    /**
     * Enqueues a clip into an inactive slot or replaces the lowest-priority
     * (tie-broken by oldest) active slot. Returns false if the clip is invalid
     * or strictly lower priority than all currently playing voices.
     */
    fun enqueue(
        pcm: ShortArray,
        volume: Float,
        priority: SoundPriority = SoundPriority.NORMAL,
    ): Boolean {
        if (pcm.isEmpty() || !volume.isFinite() || volume <= 0f) {
            droppedSoundCount++
            return false
        }

        var freeSlot: ActiveVoice? = null
        var victim: ActiveVoice = voices[0]
        for (i in voices.indices) {
            val v = voices[i]
            if (!v.active) {
                freeSlot = v
                break
            }
            if (v.priority.level < victim.priority.level ||
                (v.priority.level == victim.priority.level && v.startSeq < victim.startSeq)
            ) {
                victim = v
            }
        }

        val target = if (freeSlot != null) {
            freeSlot
        } else {
            if (priority.level < victim.priority.level) {
                droppedSoundCount++
                return false
            }
            droppedSoundCount++
            victim
        }

        target.pcm = pcm
        target.position = 0
        target.volume = volume
        target.priority = priority
        target.startSeq = ++voiceSeq
        target.active = true
        return true
    }

    /**
     * Ensures [mixBuffer] holds a pending chunk ready to write.
     * NEVER overwrites [mixBuffer] if unwritten samples remain ([pendingRemaining] > 0).
     */
    fun mixNextChunkIfNeeded(): Boolean {
        if (pendingRemaining > 0) return true

        var anyActive = false
        for (i in 0 until chunkSamples) {
            accumBuffer[i] = 0
        }
        for (vIdx in voices.indices) {
            val v = voices[vIdx]
            if (!v.active) continue
            val pcm = v.pcm
            if (pcm == null || v.position >= pcm.size) {
                v.clear()
                continue
            }
            anyActive = true
            val vol = v.volume * outputVolumeScale
            var pos = v.position
            val remaining = pcm.size - pos
            val count = if (remaining < chunkSamples) remaining else chunkSamples
            for (i in 0 until count) {
                accumBuffer[i] += (pcm[pos + i] * vol).toInt()
            }
            pos += count
            if (pos >= pcm.size) {
                v.clear()
            } else {
                v.position = pos
            }
        }
        if (!anyActive) return false

        for (i in 0 until chunkSamples) {
            val sample = accumBuffer[i]
            mixBuffer[i] = when {
                sample > Short.MAX_VALUE -> Short.MAX_VALUE
                sample < Short.MIN_VALUE -> Short.MIN_VALUE
                else -> sample.toShort()
            }
        }
        pendingOffset = 0
        pendingRemaining = chunkSamples
        zeroWriteCount = 0
        return true
    }

    fun snapshotPendingOffset(): Int = pendingOffset
    fun snapshotPendingRemaining(): Int = pendingRemaining
    fun snapshotFlushGeneration(): Int = flushGeneration
    fun internalMixBuffer(): ShortArray = mixBuffer

    /**
     * Applies the result of writing from the previously snapshotted
     * `(generation, offset, remaining)` tuple without overwriting concurrent flushes.
     */
    fun commitWriteResult(
        generation: Int,
        requestedCount: Int,
        written: Int,
    ): WriteStepResult {
        if (generation != flushGeneration) {
            return WriteStepResult.STALE_FLUSH_IGNORED
        }
        if (pendingRemaining <= 0 || requestedCount <= 0) {
            return WriteStepResult.IDLE
        }
        if (written < 0) {
            errorWriteCount++
            droppedSoundCount++
            flushPendingOnly()
            return WriteStepResult.ERROR_DROPPED
        }
        if (written == 0) {
            zeroWriteCount++
            zeroWriteRetryCount++
            return if (zeroWriteCount >= maxZeroWriteRetries) {
                droppedSoundCount++
                flushPendingOnly()
                WriteStepResult.ZERO_RETRY_EXHAUSTED
            } else {
                WriteStepResult.RETRY_ZERO
            }
        }

        val safeWritten = written.coerceAtMost(pendingRemaining)
        pendingOffset += safeWritten
        pendingRemaining -= safeWritten
        zeroWriteCount = 0
        if (pendingRemaining == 0) {
            pendingOffset = 0
            return WriteStepResult.WROTE_COMPLETE
        }
        partialWriteCount++
        return WriteStepResult.WROTE_PARTIAL
    }

    /**
     * Deterministic single-step helper for unit tests: mixes only if no pending
     * samples exist, then attempts one write against [sink].
     */
    fun stepOnceForTest(sink: AudioSampleSink): WriteStepResult {
        if (!mixNextChunkIfNeeded()) return WriteStepResult.IDLE
        val gen = flushGeneration
        val offset = pendingOffset
        val remaining = pendingRemaining
        val written = sink.write(mixBuffer, offset, remaining)
        return commitWriteResult(gen, remaining, written)
    }

    fun peekSample(index: Int): Short = mixBuffer[index]

    fun flushPendingOnly() {
        flushGeneration++
        pendingOffset = 0
        pendingRemaining = 0
        zeroWriteCount = 0
    }

    fun flushPendingAndVoices() {
        flushGeneration++
        for (i in voices.indices) {
            if (voices[i].active) {
                droppedSoundCount++
            }
            voices[i].clear()
        }
        pendingOffset = 0
        pendingRemaining = 0
        zeroWriteCount = 0
    }

    private class ActiveVoice {
        var pcm: ShortArray? = null
        var position: Int = 0
        var volume: Float = 1f
        var priority: SoundPriority = SoundPriority.NORMAL
        var startSeq: Long = 0L
        var active: Boolean = false

        fun clear() {
            pcm = null
            position = 0
            volume = 1f
            priority = SoundPriority.NORMAL
            startSeq = 0L
            active = false
        }
    }

    companion object {
        const val DEFAULT_MAX_VOICES = 8
        const val DEFAULT_CHUNK_SAMPLES = 512
        const val DEFAULT_MAX_ZERO_WRITE_RETRIES = 8
    }
}
