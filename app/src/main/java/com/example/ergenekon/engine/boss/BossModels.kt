package com.example.ergenekon.engine.boss

import com.example.ergenekon.model.EnemyType

/**
 * Reusable boss combat phase definitions shared across all 4 region bosses.
 */
enum class BossPhase(val number: Int, val hpThreshold: Float) {
    PHASE_1_IRON_HUNTER(1, 1.00f),
    PHASE_2_BLOOD_MOON(2, 0.70f),
    PHASE_3_ANCIENT_FURY(3, 0.35f),
}

enum class BossAttackType {
    NONE,
    // Demir Kurt (Region 1)
    CHARGE,
    SHOCKWAVE,
    POUNCE,
    // Buzul Cadısı (Region 2)
    ICE_VOLLEY,
    FROST_BURST,
    ICE_SHIELD,
    // Kızıl Gulyabani (Region 3)
    BURROW_SLAM,
    SUMMON_MINIONS,
    HEAVY_CLEAVE,
    // Erlik Gölgesi (Region 4)
    SUMMON_ECHOES,
    SHADOW_JUDGMENT,
    ECHO_SHIELD,
    // Kor Ejderhası / Cinder Wyrm (Region 5)
    FIRE_BREATH_CONE,
    LAVA_ERUPTION,
    WING_SHOCKWAVE,
    // Bataklık Ana / Swamp Matriarch (Region 6)
    POISON_SPREAD,
    ROOT_IMPRISONMENT,
    SWAMP_SUMMON,
    // Yıldırım Hani / Thunder Khan (Region 7)
    LIGHTNING_STRIKE,
    STORM_LANE,
    STORM_ULTIMATE,
    // Erlik Han / Erlik Khan (Region 8 Final Boss)
    SHADOW_CLONES,
    ARENA_JUDGMENT,
    SPECTRAL_GUARD_SUMMON,
    FINAL_CATACLYSM,
}

enum class BossAttackState {
    IDLE,
    TELEGRAPH,
    ACTIVE,
    RECOVERY,
}

enum class BossProfile {
    DEMIR_KURT,
    BUZUL_CADISI,
    KIZIL_GULYABANI,
    ERLIK_GOLGESI,
    KOR_EJDERHASI,
    BATAKLIK_ANA,
    YILDIRIM_HANI,
    ERLIK_HAN,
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
 * Central tunable configuration for Demir Kurt (Region 1 Boss: IRON WOLF).
 * Preserved verbatim from Phase 3.
 */
object DemirKurtConfig {
    const val PHASE_2_HP_RATIO = 0.70f
    const val PHASE_3_HP_RATIO = 0.35f
    const val PHASE_BANNER_DURATION_SEC = 2.4f

    const val INITIAL_ATTACK_DELAY_SEC = 1.6f
    const val BASE_MOVE_SPEED = 94f
    const val PHASE_2_SPEED_MULT = 1.18f
    const val PHASE_3_SPEED_MULT = 1.34f

    const val KNOCKBACK_RESISTANCE = 0.14f
    const val SLOW_RESISTANCE = 0.50f

    val CHARGE_CONFIG = BossAttackConfig(
        telegraphDuration = 0.85f,
        activeDuration = 0.48f,
        recoveryDuration = 0.90f,
        cooldown = 4.2f,
        damage = 22f,
        radius = 42f,
        range = 330f,
        speed = 610f,
    )
    const val CHARGE_COOLDOWN_PHASE_2 = 3.1f
    const val CHARGE_COOLDOWN_PHASE_3 = 2.4f
    const val CHARGE_LOCK_EARLY_RATIO = 0.62f

    val SHOCKWAVE_CONFIG = BossAttackConfig(
        telegraphDuration = 0.95f,
        activeDuration = 0.42f,
        recoveryDuration = 1.05f,
        cooldown = 6.2f,
        damage = 26f,
        radius = 185f,
        range = 185f,
    )
    const val SHOCKWAVE_COOLDOWN_PHASE_3 = 4.8f
    const val SHOCKWAVE_RING_THICKNESS = 28f

