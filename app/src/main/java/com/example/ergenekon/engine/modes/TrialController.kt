package com.example.ergenekon.engine.modes

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.curses.RegionCurseCatalog

/**
 * Pure, deterministic controller for Ataların Sınavı (Ancestors' Trials).
 * Combines trial rules + selected difficulty tier with hard safety caps so
 * multi-curse and high-tier trials remain tough yet fair. Zero per-frame allocations.
 */
class TrialController {

    var activeTrial: TrialDefinition? = null
        private set
    var activeDifficulty: TrialDifficulty = TrialDifficulty.STANDARD
        private set

    var elapsedSeconds: Float = 0f
        private set
    var kills: Int = 0
        private set
    var eliteKills: Int = 0
        private set
    var bossSpawned: Boolean = false
        private set
    var bossDefeated: Boolean = false
        private set
    var completed: Boolean = false
        private set
    var failed: Boolean = false
        private set

    // Precomputed combined modifiers for zero-allocation hot-loop queries
    var enemyHpMultiplier: Float = 1f
        private set
    var enemyDamageMultiplier: Float = 1f
        private set
    var enemySpeedMultiplier: Float = 1f
        private set
    var eliteIntervalMultiplier: Float = 1f
        private set
    var healMultiplier: Float = 1f
        private set
    var hazardDamageMultiplier: Float = 1f
        private set
    var hazardIntervalMultiplier: Float = 1f
        private set
    var spawnsShadowZones: Boolean = false
        private set

    val isActive: Boolean get() = activeTrial != null && !completed && !failed

    fun start(trialId: TrialId, difficulty: TrialDifficulty = TrialDifficulty.STANDARD) {
        val def = TrialCatalog.get(trialId)
        activeTrial = def
        activeDifficulty = difficulty
        elapsedSeconds = 0f
        kills = 0
        eliteKills = 0
        bossSpawned = false
        bossDefeated = false
        completed = false
        failed = false

        var curseDmg = 1f
        var curseSpd = 1f
        var curseRegen = 1f
        var shadowZones = false
        for (i in def.combinedCurses.indices) {
            val curse = RegionCurseCatalog.get(def.combinedCurses[i])
            curseDmg *= curse.enemyDamageMultiplier
            curseSpd *= curse.enemySpeedMultiplier
            curseRegen *= curse.regenMultiplier
            if (curse.spawnsShadowZones) shadowZones = true
        }

        enemyHpMultiplier = (def.enemyHpMult * difficulty.hpMult).coerceIn(1f, MAX_TRIAL_HP_MULT)
        enemyDamageMultiplier = (def.enemyDmgMult * difficulty.dmgMult * curseDmg).coerceIn(1f, MAX_TRIAL_DMG_MULT)
        enemySpeedMultiplier = (def.enemySpeedMult * difficulty.speedMult * curseSpd).coerceIn(1f, MAX_TRIAL_SPD_MULT)
        eliteIntervalMultiplier = def.eliteIntervalMult.coerceIn(0.30f, 1f)
        healMultiplier = (def.healMultiplier * curseRegen).coerceIn(MIN_TRIAL_HEAL_MULT, 1f)
        hazardDamageMultiplier = (def.hazardDamageMult * difficulty.dmgMult.coerceAtMost(1.25f)).coerceIn(1f, 2.0f)
        hazardIntervalMultiplier = def.hazardIntervalMult.coerceIn(0.55f, 1f)
        spawnsShadowZones = shadowZones
    }

    fun clear() {
        activeTrial = null
        activeDifficulty = TrialDifficulty.STANDARD
        elapsedSeconds = 0f
        kills = 0
        eliteKills = 0
        bossSpawned = false
        bossDefeated = false
        completed = false
        failed = false
        enemyHpMultiplier = 1f
        enemyDamageMultiplier = 1f
        enemySpeedMultiplier = 1f
        eliteIntervalMultiplier = 1f
        healMultiplier = 1f
        hazardDamageMultiplier = 1f
        hazardIntervalMultiplier = 1f
        spawnsShadowZones = false
    }

    fun update(rawDt: Float) {
        if (!isActive || !rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_DELTA_SECONDS)
        elapsedSeconds += dt
        evaluateCompletion()
    }

    fun recordKills(killsDelta: Int, eliteKillsDelta: Int) {
        if (!isActive) return
        if (killsDelta > 0) kills += killsDelta
        if (eliteKillsDelta > 0) eliteKills += eliteKillsDelta
        evaluateCompletion()
    }

    fun shouldSpawnBoss(): Boolean {
        val def = activeTrial ?: return false
        if (!def.requiresBossDefeat || bossSpawned || completed || failed) return false
        return arePreBossTargetsMet(def)
    }

    fun markBossSpawned() {
        if (activeTrial != null) {
            bossSpawned = true
        }
    }

    fun markBossDefeated() {
        if (!isActive) return
        bossDefeated = true
        evaluateCompletion()
    }

    fun markFailed() {
        if (activeTrial == null || completed) return
        failed = true
    }

    private fun arePreBossTargetsMet(def: TrialDefinition): Boolean =
        kills >= def.targetKills &&
            eliteKills >= def.targetElites &&
            elapsedSeconds >= def.targetSurviveSeconds.toFloat()

    private fun evaluateCompletion() {
        val def = activeTrial ?: return
        if (failed || completed) return
        val preMet = arePreBossTargetsMet(def)
        if (preMet && (!def.requiresBossDefeat || bossDefeated)) {
            completed = true
        }
    }

    fun buildProgressSnapshot(): TrialProgressSnapshot? {
        val def = activeTrial ?: return null
        return TrialProgressSnapshot(
            trialId = def.id,
            difficulty = activeDifficulty,
            kills = kills,
            killTarget = def.targetKills,
            elites = eliteKills,
            eliteTarget = def.targetElites,
            elapsedSeconds = elapsedSeconds.toInt(),
            surviveTargetSeconds = def.targetSurviveSeconds,
            bossRequired = def.requiresBossDefeat,
            bossSpawned = bossSpawned,
            bossDefeated = bossDefeated,
        )
    }

    companion object {
        const val MAX_TRIAL_HP_MULT = 2.8f
        const val MAX_TRIAL_DMG_MULT = 2.3f
        const val MAX_TRIAL_SPD_MULT = 1.45f
        const val MIN_TRIAL_HEAL_MULT = 0.35f
    }
}
