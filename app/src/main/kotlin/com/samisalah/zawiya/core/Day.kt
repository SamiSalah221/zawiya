package com.samisalah.zawiya.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** The parts of a Zawiya day. Same names and order Unload uses. */
enum class Seg(val id: String, val label: String) {
    NIGHT("night", "Before Fajr"), BARAKAH("barakah", "Fajr to sunrise"), MORNING("morning", "Morning"),
    AFTERNOON("afternoon", "Afternoon"), ASR("asr", "Asr to Maghrib"), MAGHRIB("maghrib", "Maghrib to Isha"), ISHA("isha", "After Isha");

    companion object { fun of(id: String): Seg? = entries.firstOrNull { it.id == id } }
}

data class Span(val s: Long, val e: Long) { fun hits(o: Span) = s < o.e && e > o.s }

/** One day laid out around its prayers: when to wake and sleep, and which times are for what. */
class DayShape(val date: LocalDate, val slots: List<Slot>, tomorrow: List<Slot>, sleepHours: Double, val zone: ZoneId, workingUntil: Long? = null, val kind: DayKind = DayKind(), /** Minutes to the masjid. */ val travelMin: Int = TRAVEL) {
    private fun iq(s: Slot) = s.iqamahs.firstOrNull() ?: s.adhan
    val sunrise: Long = slots[0].ends
    val wake: Long = wakeFor(slots[0], kind.fasting || kind.ramadan)
    val nextWake: Long = wakeFor(tomorrow[0], kind.fastsNext)
    /** Counted back from getting up for Fajr, unless he said he's working tonight. */
    val bed: Long = (nextWake - (sleepHours * HOUR).toLong()).let { b -> if (kind.ramadan) maxOf(b, iq(slots[4]) + (15 + TARAWEEH + 30) * MIN) else b }.let { b -> if (workingUntil == null) b else workingUntil.coerceIn(b, nextWake - 30 * MIN) }
    /** Middle of the night, Maghrib to Fajr. */
    val ishaEnds: Long = (slots[3].adhan + tomorrow[0].adhan) / 2
    /** The last third of the night, Maghrib to Fajr. */
    val lastThird: Long = slots[3].adhan + (tomorrow[0].adhan - slots[3].adhan) * 2 / 3
    val friday: Boolean = date.dayOfWeek == DayOfWeek.FRIDAY

    /** No voluntary prayer: after sunrise, before Dhuhr, before Maghrib. 15 minutes each. */
    val nahi: List<Span> = listOf(
        Span(sunrise, sunrise + 15 * MIN), Span(slots[1].adhan - 15 * MIN, slots[1].adhan), Span(slots[3].adhan - 15 * MIN, slots[3].adhan))
    val duha = Span(sunrise + 15 * MIN, slots[1].adhan - 15 * MIN)

    private fun wakeFor(fajr: Slot, suhoor: Boolean): Long =
        (iq(fajr) - (READY + if (fajr.iqamahs.isEmpty()) 0 else travelMin) * MIN).let { if (suhoor) minOf(it, fajr.adhan - 50 * MIN) else it }

    fun band(t: Long): Band = when { t < sunrise -> Band.FAJR; t < slots[1].adhan -> Band.MORNING; t < slots[2].adhan -> Band.DHUHR; t < slots[3].adhan -> Band.ASR; t < slots[4].adhan -> Band.MAGHRIB; else -> Band.ISHA }
    /** When a stretch starts and ends. */
    fun span(b: Band): Span = when (b) {
        Band.FAJR -> Span(minOf(wake, slots[0].adhan), sunrise); Band.MORNING -> Span(sunrise, slots[1].adhan); Band.DHUHR -> Span(slots[1].adhan, slots[2].adhan)
        Band.ASR -> Span(slots[2].adhan, slots[3].adhan); Band.MAGHRIB -> Span(slots[3].adhan, slots[4].adhan); Band.ISHA -> Span(slots[4].adhan, bed)
    }

    fun seg(t: Long): Seg = when {
        t < iq(slots[0]) - 20 * MIN -> Seg.NIGHT
        t < sunrise -> Seg.BARAKAH
        t < iq(slots[1]) -> Seg.MORNING
        t < iq(slots[2]) -> Seg.AFTERNOON
        t < slots[3].adhan -> Seg.ASR
        t < iq(slots[4]) -> Seg.MAGHRIB
        else -> Seg.ISHA
    }

    fun at(h: Int, m: Int): Long = Timetable.at(date, LocalTime.of(h, m), zone)

