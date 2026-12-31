package com.samisalah.zawiya.core

import kotlin.math.sqrt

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

    // ---- the prayer whose time is in ----

    /**
     * The prayer that is due at [now] and isn't logged, or null. [slots] cover yesterday through tomorrow, so last night’s Isha
     * is still there before Fajr. It goes the way [GateKeeper.evaluate] does: one he’s joining with the next comes back with the
     * next one’s time, and whatever the phone is closed for here is what comes first.
     */
    fun due(now: Long, slots: List<Slot>, recs: Map<String, Rec>, startedAt: Long): Slot? {
        val pending = slots.map { s ->
            if (recs[s.key]?.plan != Plan.LATER) s
            else slots.firstOrNull { it.date == s.date && it.prayer == Road.with(s.prayer) }?.let { s.copy(adhan = it.adhan, iqamahs = emptyList(), ends = it.ends) } ?: s
        }.sortedBy { it.adhan }.filter { it.adhan >= startedAt && it.adhan <= now && now < it.ends && recs[it.key]?.doneAt == null }
        // one he’s already at the masjid for waits behind one he still has to pray
        return pending.firstOrNull { recs[it.key]?.arrivedAt == null } ?: pending.firstOrNull()
    }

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

    /** The narrowest the drawing is made to save height, as wide as the smallest phone. */
    private const val NARROW = 320f

    /**
     * How wide the drawing is in a window [width] across with [room] for it and the door names. As wide as the window, unless
     * that would make it too tall, and then it stands in the middle with the wall running to both edges.
     */
    fun drawn(width: Float, room: Float, names: Float): Float = minOf(width, maxOf(NARROW, 390f * (room - names) / (500f * SQUEEZE)))

    /**
     * How tall the sky above the wall and the wall are, and where the words on the sky start, all in dp. [full] has the sun's path
     * and the dome in it. Without them the words stand on plain sky. [big] and [quiet] are the sizes the words are set in.
     */
    data class Fit(val top: Float, val wall: Float, val words: Float, val full: Boolean, val big: Float, val quiet: Float)

    /** A line written on the sky: how wide and how tall it is at a size of 1. */
    data class Line(val wide: Float, val tall: Float)

    /** Where the words go inside the sun's path, and their sizes. */
    data class Words(val big: Float, val quiet: Float, val at: Float)

    /** The drawing is 390 wide, its sky 288 tall and its wall 212. It's squeezed this far before the path and the dome go. */
    private const val SQUEEZE = .84f

    /** How far the words stay from the middle of the path, for the sun and the dots on it. In the drawing's own units. */
    private const val CLEAR = 20f

    /** The lowest the wall gets on a short screen, in dp. */
    private const val LOW = 90f

    /** Half of what is clear inside the sun's path, [y] below the top of the screen, when the wall starts at [top]. */
    fun inside(width: Float, top: Float, y: Float): Float {
        val s = width / 390f
        val cy = top - 2f * s; val ry = cy - 74f * top / 288f
        val up = (cy - y) / ry
        return if (up >= 1f) 0f else maxOf(0f, 169f * s * sqrt(1f - maxOf(up, 0f) * maxOf(up, 0f)) - CLEAR * s)
    }

    /** Under the top of the dome's finial, nothing is written. */
    fun dome(width: Float, top: Float) = top - 62f * width / 390f

    /**
     * The largest sizes, from [most] down to [least], at which every line of [big] and the [quiet] one under it each stay on one
     * line inside the path and above the dome. Null when there are none, and then the screen goes without the path.
     */
    fun words(width: Float, top: Float, big: List<Line>, quiet: Line, most: Float, mostQuiet: Float, least: Float, leastQuiet: Float, gap: Float = 4f): Words? {
        val apex = 74f * top / 288f
        var size = most
        while (size >= least - .01f) {
            var small = mostQuiet
            while (small >= leastQuiet - .01f) {
                val tall = big.fold(0f) { a, l -> a + l.tall * size } + gap + quiet.tall * small
                val low = dome(width, top) - 2f - tall
                if (low >= apex) for (at in listOf(minOf(104f * top / 288f, low), low)) {
                    if (at < apex) continue
                    var y = at; var fits = true
                    for (l in big) { if (l.wide * size > 2 * inside(width, top, y + .15f * l.tall * size)) fits = false; y += l.tall * size }
                    if (fits && quiet.wide * small <= 2 * inside(width, top, y + gap + .15f * quiet.tall * small)) return Words(size, small, at)
                }
                small -= .5f
            }
            size -= .5f
        }
        return null
    }

    /**
     * [width] of the screen, [room] for the picture and the door names together, [names] the height of the door names, and [large]
     * with the largest text, where the picture always goes. [big] and [quiet] are the lines on the sky, [plain] how tall they are
     * written across the whole sky at their full sizes, [most] and [mostQuiet]. [scale] is the phone's text size.
     */
    fun fit(width: Float, room: Float, names: Float, large: Boolean, big: List<Line>, quiet: Line, plain: Float, most: Float, mostQuiet: Float, scale: Float = 1f): Fit {
        val s = width / 390f
        if (!large) {
            val f = minOf(1f, (room - names) / (500f * s))
            if (f >= SQUEEZE) {
                val top = 288f * s * f
                words(width, top, big, quiet, most, mostQuiet, minOf(most, 22f * scale), minOf(mostQuiet, 13.5f * scale))?.let {
                    return Fit(top, 212f * s * f, it.at, true, it.big, it.quiet)
                }
            }
        }
        val top = 20f + plain + 16f
        // with ordinary text the wall can be low, so the card below it is still on a short screen
        return Fit(top, (room - names - top).coerceIn(if (large) 150f * s else minOf(150f * s, LOW), 174f * s), 20f, false, most, mostQuiet)
    }

    // ---- the names of the doors ----

    /** Where a name may be written: its left side and its width. */
    data class Box(val x: Float, val w: Float)

    data class Names(val sizes: List<Float>, val boxes: List<Box>)

    /**
     * Each name stays on one line. [wide] is how wide each is at a size of 1, [sizes] what they'd like to be, [boxes] the places
     * under their doors, across [width]. When one doesn't fit its place they share the width by what they need, and then get
     * smaller together, down to [least] and, only if even that isn't enough, further.
     */
    fun names(width: Float, wide: List<Float>, sizes: List<Float>, boxes: List<Box>, pad: Float, least: Float): Names {
        fun need(size: List<Float>) = wide.indices.map { wide[it] * size[it] + pad }
        if (need(sizes).indices.all { need(sizes)[it] <= boxes[it].w }) return Names(sizes, boxes)
        var f = 1f
        var size = sizes
        while (need(size).sum() > width && size.any { it > least }) { f -= .02f; size = sizes.map { maxOf(minOf(it, least), it * f) } }
        if (need(size).sum() > width) { val k = (width - pad * wide.size) / (need(size).sum() - pad * wide.size); size = size.map { it * k } }
        val needs = need(size)
        // two doors keep their names to the side they're on, while there's room
        val from = if (needs.sum() <= width - boxes[0].x) boxes[0].x else 0f
        val spare = maxOf(0f, width - from - needs.sum()) / needs.size
        var x = from
        return Names(size, needs.map { n -> Box(x, n + spare).also { x += n + spare } })
    }
}
