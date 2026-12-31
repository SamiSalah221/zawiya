package com.samisalah.zawiya.core

/** What stands in front on the first screen, the two behind it, and the words when there is nothing. */
data class Front(val first: Front.Thing?, val more: List<Front.Thing>, val end: Front.End?) {
    /** Strongest first. */
    enum class Kind { WARNING, PRAYER, DAY, DUE, TODO }

    /** Why something is wrong, the lock first. A warning with none of these comes after them. */
    enum class Warning { LOCK_OFF, PERMISSION, ADHAN }

    /**
     * One thing that could stand in front. [at] puts things of a kind in time order, and none goes last. [prayer] is anything about
     * praying or that says so. [travel] is the travel note, and [opened] is whether it has been opened on this trip.
     */
    data class Thing(val id: String, val kind: Kind, val at: Long = Long.MAX_VALUE, val warning: Warning? = null,
        val prayer: Boolean = false, val learning: Boolean = false, val travel: Boolean = false, val opened: Boolean = false)

    /** [until] is missing on days without prayer. Both are already in the person's language. */
    data class End(val until: String?, val words: String)

    /**
     * The moment it is. [next] is the English name of the next prayer. [jumuah] is Friday before Jumu’ah. [night] is from after
     * Isha until Fajr. [rest] is a day without prayer. [level] is 1 to 4, and 0 for someone who hasn't picked.
     */
    data class Now(val next: String, val level: Int = 0, val rest: Boolean = false, val jumuah: Boolean = false, val night: Boolean = false)

    companion object {
        fun pick(all: List<Thing>, now: Now): Front {
            val may = all.distinctBy { it.id }
                // the lock and the adhan are about prayer whoever made the card
                .filterNot { now.rest && (it.prayer || it.kind == Kind.PRAYER || it.warning == Warning.LOCK_OFF || it.warning == Warning.ADHAN) }
                .filter { now.level != 1 || it.kind == Kind.WARNING || it.kind == Kind.PRAYER || it.learning }
                .sortedWith(compareBy<Thing>({ it.kind }, { if (it.kind == Kind.WARNING) it.warning?.ordinal ?: Warning.entries.size else 0 }, { it.at }))
            val warnings = may.filter { it.kind == Kind.WARNING }
            var rest = may.filter { it.kind != Kind.WARNING }
            val due = rest.firstOrNull { it.kind == Kind.PRAYER && it.prayer }
            // Travel not yet opened leads everything but a warning and a prayer that is due. Once opened it waits at the back.
            val trip = rest.firstOrNull { it.travel }
            if (trip != null) {
                rest = rest.filter { it !== trip }
                rest = if (!trip.opened) { val due = rest.takeWhile { it.kind == Kind.PRAYER }; due + trip + rest.drop(due.size) }
                    else rest.take(maxOf(2 - warnings.size, 0)) + trip
            }
            var three = (warnings + rest).take(3)
            // a prayer that is due always has one of the three places, however much is wrong
            if (due != null && due !in three) three = three.take(2) + due
            return Front(three.firstOrNull(), three.drop(1), if (three.isEmpty()) end(now) else null)
        }

        fun end(now: Now): End = when {
            now.rest -> End(null, t("Rest, or read a little"))
            now.night -> End(t("Nothing until {0}", "Fajr"), t("Sleep well"))
            now.jumuah -> End(t("Nothing until {0}", "Jumu’ah"), t("Rest, or read a little"))
            else -> End(t("Nothing until {0}", now.next), t("Rest, or read a little"))
        }
    }
}
