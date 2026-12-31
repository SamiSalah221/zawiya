import com.samisalah.zawiya.core.*

/** The first screen: where old names lead, the path across the sky, what fits, the doors and the colors. */
fun homeRules() {
    eq(Home.lead("today", null), Home.Way(null, emptyList()), "today is the first screen")
    eq(Home.lead("zawiya", null), Home.Way(Door.PRAY, emptyList()), "the corner is Pray")
    eq(Home.lead("phone", null), Home.Way(Door.PHONE, emptyList()), "the phone")
    eq(Home.lead("report", null), Home.Way(Door.PHONE, emptyList()), "the report")
    for (old in listOf("apps", "settings")) eq(Home.lead(old, null), Home.Way(Door.PHONE, listOf("apps")), "$old is the settings behind My phone")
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

    // what fits. The words on the sky are about 116 dp tall on a small phone, and the names 40
    Home.fit(412f, 700f, 130f, 44f, false).let { eq(it.full, true, "a big phone has the whole picture"); n++; check(it.top + it.wall + 44f <= 700f) { "and it fits: $it" }; check(it.words > 74f * 412 / 390) { "words under the top of the path: $it" } }
    Home.fit(360f, 476f, 112f, 40f, false).let { n++; check(it.full && it.top + it.wall + 40f <= 476.5f) { "a small phone, squeezed a little: $it" }; check(it.words >= 4f) { "$it" } }
    Home.fit(360f, 380f, 116f, 40f, false).let { n++; check(!it.full) { "too little room: the path and the dome go: $it" } }
    Home.fit(412f, 700f, 200f, 70f, true).let { eq(it.full, false, "the largest text never has them"); n++; check(it.top >= 200f + 20f && it.wall >= 150f) { "the words stay whole: $it" } }

    for (y in listOf(Colors.YARD_DAY, Colors.YARD_NIGHT)) {
        for ((what, on) in listOf("top" to y.skyTop, "low" to y.skyLow)) { n++; check(Colors.contrast(y.words, on) >= 4.5 && Colors.contrast(y.soft, on) >= 4.5) { "words on the sky, $what" } }
        n++; check(Colors.contrast(Colors.ON_FLOOR, y.floor) >= 4.5) { "names on the floor" }
    }
    for ((w, on) in listOf(Colors.CARD_WORDS to Colors.CARD, Colors.CARD_SOFT to Colors.CARD, Colors.CARD_ROSE to Colors.CARD, Colors.CARD_WORDS to Colors.FIND_BOX)) { n++; check(Colors.contrast(w, on) >= 4.5) { "on the card: ${Colors.contrast(w, on)}" } }
    // everything the box at the bottom can find has somewhere to go
    for (h in Find.all) check(h.room == "today" || h.room == "phone" || Doors.of(h.room) != null) { "${h.id} leads nowhere: ${h.room}" }
}
