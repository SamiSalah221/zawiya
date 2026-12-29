package com.samisalah.zawiya.core

import java.time.LocalDate

/**
 * What he carries of the Quran, and how it comes around again. The map is 30 marks, one for each juz:
 * '.' not yet, '-' working on it, '#' memorized. The rotation is how hifz schools revise, a method and not a sunnah.
 */
object Juz {
    /** First page of each juz in the Madani mushaf. */
    val START = intArrayOf(1, 22, 42, 62, 82, 102, 121, 142, 162, 182, 201, 222, 242, 262, 282, 302, 322, 342, 362, 382, 402, 422, 442, 462, 482, 502, 522, 542, 562, 582)
    const val NONE = ".............................."
    fun end(juz: Int): Int = if (juz == 30) Khatmah.PAGES else START[juz] - 1
    fun of(page: Int): Int = START.indexOfLast { it <= page } + 1

    fun map(s: String): String = if (s.length == 30 && s.all { it in ".-#" }) s else NONE
    /** One tap: not yet, working on it, memorized, and around again. */
    fun turn(s: String, juz: Int): String = StringBuilder(map(s)).apply { setCharAt(juz - 1, when (this[juz - 1]) { '.' -> '-'; '-' -> '#'; else -> '.' }) }.toString()
    fun carried(s: String): Int = map(s).count { it == '#' }

    /** The pages that come around on [day], so everything memorized is revised at least once every [every] days. */
    fun today(s: String, every: Int, day: LocalDate): List<Int> {
        val all = map(s).indices.filter { map(s)[it] == '#' }.flatMap { (START[it]..end(it + 1)) }
        if (all.isEmpty() || every < 1) return emptyList()
        val per = (all.size + every - 1) / every; val turns = (all.size + per - 1) / per
        return all.drop(Math.floorMod(day.toEpochDay(), turns.toLong()).toInt() * per).take(per)
    }

    /** "Juz 30, pages 582 to 584". Pages that aren't next to each other are named apart. */
    fun label(p: List<Int>): String {
        val runs = ArrayList<IntRange>()
        for (x in p) if (runs.isNotEmpty() && runs.last().last == x - 1) runs[runs.lastIndex] = runs.last().first..x else runs += x..x
        return runs.joinToString(t(", then ")) { r -> val a = of(r.first); val b = of(r.last); (if (a == b) t("Juz {0}", a) else t("Juz {0} and {1}", a, b)) + if (r.first == r.last) t(", page {0}", r.first) else t(", pages {0} to {1}", r.first, r.last) }
    }
}
