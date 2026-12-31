package com.samisalah.zawiya.core

/** How tall the top of the closed phone is. All in the same unit, whichever it is. */
object Arch {
    /** Where the sides of the arch behind the guide’s person start to lean in, in the picture’s own units. */
    const val SPRING = 84f
    /** The two points that shape its left side, from the spring up to the point. The right side mirrors it. */
    const val C1_Y = 20f; const val C2_X = 20f; const val C2_Y = 14f
    /** Whether a point of the picture, [Motion.W] by [Motion.H] with the top left at 0, is inside that arch. */
    fun inside(x: Float, y: Float): Boolean {
        if (x < 0 || x > Motion.W || y < 0 || y > Motion.H) return false
        if (y >= SPRING) return true
        val left = minOf(x, Motion.W - x)
        fun at(u: Float, a: Float, b: Float, c: Float, d: Float) = (1 - u).let { v -> v * v * v * a + 3 * v * v * u * b + 3 * v * u * u * c + u * u * u * d }
        // along the side, x only grows, so the height at this x is found by halving
        var low = 0f; var high = 1f
        repeat(20) { val mid = (low + high) / 2; if (at(mid, 0f, 0f, C2_X, Motion.W / 2) < left) low = mid else high = mid }
        return y >= at(low, SPRING, C1_Y, C2_Y, 0f)
    }

    /**
     * [room] is what's left of the screen once every word and button has its place, and below zero when nothing limits it.
     * The arch is [ideal] tall when there's room, gets smaller down to [least], and under that it goes and only a [bare] strip is left.
     */
    fun height(room: Int, ideal: Int, least: Int, bare: Int): Int = when {
        room < 0 || room >= maxOf(ideal, least) -> maxOf(ideal, least)
        room >= least -> room
        else -> bare
    }
}
