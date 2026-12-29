package com.samisalah.zawiya.core

import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

const val MIN = 60_000L
const val HOUR = 60 * MIN

enum class Prayer(val id: String, val label: String) {
    FAJR("fajr", "Fajr"), DHUHR("dhuhr", "Dhuhr"), ASR("asr", "Asr"),
    MAGHRIB("maghrib", "Maghrib"), ISHA("isha", "Isha")
}

/** One prayer on one day. All times are epoch millis. */
data class Slot(
    val date: LocalDate,
    val prayer: Prayer,
    val adhan: Long,
    /** Jama'ah times. Jumu'ah has one per khutbah. Empty when no masjid is in range. */
    val iqamahs: List<Long>,
    /** When this prayer's time is over. */
    val ends: Long,
    val jumuah: Boolean = false,
    /** True when iqamah is a guess because the masjid timetable doesn't cover this day. */
    val estimated: Boolean = false,
) {
    val key: String get() = "$date/${prayer.id}"
    val label: String get() = if (jumuah) "Jumu’ah" else prayer.label

    /** When the app first asks masjid or home. */
    fun opensAt(leadMin: Int): Long =
        if (iqamahs.isEmpty()) adhan else minOf(adhan, iqamahs.first() - leadMin * MIN)
}

/** One masjid timetable line: adhan and iqamah for each prayer, plus sunrise. */
data class Row(val adhan: List<LocalTime>, val iqamah: List<LocalTime>, val sunrise: LocalTime)

/** How prayer times are worked out when no masjid timetable covers the day. */
enum class Method(val id: String, val label: String, val fajr: Double, val isha: Double, /** Minutes after Maghrib, where a method sets Isha that way. */ val ishaMin: Int = 0) {
    MASJID("masjid", "Fajr 18°, Isha 15°", 18.0, 15.0), MWL("mwl", "Muslim World League", 18.0, 17.0), ISNA("isna", "ISNA", 15.0, 15.0),
    MAKKAH("makkah", "Umm al-Qura", 18.5, 0.0, 90), EGYPT("egypt", "Egypt", 19.5, 17.5), KARACHI("karachi", "Karachi", 18.0, 18.0),
    /** Follows the seasons, with angles that soften far from the equator. */ MOON("moonsighting", "Moonsighting", 18.0, 18.0),
    /**
     * What Diyanet publishes for Turkey. It adds a margin of a few minutes to most times, and the ones here are the adhan library's own for Turkey: sunrise
     * 7 earlier, Dhuhr 5 later, Asr 4, Maghrib 7 (github.com/batoulapps/adhan-js, src/CalculationMethod.ts, Turkey(), in version 4.4.6). The same library
     * calls it an approximation that fits less well outside Turkey.
     */
    TURKEY("turkey", "Diyanet", 18.0, 17.0);

    companion object {
        fun of(id: String): Method = entries.firstOrNull { it.id == id } ?: MASJID
        /** A first guess from the country the phone is in, by the regions these methods are usually given for. The person checks it against their own masjid. */
        fun near(country: String, /** Someone who reads in Turkish starts on Diyanet's, wherever they live. */ lang: String = ""): Method = if (lang == "tr") TURKEY else when (country.lowercase()) {
            "tr" -> TURKEY
            "us", "ca" -> ISNA
            "gb", "ie" -> MOON
            "sa", "ae", "qa", "bh", "kw", "om", "ye" -> MAKKAH
            "eg", "sd", "ly", "sy", "lb", "iq", "ps" -> EGYPT
            "pk", "in", "bd", "af", "np", "lk" -> KARACHI
            else -> MWL
        }
    }
}

class Timetable(val rows: Map<LocalDate, Row>, val jumuah: List<LocalTime>) {
    val lastDay: LocalDate? = rows.keys.maxOrNull()
    /** How this masjid sets each prayer, going by its last days. Used past the end of it. */
    val rules: List<IqRule>? by lazy { Iqamah.learn(rows) }

    /** Times for a day. [lat]/[lng] are used for days (or places) the timetable doesn't cover. */
    fun day(date: LocalDate, zone: ZoneId, lat: Double, lng: Double, nearMasjid: Boolean, method: Method = Method.MASJID, laterAsr: Boolean = false,
        /** Minutes from adhan to iqamah, for days without a timetable. */ gaps: List<Int> = GAPS, /** Jumu'ah times set by hand. They come before the timetable's. */ jumuahAt: List<LocalTime> = emptyList(), /** Rules set by hand, one for each prayer, null where there's none. */ mine: List<IqRule?> = emptyList()): List<Slot> {
        val jumuah = jumuahAt.ifEmpty { jumuah }
        val row = if (nearMasjid) rows[date] else null
        val a: List<Long>
        val sunrise: Long
        if (row != null) {
            a = row.adhan.map { at(date, it, zone) }
            sunrise = at(date, row.sunrise, zone)
        } else {
            val c = calc(date, lat, lng, method, laterAsr)
            a = listOf(c.fajr.time, c.dhuhr.time, c.asr.time, c.maghrib.time, c.isha.time)
            sunrise = c.sunrise.time
        }
        val nextFajr = date.plusDays(1).let { d ->
            (if (nearMasjid) rows[d] else null)?.let { at(d, it.adhan[0], zone) } ?: calc(d, lat, lng, method, laterAsr).fajr.time
        }
        val ends = listOf(sunrise, a[2], a[3], a[4], nextFajr); val odd = HashSet<Int>()
        val iq: List<List<Long>> = when {
            !nearMasjid -> List(5) { emptyList() }
            // what someone set himself, then the newest thing the masjid said, unless the adhan has caught up with it
            row != null -> row.iqamah.mapIndexed { i, t -> val own = mine.getOrNull(i); if (own != null) return@mapIndexed Iqamah.on(own, i, a[i], ends[i], date, zone).let { (x, off) -> if (off) odd += i; listOf(x) }
                at(date, t, zone).let { x -> if (x >= a[i] + Iqamah.LEAST * MIN || i == 3 && x >= a[i]) x else { odd += i; Iqamah.step(a[i], i) } }.let(::listOf) }
            else -> a.mapIndexed { i, t -> val r = mine.getOrNull(i) ?: rules?.get(i)
                if (r == null) listOf(roundTo5(t + gaps[i] * MIN, i)) else Iqamah.on(r, i, t, ends[i], date, zone).let { (x, off) -> if (off) odd += i; listOf(x) } }
        }
        val friday = nearMasjid && date.dayOfWeek == DayOfWeek.FRIDAY && jumuah.isNotEmpty()
        return Prayer.entries.mapIndexed { i, p ->
            val jum = friday && p == Prayer.DHUHR
            Slot(date, p, a[i], if (jum) jumuah.map { at(date, it, zone) } else iq[i], ends[i], jum,
                estimated = nearMasjid && !jum && (i in odd || row == null && mine.getOrNull(i) == null))
        }
    }