    val POUNCE_CONFIG = BossAttackConfig(
        telegraphDuration = 0.95f,
        activeDuration = 0.36f,
        recoveryDuration = 1.15f,
        cooldown = 6.6f,
        damage = 32f,
        radius = 122f,
        range = 360f,
    )
    const val POUNCE_MAX_JUMP_HEIGHT = 118f
    const val POUNCE_TRIGGER_MIN_DIST = 90f

    const val MIN_DIR_LENGTH = 0.001f
    const val MAX_ACTIVE_BOSSES = 1

    const val PARTICLES_PHASE_SHIFT = 28
    const val PARTICLES_CHARGE_IMPACT = 16
    const val PARTICLES_SHOCKWAVE = 24
    const val PARTICLES_POUNCE_IMPACT = 26
}

/**
 * Region 2 Boss: BUZUL CADISI / FROST WITCH
 * Ranged ice volley, frozen ground zones, telegraphed frost burst, breakable defensive ice shield.
 */
object BuzulCadisiConfig {
    const val BASE_MOVE_SPEED = 78f
    const val PREFERRED_MIN_DIST = 190f
    const val PREFERRED_MAX_DIST = 310f

    val ICE_VOLLEY_CONFIG = BossAttackConfig(
        telegraphDuration = 0.72f,
        activeDuration = 0.24f,
        recoveryDuration = 0.82f,
        cooldown = 3.6f,
        damage = 19f,
        radius = 13f,
        range = 520f,
        speed = 325f,
    )
    const val VOLLEY_SPREAD_RAD = 0.26f

    val FROST_BURST_CONFIG = BossAttackConfig(
        telegraphDuration = 0.96f,
        activeDuration = 0.34f,
        recoveryDuration = 1.0f,
        cooldown = 5.4f,
        damage = 28f,
        radius = 138f,
        range = 340f,
    )
    const val FROZEN_ZONE_DURATION_SEC = 4.4f
    const val FROZEN_ZONE_SLOW_MULT = 0.62f

    val ICE_SHIELD_CONFIG = BossAttackConfig(
        telegraphDuration = 0.60f,
        activeDuration = 0.25f,
        recoveryDuration = 0.70f,
        cooldown = 10.5f,
        damage = 0f,
        radius = 58f,
    )
    const val SHIELD_MAX_HP_RATIO = 0.14f
    const val SHIELD_DURATION_SEC = 6.5f
    const val SHIELD_BREAK_STUN_SEC = 1.75f
}

/**
 * Region 3 Boss: KIZIL GULYABANİ / CRIMSON GHOUL
 * Burrow underground (invulnerable) + reappear slam, wide arc cleave, capped minion summon.
 */
object KizilGulyabaniConfig {
    const val BASE_MOVE_SPEED = 86f
    const val MAX_ACTIVE_MINIONS = 3
    const val MINIONS_PER_SUMMON = 2

    val HEAVY_CLEAVE_CONFIG = BossAttackConfig(
        telegraphDuration = 0.80f,
        activeDuration = 0.28f,
        recoveryDuration = 0.85f,
        cooldown = 3.8f,
        damage = 27f,
        radius = 136f,
        range = 136f,
    )
    const val CLEAVE_ARC_HALF_RAD = 0.95f

    val BURROW_SLAM_CONFIG = BossAttackConfig(
        telegraphDuration = 0.68f,
        activeDuration = 1.15f, // underground travel + lock warning ring
        recoveryDuration = 1.25f, // generous vulnerable recovery window
        cooldown = 6.4f,
        damage = 34f,
        radius = 128f,
        range = 380f,
        speed = 320f,
    )

