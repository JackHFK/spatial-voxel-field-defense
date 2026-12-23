package com.voxelfield.defense.game

/** Reused primitive storage for cells and free slots; avoids per-frame Integer boxing. */
class IntBag(capacity: Int = 256) {
    private var values = IntArray(capacity.coerceAtLeast(1))
    var size = 0
        private set
    operator fun get(index: Int) = values[index]
    fun add(value: Int) {
        if (size == values.size) values = values.copyOf(values.size * 2)
        values[size++] = value
    }
    fun pop(): Int {
        check(size > 0)
        return values[--size]
    }
    fun clear() { size = 0 }
}
