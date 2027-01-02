package com.example.ergenekon.engine.weapons

import androidx.compose.ui.graphics.Color
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.DamageText
import com.example.ergenekon.engine.DamageTextStyle
import com.example.ergenekon.engine.EffectsHelper
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.ExperienceSystem
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Particle
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.XpGem
import com.example.ergenekon.model.ChestRewardSnapshot
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.WeaponBadgeSnapshot
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Modular simulation manager for all 5 legendary base weapons, 5 evolutions,
 * 5 passive items, status effects (burn/slow), and elite treasure chests.
 *
 * Completely decoupled from Compose rendering and reuses existing ObjectPools.
 */
class WeaponManager(
    private val random: Random = Random.Default,
) {
    val ownedWeapons: MutableList<WeaponSlot> = ArrayList(WeaponId.entries.size)
    val passives: PassiveInventory = PassiveInventory()

    val projectilePool = ObjectPool(GameConfig.MAX_ACTIVE_PROJECTILES) { ProjectileEntity() }
    val lightningPool = ObjectPool(GameConfig.MAX_ACTIVE_LIGHTNING_BOLTS) { LightningBoltEffect() }
    val shockwavePool = ObjectPool(GameConfig.MAX_ACTIVE_SHOCKWAVES) { ShockwaveEffect() }
    val spectralChainPool = ObjectPool(GameConfig.MAX_ACTIVE_SPECTRAL_CHAINS) { SpectralChainEffect() }
    val chestPool = ObjectPool(GameConfig.MAX_ACTIVE_CHESTS) { TreasureChestEntity() }

    private val chainVisitedIds = HashSet<Int>(16)
    private var nextChestId = 1
    private var lastChestSpawnTime = -100f
    private var firstEliteDroppedChest = false

    // Callbacks hook into GameEngine without allocating per frame
    var onScreenShake: ((Float) -> Unit)? = null
    var onEnemyKilledWithInfo: ((EnemyType, Boolean) -> Unit)? = null
    var onEliteKilled: ((Float, Float) -> Unit)? = null
    var onBossKilled: ((Float, Float) -> Unit)? = null
    var bossIgnoreDamage: ((EnemyEntity) -> Boolean)? = null
    var bossShieldAbsorb: ((EnemyEntity, Float) -> Float)? = null
    var onWeaponEvolved: ((WeaponId) -> Unit)? = null

    // Phase 7: Blessing & synergy multipliers (mutated on discrete events, never allocated per frame)
    var globalDamageMultiplier: Float = 1f
    var cooldownMultiplier: Float = 1f
    var chainDamageMultiplier: Float = 1f
    var chainRangeMultiplier: Float = 1f
    var woundedDamageBonus: Float = 0f
    var slowedDamageBonus: Float = 0f

    // Phase 8: Permanent Hall of Ancestors modifiers (strictly separate from temporary blessings; NOT cleared in reset())
    var permanentGlobalDamagePct: Float = 0f
    var permanentEvolvedDamagePct: Float = 0f
    var permanentSwordDamagePct: Float = 0f
    var permanentLightningDamagePct: Float = 0f
    var permanentSpiritDamagePct: Float = 0f
    var permanentSpiritDurationPct: Float = 0f

    // Phase 13: Class & mastery multipliers (strictly separate from blessings & permanents; NOT cleared in reset())
    var classProjectileDamageMult: Float = 1f
    var classProjectileSpeedMult: Float = 1f
    var classAreaDamageMult: Float = 1f
    var classEffectDurationMult: Float = 1f
    var classAttackCooldownMult: Float = 1f

    // Phase 29: Run-scoped Regional Relic (Bölgesel Emanetler) modifiers (zero allocs)
    var emanetProjectileDamageMult: Float = 1f
    var emanetProjectileSpeedMult: Float = 1f
    var emanetAreaDamageMult: Float = 1f
    var emanetDurationMult: Float = 1f
    var emanetBurnDamageMult: Float = 1f
    var emanetBurnDurationBonus: Float = 0f
    var emanetDistantDamageBonus: Float = 0f
    var emanetEliteBossDamageMult: Float = 1f

    // Reusable output slot set by update() when a chest is opened (avoids per-frame Pair allocation)
    var lastClaimedChestReward: ChestRewardSnapshot? = null
        private set

    fun reset() {
        ownedWeapons.clear()
        passives.reset()
        projectilePool.releaseAll()
        lightningPool.releaseAll()
        shockwavePool.releaseAll()
        spectralChainPool.releaseAll()
        chestPool.releaseAll()
        chainVisitedIds.clear()
        nextChestId = 1
        lastChestSpawnTime = -100f
        firstEliteDroppedChest = false
        lastClaimedChestReward = null
        globalDamageMultiplier = 1f
        cooldownMultiplier = 1f
        chainDamageMultiplier = 1f
        chainRangeMultiplier = 1f
        woundedDamageBonus = 0f
        slowedDamageBonus = 0f
        emanetProjectileDamageMult = 1f
        emanetProjectileSpeedMult = 1f
        emanetAreaDamageMult = 1f
        emanetDurationMult = 1f
        emanetBurnDamageMult = 1f
        emanetBurnDurationBonus = 0f
        emanetDistantDamageBonus = 0f
        emanetEliteBossDamageMult = 1f

        // Alp begins his run bearing Gök Kılıcı Lv 1 alongside his classic curved sabre
        unlockWeapon(WeaponId.GOK_KILICI)
    }

    fun releaseVisualsOnly() {
        projectilePool.releaseAll()
        lightningPool.releaseAll()
        shockwavePool.releaseAll()
        spectralChainPool.releaseAll()
        chestPool.releaseAll()
        chainVisitedIds.clear()
        lastClaimedChestReward = null
    }

    fun getWeaponSlot(id: WeaponId): WeaponSlot? = ownedWeapons.firstOrNull { it.definition.id == id }

    fun unlockWeapon(id: WeaponId): WeaponSlot {
        getWeaponSlot(id)?.let { return it }
        val slot = WeaponSlot(WeaponCatalog.getWeapon(id), level = 1, isEvolved = false)
        ownedWeapons.add(slot)
        return slot
    }

    fun upgradeWeapon(id: WeaponId): Boolean {
        val slot = getWeaponSlot(id) ?: return false
        if (!slot.canUpgrade) return false
        slot.upgrade()
        return true
    }

    /**
     * Checks strict evolution eligibility:
     * Base weapon level == 8 (not yet evolved) AND paired passive item level == 5.
     */
    fun findEligibleEvolutions(): List<WeaponSlot> {
        val eligible = ArrayList<WeaponSlot>()
        for (i in ownedWeapons.indices) {
            val slot = ownedWeapons[i]
            if (!slot.isEvolved && slot.level >= slot.maxLevel) {
                val reqPassive = slot.definition.evolution.requiredPassiveId
                if (passives.getLevel(reqPassive) >= WeaponCatalog.getPassive(reqPassive).maxLevel) {
                    eligible.add(slot)
                }
            }
        }
        return eligible
    }

    fun isEvolutionEligible(id: WeaponId): Boolean {
        val slot = getWeaponSlot(id) ?: return false
        if (slot.isEvolved || slot.level < slot.maxLevel) return false
        val reqPassive = slot.definition.evolution.requiredPassiveId
        return passives.getLevel(reqPassive) >= WeaponCatalog.getPassive(reqPassive).maxLevel
    }

    /**
     * Spawns a treasure chest at the given position when an elite enemy falls,
     * respecting configurable cooldown, drop chance, and pool capacity.
     */
    fun maybeSpawnChestFromElite(x: Float, y: Float, elapsedSeconds: Float): Boolean {
        if (chestPool.activeCount >= GameConfig.MAX_ACTIVE_CHESTS) return false
        if (elapsedSeconds - lastChestSpawnTime < GameConfig.CHEST_MIN_SPAWN_INTERVAL_SEC && firstEliteDroppedChest) {
            return false
        }
        val shouldDrop = !firstEliteDroppedChest || random.nextFloat() < GameConfig.CHEST_DROP_CHANCE_ELITE
        if (!shouldDrop) return false

        val chest = chestPool.obtain() ?: return false
        chest.init(nextChestId++, x, y)
        lastChestSpawnTime = elapsedSeconds
        firstEliteDroppedChest = true
        return true
    }

    /**
     * Force-spawns a chest (used by tests or scripted elite milestones).
     */
    fun spawnChest(x: Float, y: Float): TreasureChestEntity? {
        val chest = chestPool.obtain() ?: return null
        chest.init(nextChestId++, x, y)
        return chest
    }

    /**
     * Claims a chest reward exactly once. Evolves one eligible weapon if requirements are met;
     * otherwise grants a useful normal reward (weapon/passive upgrade or HP + XP boost).
     */
    fun claimChestReward(
        chest: TreasureChestEntity,
        player: PlayerEntity,
        experienceSystem: ExperienceSystem,
        soundEngine: SoundPlayer,
    ): ChestRewardSnapshot? {
        if (!chest.active || chest.granted) return null
        chest.granted = true
        chestPool.release(chest)

        val eligible = findEligibleEvolutions()
        if (eligible.isNotEmpty()) {
            val chosen = eligible[random.nextInt(eligible.size)]
            val baseName = chosen.definition.displayName
            val passiveName = WeaponCatalog.getPassive(chosen.definition.evolution.requiredPassiveId).displayName
            chosen.evolve()
            onWeaponEvolved?.invoke(chosen.definition.id)
            soundEngine.playEvolution()
            return ChestRewardSnapshot(
                isEvolution = true,
                title = chosen.displayName,
                subtitle = chosen.description,
                baseWeaponName = baseName,
                passiveName = passiveName,
                accentHex = chosen.accentHex,
                bonusLabel = "LEGENDARY EVOLUTION",
            )
        }

        // Normal treasure chest reward when no evolution requirements are satisfied
        soundEngine.playChestOpen()
        val healAmount = (player.maxHp * 0.35f).roundToInt()
        player.hp = (player.hp + healAmount).coerceAtMost(player.maxHp)

        val upgradableWeapon = ownedWeapons.filter { it.canUpgrade }.let {
            if (it.isNotEmpty()) it[random.nextInt(it.size)] else null
        }
        if (upgradableWeapon != null) {
            upgradableWeapon.upgrade()
            return ChestRewardSnapshot(
                isEvolution = false,
                title = upgradableWeapon.displayName,
                subtitle = "Ancient relic forged your weapon stronger & restored $healAmount HP.",
                accentHex = upgradableWeapon.accentHex,
                bonusLabel = "LV ${upgradableWeapon.level - 1} → ${upgradableWeapon.level}",
            )
        }

        val bonusXp = (experienceSystem.xpToNextLevel * 0.45f).roundToInt().coerceAtLeast(35)
        experienceSystem.grantBonusXp(bonusXp)
        return ChestRewardSnapshot(
            isEvolution = false,
            title = "TREASURE OF ERGENEKON",
            subtitle = "Restored $healAmount HP and awakened +$bonusXp ancestral XP.",
            accentHex = 0xFFF2C94C,
            bonusLabel = "+$bonusXp XP  •  +$healAmount HP",
        )
    }

    /**
     * Advances all active weapons, projectiles, status DOTs, VFX lifetimes, and chest pickup checks.
     * Returns total kills caused by weapons and burn effects during this tick.
     * Any opened chest reward is published via [lastClaimedChestReward] to avoid per-frame Pair allocations.
     */
    fun update(
        dt: Float,
        elapsedSeconds: Float,
        player: PlayerEntity,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        experienceSystem: ExperienceSystem,
        soundEngine: SoundPlayer,
    ): Int {
        lastClaimedChestReward = null
        if (!dt.isFinite() || dt <= 0f) return 0
        var kills = 0

        // 1. Update visual effect lifetimes
        updateEffects(dt)

        // 2. Tick burning damage-over-time on enemies
        kills += updateBurnDot(dt, elapsedSeconds, enemyPool, gemPool, particlePool, damageTextPool, experienceSystem, soundEngine)

        // 3. Tick each owned weapon slot
        for (i in ownedWeapons.indices) {
            val slot = ownedWeapons[i]
            kills += when (slot.definition.id) {
                WeaponId.GOK_KILICI -> updateGokKilici(
                    dt, elapsedSeconds, slot, player, enemyPool, gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                )
                WeaponId.ATES_OKU -> updateAtesOku(dt, slot, player, enemyPool.active, soundEngine)
                WeaponId.SIMSEK_MIZRAGI -> updateSimsekMizragi(
                    dt, elapsedSeconds, slot, player, enemyPool, gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                )
                WeaponId.RUH_ZINCIRI -> updateRuhZinciri(
                    dt, elapsedSeconds, slot, player, enemyPool, gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                )
                WeaponId.DEMIR_BALTA -> updateDemirBalta(dt, slot, player, enemyPool.active, soundEngine)
            }
        }

        // 4. Advance independent projectiles & resolve collisions
        kills += updateProjectiles(
            dt, elapsedSeconds, enemyPool, gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
        )

        // 5. Update treasure chest bobbing & check player pickup interaction
        var claimedReward: ChestRewardSnapshot? = null
        val chests = chestPool.active
        var cIdx = chests.lastIndex
        while (cIdx >= 0) {
            val chest = chests[cIdx]
            if (!chest.active || chest.granted) {
                cIdx--
                continue
            }
            chest.bobPhase += dt * 3.6f
            val dx = player.x - chest.x
            val dy = player.y - chest.y
            val interactDist = GameConfig.CHEST_INTERACT_RADIUS + player.radius
            if (dx * dx + dy * dy <= interactDist * interactDist && claimedReward == null) {
                claimedReward = claimChestReward(chest, player, experienceSystem, soundEngine)
                lastClaimedChestReward = claimedReward
                EffectsHelper.burstParticles(
                    particlePool, chest.x, chest.y, count = 16,
                    speedMin = 80f, speedMax = 240f,
                    colorA = COLOR_GOLD, colorB = COLOR_TURQUOISE, size = 6f, random = random,
                )
                break
            }
            cIdx--
        }

        return kills
    }

    // =========================================================================
    // WEAPON 1: GÖK KILICI -> TENGRİ'NİN GAZABI (Orbiting blades + shockwave)
    // =========================================================================
    private fun updateGokKilici(
        dt: Float,
        elapsedSeconds: Float,
        slot: WeaponSlot,
        player: PlayerEntity,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        experienceSystem: ExperienceSystem,
        soundEngine: SoundPlayer,
    ): Int {
        val stats = slot.currentStats
        slot.orbitAngle = (slot.orbitAngle + stats.projectileSpeed * dt) % TWO_PI

        // Tick down per-enemy hit cooldowns so rotating blades don't spam every single frame
        if (slot.orbitHitCooldowns.isNotEmpty()) {
            val iter = slot.orbitHitCooldowns.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                val next = entry.value - dt
                if (next <= 0f) iter.remove() else entry.setValue(next)
            }
        }

        val evolvedMult = if (slot.isEvolved) 1f + permanentEvolvedDamagePct.coerceIn(0f, 0.26f) else 1f
        val dmg = stats.damage * passives.skyBladeDamageMult() * (1f + permanentSwordDamagePct.coerceIn(0f, 0.16f)) * evolvedMult
        val bladeCount = stats.count
        if (bladeCount <= 0) return 0
        val orbitR = stats.range
        val hitRadiusSq = (if (slot.isEvolved) 32f else 25f).let { it * it }
        val perEnemyCd = (stats.cooldown * passives.attackCooldownMult() * cooldownMultiplier * classAttackCooldownMult).coerceAtLeast(0.14f)

        var kills = 0
        val activeEnemies = enemyPool.active

        for (b in 0 until bladeCount) {
            val angle = slot.orbitAngle + (TWO_PI * b / bladeCount)
            val bx = player.x + cos(angle) * orbitR
            val by = player.y + sin(angle) * orbitR

            var eIdx = activeEnemies.lastIndex
            while (eIdx >= 0) {
                val e = activeEnemies[eIdx]
                if (e.active && e.hp > 0f && !slot.orbitHitCooldowns.containsKey(e.id)) {
                    val dx = e.x - bx
                    val dy = e.y - by
                    val combinedSq = hitRadiusSq + e.radius * e.radius
                    if (dx * dx + dy * dy <= combinedSq) {
                        slot.orbitHitCooldowns[e.id] = perEnemyCd
                        val killed = damageEnemyAtIndex(
                            enemyPool, eIdx, elapsedSeconds, dmg, bx, by, 140f,
                            if (slot.isEvolved) COLOR_GOLD else COLOR_TURQUOISE,
                            gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                        )
                        if (killed) kills++
                    }
                }
                eIdx = minOf(eIdx - 1, activeEnemies.lastIndex)
            }
        }

        // Evolution special: TENGRİ'NİN GAZABI periodic expanding turquoise-gold shockwave
        if (slot.isEvolved) {
            slot.secondaryTimer -= dt
            if (slot.secondaryTimer <= 0f) {
                slot.secondaryTimer = 2.8f
                val waveR = stats.areaRadius
                shockwavePool.obtain()?.init(
                    player.x, player.y, waveR, life = 0.45f,
                    primaryColor = 0xFF22D3EE, accentColor = 0xFFF2C94C, width = 12f,
                )
                onScreenShake?.invoke(4.5f)
                var eIdx = activeEnemies.lastIndex
                while (eIdx >= 0) {
                    val e = activeEnemies[eIdx]
                    if (e.active && e.hp > 0f) {
                        val dx = e.x - player.x
                        val dy = e.y - player.y
                        if (dx * dx + dy * dy <= (waveR + e.radius) * (waveR + e.radius)) {
                            if (damageEnemyAtIndex(
                                    enemyPool, eIdx, elapsedSeconds, dmg * 0.85f, player.x, player.y, 260f,
                                    COLOR_GOLD, gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                                )
                            ) kills++
                        }
                    }
                    eIdx = minOf(eIdx - 1, activeEnemies.lastIndex)
                }
            }
        }

        return kills
    }

    // =========================================================================
    // WEAPON 2: ATEŞ OKU -> BOZKURT'UN ALEVİ (Targeted fire / piercing flame arrows)
    // =========================================================================
    private fun updateAtesOku(
        dt: Float,
        slot: WeaponSlot,
        player: PlayerEntity,
        enemies: List<EnemyEntity>,
        soundEngine: SoundPlayer,
    ): Int {
        slot.cooldownTimer -= dt
        if (slot.cooldownTimer > 0f) return 0

        val stats = slot.currentStats
        val nearest = findNearestEnemy(player.x, player.y, enemies, stats.range) ?: run {
            slot.cooldownTimer = 0.15f
            return 0
        }

        val baseAngle = atan2(nearest.y - player.y, nearest.x - player.x)
        val projSpeed = stats.projectileSpeed * passives.projectileSpeedMult() * classProjectileSpeedMult.coerceIn(0.90f, 1.35f) * emanetProjectileSpeedMult.coerceIn(1f, 1.30f)
        val count = stats.count
        val spreadStep = 0.16f
        val pierce = if (slot.isEvolved) 4 else 1
        // Fire arrow burn duration uses its own weapon progression/evolution stats (never Ruh Muskası or Mire Reed)
        val burnDur = (stats.effectDuration * classEffectDurationMult.coerceIn(0.85f, 1.50f)) + emanetBurnDurationBonus.coerceIn(0f, 2.0f)
        val burnDps = if (slot.isEvolved) stats.damage * 0.36f else stats.damage * 0.2f

        val evolvedMult = if (slot.isEvolved) 1f + permanentEvolvedDamagePct.coerceIn(0f, 0.26f) else 1f
        val arrowDmg = stats.damage * evolvedMult * classProjectileDamageMult.coerceIn(0.85f, 1.42f) * emanetProjectileDamageMult.coerceIn(1f, 1.45f)
        for (k in 0 until count) {
            val proj = projectilePool.obtain() ?: break
            val offset = (k - (count - 1) * 0.5f) * spreadStep
            val angle = baseAngle + offset
            proj.init(
                projKind = if (slot.isEvolved) ProjectileKind.FLAME_ARROW else ProjectileKind.ARROW,
                startX = player.x + cos(angle) * 18f,
                startY = player.y + sin(angle) * 18f,
                velX = cos(angle) * projSpeed,
                velY = sin(angle) * projSpeed,
                dirAngle = angle,
                projRadius = if (slot.isEvolved) 12f else 9f,
                projDamage = arrowDmg,
                maxDist = stats.range,
                pierce = pierce,
                burnDur = burnDur,
                burnDamagePerSec = burnDps * classProjectileDamageMult.coerceIn(0.85f, 1.42f),
                knock = 95f,
                origX = player.x,
                origY = player.y,
            )
        }

        slot.cooldownTimer = (stats.cooldown * passives.attackCooldownMult() * cooldownMultiplier * classAttackCooldownMult).coerceAtLeast(0.18f)
        soundEngine.playArrowLaunch()
        return 0
    }

    // =========================================================================
    // WEAPON 3: ŞİMŞEK MIZRAĞI -> YILDIRIM FIRTINASI (Chaining lightning)
    // =========================================================================
    private fun updateSimsekMizragi(
        dt: Float,
        elapsedSeconds: Float,
        slot: WeaponSlot,
        player: PlayerEntity,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        experienceSystem: ExperienceSystem,
        soundEngine: SoundPlayer,
    ): Int {
        slot.cooldownTimer -= dt
        if (slot.cooldownTimer > 0f) return 0

        val stats = slot.currentStats
        val activeEnemies = enemyPool.active
        val firstTarget = findNearestEnemy(player.x, player.y, activeEnemies, stats.range) ?: run {
            slot.cooldownTimer = 0.2f
            return 0
        }

        val chainLimit = stats.count
        val jumpRange = stats.areaRadius * passives.lightningRangeMult() * chainRangeMultiplier
        val evolvedMult = if (slot.isEvolved) 1f + permanentEvolvedDamagePct.coerceIn(0f, 0.26f) else 1f
        val dmg = stats.damage * passives.lightningDamageMult() * chainDamageMultiplier *
            (1f + permanentLightningDamagePct.coerceIn(0f, 0.24f)) * evolvedMult
        val bolt = lightningPool.obtain()
        bolt?.start(evolved = slot.isEvolved, life = if (slot.isEvolved) 0.34f else 0.26f)
        bolt?.addPoint(player.x, player.y - 18f)

        chainVisitedIds.clear()
        var current: EnemyEntity? = firstTarget
        var kills = 0
        var hitsInChain = 0

        while (current != null && hitsInChain < chainLimit) {
            if (!chainVisitedIds.add(current.id)) break
            val tx = current.x
            val ty = current.y
            bolt?.addPoint(tx, ty)

            val activeIdx = current.activeIndex
            val dmgScale = if (slot.isEvolved) 1f else (1f - hitsInChain * 0.06f).coerceAtLeast(0.65f)
            if (activeIdx in activeEnemies.indices && activeEnemies[activeIdx] === current) {
                if (damageEnemyAtIndex(
                        enemyPool, activeIdx, elapsedSeconds, dmg * dmgScale, player.x, player.y, 110f,
                        if (slot.isEvolved) COLOR_LIGHTNING_WHITE else COLOR_LIGHTNING_BLUE,
                        gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                    )
                ) kills++
            }
            hitsInChain++

            // Find closest unvisited enemy within jumpRange
            current = findNextChainTarget(tx, ty, activeEnemies, jumpRange, chainVisitedIds)
        }

        if (slot.isEvolved) {
            shockwavePool.obtain()?.init(
                firstTarget.x, firstTarget.y, 92f, life = 0.28f,
                primaryColor = 0xFF60A5FA, accentColor = 0xFFFFFFFF, width = 7f,
            )
            onScreenShake?.invoke(3.5f)
        }

        slot.cooldownTimer = (stats.cooldown * passives.attackCooldownMult() * cooldownMultiplier * classAttackCooldownMult).coerceAtLeast(0.28f)
        soundEngine.playLightning()
        return kills
    }

    // =========================================================================
    // WEAPON 4: RUH ZİNCİRİ -> ERLİK'İN PRANGASI (Spectral slow + periodic damage)
    // =========================================================================
    private fun updateRuhZinciri(
        dt: Float,
        elapsedSeconds: Float,
        slot: WeaponSlot,
        player: PlayerEntity,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        experienceSystem: ExperienceSystem,
        soundEngine: SoundPlayer,
    ): Int {
        slot.cooldownTimer -= dt
        if (slot.cooldownTimer > 0f) return 0

        val stats = slot.currentStats
        val activeEnemies = enemyPool.active
        val range = stats.range
        val evolvedMult = if (slot.isEvolved) 1f + permanentEvolvedDamagePct.coerceIn(0f, 0.26f) else 1f
        val dmg = stats.damage * passives.spectralDamageMult() * (1f + permanentSpiritDamagePct.coerceIn(0f, 0.16f)) * evolvedMult * classAreaDamageMult.coerceIn(0.85f, 1.42f) * emanetAreaDamageMult.coerceIn(1f, 1.45f)
        val slowDur = stats.effectDuration * passives.spectralDurationMult() * (1f + permanentSpiritDurationPct.coerceIn(0f, 0.20f)) * classEffectDurationMult.coerceIn(0.85f, 1.50f) * emanetDurationMult.coerceIn(1f, 1.40f)
        val slowStr = (stats.slowStrength * (1f + passives.getLevel(PassiveItemId.RUH_MUSKASI) * 0.06f))
            .coerceAtMost(0.72f)

        var kills = 0
        var lashed = 0
        val maxChains = stats.count
        var eIdx = activeEnemies.lastIndex
        while (eIdx >= 0 && lashed < maxChains) {
            val e = activeEnemies[eIdx]
            if (e.active && e.hp > 0f) {
                val dx = e.x - player.x
                val dy = e.y - player.y
                if (dx * dx + dy * dy <= (range + e.radius) * (range + e.radius)) {
                    val ex = e.x
                    val ey = e.y
                    e.applySlow(slowStr, slowDur)
                    if (slot.isEvolved) {
                        // Evolved Erlik'in Prangası also withers trapped souls periodically
                        e.applyBurn(dmg * 0.32f, slowDur * 0.75f + emanetBurnDurationBonus.coerceIn(0f, 2.0f))
                    }
                    spectralChainPool.obtain()?.init(
                        player.x, player.y, ex, ey, range, slot.isEvolved,
                        life = if (slot.isEvolved) 0.44f else 0.34f,
                    )
                    if (damageEnemyAtIndex(
                            enemyPool, eIdx, elapsedSeconds, dmg, player.x, player.y, 70f,
                            if (slot.isEvolved) COLOR_SPECTRAL_EVOLVED else COLOR_SPECTRAL,
                            gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                        )
                    ) kills++
                    lashed++
                }
            }
            eIdx = minOf(eIdx - 1, activeEnemies.lastIndex)
        }

        if (lashed > 0) {
            soundEngine.playSpectralChain()
            slot.cooldownTimer = (stats.cooldown * passives.attackCooldownMult() * cooldownMultiplier * classAttackCooldownMult).coerceAtLeast(0.35f)
        } else {
            slot.cooldownTimer = 0.2f
        }
        return kills
    }

    // =========================================================================
    // WEAPON 5: DEMİR BALTA -> DAĞ PARÇALAYAN (Heavy spinning AoE axes)
    // =========================================================================
    private fun updateDemirBalta(
        dt: Float,
        slot: WeaponSlot,
        player: PlayerEntity,
        enemies: List<EnemyEntity>,
        soundEngine: SoundPlayer,
    ): Int {
        slot.cooldownTimer -= dt
        if (slot.cooldownTimer > 0f) return 0

        val stats = slot.currentStats
        val nearest = findNearestEnemy(player.x, player.y, enemies, stats.range)
        val baseAngle = if (nearest != null) {
            atan2(nearest.y - player.y, nearest.x - player.x)
        } else {
            atan2(player.facingY, player.facingX)
        }

        val projSpeed = stats.projectileSpeed * passives.projectileSpeedMult() * classProjectileSpeedMult.coerceIn(0.90f, 1.35f) * emanetProjectileSpeedMult.coerceIn(1f, 1.30f)
        val evolvedMult = if (slot.isEvolved) 1f + permanentEvolvedDamagePct.coerceIn(0f, 0.26f) else 1f
        val dmg = stats.damage * passives.heavyDamageMult() * evolvedMult * classAreaDamageMult.coerceIn(0.85f, 1.42f) * emanetAreaDamageMult.coerceIn(1f, 1.45f)
        val areaR = stats.areaRadius * passives.heavyAreaMult()
        val count = stats.count
        val spreadStep = 0.34f

        for (k in 0 until count) {
            val proj = projectilePool.obtain() ?: break
            val offset = (k - (count - 1) * 0.5f) * spreadStep
            val angle = baseAngle + offset
            proj.init(
                projKind = if (slot.isEvolved) ProjectileKind.MOUNTAIN_AXE else ProjectileKind.AXE,
                startX = player.x + cos(angle) * 20f,
                startY = player.y + sin(angle) * 20f,
                velX = cos(angle) * projSpeed,
                velY = sin(angle) * projSpeed,
                dirAngle = angle,
                projRadius = if (slot.isEvolved) 20f else 15f,
                projDamage = dmg,
                maxDist = stats.range,
                pierce = 1,
                aoeRadius = areaR,
                knock = if (slot.isEvolved) 360f else 240f,
                origX = player.x,
                origY = player.y,
            )
        }

        slot.cooldownTimer = (stats.cooldown * passives.attackCooldownMult() * cooldownMultiplier * classAttackCooldownMult).coerceAtLeast(0.42f)
        soundEngine.playSlash()
        return 0
    }

    // =========================================================================
    // Projectiles, AoE impacts, Burn DOT & VFX lifetime updates
    // =========================================================================
    private fun updateProjectiles(
        dt: Float,
        elapsedSeconds: Float,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        experienceSystem: ExperienceSystem,
        soundEngine: SoundPlayer,
    ): Int {
        var kills = 0
        val projectiles = projectilePool.active
        val activeEnemies = enemyPool.active

        var pIdx = projectiles.lastIndex
        while (pIdx >= 0) {
            val p = projectiles[pIdx]
            if (!p.active) {
                pIdx--
                continue
            }

            val stepX = p.vx * dt
            val stepY = p.vy * dt
            p.x += stepX
            p.y += stepY
            p.traveledDistance += hypot(stepX, stepY)
            if (p.kind == ProjectileKind.AXE || p.kind == ProjectileKind.MOUNTAIN_AXE) {
                p.spin += dt * 13f
            }

            var expired = p.traveledDistance >= p.maxDistance

            if (!expired) {
                var eIdx = activeEnemies.lastIndex
                while (eIdx >= 0) {
                    val e = activeEnemies[eIdx]
                    if (e.active && e.hp > 0f && !p.hitEnemyIds.contains(e.id)) {
                        val dx = e.x - p.x
                        val dy = e.y - p.y
                        val hitDist = p.radius + e.radius
                        if (dx * dx + dy * dy <= hitDist * hitDist) {
                            p.hitEnemyIds.add(e.id)

                            if (p.kind == ProjectileKind.AXE || p.kind == ProjectileKind.MOUNTAIN_AXE) {
                                // Heavy area smash impact
                                val isEvolved = p.kind == ProjectileKind.MOUNTAIN_AXE
                                kills += triggerAreaImpact(
                                    impactX = p.x,
                                    impactY = p.y,
                                    areaRadius = p.areaRadius,
                                    damage = p.damage,
                                    knockback = p.knockback,
                                    isEvolved = isEvolved,
                                    elapsedSeconds = elapsedSeconds,
                                    enemyPool = enemyPool,
                                    gemPool = gemPool,
                                    particlePool = particlePool,
                                    damageTextPool = damageTextPool,
                                    experienceSystem = experienceSystem,
                                    soundEngine = soundEngine,
                                )
                                expired = true
                                break
                            } else {
                                // Arrow / Piercing Flame Arrow
                                if (p.burnDuration > 0f && p.burnDps > 0f) {
                                    e.applyBurn(p.burnDps, p.burnDuration)
                                }
                                if (damageEnemyAtIndex(
                                        enemyPool, eIdx, elapsedSeconds, p.damage, p.x, p.y, p.knockback,
                                        if (p.kind == ProjectileKind.FLAME_ARROW) COLOR_FIRE_RED else COLOR_FIRE_ORANGE,
                                        gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                                        originX = p.originX,
                                        originY = p.originY,
                                    )
                                ) kills++
                                soundEngine.playArrowImpact()

                                p.pierceRemaining--
                                if (p.pierceRemaining <= 0) {
                                    expired = true
                                    break
                                }
                            }
                        }
                    }
                    eIdx = minOf(eIdx - 1, activeEnemies.lastIndex)
                }
            }

            if (expired) {
                projectilePool.releaseAtActiveIndex(pIdx)
            }
            pIdx--
        }

        return kills
    }

    private fun triggerAreaImpact(
        impactX: Float,
        impactY: Float,
        areaRadius: Float,
        damage: Float,
        knockback: Float,
        isEvolved: Boolean,
        elapsedSeconds: Float,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        experienceSystem: ExperienceSystem,
        soundEngine: SoundPlayer,
    ): Int {
        var kills = 0
        val activeEnemies = enemyPool.active
        val radSq = areaRadius * areaRadius
        var eIdx = activeEnemies.lastIndex
        while (eIdx >= 0) {
            val e = activeEnemies[eIdx]
            if (e.active && e.hp > 0f) {
                val dx = e.x - impactX
                val dy = e.y - impactY
                val extra = e.radius
                if (dx * dx + dy * dy <= radSq + extra * extra) {
                    if (damageEnemyAtIndex(
                            enemyPool, eIdx, elapsedSeconds, damage, impactX, impactY, knockback,
                            if (isEvolved) COLOR_GOLD else COLOR_AXE_ORANGE,
                            gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                        )
                    ) kills++
                }
            }
            eIdx = minOf(eIdx - 1, activeEnemies.lastIndex)
        }

        shockwavePool.obtain()?.init(
            impactX, impactY, areaRadius,
            life = if (isEvolved) 0.46f else 0.30f,
            primaryColor = if (isEvolved) 0xFFF59E0B else 0xFFD97706,
            accentColor = if (isEvolved) 0xFFFEF08A else 0xFF94A3B8,
            width = if (isEvolved) 14f else 8f,
        )
        EffectsHelper.burstParticles(
            particlePool, impactX, impactY,
            count = if (isEvolved) 16 else 9,
            speedMin = 70f, speedMax = if (isEvolved) 260f else 180f,
            colorA = COLOR_GOLD, colorB = COLOR_AXE_ORANGE, size = if (isEvolved) 6f else 5f,
            random = random,
        )
        soundEngine.playAxeImpact()
        onScreenShake?.invoke(if (isEvolved) 6.5f else 3.8f)
        return kills
    }

    private fun updateBurnDot(
        dt: Float,
        elapsedSeconds: Float,
        enemyPool: ObjectPool<EnemyEntity>,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        experienceSystem: ExperienceSystem,
        soundEngine: SoundPlayer,
    ): Int {
        var kills = 0
        val activeEnemies = enemyPool.active
        var eIdx = activeEnemies.lastIndex
        while (eIdx >= 0) {
            val e = activeEnemies[eIdx]
            if (e.active && e.hp > 0f && e.burnTimer > 0f) {
                e.burnTimer = (e.burnTimer - dt).coerceAtLeast(0f)
                e.burnTickTimer -= dt
                if (e.burnTickTimer <= 0f) {
                    e.burnTickTimer = 0.42f
                    val tickDmg = (e.burnDps * 0.42f * emanetBurnDamageMult.coerceIn(1f, 1.70f)).coerceAtLeast(1f)
                    if (damageEnemyAtIndex(
                            enemyPool, eIdx, elapsedSeconds, tickDmg, e.x, e.y, 0f,
                            COLOR_FIRE_ORANGE, gemPool, particlePool, damageTextPool, experienceSystem, soundEngine,
                        )
                    ) kills++
                }
                if (e.burnTimer <= 0f) {
                    e.burnDps = 0f
                }
            }
            eIdx = minOf(eIdx - 1, activeEnemies.lastIndex)
        }
        return kills
    }

    private fun updateEffects(dt: Float) {
        val bolts = lightningPool.active
        var b = bolts.lastIndex
        while (b >= 0) {
            val bolt = bolts[b]
            bolt.age += dt
            if (bolt.age >= bolt.duration) lightningPool.releaseAtActiveIndex(b)
            b--
        }

        val waves = shockwavePool.active
        var w = waves.lastIndex
        while (w >= 0) {
            val wave = waves[w]
            wave.age += dt
            if (wave.age >= wave.duration) shockwavePool.releaseAtActiveIndex(w)
            w--
        }

        val chains = spectralChainPool.active
        var c = chains.lastIndex
        while (c >= 0) {
            val chain = chains[c]
            chain.age += dt
            if (chain.age >= chain.duration) spectralChainPool.releaseAtActiveIndex(c)
            c--
        }
    }

    private fun damageEnemyAtIndex(
        enemyPool: ObjectPool<EnemyEntity>,
        activeIndex: Int,
        elapsedSeconds: Float,
        damage: Float,
        sourceX: Float,
        sourceY: Float,
        knockback: Float,
        tint: Color,
        gemPool: ObjectPool<XpGem>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        experienceSystem: ExperienceSystem,
        soundEngine: SoundPlayer,
        originX: Float = sourceX,
        originY: Float = sourceY,
    ): Boolean {
        val enemy = enemyPool.active.getOrNull(activeIndex) ?: return false
        if (!enemy.active || enemy.hp <= 0f || damage <= 0f || !damage.isFinite()) return false
        if (enemy.isBoss && bossIgnoreDamage?.invoke(enemy) == true) {
            damageTextPool.obtain()?.init(
                spawnX = enemy.x,
                spawnY = enemy.y - enemy.radius - 6f,
                valueText = "IMMUNE",
                tint = Color(0xFF22D3EE),
                crit = false,
                random = random,
                textStyle = DamageTextStyle.IMMUNE,
            )
            return false
        }
        val isWounded = enemy.maxHp > 0f && (enemy.hp / enemy.maxHp) <= 0.50f
        val woundedMult = if (isWounded) 1f + woundedDamageBonus.coerceIn(0f, 0.65f) else 1f
        val slowedMult = if (enemy.slowTimer > 0f) 1f + slowedDamageBonus.coerceIn(0f, 0.30f) else 1f
        val permGlobalMult = 1f + permanentGlobalDamagePct.coerceIn(0f, 0.22f)
        val eliteBossMult = if (enemy.isElite || enemy.isBoss) emanetEliteBossDamageMult.coerceIn(1f, 1.40f) else 1f
        val distDx = enemy.x - originX
        val distDy = enemy.y - originY
        val distMult = if (emanetDistantDamageBonus > 0f && distDx.isFinite() && distDy.isFinite() &&
            (distDx * distDx + distDy * distDy) > 160f * 160f
        ) {
            1f + emanetDistantDamageBonus.coerceIn(0f, 0.32f)
        } else {
            1f
        }
        val scaledDamage = damage * globalDamageMultiplier.coerceIn(0.5f, 2.0f) * permGlobalMult * woundedMult * slowedMult * eliteBossMult * distMult
        val hpDamage = if (enemy.isBoss) {
            bossShieldAbsorb?.invoke(enemy, scaledDamage) ?: scaledDamage
        } else {
            scaledDamage
        }
        if (!hpDamage.isFinite()) return false
        val shieldAbsorbed = enemy.isBoss && hpDamage < scaledDamage - 0.5f
        if (enemy.isBoss && hpDamage <= 0.01f) {
            damageTextPool.obtain()?.init(
                spawnX = enemy.x,
                spawnY = enemy.y - enemy.radius - 6f,
                valueText = "BLOCKED",
                tint = Color(0xFF7DD3FC),
                crit = false,
                random = random,
                textStyle = DamageTextStyle.BLOCKED,
            )
            return false
        }
        enemy.hp = (enemy.hp - hpDamage).coerceAtLeast(0f)
        enemy.hitFlashTimer = 0.12f

        if (knockback > 0f) {
            val dx = enemy.x - sourceX
            val dy = enemy.y - sourceY
            val dist = hypot(dx, dy).coerceAtLeast(0.001f)
            val kbMult = when {
                enemy.isBoss -> 0.12f
                enemy.isHeavyEnemy -> 0.45f
                enemy.isElite -> 0.65f
                else -> 1.0f
            }
            enemy.knockVx += (dx / dist) * knockback * kbMult
            enemy.knockVy += (dy / dist) * knockback * kbMult
        }

        damageTextPool.obtain()?.init(
            spawnX = enemy.x,
            spawnY = enemy.y - enemy.radius,
            valueText = if (shieldAbsorbed) "${hpDamage.roundToInt()} BLK" else hpDamage.roundToInt().toString(),
            tint = if (shieldAbsorbed) Color(0xFF7DD3FC) else tint,
            crit = false,
            random = random,
            textStyle = if (shieldAbsorbed) DamageTextStyle.BLOCKED else DamageTextStyle.NORMAL,
        )

        if (enemy.hp <= 0f) {
            val dropX = enemy.x
            val dropY = enemy.y
            val dropXp = enemy.xpValue
            val dropSeed = enemy.id * 0.7f
            val wasElite = enemy.isElite
            val wasBoss = enemy.isBoss
            val killedType = enemy.type
            enemyPool.releaseAtActiveIndex(activeIndex)
            experienceSystem.spawnGem(gemPool, dropX, dropY, dropXp, dropSeed)
            EffectsHelper.burstParticles(
                particlePool, dropX, dropY, count = if (wasBoss) 28 else if (wasElite) 16 else 8,
                speedMin = 50f, speedMax = if (wasBoss) 280f else if (wasElite) 210f else 155f,
                colorA = tint, colorB = COLOR_GOLD, size = if (wasBoss) 8f else if (wasElite) 6f else 5f,
                random = random,
            )
            if (wasBoss) {
                onBossKilled?.invoke(dropX, dropY)
            } else if (wasElite) {
                onEliteKilled?.invoke(dropX, dropY)
                maybeSpawnChestFromElite(dropX, dropY, elapsedSeconds)
            }
            onEnemyKilledWithInfo?.invoke(killedType, wasElite || wasBoss)
            soundEngine.playKill()
            return true
        }
        return false
    }

    private fun findNearestEnemy(
        x: Float,
        y: Float,
        enemies: List<EnemyEntity>,
        maxRange: Float,
    ): EnemyEntity? {
        var best: EnemyEntity? = null
        var bestDistSq = maxRange * maxRange
        for (i in enemies.indices) {
            val e = enemies[i]
            if (!e.active || e.hp <= 0f) continue
            if (e.isBoss && bossIgnoreDamage?.invoke(e) == true) continue
            val dx = e.x - x
            val dy = e.y - y
            val dSq = dx * dx + dy * dy
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                best = e
            }
        }
        return best
    }

    private fun findNextChainTarget(
        x: Float,
        y: Float,
        enemies: List<EnemyEntity>,
        maxRange: Float,
        visited: HashSet<Int>,
    ): EnemyEntity? {
        var best: EnemyEntity? = null
        var bestDistSq = maxRange * maxRange
        for (i in enemies.indices) {
            val e = enemies[i]
            if (!e.active || e.hp <= 0f || visited.contains(e.id)) continue
            if (e.isBoss && bossIgnoreDamage?.invoke(e) == true) continue
            val dx = e.x - x
            val dy = e.y - y
            val dSq = dx * dx + dy * dy
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                best = e
            }
        }
        return best
    }

    fun buildWeaponBadges(): List<WeaponBadgeSnapshot> {
        val list = ArrayList<WeaponBadgeSnapshot>(ownedWeapons.size)
        for (i in ownedWeapons.indices) {
            val slot = ownedWeapons[i]
            list.add(
                WeaponBadgeSnapshot(
                    id = slot.definition.id.name,
                    displayName = slot.displayName,
                    shortCode = when (slot.definition.id) {
                        WeaponId.GOK_KILICI -> "GK"
                        WeaponId.ATES_OKU -> "AO"
                        WeaponId.SIMSEK_MIZRAGI -> "ŞM"
                        WeaponId.RUH_ZINCIRI -> "RZ"
                        WeaponId.DEMIR_BALTA -> "DB"
                    },
                    level = slot.level,
                    maxLevel = slot.maxLevel,
                    isEvolved = slot.isEvolved,
                    accentHex = slot.accentHex,
                )
            )
        }
        return list
    }

    companion object {
        private const val TWO_PI = (PI * 2.0).toFloat()
        private val COLOR_TURQUOISE = Color(0xFF22D3EE)
        private val COLOR_GOLD = Color(0xFFF2C94C)
        private val COLOR_FIRE_ORANGE = Color(0xFFF97316)
        private val COLOR_FIRE_RED = Color(0xFFEF4444)
        private val COLOR_LIGHTNING_BLUE = Color(0xFF60A5FA)
        private val COLOR_LIGHTNING_WHITE = Color(0xFFE0F2FE)
        private val COLOR_SPECTRAL = Color(0xFFA855F7)
        private val COLOR_SPECTRAL_EVOLVED = Color(0xFFD8B4FE)
        private val COLOR_AXE_ORANGE = Color(0xFFD97706)
    }
}
