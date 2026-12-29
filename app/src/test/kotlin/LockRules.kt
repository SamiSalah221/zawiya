import com.samisalah.zawiya.core.*
import java.time.LocalDate
import java.time.ZoneId
import java.util.Random

/** How the phone closes: the three ways, and everything that could leave one closed. */
fun lockRules(tt: Timetable) {
    val R = Rules(); val start = t("2026-12-29T00:00"); val days = HashMap<String, List<Slot>>()
    fun near(at: Long) = LocalDate.ofInstant(java.time.Instant.ofEpochMilli(at), Z).let { d -> days.getOrPut("near $d") { (-1L..1L).flatMap { tt.day(d.plusDays(it), Z, LAT, LNG, true) } } }
    fun far(at: Long) = LocalDate.ofInstant(java.time.Instant.ofEpochMilli(at), Z).let { d -> days.getOrPut("far $d") { (-1L..1L).flatMap { tt.day(d.plusDays(it), Z, LAT, LNG, false) } } }
    fun done(vararg k: String) = k.associateWith { Rec(doneAt = 1, how = "mosque") }
    val d = "2026-12-29"; val asr = "$d/asr"; val mag = "$d/maghrib"; val f = done("$d/fajr", "$d/dhuhr"); val g = f + done(asr)

    /** A phone: what it has written down, and what's on its screen. Does what Engine, Closing and GuardService do with the rules. */
    class Mock(var how: How, val slots: (Long) -> List<Slot>, var recs: Map<String, Rec> = emptyMap(), val from: Long = start) {
        val opened = ArrayList<String>()
        fun ask(now: Long): Look {
            val l = Closes.evaluate(now, slots(now), recs, R, from, how); recs = recs + l.settle
            l.let.forEach { if (how.shut[it.key] != Closes.LET) { how = how.copy(shut = how.shut + (it.key to Closes.LET)); opened += it.key } }
            return l
        }
        /** He's looking at the phone. True when he sees it closed. */
        fun look(now: Long): Boolean { val l = ask(now); how = how.copy(shut = how.shut + Closes.shown(now, l, how.shut)); return l.gate.locked }
        fun look(s: String) = look(t(s))
        fun plan(now: Long, k: String, p: Plan, iq: Long? = null) { recs = recs + (k to (recs[k] ?: Rec()).copy(plan = p, iqamah = iq ?: slots(now).first { it.key == k }.iqamahs.firstOrNull())); how = how.copy(shut = Closes.answered(k, p, ask(now).gate.slot?.key == k, how.shut)) }
        fun plan(s: String, k: String, p: Plan, iq: String? = null) = plan(t(s), k, p, iq?.let { t(it) })
        fun prayed(k: String) { recs = recs + (k to (recs[k] ?: Rec()).copy(doneAt = 1, how = "home")) }
        /** Watches the screen from [a] to [b] and says when it was closed, to the minute. */
        fun watch(a: String, b: String): String { val out = ArrayList<String>(); var x = t(a); var was = false; while (x <= t(b)) { val c = look(x); if (c != was) out += (if (c) "closed " else "open ") + hm(x); was = c; x += MIN }; return out.joinToString(", ") }
    }
    fun gentle(n: Int = 10) = How(Style.GENTLE, n)

    // ---- the full way is the one from before, at every minute and with anything written down ----
    run {
        val r = Random(7); val keys = (28..31).flatMap { x -> Prayer.entries.map { "2026-12-$x/${it.id}" } } + Prayer.entries.map { "2027-01-01/${it.id}" }
        fun some(): Rec? = when (r.nextInt(8)) { 0, 1 -> null; 2 -> Rec(); 3 -> Rec(Plan.HOME); 4 -> Rec(Plan.LATER); 5 -> Rec(Plan.MASJID, t("2026-12-${28 + r.nextInt(4)}T16:00")); 6 -> Rec(Plan.MASJID, t("2026-12-29T16:00"), arrivedAt = t("2026-12-29T15:40")); else -> Rec(doneAt = 5, how = "home") }
        for (round in 0 until 20) {
            val recs = keys.mapNotNull { k -> some()?.let { k to it } }.toMap(); var x = t("2026-12-29T00:00") + r.nextInt(7) * MIN
            while (x < t("2027-01-02T00:00")) { val s = if (round % 2 == 0) near(x) else far(x); val a = GateKeeper.evaluate(x, s, recs, R, start); val b = Closes.evaluate(x, s, recs, R, start, How()); eq(b.gate to b.settle, a.gate to a.settle, "full at $x"); eq(b.opensAt, null, "full never opens by itself"); x += 7 * MIN }
        }
        // the cases from CoreTest, by name
        fun same(at: String, recs: Map<String, Rec> = emptyMap(), s: List<Slot> = near(t(at)), st: Long = start) = Closes.evaluate(t(at), s, recs, R, st, How()).also { l -> val v = GateKeeper.evaluate(t(at), s, recs, R, st); eq(l.gate to l.settle, v.gate to v.settle, "full, $at") }.gate
        eq(same("2026-12-29T15:12", f) is Gate.Ask, true, "asks"); eq(same("2026-12-29T16:40", f + (asr to Rec(Plan.MASJID, t("2026-12-29T16:00")))) is Gate.GoToMasjid, true, "stays closed until there")
        eq(same("2026-12-29T18:50", g + (mag to Rec(Plan.HOME))) is Gate.PrayLate, true, "closed for a late one"); eq(same("2026-12-30T01:00", g + done(mag)) is Gate.Ask, true, "Isha past midnight"); eq(same("2026-12-29T15:12", f, far(t("2026-12-29T15:12"))) is Gate.PrayHome, true, "travelling")
        eq(same("2026-12-29T13:00", done("$d/fajr") + ("$d/dhuhr" to Rec(Plan.LATER)), far(t("2026-12-29T13:00"))).locked, false, "joining"); eq(same("2027-01-01T11:50", done("2027-01-01/fajr", "2026-12-31/isha", "2026-12-31/maghrib", "2026-12-31/asr", "2026-12-31/dhuhr")) is Gate.Ask, true, "Jumu'ah")
        eq(same("2026-12-29T15:00", st = t("2026-12-29T14:00")).locked, false, "nothing before it was installed"); eq(same("2026-12-30T12:00") is Gate.PrayLate, true, "and old ones go to make ups")
    }

    // ---- the gentle way ----
    Mock(gentle(), ::near, f).let { p ->
        eq(p.watch("${d}T14:00", "${d}T16:50"), "closed 15:11, open 15:21", "closes at the adhan, opens by itself, and stays open"); eq(p.opened, listOf(asr), "said once"); eq(p.recs[asr]?.doneAt, null, "not prayed and not missed")
        eq(p.watch("${d}T16:51", "${d}T18:42"), "closed 17:29, open 17:39", "Maghrib closes at its adhan, not at the question before it, and Asr isn't chased"); eq(p.watch("${d}T18:43", "2026-12-30T05:00"), "closed 18:43, open 18:53", "Isha")
        eq(p.recs.values.none { it.how == "missed" }, true, "nothing is written down as missed")
    }
    for (n in Closes.MINUTES) { val p = Mock(gentle(n), ::near, f); p.look("${d}T15:11"); eq(p.ask(t("${d}T15:11") + n * MIN - 1).gate.locked, true, "$n: closed to the end"); eq(p.ask(t("${d}T15:11") + n * MIN).gate.locked, false, "$n: then open") }
    Mock(gentle(), ::near, f).let { p -> p.look("${d}T15:11"); p.prayed(asr); eq(p.look("${d}T15:17"), false, "praying opens it early"); eq(p.opened.size, 0, "and there's nothing to say") }
    // a phone in a pocket closes when it comes out
    Mock(gentle(), ::near, f).let { p -> for (m in 11..55) p.ask(t("${d}T15:$m")); eq(p.watch("${d}T15:56", "${d}T16:55"), "closed 15:56, open 16:06", "counts from when it's seen"); }
    // Fajr to sunrise, at 7:31
    Mock(gentle(30), ::near).let { p -> for (m in 2..59) p.ask(t("${d}T06:%02d".format(m))); eq(p.watch("${d}T07:20", "${d}T12:29"), "closed 07:20, open 07:31", "never past the end of its time"); eq(p.opened, listOf("$d/fajr"), "sunrise") }
    Mock(gentle(), ::near).let { p -> eq(p.watch("${d}T09:00", "${d}T12:29"), "", "slept through Fajr: it doesn't close for it afterward"); eq(p.opened.size, 0, "it was never closed, so it says nothing") }
    // Isha past midnight
    Mock(gentle(), ::near, g + done(mag)).let { p -> eq(p.watch("2026-12-30T01:00", "2026-12-30T06:02"), "closed 01:00, open 01:10", "Isha at 1 AM"); eq(p.look("2026-12-30T06:03"), true, "then Fajr is a new one") }
    Mock(gentle(), ::near, g + done(mag)).let { p -> eq(p.watch("${d}T23:55", "2026-12-30T00:30"), "closed 23:55, open 00:05", "across midnight") }
    // the masjid
    Mock(gentle(), ::near, f).let { p -> p.look("${d}T15:11"); p.plan("${d}T15:13", asr, Plan.MASJID); eq(p.watch("${d}T15:13", "${d}T17:28"), "closed 15:20, open 15:30", "before iqamah, for the time he picked at most") }
    Mock(gentle(), ::near, f).let { p -> p.look("${d}T15:11"); p.plan("${d}T15:13", asr, Plan.MASJID); p.look("${d}T15:20"); p.recs = p.recs + (asr to p.recs.getValue(asr).copy(arrivedAt = t("${d}T15:26"))); eq(p.look("${d}T15:26"), false, "arriving opens it"); eq(p.ask(t("${d}T16:11")).settle[asr]?.how, "mosque", "and it's logged after iqamah") }
    Mock(gentle(), ::near, f).let { p -> p.look("${d}T15:11"); p.plan("${d}T15:12", asr, Plan.MASJID); p.look("${d}T15:20"); p.plan("${d}T15:25", asr, Plan.HOME); eq(p.watch("${d}T15:25", "${d}T17:28"), "closed 15:25, open 15:30", "changing his mind keeps the time the screen gave") }
    Mock(gentle(), ::near, done("$d/fajr")).let { p -> eq(p.look("${d}T12:20"), false, "Dhuhr doesn't close before its adhan"); eq((p.ask(t("${d}T12:20")).gate as Gate.Open).next?.key, "$d/dhuhr", "it's still what's next"); p.look("${d}T12:30"); p.plan("${d}T12:36", "$d/dhuhr", Plan.MASJID); eq(p.watch("${d}T12:36", "${d}T15:10"), "closed 12:36, open 12:46", "leaving for the masjid has its own count") }
    Mock(gentle(), ::near, g).let { p -> p.plan("${d}T17:00", mag, Plan.MASJID); eq(p.watch("${d}T17:00", "${d}T18:42"), "closed 17:00, open 17:10", "said before the adhan") }
    Mock(gentle(), ::near, g).let { p -> p.plan("${d}T17:00", mag, Plan.HOME); eq(p.watch("${d}T17:00", "${d}T18:42"), "closed 17:29, open 17:39", "home, before the adhan") }
    // arriving after it opened by itself is still logged
    Mock(gentle(), ::near, f).let { p -> p.plan("${d}T15:12", asr, Plan.MASJID); p.look("${d}T15:20"); p.look("${d}T15:31"); p.recs = p.recs + (asr to p.recs.getValue(asr).copy(arrivedAt = t("${d}T15:50"))); eq(p.ask(t("${d}T16:11")).settle[asr]?.how, "mosque", "let go, then arrived") }
    // Jumu'ah asks early, because the khutbah won't wait
    val fr = done("2027-01-01/fajr", "2026-12-31/isha", "2026-12-31/maghrib", "2026-12-31/asr", "2026-12-31/dhuhr"); val jum = "2027-01-01/dhuhr"
    Mock(gentle(), ::near, fr).let { p -> eq(p.watch("2027-01-01T11:00", "2027-01-01T15:00"), "closed 11:50, open 12:00", "asks 40 minutes before the first khutbah, and once"); eq(p.opened, listOf(jum), "Jumu'ah") }
    Mock(gentle(), ::near, fr).let { p -> p.look("2027-01-01T11:50"); p.plan("2027-01-01T11:52", jum, Plan.MASJID, "2027-01-01T13:30"); eq(p.watch("2027-01-01T11:52", "2027-01-01T15:00"), "closed 12:50, open 13:00", "the second khutbah") }
    Mock(gentle(), ::near, fr).let { p -> p.look("2027-01-01T11:50"); p.plan("2027-01-01T11:52", jum, Plan.HOME); eq(p.watch("2027-01-01T11:52", "2027-01-01T15:00"), "closed 12:31, open 12:41", "Dhuhr at home closes at the adhan") }
    // travelling and joining
    Mock(gentle(), ::far, f).let { p -> eq(p.ask(t("${d}T15:12")).gate is Gate.PrayHome, true, "travelling is home only"); eq(p.watch("${d}T15:12", "${d}T17:20"), "closed 15:12, open 15:22", "and it opens too") }
    Mock(gentle(), ::far, done("$d/fajr")).let { p -> p.look("${d}T12:31"); p.plan("${d}T12:33", "$d/dhuhr", Plan.LATER); val a = p.watch("${d}T12:33", "${d}T17:20"); eq(a.startsWith("closed 15:1") && a.count { it == ',' } == 1, true, "two joined ones close it once: $a"); eq(p.opened.toSet(), setOf("$d/dhuhr", asr), "for both") }

    // ---- only reminding ----
    for (s in listOf(::near, ::far)) { val p = Mock(How(Style.REMIND), s); var x = start; while (x < t("2027-01-02T00:00")) { eq(p.look(x), false, "never closes"); x += 5 * MIN }; eq(p.recs.values.none { it.how == "missed" }, true, "and never says missed"); eq(p.opened.size, 0, "nor that it opened") }
    Mock(How(Style.REMIND), ::near, f + (asr to Rec(Plan.MASJID, t("${d}T16:00"), arrivedAt = t("${d}T15:40")))).let { p -> eq(p.ask(t("${d}T16:11")).settle[asr]?.how, "mosque", "reaching the masjid is still logged") }

    // ---- everything that could leave a phone closed ----
    // 1. the clock went back, so it closed in what's now the future
    Mock(gentle(), ::near, f).let { p -> p.how = p.how.copy(shut = mapOf(asr to t("2026-12-30T15:11"))); eq(p.look("${d}T15:12"), true, "starts over"); eq(p.how.shut[asr], t("${d}T15:12"), "from now"); eq(p.look("${d}T15:22"), false, "and opens") }
    // 2. the lock restarts in the middle: what's written down is all there is, and the count goes on
    Mock(gentle(), ::near, f).let { p -> p.look("${d}T15:11"); val q = Mock(p.how, ::near, p.recs); eq(q.watch("${d}T15:18", "${d}T15:40"), "closed 15:18, open 15:21", "a restart doesn't start it over") }
    // 3. a length nobody picked
    eq(listOf(-5, 0, 4, 5, 7, 10, 29, 30, 31, 100000, Int.MAX_VALUE, Int.MIN_VALUE).map { Closes.minutes(it) }, listOf(5, 5, 5, 5, 5, 10, 20, 30, 30, 30, 30, 5), "always between 5 and 30")
    Mock(How(Style.GENTLE, Int.MAX_VALUE), ::near, f).let { p -> eq(p.watch("${d}T15:11", "${d}T17:00"), "closed 15:11, open 15:41", "even with a broken setting") }
    // 4. a way nobody knows is the full one, which has its own way out
    eq(listOf("full", "gentle", "remind", "", "Gentle", null).map { Style.of(it) }, listOf(Style.FULL, Style.GENTLE, Style.REMIND, Style.FULL, Style.FULL, Style.FULL), "names")
    // 5. a prayer whose end is before its start, or at it
    for (e in listOf(-HOUR, 0L, MIN)) { val at = t("${d}T15:11"); val s = Slot(LocalDate.parse(d), Prayer.ASR, at, emptyList(), at + e); val p = Mock(gentle(), { listOf(s) }); val c = (0..60).count { p.look(at + it * MIN) }; eq(c <= 1, true, "an end at $e, closed for $c") }
    // 6. nothing to go on
    eq(Closes.evaluate(t("${d}T15:11"), emptyList(), emptyMap(), R, start, gentle()).gate.locked, false, "no times"); eq(Closes.evaluate(t("${d}T15:11"), near(t("${d}T15:11")), f, R, start, How(Style.GENTLE, 10, near(start).associate { it.key to Closes.LET })).gate.locked, false, "all let go")
    // 7. many at once
    eq(Mock(gentle(), ::near).let { p -> p.watch("2026-12-30T12:00", "2026-12-30T15:00") }, "closed 12:30, open 12:40", "a whole day unprayed closes only for the one that's in")
    // 8. the second clock, which the phone's time can't move
    Held().let { h -> eq(h.over("a", 1000, 5), false, "starts"); eq(h.over("a", 1000 + 5 * MIN - 1, 5), false, "not yet"); eq(h.over("a", 1000 + 5 * MIN, 5), true, "long enough, whatever the time says"); eq(h.over("b", 2000 + 5 * MIN, 5), false, "another prayer"); eq(h.over("b", 50, 5), false, "the phone restarted"); eq(h.over("b", 50 + 5 * MIN, 5), true, "and it still ends"); h.forget(); eq(h.over("b", 50 + 5 * MIN, 5), false, "answered") }
    // 9. the test
    eq(listOf(0L, 1L, 9_000L, 9_999L, 10_000L, 999_999L).map { Trying.over(5000, 5000 + it) }, listOf(false, false, false, false, true, true), "ten seconds"); eq(Trying.over(5000, 4999), true, "a clock that went back ends it"); eq(listOf(0L, 1L, 1000L, 9_999L, 10_000L).map { Trying.left(0, it) }, listOf(10, 10, 9, 1, 0), "counting down")
    // 10. nothing written down that doesn't belong there
    eq(Closes.shown(5, Look(Gate.Open(null), emptyMap()), mapOf("x" to 9L)), emptyMap(), "open writes nothing"); eq(Closes.answered(asr, Plan.MASJID, true, mapOf(asr to Closes.LET)), mapOf(asr to Closes.LET), "an answer doesn't take back what was let go")

    // 11. days of every kind of person, minute by minute
    fun live(seed: Long, n: Int, slots: (Long) -> List<Slot>, from: Long, to: Long) {
        val r = Random(seed); val p = Mock(gentle(n), slots, from = from); var x = from; var using = false; var since = 0L; val let = HashSet<String>(); val answers = r.nextInt(4)
        while (x < to) {
            if (r.nextInt(if (using) 12 else 25) == 0) using = !using
            val l = p.ask(x); val s = l.gate.slot; let += p.opened
            if (s != null) {
                counted(); check(s.key !in let) { "$seed: closed again for ${s.key} at ${hm(x)}" }; check(x < s.ends) { "$seed: closed after the end of ${s.key}" }; check(s.jumuah || x >= s.adhan || p.recs[s.key]?.plan == Plan.MASJID) { "$seed: closed before the adhan of ${s.key}" }
                check(l.opensAt!! > x && l.opensAt!! <= x + (n * 2 + 1) * MIN) { "$seed: opens at the wrong time" }
            }
            check(l.settle.values.none { it.how == "missed" }) { "$seed: missed" }
            if (using && p.look(x)) {
                if (since == 0L) since = x
                check(x - since <= 2 * n * MIN) { "$seed: closed for ${(x - since) / MIN} minutes in a row with $n picked, ${s!!.key} at ${hm(x)}" }
                if (answers > 0 && r.nextInt(4) == 0) { val k = p.ask(x).gate.slot!!.key; when (r.nextInt(5)) { 0 -> p.prayed(k); 1 -> { p.plan(x, k, Plan.MASJID); since = 0L }; 2 -> { p.plan(x, k, Plan.HOME); since = 0L }; 3 -> if (Road.with(p.ask(x).gate.slot?.prayer ?: Prayer.FAJR) != null) { p.plan(x, k, Plan.LATER); since = 0L }; else -> if (p.recs[k]?.plan == Plan.MASJID) p.recs = p.recs + (k to p.recs.getValue(k).copy(arrivedAt = x)) } }
            } else since = 0L
            x += MIN
        }
    }
    for (seed in 0L until 15L) live(seed, Closes.MINUTES[(seed % 5).toInt()], if (seed % 3 == 2L) ::far else ::near, start, t("2027-01-02T00:00"))
    // where the sun barely sets, prayers crowd together and Isha comes after midnight
    for ((i, c) in listOf(Triple("Europe/London", 51.5, -.12), Triple("Europe/Oslo", 59.9, 10.7), Triple("Atlantic/Reykjavik", 64.1, -21.9)).withIndex()) { val z = ZoneId.of(c.first); val m = HashMap<LocalDate, List<Slot>>()
        val from = LocalDate.parse("2027-06-19").atStartOfDay(z).toInstant().toEpochMilli()
        for (seed in 0L until 3L) live(100 * (i + 1) + seed, Closes.MINUTES[seed.toInt()], { x -> java.time.Instant.ofEpochMilli(x).atZone(z).toLocalDate().let { q -> m.getOrPut(q) { (-1L..1L).flatMap { tt.day(q.plusDays(it), z, c.second, c.third, false, Method.MWL) } } } }, from, from + 48 * HOUR) }

    // ---- changing it ----
    val ways = listOf(How(Style.REMIND), gentle(5), gentle(10), gentle(30), How()); for ((i, a) in ways.withIndex()) for ((j, b) in ways.withIndex()) { eq(Closes.may(true, a, b), j >= i, "strict, from $i to $j"); eq(Closes.may(false, a, b), true, "any way when strict is off") }
    fun spare(at: String, recs: Map<String, Rec>, a: How, b: How) = Closes.spared(t(at), near(t(at)), recs, R, start, a, b)
    spare("2026-12-30T13:30", done("$d/fajr"), How(Style.REMIND), How()).let { k -> eq(k, setOf("$d/dhuhr", asr, mag, "$d/isha", "2026-12-30/fajr", "2026-12-30/dhuhr"), "a day of prayers nobody asked about doesn't close the phone all at once")
        val h = How(shut = k.associateWith { Closes.LET }); eq(Closes.evaluate(t("2026-12-30T13:30"), near(t("2026-12-30T13:30")), done("$d/fajr"), R, start, h).gate.locked, false, "not right away"); eq(Closes.evaluate(t("2026-12-30T15:12"), near(t("2026-12-30T15:12")), done("$d/fajr"), R, start, h).gate.let { (it as Gate.Ask).slot.key }, "2026-12-30/asr", "from the next one on"); eq(Closes.evaluate(t("2026-12-31T14:00"), near(t("2026-12-31T14:00")), done("$d/fajr"), R, start, h).settle.keys.none { it in k }, true, "and they aren't called missed") }
    eq(spare("${d}T16:20", f, How(Style.REMIND), gentle()), setOf(asr), "gentle starts with the next one too"); eq(spare("${d}T14:30", f, gentle(), How()), emptySet(), "nothing waiting"); eq(spare("${d}T15:30", f, How(), How()), emptySet(), "no change")
    // in an emergency exit, a harder way isn't a way around the prayer it's closed for
    gentle(30).copy(shut = mapOf(asr to t("${d}T15:11"))).let { h -> eq(spare("${d}T15:15", f, h, h.copy(style = Style.FULL)), emptySet(), "it stays closed for this one") }

    // ---- an adhan that came late ----
    run {
        val a = t("${d}T15:11"); val L = Late; eq(listOf(0L, 90_000L, 2 * MIN, 2 * MIN + 1, 3 * MIN + 59_000, 14 * MIN).map { L.by(a, a + it) }, listOf(0, 0, 0, 2, 3, 14), "minutes late"); eq(L.by(a, a - MIN), 0, "never early")
        eq(L.words("Asr", a, a + MIN, ::hm), null, "on time says nothing"); eq(L.words("Asr", a, a + 7 * MIN, ::hm), "This came 7 minutes late. Asr came in at 15:11.", "says so")
        val s = near(a); eq(L.gone(a + 9 * MIN, s, start).map { it.key }, listOf("$d/fajr", "$d/dhuhr"), "still time to send it"); eq(L.gone(a + 10 * MIN, s, start).last().key, asr, "past that it never came"); eq(L.gone(a + HOUR, s, a + 5 * MIN).size, 0, "not from before it was expected"); eq(L.gone(a + HOUR, s, a).map { it.key }, listOf(asr), "from the moment it was")
        val log = listOf(Call("$d/fajr", 1000, 1000), Call(jum, 2000, null, true), Call(asr, 3000, 3000 + 5 * MIN)); eq(L.read(L.write(log)), log, "kept"); eq(L.read(""), emptyList(), "empty"); eq(L.read("x;;a b c d;$d/asr 5 - -;$d/asr 5 q -"), listOf(Call(asr, 5, null)), "a broken one is left out")
        eq(log.map { it.label }, listOf("Fajr", "Jumu’ah", "Asr"), "names"); eq(log.map { it.wrong to it.late }, listOf(false to 0, true to 0, true to 5), "which went wrong"); eq((1..30).fold(emptyList<Call>()) { l, i -> L.add(l, Call("k$i", i.toLong(), 1)) }.map { it.at }, (21L..30L).toList(), "only the last ten"); eq(L.add(log, Call(asr, 3000, 3000)).size, 3, "one for each")
        val now = a + HOUR; val c1 = Call("$d/dhuhr", t("${d}T12:30"), null); val c2 = Call(asr, a, a + 5 * MIN); val fine = Call("$d/fajr", t("${d}T06:02"), t("${d}T06:02")); val all = listOf(fine, c1, c2)
        eq(L.notice(now, d, all, ""), c2, "the last one that went wrong"); eq(L.notice(now, d, listOf(fine), ""), null, "nothing wrong"); eq(L.notice(now, d, all, "$d $asr"), c2, "it stays that day"); eq(L.notice(now, d, all, "$d $asr seen"), null, "until he looks"); eq(L.notice(now, d, all + Call(mag, now - 1, null), "$d $asr seen"), null, "one a day")
        eq(L.notice(now + 20 * HOUR, "2026-12-30", all, "$d $asr"), null, "yesterday's isn't said twice"); eq(L.notice(now + 20 * HOUR, "2026-12-30", all + Call("2026-12-30/fajr", now + 14 * HOUR, null), "$d $asr seen")?.key, "2026-12-30/fajr", "a new one the next day"); eq(L.notice(now + 48 * HOUR, "2026-12-31", all, ""), null, "old news")
    }

    // ---- the lock went off ----
    fun off(style: Style = Style.FULL, rest: Boolean = false, had: Boolean = true, on: Boolean = false, running: Boolean = false, gone: Int = 0) = LockOff.why(style, rest, had, on, running, gone)
    eq(off(), LockOff.Why.OFF, "it was on and now it's off"); eq(off(Style.GENTLE), LockOff.Why.OFF, "gentle too"); eq(off(had = false), null, "never turned on"); eq(off(Style.REMIND), null, "only reminding"); eq(off(rest = true), null, "not on days without prayer")
    eq(off(on = true, running = true), null, "it's fine"); eq(off(on = true, gone = 1), null, "the phone may have just started"); eq(off(on = true, gone = 2), LockOff.Why.STOPPED, "twice in a row it isn't running"); eq(off(on = true, running = true, gone = 9), null, "back again")
}
private fun counted() { n++ }
