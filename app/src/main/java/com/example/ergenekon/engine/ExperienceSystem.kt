package com.example.ergenekon.engine

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.weapons.PassiveItemId
import com.example.ergenekon.engine.weapons.WeaponCatalog
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.engine.weapons.WeaponManager
import com.example.ergenekon.model.GemTier
import com.example.ergenekon.model.UpgradeOption
import com.example.ergenekon.model.UpgradeType
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pooled collectible XP crystal entity.
 */
class XpGem : Poolable {
    override var active: Boolean = false
    override var poolSlot: Int = -1
    override var activeIndex: Int = -1

    var x: Float = 0f
    var y: Float = 0f
    var tier: GemTier = GemTier.TURQUOISE
    var xpValue: Int = GemTier.TURQUOISE.xpValue
    var bobPhase: Float = 0f
    var magnetized: Boolean = false
    var pullSpeed: Float = 0f

    fun init(spawnX: Float, spawnY: Float, value: Int, phaseSeed: Float) {
        x = if (spawnX.isFinite()) spawnX else 0f
        y = if (spawnY.isFinite()) spawnY else 0f
        xpValue = value.coerceAtLeast(1)
        tier = when {
            xpValue >= 45 -> GemTier.RADIANT
            xpValue >= 22 -> GemTier.GOLD
            else -> GemTier.TURQUOISE
        }
        bobPhase = if (phaseSeed.isFinite()) phaseSeed else 0f
        magnetized = false
        pullSpeed = 140f
    }

    override fun reset() {
        x = 0f
        y = 0f
        xpValue = GemTier.TURQUOISE.xpValue
        tier = GemTier.TURQUOISE
        magnetized = false
        pullSpeed = 0f
        bobPhase = 0f
    }
}

/**
 * Manages XP crystals, magnetic collection, level thresholds, and generating 3 upgrade choices.
 * Accepts an injectable Random for deterministic testing.
 */
