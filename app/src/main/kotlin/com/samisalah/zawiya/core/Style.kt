package com.samisalah.zawiya.core

/** How the phone closes for prayer. Each one is easier than the one before it. */
enum class Style(val id: String) {
    /** Closed until he's prayed. */ FULL("full"),
    /** Closes when it's time, and opens by itself after a while. */ GENTLE("gentle"),
    /** Never closes for prayer. */ REMIND("remind");

    companion object { fun of(id: String?): Style = entries.firstOrNull { it.id == id } ?: FULL }
}

/** The way he picked, and where it is now. */
data class How(
    val style: Style = Style.FULL,
    /** In the gentle way, how long the phone stays closed. */
    val minutes: Int = Closes.USUAL,
    /** For each prayer, when the phone closed for it on his screen. [Closes.LET] once it's open for good. */
    val shut: Map<String, Long> = emptyMap(),
)

/** What the phone should be doing right now. */
data class Look(
    val gate: Gate, val settle: Map<String, Rec>,
    /** When it opens by itself. Null in the full way, and while it's open. */
    val opensAt: Long? = null,
    /** Every prayer it's closed for, the first one first. */
    val up: List<Slot> = emptyList(),
    /** Ones it was closed for whose time to be closed is over. */
    val let: List<Slot> = emptyList(),
)

val Gate.slot: Slot? get() = when (this) { is Gate.Ask -> slot; is Gate.GoToMasjid -> slot; is Gate.PrayHome -> slot; is Gate.PrayLate -> slot; is Gate.Open -> null }

/**
 * Decides when the phone closes and when it opens by itself. Pure: same inputs, same answer.
 *
 * The full way is [GateKeeper], untouched. The gentle way asks it the same question and then lets go of every prayer whose time to be
 * closed is over. The count starts when the closed screen is first seen, so a phone in a pocket at the adhan still closes when it comes
 * out, and it never goes past the end of that prayer's time. Before the adhan it asks with a notification instead of closing, except
 * for Jumu'ah, where the khutbah won't wait.
 *
 * Anything that doesn't add up (a start in the future, a length nobody picked, a name nobody knows) ends in a phone that opens.
 */
object Closes {
    /** Open for good, for this prayer. */
    const val LET = -1L
    const val USUAL = 10
    val MINUTES = listOf(5, 10, 15, 20, 30)
    fun minutes(n: Int): Int = MINUTES.lastOrNull { it <= n } ?: MINUTES.first()

    /** The same records, with these prayers left out of the question. One he reached the masjid for stays in, so it still gets logged. */
    private fun without(recs: Map<String, Rec>, keys: Set<String>): Map<String, Rec> =
        if (keys.isEmpty()) recs else recs + keys.filter { recs[it]?.arrivedAt == null }.associateWith { k -> (recs[k] ?: Rec()).let { it.copy(doneAt = it.doneAt ?: 1L) } }

    private fun free(shut: Map<String, Long>): Set<String> = if (shut.isEmpty()) emptySet() else shut.filterValues { it == LET }.keys

    fun evaluate(now: Long, slots: List<Slot>, recs: Map<String, Rec>, rules: Rules, startedAt: Long, how: How): Look {
        if (how.style == Style.FULL) return GateKeeper.evaluate(now, slots, without(recs, free(how.shut)), rules, startedAt).let { Look(it.gate, it.settle) }
        val skip = HashSet(free(how.shut)); val settle = LinkedHashMap<String, Rec>(); val up = ArrayList<Slot>(); val let = ArrayList<Slot>()
        var first: Gate? = null; var opens: Long? = null; var early: Slot? = null
        while (true) {
            val v = GateKeeper.evaluate(now, slots, without(recs, skip), rules, startedAt)
            // without a phone that stays closed nobody has to say they prayed, so silence doesn't mean missed
            v.settle.forEach { (k, r) -> if (r.how != "missed") settle[k] = r }
            val g = v.gate; val s = g.slot
            if (s == null || !skip.add(s.key)) {
                val open = g as? Gate.Open
                return Look(first ?: Gate.Open(early ?: open?.next, open?.heading), settle, opens, up, let)
            }
            val from = how.shut[s.key]
            when {
                how.style == Style.REMIND -> Unit
                g is Gate.PrayLate -> if (from != null) let += s
                g is Gate.Ask && !s.jumuah && now < s.adhan -> if (early == null) early = s
                else -> {
                    // not seen yet, or the clock went back under it: it would start now
                    val end = minOf((from?.takeIf { it in 0..now } ?: now) + minutes(how.minutes) * MIN, s.ends)
                    if (now >= end) let += s else { up += s; if (first == null) first = g; opens = maxOf(opens ?: end, end) }
                }
            }
        }
    }

    /** The closed screen is up. What starts counting now: every prayer it's closed for, so two that are joined share one count. */
    fun shown(now: Long, look: Look, shut: Map<String, Long>): Map<String, Long> =
        look.up.filter { s -> shut[s.key].let { it == null || it > now } }.associate { it.key to now }

    /** He said where he's praying. [closed] is whether that left the phone closed. Leaving for the masjid gets a count of its own, and so does anything that opened the phone until later. */
    fun answered(key: String, plan: Plan, closed: Boolean, shut: Map<String, Long>): Map<String, Long> =
        if (shut[key] == LET || closed && plan != Plan.MASJID) shut else shut - key

    // ---- changing it ----

    private fun hold(h: How): Int = when (h.style) { Style.FULL -> Int.MAX_VALUE; Style.GENTLE -> minutes(h.minutes); Style.REMIND -> 0 }

    /** In strict mode it only ever gets stricter. */
    fun may(strict: Boolean, was: How, to: How): Boolean = !strict || hold(to) >= hold(was)

    /** Prayers the new way would close the phone for right away, or call missed, where the old one didn't. They're let go, so changing it never closes the phone under his hands. It starts with the next prayer. */
    fun spared(now: Long, slots: List<Slot>, recs: Map<String, Rec>, rules: Rules, startedAt: Long, was: How, to: How): Set<String> {
        val all = slots.map { it.key }.toSet()
        return all.filter { k ->
            val only = without(recs, all - k)
            fun closes(h: How) = evaluate(now, slots, only, rules, startedAt, h).let { it.gate.locked || it.settle[k]?.how == "missed" }
            closes(to) && !closes(was)
        }.toSet()
    }
}

/** A second count of how long the phone has been closed, on a clock that changing the phone's time can't move. */
class Held {
    private var key = ""
    private var from = 0L
    fun forget() { key = "" }
    /** [up] is milliseconds since the phone started. */
    fun over(key: String, up: Long, minutes: Int): Boolean {
        if (key != this.key || up < from) { this.key = key; from = up }
        return up - from >= Closes.minutes(minutes) * MIN
    }
}

/** The ten second test of the closed screen. */
object Trying {
    const val SECS = 10
    /** [up] is milliseconds since the phone started. A clock that went backwards counts as over. */
    fun over(began: Long, up: Long): Boolean = up < began || up - began >= SECS * 1000L
    fun left(began: Long, up: Long): Int = if (over(began, up)) 0 else ((SECS * 1000L - (up - began) + 999) / 1000).toInt()
}