    val SUMMON_CONFIG = BossAttackConfig(
        telegraphDuration = 0.85f,
        activeDuration = 0.25f,
        recoveryDuration = 0.95f,
        cooldown = 9.2f,
        damage = 0f,
        radius = 110f,
    )
}

/**
 * Region 4 Boss: ERLİK GÖLGESİ / SHADOW OF ERLIK
 * Destructible Spectral Echoes granting controlled invulnerability + marked judgment rings.
 */
object ErlikGolgesiConfig {
    const val BASE_MOVE_SPEED = 82f
    const val MAX_ACTIVE_ECHOES = 2

    val SHADOW_JUDGMENT_CONFIG = BossAttackConfig(
        telegraphDuration = 1.05f,
        activeDuration = 0.36f,
        recoveryDuration = 0.92f,
        cooldown = 4.2f,
        damage = 36f,
        radius = 108f,
        range = 400f,
    )

    val SUMMON_ECHOES_CONFIG = BossAttackConfig(
        telegraphDuration = 0.90f,
        activeDuration = 0.30f,
        recoveryDuration = 0.85f,
        cooldown = 11.5f,
        damage = 0f,
        radius = 135f,
    )
    const val ECHO_BREAK_STUN_SEC = 2.0f
    const val MAX_INVULN_DURATION_SEC = 10.5f
}

/**
 * Region 5 Boss: KOR EJDERHASI / CINDER WYRM
 * Fire breath cone, lava eruption zones, wing-driven fire shockwave, chained finale in P3.
 */
object KorEjderhasiConfig {
    const val BASE_MOVE_SPEED = 88f
    val FIRE_BREATH_CONFIG = BossAttackConfig(
        telegraphDuration = 0.88f,
        activeDuration = 0.55f,
        recoveryDuration = 0.92f,
        cooldown = 3.8f,
        damage = 28f,
        radius = 235f,
        range = 235f,
    )
    const val BREATH_ARC_HALF_RAD = 0.52f
    val LAVA_ERUPTION_CONFIG = BossAttackConfig(
        telegraphDuration = 1.05f,
        activeDuration = 0.45f,
        recoveryDuration = 0.95f,
        cooldown = 5.4f,
        damage = 30f,
        radius = 96f,
        range = 380f,
    )
    val WING_SHOCKWAVE_CONFIG = BossAttackConfig(
        telegraphDuration = 0.92f,
        activeDuration = 0.44f,
        recoveryDuration = 1.0f,
        cooldown = 6.2f,
        damage = 29f,
        radius = 205f,
    )
}

/**
 * Region 6 Boss: BATAKLIK ANA / SWAMP MATRIARCH
 * Poison projectile spread, root imprisonment zones, capped swamp summons, expanding poison pools.
 */
object BataklikAnaConfig {
    const val BASE_MOVE_SPEED = 76f
    const val MAX_SWAMP_SUMMONS = 3
    val POISON_SPREAD_CONFIG = BossAttackConfig(
        telegraphDuration = 0.78f,
        activeDuration = 0.25f,
        recoveryDuration = 0.84f,
        cooldown = 3.6f,
        damage = 24f,
        radius = 14f,
        range = 520f,
        speed = 310f,
    )
    const val VOLLEY_SPREAD_RAD = 0.24f
    val ROOT_IMPRISONMENT_CONFIG = BossAttackConfig(
        telegraphDuration = 1.05f,
        activeDuration = 1.90f,
        recoveryDuration = 0.95f,
        cooldown = 5.6f,
        damage = 26f,
        radius = 104f,
    )
    val SUMMON_CONFIG = BossAttackConfig(
        telegraphDuration = 0.85f,
        activeDuration = 0.25f,
        recoveryDuration = 0.90f,
        cooldown = 9.5f,
        damage = 0f,
        radius = 110f,
    )
    const val POISON_POOL_DURATION_SEC = 4.2f
    const val ROOT_SLOW_MULT = 0.52f
}

/**
 * Region 7 Boss: YILDIRIM HANI / THUNDER KHAN
 * Ground-targeted lightning strikes, sequential lightning lanes, telegraphed storm ultimate.
 */
object YildirimHaniConfig {
    const val BASE_MOVE_SPEED = 94f
    val LIGHTNING_STRIKE_CONFIG = BossAttackConfig(
        telegraphDuration = 0.98f,
        activeDuration = 0.32f,
        recoveryDuration = 0.82f,
        cooldown = 3.6f,
        damage = 30f,
        radius = 86f,
    )
    val STORM_LANE_CONFIG = BossAttackConfig(
        telegraphDuration = 1.05f,
        activeDuration = 0.36f,
        recoveryDuration = 0.92f,
        cooldown = 5.6f,
        damage = 32f,
        radius = 68f,
        range = 420f,
    )
    val STORM_ULTIMATE_CONFIG = BossAttackConfig(
        telegraphDuration = 1.35f,
        activeDuration = 0.45f,
        recoveryDuration = 1.30f,
        cooldown = 8.5f,
        damage = 38f,
        radius = 230f,
    )
    const val CHARGED_ZONE_SLOW_MULT = 0.72f
}

/**
 * Region 8 Final Boss: ERLİK HAN / ERLIK KHAN
 * Shadow clones, arena-wide judgment rings with fair safe zones, capped Abyss Guard summons,
 * and final-phase cataclysm combining earlier mechanics.
 */
object ErlikHanConfig {
    const val BASE_MOVE_SPEED = 92f
    const val MAX_CLONES = 3
    const val MAX_GUARDS = 3
    val ARENA_JUDGMENT_CONFIG = BossAttackConfig(
        telegraphDuration = 1.15f,
        activeDuration = 0.38f,
        recoveryDuration = 0.98f,
        cooldown = 4.0f,
        damage = 36f,
        radius = 104f,
    )
    val CLONE_SUMMON_CONFIG = BossAttackConfig(
        telegraphDuration = 0.90f,
        activeDuration = 0.28f,
        recoveryDuration = 0.85f,
        cooldown = 10.5f,
        damage = 0f,
        radius = 135f,
    )
    val GUARD_SUMMON_CONFIG = BossAttackConfig(
        telegraphDuration = 0.88f,
        activeDuration = 0.28f,
        recoveryDuration = 0.85f,
        cooldown = 11.0f,
        damage = 0f,
        radius = 120f,
    )
    val FINAL_CATACLYSM_CONFIG = BossAttackConfig(
        telegraphDuration = 1.40f,
        activeDuration = 0.50f,
        recoveryDuration = 1.45f,
        cooldown = 7.8f,
        damage = 40f,
        radius = 225f,
    )
    const val MAX_INVULN_DURATION_SEC = 10.0f
    const val CLONE_BREAK_STUN_SEC = 2.0f
}

/**
 * Pre-allocated boss projectile slot (used by Buzul Cadısı ice volleys).
 */
class BossProjectile {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var radius: Float = 12f
    var damage: Float = 18f
    var life: Float = 0f
    var maxLife: Float = 2.2f
    var tintHex: Long = 0xFF7DD3FC

