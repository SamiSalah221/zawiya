package com.samisalah.zawiya.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** How a masjid sets one prayer: at a time on the clock that stays until they move it, or some minutes after the adhan. */
data class IqRule(val at: LocalTime? = null, val after: Int = 0) {
    /** "13:00" or "+7", for keeping. */
    override fun toString() = at?.toString() ?: "+$after"
    companion object { fun of(s: String): IqRule? = if (s.startsWith("+")) s.drop(1).toIntOrNull()?.let { IqRule(null, it) } else runCatching { IqRule(LocalTime.parse(s)) }.getOrNull() }
}

/**
 * Iqamah times. They differ from one masjid to the next, and most masjids move Fajr, Asr and Isha a few times a season, in steps of 15 minutes or so,
 * while Dhuhr stays put and Maghrib follows the sunset. So a timetable is only ever the newest thing the masjid said, never the last word.
 */
object Iqamah {
    /** Shortest wait from adhan to iqamah that makes sense. A posted time closer than this means the masjid hasn't moved it yet. */
    const val LEAST = 4L

    /** Each prayer's rule, read from the last days that are known. Null when nothing is. */
    fun learn(rows: Map<LocalDate, Row>): List<IqRule>? {
        val l = rows.toSortedMap().values.toList().takeLast(6)
        if (l.isEmpty()) return null
        return (0..4).map { i ->
            val gaps = l.map { ChronoUnit.MINUTES.between(it.adhan[i], it.iqamah[i]).toInt() }
            val times = l.map { it.iqamah[i] }
            if (i == 3 || times.distinct().size > 1 && gaps.distinct().size == 1) IqRule(null, gaps.last()) else IqRule(times.last())
        }
    }

    /** The iqamah on a day nothing covers, and whether a set time had to be left because the adhan has caught up with it. */
    fun on(rule: IqRule, i: Int, adhan: Long, ends: Long, d: LocalDate, z: ZoneId): Pair<Long, Boolean> {
        if (rule.at == null) return adhan + rule.after * MIN to false
        val t = Timetable.at(d, rule.at, z)
        return if (t >= adhan + LEAST * MIN && t < ends - 5 * MIN) t to false else step(adhan, i) to true
    }

    /** The next quarter hour that leaves at least 10 minutes after the adhan. Maghrib is too short for that. */
    fun step(adhan: Long, i: Int): Long = if (i == 3) adhan + 7 * MIN else (adhan + 10 * MIN + 15 * MIN - 1) / (15 * MIN) * (15 * MIN)

    /** One prayer moving, and the first day of it. */
    data class Move(val prayer: Prayer, val from: LocalTime, val to: LocalTime, val on: LocalDate)

    private fun follows(a: Row, b: Row, i: Int) = i == 3 || ChronoUnit.MINUTES.between(a.adhan[i], a.iqamah[i]) == ChronoUnit.MINUTES.between(b.adhan[i], b.iqamah[i]) && a.adhan[i] != b.adhan[i]

    /** Set times that differ from the day before. A prayer that only follows its adhan isn't moving. */
    fun moves(rows: Map<LocalDate, Row>, on: LocalDate): List<Move> {
        val a = rows[on.minusDays(1)] ?: return emptyList(); val b = rows[on] ?: return emptyList()
        return Prayer.entries.filter { a.iqamah[it.ordinal] != b.iqamah[it.ordinal] && !follows(a, b, it.ordinal) }.map { Move(it, a.iqamah[it.ordinal], b.iqamah[it.ordinal], on) }
    }
    fun coming(rows: Map<LocalDate, Row>, after: LocalDate, days: Int = 60): List<Move> = (1L..days).flatMap { moves(rows, after.plusDays(it)) }

    /** What the masjid changed about days it had already posted: the first day of it, for each prayer. */
    fun changed(old: Map<LocalDate, Row>, new: Map<LocalDate, Row>, from: LocalDate, days: Int = 14): List<Move> = Prayer.entries.mapNotNull { p ->
        (0L until days).map { from.plusDays(it) }.firstNotNullOfOrNull { d ->
            val a = old[d]?.iqamah?.get(p.ordinal); val b = new[d]?.iqamah?.get(p.ordinal)
            if (a != null && b != null && Math.abs(ChronoUnit.MINUTES.between(a, b)) >= if (p == Prayer.MAGHRIB) 3 else 1) Move(p, a, b, d) else null
        }
    }
}

/** The feed that masjids on Masjidal and Athan+ show on their own websites. It needs no account, and asking it says nothing about the person asking. */
object Masjidal {
    class Posted(val name: String, val address: String, val rows: Map<LocalDate, Row>, val jumuah: List<LocalTime>)

    fun url(id: String, from: LocalDate, to: LocalDate) = "https://masjidal.com/api/v1/time/range?masjid_id=$id&masjid_detail=yes&from_date=$from&to_date=$to"

