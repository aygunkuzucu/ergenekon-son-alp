package com.example.ergenekon

import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.ObjectPool
import com.example.ergenekon.model.EnemyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectPoolTest {

    @Test
    fun poolReusesSlotsEnforcesCapacityAndHandlesSwapPop() {
        val pool = ObjectPool(3) { EnemyEntity() }
        val a = pool.obtain()!!
        val b = pool.obtain()!!
        val c = pool.obtain()!!
        a.init(1, EnemyType.KARABURA, 10f, 10f, 1f)
        b.init(2, EnemyType.ALKARISI, 20f, 20f, 1f)
        c.init(3, EnemyType.GULYABANI, 30f, 30f, 1f)

        assertEquals(3, pool.activeCount)
        assertEquals(0, pool.availableCount)
        assertNull(pool.obtain())

        // Release middle item; swap-and-pop moves tail (c) into index 1
        pool.releaseAtActiveIndex(1)
        assertEquals(2, pool.activeCount)
        assertEquals(1, pool.availableCount)
        assertEquals(0, b.id)

        // Double release must be a safe no-op
        pool.release(b)
        assertEquals(2, pool.activeCount)
        assertEquals(1, pool.availableCount)

        // Re-obtaining reuses b's slot with clean state
        val reused = pool.obtain()!!
        assertTrue(reused === b)
        assertEquals(3, pool.activeCount)

        // releaseAll resets every active item
        pool.releaseAll()
        assertEquals(0, pool.activeCount)
        assertEquals(3, pool.availableCount)
        assertEquals(0, a.id)
        assertEquals(0, c.id)
    }
}
