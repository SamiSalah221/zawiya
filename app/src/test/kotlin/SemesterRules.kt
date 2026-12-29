import com.samisalah.zawiya.core.*
import java.time.*

/** Made up terms, held up against the prayers. Each one is also checked minute by minute, the slow and plain way. */
private class Term0(val z: ZoneId, val lat: Double, val lng: Double, val from: String, val to: String, val method: Method = Method.ISNA, val khutbahs: List<String> = listOf("13:00"), val go: Int = 15) {
    val a: LocalDate = LocalDate.parse(from); val b: LocalDate = LocalDate.parse(to)
    val events = ArrayList<Event>()
    fun one(t: String, d: LocalDate, s: String, e: String) { val x = LocalTime.parse(s); val y = LocalTime.parse(e); events += Event(t, Timetable.at(d, x, z), Timetable.at(if (y > x) d else d.plusDays(1), y, z)) }
    /** [days] are letters of MTWRFSU. */
    fun week(t: String, days: String, s: String, e: String, first: String = from, last: String = to, off: List<String> = emptyList()): Term0 {
        var d = LocalDate.parse(first); while (!d.isAfter(LocalDate.parse(last))) { if ("MTWRFSU"[d.dayOfWeek.value - 1] in days && d.toString() !in off) one(t, d, s, e); d = d.plusDays(1) }; return this
    }
    val days by lazy { Semester.days(a, b) { if (Timetable.sunless(it, lat, lng)) emptyList() else Timetable.NONE.day(it, z, lat, lng, khutbahs.isNotEmpty(), method, false, Timetable.GAPS, khutbahs.map(LocalTime::parse)) } }
    fun check(out: Set<String> = emptySet()) = Semester.check(events, days, a, b, z, go, out)
}
private const val PLAN = "PLAN"; private const val TIGHT = "TIGHT"
private fun Semester.Term.of(title: String) = all.first { it.course.title == title }
private fun Semester.Judged.on(p: Prayer, f: String) = findings.filter { it.prayer == p && !it.jumuah && it.fit.name == f }.flatMap { it.dates }.toSortedSet()

/** Counts free minutes one at a time, and agrees with the rules on every day a prayer has no opening. */
private fun slow(x: Term0, r: Semester.Term, what: String) {
    val on = r.all.associateBy { it.course.title }
    for (l in x.days.values) for (s in l) {
        if (s.jumuah || s.prayer == Prayer.ISHA) continue
        val end = maxOf(s.ends, s.adhan + 15 * MIN); val hit = x.events.filter { it.s < end && it.e > s.adhan && it.s >= Timetable.at(x.a, LocalTime.MIN, x.z) }; if (hit.isEmpty()) continue
        var best = 0; var run = 0; var t = s.adhan; while (t < end) { if (hit.none { t in it.s until it.e }) { run++; best = maxOf(best, run) } else run = 0; t += MIN }
        val said = hit.any { h -> Instant.ofEpochMilli(h.s).atZone(x.z).toLocalDate() in on.getValue(h.title).on(s.prayer, PLAN) }
        eq(said, best < 5, "$what: ${s.key} with $best free minutes")
        if (best >= 5) { val d = hit.any { h -> Instant.ofEpochMilli(h.s).atZone(x.z).toLocalDate() in on.getValue(h.title).on(s.prayer, TIGHT) }; if (best < 15) eq(d, true, "$what: ${s.key} is close, with $best minutes") }
    }
}

