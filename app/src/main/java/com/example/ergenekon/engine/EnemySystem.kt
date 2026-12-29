package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.boss.DemirKurtConfig
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.StageDef
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pooled enemy entity with basic chase AI, knockback decay, and soft separation.
 */
class EnemyEntity : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var id: Int = 0
    var type: EnemyType = EnemyType.KARABURA
    var x: Float = 0f
    var y: Float = 0f
    var knockVx: Float = 0f
    var knockVy: Float = 0f
    var radius: Float = GameConfig.KARABURA_RADIUS

    var hp: Float = GameConfig.KARABURA_HP
    var maxHp: Float = GameConfig.KARABURA_HP
    var speed: Float = GameConfig.KARABURA_SPEED
    var contactDamage: Float = GameConfig.KARABURA_DAMAGE
    var xpValue: Int = GameConfig.KARABURA_XP

    var facingRight: Boolean = true
    var animTime: Float = 0f
    var hitFlashTimer: Float = 0f

    // Phase 2: Elite status & weapon status effects
    var isElite: Boolean = false
    var isBoss: Boolean = false
    var isBossMinion: Boolean = false
    var isBossEcho: Boolean = false
    var bossSkipContactDamage: Boolean = false
    var slowTimer: Float = 0f
    var slowMultiplier: Float = 1f
    var burnTimer: Float = 0f
    var burnDps: Float = 0f
    var burnTickTimer: Float = 0f

    val isHeavyEnemy: Boolean
        get() = type == EnemyType.GULYABANI ||
            type == EnemyType.MAGMA_BRUTE ||
            type == EnemyType.STORM_SENTINEL ||
            type == EnemyType.ABYSS_GUARD ||
            type == EnemyType.ERLIKS_CHOSEN

    fun applySlow(strength: Float, duration: Float) {
        if (!strength.isFinite() || !duration.isFinite() || duration <= 0f) return
        val effectiveStrength = if (isBoss) strength * DemirKurtConfig.SLOW_RESISTANCE else strength
        val mult = (1f - effectiveStrength.coerceIn(0f, 0.72f))
        if (slowTimer <= 0f || mult < slowMultiplier) {
            slowMultiplier = mult
        }
        slowTimer = maxOf(slowTimer, duration)
    }

    fun applyBurn(dps: Float, duration: Float) {
        if (!dps.isFinite() || !duration.isFinite() || dps <= 0f || duration <= 0f) return
        burnDps = maxOf(burnDps, dps)
        burnTimer = maxOf(burnTimer, duration)
        if (burnTickTimer <= 0f) burnTickTimer = 0.35f
    }

    fun init(
        nextId: Int,
        enemyType: EnemyType,
        spawnX: Float,
        spawnY: Float,
        difficultyScale: Float,
        elite: Boolean = false,
    ) {
        val safeScale = if (difficultyScale.isFinite()) difficultyScale.coerceAtLeast(1f) else 1f
        id = nextId
        type = enemyType
        x = if (spawnX.isFinite()) spawnX else 0f
        y = if (spawnY.isFinite()) spawnY else 0f
        knockVx = 0f
        knockVy = 0f
        animTime = (nextId % 11) * 0.37f
        hitFlashTimer = 0f
        isElite = elite
        isBoss = false
        isBossMinion = false
        isBossEcho = false
        bossSkipContactDamage = false
        slowTimer = 0f
        slowMultiplier = 1f
        burnTimer = 0f
        burnDps = 0f
        burnTickTimer = 0f

        when (enemyType) {
            EnemyType.KARABURA -> {
                radius = GameConfig.KARABURA_RADIUS
                maxHp = GameConfig.KARABURA_HP * safeScale
                speed = GameConfig.KARABURA_SPEED * (1f + (safeScale - 1f) * 0.14f)
                contactDamage = GameConfig.KARABURA_DAMAGE * (1f + (safeScale - 1f) * 0.18f)
                xpValue = GameConfig.KARABURA_XP
            }
            EnemyType.ALKARISI -> {
                radius = GameConfig.ALKARISI_RADIUS
                maxHp = GameConfig.ALKARISI_HP * safeScale
                speed = GameConfig.ALKARISI_SPEED * (1f + (safeScale - 1f) * 0.12f)
                contactDamage = GameConfig.ALKARISI_DAMAGE * (1f + (safeScale - 1f) * 0.18f)
                xpValue = GameConfig.ALKARISI_XP
            }
            EnemyType.GULYABANI -> {
                radius = GameConfig.GULYABANI_RADIUS
                maxHp = GameConfig.GULYABANI_HP * safeScale
                speed = GameConfig.GULYABANI_SPEED * (1f + (safeScale - 1f) * 0.10f)
                contactDamage = GameConfig.GULYABANI_DAMAGE * (1f + (safeScale - 1f) * 0.18f)
                xpValue = GameConfig.GULYABANI_XP
            }
            EnemyType.ROOT_STALKER -> {
                radius = GameConfig.ROOT_STALKER_RADIUS
                maxHp = GameConfig.ROOT_STALKER_HP * safeScale
                speed = GameConfig.ROOT_STALKER_SPEED * (1f + (safeScale - 1f) * 0.12f)
                contactDamage = GameConfig.ROOT_STALKER_DAMAGE * (1f + (safeScale - 1f) * 0.16f)
                xpValue = GameConfig.ROOT_STALKER_XP
            }
            EnemyType.FROST_HOUND -> {
                radius = GameConfig.FROST_HOUND_RADIUS
                maxHp = GameConfig.FROST_HOUND_HP * safeScale
                speed = GameConfig.FROST_HOUND_SPEED * (1f + (safeScale - 1f) * 0.13f)
                contactDamage = GameConfig.FROST_HOUND_DAMAGE * (1f + (safeScale - 1f) * 0.16f)
                xpValue = GameConfig.FROST_HOUND_XP
            }
            EnemyType.STEPPE_RAIDER -> {
                radius = GameConfig.STEPPE_RAIDER_RADIUS
                maxHp = GameConfig.STEPPE_RAIDER_HP * safeScale
                speed = GameConfig.STEPPE_RAIDER_SPEED * (1f + (safeScale - 1f) * 0.12f)
                contactDamage = GameConfig.STEPPE_RAIDER_DAMAGE * (1f + (safeScale - 1f) * 0.17f)
                xpValue = GameConfig.STEPPE_RAIDER_XP
            }
            EnemyType.SHADOW_WRAITH -> {
                radius = GameConfig.SHADOW_WRAITH_RADIUS
                maxHp = GameConfig.SHADOW_WRAITH_HP * safeScale
                speed = GameConfig.SHADOW_WRAITH_SPEED * (1f + (safeScale - 1f) * 0.12f)
                contactDamage = GameConfig.SHADOW_WRAITH_DAMAGE * (1f + (safeScale - 1f) * 0.18f)
                xpValue = GameConfig.SHADOW_WRAITH_XP
            }
            EnemyType.ASH_STALKER -> {
                radius = GameConfig.ASH_STALKER_RADIUS
                maxHp = GameConfig.ASH_STALKER_HP * safeScale
                speed = GameConfig.ASH_STALKER_SPEED * (1f + (safeScale - 1f) * 0.11f)
                contactDamage = GameConfig.ASH_STALKER_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.ASH_STALKER_XP
            }
            EnemyType.MAGMA_BRUTE -> {
                radius = GameConfig.MAGMA_BRUTE_RADIUS
                maxHp = GameConfig.MAGMA_BRUTE_HP * safeScale
                speed = GameConfig.MAGMA_BRUTE_SPEED * (1f + (safeScale - 1f) * 0.08f)
                contactDamage = GameConfig.MAGMA_BRUTE_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.MAGMA_BRUTE_XP
            }
            EnemyType.EMBER_WRAITH -> {
                radius = GameConfig.EMBER_WRAITH_RADIUS
                maxHp = GameConfig.EMBER_WRAITH_HP * safeScale
                speed = GameConfig.EMBER_WRAITH_SPEED * (1f + (safeScale - 1f) * 0.10f)
                contactDamage = GameConfig.EMBER_WRAITH_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.EMBER_WRAITH_XP
            }
            EnemyType.MIRE_LURKER -> {
                radius = GameConfig.MIRE_LURKER_RADIUS
                maxHp = GameConfig.MIRE_LURKER_HP * safeScale
                speed = GameConfig.MIRE_LURKER_SPEED * (1f + (safeScale - 1f) * 0.09f)
                contactDamage = GameConfig.MIRE_LURKER_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.MIRE_LURKER_XP
            }
            EnemyType.BOG_STALKER -> {
                radius = GameConfig.BOG_STALKER_RADIUS
                maxHp = GameConfig.BOG_STALKER_HP * safeScale
                speed = GameConfig.BOG_STALKER_SPEED * (1f + (safeScale - 1f) * 0.10f)
                contactDamage = GameConfig.BOG_STALKER_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.BOG_STALKER_XP
            }
            EnemyType.PLAGUE_WRAITH -> {
                radius = GameConfig.PLAGUE_WRAITH_RADIUS
                maxHp = GameConfig.PLAGUE_WRAITH_HP * safeScale
                speed = GameConfig.PLAGUE_WRAITH_SPEED * (1f + (safeScale - 1f) * 0.10f)
                contactDamage = GameConfig.PLAGUE_WRAITH_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.PLAGUE_WRAITH_XP
            }
            EnemyType.STORM_SENTINEL -> {
                radius = GameConfig.STORM_SENTINEL_RADIUS
                maxHp = GameConfig.STORM_SENTINEL_HP * safeScale
                speed = GameConfig.STORM_SENTINEL_SPEED * (1f + (safeScale - 1f) * 0.09f)
                contactDamage = GameConfig.STORM_SENTINEL_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.STORM_SENTINEL_XP
            }
            EnemyType.SKY_RAIDER -> {
                radius = GameConfig.SKY_RAIDER_RADIUS
                maxHp = GameConfig.SKY_RAIDER_HP * safeScale
                speed = GameConfig.SKY_RAIDER_SPEED * (1f + (safeScale - 1f) * 0.11f)
                contactDamage = GameConfig.SKY_RAIDER_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.SKY_RAIDER_XP
            }
            EnemyType.THUNDER_SPIRIT -> {
                radius = GameConfig.THUNDER_SPIRIT_RADIUS
                maxHp = GameConfig.THUNDER_SPIRIT_HP * safeScale
                speed = GameConfig.THUNDER_SPIRIT_SPEED * (1f + (safeScale - 1f) * 0.10f)
                contactDamage = GameConfig.THUNDER_SPIRIT_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.THUNDER_SPIRIT_XP
            }
            EnemyType.ABYSS_GUARD -> {
                radius = GameConfig.ABYSS_GUARD_RADIUS
                maxHp = GameConfig.ABYSS_GUARD_HP * safeScale
                speed = GameConfig.ABYSS_GUARD_SPEED * (1f + (safeScale - 1f) * 0.09f)
                contactDamage = GameConfig.ABYSS_GUARD_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.ABYSS_GUARD_XP
            }
            EnemyType.SOUL_DEVOURER -> {
                radius = GameConfig.SOUL_DEVOURER_RADIUS
                maxHp = GameConfig.SOUL_DEVOURER_HP * safeScale
                speed = GameConfig.SOUL_DEVOURER_SPEED * (1f + (safeScale - 1f) * 0.10f)
                contactDamage = GameConfig.SOUL_DEVOURER_DAMAGE * (1f + (safeScale - 1f) * 0.14f)
                xpValue = GameConfig.SOUL_DEVOURER_XP
            }
            EnemyType.ERLIKS_CHOSEN -> {
                radius = GameConfig.ERLIKS_CHOSEN_RADIUS
                maxHp = GameConfig.ERLIKS_CHOSEN_HP * safeScale
                speed = GameConfig.ERLIKS_CHOSEN_SPEED * (1f + (safeScale - 1f) * 0.10f)
                contactDamage = GameConfig.ERLIKS_CHOSEN_DAMAGE * (1f + (safeScale - 1f) * 0.15f)
                xpValue = GameConfig.ERLIKS_CHOSEN_XP
            }
        }
        if (elite) {
            radius *= 1.24f
            maxHp *= GameConfig.ELITE_HP_MULTIPLIER
            contactDamage *= 1.25f
            xpValue *= GameConfig.ELITE_XP_MULTIPLIER
        }
        hp = maxHp
    }

    fun initAsBoss(
        nextId: Int,
        stageDef: StageDef,
        spawnX: Float,
        spawnY: Float,
    ) {
        val stageScale = 1f + (stageDef.stageNumber - 1) * 0.25f
        init(
            nextId = nextId,
            enemyType = stageDef.bossType,
            spawnX = spawnX,
            spawnY = spawnY,
            difficultyScale = stageScale,
            elite = false,
        )
        isBoss = true
        isElite = false
        bossSkipContactDamage = false
        radius *= GameConfig.BOSS_RADIUS_MULTIPLIER
        maxHp *= stageDef.bossHpMultiplier
        hp = maxHp
        speed *= 1.05f
        // Smooth endgame boss contact damage so Regions 5-8 stay challenging without one-shotting base HP
        val bossDamageMult = if (stageDef.stageNumber >= 5) {
            GameConfig.BOSS_DAMAGE_MULTIPLIER * 0.88f
        } else {
            GameConfig.BOSS_DAMAGE_MULTIPLIER
        }
        contactDamage *= bossDamageMult
        xpValue *= GameConfig.BOSS_XP_MULTIPLIER
    }

    override fun reset() {
        id = 0
        x = 0f
        y = 0f
        knockVx = 0f
        knockVy = 0f
        hp = 0f
        maxHp = 0f
        hitFlashTimer = 0f
        animTime = 0f
        isElite = false
        isBoss = false
        isBossMinion = false
        isBossEcho = false
        bossSkipContactDamage = false
        slowTimer = 0f
        slowMultiplier = 1f
        burnTimer = 0f
        burnDps = 0f
        burnTickTimer = 0f
    }
}

