package com.samisalah.zawiya.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What the phone is doing in its stand, from being set down to being picked up. Times are in millis, and 0 means not yet.
 * Nothing in here ever marks a prayer. The most it does is say that it's time to ask, and the answer is the person's.
 */
data class Rest(
    val phase: Phase = Phase.PLACED,
    /** The prayer it was set down for, like "2026-12-29/asr". Null when the phone only rests. */
    val prayer: String? = null,
    /** That prayer's time was already over when the phone was set down. */
    val late: Boolean = false,
    /** Setting it down says "I'm praying here", so the plan follows once the phone lies still. */
    val home: Boolean = false,
    /** The least time that prayer takes. */
    val needs: Long = 0,
    /** First set down. Coming back within a minute doesn't start it over. */
    val from: Long,
    /** Ends by itself at this time, whatever happens. */
    val until: Long,
    /** Last set down. */
    val down: Long = from,
    val lifted: Long = 0,
    val still: Long = 0,
    val moved: Long = 0,
    /** When it last heard from the motion sensor. */
    val seen: Long = 0,
    val touched: Long = 0,
) {
    enum class Phase { PLACED, RESTING, LIFTED, DONE }

    val over: Boolean get() = phase == Phase.DONE
    /** Picked up after long enough to have prayed. */
    val asks: Boolean get() = phase == Phase.LIFTED && prayer != null && lifted - from >= needs
    /** Picked up too soon for that. It says nothing about it, and waits a minute to be put back. */
    val early: Boolean get() = phase == Phase.LIFTED && !asks

    private fun up(at: Long): Rest = if (prayer == null) copy(phase = Phase.DONE) else copy(phase = Phase.LIFTED, lifted = at, moved = 0)
    private fun dark(): Rest = copy(phase = Phase.RESTING, lifted = 0, moved = 0)
    fun done(): Rest = copy(phase = Phase.DONE)

    /** One reading from the motion sensor. */
    fun feel(now: Long, moving: Boolean): Rest {
        if (tick(now).over) return done()
        // after a silence, like a phone call, what came before says nothing about now
        val gap = now - seen !in 0..GAP
        val st = if (moving) 0L else if (still == 0L || gap) now else still
        val mv = if (!moving) 0L else if (moved == 0L || gap) now else moved
        val r = copy(still = st, moved = mv, seen = now)
        return when (phase) {
            Phase.PLACED -> if (st != 0L && now - st >= SETTLE) r.copy(phase = Phase.RESTING) else r
            Phase.RESTING -> if (mv != 0L && now - mv >= LIFT) r.up(mv) else r
            Phase.LIFTED -> when {
                st == 0L || now - st < SETTLE || now - touched < LOOK -> r
                !asks -> if (st - lifted <= BACK) r.dark() else r
                // the question was left alone, so it goes dark again and asks the next time
                now - maxOf(st, lifted, touched) >= LEFT -> r.dark()
                else -> r
            }
            Phase.DONE -> this
        }
    }

    /** Time passing. Without a motion sensor ([senses] is false) this also does its part of the work. */
    fun tick(now: Long, senses: Boolean = true): Rest = when {
        over -> this
        // the clock was set back
        now < from - MIN -> done()
        now >= until && now - touched >= LOOK -> done()
        phase == Phase.PLACED -> if (!senses && now - down >= SETTLE) dark() else if (now - down > SETTLE_BY) done() else this
        phase == Phase.LIFTED && !senses -> if (now - maxOf(lifted, touched) >= if (asks) LEFT else LOOK) dark() else this
        early && now - lifted > BACK && (still == 0L || still - lifted > BACK) -> done()
        else -> this
    }

    /** The sticker was read again, or the button tapped again, while it's already going. */
    fun again(now: Long): Rest = tick(now).let { if (it.early) it.copy(phase = Phase.PLACED, down = now, lifted = 0, still = 0, moved = 0) else it }

    /** The screen went off. The motion sensor stops with it, so turning it off right after setting the phone down counts as lying still. */
    fun slept(now: Long): Rest = tick(now).let { if (it.phase == Phase.PLACED) it.dark() else it }

    /** The phone was unlocked, or a sensor that works while it sleeps says it's being carried. */
    fun handled(now: Long): Rest = tick(now).let { if (it.phase == Phase.RESTING) it.up(now) else it }

    /** A tap on the resting screen, for anyone who'd rather not lift it. The first seconds don't count, since setting a phone down can brush the glass. */
    fun tap(now: Long): Rest = tick(now).let { if (it.phase == Phase.RESTING || it.phase == Phase.PLACED && now - it.down >= BRUSH) it.up(now) else it }.touch(now)

    /** A finger on the screen, so nothing changes under it. */
    fun touch(now: Long): Rest = if (over) this else copy(touched = now)

    companion object {
        /** Still for this long, and it's resting. */
        const val SETTLE = 3_000L
        /** It never lay still, so it was never set down. */
        const val SETTLE_BY = MIN
        /** Moving for less than this is a bump. */
        const val LIFT = 1_000L
        /** Picked up too soon, it can go back within this. */
        const val BACK = MIN
        /** Long enough to read the screen before it goes dark again. */
        const val LOOK = 10_000L
        /** A question nobody answers goes dark after this. */
        const val LEFT = MIN
        const val GAP = 2_000L
        const val BRUSH = 5_000L
        /** For a prayer. */
        const val LIMIT = 40 * MIN
        /** For a rest with no prayer, long enough for a night's sleep. It also ends when the next prayer comes in. */
        const val NIGHT = 10 * HOUR
        /** Just after it ends, the phone is still beside the sticker. Reading it again then means nothing. */
        const val AFTER = 8_000L
    }
}

