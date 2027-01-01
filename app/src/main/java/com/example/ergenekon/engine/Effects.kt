package com.example.ergenekon.engine

import androidx.compose.ui.graphics.Color
import com.example.ergenekon.engine.boss.BossEffectMotif
import com.example.ergenekon.engine.boss.BossPresentationSpec
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Distinct particle geometry variants so each boss effect motif reads uniquely
 * in silhouettes and motion without allocating per frame.
 */
enum class ParticleShape {
    SQUARE,
    STREAK,
    DIAMOND,
    TRIANGLE_SHARD,
    DUST_PUFF,
    WISP_ORB,
    DROPLET,
    SPORE,
    LIGHTNING_TICK,
    SOUL_ORB,
}

/**
 * Distinct expanding impact ring geometry variants for boss motifs.
 */
enum class ImpactRingStyle {
    STANDARD,
    ANVIL_SPARK,
    HEX_FROST,
    CRACKED_GROUND,
    ECLIPSE_SLIVER,
    HEAT_WAVE,
    BOG_RIPPLE,
    STORM_ARC,
    OCTAGON_SOUL,
}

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
    var shape: ParticleShape = ParticleShape.SQUARE
    var rotation: Float = 0f
    var rotSpeed: Float = 0f
    var gravityY: Float = 0f
    var drag: Float = 3.5f
    var length: Float = 0f
    var swirl: Float = 0f
    var motif: BossEffectMotif? = null

    fun init(
        spawnX: Float,
        spawnY: Float,
        velX: Float,
        velY: Float,
        pxSize: Float,
        life: Float,
        tint: Color,
        particleShape: ParticleShape = ParticleShape.SQUARE,
        initialRotation: Float = 0f,
        angularSpeed: Float = 0f,
        gravY: Float = 0f,
        dampingRate: Float = 3.5f,
        streakLength: Float = 0f,
        swirlRate: Float = 0f,
        effectMotif: BossEffectMotif? = null,
    ) {
        x = spawnX
        y = spawnY
        vx = velX
        vy = velY
        size = pxSize
        age = 0f
        lifetime = life.coerceAtLeast(0.01f)
        color = tint
        shape = particleShape
        rotation = initialRotation
        rotSpeed = angularSpeed
        gravityY = gravY
        drag = dampingRate.coerceIn(0f, 12f)
        length = streakLength.coerceAtLeast(0f)
        swirl = swirlRate
        motif = effectMotif
    }

    val alpha: Float get() = (1f - age / lifetime).coerceIn(0f, 1f)

    override fun reset() {
        x = 0f
        y = 0f
        age = 0f
        vx = 0f
        vy = 0f
        size = 4f
        lifetime = 0.4f
        shape = ParticleShape.SQUARE
        rotation = 0f
        rotSpeed = 0f
        gravityY = 0f
        drag = 3.5f
        length = 0f
        swirl = 0f
        motif = null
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
    var ringStyle: ImpactRingStyle = ImpactRingStyle.STANDARD
    var secondaryColor: Color = Color.Transparent
    var motif: BossEffectMotif? = null

    fun init(
        spawnX: Float,
        spawnY: Float,
        fromRadius: Float,
        toRadius: Float,
        width: Float,
        life: Float,
        tint: Color,
        crossFlash: Boolean = false,
        style: ImpactRingStyle = ImpactRingStyle.STANDARD,
        accentColor: Color = Color.Transparent,
        effectMotif: BossEffectMotif? = null,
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
        ringStyle = style
        secondaryColor = accentColor
        motif = effectMotif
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
        ringStyle = ImpactRingStyle.STANDARD
        secondaryColor = Color.Transparent
        motif = null
    }
}

object EffectsHelper {
    private const val TWO_PI = (Math.PI * 2.0).toFloat()
    const val MAX_BOSS_MOTIF_PARTICLES = 28

