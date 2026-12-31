package com.samisalah.zawiya.core

/** The first screen and the ways around it, as plain rules. */
object Home {
    // ---- where an old name leads ----

    /** A door, or none for the first screen, and the pages open on top of it. */
    data class Way(val door: Door?, val rooms: List<String>)

    /**
     * Widgets, notifications, the stand and the shortcuts open the app by a [tab] name and maybe a [room]. A room goes back to its
     * door and then home. The old settings tab is a page behind My phone now.
     */
    fun lead(tab: String?, room: String?): Way = when {
        room != null -> Way(Doors.of(room)?.door ?: Doors.lead(tab), listOf(room))
        tab == "apps" || tab == "settings" -> Way(Door.PHONE, listOf(SETTINGS))
        else -> Way(Doors.lead(tab), emptyList())
    }

    /** The page of settings that used to be a tab. */
    const val SETTINGS = "apps"

    // ---- the path across the sky ----

    /**
     * The sun's path by day, from Fajr to Isha, or the night's, from Isha to Fajr. [points] are where the prayers on it sit and
     * [at] where now is, both from 0 to 1. [next] is the point that comes next, or -1. [moon] is while it's dark.
     */
    data class Sky(val points: List<Float>, val at: Float, val next: Int, val night: Boolean, val moon: Boolean)

    /**
     * [times] are the five adhans of the day [now] is in, which runs until the next Fajr. [nextFajr] ends it. Null when the times
     * are missing or out of order, like far north, and then the path is drawn without a light.
     */
    fun sky(now: Long, times: List<Long>, sunrise: Long?, nextFajr: Long?): Sky? {
        if (times.size != 5 || sunrise == null || nextFajr == null) return null
        if ((1..4).any { times[it] <= times[it - 1] } || nextFajr <= times[4] || sunrise <= times[0] || sunrise >= times[3]) return null
        val moon = now < sunrise || now >= times[3]
        if (now >= times[4] || now < times[0]) {
            // before the first Fajr of the day, the night is the one that ends at it
            val from = if (now < times[0]) times[4] - DAY else times[4]; val to = if (now < times[0]) times[0] else nextFajr
            return Sky(listOf(0f, 1f), part(now, from, to), 1, true, moon)
        }
        val points = times.map { part(it, times[0], times[4]) }
        return Sky(points, part(now, times[0], times[4]), times.indexOfFirst { it > now }, false, moon)
    }

    private fun part(t: Long, from: Long, to: Long) = ((t - from).toFloat() / (to - from)).coerceIn(0f, 1f)
    private const val DAY = 24 * 60 * MIN

    // ---- making it fit ----

    /**
     * How tall the sky above the wall and the wall are, and where the words on the sky start, all in dp. [full] has the sun's path
     * and the dome in it. Without them the words stand on plain sky.
     */
    data class Fit(val top: Float, val wall: Float, val words: Float, val full: Boolean)

    /** The drawing is 390 wide, its sky 288 tall and its wall 212. It's squeezed this far before the path and the dome go. */
    private const val SQUEEZE = .84f

    /**
     * [width] of the screen, [room] for the picture and the door names together, [words] the height of what's written on the sky,
     * [names] the height of the door names, and [large] with the largest text, where the picture always goes.
     */
    fun fit(width: Float, room: Float, words: Float, names: Float, large: Boolean): Fit {
        val s = width / 390f
        if (!large) {
            val f = minOf(1f, (room - names) / (500f * s))
            if (f >= SQUEEZE) {
                val top = 288f * s * f
                // under the top of the path, over the body of the dome
                val at = minOf(104f * s * f, top - 48f * s - words - 4f)
                if (at >= 74f * s * f + 4f) return Fit(top, 212f * s * f, at, true)
            }
        }
        val top = 20f + words + 16f
        return Fit(top, (room - names - top).coerceIn(150f * s, 174f * s), 20f, false)
    }
}
