import com.samisalah.zawiya.core.*

/** The first screen: one thing in front, two behind it, and words when there is nothing. */
fun frontRules() {
    fun thing(id: String, kind: Front.Kind, at: Long = Long.MAX_VALUE, prayer: Boolean = false, learning: Boolean = false) = Front.Thing(id, kind, at, prayer = prayer, learning = learning)
    fun warn(w: Front.Warning, prayer: Boolean = true) = Front.Thing(w.name, Front.Kind.WARNING, warning = w, prayer = prayer)
    val lock = warn(Front.Warning.LOCK_OFF); val allow = warn(Front.Warning.PERMISSION); val late = warn(Front.Warning.ADHAN)
    val asr = thing("asr", Front.Kind.PRAYER, 5, prayer = true); val friday = thing("friday", Front.Kind.DAY)
    val adhkar = thing("adhkar", Front.Kind.DUE, prayer = true); val cls = thing("class", Front.Kind.TODO, 10); val pages = thing("pages", Front.Kind.TODO, 20); val habit = thing("habit", Front.Kind.TODO)
    val learn = thing("learn", Front.Kind.TODO, learning = true)
    fun travel(opened: Boolean) = Front.Thing("travel", Front.Kind.DAY, prayer = true, travel = true, opened = opened)
    val now = Front.Now("Asr")
    fun ids(vararg x: Front.Thing, at: Front.Now = now) = Front.pick(x.toList(), at).let { listOfNotNull(it.first?.id) + it.more.map { m -> m.id } }

    eq(Front.Kind.entries.toList(), listOf(Front.Kind.WARNING, Front.Kind.PRAYER, Front.Kind.DAY, Front.Kind.DUE, Front.Kind.TODO), "strongest first")
    eq(ids(cls, adhkar, friday, asr, lock), listOf("LOCK_OFF", "asr", "friday"), "by kind, and never more than three")
    eq(ids(habit, pages, cls), listOf("class", "pages", "habit"), "in time order inside a kind, and no time goes last")
    eq(ids(cls, asr), listOf("asr", "class"), "a task never stands over a prayer that is due")
    eq(ids(adhkar, adhkar, cls, cls), listOf("adhkar", "class"), "nothing twice")
    Front.pick(listOf(asr), now).let { eq(it.first?.id to it.more.size, "asr" to 0, "one thing"); eq(it.end, null, "no end words while there is something") }

    // a warning, each of them
    for (w in listOf(lock, allow, late)) {
        eq(ids(asr, friday, adhkar, cls, w).first(), w.id, "${w.id} takes the front")
        eq(ids(travel(false), asr, w).first(), w.id, "${w.id} over travel")
        eq(ids(w, at = Front.Now("Asr", level = 1)), listOf(w.id), "${w.id} at level 1"); eq(ids(w, at = Front.Now("Asr", level = 2)), listOf(w.id), "${w.id} at level 2")
        // it stays for as long as it's handed in, whatever the moment
        eq(ids(w, asr, at = Front.Now("Fajr", night = true)).first(), w.id, "${w.id} at night")
    }
    eq(ids(asr, late, lock), listOf("LOCK_OFF", "ADHAN", "asr"), "two warnings both show, the lock first")
    eq(ids(late, allow, asr), listOf("PERMISSION", "ADHAN", "asr"), "without the lock")
    eq(ids(asr, late, allow, lock), listOf("LOCK_OFF", "PERMISSION", "asr"), "three warnings, and the due prayer keeps a place")
    eq(ids(friday, late, allow, lock), listOf("LOCK_OFF", "PERMISSION", "ADHAN"), "with no prayer due, three fill it")

    val stale = Front.Thing("stale", Front.Kind.WARNING)
    eq(ids(stale, late, asr), listOf("ADHAN", "stale", "asr"), "a warning of no kind waits behind the lock, a permission and the adhan")
    eq(ids(stale, asr, lock), listOf("LOCK_OFF", "stale", "asr"), "and still ahead of the prayer")

    // travel
    eq(ids(friday, cls, travel(false), adhkar), listOf("travel", "friday", "adhkar"), "travel leads until it is opened")
    eq(ids(asr, travel(false), cls), listOf("asr", "travel", "class"), "but not over a prayer that is due")
    eq(ids(friday, cls, adhkar, travel(true)), listOf("friday", "adhkar", "travel"), "opened, it goes to the back of the three")
    eq(ids(travel(true), cls), listOf("class", "travel"), "the back of two")
    eq(ids(travel(true)), listOf("travel"), "and alone it is still there")
    eq(ids(lock, asr, adhkar, travel(true)), listOf("LOCK_OFF", "asr", "travel"), "behind a warning")
    eq(ids(lock, late, asr, travel(true)), listOf("LOCK_OFF", "ADHAN", "asr"), "behind two, the prayer that is due keeps a place")
    eq(ids(lock, late, allow, asr), listOf("LOCK_OFF", "PERMISSION", "asr"), "three warnings still leave the due prayer its place")
    eq(ids(lock, late, allow, thing("there", Front.Kind.PRAYER)), listOf("LOCK_OFF", "PERMISSION", "ADHAN"), "a card that isn’t a prayer to pray waits like the rest")
    eq(ids(lock, late, allow, travel(true)), listOf("LOCK_OFF", "PERMISSION", "ADHAN"), "three warnings leave no room")

    // days without prayer
    val rest = Front.Now("Asr", rest = true)
    eq(ids(asr, adhkar, travel(false), lock, late, allow, thing("p", Front.Kind.PRAYER), at = rest), emptyList<String>(), "nothing about prayer")
    eq(ids(cls, friday, warn(Front.Warning.PERMISSION, prayer = false), asr, at = rest), listOf("PERMISSION", "friday", "class"), "the rest of the day stays")
    Front.pick(listOf(asr), rest).let { eq(it.first, null, "empty"); eq(it.end, Front.End(null, "Rest, or read a little"), "and nothing that says so") }

    // levels
    eq(ids(lock, asr, friday, adhkar, cls, learn, at = Front.Now("Asr", level = 1)), listOf("LOCK_OFF", "asr", "learn"), "level 1: learning, warnings and prayer")
    eq(ids(friday, adhkar, cls, at = Front.Now("Asr", level = 1)), emptyList<String>(), "and nothing else")
    for (l in listOf(0, 2, 3, 4)) eq(ids(friday, adhkar, cls, at = Front.Now("Asr", level = l)), listOf("friday", "adhkar", "class"), "level $l leaves it to whoever gathers")
    Front.pick(emptyList(), Front.Now("Asr", level = 2)).let { eq(Triple(it.first, it.more.size, it.end), Triple(null, 0, Front.End("Nothing until Asr", "Rest, or read a little")), "level 2 with nothing to do") }

    eq(Front.end(Front.Now("Dhuhr", jumuah = true)), Front.End("Nothing until Jumu’ah", "Rest, or read a little"), "Friday before Jumu’ah")
    eq(Front.end(Front.Now("Fajr", night = true)), Front.End("Nothing until Fajr", "Sleep well"), "after Isha")
    eq(Front.end(Front.Now("Fajr", night = true, jumuah = true)), Front.End("Nothing until Fajr", "Sleep well"), "Friday before dawn")
    Words.use(Lang.AR, "Asr\nالعصر\n\nNothing until {0}\nلا شيء حتى {0}\n")
    eq(Front.end(now).until, "لا شيء حتى العصر", "in their language"); Words.use(Lang.EN, null)

    // a few hundred mixes
    val pool = listOf(lock, allow, late, warn(Front.Warning.PERMISSION, prayer = false).copy(id = "other"), asr, thing("isha", Front.Kind.PRAYER, 9, prayer = true), friday, travel(false), travel(true), adhkar, cls, pages, habit, learn)
    val r = java.util.Random(7)
    repeat(600) {
        val mix = List(r.nextInt(9)) { pool[r.nextInt(pool.size)] }; val at = Front.Now("Asr", level = r.nextInt(5), rest = r.nextInt(4) == 0)
        val f = Front.pick(mix, at); val all = listOfNotNull(f.first) + f.more
        val may = mix.distinctBy { it.id }.filter { x -> !(at.rest && x.prayer) && (at.level != 1 || x.kind == Front.Kind.WARNING || x.kind == Front.Kind.PRAYER || x.learning) }
        val warnings = may.count { it.kind == Front.Kind.WARNING }
        n++; check(all.size == minOf(may.size, 3)) { "$mix at $at gave ${all.size} of ${may.size}" }
        n++; check(all.map { it.id }.distinct().size == all.size) { "a double in $all" }
        val due = may.any { it.kind == Front.Kind.PRAYER && it.prayer }
        n++; check(!due || all.any { it.kind == Front.Kind.PRAYER && it.prayer }) { "a due prayer lost its place: $all of $mix" }
        n++; check(all.take(minOf(warnings, if (due) 2 else 3)).all { it.kind == Front.Kind.WARNING }) { "a warning not in front: $all" }
        n++; check(all.all { it in may }) { "something that shouldn't show: $all at $at" }
        n++; check((f.end != null) == all.isEmpty() && (f.first == null) == all.isEmpty()) { "end words and things together: $f" }
    }
}
