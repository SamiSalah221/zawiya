import com.samisalah.zawiya.core.Closes
import com.samisalah.zawiya.core.Elsewhere
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.GateKeeper
import com.samisalah.zawiya.core.How
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Rules
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Style
import com.samisalah.zawiya.core.Timetable
import com.samisalah.zawiya.core.slot
import java.time.LocalDate

/** Praying at a masjid that isn't saved. */
fun elsewhereRules(tt: Timetable) {
    val day = LocalDate.parse("2026-12-29"); val gaps = Timetable.GAPS; val rules = Rules(); val start = t("2026-12-29T00:00")
    fun days(near: Boolean) = (-1L..1L).flatMap { tt.day(day.plusDays(it), Z, LAT, LNG, near) }
    val near = days(true); val away = days(false)
    fun at(s: String) = t("2026-12-29T$s")
    fun of(p: Prayer, all: List<Slot> = near) = all.first { it.date == day && it.prayer == p }
    val dhuhr = of(Prayer.DHUHR); val asr = of(Prayer.ASR); val maghrib = of(Prayer.MAGHRIB)
    // everything before today's prayer in question is prayed
    fun upTo(p: Prayer, all: List<Slot> = near) = all.filter { it.adhan < of(p, all).adhan }.associate { it.key to Rec(doneAt = 1, how = "mosque") }
    fun ev(now: Long, recs: Map<String, Rec>, all: List<Slot> = near) = GateKeeper.evaluate(now, all, recs, rules, start)

    // when it's offered
    eq(Elsewhere.may(at("12:19"), dhuhr, null, 40), false, "not before the phone asks")
    eq(Elsewhere.may(at("12:20"), dhuhr, null, 40), true, "before the adhan, once it asks")
    eq(Elsewhere.may(dhuhr.ends - MIN, dhuhr, Rec(Plan.HOME), 40), true, "long after, while its time lasts, whatever they said before")
    eq(Elsewhere.may(dhuhr.ends, dhuhr, null, 40), false, "not once its time has ended")
    eq(Elsewhere.may(at("13:00"), dhuhr, Rec(doneAt = 1, how = "home"), 40), false, "not when it's logged")
    eq(Elsewhere.may(at("13:00"), dhuhr, Rec(Plan.MASJID, arrivedAt = 1), 40), false, "not when they're already there")

    // when it starts there
    eq(hm(Elsewhere.usual(asr, gaps)), "15:56", "their own minutes after the adhan, not the saved masjid's")
    eq(hm(Elsewhere.starts(at("12:22"), dhuhr, gaps, null)), "13:01", "tapped before the adhan")
    eq(hm(Elsewhere.starts(at("14:30"), dhuhr, gaps, null)), "14:30", "tapped long after, it's about now")
    eq(hm(Elsewhere.starts(at("12:22"), dhuhr, gaps, at("12:45"))), "12:45", "what they said wins")
    eq(hm(Elsewhere.starts(at("12:50"), dhuhr, gaps, at("12:45"))), "12:50", "never before they said so")
    eq(hm(Elsewhere.starts(at("12:22"), dhuhr, gaps, at("12:00"))), "12:30", "never before the adhan")
    eq(Elsewhere.choices(at("15:20"), asr).map(::hm), listOf("15:20", "15:25", "15:30", "15:45", "16:00"), "times to tap")
    eq(Elsewhere.choices(at("12:22"), dhuhr).map(::hm), listOf("12:30", "12:35", "12:40", "12:45", "13:00"), "from the adhan on")
    eq(Elsewhere.choices(maghrib.ends - 3 * MIN, maghrib).map(::hm), listOf("18:40"), "inside the prayer's time")
    eq(Elsewhere.choices(maghrib.ends - MIN, maghrib).size, 0, "nothing left to tap")

    // it opens at once, and is logged a while after it starts
    for ((tapped, starts, what) in listOf(Triple("12:22", "13:01", "before the adhan"), Triple("12:45", "13:01", "after it"), Triple("14:30", "14:30", "long after"))) {
        val r = Elsewhere.take(at(tapped), Rec(), Elsewhere.starts(at(tapped), dhuhr, gaps, null))
        val recs = upTo(Prayer.DHUHR) + (dhuhr.key to r)
        eq(ev(at(tapped), recs).gate is Gate.Open, true, "$what: open right away")
        eq(ev(at(starts) + 9 * MIN, recs).settle[dhuhr.key], null, "$what: not logged yet")
        ev(at(starts) + 10 * MIN, recs).settle[dhuhr.key].let { eq(it?.how to it?.doneAt?.let(::hm), "mosque" to starts, "$what: logged at the masjid") }
    }
    // at the very end of the time: it stays open, and the next prayer's question doesn't lose it
    val late = dhuhr.ends - MIN
    val lateRecs = upTo(Prayer.DHUHR) + (dhuhr.key to Elsewhere.take(late, Rec(), Elsewhere.starts(late, dhuhr, gaps, null)))
    eq(ev(dhuhr.ends + MIN, lateRecs).gate.slot?.key, asr.key, "the next one is asked as usual")
    eq(ev(dhuhr.ends + 9 * MIN, lateRecs).settle[dhuhr.key]?.how, "mosque", "and this one is logged")

    // nothing is ever logged for someone who didn't say so
    eq(ev(at("13:30"), upTo(Prayer.DHUHR)).settle.size, 0, "silence logs nothing")
    eq(ev(at("13:30"), upTo(Prayer.DHUHR)).gate is Gate.Ask, true, "and it still asks")

    // taking it back
    val took = Elsewhere.take(at("12:45"), Rec(), at("13:01"))
    eq(Elsewhere.back(took), Rec(), "as if nothing was said")
    eq(ev(at("12:46"), upTo(Prayer.DHUHR) + (dhuhr.key to Elsewhere.back(took))).gate is Gate.Ask, true, "asked again")

    // Friday: the khutbah there isn't known
    val friday = dhuhr.copy(jumuah = true, iqamahs = listOf(at("12:30"), at("13:30")))
    val fri = near.map { if (it.key == dhuhr.key) friday else it }
    eq(hm(Elsewhere.starts(at("12:00"), friday, gaps, null)), "13:01", "about, by their own gap, not a saved khutbah")
    val jr = upTo(Prayer.DHUHR) + (dhuhr.key to Elsewhere.take(at("12:00"), Rec(), at("13:01")))
    eq(ev(at("12:00"), jr, fri).gate is Gate.Open, true, "open for Jumu'ah too")
    eq(ev(at("13:11"), jr, fri).settle[dhuhr.key]?.how, "mosque", "and logged the same way")
    eq(hm(Elsewhere.Said(listOf(dhuhr.key), at("13:01"), true, at("12:00")).askAt), "13:46", "the question waits for the khutbah and the prayer")

    // on a journey there's no iqamah, and two can be joined
    val ad = of(Prayer.DHUHR, away); val aa = of(Prayer.ASR, away)
    eq(ev(at("12:45"), upTo(Prayer.DHUHR, away), away).gate is Gate.PrayHome, true, "closed until they've prayed")
    val one = Elsewhere.take(at("12:45"), Rec(), at("13:01"))
    val both = upTo(Prayer.DHUHR, away) + (ad.key to one) + (aa.key to one)
    eq(ev(at("12:45"), both, away).gate is Gate.Open, true, "both: open now")
    ev(at("13:11"), both, away).settle.let { eq(it[ad.key]?.how to it[aa.key]?.how, "mosque" to "mosque", "both logged together, not at the second's own time") }
    eq(ev(aa.adhan + MIN, both, away).gate is Gate.Open, true, "both: and nothing closes for the second")
    ev(aa.adhan + MIN, both, away).settle.let { eq(it[ad.key]?.how to it[aa.key]?.how, "mosque" to "mosque", "both logged") }
    val joined = upTo(Prayer.DHUHR, away) + (ad.key to Rec(Plan.LATER))
    val g = ev(aa.adhan + MIN, joined, away).gate
    eq(g.slot?.key, ad.key, "one put off to join comes up at the next one's time")
    eq(Elsewhere.may(aa.adhan + MIN, g.slot!!, joined[ad.key], 40), true, "and can be said from there")
    eq(ev(aa.adhan + MIN, joined + (ad.key to Elsewhere.take(aa.adhan + MIN, Rec(Plan.LATER), aa.adhan + 30 * MIN)), away).gate.slot?.key, aa.key, "then only the second is asked")

    // the gentle and reminder ways
    val gr = upTo(Prayer.DHUHR) + (dhuhr.key to took)
    for (style in listOf(Style.GENTLE, Style.REMIND, Style.FULL)) for (shut in listOf(emptyMap(), mapOf(dhuhr.key to Closes.LET))) {
        fun look(now: Long) = Closes.evaluate(now, near, gr, rules, start, How(style, shut = shut))
        eq(look(at("12:46")).gate is Gate.Open, true, "${style.id}: open")
        eq(look(at("13:11")).settle[dhuhr.key]?.how, "mosque", "${style.id}: logged")
    }

    // keeping what they said
    val said = Elsewhere.Said(listOf(asr.key), at("15:56"), false, at("15:20"), 33.5, -112.1)
    eq(Elsewhere.Said.of(said.pack()), said, "kept and read back")
    eq(Elsewhere.Said.of(said.copy(lat = null, lng = null).pack()), said.copy(lat = null, lng = null), "without a place")
    for (bad in listOf("", "x", "|1|false|2||", "a|b|false|2||")) eq(Elsewhere.Said.of(bad), null, "nonsense: $bad")

    // whether a place is worth asking about
    val icc = Elsewhere.Point(LAT, LNG, 120)
    eq(Elsewhere.worth(33.5, -112.1, listOf(icc), emptyList()), true, "another masjid in town")
    eq(Elsewhere.worth(LAT + .001, LNG, listOf(icc), emptyList()), false, "the saved one")
    eq(Elsewhere.worth(LAT + .003, LNG, listOf(icc.copy(radius = 400)), emptyList()), false, "a wide saved one")
    eq(Elsewhere.worth(33.5, -112.1, listOf(icc), listOf(Elsewhere.Point(33.501, -112.1))), false, "turned down before")
    eq(Elsewhere.worth(34.5, -112.1, listOf(icc), emptyList()), false, "too far for the main masjid's times")
    eq(Elsewhere.worth(34.5, -112.1, emptyList(), emptyList()), true, "with nothing saved, anywhere")
    eq(Elsewhere.places(Elsewhere.turnDown(Elsewhere.turnDown("", 1.5, 2.5), 3.5, 4.5)), listOf(Elsewhere.Point(1.5, 2.5), Elsewhere.Point(3.5, 4.5)), "places turned down")
    eq(Elsewhere.places("junk;1,x;"), emptyList<Elsewhere.Point>(), "nonsense places")

    // asking once it's over
    val done = Rec(Plan.MASJID, at("15:56"), at("15:20"), at("15:56"), "mosque")
    val pending = done.copy(doneAt = null, how = null)
    fun ask(now: Long, r: Rec?, s: Elsewhere.Said = said, no: List<Elsewhere.Point> = emptyList(), saved: List<Elsewhere.Point> = listOf(icc)) = Elsewhere.ask(now, s, r, saved, no)
    eq(ask(at("15:30"), pending), Elsewhere.Ask.WAIT, "not yet")
    eq(ask(at("16:10"), done), Elsewhere.Ask.WAIT, "still praying")
    eq(ask(at("16:11"), done), Elsewhere.Ask.NOW, "after the prayer")
    eq(ask(at("16:11") + 24 * 60 * MIN, done), Elsewhere.Ask.FORGET, "a day on, the place is forgotten")
    eq(ask(at("16:11"), Elsewhere.back(done)), Elsewhere.Ask.FORGET, "taken back")
    eq(ask(at("16:11"), null), Elsewhere.Ask.FORGET, "gone")
    eq(ask(at("16:11"), done.copy(how = "home")), Elsewhere.Ask.FORGET, "they prayed at home after all")
    eq(ask(at("16:11"), done, said.copy(lat = null, lng = null)), Elsewhere.Ask.FORGET, "no place, no question")
    eq(ask(at("15:30"), pending, said.copy(lat = null, lng = null)), Elsewhere.Ask.WAIT, "kept so it can be taken back")
    eq(ask(at("16:11"), done, no = listOf(Elsewhere.Point(33.5, -112.1))), Elsewhere.Ask.FORGET, "turned down")
    eq(ask(at("16:11"), done, saved = listOf(icc, Elsewhere.Point(33.5, -112.1, 120))), Elsewhere.Ask.FORGET, "saved some other way")
}
