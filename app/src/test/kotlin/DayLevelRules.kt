import com.samisalah.zawiya.core.*
import java.time.LocalDate

/** What a level does to someone's Zawiya: whoever was here keeps everything, and whoever is new sees only their level. */
fun dayLevelRules() {
    for (f in Levels.all) {
        val x = Explains.of(f.id); n++; check(x != null) { "${f.id} doesn't say what it does. Add it to core/Explain.kt" }
        check(x.what.isNotEmpty() && x.next.isNotEmpty()) { "${f.id} needs what it does and what happens next" }
    }

    eq(DayLevels.usedBeforeLevels(0, emptyMap(), false), false, "a new phone")
    eq(listOf(mapOf("lat" to "33.4"), mapOf("lockWas" to false), mapOf("masajid" to "[{}]")).map { DayLevels.usedBeforeLevels(0, it, false) }, listOf(true, true, true), "placed or locked before")
    eq(DayLevels.usedBeforeLevels(0, emptyMap(), true), true, "a saved prayer"); eq(DayLevels.usedBeforeLevels(2, mapOf("lat" to "1"), true), false, "a level was picked")

    // someone on 0.5.3 with a mix: a few things turned on, a few off, most never touched
    val mine = mapOf<String, Any?>("lat" to "33.4", "lockWas" to true, "fridayOn" to true, "nudges" to false, "momentsOn" to true, "quietOn" to true,
        "standOn" to true, "minimums" to """[{"id":"adhkar-am"},{"id":"tilawah"}]""", "reelsOff" to true, "duas" to "[{}]", "quran-page" to "41", "homeUrl" to "http://x", "strict" to true)
    val stored = DayLevels.DEFAULTS.filterKeys { it !in mine } + mine
    val had = DayLevels.had(stored, setOf("witr", "kahf"), setOf("task", "qada", "reflection", "session"), true)
    val on = listOf("friday", "khutbah", "ramadan", "sunnah", "s-fajr2", "s-dhuhr", "s-maghrib2", "s-isha2", "witr", "duha", "night", "fasting", "taraweeh",
        "wudu", "ask", "report", "adhkar", "after", "atmasjid", "sleep", "open-time", "habits", "quran", "dhikr", "duas", "stand", "closed", "lights", "strict",
        "tasks", "makeups", "lookback", "calendars")
    eq(on.filter { it !in had }, emptyList(), "everything that was on is found")
    eq(on.filter { !DayLevels.shows(it, 2, had) }, emptyList(), "and every bit of it is still in view at level 2")
    for (l in 1..4) eq(on.filter { !DayLevels.shows(it, l, had) }, emptyList(), "nothing lost at level $l")
    eq(on.filter { !DayLevels.shows(it, 0, emptySet()) }, emptyList(), "and nothing without a pick")
    eq("nudges" in had, false, "what they switched off stays theirs to switch")
    eq(DayLevels.simple(2, { DayLevels.shows(it, 2, had) }, false), false, "their day stays their day")

    // a new person at level 1
    val above = Levels.all.filter { it.level != Stage.NEW && !it.always }.map { it.id }
    eq(above.filter { DayLevels.shows(it, 1, emptySet()) }, emptyList(), "a new person sees nothing above level 1")
    eq(Levels.all.filter { it.always }.filter { !DayLevels.shows(it.id, 1, emptySet()) }, emptyList(), "and everything that's never hidden")
    eq(DayLevels.simple(1, { DayLevels.shows(it, 1, emptySet()) }, false), true, "their day is the five prayers")
    eq(DayLevels.simple(2, { DayLevels.shows(it, 2, emptySet()) }, false), true, "and so is level 2's")
    eq(DayLevels.simple(2, { DayLevels.shows(it, 2, emptySet()) }, true), false, "with calendars it has more on it")
    eq(DayLevels.simple(3, { true }, false) || DayLevels.simple(0, { false }, false), false, "3, 4 and no level keep the whole day")
    eq(DayLevels.shows("learn-page-nobody-listed", 1, emptySet()), true, "what isn't on the list is never hidden")

    val more = DayLevels.more(1, emptySet(), false).map { it.id }
    eq(more.filter { DayLevels.shows(it, 1, emptySet()) }, emptyList(), "More lists only what's out of the way")
    eq(listOf("sunnah", "adhkar", "tasks").filter { it !in more }, emptyList(), "the things someone might want")
    eq(more.filter { it in listOf("unload", "witr", "after", "khatmah") }, emptyList(), "not what comes with something else")
    eq(DayLevels.more(4, emptySet(), false).map { it.id }, emptyList(), "nothing is out of the way at 4"); eq(DayLevels.more(0, emptySet(), false), emptyList(), "or with no level")
    eq(DayLevels.opens("sunnah").containsAll(listOf("witr", "s-fajr2", "duha")), true, "the sunnahs come together"); eq(DayLevels.opens("quran"), setOf("quran"), "one at a time otherwise")
    eq(listOf("witr", "fast", "s-ghusl", "s-sit").map(DayLevels::row), listOf("witr", "fasting", "friday", "sunnah"), "rows beside the prayers")

    // asking whoever was here before
    val h = 3_600_000L
    fun ask(old: Boolean = true, level: Int = 0, asks: Int = 0, at: Long = 0, now: Long = 100 * h, closed: Boolean = false, busy: Boolean = false) = DayLevels.mayAsk(old, level, asks, at, now, closed, busy)
    eq(listOf(ask(), ask(old = false), ask(level = 2), ask(closed = true), ask(busy = true)), listOf(true, false, false, false, false), "once, and at a good moment")
    eq(listOf(ask(asks = 1, at = 99 * h), ask(asks = 1, at = 90 * h), ask(asks = 2, at = 0)), listOf(false, true, false), "once more later, then never")
    val t = 1_000 * h
    val slot = Slot(LocalDate.parse("2026-12-29"), Prayer.ASR, t, listOf(t + h / 2), t + 3 * h)
    eq(listOf(t - h, t - h / 12, t + h / 2, t + 2 * h).map { DayLevels.busy(listOf(slot), emptyMap(), it) }, listOf(false, true, true, false), "not around a prayer")
    eq(DayLevels.busy(listOf(slot), mapOf(slot.key to Rec(doneAt = t, how = "home")), t + h / 2), false, "and fine once it's prayed")

    val today = LocalDate.parse("2026-12-29")
    val days = DayLevels.past(mapOf("2026-12-28/fajr" to Rec(how = "home"), "2026-12-28/asr" to Rec(), "2026-12-29/fajr" to Rec(how = "home")), mapOf("witr" to setOf("2026-12-28")), today)
    eq(days.map { it.date.toString() to (it.how.size to it.kept) }, listOf("2026-12-28" to (1 to setOf("witr"))), "days that are over")
    val late = (1..14).map { PastDay(today.minusDays(it.toLong()), Prayer.entries.associateWith { p -> if (p == Prayer.FAJR) "late" else "home" }) }
    val facts = Facts(today, late, Stage.ON_TIME, Levels.shown(Stage.ON_TIME))
    eq(Offers.next(facts, Memory())?.change is Change.Remind, true, "the rules would offer a reminder")
    eq(Offers.next(facts, DayLevels.noReminders(Memory(), today))?.change is Change.Remind, false, "which isn't built, so it never shows")
}
