package com.example.ergenekon.engine

import androidx.compose.ui.graphics.Color
import kotlin.random.Random

/**
 * Pooled spark/ember/shard particle for juicy retro pixel-art feedback.
 */
class Particle : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var size: Float = 4f
    var age: Float = 0f
    var lifetime: Float = 0.4f
    var color: Color = Color(0xFF22D3EE)

    fun init(
        spawnX: Float,
        spawnY: Float,
        velX: Float,
        velY: Float,
        pxSize: Float,
        life: Float,
        tint: Color,
    ) {
        x = spawnX
        y = spawnY
        vx = velX
        vy = velY
        size = pxSize
        age = 0f
        lifetime = life.coerceAtLeast(0.01f)
        color = tint
    }

    val alpha: Float get() = (1f - age / lifetime).coerceIn(0f, 1f)

    override fun reset() {
        x = 0f
        y = 0f
        age = 0f
        vx = 0f
        vy = 0f
        lifetime = 0.4f
    }
}

/**
 * Visual style for pooled floating combat popups so players can distinguish
 * normal hits, crits, blocked/shield-absorbed hits, immunity, healing, and overhealing.
 */
enum class DamageTextStyle {
    NORMAL,
    CRIT,
    BLOCKED,
    IMMUNE,
    HEAL,
    OVERHEAL,
    STATUS,
}

/**
 * Pooled floating combat damage number.
 */
class DamageText : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var x: Float = 0f
    var y: Float = 0f
    var vy: Float = -48f
    var text: String = ""
    var age: Float = 0f
    var lifetime: Float = 0.55f
    var isCritical: Boolean = false
    var style: DamageTextStyle = DamageTextStyle.NORMAL
    var color: Color = Color(0xFFF2C94C)

    fun init(
        spawnX: Float,
        spawnY: Float,
        valueText: String,
        tint: Color,
        crit: Boolean = false,
        random: Random = Random.Default,
        textStyle: DamageTextStyle = if (crit) DamageTextStyle.CRIT else DamageTextStyle.NORMAL,
    ) {
        x = spawnX + (random.nextFloat() * 14f - 7f)
        y = spawnY - 10f
        style = textStyle
        vy = when (textStyle) {
            DamageTextStyle.CRIT -> -72f
            DamageTextStyle.STATUS -> -62f
            DamageTextStyle.HEAL, DamageTextStyle.OVERHEAL -> -42f
            DamageTextStyle.IMMUNE, DamageTextStyle.BLOCKED -> -38f
            DamageTextStyle.NORMAL -> -46f
        }
        text = valueText
        age = 0f
        lifetime = when (textStyle) {
            DamageTextStyle.CRIT, DamageTextStyle.STATUS -> 0.72f
            DamageTextStyle.BLOCKED, DamageTextStyle.IMMUNE -> 0.62f
            DamageTextStyle.HEAL, DamageTextStyle.OVERHEAL -> 0.68f
            DamageTextStyle.NORMAL -> 0.52f
        }
        color = tint
        isCritical = crit || textStyle == DamageTextStyle.CRIT
    }

    val alpha: Float get() = (1f - age / lifetime).coerceIn(0f, 1f)

    override fun reset() {
        x = 0f
        y = 0f
        vy = -48f
        text = ""
        age = 0f
        lifetime = 0.55f
        isCritical = false
        style = DamageTextStyle.NORMAL
    }
}

/**
 * Pooled expanding crisp impact ring + optional diagonal cross-flash
 * for punchy action hit, crit, kill, and combo-milestone feedback.
 */
class ImpactRing : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var x: Float = 0f
    var y: Float = 0f
    var startRadius: Float = 8f
    var endRadius: Float = 44f
    var strokeWidth: Float = 4f
    var age: Float = 0f
    var lifetime: Float = 0.22f
    var color: Color = Color(0xFF22D3EE)
    var drawCrossFlash: Boolean = false

    fun init(
        spawnX: Float,
        spawnY: Float,
        fromRadius: Float,
        toRadius: Float,
        width: Float,
        life: Float,
        tint: Color,
        crossFlash: Boolean = false,
    ) {
        x = spawnX
        y = spawnY
        startRadius = fromRadius
        endRadius = toRadius
        strokeWidth = width
        age = 0f
        lifetime = life.coerceAtLeast(0.05f)
        color = tint
        drawCrossFlash = crossFlash
    }

    val progress: Float get() = (age / lifetime).coerceIn(0f, 1f)
    val currentRadius: Float get() = startRadius + (endRadius - startRadius) * (1f - (1f - progress) * (1f - progress))
    val alpha: Float get() = (1f - progress).coerceIn(0f, 1f)

    override fun reset() {
        x = 0f
        y = 0f
        age = 0f
        lifetime = 0.22f
        drawCrossFlash = false
    }
}

object EffectsHelper {
    private const val TWO_PI = (Math.PI * 2.0).toFloat()

    fun burstParticles(
        pool: ObjectPool<Particle>,
        x: Float,
        y: Float,
        count: Int,
        speedMin: Float,
        speedMax: Float,
        colorA: Color,
        colorB: Color,
        size: Float = 5f,
        random: Random = Random.Default,
    ) {
        for (i in 0 until count) {
            val p = pool.obtain() ?: return
            val angle = random.nextFloat() * TWO_PI
            val speed = speedMin + random.nextFloat() * (speedMax - speedMin)
            p.init(
                spawnX = x,
                spawnY = y,
                velX = kotlin.math.cos(angle) * speed,
                velY = kotlin.math.sin(angle) * speed,
                pxSize = size * (0.7f + random.nextFloat() * 0.6f),
                life = 0.25f + random.nextFloat() * 0.28f,
                tint = if (random.nextBoolean()) colorA else colorB,
            )
        }
    }

    fun updateParticles(dt: Float, pool: ObjectPool<Particle>) {
        if (!dt.isFinite() || dt <= 0f) return
        val damping = (1f - 3.5f * dt).coerceAtLeast(0f)
        val active = pool.active
        var i = active.lastIndex
        while (i >= 0) {
            val p = active[i]
            p.age += dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= damping
            p.vy *= damping
            if (p.age >= p.lifetime) {
                pool.releaseAtActiveIndex(i)
            }
            i--
        }
    }

    fun updateDamageTexts(dt: Float, pool: ObjectPool<DamageText>) {
        if (!dt.isFinite() || dt <= 0f) return
        val damping = (1f - 2.2f * dt).coerceAtLeast(0f)
        val active = pool.active
        var i = active.lastIndex
        while (i >= 0) {
            val d = active[i]
            d.age += dt
            d.y += d.vy * dt
            d.vy *= damping
            if (d.age >= d.lifetime) {
                pool.releaseAtActiveIndex(i)
            }
            i--
        }
    }

    fun updateImpactRings(dt: Float, pool: ObjectPool<ImpactRing>) {
        if (!dt.isFinite() || dt <= 0f) return
        val active = pool.active
        var i = active.lastIndex
        while (i >= 0) {
            val r = active[i]
            r.age += dt
            if (r.age >= r.lifetime) {
                pool.releaseAtActiveIndex(i)
            }
            i--
        }
    }
}