    fun ringStyleForMotif(motif: BossEffectMotif): ImpactRingStyle = when (motif) {
        BossEffectMotif.IRON_SPARKS -> ImpactRingStyle.ANVIL_SPARK
        BossEffectMotif.FROST_SHARDS -> ImpactRingStyle.HEX_FROST
        BossEffectMotif.RED_DUST_CRACKS -> ImpactRingStyle.CRACKED_GROUND
        BossEffectMotif.SHADOW_FRAGMENTS -> ImpactRingStyle.ECLIPSE_SLIVER
        BossEffectMotif.MAGMA_ASH -> ImpactRingStyle.HEAT_WAVE
        BossEffectMotif.TOXIC_SPORES -> ImpactRingStyle.BOG_RIPPLE
        BossEffectMotif.LIGHTNING_ARCS -> ImpactRingStyle.STORM_ARC
        BossEffectMotif.CRIMSON_SOULS -> ImpactRingStyle.OCTAGON_SOUL
    }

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
                velX = cos(angle) * speed,
                velY = sin(angle) * speed,
                pxSize = size * (0.7f + random.nextFloat() * 0.6f),
                life = 0.25f + random.nextFloat() * 0.28f,
                tint = if (random.nextBoolean()) colorA else colorB,
            )
        }
    }

    /**
     * Emits motif-specific pooled particles and styled impact rings for one of the 8 bosses.
     * Strictly allocation-free and capped to [MAX_BOSS_MOTIF_PARTICLES] and pool capacity.
     */
    fun burstBossMotif(
        particlePool: ObjectPool<Particle>,
        impactRingPool: ObjectPool<ImpactRing>,
        spec: BossPresentationSpec,
        x: Float,
        y: Float,
        particleCount: Int,
        speedScale: Float = 1f,
        sizeScale: Float = 1f,
        primaryRingEndRadius: Float = 190f,
        secondaryRingEndRadius: Float = 128f,
        ringWidth: Float = 9.5f,
        ringDuration: Float = 0.46f,
        includeRings: Boolean = true,
        random: Random = Random.Default,
    ) {
        val primaryColor = Color(spec.primaryColorHex)
        val secondaryColor = Color(spec.secondaryColorHex)
        val motif = spec.motif
        val ringStyle = ringStyleForMotif(motif)

        if (includeRings) {
            impactRingPool.obtain()?.init(
                spawnX = x,
                spawnY = y,
                fromRadius = 18f,
                toRadius = primaryRingEndRadius,
                width = ringWidth,
                life = ringDuration,
                tint = primaryColor,
                crossFlash = motif == BossEffectMotif.IRON_SPARKS || motif == BossEffectMotif.LIGHTNING_ARCS,
                style = ringStyle,
                accentColor = secondaryColor,
                effectMotif = motif,
            )
            if (secondaryRingEndRadius > 0f) {
                val secondStyle = if (motif == BossEffectMotif.TOXIC_SPORES) ImpactRingStyle.BOG_RIPPLE else ringStyle
                impactRingPool.obtain()?.init(
                    spawnX = x,
                    spawnY = y,
                    fromRadius = 10f,
                    toRadius = secondaryRingEndRadius,
                    width = (ringWidth * 0.58f).coerceAtLeast(3.5f),
                    life = (ringDuration * 0.72f).coerceAtLeast(0.24f),
                    tint = secondaryColor,
                    crossFlash = false,
                    style = secondStyle,
                    accentColor = primaryColor,
                    effectMotif = motif,
                )
            }
        }

        val cappedCount = particleCount.coerceIn(0, MAX_BOSS_MOTIF_PARTICLES)
        val sMin = spec.particleSpeedMin * speedScale
        val sMax = (spec.particleSpeedMax * speedScale).coerceAtLeast(sMin + 20f)
        val baseSize = (spec.particleSize * sizeScale).coerceIn(3f, 16f)

        for (i in 0 until cappedCount) {
            val p = particlePool.obtain() ?: return
            val evenAngle = (i.toFloat() / cappedCount.coerceAtLeast(1)) * TWO_PI
            val jitter = (random.nextFloat() - 0.5f) * 0.42f
            val angle = evenAngle + jitter
            val usePrimary = i % 3 != 2
            val tint = if (usePrimary) primaryColor else secondaryColor

            when (motif) {
                BossEffectMotif.IRON_SPARKS -> {
                    // High-speed elongated metallic sparks + heavy diamond iron shards
                    val isStreak = i % 3 != 0
                    val speed = sMin * 1.15f + random.nextFloat() * (sMax * 1.25f - sMin * 1.15f)
                    p.init(
                        spawnX = x,
                        spawnY = y,
                        velX = cos(angle) * speed,
                        velY = sin(angle) * speed,
                        pxSize = if (isStreak) baseSize * 0.52f else baseSize * 0.92f,
                        life = if (isStreak) 0.24f + random.nextFloat() * 0.16f else 0.36f + random.nextFloat() * 0.22f,
                        tint = if (isStreak) secondaryColor else primaryColor,
                        particleShape = if (isStreak) ParticleShape.STREAK else ParticleShape.DIAMOND,
                        initialRotation = angle,
                        angularSpeed = if (isStreak) 0f else (random.nextFloat() - 0.5f) * 6f,
                        gravY = if (isStreak) 220f else 140f,
                        dampingRate = if (isStreak) 3.8f else 2.9f,
                        streakLength = if (isStreak) 16f + random.nextFloat() * 14f else 0f,
                        swirlRate = 0f,
                        effectMotif = motif,
                    )
                }
                BossEffectMotif.FROST_SHARDS -> {
                    // Crisp angular crystalline triangles & diamonds fanning symmetrically
                    val crystalAngle = evenAngle + (random.nextFloat() - 0.5f) * 0.14f
                    val isShard = i % 4 != 3
                    val speed = sMin * 0.9f + random.nextFloat() * (sMax * 0.95f - sMin * 0.9f)
                    p.init(
                        spawnX = x,
                        spawnY = y,
                        velX = cos(crystalAngle) * speed,
                        velY = sin(crystalAngle) * speed,
                        pxSize = if (isShard) baseSize * 1.12f else baseSize * 0.85f,
                        life = 0.42f + random.nextFloat() * 0.28f,
                        tint = tint,
                        particleShape = if (isShard) ParticleShape.TRIANGLE_SHARD else ParticleShape.DIAMOND,
                        initialRotation = crystalAngle,
                        angularSpeed = (if (i % 2 == 0) 1f else -1f) * (2.5f + random.nextFloat() * 3.0f),
                        gravY = 0f,
                        dampingRate = 3.1f,
                        streakLength = 0f,
                        swirlRate = 0f,
                        effectMotif = motif,
                    )
                }
                BossEffectMotif.RED_DUST_CRACKS -> {
                    // Heavy billowing earth dust clouds + falling stone fragments
                    val isDust = i % 2 == 0
                    val speed = if (isDust) {
                        sMin * 0.55f + random.nextFloat() * (sMax * 0.65f - sMin * 0.55f)
                    } else {
                        sMin * 0.85f + random.nextFloat() * (sMax * 0.95f - sMin * 0.85f)
                    }
                    p.init(
                        spawnX = x + cos(angle) * 8f,
                        spawnY = y + sin(angle) * 8f,
                        velX = cos(angle) * speed,
                        velY = sin(angle) * speed - (if (isDust) 18f else 55f),
                        pxSize = if (isDust) baseSize * 1.55f else baseSize * 0.9f,
                        life = if (isDust) 0.55f + random.nextFloat() * 0.28f else 0.42f + random.nextFloat() * 0.22f,
                        tint = if (isDust) primaryColor else secondaryColor,
                        particleShape = if (isDust) ParticleShape.DUST_PUFF else ParticleShape.SQUARE,
                        initialRotation = angle,
                        angularSpeed = if (isDust) 0f else (random.nextFloat() - 0.5f) * 8f,
                        gravY = if (isDust) -18f else 280f,
                        dampingRate = if (isDust) 2.2f else 1.8f,
                        streakLength = 0f,
                        swirlRate = 0f,
                        effectMotif = motif,
                    )
                }
                BossEffectMotif.SHADOW_FRAGMENTS -> {
                    // Swirling tangential spectral slivers & rising dark wisps
                    val isSliver = i % 3 != 2
                    val speed = sMin * 0.8f + random.nextFloat() * (sMax * 0.92f - sMin * 0.8f)
                    p.init(
                        spawnX = x,
                        spawnY = y,
                        velX = cos(angle) * speed,
                        velY = sin(angle) * speed,
                        pxSize = if (isSliver) baseSize * 0.7f else baseSize * 1.05f,
                        life = 0.48f + random.nextFloat() * 0.26f,
                        tint = tint,
                        particleShape = if (isSliver) ParticleShape.STREAK else ParticleShape.WISP_ORB,
                        initialRotation = angle + 1.1f,
                        angularSpeed = 3.2f,
                        gravY = -36f,
                        dampingRate = 1.9f,
                        streakLength = if (isSliver) 18f + random.nextFloat() * 10f else 0f,
                        swirlRate = 2.6f,
                        effectMotif = motif,
                    )
                }
                BossEffectMotif.MAGMA_ASH -> {
                    // Gravity-arcing lava droplets + buoyant upward glowing embers
                    val isDroplet = i % 2 == 0
                    val speed = sMin * 0.78f + random.nextFloat() * (sMax * 1.05f - sMin * 0.78f)
                    val upBias = if (isDroplet) -95f else -120f
                    p.init(
                        spawnX = x,
                        spawnY = y,
                        velX = cos(angle) * speed * (if (isDroplet) 0.95f else 0.55f),
                        velY = sin(angle) * speed * 0.75f + upBias,
                        pxSize = if (isDroplet) baseSize * 0.98f else baseSize * 0.72f,
                        life = if (isDroplet) 0.46f + random.nextFloat() * 0.22f else 0.56f + random.nextFloat() * 0.28f,
                        tint = if (isDroplet) secondaryColor else primaryColor,
                        particleShape = if (isDroplet) ParticleShape.DROPLET else ParticleShape.WISP_ORB,
                        initialRotation = angle,
                        angularSpeed = 0f,
                        gravY = if (isDroplet) 310f else -88f,
                        dampingRate = if (isDroplet) 1.5f else 2.1f,
                        streakLength = 0f,
                        swirlRate = 0f,
                        effectMotif = motif,
                    )
                }
                BossEffectMotif.TOXIC_SPORES -> {
                    // Slow drifting organic spores with gentle swirl & negative gravity
                    val speed = sMin * 0.48f + random.nextFloat() * (sMax * 0.58f - sMin * 0.48f)
                    val isPuff = i % 4 == 0
                    p.init(
                        spawnX = x + cos(angle) * 10f,
                        spawnY = y + sin(angle) * 10f,
                        velX = cos(angle) * speed,
                        velY = sin(angle) * speed - 22f,
                        pxSize = if (isPuff) baseSize * 1.35f else baseSize * 0.95f,
                        life = 0.62f + random.nextFloat() * 0.30f,
                        tint = tint,
                        particleShape = if (isPuff) ParticleShape.DUST_PUFF else ParticleShape.SPORE,
                        initialRotation = angle,
                        angularSpeed = 1.4f,
                        gravY = -32f,
                        dampingRate = 1.4f,
                        streakLength = 0f,
                        swirlRate = if (i % 2 == 0) 1.35f else -1.35f,
                        effectMotif = motif,
                    )
                }
                BossEffectMotif.LIGHTNING_ARCS -> {
                    // Razor-fast electric streak arcs & crisp diamond sparks
                    val isArc = i % 3 != 0
                    val speed = sMin * 1.25f + random.nextFloat() * (sMax * 1.35f - sMin * 1.25f)
                    p.init(
                        spawnX = x,
                        spawnY = y,
                        velX = cos(angle) * speed,
                        velY = sin(angle) * speed,
                        pxSize = if (isArc) baseSize * 0.56f else baseSize * 0.78f,
                        life = if (isArc) 0.19f + random.nextFloat() * 0.14f else 0.28f + random.nextFloat() * 0.15f,
                        tint = tint,
                        particleShape = if (isArc) ParticleShape.LIGHTNING_TICK else ParticleShape.DIAMOND,
                        initialRotation = angle,
                        angularSpeed = 0f,
                        gravY = 0f,
                        dampingRate = 4.5f,
                        streakLength = if (isArc) 22f + random.nextFloat() * 14f else 0f,
                        swirlRate = 0f,
                        effectMotif = motif,
                    )
                }
                BossEffectMotif.CRIMSON_SOULS -> {
                    // Controlled spiraling crimson soul orbs & heavy royal diamond shards
                    val isOrb = i % 2 == 0
                    val speed = sMin * 0.74f + random.nextFloat() * (sMax * 0.88f - sMin * 0.74f)
                    p.init(
                        spawnX = x,
                        spawnY = y,
                        velX = cos(angle) * speed,
                        velY = sin(angle) * speed,
                        pxSize = if (isOrb) baseSize * 1.24f else baseSize * 0.96f,
                        life = 0.54f + random.nextFloat() * 0.26f,
                        tint = if (isOrb) primaryColor else secondaryColor,
                        particleShape = if (isOrb) ParticleShape.SOUL_ORB else ParticleShape.DIAMOND,
                        initialRotation = angle,
                        angularSpeed = if (isOrb) 1.5f else -4.0f,
                        gravY = if (isOrb) -42f else 0f,
                        dampingRate = 1.85f,
                        streakLength = 0f,
                        swirlRate = if (isOrb) -2.1f else 1.8f,
                        effectMotif = motif,
                    )
                }
            }
        }
    }

    fun updateParticles(dt: Float, pool: ObjectPool<Particle>) {
        if (!dt.isFinite() || dt <= 0f) return
        val active = pool.active
        var i = active.lastIndex
        while (i >= 0) {
            val p = active[i]
            p.age += dt
            if (p.swirl != 0f) {
                val theta = p.swirl * dt
                val c = cos(theta)
                val s = sin(theta)
                val nvx = p.vx * c - p.vy * s
                val nvy = p.vx * s + p.vy * c
                p.vx = nvx
                p.vy = nvy
            }
            if (p.gravityY != 0f) {
                p.vy += p.gravityY * dt
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            val damping = (1f - p.drag * dt).coerceAtLeast(0f)
            p.vx *= damping
            p.vy *= damping
            if (p.rotSpeed != 0f) {
                p.rotation += p.rotSpeed * dt
            }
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
