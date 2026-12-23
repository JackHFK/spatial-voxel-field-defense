package com.voxelfield.defense.game

/** Visual handoff between the frozen and reset boards, after the map stops moving. */
internal class ReplayBlend(private val frame: FloatArray, private val reset: Field) {
    companion object {
        const val SECONDS = .45f

        fun progress(elapsed: Float): Float {
            val t = (elapsed / SECONDS).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
    }

    // The reset is sampled once. Keep immutable endpoints only for changed cells;
    // ordinary gameplay continues using Field.state without any blend work.
    private val cells = reset.changed
    private val from = FloatArray(cells.size * 4)
    private val to = FloatArray(cells.size * 4)
    var outgoing = 0
        private set
    var incoming = 0
        private set

    init {
        for (i in 0 until cells.size) {
            val id = cells[i]
            val cell = id * 4
            val column = (id - (id / Grid.W % Grid.H) * Grid.W) * 4
            val dest = i * 4
            val wasVisible = frame[cell + 3] > .02f
            val willBeVisible = reset.state[cell + 3] > .02f
            if (wasVisible && !willBeVisible) outgoing++
            if (!wasVisible && willBeVisible) incoming++
            // Blend disappearing / appearing voxels against the actual board
            // under them. Transparent cube faces would stack at this angle.
            val fromColor = if (wasVisible) cell else column
            val toColor = if (willBeVisible) cell else column
            for (c in 0..2) {
                from[dest + c] = frame[fromColor + c]
                to[dest + c] = reset.state[toColor + c]
            }
            from[dest + 3] = frame[cell + 3]
            to[dest + 3] = reset.state[cell + 3]
        }
    }

    fun sample(elapsed: Float): FloatArray {
        if (elapsed >= SECONDS) return reset.state
        val mix = progress(elapsed)
        for (i in 0 until cells.size) {
            val cell = cells[i] * 4
            val src = i * 4
            for (c in 0..3) {
                frame[cell + c] = from[src + c] + (to[src + c] - from[src + c]) * mix
            }
        }
        return frame
    }
}
