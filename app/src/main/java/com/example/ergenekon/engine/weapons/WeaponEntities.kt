package com.example.ergenekon.engine.weapons

import com.example.ergenekon.engine.Poolable

enum class ProjectileKind {
    ARROW,
    FLAME_ARROW,
    AXE,
    MOUNTAIN_AXE,
}

/**
 * Pooled independent projectile entity used by Ateş Oku, Bozkurt'un Alevi,
 * Demir Balta, and Dağ Parçalayan.
 */
class ProjectileEntity : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var kind: ProjectileKind = ProjectileKind.ARROW
    var x: Float = 0f
    var y: Float = 0f
    var originX: Float = 0f
    var originY: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var angle: Float = 0f
    var spin: Float = 0f
    var radius: Float = 10f
    var damage: Float = 20f
    var maxDistance: Float = 420f
    var traveledDistance: Float = 0f
    var pierceRemaining: Int = 1
    var areaRadius: Float = 0f
    var burnDuration: Float = 0f
    var burnDps: Float = 0f
    var knockback: Float = 120f
    val hitEnemyIds: HashSet<Int> = HashSet(16)

    fun init(
        projKind: ProjectileKind,
        startX: Float,
        startY: Float,
        velX: Float,
        velY: Float,
        dirAngle: Float,
        projRadius: Float,
        projDamage: Float,
        maxDist: Float,
        pierce: Int,
        aoeRadius: Float = 0f,
        burnDur: Float = 0f,
        burnDamagePerSec: Float = 0f,
        knock: Float = 120f,
        origX: Float = startX,
        origY: Float = startY,
    ) {
        kind = projKind
        x = startX
        y = startY
        originX = origX
        originY = origY
        vx = velX
        vy = velY
        angle = dirAngle
        spin = 0f
        radius = projRadius
        damage = projDamage
        maxDistance = maxDist.coerceAtLeast(10f)
        traveledDistance = 0f
        pierceRemaining = pierce.coerceAtLeast(1)
        areaRadius = aoeRadius
        burnDuration = burnDur
        burnDps = burnDamagePerSec
        knockback = knock
        hitEnemyIds.clear()
    }

    override fun reset() {
        x = 0f
        y = 0f
        originX = 0f
        originY = 0f
        vx = 0f
        vy = 0f
        traveledDistance = 0f
        pierceRemaining = 0
        areaRadius = 0f
        burnDuration = 0f
        burnDps = 0f
        spin = 0f
        hitEnemyIds.clear()
    }
}

/**
 * Pooled chaining lightning visual effect for Şimşek Mızrağı & Yıldırım Fırtınası.
 * Stores up to MAX_VERTICES pre-allocated coordinates with zero heap allocations.
 */
class LightningBoltEffect : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    val xs: FloatArray = FloatArray(MAX_VERTICES)
    val ys: FloatArray = FloatArray(MAX_VERTICES)
    var vertexCount: Int = 0
    var age: Float = 0f
    var duration: Float = 0.28f
    var isEvolved: Boolean = false

    val alpha: Float get() = (1f - age / duration).coerceIn(0f, 1f)

    fun start(evolved: Boolean, life: Float = 0.28f) {
        vertexCount = 0
        age = 0f
        duration = life.coerceAtLeast(0.05f)
        isEvolved = evolved
    }

    fun addPoint(px: Float, py: Float) {
        if (vertexCount < MAX_VERTICES) {
            xs[vertexCount] = px
            ys[vertexCount] = py
            vertexCount++
        }
    }

    override fun reset() {
        vertexCount = 0
        age = 0f
        isEvolved = false
    }

    companion object {
        const val MAX_VERTICES = 14
    }
}

/**
 * Pooled expanding ring shockwave for Tengri'nin Gazabı and Dağ Parçalayan.
 */
class ShockwaveEffect : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var x: Float = 0f
    var y: Float = 0f
    var maxRadius: Float = 180f
    var age: Float = 0f
    var duration: Float = 0.42f
    var colorHex: Long = 0xFF22D3EE
    var secondaryHex: Long = 0xFFF2C94C
    var strokeWidth: Float = 10f

    val progress: Float get() = (age / duration).coerceIn(0f, 1f)
    val currentRadius: Float get() = maxRadius * (0.18f + 0.82f * progress)
    val alpha: Float get() = (1f - progress * progress).coerceIn(0f, 1f)

    fun init(
        centerX: Float,
        centerY: Float,
        radius: Float,
        life: Float,
        primaryColor: Long,
        accentColor: Long,
        width: Float = 10f,
    ) {
        x = centerX
        y = centerY
        maxRadius = radius.coerceAtLeast(20f)
        age = 0f
        duration = life.coerceAtLeast(0.05f)
        colorHex = primaryColor
        secondaryHex = accentColor
        strokeWidth = width
    }

    override fun reset() {
        x = 0f
        y = 0f
        age = 0f
    }
}

/**
 * Pooled spectral chain lash visual for Ruh Zinciri & Erlik'in Prangası.
 */
class SpectralChainEffect : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var startX: Float = 0f
    var startY: Float = 0f
    var endX: Float = 0f
    var endY: Float = 0f
    var auraRadius: Float = 150f
    var age: Float = 0f
    var duration: Float = 0.36f
    var isEvolved: Boolean = false

    val alpha: Float get() = (1f - age / duration).coerceIn(0f, 1f)

    fun init(
        sx: Float,
        sy: Float,
        ex: Float,
        ey: Float,
        radius: Float,
        evolved: Boolean,
        life: Float = 0.36f,
    ) {
        startX = sx
        startY = sy
        endX = ex
        endY = ey
        auraRadius = radius
        isEvolved = evolved
        age = 0f
        duration = life.coerceAtLeast(0.05f)
    }

    override fun reset() {
        age = 0f
        isEvolved = false
    }
}

/**
 * Pooled interactable treasure chest dropped by defeated elite enemies.
 * Enforces one-shot claiming via [granted].
 */
class TreasureChestEntity : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var id: Int = 0
    var x: Float = 0f
    var y: Float = 0f
    var bobPhase: Float = 0f
    var granted: Boolean = false

    fun init(chestId: Int, spawnX: Float, spawnY: Float) {
        id = chestId
        x = if (spawnX.isFinite()) spawnX else 0f
        y = if (spawnY.isFinite()) spawnY else 0f
        bobPhase = (chestId % 7) * 0.9f
        granted = false
    }

    override fun reset() {
        id = 0
        x = 0f
        y = 0f
        bobPhase = 0f
        granted = false
    }
}