    fun init(
        startX: Float,
        startY: Float,
        velX: Float,
        velY: Float,
        projRadius: Float,
        projDamage: Float,
        duration: Float = 2.2f,
        colorHex: Long = 0xFF7DD3FC,
    ) {
        active = true
        x = startX
        y = startY
        vx = velX
        vy = velY
        radius = projRadius
        damage = projDamage
        life = 0f
        maxLife = duration
        tintHex = colorHex
    }

    fun clear() {
        active = false
        x = 0f
        y = 0f
        vx = 0f
        vy = 0f
        life = 0f
    }
}

enum class BossZoneKind {
    FROZEN_PATCH,
    SHADOW_JUDGMENT,
    BURROW_RUMBLE,
    LAVA_ERUPTION,
    POISON_POOL,
    ROOT_ZONE,
    LIGHTNING_MARKER,
    CITADEL_JUDGMENT,
}

/**
 * Pre-allocated boss ground zone slot (frozen ground patches, shadow judgment rings, burrow rings).
 */
class BossZone {
    var active: Boolean = false
    var kind: BossZoneKind = BossZoneKind.FROZEN_PATCH
    var x: Float = 0f
    var y: Float = 0f
    var radius: Float = 100f
    var timer: Float = 0f
    var telegraphDuration: Float = 0f
    var activeDuration: Float = 0f
    var damage: Float = 0f
    var slowMultiplier: Float = 1f
    var detonated: Boolean = false
    var hasHitPlayer: Boolean = false

