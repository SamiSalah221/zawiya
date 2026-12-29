import com.samisalah.zawiya.core.Following
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Timetable
import java.time.LocalDate
import java.time.ZoneId

/** When the adhkar come up after a prayer. */
fun afterRules() {
    val z = ZoneId.of("America/Phoenix"); val day = LocalDate.parse("2026-12-29"); fun at(s: String, d: LocalDate = day) = Timetable.at(d, java.time.LocalTime.parse(s), z)
    val s = Timetable.NONE.day(day, z, 33.42, -111.94, true); val asr = s[2].copy(iqamahs = listOf(at("16:00"))); val dhuhr = s[1].copy(iqamahs = listOf(at("13:00")))
    fun due(x: Slot, r: Rec?, came: Long? = null, wait: Int = 12) = Following.due(x, r, wait, came)?.let { it.at to it.masjid }

    // at the masjid
    eq(due(asr, Rec(Plan.MASJID, at("16:00"), arrivedAt = at("15:50"))), at("16:12") to true, "a while after iqamah")
    eq(due(asr, Rec(Plan.MASJID, at("16:00"), arrivedAt = at("15:50"), doneAt = at("16:00"), how = "mosque")), at("16:12") to true, "the same once it’s logged")
    eq(due(asr, Rec(Plan.MASJID, at("16:00"), arrivedAt = at("16:06"))), at("16:18") to true, "later for someone who came late")
    for (w in Following.WAITS) eq(due(asr, Rec(Plan.MASJID, at("16:00"), arrivedAt = at("15:50")), wait = w), at("16:00") + w * MIN to true, "$w minutes")
    eq(due(asr, null, at("15:40")), at("16:12") to true, "noticed there without saying so")
    eq(due(asr, Rec(Plan.MASJID, at("16:00"))), null, "on the way, but not there")
    eq(due(asr.copy(iqamahs = emptyList()), Rec(Plan.MASJID, arrivedAt = asr.adhan - MIN)), asr.adhan + 12 * MIN to true, "a masjid with no times")
    // Friday
    val fri = dhuhr.copy(date = LocalDate.parse("2027-01-01"), jumuah = true, iqamahs = listOf(at("12:30"), at("13:30")))
    eq(due(fri, Rec(Plan.MASJID, at("13:30"), arrivedAt = at("13:20"))), at("14:15") to true, "after the khutbah he went to, and the prayer")

    // at home
    eq(due(asr, Rec(Plan.HOME, doneAt = at("15:25"), how = "home")), at("15:25") to false, "the moment he says it")
    eq(due(asr, Rec(Plan.HOME, doneAt = at("18:00"), how = "late")), at("18:00") to false, "a late one too")
    eq(due(asr, Rec(Plan.HOME, doneAt = asr.ends + MIN, how = "home")), null, "filling in an old one isn’t the moment")
    eq(due(asr, Rec(doneAt = at("16:20"), how = "mosque")), at("16:20") to false, "said by hand that he prayed there"); eq(due(asr, Rec(doneAt = at("17:00"), how = "mosque")), null, "an hour later is only bookkeeping")
    for (h in listOf("missed", "excused")) eq(due(asr, Rec(doneAt = at("15:25"), how = h)), null, h)
    eq(due(asr, null), null, "nothing yet"); eq(due(asr, Rec(Plan.HOME)), null, "only planned")

    // asking once
    val a = Following.Due(asr, at("16:12"), true); val d = Following.Due(dhuhr, at("16:12"), false)
    eq(Following.now(at("16:11"), listOf(a), 0), null, "not before"); eq(Following.now(at("16:12"), listOf(a), 0), a, "on the minute"); eq(Following.now(at("16:51"), listOf(a), 0), a, "still worth asking"); eq(Following.now(at("16:52"), listOf(a), 0), null, "then not")
    eq(Following.now(at("16:20"), listOf(a), at("16:12")), null, "once"); eq(Following.now(at("16:20"), listOf(a), at("16:00")), a, "an answer to an older one doesn’t count")
    eq(Following.now(at("16:13"), listOf(d, a), 0), a, "two said together are asked about once, as the second"); eq(Following.now(at("16:13"), listOf(d, a), at("16:13")), null, "and then neither")
    eq(Following.next(at("16:00"), listOf(a), 0), a, "what to wake up for"); eq(Following.next(at("16:12"), listOf(a), 0), null, "nothing left"); eq(Following.next(at("16:00"), listOf(a), at("16:12")), null, "read early")
}