    /**
     * One of the five parts, from its adhan to the next one, and the morning is part of Fajr’s. Isha’s runs until the day turns to the
     * next, two hours before they get up, however early bedtime is.
     */
    fun part(id: String): Span = if (id == Hours.ISHA.id) Span(slots[4].adhan, nextWake - 2 * HOUR)
        else Hours.bands(Hours.of(id)).map(::span).let { l -> Span(l.minOf { it.s }, l.maxOf { it.e }) }

    /** Whether the clock hasn’t passed a part yet. */
    fun left(id: String, now: Long): Boolean = now < part(id).e

    companion object { const val READY = 20; const val TRAVEL = 15; const val TARAWEEH = 60 }
}

/** Something from the library, or a minimum he set himself. */
data class Item(
    val id: String, val title: String, val seg: Seg?, val minutes: Int, val cite: String = "", val badge: String = "", val about: String = "",
    val friday: Boolean = false, val also: List<Seg> = emptyList(),
)

/** The activities library. Texts, citations and grades come from the Zawiya plan and are still pending scholar review. */
object Library {
    val all = listOf(
        Item("adhkar-am", "Morning adhkar", Seg.BARAKAH, 15, "Muslim 2322", "sahih", "Staying in the prayer place with the adhkar until sunrise.", also = listOf(Seg.MORNING)),
        Item("tilawah", "Quran reading", Seg.BARAKAH, 30, "Bukhari 6464", "sahih", "A small, steady daily portion."),
        Item("hifz", "Hifz, new memorization", Seg.BARAKAH, 25, "root: Bukhari 5033", "traditional pedagogy", "The classical memorization hour is after Fajr."),
        Item("duha", "Duha", Seg.MORNING, 10, "Muslim 748", "sahih", "Optional. Recommended, not his fixed habit. Later morning preferred."),
        Item("qaylulah", "Qaylulah, a short midday rest", Seg.MORNING, 20, "al-Tabarani", "hasan (al-Albani), discussed", "Optional rest before Dhuhr."),
        Item("dua-asr", "Dua and dhikr", Seg.ASR, 15, "Bukhari 586", "sahih", "Asr to Maghrib is for dua and dhikr, never voluntary prayer."),
        Item("murajaah", "Murajaah, revise what you know", Seg.ASR, 20, "Bukhari 5033", "sahih", "Recitation isn’t voluntary prayer, so it fits here."),
        Item("family", "Family time", Seg.MAGHRIB, 30, "Tirmidhi 3895", "sahih", "The Maghrib window belongs to family."),
        Item("adhkar-pm", "Bedtime adhkar", Seg.ISHA, 10, "Bukhari 6324, 5017, Muslim 2715", "sahih", "The bedtime sequence, then early sleep."),
        Item("kahf", "Surat al-Kahf", null, 25, "Zawiya plan, entry 21", "mawquf sahih", "An optional Friday minimum.", friday = true),
        Item("salawat", "Salawat on the Prophet", null, 5, "Abu Dawud 1047", "sahih", "An optional Friday minimum.", friday = true),
    )
    fun get(id: String): Item? = all.firstOrNull { it.id == id }
}

