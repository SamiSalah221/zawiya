package com.samisalah.zawiya.core

/** A day passes during setup: each step wears the sky of one prayer, from Fajr at the welcome to Isha at the end. */
object SetupSkies {
    fun hour(s: Step): Hour = when (s) {
        Step.HELLO, Step.LANGS -> Hours.FAJR
        Step.LEVEL, Step.PLACE, Step.CITY, Step.TIMES, Step.METHOD -> Hours.DHUHR
        Step.FIRM, Step.WHY, Step.HELD -> Hours.ASR
        Step.SWITCHON, Step.ALERTS, Step.AWAKE, Step.TRY -> Hours.MAGHRIB
        Step.READY, Step.NOLOCK, Step.DONE -> Hours.ISHA
    }

    /** The bottom of the ground, under the buttons. Where the ground is too pale for white words it deepens toward here. */
    fun foot(h: Hour): Int = when (h) { Hours.FAJR -> 0xFF54669E.toInt(); Hours.MAGHRIB -> Hours.MAGHRIB.dome; else -> h.land }
}
