package com.samisalah.zawiya.core

/** Hourly "do you have wudu?". Quiet while asleep and while the last yes is fresh. */
object WuduPolicy {
    /** Time of the next question, never in the past. */
    fun nextAsk(now: Long, everyMin: Int, lastAnswer: Long, nightFrom: Long, fajr: Long): Long {
        val due = maxOf(now, lastAnswer + everyMin * MIN)
        return if (due >= nightFrom && due < fajr) fajr else due
    }
}
