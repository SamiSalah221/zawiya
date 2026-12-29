package com.samisalah.zawiya.core

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** One task he timed: what he planned, and what it took. */
data class Timed(val planned: Int, val took: Int)

/** Plain statistics about his own days. Nothing hidden, and he can clear it. */
object Learn {
    const val ENOUGH = 5
    /** How many times longer than planned his work runs: the middle value of the last 20. 1 until there's enough to go on. */
    fun pace(all: List<Timed>): Double {
        val r = all.takeLast(20).filter { it.planned > 0 && it.took > 0 }.map { it.took.toDouble() / it.planned }.sorted()
        if (r.size < ENOUGH) return 1.0
        val m = if (r.size % 2 == 1) r[r.size / 2] else (r[r.size / 2 - 1] + r[r.size / 2]) / 2
        return (Math.round(m * 10) / 10.0).coerceIn(0.5, 2.5)
    }
}

/** Deadlines that don't fit in the open time left before them. */
object Risk {
    data class Late(val task: Task, val needMin: Int, val freeMin: Int, val by: LocalDate) {
        val text: String get() = "Work due by ${by.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)} needs ${Reports.dur(needMin * 60)}, and only ${Reports.dur(maxOf(freeMin, 1) * 60)} is open before then."
    }

    /** The first deadline that can't be met, or null. [free] is the open minutes on a day. */
    fun first(tasks: List<Task>, today: LocalDate, pace: Double, free: (LocalDate) -> Int): Late? {
        var need = 0; var open = 0; var upTo = today.minusDays(1)
        for (t in tasks.filter { (it.daysLeft(today) ?: -1) in 1..7 || it.daysLeft(today) == 0L }.sortedWith(compareBy<Task> { it.due }.thenBy { it.id })) {
            val due = t.due!!
            while (upTo.isBefore(due)) { upTo = upTo.plusDays(1); open += free(upTo) }
            need += Planner.sized(t, pace)
            if (need > open && t.due.isAfter(today)) return Late(t, need, open, due)
        }
        return null
    }
}
