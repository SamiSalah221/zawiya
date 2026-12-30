import com.samisalah.zawiya.core.*
import java.time.*

/** The dua list, what stayed from the khutbah, and dhikr through the day. */
fun heartRules() {
    class Place(val zone: String, val lat: Double, val lng: Double)
    val home = Place("America/Phoenix", LAT, LNG)
    val places = listOf(home, Place("Asia/Riyadh", 24.47, 39.61), Place("Europe/London", 51.51, -0.13), Place("Pacific/Auckland", -36.85, 174.76), Place("America/New_York", 40.71, -74.0), Place("Asia/Karachi", 24.86, 67.0), Place("America/St_Johns", 47.56, -52.71))
    val jum = listOf(LocalTime.of(13, 0), LocalTime.of(14, 0))
    fun slots(d: String, near: Boolean = true, at: List<LocalTime> = jum, p: Place = home) = Timetable.NONE.day(LocalDate.parse(d), ZoneId.of(p.zone), p.lat, p.lng, near, jumuahAt = at)
    fun near(d: String, near: Boolean = true, p: Place = home) = LocalDate.parse(d).let { x -> (-1L..1L).flatMap { slots(x.plusDays(it).toString(), near, p = p) } }
    fun shape(d: LocalDate, p: Place = home, near: Boolean = true) = DayShape(d, slots(d.toString(), near, p = p), slots(d.plusDays(1).toString(), near, p = p), 8.0, ZoneId.of(p.zone))

    // the milliseconds of the moment it was worked out must not be left in a time. They pushed a guessed iqamah that fell right on a 5 minute mark to the next one
    for (p in places) for (i in 0L until 60L) for (x in slots(LocalDate.parse("2026-12-29").plusDays(i * 6).toString(), p = p))
        eq((listOf(x.adhan, x.ends) + x.iqamahs).all { it % MIN == 0L }, true, "${p.zone} ${x.key}: whole minutes")

    // ---- the dua list: when ----
    run {
        val s = slots("2026-12-29"); val all = near("2026-12-29")
        for (x in s) { val e = x.iqamahs.first()
            eq(Duas.now(all, x.adhan - 1), null, "${x.label}: not before the adhan"); eq(Duas.now(all, x.adhan), Span(x.adhan, e), "${x.label}: from the adhan"); eq(Duas.now(all, e - 1), Span(x.adhan, e), "${x.label}: up to the iqamah"); eq(Duas.now(all, e), null, "${x.label}: not once it starts") }
        val alone = near("2026-12-29", false)
        for (x in slots("2026-12-29", false)) { eq(Duas.now(alone, x.adhan + 20 * MIN - 1), Span(x.adhan, x.adhan + 20 * MIN), "${x.label}: 20 minutes with no masjid"); eq(Duas.now(alone, x.adhan + 20 * MIN), null, "${x.label}: and no longer") }
        eq(Duas.span(s[0].copy(adhan = s[0].adhan + 559)), Duas.span(s[0]), "the same stretch, worked out again a moment later")
        val fri = slots("2027-01-01")[1]; eq(fri.jumuah, true, "a Friday"); eq(Duas.span(fri), Span(fri.adhan, t("2027-01-01T13:00")), "on Friday it ends when the first khutbah starts")
        val early = slots("2027-01-01", at = listOf(LocalTime.of(12, 0), LocalTime.of(13, 0)))[1]; eq(Duas.now(listOf(early), early.adhan), null, "nothing over a khutbah that started before the adhan"); eq(Duas.now(listOf(early), early.adhan + 5 * MIN), null, "or during it")
        for (p in places) for (d in listOf("2026-12-31", "2027-01-01", "2027-03-28", "2027-07-01")) near(d, true, p).let { l -> for (x in l) { val w = Duas.span(x); eq(w.s == x.adhan && w.e - w.s in 0..120 * MIN, true, "${p.zone} $d ${x.label}: a sensible length"); if (w.e > w.s) eq(Duas.now(l, w.s), w, "${p.zone} $d ${x.label}: found") } }
    }

    // ---- the dua list: who ----
    run {
        val d = LocalDate.parse("2026-12-29"); val who = (1..7).map { Dua("p$it", "Person $it", made = it.toLong()) }
        fun ids(l: List<Dua>) = l.joinToString("") { it.id.drop(1) }
        /** Draws it once, the way the screen does. */
        fun draw(all: List<Dua>, from: Long, now: Long = from) = Duas.turn(all, d, from, now).let { ids(it) to Duas.merge(all, it) }
        var all = who; val seen = ArrayList<String>(); val h = t("2026-12-29T06:00")
        for (i in 0 until 5) { val (x, next) = draw(all, h + i * 3 * HOUR); seen += x; all = next; repeat(3) { k -> eq(draw(all, h + i * 3 * HOUR, h + i * 3 * HOUR + k * MIN), x to all, "looking again changes nobody") } }
        eq(seen.toList(), listOf("123", "456", "127", "345", "126"), "oldest first, a few at a time, and around again")
        // a prayer he wasn't looking at skips nobody
        val (a1, s1) = draw(who, h); val (a2, _) = draw(s1, h + 12 * HOUR); eq(a1 to a2, "123" to "456", "the next few wait for him")
        // each one said brings the next few in the same stretch
        fun said(l: List<Dua>, ids: String, at: Long) = l.map { if (it.id.drop(1) in ids.map(Char::toString)) it.copy(said = at) else it }
        var (b, x) = draw(who, h); x = said(x, "12", h + MIN); eq(draw(x, h, h + 2 * MIN).first, "123", "they stay until all of them are said"); x = said(x, "3", h + 2 * MIN)
        draw(x, h, h + 2 * MIN).let { eq(it.first, "456", "then the next few"); x = said(it.second, "456", h + 2 * MIN) }; draw(x, h, h + 2 * MIN).let { eq(it.first, "7", "and the last one, even in the same minute"); x = said(it.second, "7", h + 3 * MIN) }
        eq(draw(x, h, h + 4 * MIN).first, "7", "when everyone is said it stays, ticked"); eq(draw(x, h + 6 * HOUR).first, "123", "and starts over with the next prayer"); eq(b, "123", "first")
        // coming and going
        val two = who.take(2); val (_, y) = draw(two, h); eq(draw(y + Dua("p9", "New", made = 99), h, h + MIN).first, "129", "someone new takes an open place"); val (_, z) = draw(who.take(3), h); eq(draw(z + Dua("p9", "New", made = 99), h, h + MIN).first, "123", "and waits when it's full"); eq(draw((z + Dua("p9", "New", made = 99)).filter { it.id != "p2" }, h, h + MIN).first, "139", "someone taken off makes room")
        eq(draw(emptyList(), h), "" to emptyList<Dua>(), "nobody"); eq(draw(who.map { it.copy(up = h + 900 * HOUR, said = h + 900 * HOUR) }, h).first, "123", "a clock that was wrong doesn't hold it up")
        // everyone comes up within a day or two, however long the list is
        for (n in 1..40) { var l = (1..n).map { Dua("p$it", "P", made = it.toLong()) }; val got = HashSet<String>(); val need = (n + 2) / 3; for (i in 0 until need) { val r = Duas.turn(l, d, h + i * HOUR, h + i * HOUR); got += r.map { it.id }; eq(r.size, minOf(3, n), "$n: three at most"); l = Duas.merge(l, r) }; eq(got.size, n, "$n: everyone after $need prayers") }
    }

    // ---- the dua list: until ----
    run {
        val a = Dua("a", "Exam", until = LocalDate.parse("2026-12-31"), made = 1); val b = Dua("b", "Always", made = 2); val c = Dua("c", "Trip", until = LocalDate.parse("2026-12-20"), made = 3); val all = listOf(a, b, c)
        fun day(s: String) = LocalDate.parse(s).let { x -> Duas.on(all, x).map { it.id } to Duas.past(all, x).map { it.id } }
        eq(day("2026-12-20"), listOf("a", "b", "c") to emptyList(), "the last day still counts"); eq(day("2026-12-21"), listOf("a", "b") to listOf("c"), "past the day after"); eq(day("2026-12-31"), listOf("a", "b") to listOf("c"), "the last day of the year"); eq(day("2027-01-01"), listOf("b") to listOf("a", "c"), "and over the new year, latest first")
        val h = t("2027-01-01T06:00"); eq(Duas.turn(all, LocalDate.parse("2027-01-01"), h, h).map { it.id }, listOf("b"), "past ones don't come up"); eq(Duas.merge(all, Duas.turn(all, LocalDate.parse("2027-01-01"), h, h)).filter { it.up == 0L }.map { it.id }, listOf("a", "c"), "and stay as they were")
    }

    // ---- the khutbah: asking ----
    run {
        for ((d, f) in listOf("2026-12-24" to "2026-12-18", "2026-12-25" to "2026-12-25", "2026-12-31" to "2026-12-25", "2027-01-01" to "2027-01-01", "2027-01-05" to "2027-01-01", "2027-01-07" to "2027-01-01")) eq(Khutbah.friday(LocalDate.parse(d)).toString(), f, "the Friday of $d")
        val s = slots("2027-01-01")[1]; val none = emptyList<Kept>(); val f = LocalDate.parse("2027-01-01"); fun at(x: String) = t("2027-01-01T$x")
        eq(Khutbah.from(s, null), at("14:45"), "45 minutes after the last khutbah"); eq(Khutbah.from(s, Rec(doneAt = at("13:20"), how = "mosque")), at("13:20"), "or once it's marked at the masjid")
        eq(Khutbah.from(s, Rec(Plan.MASJID, at("13:00"), arrivedAt = at("12:50"), doneAt = at("13:00"), how = "mosque")), at("13:45"), "but never while he's still sitting in it"); eq(Khutbah.from(s, Rec(Plan.MASJID, at("13:00"), arrivedAt = at("12:50"), doneAt = at("14:10"), how = "mosque")), at("13:45"), "arriving is what counts")
        for (r in listOf(Rec(Plan.HOME), Rec(Plan.HOME, doneAt = 1, how = "home"), Rec(doneAt = 1, how = "late"), Rec(doneAt = 1, how = "missed"), Rec(Plan.LATER))) eq(Khutbah.from(s, r), null, "nobody who wasn't there is asked, $r")
        eq(Khutbah.from(s, Rec(doneAt = 1, how = "excused")), at("14:45"), "days without prayer keep it")
        val bare = slots("2027-01-01", at = emptyList())[1]; eq(bare.jumuah, false, "a masjid with no Friday times"); eq(Khutbah.from(bare, null), null, "nothing to go by"); eq(Khutbah.from(bare, Rec(doneAt = at("13:40"), how = "mosque")), at("13:40"), "until it's marked")
        eq(Khutbah.from(slots("2027-01-01")[2], Rec(doneAt = 1, how = "mosque")), null, "not for Asr"); eq(Khutbah.from(slots("2026-12-31")[1], Rec(doneAt = 1, how = "mosque")), null, "not on a Thursday")
        eq(Khutbah.asks(f, at("14:44"), s, null, none, ""), false, "not yet"); eq(Khutbah.asks(f, at("14:45"), s, null, none, ""), true, "now"); eq(Khutbah.asks(f, t("2027-01-02T01:00"), s, null, none, ""), true, "through Friday night"); eq(Khutbah.asks(f.plusDays(1), t("2027-01-02T09:00"), s, null, none, ""), false, "not on Saturday")
        eq(Khutbah.asks(f, at("15:00"), s, null, listOf(Kept(f, "x")), ""), false, "answered"); eq(Khutbah.asks(f, at("15:00"), s, null, none, "2027-01-01"), false, "skipped"); eq(Khutbah.asks(f, at("15:00"), s, null, listOf(Kept(f.minusDays(7), "x")), "2026-12-25"), true, "last week's doesn't count for this one")
        // one question a week, whatever he does with it
        for (skip in listOf(true, false)) { var asked = 0; var skipped = ""; var all = none; var x = t("2026-12-14T00:00"); while (x < t("2027-01-18T00:00")) { val d = Instant.ofEpochMilli(x).atZone(Z).toLocalDate(); val q = slots(d.toString())[1]
            if (Khutbah.asks(d, x, q, null, all, skipped)) { asked++; if (skip) skipped = d.toString() else all = Khutbah.put(all, d, "Line $asked") }; x += 20 * MIN }; eq(asked, 5, "five Fridays, five questions") }
    }

    // ---- the khutbah: coming back ----
    run {
        for (p in places) for (fri in listOf("2026-12-25", "2027-01-01", "2027-03-12", "2027-03-26", "2027-10-29")) {
            val f = LocalDate.parse(fri); val z = ZoneId.of(p.zone); val all = listOf(Kept(f, "Be easy with people"), Kept(f.minusDays(7), "Older")); fun sl(d: LocalDate) = slots(d.toString(), p = p)
            fun at(d: LocalDate, h: Int) = d.atTime(h, 0).atZone(z).toInstant().toEpochMilli()
            val tue = f.plusDays(4); val wed = f.plusDays(5); val m = sl(tue)[3].adhan; val say = "${p.zone} $fri"
            for (n in 0L..3L) eq(Khutbah.back(f.plusDays(n), at(f.plusDays(n), 23), sl(f.plusDays(n)), all), null, "$say: rests for ${n} days")
            eq(Khutbah.back(tue, m - 1, sl(tue), all), null, "$say: not before Maghrib on Tuesday"); eq(Khutbah.back(tue, m, sl(tue), all)?.text, "Be easy with people", "$say: from Maghrib"); for (h in listOf(6, 12, 23)) eq(Khutbah.back(wed, at(wed, h), sl(wed), all)?.friday, f, "$say: Wednesday at $h"); eq(Khutbah.back(wed, at(wed.plusDays(1), 1), sl(wed), all)?.friday, f, "$say: and its night")
            eq(Khutbah.back(wed.plusDays(1), at(wed.plusDays(1), 9), sl(wed.plusDays(1)), all), null, "$say: gone on Thursday"); for (b in listOf("did", "not")) eq(Khutbah.back(wed, at(wed, 12), sl(wed), all.map { if (it.friday == f) it.copy(back = b) else it }), null, "$say: once answered, $b"); eq(Khutbah.back(wed, at(wed, 12), sl(wed), all.drop(1)), null, "$say: an older one doesn't stand in")
            val end = Moments.day(shape(tue, p)).e; eq(Khutbah.tells(tue, sl(tue), end)?.s, (m + 30 * MIN).takeIf { it < end }, "$say: a while after Maghrib"); for (n in listOf(0L, 3L, 5L, 6L)) eq(Khutbah.tells(f.plusDays(n), sl(f.plusDays(n)), Long.MAX_VALUE), null, "$say: only that evening")
        }
        eq(Khutbah.tells(LocalDate.parse("2026-12-29"), slots("2026-12-29"), t("2026-12-29T17:00")), null, "nothing once the day winds down")
        // written in one place, and he's somewhere else by midweek
        val f = LocalDate.parse("2027-01-01"); val wed = LocalDate.parse("2027-01-06"); for (p in places) eq(Khutbah.back(wed, wed.atTime(8, 0).atZone(ZoneId.of(p.zone)).toInstant().toEpochMilli(), slots("2027-01-06", p = p), listOf(Kept(f, "A line")))?.text, "A line", "carried to ${p.zone}")
        var all = Khutbah.put(emptyList(), f, " One "); all = Khutbah.put(all, f.minusDays(7), "Older"); all = Khutbah.put(all, f.plusDays(7), "Newer"); eq(all.map { it.text }, listOf("Newer", "One", "Older"), "newest first"); all = Khutbah.put(all.map { if (it.friday == f) it.copy(back = "did") else it }, f, "One, changed"); eq(all[1], Kept(f, "One, changed", "did"), "a changed line stays answered"); eq(Khutbah.put(all, f, "  ").size, 2, "an empty one goes")
    }

    // ---- dhikr through the day ----
    run {
        val s = slots("2026-12-29"); for (x in s) { val q = Moments.quiet(x); eq(q.s <= x.adhan - 10 * MIN && q.e >= x.iqamahs.last() + 10 * MIN, true, "${x.label}: ten minutes on both sides") }
        val f = slots("2027-01-01")[1]; eq(Moments.quiet(f).e, t("2027-01-01T14:55"), "all of Jumu'ah"); eq(Moments.quiet(f, t("2027-01-01T13:00")).e, t("2027-01-01T13:55"), "or only the one he went to"); val a = slots("2026-12-29", false)[2]; eq(Moments.quiet(a), Span(a.adhan - 10 * MIN, a.adhan + 20 * MIN), "with no masjid it's the adhan")
        val d = Span(t("2026-12-29T07:30"), t("2026-12-29T21:30")); fun at(x: String) = t("2026-12-29T$x")
        fun next(now: String, last: Long = 0, every: Int = 2, vararg busy: Span) = Moments.next(at(now), last, every, d, busy.toList())?.let(::hm)
        eq(next("05:00"), "09:30", "the first is a while after sunrise"); eq(next("12:00"), "12:00", "or now, if that's gone by"); eq(next("12:00", at("11:30")), "13:30", "then it waits its hours"); eq(next("06:00", at("06:00") - 9 * HOUR), "09:30", "yesterday's doesn't count"); eq(next("12:00", at("20:00")), "12:00", "nor one from a clock that was wrong")
        eq(next("12:00", 0, 2, Span(at("11:50"), at("12:40"))), "12:40", "after what's going on"); eq(next("12:00", 0, 2, Span(at("12:40"), at("13:30")), Span(at("11:50"), at("12:45"))), "13:30", "and what runs into it"); eq(next("21:00", 0, 2, Span(at("20:50"), at("21:30"))), null, "none once the day winds down"); eq(next("21:30"), null, "not at the very end"); eq(next("20:00", at("19:45")), null, "none left today")
        // whole days in many places: always far enough apart, and never near a prayer or in a class
        for (p in places) for (every in Moments.EVERY) { var day = LocalDate.parse("2026-12-20"); var last = 0L; var had = ""; while (day.isBefore(LocalDate.parse("2027-12-20"))) {
            val sh = shape(day, p, day.dayOfMonth % 2 == 0); val sp = Moments.day(sh); val class1 = Span(sh.at(10, 0), sh.at(11, 15)); val class2 = Span(sh.at(11, 15), sh.at(12, 0)); val busy = sh.slots.map { Moments.quiet(it) } + class1 + class2; var now = sp.s - 3 * HOUR; var c = 0; var before = 0L; val say = "${p.zone} $day, every $every"
            while (true) { val x = Moments.next(now, last, every, sp, busy) ?: break; n++; check(x >= now && x > sp.s && x < sp.e) { "$say: outside the day" }; check(before == 0L || x - before >= every * HOUR) { "$say: too close together" }
                for (q in sh.slots) for (y in listOf(q.adhan) + q.iqamahs) check(Math.abs(x - y) >= 10 * MIN) { "$say: ${hm(x)} is too near ${q.label}" }; check(listOf(class1, class2).none { x >= it.s && x < it.e }) { "$say: in a class" }
                val y = Moments.pick(had); check(y.id != had) { "$say: the same one twice" }; had = y.id; last = x; before = x; now = x; c++; check(c < 30) { "$say: doesn't end" } }
            check(c <= 16 / every + 1) { "$say: $c is too many" }; if (every == 1) check(c >= 2) { "$say: only $c" }; day = day.plusDays(9) } }
    }

    // ---- the words ----
    run {
        val all = HeartTexts.all; eq(all.map { it.id }.distinct().size, all.size, "each its own"); eq(all.none { y -> Adhkar.sets.any { x -> (x.all + x.more).any { it.id == y.id } } }, true, "counts don't mix with the other adhkar"); eq(HeartTexts.sources.keys.none { it in Adhkar.sources }, true, "a source is kept in one place")
        fun bare(s: String) = s.filter { it in '\u0621'..'\u064A' || it == ' ' }.replace('أ', 'ا').replace('إ', 'ا').replace(Regex(" +"), " ").trim()
        for (y in all) { n++; check(y.src.isNotEmpty() && y.src.all { HeartTexts.source(it).level != Level.DIFFER }) { "${y.id}: only what's agreed on" }; check(y.src.any { bare(y.ar) in bare(HeartTexts.source(it).ar) }) { "${y.id}: isn't word for word in its source" }; check(y.choices.isEmpty() || y.times in y.choices) { y.id }; check(y.cite.split(", ").all { c -> val (b, k) = c.split(' '); y.src.map(HeartTexts::source).any { o -> (listOf(o.at) + o.also).any { b in it && k in it } } }) { "${y.id}: ${y.cite} isn't where its source is written" } }
        for ((k, o) in HeartTexts.sources) { n++; check(o.who.isNotEmpty() && o.story.isNotEmpty() && o.chain.isNotEmpty() && o.at.isNotEmpty() && o.ar.any { it in '\u0621'..'\u064A' } && (o.level != Level.SOUND || o.grades.isNotEmpty())) { "$k: something is missing" }; check(listOf(o.story, o.note, o.promise).none { '\u2014' in it || '\u2013' in it || '!' in it }) { k } }
        var last = ""; val round = (1..all.size).map { Moments.pick(last).also { last = it.id }.id }; eq(round, all.map { it.id }, "each one gets its turn"); eq(Moments.pick(last).id, all[0].id, "and around again"); eq(Moments.pick("gone").id, all[0].id, "one that isn't there any more")
        eq(bare(HeartTexts.answered.ar), "لا يرد الدعاء بين الاذان والاقامة", "the reason")
    }
}
