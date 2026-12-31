package com.samisalah.zawiya.core

/** One look’s colors as plain numbers, so the rules can measure them without a phone. */
class Palette(val bg: Int, val panel: Int, val text: Int, val soft: Int, val line: Int, val edge: Int, val accent: Int, val onAccent: Int, val gold: Int, /** For what went wrong, or needs a look. */ val warn: Int)

/**
 * The colors of the closed phone: a [wall] with one arch in its [trim] and [jamb], open on the [floor], where the words and buttons are.
 * [tile] is under a small tool and a card, [warm] fills the main button, and [onWall] is for words on the wall when there's no room for the arch.
 */
class Shut(val wall: Int, val trim: Int, val jamb: Int, val onWall: Int, val floor: Int, val tile: Int, val words: Int, val soft: Int, val line: Int, val edge: Int,
    val warm: Int, val onWarm: Int, val warn: Int)

/** One set of colors for a widget. [now] fills the prayer to look at, with [onNow] on it. */
class Tone(val bg: Int, val panel: Int, val text: Int, val soft: Int, /** For what has passed. */ val quiet: Int, val gold: Int, val star: Int, val now: Int, val onNow: Int)

/** The colors of the courtyard on the first screen. */
class Yard(val skyTop: Int, val skyLow: Int, val words: Int, val soft: Int, val dome: Int, val domeShade: Int, val wall: Int, val trim: Int,
    val shade: Int, val floor: Int, val edge: Int, val jamb: Int, val past: Int, val path: Int, val orb: Int, val glow: Int,
    val dayDoor: Int, val phoneDoor: Int, val hill: Int, val letters: Int)

/** The colors of the pages inside the app, how well they can be read, and when the dark ones are on. */
object Colors {
    val LIGHT = Palette(0xFFFFF1DF.toInt(), 0xFFFFF9EF.toInt(), 0xFF2A1430.toInt(), 0xFF5C4358.toInt(), 0xFFEAD3BC.toInt(), 0xFF9A7A6C.toInt(), 0xFF24616A.toInt(), 0xFFFFFFFF.toInt(), 0xFF8A2F1D.toInt(), 0xFFB03A20.toInt())
    val DARK = Palette(0xFF211A38.toInt(), 0xFF2F2549.toInt(), 0xFFFFF1DF.toInt(), 0xFFD6C8DC.toInt(), 0xFF43375E.toInt(), 0xFF9C8BB5.toInt(), 0xFFF6D491.toInt(), 0xFF2A1430.toInt(), 0xFFF6D491.toInt(), 0xFFF0705A.toInt())

    val SHUT_DAY = Shut(0xFFE9B69C.toInt(), 0xFFF9E0CB.toInt(), 0xFF94574C.toInt(), 0xFF2A1430.toInt(), 0xFF24616A.toInt(), 0xFF1C4F57.toInt(), 0xFFFFFFFF.toInt(), 0xFFCBE4E6.toInt(), 0xFF4A7F87.toInt(), 0xFF8FBFC4.toInt(), 0xFFFBE3B4.toInt(), 0xFF2A1430.toInt(), 0xFFFFD0C4.toInt())
    val SHUT_NIGHT = Shut(0xFF4E3F60.toInt(), 0xFF74617F.toInt(), 0xFF2E1D36.toInt(), 0xFFFFFFFF.toInt(), 0xFF143B43.toInt(), 0xFF0F2F36.toInt(), 0xFFFFFFFF.toInt(), 0xFFCBE4E6.toInt(), 0xFF2E5A62.toInt(), 0xFF6FA3A8.toInt(), 0xFFFBE3B4.toInt(), 0xFF2A1430.toInt(), 0xFFFFD0C4.toInt())

