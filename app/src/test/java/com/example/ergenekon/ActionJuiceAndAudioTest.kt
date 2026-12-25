package com.example.ergenekon

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.EquippedGear
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ActionJuiceAndAudioTest {

    private class ForcedCritRandom : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextFloat(): Float = 0.01f // Always < 0.14 crit chance
        override fun nextInt(until: Int): Int = 0
    }

    @Test
    fun comboBuildsTriggersMilestoneSfxAndDecaysCleanly() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, ForcedCritRandom())
        engine.setEquippedGear(EquippedGear(weaponId = null, armorId = null, talismanId = null))
        engine.startNewRun()
        assertTrue("Music context should switch to battle", sound.inBattleMusic)

        // Spawn 5 weak enemies right in front of Alp so one sabre sweep kills all 5
        for (i in 1..5) {
            val e = engine.enemyPool.obtain()
            assertNotNull(e)
            e!!.init(
                nextId = i,
                enemyType = EnemyType.KARABURA,
                spawnX = engine.player.x + 28f + i * 2f,
                spawnY = engine.player.y,
                difficultyScale = 1f,
                elite = false,
            )
            e.maxHp = 5f
            e.hp = 5f
            e.speed = 0f
            e.contactDamage = 0f
        }

        repeat(40) { engine.step(0.025f) }
        assertTrue("Combo should reach >= 5", engine.comboCount >= 5)
        assertTrue("Max combo should record peak", engine.maxCombo >= 5)
        assertEquals(1, engine.comboTier)
        assertTrue("Combo milestone SFX should play at tier 1", sound.comboMilestones >= 1)
        assertEquals(1, sound.lastComboTier)
        assertTrue("Impact rings should have spawned on kills/milestone", engine.impactRingPool.activeCount > 0)

        // Advance past combo decay duration without kills (pick any pending level-up so gameplay resumes)
        if (engine.phase == com.example.ergenekon.model.GamePhase.LEVEL_UP && engine.pendingChoices.isNotEmpty()) {
            engine.selectUpgrade(engine.pendingChoices.first())
        }
        engine.enemyPool.releaseAll()
        engine.gemPool.releaseAll()
        engine.experienceSystem.reset()
        repeat(150) {
            engine.enemyPool.releaseAll()
            engine.step(0.03f)
        }
        assertEquals("Combo should decay back to 0", 0, engine.comboCount)
        assertTrue("Max combo should remain preserved", engine.maxCombo >= 5)
        assertEquals("Impact rings should expire cleanly back to pool", 0, engine.impactRingPool.activeCount)
    }

    @Test
    fun critHitTriggersCritSfxHitstopAndImpactFlash() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound, ForcedCritRandom())
        engine.setEquippedGear(EquippedGear(weaponId = null, armorId = null, talismanId = null))
        engine.startNewRun()

        // High-HP enemy survives crit hit so crit SFX, hitstop & flash fire directly
        val tank = engine.enemyPool.obtain()
        assertNotNull(tank)
        tank!!.init(
            nextId = 1,
            enemyType = EnemyType.GULYABANI,
            spawnX = engine.player.x + 30f,
            spawnY = engine.player.y,
            difficultyScale = 1f,
            elite = false,
        )
        tank.maxHp = 5000f
        tank.hp = 5000f
        tank.speed = 0f
        tank.contactDamage = 0f

        var sawCritOrFlash = false
        var sawHitstop = false
        var sawImpactRing = false
        repeat(45) {
            engine.step(0.02f)
            if (sound.critHits > 0 || engine.impactFlashAlpha > 0f) sawCritOrFlash = true
            if (engine.hitstopTimer > 0f) sawHitstop = true
            if (engine.impactRingPool.activeCount > 0) sawImpactRing = true
        }

        assertTrue("Expected crit SFX and impact flash", sawCritOrFlash)
        assertTrue("Expected brief hitstop on crit", sawHitstop)
        assertTrue("Expected expanding impact ring on hit", sawImpactRing)
    }

    @Test
    fun musicContextSwitchesBackToMenuOnReturnToMenu() {
        val sound = RecordingSoundPlayer()
        val engine = GameEngine(sound)
        engine.startNewRun()
        assertTrue(sound.inBattleMusic)

        engine.returnToMenu()
        assertFalse(sound.inBattleMusic)
    }

    @Test
    fun saveRepositoryPersistsMusicEnabledIndependentlyFromSound() {
        val context: Context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SaveRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val repo = SaveRepository(context)
        assertTrue(repo.loadRecord().soundEnabled)
        assertTrue(repo.loadRecord().musicEnabled)

        repo.setMusicEnabled(false)
        val reloaded1 = SaveRepository(context).loadRecord()
        assertTrue("SFX must stay ON when Music is turned OFF", reloaded1.soundEnabled)
        assertFalse("Music must persist as OFF", reloaded1.musicEnabled)

        repo.setSoundEnabled(false)
        repo.setMusicEnabled(true)
        val reloaded2 = SaveRepository(context).loadRecord()
        assertFalse("SFX must persist as OFF", reloaded2.soundEnabled)
        assertTrue("Music must persist as ON", reloaded2.musicEnabled)
    }
}
