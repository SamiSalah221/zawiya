package com.samisalah.zawiya.core

/** When to bring up the adhkar after a prayer. At home that's the moment he says he prayed. At the masjid it's a while after iqamah, once the prayer is over. */
object Following {
    /** Minutes after iqamah to choose from, and where it starts. */
    val WAITS = listOf(10, 12, 15, 20)
    const val WAIT = 12
    /** How long after that it's still worth asking. */
    const val LASTS = 40

    /** [masjid] is true when the time was worked out from the iqamah, and false when he said himself that he prayed. */
    data class Due(val slot: Slot, val at: Long, val masjid: Boolean) { val until: Long get() = at + LASTS * MIN }

    /** [came] is when the phone noticed him at the masjid for this prayer, for whoever never said he was going. */
    fun due(s: Slot, r: Rec?, wait: Int, came: Long? = null): Due? {
        val iq = r?.iqamah ?: s.iqamahs.firstOrNull() ?: s.adhan
        val there = r?.arrivedAt ?: came.takeIf { r?.doneAt == null }
        return when {
            r?.how == "missed" || r?.how == "excused" -> null
            // a khutbah comes first on Friday, and the prayer after it
            there != null -> Due(s, if (s.jumuah) iq + Khutbah.AFTER * MIN else maxOf(iq, there) + wait * MIN, true)
            r?.doneAt == null -> null
            // filling in an old prayer hours later isn't the moment for it
            r.how == "mosque" -> Due(s, r.doneAt, false).takeIf { r.doneAt <= iq + (if (s.jumuah) Khutbah.AFTER + LASTS else LASTS) * MIN }
            r.how == "home" -> Due(s, r.doneAt, false).takeIf { r.doneAt < s.ends }
            else -> Due(s, r.doneAt, false)
        }
    }

    /** The one to ask about now. [since] is the last time it was answered. Two prayers said together are asked about once. */
    fun now(now: Long, all: List<Due>, since: Long): Due? = all.filter { it.at in (since + 1)..now && now < it.until }.maxByOrNull { it.slot.adhan }

    fun next(now: Long, all: List<Due>, since: Long): Due? = all.filter { it.at > now && it.at > since }.minByOrNull { it.at }
}
