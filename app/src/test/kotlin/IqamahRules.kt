import com.samisalah.zawiya.core.*
import java.time.*

/** Iqamah times: what a masjid posts, how each prayer is set, and what happens when it moves. */
fun iqamahRules(tt: Timetable) {
    fun day(s: String) = LocalDate.parse(s)
    fun at(s: String) = LocalTime.parse(s)
    fun row(vararg x: String) = x.map(::at).let { l -> Row(listOf(l[0], l[2], l[4], l[6], l[8]), listOf(l[1], l[3], l[5], l[7], l[9]), at("07:30")) }
    // ---- reading each prayer's rule off a timetable ----
    eq(tt.rules!!.map { it.toString() }, listOf("06:30", "13:00", "16:15", "+7", "19:30"), "set times stay, Maghrib follows the sunset")
    val after = tt.day(day("2027-02-05"), Z, LAT, LNG, true)
    eq(after.map { hm(it.iqamahs[0]) }.let { listOf(it[0], it[1], it[2], it[4]) }, listOf("06:30", "12:30", "16:15", "19:30"), "past the end the last set times stay, and Friday keeps its khutbahs"); eq(after[3].iqamahs[0] - after[3].adhan, 7 * MIN, "and Maghrib keeps its minutes"); eq(after.map { it.estimated }, listOf(true, false, true, true, true), "said to be about")
    // ---- the adhan catching up ----
    eq(Iqamah.on(IqRule(at("16:00")), 2, t("2027-03-01T15:57"), t("2027-03-01T18:20"), day("2027-03-01"), Z).let { hm(it.first) to it.second }, "16:15" to true, "a set time the adhan has reached")
    eq(Iqamah.on(IqRule(at("16:00")), 2, t("2027-03-01T15:40"), t("2027-03-01T18:20"), day("2027-03-01"), Z).let { hm(it.first) to it.second }, "16:00" to false, "still fine with 20 minutes")
    eq(Iqamah.on(IqRule(null, 7), 3, t("2027-03-01T18:20"), t("2027-03-01T19:30"), day("2027-03-01"), Z).let { hm(it.first) to it.second }, "18:27" to false, "minutes after the adhan")
    val odd = Timetable(mapOf(day("2027-03-01") to row("05:30", "06:00", "12:40", "13:00", "16:02", "16:00", "18:20", "18:27", "19:30", "20:00")), emptyList()).day(day("2027-03-01"), Z, LAT, LNG, true)
    eq(hm(odd[2].iqamahs[0]) to odd[2].estimated, "16:15" to true, "a posted iqamah before its own adhan isn't believed"); eq(odd.filter { it.prayer != Prayer.ASR }.any { it.estimated }, false, "and only that one")
    // ---- set by hand ----
    val mine = listOf(null, IqRule(at("13:30")), IqRule(null, 25), null, null); val own = Timetable.NONE.day(day("2027-05-03"), Z, LAT, LNG, true, mine = mine)
    eq(hm(own[1].iqamahs[0]) to own[1].estimated, "13:30" to false, "set by hand"); eq(own[2].iqamahs[0] - own[2].adhan, 25 * MIN, "minutes by hand"); eq(own[0].estimated, true, "the rest is a guess")
    eq(listOf("13:00", "+7", "", "x").map { IqRule.of(it)?.toString() }, listOf("13:00", "+7", null, null), "kept and read back")
    eq(Timetable(emptyMap(), listOf(at("12:30"))).day(day("2027-01-01"), Z, LAT, LNG, true, jumuahAt = listOf(at("13:15")))[1].iqamahs.map(::hm), listOf("13:15"), "khutbahs set by hand come first")
    eq(tt.day(day("2026-12-29"), Z, LAT, LNG, true, mine = mine).map { hm(it.iqamahs[0]) }.take(3), listOf("06:30", "13:30", "15:36"), "what he set himself comes before a timetable")
    // ---- moving ----
    val a = tt.rows
    eq(Iqamah.moves(a, day("2027-01-14")).map { "${it.prayer.id} ${it.from} ${it.to}" }, listOf("isha 19:00 19:15"), "Isha moves"); eq(Iqamah.moves(a, day("2027-01-13")), emptyList<Iqamah.Move>(), "Maghrib following the sunset isn't a move")
    eq(Iqamah.coming(a, day("2026-12-29")).map { "${it.on} ${it.prayer.id}" }, listOf("2027-01-14 isha", "2027-01-21 asr", "2027-01-21 isha"), "everything coming up")
    val new = a.mapValues { (d, r) -> if (d >= day("2027-01-02")) r.copy(iqamah = r.iqamah.toMutableList().also { it[2] = at("16:15"); it[3] = r.iqamah[3].plusMinutes(3) }) else r }
    eq(Iqamah.changed(a, new, day("2026-12-30")).map { "${it.on} ${it.prayer.id} ${it.to}" }, listOf("2027-01-02 asr 16:15", "2027-01-02 maghrib 17:42"), "what the masjid changed after posting it"); eq(Iqamah.changed(a, a, day("2026-12-30")), emptyList<Iqamah.Move>(), "nothing when it's the same")
    // clocks going forward: everything shifts together, and nothing moved
    val spring = mapOf(day("2027-03-13") to row("05:10", "05:40", "12:15", "12:30", "15:30", "15:50", "18:05", "18:12", "19:20", "19:40"), day("2027-03-14") to row("06:09", "06:39", "13:14", "13:29", "16:31", "16:51", "19:06", "19:13", "20:21", "20:41"))
    eq(Iqamah.moves(spring, day("2027-03-14")), emptyList<Iqamah.Move>(), "the clock change isn't a move for prayers that follow the adhan")
    // ---- far north and south, where the sun may not set ----
    for ((la, ln, z) in listOf(Triple(69.65, 18.96, "Europe/Oslo"), Triple(78.22, 15.65, "Arctic/Longyearbyen"), Triple(-77.85, 166.67, "Antarctica/McMurdo"), Triple(64.15, -21.94, "Atlantic/Reykjavik"), Triple(51.51, -0.13, "Europe/London"), Triple(55.68, 12.57, "Europe/Copenhagen"), Triple(48.86, 2.35, "Europe/Paris"))) for (d in listOf("2027-06-21", "2027-12-21", "2027-03-20")) Method.entries.forEach { m ->
        val l = Timetable.NONE.day(day(d), ZoneId.of(z), la, ln, false, m); n++; check(l.zipWithNext().all { (x, y) -> x.adhan < y.adhan } && l.all { it.ends > it.adhan }) { "$la on $d by ${m.id}: ${l.map { it.adhan }}" } }
    // ---- the feed ----
    val feed = """{"status":"success","data":{"salah":[{"date":"Monday, Dec 28, 2026","hijri_date":"19, 1448","fajr":"6:02AM","sunrise":"7:31AM","zuhr":"12:29PM","asr":"3:10PM","maghrib":"5:28PM","isha":"6:42PM"},{"date":"Tuesday, Dec 29, 2026","fajr":"6:02AM","sunrise":"7:31AM","zuhr":"12:30PM","asr":"3:11PM","maghrib":"5:29PM","isha":"6:43PM"},{"date":"Wednesday, Dec 30, 2026","fajr":"6:03AM","sunrise":"7:31AM","zuhr":"","asr":"3:11PM","maghrib":"5:30PM","isha":"6:43PM"}],
        "iqamah":[{"date":"Tuesday, Dec 29, 2026","fajr":"6:30AM","zuhr":"1:00PM","asr":"4:00PM","maghrib":"5:36PM","isha":"7:00PM","jummah1":"12:30 PM","jummah2":"1:30PM"},{"date":"Monday, Dec 28, 2026","fajr":"6:30AM","zuhr":"1:00PM","asr":"4:00PM","maghrib":"5:35PM","isha":"7:00PM","jummah1":"12:30 PM","jummah2":"1:30PM"},{"date":"Wednesday, Dec 30, 2026","fajr":"6:30AM","zuhr":"1:00PM","asr":"4:00PM","maghrib":"5:37PM","isha":"7:00PM"}],
        "reminder":[],"masjid_info":{"name":"A Masjid \u0627","location":"1 Main St","logo":"https:\/\/x\/y.png","n":3.5,"ok":true,"no":null}},"message":"Masjid Records"}"""
    val p = Masjidal.read(feed)!!
    eq(p.rows.keys.toList(), listOf(day("2026-12-28"), day("2026-12-29")), "matched by date, and a day with a time missing is left out"); eq(p.rows[day("2026-12-29")], a[day("2026-12-29")], "the same as the timetable"); eq(p.jumuah.map { "$it" }, listOf("12:30", "13:30"), "khutbahs"); eq(p.name to p.address, "A Masjid ا" to "1 Main St", "whose it is")
    eq(Timetable.parse(Masjidal.csv(p)).let { it.rows to it.jumuah }, p.rows to p.jumuah, "kept and read back the same")
    for (bad in listOf("", "<html>no</html>", "{", "[]", "{\"data\":5}", "{\"data\":{\"salah\":[],\"iqamah\":[]}}", feed.take(700), "{\"a\":\"\\u12\"}", "[".repeat(5000))) eq(Masjidal.read(bad), null, "not the feed: ${bad.take(20)}")
    eq(listOf("https://timing.athanplus.com/masjid/widgets/monthly?masjid_id=AbCdEfGh&theme=2", "<div data-masjid-id=\"AbCdEfGh\">", "AbCdEfGh", "mymasjid.org", "abcdefgh").map(Masjidal::id), listOf("AbCdEfGh", "AbCdEfGh", "AbCdEfGh", null, null), "finding the number")
    eq(listOf("5:35PM", "12:30 PM", "12:05AM", "17:35", "", null).map(Masjidal::time), listOf(at("17:35"), at("12:30"), at("00:05"), at("17:35"), null, null), "every way a time is written"); eq(Timetable.live("# live: masjidal AbCdEfGh\n2026"), "masjidal AbCdEfGh", "where it's posted")
}
