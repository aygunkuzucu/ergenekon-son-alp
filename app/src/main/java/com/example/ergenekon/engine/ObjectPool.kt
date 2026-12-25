package com.example.ergenekon.engine

/**
 * Simple zero-allocation reusable object pool for enemies, gems, particles, and floating numbers.
 */
class ObjectPool<T : Poolable>(
    private val capacity: Int,
    private val factory: () -> T,
) {
    private val items: MutableList<T> = MutableList(capacity) { factory() }
    private val activeList: MutableList<T> = ArrayList(capacity)

    val active: List<T> get() = activeList
    val activeCount: Int get() = activeList.size

    fun obtain(): T? {
        for (i in items.indices) {
            val candidate = items[i]
            if (!candidate.active) {
                candidate.active = true
                activeList.add(candidate)
                return candidate
            }
        }
        return null
    }

    fun releaseAtActiveIndex(activeIndex: Int) {
        val item = activeList.removeAt(activeIndex)
        item.active = false
        item.reset()
    }

    fun release(item: T) {
        if (!item.active) return
        item.active = false
        item.reset()
        activeList.remove(item)
    }

    fun releaseAll() {
        for (i in activeList.indices) {
            val item = activeList[i]
            item.active = false
            item.reset()
        }
        activeList.clear()
    }
}

interface Poolable {
    var active: Boolean
    fun reset()
}
