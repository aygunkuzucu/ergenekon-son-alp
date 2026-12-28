package com.example.ergenekon.engine.modes

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.model.RegionId

/**
 * Deterministic, allocation-free difficulty director for Sonsuz Hayatta Kalma (Endless Survival).
 *
 * Guarantees:
 * - Smooth, predictable wave progression with bounded HP/damage/speed/spawn multipliers
 * - Controlled elite waves every 3 waves with warning banners
 * - Boss milestones every 5 waves cycling through all 8 campaign bosses with safe scaling caps
 * - Strict active enemy pool caps honoring GameConfig.MAX_ACTIVE_ENEMIES
 * - Complete freeze when not stepped (paused/overlayed) and clean reset on restart
 */
class EndlessDirector {

    var active: Boolean = false
        private set

    var currentWave: Int = 1
        private set
    var waveElapsed: Float = 0f
        private set
    var totalElapsed: Float = 0f
        private set

    var eliteWaveActive: Boolean = false
        private set
    var eliteWarningTimer: Float = 0f
        private set

    var bossMilestonePending: Boolean = false
        private set
    var bossMilestoneActive: Boolean = false
        private set
    var bossMilestoneBannerTimer: Float = 0f
        private set
    var recoveryBannerTimer: Float = 0f
        private set
    var nextBossWave: Int = BOSS_MILESTONE_INTERVAL_WAVES
        private set
    var bossCycleIndex: Int = 0
        private set

    var bossesDefeated: Int = 0
        private set
    var elitesDefeated: Int = 0
        private set

    val waveProgress: Float
        get() = (waveElapsed / WAVE_DURATION_SEC).coerceIn(0f, 1f)

    val enemyHpMultiplier: Float
        get() = (1f + (currentWave - 1) * HP_SCALE_PER_WAVE)
            .coerceIn(1f, MAX_ENEMY_HP_MULT)

    val enemyDamageMultiplier: Float
        get() = (1f + (currentWave - 1) * DMG_SCALE_PER_WAVE)
            .coerceIn(1f, MAX_ENEMY_DMG_MULT)

    val enemySpeedMultiplier: Float
        get() = (1f + (currentWave - 1) * SPEED_SCALE_PER_WAVE)
            .coerceIn(1f, MAX_ENEMY_SPEED_MULT)

    val spawnIntervalMultiplier: Float
        get() = (1f - (currentWave - 1) * SPAWN_ACCEL_PER_WAVE)
            .coerceIn(MIN_SPAWN_INTERVAL_MULT, 1f)

    val eliteIntervalSec: Float
        get() {
            val base = (BASE_ELITE_INTERVAL_SEC - (currentWave - 1) * 0.75f)
                .coerceIn(MIN_ELITE_INTERVAL_SEC, BASE_ELITE_INTERVAL_SEC)
            return if (eliteWaveActive) (base * 0.55f).coerceAtLeast(MIN_ELITE_WAVE_INTERVAL_SEC) else base
        }

    val bossHpScaleMultiplier: Float
        get() {
            val bossIndex = bossesDefeated.coerceAtLeast(0)
            return (1f + bossIndex * BOSS_HP_SCALE_PER_MILESTONE)
                .coerceIn(1f, MAX_BOSS_HP_MULT)
        }

    val bossDamageScaleMultiplier: Float
        get() {
            val bossIndex = bossesDefeated.coerceAtLeast(0)
            return (1f + bossIndex * BOSS_DMG_SCALE_PER_MILESTONE)
                .coerceIn(1f, MAX_BOSS_DMG_MULT)
        }

    fun start() {
        reset()
        active = true
    }

    fun reset() {
        active = false
        currentWave = 1
        waveElapsed = 0f
        totalElapsed = 0f
        eliteWaveActive = false
        eliteWarningTimer = 0f
        bossMilestonePending = false
        bossMilestoneActive = false
        bossMilestoneBannerTimer = 0f
        recoveryBannerTimer = 0f
        nextBossWave = BOSS_MILESTONE_INTERVAL_WAVES
        bossCycleIndex = 0
        bossesDefeated = 0
        elitesDefeated = 0
    }

    fun update(rawDt: Float) {
        if (!active || !rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_DELTA_SECONDS)

        totalElapsed += dt
        waveElapsed += dt

        if (eliteWarningTimer > 0f) {
            eliteWarningTimer = (eliteWarningTimer - dt).coerceAtLeast(0f)
        }
        if (bossMilestoneBannerTimer > 0f) {
            bossMilestoneBannerTimer = (bossMilestoneBannerTimer - dt).coerceAtLeast(0f)
        }
        if (recoveryBannerTimer > 0f) {
            recoveryBannerTimer = (recoveryBannerTimer - dt).coerceAtLeast(0f)
        }

        while (waveElapsed >= WAVE_DURATION_SEC) {
            waveElapsed -= WAVE_DURATION_SEC
            currentWave++
            onEnterWave(currentWave)
        }
    }

