package com.example.ergenekon.engine.boss

/**
 * Reusable boss combat phase definitions.
 * Demir Kurt uses all three distinct phases with unique attack pools & aggression scaling.
 */
enum class BossPhase(val number: Int, val hpThreshold: Float) {
    PHASE_1_IRON_HUNTER(1, 1.00f),
    PHASE_2_BLOOD_MOON(2, 0.70f),
    PHASE_3_ANCIENT_FURY(3, 0.35f),
}

enum class BossAttackType {
    NONE,
    CHARGE,
    SHOCKWAVE,
    POUNCE,
}

enum class BossAttackState {
    IDLE,
    TELEGRAPH,
    ACTIVE,
    RECOVERY,
}

enum class BossProfile {
    DEMIR_KURT,
    STANDARD_STAGE_BOSS,
}

/**
 * Configurable parameters for a single boss attack pattern.
 * Keeps all durations, hitboxes, speeds, and damages out of simulation logic.
 */
data class BossAttackConfig(
    val telegraphDuration: Float,
    val activeDuration: Float,
    val recoveryDuration: Float,
    val cooldown: Float,
    val damage: Float,
    val radius: Float,
    val range: Float = 0f,
    val speed: Float = 0f,
)

/**
 * Central tunable configuration for Demir Kurt (Stage 1 Boss: IRON WOLF).
 * All world measurements use virtual game pixels (px).
 */
object DemirKurtConfig {
    const val PHASE_2_HP_RATIO = 0.70f
    const val PHASE_3_HP_RATIO = 0.35f
    const val PHASE_BANNER_DURATION_SEC = 2.4f

    const val INITIAL_ATTACK_DELAY_SEC = 1.6f
    const val BASE_MOVE_SPEED = 94f
    const val PHASE_2_SPEED_MULT = 1.18f
    const val PHASE_3_SPEED_MULT = 1.34f

    // Controlled crowd-control resistances so weapons/passives remain meaningful without trivializing the boss
    const val KNOCKBACK_RESISTANCE = 0.14f
    const val SLOW_RESISTANCE = 0.50f // 50% of incoming slow strength applies

    // Phase 1+: Locked forward lunge attack
    val CHARGE_CONFIG = BossAttackConfig(
        telegraphDuration = 0.85f,
        activeDuration = 0.48f,
        recoveryDuration = 0.90f,
        cooldown = 4.2f,
        damage = 22f,
        radius = 42f,     // Half-width of charge corridor + wolf body
        range = 330f,     // Telegraph corridor visual length
        speed = 610f,     // Fast dash speed along locked direction
    )
    const val CHARGE_COOLDOWN_PHASE_2 = 3.1f
    const val CHARGE_COOLDOWN_PHASE_3 = 2.4f
    const val CHARGE_LOCK_EARLY_RATIO = 0.82f // Locks direction slightly before lunge for fair counterplay

    // Phase 2+: Expanding radial shockwave slam
    val SHOCKWAVE_CONFIG = BossAttackConfig(
        telegraphDuration = 0.95f,
        activeDuration = 0.42f,
        recoveryDuration = 1.05f,
        cooldown = 6.2f,
        damage = 26f,
        radius = 185f,    // Maximum ring blast radius (fairly dodgeable)
        range = 185f,
    )
    const val SHOCKWAVE_COOLDOWN_PHASE_3 = 4.8f
    const val SHOCKWAVE_RING_THICKNESS = 28f

    // Phase 3: High leap / pounce to marked ground impact zone
    val POUNCE_CONFIG = BossAttackConfig(
        telegraphDuration = 0.95f,
        activeDuration = 0.36f, // Mid-air leap travel time
        recoveryDuration = 1.15f,
        cooldown = 6.6f,
        damage = 32f,
        radius = 122f,    // Exact match between ground warning reticle and AoE damage zone
        range = 360f,     // Maximum leap target clamp distance
    )
    const val POUNCE_MAX_JUMP_HEIGHT = 118f
    const val POUNCE_TRIGGER_MIN_DIST = 90f

    // Minimum distance where telegraph lane tracks during wind-up before locking
    const val MIN_DIR_LENGTH = 0.001f

    // Maximum active boss instances allowed per stage
    const val MAX_ACTIVE_BOSSES = 1

    // Capped VFX particle bursts emitted by boss attacks
    const val PARTICLES_PHASE_SHIFT = 28
    const val PARTICLES_CHARGE_IMPACT = 16
    const val PARTICLES_SHOCKWAVE = 24
    const val PARTICLES_POUNCE_IMPACT = 26
}

/**
 * Reusable pre-allocated state for the boss's active attack telegraph & hitbox.
 * Mutated in place every tick to eliminate per-frame allocations.
 */
class BossAttackSnapshot {
    var type: BossAttackType = BossAttackType.NONE
    var state: BossAttackState = BossAttackState.IDLE
    var timer: Float = 0f
    var duration: Float = 0f
    var dirX: Float = 1f
    var dirY: Float = 0f
    var directionLocked: Boolean = false
    var originX: Float = 0f
    var originY: Float = 0f
    var targetX: Float = 0f
    var targetY: Float = 0f
    var currentRadius: Float = 0f
    var maxRadius: Float = 0f
    var laneHalfWidth: Float = 0f
    var laneLength: Float = 0f
    var jumpHeight: Float = 0f
    var hasHitPlayer: Boolean = false
    var impactTriggered: Boolean = false

    val progress: Float
        get() = if (duration > 0f) (timer / duration).coerceIn(0f, 1f) else 0f

    fun clear() {
        type = BossAttackType.NONE
        state = BossAttackState.IDLE
        timer = 0f
        duration = 0f
        dirX = 1f
        dirY = 0f
        directionLocked = false
        originX = 0f
        originY = 0f
        targetX = 0f
        targetY = 0f
        currentRadius = 0f
        maxRadius = 0f
        laneHalfWidth = 0f
        laneLength = 0f
        jumpHeight = 0f
        hasHitPlayer = false
        impactTriggered = false
    }
}

/**
 * Read-only callbacks invoked by BossController so simulation stays decoupled
 * from Android audio, Compose UI, and GameEngine pool internals.
 */
interface BossCallbacks {
    fun onPhaseTransition(phase: BossPhase, x: Float, y: Float) {}
    fun onChargeTelegraph(x: Float, y: Float, dirX: Float, dirY: Float) {}
    fun onChargeStart(x: Float, y: Float, dirX: Float, dirY: Float) {}
    fun onChargeImpact(x: Float, y: Float) {}
    fun onShockwaveTelegraph(x: Float, y: Float, radius: Float) {}
    fun onShockwaveDetonate(x: Float, y: Float, radius: Float) {}
    fun onPounceTelegraph(targetX: Float, targetY: Float, radius: Float) {}
    fun onPounceLaunch(x: Float, y: Float) {}
    fun onPounceLand(x: Float, y: Float, radius: Float) {}
    fun onBossHitPlayer(damage: Float, hitX: Float, hitY: Float) {}
    fun onBossDefeated(x: Float, y: Float) {}
    fun onScreenShake(amount: Float) {}
}