    companion object {
        /** Usual gap from adhan to iqamah, until he sets his own. */
        val GAPS = listOf(28, 31, 45, 7, 20)
        val NONE = Timetable(emptyMap(), emptyList())

        private fun roundTo5(t: Long, i: Int): Long = if (i == 3) t else (t + 5 * MIN - 1) / (5 * MIN) * (5 * MIN)

        fun at(d: LocalDate, t: LocalTime, z: ZoneId): Long = d.atTime(t).atZone(z).toInstant().toEpochMilli()

        /** Used on days no timetable covers. */
        private fun calc(d: LocalDate, lat: Double, lng: Double, m: Method, laterAsr: Boolean): PrayerTimes {
            val p = if (m == Method.MOON && lat > -55) com.batoulapps.adhan.CalculationMethod.MOON_SIGHTING_COMMITTEE.parameters else if (m.ishaMin > 0) CalculationParameters(m.fajr, m.ishaMin) else CalculationParameters(m.fajr, m.isha)
            if (m == Method.TURKEY) p.methodAdjustments = com.batoulapps.adhan.PrayerAdjustments(0, -7, 5, 4, 7, 0)
            p.madhab = if (laterAsr) Madhab.HANAFI else Madhab.SHAFI
            // far from the equator the summer night is too short for the angles, and halving it would put Isha right on Fajr
            if (kotlin.math.abs(lat) > 48) p.highLatitudeRule = com.batoulapps.adhan.HighLatitudeRule.SEVENTH_OF_THE_NIGHT
            fun at(y: Double) = PrayerTimes(Coordinates(y, lng), DateComponents(d.year, d.monthValue, d.dayOfMonth), p)
            // where the sun doesn't rise or set for weeks, the day goes by the nearest place where it does. Scholars name a few ways, and this is one of them
            return at(lat).let { if (whole(it)) it else at(if (lat > 0) 65.0 else -65.0) }
        }

        @Suppress("SENSELESS_COMPARISON") private fun whole(x: PrayerTimes) = x.fajr != null && x.sunrise != null && x.dhuhr != null && x.asr != null && x.maghrib != null && x.isha != null

        /** Whether the sun stays up, or down, all through [d]. Then the times are borrowed from a place closer in, and only a masjid there can say how they pray. */
        fun sunless(d: LocalDate, lat: Double, lng: Double): Boolean = kotlin.math.abs(lat) > 60 && !whole(PrayerTimes(Coordinates(lat, lng), DateComponents(d.year, d.monthValue, d.dayOfMonth), CalculationParameters(18.0, 17.0)))

        /** Where a masjid posts its times, from its "# live:" line. */
        fun live(csv: String): String = csv.lineSequence().firstOrNull { it.startsWith("# live:") }?.substringAfter(':')?.trim().orEmpty()

        /** Which masjid a timetable belongs to, from its "# name:" and "# at:" lines. */
        fun place(csv: String): Triple<String, Double, Double>? {
            fun line(k: String) = csv.lineSequence().firstOrNull { it.startsWith("# $k:") }?.substringAfter(':')?.trim()
            val at = line("at")?.split(',')?.mapNotNull { it.trim().toDoubleOrNull() } ?: return null
            return if (at.size == 2) Triple(line("name") ?: return null, at[0], at[1]) else null
        }

        /**
         * CSV: date,fajr,fajrIq,sunrise,dhuhr,dhuhrIq,asr,asrIq,maghrib,maghribIq,isha,ishaIq
         * and one line: jumuah,12:30,13:30,14:40
         */
        fun parse(csv: String): Timetable {
            val rows = HashMap<LocalDate, Row>()
            var jum = emptyList<LocalTime>()
            csv.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { line ->
                val f = line.split(',').map { it.trim() }
                if (f[0] == "jumuah") { jum = f.drop(1).map(LocalTime::parse); return@forEach }
                require(f.size == 12) { "Expected 12 columns, got ${f.size}: $line" }
                val t = f.drop(1).map(LocalTime::parse)
                rows[LocalDate.parse(f[0])] = Row(
                    adhan = listOf(t[0], t[3], t[5], t[7], t[9]),
                    iqamah = listOf(t[1], t[4], t[6], t[8], t[10]),
                    sunrise = t[2])
            }
            return Timetable(rows, jum)
        }
    }
}