data class Task(
    val id: String, val title: String, val minutes: Int?, val due: LocalDate?, /** 1 is now, 3 is whenever. */ val priority: Int = 2,
    val doing: Boolean = false, val fromUnload: Boolean = false,
    /** When it was added, and when he started it. 0 when not known. */ val made: Long = 0, val began: Long = 0,
    /** The picture they picked for it, by name. Null lets the words decide. */ val pic: String? = null,
    /** The part of the day they put it on, by its prayer: "asr", with [partDay]. Or [Task.ANY_TIME], which is on no part. */ val part: String? = null,
    /** The day they’ll do it, on that part. A deadline is [due], and the two are never the same thing. */ val partDay: LocalDate? = null,
) {
    companion object {
        /** Kept in [part] when they said “Any time”: not on any day until they say so, however much it matters. */
        const val ANY_TIME = "any"

        /**
         * The day a task with no sun is kept for. The day its sun was for, or one picked while a sun was lit, stays.
         * [asDeadline] says [chosen] was picked with no sun, so it is a deadline and not a day to wait for. [free] is one
         * with no date of its own, which starts today.
         */
        fun sunless(today: LocalDate, chosen: LocalDate?, asDeadline: Boolean, free: Boolean): LocalDate? =
            chosen?.takeIf { !asDeadline && !it.isBefore(today) } ?: today.takeIf { free }
    }

    /**
     * Off today and on to tomorrow. A sun goes to tomorrow’s, one with no date starts from tomorrow and gets none, and a
     * deadline moves only when it was today or gone by.
     */
    fun tomorrow(today: LocalDate): Task {
        val next = today.plusDays(1)
        return copy(part = part.takeIf { partOn(today) != null }, partDay = next, due = due?.let { if (it.isAfter(today)) it else next })
    }

    /** Who gets the day first: due today or late, then put on a sun today, then due tomorrow, later this week, then no date. */
    fun rank(today: LocalDate): Int {
        val n = daysLeft(today)
        return when {
            doing || (n != null && n <= 0) -> 0
            partOn(today) != null && partDay == today -> 1
            n == 1L -> 2
            n != null && n <= 7 -> 3
            n == null -> 4
            else -> 5
        }
    }

    /** The part it’s on, today or later. Null once that day has gone by. */
    fun partOn(today: LocalDate): String? = part?.takeIf { p -> partDay != null && !partDay.isBefore(today) && Hours.all.any { it.id == p } }

    fun estimate(): Int = minutes ?: when (priority) { 1 -> 50; 3 -> 25; else -> 35 }
    fun daysLeft(today: LocalDate): Long? = due?.let { ChronoUnit.DAYS.between(today, it) }
    /**
     * No deadline, and a day it was meant for: one added with no sun, or one whose sun’s day has gone by. From that day on
     * it finds a spot every day, and it is never overdue.
     */
    fun anyDay(today: LocalDate) = due == null && partDay != null && (partDay.isBefore(today) || part == null && partDay == today)
    private fun reach(today: LocalDate): Long? = daysLeft(today) ?: if (anyDay(today)) 0L else null
    fun must(today: LocalDate) = doing || (reach(today)?.let { it in 0..1 } ?: (priority == 1))

    /** Has a reason to be on today's plan. Old overdue things wait in the list instead of crowding the day. */
    fun plannable(today: LocalDate): Boolean {
        val n = reach(today)
        return doing || (n != null && n in 0..7) || (n == null && priority == 1 && part != ANY_TIME)
    }

    fun score(today: LocalDate): Int {
        var s = when (priority) { 1 -> 60; 2 -> 30; else -> 8 }
        if (doing) s += 25
        val n = reach(today)
        if (n != null) s += when { n < 0 -> 25; n == 0L -> 100; n == 1L -> 80; n == 2L -> 70; n <= 7 -> 42 - 2 * n.toInt(); n <= 14 -> 12; else -> 0 }
        return s
    }
}

/** Something from a calendar. [due] is a deadline with no length, [allDay] has no time at all. Neither takes up space. */
data class Event(val title: String, val s: Long, val e: Long, val place: String = "", val due: Boolean = false, val allDay: Boolean = false) {
    val solid: Boolean get() = !due && !allDay && e > s
    /** "North Hall, Room 170 - Springfield" becomes "North Hall". */
    val where: String get() = place.substringBefore(',').substringBefore(" - ").substringBefore('\n').trim()
}
/** A library item he put on the day. */
data class Added(val rowId: Long, val item: String, val title: String, val s: Long, val e: Long)

enum class Block { PRAYER, ROUTINE, EVENT, ADDED, TASK, REST }

data class Entry(
    val kind: Block, val title: String, val s: Long, val e: Long, val note: String = "",
    val slot: Slot? = null, val task: Task? = null, val item: String? = null, val added: Long? = null, val why: String = "", val place: String = "",
    /** The lock-in this belongs to. */ val trip: String? = null,
)

data class Suggestion(val item: Item, val s: Long, val e: Long, val why: String)

data class DayPlan(
    val entries: List<Entry>, val freeMin: Int, val dueMin: Int, /** Lowest stakes first, when today can't hold everything. */ val move: List<Task>,
    val waiting: List<Task>, val suggestions: List<Suggestion>,
)

/** Everything the planner may know. Same input, same day, every time. */
data class PlanInput(
    val now: Long, val shape: DayShape, val recs: Map<String, Rec>, val tasks: List<Task>, val events: List<Event>, val added: List<Added>,
    val minimums: List<Item>, val kept: Set<String>, val closed: Set<String>, val suggestMax: Int,
    /** Library ids he has switched off. */
    val off: Set<String> = emptySet(),
    /** How much longer than planned his work really runs. */
    val pace: Double = 1.0,
    /** Minutes to get to a class or meeting that has a place. */
    val leaveMin: Int = 15,
    /** Lock-ins for the day. They never sit on a prayer. */
    val trips: List<Trip> = emptyList(),
)

