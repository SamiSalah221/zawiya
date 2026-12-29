package com.samisalah.zawiya.core

/** Dhikr through the day: when the next one may come, and which one. */
object Moments {
    /** Hours between them. */
    val EVERY = listOf(1, 2, 3, 4)
    /** Minutes kept clear before a prayer and after it. */
    const val NEAR = 10
    /** Minutes a prayer takes once it starts. */
    const val PRAYING = 10

    /** The stretch around a prayer with nothing in it: the adhan, the wait, the prayer itself, and [NEAR] on both sides. [going] is the khutbah or iqamah he picked. */
    fun quiet(s: Slot, going: Long? = null): Span {
        val end = maxOf(s.adhan, going ?: s.iqamahs.lastOrNull() ?: s.adhan)
        return Span(minOf(s.adhan, s.iqamahs.firstOrNull() ?: s.adhan) - NEAR * MIN, end + ((if (s.jumuah) Khutbah.AFTER else PRAYING) + NEAR) * MIN)
    }

    /** From sunrise to when the day winds down. */
    fun day(d: DayShape): Span = Span(d.sunrise, d.bed - 30 * MIN)

    /** The first time one may come, now or later in [day]. Null when there’s no room left in it. [last] is when the last one came, and [busy] is prayers, classes and events. */
    fun next(now: Long, last: Long, every: Int, day: Span, busy: List<Span>): Long? {
        var x = maxOf(now, (if (last in day.s..now) last else day.s) + every.coerceAtLeast(1) * HOUR)
        // one thing can end inside another
        while (true) x = busy.firstOrNull { x >= it.s && x < it.e }?.e ?: break
        return x.takeIf { it < day.e }
    }

    /** They go around in order, so the same one never comes twice in a row. */
    fun pick(last: String, all: List<Dhikr> = HeartTexts.all): Dhikr = all[(all.indexOfFirst { it.id == last } + 1) % all.size]
}
