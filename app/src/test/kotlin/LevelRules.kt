import com.samisalah.zawiya.core.*

/** Levels: what shows, what's hidden, and that hidden never means lost. */
fun levelRules() {
    val ids = Levels.all.map { it.id }
    eq(ids.size, ids.toSet().size, "every feature has its own id")
    for (f in Levels.all) for (p in f.needs) {
        val up = Levels.get(p); n++; check(up != null) { "${f.id} needs $p, which isn't there" }
        check(up.level <= f.level) { "${f.id} shows before $p does" }
        check(!f.always || up.always) { "${f.id} can't be hidden, but $p can" }
    }
    eq(Stage.entries.map { Stage.of(it.n) }, Stage.entries.toList(), "levels by number"); eq(Stage.of(0), null, "not picked yet")

    val must = listOf("times", "lock", "calls", "exit", "log", "rest", "travel", "updates", "data")
    var below = emptySet<String>()
    for (l in Stage.entries) {
        val s = Levels.shown(l)
        eq(must.filter { it !in s }, emptyList(), "always there at ${l.id}")
        eq(s.containsAll(below), true, "a higher level takes nothing away, ${l.id}")
        eq(s + Levels.hidden(l), ids.toSet(), "shown or hidden, ${l.id}"); eq(s intersect Levels.hidden(l), emptySet(), "never both, ${l.id}")
        below = s
    }
    eq(Levels.shown(Stage.FULL), ids.toSet(), "the full day shows everything"); eq(Levels.hidden(null), emptySet(), "no level picked hides nothing")
    eq(Levels.shows("adhkar", Stage.ON_TIME), false, "adhkar wait at level 2"); eq(Levels.shows("adhkar", Stage.ON_TIME, setOf("adhkar")), true, "unless they were turned on")
    for (l in Stage.entries) for (f in Levels.all) eq(Levels.shows(f.id, l, setOf(f.id)), true, "${f.id} stays at ${l.id} once on")
    Levels.shown(Stage.NEW, setOf("s-fajr2")).let { s -> eq("sunnah" in s && "s-fajr2" in s && "day" in s, true, "what it sits in comes with it"); eq("s-isha2" in s || "witr" in s, false, "and nothing beside it") }
    eq(Levels.shown(Stage.NEW, setOf("not-a-feature")), Levels.shown(Stage.NEW), "an id that's gone is ignored")

    // someone from before there were levels
    val old = mapOf<String, Any?>("startedAt" to 1L, "strict" to true, "adhkar" to "zawiya", "momentsOn" to true, "lockIns" to "[{}]", "duas" to "[]", "homeUrl" to "",
        "quran-page" to "40", "quran-juz" to "#-", "minimums" to "[{}]", "sites" to setOf("example.com"), "owed-fajr" to 0, "standOn" to false)
    val had = Levels.found(old, setOf("s-fajr2", "witr", "kahf", "own12", "tilawah", "fast"), setOf("task", "reflection"))
    eq(listOf("strict", "adhkar", "dhikr", "lockins", "quran", "hifz", "habits", "closed", "tasks", "lookback", "s-fajr2", "witr", "friday", "fasting").filter { it !in had }, emptyList(), "what was in use is found")
    eq(listOf("duas", "lights", "stand", "makeups", "after", "s-isha2", "khatmah", "calendars").filter { it in had }, emptyList(), "what never was, isn't")
    for (l in Stage.entries) eq(Levels.shown(l, had).containsAll(had), true, "nothing lost at ${l.id}")
    eq(Levels.found(emptyMap()), emptySet(), "a new phone has turned on nothing"); eq(Levels.found(mapOf("adhkar" to "none", "wuduOn" to false, "sunnahOn" to false, "nudges" to false)), emptySet(), "off is not on")

    // picking a level is only about what's shown: the lock and the log know nothing of it
    eq(Levels.all.filter { it.id in setOf("lock", "exit", "calls", "log") }.all { it.always }, true, "the lock and the log are at every level")
}
