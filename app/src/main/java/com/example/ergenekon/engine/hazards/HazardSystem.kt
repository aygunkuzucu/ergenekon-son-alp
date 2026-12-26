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

    val progress: Float
        get() = if (duration > 0f) (timer / duration).coerceIn(0f, 1f) else 0f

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
    }
}

interface HazardCallbacks {
    fun onHazardActivated(kind: HazardKind, x: Float, y: Float, radius: Float) {}
    fun onHazardHitPlayer(kind: HazardKind, damage: Float, x: Float, y: Float) {}
}

/**
 * Allocation-free regional environmental hazard controller driven by GameEngine.step().
 *
 * Guarantees:
 * - Zero damage during TELEGRAPH state (fair warning before damage).
 * - Hazards never spawn directly on top of the player.
 * - Single damage hit per activation cycle per hazard instance.
 * - Temporary movement slow applied via PlayerEntity.terrainSlowMultiplier (never mutates moveSpeed).
 * - Immediate cleanup on reset(), stage clear, game over, or return to menu.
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
    ) {
        player.terrainSlowMultiplier = 1f
        if (stageClearPending || !player.isAlive()) {
            return
        }
        if (!rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_DELTA_SECONDS)

        if (globalCooldownTimer > 0f) {
            globalCooldownTimer = (globalCooldownTimer - dt).coerceAtLeast(0f)
        }

        // Advance active/telegraphing/cooling hazards
        var strongestSlow = 1f
        for (i in slots.indices) {
            val h = slots[i]
            if (h.state == HazardState.INACTIVE) continue

            h.timer += dt
            when (h.state) {
                HazardState.TELEGRAPH -> {
                    // Strictly ZERO damage during warning window
                    if (h.timer >= h.duration) {
                        h.state = HazardState.ACTIVE
                        h.timer = 0f
                        h.duration = config.activeSec
                        h.hasHitPlayer = false
                        callbacks?.onHazardActivated(h.kind, h.x, h.y, h.radius)
                    }
                }
                HazardState.ACTIVE -> {
                    val dist = hypot(player.x - h.x, player.y - h.y)
                    val inside = dist <= h.radius + player.radius * 0.25f
                    if (inside) {
                        if (h.slowMultiplier < strongestSlow) {
                            strongestSlow = h.slowMultiplier
                        }
                        if (!h.hasHitPlayer && h.damage > 0f && player.invulnTimer <= 0f) {
                            if (player.takeDamage(h.damage)) {
                                h.hasHitPlayer = true
                                callbacks?.onHazardHitPlayer(h.kind, h.damage, player.x, player.y)
                            }
                        }
                    }
                    if (h.timer >= h.duration) {
                        h.state = HazardState.COOLDOWN
                        h.timer = 0f
                        h.duration = (config.spawnIntervalSec * 0.22f).coerceAtLeast(0.4f)
                    }
                }
                HazardState.COOLDOWN -> {
                    if (h.timer >= h.duration) {
                        h.clear()
                    }
                }
                HazardState.INACTIVE -> Unit
            }
        }
        player.terrainSlowMultiplier = strongestSlow

        // Spawn next regional hazard respecting cap & interval
        spawnTimer -= dt
        if (spawnTimer <= 0f && globalCooldownTimer <= 0f && activeHazardCount < config.maxActive) {
            val slot = findFreeSlot()
            if (slot != null && spawnAtSafePosition(slot, config, player.x, player.y)) {
                spawnTimer = config.spawnIntervalSec
                globalCooldownTimer = config.spawnIntervalSec * 0.28f
            } else {
                spawnTimer = 0.75f
            }
        }
    }

    /**
     * Spawns a hazard directly at the given coordinate (used in deterministic tests).
     * Returns false if no free slot exists.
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
        slot.kind = config.kind
        slot.state = HazardState.TELEGRAPH
        slot.x = safeX
        slot.y = safeY
        slot.radius = config.radius
        slot.timer = 0f
        slot.duration = config.telegraphSec.coerceAtLeast(0.35f)
        slot.damage = config.damage
        slot.slowMultiplier = (1f - config.slowFactor).coerceIn(0.45f, 1.0f)
        slot.hasHitPlayer = false
        slot.seed = random.nextFloat() * 10f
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

            slot.kind = config.kind
            slot.state = HazardState.TELEGRAPH
            slot.x = cx
            slot.y = cy
            slot.radius = config.radius
            slot.timer = 0f
            slot.duration = config.telegraphSec.coerceAtLeast(0.35f)
            slot.damage = config.damage
            slot.slowMultiplier = (1f - config.slowFactor).coerceIn(0.45f, 1.0f)
            slot.hasHitPlayer = false
            slot.seed = random.nextFloat() * 10f
            return true
        }
        return false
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
        private const val TWO_PI = (PI * 2.0).toFloat()
    }
}
