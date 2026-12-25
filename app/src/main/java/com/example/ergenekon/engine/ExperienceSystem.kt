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

    fun reset() {
        level = 1
        currentXp = 0
        xpToNextLevel = computeThreshold(1)
        pendingLevelUps = 0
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
        currentXp += amount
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
                rankLabel = "LV ${player.damageRank} -> ${player.damageRank + 1}",
                isCoreStat = true,
                accentHex = 0xFFF2C94C,
            ),
            UpgradeOption(
                id = "spd_${player.speedRank + 1}",
                type = UpgradeType.MOVE_SPEED,
                title = "WIND OF BOZKIR",
                subtitle = "Swift steppe stride outruns the encroaching horde.",
                statDelta = "+22 SPD",
                rankLabel = "LV ${player.speedRank} -> ${player.speedRank + 1}",
                isCoreStat = true,
                accentHex = 0xFF22D3EE,
            ),
            UpgradeOption(
                id = "aspd_${player.attackSpeedRank + 1}",
                type = UpgradeType.ATTACK_SPEED,
                title = "IRON FORGE RHYTHM",
                subtitle = "Strike faster with the glowing curved kilij.",
                statDelta = "+18% ASPD",
                rankLabel = "LV ${player.attackSpeedRank} -> ${player.attackSpeedRank + 1}",
                isCoreStat = true,
                accentHex = 0xFF67E8F9,
            ),
            UpgradeOption(
                id = "hp_${player.healthRank + 1}",
                type = UpgradeType.MAX_HEALTH,
                title = "WOLF'S VITALITY",
                subtitle = "Raises max health and restores 30 HP immediately.",
                statDelta = "+25 MAX HP",
                rankLabel = "LV ${player.healthRank} -> ${player.healthRank + 1}",
                isCoreStat = false,
                accentHex = 0xFFE11D48,
            ),
            UpgradeOption(
                id = "rng_${player.rangeRank + 1}",
                type = UpgradeType.SLASH_RANGE,
                title = "KILIJ REACH",
                subtitle = "Extends the turquoise arc and sweeping radius.",
                statDelta = "+18 RANGE",
                rankLabel = "LV ${player.rangeRank} -> ${player.rangeRank + 1}",
                isCoreStat = false,
                accentHex = 0xFFF2C94C,
            ),
            UpgradeOption(
                id = "mag_${player.magnetRank + 1}",
                type = UpgradeType.PICKUP_MAGNET,
                title = "RUNE LODESTONE",
                subtitle = "Draws fallen XP crystals from much farther away.",
                statDelta = "+32 PULL",
                rankLabel = "LV ${player.magnetRank} -> ${player.magnetRank + 1}",
                isCoreStat = false,
                accentHex = 0xFF22D3EE,
            ),
        )

        // Preserve deterministic Phase 1 behavior when called without WeaponManager
        if (weaponManager == null) {
            return if (level <= 2) {
                coreStats.take(3).shuffled(random)
            } else {
                val filtered = if (weapon.cooldown <= GameConfig.WEAPON_MIN_COOLDOWN + 0.01f) {
                    coreStats.filterNot { it.type == UpgradeType.ATTACK_SPEED }
                } else {
                    coreStats
                }
                filtered.shuffled(random).take(3)
            }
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
                        statDelta = "LV ${slot.level + 1}",
                        rankLabel = "LV ${slot.level} -> ${slot.level + 1}",
                        isCoreStat = false,
                        targetId = def.id.name,
                        accentHex = def.accentHex,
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
                        rankLabel = if (currentLvl == 0) "NEW • LV 1/${pDef.maxLevel}" else "LV $currentLvl -> ${currentLvl + 1}",
                        isCoreStat = false,
                        targetId = pDef.id.name,
                        accentHex = pDef.accentHex,
                        isNew = currentLvl == 0,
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
            if (pick.size == 3) return pick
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
        return result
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
