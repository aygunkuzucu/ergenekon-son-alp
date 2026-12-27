package com.example.ergenekon.engine

import androidx.compose.ui.graphics.Color
import com.example.ergenekon.audio.SoundPlayer
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.weapons.TreasureChestEntity
import com.example.ergenekon.model.ChestRewardWeights
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.GearItemDef
import com.example.ergenekon.model.MapChestArchetype
import com.example.ergenekon.model.MapChestLootSnapshot
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Spawns random supply chests across the Ergenekon valley arena (independent of
 * elite evolution chests). Each chest grants a randomized combination of HP, XP,
 * and equippable Gear items with strict anti-repeat guarantees so consecutive
 * chests never yield the same exact reward signature.
 */
class MapChestSystem(
    private val random: Random = Random.Default,
) {
    val pool = ObjectPool(GameConfig.MAX_ACTIVE_MAP_CHESTS) { TreasureChestEntity() }

    private var nextChestId = 1
    private var spawnTimer = 0f
    private var lastArchetype: MapChestArchetype? = null
    private val seenSignatures = HashSet<String>()
    private val droppedItemIdsThisRun = HashSet<String>()

    fun reset(playerX: Float = 0f, playerY: Float = 0f) {
        pool.releaseAll()
        nextChestId = 1
        spawnTimer = 0f
        lastArchetype = null
        seenSignatures.clear()
        droppedItemIdsThisRun.clear()

        // Scatter initial random supply chests across the map right at run start
        repeat(GameConfig.MAP_CHEST_INITIAL_COUNT) {
            spawnRandomChest(playerX, playerY)
        }
    }

    fun releaseVisualsOnly() {
        pool.releaseAll()
        spawnTimer = 0f
    }

    fun spawnRandomChest(playerX: Float, playerY: Float): TreasureChestEntity? {
        if (pool.activeCount >= GameConfig.MAX_ACTIVE_MAP_CHESTS) return null
        val minCoordX = -GameConfig.ARENA_HALF_WIDTH + GameConfig.ARENA_WALL_MARGIN_X
        val maxCoordX = GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_MARGIN_X
        val minCoordY = -GameConfig.ARENA_HALF_HEIGHT + GameConfig.ARENA_WALL_MARGIN_Y
        val maxCoordY = GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_MARGIN_Y

        var chosenX = 0f
        var chosenY = 0f
        var found = false
        for (attempt in 0 until 24) {
            val cx = minCoordX + random.nextFloat() * (maxCoordX - minCoordX)
            val cy = minCoordY + random.nextFloat() * (maxCoordY - minCoordY)
            if (hypot(cx - playerX, cy - playerY) < GameConfig.MAP_CHEST_MIN_PLAYER_DIST) continue

            var tooClose = false
            val active = pool.active
            for (i in active.indices) {
                val other = active[i]
                if (hypot(cx - other.x, cy - other.y) < MIN_CHEST_SPACING) {
                    tooClose = true
                    break
                }
            }
            if (!tooClose) {
                chosenX = cx
                chosenY = cy
                found = true
                break
            }
        }
        if (!found) {
            // Fallback: pick any safe quadrant offset away from the player
            val signX = if (playerX >= 0f) -1f else 1f
            val signY = if (playerY >= 0f) -1f else 1f
            chosenX = (playerX + signX * (260f + random.nextFloat() * 240f)).coerceIn(minCoordX, maxCoordX)
            chosenY = (playerY + signY * (260f + random.nextFloat() * 240f)).coerceIn(minCoordY, maxCoordY)
        }

        val chest = pool.obtain() ?: return null
        chest.init(nextChestId++, chosenX, chosenY)
        return chest
    }

    fun update(
        dt: Float,
        elapsedSeconds: Float,
        waveReached: Int,
        player: PlayerEntity,
        experienceSystem: ExperienceSystem,
        ownedItemIds: Set<String>,
        particlePool: ObjectPool<Particle>,
        damageTextPool: ObjectPool<DamageText>,
        impactRingPool: ObjectPool<ImpactRing>,
        soundEngine: SoundPlayer,
        chestWeights: ChestRewardWeights = RegionCatalog.get(RegionId.KARA_ORMAN).chestWeights,
        goldMultiplier: Float = 1f,
        chestBonusMultiplier: Float = 1f,
        onLootOpened: (MapChestLootSnapshot) -> Unit,
    ) {
        if (!dt.isFinite() || dt <= 0f) return

        // Periodically replenish random chests on the map
        if (pool.activeCount < GameConfig.MAX_ACTIVE_MAP_CHESTS) {
            spawnTimer += dt
            if (spawnTimer >= GameConfig.MAP_CHEST_SPAWN_INTERVAL_SEC) {
                spawnTimer = 0f
                spawnRandomChest(player.x, player.y)
            }
        } else {
            spawnTimer = 0f
        }

        val active = pool.active
        val interactSq = (GameConfig.CHEST_INTERACT_RADIUS + player.radius).let { it * it }
        var i = active.lastIndex
        while (i >= 0) {
            val chest = active[i]
            if (!chest.active || chest.granted) {
                i--
                continue
            }
            chest.bobPhase += dt * 3.2f
            val dx = player.x - chest.x
            val dy = player.y - chest.y
            if (dx * dx + dy * dy <= interactSq) {
                val loot = claimChest(
                    chest = chest,
                    waveReached = waveReached,
                    player = player,
                    experienceSystem = experienceSystem,
                    ownedItemIds = ownedItemIds,
                    chestWeights = chestWeights,
                    goldMultiplier = goldMultiplier,
                    chestBonusMultiplier = chestBonusMultiplier,
                )
                if (loot != null) {
                    soundEngine.playChestOpen()
                    impactRingPool.obtain()?.init(
                        spawnX = player.x,
                        spawnY = player.y,
                        fromRadius = 14f,
                        toRadius = 96f,
                        width = 5.5f,
                        life = 0.34f,
                        tint = if (loot.item != null) COLOR_GOLD else COLOR_EMERALD,
                        crossFlash = loot.item != null,
                    )
                    EffectsHelper.burstParticles(
                        pool = particlePool,
                        x = player.x,
                        y = player.y,
                        count = 18,
                        speedMin = 70f,
                        speedMax = 240f,
                        colorA = COLOR_EMERALD,
                        colorB = COLOR_GOLD,
                        size = 5.5f,
                        random = random,
                    )
                    if (loot.healAmount > 0) {
                        damageTextPool.obtain()?.init(
                            spawnX = player.x - 12f,
                            spawnY = player.y - 26f,
                            valueText = "+${loot.healAmount} HP",
                            tint = COLOR_HEAL,
                            crit = false,
                            random = random,
                        )
                    }
                    if (loot.xpAmount > 0) {
                        damageTextPool.obtain()?.init(
                            spawnX = player.x + 12f,
                            spawnY = player.y - 42f,
                            valueText = "+${loot.xpAmount} XP",
                            tint = COLOR_TURQUOISE,
                            crit = false,
                            random = random,
                        )
                    }
                    if (loot.goldAmount > 0) {
                        damageTextPool.obtain()?.init(
                            spawnX = player.x,
                            spawnY = player.y - 54f,
                            valueText = "+${loot.goldAmount} G",
                            tint = COLOR_GOLD,
                            crit = false,
                            random = random,
                        )
                    }
                    onLootOpened(loot)
                }
            }
            i--
        }
    }

    /**
     * Claims a map supply chest strictly once and rolls a guaranteed unique loot combination.
     */
    fun claimChest(
        chest: TreasureChestEntity,
        waveReached: Int,
        player: PlayerEntity,
        experienceSystem: ExperienceSystem,
        ownedItemIds: Set<String>,
        chestWeights: ChestRewardWeights = RegionCatalog.get(RegionId.KARA_ORMAN).chestWeights,
        goldMultiplier: Float = 1f,
        chestBonusMultiplier: Float = 1f,
    ): MapChestLootSnapshot? {
        if (!chest.active || chest.granted) return null
        chest.granted = true
        pool.release(chest)

        val loot = rollUniqueLoot(
            chestId = chest.id,
            waveReached = waveReached,
            player = player,
            experienceSystem = experienceSystem,
            ownedItemIds = ownedItemIds,
            chestWeights = chestWeights,
            goldMultiplier = goldMultiplier,
            chestBonusMultiplier = chestBonusMultiplier,
        )

        if (loot.healAmount > 0) {
            player.hp = (player.hp + loot.healAmount).coerceAtMost(player.maxHp)
        }
        if (loot.xpAmount > 0) {
            experienceSystem.grantBonusXp(loot.xpAmount)
        }
        return loot
    }

    private fun rollUniqueLoot(
        chestId: Int,
        waveReached: Int,
        player: PlayerEntity,
        experienceSystem: ExperienceSystem,
        ownedItemIds: Set<String>,
        chestWeights: ChestRewardWeights,
        goldMultiplier: Float = 1f,
        chestBonusMultiplier: Float = 1f,
    ): MapChestLootSnapshot {
        val combinedOwned = HashSet<String>(ownedItemIds.size + droppedItemIdsThisRun.size).apply {
            addAll(ownedItemIds)
            addAll(droppedItemIdsThisRun)
        }
        val safeGoldMin = chestWeights.goldMin.coerceAtLeast(0)
        val safeGoldMax = chestWeights.goldMax.coerceAtLeast(safeGoldMin)

        var attempt = 0
        var chosenArchetype = MapChestArchetype.HP_XP
        var healAmount = 0
        var xpAmount = 0
        var goldAmount = 0
        var item: GearItemDef? = null
        var signature = ""

        while (attempt < 24) {
            chosenArchetype = pickWeightedArchetype(chestWeights)

            val baseHeal = (player.maxHp * (0.16f + random.nextFloat() * 0.24f)).roundToInt().coerceAtLeast(15)
            val baseXp = (experienceSystem.xpToNextLevel * (0.28f + random.nextFloat() * 0.42f)).roundToInt().coerceAtLeast(22)

            healAmount = when (chosenArchetype) {
                MapChestArchetype.HP_ONLY -> baseHeal + 12 + random.nextInt(16)
                MapChestArchetype.HP_XP, MapChestArchetype.HP_ITEM, MapChestArchetype.JACKPOT_ALL -> baseHeal + random.nextInt(10)
                else -> 0
            }
            xpAmount = when (chosenArchetype) {
                MapChestArchetype.XP_ONLY -> baseXp + 18 + random.nextInt(24)
                MapChestArchetype.HP_XP, MapChestArchetype.XP_ITEM, MapChestArchetype.JACKPOT_ALL -> baseXp + random.nextInt(14)
                else -> 0
            }
            goldAmount = if (safeGoldMax > safeGoldMin) {
                safeGoldMin + random.nextInt(safeGoldMax - safeGoldMin + 1)
            } else {
                safeGoldMin
            }
            item = when (chosenArchetype) {
                MapChestArchetype.ITEM_ONLY,
                MapChestArchetype.HP_ITEM,
                MapChestArchetype.XP_ITEM,
                MapChestArchetype.JACKPOT_ALL,
                -> {
                    val hasUnowned = GearCatalog.items.any { !combinedOwned.contains(it.id) }
                    if (hasUnowned) {
                        GearCatalog.rollDrop(waveReached, combinedOwned, random)
                    } else {
                        // All gear owned: avoid duplicate item grants and compensate with gold
                        goldAmount += (safeGoldMax - safeGoldMin).coerceAtLeast(5)
                        null
                    }
                }
                else -> null
            }
            val safeChestMult = if (chestBonusMultiplier.isFinite()) chestBonusMultiplier.coerceIn(1f, 1.45f) else 1f
            if (safeChestMult > 1f) {
                if (healAmount > 0) healAmount = (healAmount * safeChestMult).roundToInt().coerceAtLeast(healAmount)
                if (xpAmount > 0) xpAmount = (xpAmount * safeChestMult).roundToInt().coerceAtLeast(xpAmount)
            }
            val safeGoldMult = if (goldMultiplier.isFinite()) goldMultiplier.coerceIn(1f, 1.95f) else 1f
            if (goldAmount > 0 && safeGoldMult > 1f) {
                goldAmount = (goldAmount * safeGoldMult).roundToInt().coerceAtLeast(goldAmount)
            }

            signature = buildSignature(chosenArchetype, healAmount, xpAmount, goldAmount, item)
            if (!seenSignatures.contains(signature)) break
            attempt++
        }

        // Mathematical uniqueness guarantee if all random rolls ever collide
        if (seenSignatures.contains(signature)) {
            if (xpAmount > 0) xpAmount += (chestId % 17) + 1
            else if (healAmount > 0) healAmount += (chestId % 13) + 1
            else goldAmount += (chestId % 11) + 1
            signature = buildSignature(chosenArchetype, healAmount, xpAmount, goldAmount, item)
            var salt = 1
            while (seenSignatures.contains(signature)) {
                signature = "${buildSignature(chosenArchetype, healAmount, xpAmount, goldAmount, item)}#$salt"
                salt++
            }
        }

        lastArchetype = chosenArchetype
        seenSignatures.add(signature)
        val isNewItem = item != null && !ownedItemIds.contains(item.id)
        if (item != null) droppedItemIdsThisRun.add(item.id)

        return MapChestLootSnapshot(
            chestId = chestId,
            archetype = chosenArchetype,
            healAmount = healAmount,
            xpAmount = xpAmount,
            goldAmount = goldAmount,
            item = item,
            isNewItem = isNewItem,
            signature = signature,
        )
    }

    /**
     * Weighted archetype selection driven directly by RegionDefinition.chestWeights.
     * Safely handles zero/negative weights by falling back to balanced weights.
     */
    private fun pickWeightedArchetype(weights: ChestRewardWeights): MapChestArchetype {
        val rawHp = weights.hpWeight.coerceAtLeast(0)
        val rawXp = weights.xpWeight.coerceAtLeast(0)
        val rawItem = weights.itemWeight.coerceAtLeast(0)
        val total = rawHp + rawXp + rawItem

        val wHp: Int
        val wXp: Int
        val wItem: Int
        if (total <= 0) {
            wHp = 1
            wXp = 1
            wItem = 1
        } else {
            wHp = rawHp
            wXp = rawXp
            wItem = rawItem
        }

        val roll = random.nextInt(wHp + wXp + wItem)
        val pool = when {
            roll < wHp -> HP_ARCHETYPES
            roll < wHp + wXp -> XP_ARCHETYPES
            else -> ITEM_ARCHETYPES
        }
        val filtered = if (pool.size > 1) pool.filter { it != lastArchetype } else pool
        return filtered[random.nextInt(filtered.size)]
    }

    private fun buildSignature(
        archetype: MapChestArchetype,
        heal: Int,
        xp: Int,
        gold: Int,
        item: GearItemDef?,
    ): String = "${archetype.name}|hp=$heal|xp=$xp|g=$gold|item=${item?.id.orEmpty()}"

    companion object {
        private const val MIN_CHEST_SPACING = 240f
        private val HP_ARCHETYPES = listOf(MapChestArchetype.HP_ONLY, MapChestArchetype.HP_XP, MapChestArchetype.HP_ITEM)
        private val XP_ARCHETYPES = listOf(MapChestArchetype.XP_ONLY, MapChestArchetype.HP_XP, MapChestArchetype.XP_ITEM)
        private val ITEM_ARCHETYPES = listOf(
            MapChestArchetype.ITEM_ONLY,
            MapChestArchetype.HP_ITEM,
            MapChestArchetype.XP_ITEM,
            MapChestArchetype.JACKPOT_ALL,
        )
        private val COLOR_EMERALD = Color(0xFF34D399)
        private val COLOR_HEAL = Color(0xFF4ADE80)
        private val COLOR_TURQUOISE = Color(0xFF22D3EE)
        private val COLOR_GOLD = Color(0xFFF2C94C)
    }
}

private val GameConfig.ARENA_WALL_MARGIN_X: Float
    get() = ARENA_WALL_THICKNESS + MAP_CHEST_WALL_MARGIN
private val GameConfig.ARENA_WALL_MARGIN_Y: Float
    get() = ARENA_WALL_THICKNESS + MAP_CHEST_WALL_MARGIN
