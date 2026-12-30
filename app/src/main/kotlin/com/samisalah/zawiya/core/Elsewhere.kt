package com.samisalah.zawiya.core

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Praying at a masjid that isn't saved. Their word is all it takes: it needs no location and no timetable, so an unknown place never keeps a
 * phone closed. Pure: what's known goes in, and what to do comes out.
 */
object Elsewhere {
    /** Minutes after it starts that the question about saving it comes, so it isn't asked in the middle of the prayer. A khutbah takes [Khutbah.AFTER]. */
    const val AFTER = 15
    /** Hours the question waits for an answer before the place is forgotten. */
    const val LASTS = 24
    /** A place this close to a saved one, or to one that was turned down, is the same place. */
    const val REACH_M = 200
    /** A fix worse than this isn't good enough to save a masjid by. */
    const val SHARP_M = 100f
    /** Past this from the main masjid, prayer times stop going by it (GuardService and Where). A masjid saved out there would give them the wrong city's times. */
    const val FAR_M = 80_000

    /** Whether to offer it: the phone has started asking about this prayer, its time isn't over, and nothing has been logged for it. */
    fun may(now: Long, s: Slot, r: Rec?, leadMin: Int): Boolean = now >= s.opensAt(leadMin) && now < s.ends && r?.doneAt == null && r?.arrivedAt == null

    /** Their own usual minutes after the adhan. It's a guess for a masjid nobody knows, so it's always said with "about". */
    fun usual(s: Slot, gaps: List<Int>): Long = s.adhan + gaps.getOrElse(s.prayer.ordinal) { Timetable.GAPS[s.prayer.ordinal] } * MIN

    /** When it starts there: what they said, or the usual. Never before the adhan or before now, so it's always logged a while after they said so. */
    fun starts(now: Long, s: Slot, gaps: List<Int>, told: Long?): Long = maxOf(told ?: usual(s, gaps), s.adhan, now)

    /** The times to tap for "It starts at": the next three five minute marks and the next three quarters, inside the prayer's time. */
    fun choices(now: Long, s: Slot): List<Long> {
        val from = maxOf(now, s.adhan)
        fun marks(step: Long) = (0 until 3).map { (from + step - 1) / step * step + it * step }
        return (marks(5 * MIN) + marks(15 * MIN)).distinct().sorted().filter { it < s.ends }
    }

    /** As an arrival writes it, so [GateKeeper] opens the phone and logs it at the masjid a while after [at]. */
    fun take(now: Long, r: Rec, at: Long): Rec = r.copy(plan = Plan.MASJID, iqamah = at, arrivedAt = now)

    /** They aren't there after all. The prayer is as it was before anything was said. */
    fun back(r: Rec): Rec = r.copy(plan = Plan.NONE, iqamah = null, arrivedAt = null, doneAt = null, how = null)

    /** What they said, kept until there's nothing left to ask. [lat] and [lng] are where the phone was, or null when that isn't known. */
    data class Said(val keys: List<String>, val at: Long, val jumuah: Boolean, val tapped: Long, val lat: Double? = null, val lng: Double? = null) {
        val askAt: Long get() = at + (if (jumuah) Khutbah.AFTER else AFTER) * MIN
        fun pack(): String = listOf(keys.joinToString(","), at, jumuah, tapped, lat ?: "", lng ?: "").joinToString("|")
        companion object {
            fun of(s: String): Said? {
                val f = s.split('|'); if (f.size != 6 || f[0].isEmpty()) return null
                return Said(f[0].split(','), f[1].toLongOrNull() ?: return null, f[2] == "true", f[3].toLongOrNull() ?: return null, f[4].toDoubleOrNull(), f[5].toDoubleOrNull())
            }
        }
    }

    data class Point(val lat: Double, val lng: Double, val radius: Int = 0)

    fun metres(aLat: Double, aLng: Double, bLat: Double, bLng: Double): Double {
        fun h(x: Double) = sin(Math.toRadians(x) / 2).let { it * it }
        return 12_742_000 * asin(minOf(1.0, sqrt(h(bLat - aLat) + cos(Math.toRadians(aLat)) * cos(Math.toRadians(bLat)) * h(bLng - aLng))))
    }

    /** Whether a place is worth asking about. [saved] has the main masjid first. */
    fun worth(lat: Double, lng: Double, saved: List<Point>, no: List<Point>): Boolean =
        saved.none { metres(lat, lng, it.lat, it.lng) <= maxOf(it.radius + 50, REACH_M) } &&
            no.none { metres(lat, lng, it.lat, it.lng) <= REACH_M } &&
            saved.firstOrNull().let { it == null || metres(lat, lng, it.lat, it.lng) <= FAR_M }

    enum class Ask { WAIT, NOW, FORGET }

    /** What to do about the question. [r] is the first prayer they said it for. */
    fun ask(now: Long, said: Said, r: Rec?, saved: List<Point>, no: List<Point>): Ask = when {
        // taken back, or logged some other way
        r == null || r.doneAt == null && r.arrivedAt == null || r.doneAt != null && r.how != "mosque" -> Ask.FORGET
        said.lat == null || said.lng == null -> if (r.doneAt != null) Ask.FORGET else Ask.WAIT
        now >= said.askAt + LASTS * HOUR || now < said.tapped - LASTS * HOUR -> Ask.FORGET
        !worth(said.lat, said.lng, saved, no) -> Ask.FORGET
        r.doneAt == null || now < said.askAt -> Ask.WAIT
        else -> Ask.NOW
    }

    /** The places that were turned down, newest last. */
    fun places(s: String): List<Point> = s.split(';').mapNotNull { x -> val f = x.split(','); if (f.size != 2) null else f[0].toDoubleOrNull()?.let { a -> f[1].toDoubleOrNull()?.let { Point(a, it) } } }
    fun turnDown(s: String, lat: Double, lng: Double): String = (places(s) + Point(lat, lng)).takeLast(30).joinToString(";") { "${it.lat},${it.lng}" }
}
