package com.samisalah.zawiya.core

/** One adhan, and when its notification really went out. [sent] is null when it never did. */
data class Call(val key: String, val at: Long, val sent: Long?, val jumuah: Boolean = false) {
    val label: String get() = if (jumuah) "Jumu’ah" else Prayer.entries.firstOrNull { it.id == key.substringAfter('/') }?.label ?: ""
    /** Whole minutes late, or 0 for one that came on time. */
    val late: Int get() = if (sent == null) 0 else Late.by(at, sent)
    val wrong: Boolean get() = sent == null || late > 0
}

/** Keeps track of adhans that came late or never came, so a phone that holds them back doesn't do it quietly. */
object Late {
    /** Up to here it's on time. */
    const val FINE = 2 * MIN
    /** After this it isn't sent anymore. */
    const val GONE = 10 * MIN
    private const val KEEP = 10

    fun by(at: Long, sent: Long): Int = if (sent - at > FINE) ((sent - at) / MIN).toInt() else 0

    /** What to add to an adhan that's going out late. Null when it's on time. */
    fun words(label: String, at: Long, now: Long, clock: (Long) -> String): String? =
        by(at, now).let { if (it == 0) null else t("This came {0} late. {1} came in at {2}.", Reports.plural(it, "minute"), label, clock(at)) }

    /** Adhans that are past sending. [from] is since when they were expected here, so one from before he turned them on or changed how times are worked out doesn't count. */
    fun gone(now: Long, slots: List<Slot>, from: Long): List<Slot> = slots.filter { it.adhan >= from && now - it.adhan >= GONE }.sortedBy { it.adhan }

    fun add(log: List<Call>, c: Call): List<Call> = (log.filter { it.key != c.key } + c).sortedBy { it.at }.takeLast(KEEP)

    // "2026-12-29/asr 1798582260000 1798582261000 -", one after another. The last part is j for Jumu'ah
    fun write(log: List<Call>): String = log.joinToString(";") { "${it.key} ${it.at} ${it.sent ?: "-"} ${if (it.jumuah) "j" else "-"}" }
    /** Anything it can't read is left out. */
    fun read(s: String): List<Call> = s.split(';').mapNotNull { x ->
        val f = x.split(' '); val at = f.getOrNull(1)?.toLongOrNull()
        if (f.size != 4 || at == null || (f[2] != "-" && f[2].toLongOrNull() == null)) null else Call(f[0], at, f[2].toLongOrNull(), f[3] == "j")
    }

    /** The one to tell him about on his day, if any. [said] is the last one he was told about: "day key", and "day key seen" once he's looked. One a day at most, and it stays there that day until he looks. */
    fun notice(now: Long, today: String, log: List<Call>, said: String): Call? {
        val f = said.split(' '); val day = f[0]; val key = f.getOrNull(1); val bad = log.filter { it.wrong && now - it.at < 24 * HOUR }
        if (day == today) return if (f.size > 2) null else bad.firstOrNull { it.key == key }
        val told = log.firstOrNull { it.key == key }?.at ?: 0L
        return bad.lastOrNull { it.at > told }
    }
}

/** Whether to tell him that the lock went off. */
object LockOff {
    enum class Why { /** It's switched off in the phone's settings. */ OFF, /** The switch is on, and it isn't running. */ STOPPED }
    /** One prayer time with it not running can be a phone that just started. Two in a row isn't. */
    const val TWICE = 2

    /** [had] is whether it was ever on, [gone] how many prayer times in a row it was on but not running. */
    fun why(style: Style, resting: Boolean, had: Boolean, on: Boolean, running: Boolean, gone: Int): Why? = when {
        style == Style.REMIND || resting || !had -> null
        !on -> Why.OFF
        !running && gone >= TWICE -> Why.STOPPED
        else -> null
    }
}
