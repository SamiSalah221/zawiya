package com.samisalah.zawiya.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * A short note to a professor or a manager about a prayer that falls inside a class or a shift. It asks, says how long, and says thank you.
 * It starts in English whatever the app speaks, since that's what most professors read. Zawiya never sends it.
 */
object Letter {
    data class Draft(val subject: String, val body: String)

    /** Every sentence once, in English or in the person's language. */
    private class Pen(val english: Boolean) {
        fun t(s: String, vararg a: Any?): String = if (!english) com.samisalah.zawiya.core.t(s, *a) else Regex("\\{(\\d)}").replace(s) { m -> a.getOrNull(m.groupValues[1].toInt())?.toString() ?: m.value }
        private val day = DateTimeFormatter.ofPattern("MMMM d", Locale.US); private val h24 = Words.h24 ?: Words.lang.h24
        fun date(d: LocalDate): String = if (english) d.format(day) else Say.short(d)
        fun clock(x: LocalTime): String = if (!english) Say.clock(x) else if (h24) String.format(Locale.US, "%d:%02d", x.hour, x.minute) else String.format(Locale.US, "%d:%02d", (x.hour + 11) % 12 + 1, x.minute) + if (x.hour < 12) " AM" else " PM"
        fun range(a: LocalTime, b: LocalTime) = if (english) t("{0} to {1}", if ((a.hour < 12) == (b.hour < 12) && a < b) clock(a).substringBefore(' ') else clock(a), clock(b)) else Semester.range(a, b)
        fun count(n: Int, w: String) = if (english) (if (n == 1) "1 $w" else "$n ${w}s") else Reports.plural(n, w)
        fun both(l: List<String>) = if (l.size < 2) l.firstOrNull() ?: "" else t("{0} and {1}", l.dropLast(1).joinToString(", "), l.last())
        fun week(l: List<DayOfWeek>): String = when { l.size == 7 -> t("every day"); l.size == 5 && l.all { it.value < 6 } -> t("every weekday"); else -> both(l.map { if (english) it.getDisplayName(TextStyle.FULL, Locale.US) else Say.weekday(it) }) }
    }

    /** What someone who doesn't pray would know it as. */
    private fun plain(p: Prayer): String = when (p) { Prayer.FAJR -> "the dawn prayer (Fajr)"; Prayer.DHUHR -> "the midday prayer (Dhuhr)"; Prayer.ASR -> "the afternoon prayer (Asr)"; Prayer.MAGHRIB -> "the sunset prayer (Maghrib)"; Prayer.ISHA -> "the night prayer (Isha)" }

    /** [boss] is for a job. Null when nothing about this class needs asking. */
    fun write(j: Semester.Judged, boss: Boolean, english: Boolean = true): Draft? {
        val asks = j.findings.filter { it.ask }; if (asks.isEmpty()) return null
        val c = j.course; val p = Pen(english); val x = ArrayList<String>()
        val whenIt = if (c.once) p.date(c.first) else p.week(c.days); val hours = p.range(c.start, c.end)
        x += if (boss) p.t("Hi [name],") else p.t("Dear Professor [last name],")
        x += when {
            boss -> p.t("This is [your name]. I wanted to ask about something small on my shifts: {0}, {1}, {2}.", c.title, whenIt, hours)
            c.once -> p.t("My name is [your name], and I’m in your class. This is about {0}, on {1}, {2}.", c.title, whenIt, hours)
            else -> p.t("My name is [your name], and I’m in {0}, {1}, {2}.", c.title, whenIt, hours)
        }
        val five = asks.filter { !it.jumuah }.groupBy { it.prayer }.mapValues { (_, l) -> l.flatMap { it.dates }.distinct().sorted() }; val friday = asks.firstOrNull { it.jumuah }
        if (five.isNotEmpty()) {
            // prayers that fall on the same days are said together
            val same = five.entries.groupBy({ it.value }, { it.key })
            x += (listOf(p.t("I’m Muslim, and I pray five times a day, each prayer within its own time.")) + same.map { (d, l) -> falls(p, p.both(l.map { p.t(plain(it)) }), d, boss, c.once, same.size == 1) }).joinToString(" ")
            val safe = asks.filter { !it.jumuah }.singleOrNull()?.safe
            x += (if (five.values.flatten().distinct().size == 1) p.t("Would it be alright if I stepped out quietly for about {0} minutes that day?", Semester.STEP) else p.t("Would it be alright if I stepped out quietly for about {0} minutes on those days?", Semester.STEP)) +
                if (safe != null) " " + p.t("Any time from {0} works, so it can wait for a good moment.", p.range(safe.first, safe.second)) else ""
        }
        if (friday != null) x += friday(p, friday, five.isEmpty(), boss)
        x += if (boss) p.t("I’ll make sure everything is covered before I step away.") else p.t("I’ll keep up with anything I miss.")
        x += p.t("Thank you for your time,") + "\n" + p.t("[your name]")
        return Draft(if (boss) p.t("A small request about my shifts") else p.t("A small request about {0}", c.title), x.joinToString("\n\n"))
    }

