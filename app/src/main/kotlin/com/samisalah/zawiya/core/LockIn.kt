package com.samisalah.zawiya.core

import java.time.LocalDate

/** Somewhere he saved: the gym, a class building, a masjid. */
data class Spot(val id: String, val name: String, val lat: Double, val lng: Double, val radiusM: Int = 120)

/**
 * Somewhere he promised himself to be. When it's time to leave, the phone closes until he's there.
 * [at] is minutes after midnight, or null to let the day find it a place. [date] is for a one time thing.
 */
data class LockIn(
    val id: String, val title: String, val spot: String, val days: Set<Int> = emptySet(), val date: String? = null,
    val at: Int? = null, val part: Int = ANY, val mins: Int = 60, val goMin: Int = 15, val closes: Boolean = true, val on: Boolean = true,
) {
    fun on(d: LocalDate): Boolean = on && (if (date != null) date == d.toString() else d.dayOfWeek.value in days)
    companion object { const val ANY = 0; const val MORNING = 1; const val AFTERNOON = 2; const val EVENING = 3 }
}

/** One lock-in on one day. [want] is the start he asked for, or null. */
data class Trip(val key: String, val what: LockIn, val place: String, val want: Long? = null)
