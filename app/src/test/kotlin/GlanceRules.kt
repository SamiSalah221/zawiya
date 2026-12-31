import com.samisalah.zawiya.core.*
import com.samisalah.zawiya.core.t as say
import java.io.File
import java.time.LocalDate

/** What the widgets show at every kind of moment, when they change, and whether it all fits. */
fun glanceRules(timetable: File) {
    val tt = Timetable.parse(timetable.readText())
    fun at(s: String, recs: Map<String, Rec> = emptyMap(), near: Boolean = true, rest: Boolean = false, night: Boolean = true) = LocalDate.parse(s.take(10)).let { x -> Glance.of(t(s), (-1L..1L).flatMap { tt.day(x.plusDays(it), Z, LAT, LNG, near) }, recs, Z, 0, rest, night) }
    fun done(vararg k: String) = k.associateWith { Rec(doneAt = 1, how = "mosque") }
    fun Glance.states() = lines.joinToString("") { when (it.state) { Glance.State.PAST -> "-"; Glance.State.NOW -> "N"; else -> "+" } }
    fun Glance.marks() = lines.joinToString("") { if (it.prayed) "*" else "." }
    val d = "2026-12-29"

    // the one that's on, and the next
    at("${d}T16:20", done("$d/fajr", "$d/dhuhr")).let { eq(it.line(), "Asr, until 5:29 PM", "what's on"); eq(it.line(true), "Asr, until 5:29", "shorter"); eq(it.lead(), "Maghrib in %s", "what's next"); eq(it.left(), "until Maghrib", "under the countdown")
        eq(it.states() to it.marks(), "--N++" to "**...", "past, now and ahead"); eq(hm(it.until), "17:29", "changes at Maghrib"); eq(it.now!!.slot.key, "$d/asr", "now is Asr") }
    at("${d}T15:11").let { eq(it.now?.slot?.prayer, Prayer.ASR, "at the adhan itself"); eq(it.next.prayer, Prayer.MAGHRIB, "and the next moves on") }
    // nothing is on between sunrise and Dhuhr
    at("${d}T07:10").let { eq(it.line(), "Fajr, until 7:31 AM", "Fajr ends at sunrise"); eq(hm(it.until), "07:31", "so it changes there"); eq(it.next.prayer, Prayer.DHUHR, "Dhuhr is next") }
    at("${d}T09:00").let { eq(it.now, null, "none on in the morning"); eq(it.line(), "Dhuhr, 12:30 PM", "so the next one is named"); eq(it.states(), "-++++", "Fajr has passed"); eq(hm(it.until), "12:30", "until Dhuhr") }

    // through the night
    at("${d}T18:00").let { eq(it.day(), "Tuesday, 21 Rajab 1448", "the Hijri day turns at Maghrib"); eq(at("${d}T17:28").hijri.d, 20, "not before it") }
    at("${d}T23:00").let { eq(it.line(), "Isha, until 6:03 AM", "Isha lasts until Fajr"); eq(hm(it.until), "00:00", "midnight turns the weekday") }
    at("2026-12-30T00:40", done("$d/isha")).let { eq(it.lines[0].slot.key, "$d/fajr", "after midnight it's still last night's five"); eq(it.states() to it.marks(), "----N" to "....*", "with Isha on, and marked"); eq(it.day(), "Wednesday, 21 Rajab 1448", "a new weekday, the same Hijri day"); eq(it.next.key, "2026-12-30/fajr", "Fajr is next"); eq(it.third, false, "not the last third yet"); eq(hm(it.until), "01:51", "that's when it starts") }
    at("2026-12-30T01:52").let { eq(it.third, true, "the last third of the night"); eq(hm(it.until), "06:03", "until Fajr") }
    eq(at("2026-12-30T01:52", night = false).third, false, "unless the sunnahs are off"); eq(hm(at("2026-12-30T00:40", night = false).until), "06:03", "and then it doesn't wait for it")
    at("2026-12-30T06:03").let { eq(it.lines[0].slot.key, "2026-12-30/fajr", "Fajr starts a new five"); eq(it.states(), "N++++", "all ahead"); eq(it.third, false, "the night is over") }

    // Friday
    at("2027-01-01T12:45").let { eq(it.lines[1].slot.label, "Jumu’ah", "Jumu'ah takes Dhuhr's place"); eq(it.iqamah(it.lines[1], 0), "Khutbah 12:30, 1:30, 2:40", "every khutbah"); eq(it.iqamah(it.lines[1], 1, "\n"), "12:30\n1:30\n2:40", "one under the other"); eq(it.iqamah(it.lines[1], 2), "1:30", "the one that's left"); eq(hm(it.until), "13:30", "until it starts"); eq(it.line(), "Jumu’ah, until 3:13 PM", "it has Dhuhr's time") }
    eq(at("2027-01-01T14:50").let { it.iqamah(it.lines[1], 2) }, "2:40", "the last one stays"); eq(at("2026-12-31T20:00").lines[1].slot.jumuah, false, "not on a Thursday night"); eq(at("2027-01-01T13:00", near = false).lines[1].slot.label, "Dhuhr", "away from the masjid it's Dhuhr")

    // no masjid
    at("${d}T13:00", near = false).let { x -> eq(x.lines.map { x.iqamah(it, 0) }.all { it.isEmpty() }, true, "no iqamah without a masjid"); eq(x.said(x.lines[1]).startsWith("Dhuhr, 12:3"), true, "read out loud") }
    at("${d}T13:00", done("$d/fajr")).let { eq(it.iqamah(it.lines[2], 0), "Iqamah 4:00", "with one"); eq(it.said(it.lines[0]), "Fajr, 6:02 AM. Prayed. Iqamah 6:30", "said"); eq(it.said(it.lines[1]), "Dhuhr, 12:30 PM. Until 3:11 PM. Iqamah 1:00", "said while it's on"); eq(it.said(it.lines[2]), "Asr, 3:11 PM. Iqamah 4:00", "and before") }

    // on a journey
    val later = mapOf("$d/dhuhr" to Rec(Plan.LATER))
    at("${d}T13:00", later, false).let { eq(it.states(), "-N+++", "Dhuhr's time is still Dhuhr's"); eq(it.iqamah(it.lines[1], 2), "With Asr", "kept for later"); eq(it.line(), "Dhuhr, until ${Say.clock(it.lines[1].slot.ends, Z)}", "and until when") }
    at("${d}T15:40", later, false).let { eq(it.states(), "-NN++", "both are on in Asr's time"); eq(it.line(true).startsWith("Dhuhr and Asr, until 5:2"), true, "and named together"); eq(it.waiting?.prayer, Prayer.DHUHR, "Dhuhr is waiting") }
    at("${d}T15:40", later + done("$d/asr") + mapOf("$d/dhuhr" to Rec(Plan.LATER, doneAt = 1, how = "home")), false).let { eq(it.waiting, null, "once prayed, nothing waits"); eq(it.states() to it.marks(), "--N++" to ".**..", "and both are marked") }
    at("${d}T13:00", done("$d/dhuhr", "$d/asr"), false).let { eq(it.next.prayer, Prayer.MAGHRIB, "Asr was prayed with Dhuhr, so Maghrib is next"); eq(it.marks(), ".**..", "both marked"); eq(hm(it.until).take(4), "15:1", "Asr's time still changes what's on") }
    eq(at("${d}T18:50", mapOf("$d/maghrib" to Rec(Plan.LATER)), false).line(true).startsWith("Maghrib and Isha, until "), true, "Maghrib joins Isha")

    // days without prayer, and what isn't a mark
    at("${d}T16:20", done("$d/fajr") + later, rest = true).let { eq(it.marks(), ".....", "nothing is marked"); eq(it.states(), "--N++", "the times stay"); eq(it.iqamah(it.lines[1], 0), "Iqamah 1:00", "and nothing is waiting") }
    at("${d}T16:20", mapOf("$d/fajr" to Rec(doneAt = 1, how = "missed"), "$d/dhuhr" to Rec(doneAt = 1, how = "excused"), "$d/asr" to Rec(Plan.HOME))).let { eq(it.marks(), ".....", "missed, excused or only planned isn't a star") }

    // the one a widget fills is the one to pray
    fun Glance.lit() = lines.filter(::filled).joinToString { it.slot.prayer.id }
    eq(at("${d}T09:00", done("$d/fajr")).lit(), "dhuhr", "before Dhuhr, the next one")
    eq(at("${d}T13:00", done("$d/fajr")).lit(), "dhuhr", "the one that’s on"); eq(at("${d}T13:00", done("$d/dhuhr")).lit(), "asr", "once it’s prayed, the next")
    eq(at("${d}T23:00").lit(), "isha", "Isha until it’s prayed"); eq(at("${d}T23:00", done("$d/isha")).lit(), "", "then tomorrow’s Fajr is next, which isn’t on it")
    eq(at("2026-12-30T00:40").lit(), "isha", "still last night’s after midnight"); eq(at("2026-12-30T00:40", done("$d/isha")).lit(), "", "and nothing once it’s prayed")
    eq(at("${d}T13:00", later, false).lit(), "dhuhr", "kept for later, it’s still the one"); eq(at("${d}T15:40", later, false).lit(), "dhuhr, asr", "joined, both")
    eq(at("${d}T15:40", done("$d/dhuhr", "$d/asr"), false).lit(), "maghrib", "both prayed")
    for (x in listOf("09:00", "13:00", "16:20", "23:00")) eq(at("${d}T$x", rest = true).lit(), "", "nothing on a day without prayer, at $x")
    eq(at("2027-01-01T12:45").lit(), "dhuhr", "Jumu’ah on a Friday"); eq(at("2027-01-01T11:00").lit(), "dhuhr", "and ahead of it")
    eq(hm(at("${d}T06:30").until), "07:31", "a widget is drawn again at sunrise")

    // how often it changes: every adhan, sunrise, midnight and the last third, and no more
    fun turns(day: String, near: Boolean = true): List<String> { val out = ArrayList<String>(); var x = t("${day}T04:00"); val end = x + 24 * HOUR; while (true) { x = at(java.time.Instant.ofEpochMilli(x).atZone(Z).toLocalDateTime().toString(), near = near).until; if (x >= end) return out; out += hm(x) } }
    eq(turns(d), listOf("06:02", "07:31", "12:30", "15:11", "17:29", "18:43", "00:00", "01:51"), "eight times a day"); eq(turns("2027-01-01").size, 11, "and when each khutbah starts on a Friday")

    // ---- the room there is ----

    // cells to dp the way launchers do it, from Android's own table, and what a phone with bigger cells gives
    fun up(n: Int, m: Int) = 73f * n - 16 to 118f * m - 16
    fun side(n: Int, m: Int) = 142f * n - 15 to 66f * m - 15
    val real = listOf(at("${d}T16:20", done("$d/fajr", "$d/dhuhr")), at("${d}T09:00"), at("2027-01-01T12:45"), at("${d}T15:40", later, false), at("2026-12-30T01:52"), Glance.sample(Z, LocalDate.parse(d)))
    // about as wide as the phone's own letters, and as tall as Latin, Arabic and Urdu ones
    fun em(s: String) = s.sumOf { (if (it in "il.,:’' ") .27 else if (it.isDigit()) .56 else if (it.isUpperCase() || it in "mw%") .72 else .53).toDouble() }.toFloat()
    for (g in real) for (scale in listOf(1f, 1.3f, 2f)) for (tall in listOf(1.18f, 1.45f, 2.2f)) {
        for ((w, h) in listOf(2, 3, 4, 5).flatMap { n -> listOf(up(n, 1), side(n, 1)) } + listOf(up(3, 2), up(4, 2), 160f to 60f, 165f to 86f)) for (plan in listOf(true, false)) {
            val s = g.small(Glance.Room(w, h, scale, tall, ::em), plan); val what = "small ${w}x$h, text $scale, letters $tall"; val iw = w - 24; val ih = h - 2 * Glance.edge(h)
            val now = em(g.line(s.short)) * s.now + if (g.now?.prayed == true) 20 else 0; val count = em(if (s.named) g.lead().replace("%s", "10:02:03") else "10:02:03") * 1.05f * s.count
            eq(s.now > 7.5f && s.count > 9, true, "$what: large enough to read, ${s.now} and ${s.count}")
            if (s.flat) eq(now + count + 6 <= iw && s.count * tall <= h - 4, true, "$what: one line fits, $now and $count of $iw") else eq(now <= iw + .5f && count <= iw + .5f && tall * (s.now + s.left + s.plan + if (s.named) s.count else 0f) + (if (s.named) 0f else s.count * 1.2f) <= ih + 1, true, "$what: fits")
            if (g.now != null && !s.flat) eq(s.named || s.left > 0 || ih < 70 || tall > 1.2f || scale > 1, true, "$what: says what it's counting to")
        }
        for (n in 3..5) for (m in 2..4) for ((w, h) in listOf(up(n, m), side(n, m), 88f * n - 16 to 92f * m - 10)) {
            val f = g.five(Glance.Room(w, h, scale, tall, ::em)); val what = "five ${w}x$h, text $scale, letters $tall"; val iw = w - 24; val ih = h - 2 * Glance.edge(h); val lead = em(g.lead().replace("%s", "10:02:03")) * 1.05f * f.count
            eq(lead <= iw + .5f && em(g.day(f.short)) * f.day <= iw + .5f, true, "$what: the date and the countdown fit"); eq(f.name > 6.5f, true, "$what: large enough, ${f.name}")
            if (f.one) eq(em(g.day(f.short)) * f.day + lead + 10 <= iw, true, "$what: side by side")
            val frame = (if (f.one) tall * maxOf(f.day, f.count) else tall * (f.day + f.count))
            for (l in g.lines) { val q = g.iqamah(l, if (l.slot.jumuah) f.khutbah else f.iqamah, if (f.wide) "\n" else ", ").split('\n').filter { it.isNotEmpty() }
                if (f.wide) { val col = (iw - 20) / 5 - 6; eq((listOf(em(l.slot.label) * f.name, em(Say.bare(l.slot.adhan, Z)) * 1.05f * f.time) + q.map { em(it) * f.more }).all { it <= col + .5f }, true, "$what: ${l.slot.label} fits its arch"); eq(frame + f.star + tall * f.name + 1.2f * f.time + 1.2f * f.more * q.size <= ih + 1, true, "$what: ${l.slot.label} isn't cut off") }
                else { eq(16 + f.star + 7 + em(l.slot.label) * f.name + 6 + em(Say.bare(l.slot.adhan, Z)) * 1.05f * f.time + (if (q.isEmpty()) 0f else 8 + em(q[0]) * f.more) <= iw + 1, true, "$what: ${l.slot.label} fits its line"); eq(frame + tall * f.sun + 5 * maxOf(tall * f.name, 1.2f * f.time) <= ih + 1, true, "$what: all five fit") } }
        }
    }
    // the shapes it takes, on a phone with plain text
    fun five(w: Float, h: Float) = real[0].five(Glance.Room(w, h, 1f, 1.18f, ::em))
    eq(listOf(up(3, 2), up(4, 2), up(5, 2), up(4, 3), up(5, 4), side(3, 2), side(5, 4)).map { (w, h) -> five(w, h).wide }, listOf(false, true, true, false, false, true, true), "arches when it's wide, a list when it's tall")
    five(up(5, 2).first, up(5, 2).second).let { eq(it.arch && it.iqamah == 0 && it.day > 12, true, "five by two has the date, arches and iqamahs") }; five(up(5, 4).first, up(5, 4).second).let { eq(it.sun > 0 && it.iqamah == 0, true, "the tall one has sunrise too") }
    real[2].five(Glance.Room(276f, 337f, 1f, 1.18f, ::em)).let { eq(it.iqamah == 0 && it.khutbah < 2, true, "every khutbah on a Friday") }
    real[0].small(Glance.Room(130f, 102f, 1f, 1.18f, ::em), true).let { eq(it.left > 0 && !it.named && it.plan == 0f, true, "two by one stacks the countdown") }; real[0].small(Glance.Room(276f, 102f, 1f, 1.18f, ::em), true).let { eq(it.named && it.plan > 0, true, "four by one has room for what's planned") }; eq(real[0].small(Glance.Room(269f, 51f, 1f, 1.18f, ::em), true).flat, true, "sideways it's one line")

    // ---- reading size ----
    eq(Sizes.arabic(26f, 1) to Sizes.meaning(15f, 1), 26f to 15f, "the second step is how it was"); eq((0..3).map { Sizes.arabic(26f, it) }.zipWithNext().all { (a, b) -> b > a * 1.1f }, true, "each step is larger"); eq((0..3).map(Sizes::space).zipWithNext().all { (a, b) -> b > a }, true, "and has more room between lines"); eq(Sizes.space(1), 1.05f, "as it was"); eq(Sizes.pauses("قَبْلَ ۚ بَعْدَ") to Sizes.pauses("قَبْلَ بَعْدَ"), true to false, "the marks for stopping"); eq(Sizes.space(1, true) > Sizes.space(3), true, "and they get more room"); eq(Sizes.arabic(26f, 9) to Sizes.arabic(26f, -1), Sizes.arabic(26f, 3) to Sizes.arabic(26f, 0), "nothing outside the four"); eq(Sizes.meaning(13.5f, 0) >= 12.5f, true, "never too small to read")
}