object Planner {
    /** Due today or late comes before what’s on a sun: a sun that leaves such a one no room gives up its spot and waits. */
    fun plan(p: PlanInput): DayPlan {
        val today = p.shape.date
        var best = lay(p, emptySet())
        val suns = best.entries.mapNotNull { it.task }.filter { it.rank(today) == 1 }.map { it.id }.toSet()
        if (suns.isEmpty()) return best
        fun due(x: DayPlan) = x.entries.filter { it.task?.rank(today) == 0 }.sumOf { it.e - it.s }
        var off = suns; var tried = lay(p, off)
        if (due(tried) <= due(best)) return best
        // only the ones in the way stay off
        for (id in suns) lay(p, off - id).let { if (due(it) >= due(tried)) { off = off - id; tried = it } }
        return tried
    }

    private fun lay(p: PlanInput, off: Set<String>): DayPlan {
        val d = p.shape; val today = d.date
        val start = (maxOf(p.now, d.wake) + 5 * MIN - 1) / (5 * MIN) * (5 * MIN)
        val fixed = fixed(p)
        val out = ArrayList(fixed)
        // on Eid only what he already started stays on the day
        fun here(t: Task) = t.partOn(today) != null && t.partDay == today
        // one kept for a later day waits for that day, unless its deadline is already here
        fun ahead(t: Task) = t.partDay?.isAfter(today) == true && t.due?.isAfter(today) != false
        val later = p.tasks.filter { !it.doing && ahead(it) }.map { it.id }.toSet()
        val whole = p.tasks.filter { if (it.id in later) false else if (d.kind.eid) it.doing || here(it) else here(it) || it.plannable(today) }
        val list = whole.sortedWith(compareBy<Task> { it.rank(today) }.thenByDescending { it.score(today) }.thenBy { it.due ?: LocalDate.MAX }.thenBy { it.id })
        val full = HashSet(off)
        val pinned = pinned(p, list, start, fixed, full)
        out += pinned
        val on = pinned.map { it.task!!.id }.toSet()
        val work = list.filter { it.id !in on && it.id !in full }.flatMap { parts(it, p.pace) }
        val placed = HashSet<String>()
        var cur = start
        val ahead = (fixed + pinned).filter { it.e > cur }.sortedBy { it.s }
        var i = 0
        while (cur < d.bed) {
            val next = ahead.getOrNull(i)
            val until = minOf(next?.s ?: d.bed, d.bed)
            val gap = ((until - cur) / MIN).toInt()
            val pick = if (gap < 15) null else work.firstOrNull { it.key !in placed && allowed(it.task, d.seg(cur), today) && it.minutes <= gap }
            if (pick != null) {
                val e = cur + pick.minutes * MIN
                out += Entry(Block.TASK, pick.task.title, cur, e, pick.label, task = pick.task, why = why(pick, d.seg(cur), today, p.pace))
                placed += pick.key; cur = e
                if (pick.minutes >= 45 && until - cur >= 25 * MIN) { out += Entry(Block.REST, "Break", cur, cur + 10 * MIN); cur += 10 * MIN }
                continue
            }
            if (next == null) break
            // nothing fits this gap in this part of the day, but a later part inside the same gap may allow it
            val turn = nextSeg(d, cur)
            if (turn != null && turn < until && work.any { it.key !in placed }) { cur = turn; continue }
            cur = maxOf(cur, next.e); i++
            while (i < ahead.size && ahead[i].e <= cur) i++
        }
        val free = freeMin(start, d.bed, fixed)
        fun mins(t: Task) = sized(t, p.pace)
        val due = list.filter { (it.daysLeft(today) ?: if (it.priority == 1) 0L else 9L) <= 0L || it.doing }
        // what’s on a sun today takes the time a deadline needs too
        val taking = if (due.none { (it.daysLeft(today) ?: 1L) <= 0L }) due else due + list.filter { here(it) && it !in due }
        val need = taking.sumOf(::mins)
        val move = ArrayList<Task>()
        var over = need - free
        for (t in taking.sortedWith(compareByDescending<Task> { it.rank(today) }.thenBy { it.score(today) })) { if (over <= 0) break; if (t.doing) continue; move += t; over -= mins(t) }
        val entries = out.sortedWith(compareBy<Entry> { it.s }.thenBy { it.kind.ordinal })
        return DayPlan(entries, free, need, move, p.tasks.filter { t -> t.id !in on && t.id !in later && work.none { it.task.id == t.id && it.key in placed } }.sortedWith(compareBy<Task> { it.rank(today) }.thenByDescending { it.score(today) }), suggest(p, entries))
    }

