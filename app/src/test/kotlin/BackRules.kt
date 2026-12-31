import com.samisalah.zawiya.core.LookBack
import com.samisalah.zawiya.core.Seg

/** Looking back: which part of the day each thing falls in. */
fun backRules() {
    val adhans = listOf(100L, 200L, 300L, 400L, 500L)
    check(LookBack.part(100, adhans) == 0) { "back: at Fajr’s adhan" }; n++
    check(LookBack.part(199, adhans) == 0) { "back: just before Dhuhr is still Fajr’s" }; n++
    check(listOf(200L, 300L, 400L, 500L).map { LookBack.part(it, adhans) } == listOf(1, 2, 3, 4)) { "back: each adhan starts its part" }; n++
    check(LookBack.part(900, adhans) == 4) { "back: late at night" }; n++
    check(LookBack.part(50, adhans) == 4) { "back: before Fajr is the night" }; n++
    check(LookBack.part("adhkar-am") == 0) { "back: morning adhkar" }; n++
    check(LookBack.part("dua-asr") == 2) { "back: evening adhkar go with Asr" }; n++
    check(LookBack.part("adhkar-pm") == 4) { "back: bedtime adhkar" }; n++
    check(LookBack.part("own123") == null) { "back: a thing for any time has no part" }; n++
    check(LookBack.part("own123", Seg.MAGHRIB) == 3) { "back: an own habit after Maghrib" }; n++
    check(LookBack.part("own123", Seg.NIGHT) == 4) { "back: the night goes with Isha" }; n++
}
