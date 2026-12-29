package com.samisalah.zawiya.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Reads any calendar link: Canvas, Google, Outlook, a university timetable, a masjid's events.
 * Repeating events are laid out between two times, with their exceptions and one time changes.
 */
object Ical {
    private class Raw(val p: Map<String, Pair<String, String>>, val skip: List<String>)
    /** A start or end: a time in a zone, or a whole day. */
    private data class At(val t: ZonedDateTime, val whole: Boolean)

    fun isCalendar(s: String): Boolean = s.trimStart('\uFEFF', ' ', '\r', '\n').startsWith("BEGIN:VCALENDAR", true)

    /** The calendar's own name, when it gives one. */
    fun name(s: String): String? = lines(s).firstOrNull { it.startsWith("X-WR-CALNAME", true) }?.substringAfter(':')?.let(::plain)?.takeIf { it.isNotBlank() }

    fun parse(s: String, from: Long, to: Long, zone: ZoneId): List<Event> {
        val all = raws(s)
        // a changed copy of one repeat replaces it
        val changed = all.filter { "RECURRENCE-ID" in it.p }.mapNotNull { r -> r.p["UID"]?.second?.let { u -> at(r.p.getValue("RECURRENCE-ID"), zone)?.let { u to it.t.toInstant().toEpochMilli() } } }.toSet()
        val out = ArrayList<Event>()
        for (r in all) runCatching {
            if (r.p["STATUS"]?.second.equals("CANCELLED", true)) return@runCatching
            val a = at(r.p["DTSTART"] ?: return@runCatching, zone) ?: return@runCatching
            val b = r.p["DTEND"]?.let { at(it, zone) }
            val len = when {
                b != null -> ChronoUnit.MILLIS.between(a.t, b.t).coerceAtLeast(0)
                r.p["DURATION"] != null -> duration(r.p.getValue("DURATION").second)
                a.whole -> 24 * HOUR
                else -> 0L
            }
            val title = plain(r.p["SUMMARY"]?.second ?: "Busy"); val place = plain(r.p["LOCATION"]?.second ?: "")
            val uid = r.p["UID"]?.second ?: ""
            // Canvas and others give a deadline no length, or make it a whole day
            val due = len == 0L || (a.whole && (uid.contains("assignment", true) || r.p["URL"]?.second?.contains("assignment", true) == true))
            val skip = r.skip.toSet()
            val starts = if ("RRULE" in r.p && "RECURRENCE-ID" !in r.p) repeats(r.p.getValue("RRULE").second, a.t, from - len, to) else listOf(a.t)
            for (t in starts) {
                val ms = t.toInstant().toEpochMilli()
                if (ms >= to || ms + maxOf(len, 1L) <= from) continue
                if ("RECURRENCE-ID" !in r.p && (uid to ms) in changed) continue
                if (skip.any { x -> at("" to x, t.zone)?.let { it.t.toInstant().toEpochMilli() == ms || (it.whole && it.t.toLocalDate() == t.toLocalDate()) } == true }) continue
                out += Event(title, ms, ms + len, place, due, a.whole && !due)
            }
        }
        return out.sortedBy { it.s }
    }

    private fun lines(s: String): List<String> = s.replace("\r\n", "\n").replace("\n ", "").replace("\n\t", "").split('\n')

    private fun raws(s: String): List<Raw> {
        val out = ArrayList<Raw>(); var p: LinkedHashMap<String, Pair<String, String>>? = null; var skip = ArrayList<String>(); var deep = 0
        for (l in lines(s)) {
            val u = l.trim()
            when {
                u.equals("BEGIN:VEVENT", true) -> { p = LinkedHashMap(); skip = ArrayList(); deep = 0 }
                p != null && u.startsWith("BEGIN:", true) -> deep++
                u.equals("END:VEVENT", true) -> { p?.let { out += Raw(it, skip) }; p = null }
                p != null && u.startsWith("END:", true) -> deep--
                p != null && deep == 0 && ':' in u -> {
                    // a colon inside quotes belongs to the parameters
                    var q = false; val i = u.indices.firstOrNull { k -> if (u[k] == '"') q = !q; u[k] == ':' && !q } ?: continue
                    val head = u.substring(0, i); val name = head.substringBefore(';').uppercase(); val v = u.substring(i + 1)
                    if (name == "EXDATE") skip += v.split(',') else p.putIfAbsent(name, head.substringAfter(';', "") to v)
                }
            }
        }
        return out
    }

