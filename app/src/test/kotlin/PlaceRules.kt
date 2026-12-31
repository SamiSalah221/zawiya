import com.samisalah.zawiya.core.*
import java.time.LocalDate

/** A task put on a part of the day lands there, and the phone’s eight parts fold into five. */
fun placeRules(sh: DayShape, tt: Timetable) {
    val d = sh.date
    fun task(id: String, part: String?, mins: Int = 30, due: LocalDate? = d, day: LocalDate = d) = Task(id, id, mins, due, part = part, partDay = part?.let { day })
    fun plan(at: String, tasks: List<Task>, events: List<Event> = emptyList()) =
        Planner.plan(PlanInput(t("${d}T$at"), sh, emptyMap(), tasks, events, emptyList(), emptyList(), emptySet(), emptySet(), 0))
    fun DayPlan.of(id: String) = entries.firstOrNull { it.task?.id == id }
    fun onPrayer(p: DayPlan, e: Entry) = p.entries.any { it.kind == Block.PRAYER && it.s < e.e && it.e > e.s }

    for (h in Hours.all) {
        val p = plan("05:55", listOf(task("x", h.id), Task("y", "y", 60, d)))
        val e = p.of("x"); n++
        check(e != null) { "${h.id}: not on the day" }
        val span = sh.part(h.id)
        n++; check(e!!.s >= span.s && e.s < span.e) { "${h.id}: at ${hm(e.s)}, outside ${hm(span.s)} to ${hm(span.e)}" }
        n++; check(!onPrayer(p, e)) { "${h.id}: sits on a prayer at ${hm(e.s)}" }
        eq(p.entries.count { it.task?.id == "x" }, 1, "${h.id}: once")
        eq(plan("05:55", listOf(task("x", h.id))).of("x")?.s, plan("05:55", listOf(task("x", h.id))).of("x")?.s, "${h.id}: the same every time")
    }
    // whatever the time and however long, it never runs over a prayer, is never cut short and never starts in the past
    val busy = sh.part("asr").let { listOf(Event("Lab", it.s, it.e)) }
    for (now in generateSequence(t("${d}T05:00")) { it + 20 * MIN }.takeWhile { it < t("${d}T23:00") }) for (h in Hours.all) for (mins in listOf(15, 30, 120)) for (events in listOf(emptyList(), busy)) {
        val p = Planner.plan(PlanInput(now, sh, emptyMap(), listOf(task("x", h.id, mins)), events, emptyList(), emptyList(), emptySet(), emptySet(), 0))
        val e = p.of("x") ?: continue
        if (!e.why.startsWith("You put it")) continue
        val what = "${h.id} at ${hm(now)}, $mins min"
        n++; check(e.s >= now && e.s >= sh.part(h.id).s) { "$what: starts at ${hm(e.s)}" }
        eq(e.e - e.s, mins * MIN, "$what: its whole length")
        n++; check(!onPrayer(p, e)) { "$what: ${hm(e.s)} to ${hm(e.e)} is over a prayer" }
    }
    // with room in the part it sits on nothing, not even a meal
    // Maghrib’s is short, and after dinner there is only room for a quarter hour
    for ((part, mins) in listOf("dhuhr" to 30, "maghrib" to 15)) plan("09:00", listOf(task("x", part, mins))).let { p ->
        val e = p.of("x")!!; n++
        check(p.entries.none { it !== e && it.s < e.e && it.e > e.s }) { "$part: ${hm(e.s)} is over ${p.entries.filter { it !== e && it.s < e.e && it.e > e.s }.map { it.title }}" }
    }
    // the family window and Asr are theirs to fill
    eq(plan("05:55", listOf(task("x", "maghrib", 20))).of("x") != null, true, "their own pick, even at Maghrib")
    // a part that’s full still takes it
    val full = sh.part("dhuhr").let { listOf(Event("All day", it.s, it.e)) }
    plan("05:55", listOf(task("x", "dhuhr")), full).let { p ->
        val e = p.of("x")!!; val span = sh.part("dhuhr")
        n++; check(e.s >= span.s && e.s < span.e) { "full: at ${hm(e.s)}" }
        n++; check(!onPrayer(p, e)) { "full: on a prayer" }
    }
    // once it has passed, it’s fitted in like anything else
    plan("19:00", listOf(task("x", "dhuhr"))).of("x").let { n++; check(it == null || it.s >= t("${d}T19:00")) { "passed: went back in time" } }
    eq(sh.left("dhuhr", t("${d}T19:00")), false, "Dhuhr is over by seven")
    eq(sh.left("isha", t("${d}T19:00")), true, "Isha isn’t")
    // one put on a later day waits for that day, and isn’t listed as not fitting
    plan("09:00", listOf(task("x", "asr", due = d.plusDays(2), day = d.plusDays(2)))).let { eq(it.of("x"), null, "waits for its day"); eq(it.waiting.map { w -> w.id }, emptyList<String>(), "and isn’t waiting") }

    // ---- a deadline and the day they’ll do it are two things ----
    fun put(p: DayPlan, id: String) = p.of(id)?.why?.startsWith("You put it") == true
    plan("09:00", listOf(task("x", "asr", due = d.plusDays(5)))).let { p ->
        n++; check(put(p, "x") && sh.band(p.of("x")!!.s) == Band.ASR) { "due in five days, done today at Asr: ${p.of("x")}" }
        eq(p.of("x")!!.task!!.due, d.plusDays(5), "the deadline stays")
    }
    plan("09:00", listOf(task("x", "asr", due = d, day = d.plusDays(1)))).let { p ->
        n++; check(p.of("x") != null && !put(p, "x")) { "due today, put on tomorrow: today it’s on the day, on no part" }
    }
    // overdue is treated as any overdue task is: listed, and not tucked away until its part day
    plan("09:00", listOf(task("x", "asr", due = d.minusDays(2), day = d.plusDays(1)))).let { eq(it.waiting.map { w -> w.id }, listOf("x"), "overdue, put on tomorrow") }
    // the day for it has gone by: the part is empty again, and it plans like any other
    task("x", "isha", day = d.minusDays(1)).let { x ->
        eq(x.partOn(d), null, "nothing lit"); plan("09:00", listOf(x)).let { p -> n++; check(p.of("x") != null && !put(p, "x")) { "gone by: ${p.of("x")}" } }
    }
    eq(task("x", "isha").partOn(d), "isha", "still lit today")
    // with no deadline it finds a spot like one with no sun, the next day and every day after
    for (back in listOf(1L, 5L)) plan("09:00", listOf(task("x", "asr", due = null, day = d.minusDays(back)))).let { p -> n++; check(p.of("x") != null && !put(p, "x")) { "$back days gone, no deadline: ${p.of("x")}" } }
    eq(task("x", "asr", due = d.plusDays(10), day = d.minusDays(1)).plannable(d), false, "a far deadline is still a deadline")
    eq(task("x", "asr", due = null, day = d.plusDays(2)).plannable(d), false, "one for a later day waits for it")
    // one added with no sun is the same: its day and every day after, never overdue, never stale for its date
    fun loose(back: Long) = Task("x", "x", 30, null, partDay = d.minusDays(back), made = t("${d.minusDays(back)}T09:00"))
    for (back in listOf(0L, 1L, 30L)) plan("09:00", listOf(loose(back))).let { p -> n++; check(p.of("x") != null) { "no sun, $back days on: not on the day" } }
    eq(loose(30).daysLeft(d), null, "never overdue")
    eq(Clear.stale(listOf(loose(30)), emptyList(), d), emptyList<Clear.Stale>(), "and the clean out leaves it")
    // moved to tomorrow it waits for tomorrow, even one that matters a lot, and isn’t listed as not fitting
    plan("09:00", listOf(loose(-1).copy(priority = 1))).let { eq(it.of("x"), null, "waits for tomorrow"); eq(it.waiting.map { w -> w.id }, emptyList<String>(), "and isn’t waiting") }

    // ---- one they started goes first, where it is now, and not again later ----
    plan("09:00", listOf(task("x", "isha").copy(doing = true, began = t("${d}T09:00")), Task("y", "y", 60, d))).let { p ->
        eq(p.of("x")?.s, t("${d}T09:00"), "now"); eq(p.entries.count { it.task?.id == "x" }, 1, "once")
        n++; check(p.entries.filter { it.task?.id == "y" }.none { it.s < p.of("x")!!.e && it.e > p.of("x")!!.s }) { "other work under the one they’re doing" }
    }

    // ---- two on a part never lie on each other ----
    fun apart(p: DayPlan, what: String) {
        val a = p.of("a"); val b = p.of("b"); n++
        check(a != null && b != null) { "$what: $a and $b" }
        n++; check(a!!.e <= b!!.s || b.e <= a.s) { "$what: ${hm(a.s)} to ${hm(a.e)} and ${hm(b.s)} to ${hm(b.e)}" }
        n++; check(!onPrayer(p, a) && !onPrayer(p, b)) { "$what: over a prayer" }
    }
    val two = listOf(task("a", "dhuhr"), task("b", "dhuhr"))
    apart(plan("09:00", two, full), "a class over all of Dhuhr")
    apart(plan("09:00", listOf(task("a", "dhuhr", 240), task("b", "dhuhr", 240))), "more than the part holds")

    // ---- June in Tempe, when bedtime comes before Isha ----
    val june = LocalDate.parse("2027-06-22")
    fun summer(fajr: String?): DayShape {
        fun slots(x: LocalDate) = tt.day(x, Z, LAT, LNG, true).mapIndexed { i, s -> s.copy(iqamahs = if (fajr == null) emptyList() else if (i == 0) listOf(t("${x}T$fajr")) else s.iqamahs) }
        return DayShape(june, slots(june), slots(june.plusDays(1)), 8.0, Z)
    }
    for ((what, day) in listOf("a 4:30 iqamah" to summer("04:30"), "at home" to summer(null))) for (part in listOf("maghrib", "isha")) {
        n++; check(day.bed < day.slots[4].adhan) { "$what: the test needs bedtime before Isha" }
        val now = t("${june}T09:00")
        eq(day.left(part, now), true, "$what: $part hasn’t passed at nine in the morning")
        val p = Planner.plan(PlanInput(now, day, emptyMap(), listOf(task("x", part, due = june, day = june)), emptyList(), emptyList(), emptyList(), emptySet(), emptySet(), 0))
        val e = p.of("x"); n++
        check(e != null && put(p, "x") && e.s >= day.part(part).s) { "$what, $part: ${e?.let { hm(it.s) }}" }
        n++; check(!onPrayer(p, e!!)) { "$what, $part: over a prayer" }
    }

    // ---- Ramadan at home: never on Taraweeh ----
    val first = LocalDate.parse("2027-02-10")
    fun bare(x: LocalDate) = tt.day(x, Z, LAT, LNG, true).map { it.copy(iqamahs = emptyList()) }
    val ram = DayShape(first, bare(first), bare(first.plusDays(1)), 8.0, Z, kind = DayKind(ramadan = true, fastsNext = true))
    val night = Planner.plan(PlanInput(t("${first}T09:00"), ram, emptyMap(), listOf(task("x", "isha", due = first, day = first)), emptyList(), emptyList(), emptyList(), emptySet(), emptySet(), 0))
    val pray = night.entries.first { it.title == "Taraweeh" }
    night.of("x").let { e -> n++; check(e != null && (e.e <= pray.s || e.s >= pray.e)) { "on Taraweeh: ${e?.let { hm(it.s) }}, ${hm(pray.s)} to ${hm(pray.e)}" } }

    // ---- who gets the day first ----
    fun dated(id: String, due: LocalDate?, mins: Int = 30, pr: Int = 2) = Task(id, id, mins, due, pr, partDay = d.takeIf { due == null })
    val ranks = listOf(dated("late", d.minusDays(1)), task("sun", "asr", due = null), dated("next", d.plusDays(1)), dated("week", d.plusDays(5)), dated("loose", null))
    eq(ranks.sortedBy { it.rank(d) }.map { it.id }, listOf("late", "sun", "next", "week", "loose"), "the order")
    // room for only one: the deadline gets it, however long the other has been around
    val gap = sh.part("dhuhr").let { listOf(Event("Busy", t("${d}T05:00"), it.s + 45 * MIN), Event("Busy too", it.s + 2 * HOUR, t("${d}T23:30"))) }
    // room for one of 45 minutes, after breakfast
    val hour = listOf(Event("Busy", t("${d}T05:00"), t("${d}T09:00")), Event("Busy too", t("${d}T10:45"), t("${d}T23:30")))
    plan("05:00", listOf(dated("closet", null, 45, 1), dated("essay", d.plusDays(1), 45)), hour).let { p -> n++; check(p.of("essay") != null && p.of("closet") == null) { "no date pushed tomorrow’s off the day: ${p.of("essay")}, ${p.of("closet")}" } }
    // a deadline today that can’t fit is still said, and what’s on a sun gives way first
    plan("05:00", listOf(dated("essay", d, 90), task("shelf", "asr", 90, due = null)), gap).let { p -> eq(p.move.firstOrNull()?.id, "shelf", "moving the sun one makes room") }

    // one gap, wanted by a sun and by a deadline today: the deadline gets it, and the sun one waits
    plan("05:00", listOf(dated("essay", d, 45), task("shelf", "fajr", 45, due = null)), hour).let { p -> n++; check(p.of("essay") != null && p.of("shelf") == null) { "due today comes first: ${p.of("essay")}, ${p.of("shelf")}" } }
    // with room for both, the sun keeps its place
    plan("05:00", listOf(dated("essay", d, 45), task("shelf", "fajr", 45, due = null))).let { p -> n++; check(p.of("essay") != null && p.of("shelf")?.why?.startsWith("You put it") == true) { "both fit" } }
    // of two copies, the one that isn’t on the day is offered
    Clear.stale(listOf(Task("a", "Tags", 30, null), Task("b", "Tags", 30, d)), emptyList(), d, setOf("b")).let { eq(it.map { s -> s.task.id }, listOf("a"), "the copy off the day") }

    // ---- moving to tomorrow ----
    val next = d.plusDays(1)
    fun moved(x: Task) = x.tomorrow(d).also { m -> plan("09:00", listOf(m)).let { eq(it.of("x"), null, "off today"); eq(it.waiting.size, 0, "and not waiting") } }
    moved(task("x", "asr")).let { eq(it.part to it.partDay, "asr" to next, "tomorrow’s sun"); eq(it.due, next, "due today goes with it") }
    moved(task("x", "asr", due = null)).let { eq(it.part to it.due, "asr" to null, "a sun, and still no date") }
    moved(task("x", null, due = d.plusDays(5))).let { eq(it.due, d.plusDays(5), "a later deadline stays") }
    moved(Task("x", "x", 30, null, 1)).let { eq(it.due, null, "none is added"); n++; check(it.anyDay(next)) { "from tomorrow on it finds a spot" } }

    // ---- “Any time” ----
    for (pr in 1..3) plan("09:00", listOf(Task("x", "x", 30, null, pr, part = Task.ANY_TIME))).let { eq(it.of("x"), null, "any time, matters $pr: not today") }

    // ---- taking a sun off ----
    val friday = d.plusDays(4)
    eq(Task.sunless(d, friday, false, true), friday, "Friday stays Friday")
    eq(Task.sunless(d, friday, false, false), friday, "with a deadline too")
    eq(Task.sunless(d, friday, true, false), null, "a deadline is no day to wait for")
    eq(Task.sunless(d, null, false, true), d, "no day of its own starts today")
    eq(Task.sunless(d, d.minusDays(1), false, true), d, "one gone by starts today")
    plan("09:00", listOf(Task("x", "x", 30, d.plusDays(6), partDay = friday))).let { eq(it.of("x"), null, "kept for Friday, it waits") }

    // ---- the clean out leaves what’s on the day ----
    val old = Task("x", "x", 30, null, 3, partDay = d.minusDays(30), made = t("${d.minusDays(30)}T09:00"))
    eq(Clear.stale(listOf(old), emptyList(), d).size, 1, "forgotten, when it isn’t on the day")
    eq(Clear.stale(listOf(old), emptyList(), d, setOf("x")).size, 0, "never one that is")

    // ---- never past tomorrow’s get up time ----
    summer("04:30").let { day ->
        val four = (1..4).map { task("t$it", "isha", 120, due = june, day = june) }
        val p = Planner.plan(PlanInput(t("${june}T09:00"), day, emptyMap(), four, emptyList(), emptyList(), emptyList(), emptySet(), emptySet(), 0))
        val on = p.entries.filter { it.task != null }
        n++; check(on.all { it.e <= day.nextWake }) { "past getting up: ${on.map { hm(it.e) }}" }
        n++; check(on.size < 4) { "the test needs more than the night holds" }
        eq((on.map { it.task!!.id } + p.waiting.map { it.id }).sorted(), four.map { it.id }, "the rest waits")
    }

    // ---- the phone ----
    eq(PhoneFive.fold(listOf(1, 2, 3, 4, 5, 6, 7, 8)), listOf(3, 7, 5, 6, 15), "eight into five")
    eq(PhoneFive.PARTS.flatten(), (0..7).toList(), "each of the eight once")
    val secs = listOf(90, 90, 90, 90, 59); val lost = listOf(90, 45, 0, 89, 59)
    val mins = PhoneFive.minutes(secs); eq(mins.sum(), (secs.sum() + 30) / 60, "the five add up")
    val lm = PhoneFive.minutes(lost, mins)
    n++; check(lm.indices.all { lm[it] <= mins[it] }) { "more scrolling than time: $lm of $mins" }
    eq(lm.sum(), (lost.sum() + 30) / 60, "and so does the scrolling")
}
