package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.classes.HeroClassId
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Pooled sweeping sabre / class-signature attack arc emitted by the WeaponSystem.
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
    var attackStyle: HeroClassId = HeroClassId.WARRIOR
    var isHeavyCleave: Boolean = false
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
        style: HeroClassId = HeroClassId.WARRIOR,
        heavyCleave: Boolean = style == HeroClassId.WARRIOR,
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
        attackStyle = style
        isHeavyCleave = heavyCleave
        hitEnemyIds.clear()
    }

    override fun reset() {
        x = 0f
        y = 0f
        angle = 0f
        age = 0f
        attackStyle = HeroClassId.WARRIOR
        isHeavyCleave = false
        hitEnemyIds.clear()
    }
}

/**
 * Automatic class-styled primary weapon system for ALP.
 * Warrior swings a slower, wider heavy sword cleave with ground shock feel.
 * Archer fires a crisp bow-draw/release strike arc.
 * Shaman channels a mystic spirit-wave pulse.
 * Berserker unleashes fast, aggressive rending slashes.
 * Uses ObjectPool<SlashEffect> so attacks produce zero heap allocations.
 */
class WeaponSystem {
    var baseDamage: Float = GameConfig.WEAPON_BASE_DAMAGE
    var cooldown: Float = GameConfig.WEAPON_BASE_COOLDOWN
    var attackSpeedCooldownMultiplier: Float = 1f
    var range: Float = GameConfig.WEAPON_BASE_RANGE
    var arcWidth: Float = GameConfig.WEAPON_ARC_RADIANS
    var activeClassStyle: HeroClassId = HeroClassId.WARRIOR

    private var timer: Float = 0.25f
    private var swingToggle: Int = 1
    val slashPool: ObjectPool<SlashEffect> = ObjectPool(MAX_ACTIVE_SLASHES) { SlashEffect() }
    val activeSlashes: List<SlashEffect> get() = slashPool.active

    fun reset() {
        baseDamage = GameConfig.WEAPON_BASE_DAMAGE
        cooldown = GameConfig.WEAPON_BASE_COOLDOWN
        attackSpeedCooldownMultiplier = 1f
        range = GameConfig.WEAPON_BASE_RANGE
        arcWidth = GameConfig.WEAPON_ARC_RADIANS
        activeClassStyle = HeroClassId.WARRIOR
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
        val style = activeClassStyle
        val styleDuration = when (style) {
            HeroClassId.WARRIOR -> GameConfig.WEAPON_SLASH_DURATION * 1.28f
            HeroClassId.ARCHER -> GameConfig.WEAPON_SLASH_DURATION * 0.90f
            HeroClassId.SHAMAN -> GameConfig.WEAPON_SLASH_DURATION * 1.18f
            HeroClassId.BERSERKER -> GameConfig.WEAPON_SLASH_DURATION * 0.78f
        }
        val styleRange = when (style) {
            HeroClassId.WARRIOR -> range * 1.08f
            HeroClassId.ARCHER -> range * 1.05f
            HeroClassId.SHAMAN -> range * 1.04f
            HeroClassId.BERSERKER -> range * 0.96f
        }
        val styleArc = when (style) {
            HeroClassId.WARRIOR -> (arcWidth * 1.14f).coerceAtMost(2.55f)
            HeroClassId.ARCHER -> (arcWidth * 0.72f).coerceAtLeast(1.05f)
            HeroClassId.SHAMAN -> (arcWidth * 1.22f).coerceAtMost(2.75f)
            HeroClassId.BERSERKER -> (arcWidth * 1.02f).coerceAtMost(2.35f)
        }
        val cooldownFactor = when (style) {
            HeroClassId.WARRIOR -> 1.08f
            HeroClassId.ARCHER -> 0.98f
            HeroClassId.SHAMAN -> 1.04f
            HeroClassId.BERSERKER -> 0.86f
        }

        slash.init(
            originX = player.x,
            originY = player.y,
            slashAngle = targetAngle,
            slashRange = styleRange,
            slashArc = styleArc,
            slashDamage = baseDamage,
            slashDuration = styleDuration,
            direction = swingToggle,
            style = style,
            heavyCleave = style == HeroClassId.WARRIOR,
        )
        player.attackAnimDuration = styleDuration
        player.attackAnimTimer = styleDuration
        player.attackAnimAngle = targetAngle
        player.attackAnimSwingDir = swingToggle
        swingToggle = -swingToggle
        val safeSpeedMult = if (attackSpeedCooldownMultiplier.isFinite()) {
            attackSpeedCooldownMultiplier.coerceIn(0.75f, 1.0f)
        } else {
            1f
        }
        timer = (cooldown * cooldownFactor * safeSpeedMult).coerceAtLeast(GameConfig.WEAPON_MIN_COOLDOWN)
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
