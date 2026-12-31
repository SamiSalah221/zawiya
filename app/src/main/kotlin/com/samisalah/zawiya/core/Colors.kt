package com.samisalah.zawiya.core

/** One look’s colors as plain numbers, so the rules can measure them without a phone. */
class Palette(val bg: Int, val panel: Int, val text: Int, val soft: Int, val line: Int, val edge: Int, val accent: Int, val onAccent: Int, val gold: Int, /** For what went wrong, or needs a look. */ val warn: Int)

/** The colors of the pages inside the app, how well they can be read, and when the dark ones are on. */
object Colors {
    val LIGHT = Palette(0xFFFFF1DF.toInt(), 0xFFFFF9EF.toInt(), 0xFF2A1430.toInt(), 0xFF5C4358.toInt(), 0xFFEAD3BC.toInt(), 0xFF9A7A6C.toInt(), 0xFF24616A.toInt(), 0xFFFFFFFF.toInt(), 0xFF8A2F1D.toInt(), 0xFFB03A20.toInt())
    val DARK = Palette(0xFF211A38.toInt(), 0xFF2F2549.toInt(), 0xFFFFF1DF.toInt(), 0xFFD6C8DC.toInt(), 0xFF43375E.toInt(), 0xFF9C8BB5.toInt(), 0xFFF6D491.toInt(), 0xFF2A1430.toInt(), 0xFFF6D491.toInt(), 0xFFF0705A.toInt())

    private fun part(c: Int): Double { val x = c / 255.0; return if (x <= .04045) x / 12.92 else Math.pow((x + .055) / 1.055, 2.4) }
    private fun light(c: Int) = .2126 * part(c shr 16 and 255) + .7152 * part(c shr 8 and 255) + .0722 * part(c and 255)

    /** [top] painted over the solid [under]. */
    fun over(top: Int, under: Int): Int {
        val a = top ushr 24
        fun mixed(shift: Int) = ((top shr shift and 255) * a + (under shr shift and 255) * (255 - a) + 127) / 255
        return (0xFF shl 24) or (mixed(16) shl 16) or (mixed(8) shl 8) or mixed(0)
    }

    /** From 1, the same color, to 21, black on white. Words need 4.5 and the edge of a button 3. A see through [words] is laid over [bg] first. */
    fun contrast(words: Int, bg: Int): Double {
        val a = light(over(words, bg)); val b = light(bg)
        return (maxOf(a, b) + .05) / (minOf(a, b) + .05)
    }

    /** Dark from Maghrib to sunrise. Without them, or when they make no sense, from 18:00 to 6:00 by the [hour]. */
    fun dark(now: Long, sunrise: Long?, maghrib: Long?, hour: Int): Boolean =
        if (sunrise != null && maghrib != null && maghrib > sunrise) now < sunrise || now >= maghrib else hour >= 18 || hour < 6

    /** [look] is "sun", "light" or "dark". */
    fun dark(look: String, sun: () -> Boolean): Boolean = when (look) { "light" -> false; "dark" -> true; else -> sun() }
}