    /**
     * What goes down before anything else is fitted in. First what they’ve started, if they had put it on a part: it’s where they are
     * now. Then what they put on a part of this day, whatever the part is usually kept for. Each takes the first stretch in its
     * part that is clear of everything on the day, with bedtime still ahead of it. Failing that, clear of prayers, Taraweeh, the adhkar,
     * classes, lock-ins and the others put down, so over a meal or a routine. Failing that, clear of prayers, Taraweeh and the others.
     * Failing that, right after the last of those, even past bedtime, but never past tomorrow’s get up time: then it goes in [full]
     * and waits. Two of them never
     * lie on each other. Once the clock has passed a part it’s fitted in like anything else.
     */
    private fun pinned(p: PlanInput, list: List<Task>, start: Long, fixed: List<Entry>, full: MutableSet<String>): List<Entry> {
        val d = p.shape; val out = ArrayList<Entry>()
        fun span(e: Entry) = Span(e.s, e.e)
        fun up(t: Long) = (t + 5 * MIN - 1) / (5 * MIN) * (5 * MIN)
        val prayers = fixed.filter { it.kind == Block.PRAYER }.map(::span)
        val night = fixed.filter { it.kind == Block.ROUTINE && it.title == "Taraweeh" }.map(::span)
        val busy = fixed.filter { it.kind == Block.EVENT || it.kind == Block.ADDED || it.trip != null || it.place.isNotEmpty() || it.item?.startsWith("adhkar") == true }.map(::span)
        fun hard() = prayers + night + out.map(::span)
        /** The first start from [from] with [len] clear of all of [taken]. */
        fun after(from: Long, len: Long, taken: List<Span>): Long {
            var s = from
            while (true) s = up(taken.filter { it.hits(Span(s, s + len)) }.maxOfOrNull { it.e } ?: return s)
        }
        // on a day still ahead, nothing has been started yet
        val going = if (p.now < d.wake - 2 * HOUR) emptyList() else list.filter { it.doing && it.part != null && it.part != Task.ANY_TIME }
        for (t in going) {
            val len = sized(t, p.pace) * MIN
            val at = after(start, 5 * MIN, hard())
            val wall = minOf(prayers.filter { it.s > at }.minOfOrNull { it.s } ?: d.nextWake, d.nextWake)
            if (at >= wall) { full += t.id; continue }
            out += Entry(Block.TASK, t.title, at, minOf(at + len, wall), task = t, why = t("You already started it"))
        }
        for (t in list) {
            if (t.id in full) continue
            val id = t.partOn(d.date) ?: continue
            if (t.partDay != d.date || t in going || !d.left(id, p.now)) continue
            val part = d.part(id)
            val from = maxOf(start, up(part.s))
            val len = sized(t, p.pace) * MIN
            val inside = generateSequence(from) { it + 5 * MIN }.takeWhile { it < part.e }.toList()
            fun clear(s: Long, taken: List<Span>) = s + len <= d.bed && taken.none { it.hits(Span(s, s + len)) }
            val all = fixed.map(::span) + out.map(::span)
            // a meal is only sat on when there is nowhere else in the part
            val at = inside.firstOrNull { it + len <= part.e && clear(it, all) } ?: inside.firstOrNull { clear(it, hard() + busy) }
                ?: inside.firstOrNull { clear(it, hard()) } ?: after(from, len, hard())
            if (at + len > d.nextWake) { full += t.id; continue }
            val name = d.slots.first { it.prayer.id == id }.label
            out += Entry(Block.TASK, t.title, at, at + len, task = t, why = t("You put it on {0}.", t(name)))
        }
        return out
    }

    /** Work never takes the family window, and only things that can't wait go between Asr and Maghrib. */
    private fun allowed(t: Task, s: Seg, today: LocalDate) = when (s) { Seg.MAGHRIB -> false; Seg.ASR -> t.must(today); else -> true }

    private fun nextSeg(d: DayShape, t: Long): Long? {
        val now = d.seg(t)
        var x = t
        repeat(60) { x += 5 * MIN; if (d.seg(x) != now) return x }
        return null
    }

    private class Part(val task: Task, val minutes: Int, val key: String, val label: String)

    /** What he planned, stretched by how his work really goes, to the nearest 5 minutes. */
    fun sized(t: Task, pace: Double): Int = if (pace == 1.0) t.estimate() else (Math.round(t.estimate() * pace / 5) * 5).toInt().coerceAtLeast(5)

    /** Open minutes on a day with nothing but prayers, meals and what's on the calendar. */
    fun open(p: PlanInput): Int = freeMin(maxOf(p.now, p.shape.wake), p.shape.bed, fixed(p))

    /** Anything over 90 minutes is worked on in sittings of 90 or less. */
    private fun parts(t: Task, pace: Double): List<Part> {
        val m = sized(t, pace)
        if (m <= 90) return listOf(Part(t, m, t.id, ""))
        val n = (m + 89) / 90
        val each = (m / n + 4) / 5 * 5
        return (1..n).map { Part(t, each, "${t.id}#$it", t("Part {0} of {1}", it, n)) }
    }

