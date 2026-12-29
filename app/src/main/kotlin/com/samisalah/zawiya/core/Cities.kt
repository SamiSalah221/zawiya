package com.samisalah.zawiya.core

import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** A town or city someone can pick by its name. [ar] is empty when GeoNames has no Arabic name for it, and [size] only says which of two is bigger. */
data class City(val name: String, val ar: String, val cc: String, val region: String, val zone: String, val lat: Double, val lng: Double, val size: Int = 0) {
    /** One line, for keeping the one that was picked. */
    fun pack(): String = listOf(name, ar, cc, region, zone, lat, lng).joinToString("\t")

    /** What to call it, in Arabic letters for someone who reads or types in them. */
    fun called(arabic: Boolean): String = if (arabic && ar.isNotEmpty()) ar else name

    /** True when a clock set to [phone] shows another time than the clocks there do. */
    fun off(phone: ZoneId, now: Long): Boolean = try { val t = Instant.ofEpochMilli(now); ZoneId.of(zone).rules.getOffset(t) != phone.rules.getOffset(t) } catch (e: Exception) { false }

    companion object {
        fun of(s: String): City? = s.split('\t').takeIf { it.size == 7 }?.let { f -> City(f[0], f[1], f[2], f[3], f[4], f[5].toDoubleOrNull() ?: return null, f[6].toDoubleOrNull() ?: return null) }
        /** A country's name in the person's language. ISO's own name for PS is the State of Palestine, and phones shorten it in ways people there don't. */
        fun country(cc: String, l: Locale): String = if (cc == "PS") t("Palestine") else Locale("", cc).getDisplayCountry(l)
    }
}

/**
 * Every place of about 5,000 people and up, from assets/cities.txt, which tools/cities.py makes and explains. It's read when someone starts to
 * search and let go of after, and nothing leaves the phone.
 */
class Cities private constructor(private val raw: String, private val low: String, private val rows: IntArray, private val lows: IntArray, private val home: IntArray, private val homes: List<List<String>>) {
    val count: Int get() = rows.size

    private fun city(i: Int): City {
        val f = raw.substring(rows[i], raw.indexOf('\n', rows[i])).split('\t'); val h = homes[home[i]]
        var n = 0L; for (c in f[1].drop(1)) n = n * 64 + LETTERS.indexOf(c)
        return City(f[0], f.getOrElse(2) { "" }, h[0], h[1], h[2], n / 36001 / 100.0 - 90, n % 36001 / 100.0 - 180, LETTERS.indexOf(f[1][0]))
    }

    /** How big, without taking the whole line apart. */
    private fun size(i: Int): Int = LETTERS.indexOf(raw[raw.indexOf('\t', rows[i]) + 1])

    private fun row(at: Int): Int = lows.binarySearch(at).let { if (it >= 0) it else -it - 2 }

    /** Rows with a name that has [q] at the start of a word, and how well it fits: 12 is the whole name, 0 the start of one, and less for a later word or for a name it has somewhere else. */
    private fun hits(q: String): Map<Int, Int> {
        val out = HashMap<Int, Int>(); var at = low.indexOf(q)
        while (at >= 0) {
            // Arabic’s "al", joined on or written out in Latin letters, doesn't get in the way of a name
            val from = if (at >= 3 && low[at - 1] == 'ل' && low[at - 2] == 'ا' && low[at - 3] in EDGE) at - 2 else if (at >= 4 && low.startsWith("al ", at - 3) && low[at - 4] in EDGE) at - 3 else at
            val before = low[from - 1]; val end = low.getOrElse(at + q.length) { '\n' }
            if (before in EDGE) {
                val r = row(at); var bars = 0; for (i in lows[r] until from) if (low[i] == '|') bars++
                val fit = (if (before == ' ') -14 else if (end == '\n' || end == '|') 12 else 0) - if (bars > 1) 4 else 0
                // a later word of a name from another language is mostly chance
                if (fit > -15) { val had = out[r]; if (had == null || fit > had) out[r] = fit }
            }
            at = low.indexOf(q, at + 1)
        }
        return out
    }

    /** Bigger places first, with four steps of size for each doubling. A whole name counts like being eight times as big, and a later word against it like being eleven times smaller. */
    private fun top(all: Map<Int, Int>, max: Int): List<City> = all.entries.map { it.key to size(it.key) + it.value }.sortedWith(compareBy({ -it.second }, { it.first })).take(max).map { city(it.first) }

    private var spoken: Pair<Locale, List<List<String>>>? = null
    /** What each region and its country can be called, in English and in [l]. */
    private fun around(l: Locale): List<List<String>> = spoken?.takeIf { it.first == l }?.second ?: homes.map { it[0] }.distinct().associateWith { cc ->
        listOf(Locale("", cc).getDisplayCountry(l), Locale("", cc).getDisplayCountry(Locale.US), City.country(cc, l), when (cc) { "US" -> "USA"; "GB" -> "UK"; "AE" -> "UAE"; else -> "" }).map(::fold).filter { it.isNotEmpty() }.distinct()
    }.let { by -> homes.map { h -> by.getValue(h[0]) + fold(h[1]) } }.also { spoken = l to it }

