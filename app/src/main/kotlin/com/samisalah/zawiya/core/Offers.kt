package com.samisalah.zawiya.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * One habit suggestion at a time, worked out from what's already on the phone. The Prophet's way is the direction, and small steady
 * steps are the pace. It only ever offers: nothing changes without a yes, nothing here touches the lock, and it never keeps score.
 * (Suggest.kt is the other thing, the box where people send ideas.)
 */

/** One day that's over. [how] is how each prayer was logged: mosque, home, late, missed or excused. */
data class PastDay(
    val date: LocalDate, val how: Map<Prayer, String> = emptyMap(), val kept: Set<String> = emptySet(),
    /** Open minutes in the whole day, and between sunrise and Dhuhr. */ val freeMin: Int = 0, val morningMin: Int = 0,
)

/** Something on their habits list. Friday's ones aren't looked at, since they come once a week. */
data class Habit(val id: String, val title: String, val friday: Boolean = false)

/** What a yes would do. */
sealed interface Change {
    /** Keep a sunnah, or open a part of the app: it shows from then on, at any level. [id] is in Levels. */
    data class Keep(val id: String) : Change
    data class AddHabit(val id: String) : Change
    /** Off the list for now. The days already kept stay. */
    data class RestHabit(val id: String) : Change
    /** A reminder of its own for one prayer. */
    data class Remind(val prayer: Prayer) : Change
    /** Do Not Disturb on arriving at the masjid. */
    object Quiet : Change
}

data class Offer(
    val id: String, val title: String, val reason: String,
    /** The numbers in the reason. */ val numbers: List<Int>, val change: Change, val level: Stage,
    /** Asks less of them, or only helps with what's already theirs. */ val lighter: Boolean = false,
    /** The name of a text already in Texts.behind to show with it. */ val text: String = "",
    /** A hadith belongs here and none has been cut for it yet. */ val needsText: Boolean = false,
)

data class Facts(
    val today: LocalDate, val days: List<PastDay>, val level: Stage?, /** Levels.shown for this person. */ val shown: Set<String>,
    val habits: List<Habit> = emptyList(), /** A day without prayer. */ val resting: Boolean = false, /** The phone is closed right now. */ val closed: Boolean = false,
    val travelling: Boolean = false, val ramadan: Boolean = false, /** Already goes quiet at the masjid, or was already asked. */ val quiet: Boolean = false,
)

/** The last answer to one suggestion. */
data class Answer(val noes: Int, val at: LocalDate, val yes: Boolean)

/** What was shown and what was said to it. [since] is when each habit was first seen, so a new one isn't called skipped. */
data class Memory(
    val shownId: String? = null, val shownOn: LocalDate? = null, val seen: Map<String, LocalDate> = emptyMap(),
    val answers: Map<String, Answer> = emptyMap(), val since: Map<String, LocalDate> = emptyMap(),
) {
    /** Call when an offer is put on the screen. The week counts from the first time. */
    fun shown(o: Offer, today: LocalDate): Memory =
        if (o.id == shownId && shownOn != null && ChronoUnit.DAYS.between(shownOn, today) in 0 until Offers.WEEK) this
        else copy(shownId = o.id, shownOn = today, seen = seen + (o.id to today))

    fun yes(id: String, today: LocalDate): Memory = copy(answers = answers + (id to Answer(answers[id]?.noes ?: 0, today, true)))
    fun no(id: String, today: LocalDate): Memory = copy(answers = answers + (id to Answer((answers[id]?.noes ?: 0) + 1, today, false)))

    /** Call once a day with the habits on the list. One that left starts over if it comes back. */
    fun noted(habits: List<Habit>, today: LocalDate): Memory = copy(since = habits.associate { it.id to (since[it.id] ?: today) })

    fun pack(): String = buildList {
        if (shownId != null && shownOn != null) add("now $shownId $shownOn")
        seen.forEach { (k, v) -> add("seen $k $v") }
        answers.forEach { (k, v) -> add("said $k ${v.at} ${v.noes} ${if (v.yes) "yes" else "no"}") }
        since.forEach { (k, v) -> add("habit $k $v") }
    }.joinToString("\n")

    companion object {
        /** A line that can't be read is skipped. */
        fun parse(s: String): Memory {
            var m = Memory()
            for (line in s.lineSequence()) {
                val x = line.split(' '); if (x.size < 3) continue
                val d = runCatching { LocalDate.parse(x[2]) }.getOrNull() ?: continue
                m = when (x[0]) {
                    "now" -> m.copy(shownId = x[1], shownOn = d)
                    "seen" -> m.copy(seen = m.seen + (x[1] to d))
                    "said" -> if (x.size < 5) m else m.copy(answers = m.answers + (x[1] to Answer(x[3].toIntOrNull() ?: 0, d, x[4] == "yes")))
                    "habit" -> m.copy(since = m.since + (x[1] to d))
                    else -> m
                }
            }
            return m
        }
    }
}

