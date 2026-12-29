package com.samisalah.zawiya.core

/** Reaching a masjid someone saved around a prayer's time, and leaving it. Where they are and what time it is go in, and what to do about it comes out. */
object Arrive {
    /** Minutes before iqamah that it starts to look, minutes after it that it stops, and how early it starts for a khutbah. */
    const val BEFORE = 45; const val AFTER = 30; const val KHUTBAH = 60

    /** Bukhari 444, and the same words in Muslim 714. Cut from the hadith-api database by a script. */
    val two = Saying("إِذَا دَخَلَ أَحَدُكُمُ الْمَسْجِدَ فَلْيَرْكَعْ رَكْعَتَيْنِ قَبْلَ أَنْ يَجْلِسَ", "When one of you enters the masjid, let him pray two rakat before he sits.", "Bukhari 444, Muslim 714")

    /** A prayer they could be at the masjid for right now. [at] is its iqamah, or the khutbah. */
    data class Near(val slot: Slot, val at: Long, val from: Long, val to: Long)

    private fun all(slots: List<Slot>, recs: Map<String, Rec>): List<Near> = slots.filter { recs[it.key]?.doneAt == null }
        .flatMap { s -> s.iqamahs.map { Near(s, it, it - (if (s.jumuah) KHUTBAH else BEFORE) * MIN, it + AFTER * MIN) } }

    /** The prayer whose time at the masjid it is. With more than one khutbah it's the one they said, or the closest. */
    fun near(now: Long, slots: List<Slot>, recs: Map<String, Rec>): Near? =
        all(slots, recs).filter { now in it.from..it.to }.minWithOrNull(compareBy({ recs[it.slot.key]?.iqamah != it.at }, { Math.abs(it.at - now) }))

    /** When it's worth looking again, once none of them is near. */
    fun next(now: Long, slots: List<Slot>, recs: Map<String, Rec>): Long? = all(slots, recs).map { it.from }.filter { it > now }.minOrNull()

    /** Minutes from one look to the next. Around a prayer it's 5, and up to 15 for someone too far off to be there sooner. The rest of the day it's the hour it always was. */
    fun pace(near: Boolean, there: Visit?, metres: Float?): Int = when {
        there != null -> if (there.out != 0L) 2 else 5
        !near -> 60
        else -> ((metres ?: 0f) / 1000).toInt().coerceIn(5, 15)
    }

    /** One look at where they are, against the closest masjid. */
    data class Fix(val masjid: String, val metres: Float, val radius: Int, val accuracy: Float) {
        /** The same reach that has always opened the phone. */
        val inside: Boolean get() = metres <= radius + minOf(accuracy, 50f)
        /** Out, even if the fix is off by as much as it says. */
        val outside: Boolean get() = !inside && metres - accuracy > radius
        val gone: Boolean get() = outside && metres - accuracy > radius + 150
    }

    /**
     * Being at the masjid for one prayer. It never lasts past [until], whatever the phone can tell. [came] is false for someone who was already there,
     * like a neighbor whose home is within its reach, so they aren't greeted every time. [hushed] is true once the phone was made quiet for it, so it's
     * done once and never against what they choose after. [out] is a first look that put them outside, and [left] when they went.
     */
    data class Visit(val key: String, val at: Long, val jumuah: Boolean, val since: Long, val until: Long, val came: Boolean, val hushed: Boolean = false, val out: Long = 0, val left: Long = 0, val masjid: String = "") {
        fun on(now: Long): Boolean = left == 0L && now >= since - 5 * MIN && now < until
        fun pack(): String = listOf(key, at, jumuah, since, until, came, hushed, out, left, masjid).joinToString("|")
        companion object {
            fun of(s: String): Visit? {
                val f = s.split("|", limit = 10); if (f.size < 10) return null
                return Visit(f[0], f[1].toLongOrNull() ?: return null, f[2] == "true", f[3].toLongOrNull() ?: return null, f[4].toLongOrNull() ?: return null, f[5] == "true", f[6] == "true", f[7].toLongOrNull() ?: 0, f[8].toLongOrNull() ?: 0, f[9])
            }
        }
    }