/** What setting the phone down means at this hour. */
object Rests {
    /** [home] turns the plan into praying here. */
    data class Meant(val slot: Slot?, val late: Boolean = false, val home: Boolean = false)

    /** About a minute for each rakah, which is quick but possible. */
    fun needs(p: Prayer, road: Boolean): Long = when { road -> Road.rakat(p); p == Prayer.FAJR -> 2; p == Prayer.MAGHRIB -> 3; else -> 4 } * MIN

    /**
     * The prayer the phone is closed for, as long as its adhan has been. When it isn't closed, because it only reminds, or opened by
     * itself, or it isn't time to leave for the masjid yet, it's the prayer whose time it is, and his plan is left alone.
     * [excused] is on days without prayer. Friday's plan isn't touched before the answer, since the khutbah can't be picked again after.
     */
    fun meant(g: Gate, now: Long, slots: List<Slot>, recs: Map<String, Rec>, excused: Boolean = false): Meant {
        if (excused) return Meant(null)
        return when (g) {
            is Gate.Ask -> open(g.slot, now)
            is Gate.GoToMasjid -> open(g.slot, now)
            is Gate.PrayHome -> Meant(g.slot)
            is Gate.PrayLate -> Meant(g.slot, late = true)
            is Gate.Open -> Meant(slots.firstOrNull { s -> now >= s.adhan && now < s.ends && recs[s.key].let { it == null || it.doneAt == null && it.arrivedAt == null && it.plan != Plan.LATER } })
        }
    }
    private fun open(s: Slot, now: Long) = if (now < s.adhan) Meant(null) else Meant(s, home = !s.jumuah)

    /** [next] is when the next prayer comes in. */
    fun start(now: Long, m: Meant, road: Boolean, next: Long?): Rest =
        if (m.slot != null) Rest(prayer = m.slot.key, late = m.late, home = m.home, needs = needs(m.slot.prayer, road), from = now, until = now + Rest.LIMIT)
        else Rest(from = now, until = minOf(now + Rest.NIGHT, next?.takeIf { it > now } ?: Long.MAX_VALUE))
}

/**
 * Turns the accelerometer into moving or still. A phone that lies in its stand always leans the same way, and picking it up changes that,
 * while a bump, a washing machine or another phone buzzing on the table shakes it around the same lean.
 */
class Hand {
    private var avg: FloatArray? = null
    private var lean: FloatArray? = null
    private var at = 0L
    private var shake = 0f
    private val past = ArrayDeque<Pair<Long, FloatArray>>()

    /** [resting] is once it lies still: from then on only leaning another way, or being carried, counts. [t] is in millis. */
    fun moving(t: Long, x: Float, y: Float, z: Float, resting: Boolean): Boolean {
        val s = floatArrayOf(x, y, z); val dt = t - at; at = t
        val a = avg?.takeIf { dt in 0..2_000L } ?: s.also { past.clear(); shake = 0f }
        val k = 1 - exp(-dt.coerceIn(0L, 2_000L) / 500f); val off = far(s, a)
        val n = FloatArray(3) { a[it] + (s[it] - a[it]) * k }; avg = n; shake += (off - shake) * k * .5f
        past.addLast(t to n); while (t - past.first().first > 1_000L) past.removeFirst()
        val quiet = off < JITTER && far(n, past.first().second) < DRIFT
        if (resting && lean == null && quiet) lean = n
        val away = lean?.let { turned(n, it) > TURN } ?: false
        return if (resting) away || shake > CARRIED else !quiet || away
    }

    /** It just came to rest, so this is how it lies. */
    fun rests() { lean = avg }
    fun forget() { avg = null; lean = null; shake = 0f; past.clear() }

    private fun far(a: FloatArray, b: FloatArray) = sqrt((0..2).sumOf { ((a[it] - b[it]) * (a[it] - b[it])).toDouble() }).toFloat()
    /** Degrees between two directions. */
    private fun turned(a: FloatArray, b: FloatArray): Float {
        val l = far(a, ZERO) * far(b, ZERO); if (l < 1f) return 180f
        return Math.toDegrees(kotlin.math.acos(((0..2).sumOf { (a[it] * b[it]).toDouble() } / l).coerceIn(-1.0, 1.0))).toFloat()
    }

    private companion object {
        val ZERO = FloatArray(3)
        const val JITTER = .6f; const val DRIFT = .4f; const val TURN = 12f; const val CARRIED = 3f
    }
}

/** Where the lettering sits as it rests: it wanders slowly, so no part of the screen glows in one place for long. */
object Drift {
    const val ACROSS = 22f
    const val DOWN = 46f
    /** Offsets in dp, [ms] after it was set down. */
    fun at(ms: Long): Pair<Float, Float> { val m = abs(ms) / 60_000.0; return (ACROSS * sin(2 * PI * m / 11)).toFloat() to (DOWN * sin(2 * PI * m / 17)).toFloat() }
}
