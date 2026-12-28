package com.example.ergenekon.engine.hazards

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.model.HazardConfig
import com.example.ergenekon.model.HazardKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class HazardState {
    INACTIVE,
    TELEGRAPH,
    ACTIVE,
    COOLDOWN,
}

/**
 * Reusable pre-allocated environmental hazard slot.
 * Zero allocations during simulation ticks.
 */
class HazardInstance {
    var kind: HazardKind = HazardKind.CURSED_ROOTS
    var state: HazardState = HazardState.INACTIVE
    var x: Float = 0f
    var y: Float = 0f
    var radius: Float = 72f
    var timer: Float = 0f
    var duration: Float = 0f
    var damage: Float = 0f
    var slowMultiplier: Float = 1f
    var hasHitPlayer: Boolean = false
    var seed: Float = 0f

    // Region-specific secondary mechanics (pre-allocated primitives — zero GC)
    // FROZEN_PATCH_AND_ERUPTION: separate inner ice eruption event
    var secondaryState: Int = 0       // 0=waiting, 1=eruption telegraph, 2=eruption active, 3=done
    var secondaryTimer: Float = 0f
    var secondaryDuration: Float = 0f
    var eruptionRadius: Float = 0f
    var eruptionHasHit: Boolean = false

    // SHADOW_PULSE_ZONE: outward-expanding pulse ring radius
    var pulseRadius: Float = 0f

    // DUST_FISSURE: bounded low-alpha dust haze (never obscures actors or telegraphs)
    var dustAlpha: Float = 0f

    // Phase 9: SOUL_DRAIN_RING rotation angle for visual danger ring
    var rotationAngle: Float = 0f

    val progress: Float
        get() = if (duration > 0f) (timer / duration).coerceIn(0f, 1f) else 0f

    val secondaryProgress: Float
        get() = if (secondaryDuration > 0f) (secondaryTimer / secondaryDuration).coerceIn(0f, 1f) else 0f

    fun isActiveSlot(): Boolean = state != HazardState.INACTIVE

    fun clear() {
        state = HazardState.INACTIVE
        x = 0f
        y = 0f
        radius = 72f
        timer = 0f
        duration = 0f
        damage = 0f
        slowMultiplier = 1f
        hasHitPlayer = false
        seed = 0f
        secondaryState = 0
        secondaryTimer = 0f
        secondaryDuration = 0f
        eruptionRadius = 0f
        eruptionHasHit = false
        pulseRadius = 0f
        dustAlpha = 0f
        rotationAngle = 0f
    }
}

interface HazardCallbacks {
    fun onHazardActivated(kind: HazardKind, x: Float, y: Float, radius: Float) {}
    fun onHazardHitPlayer(kind: HazardKind, damage: Float, x: Float, y: Float) {}
    fun onIceEruptionTriggered(x: Float, y: Float, radius: Float) {}
}

/**
 * Allocation-free regional environmental hazard controller driven by GameEngine.step().
 *
 * Distinct per-region mechanics:
 * - CURSED_ROOTS: Root cluster telegraphs, erupts for a single hit + snare slow inside marked area, short recovery.
 * - FROZEN_PATCH_AND_ERUPTION: Persistent slowing ice patch (zero continuous contact damage) + separate
 *   telegraphed inner ice eruption event dealing a single burst hit.
 * - DUST_FISSURE: Ground fissure warns along crack line, splits open for a single burst hit and brief
 *   low-alpha dust cloud (never hides enemies or telegraphs).
 * - SHADOW_PULSE_ZONE: Spectral energy gathers inward, then an expanding pulse ring sweeps outward;
 *   moving outside the marked radius safely avoids damage.
 */
