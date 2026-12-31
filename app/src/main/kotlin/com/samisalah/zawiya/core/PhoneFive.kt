package com.samisalah.zawiya.core

/** The phone is counted in eight parts of a day. This folds them into the five the day is shown in. */
object PhoneFive {
    /** Which of the eight each of the five holds: Fajr takes the morning, Dhuhr takes noon, Isha takes the late hours. */
    val PARTS = listOf(listOf(0, 1), listOf(2, 3), listOf(4), listOf(5), listOf(6, 7))

    fun fold(eight: List<Int>): List<Int> = PARTS.map { p -> p.sumOf { eight.getOrElse(it) { 0 } } }

    /** Whole minutes for each, which add up to the whole in minutes. [most] is as far as each may go. */
    fun minutes(secs: List<Int>, most: List<Int>? = null): List<Int> {
        val out = secs.mapIndexed { i, s -> minOf(s / 60, most?.get(i) ?: Int.MAX_VALUE) }.toMutableList()
        var left = (secs.sum() + 30) / 60 - out.sum()
        // the ones closest to their next minute get it first
        val order = secs.indices.sortedByDescending { secs[it] % 60 }
        while (left > 0) {
            val room = order.filter { most == null || out[it] < most[it] }
            if (room.isEmpty()) break
            for (i in room) { if (left == 0) break; out[i]++; left-- }
        }
        return out
    }
}
