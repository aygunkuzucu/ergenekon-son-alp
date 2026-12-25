package com.example.ergenekon

import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.CombatSystem
import com.example.ergenekon.engine.DamageText
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.ExperienceSystem
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.engine.Particle
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.SlashEffect
import com.example.ergenekon.engine.XpGem
import com.example.ergenekon.model.EnemyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CombatSystemTest {

    private class NoCritRandom : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextFloat(): Float = 0.99f // Always above 0.14 crit threshold
    }

    private class AlwaysCritRandom : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextFloat(): Float = 0.01f // Always below 0.14 crit threshold
    }

    private fun testCallbacks(
        hits: () -> Unit = {},
        kills: () -> Unit = {},
        hurts: () -> Unit = {},
    ) = CombatSystem.CombatCallbacks(
        onEnemyHit = hits,
        onEnemyKilled = kills,
        onPlayerHurt = hurts,
        onScreenShake = {},
    )

    @Test
    fun calculatesNormalAndCriticalDamageDeterministically() {
        val player = PlayerEntity()
        val enemyA = EnemyEntity()
        val enemyPool = ObjectPool(10) { enemyA }
        val gemPool = ObjectPool(10) { XpGem() }
        val particlePool = ObjectPool(40) { Particle() }
        val textPool = ObjectPool(10) { DamageText() }
        val xpSys = ExperienceSystem(Random(1))

        val e1 = enemyPool.obtain()!!
        e1.init(1, EnemyType.GULYABANI, 50f, 0f, 1f)
        val initialHp = e1.hp
        val slash = SlashEffect().apply {
            active = true
            init(0f, 0f, 0f, 120f, 2.0f, 20f, 0.3f, 1)
        }

        CombatSystem(NoCritRandom()).resolve(
            player, listOf(slash), enemyPool, gemPool, particlePool, textPool, xpSys, testCallbacks(),
        )
        assertEquals(initialHp - 20f, e1.hp, 0.001f)

        // Fresh slash with guaranteed crit (1.5x damage = 30)
        val critSlash = SlashEffect().apply {
            active = true
            init(0f, 0f, 0f, 120f, 2.0f, 20f, 0.3f, -1)
        }
        CombatSystem(AlwaysCritRandom()).resolve(
            player, listOf(critSlash), enemyPool, gemPool, particlePool, textPool, xpSys, testCallbacks(),
        )
        assertEquals(initialHp - 50f, e1.hp, 0.001f)
    }

    @Test
    fun singleSlashCannotHitSameEnemyTwiceAcrossMultipleFrames() {
        val player = PlayerEntity()
        val enemyPool = ObjectPool(10) { EnemyEntity() }
        val gemPool = ObjectPool(10) { XpGem() }
        val particlePool = ObjectPool(40) { Particle() }
        val textPool = ObjectPool(10) { DamageText() }
        val xpSys = ExperienceSystem(Random(1))

        val enemy = enemyPool.obtain()!!
        enemy.init(7, EnemyType.GULYABANI, 40f, 0f, 1f)
        val slash = SlashEffect().apply {
            active = true
            init(0f, 0f, 0f, 120f, 2.0f, 25f, 0.3f, 1)
        }

        var hitEvents = 0
        val combat = CombatSystem(NoCritRandom())
        val cb = testCallbacks(hits = { hitEvents++ })

        repeat(5) {
            combat.resolve(player, listOf(slash), enemyPool, gemPool, particlePool, textPool, xpSys, cb)
        }

        assertEquals(1, hitEvents)
        assertEquals(enemy.maxHp - 25f, enemy.hp, 0.001f)
    }

    @Test
    fun lethalHitReleasesEnemyAndDropsExactlyOneXpCrystal() {
        val player = PlayerEntity()
        val enemyPool = ObjectPool(10) { EnemyEntity() }
        val gemPool = ObjectPool(10) { XpGem() }
        val particlePool = ObjectPool(40) { Particle() }
        val textPool = ObjectPool(10) { DamageText() }
        val xpSys = ExperienceSystem(Random(1))

        val enemy = enemyPool.obtain()!!
        enemy.init(42, EnemyType.KARABURA, 40f, 0f, 1f)

        val slashA = SlashEffect().apply {
            active = true
            init(0f, 0f, 0f, 120f, 2.0f, 100f, 0.3f, 1)
        }
        val slashB = SlashEffect().apply {
            active = true
            init(0f, 0f, 0f, 120f, 2.0f, 100f, 0.3f, -1)
        }

        var killEvents = 0
        val kills = CombatSystem(NoCritRandom()).resolve(
            player, listOf(slashA, slashB), enemyPool, gemPool, particlePool, textPool, xpSys,
            testCallbacks(kills = { killEvents++ }),
        )

        assertEquals(1, kills)
        assertEquals(1, killEvents)
        assertEquals(0, enemyPool.activeCount)
        assertEquals(1, gemPool.activeCount)
        assertEquals(enemy.xpValue, gemPool.active.first().xpValue)
    }

    @Test
    fun playerContactDamageRespectsCooldownAndNeverGoesNegative() {
        val player = PlayerEntity()
        val enemyPool = ObjectPool(10) { EnemyEntity() }
        val gemPool = ObjectPool(10) { XpGem() }
        val particlePool = ObjectPool(40) { Particle() }
        val textPool = ObjectPool(10) { DamageText() }
        val xpSys = ExperienceSystem(Random(1))

        enemyPool.obtain()!!.init(1, EnemyType.KARABURA, 0f, 0f, 1f)
        enemyPool.obtain()!!.init(2, EnemyType.KARABURA, 2f, 2f, 1f)

        var hurtEvents = 0
        val combat = CombatSystem(NoCritRandom())
        val cb = testCallbacks(hurts = { hurtEvents++ })

        // Multiple overlapping enemies in same frame must deal only one hit
        combat.resolve(player, emptyList(), enemyPool, gemPool, particlePool, textPool, xpSys, cb)
        assertEquals(1, hurtEvents)
        assertTrue(player.invulnTimer > 0f)
        val hpAfterFirstHit = player.hp

        // Calling again during cooldown must not hurt player
        combat.resolve(player, emptyList(), enemyPool, gemPool, particlePool, textPool, xpSys, cb)
        assertEquals(1, hurtEvents)
        assertEquals(hpAfterFirstHit, player.hp, 0.001f)

        // Negative or NaN direct damage must be ignored
        assertFalse(player.takeDamage(-50f))
        assertFalse(player.takeDamage(Float.NaN))
        assertEquals(hpAfterFirstHit, player.hp, 0.001f)

        // Lethal hit after cooldown clamps strictly to 0
        player.invulnTimer = 0f
        assertTrue(player.takeDamage(9999f))
        assertEquals(0f, player.hp, 0.001f)
    }
}
