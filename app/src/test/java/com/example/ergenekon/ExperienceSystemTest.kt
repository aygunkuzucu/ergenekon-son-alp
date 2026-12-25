package com.example.ergenekon

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.ExperienceSystem
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.WeaponSystem
import com.example.ergenekon.engine.XpGem
import com.example.ergenekon.model.UpgradeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ExperienceSystemTest {

    @Test
    fun magneticCollectionDoesNotOvershootAndAwardsXp() {
        val xpSys = ExperienceSystem(Random(1))
        val player = PlayerEntity()
        val gemPool = ObjectPool(10) { XpGem() }
        xpSys.spawnGem(gemPool, x = 50f, y = 0f, xpValue = 20, seed = 0f)

        var collected = 0
        repeat(20) {
            xpSys.updateGems(0.05f, player, gemPool) { collected++ }
        }

        assertEquals(1, collected)
        assertEquals(0, gemPool.activeCount)
        assertEquals(20, xpSys.currentXp)
    }

    @Test
    fun largeXpGainQueuesMultipleLevelUpsAccurately() {
        val xpSys = ExperienceSystem(Random(1))
        val player = PlayerEntity()
        val gemPool = ObjectPool(10) { XpGem() }

        val level1Need = xpSys.computeThreshold(1)
        val level2Need = xpSys.computeThreshold(2)
        xpSys.spawnGem(gemPool, x = 0f, y = 0f, xpValue = level1Need + level2Need + 10, seed = 0f)

        xpSys.updateGems(0.016f, player, gemPool) {}

        assertEquals(3, xpSys.level)
        assertEquals(2, xpSys.pendingLevelUps)
        assertEquals(10, xpSys.currentXp)
    }

    @Test
    fun rollUpgradeChoicesReturnsThreeDistinctOptionsAndAppliesStats() {
        val xpSys = ExperienceSystem(Random(77))
        val player = PlayerEntity()
        val weapon = WeaponSystem()

        val initialDmg = weapon.baseDamage
        val initialSpd = player.moveSpeed
        val initialCd = weapon.cooldown

        val choices = xpSys.rollUpgradeChoices(player, weapon)
        assertEquals(3, choices.size)
        assertEquals(3, choices.map { it.type }.toSet().size)

        xpSys.applyUpgrade(choices.first { it.type == UpgradeType.ATTACK_DAMAGE }, player, weapon)
        xpSys.applyUpgrade(choices.first { it.type == UpgradeType.MOVE_SPEED }, player, weapon)
        xpSys.applyUpgrade(choices.first { it.type == UpgradeType.ATTACK_SPEED }, player, weapon)

        assertTrue(weapon.baseDamage > initialDmg)
        assertTrue(player.moveSpeed > initialSpd)
        assertTrue(weapon.cooldown < initialCd)
        assertTrue(weapon.cooldown >= GameConfig.WEAPON_MIN_COOLDOWN)
    }
}