    val isTelegraphing: Boolean
        get() = active && timer < telegraphDuration

    val progress: Float
        get() {
            return if (timer < telegraphDuration) {
                if (telegraphDuration > 0f) (timer / telegraphDuration).coerceIn(0f, 1f) else 1f
            } else {
                val activeTime = timer - telegraphDuration
                if (activeDuration > 0f) (activeTime / activeDuration).coerceIn(0f, 1f) else 1f
            }
        }

    fun init(
        zoneKind: BossZoneKind,
        zoneX: Float,
        zoneY: Float,
        zoneRadius: Float,
        telegraphSec: Float,
        activeSec: Float,
        zoneDamage: Float,
        zoneSlowMult: Float = 1f,
    ) {
        active = true
        kind = zoneKind
        x = zoneX
        y = zoneY
        radius = zoneRadius
        timer = 0f
        telegraphDuration = telegraphSec.coerceAtLeast(0f)
        activeDuration = activeSec.coerceAtLeast(0.1f)
        damage = zoneDamage
        slowMultiplier = zoneSlowMult.coerceIn(0.45f, 1f)
        detonated = false
        hasHitPlayer = false
    }

    fun clear() {
        active = false
        timer = 0f
        detonated = false
        hasHitPlayer = false
    }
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
    var arcHalfAngle: Float = 0f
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
        arcHalfAngle = 0f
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
    // Region 2: Buzul Cadısı
    fun onIceVolleyFire(x: Float, y: Float, count: Int) {}
    fun onFrostBurstDetonate(x: Float, y: Float, radius: Float) {}
    fun onIceShieldActivated(x: Float, y: Float, shieldHp: Float) {}
    fun onIceShieldBroken(x: Float, y: Float) {}
    // Region 3: Kızıl Gulyabani
    fun onBurrowStart(x: Float, y: Float) {}
    fun onBurrowSlam(x: Float, y: Float, radius: Float) {}
    fun onCleaveImpact(x: Float, y: Float, dirX: Float, dirY: Float) {}
    fun onSummonMinions(type: EnemyType, count: Int, maxCap: Int, originX: Float, originY: Float) {}
    // Region 4: Erlik Gölgesi
    fun onSummonEchoes(type: EnemyType, count: Int, maxCap: Int, originX: Float, originY: Float) {}
    fun onShadowJudgmentDetonate(x: Float, y: Float, radius: Float) {}
    fun onEchoShieldBroken(x: Float, y: Float) {}
    // Phase 9 Regions 5-8 zone/detonation feedback
    fun onLavaEruptionDetonate(x: Float, y: Float, radius: Float) {}
    fun onRootImprisonmentDetonate(x: Float, y: Float, radius: Float) {}
    fun onLightningMarkerDetonate(x: Float, y: Float, radius: Float) {}
    fun onCitadelJudgmentDetonate(x: Float, y: Float, radius: Float) {}
    // Shared
    fun onBossHitPlayer(damage: Float, hitX: Float, hitY: Float) {}
    fun onBossDefeated(x: Float, y: Float) {}
    fun onScreenShake(amount: Float) {}
}
