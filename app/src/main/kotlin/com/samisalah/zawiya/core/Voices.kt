package com.samisalah.zawiya.core

/**
 * The recitation that ships with the app, by Aaqib Azeez, CC0. Made by tools/voice.py, so change the script and not this file.
 * Cut at the silences by measure, so every piece still has to be heard by a person who knows the Quran.
 */
object Voices {
    /** Surahs cut verse by verse, with how many verses each has. Piece 0 is what is said before the first. */
    private val cut = mapOf(1 to 7, 105 to 5, 106 to 4, 107 to 7, 108 to 3, 109 to 6, 112 to 4, 113 to 5)
    private fun file(n: Int, part: Int? = null): String = "voice/" + n.toString().padStart(3, '0') + (if (part == null) "" else "_$part") + ".ogg"

    /** The sound of one verse, or null when [why] says so. */
    fun line(n: Int, ayah: Int): String? = cut[n]?.takeIf { ayah in 1..it }?.let { file(n, ayah) }

    /** A whole surah, its pieces in order. */
    fun whole(n: Int): List<String> = cut[n]?.let { verses -> (0..verses).map { file(n, it) } } ?: if (n in alone) listOf(file(n)) else emptyList()

    private val alone = setOf(103, 110, 114)

    /** Why single lines of [n] are silent, or null when they aren't. */
    fun why(n: Int): String? = if (n in cut) null else "This recording has no clear pause between every line, so only the whole surah can be played."
}