/**
 * Updates enemy chase AI using a pre-allocated uniform spatial hash grid for
 * true O(N) soft separation across large waves with ZERO per-frame allocations.
 */
class EnemySystem {

    private val gridHeads = IntArray(GRID_BUCKET_COUNT) { -1 }
    private val nextInBucket = IntArray(GameConfig.MAX_ACTIVE_ENEMIES) { -1 }

    fun update(
        dt: Float,
        enemies: List<EnemyEntity>,
        playerX: Float,
        playerY: Float,
        speedMultiplier: Float = 1f,
    ) {
        if (!dt.isFinite() || dt <= 0f) return
        val safeGlobalSpeedMult = if (speedMultiplier.isFinite()) speedMultiplier.coerceIn(0.6f, 1.4f) else 1f
        val safePlayerX = if (playerX.isFinite()) playerX else 0f
        val safePlayerY = if (playerY.isFinite()) playerY else 0f

        val minX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_THICKNESS + 16f
        val maxX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 16f
        val minY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_THICKNESS + 16f
        val maxY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 16f

        val count = enemies.size
        if (count == 0) return

        // Reset spatial grid buckets in O(GRID_BUCKET_COUNT) without allocations
        for (b in 0 until GRID_BUCKET_COUNT) {
            gridHeads[b] = -1
        }

        // Populate spatial hash grid with active enemies
        val maxIndex = count.coerceAtMost(nextInBucket.size)
        for (i in 0 until maxIndex) {
            val e = enemies[i]
            if (!e.active || e.hp <= 0f) continue
            val cx = floor(e.x / CELL_SIZE).toInt()
            val cy = floor(e.y / CELL_SIZE).toInt()
            val bucket = hashBucket(cx, cy)
            nextInBucket[i] = gridHeads[bucket]
            gridHeads[bucket] = i
        }

        val decay = (1f - 9.5f * dt).coerceAtLeast(0f)

        for (i in 0 until maxIndex) {
            val e = enemies[i]
            if (!e.active || e.hp <= 0f) continue

            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)
            if (e.slowTimer > 0f) {
                e.slowTimer = (e.slowTimer - dt).coerceAtLeast(0f)
                if (e.slowTimer <= 0f) e.slowMultiplier = 1f
            }
            val effectiveSpeed = e.speed * e.slowMultiplier * (if (e.isBoss) 1f else safeGlobalSpeedMult)
            val animRate = when {
                e.isBoss -> 7.2f
                e.type == EnemyType.KARABURA -> 9.5f
                e.type == EnemyType.FROST_HOUND -> 9.8f
                e.type == EnemyType.SKY_RAIDER -> 9.2f
                e.type == EnemyType.ASH_STALKER -> 8.6f
                e.type == EnemyType.STEPPE_RAIDER -> 7.0f
                e.type == EnemyType.BOG_STALKER -> 6.8f
                e.type == EnemyType.SOUL_DEVOURER -> 6.4f
                e.type == EnemyType.EMBER_WRAITH -> 5.8f
                e.type == EnemyType.THUNDER_SPIRIT -> 6.2f
                e.type == EnemyType.PLAGUE_WRAITH -> 5.2f
                e.type == EnemyType.SHADOW_WRAITH -> 5.4f
                e.type == EnemyType.ROOT_STALKER -> 5.0f
                e.type == EnemyType.MIRE_LURKER -> 4.8f
                e.type == EnemyType.ERLIKS_CHOSEN -> 4.8f
                e.type == EnemyType.ALKARISI -> 4.2f
                e.type == EnemyType.ABYSS_GUARD -> 4.0f
                e.type == EnemyType.STORM_SENTINEL -> 3.9f
                e.type == EnemyType.MAGMA_BRUTE -> 3.5f
                else -> 3.6f // GULYABANI
            }
            e.animTime += dt * animRate * e.slowMultiplier

            // Boss movement, attack telegraphs, knockback decay, and bounds clamping
            // are owned exclusively by BossController so normal AI cannot overwrite them.
            if (e.isBoss) continue

            // Heavy brutes & citadel guardians always keep knockback resistance and wider separation
            val isHeavyBrute = e.isHeavyEnemy

            // Direction toward player
            val dx = safePlayerX - e.x
            val dy = safePlayerY - e.y
            val dist = hypot(dx, dy)
            var moveX = 0f
            var moveY = 0f
            if (dist > 0.001f) {
                val nx = dx / dist
                val ny = dy / dist
                val perpX = -ny
                val perpY = nx
                val side = if ((e.id and 1) == 0) 1f else -1f

                var speedMod = 1f
                var flankWeight = 0f

                when {
                    // Boss minions & echoes orbit-spread around player so they do not stack on top of the boss
                    e.isBossMinion || e.isBossEcho -> {
                        val closeBlend = (1f - (dist / 240f)).coerceIn(0f, 1f)
                        flankWeight = side * (0.18f + 0.36f * closeBlend)
                    }
                    // Heavy brutes & citadel guardians march steadily without weaving
                    isHeavyBrute -> Unit
                    // Pack flankers weave laterally as they close in
                    e.type == EnemyType.KARABURA ||
                        e.type == EnemyType.FROST_HOUND ||
                        e.type == EnemyType.STEPPE_RAIDER ||
                        e.type == EnemyType.ASH_STALKER ||
                        e.type == EnemyType.SKY_RAIDER -> {
                        val approachBlend = ((dist - 40f) / 180f).coerceIn(0f, 1f)
                        flankWeight = side * 0.28f * approachBlend * sin(e.animTime * 0.55f + (e.id % 5) * 0.7f)
                    }
                    // Spectral weavers drift smoothly along an arcing perpendicular path
                    e.type == EnemyType.ALKARISI ||
                        e.type == EnemyType.SHADOW_WRAITH ||
                        e.type == EnemyType.EMBER_WRAITH ||
                        e.type == EnemyType.PLAGUE_WRAITH ||
                        e.type == EnemyType.THUNDER_SPIRIT ||
                        e.type == EnemyType.SOUL_DEVOURER -> {
                        val weaveBlend = ((dist - 36f) / 210f).coerceIn(0.1f, 1f)
                        flankWeight = side * 0.34f * weaveBlend * sin(e.animTime * 0.85f + (e.id % 7) * 0.9f)
                    }
                    // Ambush stalkers pulse between brief stalk pauses and lunging strides
                    e.type == EnemyType.ROOT_STALKER ||
                        e.type == EnemyType.MIRE_LURKER ||
                        e.type == EnemyType.BOG_STALKER -> {
                        val cadence = sin(e.animTime * 0.95f + (e.id % 4) * 1.1f)
                        speedMod = (0.76f + 0.36f * cadence).coerceIn(0.55f, 1.15f)
                        if (dist > 70f) {
                            flankWeight = side * 0.14f * cadence
                        }
                    }
                }

                val dirX = nx + perpX * flankWeight
                val dirY = ny + perpY * flankWeight
                val dirLen = hypot(dirX, dirY)
                val stepSpeed = effectiveSpeed * speedMod
                if (dirLen > 0.001f) {
                    moveX = (dirX / dirLen) * stepSpeed
                    moveY = (dirY / dirLen) * stepSpeed
                } else {
                    moveX = nx * stepSpeed
                    moveY = ny * stepSpeed
                }
            }

            if (dx > 2f) e.facingRight = true
            else if (dx < -2f) e.facingRight = false

            // Soft separation from neighbors in the 3x3 surrounding spatial cells
            val sepScale = if (isHeavyBrute) 118f else 92f
            var sepX = 0f
            var sepY = 0f
            val baseCx = floor(e.x / CELL_SIZE).toInt()
            val baseCy = floor(e.y / CELL_SIZE).toInt()
            for (oyCell in -1..1) {
                for (oxCell in -1..1) {
                    var j = gridHeads[hashBucket(baseCx + oxCell, baseCy + oyCell)]
                    var checks = 0
                    while (j != -1 && checks < MAX_NEIGHBORS_PER_CELL) {
                        if (j != i) {
                            val other = enemies[j]
                            if (other.active && other.hp > 0f) {
                                val ox = e.x - other.x
                                val oy = e.y - other.y
                                val minDist = e.radius + other.radius
                                val dSq = ox * ox + oy * oy
                                if (dSq > 0.001f && dSq < minDist * minDist) {
                                    val d = hypot(ox, oy)
                                    val push = (minDist - d) / minDist
                                    sepX += (ox / d) * push * sepScale
                                    sepY += (oy / d) * push * sepScale
                                }
                            }
                        }
                        j = nextInBucket[j]
                        checks++
                    }
                }
            }

            // Clamp knockback speed (heavy brutes resist part of incoming pushback)
            val kbResist = if (isHeavyBrute) 0.55f else 1f
            e.knockVx = e.knockVx.coerceIn(-MAX_KNOCKBACK_SPEED, MAX_KNOCKBACK_SPEED)
            e.knockVy = e.knockVy.coerceIn(-MAX_KNOCKBACK_SPEED, MAX_KNOCKBACK_SPEED)

            moveX += sepX + e.knockVx * kbResist
            moveY += sepY + e.knockVy * kbResist

            e.knockVx *= decay
            e.knockVy *= decay

            val rawNextX = e.x + moveX * dt
            val rawNextY = e.y + moveY * dt
            var finalX = if (rawNextX.isFinite()) rawNextX else e.x
            var finalY = if (rawNextY.isFinite()) rawNextY else e.y

            // Wall-slide anti-trap: when pinned against a border, redirect lost axis along the wall toward player
            val hitXWall = finalX < minX || finalX > maxX
            val hitYWall = finalY < minY || finalY > maxY
            if (hitXWall && !hitYWall && dist > 1f) {
                val slideDir = if (dy >= 0f) 1f else -1f
                finalY += slideDir * effectiveSpeed * 0.45f * dt
            } else if (hitYWall && !hitXWall && dist > 1f) {
                val slideDir = if (dx >= 0f) 1f else -1f
                finalX += slideDir * effectiveSpeed * 0.45f * dt
            }

            e.x = finalX.coerceIn(minX, maxX)
            e.y = finalY.coerceIn(minY, maxY)
        }
    }

    private fun hashBucket(cx: Int, cy: Int): Int {
        val raw = (cx * 73856093) xor (cy * 19349663)
        return raw and (GRID_BUCKET_COUNT - 1)
    }

    companion object {
        private const val CELL_SIZE = 56f
        private const val GRID_BUCKET_COUNT = 256 // Power of two for fast bitmasking
        private const val MAX_NEIGHBORS_PER_CELL = 8
        private const val MAX_KNOCKBACK_SPEED = 420f
    }
}
