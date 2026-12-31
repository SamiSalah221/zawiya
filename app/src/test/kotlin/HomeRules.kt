import com.samisalah.zawiya.core.*
import java.time.ZoneId
import java.time.LocalDateTime
import java.time.Instant

/** The first screen: where old names lead, the path across the sky, what fits, the doors and the colors. */
fun homeRules() {
    eq(Home.lead("today", null), Home.Way(null, emptyList()), "today is the first screen")
    eq(Home.lead("zawiya", null), Home.Way(Door.PRAY, emptyList()), "the corner is Pray")
    eq(Home.lead("phone", null), Home.Way(Door.PHONE, emptyList()), "the phone")
    eq(Home.lead("report", null), Home.Way(Door.PHONE, emptyList()), "the report")
    for (old in listOf("apps", "settings")) eq(Home.lead(old, null), Home.Way(Door.PHONE, emptyList()), "$old is My phone, where the settings are")
    for (nothing in listOf(null, "x")) eq(Home.lead(nothing, null), Home.Way(null, emptyList()), "a name nobody knows")
    eq(Home.lead("zawiya", "adhkar after asr"), Home.Way(Door.PRAY, listOf("adhkar after asr")), "the adhkar notification")
    eq(Home.lead("apps", "updates"), Home.Way(Door.PHONE, listOf("updates")), "the update one")
    eq(Home.lead("zawiya", "stand"), Home.Way(Door.PRAY, listOf("stand")), "the stand")
    eq(Home.lead("today", "calendars"), Home.Way(Door.DAY, listOf("calendars")), "a room goes by its own door")
    for (r in Doors.rooms) eq(Home.lead("today", r.id), Home.Way(r.door, listOf(r.id)), "${r.id} opens behind its door")

    eq(Doors.shown(1, true), listOf(Door.PRAY, Door.PHONE), "two doors for someone new")
    eq(Doors.shown(1, false), Door.entries.toList(), "three once their day has something on it")
    for (l in listOf(0, 2, 3, 4)) eq(Doors.shown(l, true), Door.entries.toList(), "three at level $l")

    val h = 60 * MIN
    val times = listOf(6 * h, 12 * h + 30 * MIN, 15 * h, 18 * h, 19 * h + 30 * MIN); val sunrise = 7 * h + 30 * MIN; val fajr = 30 * h
    fun sky(now: Long) = Home.sky(now, times, sunrise, fajr)!!
    sky(14 * h).let { eq(Triple(it.night, it.moon, it.next), Triple(false, false, 2), "afternoon: the sun, Asr next"); eq(it.points.size, 5, "five on the path"); eq(it.points.first() to it.points.last(), 0f to 1f, "from Fajr to Isha") }
    sky(6 * h + 30 * MIN).let { eq(it.night to it.moon, false to true, "before sunrise it is still the moon") }
    sky(18 * h + 30 * MIN).let { eq(Triple(it.night, it.moon, it.next), Triple(false, true, 4), "between Maghrib and Isha: the day’s path with the moon") }
    sky(22 * h).let { eq(Triple(it.night, it.moon, it.next), Triple(true, true, 1), "after Isha: the night path"); eq(it.points, listOf(0f, 1f), "Isha and Fajr on it") }
    sky(2 * h).let { eq(it.night to it.next, true to 1, "before Fajr too"); n++; check(it.at > 0f && it.at < 1f) { "on the way: ${it.at}" } }
    eq(Home.sky(14 * h, emptyList(), sunrise, fajr), null, "no times")
    eq(Home.sky(14 * h, times.reversed(), sunrise, fajr), null, "out of order")
    eq(Home.sky(14 * h, times, null, fajr), null, "no sunrise")

    // what fits. Widths are for a size of 1, about half of it for each letter
    fun line(letters: Int, tall: Float = 1.5f) = Home.Line(letters * .5f, tall)
    fun fit(width: Float, room: Float, names: Float, big: List<Home.Line>, quiet: Home.Line, large: Boolean = false, plain: Float = 140f) =
        Home.fit(width, room, names, large, big, quiet, plain, 37f * minOf(1f, width / 390f), 16f)
    /** Every line stays on one line, inside the path, under its top and over the dome. */
    fun clear(width: Float, f: Home.Fit, big: List<Home.Line>, quiet: Home.Line, what: String) {
        var y = f.words
        n++; check(y >= 74f * f.top / 288f) { "$what: under the top of the path: $f" }
        for (l in big) { n++; check(l.wide * f.big <= 2 * Home.inside(width, f.top, y + .15f * l.tall * f.big)) { "$what: inside the path: $f" }; y += l.tall * f.big }
        n++; check(quiet.wide * f.quiet <= 2 * Home.inside(width, f.top, y + 4f + .15f * quiet.tall * f.quiet)) { "$what: the quiet line too: $f" }
        n++; check(y + 4f + quiet.tall * f.quiet <= Home.dome(width, f.top)) { "$what: over the dome: $f" }
    }
    // the sentences the sky says: counting, a prayer that is due, the iqamah with AM or PM, Jumu’ah
    val said = listOf(
        "counting" to (listOf(line(6), line(10)) to line(26)), "due" to (listOf(line(3), line(14)) to line(11)),
        "iqamah" to (listOf(line(9), line(9)) to line(13)), "jumuah" to (listOf(line(10), line(12)) to line(18)),
        "a long way of saying it" to (listOf(line(8), line(24)) to line(30)))
    for ((what, lines) in said) for ((width, room) in listOf(412f to 620f, 412f to 560f, 360f to 476f, 390f to 600f)) {
        val (big, quiet) = lines
        val f = fit(width, room, 40f, big, quiet)
        if (f.full) { clear(width, f, big, quiet, "$what at $width"); n++; check(f.big >= 22f && f.quiet >= 13.5f) { "never too small: $f" } }
        if (width == 412f && room == 620f && what != "a long way of saying it") eq(f.full, true, "$what has the path on a big phone")
    }
    val short = fit(412f, 700f, 44f, listOf(line(6), line(10)), line(26)); val long = fit(412f, 700f, 44f, listOf(line(8), line(18)), line(26))
    n++; check(short.full && long.full && long.big < short.big) { "a longer line is set smaller: $short $long" }
    fit(412f, 700f, 44f, listOf(line(8), line(60)), line(26)).let { eq(it.full, false, "a sentence that never fits goes without the path") }
    fit(360f, 380f, 40f, listOf(line(6), line(10)), line(26)).let { n++; check(!it.full) { "too little room: the path and the dome go: $it" } }
    fit(412f, 700f, 70f, listOf(line(6), line(10)), line(26), true, 200f).let { eq(it.full, false, "the largest text never has them"); n++; check(it.top >= 200f + 20f && it.wall >= 150f) { "the words stay whole: $it" } }

    // the names under the doors: each on one line
    val places = listOf(Home.Box(2f, 130f), Home.Box(133f, 124f), Home.Box(258f, 130f)); val sizes = listOf(19f, 22f, 19f)
    fun names(wide: List<Float>, size: List<Float> = sizes, at: List<Home.Box> = places, least: Float = 18f) = Home.names(390f, wide, size, at, 8f, least)
    fun whole(wide: List<Float>, x: Home.Names, what: String) {
        for (i in wide.indices) { n++; check(wide[i] * x.sizes[i] + 8f <= x.boxes[i].w + .5f) { "$what: each in its place: $x" } }
        n++; check(x.boxes.zipWithNext().all { (a, b) -> a.x + a.w <= b.x + .5f } && x.boxes.last().let { it.x + it.w <= 390.5f }) { "$what: side by side: $x" }
    }
    names(listOf(3f, 2f, 4f)).let { eq(it.boxes, places, "under their doors when they fit"); eq(it.sizes, sizes, "at their own sizes") }
    val large = sizes.map { it * 2 }
    names(listOf(3f, 2f, 4f), large, least = 36f).let { whole(listOf(3f, 2f, 4f), it, "large"); n++; check(it.sizes.all { s -> s >= 36f - .1f }) { "not under 18 at the largest: $it" } }
    names(listOf(5f, 4f, 6f), large, least = 36f).let { whole(listOf(5f, 4f, 6f), it, "longer than 18 allows") }
    names(listOf(2f, 4f), large.drop(1), places.drop(1), 36f).let { whole(listOf(2f, 4f), it, "two doors"); n++; check(it.boxes[0].x >= places[1].x) { "they stay on their side: $it" } }

    for (y in listOf(Colors.YARD_DAY, Colors.YARD_NIGHT)) {
        for ((what, on) in listOf("top" to y.skyTop, "low" to y.skyLow)) { n++; check(Colors.contrast(y.words, on) >= 4.5 && Colors.contrast(y.soft, on) >= 4.5) { "words on the sky, $what" } }
        n++; check(Colors.contrast(Colors.ON_FLOOR, y.floor) >= 4.5) { "names on the floor" }
    }
    for ((w, on) in listOf(Colors.CARD_WORDS to Colors.CARD, Colors.CARD_SOFT to Colors.CARD, Colors.CARD_ROSE to Colors.CARD, Colors.CARD_WORDS to Colors.FIND_BOX)) { n++; check(Colors.contrast(w, on) >= 4.5) { "on the card: ${Colors.contrast(w, on)}" } }
    // everything the box at the bottom can find has somewhere to go
    for (h in Find.all) check(h.room == "today" || h.room == "phone" || Doors.of(h.room) != null) { "${h.id} leads nowhere: ${h.room}" }

    // what is due, held against what closes the phone
    val zone = ZoneId.of("America/Phoenix")
    fun at(x: String) = LocalDateTime.parse(x).atZone(zone).toInstant().toEpochMilli()
    fun around(now: Long, near: Boolean, gap: Long = 15): List<Slot> {
        val d = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val all = (-1L..1L).flatMap { Timetable.NONE.day(d.plusDays(it), zone, 33.424, -111.937, false) }
        return if (near) all.map { it.copy(iqamahs = listOf(it.adhan + gap * MIN)) } else all
    }
    val logged = Rec(Plan.HOME, doneAt = 1, how = "home")
    fun upTo(now: Long, near: Boolean, vararg but: String) = around(now, near).filter { it.adhan < now && it.key !in but }.associate { it.key to logged }
    val four = at("2026-12-30T04:00")
    eq(Home.due(four, around(four, true), upTo(four, true, "2026-12-29/isha"), 0)?.key, "2026-12-29/isha", "last night’s Isha is still due before Fajr")
    val asrTime = at("2026-12-29T16:30")
    val joined = upTo(asrTime, false, "2026-12-29/dhuhr", "2026-12-29/asr") + ("2026-12-29/dhuhr" to Rec(Plan.LATER))
    Home.due(asrTime, around(asrTime, false), joined, 0).let { eq(it?.key, "2026-12-29/dhuhr", "a joined Dhuhr is due in Asr’s time"); eq(it?.adhan, around(asrTime, false).first { s -> s.key == "2026-12-29/asr" }.adhan, "with Asr’s time") }
    eq(Home.due(asrTime, around(asrTime, false), joined + ("2026-12-29/dhuhr" to logged), 0)?.key, "2026-12-29/asr", "and then Asr")

    // for many times over two days, at home and travelling: whatever the phone is closed for in its time, the first screen names
    val r = java.util.Random(11); var held = 0
    var now = at("2026-12-29T00:00")
    while (now < at("2026-12-31T00:00")) {
        repeat(12) { round ->
            val near = round % 2 == 0; val gap = listOf(15L, 60L, 100L)[r.nextInt(3)]
            val slots = around(now, near, gap)
            // nothing written down, everything before prayed, joining, and all sorts of records
            val recs = when (round / 2) {
                0 -> emptyMap()
                1 -> slots.filter { it.ends <= now }.associate { it.key to logged }
                2 -> slots.filter { it.ends <= now }.associate { it.key to logged } + slots.filter { Road.with(it.prayer) != null }.associate { it.key to Rec(Plan.LATER) }
                else -> slots.filter { r.nextInt(3) > 0 }.associate { s ->
                    s.key to when (r.nextInt(6)) { 0 -> logged; 1 -> Rec(Plan.LATER); 2 -> Rec(Plan.HOME); 3 -> Rec(Plan.MASJID, s.iqamahs.firstOrNull()); 4 -> Rec(Plan.MASJID, s.iqamahs.firstOrNull(), arrivedAt = s.adhan); else -> Rec() }
                }
            }
            val started = if (r.nextInt(8) == 0) now - r.nextInt(30) * HOUR else 0L
            val g = GateKeeper.evaluate(now, slots, recs, Rules(), started).gate
            val named = when (g) { is Gate.Ask -> g.slot; is Gate.GoToMasjid -> g.slot; is Gate.PrayHome -> g.slot; is Gate.PrayLate -> g.slot; is Gate.Open -> null }
            if (named != null && named.adhan <= now && now < named.ends) {
                held++
                val mine = Home.due(now, slots, recs, started)
                check(mine?.key == named.key) { "at ${Instant.ofEpochMilli(now).atZone(zone).toLocalDateTime()} the phone is closed for ${named.key} and the first screen says ${mine?.key}: ${recs.filterKeys { it.startsWith("2026-12-") }}" }
            }
        }
        now += 7 * MIN
    }
    n++; check(held > 500) { "only $held moments to hold it to" }

    // a wide or a short window: the drawing is no wider than its height allows
    eq(Home.drawn(412f, 650f, 34f), 412f, "a phone is as wide as it is")
    eq(Home.drawn(360f, 476f, 34f), 360f, "and a small one")
    n++; check(Home.drawn(840f, 640f, 34f) < 600f) { "a wide window keeps the drawing in the middle" }
    eq(Home.drawn(915f, 150f, 34f), 320f, "a short one makes it as small as a small phone")
    fit(320f, 150f, 34f, listOf(line(10)), line(26), plain = 70f).let { eq(it.full, false, "no path in a short window"); n++; check(it.wall <= 100f) { "and a low wall: $it" } }
}