    private fun why(p: Part, s: Seg, today: LocalDate, pace: Double): String {
        val t = p.task
        val n = t.daysLeft(today)
        val a = when { t.doing -> "You already started it"; n == 0L -> "It’s due today"; n == 1L -> "It’s due tomorrow"; n != null -> t("It’s due in {0} days", n); t.priority == 1 -> "You marked it as now"; else -> "It has no date" }
        return t("{0}, and this is the first open space long enough for {1} minutes.", a, p.minutes) + (if (s == Seg.BARAKAH || s == Seg.MORNING) t(" Mornings go to focused work first.") else "") +
            if (pace != 1.0) t(" Your work usually takes {0} times what you plan, so it has more room.", pace) else ""
    }

    private fun prayerBlock(s: Slot, r: Rec?, d: DayShape): Entry {
        val home = r?.plan == Plan.HOME || s.iqamahs.isEmpty()
        val t = (if (home) null else r?.iqamah) ?: s.iqamahs.firstOrNull()?.takeIf { !home } ?: s.adhan
        return Entry(Block.PRAYER, s.label, t - (if (home) 0 else d.travelMin) * MIN, t + (if (s.jumuah && !home) 35 else 15) * MIN, slot = s)
    }

    private fun hm(t: Long, d: DayShape) = Say.bare(t, d.zone)

    /** A class over the iqamah moves the prayer to the start or the end of its time, whichever is open. It never drops it. */
    private fun around(b: Entry, evs: List<Event>, d: DayShape): Pair<Entry, String> {
        val s = b.slot!!
        val hit = evs.filter { Span(it.s, it.e).hits(Span(b.s, b.e)) }
        if (hit.isEmpty()) return b to ""
        fun open(t: Long) = evs.none { Span(it.s, it.e).hits(Span(t, t + 15 * MIN)) }
        if (hit.minOf { it.s } - s.adhan >= 15 * MIN && open(s.adhan))
            return b.copy(s = s.adhan, e = s.adhan + 15 * MIN, note = t("At the adhan, before {0}", hit.first().title)) to t("Pray {0} at its adhan, {1}, before this starts.", s.label, hm(s.adhan, d))
        var t = maxOf(hit.maxOf { it.e }, s.adhan)
        repeat(4) { evs.firstOrNull { Span(it.s, it.e).hits(Span(t, t + 15 * MIN)) }?.let { t = it.e } }
        if (t + 15 * MIN <= s.ends) return b.copy(s = t, e = t + 15 * MIN, note = t("Right after {0}", hit.last().title)) to t("Pray {0} right after, at {1}. Its time runs until {2}.", s.label, hm(t, d), hm(s.ends, d))
        return b to t("Step out for {0}. Its time ends at {1}, before this does.", s.label, hm(s.ends, d))
    }

    /** The way there and the time there, as one. Null when the day has no room. */
    private fun place(t: Trip, d: DayShape, taken: List<Entry>): List<Entry>? {
        val w = t.what; val go = w.goMin * MIN; val len = w.mins * MIN
        fun clear(s: Long) = s - go >= d.wake && s + len <= d.bed - 30 * MIN && taken.none { Span(it.s, it.e).hits(Span(s - go, s + len)) }
        fun up(t: Long) = (t + 5 * MIN - 1) / (5 * MIN) * (5 * MIN)
        val s: Long?; var note = ""
        if (t.want != null) {
            s = if (clear(t.want)) t.want else (1..48).asSequence().flatMap { sequenceOf(t.want + it * 5 * MIN, t.want - it * 5 * MIN) }.firstOrNull(::clear)
            if (s != null && s != t.want) {
                val hit = taken.filter { Span(it.s, it.e).hits(Span(t.want - go, t.want + len)) }
                val first = hit.firstOrNull { it.kind == Block.PRAYER } ?: hit.firstOrNull()
                note = t("Moved from {0}", hm(t.want, d)) + (first?.let { t(", so {0} comes first", it.title) } ?: "")
            }
        } else {
            val sl = d.slots
            val morning = Span(d.sunrise + 60 * MIN, sl[1].adhan); val after = Span(sl[1].adhan, sl[3].adhan); val late = Span(sl[3].adhan, d.bed)
            val order = when (w.part) { LockIn.MORNING -> listOf(morning, after, late); LockIn.AFTERNOON -> listOf(after, late, morning); LockIn.EVENING -> listOf(late, after, morning)
                else -> if (d.kind.fasting || d.kind.ramadan) listOf(late, after, morning) else listOf(Span(sl[2].adhan, sl[3].adhan), after, late, morning) }
            s = order.asSequence().flatMap { r -> generateSequence(up(r.s) + go) { it + 5 * MIN }.takeWhile { it + len <= r.e } }.firstOrNull(::clear)
                ?: order.asSequence().flatMap { r -> generateSequence(up(r.s) + go) { it + 5 * MIN }.takeWhile { it < r.e } }.firstOrNull(::clear)
        }
        if (s == null) return null
        return listOfNotNull(if (go > 0) Entry(Block.ROUTINE, t("Head to {0}", t.place), s - go, s, place = t.place, trip = t.key) else null, Entry(Block.EVENT, w.title, s, s + len, note, place = t.place, trip = t.key))
    }

