import com.samisalah.zawiya.core.*
import java.io.IOException
import java.time.LocalDate
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A pretend phone with a motion sensor that reads five times a second. [lean] is how far it stands up, 0 is flat on its back. */
private class Bench(var r: Rest, seed: Long = 7) {
    private val hand = Hand(); private val rnd = Random(seed); var now = r.from; var lean = 70.0
    private fun step(noise: Double, shake: Double) {
        fun j() = (rnd.nextGaussian() * noise + shake * sin(rnd.nextDouble() * 2 * PI)).toFloat()
        now += 200; val a = lean * PI / 180
        val was = r.phase; r = r.feel(now, hand.moving(now, j(), (9.81 * sin(a)).toFloat() + j(), (9.81 * cos(a)).toFloat() + j(), was == Rest.Phase.RESTING)).tick(now)
        if (was == Rest.Phase.PLACED && r.phase == Rest.Phase.RESTING) hand.rests()
    }
    private fun run(secs: Double, noise: Double, shake: Double = 0.0) = apply { repeat((secs * 5).toInt()) { step(noise, shake) } }
    /** Lying still, with [shake] coming through the table. */
    fun sits(secs: Double, shake: Double = 0.0) = run(secs, .03, shake)
    fun leans(to: Double, secs: Double = .6) = apply { val by = (to - lean) / (secs * 5); repeat((secs * 5).toInt()) { lean += by; step(.5, .8) }; lean = to }
    /** In a hand, which is never quite still. */
    fun held(secs: Double) = apply { repeat((secs * 5).toInt()) { lean = (lean + rnd.nextGaussian() * 4).coerceIn(15.0, 52.0); step(.3, .2) } }
    fun lift() = leans(35.0).held(3.0)
    fun back() = leans(70.0).sits(7.0)
    val phase get() = r.phase
}

private class Fake(override var open: Boolean = true, override val room: Int = 137, override val blank: Boolean = false, var on: String? = null, val slips: Boolean = false, val garbles: Boolean = false, val shuts: Boolean = true) : Sticker.Chip {
    var wrote = 0
    override fun read(): String? { if (slips) throw IOException("gone"); return on }
    override fun write(id: String) { wrote++; on = if (garbles) "zawiya://stand/half" else Sticker.link(id) }
    override fun lock(): Boolean { if (shuts) open = false; return shuts }
}

