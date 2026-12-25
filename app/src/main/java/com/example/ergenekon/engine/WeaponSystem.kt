package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Active sweeping sabre (kilij) slash arc emitted by the WeaponSystem.
 */
class SlashEffect {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var angle: Float = 0f
    var range: Float = GameConfig.WEAPON_BASE_RANGE
    var arcWidth: Float = GameConfig.WEAPON_ARC_RADIANS
    var damage: Float = GameConfig.WEAPON_BASE_DAMAGE
    var age: Float = 0f
    var duration: Float = GameConfig.WEAPON_SLASH_DURATION
    var swingDirection: Int = 1 // Alternates forehand / backhand
    val hitEnemyIds: HashSet<Int> = HashSet()

    val progress: Float get() = (age / duration).coerceIn(0f, 1f)
}

/**
 * Automatic curved sabre (Kilij) weapon system for ALP.
 * Aims toward the nearest enemy in range (or facing direction) and swings on a cooldown timer.
 */
class WeaponSystem {
    var baseDamage: Float = GameConfig.WEAPON_BASE_DAMAGE
    var cooldown: Float = GameConfig.WEAPON_BASE_COOLDOWN
    var range: Float = GameConfig.WEAPON_BASE_RANGE
    var arcWidth: Float = GameConfig.WEAPON_ARC_RADIANS

    private var timer: Float = 0.25f
    private var swingToggle: Int = 1
    private val slashesList: MutableList<SlashEffect> = ArrayList(4)
    val activeSlashes: List<SlashEffect> get() = slashesList

    fun reset() {
        baseDamage = GameConfig.WEAPON_BASE_DAMAGE
        cooldown = GameConfig.WEAPON_BASE_COOLDOWN
        range = GameConfig.WEAPON_BASE_RANGE
        arcWidth = GameConfig.WEAPON_ARC_RADIANS
        timer = 0.25f
        swingToggle = 1
        slashesList.clear()
    }

    fun update(
        dt: Float,
        player: PlayerEntity,
        enemies: List<EnemyEntity>,
        onSlashTriggered: () -> Unit,
    ) {
        // Advance existing slashes and keep them anchored near player
        var i = slashesList.lastIndex
        while (i >= 0) {
            val slash = slashesList[i]
            slash.age += dt
            slash.x = player.x
            slash.y = player.y
            if (slash.age >= slash.duration) {
                slashesList.removeAt(i)
            }
            i--
        }

        timer -= dt
        if (timer > 0f) return

        // Find nearest enemy to aim the automatic sabre intelligently
        val targetAngle = findTargetAngle(player, enemies)
        val slash = SlashEffect().apply {
            active = true
            x = player.x
            y = player.y
            angle = targetAngle
            range = this@WeaponSystem.range
            arcWidth = this@WeaponSystem.arcWidth
            damage = this@WeaponSystem.baseDamage
            duration = GameConfig.WEAPON_SLASH_DURATION
            swingDirection = swingToggle
        }
        swingToggle = -swingToggle
        slashesList.add(slash)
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
            if (!e.active) continue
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
}