    // what stands in the courtyard, the same day and night
    const val TRUNK = 0xFF6B4630.toInt()
    const val LEAF = 0xFF5E8F5A.toInt()
    const val LEAF_DARK = 0xFF4B7A4B.toInt()
    const val HANDSET = 0xFF22315F.toInt()
    const val HANDSET_DAY = 0xFF8CC4E3.toInt()
    const val HANDSET_NIGHT = 0xFF46508A.toInt()
    const val HANDSET_STAND = 0xFFB8664F.toInt()
    const val MOON_SHADE = 0xFF8D86AE.toInt()
    const val SUN_HALO = 0x73FFFFFF
    val YARD_DAY = Yard(0xFFCDE6EE.toInt(), 0xFFFBEFDF.toInt(), 0xFF2A1430.toInt(), 0xFF4A3350.toInt(), 0xFFDDBFB2.toInt(), 0xFFD2AFA1.toInt(), 0xFFE9B69C.toInt(), 0xFFF9E0CB.toInt(), 0xFFD2957B.toInt(), 0xFF24616A.toInt(), 0xFF1C4F57.toInt(), 0xFF94574C.toInt(), 0xFFB5583F.toInt(), 0xFFFFFFFF.toInt(), 0xFFF3BC55.toInt(), 0xFFFFE2A6.toInt(), 0xFFD6EAF0.toInt(), 0xFFF3C985.toInt(), 0xFFA3C08A.toInt(), 0xFF7A2A1C.toInt())
    val YARD_NIGHT = Yard(0xFF0E1535.toInt(), 0xFF3C356B.toInt(), 0xFFFFFFFF.toInt(), 0xFFD3D4F0.toInt(), 0xFF2B2F5B.toInt(), 0xFF23274F.toInt(), 0xFF4E3F60.toInt(), 0xFF74617F.toInt(), 0xFF3F3250.toInt(), 0xFF143B43.toInt(), 0xFF0F2F36.toInt(), 0xFF2E1D36.toInt(), 0xFFFFD98A.toInt(), 0xFF5D5F94.toInt(), 0xFFFFF3CE.toInt(), 0xFFF6D491.toInt(), 0xFF343E74.toInt(), 0xFFD9A55A.toInt(), 0xFF2F5148.toInt(), 0xFF4A2C10.toInt())

    /** The card in front and the box under it, the same by day and by night, and the words on the floor around them. */
    const val CARD = 0xFFFFF1DF.toInt(); const val CARD_WORDS = 0xFF2A1430.toInt(); const val CARD_SOFT = 0xFF5A2F3C.toInt()
    const val CARD_ROSE = 0xFF8A2F1D.toInt(); const val FIND_BOX = 0xFFF9E0CB.toInt(); const val ON_FLOOR = 0xFFFFFFFF.toInt()

    // the widgets: the cream page by day, the dark one by night, and see through over the wallpaper
    val WIDGET_LIGHT = Tone(LIGHT.bg, LIGHT.panel, LIGHT.text, LIGHT.soft, 0xFF75606F.toInt(), LIGHT.gold, LIGHT.gold, 0xFFF3C985.toInt(), LIGHT.text)
    val WIDGET_DARK = Tone(DARK.bg, DARK.panel, DARK.text, DARK.soft, 0xFFAD9FBA.toInt(), DARK.gold, DARK.gold, DARK.accent, DARK.onAccent)
    /** Dark enough that the words still read over a white wallpaper. */
    val WIDGET_CLEAR = Tone(0xCC211A38.toInt(), 0x1F9C8BB5, DARK.text, 0xFFEBE0EE.toInt(), 0xFFD6C8DC.toInt(), DARK.gold, DARK.gold, DARK.accent, DARK.onAccent)

    // the person in the guide’s pictures. The ground behind them is the tile color of the closed phone
    /** Hair stays dark against the face and the rug under the feet, so both get a light edge to stand out from the ground. */
    fun figureEdge(r: Role): Int? = if (r == Role.HAIR || r == Role.MAT) 0xFFD9A77F.toInt() else null
    fun figure(r: Role): Int = when (r) {
        Role.SKIN -> 0xFFD9A77F; Role.SKIN2 -> 0xFFC48F68; Role.CLOTH -> 0xFFE8EDFF; Role.CLOTH2 -> 0xFFA9B6E2; Role.COVER -> 0xFFFFD98A; Role.SCARF -> 0xFF6FC2B4; Role.HAIR -> 0xFF4A3428
        // the rug is dark, so feet and hands stand out on it, and it gets the same edge as hair
        Role.WATER -> 0xFF6CC6F5; Role.WET -> 0xFFB4E5FF; Role.MARK -> 0xFFFFD98A; Role.MAT -> 0xFF3B2440; Role.STONE -> 0xFF8E9BE0
    }.toInt()

    /** The second line on a tile behind a door. The tiles are the floor’s color. */
    const val TILE_SOFT = 0xFFD7EEF0.toInt()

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
