package com.example.ergenekon.engine

import androidx.compose.ui.graphics.Color
import kotlin.random.Random

/**
 * Pooled spark/ember/shard particle for juicy retro pixel-art feedback.
 */
class Particle : Poolable {
    override var active: Boolean = false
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
        lifetime = life
        color = tint
    }

    val alpha: Float get() = (1f - age / lifetime).coerceIn(0f, 1f)

    override fun reset() {
        age = 0f
        vx = 0f
        vy = 0f
    }
}

/**
 * Pooled floating combat damage number.
 */
class DamageText : Poolable {
    override var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vy: Float = -48f
    var text: String = ""
    var age: Float = 0f
    var lifetime: Float = 0.55f
    var isCritical: Boolean = false
    var color: Color = Color(0xFFF2C94C)

    fun init(spawnX: Float, spawnY: Float, valueText: String, tint: Color, crit: Boolean = false) {
        x = spawnX + (Random.nextFloat() * 14f - 7f)
        y = spawnY - 10f
        vy = if (crit) -68f else -46f
        text = valueText
        age = 0f
        lifetime = if (crit) 0.7f else 0.52f
        color = tint
        isCritical = crit
    }

    val alpha: Float get() = (1f - age / lifetime).coerceIn(0f, 1f)

    override fun reset() {
        text = ""
        age = 0f
    }
}

object EffectsHelper {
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
    ) {
        repeat(count) {
            val p = pool.obtain() ?: return
            val angle = Random.nextFloat() * (Math.PI * 2.0).toFloat()
            val speed = speedMin + Random.nextFloat() * (speedMax - speedMin)
            p.init(
                spawnX = x,
                spawnY = y,
                velX = kotlin.math.cos(angle) * speed,
                velY = kotlin.math.sin(angle) * speed,
                pxSize = size * (0.7f + Random.nextFloat() * 0.6f),
                life = 0.25f + Random.nextFloat() * 0.28f,
                tint = if (Random.nextBoolean()) colorA else colorB,
            )
        }
    }

    fun updateParticles(dt: Float, pool: ObjectPool<Particle>) {
        val active = pool.active
        var i = active.lastIndex
        while (i >= 0) {
            val p = active[i]
            p.age += dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= (1f - 3.5f * dt).coerceAtLeast(0f)
            p.vy *= (1f - 3.5f * dt).coerceAtLeast(0f)
            if (p.age >= p.lifetime) {
                pool.releaseAtActiveIndex(i)
            }
            i--
        }
    }

    fun updateDamageTexts(dt: Float, pool: ObjectPool<DamageText>) {
        val active = pool.active
        var i = active.lastIndex
        while (i >= 0) {
            val d = active[i]
            d.age += dt
            d.y += d.vy * dt
            d.vy *= (1f - 2.2f * dt).coerceAtLeast(0f)
            if (d.age >= d.lifetime) {
                pool.releaseAtActiveIndex(i)
            }
            i--
        }
    }
}
