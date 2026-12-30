package com.samisalah.zawiya.core

enum class Plan { NONE, MASJID, HOME, /** Travelling: prayed in the time of the one after it. */ LATER }

/** What has happened with one prayer so far. */
data class Rec(
    val plan: Plan = Plan.NONE,
    val iqamah: Long? = null,
    val arrivedAt: Long? = null,
    val doneAt: Long? = null,
    /** mosque, home, late or missed. */
    val how: String? = null,
)

data class Rules(
    /** Phone closes this many minutes before iqamah when going to the masjid. */
    val leadMin: Int = 40,
    /** Can't swear you've prayed until this long after the adhan. */
    val minPrayMin: Int = 5,
    /** At the masjid, the prayer is logged this long after iqamah. */
    val settleMin: Int = 10,
    /** Older unprayed prayers stop locking the phone and go to make ups. */
    val backlogHours: Int = 24,
)

sealed interface Gate {
    /** Nothing to pray right now. [heading] is set when he's free until it's time to leave. */
    data class Open(val next: Slot?, val heading: Slot? = null) : Gate
    data class Ask(val slot: Slot) : Gate
    data class GoToMasjid(val slot: Slot, val iqamah: Long) : Gate
    data class PrayHome(val slot: Slot, val oathFrom: Long) : Gate
    data class PrayLate(val slot: Slot) : Gate

    val locked: Boolean get() = this !is Open
}

data class Verdict(val gate: Gate, val settle: Map<String, Rec>)

/** Praying on a journey, from the plan's entry 22: the fours become two, and Dhuhr joins Asr, Maghrib joins Isha. */
object Road {
    fun with(p: Prayer): Prayer? = when (p) { Prayer.DHUHR -> Prayer.ASR; Prayer.MAGHRIB -> Prayer.ISHA; else -> null }
    fun rakat(p: Prayer): Int = when (p) { Prayer.MAGHRIB -> 3; else -> 2 }
}

object GateKeeper {
    /** [slots] must cover yesterday through tomorrow. Pure: same inputs, same answer. */
    fun evaluate(now: Long, slots: List<Slot>, recs: Map<String, Rec>, rules: Rules, startedAt: Long): Verdict {
        val settle = LinkedHashMap<String, Rec>()
        var next: Slot? = null
        var heading: Slot? = null
        // one he's joining with the next waits for the next one's time
        val at = slots.map { s ->
            if (recs[s.key]?.plan != Plan.LATER) s
            else slots.firstOrNull { it.date == s.date && it.prayer == Road.with(s.prayer) }?.let { s.copy(adhan = it.adhan, iqamahs = emptyList(), ends = it.ends) } ?: s
        }
        for (s in at.sortedBy { it.adhan }) {
            if (s.adhan < startedAt) continue
            val r = recs[s.key] ?: Rec()
            if (r.doneAt != null) continue
            if (r.arrivedAt == null && now < s.opensAt(rules.leadMin)) { if (next == null) next = s; continue }

            if (now - s.adhan > rules.backlogHours * HOUR && now > s.ends) {
                settle[s.key] = r.copy(doneAt = now, how = "missed"); continue
            }
            if (r.arrivedAt != null) {
                val iq = r.iqamah ?: s.adhan
                if (now >= maxOf(iq + rules.settleMin * MIN, r.arrivedAt))
                    settle[s.key] = r.copy(doneAt = maxOf(iq, r.arrivedAt), how = "mosque")
                continue
            }
            if (now >= s.ends) return Verdict(Gate.PrayLate(s), settle)
            if (s.iqamahs.isEmpty()) {
                return Verdict(Gate.PrayHome(s, s.adhan + rules.minPrayMin * MIN), settle)
            }
            when (r.plan) {
                Plan.NONE -> return Verdict(Gate.Ask(s), settle)
                Plan.MASJID -> {
                    val iq = r.iqamah ?: s.iqamahs.first()
                    if (now >= iq - rules.leadMin * MIN) return Verdict(Gate.GoToMasjid(s, iq), settle)
                    if (heading == null) heading = s
                }
                Plan.HOME, Plan.LATER -> {
                    if (now >= s.adhan) return Verdict(Gate.PrayHome(s, s.adhan + rules.minPrayMin * MIN), settle)
                    if (next == null) next = s
                }
            }
        }
        return Verdict(Gate.Open(next, heading), settle)
    }
}

/** The way out. Calls never need it. Each use in a day doubles the wait. */
object ExitPolicy {
    const val OPEN_MIN = 10
    fun waitMin(usedToday: Int): Int = minOf(1 shl usedToday.coerceIn(0, 4), 16)
}

object ScrollPolicy {
    fun lockMin(timesToday: Int): Int = when (timesToday) { 0 -> 15; 1 -> 30; else -> 60 }
}

/** Notices feed style scrolling: many separate flicks in a few minutes. */
class ScrollDetector(private val flicks: Int = 25, private val windowMs: Long = 3 * MIN, private val gapMs: Long = 600) {
    private val at = ArrayDeque<Long>()
    private var seen = 0L
    fun reset() = at.clear()
    /** One fling sends many scroll events close together. Only a pause starts a new flick. */
    fun flick(t: Long): Boolean {
        val same = seen != 0L && t - seen < gapMs
        seen = t
        if (same && at.isNotEmpty()) return false
        at.addLast(t)
        while (at.isNotEmpty() && t - at.first() > windowMs) at.removeFirst()
        if (at.size >= flicks) { at.clear(); return true }
        return false
    }
}