fun standRules() {
    val P = Rest.Phase.PLACED; val RESTING = Rest.Phase.RESTING; val LIFTED = Rest.Phase.LIFTED; val DONE = Rest.Phase.DONE
    val at = t("2026-12-29T15:20"); val S = 1000L
    fun rest(p: Prayer? = Prayer.ASR, road: Boolean = false, from: Long = at) = if (p == null) Rest(from = from, until = from + Rest.NIGHT) else Rest(prayer = "2026-12-29/${p.id}", needs = Rests.needs(p, road), from = from, until = from + Rest.LIMIT)

    // ---- how long a prayer takes ----
    eq(Prayer.entries.map { Rests.needs(it, false) / MIN }, listOf(2L, 4L, 4L, 3L, 4L), "about a minute a rakah"); eq(Prayer.entries.map { Rests.needs(it, true) / MIN }, listOf(2L, 2L, 2L, 3L, 2L), "the fours are halved on a journey")

    // ---- set down, and picked up ----
    Bench(rest()).let { b ->
        eq(b.phase, P, "just set down"); b.sits(2.0); eq(b.phase, P, "two seconds isn't enough"); b.sits(3.0); eq(b.phase, RESTING, "still for three, so it rests"); eq(b.r.from, at, "counted from when it was set down")
        b.sits(260.0); val up = b.now; b.lift(); eq(b.phase, LIFTED, "picked up"); eq(b.r.asks, true, "after four minutes of Asr it asks"); eq(b.r.lifted - up in 0..1_500, true, "from the moment it moved, ${b.r.lifted - up}")
        b.held(20.0); eq(b.r.asks, true, "and it keeps asking"); eq(b.r.done().over, true, "until there's an answer")
    }
    for (seed in 1L..20L) eq(Bench(rest(), seed).sits(300.0).lift().r.asks, true, "a real lift is always noticed, $seed")
    for (seed in 1L..20L) eq(Bench(rest(), seed).sits(6.0).phase, RESTING, "it always settles, $seed")
    eq(Bench(rest()).apply { lean = 0.0 }.sits(300.0).lift().r.asks, true, "flat on a table works like the stand")

    // ---- what isn't a lift ----
    for (seed in 1L..20L) {
        Bench(rest(), seed).sits(250.0).run { sits(.6, 4.0); eq(phase, RESTING, "a bump, $seed"); sits(5.0); leans(76.0, .4).leans(70.0, .4); eq(phase, RESTING, "a nudge that rocks it, $seed"); sits(5.0); leans(74.0, 1.0).sits(20.0); eq(phase, RESTING, "a cat leaning on it, $seed") }
        Bench(rest(), seed).sits(250.0).sits(30.0, 1.2).let { b -> eq(b.phase, RESTING, "another phone buzzing on the table, $seed") }
        eq(Bench(rest(), seed).sits(250.0).sits(120.0, .4).phase, RESTING, "a washing machine, $seed")
        eq(Bench(rest(), seed).sits(6.0).apply { repeat(10) { sits(20.0).sits(.4, 2.5) } }.phase, RESTING, "going down to the floor beside it, $seed")
    }
    // the rule itself: under a second is a bump, a second is a lift
    fun moves(ms: Long): Rest { var r = rest().copy(phase = RESTING, seen = at + 300 * S - 200); var x = 0L; while (x <= ms) { r = r.feel(at + 300 * S + x, true); x += 200 }; return r.feel(at + 300 * S + x, false) }
    eq(moves(800).phase, RESTING, "0.8 seconds"); eq(moves(1000).phase, LIFTED, "a whole second")
    // knocked over by a pet, and it stays down
    Bench(rest()).sits(100.0).leans(2.0, .4).sits(30.0).let { b -> eq(b.r.early, true, "knocked over too early to ask"); b.sits(40.0); eq(b.phase, DONE, "a minute later it's over, and the closed phone is as it was") }
    Bench(rest()).sits(250.0).leans(2.0, .4).sits(300.0).let { b -> eq(b.r.asks, true, "knocked over later, the question waits for him") }

    // ---- too soon ----
    Bench(rest(Prayer.FAJR)).sits(109.0).let { b ->
        b.lift(); eq(b.r.early, true, "picked up at 1:50"); eq(b.r.asks, false, "it doesn't ask"); b.held(30.0); eq(b.phase, LIFTED, "it waits")
        b.back(); eq(b.phase, RESTING, "put back within a minute, it carries on"); eq(b.r.from, at, "from where it was"); eq(b.r.lifted, 0L, "as if nothing happened"); b.sits(10.0); b.lift(); eq(b.r.asks, true, "and the next time it asks")
    }
    Bench(rest(Prayer.FAJR)).sits(109.0).lift().held(62.0).let { b -> eq(b.phase, DONE, "not put back within a minute"); b.back(); eq(b.phase, DONE, "and that one is over") }
    Bench(rest(Prayer.FAJR)).sits(119.0).lift().held(20.0).let { b -> eq(b.r.asks, false, "holding it past two minutes doesn't count as praying") }
    eq(Bench(rest(Prayer.FAJR)).sits(121.0).lift().r.asks, true, "two minutes for two rakat"); eq(Bench(rest(Prayer.MAGHRIB)).sits(170.0).lift().r.asks, false, "three for Maghrib"); eq(Bench(rest(Prayer.ISHA)).sits(230.0).lift().r.asks, false, "four for Isha")
    eq(Bench(rest(Prayer.ISHA, true)).sits(121.0).lift().r.asks, true, "two on a journey"); eq(Bench(rest(Prayer.MAGHRIB, true)).sits(121.0).lift().r.asks, false, "Maghrib stays three")

    // ---- a question nobody answers ----
    Bench(rest()).sits(300.0).lift().let { b -> b.back(); eq(b.r.asks, true, "put back without an answer"); b.sits(50.0); eq(b.r.asks, true, "it waits a minute"); b.sits(15.0); eq(b.phase, RESTING, "then goes dark"); b.lift(); eq(b.r.asks, true, "and asks the next time") }
    Bench(rest()).sits(300.0).lift().back().let { b -> repeat(20) { b.sits(5.0); b.r = b.r.touch(b.now) }; eq(b.r.asks, true, "never while a finger is on it") }

    // ---- it always ends ----
    eq(rest().copy(phase = RESTING).tick(at + 40 * MIN - 1).phase, RESTING, "just under 40 minutes"); eq(rest().copy(phase = RESTING).tick(at + 40 * MIN).phase, DONE, "40 minutes, whatever happens"); eq(rest().copy(phase = LIFTED, lifted = at + 39 * MIN).tick(at + 40 * MIN).phase, DONE, "the question too")
    rest().copy(phase = LIFTED, lifted = at + 39 * MIN).touch(at + 40 * MIN - 2 * S).let { eq(it.tick(at + 40 * MIN).asks, true, "not in the middle of an answer"); eq(it.tick(at + 40 * MIN + 9 * S).over, true, "but soon after") }
    eq(rest().copy(phase = RESTING).tick(at - 10 * MIN).phase, DONE, "a clock set back doesn't trap it"); eq(rest().copy(phase = RESTING).tick(at + 900 * HOUR).phase, DONE, "nor one set ahead, or a phone that was off")
    eq(Bench(rest()).held(70.0).phase, DONE, "never set down, like a sticker brushed with the phone in hand")

    // ---- set down twice ----
    val going = rest().copy(phase = RESTING); eq(going.again(at + 30 * S), going, "read again while it rests changes nothing")
    going.copy(phase = LIFTED, lifted = at + 60 * S).again(at + 90 * S).let { eq(it.phase, P, "back on the sticker after a lift that was too soon"); eq(it.from, at, "still counted from the first time"); eq(it.tick(at + 100 * S).phase, P, "with a fresh minute to lie still") }
    going.copy(phase = LIFTED, lifted = at + 300 * S).let { eq(it.again(at + 301 * S).asks, true, "the sticker doesn't take the question away") }; eq(going.copy(phase = LIFTED, lifted = at + 60 * S).again(at + 200 * S).over, true, "too late to carry on")
    eq(going.done().feel(at + 1, true).tap(at + 2).handled(at + 3).again(at + 4).tick(at + 5).over, true, "over is over")

    // ---- without lifting it ----
    eq(going.tap(at + 250 * S).asks, true, "a tap does the same"); eq(going.tap(at + 60 * S).early, true, "and can be too soon as well"); eq(going.handled(at + 250 * S).asks, true, "so does unlocking it")
    eq(rest().tap(at + 2 * S).phase, P, "a finger that brushed it on the way down"); eq(rest().tap(at + 6 * S).early, true, "a tap after that is meant"); eq(rest().handled(at + S).phase, P, "unlocking just before setting it down isn't picking it up")
    Bench(rest()).sits(60.0).let { b -> b.r = b.r.tap(b.now); b.sits(8.0); eq(b.r.early, true, "time to read it"); b.sits(4.0); eq(b.phase, RESTING, "then dark again, since it never moved") }
    rest().slept(at + S).let { eq(it.phase, RESTING, "he set it down and turned the screen off"); eq(it.handled(at + 250 * S).asks, true, "and it asks when he unlocks it"); eq(it.slept(at + 9 * S), it, "once is enough") }; eq(going.copy(phase = LIFTED, lifted = at + 250 * S).slept(at + 260 * S).asks, true, "a question outlasts the screen going off")
    // a phone with no motion sensor
    rest().let { r -> eq(r.tick(at + 2 * S, false).phase, P, "no sensor, settling"); val x = r.tick(at + 3 * S, false); eq(x.phase, RESTING, "it rests by the clock"); val y = x.tap(at + 260 * S); eq(y.asks, true, "a tap asks"); eq(y.tick(at + 300 * S, false).asks, true, "it waits"); eq(y.tick(at + 321 * S, false).phase, RESTING, "and goes dark"); eq(x.tap(at + 30 * S).tick(at + 41 * S, false).phase, RESTING, "too soon, and dark again") }

    // ---- a call in the middle ----
    going.copy(seen = at + 100 * S - 200).feel(at + 100 * S, true).let { r -> eq(r.feel(at + 160 * S, true).phase, RESTING, "a shake before the call and one after aren't one long lift"); eq(r.feel(at + 160 * S, false).phase, RESTING, "ignored calls change nothing") }
    Bench(rest()).sits(100.0).let { b -> b.now += 90 * S; b.sits(60.0); eq(b.phase, RESTING, "it rang and he kept praying"); b.now += 60 * S; b.lift(); eq(b.r.asks, true, "he answered it, and it asks after") }

    // ---- only resting ----
    Bench(rest(null)).sits(600.0).let { b -> eq(b.phase, RESTING, "for dinner"); b.lift(); eq(b.phase, DONE, "picked up, with nothing to ask") }
    eq(rest(null).copy(phase = RESTING).tap(at + 9 * MIN).over, true, "a tap ends it"); eq(rest(null).copy(phase = RESTING).handled(at + 5 * HOUR).over, true, "and so does unlocking it in the morning"); eq(rest(null).copy(phase = RESTING).tick(at + 8 * HOUR).phase, RESTING, "a night's sleep is fine")

    // ---- which prayer it's for ----
    val tt = Timetable.parse(java.io.File("app/src/main/assets/masajid/icc-tempe.csv").let { if (it.exists()) it else java.io.File("src/main/assets/masajid/icc-tempe.csv") }.readText())
    fun slots(x: String, near: Boolean) = LocalDate.parse(x.take(10)).let { d -> (-1L..1L).flatMap { tt.day(d.plusDays(it), Z, LAT, LNG, near) } }
    fun gate(x: String, recs: Map<String, Rec> = emptyMap(), near: Boolean = true) = GateKeeper.evaluate(t(x), slots(x, near), recs, Rules(), t("${x.take(10)}T06:30")).gate
    fun meant(x: String, recs: Map<String, Rec> = emptyMap(), near: Boolean = true, excused: Boolean = false, g: Gate = gate(x, recs, near)) = Rests.meant(g, t(x), slots(x, near), recs, excused)
    val d = "2026-12-29"; val prayed = mapOf("$d/dhuhr" to Rec(doneAt = 1, how = "home"))
    meant("${d}T15:12", prayed).let { eq(it.slot?.key, "$d/asr", "Asr just came in"); eq(it.home, true, "and he's praying it here"); eq(it.late, false, "in its time") }
    meant("${d}T15:12").let { eq(it.slot?.key, "$d/dhuhr", "Dhuhr is still waiting when Asr comes in, so it's Dhuhr"); eq(it.late, true, "after its time"); eq(it.home, false, "where doesn't matter anymore") }
    Rests.start(t("${d}T15:08"), meant("${d}T15:08"), false, t("${d}T15:11")).let { eq(it.prayer, "$d/dhuhr", "Dhuhr, three minutes before Asr"); eq(it.late, false, "begun in time"); eq(it.until, t("${d}T15:48"), "Asr coming in doesn't cut it short"); eq(it.copy(phase = RESTING).again(t("${d}T15:12")).prayer, "$d/dhuhr", "and reading the sticker after Asr came in doesn't switch it") }
    val masjid = prayed + ("$d/asr" to Rec(Plan.MASJID, t("${d}T16:00")))
    meant("${d}T15:25", masjid).let { eq(it.slot?.key to it.home, "$d/asr" to true, "on the way to the masjid, he set it down at home after all") }; meant("${d}T15:15", masjid).let { eq(it.slot?.key to it.home, "$d/asr" to false, "before it's time to leave, the plan stays") }
    val three = prayed + ("$d/asr" to Rec(doneAt = 1, how = "home"))
    eq(gate("${d}T16:57", three) is Gate.Ask, true, "Maghrib is asked about early"); eq(meant("${d}T16:57", three).slot, null, "but nobody prays it before its adhan"); eq(Rests.start(t("${d}T16:57"), meant("${d}T16:57", three), false, t("${d}T17:29")).until, t("${d}T17:29"), "so it rests until then")
    eq(meant("${d}T14:00", prayed).slot, null, "between prayers"); eq(meant("${d}T15:12", prayed, near = false).slot?.key, "$d/asr", "no masjid, same prayer"); eq(meant("${d}T15:12", prayed, excused = true).slot, null, "days without prayer have no question"); eq(meant("${d}T15:12", excused = true).late, false, "not about an old one either")
    // a phone that only reminds, or that opened by itself, is never closed, and the question still comes
    val free = Gate.Open(null)
    meant("${d}T15:12", g = free).let { eq(it.slot?.key, "$d/asr", "nothing is closed, and it's Asr"); eq(it.home to it.late, false to false, "without touching a plan") }; eq(meant("${d}T16:00").slot?.key to meant("${d}T16:00", g = free).slot?.key, "$d/dhuhr" to "$d/asr", "it doesn't dig up old ones there, since nobody was asked about them")
    eq(meant("${d}T15:12", three, g = free).slot, null, "already prayed"); eq(meant("${d}T10:00", g = free).slot, null, "after sunrise no prayer is open"); eq(meant("2026-12-30T02:00", g = free).slot?.key, "$d/isha", "Isha after midnight"); eq(meant("${d}T15:12", g = free, excused = true).slot, null, "nor on days without prayer")
    eq(meant("${d}T15:50", prayed + ("$d/asr" to Rec(Plan.MASJID, t("${d}T16:00"), arrivedAt = t("${d}T15:40")))).slot, null, "at the masjid it only rests"); eq(meant("${d}T13:00", mapOf("$d/dhuhr" to Rec(Plan.LATER)), near = false).slot, null, "Dhuhr waiting to be joined with Asr")
    eq(Rests.meant(free, t("${d}T15:12"), emptyList(), emptyMap()).slot, null, "before Zawiya knows where it is")
    meant("2027-01-01T12:35").let { eq(it.slot?.jumuah, true, "Friday"); eq(it.home, false, "the khutbah he might still go to stays"); eq(Rests.start(at, it, false, null).needs, 4 * MIN, "at home it's Dhuhr, four rakat") }
    eq(Rests.start(at, Rests.Meant(null), false, null).until, at + Rest.NIGHT, "no times known, and it still ends"); eq(Rests.start(at, Rests.Meant(null), false, at - 5).until, at + Rest.NIGHT, "a prayer that's gone doesn't end it")

    // ---- anything at all, in any order ----
    for (seed in 1L..400L) { val x = Random(seed); var r = if (x.nextInt(4) == 0) rest(null) else rest(Prayer.entries[x.nextInt(5)], x.nextBoolean()); var now = at; var last = r
        repeat(300) { now += listOf(200L, 200L, 200L, 3 * S, 20 * S)[x.nextInt(5)]
            r = when (x.nextInt(8)) { 0 -> r.tap(now); 1 -> r.handled(now); 2 -> r.again(now); 3 -> r.tick(now, x.nextBoolean()); 4 -> r.touch(now); else -> r.feel(now, x.nextInt(3) == 0) }
            check(!last.over || r.over) { "came back to life, $seed" }; check(!r.asks || r.prayer != null && r.lifted - r.from >= r.needs) { "asked too soon, $seed" }; check(r.prayer == last.prayer && r.from == last.from && r.until == last.until) { "changed what it's for, $seed" }; last = r }
        check(r.tick(r.until + HOUR).over) { "never ended, $seed" }; n++ }

    // ---- the lettering ----
    var a = Drift.at(0); eq(a, 0f to 0f, "starts in the middle"); for (i in 1..900) { val b = Drift.at(i * 4_000L); check(Math.abs(b.first) <= Drift.ACROSS && Math.abs(b.second) <= Drift.DOWN) { "off the screen" }; check(Math.abs(a.first - b.first) < 1.5 && Math.abs(a.second - b.second) < 1.5) { "moves too fast to miss" }; a = b }; n++

    // ---- the sticker ----
    val id = Sticker.make(Random(1)); eq(id.length, 16, "long"); eq(Sticker.id(Sticker.link(id)), id, "there and back"); eq((1..500).map { Sticker.make() }.toSet().size, 500, "never the same twice"); eq((1..500).all { Sticker.id(Sticker.link(Sticker.make())) != null }, true, "always readable")
    for (x in listOf(null, "", "zawiya://stand/", "zawiya://stand/short", "zawiya://pray/$id", "https://stand/$id", "zawiya://stand/$id/yes", "zawiya://stand/$id?prayed=asr", "zawiya://stand/$id\n", "zawiya://stand/${id.uppercase()}", " zawiya://stand/$id", "zawiya://stand/" + "a".repeat(41), "zawiya://standing/$id")) eq(Sticker.id(x), null, "not a stand: $x")
    eq(Sticker.bytes(id), 74, "what it takes"); eq(Sticker.bytes(id) <= 137, true, "it fits on an NTAG213")
    val mine = setOf(id); val other = Sticker.make(Random(2))
    Fake().let { c -> eq(Sticker.write(c, id, emptySet()), Sticker.Heard(Sticker.Said.READY, id), "an empty one"); eq(c.on, Sticker.link(id), "is written"); eq(Sticker.write(c, id, mine).said, Sticker.Said.WAS_READY, "once is enough"); eq(c.wrote, 1, "and isn't written twice") }
    Fake(on = Sticker.link(other)).let { c -> eq(Sticker.write(c, id, mine), Sticker.Heard(Sticker.Said.JOINED, other), "someone else's at home is learned"); eq(c.wrote, 0, "and never written over, so theirs keeps working"); eq(Sticker.write(c, id, mine, true).said, Sticker.Said.JOINED, "even when asked to") }
    eq(Sticker.write(Fake(open = false, on = Sticker.link(other)), id, mine).said, Sticker.Said.JOINED, "one that came locked and written works"); eq(Sticker.write(Fake(open = false), id, mine).said, Sticker.Said.SHUT, "locked and empty"); eq(Sticker.write(Fake(room = 46), id, mine).said, Sticker.Said.SMALL, "too small")
    Fake(on = "https://example.com/menu").let { c -> eq(Sticker.write(c, id, mine).said, Sticker.Said.OTHER, "something else is on it"); eq(c.wrote, 0, "so it asks first"); eq(Sticker.write(c, id, mine, true).said, Sticker.Said.READY, "then writes") }; eq(Sticker.write(Fake(on = ""), id, mine).said, Sticker.Said.OTHER, "even when it can't tell what it is")
    eq(Sticker.write(Fake(garbles = true), id, mine).said, Sticker.Said.UNSURE, "read back wrong"); eq(Sticker.write(Fake(slips = true), id, mine).said, Sticker.Said.SLIPPED, "moved away"); eq(Sticker.write(null, id, mine).said, Sticker.Said.STRANGE, "not that kind"); eq(Sticker.write(Fake(blank = true), id, mine).said, Sticker.Said.AGAIN, "brand new, held twice")
    Fake(on = Sticker.link(id)).let { c -> eq(Sticker.lock(c, mine).said, Sticker.Said.LOCKED, "locked for good"); eq(c.open, false, "really"); eq(Sticker.lock(c, mine).said, Sticker.Said.LOCKED, "still is") }; Fake(on = Sticker.link(other)).let { c -> eq(Sticker.lock(c, mine).said, Sticker.Said.NOT_MINE, "only his own"); eq(c.open, true, "the other stays open") }
    eq(Sticker.lock(Fake(), mine).said, Sticker.Said.NOT_MINE, "nor an empty one"); eq(Sticker.lock(Fake(on = Sticker.link(id), shuts = false), mine).said, Sticker.Said.NO_LOCK, "a kind that can't be")
}
