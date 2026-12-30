import com.samisalah.zawiya.core.Hijri
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Recited
import java.time.LocalDate

/** What he recited: the right page for the day, and nothing made up where nothing is fixed. */
fun recitedRules() {
    val tue = LocalDate.parse("2026-12-29"); val fri = LocalDate.parse("2027-01-01")
    fun of(p: Prayer, d: LocalDate, jumuah: Boolean = false, h: Hijri = Hijri.of(d)) = Recited.of(p, d, jumuah, h)
    fun ids(p: Prayer, d: LocalDate, jumuah: Boolean = false, h: Hijri = Hijri.of(d)) = of(p, d, jumuah, h).map { it.id }
    fun surahs(id: String) = Recited.get(id)!!.told.map { it.surahs }

    // no rotation: every day that isn't Friday gives the same answer, and it's that nothing is fixed
    val plain = Hijri(1448, 7, 3)
    for (p in Prayer.entries) {
        for (i in 0L..20L) { val d = tue.plusDays(i); if (d.dayOfWeek != java.time.DayOfWeek.FRIDAY) eq(of(p, d, h = plain).first().id, p.id, "${p.label} on $d") }
        eq(of(p, tue, h = plain).first().brief, "Nothing is fixed for this prayer", "${p.label}: nothing fixed")
        eq(of(p, tue, h = plain).first().said.startsWith("Nothing is fixed for ${p.label}."), true, "${p.label}: said plainly")
    }

    // Friday
    eq(of(Prayer.FAJR, fri).first().id to surahs("friday_fajr"), "friday_fajr" to listOf(listOf(32, 76)), "Friday Fajr")
    eq(ids(Prayer.DHUHR, fri, true), listOf("jumuah", "minbar"), "Jumu’ah"); eq(surahs("jumuah"), listOf(listOf(62, 63), listOf(87, 88), listOf(62, 88)), "its pairs")
    eq(ids(Prayer.DHUHR, fri), listOf("dhuhr"), "at home on Friday it’s Dhuhr"); eq(ids(Prayer.DHUHR, tue, true, plain), listOf("dhuhr"), "no Jumu’ah on a Tuesday")
    eq(ids(Prayer.ASR, fri, h = plain), listOf("asr"), "the rest of Friday is as any day")

    // Eid, on any day of the week
    for (h in listOf(Hijri(1448, 10, 1), Hijri(1448, 12, 10))) {
        eq(ids(Prayer.FAJR, tue, h = h), listOf("fajr", "eid", "before_fajr"), "Eid morning"); eq(ids(Prayer.DHUHR, fri, true, h), listOf("jumuah", "eid", "minbar"), "Eid on a Friday")
        eq(ids(Prayer.ISHA, tue, h = h), listOf("isha", "witr", "night", "sleep"), "over by night")
    }
    eq(surahs("eid"), listOf(listOf(50, 54), listOf(87, 88)), "the two Eids")

    eq(surahs("witr"), listOf(listOf(87, 109, 112)), "witr"); eq(ids(Prayer.MAGHRIB, tue, h = plain), listOf("maghrib", "after_maghrib"), "after Maghrib")
    eq(Recited.get("after_maghrib")!!.told.size, 0, "disputed, so nothing")

    // every entry holds together
    val inArabic = mapOf("Fajr" to "الفجر|الصبح|الغداة", "Dhuhr" to "الظهر", "Asr" to "العصر", "Maghrib" to "المغرب", "Isha" to "العشاء")
    eq(Recited.all.map { it.id }.distinct().size, Recited.all.size, "one of each")
    for (x in Recited.all) for (y in x.told + x.length) {
        eq(y.surahs.all { it in 1..114 && it in Recited.names }, true, "${x.id}: a surah"); eq(y.ar.isNotBlank() && y.en.isNotBlank() && y.cite.isNotBlank(), true, "${x.id}: whole")
        eq(y.grades.none { g -> listOf("weak", "Daif", "made up").any { it in g.second } }, true, "${x.id}: nothing weak")
        // a report cut short: the English goes on to a prayer the Arabic on the page never reaches
        val bare = y.ar.filter { it in '\u0621'..'\u064A' || it == ' ' }
        for ((word, ar) in inArabic) {
            val said = Regex("\\b$word\\b").containsMatchIn(y.en); val there = ar.split('|').any { it in bare }
            eq(said, there, "${y.cite}: the English and the Arabic shown don’t agree on $word")
        }
        // only the two Sahih books go without a grading
        eq(y.grades.isNotEmpty() || y.cite.startsWith("Bukhari") || y.cite.startsWith("Muslim"), true, "${x.id}: graded")
    }
}