fun semesterRules() {
    val phx = ZoneId.of("America/Phoenix"); val nyc = ZoneId.of("America/New_York"); val ldn = ZoneId.of("Europe/London"); val osl = ZoneId.of("Europe/Oslo")
    fun d(s: String) = LocalDate.parse("2026-$s")

    // ---- which events are one class ----
    run {
        val x = Term0(phx, 33.45, -112.07, "2026-08-20", "2026-12-04")
        x.week("Art History", "M", "15:00", "16:15").week("art  history ", "W", "15:00", "16:15"); x.one("Art History", d("09-11"), "15:00", "16:15"); x.one("Art History", d("12-03"), "17:00", "19:00")
        x.week("BIO 210: Cells", "T", "09:00", "10:00", last = "2026-10-01").week("BIO 210: Genes", "T", "09:00", "10:00", first = "2026-10-02").week("BIO 210 Lab", "T", "11:00", "12:00")
        var n = 0; var w = d("08-20"); while (w < d("12-04")) { n++; x.one("Seminar, week $n", w, "10:00", "10:50"); w = w.plusDays(7) }
        x.week("Drawing (30122)", "F", "09:00", "09:50").week("Dhuhr", "MTWRF", "13:00", "13:15").week("Friday Prayer", "F", "13:00", "14:00").week("Calculus 1", "R", "13:00", "13:50").week("Calculus 2", "R", "14:00", "14:50")
        x.events += Event("Reading week", Timetable.at(d("10-12"), LocalTime.MIN, phx), Timetable.at(d("10-17"), LocalTime.MIN, phx), allDay = true); x.events += Event("Essay", 5, 5, due = true)
        val c = Semester.courses(x.events, phx); fun of(t: String) = c.filter { it.title == t }
        eq(c.map { it.title }.toSet(), setOf("Art History", "BIO 210", "BIO 210 Lab", "Seminar", "Drawing (30122)", "Calculus 1", "Calculus 2"), "one name for each class, and no prayers, deadlines or whole days")
        val ds = c.filter { Clear.plain(it.title) == "art history" }; eq(ds.map { it.once }, listOf(false, true, true), "one extra meeting stands on its own"); eq(ds[0].line, "Mon and Wed, 3:00 to 4:15 PM", "how it reads"); eq(ds[0].span, "Aug 24 to Dec 2", "first and last")
        eq(of("BIO 210").single().meets.size, 15, "the same course code at the same time is one class"); eq(of("Seminar").single().meets.size, 16, "so are numbered weeks")
        eq(ds.last().line, "Dec 3, 5:00 to 7:00 PM", "once"); eq(Semester.range(LocalTime.of(11, 0), LocalTime.of(12, 15)), "11:00 AM to 12:15 PM", "over noon")
        eq(listOf("Jumu’ah at the center", "Isha", "Salah", "Friday prayer", "Asr prayer").map(Semester::isPrayer), List(5) { true }, "prayers on a calendar"); eq(listOf("Prayer shawl knitting circle", "Prayer in world religions", "Study with Isha", "ASR 101").map(Semester::isPrayer), listOf(false, false, false, true), "names and courses aren't, mostly")
    }

    // ---- fall in Phoenix, no clock change ----
    run {
        val x = Term0(phx, 33.45, -112.07, "2026-08-20", "2026-12-20").week("Pottery", "TR", "16:30", "19:15", last = "2026-12-04").week("Algebra", "MW", "15:00", "16:15", last = "2026-12-04")
        val r = x.check(); slow(x, r, "Phoenix"); val p = r.of("Pottery"); val m = p.findings.first()
        eq(r.of("Algebra").fit, Semester.Fit.FINE, "a class with room before and after"); eq(r.summary, "2 classes, 1 needs a plan.", "the first sentence")
        eq(m.what to m.whenever, "The whole time for Maghrib falls inside it." to "From Oct 6 to Dec 3, on 18 days.", "Maghrib walks into an evening class"); eq(m.spans.size, 1, "one stretch"); eq(r.clocks(p.course), null, "no clock change")
        for (c in m.checks) check(c.slot.adhan - c.meet.s >= -5 * MIN && c.slot.ends - c.meet.e < 5 * MIN) { "not really inside on ${c.date}" }
        val (s, e) = m.safe!!; for (c in m.checks) check(Timetable.at(c.date, s, phx) >= c.slot.adhan && Timetable.at(c.date, e, phx) + 10 * MIN <= minOf(c.slot.ends, c.meet.e)) { "$s to $e doesn't work on ${c.date}" }
        eq(p.findings.first { it.fit == Semester.Fit.TIGHT }.let { it.what to it.how.substringBefore(" Its") }, "Only 5 to 8 min for Maghrib after it ends." to "Pray right after it ends, before anything else.", "the days before that are close")
        val w = Semester.picture(r, p, Prayer.MAGHRIB); eq(w.weeks.size, 16, "a week for each week"); eq(w.weeks.count { it.fit == Semester.Fit.PLAN }, 9, "nine of them are covered"); eq(w.start to w.end, 990 to 1155, "the class stays where it is"); check(w.weeks.first().adhan > w.weeks.last().adhan + 90) { "the prayer moves" }
        eq(x.check(setOf(p.course.id)).let { it.all.size to it.left }, 1 to 1, "leaving one out")
    }

    // ---- the clocks change in the middle of the term ----
    run {
        val rest = listOf("2026-11-24", "2026-11-26"); val x = Term0(nyc, 40.71, -74.0, "2026-08-27", "2026-12-20").week("World History", "TR", "16:15", "18:05", last = "2026-12-08", off = rest).week("Statistics", "MW", "15:30", "18:20", last = "2026-12-08")
        val r = x.check(); slow(x, r, "New York"); val h = r.of("World History"); val m = h.findings.first()
        eq(r.clocks(h.course), d("11-01"), "the day the clocks change"); eq(h.on(Prayer.MAGHRIB, PLAN).first(), d("11-03"), "fine until the clocks change"); eq(h.on(Prayer.MAGHRIB, TIGHT).size, 0, "and then all at once"); eq(m.dates.none { it.toString() in rest }, true, "a week off isn't counted")
        eq(m.spans.size, 1, "and doesn't split the stretch"); eq(m.whenever, "From Nov 3 to Dec 8, on 9 days.", "in one sentence"); val w = Semester.picture(r, h, Prayer.MAGHRIB).weeks; eq(w.count { !it.held }, 1, "the week off shows as a gap")
        eq(h.course.line, "Tue and Thu, 4:15 to 6:05 PM", "one class on both sides of the change"); val i = w.indexOfFirst { it.date >= d("11-01") }; check(w[i - 1].adhan - w[i].adhan > 60) { "an hour earlier overnight" }
        val y = Term0(ldn, 51.5, -0.12, "2026-09-25", "2027-01-20", Method.MOON).week("Economics", "MR", "16:00", "18:00", first = "2026-09-28", last = "2026-12-11"); val q = y.check(); slow(y, q, "London"); val e = q.of("Economics")
        eq(q.clocks(e.course), d("10-25"), "London changes a week earlier"); eq(e.on(Prayer.MAGHRIB, PLAN).let { it.first() to it.last() }, d("11-02") to d("12-03"), "Maghrib in London"); eq(e.on(Prayer.MAGHRIB, TIGHT).toList(), listOf(d("10-26"), d("10-29"), d("12-07"), d("12-10")), "close on either side")
    }

    // ---- nights ----
    run {
        val x = Term0(phx, 33.45, -112.07, "2026-08-20", "2026-12-04").week("Night Lab", "W", "18:30", "21:30").week("Late shift", "SU", "18:00", "02:30").week("Ward shift", "R", "22:00", "07:20").week("Swimming", "M", "05:00", "07:10")
        val r = x.check(); slow(x, r, "nights"); eq(r.of("Night Lab").findings.first { it.prayer == Prayer.ISHA }.let { it.fit to it.what }, Semester.Fit.FINE to "Isha has room right after it ends.", "Isha after a night class")
        val l = r.of("Late shift").findings.first { it.prayer == Prayer.ISHA }; eq(listOf(l.late, l.every, l.ask, "ask yours" in l.how), listOf(true, true, true, true), "only after the middle of the night, so it says scholars differ"); eq(l.dates.all { it.dayOfWeek.value > 5 }, true, "a shift past midnight belongs to the day it starts")
        eq(r.of("Late shift").course.let { it.work to it.line }, true to "Sat and Sun, 6:00 PM to 2:30 AM", "a shift"); val f = r.of("Ward shift").findings.filter { it.prayer == Prayer.FAJR }; check(f.any { it.fit == Semester.Fit.PLAN }) { "Fajr inside a night shift" }; eq(f.flatMap { it.checks }.all { it.slot.date == it.date.plusDays(1) }, true, "the next morning's Fajr")
        eq(r.of("Ward shift").findings.none { it.prayer == Prayer.ISHA && it.fit != Semester.Fit.FINE }, true, "Isha fits before it"); check(r.of("Swimming").on(Prayer.FAJR, PLAN).isNotEmpty()) { "Fajr inside an early practice" }
    }

    // ---- back to back ----
    run {
        val x = Term0(phx, 33.45, -112.07, "2026-12-01", "2026-12-18").week("Physics", "TR", "12:00", "13:30").week("Physics Lab", "TR", "13:30", "15:00").week("Ethics", "TR", "15:05", "16:20").week("Studio", "TR", "16:30", "18:00").week("Poetry", "MW", "12:45", "14:00").week("Drama", "MW", "14:05", "15:30")
        val r = x.check(); slow(x, r, "back to back"); val a = r.of("Physics").findings.first()
        eq(a.what, "The whole time for Dhuhr falls inside it and Physics Lab.", "a run of classes"); check(a.how.endsWith("Stepping out of one of them is enough.")) { a.how }; eq(r.of("Ethics").findings.first().let { it.what to it.way }, "Only 10 min for Asr, between it and Studio." to Semester.Way.BETWEEN, "ten minutes between two")
        eq(r.of("Studio").findings.first { it.prayer == Prayer.MAGHRIB }.fit, Semester.Fit.FINE, "Maghrib after the last one"); eq(r.of("Drama").findings.first { it.fit == Semester.Fit.TIGHT }.let { it.what to it.way }, "Dhuhr only fits before Poetry." to Semester.Way.BEFORE, "the only opening is before the one before"); eq(r.of("Poetry").on(Prayer.DHUHR, TIGHT).size, 0, "which is fine itself")
    }

    // ---- Jumu'ah ----
    run {
        fun fri(k: List<String>, go: Int, vararg c: Triple<String, String, String>) = Term0(phx, 33.45, -112.07, "2026-08-20", "2026-12-04", khutbahs = k, go = go).also { x -> c.forEach { x.week(it.first, "F", it.second, it.third) } }.check()
        val two = listOf("12:30", "13:30"); val a = fri(two, 15, Triple("Chemistry", "12:00", "13:15")).of("Chemistry").findings.first()
        eq(listOf(a.jumuah, a.fit, a.what, a.how), listOf(true, Semester.Fit.TIGHT, "The 1:30 fits, the 12:30 doesn’t.", "Head there right after it ends, for the 1:30."), "one of the two fits"); eq(a.whenever, "Every time, Aug 21 to Dec 4.", "every Friday")
        val far = fri(two, 20, Triple("Chemistry", "12:00", "13:15")).of("Chemistry").findings.first(); eq(listOf(far.fit, far.what, far.how.substringBefore(" If")), listOf(Semester.Fit.PLAN, "It leaves no time for any Jumu’ah at your masjid.", "For the 1:30, leave at 1:10 PM. That’s 5 min early."), "further away, it doesn't")
        eq(fri(listOf("13:15"), 10, Triple("Chemistry", "12:00", "13:00")).of("Chemistry").fit, Semester.Fit.FINE, "enough time to get there"); eq(fri(listOf("12:30"), 10, Triple("Law", "13:05", "14:30")).of("Law").findings.first().let { it.way to it.how.substringBefore(" If") }, Semester.Way.BACK to "Go to the 12:30. You’d be about 10 min late.", "getting back late")
        val all = fri(two, 15, Triple("Chemistry", "12:00", "14:00")).of("Chemistry"); eq(all.findings.first().let { it.way to it.how }, Semester.Way.MISS to "Going to the 1:30 would mean missing most of it. If you pray Dhuhr that day, there’s room right after it.", "over all of them")
        val both = fri(two, 15, Triple("Chemistry", "11:30", "13:00"), Triple("Law", "13:20", "14:30")); eq(both.of("Law").findings.first { it.jumuah }.what, "Together with Chemistry, it leaves no time for Jumu’ah.", "between two classes")
        val none = fri(emptyList(), 15, Triple("Chemistry", "12:00", "13:15")); eq(none.fridays to none.all.flatMap { it.findings }.any { it.jumuah }, true to false, "no khutbah times known"); eq(fri(two, 15, Triple("Chemistry", "09:00", "09:50")).fridays, false, "nothing to ask about")
        val job = Term0(nyc, 40.71, -74.0, "2026-10-01", "2027-01-29").week("Work", "MTWRF", "09:00", "17:00").check().of("Work"); eq(job.findings.first { it.jumuah }.let { listOf(it.way, it.whenever, it.how) }, listOf(Semester.Way.OUT, "Every Friday, Oct 2 to Jan 29.", "Go to the 1:00. You’d be away from about 12:45 to 1:50 PM."), "from a job"); eq(job.course.line, "Every weekday, 9:00 AM to 5:00 PM", "every weekday")
    }

    // ---- once, and far north ----
    run {
        val x = Term0(phx, 33.45, -112.07, "2026-12-01", "2026-12-20"); x.one("Final exam", d("12-10"), "16:30", "19:00"); x.one("Dentist", d("12-09"), "09:00", "10:00"); val r = x.check(); slow(x, r, "once")
        eq(r.classes.size to r.once.map { it.course.title }, 0 to listOf("Final exam"), "only the one that needs a look"); eq(r.once[0].findings[0].let { it.whenever to it.how.substringBefore(", some") }, "On Dec 10." to "Step out for about 10 minutes", "one day")
        val o = Term0(osl, 59.91, 10.75, "2026-06-01", "2026-06-30", Method.MWL).week("Kitchen shift", "FS", "20:00", "04:00").week("Rowing", "MW", "20:00", "22:00"); val q = o.check(); slow(o, q, "Oslo"); eq(q.missing, 0, "times all June"); eq(q.of("Rowing").fit, Semester.Fit.FINE, "a long evening")
        eq(q.of("Kitchen shift").findings.filter { it.fit == Semester.Fit.PLAN }.map { it.prayer }.toSet(), setOf(Prayer.MAGHRIB, Prayer.ISHA, Prayer.FAJR), "a short night inside one shift")
        val t = Term0(osl, 69.65, 18.95, "2026-05-01", "2026-06-30", Method.MWL).week("Rowing", "MW", "21:00", "23:00").check(); check(t.missing > 30 && "could be checked" in t.summary) { "the sun doesn't set, and it says so: ${t.missing}, ${t.summary}" }
        val m = Term0(osl, 69.65, 18.95, "2026-12-01", "2026-12-20", Method.MOON).week("Rowing", "MW", "21:00", "23:00").check(); eq(m.classes.size, 1, "or rise")
    }

    // ---- typed by hand ----
    run {
        val y = Semester.Typed("a", "Algorithms", setOf(2, 4), 16 * 60 + 30, 17 * 60 + 45, d("09-01"), d("12-04")); val e = y.events(d("08-01"), d("12-31"), nyc); eq(e.size, 28, "every Tuesday and Thursday"); eq(Semester.courses(e, nyc).single().let { it.id == y.key && it.line == "Tue and Thu, 4:30 to 5:45 PM" }, true, "one class, on both sides of the clock change")
        eq(Semester.Typed("b", "Night", setOf(5), 22 * 60, 6 * 60, d("09-01"), d("09-30")).events(d("09-01"), d("09-30"), phx).all { it.e - it.s == 8 * HOUR }, true, "past midnight")
    }

    // ---- the email ----
    run {
        val x = Term0(nyc, 40.71, -74.0, "2026-08-27", "2026-12-20").week("World History", "TR", "16:15", "18:05", last = "2026-12-08", off = listOf("2026-11-24", "2026-11-26")).week("Biology", "F", "12:00", "13:05", last = "2026-12-08"); val r = x.check(); val h = Letter.write(r.of("World History"), false)!!
        eq(h.subject, "A small request about World History", "its subject"); for (w in listOf("Dear Professor [last name],", "My name is [your name], and I’m in World History, Tuesday and Thursday, 4:15 to 6:05 PM.", "From November 3 to December 8, on 9 days, the time for the sunset prayer (Maghrib) falls during class.", "The days are November 3, November 5,", "stepped out quietly for about 10 minutes on those days?", "I’ll keep up with anything I miss.", "Thank you for your time,\n[your name]")) check(w in h.body) { "missing \"$w\" in:\n${h.body}" }
        val b = Letter.write(r.of("Biology"), false)!!.body; for (w in listOf("a weekly prayer at the mosque, at 1:00 PM", "I’d need to leave at 12:45 PM, about 20 minutes early")) check(w in b) { "missing \"$w\" in:\n$b" }
        val busy = Term0(nyc, 40.71, -74.0, "2026-08-27", "2026-12-20").week("Work", "MTWRF", "09:00", "16:10").week("World History", "TR", "16:15", "18:05").check(); eq(busy.of("World History").findings.none { it.prayer == Prayer.DHUHR && it.fit == Semester.Fit.PLAN } to busy.of("Work").on(Prayer.DHUHR, PLAN).isNotEmpty(), true to true, "a long shift and a class after it: Dhuhr is the shift's to make room for")
        val w = Letter.write(busy.of("Work"), true)!!; check("Hi [name]," in w.body && "my break" in w.body && "covered" in w.body && "class" !in w.body) { w.body }; eq(w.subject, "A small request about my shifts", "for a job")
        for (l in listOf(h.body, b, w.body)) { eq(listOf("!", "—", "–", "must", "right to", "law", "require").none { it in l }, true, "no demands, no law, no dashes"); check(l.length < 1100) { "short enough to be read: ${l.length}" } }
        eq(Letter.write(Term0(phx, 33.45, -112.07, "2026-08-20", "2026-12-04").week("Algebra", "MW", "15:00", "16:15").check().all[0], false), null, "nothing to ask")
        Words.use(Lang.TR, "My name is [your name], and I’m in {0}, {1}, {2}.\n{0} dersindeyim, {1}, {2}. [your name]\n\nMaghrib\nAkşam\n"); val en = Letter.write(r.of("World History"), false)!!.body; val tr = Letter.write(r.of("World History"), false, false)!!.body
        check("November 3" in en && "Maghrib" in en && "I’m in World History, Tuesday" in en) { en }; check("World History dersindeyim, Salı" in tr) { tr }; Words.use(Lang.EN, null)
    }

    // ---- quick enough to do while someone waits ----
    run {
        val t0 = System.nanoTime(); val x = Term0(nyc, 40.71, -74.0, "2026-08-27", "2026-12-31"); x.days; val t1 = System.nanoTime()
        for (i in 0 until 14) x.week("Class $i", listOf("MW", "TR", "F")[i % 3], "%02d:00".format(8 + i % 11), "%02d:15".format(9 + i % 11)); val t2 = System.nanoTime(); val r = x.check(); r.all.forEach { j -> j.findings.forEach { it.what + it.whenever + it.how } }; val t3 = System.nanoTime()
        println("a term of ${x.days.size} days and ${x.events.size} meetings: ${(t1 - t0) / 1_000_000} ms for the prayer times, ${(t3 - t2) / 1_000_000} ms to check"); check(t1 - t0 + t3 - t2 < 1_000_000_000L) { "too slow" }
    }
}