    private fun onEnterWave(wave: Int) {
        if (wave % ELITE_WAVE_INTERVAL_WAVES == 0) {
            eliteWaveActive = true
            eliteWarningTimer = ELITE_WARNING_DURATION_SEC
        } else {
            eliteWaveActive = false
        }

        if (wave >= nextBossWave && !bossMilestoneActive) {
            bossMilestonePending = true
            bossMilestoneBannerTimer = BOSS_BANNER_DURATION_SEC
        }
    }

    fun consumePendingBossMilestoneRegion(): RegionId? {
        if (!active || !bossMilestonePending || bossMilestoneActive) return null
        bossMilestonePending = false
        bossMilestoneActive = true
        val regions = RegionId.entries
        val region = regions[bossCycleIndex % regions.size]
        bossCycleIndex++
        nextBossWave = (currentWave + BOSS_MILESTONE_INTERVAL_WAVES)
        return region
    }

    /**
     * Marks the active milestone boss defeated and returns true if a recovery heal pulse
     * should be awarded to the player.
     */
    fun onBossDefeated(): Boolean {
        if (!active) return false
        bossesDefeated++
        bossMilestoneActive = false
        bossMilestonePending = false
        recoveryBannerTimer = RECOVERY_BANNER_DURATION_SEC
        return true
    }

    fun onEliteDefeated() {
        if (!active) return
        elitesDefeated++
    }

    fun recommendedSpawnCap(bossActive: Boolean): Int {
        if (bossActive) return GameConfig.BOSS_MAX_ESCORT_ENEMIES
        val dynamicCap = BASE_SPAWN_CAP + (currentWave - 1) * SPAWN_CAP_PER_WAVE
        return dynamicCap.coerceIn(BASE_SPAWN_CAP, GameConfig.MAX_ACTIVE_ENEMIES)
    }

    fun regionThemeForCurrentWave(): RegionId {
        val entries = RegionId.entries
        val idx = ((currentWave - 1) / WAVES_PER_THEME_CYCLE) % entries.size
        return entries[idx]
    }

    fun buildHudSnapshot(): EndlessHudSnapshot = EndlessHudSnapshot(
        currentWave = currentWave,
        waveProgress = waveProgress,
        difficultyScale = enemyHpMultiplier,
        eliteWaveActive = eliteWaveActive,
        eliteWarningTimer = eliteWarningTimer,
        bossMilestoneBannerTimer = bossMilestoneBannerTimer,
        recoveryBannerTimer = recoveryBannerTimer,
        bossesDefeated = bossesDefeated,
        nextBossWave = nextBossWave,
    )

    companion object {
        const val WAVE_DURATION_SEC = 30f
        const val ELITE_WAVE_INTERVAL_WAVES = 3
        const val BOSS_MILESTONE_INTERVAL_WAVES = 5
        const val WAVES_PER_THEME_CYCLE = 4

        const val HP_SCALE_PER_WAVE = 0.14f
        const val DMG_SCALE_PER_WAVE = 0.06f
        const val SPEED_SCALE_PER_WAVE = 0.025f
        const val SPAWN_ACCEL_PER_WAVE = 0.03f

        const val MAX_ENEMY_HP_MULT = 5.5f
        const val MAX_ENEMY_DMG_MULT = 2.6f
        const val MAX_ENEMY_SPEED_MULT = 1.38f
        const val MIN_SPAWN_INTERVAL_MULT = 0.55f

        const val BASE_ELITE_INTERVAL_SEC = 22f
        const val MIN_ELITE_INTERVAL_SEC = 8f
        const val MIN_ELITE_WAVE_INTERVAL_SEC = 5f

        const val BOSS_HP_SCALE_PER_MILESTONE = 0.22f
        const val BOSS_DMG_SCALE_PER_MILESTONE = 0.08f
        const val MAX_BOSS_HP_MULT = 3.5f
        const val MAX_BOSS_DMG_MULT = 1.9f

        const val BASE_SPAWN_CAP = 52
        const val SPAWN_CAP_PER_WAVE = 4
        const val RECOVERY_HEAL_RATIO = 0.25f

        const val ELITE_WARNING_DURATION_SEC = 3.2f
        const val BOSS_BANNER_DURATION_SEC = 3.5f
        const val RECOVERY_BANNER_DURATION_SEC = 2.6f
    }
}