object Offers {
    const val WEEK = 7L
    /** After one no. A second no ends it. */
    const val NO_REST = 90L
    const val YES_REST = 180L
    /** One nobody answered waits this long before coming back. */
    const val SEEN_REST = 28L
    /** After a yes to something more, nothing more is offered for this long. */
    const val SETTLE = 21L

    private val FIVE = Prayer.entries
    private fun onTime(h: String?) = h == "mosque" || h == "home"
    private fun behind(h: String?) = h == "late" || h == "missed"

    /** The last [n] days with something logged, newest last. Days without prayer aren't counted, and nor is anything long past. */
    private fun window(f: Facts, n: Int): List<PastDay> = f.days.asSequence()
        .filter { it.date < f.today && ChronoUnit.DAYS.between(it.date, f.today) <= 45 && it.how.isNotEmpty() && "excused" !in it.how.values }
        .sortedBy { it.date }.toList().takeLast(n)

    /** Finding it hard to pray on time: then only something lighter is ever offered. */
    fun struggling(f: Facts): Boolean {
        val all = window(f, 14).flatMap { it.how.values }
        return all.size >= 5 && (all.count(::onTime) * 10 < all.size * 7 || all.count { it == "missed" } >= 3)
    }

    /** The one to show now, or null. The same facts and memory always give the same answer. */
    fun next(f: Facts, m: Memory): Offer? {
        if (f.level == null || f.resting || f.closed) return null
        val all = candidates(f, m).filter { allowed(it, f, m) }
        val since = m.shownOn?.let { ChronoUnit.DAYS.between(it, f.today) }
        // within a week it's that one or nothing
        if (since != null && since < WEEK) return all.firstOrNull { o -> o.id == m.shownId && m.answers[o.id].let { it == null || it.at < m.shownOn } }
        return all.firstOrNull { o -> m.seen[o.id].let { it == null || ChronoUnit.DAYS.between(it, f.today) >= SEEN_REST } }
    }

    private fun allowed(o: Offer, f: Facts, m: Memory): Boolean {
        // a step at a time: nothing more than one level up, and help is always fine
        if (!o.lighter && o.level.n > f.level!!.n + 1) return false
        val a = m.answers[o.id] ?: return true
        if (!a.yes && a.noes >= 2) return false
        return ChronoUnit.DAYS.between(a.at, f.today) >= if (a.yes) YES_REST else NO_REST
    }