    /** Where each lock-in landed. The same all day, whatever time it is now. */
    fun trips(p: PlanInput): List<Entry> = if (p.trips.isEmpty()) emptyList() else fixed(p).filter { it.trip != null }
    /** The next clear start for one, from now on. */
    fun later(p: PlanInput, key: String): Long? {
        val t = p.trips.firstOrNull { it.key == key } ?: return null
        val taken = fixed(p.copy(trips = p.trips - t)).filter { it.kind != Block.ROUTINE || it.title == "Sleep" }
        val from = (p.now / (5 * MIN) + 1) * 5 * MIN + maxOf(30, t.what.goMin) * MIN
        return generateSequence(from) { it + 5 * MIN }.takeWhile { it < p.shape.bed }.firstOrNull { s -> place(t.copy(want = s), p.shape, taken)?.last()?.s == s }
    }

    /** Prayers first. Nothing below may touch them. */
    private fun fixed(p: PlanInput): List<Entry> {
        val d = p.shape; val k = d.kind
        val plain = d.slots.map { prayerBlock(it, p.recs[it.key], d) }
        val evs = p.events.filter { e -> e.solid && e.e > d.wake && e.s < d.nextWake && !(d.friday && e.title.contains("jum", true) && plain.any { it.slot!!.jumuah && Math.abs(it.s - e.s) < 3 * HOUR }) }.sortedBy { it.s }
        val moved = plain.map { around(it, evs, d) }
        val pr = moved.map { it.first }
        val out = ArrayList(pr)
        fun clear(e: Entry) = out.none { Span(it.s, it.e).hits(Span(e.s, e.e)) }
        for (e in evs) {
            val note = plain.indices.filter { Span(plain[it].s, plain[it].e).hits(Span(e.s, e.e)) }.map { moved[it].second }.firstOrNull { it.isNotEmpty() } ?: ""
            out += Entry(Block.EVENT, e.title, e.s, e.e, note, place = e.where)
        }
        for (e in evs) if (e.where.isNotEmpty() && p.leaveMin > 0) Entry(Block.ROUTINE, t("Head to {0}", e.where), e.s - p.leaveMin * MIN, e.s, place = e.where).let { if (clear(it)) out += it }
        for (t in p.trips.filter { it.want != null }) place(t, d, out)?.let { out += it }
        for (a in p.added) out += Entry(Block.ADDED, a.title, a.s, a.e, item = a.item, added = a.rowId)
        val fajr = pr[0]
        fun routine(t: String, s: Long, m: Int, note: String = "", item: String? = null): Long {
            val e = Entry(Block.ROUTINE, t, s, s + m * MIN, note, item = item)
            if (clear(e)) out += e
            return s + m * MIN
        }
        // a meal slides up to two hours when something else has its time
        fun meal(t: String, s: Long, m: Int, least: Int = m) {
            fun fits(at: Long, n: Int) = clear(Entry(Block.ROUTINE, t, at, at + n * MIN))
            // better a shorter one on time than a long one late
            val n = if (fits(s, m) || !fits(s, least)) m else least
            (0..24).map { s + it * 5 * MIN }.firstOrNull { fits(it, n) }?.let { routine(t, it, n) }
        }
        val fast = k.fasting || k.ramadan
        if (fast) { routine("Up for suhoor", d.wake, 10); routine("Suhoor", d.wake + 10 * MIN, 30); val c = d.wake + 40 * MIN; if (c < fajr.s) out += Entry(Block.ROUTINE, "Make wudu", c, minOf(fajr.s, c + 15 * MIN)) }
        else if (d.wake < fajr.s) out += Entry(Block.ROUTINE, "Get up and make wudu", d.wake, fajr.s)
        val has = p.minimums.map { it.id }.toSet() + p.added.map { it.item }
        var c = fajr.e
        if ("adhkar-am" in has) c = routine("Morning adhkar", c, 15, item = "adhkar-am")
        if ("tilawah" in has) c = routine("Quran reading", c, p.minimums.firstOrNull { it.id == "tilawah" }?.minutes ?: 30, item = "tilawah")
        if (k.eid) routine("Eid prayer", d.sunrise + 30 * MIN, 90, "Check your masjid for the time")
        if (!fast) {
            meal("Breakfast", maxOf(c + 60 * MIN, d.at(8, 30)), 30)
            meal("Lunch", pr[1].e, 30)
        } else if (k.ramadan) routine("Midday rest", pr[1].e, 40, "Nights are long this month")
        if (k.ramadan) routine("Taraweeh", pr[4].e, DayShape.TARAWEEH)
        meal(if (fast) "Iftar and dinner" else "Dinner", pr[3].e, if (fast) 45 else 30, 30)
        for (t in p.trips.filter { it.want == null }) place(t, d, out)?.let { out += it }
        out += Entry(Block.ROUTINE, "Wind down", d.bed - 30 * MIN, d.bed, "Bedtime adhkar, then sleep", item = "adhkar-pm".takeIf { it in has })
        out += Entry(Block.ROUTINE, "Sleep", d.bed, d.nextWake, if (k.fastsNext) "Up for suhoor" else "Up for Fajr")
        return out
    }

