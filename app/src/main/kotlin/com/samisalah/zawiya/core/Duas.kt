package com.samisalah.zawiya.core

import java.time.LocalDate

/** Someone to make dua for. [until] is the last day they stay on the list. [up] is when they last came up, and [said] when a dua was last made for them. */
data class Dua(val id: String, val name: String, val about: String = "", val until: LocalDate? = null, val made: Long = 0, val up: Long = 0, val said: Long = 0)

/** The dua list: who comes up between the adhan and the iqamah, a few at a time, so that everyone does. */
object Duas {
    const val FEW = 3
    /** Minutes after the adhan, where there’s no iqamah to wait for. */
    const val ALONE = 20

    /**
     * From the adhan to the iqamah. On Friday it ends when the khutbah starts, since that’s for listening.
     * In whole seconds, because a time that was worked out has other milliseconds each time, and the start tells one stretch from another.
     */
    fun span(s: Slot): Span { val a = s.adhan / 1000 * 1000; return Span(a, maxOf(a, s.iqamahs.firstOrNull() ?: (a + ALONE * MIN))) }
    fun now(slots: List<Slot>, now: Long): Span? = slots.map(::span).firstOrNull { now >= it.s && now < it.e }

    fun on(all: List<Dua>, today: LocalDate): List<Dua> = all.filter { it.until == null || !it.until.isBefore(today) }.sortedWith(OLDEST)
    private val OLDEST = compareBy<Dua>({ it.made }, { it.id })
    /** The ones whose day has passed, latest first. */
    fun past(all: List<Dua>, today: LocalDate): List<Dua> = all.filter { it.until != null && it.until.isBefore(today) }.sortedWith(compareByDescending<Dua> { it.until }.thenBy { it.made })

    /**
     * Who comes up in the stretch that began at [from]. The same few stay until each is said, then the next few come. Whoever waited longest is first,
     * and that goes by when they were really on the screen, so a prayer he wasn’t looking at skips nobody. Keep what [turn] returns.
     */
    fun turn(all: List<Dua>, today: LocalDate, from: Long, now: Long, few: Int = FEW): List<Dua> {
        // a time from the future only comes from a clock that was wrong
        val on = on(all, today).map { if (it.up > now + MIN || it.said > now + MIN) it.copy(up = 0, said = 0) else it }; val last = on.maxOfOrNull { it.up }?.takeIf { it >= from }
        val these = if (last == null) emptyList() else on.filter { it.up == last }
        val wait = on.filter { it.up < from }.sortedBy { it.up }
        val up = if (these.any { it.said < from }) these + wait.take((few - these.size).coerceAtLeast(0)).map { it.copy(up = last!!) }
        else wait.take(few).map { it.copy(up = maxOf(now, (last ?: 0) + 1)) }.ifEmpty { these }
        // always in the same order, so nobody moves when the screen is drawn again
        return up.sortedWith(OLDEST)
    }

    /** Puts changed ones back in their places. */
    fun merge(all: List<Dua>, these: List<Dua>): List<Dua> { val by = these.associateBy { it.id }; return all.map { by[it.id] ?: it } }
}
