package com.example.ergenekon.engine

import androidx.compose.runtime.Immutable
import com.example.ergenekon.audio.AudioDiagnosticsSnapshot

/**
 * Primitive, allocation-free frame-time tracker updated inside the existing
 * VSync simulation callback.
 */
class FrameTimeStats {
    var lastFrameMs: Float = 0f
        private set
    var avgFrameMs: Float = 0f
        private set
    var worstFrameMs: Float = 0f
        private set
    var sampleCount: Long = 0L
        private set

    fun recordFrameSeconds(rawDtSeconds: Float) {
        if (!rawDtSeconds.isFinite() || rawDtSeconds <= 0f) return
        val ms = (rawDtSeconds * 1000f).coerceAtMost(1000f)
        lastFrameMs = ms
        if (sampleCount == 0L) {
            avgFrameMs = ms
            worstFrameMs = ms
        } else {
            avgFrameMs += (ms - avgFrameMs) * 0.08f
            if (ms > worstFrameMs) worstFrameMs = ms
        }
        sampleCount++
    }

    fun reset() {
        lastFrameMs = 0f
        avgFrameMs = 0f
        worstFrameMs = 0f
        sampleCount = 0L
    }
}

@Immutable
data class PoolUsageSnapshot(
    val active: Int,
    val capacity: Int,
)

/**
 * On-demand diagnostic snapshot combining audio runtime health, object pool
 * utilization, and frame-time statistics. Never constructed per frame.
 */
@Immutable
data class RuntimeDiagnosticsSnapshot(
    val audio: AudioDiagnosticsSnapshot,
    val enemies: PoolUsageSnapshot,
    val gems: PoolUsageSnapshot,
    val particles: PoolUsageSnapshot,
    val damageTexts: PoolUsageSnapshot,
    val impactRings: PoolUsageSnapshot,
    val projectiles: PoolUsageSnapshot,
    val lightnings: PoolUsageSnapshot,
    val shockwaves: PoolUsageSnapshot,
    val spectralChains: PoolUsageSnapshot,
    val chests: PoolUsageSnapshot,
    val mapChests: PoolUsageSnapshot,
    val lastFrameMs: Float,
    val avgFrameMs: Float,
    val worstFrameMs: Float,
) {
    fun toCompactReport(): String = buildString(384) {
        appendLine("AUDIO: track=${audio.activeTrackCount} init=${audio.audioTrackInitialized} state=${audio.audioTrackStateCode} thr=${audio.mixerThreadAlive}")
        appendLine("ROUTE: ${audio.audioRoute} | resets=${audio.routeResetCount} | duck=${audio.isDucked}")
        appendLine("FOCUS: ${audio.audioFocusState} sess=${audio.focusSessionActive} gen=${audio.currentActiveFocusGeneration} rx=${audio.lastCallbackGenerationReceived} rej=${audio.lastCallbackGenerationRejected} repl=${audio.sessionReplacementCount} obs=${audio.obsoleteSessionCallbackCount} req=${audio.focusRequestCount} deny=${audio.focusDenialCount} stale=${audio.staleCallbackRejectedCount}")
        appendLine("VOICES: ${audio.activeVoiceCount}/${audio.maxVoiceCapacity} | DROPPED: ${audio.droppedSoundCount}")
        appendLine("WRITES: err=${audio.writeErrorCount} part=${audio.partialWriteCount} zero=${audio.zeroWriteRetryCount} rec=${audio.trackRecreationCount} fail=${audio.trackCreationFailureCount} lastErr=${audio.lastAudioErrorCode}")
        appendLine("HOOKS: focus=${audio.focusListenerRegistered} noisy=${audio.routeReceiverRegistered} devCb=${audio.deviceCallbackRegistered}")
        appendLine(
            "POOLS: E=${enemies.active}/${enemies.capacity} P=${projectiles.active}/${projectiles.capacity} " +
                "Pt=${particles.active}/${particles.capacity} D=${damageTexts.active}/${damageTexts.capacity}"
        )
        appendLine(
            "FX: G=${gems.active}/${gems.capacity} R=${impactRings.active}/${impactRings.capacity} " +
                "L=${lightnings.active}/${lightnings.capacity} S=${shockwaves.active}/${shockwaves.capacity} " +
                "C=${spectralChains.active}/${spectralChains.capacity} Ch=${chests.active}/${chests.capacity} MCh=${mapChests.active}/${mapChests.capacity}"
        )
        append("FRAME ms: last=${"%.1f".format(lastFrameMs)} avg=${"%.1f".format(avgFrameMs)} worst=${"%.1f".format(worstFrameMs)}")
    }
}
