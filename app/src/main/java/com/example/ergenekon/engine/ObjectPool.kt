package com.example.ergenekon.engine

/**
 * High-performance O(1) reusable object pool backed by a pre-allocated storage array,
 * an IntArray free-slot stack, and swap-and-pop active list management.
 *
 * Zero heap allocations during obtain() and release().
 * Safe for reverse iteration (active.lastIndex downTo 0) when releasing items mid-loop.
 */
class ObjectPool<T : Poolable>(
    val capacity: Int,
    factory: () -> T,
) {
    init {
        require(capacity >= 0) { "ObjectPool capacity must be non-negative" }
    }

    private val items: ArrayList<T> = ArrayList(capacity)
    private val freeStack: IntArray = IntArray(capacity)
    private var freeTop: Int = capacity
    private val activeList: ArrayList<T> = ArrayList(capacity)

    val active: List<T> get() = activeList
    val activeCount: Int get() = activeList.size
    val availableCount: Int get() = freeTop

    init {
        for (i in 0 until capacity) {
            val item = factory()
            item.poolSlot = i
            item.activeIndex = -1
            item.active = false
            items.add(item)
            freeStack[i] = capacity - 1 - i // slot 0 popped first
        }
    }

    fun obtain(): T? {
        if (freeTop <= 0) return null
        val slot = freeStack[--freeTop]
        val candidate = items[slot]
        candidate.active = true
        candidate.activeIndex = activeList.size
        activeList.add(candidate)
        return candidate
    }

    fun releaseAtActiveIndex(activeIndex: Int) {
        if (activeIndex < 0 || activeIndex >= activeList.size) return
        val lastIndex = activeList.size - 1
        val removed = activeList[activeIndex]
        if (activeIndex != lastIndex) {
            val tail = activeList[lastIndex]
            activeList[activeIndex] = tail
            tail.activeIndex = activeIndex
        }
        activeList.removeAt(lastIndex)

        removed.active = false
        removed.activeIndex = -1
        removed.reset()
        if (freeTop < capacity) {
            freeStack[freeTop++] = removed.poolSlot
        }
    }

    fun release(item: T) {
        val idx = item.activeIndex
        if (!item.active || idx < 0 || idx >= activeList.size) return
        if (activeList[idx] !== item) return
        releaseAtActiveIndex(idx)
    }

    fun releaseAll() {
        for (i in activeList.indices) {
            val item = activeList[i]
            item.active = false
            item.activeIndex = -1
            item.reset()
            if (freeTop < capacity) {
                freeStack[freeTop++] = item.poolSlot
            }
        }
        activeList.clear()
    }
}

interface Poolable {
    var active: Boolean
    var poolSlot: Int
    var activeIndex: Int
    fun reset()
}
