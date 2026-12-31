package com.samisalah.zawiya.core

private fun c(hex: Int) = 0xFF000000.toInt() or hex

/**
 * One of the five parts of the day and everything it colors. [skyTop] to [skyLow] is its sky with [onSky] for words on it, [land] the ground
 * under the sky, [dome] the masjid on it and [orb] the sun or the moon, which stands at [orbX] and [orbY] of the way across and down.
 * [band] fills its part of My day, with [onBand] and [softBand] on it. [page] is the whole page while this part is on, and [inside] the
 * colors of the words, cards and buttons there. [pen] writes the prayer's name on the sky.
 */
class Hour(val id: String, val skyTop: Int, val skyLow: Int, val onSky: Int, val land: Int, val dome: Int, val orb: Int, val orbX: Float, val orbY: Float,
    val band: Int, val onBand: Int, val softBand: Int, val page: Int, val edge: Int, val trim: Int, val pen: Int) {
    val inside: Palette = Hours.page(page, edge, trim)
    /** Lies between the sky and the words on it, see through, so they read as low as the ground: the top of the sky for white words, its light for dark ones. */
    val veil: Int = if (onSky == 0xFFFFFFFF.toInt()) (0xF2 shl 24) or (skyTop and 0xFFFFFF) else (0x99 shl 24) or (skyLow and 0xFFFFFF)
}

/** The colors of the day: one set for each prayer, and one for each place that keeps its own. */
object Hours {
    const val GOLD = 0xFFFFD98A.toInt(); const val INK = 0xFF2A1430.toInt()
    /** The cards on every page: their paper, the words on it, and the quiet line under a name. */
    const val CARD = 0xFFFFF1DF.toInt(); const val CARD_WORDS = 0xFF2A1430.toInt(); const val CARD_SOFT = 0xFF5A2F3C.toInt()
    /** Scrolling on the Phone page. */
    const val SCROLLED = 0xFFD1261E.toInt()

    /** The weeks a class covers all of a prayer’s time, beside [GOLD] for its time. */
    const val COVERED = 0xFFFF8F6B.toInt()

    /** White words on a strong color, with gold for what is pressed. */
    fun page(bg: Int, panel: Int, edge: Int) = Palette(bg, panel, c(0xFFFFFF), mix(bg, c(0xFFFFFF), .84f), mix(bg, c(0xFFFFFF), .22f), edge, GOLD, INK, GOLD, c(0xFFD3DE))

    private fun mix(a: Int, b: Int, part: Float): Int {
        fun at(s: Int) = Math.round((a shr s and 255) * (1 - part) + (b shr s and 255) * part)
        return (0xFF shl 24) or (at(16) shl 16) or (at(8) shl 8) or at(0)
    }

    val FAJR = Hour("fajr", c(0x33477F), c(0xE8B3A8), c(0xFFFFFF), c(0x7D8CC4), c(0x7674A8), c(0xFFD98A), .58f, .66f, c(0x3B5190), c(0xFFFFFF), c(0xDCE6FF), c(0x2C3F7D), c(0x22326A), c(0xCBD5F5), c(0x161D45))
    val DHUHR = Hour("dhuhr", c(0x6DB9E3), c(0xE4F4FB), c(0x0B2A3F), c(0xF1D7A8), c(0xA5CBDD), c(0xFFC94D), .58f, .24f, c(0x7DBDE0), c(0x0B2A3F), c(0x143B55), c(0x1B6394), c(0x154F78), c(0xFFF1D2), c(0x7A5A2E))
    val ASR = Hour("asr", c(0xF3B94E), c(0xFDEBC6), c(0x3A2407), c(0xE2A24C), c(0xD5A355), c(0xFFF6DF), .62f, .40f, c(0xF2BC55), c(0x3A2407), c(0x4F3410), c(0x7C4B12), c(0x643A0B), c(0xFFE6B0), c(0x5E3709))
    val MAGHRIB = Hour("maghrib", c(0xC9472F), c(0xFFC27A), c(0xFFFFFF), c(0xC7604A), c(0x9F403B), c(0xFFE3A3), .62f, .62f, c(0xE57B52), c(0x2E0F14), c(0x3F1518), c(0x6E2540), c(0x571A31), c(0xFFC7A0), c(0x2E0A16))
    val ISHA = Hour("isha", c(0x0C1130), c(0x363C7C), c(0xFFFFFF), c(0x444C8C), c(0x1D2350), c(0xFFF3CE), .58f, .30f, c(0x252C63), c(0xFFFFFF), c(0xC9D1EE), c(0x1B2150), c(0x12163A), c(0x7A84C6), c(0xFFFFFF))
    val all = listOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)

    fun of(id: String): Hour = all.first { it.id == (if (id == "jumuah") "dhuhr" else id) }

    /** Six bands under the sky, five parts of the day. The morning belongs to Fajr. */
    fun of(b: Band): Hour = when (b) { Band.FAJR, Band.MORNING -> FAJR; Band.DHUHR -> DHUHR; Band.ASR -> ASR; Band.MAGHRIB -> MAGHRIB; Band.ISHA -> ISHA }

    /** The bands that make up one part, in order. */
    fun bands(h: Hour): List<Band> = Band.entries.filter { of(it) === h }

    /** Which part [now] is in. Each starts at its adhan, and the hours before Fajr still belong to Isha. With no times to go by, the clock on the wall decides. */
    fun at(now: Long, adhans: List<Long>?, hour: Int): Hour {
        if (adhans == null || adhans.size < 5 || adhans.zipWithNext().any { (a, b) -> b <= a })
            return when (hour) { in 5..11 -> FAJR; in 12..14 -> DHUHR; in 15..16 -> ASR; in 17..18 -> MAGHRIB; else -> ISHA }
        val i = adhans.indexOfLast { it <= now }
        return if (i < 0) ISHA else all[i]
    }

    // ---- the places that keep one color all day ----
    val PHONE = page(c(0x171C46), c(0x12163A), c(0x7A84C6))
    val LIBRARY = page(c(0x3B2413), c(0x2B1A0F), c(0xC79A6B))
    val TREE = page(c(0x2F6B45), c(0x1D4A2F), c(0xA9D38D))
    val FOUNTAIN = page(c(0x17505F), c(0x0F3B47), c(0x7FC7DB))
    val QURAN = page(c(0x1B5A41), c(0x113D2C), c(0x8CC9AC))
    val BACK = page(c(0x7A2F55), c(0x54203B), c(0xE0A3C0))

    /** Which place a room belongs to, by the name it opens with. Null follows the prayer. */
    fun place(room: String?): Palette? = when (room?.substringBefore(' ')?.substringBefore('/')) {
        "usage", "habits" -> PHONE
        "shelves", "library", "khutbah", "recited" -> LIBRARY
        "tree", "adhkar", "dhikr", "duas", "hearts" -> TREE
        "fountain", "guide" -> FOUNTAIN
        "quran", "revise", "learn" -> QURAN
        "back", "nights" -> BACK
        else -> null
    }
}
