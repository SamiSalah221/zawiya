package com.samisalah.zawiya.core

/**
 * Which of the five parts of a day each thing falls in, for looking back. Parts are 0 for Fajr to 4 for Isha. A thing with a time
 * goes by the adhan before it, and one without goes where its name says it belongs.
 */
object LookBack {
    /** [adhans] are the day’s five. Before Fajr is still the night, which is Isha’s. */
    fun part(at: Long, adhans: List<Long>): Int = adhans.indexOfLast { it <= at }.let { if (it < 0) 4 else it }

    /** The part a kept thing belongs to by what it is, or null when it could be any time. */
    fun part(item: String, seg: Seg? = Library.get(item)?.seg): Int? = when (item) {
        "adhkar-am", "duha", "s-fajr2", "s-sit", "home2" -> 0
        "qaylulah", "s-dhuhr", "s-jumuah", "s-ghusl" -> 1
        "dua-asr", "kahf" -> 2
        "s-maghrib2" -> 3
        "adhkar-pm", "witr", "s-isha2", "night", "taraweeh" -> 4
        else -> when (seg) {
            Seg.BARAKAH, Seg.MORNING -> 0
            Seg.AFTERNOON -> 1
            Seg.ASR -> 2
            Seg.MAGHRIB -> 3
            Seg.ISHA, Seg.NIGHT -> 4
            else -> null
        }
    }
}
