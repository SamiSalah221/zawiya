import com.samisalah.zawiya.core.*
import java.time.LocalDate

/** The first time setup: who sees it, what comes next, what's behind, and that nothing closes before it ends. */
fun setupRules() {
    // who sees it
    eq(Setup.who("", 0, false, false, false), "hello", "a new phone starts at hello")
    for ((placed, lock, prayed) in listOf(Triple(true, false, false), Triple(false, true, false), Triple(false, false, true))) {
        eq(Setup.oldPerson(0, placed, lock, prayed), true, "any one sign is enough"); eq(Setup.oldPerson(2, placed, lock, prayed), false, "with a level they aren't")
        eq(Setup.who("", 0, placed, lock, prayed), "done", "an old person never sees setup")
    }
    eq(Setup.oldPerson(0, false, false, false), false, "no sign, so new")
    eq(Setup.who("", 2, false, false, false), "done", "someone with a level has been asked already")
    eq(Setup.who("firm", 2, true, true, false), "firm", "decided once, so placing yourself half way doesn't end it")
    eq(Setup.who("done", 0, false, false, false), "done", "and done stays done")

    // when nothing may close
    eq(Setup.holds("", false), false, "nothing to hold for someone never asked"); eq(Setup.holds("done", false), false, "or done")
    for (s in Step.entries.filter { it != Step.DONE }) { eq(Setup.holds(s.id, false), true, "held at ${s.id}"); eq(Setup.holds(s.id, true), false, "once ended, going back holds nothing at ${s.id}") }
    for (s in Step.entries) eq(Step.of(s.id), s, "stored by id, ${s.id}")

    // next and back, every step
    val off = SetupFacts(); val on = SetupFacts(lockOn = true); val remind = SetupFacts(reminds = true)
    val all = mapOf(
        Step.HELLO to (Step.LEVEL to null), Step.LANGS to (Step.HELLO to Step.HELLO), Step.LEVEL to (Step.PLACE to Step.HELLO), Step.PLACE to (Step.TIMES to Step.LEVEL),
        Step.CITY to (Step.TIMES to Step.PLACE), Step.TIMES to (Step.FIRM to Step.PLACE), Step.METHOD to (Step.TIMES to Step.TIMES), Step.FIRM to (Step.WHY to Step.TIMES),
        Step.WHY to (Step.HELD to Step.FIRM), Step.HELD to (Step.SWITCHON to Step.WHY), Step.SWITCHON to (Step.ALERTS to Step.HELD), Step.ALERTS to (Step.AWAKE to Step.SWITCHON),
        Step.AWAKE to (Step.NOLOCK to Step.ALERTS), Step.TRY to (Step.READY to Step.AWAKE), Step.READY to (Step.DONE to Step.TRY), Step.NOLOCK to (Step.DONE to Step.WHY), Step.DONE to (Step.DONE to null))
    eq(all.keys, Step.entries.toSet(), "every step is here")
    for ((s, w) in all) { eq(Setup.next(s, off), w.first, "after ${s.id}"); eq(Setup.back(s, off), w.second, "behind ${s.id}") }
    eq(Setup.next(Step.FIRM, on), Step.ALERTS, "the switch is on already"); eq(Setup.next(Step.FIRM, remind), Step.ALERTS, "only a reminder needs no switch")
    eq(Setup.next(Step.AWAKE, on), Step.TRY, "everyone with the lock sees the test"); eq(Setup.next(Step.AWAKE, SetupFacts(lockOn = true, reminds = true)), Step.NOLOCK, "a reminder has nothing to test")
    eq(Setup.back(Step.ALERTS, on), Step.FIRM, "no going back to a switch that's on"); eq(Setup.back(Step.ALERTS, remind), Step.FIRM, "or one that isn't needed")
    eq(Setup.back(Step.NOLOCK, remind), Step.AWAKE, "back from the reminder ending")
    // Back ends at hello from anywhere, for any phone
    for (f in listOf(off, on, remind)) for (s in Step.entries) { var x: Step? = s; var n = 0; while (x != null && n < 20) { x = Setup.back(x, f); n++ }; eq(x, null, "back from ${s.id} ends") }
    // refusing everything still ends
    var x = Step.HELLO; var n = 0; while (x != Step.DONE && n < 20) { x = if (x in setOf(Step.WHY, Step.HELD, Step.SWITCHON)) Step.NOLOCK else Setup.next(x, off); n++ }; eq(x, Step.DONE, "saying no all the way still ends")

    // coming back from Android's pages
    eq(Setup.returned(Step.WHY, Setup.ACCESS, off), Step.HELD, "back with the lock off gets the help")
    eq(Setup.returned(Step.HELD, Setup.INFO, off), Step.SWITCHON, "then the switch")
    eq(Setup.returned(Step.SWITCHON, Setup.ACCESS, off), Step.SWITCHON, "still off stays")
    for (s in listOf(Step.WHY, Step.HELD, Step.SWITCHON)) eq(Setup.returned(s, "", on), Step.ALERTS, "it's on, so go on from ${s.id}")
    eq(Setup.returned(Step.WHY, "", off), Step.WHY, "not having left changes nothing")
    eq(Setup.returned(Step.AWAKE, Setup.BATTERY, on), Step.TRY, "after the battery question"); eq(Setup.returned(Step.TRY, Setup.ACCESS, on), Step.TRY, "turning it off and on stays at the test")
    eq(Setup.settle(Step.FIRM, SetupFacts(placed = false)), Step.PLACE, "no place, so ask again"); eq(Setup.settle(Step.LEVEL, SetupFacts(placed = false)), Step.LEVEL, "before the place nothing is missing")
    eq(Setup.settle(Step.READY, off), Step.NOLOCK, "it doesn't say ready with the lock off"); eq(Setup.settle(Step.READY, on), Step.READY, "and does with it on")

    var last = 0f
    for (s in listOf(Step.HELLO, Step.LEVEL, Step.PLACE, Step.TIMES, Step.FIRM, Step.WHY, Step.HELD, Step.SWITCHON, Step.ALERTS, Step.AWAKE, Step.TRY, Step.READY)) { val v = Setup.share(s); eq(v > last && v <= 1f, true, "the bar grows at ${s.id}"); last = v }
    eq(last, 1f, "and ends full")

    // levels
    eq(Setup.start(1, 0), Start(Style.GENTLE, 10, false), "new to Islam: gentle at 10, no oath")
    eq(Setup.start(2, 1), Start(Style.FULL, 10, true), "a mistaken tap on level 1 is undone")
    eq(Setup.start(3, 0), null, "otherwise nothing changes"); eq(Setup.start(4, 2), null, "nothing")

    // telling them it isn't finished
    eq(Setup.tellAt(true, false, 5 * HOUR), 29 * HOUR, "a day after they last moved"); eq(Setup.tellAt(true, true, 5 * HOUR), null, "once")
    eq(Setup.tellAt(false, false, 5 * HOUR), null, "not once setup is over"); eq(Setup.tellAt(true, false, 0), null, "and not before they began")

    // the lock's first time ever
    eq(Setup.firstClose(true, false, false), true, "on for the first time, days after setup")
    eq(Setup.firstClose(true, true, false), false, "off and on again skips nothing")
    eq(Setup.firstClose(false, false, false), false, "not for someone who never had a setup, or is still in it")
    eq(Setup.firstClose(true, false, true), false, "only reminding closes nothing, so its first time is still to come")

    // a copy put back on hello
    eq(Setup.brought(off), Step.WHY, "the switch is next"); eq(Setup.brought(on), Step.ALERTS, "it's on already"); eq(Setup.brought(remind), Step.ALERTS, "a reminder needs none")
    eq(Setup.brought(SetupFacts(placed = false)), Step.PLACE, "a copy with no place asks for one")

    // the last screen
    val d = LocalDate.parse("2026-12-29"); val h = HOUR
    fun slot(p: Prayer, at: Long, ends: Long, day: LocalDate = d) = Slot(day, p, at, emptyList(), ends)
    val slots = listOf(slot(Prayer.DHUHR, 12 * h, 15 * h), slot(Prayer.ASR, 15 * h, 18 * h), slot(Prayer.MAGHRIB, 18 * h, 19 * h))
    val r = Setup.ready(16 * h, slots, emptyMap(), Rules(), Style.FULL)!!
    eq(r.next.prayer to r.on?.prayer, Prayer.MAGHRIB to Prayer.ASR, "Asr is on, so it starts with Maghrib"); eq(r.at, 18 * h, "at its adhan")
    for (style in Style.entries) {
        val how = How(style)
        eq(Closes.evaluate(r.at - MIN, slots, emptyMap(), Rules(), 16 * h, how).gate.locked, false, "open until then, ${style.id}")
        if (style != Style.REMIND) eq(Closes.evaluate(r.at, slots, emptyMap(), Rules(), 16 * h, how).gate.locked, true, "and closed at it, ${style.id}")
    }
    eq(Setup.ready(16 * h, slots, emptyMap(), Rules(), Style.FULL, 13 * h)!!.next.prayer, Prayer.ASR, "counting from before it came in, the one that's on is the one")
    eq(Setup.ready(5 * h, slots, emptyMap(), Rules(), Style.FULL)!!.on, null, "nothing on before the first"); eq(Setup.ready(20 * h, slots, emptyMap(), Rules(), Style.FULL), null, "no more known")
}