class ExperienceSystem(
    private val random: Random = Random.Default,
) {
    var level: Int = 1
    var currentXp: Int = 0
    var xpToNextLevel: Int = GameConfig.XP_BASE_TO_LEVEL
    var pendingLevelUps: Int = 0
    var xpGainMultiplier: Float = 1f
    var permanentXpBonusPct: Float = 0f
    var totalXpEarned: Int = 0

    fun reset() {
        level = 1
        currentXp = 0
        xpToNextLevel = computeThreshold(1)
        pendingLevelUps = 0
        xpGainMultiplier = 1f
        totalXpEarned = 0
    }

    fun computeThreshold(lvl: Int): Int {
        val safeLvl = lvl.coerceAtLeast(1)
        val base = GameConfig.XP_BASE_TO_LEVEL + (safeLvl - 1) * GameConfig.XP_LEVEL_STEP
        val curved = base * GameConfig.XP_LEVEL_CURVE.pow((safeLvl - 1).coerceAtMost(12))
        return curved.roundToInt().coerceAtLeast(1)
    }

    fun spawnGem(
        gemPool: ObjectPool<XpGem>,
        x: Float,
        y: Float,
        xpValue: Int,
        seed: Float,
    ) {
        if (xpValue <= 0) return
        val gem = gemPool.obtain() ?: return
        gem.init(x, y, xpValue, seed)
    }

    fun updateGems(
        dt: Float,
        player: PlayerEntity,
        gemPool: ObjectPool<XpGem>,
        onGemCollected: (XpGem) -> Unit,
    ) {
        if (!dt.isFinite() || dt <= 0f) return
        val active = gemPool.active
        val pickupR = player.pickupRadius
        val collectDist = player.radius + 12f

        var i = active.lastIndex
        while (i >= 0) {
            val gem = active[i]
            if (!gem.active) {
                i--
                continue
            }
            gem.bobPhase += dt * 4.2f
            val dx = player.x - gem.x
            val dy = player.y - gem.y
            val dist = hypot(dx, dy)

            if (dist <= pickupR) {
                gem.magnetized = true
            }

            if (gem.magnetized && dist > 0.001f) {
                gem.pullSpeed = (gem.pullSpeed + 680f * dt).coerceAtMost(560f)
                // Clamp step length to dist so high-speed gems never overshoot past Alp
                val step = minOf(gem.pullSpeed * dt, dist)
                gem.x += (dx / dist) * step
                gem.y += (dy / dist) * step
            }

            val updatedDist = hypot(player.x - gem.x, player.y - gem.y)
            if (updatedDist <= collectDist) {
                val collectedXp = gem.xpValue
                onGemCollected(gem)
                gemPool.releaseAtActiveIndex(i)
                addXp(collectedXp)
            }
            i--
        }
    }

    fun grantBonusXp(amount: Int) {
        addXp(amount)
    }

    private fun addXp(amount: Int) {
        if (amount <= 0) return
        val safeTempMult = if (xpGainMultiplier.isFinite()) xpGainMultiplier.coerceIn(1f, 1.50f) else 1f
        val safePermPct = if (permanentXpBonusPct.isFinite()) permanentXpBonusPct.coerceIn(0f, 0.21f) else 0f
        val safeMult = (safeTempMult + safePermPct).coerceIn(1f, 1.75f)
        val scaledAmount = if (safeMult > 1f) (amount * safeMult).roundToInt().coerceAtLeast(amount) else amount
        totalXpEarned = (totalXpEarned.toLong() + scaledAmount).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        currentXp += scaledAmount
        while (currentXp >= xpToNextLevel) {
            currentXp -= xpToNextLevel
            level++
            pendingLevelUps++
            xpToNextLevel = computeThreshold(level)
        }
    }

    /**
     * Generates 3 random distinct upgrade choices integrating:
     * - Unowned base weapons (unlocks)
     * - Owned non-maxed weapon upgrades (levels 1..8)
     * - Non-maxed passive items (levels 1..5)
     * - Core Alp stat upgrades (damage, move speed, attack speed, health, reach, magnet)
     */
    fun rollUpgradeChoices(
        player: PlayerEntity,
        weapon: WeaponSystem,
        weaponManager: WeaponManager? = null,
    ): List<UpgradeOption> {
        val coreStats = listOf(
            UpgradeOption(
                id = "dmg_${player.damageRank + 1}",
                type = UpgradeType.ATTACK_DAMAGE,
                title = "BLADE OF TENGRI",
                subtitle = "Forged edge cuts deeper through shadow flesh.",
                statDelta = "+8 DMG",
                rankLabel = "LV ${player.damageRank} → ${player.damageRank + 1}",
                isCoreStat = true,
                accentHex = 0xFFF2C94C,
                isExistingUpgrade = true,
            ),
            UpgradeOption(
                id = "spd_${player.speedRank + 1}",
                type = UpgradeType.MOVE_SPEED,
                title = "WIND OF BOZKIR",
                subtitle = "Swift steppe stride outruns the encroaching horde.",
                statDelta = "+22 SPD",
                rankLabel = "LV ${player.speedRank} → ${player.speedRank + 1}",
                isCoreStat = true,
                accentHex = 0xFF22D3EE,
                isExistingUpgrade = true,
            ),
            UpgradeOption(
                id = "aspd_${player.attackSpeedRank + 1}",
                type = UpgradeType.ATTACK_SPEED,
                title = "IRON FORGE RHYTHM",
                subtitle = "Strike faster with the glowing curved kilij.",
                statDelta = "+18% ASPD",
                rankLabel = "LV ${player.attackSpeedRank} → ${player.attackSpeedRank + 1}",
                isCoreStat = true,
                accentHex = 0xFF67E8F9,
                isExistingUpgrade = true,
            ),
            UpgradeOption(
                id = "hp_${player.healthRank + 1}",
                type = UpgradeType.MAX_HEALTH,
                title = "WOLF'S VITALITY",
                subtitle = "Raises max health and restores 30 HP immediately.",
                statDelta = "+25 MAX HP",
                rankLabel = "LV ${player.healthRank} → ${player.healthRank + 1}",
                isCoreStat = false,
                accentHex = 0xFFE11D48,
                isExistingUpgrade = true,
            ),
            UpgradeOption(
                id = "rng_${player.rangeRank + 1}",
                type = UpgradeType.SLASH_RANGE,
                title = "KILIJ REACH",
                subtitle = "Extends the turquoise arc and sweeping radius.",
                statDelta = "+18 RANGE",
                rankLabel = "LV ${player.rangeRank} → ${player.rangeRank + 1}",
                isCoreStat = false,
                accentHex = 0xFFF2C94C,
                isExistingUpgrade = true,
            ),
            UpgradeOption(
                id = "mag_${player.magnetRank + 1}",
                type = UpgradeType.PICKUP_MAGNET,
                title = "RUNE LODESTONE",
                subtitle = "Draws fallen XP crystals from much farther away.",
                statDelta = "+32 PULL",
                rankLabel = "LV ${player.magnetRank} → ${player.magnetRank + 1}",
                isCoreStat = false,
                accentHex = 0xFF22D3EE,
                isExistingUpgrade = true,
            ),
        )

        // Preserve deterministic Phase 1 behavior when called without WeaponManager
        if (weaponManager == null) {
            val picked = if (level <= 2) {
                coreStats.take(3).shuffled(random)
            } else {
                val filtered = if (weapon.cooldown <= GameConfig.WEAPON_MIN_COOLDOWN + 0.01f) {
                    coreStats.filterNot { it.type == UpgradeType.ATTACK_SPEED }
                } else {
                    coreStats
                }
                filtered.shuffled(random).take(3)
            }
            return markRecommendedChoice(picked, player, null)
        }

        val weaponCandidates = ArrayList<UpgradeOption>()
        for (def in WeaponCatalog.weapons) {
            val slot = weaponManager.getWeaponSlot(def.id)
            if (slot == null) {
                weaponCandidates.add(
                    UpgradeOption(
                        id = "wpn_unlock_${def.id.name}",
                        type = UpgradeType.WEAPON_UNLOCK,
                        title = def.displayName,
                        subtitle = def.description,
                        statDelta = "NEW WEAPON",
                        rankLabel = "LV 1 / ${def.maxLevel}",
                        isCoreStat = false,
                        targetId = def.id.name,
                        accentHex = def.accentHex,
                        isNew = true,
                    )
                )
            } else if (slot.canUpgrade) {
                val nextStats = def.progression[slot.level] // level is 1-based, index = next level
                weaponCandidates.add(
                    UpgradeOption(
                        id = "wpn_up_${def.id.name}_${slot.level + 1}",
                        type = UpgradeType.WEAPON_UPGRADE,
                        title = def.displayName,
                        subtitle = nextStats.upgradeNote.ifBlank { def.description },
                        statDelta = "+1 LV",
                        rankLabel = "LV ${slot.level} → ${slot.level + 1}",
                        isCoreStat = false,
                        targetId = def.id.name,
                        accentHex = def.accentHex,
                        isExistingUpgrade = true,
                    )
                )
            }
        }

        val passiveCandidates = ArrayList<UpgradeOption>()
        for (pDef in WeaponCatalog.passives) {
            val currentLvl = weaponManager.passives.getLevel(pDef.id)
            if (currentLvl < pDef.maxLevel) {
                passiveCandidates.add(
                    UpgradeOption(
                        id = "pas_${pDef.id.name}_${currentLvl + 1}",
                        type = UpgradeType.PASSIVE_UPGRADE,
                        title = pDef.displayName,
                        subtitle = pDef.description,
                        statDelta = pDef.bonusLabelPerLevel,
                        rankLabel = if (currentLvl == 0) "LV 1/${pDef.maxLevel}" else "LV $currentLvl → ${currentLvl + 1}",
                        isCoreStat = false,
                        targetId = pDef.id.name,
                        accentHex = pDef.accentHex,
                        isNew = currentLvl == 0,
                        isExistingUpgrade = currentLvl > 0,
                    )
                )
            }
        }

        val filteredStats = if (weapon.cooldown <= GameConfig.WEAPON_MIN_COOLDOWN + 0.01f) {
            coreStats.filterNot { it.type == UpgradeType.ATTACK_SPEED }
        } else {
            coreStats
        }

        // First level-up: offer 1 legendary weapon unlock + 1 weapon/passive + 1 core stat for instant excitement
        if (level == 2) {
            val pick = ArrayList<UpgradeOption>(3)
            weaponCandidates.filter { it.type == UpgradeType.WEAPON_UNLOCK }.shuffled(random).firstOrNull()?.let { pick.add(it) }
            passiveCandidates.shuffled(random).firstOrNull()?.let { pick.add(it) }
            filteredStats.take(3).shuffled(random).firstOrNull()?.let { pick.add(it) }
            if (pick.size == 3) return markRecommendedChoice(pick, player, weaponManager)
        }

        val pool = ArrayList<UpgradeOption>(weaponCandidates.size + passiveCandidates.size + filteredStats.size)
        // Prioritize weapon diversity slightly so players build synergies naturally
        pool.addAll(weaponCandidates.shuffled(random))
        pool.addAll(passiveCandidates.shuffled(random))
        pool.addAll(filteredStats.shuffled(random))

        val result = ArrayList<UpgradeOption>(3)
        val seenKeys = HashSet<String>(4)
        for (option in pool.shuffled(random)) {
            val dedupeKey = option.targetId?.let { "${option.type}_$it" } ?: option.type.name
            if (seenKeys.add(dedupeKey)) {
                result.add(option)
                if (result.size == 3) break
            }
        }
        return markRecommendedChoice(result, player, weaponManager)
    }

    /**
     * Scores each offered choice and marks the single strongest option with
     * `isRecommended = true` (factoring low-HP survival, evolution synergies,
     * weapon count, and existing skill upgrades).
     */
    private fun markRecommendedChoice(
        options: List<UpgradeOption>,
        player: PlayerEntity,
        weaponManager: WeaponManager?,
    ): List<UpgradeOption> {
        if (options.isEmpty()) return options
        var bestIndex = 0
        var bestScore = Int.MIN_VALUE
        for (i in options.indices) {
            val score = scoreUpgradeOption(options[i], player, weaponManager)
            if (score > bestScore ||
                (score == bestScore && options[i].isExistingUpgrade && !options[bestIndex].isExistingUpgrade)
            ) {
                bestScore = score
                bestIndex = i
            }
        }
        return options.mapIndexed { idx, opt ->
            opt.copy(isRecommended = idx == bestIndex)
        }
    }

    private fun scoreUpgradeOption(
        option: UpgradeOption,
        player: PlayerEntity,
        weaponManager: WeaponManager?,
    ): Int {
        val hpRatio = if (player.maxHp > 0f) player.hp / player.maxHp else 1f
        return when (option.type) {
            UpgradeType.MAX_HEALTH -> if (hpRatio < 0.45f) 115 else 54
            UpgradeType.WEAPON_UPGRADE -> {
                val id = option.targetId?.let { runCatching { WeaponId.valueOf(it) }.getOrNull() }
                val slot = if (id != null) weaponManager?.getWeaponSlot(id) else null
                var score = 92
                if (slot != null) {
                    if (slot.level >= 5) score += 14
                    if (slot.level == slot.definition.maxLevel - 1) score += 22
                    val pairedPassiveLvl = weaponManager?.passives?.getLevel(slot.definition.evolution.requiredPassiveId) ?: 0
                    if (pairedPassiveLvl > 0) score += 14
                }
                score
            }
            UpgradeType.PASSIVE_UPGRADE -> {
                val id = option.targetId?.let { runCatching { PassiveItemId.valueOf(it) }.getOrNull() }
                val pDef = id?.let { WeaponCatalog.getPassive(it) }
                val currentLvl = if (id != null) weaponManager?.passives?.getLevel(id) ?: 0 else 0
                val pairedSlot = pDef?.let { weaponManager?.getWeaponSlot(it.pairedWeaponId) }
                var score = if (currentLvl > 0) 64 else 52
                if (pairedSlot != null) {
                    score += 22
                    if (pairedSlot.level >= 5) score += 14
                    if (pDef.maxLevel - currentLvl == 1) score += 18
                }
                score
            }
            UpgradeType.WEAPON_UNLOCK -> {
                val ownedCount = weaponManager?.ownedWeapons?.size ?: 0
                when {
                    ownedCount < 3 -> 88
                    ownedCount < 5 -> 74
                    else -> 64
                }
            }
            UpgradeType.ATTACK_DAMAGE -> 72
            UpgradeType.ATTACK_SPEED -> 70
            UpgradeType.SLASH_RANGE -> 58
            UpgradeType.MOVE_SPEED -> 56
            UpgradeType.PICKUP_MAGNET -> 48
        }
    }

    fun applyUpgrade(
        option: UpgradeOption,
        player: PlayerEntity,
        weapon: WeaponSystem,
        weaponManager: WeaponManager? = null,
    ) {
        when (option.type) {
            UpgradeType.ATTACK_DAMAGE -> {
                weapon.baseDamage += 8f
                player.damageRank++
            }
            UpgradeType.MOVE_SPEED -> {
                player.moveSpeed = (player.moveSpeed + 22f).coerceAtMost(380f)
                player.speedRank++
            }
            UpgradeType.ATTACK_SPEED -> {
                weapon.cooldown = (weapon.cooldown * 0.84f)
                    .coerceAtLeast(GameConfig.WEAPON_MIN_COOLDOWN)
                player.attackSpeedRank++
            }
            UpgradeType.MAX_HEALTH -> {
                player.maxHp += 25f
                player.hp = (player.hp + 30f).coerceAtMost(player.maxHp)
                player.healthRank++
            }
            UpgradeType.SLASH_RANGE -> {
                weapon.range = (weapon.range + 18f).coerceAtMost(210f)
                weapon.arcWidth = (weapon.arcWidth + 0.14f).coerceAtMost(2.85f)
                player.rangeRank++
            }
            UpgradeType.PICKUP_MAGNET -> {
                player.pickupRadius = (player.pickupRadius + 32f).coerceAtMost(240f)
                player.magnetRank++
            }
            UpgradeType.WEAPON_UNLOCK -> {
                val id = option.targetId?.let { runCatching { WeaponId.valueOf(it) }.getOrNull() }
                if (id != null && weaponManager != null) {
                    weaponManager.unlockWeapon(id)
                }
            }
            UpgradeType.WEAPON_UPGRADE -> {
                val id = option.targetId?.let { runCatching { WeaponId.valueOf(it) }.getOrNull() }
                if (id != null && weaponManager != null) {
                    weaponManager.upgradeWeapon(id)
                }
            }
            UpgradeType.PASSIVE_UPGRADE -> {
                val id = option.targetId?.let { runCatching { PassiveItemId.valueOf(it) }.getOrNull() }
                if (id != null && weaponManager != null) {
                    weaponManager.passives.upgrade(id)
                }
            }
        }
    }
}
