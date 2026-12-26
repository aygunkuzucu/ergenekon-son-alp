package com.example.ergenekon.engine.boss

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.StageDef
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Decoupled, allocation-free boss combat controller driven by GameEngine's single
 * delta-time simulation loop.
 *
 * Fully implements DEMİR KURT (Stage 1: IRON WOLF) with three distinct combat phases,
 * readable telegraphs, locked attack directions, fair hitboxes, per-attack hit tracking,
 * recovery windows, and safe pause/resume/death/restart resets.
 *
 * Other stage bosses (Stages 2–4) reuse this controller with a standard stalking + charge
 * profile until their dedicated Phase 3.x encounters are implemented.
 */
class BossController(
    private val random: Random = Random.Default,
) {
    var callbacks: BossCallbacks? = null

    var activeBoss: EnemyEntity? = null
        private set
    var activeBossId: Int = -1
        private set
    var profile: BossProfile = BossProfile.DEMIR_KURT
        private set
    var isDemirKurtEncounter: Boolean = false
        private set

    var phase: BossPhase = BossPhase.PHASE_1_IRON_HUNTER
        private set
    var phaseBannerTimer: Float = 0f
        private set

    private var phase2Triggered: Boolean = false
    private var phase3Triggered: Boolean = false
    private var defeatDispatched: Boolean = false

    // Attack cooldown timers (tick down only while IDLE or recovering safely)
    var chargeCooldownTimer: Float = 0f
        private set
    var shockwaveCooldownTimer: Float = 0f
        private set
    var pounceCooldownTimer: Float = 0f
        private set
    var globalAttackDelay: Float = 0f
        private set
    private var lastAttackType: BossAttackType = BossAttackType.NONE

    // Reusable zero-allocation attack telegraph / active hitbox snapshot
    val attack: BossAttackSnapshot = BossAttackSnapshot()

    val isEncounterActive: Boolean
        get() {
            val boss = activeBoss ?: return false
            return boss.active && boss.isBoss && boss.hp > 0f && !defeatDispatched
        }

    val isRecovering: Boolean
        get() = attack.state == BossAttackState.RECOVERY

    val currentStageBossHp: Float
        get() = if (isEncounterActive) (activeBoss?.hp ?: 0f).coerceAtLeast(0f) else 0f

    val currentStageBossMaxHp: Float
        get() = (activeBoss?.maxHp ?: 0f).coerceAtLeast(0f)

    fun reset() {
        activeBoss?.bossSkipContactDamage = false
        activeBoss = null
        activeBossId = -1
        profile = BossProfile.DEMIR_KURT
        isDemirKurtEncounter = false
        phase = BossPhase.PHASE_1_IRON_HUNTER
        phaseBannerTimer = 0f
        phase2Triggered = false
        phase3Triggered = false
        defeatDispatched = false
        chargeCooldownTimer = 0f
        shockwaveCooldownTimer = 0f
        pounceCooldownTimer = 0f
        globalAttackDelay = 0f
        lastAttackType = BossAttackType.NONE
        attack.clear()
    }

    /**
     * Binds a freshly spawned stage boss entity into the controller.
     * Enforces a strict single-boss-per-stage guard.
     */
    fun startEncounter(boss: EnemyEntity, stageDef: StageDef): Boolean {
        if (isEncounterActive) return false
        reset()

        val demirKurt = stageDef.stageNumber == 1 || stageDef.bossType == EnemyType.KARABURA
        activeBoss = boss
        activeBossId = boss.id
        isDemirKurtEncounter = demirKurt
        profile = if (demirKurt) BossProfile.DEMIR_KURT else BossProfile.STANDARD_STAGE_BOSS
        phase = BossPhase.PHASE_1_IRON_HUNTER
        boss.bossSkipContactDamage = false

        globalAttackDelay = DemirKurtConfig.INITIAL_ATTACK_DELAY_SEC
        chargeCooldownTimer = 1.6f
        shockwaveCooldownTimer = 2.8f
        pounceCooldownTimer = 2.2f
        return true
    }

    /**
     * Immediately halts all attacks, telegraphs, and hitboxes when the boss dies.
     * Guarded so defeat callbacks fire at most once per encounter.
     */
    fun onBossDefeated() {
        val boss = activeBoss
        val bx = boss?.x ?: 0f
        val by = boss?.y ?: 0f
        boss?.bossSkipContactDamage = false
        attack.clear()
        phaseBannerTimer = 0f
        activeBoss = null
        activeBossId = -1
        if (!defeatDispatched) {
            defeatDispatched = true
            callbacks?.onBossDefeated(bx, by)
        }
    }

    /**
     * Advances boss phase checks, movement, attack state machine, and fair hitbox resolution.
     * Strictly respects delta-time safety, boss death, and stage-clear freeze.
     */
    fun update(
        rawDt: Float,
        player: PlayerEntity,
        stageClearPending: Boolean,
    ) {
        if (!rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_DELTA_SECONDS)

        if (phaseBannerTimer > 0f) {
            phaseBannerTimer = (phaseBannerTimer - dt).coerceAtLeast(0f)
        }

        val boss = activeBoss ?: return
        if (!boss.active || !boss.isBoss || boss.id != activeBossId) {
            onBossDefeated()
            return
        }
        if (boss.hp <= 0f || stageClearPending || defeatDispatched) {
            onBossDefeated()
            return
        }

        // 1. Evaluate HP thresholds for exact-once phase transitions
        checkPhaseTransitions(boss)

        // 2. Tick down cooldowns when not actively executing a pattern
        if (attack.state == BossAttackState.IDLE) {
            if (globalAttackDelay > 0f) globalAttackDelay = (globalAttackDelay - dt).coerceAtLeast(0f)
            if (chargeCooldownTimer > 0f) chargeCooldownTimer = (chargeCooldownTimer - dt).coerceAtLeast(0f)
            if (shockwaveCooldownTimer > 0f) shockwaveCooldownTimer = (shockwaveCooldownTimer - dt).coerceAtLeast(0f)
            if (pounceCooldownTimer > 0f) pounceCooldownTimer = (pounceCooldownTimer - dt).coerceAtLeast(0f)
        }

        // 3. Execute current state in the boss state machine
        when (attack.state) {
            BossAttackState.IDLE -> updateIdleAndSelectAttack(dt, boss, player)
            BossAttackState.TELEGRAPH -> updateTelegraph(dt, boss, player)
            BossAttackState.ACTIVE -> updateActiveAttack(dt, boss, player)
            BossAttackState.RECOVERY -> updateRecovery(dt, boss)
        }

        // 4. Always apply knockback decay & clamp boss inside arena boundaries
        val decay = (1f - 9.5f * dt).coerceAtLeast(0f)
        if (attack.type != BossAttackType.POUNCE || attack.state != BossAttackState.ACTIVE) {
            val kbX = boss.knockVx.coerceIn(-220f, 220f)
            val kbY = boss.knockVy.coerceIn(-220f, 220f)
            boss.x += kbX * dt
            boss.y += kbY * dt
        }
        boss.knockVx *= decay
        boss.knockVy *= decay
        clampBossToArena(boss)
    }

    private fun checkPhaseTransitions(boss: EnemyEntity) {
        if (boss.maxHp <= 0f) return
        val hpRatio = (boss.hp / boss.maxHp).coerceIn(0f, 1f)

        if (!phase2Triggered && hpRatio <= DemirKurtConfig.PHASE_2_HP_RATIO) {
            phase2Triggered = true
            phase = BossPhase.PHASE_2_BLOOD_MOON
            phaseBannerTimer = DemirKurtConfig.PHASE_BANNER_DURATION_SEC
            shockwaveCooldownTimer = 1.2f // Introduce Blood Moon shockwave soon after transition
            chargeCooldownTimer = minOf(chargeCooldownTimer, 1.5f)
            callbacks?.onPhaseTransition(phase, boss.x, boss.y)
            callbacks?.onScreenShake(9f)
        }
        if (!phase3Triggered && hpRatio <= DemirKurtConfig.PHASE_3_HP_RATIO) {
            phase3Triggered = true
            phase = BossPhase.PHASE_3_ANCIENT_FURY
            phaseBannerTimer = DemirKurtConfig.PHASE_BANNER_DURATION_SEC
            pounceCooldownTimer = 1.0f // Showcase Ancient Fury pounce promptly
            shockwaveCooldownTimer = minOf(shockwaveCooldownTimer, 1.8f)
            chargeCooldownTimer = minOf(chargeCooldownTimer, 1.2f)
            callbacks?.onPhaseTransition(phase, boss.x, boss.y)
            callbacks?.onScreenShake(11f)
        }
    }

    private fun updateIdleAndSelectAttack(dt: Float, boss: EnemyEntity, player: PlayerEntity) {
        boss.bossSkipContactDamage = false
        val dx = player.x - boss.x
        val dy = player.y - boss.y
        val dist = hypot(dx, dy)

        // Phase-scaled stalking movement (respects controlled slow multiplier)
        val phaseSpeedMult = when (phase) {
            BossPhase.PHASE_1_IRON_HUNTER -> 1.0f
            BossPhase.PHASE_2_BLOOD_MOON -> DemirKurtConfig.PHASE_2_SPEED_MULT
            BossPhase.PHASE_3_ANCIENT_FURY -> DemirKurtConfig.PHASE_3_SPEED_MULT
        }
        val moveSpeed = DemirKurtConfig.BASE_MOVE_SPEED * phaseSpeedMult * boss.slowMultiplier
        if (dist > 8f) {
            boss.x += (dx / dist) * moveSpeed * dt
            boss.y += (dy / dist) * moveSpeed * dt
        }
        if (dx > 2f) boss.facingRight = true
        else if (dx < -2f) boss.facingRight = false

        // Don't start attacks if global delay hasn't elapsed or player is dead
        if (globalAttackDelay > 0f || !player.isAlive()) return

        val chosen = chooseNextAttack(dist)
        if (chosen != BossAttackType.NONE) {
            beginTelegraph(chosen, boss, player)
        }
    }

    private fun chooseNextAttack(distToPlayer: Float): BossAttackType {
        // Non-Demir Kurt placeholder profile uses only fair telegraphed charge
        if (profile != BossProfile.DEMIR_KURT) {
            return if (chargeCooldownTimer <= 0f) BossAttackType.CHARGE else BossAttackType.NONE
        }

        // Phase 3: Prioritize Pounce when at medium/long range, mix Shockwave & Charge
        if (phase == BossPhase.PHASE_3_ANCIENT_FURY) {
            if (pounceCooldownTimer <= 0f &&
                distToPlayer >= DemirKurtConfig.POUNCE_TRIGGER_MIN_DIST &&
                lastAttackType != BossAttackType.POUNCE
            ) {
                return BossAttackType.POUNCE
            }
            if (shockwaveCooldownTimer <= 0f &&
                distToPlayer <= DemirKurtConfig.SHOCKWAVE_CONFIG.radius * 1.15f &&
                lastAttackType != BossAttackType.SHOCKWAVE
            ) {
                return BossAttackType.SHOCKWAVE
            }
            if (chargeCooldownTimer <= 0f) return BossAttackType.CHARGE
            if (pounceCooldownTimer <= 0f && distToPlayer >= DemirKurtConfig.POUNCE_TRIGGER_MIN_DIST) {
                return BossAttackType.POUNCE
            }
            if (shockwaveCooldownTimer <= 0f) return BossAttackType.SHOCKWAVE
            return BossAttackType.NONE
        }

        // Phase 2: Alternate Shockwave (when player is close/mid) and faster Charge
        if (phase == BossPhase.PHASE_2_BLOOD_MOON) {
            if (shockwaveCooldownTimer <= 0f &&
                (distToPlayer <= DemirKurtConfig.SHOCKWAVE_CONFIG.radius * 1.15f || lastAttackType == BossAttackType.CHARGE)
            ) {
                return BossAttackType.SHOCKWAVE
            }
            if (chargeCooldownTimer <= 0f) return BossAttackType.CHARGE
            return BossAttackType.NONE
        }

        // Phase 1: Iron Hunter uses readable locked forward Charge
        return if (chargeCooldownTimer <= 0f) BossAttackType.CHARGE else BossAttackType.NONE
    }

    private fun beginTelegraph(type: BossAttackType, boss: EnemyEntity, player: PlayerEntity) {
        attack.clear()
        attack.type = type
        attack.state = BossAttackState.TELEGRAPH
        attack.timer = 0f
        attack.originX = boss.x
        attack.originY = boss.y
        attack.hasHitPlayer = false
        attack.impactTriggered = false
        lastAttackType = type

        val dx = player.x - boss.x
        val dy = player.y - boss.y
        val dist = hypot(dx, dy)
        val nx = if (dist > DemirKurtConfig.MIN_DIR_LENGTH) dx / dist else if (boss.facingRight) 1f else -1f
        val ny = if (dist > DemirKurtConfig.MIN_DIR_LENGTH) dy / dist else 0f
        if (nx > 0.05f) boss.facingRight = true
        else if (nx < -0.05f) boss.facingRight = false

        when (type) {
            BossAttackType.CHARGE -> {
                val cfg = DemirKurtConfig.CHARGE_CONFIG
                attack.duration = when (phase) {
                    BossPhase.PHASE_3_ANCIENT_FURY -> cfg.telegraphDuration * 0.85f
                    BossPhase.PHASE_2_BLOOD_MOON -> cfg.telegraphDuration * 0.92f
                    else -> cfg.telegraphDuration
                }
                attack.dirX = nx
                attack.dirY = ny
                attack.directionLocked = false
                attack.laneHalfWidth = cfg.radius
                attack.laneLength = cfg.range
                attack.targetX = boss.x + nx * cfg.range
                attack.targetY = boss.y + ny * cfg.range
                callbacks?.onChargeTelegraph(boss.x, boss.y, nx, ny)
            }
            BossAttackType.SHOCKWAVE -> {
                val cfg = DemirKurtConfig.SHOCKWAVE_CONFIG
                attack.duration = when (phase) {
                    BossPhase.PHASE_3_ANCIENT_FURY -> cfg.telegraphDuration * 0.88f
                    else -> cfg.telegraphDuration
                }
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            BossAttackType.POUNCE -> {
                val cfg = DemirKurtConfig.POUNCE_CONFIG
                attack.duration = cfg.telegraphDuration
                val clampedDist = dist.coerceAtMost(cfg.range)
                val tx = clampArenaX(boss.x + nx * clampedDist, boss.radius)
                val ty = clampArenaY(boss.y + ny * clampedDist, boss.radius)
                attack.targetX = tx
                attack.targetY = ty
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                attack.jumpHeight = 0f
                callbacks?.onPounceTelegraph(tx, ty, cfg.radius)
            }
            BossAttackType.NONE -> {
                attack.clear()
            }
        }
    }

    private fun updateTelegraph(dt: Float, boss: EnemyEntity, player: PlayerEntity) {
        // ZERO attack damage is dealt during the telegraph window
        attack.timer += dt
        val p = attack.progress

        when (attack.type) {
            BossAttackType.CHARGE -> {
                // Softly track early in wind-up, then strictly lock direction for fair dodging
                if (!attack.directionLocked) {
                    if (p < DemirKurtConfig.CHARGE_LOCK_EARLY_RATIO) {
                        val dx = player.x - boss.x
                        val dy = player.y - boss.y
                        val dist = hypot(dx, dy)
                        if (dist > DemirKurtConfig.MIN_DIR_LENGTH) {
                            attack.dirX = dx / dist
                            attack.dirY = dy / dist
                            boss.facingRight = attack.dirX >= 0f
                        }
                    } else {
                        attack.directionLocked = true
                    }
                }
                attack.originX = boss.x
                attack.originY = boss.y
                attack.targetX = boss.x + attack.dirX * attack.laneLength
                attack.targetY = boss.y + attack.dirY * attack.laneLength

                if (attack.timer >= attack.duration) {
                    // Guarantee direction lock at start of charge lunge
                    attack.directionLocked = true
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = DemirKurtConfig.CHARGE_CONFIG.activeDuration
                    attack.originX = boss.x
                    attack.originY = boss.y
                    attack.hasHitPlayer = false
                    boss.bossSkipContactDamage = true
                    callbacks?.onChargeStart(boss.x, boss.y, attack.dirX, attack.dirY)
                }
            }
            BossAttackType.SHOCKWAVE -> {
                // Telegraph stays anchored to Demir Kurt and fills warning ring up to maxRadius
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = DemirKurtConfig.SHOCKWAVE_CONFIG.activeDuration
                    attack.currentRadius = 24f
                    attack.hasHitPlayer = false
                    attack.impactTriggered = true
                    callbacks?.onShockwaveDetonate(boss.x, boss.y, attack.maxRadius)
                    callbacks?.onScreenShake(9.5f)
                }
            }
            BossAttackType.POUNCE -> {
                // Ground landing reticle stays strictly locked on the intended landing spot
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = DemirKurtConfig.POUNCE_CONFIG.activeDuration
                    attack.originX = boss.x
                    attack.originY = boss.y
                    attack.hasHitPlayer = false
                    attack.impactTriggered = false
                    boss.bossSkipContactDamage = true
                    callbacks?.onPounceLaunch(boss.x, boss.y)
                }
            }
            BossAttackType.NONE -> attack.clear()
        }
    }

    private fun updateActiveAttack(dt: Float, boss: EnemyEntity, player: PlayerEntity) {
        attack.timer += dt
        val p = attack.progress

        when (attack.type) {
            BossAttackType.CHARGE -> {
                val cfg = DemirKurtConfig.CHARGE_CONFIG
                val dashSpeed = cfg.speed * when (phase) {
                    BossPhase.PHASE_3_ANCIENT_FURY -> 1.12f
                    BossPhase.PHASE_2_BLOOD_MOON -> 1.06f
                    else -> 1.0f
                }
                val prevX = boss.x
                val prevY = boss.y
                boss.x += attack.dirX * dashSpeed * dt
                boss.y += attack.dirY * dashSpeed * dt
                val hitWall = clampBossToArenaAndCheckWall(boss)

                // Check fair lane/body hitbox (single hit per lunge)
                if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
                    val dist = pointToSegmentDistance(
                        px = player.x,
                        py = player.y,
                        ax = prevX,
                        ay = prevY,
                        bx = boss.x,
                        by = boss.y,
                    )
                    if (dist <= boss.radius + player.radius - 4f) {
                        dealAttackDamage(player, cfg.damage, boss.x, boss.y)
                        callbacks?.onChargeImpact(player.x, player.y)
                        callbacks?.onScreenShake(8f)
                    }
                }

                if (hitWall || attack.timer >= attack.duration) {
                    if (hitWall) {
                        callbacks?.onChargeImpact(boss.x, boss.y)
                        callbacks?.onScreenShake(7.5f)
                    }
                    enterRecovery(boss, cfg.recoveryDuration)
                    chargeCooldownTimer = when (phase) {
                        BossPhase.PHASE_3_ANCIENT_FURY -> DemirKurtConfig.CHARGE_COOLDOWN_PHASE_3
                        BossPhase.PHASE_2_BLOOD_MOON -> DemirKurtConfig.CHARGE_COOLDOWN_PHASE_2
                        else -> cfg.cooldown
                    }
                }
            }
            BossAttackType.SHOCKWAVE -> {
                val cfg = DemirKurtConfig.SHOCKWAVE_CONFIG
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p

                // Fair expanding ring hitbox: damages player once if inside the active blast wave
                if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
                    val dist = hypot(player.x - attack.originX, player.y - attack.originY)
                    val innerR = (attack.currentRadius - DemirKurtConfig.SHOCKWAVE_RING_THICKNESS).coerceAtLeast(0f)
                    val outerR = attack.currentRadius + player.radius * 0.45f
                    if (dist in innerR..outerR) {
                        dealAttackDamage(player, cfg.damage, player.x, player.y)
                        callbacks?.onScreenShake(7.5f)
                    }
                }

                if (attack.timer >= attack.duration) {
                    enterRecovery(boss, cfg.recoveryDuration)
                    shockwaveCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) {
                        DemirKurtConfig.SHOCKWAVE_COOLDOWN_PHASE_3
                    } else {
                        cfg.cooldown
                    }
                }
            }
            BossAttackType.POUNCE -> {
                val cfg = DemirKurtConfig.POUNCE_CONFIG
                // Parabolic leap arc from locked origin to locked target
                boss.x = attack.originX + (attack.targetX - attack.originX) * p
                boss.y = attack.originY + (attack.targetY - attack.originY) * p
                attack.jumpHeight = sin(p * Math.PI).toFloat() * DemirKurtConfig.POUNCE_MAX_JUMP_HEIGHT

                if (attack.timer >= attack.duration && !attack.impactTriggered) {
                    attack.impactTriggered = true
                    attack.jumpHeight = 0f
                    boss.x = attack.targetX
                    boss.y = attack.targetY
                    boss.bossSkipContactDamage = false
                    callbacks?.onPounceLand(attack.targetX, attack.targetY, attack.maxRadius)
                    callbacks?.onScreenShake(12f)

                    // Impact hitbox matches the ground landing marker radius EXACTLY
                    if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
                        val dist = hypot(player.x - attack.targetX, player.y - attack.targetY)
                        if (dist <= attack.maxRadius + player.radius * 0.35f) {
                            dealAttackDamage(player, cfg.damage, attack.targetX, attack.targetY)
                        }
                    }

                    enterRecovery(boss, cfg.recoveryDuration)
                    pounceCooldownTimer = cfg.cooldown
                }
            }
            BossAttackType.NONE -> attack.clear()
        }
    }

    private fun enterRecovery(boss: EnemyEntity, duration: Float) {
        boss.bossSkipContactDamage = false
        attack.state = BossAttackState.RECOVERY
        attack.timer = 0f
        attack.duration = duration.coerceAtLeast(0.25f)
        attack.jumpHeight = 0f
    }

    private fun updateRecovery(dt: Float, boss: EnemyEntity) {
        // Demir Kurt pauses briefly in a readable vulnerable stance after every major attack
        boss.bossSkipContactDamage = false
        attack.timer += dt
        if (attack.timer >= attack.duration) {
            attack.clear()
            globalAttackDelay = when (phase) {
                BossPhase.PHASE_3_ANCIENT_FURY -> 0.55f
                BossPhase.PHASE_2_BLOOD_MOON -> 0.72f
                else -> 0.90f
            }
        }
    }

    private fun dealAttackDamage(player: PlayerEntity, damage: Float, hitX: Float, hitY: Float) {
        if (attack.hasHitPlayer || !player.isAlive() || player.invulnTimer > 0f) return
        if (player.takeDamage(damage)) {
            attack.hasHitPlayer = true
            callbacks?.onBossHitPlayer(damage, hitX, hitY)
        }
    }

    private fun clampBossToArena(boss: EnemyEntity) {
        boss.x = clampArenaX(boss.x, boss.radius)
        boss.y = clampArenaY(boss.y, boss.radius)
    }

    private fun clampBossToArenaAndCheckWall(boss: EnemyEntity): Boolean {
        val rawX = boss.x
        val rawY = boss.y
        val cx = clampArenaX(rawX, boss.radius)
        val cy = clampArenaY(rawY, boss.radius)
        boss.x = cx
        boss.y = cy
        return cx != rawX || cy != rawY
    }

    private fun clampArenaX(x: Float, radius: Float): Float {
        val margin = GameConfig.ARENA_WALL_THICKNESS + radius
        val safeX = if (x.isFinite()) x else 0f
        return safeX.coerceIn(-GameConfig.ARENA_HALF_WIDTH + margin, GameConfig.ARENA_HALF_WIDTH - margin)
    }

    private fun clampArenaY(y: Float, radius: Float): Float {
        val margin = GameConfig.ARENA_WALL_THICKNESS + radius
        val safeY = if (y.isFinite()) y else 0f
        return safeY.coerceIn(-GameConfig.ARENA_HALF_HEIGHT + margin, GameConfig.ARENA_HALF_HEIGHT - margin)
    }

    private fun pointToSegmentDistance(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val abLenSq = abx * abx + aby * aby
        if (abLenSq <= 0.0001f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * abx + (py - ay) * aby) / abLenSq).coerceIn(0f, 1f)
        val cx = ax + abx * t
        val cy = ay + aby * t
        return hypot(px - cx, py - cy)
    }
}