    /** Everything that fits the facts, best first, before the weekly pace and the answers are applied. */
    fun candidates(f: Facts, m: Memory): List<Offer> {
        val week2 = window(f, 14); if (week2.size < 7) return emptyList()
        val hard = struggling(f)
        val out = ArrayList<Offer>()
        val habits = if ("habits" in f.shown) f.habits else emptyList()

        // a prayer that keeps running past its time
        FIVE.map { p -> p to week2.mapNotNull { it.how[p] } }.map { (p, l) -> Triple(p, l.count(::behind), l.size) }
            .filter { it.second >= 4 }.sortedByDescending { it.second }.forEach { (p, late, of) ->
                out += Offer("remind:${p.id}", if (p == Prayer.FAJR) t("An alarm for Fajr") else t("A reminder for {0}", p.label),
                    t("{0} was hard to reach in time on {1} of the last {2}. A little more notice may help.", p.label, late, Reports.plural(of, "day")),
                    listOf(late, of), Change.Remind(p), Stage.ON_TIME, lighter = true)
            }

        // a habit that isn't being ticked
        val month = window(f, 21)
        var heavy = false
        for (h in habits.filter { !it.friday }) {
            val from = m.since[h.id] ?: continue
            val mine = month.filter { it.date >= from }
            if (mine.size < 14) continue
            val n = mine.count { h.id in it.kept }
            if (n * 3 < mine.size) heavy = true
            val whole = mine.size >= 21 && ChronoUnit.DAYS.between(from, f.today) >= 21
            if (!(whole && n == 0) && !(hard && n * 3 <= mine.size)) continue
            out += Offer("rest:${h.id}", t("Let {0} rest", h.title),
                if (n == 0) t("It hasn’t been ticked in {0}. It can rest for now, and the days you kept stay yours.", Reports.plural(mine.size, "day"))
                else t("It was ticked on {0} of the last {1}. Setting it down leaves more room for the prayers.", n, Reports.plural(mine.size, "day")),
                listOf(n, mine.size), Change.RestHabit(h.id), Stage.SUNNAH, lighter = true, text = "Small and steady")
        }
        if (hard || heavy || week2.size < 14) return out

        // something more, one small step, and only once the last one has settled
        if (m.answers.any { (id, a) -> a.yes && id.startsWith("add:") && ChronoUnit.DAYS.between(a.at, f.today) < SETTLE }) return out

        fun times(p: Prayer) = week2.count { onTime(it.how[p]) }
        fun steady(p: Prayer) = times(p) >= 13
        fun kept(id: String) = week2.count { id in it.kept }
        val records = week2.flatMap { it.how.values }
        val all = records.size >= 60 && records.count(::onTime) * 10 >= records.size * 9
        fun more(id: String, title: String, reason: String, n: Int, level: Stage, change: Change, text: String = "", needs: Boolean = false) {
            out += Offer("add:$id", title, reason, listOf(n, week2.size), change, level, text = text, needsText = needs)
        }
        fun sunnah(id: String, p: Prayer, title: String, text: String) {
            if (kept(id) >= 3 || !steady(p)) return
            more(id, title, t("You prayed {0} on time on {1} of the last {2}.", p.label, times(p), Reports.plural(week2.size, "day")), times(p), Stage.SUNNAH, Change.Keep(id), text)
        }
        fun habit(id: String, title: String, reason: String, n: Int, level: Stage, text: String = "", needs: Boolean = false) {
            if (habits.none { it.id == id }) more(id, title, reason, n, level, Change.AddHabit(id), text, needs)
        }
        val roomy = week2.count { it.freeMin >= 30 }
        val morning = week2.count { it.morningMin >= 20 }
        // the Prophet kept these two on the road too, so travelling holds back the rest
        sunnah("s-fajr2", Prayer.FAJR, "Two rakat before Fajr", "Two before Fajr")
        if (f.travelling) { sunnah("witr", Prayer.ISHA, "Witr", "Ending with witr"); return out }
        if (f.ramadan) {
            if (roomy >= 10) habit("tilawah", "Quran reading", t("It’s Ramadan, and {0} of the last {1} had half an hour open.", roomy, Reports.plural(week2.size, "day")), roomy, Stage.SUNNAH, "The month")
            val atIsha = week2.count { it.how[Prayer.ISHA] == "mosque" }
            if (atIsha >= 7 && kept("taraweeh") < 3) more("taraweeh", "Taraweeh", t("You were at the masjid for Isha on {0} of the last {1}.", atIsha, Reports.plural(week2.size, "day")), atIsha, Stage.SUNNAH, Change.Keep("taraweeh"), "Standing its nights")
        }
        if (all && "after" !in f.shown) more("after", "Adhkar after prayer", t("Your prayers have been on time for {0}. A few minutes of dhikr can follow each one.", Reports.plural(week2.size, "day")), week2.size, Stage.SUNNAH, Change.Keep("after"), needs = true)
        sunnah("witr", Prayer.ISHA, "Witr", "Ending with witr")
        val masjid = records.count { it == "mosque" }
        if (!f.quiet && masjid >= 8) out += Offer("quiet", t("Let your phone go quiet at the masjid"), t("You prayed at the masjid {0} in the last {1}.", Reports.plural(masjid, "time"), Reports.plural(week2.size, "day")),
            listOf(masjid, week2.size), Change.Quiet, Stage.ON_TIME, lighter = true)
        if (kept("s-fajr2") >= 10) {
            sunnah("s-maghrib2", Prayer.MAGHRIB, "Two rakat after Maghrib", "The twelve rakat")
            sunnah("s-isha2", Prayer.ISHA, "Two rakat after Isha", "The twelve rakat")
            sunnah("s-dhuhr", Prayer.DHUHR, "Four before Dhuhr, two after", "The twelve rakat")
            if (morning >= 10 && steady(Prayer.FAJR) && kept("duha") < 3) more("duha", "Duha", t("{0} of the last {1} had open time before Dhuhr.", morning, Reports.plural(week2.size, "day")), morning, Stage.SUNNAH, Change.Keep("duha"), "Duha")
        }
        if (steady(Prayer.FAJR)) habit("adhkar-am", "Morning adhkar", t("You prayed {0} on time on {1} of the last {2}.", Prayer.FAJR.label, times(Prayer.FAJR), Reports.plural(week2.size, "day")), times(Prayer.FAJR), Stage.SUNNAH, "Sitting until sunrise")
        if (all && roomy >= 10) habit("tilawah", "Quran reading", t("{0} of the last {1} had half an hour open. A small daily portion fits.", roomy, Reports.plural(week2.size, "day")), roomy, Stage.SUNNAH, "Small and steady")
        if (all && kept("s-isha2") >= 10 && steady(Prayer.ISHA)) sunnah("night", Prayer.ISHA, "The last third of the night", "The last third")
        return out.distinctBy { it.id }
    }
}
