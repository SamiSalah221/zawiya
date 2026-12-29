package com.samisalah.zawiya.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/** A date on the Umm al-Qura calendar. A local moon sighting can differ by a day, so it can be shifted. */
data class Hijri(val y: Int, val m: Int, val d: Int) {
    val label: String get() = t("{0} {1} {2}", d, MONTHS[m - 1], y)
    val ramadan: Boolean get() = m == 9
    /** The day of Eid itself. */
    val eid: Boolean get() = (m == 10 && d == 1) || (m == 12 && d == 10)

    companion object {
        val MONTHS = listOf("Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Sha’ban", "Ramadan", "Shawwal", "Dhul Qa’dah", "Dhul Hijjah")
        fun of(date: LocalDate, shift: Int = 0): Hijri = HijrahDate.from(date.plusDays(shift.toLong())).let {
            Hijri(it.get(ChronoField.YEAR), it.get(ChronoField.MONTH_OF_YEAR), it.get(ChronoField.DAY_OF_MONTH))
        }
    }
}

/** What kind of day it is. The five prayers are in every one of them. */
data class DayKind(
    val hijri: Hijri? = null, val ramadan: Boolean = false, val eid: Boolean = false, val fasting: Boolean = false,
    /** Decides whether to get up for suhoor. */
    val fastsNext: Boolean = false, val travel: Boolean = false,
)

object Islamic {
    /** Why this is a day he used to fast, and where that's from. Null in Ramadan, on Eid, and on the days fasting isn't allowed. */
    fun fast(date: LocalDate, h: Hijri): Pair<String, String>? = when {
        h.ramadan || h.eid || (h.m == 12 && h.d in 11..13) -> null
        h.m == 12 && h.d == 9 -> "Day of Arafah" to "Muslim 1162"
        h.m == 1 && h.d == 10 -> "Ashura" to "Muslim 1162"
        h.m == 1 && h.d == 9 -> "The day before Ashura" to "Muslim 1134"
        h.d in 13..15 -> "One of the white days" to "Abu Dawud 2449"
        date.dayOfWeek == DayOfWeek.MONDAY -> "He sought out Mondays" to "Tirmidhi 745"
        date.dayOfWeek == DayOfWeek.THURSDAY -> "He sought out Thursdays" to "Tirmidhi 745"
        else -> null
    }

    /** One line about a day that stands out. */
    fun special(h: Hijri): String? = when {
        h.m == 10 && h.d == 1 -> "Eid al-Fitr"
        h.m == 12 && h.d == 10 -> "Eid al-Adha"
        h.m == 12 && h.d in 11..13 -> "Days of Tashriq, for eating, drinking and remembering Allah"
        h.m == 12 && h.d == 9 -> "Day of Arafah"
        h.m == 12 && h.d < 9 -> "The first ten days of Dhul Hijjah"
        h.m == 1 && h.d == 10 -> "Ashura"
        h.ramadan && h.d >= 20 -> t("The last ten nights. Tonight is night {0}", h.d + 1) + if ((h.d + 1) % 2 == 1) t(", an odd one") else ""
        h.ramadan -> t("Ramadan, day {0}", h.d)
        else -> null
    }
}
