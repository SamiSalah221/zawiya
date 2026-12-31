import com.samisalah.zawiya.core.*
import java.time.LocalDate

/** A task put on a part of the day lands there, and the phone’s eight parts fold into five. */
fun placeRules(sh: DayShape) {
    val d = sh.date
    fun task(id: String, part: String?, mins: Int = 30, due: LocalDate? = d) = Task(id, id, mins, due, part = part)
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
    // whatever the time and however long, it starts inside its part and never runs over a prayer or past bedtime
    val busy = sh.part("asr").let { listOf(Event("Lab", it.s, it.e)) }
    for (now in generateSequence(t("${d}T05:00")) { it + 20 * MIN }.takeWhile { it < t("${d}T23:00") }) for (h in Hours.all) for (mins in listOf(15, 30, 120)) for (events in listOf(emptyList(), busy)) {
        val p = Planner.plan(PlanInput(now, sh, emptyMap(), listOf(task("x", h.id, mins)), events, emptyList(), emptyList(), emptySet(), emptySet(), 0))
        val e = p.of("x") ?: continue
        if (!e.why.startsWith("You put it")) continue
        val what = "${h.id} at ${hm(now)}, $mins min"; val span = sh.part(h.id)
        n++; check(e.s >= span.s && e.s < span.e) { "$what: starts at ${hm(e.s)}" }
        n++; check(e.e > e.s && e.e <= sh.bed) { "$what: ends at ${hm(e.e)}" }
        n++; check(!onPrayer(p, e)) { "$what: ${hm(e.s)} to ${hm(e.e)} is over a prayer" }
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
    plan("09:00", listOf(task("x", "asr", due = d.plusDays(2)))).let { eq(it.of("x"), null, "waits for its day"); eq(it.waiting.map { w -> w.id }, emptyList<String>(), "and isn’t waiting") }

    // ---- the phone ----
    eq(PhoneFive.fold(listOf(1, 2, 3, 4, 5, 6, 7, 8)), listOf(3, 7, 5, 6, 15), "eight into five")
    eq(PhoneFive.PARTS.flatten(), (0..7).toList(), "each of the eight once")
    val secs = listOf(90, 90, 90, 90, 59); val lost = listOf(90, 45, 0, 89, 59)
    val mins = PhoneFive.minutes(secs); eq(mins.sum(), (secs.sum() + 30) / 60, "the five add up")
    val lm = PhoneFive.minutes(lost, mins)
    n++; check(lm.indices.all { lm[it] <= mins[it] }) { "more scrolling than time: $lm of $mins" }
    eq(lm.sum(), (lost.sum() + 30) / 60, "and so does the scrolling")
}
