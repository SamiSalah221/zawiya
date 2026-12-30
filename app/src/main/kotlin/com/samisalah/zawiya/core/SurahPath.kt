package com.samisalah.zawiya.core

/**
 * The path through the short surahs, a line at a time. A line that was learned comes back after 1 day, then 2, 4, 7, 14 and 30,
 * then every 60. "I had it" moves to the next wait and "Not quite" goes one back, never to the start. There is no streak and
 * nothing that can be lost: a line once learned stays learned. Days are dates as epoch days, so nothing here reads a clock.
 */
object SurahPath {
    val GAPS = listOf(1, 2, 4, 7, 14, 30, 60)
    /** Seconds in a day that go to what comes around. Past this the rest waits, and there's no new line. */
    const val REVIEWS = 6 * 60
    private const val LINE = 40
    private const val IN_A_WHOLE = 15
    private const val DONE = 30
    /** From this wait on, a surah with every line that far along comes around as one piece. 4 days. */
    private const val FIRM = 2
    /** Someone who says they already know a line starts here. */
    private const val KNEW = 2
    private const val AWAY = 7
    /** How many letters a verse can have and still be "very short". */
    private const val SHORT = 14

    /** [born] is the day it was learned here. For one they already knew it is that day with a minus, so it isn't counted as work. */
    data class Known(val rung: Int, val due: Long, val last: Long, val born: Long)

    fun read(s: String): Map<String, Known> = s.split(';').mapNotNull { x ->
        val p = x.substringAfter('=', "").split(',')
        if (p.size != 4) return@mapNotNull null
        val rung = p[0].toIntOrNull()?.coerceIn(0, GAPS.lastIndex) ?: return@mapNotNull null
        x.substringBefore('=') to Known(rung, p[1].toLongOrNull() ?: return@mapNotNull null, p[2].toLongOrNull() ?: return@mapNotNull null, p[3].toLongOrNull() ?: return@mapNotNull null)
    }.toMap()

    fun write(m: Map<String, Known>): String = m.entries.joinToString(";") { (id, k) -> "$id=${k.rung},${k.due},${k.last},${k.born}" }

    /**
     * The day it comes back. A line answered more than a day after [today] was answered by a clock that was wrong, so it comes back
     * now and isn't left waiting for that date. One day is allowed for a flight across the date line.
     */
    fun due(k: Known, today: Long): Long = if (k.last > today + 1) today else k.due
    fun isDue(k: Known, today: Long): Boolean = due(k, today) <= today

    private fun at(rung: Int, today: Long, born: Long) = Known(rung, today + GAPS[rung], today, born)

    /** A new line they had. [knew] is for "I know this one", which waits longer before it first comes back. */
    fun learned(m: Map<String, Known>, id: String, today: Long, knew: Boolean = false): Map<String, Known> =
        if (id in m) m else m + (id to at(if (knew) KNEW else 0, today, if (knew) -today else today))

    /** Every line of a surah they already know. Lines already on the path are left as they are. */
    fun knows(m: Map<String, Known>, s: Surah, today: Long): Map<String, Known> = s.verses.fold(m) { x, v -> learned(x, v.id, today, true) }

    /**
     * "I had it" or "Not quite" about [ids], one line or a whole surah. It only counts when one of them is due, so tapping twice,
     * or going over a line early, changes nothing.
     */
    fun answer(m: Map<String, Known>, ids: List<String>, had: Boolean, today: Long): Map<String, Known> {
        if (ids.none { id -> m[id]?.let { isDue(it, today) } == true }) return m
        return m + ids.mapNotNull { id -> m[id]?.let { k -> id to at((k.rung + if (had) 1 else -1).coerceIn(0, GAPS.lastIndex), today, k.born) } }
    }

    fun whole(m: Map<String, Known>, s: Surah): Boolean = s.verses.all { v -> m[v.id]?.let { it.rung >= FIRM } == true }

    /** One thing to say from memory: a line, or with [whole] a surah. [since] is the day it came due. */
    data class Review(val surah: Int, val ids: List<String>, val whole: Boolean, val since: Long, val rung: Int) {
        val seconds: Int get() = if (whole) maxOf(LINE, IN_A_WHOLE * ids.size) else LINE
    }

    /** Everything that's due, the longest waiting first. After a week away it opens with the one they know best. */
    fun queue(m: Map<String, Known>, today: Long): List<Review> {
        val all = Surahs.all.flatMap { s ->
            val known = s.verses.mapNotNull { v -> m[v.id]?.let { v.id to it } }
            val due = known.filter { isDue(it.second, today) }
            when {
                due.isEmpty() -> emptyList()
                whole(m, s) -> listOf(Review(s.n, known.map { it.first }, true, due.minOf { due(it.second, today) }, known.minOf { it.second.rung }))
                else -> due.map { (id, k) -> Review(s.n, listOf(id), false, due(k, today), k.rung) }
            }
        }.sortedBy { it.since }
        if (all.isEmpty() || m.values.maxOf { it.last } >= today - AWAY) return all
        val easy = all.maxBy { it.rung }
        return listOf(easy) + (all - easy)
    }

    /** The first line not learned yet, in the surah they chose if it has one left. */
    fun next(m: Map<String, Known>, chosen: Int = 0): Verse? =
        (listOfNotNull(Surahs.get(chosen)) + Surahs.all).firstNotNullOfOrNull { s -> s.verses.firstOrNull { it.id !in m } }

    /** A verse short enough to take two of in a day. */
    fun short(v: Verse): Boolean = v.ar.count { it in 'ء'..'ي' } <= SHORT

    /** [reviews] fit in today, [waiting] is how many more are due and can wait, and [fresh] is today's new line. */
    class Today(val reviews: List<Review>, val waiting: Int, val fresh: Verse?)

    fun today(m: Map<String, Known>, today: Long, chosen: Int = 0): Today {
        val all = queue(m, today)
        val done = m.values.count { it.last == today && it.born != today && it.born != -today }
        var used = done * DONE
        val fit = all.takeWhile { r -> (used == 0 || used + r.seconds <= REVIEWS).also { if (it) used += r.seconds } }
        val born = m.filterValues { it.born == today }.keys
        val next = next(m, chosen)
        val room = done * DONE + all.sumOf { it.seconds } <= REVIEWS
        val fresh = next?.takeIf { v -> room && (born.isEmpty() || born.size == 1 && short(v) && verse(born.first())?.let(::short) == true) }
        return Today(fit, all.size - fit.size, fresh)
    }

    fun verse(id: String): Verse? = Surahs.get(id.substringBefore(':').toIntOrNull() ?: 0)?.verses?.firstOrNull { it.id == id }
}