    /**
     * The best matches for what's typed so far, the biggest places first. "London, Ontario" and "Springfield Illinois" narrow it to a region or a
     * country, and a region or a country alone gives its biggest places.
     */
    fun find(typed: String, l: Locale = Locale.US, max: Int = 25): List<City> {
        val q = fold(typed); if (q.length < 2) return emptyList()
        hits(q).let { if (it.isNotEmpty()) return top(it, max) }
        val near = around(l)
        fun fits(i: Int, w: String) = near[home[i]].any { it.startsWith(w) || " $w" in it }
        val words = q.split(' ')
        for (n in words.size - 1 downTo 1) {
            val rest = words.drop(n).joinToString(" "); val some = hits(words.take(n).joinToString(" ")).filterKeys { fits(it, rest) }
            if (some.isNotEmpty()) return top(some, max)
        }
        return if (q.length < 3) emptyList() else top((0 until count).filter { fits(it, q) }.associateWith { 0 }, max)
    }

    companion object {
        private const val EDGE = "\n| "
        private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

        fun read(raw: String): Cities {
            val low = StringBuilder(raw.length); val rows = ArrayList<Int>(70_000); val lows = ArrayList<Int>(70_000); val home = ArrayList<Int>(70_000); val homes = ArrayList<List<String>>(4_000)
            var i = 0
            while (i < raw.length) {
                val e = raw.indexOf('\n', i).let { if (it < 0) raw.length else it }
                if (e > i) when (raw[i]) {
                    '#' -> Unit
                    '=' -> homes += raw.substring(i + 1, e).split('\t')
                    else -> {
                        rows += i; home += homes.size - 1; lows += low.length; low.append('\n')
                        val a = raw.indexOf('\t', i); val b = raw.indexOf('\t', a + 1)
                        fold(raw, i, a, low)
                        if (b in 1 until e) { low.append('|'); fold(raw, b + 1, e, low) }
                    }
                }
                i = e + 1
            }
            low.append('\n')
            return Cities(if (raw.endsWith('\n')) raw else raw + "\n", low.toString(), rows.toIntArray(), lows.toIntArray(), home.toIntArray(), homes)
        }

        /** The letters different people write for one sound, or leave marks off of. Nothing here changes what's shown, only what counts as the same. */
        private val same: Map<Char, String> = mapOf('ı' to "i", 'ø' to "o", 'ł' to "l", 'đ' to "d", 'ð' to "d", 'þ' to "th", 'ß' to "ss", 'æ' to "ae", 'œ' to "oe", 'ə' to "a", 'ħ' to "h",
            'أ' to "ا", 'إ' to "ا", 'آ' to "ا", 'ٱ' to "ا", 'ة' to "ه", 'ہ' to "ه", 'ھ' to "ه", 'ۃ' to "ه", 'ە' to "ه", 'ۂ' to "ه", 'ى' to "ي", 'ی' to "ي", 'ے' to "ي", 'ئ' to "ي", 'ؤ' to "و", 'ک' to "ك", 'ڪ' to "ك", 'ـ' to "")
        /** What each letter past plain English ones turns into, worked out once. */
        private val made = arrayOfNulls<String>(0x2100)

        private fun plain(c: Char): String {
            if (c.code < made.size) made[c.code]?.let { return it }
            val x = same[c] ?: Normalizer.normalize(c.lowercase(), Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }.map { same[it] ?: if (it.isLetterOrDigit()) "$it" else "" }.joinToString("")
            if (c.code < made.size) made[c.code] = x
            return x
        }

        /** Adds one or more names, small and bare: no capitals, accents, vowel marks or apostrophes, and one space between words. A tab or a bar starts the next name. */
        private fun fold(s: CharSequence, from: Int, to: Int, out: StringBuilder) {
            val start = out.length; fun open() = out.length == start || out.last().let { it == ' ' || it == '|' }
            for (i in from until to) when (val c = s[i]) {
                in 'a'..'z', in '0'..'9' -> out.append(c)
                in 'A'..'Z' -> out.append(c + 32)
                ' ', '-', '_', '/', '.', ',', '(', ')', '،', '\u00a0', '\u200c' -> if (!open()) out.append(' ')
                '\t', '|' -> { if (out.length > start && out.last() == ' ') out.setLength(out.length - 1); out.append('|') }
                else -> if (c.code > 127) out.append(plain(c))
            }
            if (out.length > start && out.last() == ' ') out.setLength(out.length - 1)
        }
        fun fold(s: String): String = StringBuilder(s.length).also { fold(s, 0, s.length, it) }.toString()
    }
}
