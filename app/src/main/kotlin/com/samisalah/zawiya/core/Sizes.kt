package com.samisalah.zawiya.core

/** How large the Arabic is set, and the meaning under it. Four steps each, and the second is where everyone starts. The phone's own text size still counts on top. */
object Sizes {
    val STEPS = listOf("Small", "Medium", "Large", "Largest")
    const val START = 1
    private val ARABIC = listOf(.88f, 1f, 1.24f, 1.52f)
    private val MEANING = listOf(.94f, 1f, 1.17f, 1.38f)
    /** Arabic with every mark on it needs more room between lines the larger it gets. */
    private val SPACE = listOf(1.02f, 1.05f, 1.11f, 1.18f)

    fun arabic(size: Float, step: Int): Float = size * ARABIC[step.coerceIn(0, 3)]
    fun meaning(size: Float, step: Int): Float = size * MEANING[step.coerceIn(0, 3)]
    /** [pauses] is for ayat with the small marks for stopping, which stand high over their own line and would touch the one before. */
    fun space(step: Int, pauses: Boolean = false): Float = SPACE[step.coerceIn(0, 3)] + if (pauses) .14f else 0f
    fun pauses(s: CharSequence): Boolean = s.any { it in '\u06D6'..'\u06DB' }
}
