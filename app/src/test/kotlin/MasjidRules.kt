import com.samisalah.zawiya.core.*
import com.samisalah.zawiya.core.t as say
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/** Reaching the masjid and leaving it, the sound that always comes back, the adhan, and finding a city. [assets] is the app's assets folder. */
fun masjidRules(assets: File) {
    val tt = Timetable.parse(File(assets, "masajid/icc-tempe.csv").readText())
    fun days(d: String, near: Boolean = true) = LocalDate.parse(d.take(10)).let { x -> (-1L..1L).flatMap { tt.day(x.plusDays(it), Z, LAT, LNG, near) } }
    fun near(at: String, recs: Map<String, Rec> = emptyMap()) = Arrive.near(t(at), days(at), recs)
    fun said(n: Arrive.Near?) = n?.let { it.slot.prayer.id to hm(it.at) }

    // ---- when it's near a prayer ----
    eq(listOf("15:14", "15:15", "16:00", "16:30", "16:31").map { said(near("2026-12-29T$it")) }, listOf(null, "asr" to "16:00", "asr" to "16:00", "asr" to "16:00", null), "45 minutes before iqamah to 30 after")
    eq(said(near("2026-12-29T17:00")), "maghrib" to "17:36", "before the adhan too"); eq(said(near("2026-12-29T18:20")), "isha" to "19:00", "between two prayers it's the closer one"); eq(near("2026-12-29T10:00"), null, "not in the middle of the morning")
    eq(near("2026-12-29T15:40", mapOf("2026-12-29/asr" to Rec(doneAt = 1, how = "home"))), null, "not for one that's prayed"); eq(said(near("2026-12-29T15:40", mapOf("2026-12-29/asr" to Rec(Plan.HOME)))), "asr" to "16:00", "still for someone who changed their mind")
    eq(Arrive.near(t("2026-12-29T15:40"), days("2026-12-29", false), emptyMap()), null, "never while travelling")
    eq(listOf("11:29", "11:30", "12:55", "13:05", "15:11").map { said(near("2027-01-01T$it"))?.takeIf { x -> x.first == "dhuhr" }?.second }, listOf(null, "12:30", "12:30", "13:30", null), "an hour before the khutbah, and the closest one")
    eq(said(near("2027-01-01T13:50", mapOf("2027-01-01/dhuhr" to Rec(Plan.MASJID, t("2027-01-01T14:40"))))), "dhuhr" to "14:40", "the khutbah they said comes first")
    eq(Arrive.next(t("2026-12-29T16:40"), days("2026-12-29"), emptyMap())?.let(::hm), "16:51", "wakes up when the next one is near")

    // ---- how often it looks ----
    val v = Arrive.Visit("2026-12-29/asr", t("2026-12-29T16:00"), false, t("2026-12-29T15:45"), t("2026-12-29T17:15"), true, masjid = "The | corner masjid")
    eq(listOf(Arrive.pace(false, null, 300f), Arrive.pace(true, null, null), Arrive.pace(true, null, 900f), Arrive.pace(true, null, 9_400f), Arrive.pace(true, null, 60_000f), Arrive.pace(true, v, 20f), Arrive.pace(true, v.copy(out = 1), 200f)), listOf(60, 5, 5, 9, 15, 5, 2), "minutes between looks")

    // ---- arriving and leaving ----
    val asr = near("2026-12-29T15:45")!!; val now = t("2026-12-29T15:45")
    fun fix(m: Float, acc: Float = 20f) = Arrive.Fix("ICC", m, 120, acc)
    eq(listOf(fix(120f), fix(139f), fix(141f), fix(170f, 80f), fix(171f, 80f)).map { it.inside }, listOf(true, true, false, true, false), "inside is what has always opened the phone")
    eq(listOf(fix(139f), fix(141f), fix(200f, 80f), fix(201f, 80f), fix(300f), fix(290f), fix(291f)).map { it.outside to it.gone }, listOf(false to false, true to false, false to false, true to false, true to true, true to false, true to true), "outside only when it's sure")
    fun step(at: String, f: Arrive.Fix, was: Arrive.Visit?, wasIn: Boolean = true, n: Arrive.Near? = near("2026-12-29T$at"), night: Boolean = false) = Arrive.step(t("2026-12-29T$at"), f, was, wasIn, n, night)
    val came = (step("15:45", fix(30f), null, false) as Arrive.Step.Came).v
    eq(came, Arrive.Visit("2026-12-29/asr", asr.at, false, now, now + 90 * MIN, true, masjid = "ICC"), "arriving"); eq((step("15:45", fix(30f), null, true) as Arrive.Step.Came).v.came, false, "a neighbor was already there")
    eq(step("15:45", fix(2000f), null, false), Arrive.Step.None, "on the way"); eq(step("14:00", fix(30f), null, false), Arrive.Step.None, "between prayers it's only a building")
    eq(step("15:50", fix(60f), came), Arrive.Step.Still(came), "still there"); eq(step("15:50", fix(180f, 150f), came), Arrive.Step.Still(came), "a vague look changes nothing")
    val once = (step("16:20", fix(150f), came) as Arrive.Step.Still).v; eq(once.out, t("2026-12-29T16:20"), "one look outside isn't leaving"); eq(step("16:22", fix(40f), once), Arrive.Step.Still(came), "it was wrong"); eq(step("16:22", fix(150f), once), Arrive.Step.Left(once.copy(left = t("2026-12-29T16:22"))), "two are")
    eq(step("16:20", fix(900f), came), Arrive.Step.Left(came.copy(left = t("2026-12-29T16:20"))), "and one is enough from far away")
    eq((step("16:25", fix(30f), came.copy(left = t("2026-12-29T16:20")), false) as Arrive.Step.Came).v.came, true, "back again")
    eq(step("17:00", fix(30f), came).let { it is Arrive.Step.Stayed && it.v.key.endsWith("maghrib") && it.v.until == t("2026-12-29T18:30") }, true, "still there for Maghrib"); eq(came.on(t("2026-12-29T17:14")) to came.on(t("2026-12-29T17:15")), true to false, "never longer than its limit")
    eq(listOf(Arrive.limit(false, false), Arrive.limit(true, false), Arrive.limit(false, true)), listOf(90, 120, 150), "90 minutes, two hours on Friday, and room for taraweeh")
    eq((Arrive.step(t("2027-01-01T12:10"), fix(10f), null, false, near("2027-01-01T12:10")) as Arrive.Step.Came).v.let { it.jumuah to hm(it.until) }, true to "14:10", "Jumu'ah")
    eq(Arrive.Visit.of(v.pack()), v, "kept word for word"); eq(Arrive.Visit.of(once.copy(hushed = true).pack()), once.copy(hushed = true), "with everything in it"); eq(listOf("", "x", "a|b|c|d|e|f|g|h|i|j").map(Arrive.Visit::of), listOf(null, null, null), "nonsense isn't a visit")

    // ---- the sound always comes back ----
    run {
        val q = Hush(Hush.ALL, Hush.PRIORITY, now, now + 90 * MIN, 5_000_000L); val up = q.ticks; eq(Hush.of(q.pack()), q, "written down"); eq(listOf("", "1|2|3", "a|b|c|d|e").map(Hush::of), listOf(null, null, null), "nonsense isn't")
        eq(q.over(now + 89 * MIN, up + 89 * MIN), false, "not yet"); eq(q.over(now + 90 * MIN, up + 90 * MIN), true, "time's up")
        eq(q.over(now + 10 * MIN, up + 90 * MIN), true, "even if the clock was moved back"); eq(q.over(now - 6 * MIN, up + MIN), true, "or to before it began"); eq(q.over(now + 5 * MIN, 60_000), true, "a phone that was restarted")
        eq(q.over(now + 200 * MIN, up + MIN), true, "or the clock jumped ahead")
        // however the clock is moved, it ends within its limit by the phone's own count
        for (skew in listOf(-600L, -90L, 0L, 45L, 600L)) { n++; check((0..90).any { m -> q.over(now + (m + skew) * MIN, up + m * MIN) }) { "stayed quiet with the clock off by $skew" } }
        eq(q.back(Hush.PRIORITY, false), Hush.ALL, "back to what it was"); eq(q.back(3, false) to q.back(Hush.ALL, false), null to null, "left alone when they changed it")
        eq(listOf(1, 2, 3, 4).map { q.copy(was = 2).back(it, true) }.distinct(), listOf(Hush.ALL), "on newer phones it only ever ends its own"); eq(listOf(1, 2, 3, 4, 0).map { Hush.may(it, false) }, listOf(true, false, false, false, false), "a phone that's already quiet is left as it is"); eq(Hush.may(3, true), true, "its own can sit on top of theirs")
        eq(listOf(q.theirs(2, now + MIN), q.theirs(1, now + MIN), q.theirs(1, now + 3000)), listOf(false, true, false), "whose change it was")
    }

    // ---- the adhan and before iqamah ----
    run {
        val s = days("2026-12-29"); val next = Adhans.next(t("2026-12-29T14:00"), s)!!; eq(next.key, "2026-12-29/asr", "the next adhan"); eq(s.filter { !Adhans.sounds(it, next.key) }.map { it.key }, listOf("2026-12-29/asr"), "skipping only that one"); eq(s.all { Adhans.sounds(it, "") }, true, "or none")
        eq(Adhans.next(t("2026-12-29T20:00"), s)?.key, "2026-12-30/fajr", "tomorrow's Fajr after Isha")
        val a = s.first { it.key == "2026-12-29/asr" }; val m = s.first { it.key == "2026-12-29/maghrib" }
        eq(listOf(0, 5, 10, 15).map { Adhans.iqamah(a, null, it, true)?.let(::hm) }, listOf(null, "15:55", "15:50", "15:45"), "minutes before iqamah"); eq(Adhans.iqamah(m, null, 10, true) to Adhans.iqamah(m, null, 10, false)?.let(::hm), null to "17:29", "at Maghrib the adhan says it, or this does"); eq(Adhans.iqamah(m, null, 5, true)?.let(::hm), "17:31", "when there's room")
        eq(listOf(Rec(Plan.HOME), Rec(Plan.MASJID, arrivedAt = 5), Rec(doneAt = 5, how = "home"), Rec(Plan.LATER)).map { Adhans.iqamah(a, it, 10, true) }, listOf(null, null, null, null), "not at home, not there, not prayed, not joined"); eq(Adhans.iqamah(a, Rec(Plan.MASJID, a.iqamahs[0]), 10, true)?.let(::hm), "15:50", "for someone on the way")
        eq(Adhans.iqamah(days("2026-12-29", false).first { it.key == "2026-12-29/asr" }, null, 10, true), null, "nothing without an iqamah")
        val j = days("2027-01-01").first { it.key == "2027-01-01/dhuhr" }; eq(listOf(null, Rec(Plan.MASJID, j.iqamahs[1])).map { r -> Adhans.iqamah(j, r, 10, true)?.let(::hm) }, listOf("12:20", "13:20"), "before the khutbah, the one they said")
    }

    // ---- Turkey ----
    run {
        eq(listOf("tr" to "", "TR" to "en", "de" to "tr", "us" to "tr", "us" to "en", "tr" to "ar").map { Method.near(it.first, it.second) }, listOf(Method.TURKEY, Method.TURKEY, Method.TURKEY, Method.TURKEY, Method.ISNA, Method.TURKEY), "Turkey and Turkish start on Diyanet's"); eq(Method.of("turkey"), Method.TURKEY, "kept by its id")
        // Istanbul as Diyanet gives it, copied on Dec 29, 2026 from gazetevatan.com/ramazan/imsakiye, which says its data is Diyanet's: imsak, sunrise, dhuhr, asr, maghrib, isha
        val z = ZoneId.of("Europe/Istanbul"); var worst = 0L
        for (l in """2026-12-29 06:49 08:21 13:11 15:30 17:50 19:17
            2027-02-08 06:35 08:01 13:23 16:09 18:36 19:57
            2027-02-14 06:28 07:54 13:23 16:15 18:43 20:03
            2027-02-20 06:21 07:46 13:23 16:20 18:50 20:10
            2027-02-26 06:12 07:37 13:22 16:25 18:57 20:16
            2027-03-04 06:03 07:28 13:21 16:30 19:04 20:23
            2027-03-08 05:57 07:21 13:20 16:33 19:09 20:28""".lines().map { it.trim().split(' ') }) {
            val d = LocalDate.parse(l[0]); val s = Timetable.NONE.day(d, z, 41.0082, 28.9784, false, Method.TURKEY); val got = listOf(s[0].adhan, s[0].ends) + s.drop(1).map { it.adhan }
            got.forEachIndexed { i, x -> val off = Math.abs(x - Timetable.at(d, LocalTime.parse(l[i + 1]), z)); worst = maxOf(worst, off); n++; check(off / 1000 <= 120) { "$d, time $i is ${off / 1000}s from Diyanet's" } }
        }
        println("worst gap from Diyanet's Istanbul: ${worst / 1000}s")
    }

    // ---- finding a city ----
    run {
        val c = Cities.read(File(assets, "cities.txt").readText()); n++; check(c.count > 60_000) { "only ${c.count} places" }
        fun one(q: String, l: Locale = Locale.US) = c.find(q, l).firstOrNull()?.let { "${it.name}, ${it.cc}" }
        eq(listOf("Tempe", "tempe", "Mecca", "mecc", "مكة", "مكه", "Istanbul", "İstanbul", "istanbul", "إسطنبول", "اسطنبول", "Sao Paulo", "são paulo", "Lahore", "لاہور", "لاهور", "غزة", "غزه", "gaza").map { one(it) },
            listOf("Tempe, US", "Tempe, US", "Makkah, SA", "Makkah, SA", "Makkah, SA", "Makkah, SA", "Istanbul, TR", "Istanbul, TR", "Istanbul, TR", "Istanbul, TR", "Istanbul, TR", "São Paulo, BR", "São Paulo, BR", "Lahore, PK", "Lahore, PK", "Lahore, PK", "Gaza, PS", "Gaza, PS", "Gaza, PS"), "by any spelling")
        eq(listOf("قاهره", "köln", "koln", "المدينة المنورة", "mansurah", "الخليل", "خان يونس", "Khan Yunis", "sidi bouzid", "New York", "Medina", "Paris").map { one(it) },
            listOf("Cairo, EG", "Köln, DE", "Köln, DE", "Madinah, SA", "Al Mansurah, EG", "Hebron, PS", "Khān Yūnis, PS", "Khān Yūnis, PS", "Sidi Bouzid, TN", "New York City, US", "Madinah, SA", "Paris, FR"), "with or without al, and the biggest first")
        c.find("Tempe").first().let { eq(Math.abs(it.lat - 33.41477) < .006 && Math.abs(it.lng + 111.90931) < .006, true, "in the right spot"); eq(listOf(it.region, it.zone, it.ar), listOf("Arizona", "America/Phoenix", "تيمبي"), "and what goes with it"); eq(City.of(it.pack()), it.copy(size = 0), "kept"); eq(it.called(true) to it.called(false), "تيمبي" to "Tempe", "in either letters") }
        for (x in listOf("Suva" to (-18.14 to 178.44), "Ushuaia" to (-54.81 to -68.32), "Tromso" to (69.65 to 18.96))) { val g = c.find(x.first).first(); n++; check(Math.abs(g.lat - x.second.first) < .03 && Math.abs(g.lng - x.second.second) < .03) { "${x.first} is at ${g.lat}, ${g.lng}" } }
        eq(c.find("Springfield Illinois").first().region to c.find("London, Ontario").first().region, "Illinois" to "Ontario", "a region narrows it"); eq(c.find("Birmingham UK").first().cc to c.find("Birmingham").first().cc, "GB" to "GB", "or a country"); eq(c.find("Bangladesh").map { it.cc }.distinct(), listOf("BD"), "a country alone gives its biggest"); eq(c.find("المغرب", Locale.forLanguageTag("ar")).map { it.cc }.distinct(), listOf("MA"), "in Arabic too")
        eq(listOf("", " ", "t", "zzzzqq", "مممممم").map { c.find(it).size }, List(5) { 0 }, "nothing for nothing"); eq(c.find("san").size, 25, "not the whole world")
        eq(listOf("São Paulo", "ISTANBUL", "Şanlıurfa", "Al-Mansurah", "Mu‘ān", "مكّةُ", "کراچی", "Straße").map(Cities::fold), listOf("sao paulo", "istanbul", "sanliurfa", "al mansurah", "muan", "مكه", "كراچي", "strasse"), "one spelling for all of them")
        val phx = ZoneId.of("America/Phoenix"); eq(listOf("Tempe", "Istanbul", "Denver").map { c.find(it).first().off(phx, t("2026-12-29T14:00")) }, listOf(false, true, false), "clocks that agree"); eq(c.find("Denver").first().off(phx, t("2026-07-01T14:00")), true, "until the summer"); eq(City("a", "", "XX", "", "Not/AZone", 0.0, 0.0).off(phx, 0), false, "a clock this phone hasn't heard of")
        eq(c.find("istanb").count { it.name.startsWith("Istanbul") } to c.find("غزه").count { it.ar.startsWith("غزة") }, 1 to 1, "one of each")
        val from = System.nanoTime(); for (q in listOf("lo", "al", "lon", "san", "مك", "zzzzq")) repeat(5) { c.find(q) }; println("30 searches took ${(System.nanoTime() - from) / 1_000_000} ms")
    }
    eq(say("Palestine") to City.country("PS", Locale.US), "Palestine" to "Palestine", "by the name it has"); eq(City.country("TR", Locale.forLanguageTag("ar")), "تركيا", "countries in the person's language")
}