    sealed interface Step {
        data object None : Step
        data class Came(val v: Visit) : Step
        /** Still there when the next prayer's time came around. */
        data class Stayed(val v: Visit) : Step
        data class Still(val v: Visit) : Step
        data class Left(val v: Visit) : Step
    }

    /** The longest a phone stays quiet, in minutes. [night] is Isha in Ramadan, when taraweeh follows it. */
    fun limit(jumuah: Boolean, night: Boolean): Int = if (night) 150 else if (jumuah) 120 else 90

    /** [was] is the last visit, [wasIn] whether the look before this one had them inside. */
    fun step(now: Long, fix: Fix, was: Visit?, wasIn: Boolean, near: Near?, night: Boolean = false): Step {
        fun visit(n: Near, came: Boolean) = Visit(n.slot.key, n.at, n.slot.jumuah, now, now + limit(n.slot.jumuah, night) * MIN, came, masjid = fix.masjid)
        if (was != null && was.on(now)) return when {
            // one look can be wrong, so it takes a second one unless they're well away
            fix.gone || fix.outside && was.out != 0L -> Step.Left(was.copy(left = now))
            fix.outside -> Step.Still(was.copy(out = now))
            near != null && near.slot.key != was.key -> Step.Stayed(visit(near, was.came))
            else -> Step.Still(if (fix.inside) was.copy(out = 0) else was)
        }
        return if (fix.inside && near != null) Step.Came(visit(near, !wasIn)) else Step.None
    }
}

/** What the phone was like before it went quiet, written down first so the sound always has a way back. [was] and [set] are Android's own numbers for Do Not Disturb. */
data class Hush(val was: Int, val set: Int, val at: Long, val until: Long, /** Time since the phone was started, which nobody can change. */ val ticks: Long) {
    fun pack(): String = listOf(was, set, at, until, ticks).joinToString("|")

    /** Whether it's been long enough, by the clock or by the time since the phone started. A clock that went back or a phone that was restarted counts too. */
    fun over(now: Long, ticks: Long): Boolean = now >= until || now < at - 5 * MIN || ticks < this.ticks || ticks - this.ticks >= until - at

    /**
     * What to set to put it back, or null to leave it alone. [own] is true on Android 15 and later, where an app only turns its own quiet on and off and
     * can't touch the person's. Before that, anything other than what Zawiya set means they changed it themselves.
     */
    fun back(filter: Int, own: Boolean): Int? = if (own) ALL else if (filter == set) was else null

    /** True when someone changed the sound themselves since. The first seconds don't count, while Android is still catching up. */
    fun theirs(filter: Int, now: Long): Boolean = filter != set && now - at > 10_000

    companion object {
        const val ALL = 1; const val PRIORITY = 2
        fun of(s: String): Hush? = s.split('|').mapNotNull { it.toLongOrNull() }.takeIf { it.size == 5 }?.let { Hush(it[0].toInt(), it[1].toInt(), it[2], it[3], it[4]) }
        /** Whether to make it quiet at all. A phone that already is stays as the person left it. */
        fun may(filter: Int, own: Boolean): Boolean = own || filter == ALL
    }
}

/** The adhan as a sound, and the word before iqamah. Neither changes the lock or the prayer. */
object Adhans {
    fun next(now: Long, slots: List<Slot>): Slot? = slots.filter { it.adhan > now }.minByOrNull { it.adhan }

    /** [skip] is the key of the one adhan someone asked not to hear. */
    fun sounds(s: Slot, skip: String): Boolean = s.key != skip

    /**
     * When to say that iqamah is close, or null when there's nothing to say: no iqamah, prayed already, there already, or praying at home. When iqamah is that
     * close to the adhan, as at Maghrib, the adhan says it, unless [adhan] is false and it won't.
     */
    fun iqamah(s: Slot, r: Rec?, min: Int, adhan: Boolean): Long? {
        if (min <= 0 || s.iqamahs.isEmpty() || r != null && (r.doneAt != null || r.arrivedAt != null || r.plan == Plan.HOME || r.plan == Plan.LATER)) return null
        val at = (r?.iqamah ?: s.iqamahs.first()) - min * MIN
        return if (s.jumuah || at > s.adhan) at else if (adhan) null else s.adhan
    }
}
