package com.samisalah.zawiya.core

/** One screen of the first time setup. Which one someone is on is stored by its id, so leaving the app resumes there. */
enum class Step(val id: String) {
    HELLO("hello"), LANGS("langs"), LEVEL("level"), PLACE("place"), CITY("city"), TIMES("times"), METHOD("method"), FIRM("firm"),
    WHY("why"), HELD("held"), SWITCHON("switchon"), ALERTS("alerts"), AWAKE("awake"), TRY("try"), READY("ready"), NOLOCK("nolock"), DONE("done");

    companion object { fun of(id: String): Step? = entries.firstOrNull { it.id == id } }
}

/** What's true on the phone right now that changes which screen comes next. */
data class SetupFacts(val lockOn: Boolean = false, val reminds: Boolean = false, val placed: Boolean = true)

/** What the last screen says: the next time the phone closes, its prayer, and the prayer that's on now if one is. */
data class Ready(val at: Long, val next: Slot, val on: Slot?)

/** What a level starts someone with. */
data class Start(val style: Style, val minutes: Int, val wallahi: Boolean)

/** The order of the first time setup. Pure, so every step has a rule test. */
object Setup {
    /** Android's page for the switch, this app's own page, and the battery question. Kept while they're away, to know where they've been. */
    const val ACCESS = "access"
    const val INFO = "info"
    const val BATTERY = "battery"

    /** The line from hello to ready, for the little bar at the top. */
    private val line = listOf(Step.HELLO, Step.LEVEL, Step.PLACE, Step.TIMES, Step.FIRM, Step.WHY, Step.HELD, Step.SWITCHON, Step.ALERTS, Step.AWAKE, Step.TRY, Step.READY)
    private val switch = setOf(Step.WHY, Step.HELD, Step.SWITCHON)

    /** Someone who had Zawiya before there were levels and a setup: no level, and they placed themselves, had the lock on, or saved a prayer. */
    fun oldPerson(level: Int, placed: Boolean, lockWas: Boolean, prayed: Boolean): Boolean = level == 0 && (placed || lockWas || prayed)

    /** Decided once on each phone and then stored. An old person never sees setup, and neither does anyone who already has a level. */
    fun who(stored: String, level: Int, placed: Boolean, lockWas: Boolean, prayed: Boolean): String = when {
        stored.isNotEmpty() -> stored
        level != 0 || oldPerson(level, placed, lockWas, prayed) -> Step.DONE.id
        else -> Step.HELLO.id
    }

    /** Whether nothing may close yet. It ends on reaching a last screen, so leaving the app there doesn't leave the phone open for good. */
    fun holds(stored: String, ended: Boolean): Boolean = stored.isNotEmpty() && stored != Step.DONE.id && !ended

    fun next(at: Step, f: SetupFacts): Step = when (at) {
        Step.HELLO -> Step.LEVEL
        Step.LANGS -> Step.HELLO
        Step.LEVEL -> Step.PLACE
        Step.PLACE, Step.CITY -> Step.TIMES
        Step.TIMES -> Step.FIRM
        Step.METHOD -> Step.TIMES
        Step.FIRM -> if (f.reminds || f.lockOn) Step.ALERTS else Step.WHY
        Step.WHY -> Step.HELD
        Step.HELD -> Step.SWITCHON
        Step.SWITCHON -> Step.ALERTS
        Step.ALERTS -> Step.AWAKE
        Step.AWAKE -> if (f.lockOn && !f.reminds) Step.TRY else Step.NOLOCK
        Step.TRY -> Step.READY
        Step.READY, Step.NOLOCK, Step.DONE -> Step.DONE
    }

    /** Null on the first screen, where Back leaves the app. */
    fun back(at: Step, f: SetupFacts): Step? = when (at) {
        Step.HELLO, Step.DONE -> null
        Step.LANGS, Step.LEVEL -> Step.HELLO
        Step.PLACE -> Step.LEVEL
        Step.CITY, Step.TIMES -> Step.PLACE
        Step.METHOD, Step.FIRM -> Step.TIMES
        Step.WHY -> Step.FIRM
        Step.HELD -> Step.WHY
        Step.SWITCHON -> Step.HELD
        Step.ALERTS -> if (f.reminds || f.lockOn) Step.FIRM else Step.SWITCHON
        Step.AWAKE -> Step.ALERTS
        Step.TRY -> Step.AWAKE
        Step.READY -> Step.TRY
        Step.NOLOCK -> if (f.reminds) Step.AWAKE else Step.WHY
    }

    /** Where a stored step lands, when what's on the phone has changed under it. */
    fun settle(at: Step, f: SetupFacts): Step = when {
        at in switch && (f.lockOn || f.reminds) -> Step.ALERTS
        !f.placed && at.ordinal >= Step.TIMES.ordinal && at != Step.DONE -> Step.PLACE
        at == Step.READY && (!f.lockOn || f.reminds) -> Step.NOLOCK
        else -> at
    }

    /** Back in Zawiya after one of Android's own pages. */
    fun returned(at: Step, went: String, f: SetupFacts): Step = when {
        at in switch && f.lockOn -> Step.ALERTS
        went == ACCESS && at == Step.WHY -> Step.HELD
        went == INFO && at == Step.HELD -> Step.SWITCHON
        went == BATTERY && at == Step.AWAKE -> next(at, f)
        else -> settle(at, f)
    }

    /** How full the little bar is. */
    fun share(at: Step): Float {
        val on = when (at) { Step.LANGS -> Step.HELLO; Step.CITY -> Step.PLACE; Step.METHOD -> Step.TIMES; Step.NOLOCK, Step.DONE -> Step.READY; else -> at }
        return (line.indexOf(on) + 1f) / line.size
    }

    /** Someone new to Islam starts gentle and without the oath. Going back to another level puts both back. Null leaves things as they are. */
    fun start(level: Int, before: Int): Start? = when {
        level == Stage.NEW.n -> Start(Style.GENTLE, Closes.USUAL, false)
        before == Stage.NEW.n -> Start(Style.FULL, Closes.USUAL, true)
        else -> null
    }

    /** When to say setup isn't finished: a day after they last moved in it, once. Null when there's nothing to say. */
    fun tellAt(held: Boolean, told: Boolean, since: Long): Long? = if (held && !told && since > 0) since + 24 * HOUR else null

    /**
     * The first time ever the lock is on to close this phone, after a setup that ended without it. It starts with the next prayer.
     * Only once, so turning it off and on again never skips one. Someone who was here before there was a setup never counts.
     */
    fun firstClose(ended: Boolean, closedBefore: Boolean, reminds: Boolean): Boolean = ended && !closedBefore && !reminds

    /** Where a copy put back on hello goes on: only what this phone still needs. */
    fun brought(f: SetupFacts): Step = if (!f.placed) Step.PLACE else next(Step.FIRM, f)

    /** The same question the lock will ask, counting from [from], so the last screen can't disagree with it. */
    fun ready(now: Long, slots: List<Slot>, recs: Map<String, Rec>, rules: Rules, style: Style, from: Long = now): Ready? {
        val g = GateKeeper.evaluate(now, slots, recs, rules, from).gate
        val s = g.slot ?: (g as? Gate.Open)?.next ?: return null
        // the gentle way only asks before the adhan, and closes at it
        val at = if (style == Style.GENTLE && !s.jumuah) s.adhan else s.opensAt(rules.leadMin)
        val on = slots.filter { now >= it.adhan && now < it.ends && recs[it.key]?.doneAt == null }.maxByOrNull { it.adhan }
        return Ready(maxOf(now, at), s, on?.takeIf { it.key != s.key })
    }
}
