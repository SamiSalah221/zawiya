import com.samisalah.zawiya.core.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val FROM: LocalDate = LocalDate.parse("2027-01-04")
private fun day(i: Int, how: (Prayer) -> String?, kept: Set<String> = emptySet(), free: Int = 0, morning: Int = 0) =
    PastDay(FROM.plusDays(i.toLong()), Prayer.entries.mapNotNull { p -> how(p)?.let { p to it } }.toMap(), kept, free, morning)

/** Months of one person, a day at a time, answering whatever comes up. Returns what was shown and on which day. */
private fun live(length: Int, level: Stage?, how: (Int, Prayer) -> String?, habits: List<Habit> = emptyList(), answer: Boolean? = null, resting: (Int) -> Boolean = { false }, closed: Boolean = false): List<Pair<Int, Offer>> {
    var m = Memory(); var on = emptySet<String>(); var mine = habits; var quiet = false
    val days = ArrayList<PastDay>(); val out = ArrayList<Pair<Int, Offer>>()
    for (i in 0 until length) {
        val today = FROM.plusDays(i.toLong())
        m = m.noted(mine, today)
        val f = Facts(today, days.takeLast(45), level, Levels.shown(level, on), mine, resting(i), closed, quiet = quiet)
        val o = Offers.next(f, m)
        eq(Offers.next(f, m), o, "same facts, same answer")
        eq(Offers.next(f, Memory.parse(m.pack())), o, "and after being saved and read back")
        if (o != null) {
            if (o.id != m.shownId || m.shownOn == null || ChronoUnit.DAYS.between(m.shownOn, today) >= Offers.WEEK) out += i to o
            m = m.shown(o, today)
            if (answer == true) {
                m = m.yes(o.id, today)
                when (val c = o.change) {
                    is Change.Keep -> on = on + c.id
                    is Change.AddHabit -> { on = on + "habits"; mine = mine + Habit(c.id, c.id) }
                    is Change.RestHabit -> mine = mine.filter { it.id != c.id }
                    Change.Quiet -> quiet = true
                    is Change.Remind -> Unit
                }
            } else if (answer == false) m = m.no(o.id, today)
        }
        days += day(i, { p -> if (resting(i)) "excused" else how(i, p) })
    }
    return out
}