    private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private fun at(v: Pair<String, String>, zone: ZoneId): At? = try {
        val s = v.second.trim()
        if (s.length == 8) At(LocalDate.parse(s, DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay(zone), true)
        else {
            val z = if (s.endsWith("Z")) ZoneOffset.UTC else Regex("TZID=\"?([^\";]+)").find(v.first)?.groupValues?.get(1)?.let { runCatching { ZoneId.of(WINDOWS[it] ?: it) }.getOrNull() } ?: zone
            At(LocalDateTime.parse(s.removeSuffix("Z"), STAMP).atZone(z), false)
        }
    } catch (e: Exception) { null }

    /** Outlook names zones its own way. */
    private val WINDOWS = mapOf("US Mountain Standard Time" to "America/Phoenix", "Mountain Standard Time" to "America/Denver", "Pacific Standard Time" to "America/Los_Angeles", "Central Standard Time" to "America/Chicago",
        "Eastern Standard Time" to "America/New_York", "UTC" to "UTC", "GMT Standard Time" to "Europe/London", "Arabian Standard Time" to "Asia/Dubai", "Arab Standard Time" to "Asia/Riyadh", "West Bank Standard Time" to "Asia/Gaza", "Egypt Standard Time" to "Africa/Cairo")

    private fun duration(s: String): Long {
        val m = Regex("P(?:(\\d+)W)?(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?").find(s) ?: return 0
        fun n(i: Int) = m.groupValues[i].toLongOrNull() ?: 0L
        return (n(1) * 7 + n(2)) * 24 * HOUR + n(3) * HOUR + n(4) * MIN + n(5) * 1000
    }

    private val DAYS = mapOf("MO" to DayOfWeek.MONDAY, "TU" to DayOfWeek.TUESDAY, "WE" to DayOfWeek.WEDNESDAY, "TH" to DayOfWeek.THURSDAY, "FR" to DayOfWeek.FRIDAY, "SA" to DayOfWeek.SATURDAY, "SU" to DayOfWeek.SUNDAY)

    /** Every start of a repeating event up to [to]. Local time is kept across clock changes. */
    private fun repeats(rule: String, first: ZonedDateTime, from: Long, to: Long): List<ZonedDateTime> {
        val r = rule.split(';').filter { '=' in it }.associate { it.substringBefore('=').uppercase() to it.substringAfter('=').uppercase() }
        val every = (r["INTERVAL"]?.toLongOrNull() ?: 1).coerceAtLeast(1)
        val count = r["COUNT"]?.toIntOrNull() ?: Int.MAX_VALUE
        val until = r["UNTIL"]?.let { u -> at("" to u, first.zone)?.let { (if (it.whole) it.t.plusDays(1).minusNanos(1) else it.t).toInstant().toEpochMilli() } } ?: Long.MAX_VALUE
        val by = r["BYDAY"]?.split(',')?.mapNotNull { d -> DAYS[d.takeLast(2)]?.let { (d.dropLast(2).toIntOrNull() ?: 0) to it } } ?: emptyList()
        val start = first.toLocalDate(); val time: LocalTime = first.toLocalTime()
        val monthDays = r["BYMONTHDAY"]?.split(',')?.mapNotNull { it.toIntOrNull() } ?: emptyList()
        val out = ArrayList<ZonedDateTime>(); var n = 0; var step = 0L
        while (step < 4000) {
            val days: List<LocalDate> = when (r["FREQ"]) {
                "DAILY" -> start.plusDays(step * every).let { d -> if (by.isEmpty() || by.any { it.second == d.dayOfWeek }) listOf(d) else emptyList() }
                "WEEKLY" -> {
                    val week = start.with(TemporalAdjusters.previousOrSame(DAYS[r["WKST"]] ?: DayOfWeek.MONDAY)).plusWeeks(step * every)
                    if (by.isEmpty()) listOf(start.plusWeeks(step * every)) else by.map { (_, w) -> week.with(TemporalAdjusters.nextOrSame(w)) }.sorted()
                }
                "MONTHLY" -> start.withDayOfMonth(1).plusMonths(step * every).let { m ->
                    when {
                        by.isNotEmpty() -> by.mapNotNull { (k, w) -> (if (k < 0) m.with(TemporalAdjusters.lastInMonth(w)) else m.with(TemporalAdjusters.dayOfWeekInMonth(maxOf(k, 1), w))).takeIf { it.month == m.month } }.sorted()
                        else -> monthDays.ifEmpty { listOf(start.dayOfMonth) }.mapNotNull { d -> (if (d < 0) m.lengthOfMonth() + 1 + d else d).takeIf { it in 1..m.lengthOfMonth() }?.let(m::withDayOfMonth) }.sorted()
                    }
                }
                "YEARLY" -> runCatching { listOf(start.withYear(start.year + (step * every).toInt())) }.getOrDefault(emptyList())
                else -> listOf(start)
            }
            for (d in days) {
                if (d.isBefore(start)) continue
                val t = d.atTime(time).atZone(first.zone); val ms = t.toInstant().toEpochMilli()
                if (++n > count || ms > until || ms >= to) return out
                if (ms >= from) out += t
            }
            if (r["FREQ"] !in setOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY")) return out
            step++
        }
        return out
    }

    private fun plain(s: String) = s.replace("\\n", "\n").replace("\\N", "\n").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\").trim()
}