class HazardSystem(
    private val random: Random = Random.Default,
) {
    val slots: Array<HazardInstance> = Array(MAX_HAZARDS) { HazardInstance() }
    var callbacks: HazardCallbacks? = null

    private var spawnTimer: Float = INITIAL_SPAWN_DELAY_SEC
    private var globalCooldownTimer: Float = 0f

    val activeHazardCount: Int
        get() {
            var count = 0
            for (i in slots.indices) {
                if (slots[i].state == HazardState.TELEGRAPH || slots[i].state == HazardState.ACTIVE) {
                    count++
                }
            }
            return count
        }

    fun reset(initialDelaySec: Float = INITIAL_SPAWN_DELAY_SEC) {
        for (i in slots.indices) {
            slots[i].clear()
        }
        spawnTimer = initialDelaySec.coerceAtLeast(0.4f)
        globalCooldownTimer = 0f
    }

    /**
     * Releases all active hazards cleanly (called on stage clear, death, return to menu).
     */
    fun stopAndClear() {
        for (i in slots.indices) {
            slots[i].clear()
        }
        spawnTimer = INITIAL_SPAWN_DELAY_SEC
        globalCooldownTimer = 0f
    }

    fun update(
        rawDt: Float,
        config: HazardConfig,
        player: PlayerEntity,
        stageClearPending: Boolean,
        damageMultiplier: Float = 1f,
        intervalMultiplier: Float = 1f,
    ) {
        player.terrainSlowMultiplier = 1f
        if (stageClearPending || !player.isAlive()) {
            return
        }
        if (!rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_DELTA_SECONDS)
        val safeDmgMult = if (damageMultiplier.isFinite()) damageMultiplier.coerceIn(0.5f, 2.5f) else 1f
        val safeIntMult = if (intervalMultiplier.isFinite()) intervalMultiplier.coerceIn(0.5f, 1.5f) else 1f

        if (globalCooldownTimer > 0f) {
            globalCooldownTimer = (globalCooldownTimer - dt).coerceAtLeast(0f)
        }

        var strongestSlow = 1f
        for (i in slots.indices) {
            val h = slots[i]
            if (h.state == HazardState.INACTIVE) continue

            h.timer += dt
            when (h.state) {
                HazardState.TELEGRAPH -> {
                    // Strictly ZERO damage during warning window for all four hazard types
                    h.pulseRadius = 0f
                    h.dustAlpha = 0f
                    if (h.timer >= h.duration) {
                        h.state = HazardState.ACTIVE
                        h.timer = 0f
                        h.duration = config.activeSec
                        h.hasHitPlayer = false
                        h.pulseRadius = if (h.kind == HazardKind.SHADOW_PULSE_ZONE || h.kind == HazardKind.SOUL_DRAIN_RING) 12f else 0f
                        h.dustAlpha = if (h.kind == HazardKind.DUST_FISSURE || h.kind == HazardKind.LAVA_FISSURE) MAX_DUST_ALPHA else 0f
                        if (h.kind == HazardKind.FROZEN_PATCH_AND_ERUPTION || h.kind == HazardKind.POISON_POOL_AND_ROOTS) {
                            h.secondaryState = 0
                            h.secondaryTimer = 0f
                            h.secondaryDuration = (config.activeSec * 0.22f).coerceAtLeast(0.35f)
                            h.eruptionRadius = (h.radius * 0.62f).coerceAtLeast(28f)
                            h.eruptionHasHit = false
                        }
                        callbacks?.onHazardActivated(h.kind, h.x, h.y, h.radius)
                    }
                }
                HazardState.ACTIVE -> {
                    val dist = hypot(player.x - h.x, player.y - h.y)
                    val inside = dist <= h.radius + player.radius * 0.25f

                    when (h.kind) {
                        HazardKind.CURSED_ROOTS -> {
                            // Roots emerge: snare slow + single hit inside marked root area
                            if (inside) {
                                if (h.slowMultiplier < strongestSlow) strongestSlow = h.slowMultiplier
                                tryHitPlayerOnce(h, player)
                            }
                        }

                        HazardKind.FROZEN_PATCH_AND_ERUPTION -> {
                            // Frozen patch only slows — NO repeated patch contact damage!
                            if (inside && h.slowMultiplier < strongestSlow) {
                                strongestSlow = h.slowMultiplier
                            }
                            updateIceEruption(h, dt, dist, player)
                        }

                        HazardKind.DUST_FISSURE -> {
                            // Fissure splits open for one burst hit + bounded low-alpha dust cloud
                            val fade = (1f - h.progress).coerceIn(0f, 1f)
                            h.dustAlpha = (MAX_DUST_ALPHA * fade).coerceIn(0f, MAX_DUST_ALPHA)
                            if (inside) {
                                if (h.slowMultiplier < strongestSlow) strongestSlow = h.slowMultiplier
                                tryHitPlayerOnce(h, player)
                            }
                        }

                        HazardKind.SHADOW_PULSE_ZONE -> {
                            // Outward expanding pulse ring — players outside h.radius escape completely
                            val p = h.progress
                            h.pulseRadius = (12f + (h.radius - 12f) * p).coerceIn(12f, h.radius)
                            val bandHalfWidth = 22f
                            val hitByWave = dist <= h.radius && kotlin.math.abs(dist - h.pulseRadius) <= bandHalfWidth + player.radius * 0.25f
                            if (hitByWave) {
                                tryHitPlayerOnce(h, player)
                            }
                        }

                        HazardKind.LAVA_FISSURE -> {
                            // Volcanic fissure erupts with a single burst hit + brief ember haze & heat slow
                            val fade = (1f - h.progress).coerceIn(0f, 1f)
                            h.dustAlpha = (MAX_DUST_ALPHA * fade).coerceIn(0f, MAX_DUST_ALPHA)
                            if (inside) {
                                if (h.slowMultiplier < strongestSlow) strongestSlow = h.slowMultiplier
                                tryHitPlayerOnce(h, player)
                            }
                        }

                        HazardKind.POISON_POOL_AND_ROOTS -> {
                            // Toxic pool slows gently (no spam ticks) + inner telegraphed grasping root burst
                            if (inside && h.slowMultiplier < strongestSlow) {
                                strongestSlow = h.slowMultiplier
                            }
                            updateIceEruption(h, dt, dist, player)
                        }

                        HazardKind.LIGHTNING_STRIKE_ZONE -> {
                            // Sharp lightning strike burst once when telegraph finishes + brief static slow
                            if (inside) {
                                if (h.slowMultiplier < strongestSlow) strongestSlow = h.slowMultiplier
                                if (h.timer <= 0.45f) {
                                    tryHitPlayerOnce(h, player)
                                }
                            }
                        }

                        HazardKind.SOUL_DRAIN_RING -> {
                            // Rotating crimson/violet danger ring sweeping outward with safe escape outside radius
                            h.rotationAngle += dt * 3.4f
                            val p = h.progress
                            h.pulseRadius = (14f + (h.radius - 14f) * p).coerceIn(14f, h.radius)
                            val bandHalfWidth = 22f
                            if (inside && h.slowMultiplier < strongestSlow) {
                                strongestSlow = h.slowMultiplier
                            }
                            val hitByRing = dist <= h.radius && kotlin.math.abs(dist - h.pulseRadius) <= bandHalfWidth + player.radius * 0.25f
                            if (hitByRing) {
                                tryHitPlayerOnce(h, player)
                            }
                        }
                    }

                    if (h.timer >= h.duration) {
                        h.state = HazardState.COOLDOWN
                        h.timer = 0f
                        h.dustAlpha = 0f
                        h.pulseRadius = 0f
                        h.secondaryState = 0
                        val recoveryFactor = if (h.kind == HazardKind.CURSED_ROOTS) 0.28f else 0.22f
                        h.duration = (config.spawnIntervalSec * recoveryFactor).coerceAtLeast(0.45f)
                    }
                }
                HazardState.COOLDOWN -> {
                    h.dustAlpha = 0f
                    if (h.timer >= h.duration) {
                        h.clear()
                    }
                }
                HazardState.INACTIVE -> Unit
            }
        }
        player.terrainSlowMultiplier = strongestSlow

        spawnTimer -= dt
        if (spawnTimer <= 0f && globalCooldownTimer <= 0f && activeHazardCount < config.maxActive) {
            val slot = findFreeSlot()
            if (slot != null && spawnAtSafePosition(slot, config, player.x, player.y)) {
                if (safeDmgMult != 1f) {
                    slot.damage *= safeDmgMult
                }
                val scaledInterval = (config.spawnIntervalSec * safeIntMult).coerceAtLeast(1.4f)
                spawnTimer = scaledInterval
                globalCooldownTimer = scaledInterval * 0.28f
            } else {
                spawnTimer = 0.75f
            }
        }
    }

    private fun updateIceEruption(
        h: HazardInstance,
        dt: Float,
        distToPlayer: Float,
        player: PlayerEntity,
    ) {
        h.secondaryTimer += dt
        when (h.secondaryState) {
            0 -> {
                // Brief calm icy patch before inner eruption warning begins
                if (h.secondaryTimer >= h.secondaryDuration) {
                    h.secondaryState = 1
                    h.secondaryTimer = 0f
                    h.secondaryDuration = ICE_ERUPTION_TELEGRAPH_SEC
                }
            }
            1 -> {
                // Separate eruption telegraph: strictly zero damage
                if (h.secondaryTimer >= h.secondaryDuration) {
                    h.secondaryState = 2
                    h.secondaryTimer = 0f
                    h.secondaryDuration = ICE_ERUPTION_ACTIVE_SEC
                    callbacks?.onIceEruptionTriggered(h.x, h.y, h.eruptionRadius)
                }
            }
            2 -> {
                // Separate eruption detonation: single burst hit inside inner eruption radius
                if (!h.eruptionHasHit &&
                    distToPlayer <= h.eruptionRadius + player.radius * 0.25f &&
                    h.damage > 0f &&
                    player.invulnTimer <= 0f
                ) {
                    if (player.takeDamage(h.damage)) {
                        h.eruptionHasHit = true
                        h.hasHitPlayer = true
                        callbacks?.onHazardHitPlayer(h.kind, h.damage, player.x, player.y)
                    }
                }
                if (h.secondaryTimer >= h.secondaryDuration) {
                    h.secondaryState = 3
                    h.secondaryTimer = 0f
                    h.secondaryDuration = 0f
                }
            }
            else -> Unit
        }
    }

    private fun tryHitPlayerOnce(h: HazardInstance, player: PlayerEntity) {
        if (!h.hasHitPlayer && h.damage > 0f && player.invulnTimer <= 0f) {
            if (player.takeDamage(h.damage)) {
                h.hasHitPlayer = true
                callbacks?.onHazardHitPlayer(h.kind, h.damage, player.x, player.y)
            }
        }
    }

    /**
     * Spawns a hazard directly at the given coordinate (used in deterministic tests).
     * Returns null if no free slot exists.
     */
    fun spawnDirect(
        x: Float,
        y: Float,
        config: HazardConfig,
    ): HazardInstance? {
        val slot = findFreeSlot() ?: return null
        val margin = GameConfig.ARENA_WALL_THICKNESS + config.radius + 12f
        val safeX = (if (x.isFinite()) x else 0f).coerceIn(
            -GameConfig.ARENA_HALF_WIDTH + margin,
            GameConfig.ARENA_HALF_WIDTH - margin,
        )
        val safeY = (if (y.isFinite()) y else 0f).coerceIn(
            -GameConfig.ARENA_HALF_HEIGHT + margin,
            GameConfig.ARENA_HALF_HEIGHT - margin,
        )
        initSlot(slot, config, safeX, safeY)
        return slot
    }

    private fun spawnAtSafePosition(
        slot: HazardInstance,
        config: HazardConfig,
        playerX: Float,
        playerY: Float,
    ): Boolean {
        val minDist = (config.minPlayerDist).coerceAtLeast(config.radius + GameConfig.PLAYER_RADIUS + 20f)
        val maxDist = (config.maxPlayerDist).coerceAtLeast(minDist + 40f)
        val margin = GameConfig.ARENA_WALL_THICKNESS + config.radius + 16f
        val minX = -GameConfig.ARENA_HALF_WIDTH + margin
        val maxX = GameConfig.ARENA_HALF_WIDTH - margin
        val minY = -GameConfig.ARENA_HALF_HEIGHT + margin
        val maxY = GameConfig.ARENA_HALF_HEIGHT - margin

        for (attempt in 0 until 12) {
            val angle = random.nextFloat() * TWO_PI
            val dist = minDist + random.nextFloat() * (maxDist - minDist)
            val cx = (playerX + cos(angle) * dist).coerceIn(minX, maxX)
            val cy = (playerY + sin(angle) * dist).coerceIn(minY, maxY)
            if (hypot(cx - playerX, cy - playerY) < minDist) continue
            if (overlapsExisting(cx, cy, config.radius * 1.4f)) continue

            initSlot(slot, config, cx, cy)
            return true
        }
        return false
    }

    private fun initSlot(
        slot: HazardInstance,
        config: HazardConfig,
        x: Float,
        y: Float,
    ) {
        slot.clear()
        slot.kind = config.kind
        slot.state = HazardState.TELEGRAPH
        slot.x = x
        slot.y = y
        slot.radius = config.radius
        slot.timer = 0f
        slot.duration = config.telegraphSec.coerceAtLeast(0.35f)
        slot.damage = config.damage
        slot.slowMultiplier = (1f - config.slowFactor).coerceIn(0.45f, 1.0f)
        slot.seed = random.nextFloat() * 10f
    }

    private fun overlapsExisting(x: Float, y: Float, minSep: Float): Boolean {
        val sepSq = minSep * minSep
        for (i in slots.indices) {
            val h = slots[i]
            if (h.state == HazardState.INACTIVE) continue
            val dx = h.x - x
            val dy = h.y - y
            if (dx * dx + dy * dy < sepSq) return true
        }
        return false
    }

    private fun findFreeSlot(): HazardInstance? {
        for (i in slots.indices) {
            if (slots[i].state == HazardState.INACTIVE) return slots[i]
        }
        return null
    }

    companion object {
        const val MAX_HAZARDS = 8
        const val INITIAL_SPAWN_DELAY_SEC = 2.6f
        const val MAX_DUST_ALPHA = 0.28f
        const val ICE_ERUPTION_TELEGRAPH_SEC = 0.72f
        const val ICE_ERUPTION_ACTIVE_SEC = 0.34f
        private const val TWO_PI = (PI * 2.0).toFloat()
    }
}
