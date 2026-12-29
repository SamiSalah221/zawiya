package com.samisalah.zawiya.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** What stayed with him from one khutbah. [back] is what he said when it came back midweek: nothing yet, "did" or "not". Neither is counted anywhere. */
data class Kept(val friday: LocalDate, val text: String, val back: String = "")

/** One line after Jumu’ah, and the same line again midweek. */
object Khutbah {
    /** Minutes from when a khutbah starts until the prayer after it is over. */
    const val AFTER = 45
    /** Minutes after Maghrib before a reminder, for whoever turned it on. */
    const val LATER = 30

    /** The Friday this day belongs to. On a Friday, that day. */
    fun friday(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY))

    /** When it’s fine to ask about this khutbah. Null for any other prayer, and for someone who prayed at home, so it never reads as a reproach. */
    fun from(s: Slot, r: Rec?): Long? {
        if (s.prayer != Prayer.DHUHR || s.date.dayOfWeek != DayOfWeek.FRIDAY) return null
        // logged by hand means it’s over. Logged by arriving can happen while the khutbah is still going
        if (r != null && r.how == "mosque") return if (r.arrivedAt == null) r.doneAt else maxOf(r.arrivedAt, r.iqamah ?: s.iqamahs.firstOrNull() ?: s.adhan) + AFTER * MIN
        if (r != null && (r.how in setOf("home", "late", "missed") || r.plan == Plan.HOME || r.plan == Plan.LATER)) return null
        return if (s.jumuah) s.iqamahs.last() + AFTER * MIN else null
    }

    /** Whether to ask now. [day] is the day he’s in, so it runs through Friday night. Once it’s answered or skipped, not again that week. */
    fun asks(day: LocalDate, now: Long, s: Slot, r: Rec?, all: List<Kept>, skipped: String): Boolean =
        s.date == day && from(s, r).let { it != null && now >= it } && all.none { it.friday == day } && skipped != day.toString()

    /** Friday’s line, from Maghrib on Tuesday through Wednesday night, until he answers. [slots] are the prayers of [day]. */
    fun back(day: LocalDate, now: Long, slots: List<Slot>, all: List<Kept>): Kept? {
        val time = when (day.dayOfWeek) { DayOfWeek.TUESDAY -> now >= maghrib(slots); DayOfWeek.WEDNESDAY -> true; else -> false }
        return if (time) all.firstOrNull { it.friday == friday(day) && it.back.isEmpty() && it.text.isNotBlank() } else null
    }

    /** When the reminder may come: Tuesday, a while after Maghrib, until the day winds down at [end]. */
    fun tells(day: LocalDate, slots: List<Slot>, end: Long): Span? = if (day.dayOfWeek == DayOfWeek.TUESDAY) (maghrib(slots) + LATER * MIN).let { if (it < end) Span(it, end) else null } else null

    private fun maghrib(slots: List<Slot>) = slots.first { it.prayer == Prayer.MAGHRIB }.adhan

    /** Writes a line, or changes it. An empty one takes it off. A line changed after it came back stays answered. */
    fun put(all: List<Kept>, friday: LocalDate, text: String): List<Kept> {
        val was = all.firstOrNull { it.friday == friday }; val rest = all.filter { it.friday != friday }
        return (if (text.isBlank()) rest else rest + Kept(friday, text.trim(), was?.back ?: "")).sortedByDescending { it.friday }
    }
}
