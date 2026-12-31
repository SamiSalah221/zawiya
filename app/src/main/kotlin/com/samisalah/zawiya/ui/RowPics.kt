package com.samisalah.zawiya.ui

import com.samisalah.zawiya.R

/** The picture a row of an action sheet wears when it doesn’t name its own, by what it does. */
internal fun rowPic(icon: Int): Pic? = when (icon) {
    0 -> null
    R.drawable.ic_check -> Pic.TICK
    R.drawable.ic_broom -> Pic.BROOM
    R.drawable.ic_pen -> Pic.GEAR
    R.drawable.ic_add -> Pic.ADDON
    R.drawable.ic_clock -> Pic.CLOCK
    R.drawable.ic_calendar -> Pic.CALENDAR
    R.drawable.ic_focus, R.drawable.ic_shut -> Pic.LOCK
    R.drawable.ic_maps -> Pic.PIN
    R.drawable.ic_prayers -> Pic.MASJID
    R.drawable.ic_adhan -> Pic.ADHAN
    R.drawable.ic_adhkar -> Pic.BEADS
    R.drawable.ic_quran -> Pic.QURAN
    R.drawable.ic_apps -> Pic.APPS
    R.drawable.ic_calls -> Pic.CALL
    R.drawable.ic_moon -> Pic.MOON
    else -> Pic.ABOUT
}

/** In the list of habits to take up, each has a picture to itself. */
internal fun habitPic(id: String): Pic = when (id) {
    "adhkar-am" -> Pic.MORNING
    "tilawah" -> Pic.QURAN
    "hifz" -> Pic.READ
    "duha" -> Pic.RUG
    "qaylulah" -> Pic.SLEEP
    "dua-asr" -> Pic.EVENING
    "murajaah" -> Pic.BACK
    "family" -> Pic.PEOPLE
    "adhkar-pm" -> Pic.MOON
    "kahf" -> Pic.MINBAR
    "salawat" -> Pic.SALAWAT
    else -> Pic.TICK
}
