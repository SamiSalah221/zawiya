import com.samisalah.zawiya.core.t as say
import com.samisalah.zawiya.core.*
import java.io.File
import java.time.*

/** Plain assertions so the rules can be tested without Android. Run main(). */
val Z: ZoneId = ZoneId.of("America/Phoenix")
const val LAT = 33.4240604; const val LNG = -111.9369396
fun t(s: String): Long = LocalDateTime.parse(s).atZone(Z).toInstant().toEpochMilli()
fun hm(x: Long): String = Instant.ofEpochMilli(x).atZone(Z).toLocalTime().toString().take(5)
var n = 0
fun <T> eq(got: T, want: T, what: String) { n++; if (got != want) throw AssertionError("$what: got $got, want $want") }

fun main(args: Array<String>) {
    val tt = Timetable.parse(File(args[0]).readText())
    val R = Rules()
    fun days(d: String) = LocalDate.parse(d).let { x -> (-1L..1L).flatMap { tt.day(x.plusDays(it), Z, LAT, LNG, true) } }
    val start = t("2026-12-29T00:00")
    fun ev(at: String, recs: Map<String, Rec> = emptyMap(), st: Long = start, near: Boolean = true) =
        GateKeeper.evaluate(t(at), if (near) days(at.take(10)) else LocalDate.parse(at.take(10)).let { x -> (-1L..1L).flatMap { tt.day(x.plusDays(it), Z, LAT, LNG, false) } }, recs, R, st)
    fun done(vararg k: String) = k.associateWith { Rec(doneAt = 1, how = "mosque") }

    // timetable
    val tue = tt.day(LocalDate.parse("2026-12-29"), Z, LAT, LNG, true)
    eq(tue.map { hm(it.adhan) }, listOf("06:02", "12:30", "15:11", "17:29", "18:43"), "adhan")
    eq(tue.map { hm(it.iqamahs[0]) }, listOf("06:30", "13:00", "16:00", "17:36", "19:00"), "iqamah")
    eq(tue.map { hm(it.ends) }, listOf("07:31", "15:11", "17:29", "18:43", "06:03"), "ends")
    eq(tue.map { hm(it.opensAt(40)) }, listOf("05:50", "12:20", "15:11", "16:56", "18:20"), "asks at")
    // calculated times agree with the masjid within 2 minutes on every covered day
    var d = LocalDate.parse("2026-12-28"); var worst = 0L
    while (!d.isAfter(tt.lastDay)) {
        val a = tt.day(d, Z, LAT, LNG, true); val b = tt.day(d, Z, LAT, LNG, false)
        for (i in 0..4) worst = maxOf(worst, Math.abs(a[i].adhan - b[i].adhan))
        d = d.plusDays(1)
    }
    n++; check(worst <= 2 * MIN) { "calc off by ${worst / 1000}s" }; println("worst gap between calculated and masjid adhan: ${worst / 1000}s")
    val feb = tt.day(LocalDate.parse("2027-02-10"), Z, LAT, LNG, true)
    eq(feb.all { it.estimated }, true, "past the timetable is marked estimated")
    println("Feb 10 estimate: " + feb.joinToString { it.label + " " + hm(it.adhan) + "/" + hm(it.iqamahs[0]) })

    // Asr: asks at the adhan, masjid closes the phone 40 min before iqamah
    val f = done("2026-12-29/fajr", "2026-12-29/dhuhr")
    val asr = "2026-12-29/asr"
    eq(ev("2026-12-29T15:10", f).gate.locked, false, "open before asr")
    eq(ev("2026-12-29T15:12", f).gate is Gate.Ask, true, "asks at asr adhan")
    val masjid = f + (asr to Rec(Plan.MASJID, t("2026-12-29T16:00")))
    ev("2026-12-29T15:15", masjid).gate.let { eq((it as Gate.Open).heading?.key, asr, "free until 15:20") }
    eq(ev("2026-12-29T15:20", masjid).gate is Gate.GoToMasjid, true, "locks at 15:20")
    eq(ev("2026-12-29T16:40", masjid).gate is Gate.GoToMasjid, true, "stays locked until there")
    // arriving opens the phone, and it's logged after iqamah, not before
    val there = f + (asr to Rec(Plan.MASJID, t("2026-12-29T16:00"), arrivedAt = t("2026-12-29T15:40")))
    ev("2026-12-29T15:41", there).let { eq(it.gate.locked, false, "arrival opens"); eq(it.settle.size, 0, "not logged early") }
    ev("2026-12-29T16:11", there).let { eq(it.settle[asr]?.how, "mosque", "logged after iqamah") }
    // Maghrib: asks 40 min before iqamah, before the adhan
    val g = f + done(asr); val mag = "2026-12-29/maghrib"
    eq(ev("2026-12-29T16:55", g).gate.locked, false, "open 16:55")
    eq(ev("2026-12-29T16:56", g).gate is Gate.Ask, true, "asks 16:56")
    eq(ev("2026-12-29T16:57", g + (mag to Rec(Plan.MASJID, t("2026-12-29T17:36")))).gate is Gate.GoToMasjid, true, "maghrib masjid locks at once")
    val home = g + (mag to Rec(Plan.HOME))
    eq(ev("2026-12-29T17:10", home).gate.locked, false, "home stays open until adhan")
    ev("2026-12-29T17:29", home).gate.let { eq(hm((it as Gate.PrayHome).oathFrom), "17:34", "oath from adhan + 5") }
    // time runs out: still locked, asks for it now, oldest first
    eq((ev("2026-12-29T18:50", home).gate as Gate.PrayLate).slot.key, mag, "late maghrib first")
    // slept through Fajr
    eq((ev("2026-12-29T09:00").gate as Gate.PrayLate).slot.prayer, Prayer.FAJR, "late fajr")
    // Isha runs past midnight
    eq(ev("2026-12-30T01:00", g + done(mag)).gate is Gate.Ask, true, "isha after midnight still asks")
    // after a day it goes to make ups instead of locking forever
    ev("2026-12-30T12:00", mapOf()).let {
        eq(it.settle["2026-12-29/fajr"]?.how, "missed", "old fajr to make ups")
        eq((it.gate as Gate.PrayLate).slot.key, "2026-12-29/dhuhr", "newer ones still lock")
    }
    // installing mid day doesn't reach back
    eq(ev("2026-12-29T15:00", st = t("2026-12-29T14:00")).gate.locked, false, "nothing before install")
    // Friday
    val fr = done("2027-01-01/fajr", "2026-12-31/isha", "2026-12-31/maghrib", "2026-12-31/asr", "2026-12-31/dhuhr")
    (ev("2027-01-01T11:50", fr, st = start).gate as Gate.Ask).slot.let { eq(it.jumuah, true, "jumuah"); eq(it.iqamahs.map(::hm), listOf("12:30", "13:30", "14:40"), "khutbahs") }
    val k2 = fr + ("2027-01-01/dhuhr" to Rec(Plan.MASJID, t("2027-01-01T13:30")))
    eq(ev("2027-01-01T12:45", k2, st = start).gate.locked, false, "second khutbah free until 12:50")
    eq(ev("2027-01-01T12:50", k2, st = start).gate is Gate.GoToMasjid, true, "second khutbah locks 12:50")
    // away from any saved masjid: no question, home only
    eq(ev("2026-12-29T15:12", f, near = false).gate is Gate.PrayHome, true, "travelling is home only")
    // everything done
    eq(ev("2026-12-29T20:00", g + done(mag, "2026-12-29/isha")).gate.let { (it as Gate.Open).next?.key }, "2026-12-30/fajr", "next is fajr")

    // policies
    eq((0..6).map(ExitPolicy::waitMin), listOf(1, 2, 4, 8, 16, 16, 16), "exit waits")
    eq((0..3).map(ScrollPolicy::lockMin), listOf(15, 30, 60, 60), "scroll locks")
    ScrollDetector().let { sd -> var hit = -1; for (i in 0 until 60) if (sd.flick(i * 3000L)) { hit = i; break }; eq(hit, 24, "25 flicks at 3s") }
    ScrollDetector().let { sd -> eq((0 until 60).any { i -> sd.flick(i * 10_000L) }, false, "slow scrolling is fine") }
    ScrollDetector().let { sd -> eq((0 until 200).any { i -> sd.flick(i * 100L) }, false, "one long fling isn't many") }
    // wudu
    val night = t("2026-12-29T22:00"); val fj = t("2026-12-30T06:03")
    eq(hm(WuduPolicy.nextAsk(t("2026-12-29T14:00"), 60, t("2026-12-29T13:30"), night, fj)), "14:30", "wudu hourly")
    eq(hm(WuduPolicy.nextAsk(t("2026-12-29T21:40"), 60, t("2026-12-29T21:30"), night, fj)), "06:03", "wudu sleeps")
    // report
    val u = mapOf("com.instagram.android" to 3600, "com.whatsapp" to 600)
    val s = listOf(Session(Kind.TEXT, "Omar", "com.instagram.android", 0, 600), Session(Kind.TEXT, "omar ", "com.whatsapp", 1, 300), Session(Kind.TEXT, "Mama", "com.whatsapp", 2, 300))
    Reports.build(u, s, setOf("com.instagram.android")).let {
        eq(it.people.map { p -> "${p.name.lowercase()} ${p.times} ${p.secs}" }, listOf("omar 2 900", "mama 1 300"), "people")
        eq(it.lostSecs, 3000, "lost"); eq(it.instead, listOf("10 make up prayers", "25 pages of Quran", "2 focused work blocks"), "instead")
    }
    eq(listOf(30, 60, 3600, 5400).map(Reports::dur), listOf("under 1 min", "1 min", "1 h", "1 h 30 min"), "durations")

    // ---- the day planner ----
    fun shape(d: String) = LocalDate.parse(d).let { DayShape(it, tt.day(it, Z, LAT, LNG, true), tt.day(it.plusDays(1), Z, LAT, LNG, true), 8.0, Z) }
    val sh = shape("2026-12-29")
    eq(hm(sh.wake), "05:55", "wake"); eq(hm(sh.bed), "21:55", "bed"); eq(hm(sh.ishaEnds), "23:46", "isha ends")
    eq(listOf("05:00", "07:00", "09:00", "14:00", "16:30", "17:40", "20:00").map { sh.seg(t("2026-12-29T$it")).id }, listOf("night", "barakah", "morning", "afternoon", "asr", "maghrib", "isha"), "parts of the day")
    val D = LocalDate.parse("2026-12-29")
    val mins = listOf(Library.get("adhkar-am")!!, Library.get("tilawah")!!)
    val tasks = listOf(
        Task("a", "Finish the form", 45, D), Task("b", "Print tags", 90, D.plusDays(3)), Task("c", "Email", 15, D.plusDays(1)), Task("d", "Old thing", 30, D.minusDays(9)),
        Task("e", "Someday", 30, null, 3), Task("f", "Big build", 180, D.plusDays(5)), Task("g", "Now thing", 60, null, 1))
    fun run(at: String, ts: List<Task> = tasks, ev: List<Event> = emptyList(), kept: Set<String> = emptySet(), closed: Set<String> = emptySet(), day: DayShape = sh, max: Int = 3, added: List<Added> = emptyList()) =
        Planner.plan(PlanInput(t(at), day, emptyMap(), ts, ev, added, mins, kept, closed, max))
    fun show(p: DayPlan) = p.entries.joinToString("\n") { "  ${hm(it.s)} to ${hm(it.e)} ${it.kind} ${it.title}" } + p.suggestions.joinToString("") { "\n  ? ${hm(it.s)} to ${hm(it.e)} ${it.item.title}" }
    val p1 = run("2026-12-29T09:05")
    println("A day from 9:05 AM, ${p1.freeMin} min free, ${p1.dueMin} due:\n" + show(p1))
    fun sound(p: DayPlan, what: String) {
        val x = p.entries.sortedBy { it.s }
        for (i in 1 until x.size) { n++; check(x[i].s >= x[i - 1].e) { "$what: ${x[i - 1].title} runs into ${x[i].title}" } }
        p.entries.filter { it.kind == Block.TASK }.forEach { n++; check(sh.seg(it.s) != Seg.MAGHRIB && it.e <= sh.bed) { "$what: ${it.title} in the wrong place" } }
        p.suggestions.forEach { g -> n++; check(p.entries.none { Span(it.s, it.e).hits(Span(g.s, g.e)) }) { "$what: suggestion ${g.item.title} overlaps" } }
    }
    p1.entries.filter { it.task?.id == "f" }.let { eq(it.map { x -> x.note + " " + (x.e - x.s) / MIN }, listOf("Part 1 of 2 90", "Part 2 of 2 90"), "long work goes in parts") }
    sound(p1, "morning"); eq(p1.entries.first { it.kind == Block.TASK }.title, "Finish the form", "due today first")
    eq(p1.entries.any { it.task?.id == "d" || it.task?.id == "e" }, false, "old and someday things don't crowd the day")
    eq(p1.waiting.map { it.id }.containsAll(listOf("d", "e")), true, "but they're still listed")
    eq(show(run("2026-12-29T09:05")), show(p1), "same input, same day")
    val p2 = run("2026-12-29T16:20"); println("From 4:20 PM:\n" + show(p2)); sound(p2, "evening")
    p2.entries.filter { it.kind == Block.TASK && sh.seg(it.s) == Seg.ASR }.forEach { n++; check(it.task!!.must(D)) { "only must do work after Asr" } }
    val p3 = run("2026-12-29T05:30", tasks, listOf(Event("Class", t("2026-12-29T14:30"), t("2026-12-29T16:30"))))
    eq(p3.entries.first { it.kind == Block.EVENT }.note, "Pray Asr right after, at 4:30. Its time runs until 5:29.", "a class over Asr")
    p3.entries.first { it.title == "Asr" }.let { eq(hm(it.s), "16:30", "Asr moves to right after the class"); eq(it.note, "Right after Class", "and says so") }; sound(p3, "class over asr")
    // a class that starts after the adhan: pray first. One that eats the whole window: step out
    run("2026-12-29T09:00", ev = listOf(Event("Lab", t("2026-12-29T12:50"), t("2026-12-29T14:00")))).entries.first { it.title == "Dhuhr" }.let { eq(hm(it.s), "12:30", "Dhuhr at its adhan, before a 12:50 class") }
    run("2026-12-29T09:00", ev = listOf(Event("Exam", t("2026-12-29T15:00"), t("2026-12-29T18:00")))).entries.first { it.kind == Block.EVENT }.note.let { eq(it, "Step out for Asr. Its time ends at 5:29, before this does.", "never says skip") }
    // places, deadlines and all day things
    run("2026-12-29T09:00", ev = listOf(Event("BIO 101", t("2026-12-29T13:30"), t("2026-12-29T14:45"), "North Science Hall, Room 174 - Springfield"), Event("HW 3", t("2026-12-29T23:59"), t("2026-12-29T23:59"), due = true))).let { p ->
        eq(p.entries.first { it.title == "Head to North Science Hall" }.let { hm(it.s) }, "13:15", "15 minutes to get there"); eq(p.entries.none { it.title == "HW 3" }, true, "a deadline takes no space") }
    val p4 = run("2026-12-29T20:00", listOf(Task("x", "One hour", 60, D), Task("y", "Forty", 40, D, 3))); eq(p4.move.map { it.id }, listOf("y"), "over capacity moves the smaller stake")
    val p5 = run("2026-12-29T09:05", emptyList()); sound(p5, "empty"); println("Nothing to do:\n" + show(p5))
    eq(p5.suggestions.size <= 3, true, "at most three"); p5.suggestions.firstOrNull { it.item.id == "duha" }?.let { n++; check(it.s >= sh.duha.s && it.e <= sh.duha.e) { "duha outside its window" } }
    eq(run("2026-12-29T09:05", emptyList(), max = 0).suggestions.size, 0, "none when turned off")
    eq(run("2026-12-29T09:05", emptyList(), closed = p5.suggestions.map { it.item.id }.toSet()).suggestions.size, 0, "dismissed ones count toward the three")
    val fri = shape("2027-01-01"); val p6 = run("2027-01-01T09:00", emptyList(), listOf(Event("Jummah", t("2027-01-01T12:30"), t("2027-01-01T13:00"))), day = fri)
    eq(p6.entries.none { it.kind == Block.EVENT }, true, "calendar Jummah merges with Jumu'ah"); eq(p6.entries.first { it.title == "Jumu’ah" }.let { hm(it.s) + hm(it.e) }, "12:1513:05", "jumuah block")
    // every day on the timetable stays sound at every hour
    var q = LocalDate.parse("2026-12-29")
    while (q.isBefore(tt.lastDay)) { val day = shape(q.toString()); for (h in 5..21) { val p = run("${q}T${"%02d".format(h)}:10", tasks.map { if (it.due == null) it else it.copy(due = it.due!!.plusDays(java.time.temporal.ChronoUnit.DAYS.between(D, q))) }, day = day)
        val x = p.entries.sortedBy { it.s }; for (i in 1 until x.size) { n++; check(x[i].s >= x[i - 1].e) { "$q $h: ${x[i - 1].title} runs into ${x[i].title}" } } }; q = q.plusDays(1) }
    eq(Khatmah.perDay(0, D, D.plusDays(30))!!.let { Math.round(it * 10) }, 201L, "604 pages in 30 days")
    // ---- what a day is ----
    eq(Hijri.of(LocalDate.parse("2027-02-08")), Hijri(1448, 9, 1), "Ramadan 1448"); eq(Hijri.of(LocalDate.parse("2027-02-08"), -1).ramadan, false, "shifted by a sighting")
    eq(Hijri.of(LocalDate.parse("2027-03-10"), -1).eid, true, "Eid a day later when shifted"); eq(Hijri.of(LocalDate.parse("2026-12-28")).label, "19 Rajab 1448", "hijri label")
    fun fast(d: String) = LocalDate.parse(d).let { Islamic.fast(it, Hijri.of(it))?.first }
    eq(listOf("2026-12-28", "2026-12-29", "2026-12-31", "2027-02-10", "2027-03-09", "2027-01-22").map(::fast), listOf("He sought out Mondays", null, "He sought out Thursdays", null, null, "One of the white days"), "fasting days")
    val eidA = Hijri(1448, 12, 11); eq(Islamic.fast(D, eidA), null, "no fasting on the days of Tashriq"); eq(Islamic.special(Hijri(1448, 9, 26)), "The last ten nights. Tonight is night 27, an odd one", "last ten")
    fun kind(d: String, k: DayKind) = LocalDate.parse(d).let { DayShape(it, tt.day(it, Z, LAT, LNG, true), tt.day(it.plusDays(1), Z, LAT, LNG, true), 8.0, Z, kind = k) }
    val ram = kind("2027-02-10", DayKind(ramadan = true, fastsNext = true)); val pr = run("2027-02-10T04:00", emptyList(), day = ram); println("Ramadan:\n" + show(pr)); sound(pr, "ramadan")
    eq(pr.entries.any { it.title == "Lunch" || it.title == "Breakfast" }, false, "no daytime meals in Ramadan"); eq(pr.entries.map { it.title }.containsAll(listOf("Suhoor", "Iftar and dinner", "Taraweeh")), true, "suhoor, iftar, taraweeh")
    n++; check(pr.entries.first { it.title == "Suhoor" }.e <= ram.slots[0].adhan) { "suhoor ends before Fajr" }
    val mon = kind("2027-01-04", DayKind(fasting = true)); val pm = run("2027-01-04T04:30", emptyList(), day = mon); eq(pm.entries.any { it.title == "Lunch" }, false, "fasting a Monday"); sound(pm, "monday fast")
    val eid = kind("2027-01-05", DayKind(eid = true)); eq(run("2027-01-05T07:00", tasks.map { it.copy(due = LocalDate.parse("2027-01-05")) }, day = eid).entries.none { it.kind == Block.TASK }, true, "no work on Eid")

    // ---- his day over this one ----
    val rows = Prophetic.rows(sh); eq(rows.map { it.id }, listOf("s-fajr2", "s-sit", "duha", "qaylulah", "s-dhuhr", "s-maghrib2", "s-isha2", "witr", "night"), "an ordinary Tuesday")
    eq(rows.filter { it.id in setOf("s-fajr2", "s-dhuhr", "s-maghrib2", "s-isha2") }.sumOf { it.rakat }, Prophetic.TWELVE, "adds up to twelve"); eq(Prophetic.twelve(setOf("s-fajr2", "s-dhuhr")), 8, "eight so far")
    rows.forEach { r -> n++; check(r.at in sh.span(r.band).let { b -> (b.s - HOUR)..(if (r.band == Band.ISHA) sh.nextWake else b.e) }) { "${r.id} outside ${r.band}" } }
    rows.first { it.id == "duha" }.let { n++; check(it.at in sh.duha.s..sh.duha.e) { "duha in a forbidden time" } }
    eq(Prophetic.rows(fri).map { it.id }.let { "s-ghusl" in it && "s-jumuah" in it && "s-dhuhr" !in it }, true, "Friday"); eq(Prophetic.rows(kind("2026-12-29", DayKind(travel = true))).map { it.id }, listOf("s-fajr2", "witr", "night"), "on the road")
    Band.entries.forEach { b -> n++; check(sh.span(b).let { it.e > it.s }) { "$b is empty" } }; eq(hm(sh.lastThird), "01:51", "last third starts")

    // ---- travelling ----
    val far = f; fun tr(at: String, r: Map<String, Rec>) = ev(at, r, near = false)
    val later = done("2026-12-29/fajr") + ("2026-12-29/dhuhr" to Rec(Plan.LATER))
    eq(tr("2026-12-29T13:00", later).gate.locked, false, "joining later keeps the phone open"); (tr("2026-12-29T15:20", later).gate as Gate.PrayHome).slot.let { eq(it.prayer, Prayer.DHUHR, "then Dhuhr first, in Asr's time") }
    eq((tr("2026-12-29T17:40", later).gate as Gate.PrayLate).slot.prayer, Prayer.DHUHR, "late only once Asr's time is over"); eq(tr("2026-12-29T15:20", far).gate is Gate.PrayHome, true, "Asr on its own")
    eq(tt.day(LocalDate.parse("2026-12-29"), Z, LAT, LNG, false, Method.ISNA).let { it[0].adhan > tue[0].adhan }, true, "ISNA Fajr is later"); eq(tt.day(LocalDate.parse("2026-12-29"), Z, LAT, LNG, false, laterAsr = true).let { it[2].adhan > tue[2].adhan + 30 * MIN }, true, "later Asr")
    eq(tt.day(LocalDate.parse("2026-12-29"), Z, LAT, LNG, false, Method.MAKKAH).let { hm(it[4].adhan) }, "18:59", "Umm al-Qura Isha is 90 min after Maghrib")

    // ---- learning, deadlines ----
    eq(Learn.pace(List(4) { Timed(30, 60) }), 1.0, "needs five"); eq(Learn.pace(listOf(30, 45, 39, 36, 90).map { Timed(30, it) }), 1.3, "middle value")
    eq(Planner.plan(PlanInput(t("2026-12-29T09:05"), sh, emptyMap(), listOf(Task("z", "Write", 40, D)), emptyList(), emptyList(), emptyList(), emptySet(), emptySet(), 0, pace = 1.5)).entries.first { it.kind == Block.TASK }.let { (it.e - it.s) / MIN }, 60L, "gives it the room it really takes")
    Risk.first(listOf(Task("r", "Report", 360, D.plusDays(1))), D, 1.0) { 120 }.let { eq(it!!.text, "Work due by Wednesday needs 6 h, and only 4 h is open before then.", "deadline risk") }
    eq(Risk.first(listOf(Task("r", "Report", 200, D.plusDays(1))), D, 1.0) { 120 }, null, "fits")

    // ---- clearing things out ----
    val noon = t("2026-12-29T12:00"); fun tk(id: String, title: String, m: Int? = 90, due: LocalDate? = D, made: Long = noon - 3 * HOUR, p: Int = 2, began: Long = 0) = Task(id, title, m, due, p, made = made, began = began)
    eq(Clear.tick(tk("1", "Big one", made = noon - 2 * MIN), noon), Why.BEFORE, "ticked two minutes after adding it"); eq(Clear.tick(tk("1", "Big one"), noon), Why.DONE, "there was time for it")
    eq(Clear.tick(tk("1", "Big one", made = noon - 2 * MIN, began = noon - MIN), noon), Why.DONE, "he started it here"); eq(Clear.tick(tk("1", "Old", made = 0), noon), Why.DONE, "unknown is taken at his word")
    eq(Clear.took(tk("1", "x", 30, began = noon - 45 * MIN), noon), 45, "timed"); eq(Clear.took(tk("1", "x", 30, began = noon - 9 * HOUR), noon), null, "left running"); eq(Clear.took(tk("1", "x", 30), noon), null, "never started")
    Clear.stale(listOf(tk("a", "Print the tags"), tk("b", "print the tags!", made = noon - HOUR), tk("c", "Old invoice", due = D.minusDays(19)), tk("d", "Email Omar"), tk("e", "Learn piano", due = null, p = 3, made = noon - 25 * 24 * HOUR), tk("g", "Fine")), listOf("Email Omar" to "2026-12-27"), D)
        .let { eq(it.map { s -> s.task.id + " " + s.guess.id }.sorted(), listOf("b unreal", "c before", "d before", "e dropped"), "stale things"); eq(it.first { s -> s.task.id == "d" }.reason, "You finished one like it on Dec 27", "says why") }

    // ---- sites ----
    fun site(b: String, mine: Set<String> = setOf("news.ycombinator.com"), reels: Boolean = true, gaze: Boolean = true) = Sites.check(b, mine, reels, gaze)
    eq(listOf("https://www.youtube.com/shorts/ab", "m.youtube.com/watch?v=1", "instagram.com/reels/", "instagram.com/direct/inbox", "tiktok.com/@x", "news.ycombinator.com/item", "ycombinator.com", "how to spell tiktok", "Search or type URL").map { site(it) },
        listOf(Sites.Why.REELS, null, Sites.Why.REELS, null, Sites.Why.REELS, Sites.Why.MINE, null, null, null), "sites"); eq(site("youtube.com/shorts/ab", reels = false), null, "off means off")
    eq(Sites.host(" HTTPS://www.Example.com/a?b"), "example.com", "host")

    // ---- calendar links ----
    val ics = """BEGIN:VCALENDAR
X-WR-CALNAME:Spring\, classes
BEGIN:VTIMEZONE
TZID:America/Phoenix
END:VTIMEZONE
BEGIN:VEVENT
UID:c1
SUMMARY:BIO 101\, lecture with a very long name that is fol
 ded onto the next line
DTSTART;TZID=America/Phoenix:20270111T133000
DTEND;TZID=America/Phoenix:20270111T144500
RRULE:FREQ=WEEKLY;BYDAY=MO,WE;UNTIL=20270430T065959Z
EXDATE;TZID=America/Phoenix:20270118T133000
LOCATION:Science Hall\, 174
BEGIN:VALARM
SUMMARY:not this one
END:VALARM
END:VEVENT
BEGIN:VEVENT
UID:c1
RECURRENCE-ID;TZID=America/Phoenix:20270113T133000
SUMMARY:BIO 101 moved
DTSTART;TZID=America/Phoenix:20270113T150000
DTEND;TZID=America/Phoenix:20270113T161500
END:VEVENT
BEGIN:VEVENT
UID:event-assignment-77
SUMMARY:HW 1 [2027Spring-BIO101]
DTSTART;VALUE=DATE:20270115
END:VEVENT
BEGIN:VEVENT
UID:q
SUMMARY:Quiz due
DTSTART:20270116T065900Z
DTEND:20270116T065900Z
END:VEVENT
BEGIN:VEVENT
UID:trip
SUMMARY:Trip
DTSTART;VALUE=DATE:20270114
DTEND;VALUE=DATE:20270116
END:VEVENT
BEGIN:VEVENT
UID:m
SUMMARY:First Friday
DTSTART;TZID="US Mountain Standard Time":20261204T190000
DURATION:PT1H30M
RRULE:FREQ=MONTHLY;BYDAY=1FR;COUNT=3
END:VEVENT
BEGIN:VEVENT
UID:x
STATUS:CANCELLED
SUMMARY:Gone
DTSTART:20270112T200000Z
DTEND:20270112T210000Z
END:VEVENT
END:VCALENDAR""".replace("\n", "\r\n")
    fun cal(a: String, b: String) = Ical.parse(ics, t("${a}T00:00"), t("${b}T00:00"), Z)
    eq(Ical.name(ics), "Spring, classes", "calendar name"); eq(Ical.isCalendar(ics), true, "is a calendar"); eq(Ical.isCalendar("<html>"), false, "a web page isn't")
    eq(cal("2027-01-11", "2027-01-21").filter { it.solid }.map { it.title.take(13) + " " + java.time.Instant.ofEpochMilli(it.s).atZone(Z).toLocalDateTime() }, listOf("BIO 101, lect 2027-01-11T13:30", "BIO 101 moved 2027-01-13T15:00", "BIO 101, lect 2027-01-20T13:30"), "weekly, with one moved and one skipped")
    cal("2027-01-11", "2027-01-12").first().let { eq(it.where, "Science Hall", "place"); eq(it.title.endsWith("folded onto the next line"), true, "long lines"); eq((it.e - it.s) / MIN, 75L, "length") }
    eq(cal("2027-01-15", "2027-01-16").filter { it.due }.map { it.title }, listOf("HW 1 [2027Spring-BIO101]", "Quiz due"), "deadlines, whole day or at a time"); eq(cal("2027-01-15", "2027-01-16").count { it.allDay }, 1, "a trip is all day, not a block")
    eq(cal("2026-12-01", "2027-06-01").filter { it.title == "First Friday" }.map { java.time.Instant.ofEpochMilli(it.s).atZone(Z).toLocalDate().toString() }, listOf("2026-12-04", "2027-01-01", "2027-02-05"), "first Friday, three times"); eq(cal("2027-05-01", "2027-08-01").size, 0, "stops when the term ends")

    // ---- lock-ins ----
    fun gym(at: Int? = null, part: Int = 0, mins: Int = 60) = LockIn("g", "Gym", "x", setOf(2), at = at, part = part, mins = mins)
    fun trip(w: LockIn, at: String = "2026-12-29T09:00", ev: List<Event> = emptyList(), day: DayShape = sh, want: Long? = w.at?.let { day.at(it / 60, it % 60) }) =
        PlanInput(t(at), day, emptyMap(), tasks, ev, emptyList(), emptyList(), emptySet(), emptySet(), 0, trips = listOf(Trip("k", w, "the gym", want)))
    fun landed(i: PlanInput) = Planner.trips(i).firstOrNull { it.kind == Block.EVENT }
    landed(trip(gym(17 * 60 + 30))).let { eq(hm(it!!.s), "19:30", "an hour at 5:30 fits only after Isha"); eq(it.note, "Moved from 5:30, so Maghrib comes first", "and says why") }
    landed(trip(gym(10 * 60))).let { eq(hm(it!!.s) + it.note, "10:00", "a clear time stays") }; landed(trip(gym(17 * 60 + 30, mins = 30))).let { eq(hm(it!!.s), "18:10", "half an hour fits right after Maghrib") }; landed(trip(gym(mins = 45))).let { eq(hm(it!!.s), "16:30", "finds the time after Asr by itself") }
    landed(trip(gym(14 * 60), ev = listOf(Event("Lab", t("2026-12-29T13:30"), t("2026-12-29T15:00"))))).let { eq(it!!.note, "Moved from 2:00, so Lab comes first", "around a class") }
    eq(landed(trip(gym(part = LockIn.MORNING))).let { hm(it!!.s) < "11:00" }, true, "morning"); eq(landed(trip(gym(), day = ram, at = "2027-02-10T09:00")) != null, true, "still finds room in Ramadan")
    eq(landed(trip(gym(), at = "2026-12-29T09:00")), landed(trip(gym(), at = "2026-12-29T20:00")), "doesn't slide as the day goes on"); eq(landed(trip(gym(mins = 600))), null, "no room")
    for (h in 5..21) for (m in listOf(0, 20, 40)) { val i = trip(gym(h * 60 + m)); val p = Planner.plan(i); sound(p, "gym at $h:$m"); n++
        p.entries.filter { it.trip != null }.forEach { g -> check(p.entries.none { it.kind == Block.PRAYER && it.s < g.e && it.e > g.s }) { "gym at $h:$m sits on a prayer" } } }
    Planner.later(trip(gym(10 * 60), at = "2026-12-29T15:00"), "k")!!.let { eq(hm(it), "19:30", "later today, clear of every prayer") }
    eq(listOf("2026-12-29", "2026-12-30").map { gym().on(LocalDate.parse(it)) }, listOf(true, false), "Tuesdays"); eq(LockIn("o", "Visit", "x", date = "2027-01-02").on(LocalDate.parse("2027-01-02")), true, "one time")
    run("2026-12-29T09:00", ev = listOf(Event("Lunch class", t("2026-12-29T13:15"), t("2026-12-29T14:00")))).entries.first { it.title == "Lunch" }.let { eq(hm(it.s), "14:00", "lunch slides past a class") }

    // ---- texts ----
    Texts.behind.flatMap { it.second }.let { l -> eq(l.map { it.first }.toSet().size, l.size, "every saying has its own name"); l.forEach { (k, s) -> n++; check(s.ar.any { c -> c in '\u0621'..'\u064A' } && s.cite.isNotEmpty() && s.en.isNotEmpty()) { k } } }
    Texts.library.keys.forEach { n++; check(Library.get(it) != null) { it } }; Adhkar.sets.mapNotNull { it.item }.forEach { n++; check(Library.get(it) != null) { it } }
    Hearts.all.forEach { (k, l) -> n++; check(l.first().firm && l == l.sortedByDescending { it.firm }) { "$k should start with the firm ones" } }
    run {
        eq(Juz.START.toList() == Juz.START.sorted() && Juz.START.size == 30, true, "juz table"); eq(Juz.of(604), 30, "last page"); eq(Juz.of(21), 1, "end of the first"); eq((1..30).sumOf { Juz.end(it) - Juz.START[it - 1] + 1 }, 604, "all 604 pages in a juz")
        var m = Juz.turn(Juz.turn(Juz.NONE, 30), 30); eq(Juz.carried(m), 1, "memorized"); m = Juz.turn(m, 29); eq(Juz.carried(m), 1, "working on it isn't carrying it"); m = Juz.turn(m, 29); m = Juz.turn(Juz.turn(m, 1), 1); eq(Juz.carried(m), 3, "three")
        val d0 = LocalDate.parse("2026-12-29"); val want = listOf(1, 29, 30).flatMap { Juz.START[it - 1]..Juz.end(it) }.toSet()
        for (n in listOf(1, 7, 15, 30, 60)) { eq((0L until n).flatMap { Juz.today(m, n, d0.plusDays(it)) }.toSet(), want, "all of it within $n days"); eq((0L until 40).all { Juz.today(m, n, d0.plusDays(it)).isNotEmpty() }, true, "something every day") }
        eq(Juz.today(Juz.NONE, 30, d0), emptyList<Int>(), "nothing marked"); eq(Juz.label(listOf(582, 583, 584)), "Juz 30, pages 582 to 584", "label"); eq(Juz.label(listOf(21, 562)), "Juz 1, page 21, then Juz 29, page 562", "two places"); eq(Juz.map("junk"), Juz.NONE, "bad map")
        val a = Timetable.NONE.day(LocalDate.parse("2026-06-21"), Z, 33.424, -111.937, false, Method.MOON); val b = Timetable.NONE.day(LocalDate.parse("2026-06-21"), Z, 33.424, -111.937, false, Method.ISNA)
        eq(a.zipWithNext().all { (x, y) -> x.adhan < y.adhan }, true, "moonsighting order"); eq(a[3].adhan in b[3].adhan..b[3].adhan + 5 * MIN, true, "same sunset, give or take its own margin")
    }
    // ---- adhkar and their sources ----
    fun bare(s: String) = s.filter { it in '\u0621'..'\u064A' || it == ' ' }.replace(Regex("[أإآ]"), "ا").replace(Regex(" +"), " ").trim()
    for (x in Adhkar.sets) {
        val all = x.all + x.more; eq(all.map { it.id }.toSet().size, all.size, "${x.id}: no repeats")
        for (y in all) { n++; check(y.ar.any { it in '\u0621'..'\u064A' } && y.en.isNotEmpty() && y.name.isNotEmpty() && y.times >= 1 && y.src.isNotEmpty()) { y.id }; y.src.forEach { check(it in Adhkar.sources) { "$it is missing" } } }
        eq(x.all.flatMap { it.src }.none { Adhkar.sources.getValue(it).level == Level.DIFFER }, true, "${x.id}: only agreed ones up top"); eq(x.more.all { y -> y.src.all { Adhkar.sources.getValue(it).level == Level.DIFFER } }, true, "${x.id}: the rest are marked")
        eq(all.all { y -> y.choices.isEmpty() || y.times in y.choices }, true, "${x.id}: picks")
    }
    for ((k, s) in Adhkar.sources) { n++
        check(s.who.isNotEmpty() && s.ar.length > 20 && s.story.length > 20 && s.at.isNotEmpty()) { k }; check(s.ar.count { it == '«' } == s.ar.count { it == '»' }) { "$k: quotes" }
        val weak = s.grades.any { "weak" in it.second || "made up" in it.second }; eq(weak, s.level == Level.DIFFER, "$k: graded as it says"); if (s.level == Level.BOTH) check((listOf(s.at) + s.also).let { l -> l.any { "Bukhari" in it } && l.any { "Sahih Muslim" in it } }) { "$k: both" }
        check(listOf(s.who, s.story, s.promise, s.note, s.at).none { "\u2014" in it || "\u2013" in it }) { "$k: dashes" }
    }
    fun set(id: String) = Adhkar.sets.first { it.id == id }
    for (id in listOf("morning", "evening", "sleep")) eq(set(id).all.filter { it.id in setOf("ikhlas", "falaq", "nas") }.map { it.id to it.times }, listOf("ikhlas" to 3, "falaq" to 3, "nas" to 3), "$id: each surah on its own")
    eq(set("after").all.filter { it.id in setOf("subhan", "hamd", "akbar") }.map { it.times }, listOf(33, 33, 33), "after salah"); eq(set("sleep").all.filter { it.id in setOf("subhan", "hamd", "akbar") }.map { it.times }, listOf(33, 33, 34), "at bedtime"); eq(set("sleep").all.last().id, "submit", "the last words")
    for ((id, src) in listOf("master" to "master", "unseen" to "unseen", "withhold" to "withhold", "sincere" to "sincere", "submit" to "submit", "first-last" to "first-last", "by-am" to "byyou", "night" to "sovereign")) { val y = Adhkar.sets.flatMap { it.all }.first { it.id == id }; val s = bare(Adhkar.sources.getValue(src).ar); eq(bare(y.ar).split(" ").chunked(5).all { it.joinToString(" ") in s || id == "night" }, true, "$id is word for word") }
    set("after").let { x ->
        eq(x.all.filter { it.id in setOf("ikhlas", "falaq", "nas") }.map { it.times to it.ends }, listOf(1 to 3, 1 to 3, 1 to 3), "once, and three times after Fajr and Maghrib"); eq(x.all.first { it.id == "guards" }.let { it.times to it.at }, 10 to listOf("fajr", "maghrib"), "the ten follow both of them")
        eq((x.all + x.more).flatMap { it.at }.toSet(), setOf("fajr", "maghrib"), "only those two differ"); eq(x.all.takeWhile { it.at.isEmpty() } + x.all.filter { it.at.isNotEmpty() }, x.all, "their own come last")
    }
    eq(bare(set("after").all.first { it.id == "withhold" }.ar).endsWith("ذا الجد منك الجد"), true, "whole to the end")

    // ---- updates ----
    run {
        val me = Update.Found("z", 4, "0.3.1", setOf("k")); fun a(f: Update.Found?) = Update.judge(me, f)
        eq(listOf(a(me.copy(code = 5)), a(me), a(me.copy(code = 3)), a(me.copy(code = 9, keys = setOf("other"))), a(me.copy(code = 9, keys = emptySet())), a(me.copy(pkg = "other", code = 9)), a(null)), listOf(Update.Answer.NEWER, Update.Answer.SAME, Update.Answer.OLDER, Update.Answer.OTHER_KEY, Update.Answer.OTHER_KEY, Update.Answer.OTHER_APP, Update.Answer.BROKEN), "only a newer one with the same key")
        eq(Update.tag("https://github.com/SamiSalah221/zawiya/releases/tag/v0.4.1"), "v0.4.1", "the version in its address"); eq(Update.tag("https://github.com/SamiSalah221/zawiya/releases"), null, "nothing out yet"); eq(Update.tag(null), null, "no answer")
        eq(listOf("v0.4.1", "v0.5", "v1.0.0", "v0.3.10", "v0.3.1", "v0.3", "v0.3.0", "0.2.9").map { Update.later(it, "0.3.1") }, listOf(true, true, true, true, false, false, false, false), "later versions only"); eq(Update.later("v0.4.0.1", "0.4.0"), true, "one more part")
        eq(Update.file("v0.4.1"), "https://github.com/SamiSalah221/zawiya/releases/download/v0.4.1/Zawiya.apk", "its file")
    }

    // ---- suggestions ----
    run {
        val l = Suggest.link(Suggest.Kind.WRONG, "Asr & \"later\" #2\nIt’s 5% off, أذان العصر 🕌", "0.4.0", "Pixel 9, Android 16"); eq(l.startsWith("https://github.com/SamiSalah221/zawiya/issues/new?template=2-problem.yml&title="), true, "opens its form")
        val q = l.substringAfter('?').split('&').associate { it.substringBefore('=') to java.net.URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        eq(q["problem"], "Asr & \"later\" #2\nIt’s 5% off, أذان العصر 🕌", "every letter survives the link"); eq(q["title"], "Problem: Asr & \"later\" #2", "the first line names it"); eq(q["version"] to q["phone"], "0.4.0" to "Pixel 9, Android 16", "a problem says which version")
        eq("phone=" in Suggest.link(Suggest.Kind.IDEA, "More colors", "0.4.0", "Pixel 9"), false, "an idea doesn't need the phone")
        for (long in listOf("word ".repeat(4000), "ذكر ".repeat(4000), "🕌".repeat(4000))) { val x = Suggest.link(Suggest.Kind.TEXT, long, "", ""); eq(x.length < 8000, true, "a long one still fits in a link"); eq("%EF%BF%BD" in x || "%3F" in x, false, "and isn't cut through a letter") }
        eq(Suggest.title(Suggest.Kind.IDEA, "a ".repeat(100)).length < 90, true, "short titles")
    }

    // ---- where someone is ----
    eq(listOf("us", "GB", "sa", "eg", "pk", "ma", "id", "").map { Method.near(it) }, listOf(Method.ISNA, Method.MOON, Method.MAKKAH, Method.EGYPT, Method.KARACHI, Method.MWL, Method.MWL, Method.MWL), "a first guess for each country")
    eq(Timetable.place("# name: A masjid\n# at: 51.5, -0.12\njumuah,13:00"), Triple("A masjid", 51.5, -0.12), "whose timetable it is"); eq(Timetable.place("# name: A masjid\njumuah,13:00"), null, "a timetable has to say where")
    File(args[0]).parentFile.listFiles().orEmpty().forEach { f -> val x = f.readText(); val p = Timetable.place(x); n++; check(f.name.matches(Regex("[a-z0-9-]+\\.csv")) && p != null && p.first.length in 3..60 && p.second in -90.0..90.0 && p.third in -180.0..180.0) { "${f.name}: needs a name and a place" }
        val tt = Timetable.parse(x); check(tt.lastDay != null) { "${f.name}: no days" }; for (d in x.lines().filter { it.startsWith("20") }.map { LocalDate.parse(it.take(10)) }) { n++; tt.day(d, ZoneId.of("UTC"), p!!.second, p.third, true).let { l -> check(l.zipWithNext().all { (a, b) -> a.adhan < b.adhan } && l.all { s -> s.jumuah || s.iqamahs.all { it >= s.adhan && it - s.adhan < 3 * HOUR } }) { "${f.name}, $d: times out of order" } } } }

    // ---- what strict mode leaves ----
    run {
        val inst = "com.google.android.packageinstaller"; val ask = "com.google.android.permissioncontroller"; val set = StrictPages.SETTINGS
        fun leave(pkg: String, w: String, sent: Boolean, vararg on: String) = StrictPages.leave(pkg, w, listOf("Zawiya", "Zāwiya"), "Zawiya prayer lock", sent) { q -> on.any { it.contains(q, true) } }
        eq(leave(inst, "PackageInstallerActivity", false, "Zāwiya", "Do you want to update this app?", "Update", "Cancel"), false, "updating goes through"); eq(leave(inst, "InstallInstalling", false, "Zawiya", "Installing…"), false, "and installing")
        eq(leave(inst, "android.app.AlertDialog", false, "Zāwiya", "Do you want to uninstall this app?"), true, "removing doesn't"); eq(leave(inst, "UninstallerActivity", true, "Zāwiya", "هل تريد"), true, "in any language, or right after a pass"); eq(leave(inst, "UninstallerActivity", false, "Instagram", "Do you want to uninstall this app?"), false, "other apps are his business")
        eq(leave(ask, "x.GrantPermissionsActivity", false, "Allow Zāwiya to read your calendar?"), false, "questions Zawiya asks"); eq(leave(ask, "x.ManagePermissionsActivity", false, "Zāwiya", "Location"), true, "taking permissions away"); eq(leave(ask, "x.ManagePermissionsActivity", true, "Zāwiya", "Allow all the time"), false, "unless Zawiya sent him")
        for (sent in listOf(true, false)) { eq(leave(set, "SubSettings", sent, "Zawiya prayer lock", "Off"), true, "the lock's own switch, $sent"); eq(leave(set, "SpaActivity", sent, "Zāwiya", "Open", "Uninstall", "Force stop"), true, "its app page, $sent") }
        eq(leave(set, "SpaActivity", true, "Zāwiya", "Allow from this source"), false, "letting it update itself"); eq(leave(set, "SpaActivity", false, "Zāwiya", "Allow from this source"), true, "found by himself"); eq(leave(set, "Settings", false, "Wi-Fi", "Display"), false, "the rest of settings"); eq(leave("com.android.chrome", "Main", false, "Zawiya", "uninstall"), false, "any other app")
    }

    // ---- other languages ----
    run {
        val w = "# a note\nPray {0}\nصلِّ {0}\n\nAsr\nالعصر\n\n# of page\nصفحة واحدة | صفحتان | # صفحات | # صفحة\n\nand\nو\n"
        eq(Words.parse(w).size, 4, "notes aren't phrases"); eq(say("Pray {0}", "Asr") to Reports.plural(3, "page"), "Pray Asr" to "3 pages", "English needs no file"); eq(say("{0}. {1}.", "Is it on?", "Done."), "Is it on? Done.", "one full stop is enough")
        Words.use(Lang.AR, w); eq(say("Pray {0}", "Asr"), "صلِّ العصر", "what's filled in is translated too"); eq(say(" and ") + "|" + say(" Asr "), " و| العصر ", "and is written onto the next word, and spaces stay"); eq(say("Not there {0}", 5), "Not there 5", "English when it's missing")
        eq(listOf(1, 2, 3, 10, 11, 100, 103).map { Reports.plural(it, "page") }, listOf("صفحة واحدة", "صفحتان", "3 صفحات", "10 صفحات", "11 صفحة", "100 صفحة", "103 صفحات"), "Arabic counts"); eq(Reports.plural(2, "task"), "2 tasks", "a word nobody translated")
        val z = ZoneId.of("UTC"); val one = LocalDate.parse("2026-12-29").atTime(13, 5).atZone(z).toInstant().toEpochMilli(); eq(Say.clock(one, z).filter { it.isDigit() || it == ':' }, "1:05", "digits stay 0 to 9")
        Words.use(Lang.TR, null); eq(Say.clock(one, z), "13:05", "a day of 24 hours"); Words.h24 = false; eq(Say.clock(one, z).startsWith("1:05"), true, "unless the phone says 12"); Words.h24 = null
        Words.use(Lang.EN, null); eq(Say.clock(one, z) to Say.bare(one, z), "1:05 PM" to "1:05", "English again"); eq(Say.far(1450f), "0.9 miles", "miles"); Say.feet = false; eq(Say.far(1450f) to Say.far(433f), "1.5 km" to "430 m", "meters elsewhere"); Say.feet = true
        val fa = "Pray {0}\n{0} \u0631\u0627 \u0628\u062e\u0648\u0627\u0646\n\nAsr\n\u0639\u0635\u0631\n\n# of page\n# \u0635\u0641\u062d\u0647\n"
        Words.use(Lang.FA, fa); eq(Lang.of("fa") to Lang.FA.rtl, Lang.FA to true, "Persian reads right to left"); eq(say("Pray {0}", "Asr"), "\u0639\u0635\u0631 \u0631\u0627 \u0628\u062e\u0648\u0627\u0646", "a prayer fills in, in Persian")
        eq(listOf(1, 5).map { Reports.plural(it, "page") }, listOf("1 \u0635\u0641\u062d\u0647", "5 \u0635\u0641\u062d\u0647"), "Persian counts with one form"); eq(say(", ") + Say.stop("x"), "\u060c x.", "its comma, and an ordinary full stop"); eq(listOf(309_900L, 3_723_000L, -5L).map { Say.count(it) }, listOf("05:09", "1:02:03", "00:00"), "a countdown is in 0 to 9")
        eq(Say.clock(one, z), "13:05", "a day of 24 hours in Persian"); Words.h24 = false; eq(Say.clock(one, z).startsWith("1:05"), true, "digits stay 0 to 9 with AM and PM"); Words.h24 = null
        eq(Say.long(LocalDate.parse("2026-12-29")).filter { it.isDigit() }, "29", "and in a date"); Words.use(Lang.EN, null)
        for (f in File(args[0]).parentFile.resolveSibling("words").listFiles().orEmpty()) { val l = Lang.of(f.name.removeSuffix(".txt")); check(l != null && l != Lang.EN) { "${f.name}: not a language Zawiya knows" }
            fun holes(s: String) = Regex("\\{\\d\\}").findAll(s).map { it.value }.toSortedSet()
            for ((k, v) in Words.parse(f.readText())) { n++; check(k.startsWith(Words.COUNT) || holes(k) == holes(v)) { "${f.name}: \"$k\" lost a {0}" } }
            Words.use(l, f.readText()); Parts.NAMES.map { say(it) }.let { names -> n++; check(names.distinct().size == names.size) { "${f.name}: two parts of the day share a name, $names" } }; Words.use(Lang.EN, null) }
    }
    eq((1..604).map(Mushaf::surah).distinct().size > 80, true, "surah of a page"); eq(Mushaf.valid, true, "mushaf table")
    iqamahRules(tt)
    // each part of the app can keep its rules in a file of its own, next to this one
    heartRules()
    lockRules(tt)
    glanceRules(File(args[0]))
    standRules()
    masjidRules(File(args[0]).absoluteFile.parentFile.parentFile)
    semesterRules()
    afterRules()
    levelRules()
    suggestRules()
    elsewhereRules(tt)
    recitedRules()
    spellRules()
    setupRules()
    learnRules(File(args[0]).absoluteFile.parentFile.parentFile)
    reciteRules(File(args[0]).absoluteFile.parentFile.parentFile.resolve("../../../..").normalize())
    dayLevelRules()
    guideRules()
    doorsRules(File(args[0]).absoluteFile.parentFile.parentFile.parentFile)
    findRules(File(args[0]).absoluteFile.parentFile.parentFile)
    frontRules()
    colorRules()
    setupSkyRules()
    hourRules()
    taskPicRules()
    motionRules()
    archRules()
    backRules()
    placeRules(sh, tt)

    println("$n checks passed")
}
