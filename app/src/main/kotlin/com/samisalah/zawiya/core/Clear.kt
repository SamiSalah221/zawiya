package com.samisalah.zawiya.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Why something left the list. Only [DONE] counts as work done that day. */
enum class Why(val id: String, val label: String, val about: String) {
    DONE("done", "I did it today", "Counts as done"),
    BEFORE("before", "I did it already", "Leaves the list, and doesn’t count for today"),
    UNREAL("unreal", "It isn’t a real task", "Misheard, misread or a copy. It won’t come back"),
    DROPPED("dropped", "I don’t need it anymore", "It was a one time thing that passed");

    companion object { fun of(id: String?): Why = entries.firstOrNull { it.id == id } ?: DONE }
}

/** Reads the timing to tell what a tick really means, and which things on the list look stale. */
object Clear {
    /** Titles match when only case, spaces and punctuation differ. */
    fun same(a: String, b: String): Boolean = plain(a) == plain(b)
    fun plain(s: String): String = s.lowercase().filter { it.isLetterOrDigit() || it == ' ' }.trim().replace(Regex(" +"), " ")

    /**
     * Ticked off, but could it have been done just now? If he never started it here and there wasn't time for it
     * since it was added, it was done before.
     */
    fun tick(t: Task, now: Long): Why {
        if (t.began > 0 || t.made == 0L) return Why.DONE
        val room = (now - t.made) / MIN
        return if (room < minOf(t.estimate() / 2, 30)) Why.BEFORE else Why.DONE
    }

    /** Minutes to learn from, or null when the timing says nothing: never started, left running, or over in a moment. */
    fun took(t: Task, now: Long): Int? {
        if (t.began == 0L) return null
        val m = ((now - t.began) / MIN).toInt()
        return m.takeIf { it >= 3 && it <= t.estimate() * 5 }
    }

    data class Stale(val task: Task, val guess: Why, val reason: String)

    /** What looks finished, copied or forgotten. [finished] is title and day. What’s [onToday]’s plan is never offered. */
    fun stale(tasks: List<Task>, finished: List<Pair<String, String>>, today: LocalDate, onToday: Set<String> = emptySet()): List<Stale> {
        val out = ArrayList<Stale>()
        val seen = HashMap<String, Task>()
        // of two copies, the one on the day is the one that stays
        for (t in tasks.sortedWith(compareBy<Task> { it.id !in onToday }.thenBy { it.made }.thenBy { it.id })) {
            val k = plain(t.title)
            val before = finished.firstOrNull { same(it.first, t.title) }
            val late = t.daysLeft(today)
            when {
                t.doing || t.id in onToday -> Unit
                k in seen -> out += Stale(t, Why.UNREAL, "A copy of one you already have")
                before != null -> out += Stale(t, Why.BEFORE, t("You finished one like it on {0}", day(LocalDate.parse(before.second))))
                late != null && late < -2 -> out += Stale(t, Why.BEFORE, t("Its date passed {0} ago", Reports.plural(-late.toInt(), "day")))
                late == null && t.priority == 3 && t.made > 0 && ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(t.made).atZone(java.time.ZoneId.systemDefault()).toLocalDate(), today) >= 21 ->
                    out += Stale(t, Why.DROPPED, "No date, and it’s been here three weeks")
            }
            seen.putIfAbsent(k, t)
        }
        return out
    }

    private fun day(d: LocalDate) = Say.short(d)
}