    /** [list] writes out each day, for anyone who'd put them on their own calendar. */
    private fun falls(p: Pen, name: String, d: List<LocalDate>, boss: Boolean, once: Boolean, list: Boolean): String {
        val a = p.date(d.first()); val b = p.date(d.last()); val n = p.count(d.size, "day")
        if (d.size == 1) return if (once) p.t("On {0}, the time for {1} falls during it.", a, name) else if (boss) p.t("On {0}, the time for {1} falls during my shift.", a, name) else p.t("On {0}, the time for {1} falls during class.", a, name)
        val s = if (boss) p.t("From {0} to {1}, on {2}, the time for {3} falls during my shift.", a, b, n, name) else p.t("From {0} to {1}, on {2}, the time for {3} falls during class.", a, b, n, name)
        return if (list && d.size <= 12) s + " " + p.t("The days are {0}.", p.both(d.map(p::date))) else s
    }

    private fun friday(p: Pen, f: Semester.Finding, first: Boolean, boss: Boolean): String {
        fun at(x: Long) = java.time.Instant.ofEpochMilli(x).atZone(f.course.zone).toLocalTime()
        val c = f.checks[0]; val k = p.clock(at(c.khutbah)); val n = f.checks.maxOf { it.mins }
        val s = ArrayList<String>()
        s += if (first) p.t("I’m Muslim, and on Fridays there’s a weekly prayer at the mosque, at {0}.", k) else p.t("On Fridays there’s also the weekly prayer at the mosque, at {0}.", k)
        s += when (f.way) {
            Semester.Way.LEAVE -> p.t("To be there on time I’d need to leave at {0}, about {1} minutes early.", p.clock(at(c.leave)), n)
            Semester.Way.BACK -> if (boss) p.t("I’d be back at about {0}, around {1} minutes after my shift starts.", p.clock(at(c.back)), n) else p.t("I’d be back at about {0}, around {1} minutes after class starts.", p.clock(at(c.back)), n)
            Semester.Way.OUT -> p.t("With the way there and back, I’d be away from about {0}.", p.range(at(c.leave), at(c.back)))
            else -> if (boss) p.t("It falls at the same time as my shift.") else p.t("It falls at the same time as class.")
        }
        if (!f.every) s += if (f.dates.size <= 12) p.t("The days are {0}.", p.both(f.dates.map(p::date))) else p.t("It’s from {0} to {1}.", p.date(f.dates.first()), p.date(f.dates.last()))
        s += when {
            boss && f.way == Semester.Way.OUT -> p.t("Could I take that as my break on those days?")
            f.way == Semester.Way.MISS -> if (boss) p.t("Is there a way to move those hours?") else p.t("Is there another section, or a way for me to make up those days?")
            else -> p.t("Would that be alright?")
        }
        return s.joinToString(" ")
    }
}
