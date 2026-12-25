package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Pooled sweeping sabre (kilij) slash arc emitted by the WeaponSystem.
 * Reuses its hitEnemyIds HashSet across swings to eliminate per-attack allocations.
 */
class SlashEffect : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var x: Float = 0f
    var y: Float = 0f
    var angle: Float = 0f
    var range: Float = GameConfig.WEAPON_BASE_RANGE
    var arcWidth: Float = GameConfig.WEAPON_ARC_RADIANS
    var damage: Float = GameConfig.WEAPON_BASE_DAMAGE
    var age: Float = 0f
    var duration: Float = GameConfig.WEAPON_SLASH_DURATION
    var swingDirection: Int = 1 // Alternates forehand / backhand
    val hitEnemyIds: HashSet<Int> = HashSet(16)

    val progress: Float get() = if (duration > 0f) (age / duration).coerceIn(0f, 1f) else 1f

    fun init(
        originX: Float,
        originY: Float,
        slashAngle: Float,
        slashRange: Float,
        slashArc: Float,
        slashDamage: Float,
        slashDuration: Float,
        direction: Int,
    ) {
        x = originX
        y = originY
        angle = slashAngle
        range = slashRange
        arcWidth = slashArc
        damage = slashDamage
        age = 0f
        duration = slashDuration.coerceAtLeast(0.01f)
        swingDirection = direction
        hitEnemyIds.clear()
    }

    override fun reset() {
        x = 0f
        y = 0f
        angle = 0f
        age = 0f
        hitEnemyIds.clear()
    }
}

/**
 * Automatic curved sabre (Kilij) weapon system for ALP.
 * Aims toward the nearest enemy in range (or facing direction) and swings on a cooldown timer.
 * Uses ObjectPool<SlashEffect> so attacks produce zero heap allocations.
 */
class WeaponSystem {
    var baseDamage: Float = GameConfig.WEAPON_BASE_DAMAGE
    var cooldown: Float = GameConfig.WEAPON_BASE_COOLDOWN
    var range: Float = GameConfig.WEAPON_BASE_RANGE
    var arcWidth: Float = GameConfig.WEAPON_ARC_RADIANS

    private var timer: Float = 0.25f
    private var swingToggle: Int = 1
    val slashPool: ObjectPool<SlashEffect> = ObjectPool(MAX_ACTIVE_SLASHES) { SlashEffect() }
    val activeSlashes: List<SlashEffect> get() = slashPool.active

    fun reset() {
        baseDamage = GameConfig.WEAPON_BASE_DAMAGE
        cooldown = GameConfig.WEAPON_BASE_COOLDOWN
        range = GameConfig.WEAPON_BASE_RANGE
        arcWidth = GameConfig.WEAPON_ARC_RADIANS
        timer = 0.25f
        swingToggle = 1
        slashPool.releaseAll()
    }

    fun releaseAllSlashes() {
        slashPool.releaseAll()
    }

    fun update(
        dt: Float,
        player: PlayerEntity,
        enemies: List<EnemyEntity>,
        onSlashTriggered: () -> Unit,
    ) {
        if (!dt.isFinite() || dt <= 0f) return

        // Advance existing slashes and keep them anchored to the player
        val slashes = slashPool.active
        var i = slashes.lastIndex
        while (i >= 0) {
            val slash = slashes[i]
            slash.age += dt
            slash.x = player.x
            slash.y = player.y
            if (slash.age >= slash.duration) {
                slashPool.releaseAtActiveIndex(i)
            }
            i--
        }

        timer -= dt
        if (timer > 0f) return

        val slash = slashPool.obtain() ?: return
        val targetAngle = findTargetAngle(player, enemies)
        slash.init(
            originX = player.x,
            originY = player.y,
            slashAngle = targetAngle,
            slashRange = range,
            slashArc = arcWidth,
            slashDamage = baseDamage,
            slashDuration = GameConfig.WEAPON_SLASH_DURATION,
            direction = swingToggle,
        )
        swingToggle = -swingToggle
        timer = cooldown.coerceAtLeast(GameConfig.WEAPON_MIN_COOLDOWN)
        onSlashTriggered()
    }

    private fun findTargetAngle(player: PlayerEntity, enemies: List<EnemyEntity>): Float {
        var nearestDistSq = Float.MAX_VALUE
        var nearestX = player.x + player.facingX
        var nearestY = player.y + player.facingY
        var found = false

        val seekMaxSq = (range * 3.1f) * (range * 3.1f)
        for (i in enemies.indices) {
            val e = enemies[i]
            if (!e.active || e.hp <= 0f) continue
            val dx = e.x - player.x
            val dy = e.y - player.y
            val dSq = dx * dx + dy * dy
            if (dSq < nearestDistSq && dSq < seekMaxSq) {
                nearestDistSq = dSq
                nearestX = e.x
                nearestY = e.y
                found = true
            }
        }

        return if (found && hypot(nearestX - player.x, nearestY - player.y) > 0.1f) {
            atan2(nearestY - player.y, nearestX - player.x)
        } else {
            atan2(player.facingY, player.facingX)
        }
    }

    companion object {
        private const val MAX_ACTIVE_SLASHES = 8
    }
}