    /** The masjid's number, from a link, a page's source, or typed alone. */
    fun id(s: String): String? = Regex("masjid[_-]?id[\"'=:\\s]+([A-Za-z0-9]{6,12})\\b").find(s)?.groupValues?.get(1) ?: s.trim().takeIf { it.matches(Regex("[A-Za-z0-9]{8}")) && it.any(Char::isUpperCase) }

    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    /** "Tuesday, Dec 29, 2026" */
    fun date(s: String): LocalDate? = Regex("([A-Z][a-z]{2})[a-z]*\\.? (\\d{1,2}), (\\d{4})").find(s)?.destructured?.let { (m, d, y) -> val i = MONTHS.indexOf(m); if (i < 0) null else runCatching { LocalDate.of(y.toInt(), i + 1, d.toInt()) }.getOrNull() }
    /** "5:35PM", "12:30 PM" or "17:35" */
    fun time(s: String?): LocalTime? = s?.let { Regex("(\\d{1,2}):(\\d{2})\\s*([AaPp])?").find(it)?.destructured?.let { (h, m, x) -> val n = h.toInt(); runCatching { LocalTime.of(when { x.isEmpty() -> n; x.equals("p", true) -> n % 12 + 12; else -> n % 12 }, m.toInt()) }.getOrNull() } }

    /** Null when it isn't the feed, or has no days in it. Days with a time missing are left out. */
    fun read(json: String): Posted? {
        val top = Json.read(json) as? Map<*, *> ?: return null; val data = top["data"] as? Map<*, *> ?: return null
        fun list(k: String) = (data[k] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
        val iq = list("iqamah").mapNotNull { m -> date("${m["date"]}")?.let { it to m } }.toMap()
        val rows = LinkedHashMap<LocalDate, Row>()
        for (m in list("salah")) {
            val d = date("${m["date"]}") ?: continue; val q = iq[d] ?: continue
            fun all(x: Map<*, *>) = listOf("fajr", "zuhr", "asr", "maghrib", "isha").map { time(x[it] as? String) }
            val a = all(m); val b = all(q); val sun = time(m["sunrise"] as? String)
            if (sun == null || a.any { it == null } || b.any { it == null }) continue
            rows[d] = Row(a.map { it!! }, b.map { it!! }, sun)
        }
        if (rows.isEmpty()) return null
        val jum = iq.values.firstOrNull()?.let { m -> (1..6).mapNotNull { time(m["jummah$it"] as? String) } }.orEmpty().distinct().sorted()
        val info = data["masjid_info"] as? Map<*, *>
        return Posted((info?.get("name") as? String).orEmpty().trim(), listOf("address", "location").firstNotNullOfOrNull { info?.get(it) as? String }.orEmpty().trim(), rows, jum)
    }

    /** The same shape as a timetable file, for keeping. */
    fun csv(p: Posted): String = buildString {
        if (p.jumuah.isNotEmpty()) append("jumuah,").append(p.jumuah.joinToString(",")).append('\n')
        for ((d, r) in p.rows) append((listOf(d.toString()) + listOf(r.adhan[0], r.iqamah[0], r.sunrise, r.adhan[1], r.iqamah[1], r.adhan[2], r.iqamah[2], r.adhan[3], r.iqamah[3], r.adhan[4], r.iqamah[4]).map { it.toString() }).joinToString(",")).append('\n')
    }
}

/** Just enough JSON to read a feed without Android: maps, lists, strings, numbers. */
internal object Json {
    private class Bad : Exception()
    fun read(s: String): Any? = try { var i = 0
        fun space() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun text(): String { val b = StringBuilder(); i++
            while (true) { if (i >= s.length) throw Bad(); when (val c = s[i++]) { '"' -> return b.toString(); '\\' -> { if (i >= s.length) throw Bad(); when (val e = s[i++]) { 'n' -> b.append('\n'); 't' -> b.append('\t'); 'r', 'b', 'f' -> Unit; 'u' -> { if (i + 4 > s.length) throw Bad(); b.append((s.substring(i, i + 4).toIntOrNull(16) ?: throw Bad()).toChar()); i += 4 }; else -> b.append(e) } }; else -> b.append(c) } } }
        fun value(deep: Int): Any? { space(); if (i >= s.length || deep > 40) throw Bad()
            return when (s[i]) {
                '{' -> { i++; val m = LinkedHashMap<String, Any?>(); space(); if (i < s.length && s[i] == '}') { i++; m } else { while (true) { space(); if (i >= s.length || s[i] != '"') throw Bad(); val k = text(); space(); if (i >= s.length || s[i++] != ':') throw Bad(); m[k] = value(deep + 1); space(); if (i >= s.length) throw Bad(); when (s[i++]) { ',' -> continue; '}' -> break; else -> throw Bad() } }; m } }
                '[' -> { i++; val l = ArrayList<Any?>(); space(); if (i < s.length && s[i] == ']') { i++; l } else { while (true) { l += value(deep + 1); space(); if (i >= s.length) throw Bad(); when (s[i++]) { ',' -> continue; ']' -> break; else -> throw Bad() } }; l } }
                '"' -> text()
                else -> { val a = i; while (i < s.length && s[i] !in ",]} \n\r\t") i++; when (val w = s.substring(a, i)) { "true" -> true; "false" -> false; "null" -> null; else -> w.toDoubleOrNull() ?: throw Bad() } }
            } }
        value(0) } catch (e: Bad) { null }
}