fun suggestRules() {
    val steady: (Int, Prayer) -> String? = { _, p -> if (p == Prayer.ISHA) "mosque" else "home" }
    val struggling: (Int, Prayer) -> String? = { i, p -> when { p == Prayer.ISHA && i % 3 != 0 -> "late"; p == Prayer.FAJR && i % 2 == 0 -> "missed"; p == Prayer.ASR && i % 3 == 0 -> "late"; else -> "home" } }
    val habits = listOf(Habit("adhkar-am", "Morning adhkar"), Habit("tilawah", "Quran reading"))
    fun weekly(l: List<Pair<Int, Offer>>) = l.zipWithNext().all { (a, b) -> b.first - a.first >= 7 }

    // steady for four months, saying yes
    val s = live(120, Stage.ON_TIME, steady, answer = true)
    println("steady: " + s.joinToString { "day ${it.first} ${it.second.id}" })
    eq(s.first().second.id, "add:s-fajr2", "Fajr on time, so its two come first"); eq(s.first().first >= 14, true, "after two weeks, not before")
    eq(s.first().second.numbers, listOf(14, 14), "the reason has its numbers"); eq(s.first().second.reason, "You prayed Fajr on time on 14 of the last 14 days.", "said plainly")
    eq(weekly(s), true, "one a week at most"); eq(s.map { it.second.id }.let { it.size == it.toSet().size }, true, "a yes isn't asked again")
    s.filter { it.second.id.startsWith("add:") }.zipWithNext().forEach { (a, b) -> eq(b.first - a.first >= Offers.SETTLE, true, "small steps: ${a.second.id} then ${b.second.id}") }
    eq(s.all { it.second.level.n <= 3 }, true, "never more than a level up")

    // saying no rests it for a long while, and a second no ends it
    val no = live(400, Stage.ON_TIME, steady, answer = false)
    for ((id, at) in no.groupBy({ it.second.id }, { it.first })) { eq(at.size <= 2, true, "$id asked twice at most"); if (at.size == 2) eq(at[1] - at[0] >= Offers.NO_REST, true, "$id rests after a no") }
    eq(no.any { it.second.id == "add:s-fajr2" }, true, "it was asked"); eq(weekly(no), true, "one a week, saying no")

    // left alone, it stays up for its week and then waits
    val ignored = live(120, Stage.ON_TIME, steady)
    for ((id, at) in ignored.groupBy({ it.second.id }, { it.first })) at.zipWithNext().forEach { eq(it.second - it.first >= Offers.SEEN_REST, true, "$id waits after being left") }
    eq(weekly(ignored), true, "one a week, left alone")

    // struggling: only ever something lighter, whatever the answer
    for (a in listOf(true, false, null)) {
        val h = live(120, Stage.SUNNAH, struggling, habits, a)
        eq(h.isNotEmpty(), true, "there's still help, $a"); eq(h.all { it.second.lighter }, true, "only lighter, $a: " + h.map { it.second.id }); eq(weekly(h), true, "one a week, struggling $a")
    }
    val h = live(120, Stage.SUNNAH, struggling, habits, true)
    println("struggling: " + h.joinToString { "day ${it.first} ${it.second.id}" })
    val two = Offers.candidates(Facts(FROM.plusDays(14), (0..13).map { i -> day(i, { p -> struggling(i, p) }) }, Stage.SUNNAH, Levels.shown(Stage.SUNNAH)), Memory())
    eq(two.first().id, "remind:isha", "the prayer that's late most comes first"); eq(two.first().title, "A reminder for Isha", "named")
    eq(h.map { it.second.id }.containsAll(listOf("remind:fajr", "rest:adhkar-am", "rest:tilawah")), true, "then Fajr, and the habits can rest")
    eq(h.none { it.second.id.startsWith("add:") || it.second.id == "quiet" }, true, "nothing more is asked of them")

    // new: nothing in the first week, nothing more in the first two
    eq(live(7, Stage.NEW, steady, habits), emptyList(), "a first week is left alone")
    val fresh = live(90, Stage.NEW, steady, answer = true)
    println("new: " + fresh.joinToString { "day ${it.first} ${it.second.id}" })
    eq(fresh.all { it.second.level <= Stage.ON_TIME }, true, "nothing two levels up for someone new")
    // the hidden defaults aren't offered for resting
    eq(live(90, Stage.ON_TIME, steady, habits, true).none { it.second.id.startsWith("rest:") }, true, "habits they can't see aren't called skipped")

    // a habit skipped for weeks
    val skip = live(60, Stage.SUNNAH, steady, habits)
    eq(skip.first().second.id, "rest:adhkar-am", "offer to rest it"); eq(skip.first().first >= 21, true, "only after weeks")
    eq(skip.first().second.reason, "It hasn’t been ticked in 21 days. It can rest for now, and the days you kept stay yours.", "kindly")

    // days without prayer: silence, and they're never counted against anything
    eq(live(120, Stage.ON_TIME, steady, answer = true, resting = { it % 28 < 7 }).none { it.first % 28 < 7 }, true, "nothing on days without prayer")
    val after = live(60, Stage.SUNNAH, steady, habits, resting = { it in 14..27 })
    eq(after.filter { it.second.id.startsWith("rest:") }.all { it.first >= 35 }, true, "those days don't make a habit skipped")
    eq(live(120, Stage.ON_TIME, steady, closed = true), emptyList(), "never while the phone is closed")
    eq(live(120, null, steady), emptyList(), "not before a level is picked")

    // travel, Ramadan, the masjid and open time
    val week = (0..13).map { i -> day(i, { "mosque" }, free = 45, morning = 40) }
    val f = Facts(FROM.plusDays(14), week, Stage.FULL, Levels.shown(Stage.FULL))
    fun ids(x: Facts) = Offers.candidates(x, Memory()).map { it.id }
    eq(ids(f).containsAll(listOf("add:s-fajr2", "add:witr", "quiet", "add:adhkar-am", "add:tilawah")), true, "what fits: " + ids(f))
    eq(ids(f.copy(travelling = true)), listOf("add:s-fajr2", "add:witr"), "on the road, only the two he kept there")
    eq(ids(f.copy(ramadan = true)).containsAll(listOf("add:tilawah", "add:taraweeh")), true, "Ramadan"); eq("add:taraweeh" in ids(f), false, "and only then")
    eq("quiet" in ids(f.copy(quiet = true)), false, "already quiet")
    val kept = week.map { it.copy(kept = setOf("s-fajr2")) }
    eq(ids(f.copy(days = kept)).containsAll(listOf("add:s-maghrib2", "add:s-isha2", "add:s-dhuhr", "add:duha")), true, "the next steps once Fajr's two are kept: " + ids(f.copy(days = kept)))
    eq("add:s-fajr2" in ids(f.copy(days = kept)), false, "not offered to someone who already keeps it")
    // Fridays' habits aren't looked at, and old days don't count
    val fri = Facts(FROM.plusDays(21), (0..20).map { day(it, { "home" }) }, Stage.FULL, Levels.shown(Stage.FULL), listOf(Habit("kahf", "Surat al-Kahf", true)))
    eq(Offers.candidates(fri, Memory(since = mapOf("kahf" to FROM))).none { it.id.startsWith("rest:") }, true, "Friday habits")
    eq(ids(f.copy(today = FROM.plusDays(200))), emptyList(), "months old says nothing about now")

    // every offer is whole, says where its words come from or that they're missing, and never scores anyone
    val every = listOf(f, f.copy(ramadan = true), f.copy(days = kept), Facts(FROM.plusDays(14), (0..13).map { i -> day(i, { p -> struggling(i, p) }) }, Stage.SUNNAH, Levels.shown(Stage.SUNNAH))).flatMap { Offers.candidates(it, Memory()) }
    for (o in every) {
        n++; check(o.title.isNotBlank() && o.reason.isNotBlank() && o.numbers.isNotEmpty() && '{' !in o.title + o.reason) { "${o.id} is missing something" }
        check(o.text.isEmpty() || Texts.behind.any { b -> b.second.any { it.first == o.text } }) { "${o.id}: no text called ${o.text}" }
        (o.change as? Change.Keep)?.let { check(Levels.get(it.id) != null) { "${it.id} isn't a feature" } }
        (o.change as? Change.AddHabit)?.let { check(Library.get(it.id) != null) { "${it.id} isn't in the library" } }
        check(Regex("score|streak|others|better than|failed|behind", RegexOption.IGNORE_CASE).find(o.title + " " + o.reason) == null) { "${o.id} shames or compares: ${o.reason}" }
    }
    eq(Memory.parse("nonsense\nsaid x\nnow a not-a-date"), Memory(), "a broken line is skipped")
}
