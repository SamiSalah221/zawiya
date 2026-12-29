package com.samisalah.zawiya.core

enum class Kind(val id: String, val label: String, val budgetMin: Int) {
    SCROLL("scroll", "Doom scrolling", 0),
    TEXT("text", "Texting someone", 10),
    WORK("work", "Work or study", 25),
    POST("post", "Posting for a project", 20),
    LOOKUP("lookup", "Looking something up", 10);

    companion object { fun of(id: String) = entries.first { it.id == id } }
}

data class Session(val kind: Kind, val who: String?, val pkg: String, val at: Long, val secs: Int)

data class Person(val name: String, val times: Int, val secs: Int)

data class DayReport(
    val totalSecs: Int,
    val apps: List<Pair<String, Int>>,
    val kinds: List<Pair<Kind, Int>>,
    val people: List<Person>,
    /** Seconds in feed apps that weren't texting, work or posting. */
    val lostSecs: Int,
    val instead: List<String>,
)

object Reports {
    fun build(usage: Map<String, Int>, sessions: List<Session>, feeds: Set<String>): DayReport {
        val people = sessions.filter { it.kind == Kind.TEXT && !it.who.isNullOrBlank() }
            .groupBy { it.who!!.trim().lowercase() }
            .map { (_, l) -> Person(l.last().who!!.trim(), l.size, l.sumOf { it.secs }) }
            .sortedWith(compareByDescending<Person> { it.times }.thenByDescending { it.secs })
        val kinds = sessions.groupBy { it.kind }.map { (k, l) -> k to l.sumOf { it.secs } }.sortedByDescending { it.second }
        val feedSecs = usage.filterKeys { it in feeds }.values.sum()
        val useful = sessions.filter { it.pkg in feeds && it.kind != Kind.SCROLL && it.kind != Kind.LOOKUP }.sumOf { it.secs }
        val lost = (feedSecs - useful).coerceAtLeast(0)
        return DayReport(usage.values.sum(), usage.toList().sortedByDescending { it.second }, kinds, people, lost, instead(lost))
    }

    /** What the lost time could have gone to. Rough: 5 min a make up prayer, 2 min a page. */
    fun instead(secs: Int, makeUps: Boolean = true): List<String> {
        val m = secs / 60
        val out = ArrayList<String>()
        if (m >= 5 && makeUps) out += plural(m / 5, "make up prayer")
        if (m >= 2) out += t("{0} of Quran", plural(m / 2, "page"))
        if (m >= 25) out += plural(m / 25, "focused work block")
        return out
    }

    fun plural(n: Int, w: String) = Words.count(n, w)

    fun dur(secs: Int): String {
        val m = (secs + 30) / 60
        return when {
            secs in 1..59 -> t("under 1 min")
            m < 60 -> t("{0} min", m)
            m % 60 == 0 -> t("{0} h", m / 60)
            else -> t("{0} h {1} min", m / 60, m % 60)
        }
    }
}