    private fun freeMin(a: Long, b: Long, fixed: List<Entry>): Int {
        if (b <= a) return 0
        var busy = 0L; var c = a
        for (x in fixed.filter { it.e > a && it.s < b }.sortedBy { it.s }) {
            val s = maxOf(x.s, c); val e = minOf(x.e, b)
            if (e > s) { busy += e - s; c = e }
        }
        return ((b - a - busy) / MIN).toInt()
    }

    /** Gaps of 20 minutes or more, his own unmet minimums first. A suggestion, never an obligation. */
    private fun suggest(p: PlanInput, entries: List<Entry>): List<Suggestion> {
        val d = p.shape
        val room = p.suggestMax - p.closed.size
        if (room <= 0) return emptyList()
        val used = HashSet(p.closed); entries.mapNotNullTo(used) { it.item }
        val unmet = p.minimums.filter { it.id !in p.kept && (!it.friday || d.friday) }
        val mine = p.minimums.map { it.id }.toSet()
        val out = ArrayList<Suggestion>()
        for (g in gaps(p.now, d, entries)) {
            if (out.size >= room) break
            val seg = d.seg(g.s)
            val c = ArrayList<Pair<Item, String>>()
            for (m in unmet) {
                if (m.also.isNotEmpty() && seg != m.seg && seg !in m.also) continue
                if (m.seg == null || m.seg == seg || seg in m.also) c += m to "Your own daily minimum, still open today."
                else if (m.seg < seg) c += m to "Its usual time passed. This is the next natural one: recovery, not penalty."
            }
            for (l in Library.all) {
                if (l.id in mine || l.id in p.off) continue
                if (!(l.seg == seg || (l.friday && d.friday))) continue
                if (l.id == "duha" && !g.hits(d.duha)) continue
                if (l.id == "qaylulah" && g.e < d.slots[1].adhan - 150 * MIN) continue
                c += l to l.about
            }
            val (item, why) = c.firstOrNull { it.first.id !in used } ?: continue
            var s = g.s
            if (item.id == "duha") s = maxOf(g.s, d.duha.s, minOf((d.duha.s + d.duha.e) / 2, g.e - item.minutes * MIN))
            if (item.id == "qaylulah") s = maxOf(g.s, minOf(d.slots[1].adhan - 90 * MIN, g.e - item.minutes * MIN))
            val lim = if (item.id == "duha") minOf(g.e, d.duha.e) else g.e
            val e = minOf(lim, s + item.minutes * MIN)
            if (e - s < 5 * MIN) continue
            used += item.id
            out += Suggestion(item, s, e, why)
        }
        return out
    }

    private fun gaps(now: Long, d: DayShape, entries: List<Entry>): List<Span> {
        val out = ArrayList<Span>()
        var c = maxOf((now + 5 * MIN - 1) / (5 * MIN) * (5 * MIN), d.wake)
        for (x in entries.filter { it.e > c }.sortedBy { it.s }) {
            if (x.s >= d.bed) break
            if (x.s - c >= 20 * MIN) out += Span(c, x.s)
            c = maxOf(c, x.e)
        }
        return out
    }
}

object Khatmah {
    const val PAGES = 604
    /** Pages a day to finish the Madani mushaf by [by]. Null when there's no future date. */
    fun perDay(page: Int, today: LocalDate, by: LocalDate): Double? {
        val n = ChronoUnit.DAYS.between(today, by)
        return if (n <= 0) null else (PAGES - page.coerceIn(0, PAGES)).toDouble() / n
    }
}
