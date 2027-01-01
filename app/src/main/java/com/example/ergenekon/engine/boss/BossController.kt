package com.example.ergenekon.engine.boss

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.StageDef
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Decoupled, allocation-free boss combat controller driven by GameEngine's single
 * delta-time simulation loop.
 *
 * Distinct three-phase identities for all four Ancient Regions:
 * - Region 1: DEMİR KURT (preserved verbatim from Phase 3: Charge, Shockwave, Pounce)
 * - Region 2: BUZUL CADISI (Ice Volley projectiles, Frozen Zones, Frost Burst, Breakable Ice Shield)
 * - Region 3: KIZIL GULYABANİ (Burrow Underground & Slam, Heavy Arc Cleave, Capped Minion Summon)
 * - Region 4: ERLİK GÖLGESİ (Destructible Spectral Echoes, Echo-Linked Invulnerability, Shadow Judgments)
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
    var phaseTransitionTimer: Float = 0f
        private set
    val isPhaseTransitioning: Boolean
        get() = phaseTransitionTimer > 0f

    private var phase2Triggered: Boolean = false
    private var phase3Triggered: Boolean = false
    private var defeatDispatched: Boolean = false

    // Attack cooldown timers (shared slots reused cleanly across boss profiles)
    var chargeCooldownTimer: Float = 0f
        private set
    var shockwaveCooldownTimer: Float = 0f
        private set
    var pounceCooldownTimer: Float = 0f
        private set
    var globalAttackDelay: Float = 0f
        private set
    private var lastAttackType: BossAttackType = BossAttackType.NONE

    // Region 2 (Buzul Cadısı) breakable ice shield state
    var shieldHp: Float = 0f
        private set
    var shieldMaxHp: Float = 0f
        private set
    var shieldTimer: Float = 0f
        private set
    val isShieldActive: Boolean
        get() = profile == BossProfile.BUZUL_CADISI && shieldHp > 0f && shieldTimer > 0f

    // Region 3 (Kızıl Gulyabani) burrow underground state
    var isBurrowed: Boolean = false
        private set

    // Region 4 (Erlik Gölgesi) spectral echo & controlled invulnerability state
    var activeEchoCount: Int = 0
        private set
    var invulnerableTimer: Float = 0f
        private set
    var isInvulnerable: Boolean = false
        private set
    private var wasEchoInvulnerable: Boolean = false
    private var echoSyncReceivedThisCast: Boolean = false

    // Pre-allocated projectile & ground zone pools (zero per-frame allocations)
    val projectiles: Array<BossProjectile> = Array(MAX_BOSS_PROJECTILES) { BossProjectile() }
    val zones: Array<BossZone> = Array(MAX_BOSS_ZONES) { BossZone() }

    // Phase 8 fix: region curse multipliers applied cleanly without double-stacking or mutating timing
    private var activeDamageMultiplier: Float = 1f
    private var activeSpeedMultiplier: Float = 1f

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
        phaseTransitionTimer = 0f
        phase2Triggered = false
        phase3Triggered = false
        defeatDispatched = false
        chargeCooldownTimer = 0f
        shockwaveCooldownTimer = 0f
        pounceCooldownTimer = 0f
        globalAttackDelay = 0f
        lastAttackType = BossAttackType.NONE
        shieldHp = 0f
        shieldMaxHp = 0f
        shieldTimer = 0f
        isBurrowed = false
        activeEchoCount = 0
        invulnerableTimer = 0f
        isInvulnerable = false
        wasEchoInvulnerable = false
        activeDamageMultiplier = 1f
        activeSpeedMultiplier = 1f
        for (i in projectiles.indices) projectiles[i].clear()
        for (i in zones.indices) zones[i].clear()
        attack.clear()
    }

    /**
     * Binds a freshly spawned stage boss entity into the controller.
     * Enforces a strict single-boss-per-stage guard.
     */
    fun startEncounter(boss: EnemyEntity, stageDef: StageDef): Boolean {
        if (isEncounterActive) return false
        reset()

        val regionProfile = RegionCatalog.forStage(stageDef.stageNumber).bossProfile
        val resolvedProfile = if (stageDef.stageNumber == 1) BossProfile.DEMIR_KURT else regionProfile

        activeBoss = boss
        activeBossId = boss.id
        profile = resolvedProfile
        isDemirKurtEncounter = resolvedProfile == BossProfile.DEMIR_KURT
        phase = BossPhase.PHASE_1_IRON_HUNTER
        boss.bossSkipContactDamage = false

        globalAttackDelay = DemirKurtConfig.INITIAL_ATTACK_DELAY_SEC
        when (resolvedProfile) {
            BossProfile.DEMIR_KURT -> {
                chargeCooldownTimer = 1.6f
                shockwaveCooldownTimer = 2.8f
                pounceCooldownTimer = 2.2f
            }
            BossProfile.BUZUL_CADISI -> {
                chargeCooldownTimer = 1.2f    // Ice Volley
                shockwaveCooldownTimer = 2.6f // Frost Burst
                pounceCooldownTimer = 3.8f    // Ice Shield
            }
            BossProfile.KIZIL_GULYABANI -> {
                chargeCooldownTimer = 1.4f    // Heavy Cleave
                shockwaveCooldownTimer = 2.5f // Burrow Slam
                pounceCooldownTimer = 4.5f    // Summon Minions
            }
            BossProfile.ERLIK_GOLGESI -> {
                chargeCooldownTimer = 1.1f    // Shadow Judgment
                shockwaveCooldownTimer = 2.2f // Summon Echoes
                pounceCooldownTimer = 5.0f    // Combo Judgment Wave
            }
            BossProfile.KOR_EJDERHASI -> {
                chargeCooldownTimer = 1.3f    // Fire Breath Cone
                shockwaveCooldownTimer = 2.4f // Lava Eruption
                pounceCooldownTimer = 4.0f    // Wing Shockwave
            }
            BossProfile.BATAKLIK_ANA -> {
                chargeCooldownTimer = 1.2f    // Poison Spread
                shockwaveCooldownTimer = 2.6f // Root Imprisonment
                pounceCooldownTimer = 4.4f    // Swamp Summon
            }
            BossProfile.YILDIRIM_HANI -> {
                chargeCooldownTimer = 1.1f    // Lightning Strike
                shockwaveCooldownTimer = 2.4f // Storm Lane
                pounceCooldownTimer = 5.2f    // Storm Ultimate
            }
            BossProfile.ERLIK_HAN -> {
                chargeCooldownTimer = 1.1f    // Arena Judgment
                shockwaveCooldownTimer = 2.3f // Shadow Clones
                pounceCooldownTimer = 4.6f    // Guard Summon / Final Cataclysm
            }
            BossProfile.STANDARD_STAGE_BOSS -> {
                chargeCooldownTimer = 1.8f
                shockwaveCooldownTimer = 99f
                pounceCooldownTimer = 99f
            }
        }
        return true
    }

    /**
     * Returns true when incoming damage must be ignored (e.g., Crimson Ghoul burrowed underground,
     * or Shadow of Erlik protected by active Spectral Echoes).
     */
    fun shouldIgnoreDamage(enemy: EnemyEntity): Boolean {
        if (!enemy.isBoss || enemy.id != activeBossId) return false
        return isBurrowed || isInvulnerable
    }

    /**
     * Absorbs incoming damage into Buzul Cadısı's breakable ice shield first.
     * Returns remaining damage that should pass through to HP.
     */
    fun absorbShieldDamage(enemy: EnemyEntity, incomingDamage: Float): Float {
        if (!enemy.isBoss || enemy.id != activeBossId) return incomingDamage
        if (!isShieldActive || incomingDamage <= 0f || !incomingDamage.isFinite()) return incomingDamage

        val absorbed = minOf(shieldHp, incomingDamage)
        shieldHp = (shieldHp - absorbed).coerceAtLeast(0f)
        val overflow = (incomingDamage - absorbed).coerceAtLeast(0f)
        if (shieldHp <= 0f) {
            shieldTimer = 0f
            callbacks?.onIceShieldBroken(enemy.x, enemy.y)
            callbacks?.onScreenShake(8.5f)
            // Shattering the ice shield rewards the player with a generous stunned vulnerable window
            enterRecovery(enemy, BuzulCadisiConfig.SHIELD_BREAK_STUN_SEC)
        }
        return overflow
    }

    /**
     * Syncs the active count of living Spectral Echoes (Region 4).
     * When all echoes are shattered while Erlik is shielded, invulnerability breaks immediately!
     */
    fun syncEchoCount(count: Int) {
        val safeCount = count.coerceAtLeast(0)
        echoSyncReceivedThisCast = true
        activeEchoCount = safeCount
        if (profile != BossProfile.ERLIK_GOLGESI && profile != BossProfile.ERLIK_HAN) return
        val boss = activeBoss ?: return
        if (wasEchoInvulnerable && safeCount == 0 && boss.active && boss.hp > 0f) {
            wasEchoInvulnerable = false
            isInvulnerable = false
            invulnerableTimer = 0f
            callbacks?.onEchoShieldBroken(boss.x, boss.y)
            callbacks?.onScreenShake(9.5f)
            enterRecovery(boss, ErlikGolgesiConfig.ECHO_BREAK_STUN_SEC)
        }
    }

    /**
     * Immediately halts all attacks, telegraphs, projectiles, zones, and hitboxes when the boss dies.
     */
    fun onBossDefeated() {
        val boss = activeBoss
        val bx = boss?.x ?: 0f
        val by = boss?.y ?: 0f
        boss?.bossSkipContactDamage = false
        attack.clear()
        phaseBannerTimer = 0f
        phaseTransitionTimer = 0f
        shieldHp = 0f
        shieldMaxHp = 0f
        shieldTimer = 0f
        isBurrowed = false
        isInvulnerable = false
        invulnerableTimer = 0f
        wasEchoInvulnerable = false
        activeEchoCount = 0
        for (i in projectiles.indices) projectiles[i].clear()
        for (i in zones.indices) zones[i].clear()
        activeBoss = null
        activeBossId = -1
        if (!defeatDispatched) {
            defeatDispatched = true
            callbacks?.onBossDefeated(bx, by)
        }
    }

    /**
     * Silently clears active boss attacks, projectiles, and hazard zones on player death
     * without triggering defeat audio/reward callbacks.
     */
    fun clearActiveProjectilesAndZones() {
        activeBoss?.bossSkipContactDamage = false
        attack.clear()
        for (i in projectiles.indices) projectiles[i].clear()
        for (i in zones.indices) zones[i].clear()
    }

    fun update(
        rawDt: Float,
        player: PlayerEntity,
        stageClearPending: Boolean,
        enemyDamageMultiplier: Float = 1f,
        enemySpeedMultiplier: Float = 1f,
    ) {
        if (!rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_DELTA_SECONDS)
        activeDamageMultiplier = if (enemyDamageMultiplier.isFinite()) enemyDamageMultiplier.coerceIn(0.5f, 1.5f) else 1f
        activeSpeedMultiplier = if (enemySpeedMultiplier.isFinite()) enemySpeedMultiplier.coerceIn(0.6f, 1.4f) else 1f

        if (phaseBannerTimer > 0f) {
            phaseBannerTimer = (phaseBannerTimer - dt).coerceAtLeast(0f)
        }
        if (phaseTransitionTimer > 0f) {
            phaseTransitionTimer = (phaseTransitionTimer - dt).coerceAtLeast(0f)
            if (phaseTransitionTimer == 0f && !isBurrowed &&
                !(attack.type == BossAttackType.POUNCE && attack.state == BossAttackState.ACTIVE)
            ) {
                activeBoss?.bossSkipContactDamage = false
            }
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

        // Always update active boss projectiles & ground zones
        updateProjectiles(dt, player)
        updateZones(dt, player)

        // Tick down Frost Witch ice shield duration
        if (shieldTimer > 0f) {
            shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
            if (shieldTimer <= 0f) {
                shieldHp = 0f
            }
        }

        // Tick down Erlik's controlled invulnerability fail-safe timer (Regions 4 & 8)
        if ((profile == BossProfile.ERLIK_GOLGESI || profile == BossProfile.ERLIK_HAN) && isInvulnerable) {
            invulnerableTimer = (invulnerableTimer - dt).coerceAtLeast(0f)
            if (activeEchoCount <= 0 || invulnerableTimer <= 0f) {
                val brokeByEchoes = activeEchoCount <= 0
                isInvulnerable = false
                wasEchoInvulnerable = false
                invulnerableTimer = 0f
                if (brokeByEchoes) {
                    callbacks?.onEchoShieldBroken(boss.x, boss.y)
                    enterRecovery(boss, ErlikGolgesiConfig.ECHO_BREAK_STUN_SEC)
                }
            }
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
        val airborne = attack.type == BossAttackType.POUNCE && attack.state == BossAttackState.ACTIVE
        if (!airborne && !isBurrowed) {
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
            phaseTransitionTimer = PHASE_TRANSITION_GRACE_SEC
            boss.bossSkipContactDamage = true
            globalAttackDelay = maxOf(globalAttackDelay, 0.70f)
            shockwaveCooldownTimer = minOf(shockwaveCooldownTimer, 1.2f)
            chargeCooldownTimer = minOf(chargeCooldownTimer, 1.4f)
            if (profile == BossProfile.BUZUL_CADISI || profile == BossProfile.ERLIK_GOLGESI ||
                profile == BossProfile.KOR_EJDERHASI || profile == BossProfile.BATAKLIK_ANA ||
                profile == BossProfile.YILDIRIM_HANI || profile == BossProfile.ERLIK_HAN
            ) {
                pounceCooldownTimer = minOf(pounceCooldownTimer, 1.0f)
            }
            callbacks?.onPhaseTransition(phase, boss.x, boss.y)
            callbacks?.onScreenShake(9f)
        }
        if (!phase3Triggered && hpRatio <= DemirKurtConfig.PHASE_3_HP_RATIO) {
            phase3Triggered = true
            phase = BossPhase.PHASE_3_ANCIENT_FURY
            phaseBannerTimer = DemirKurtConfig.PHASE_BANNER_DURATION_SEC
            phaseTransitionTimer = PHASE_TRANSITION_GRACE_SEC
            boss.bossSkipContactDamage = true
            globalAttackDelay = maxOf(globalAttackDelay, 0.70f)
            pounceCooldownTimer = minOf(pounceCooldownTimer, 0.9f)
            shockwaveCooldownTimer = minOf(shockwaveCooldownTimer, 1.3f)
            chargeCooldownTimer = minOf(chargeCooldownTimer, 1.0f)
            callbacks?.onPhaseTransition(phase, boss.x, boss.y)
            callbacks?.onScreenShake(11f)
        }
    }

    private fun updateIdleAndSelectAttack(dt: Float, boss: EnemyEntity, player: PlayerEntity) {
        if (phaseTransitionTimer <= 0f) {
            boss.bossSkipContactDamage = false
        }
        val dx = player.x - boss.x
        val dy = player.y - boss.y
        val dist = hypot(dx, dy)

        val phaseSpeedMult = when (phase) {
            BossPhase.PHASE_1_IRON_HUNTER -> 1.0f
            BossPhase.PHASE_2_BLOOD_MOON -> DemirKurtConfig.PHASE_2_SPEED_MULT
            BossPhase.PHASE_3_ANCIENT_FURY -> DemirKurtConfig.PHASE_3_SPEED_MULT
        }
        val baseSpd = when (profile) {
            BossProfile.DEMIR_KURT -> DemirKurtConfig.BASE_MOVE_SPEED
            BossProfile.BUZUL_CADISI -> BuzulCadisiConfig.BASE_MOVE_SPEED
            BossProfile.KIZIL_GULYABANI -> KizilGulyabaniConfig.BASE_MOVE_SPEED
            BossProfile.ERLIK_GOLGESI -> ErlikGolgesiConfig.BASE_MOVE_SPEED
            BossProfile.KOR_EJDERHASI -> KorEjderhasiConfig.BASE_MOVE_SPEED
            BossProfile.BATAKLIK_ANA -> BataklikAnaConfig.BASE_MOVE_SPEED
            BossProfile.YILDIRIM_HANI -> YildirimHaniConfig.BASE_MOVE_SPEED
            BossProfile.ERLIK_HAN -> ErlikHanConfig.BASE_MOVE_SPEED
            BossProfile.STANDARD_STAGE_BOSS -> DemirKurtConfig.BASE_MOVE_SPEED
        }
        val moveSpeed = baseSpd * phaseSpeedMult * boss.slowMultiplier * activeSpeedMultiplier

        if ((profile == BossProfile.BUZUL_CADISI || profile == BossProfile.BATAKLIK_ANA) && dist > 1f) {
            // Frost Witch kites politely at mid-range to highlight her projectile identity
            val dir = when {
                dist < BuzulCadisiConfig.PREFERRED_MIN_DIST -> -0.75f
                dist > BuzulCadisiConfig.PREFERRED_MAX_DIST -> 1.0f
                else -> 0.15f
            }
            boss.x += (dx / dist) * moveSpeed * dir * dt
            boss.y += (dy / dist) * moveSpeed * dir * dt
        } else if (dist > 8f) {
            boss.x += (dx / dist) * moveSpeed * dt
            boss.y += (dy / dist) * moveSpeed * dt
        }
        if (dx > 2f) boss.facingRight = true
        else if (dx < -2f) boss.facingRight = false

        if (globalAttackDelay > 0f || !player.isAlive()) return

        val chosen = chooseNextAttack(dist)
        if (chosen != BossAttackType.NONE) {
            beginTelegraph(chosen, boss, player)
        }
    }

    private fun chooseNextAttack(distToPlayer: Float): BossAttackType {
        return when (profile) {
            BossProfile.DEMIR_KURT -> chooseDemirKurtAttack(distToPlayer)
            BossProfile.BUZUL_CADISI -> chooseBuzulCadisiAttack()
            BossProfile.KIZIL_GULYABANI -> chooseKizilGulyabaniAttack(distToPlayer)
            BossProfile.ERLIK_GOLGESI -> chooseErlikGolgesiAttack()
            BossProfile.KOR_EJDERHASI -> chooseKorEjderhasiAttack(distToPlayer)
            BossProfile.BATAKLIK_ANA -> chooseBataklikAnaAttack()
            BossProfile.YILDIRIM_HANI -> chooseYildirimHaniAttack()
            BossProfile.ERLIK_HAN -> chooseErlikHanAttack()
            BossProfile.STANDARD_STAGE_BOSS -> if (chargeCooldownTimer <= 0f) BossAttackType.CHARGE else BossAttackType.NONE
        }
    }

    // Preserved verbatim from Phase 3
    private fun chooseDemirKurtAttack(distToPlayer: Float): BossAttackType {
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
        if (phase == BossPhase.PHASE_2_BLOOD_MOON) {
            if (shockwaveCooldownTimer <= 0f &&
                (distToPlayer <= DemirKurtConfig.SHOCKWAVE_CONFIG.radius * 1.15f || lastAttackType == BossAttackType.CHARGE)
            ) {
                return BossAttackType.SHOCKWAVE
            }
            if (chargeCooldownTimer <= 0f) return BossAttackType.CHARGE
            return BossAttackType.NONE
        }
        return if (chargeCooldownTimer <= 0f) BossAttackType.CHARGE else BossAttackType.NONE
    }

    private fun chooseBuzulCadisiAttack(): BossAttackType {
        if (phase != BossPhase.PHASE_1_IRON_HUNTER && pounceCooldownTimer <= 0f && !isShieldActive) {
            return BossAttackType.ICE_SHIELD
        }
        if (shockwaveCooldownTimer <= 0f && lastAttackType != BossAttackType.FROST_BURST) {
            return BossAttackType.FROST_BURST
        }
        if (chargeCooldownTimer <= 0f) {
            return BossAttackType.ICE_VOLLEY
        }
        if (shockwaveCooldownTimer <= 0f) return BossAttackType.FROST_BURST
        return BossAttackType.NONE
    }

    private fun chooseKizilGulyabaniAttack(distToPlayer: Float): BossAttackType {
        if (phase != BossPhase.PHASE_1_IRON_HUNTER && pounceCooldownTimer <= 0f && lastAttackType != BossAttackType.SUMMON_MINIONS) {
            return BossAttackType.SUMMON_MINIONS
        }
        if (shockwaveCooldownTimer <= 0f && lastAttackType != BossAttackType.BURROW_SLAM) {
            return BossAttackType.BURROW_SLAM
        }
        if (chargeCooldownTimer <= 0f && distToPlayer <= KizilGulyabaniConfig.HEAVY_CLEAVE_CONFIG.radius * 1.65f) {
            return BossAttackType.HEAVY_CLEAVE
        }
        if (shockwaveCooldownTimer <= 0f) return BossAttackType.BURROW_SLAM
        if (chargeCooldownTimer <= 0f) return BossAttackType.HEAVY_CLEAVE
        return BossAttackType.NONE
    }

    private fun chooseErlikGolgesiAttack(): BossAttackType {
        if (phase != BossPhase.PHASE_1_IRON_HUNTER && shockwaveCooldownTimer <= 0f && activeEchoCount == 0) {
            return BossAttackType.SUMMON_ECHOES
        }
        if (chargeCooldownTimer <= 0f) {
            return BossAttackType.SHADOW_JUDGMENT
        }
        if (shockwaveCooldownTimer <= 0f && activeEchoCount < ErlikGolgesiConfig.MAX_ACTIVE_ECHOES) {
            return BossAttackType.SUMMON_ECHOES
        }
        return BossAttackType.NONE
    }

    private fun chooseKorEjderhasiAttack(distToPlayer: Float): BossAttackType {
        if (phase != BossPhase.PHASE_1_IRON_HUNTER && pounceCooldownTimer <= 0f && lastAttackType != BossAttackType.WING_SHOCKWAVE) {
            return BossAttackType.WING_SHOCKWAVE
        }
        if (shockwaveCooldownTimer <= 0f && lastAttackType != BossAttackType.LAVA_ERUPTION) {
            return BossAttackType.LAVA_ERUPTION
        }
        if (chargeCooldownTimer <= 0f && distToPlayer <= KorEjderhasiConfig.FIRE_BREATH_CONFIG.radius * 1.45f) {
            return BossAttackType.FIRE_BREATH_CONE
        }
        if (shockwaveCooldownTimer <= 0f) return BossAttackType.LAVA_ERUPTION
        if (chargeCooldownTimer <= 0f) return BossAttackType.FIRE_BREATH_CONE
        return BossAttackType.NONE
    }

    private fun chooseBataklikAnaAttack(): BossAttackType {
        if (phase != BossPhase.PHASE_1_IRON_HUNTER && pounceCooldownTimer <= 0f && lastAttackType != BossAttackType.SWAMP_SUMMON) {
            return BossAttackType.SWAMP_SUMMON
        }
        if (shockwaveCooldownTimer <= 0f && lastAttackType != BossAttackType.ROOT_IMPRISONMENT) {
            return BossAttackType.ROOT_IMPRISONMENT
        }
        if (chargeCooldownTimer <= 0f) return BossAttackType.POISON_SPREAD
        if (shockwaveCooldownTimer <= 0f) return BossAttackType.ROOT_IMPRISONMENT
        return BossAttackType.NONE
    }

    private fun chooseYildirimHaniAttack(): BossAttackType {
        if (phase == BossPhase.PHASE_3_ANCIENT_FURY && pounceCooldownTimer <= 0f && lastAttackType != BossAttackType.STORM_ULTIMATE) {
            return BossAttackType.STORM_ULTIMATE
        }
        if (phase != BossPhase.PHASE_1_IRON_HUNTER && shockwaveCooldownTimer <= 0f && lastAttackType != BossAttackType.STORM_LANE) {
            return BossAttackType.STORM_LANE
        }
        if (chargeCooldownTimer <= 0f) return BossAttackType.LIGHTNING_STRIKE
        if (shockwaveCooldownTimer <= 0f) return BossAttackType.STORM_LANE
        return BossAttackType.NONE
    }

    private fun chooseErlikHanAttack(): BossAttackType {
        if (phase == BossPhase.PHASE_3_ANCIENT_FURY && pounceCooldownTimer <= 0f && lastAttackType != BossAttackType.FINAL_CATACLYSM) {
            return BossAttackType.FINAL_CATACLYSM
        }
        if (phase != BossPhase.PHASE_1_IRON_HUNTER && shockwaveCooldownTimer <= 0f && activeEchoCount == 0) {
            return BossAttackType.SHADOW_CLONES
        }
        if (phase == BossPhase.PHASE_2_BLOOD_MOON && pounceCooldownTimer <= 0f && lastAttackType != BossAttackType.SPECTRAL_GUARD_SUMMON) {
            return BossAttackType.SPECTRAL_GUARD_SUMMON
        }
        if (chargeCooldownTimer <= 0f) return BossAttackType.ARENA_JUDGMENT
        if (shockwaveCooldownTimer <= 0f && activeEchoCount < ErlikHanConfig.MAX_CLONES) {
            return BossAttackType.SHADOW_CLONES
        }
        return BossAttackType.NONE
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
            // --- Region 1: Demir Kurt ---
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
                attack.duration = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) cfg.telegraphDuration * 0.88f else cfg.telegraphDuration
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
            // --- Region 2: Buzul Cadısı ---
            BossAttackType.ICE_VOLLEY -> {
                val cfg = BuzulCadisiConfig.ICE_VOLLEY_CONFIG
                attack.duration = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) cfg.telegraphDuration * 0.82f else cfg.telegraphDuration
                attack.dirX = nx
                attack.dirY = ny
                attack.targetX = player.x
                attack.targetY = player.y
                attack.laneLength = 260f
                attack.laneHalfWidth = 18f
                callbacks?.onChargeTelegraph(boss.x, boss.y, nx, ny)
            }
            BossAttackType.FROST_BURST -> {
                val cfg = BuzulCadisiConfig.FROST_BURST_CONFIG
                attack.duration = cfg.telegraphDuration
                val tx = clampArenaX(player.x, cfg.radius * 0.5f)
                val ty = clampArenaY(player.y, cfg.radius * 0.5f)
                attack.targetX = tx
                attack.targetY = ty
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(tx, ty, cfg.radius)
            }
            BossAttackType.ICE_SHIELD -> {
                val cfg = BuzulCadisiConfig.ICE_SHIELD_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            // --- Region 3: Kızıl Gulyabani ---
            BossAttackType.HEAVY_CLEAVE -> {
                val cfg = KizilGulyabaniConfig.HEAVY_CLEAVE_CONFIG
                attack.duration = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) cfg.telegraphDuration * 0.85f else cfg.telegraphDuration
                attack.dirX = nx
                attack.dirY = ny
                attack.maxRadius = cfg.radius
                attack.arcHalfAngle = KizilGulyabaniConfig.CLEAVE_ARC_HALF_RAD
                callbacks?.onChargeTelegraph(boss.x, boss.y, nx, ny)
            }
            BossAttackType.BURROW_SLAM -> {
                val cfg = KizilGulyabaniConfig.BURROW_SLAM_CONFIG
                attack.duration = cfg.telegraphDuration
                val tx = clampArenaX(player.x, cfg.radius * 0.5f)
                val ty = clampArenaY(player.y, cfg.radius * 0.5f)
                attack.targetX = tx
                attack.targetY = ty
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onBurrowStart(boss.x, boss.y)
            }
            BossAttackType.SUMMON_MINIONS -> {
                val cfg = KizilGulyabaniConfig.SUMMON_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            // --- Region 4: Erlik Gölgesi ---
            BossAttackType.SHADOW_JUDGMENT -> {
                val cfg = ErlikGolgesiConfig.SHADOW_JUDGMENT_CONFIG
                attack.duration = cfg.telegraphDuration
                val tx = clampArenaX(player.x, cfg.radius * 0.45f)
                val ty = clampArenaY(player.y, cfg.radius * 0.45f)
                attack.targetX = tx
                attack.targetY = ty
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(tx, ty, cfg.radius)
                // Phase 3 places two additional offset judgment zones for multi-zone pressure
                val extraZones = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 2 else if (phase == BossPhase.PHASE_2_BLOOD_MOON) 1 else 0
                for (k in 0 until extraZones) {
                    val ang = random.nextFloat() * TWO_PI
                    val offDist = 165f + random.nextFloat() * 75f
                    val zx = clampArenaX(player.x + cos(ang) * offDist, cfg.radius * 0.5f)
                    val zy = clampArenaY(player.y + sin(ang) * offDist, cfg.radius * 0.5f)
                    spawnZone(
                        kind = BossZoneKind.SHADOW_JUDGMENT,
                        x = zx,
                        y = zy,
                        radius = cfg.radius * 0.92f,
                        telegraphSec = cfg.telegraphDuration + k * 0.16f,
                        activeSec = cfg.activeDuration,
                        damage = cfg.damage * 0.85f,
                    )
                }
            }
            BossAttackType.SUMMON_ECHOES, BossAttackType.ECHO_SHIELD -> {
                val cfg = ErlikGolgesiConfig.SUMMON_ECHOES_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            // --- Region 5: Kor Ejderhası ---
            BossAttackType.FIRE_BREATH_CONE -> {
                val cfg = KorEjderhasiConfig.FIRE_BREATH_CONFIG
                attack.duration = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) cfg.telegraphDuration * 0.88f else cfg.telegraphDuration
                attack.dirX = nx
                attack.dirY = ny
                attack.maxRadius = cfg.radius
                attack.arcHalfAngle = KorEjderhasiConfig.BREATH_ARC_HALF_RAD
                callbacks?.onChargeTelegraph(boss.x, boss.y, nx, ny)
            }
            BossAttackType.LAVA_ERUPTION -> {
                val cfg = KorEjderhasiConfig.LAVA_ERUPTION_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.targetX = clampArenaX(player.x, cfg.radius * 0.45f)
                attack.targetY = clampArenaY(player.y, cfg.radius * 0.45f)
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                val extra = when (phase) {
                    BossPhase.PHASE_3_ANCIENT_FURY -> 3
                    BossPhase.PHASE_2_BLOOD_MOON -> 2
                    else -> 0
                }
                for (k in 0 until extra) {
                    val ang = TWO_PI * k / extra.coerceAtLeast(1) + random.nextFloat() * 0.5f
                    val off = 140f + random.nextFloat() * 80f
                    spawnZone(
                        kind = BossZoneKind.LAVA_ERUPTION,
                        x = clampArenaX(player.x + cos(ang) * off, cfg.radius * 0.5f),
                        y = clampArenaY(player.y + sin(ang) * off, cfg.radius * 0.5f),
                        radius = cfg.radius * 0.88f,
                        telegraphSec = cfg.telegraphDuration + k * 0.14f,
                        activeSec = cfg.activeDuration,
                        damage = cfg.damage * 0.85f,
                    )
                }
                callbacks?.onShockwaveTelegraph(attack.targetX, attack.targetY, cfg.radius)
            }
            BossAttackType.WING_SHOCKWAVE -> {
                val cfg = KorEjderhasiConfig.WING_SHOCKWAVE_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            // --- Region 6: Bataklık Ana ---
            BossAttackType.POISON_SPREAD -> {
                val cfg = BataklikAnaConfig.POISON_SPREAD_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.dirX = nx
                attack.dirY = ny
                attack.targetX = player.x
                attack.targetY = player.y
                attack.laneLength = 250f
                attack.laneHalfWidth = 18f
                callbacks?.onChargeTelegraph(boss.x, boss.y, nx, ny)
            }
            BossAttackType.ROOT_IMPRISONMENT -> {
                val cfg = BataklikAnaConfig.ROOT_IMPRISONMENT_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.targetX = clampArenaX(player.x, cfg.radius * 0.45f)
                attack.targetY = clampArenaY(player.y, cfg.radius * 0.45f)
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                if (phase == BossPhase.PHASE_3_ANCIENT_FURY) {
                    val ang = random.nextFloat() * TWO_PI
                    spawnZone(
                        kind = BossZoneKind.ROOT_ZONE,
                        x = clampArenaX(player.x + cos(ang) * 155f, cfg.radius * 0.45f),
                        y = clampArenaY(player.y + sin(ang) * 155f, cfg.radius * 0.45f),
                        radius = cfg.radius * 0.86f,
                        telegraphSec = cfg.telegraphDuration + 0.15f,
                        activeSec = cfg.activeDuration,
                        damage = cfg.damage * 0.8f,
                        slowMult = BataklikAnaConfig.ROOT_SLOW_MULT,
                    )
                }
                callbacks?.onShockwaveTelegraph(attack.targetX, attack.targetY, cfg.radius)
            }
            BossAttackType.SWAMP_SUMMON -> {
                val cfg = BataklikAnaConfig.SUMMON_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            // --- Region 7: Yıldırım Hani ---
            BossAttackType.LIGHTNING_STRIKE -> {
                val cfg = YildirimHaniConfig.LIGHTNING_STRIKE_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.targetX = clampArenaX(player.x, cfg.radius * 0.45f)
                attack.targetY = clampArenaY(player.y, cfg.radius * 0.45f)
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                val extra = when (phase) {
                    BossPhase.PHASE_3_ANCIENT_FURY -> 4
                    BossPhase.PHASE_2_BLOOD_MOON -> 2
                    else -> 1
                }
                for (k in 0 until extra) {
                    val ang = TWO_PI * k / extra + 0.35f
                    val distOff = 150f + (k % 2) * 55f
                    spawnZone(
                        kind = BossZoneKind.LIGHTNING_MARKER,
                        x = clampArenaX(player.x + cos(ang) * distOff, cfg.radius * 0.45f),
                        y = clampArenaY(player.y + sin(ang) * distOff, cfg.radius * 0.45f),
                        radius = cfg.radius * 0.88f,
                        telegraphSec = cfg.telegraphDuration + k * 0.12f,
                        activeSec = cfg.activeDuration,
                        damage = cfg.damage * 0.88f,
                        slowMult = YildirimHaniConfig.CHARGED_ZONE_SLOW_MULT,
                    )
                }
                callbacks?.onShockwaveTelegraph(attack.targetX, attack.targetY, cfg.radius)
            }
            BossAttackType.STORM_LANE -> {
                val cfg = YildirimHaniConfig.STORM_LANE_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.dirX = nx
                attack.dirY = ny
                attack.maxRadius = cfg.radius
                // Sequential lightning markers forming a readable dodgeable storm lane
                for (step in 1..4) {
                    val sx = clampArenaX(boss.x + nx * (step * 92f), cfg.radius * 0.5f)
                    val sy = clampArenaY(boss.y + ny * (step * 92f), cfg.radius * 0.5f)
                    spawnZone(
                        kind = BossZoneKind.LIGHTNING_MARKER,
                        x = sx,
                        y = sy,
                        radius = cfg.radius,
                        telegraphSec = cfg.telegraphDuration + (step - 1) * 0.14f,
                        activeSec = cfg.activeDuration,
                        damage = cfg.damage,
                        slowMult = YildirimHaniConfig.CHARGED_ZONE_SLOW_MULT,
                    )
                }
                callbacks?.onChargeTelegraph(boss.x, boss.y, nx, ny)
            }
            BossAttackType.STORM_ULTIMATE -> {
                val cfg = YildirimHaniConfig.STORM_ULTIMATE_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.originX = boss.x
                attack.originY = boss.y
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            // --- Region 8: Erlik Han (Final Boss) ---
            BossAttackType.ARENA_JUDGMENT -> {
                val cfg = ErlikHanConfig.ARENA_JUDGMENT_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.targetX = clampArenaX(player.x, cfg.radius * 0.45f)
                attack.targetY = clampArenaY(player.y, cfg.radius * 0.45f)
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                val count = when (phase) {
                    BossPhase.PHASE_3_ANCIENT_FURY -> 4
                    BossPhase.PHASE_2_BLOOD_MOON -> 2
                    else -> 1
                }
                for (k in 0 until count) {
                    val ang = TWO_PI * k / count + random.nextFloat() * 0.4f
                    val distOff = 175f + (k % 2) * 50f
                    spawnZone(
                        kind = BossZoneKind.CITADEL_JUDGMENT,
                        x = clampArenaX(player.x + cos(ang) * distOff, cfg.radius * 0.5f),
                        y = clampArenaY(player.y + sin(ang) * distOff, cfg.radius * 0.5f),
                        radius = cfg.radius * 0.9f,
                        telegraphSec = cfg.telegraphDuration + k * 0.14f,
                        activeSec = cfg.activeDuration,
                        damage = cfg.damage * 0.88f,
                    )
                }
                callbacks?.onShockwaveTelegraph(attack.targetX, attack.targetY, cfg.radius)
            }
            BossAttackType.SHADOW_CLONES -> {
                val cfg = ErlikHanConfig.CLONE_SUMMON_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            BossAttackType.SPECTRAL_GUARD_SUMMON -> {
                val cfg = ErlikHanConfig.GUARD_SUMMON_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            BossAttackType.FINAL_CATACLYSM -> {
                val cfg = ErlikHanConfig.FINAL_CATACLYSM_CONFIG
                attack.duration = cfg.telegraphDuration
                attack.originX = boss.x
                attack.originY = boss.y
                attack.maxRadius = cfg.radius
                attack.currentRadius = 0f
                // Leaves generous safe outer corridors while pressuring with 4 spaced rings
                for (k in 0 until 4) {
                    val ang = TWO_PI * k / 4f + 0.4f
                    spawnZone(
                        kind = BossZoneKind.CITADEL_JUDGMENT,
                        x = clampArenaX(boss.x + cos(ang) * 235f, 65f),
                        y = clampArenaY(boss.y + sin(ang) * 235f, 65f),
                        radius = 86f,
                        telegraphSec = cfg.telegraphDuration + k * 0.12f,
                        activeSec = 0.42f,
                        damage = cfg.damage * 0.8f,
                    )
                }
                callbacks?.onShockwaveTelegraph(boss.x, boss.y, cfg.radius)
            }
            BossAttackType.NONE -> attack.clear()
        }
    }

    private fun updateTelegraph(dt: Float, boss: EnemyEntity, player: PlayerEntity) {
        // Strictly ZERO attack damage during any telegraph window
        attack.timer += dt
        val p = attack.progress

        when (attack.type) {
            BossAttackType.CHARGE -> {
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
            BossAttackType.ICE_VOLLEY -> {
                val dx = player.x - boss.x
                val dy = player.y - boss.y
                val dist = hypot(dx, dy)
                if (dist > DemirKurtConfig.MIN_DIR_LENGTH) {
                    attack.dirX = dx / dist
                    attack.dirY = dy / dist
                }
                attack.originX = boss.x
                attack.originY = boss.y
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = BuzulCadisiConfig.ICE_VOLLEY_CONFIG.activeDuration
                    fireIceVolley(boss)
                }
            }
            BossAttackType.FROST_BURST -> {
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = BuzulCadisiConfig.FROST_BURST_CONFIG.activeDuration
                    attack.hasHitPlayer = false
                    detonateFrostBurst(player)
                }
            }
            BossAttackType.ICE_SHIELD -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    shieldMaxHp = (boss.maxHp * BuzulCadisiConfig.SHIELD_MAX_HP_RATIO).coerceAtLeast(80f)
                    shieldHp = shieldMaxHp
                    shieldTimer = BuzulCadisiConfig.SHIELD_DURATION_SEC
                    callbacks?.onIceShieldActivated(boss.x, boss.y, shieldHp)
                    callbacks?.onScreenShake(6f)
                    pounceCooldownTimer = BuzulCadisiConfig.ICE_SHIELD_CONFIG.cooldown
                    enterRecovery(boss, BuzulCadisiConfig.ICE_SHIELD_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.HEAVY_CLEAVE -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = KizilGulyabaniConfig.HEAVY_CLEAVE_CONFIG.activeDuration
                    attack.hasHitPlayer = false
                    executeHeavyCleave(boss, player)
                }
            }
            BossAttackType.BURROW_SLAM -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * 0.45f * p
                if (attack.timer >= attack.duration) {
                    isBurrowed = true
                    boss.bossSkipContactDamage = true
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = KizilGulyabaniConfig.BURROW_SLAM_CONFIG.activeDuration
                    attack.hasHitPlayer = false
                    attack.impactTriggered = false
                }
            }
            BossAttackType.SUMMON_MINIONS -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    callbacks?.onSummonMinions(
                        EnemyType.STEPPE_RAIDER,
                        KizilGulyabaniConfig.MINIONS_PER_SUMMON,
                        KizilGulyabaniConfig.MAX_ACTIVE_MINIONS,
                        boss.x,
                        boss.y,
                    )
                    callbacks?.onScreenShake(7f)
                    pounceCooldownTimer = KizilGulyabaniConfig.SUMMON_CONFIG.cooldown
                    enterRecovery(boss, KizilGulyabaniConfig.SUMMON_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.SHADOW_JUDGMENT -> {
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = ErlikGolgesiConfig.SHADOW_JUDGMENT_CONFIG.activeDuration
                    attack.hasHitPlayer = false
                    detonateShadowJudgment(player)
                }
            }
            BossAttackType.SUMMON_ECHOES, BossAttackType.ECHO_SHIELD -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    echoSyncReceivedThisCast = false
                    callbacks?.onSummonEchoes(
                        EnemyType.SHADOW_WRAITH,
                        ErlikGolgesiConfig.MAX_ACTIVE_ECHOES,
                        ErlikGolgesiConfig.MAX_ACTIVE_ECHOES,
                        boss.x,
                        boss.y,
                    )
                    val canActivateInvuln = !echoSyncReceivedThisCast || activeEchoCount > 0
                    if (phase != BossPhase.PHASE_1_IRON_HUNTER && canActivateInvuln) {
                        isInvulnerable = true
                        wasEchoInvulnerable = true
                        invulnerableTimer = ErlikGolgesiConfig.MAX_INVULN_DURATION_SEC
                        if (!echoSyncReceivedThisCast) {
                            activeEchoCount = maxOf(activeEchoCount, 1)
                        }
                    }
                    callbacks?.onScreenShake(8f)
                    shockwaveCooldownTimer = ErlikGolgesiConfig.SUMMON_ECHOES_CONFIG.cooldown
                    enterRecovery(boss, ErlikGolgesiConfig.SUMMON_ECHOES_CONFIG.recoveryDuration)
                }
            }
            // --- Region 5: Kor Ejderhası ---
            BossAttackType.FIRE_BREATH_CONE -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = KorEjderhasiConfig.FIRE_BREATH_CONFIG.activeDuration
                    attack.hasHitPlayer = false
                    callbacks?.onCleaveImpact(boss.x, boss.y, attack.dirX, attack.dirY)
                    callbacks?.onScreenShake(8.5f)
                    if (phase == BossPhase.PHASE_3_ANCIENT_FURY) {
                        val cfg = KorEjderhasiConfig.LAVA_ERUPTION_CONFIG
                        spawnZone(
                            kind = BossZoneKind.LAVA_ERUPTION,
                            x = clampArenaX(player.x, cfg.radius * 0.5f),
                            y = clampArenaY(player.y, cfg.radius * 0.5f),
                            radius = cfg.radius * 0.85f,
                            telegraphSec = 0.85f,
                            activeSec = 0.42f,
                            damage = cfg.damage * 0.8f,
                        )
                    }
                }
            }
            BossAttackType.LAVA_ERUPTION -> {
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = KorEjderhasiConfig.LAVA_ERUPTION_CONFIG.activeDuration
                    attack.hasHitPlayer = false
                    val cfg = KorEjderhasiConfig.LAVA_ERUPTION_CONFIG
                    callbacks?.onShockwaveDetonate(attack.targetX, attack.targetY, attack.maxRadius)
                    callbacks?.onScreenShake(8f)
                    if (player.isAlive() && player.invulnTimer <= 0f) {
                        val d = hypot(player.x - attack.targetX, player.y - attack.targetY)
                        if (d <= attack.maxRadius + player.radius * 0.3f) {
                            dealAttackDamage(player, cfg.damage, attack.targetX, attack.targetY)
                        }
                    }
                }
            }
            BossAttackType.WING_SHOCKWAVE -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = KorEjderhasiConfig.WING_SHOCKWAVE_CONFIG.activeDuration
                    attack.currentRadius = 24f
                    attack.hasHitPlayer = false
                    callbacks?.onShockwaveDetonate(boss.x, boss.y, attack.maxRadius)
                    callbacks?.onScreenShake(9.5f)
                }
            }
            // --- Region 6: Bataklık Ana ---
            BossAttackType.POISON_SPREAD -> {
                attack.originX = boss.x
                attack.originY = boss.y
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = BataklikAnaConfig.POISON_SPREAD_CONFIG.activeDuration
                    firePoisonSpread(boss)
                }
            }
            BossAttackType.ROOT_IMPRISONMENT -> {
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = 0.35f
                    attack.hasHitPlayer = false
                    val cfg = BataklikAnaConfig.ROOT_IMPRISONMENT_CONFIG
                    callbacks?.onRootImprisonmentDetonate(attack.targetX, attack.targetY, attack.maxRadius)
                    callbacks?.onScreenShake(6.0f)
                    if (player.isAlive() && player.invulnTimer <= 0f) {
                        val d = hypot(player.x - attack.targetX, player.y - attack.targetY)
                        if (d <= attack.maxRadius + player.radius * 0.3f) {
                            dealAttackDamage(player, cfg.damage, attack.targetX, attack.targetY)
                        }
                    }
                    spawnZone(
                        kind = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) BossZoneKind.POISON_POOL else BossZoneKind.ROOT_ZONE,
                        x = attack.targetX,
                        y = attack.targetY,
                        radius = attack.maxRadius * 0.92f,
                        telegraphSec = 0f,
                        activeSec = BataklikAnaConfig.POISON_POOL_DURATION_SEC,
                        damage = 0f,
                        slowMult = BataklikAnaConfig.ROOT_SLOW_MULT,
                    )
                }
            }
            BossAttackType.SWAMP_SUMMON -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    callbacks?.onSummonMinions(
                        EnemyType.MIRE_LURKER,
                        2,
                        BataklikAnaConfig.MAX_SWAMP_SUMMONS,
                        boss.x,
                        boss.y,
                    )
                    callbacks?.onScreenShake(6.5f)
                    pounceCooldownTimer = BataklikAnaConfig.SUMMON_CONFIG.cooldown
                    enterRecovery(boss, BataklikAnaConfig.SUMMON_CONFIG.recoveryDuration)
                }
            }
            // --- Region 7: Yıldırım Hani ---
            BossAttackType.LIGHTNING_STRIKE -> {
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = YildirimHaniConfig.LIGHTNING_STRIKE_CONFIG.activeDuration
                    attack.hasHitPlayer = false
                    val cfg = YildirimHaniConfig.LIGHTNING_STRIKE_CONFIG
                    callbacks?.onShockwaveDetonate(attack.targetX, attack.targetY, attack.maxRadius)
                    callbacks?.onScreenShake(8f)
                    if (player.isAlive() && player.invulnTimer <= 0f) {
                        val d = hypot(player.x - attack.targetX, player.y - attack.targetY)
                        if (d <= attack.maxRadius + player.radius * 0.3f) {
                            dealAttackDamage(player, cfg.damage, attack.targetX, attack.targetY)
                        }
                    }
                }
            }
            BossAttackType.STORM_LANE -> {
                attack.originX = boss.x
                attack.originY = boss.y
                if (attack.timer >= attack.duration) {
                    shockwaveCooldownTimer = YildirimHaniConfig.STORM_LANE_CONFIG.cooldown
                    enterRecovery(boss, YildirimHaniConfig.STORM_LANE_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.STORM_ULTIMATE -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = YildirimHaniConfig.STORM_ULTIMATE_CONFIG.activeDuration
                    attack.currentRadius = 28f
                    attack.hasHitPlayer = false
                    callbacks?.onShockwaveDetonate(boss.x, boss.y, attack.maxRadius)
                    callbacks?.onScreenShake(11f)
                }
            }
            // --- Region 8: Erlik Han ---
            BossAttackType.ARENA_JUDGMENT -> {
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = ErlikHanConfig.ARENA_JUDGMENT_CONFIG.activeDuration
                    attack.hasHitPlayer = false
                    val cfg = ErlikHanConfig.ARENA_JUDGMENT_CONFIG
                    callbacks?.onShadowJudgmentDetonate(attack.targetX, attack.targetY, attack.maxRadius)
                    callbacks?.onScreenShake(9.5f)
                    if (player.isAlive() && player.invulnTimer <= 0f) {
                        val d = hypot(player.x - attack.targetX, player.y - attack.targetY)
                        if (d <= attack.maxRadius + player.radius * 0.3f) {
                            dealAttackDamage(player, cfg.damage, attack.targetX, attack.targetY)
                        }
                    }
                }
            }
            BossAttackType.SHADOW_CLONES -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    echoSyncReceivedThisCast = false
                    callbacks?.onSummonEchoes(
                        EnemyType.SOUL_DEVOURER,
                        ErlikHanConfig.MAX_CLONES,
                        ErlikHanConfig.MAX_CLONES,
                        boss.x,
                        boss.y,
                    )
                    val canActivateInvuln = !echoSyncReceivedThisCast || activeEchoCount > 0
                    if (phase != BossPhase.PHASE_1_IRON_HUNTER && canActivateInvuln) {
                        isInvulnerable = true
                        wasEchoInvulnerable = true
                        invulnerableTimer = ErlikHanConfig.MAX_INVULN_DURATION_SEC
                        if (!echoSyncReceivedThisCast) {
                            activeEchoCount = maxOf(activeEchoCount, 1)
                        }
                    }
                    callbacks?.onScreenShake(8.5f)
                    shockwaveCooldownTimer = ErlikHanConfig.CLONE_SUMMON_CONFIG.cooldown
                    enterRecovery(boss, ErlikHanConfig.CLONE_SUMMON_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.SPECTRAL_GUARD_SUMMON -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    callbacks?.onSummonMinions(
                        EnemyType.ABYSS_GUARD,
                        2,
                        ErlikHanConfig.MAX_GUARDS,
                        boss.x,
                        boss.y,
                    )
                    callbacks?.onScreenShake(7.5f)
                    pounceCooldownTimer = ErlikHanConfig.GUARD_SUMMON_CONFIG.cooldown
                    enterRecovery(boss, ErlikHanConfig.GUARD_SUMMON_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.FINAL_CATACLYSM -> {
                attack.originX = boss.x
                attack.originY = boss.y
                attack.currentRadius = attack.maxRadius * p
                if (attack.timer >= attack.duration) {
                    attack.state = BossAttackState.ACTIVE
                    attack.timer = 0f
                    attack.duration = ErlikHanConfig.FINAL_CATACLYSM_CONFIG.activeDuration
                    attack.currentRadius = 28f
                    attack.hasHitPlayer = false
                    // Radial shadow orb fan + expanding judgment wave
                    val count = 8
                    val baseAngle = atan2(player.y - boss.y, player.x - boss.x)
                    for (i in 0 until count) {
                        val ang = baseAngle + (TWO_PI * i / count)
                        spawnProjectile(
                            boss.x + cos(ang) * 26f,
                            boss.y + sin(ang) * 26f,
                            cos(ang) * 290f,
                            sin(ang) * 290f,
                            14f,
                            24f,
                            0xFFE11D48,
                        )
                    }
                    callbacks?.onShadowJudgmentDetonate(boss.x, boss.y, attack.maxRadius)
                    callbacks?.onScreenShake(12.5f)
                }
            }
            BossAttackType.NONE -> attack.clear()
        }
    }

    private fun fireIceVolley(boss: EnemyEntity) {
        val cfg = BuzulCadisiConfig.ICE_VOLLEY_CONFIG
        val baseAngle = atan2(attack.dirY, attack.dirX)
        when (phase) {
            BossPhase.PHASE_3_ANCIENT_FURY -> {
                val count = 8
                for (i in 0 until count) {
                    val ang = baseAngle + (TWO_PI * i / count)
                    spawnProjectile(
                        boss.x + cos(ang) * 24f,
                        boss.y + sin(ang) * 24f,
                        cos(ang) * (cfg.speed * 1.08f),
                        sin(ang) * (cfg.speed * 1.08f),
                        cfg.radius,
                        cfg.damage,
                        0xFFBAE6FD,
                    )
                }
                callbacks?.onIceVolleyFire(boss.x, boss.y, count)
            }
            BossPhase.PHASE_2_BLOOD_MOON -> {
                val count = 5
                for (i in 0 until count) {
                    val off = (i - 2) * BuzulCadisiConfig.VOLLEY_SPREAD_RAD
                    val ang = baseAngle + off
                    spawnProjectile(
                        boss.x + cos(ang) * 24f,
                        boss.y + sin(ang) * 24f,
                        cos(ang) * cfg.speed,
                        sin(ang) * cfg.speed,
                        cfg.radius,
                        cfg.damage,
                        0xFF7DD3FC,
                    )
                }
                callbacks?.onIceVolleyFire(boss.x, boss.y, count)
            }
            BossPhase.PHASE_1_IRON_HUNTER -> {
                val count = 3
                for (i in 0 until count) {
                    val off = (i - 1) * BuzulCadisiConfig.VOLLEY_SPREAD_RAD
                    val ang = baseAngle + off
                    spawnProjectile(
                        boss.x + cos(ang) * 24f,
                        boss.y + sin(ang) * 24f,
                        cos(ang) * cfg.speed,
                        sin(ang) * cfg.speed,
                        cfg.radius,
                        cfg.damage,
                        0xFF38BDF8,
                    )
                }
                callbacks?.onIceVolleyFire(boss.x, boss.y, count)
            }
        }
    }

    private fun detonateFrostBurst(player: PlayerEntity) {
        val cfg = BuzulCadisiConfig.FROST_BURST_CONFIG
        callbacks?.onFrostBurstDetonate(attack.targetX, attack.targetY, attack.maxRadius)
        callbacks?.onScreenShake(8f)
        if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
            val dist = hypot(player.x - attack.targetX, player.y - attack.targetY)
            if (dist <= attack.maxRadius + player.radius * 0.35f) {
                dealAttackDamage(player, cfg.damage, attack.targetX, attack.targetY)
            }
        }
        // Leave a temporary frozen ground patch that slows movement fairly
        spawnZone(
            kind = BossZoneKind.FROZEN_PATCH,
            x = attack.targetX,
            y = attack.targetY,
            radius = attack.maxRadius * 0.90f,
            telegraphSec = 0f,
            activeSec = BuzulCadisiConfig.FROZEN_ZONE_DURATION_SEC,
            damage = 0f,
            slowMult = BuzulCadisiConfig.FROZEN_ZONE_SLOW_MULT,
        )
    }

    private fun executeHeavyCleave(boss: EnemyEntity, player: PlayerEntity) {
        val cfg = KizilGulyabaniConfig.HEAVY_CLEAVE_CONFIG
        callbacks?.onCleaveImpact(boss.x, boss.y, attack.dirX, attack.dirY)
        callbacks?.onScreenShake(8.5f)
        if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
            val dx = player.x - boss.x
            val dy = player.y - boss.y
            val dist = hypot(dx, dy)
            if (dist <= attack.maxRadius + player.radius * 0.35f) {
                val cleaveAngle = atan2(attack.dirY, attack.dirX)
                val playerAngle = atan2(dy, dx)
                val delta = abs(wrapAngle(playerAngle - cleaveAngle))
                if (delta <= attack.arcHalfAngle || dist <= boss.radius + player.radius) {
                    dealAttackDamage(player, cfg.damage, player.x, player.y)
                }
            }
        }
    }

    private fun detonateShadowJudgment(player: PlayerEntity) {
        val cfg = ErlikGolgesiConfig.SHADOW_JUDGMENT_CONFIG
        callbacks?.onShadowJudgmentDetonate(attack.targetX, attack.targetY, attack.maxRadius)
        callbacks?.onScreenShake(9.5f)
        if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
            val dist = hypot(player.x - attack.targetX, player.y - attack.targetY)
            if (dist <= attack.maxRadius + player.radius * 0.3f) {
                dealAttackDamage(player, cfg.damage, attack.targetX, attack.targetY)
            }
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
            BossAttackType.ICE_VOLLEY -> {
                if (attack.timer >= attack.duration) {
                    chargeCooldownTimer = when (phase) {
                        BossPhase.PHASE_3_ANCIENT_FURY -> 2.4f
                        BossPhase.PHASE_2_BLOOD_MOON -> 3.0f
                        else -> BuzulCadisiConfig.ICE_VOLLEY_CONFIG.cooldown
                    }
                    enterRecovery(boss, BuzulCadisiConfig.ICE_VOLLEY_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.FROST_BURST -> {
                if (attack.timer >= attack.duration) {
                    shockwaveCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 4.2f else BuzulCadisiConfig.FROST_BURST_CONFIG.cooldown
                    enterRecovery(boss, BuzulCadisiConfig.FROST_BURST_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.HEAVY_CLEAVE -> {
                if (attack.timer >= attack.duration) {
                    chargeCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 2.8f else KizilGulyabaniConfig.HEAVY_CLEAVE_CONFIG.cooldown
                    enterRecovery(boss, KizilGulyabaniConfig.HEAVY_CLEAVE_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.BURROW_SLAM -> {
                val cfg = KizilGulyabaniConfig.BURROW_SLAM_CONFIG
                // Track player gently during first 60% of underground burrow, then lock target for fair dodging
                if (p < 0.60f) {
                    val dx = player.x - attack.targetX
                    val dy = player.y - attack.targetY
                    val d = hypot(dx, dy)
                    if (d > 4f) {
                        val step = minOf(d, cfg.speed * 0.72f * dt)
                        attack.targetX = clampArenaX(attack.targetX + (dx / d) * step, cfg.radius * 0.5f)
                        attack.targetY = clampArenaY(attack.targetY + (dy / d) * step, cfg.radius * 0.5f)
                    }
                }
                boss.x = attack.targetX
                boss.y = attack.targetY
                attack.currentRadius = attack.maxRadius * p

                if (attack.timer >= attack.duration && !attack.impactTriggered) {
                    attack.impactTriggered = true
                    isBurrowed = false
                    boss.bossSkipContactDamage = false
                    callbacks?.onBurrowSlam(attack.targetX, attack.targetY, attack.maxRadius)
                    callbacks?.onScreenShake(11.5f)
                    if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
                        val dist = hypot(player.x - attack.targetX, player.y - attack.targetY)
                        if (dist <= attack.maxRadius + player.radius * 0.35f) {
                            dealAttackDamage(player, cfg.damage, attack.targetX, attack.targetY)
                        }
                    }
                    shockwaveCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 5.0f else cfg.cooldown
                    enterRecovery(boss, cfg.recoveryDuration)
                }
            }
            BossAttackType.SHADOW_JUDGMENT -> {
                if (attack.timer >= attack.duration) {
                    chargeCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 3.0f else ErlikGolgesiConfig.SHADOW_JUDGMENT_CONFIG.cooldown
                    enterRecovery(boss, ErlikGolgesiConfig.SHADOW_JUDGMENT_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.FIRE_BREATH_CONE -> {
                val cfg = KorEjderhasiConfig.FIRE_BREATH_CONFIG
                if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
                    val dx = player.x - boss.x
                    val dy = player.y - boss.y
                    val d = hypot(dx, dy)
                    if (d <= attack.maxRadius + player.radius * 0.3f) {
                        val delta = abs(wrapAngle(atan2(dy, dx) - atan2(attack.dirY, attack.dirX)))
                        if (delta <= attack.arcHalfAngle || d <= boss.radius + player.radius) {
                            dealAttackDamage(player, cfg.damage, player.x, player.y)
                        }
                    }
                }
                if (attack.timer >= attack.duration) {
                    chargeCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 2.7f else cfg.cooldown
                    enterRecovery(boss, cfg.recoveryDuration)
                }
            }
            BossAttackType.WING_SHOCKWAVE -> {
                val cfg = KorEjderhasiConfig.WING_SHOCKWAVE_CONFIG
                attack.currentRadius = attack.maxRadius * p
                if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
                    val d = hypot(player.x - attack.originX, player.y - attack.originY)
                    val innerR = (attack.currentRadius - 30f).coerceAtLeast(0f)
                    if (d in innerR..(attack.currentRadius + player.radius * 0.45f)) {
                        dealAttackDamage(player, cfg.damage, player.x, player.y)
                    }
                }
                if (attack.timer >= attack.duration) {
                    pounceCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 4.6f else cfg.cooldown
                    enterRecovery(boss, cfg.recoveryDuration)
                }
            }
            BossAttackType.LAVA_ERUPTION -> {
                if (attack.timer >= attack.duration) {
                    shockwaveCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 4.0f else KorEjderhasiConfig.LAVA_ERUPTION_CONFIG.cooldown
                    enterRecovery(boss, KorEjderhasiConfig.LAVA_ERUPTION_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.POISON_SPREAD -> {
                if (attack.timer >= attack.duration) {
                    chargeCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 2.6f else BataklikAnaConfig.POISON_SPREAD_CONFIG.cooldown
                    enterRecovery(boss, BataklikAnaConfig.POISON_SPREAD_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.ROOT_IMPRISONMENT -> {
                if (attack.timer >= attack.duration) {
                    shockwaveCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 4.2f else BataklikAnaConfig.ROOT_IMPRISONMENT_CONFIG.cooldown
                    enterRecovery(boss, BataklikAnaConfig.ROOT_IMPRISONMENT_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.LIGHTNING_STRIKE -> {
                if (attack.timer >= attack.duration) {
                    chargeCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 2.5f else YildirimHaniConfig.LIGHTNING_STRIKE_CONFIG.cooldown
                    enterRecovery(boss, YildirimHaniConfig.LIGHTNING_STRIKE_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.STORM_ULTIMATE -> {
                val cfg = YildirimHaniConfig.STORM_ULTIMATE_CONFIG
                attack.currentRadius = attack.maxRadius * p
                if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
                    val d = hypot(player.x - attack.originX, player.y - attack.originY)
                    val innerR = (attack.currentRadius - 32f).coerceAtLeast(0f)
                    if (d in innerR..(attack.currentRadius + player.radius * 0.45f)) {
                        dealAttackDamage(player, cfg.damage, player.x, player.y)
                    }
                }
                if (attack.timer >= attack.duration) {
                    pounceCooldownTimer = cfg.cooldown
                    enterRecovery(boss, cfg.recoveryDuration)
                }
            }
            BossAttackType.ARENA_JUDGMENT -> {
                if (attack.timer >= attack.duration) {
                    chargeCooldownTimer = if (phase == BossPhase.PHASE_3_ANCIENT_FURY) 2.8f else ErlikHanConfig.ARENA_JUDGMENT_CONFIG.cooldown
                    enterRecovery(boss, ErlikHanConfig.ARENA_JUDGMENT_CONFIG.recoveryDuration)
                }
            }
            BossAttackType.FINAL_CATACLYSM -> {
                val cfg = ErlikHanConfig.FINAL_CATACLYSM_CONFIG
                attack.currentRadius = attack.maxRadius * p
                if (!attack.hasHitPlayer && player.isAlive() && player.invulnTimer <= 0f) {
                    val d = hypot(player.x - attack.originX, player.y - attack.originY)
                    val innerR = (attack.currentRadius - 34f).coerceAtLeast(0f)
                    if (d in innerR..(attack.currentRadius + player.radius * 0.45f)) {
                        dealAttackDamage(player, cfg.damage, player.x, player.y)
                    }
                }
                if (attack.timer >= attack.duration) {
                    pounceCooldownTimer = cfg.cooldown
                    enterRecovery(boss, cfg.recoveryDuration)
                }
            }
            else -> enterRecovery(boss, 0.6f)
        }
    }

    private fun firePoisonSpread(boss: EnemyEntity) {
        val cfg = BataklikAnaConfig.POISON_SPREAD_CONFIG
        val baseAngle = atan2(attack.dirY, attack.dirX)
        val count = when (phase) {
            BossPhase.PHASE_3_ANCIENT_FURY -> 7
            BossPhase.PHASE_2_BLOOD_MOON -> 5
            else -> 3
        }
        val half = (count - 1) / 2f
        for (i in 0 until count) {
            val ang = baseAngle + (i - half) * BataklikAnaConfig.VOLLEY_SPREAD_RAD
            spawnProjectile(
                boss.x + cos(ang) * 24f,
                boss.y + sin(ang) * 24f,
                cos(ang) * cfg.speed,
                sin(ang) * cfg.speed,
                cfg.radius,
                cfg.damage,
                0xFF4ADE80,
            )
        }
        callbacks?.onIceVolleyFire(boss.x, boss.y, count)
    }

    private fun updateProjectiles(dt: Float, player: PlayerEntity) {
        for (i in projectiles.indices) {
            val proj = projectiles[i]
            if (!proj.active) continue
            proj.x += proj.vx * dt
            proj.y += proj.vy * dt
            proj.life += dt

            val outOfBounds = proj.x < -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS ||
                proj.x > GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS ||
                proj.y < -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS ||
                proj.y > GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS
            if (proj.life >= proj.maxLife || outOfBounds) {
                proj.clear()
                continue
            }

            if (!isPhaseTransitioning && !defeatDispatched && player.isAlive() && player.invulnTimer <= 0f) {
                val dist = hypot(player.x - proj.x, player.y - proj.y)
                if (dist <= proj.radius + player.radius - 2f) {
                    val scaledDamage = proj.damage * activeDamageMultiplier
                    if (player.takeDamage(scaledDamage)) {
                        callbacks?.onBossHitPlayer(scaledDamage, proj.x, proj.y)
                        callbacks?.onScreenShake(5.5f)
                    }
                    proj.clear()
                }
            }
        }
    }

    private fun updateZones(dt: Float, player: PlayerEntity) {
        for (i in zones.indices) {
            val z = zones[i]
            if (!z.active) continue
            z.timer += dt
            val total = z.telegraphDuration + z.activeDuration
            if (z.timer >= total) {
                z.clear()
                continue
            }
            if (!z.isTelegraphing) {
                if (!z.detonated) {
                    when (z.kind) {
                        BossZoneKind.SHADOW_JUDGMENT -> {
                            z.detonated = true
                            callbacks?.onShadowJudgmentDetonate(z.x, z.y, z.radius)
                            callbacks?.onScreenShake(7.5f)
                        }
                        BossZoneKind.LAVA_ERUPTION -> {
                            z.detonated = true
                            callbacks?.onLavaEruptionDetonate(z.x, z.y, z.radius)
                            callbacks?.onScreenShake(6.5f)
                        }
                        BossZoneKind.LIGHTNING_MARKER -> {
                            z.detonated = true
                            callbacks?.onLightningMarkerDetonate(z.x, z.y, z.radius)
                            callbacks?.onScreenShake(7.0f)
                        }
                        BossZoneKind.CITADEL_JUDGMENT -> {
                            z.detonated = true
                            callbacks?.onCitadelJudgmentDetonate(z.x, z.y, z.radius)
                            callbacks?.onScreenShake(8.0f)
                        }
                        else -> Unit
                    }
                }
                val dist = hypot(player.x - z.x, player.y - z.y)
                val inside = dist <= z.radius + player.radius * 0.25f
                if (inside) {
                    if (z.slowMultiplier < player.terrainSlowMultiplier) {
                        player.terrainSlowMultiplier = z.slowMultiplier
                    }
                    if (!isPhaseTransitioning && !defeatDispatched && !z.hasHitPlayer && z.damage > 0f && player.isAlive() && player.invulnTimer <= 0f) {
                        val scaledDamage = z.damage * activeDamageMultiplier
                        if (player.takeDamage(scaledDamage)) {
                            z.hasHitPlayer = true
                            callbacks?.onBossHitPlayer(scaledDamage, z.x, z.y)
                        }
                    }
                }
            }
        }
    }

    private fun spawnProjectile(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        radius: Float,
        damage: Float,
        colorHex: Long,
    ) {
        for (i in projectiles.indices) {
            if (!projectiles[i].active) {
                projectiles[i].init(x, y, vx, vy, radius, damage, colorHex = colorHex)
                return
            }
        }
    }

    private fun spawnZone(
        kind: BossZoneKind,
        x: Float,
        y: Float,
        radius: Float,
        telegraphSec: Float,
        activeSec: Float,
        damage: Float,
        slowMult: Float = 1f,
    ) {
        for (i in zones.indices) {
            if (!zones[i].active) {
                zones[i].init(kind, x, y, radius, telegraphSec, activeSec, damage, slowMult)
                return
            }
        }
    }

    private fun enterRecovery(boss: EnemyEntity, duration: Float) {
        boss.bossSkipContactDamage = false
        isBurrowed = false
        attack.state = BossAttackState.RECOVERY
        attack.timer = 0f
        attack.duration = duration.coerceAtLeast(0.25f)
        attack.jumpHeight = 0f
    }

    private fun updateRecovery(dt: Float, boss: EnemyEntity) {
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
        if (attack.hasHitPlayer || isPhaseTransitioning || defeatDispatched || !player.isAlive() || player.invulnTimer > 0f) return
        val scaledDamage = damage * activeDamageMultiplier
        if (player.takeDamage(scaledDamage)) {
            attack.hasHitPlayer = true
            callbacks?.onBossHitPlayer(scaledDamage, hitX, hitY)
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

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI) r -= TWO_PI
        while (r < -PI) r += TWO_PI
        return r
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

    companion object {
        const val MAX_BOSS_PROJECTILES = 32
        const val MAX_BOSS_ZONES = 14
        const val PHASE_TRANSITION_GRACE_SEC = 0.45f
        private const val TWO_PI = (PI * 2.0).toFloat()
    }
}
