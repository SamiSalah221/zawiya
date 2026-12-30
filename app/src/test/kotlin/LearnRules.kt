import com.samisalah.zawiya.core.*
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/** The short surahs, a line at a time: the words, the review days, and a sound or a reason for every verse. */
fun learnRules(dir: File) {
    eq(Surahs.all.map { it.n }, listOf(1, 112, 108, 103, 110, 113, 114, 106, 105, 107, 109), "the order they are taught in")
    eq(Surahs.all.map { it.verses.size }, listOf(7, 4, 3, 3, 3, 5, 6, 4, 5, 7, 6), "every verse is there")
    for (s in Surahs.all) for ((i, v) in s.verses.withIndex()) {
        eq(Triple(v.surah, v.ayah, v.ar.isNotBlank() && v.en.isNotBlank()), Triple(s.n, i + 1, true), "${v.id} has its Arabic and its meaning")
        for (l in listOf(Lang.EN, Lang.ES, Lang.TR)) eq(Spell.say(v.ar, l) != null, true, "${v.id} can be spelled in $l")
    }
    // not a letter or a mark may change. tools/learn.py compared these with Tanzil when the hash was taken
    val verses = Surahs.all.flatMap { it.verses }.joinToString("\n") { "${it.id}|${it.ar}" }
    eq(java.security.MessageDigest.getInstance("SHA-256").digest(verses.toByteArray()).joinToString("") { "%02x".format(it) }, "253ce315923b38e13c4b886f8e5c4b289b332058931ab6e2802566ad51fc2fe7", "the 53 verses are the ones checked")
    eq("al-Bukhari 756" in Surahs.get(1)!!.why && "Abu Dawud 1523" in Surahs.get(113)!!.why && "al-Bukhari 5017" in Surahs.get(113)!!.why, true, "what's said of a surah has its reference")
    val credit = File(dir, "../../../../licenses/Recitation.md").readText()
    eq("Uploaded to Wikimedia Commons by Atcovi" in credit && "wiki/User_talk:Atcovi" in credit && "person who recited" !in credit, true, "the credit says who uploaded and who recites, and no more")
    for (f in File(dir, "words").listFiles().orEmpty()) eq(f.readLines().filter { l -> l.any { it == '!' || it == '¡' || it == '！' } }, emptyList<String>(), "${f.name} has no exclamation marks")
    // the sound, or why there isn't one
    for (s in Surahs.all) {
        val why = Voices.why(s.n)
        for (v in s.verses) eq((Voices.line(s.n, v.ayah)?.let { File(dir, it).length() > 800 } == true) || why != null, true, "${v.id} has a sound or a reason")
        eq(Voices.whole(s.n).isNotEmpty() && Voices.whole(s.n).all { File(dir, it).length() > 800 }, true, "surah ${s.n} can be heard")
        eq(why == null, Voices.line(s.n, 1) != null, "surah ${s.n} says why only when lines are silent")
    }

    val P = SurahPath
    val d = LocalDate.parse("2026-12-29").toEpochDay()
    // the waits, one after another
    var m = P.learned(emptyMap(), "1:1", d)
    var day = d
    val waits = mutableListOf<Long>()
    repeat(8) { val k = m.getValue("1:1"); waits += k.due - day; day = k.due; eq(P.isDue(k, day - 1) to P.isDue(k, day), false to true, "due on its day"); m = P.answer(m, listOf("1:1"), true, day) }
    eq(waits, listOf(1L, 2L, 4L, 7L, 14L, 30L, 60L, 60L), "1, 2, 4, 7, 14, 30 and then every 60 days")
    val due = m.getValue("1:1").due
    eq(P.answer(m, listOf("1:1"), false, due).getValue("1:1").let { it.rung to it.due - due }, 5 to 30L, "not quite goes one wait back")
    eq(P.answer(P.learned(emptyMap(), "1:1", d), listOf("1:1"), false, d + 1).getValue("1:1").rung, 0, "and never past the first")
    // twice in a day, early, a clock set back, a clock years ahead
    val once = P.answer(P.learned(emptyMap(), "1:1", d), listOf("1:1"), true, d + 1)
    eq(P.answer(once, listOf("1:1"), true, d + 1), once, "a second tap the same day changes nothing")
    eq(P.answer(once, listOf("1:1"), false, d + 1), once, "nor does a second thought")
    eq(P.answer(once, listOf("1:1"), true, d), once, "nor flying back across the date line")
    eq(once.size to P.isDue(once.getValue("1:1"), d - 400), 1 to true, "a clock set far back loses nothing")
    val wrong = P.learned(emptyMap(), "1:1", d + 3000)
    eq(P.isDue(wrong.getValue("1:1"), d), true, "a line learned while the clock was years ahead isn't parked there")
    val fixed = P.answer(wrong, listOf("1:1"), true, d)
    eq(fixed.getValue("1:1").due to P.isDue(fixed.getValue("1:1"), d + 2), d + 2 to true, "and carries on from the real date")
    eq(P.learned(once, "1:1", d + 40), once, "learning it again changes nothing")
    eq(P.read(P.write(once)), once, "it is kept as it was")
    eq(P.read("x;1:1=9,5,5,5;1:2=a,1,1,1;").map { it.key to it.value.rung }, listOf("1:1" to 6), "a broken record is skipped")

    // a surah whose lines have all reached 4 days comes around as one piece
    val ikhlas = Surahs.get(112)!!
    m = P.knows(emptyMap(), ikhlas, d)
    eq(P.queue(m, d + 4).map { Triple(it.surah, it.ids.size, it.whole) }, listOf(Triple(112, 4, true)), "as one piece")
    eq(P.answer(m, ikhlas.verses.map { it.id }, false, d + 4).values.map { it.rung }.distinct(), listOf(1), "not quite takes each line one back")
    eq(P.queue(P.answer(m, ikhlas.verses.map { it.id }, false, d + 4), d + 6).size, 4, "and then they come one at a time")

    // what's next
    eq(P.next(emptyMap())?.id, "1:1", "al-Fatihah first")
    eq(P.next(emptyMap(), 114)?.id, "114:1", "or the one they chose")
    eq(P.next(P.knows(emptyMap(), Surahs.get(1)!!, d))?.id, "112:1", "then al-Ikhlas")
    eq(P.today(emptyMap(), d).fresh?.id, "1:1", "a new line on the first day")
    m = P.learned(emptyMap(), "1:1", d)
    eq(P.today(m, d).fresh, null, "one a day")
    eq(P.today(P.learned(m, "1:3", d - 1), d + 1).fresh?.id, "1:2", "and the next one tomorrow")
    val two = P.learned(emptyMap(), "112:2", d)
    eq(P.short(P.verse("112:2")!!) to P.short(P.verse("1:7")!!), true to false, "which lines are very short")
    eq(P.today(P.learned(two, "112:1", d - 3), d, 112).fresh?.ayah, 3, "two if they are very short")

    eq(P.today(Surahs.all.drop(1).fold(emptyMap<String, SurahPath.Known>()) { x, s -> P.knows(x, s, d) }, d).fresh?.id, "1:1", "ticking what they know isn't work, so there's still a new line")

    // a week away starts with something they know
    m = P.learned(P.knows(emptyMap(), ikhlas, d), "1:1", d)
    eq(P.queue(m, d + 6).map { it.surah }, listOf(1, 112), "oldest first")
    eq(P.queue(m, d + 30).map { it.surah }, listOf(112, 1), "after a week away, one they know")

    // everything due at once waits its turn, and there's no new line that day
    var all = emptyMap<String, SurahPath.Known>()
    for (v in Surahs.all.flatMap { it.verses }.take(30)) all = P.learned(all, v.id, d)
    val late = P.today(all, d + 100)
    eq(late.reviews.sumOf { it.seconds } <= P.REVIEWS, true, "six minutes at most")
    eq(late.waiting > 0 && late.fresh == null, true, "the rest wait, and no new line")

    // a year of made up answers, with missed days and a wandering clock
    for (seed in 1..40) {
        val r = Random(seed)
        var have = emptyMap<String, SurahPath.Known>()
        var t = d
        repeat(400) {
            t += if (r.nextInt(30) == 0) r.nextInt(3, 40).toLong() else if (r.nextInt(8) == 0) 2L else 1L
            val wild = when (r.nextInt(60)) { 0 -> 900L; 1 -> -1L; 2 -> -20L; else -> 0L }
            val now = t + wild
            var turns = 0
            while (turns++ < 60) {
                val plan = P.today(have, now)
                val x = plan.reviews.firstOrNull()
                val before = have
                if (x != null) {
                    have = P.answer(have, x.ids, r.nextInt(4) != 0, now)
                    for (id in x.ids) { val a = before.getValue(id); val b = have.getValue(id); check(Math.abs(a.rung - b.rung) <= 1 && b.due - now in 1L..60L) { "seed $seed: $id went from $a to $b" } }
                    check(P.today(have, now).reviews.none { it.ids == x.ids }) { "seed $seed: ${x.ids} is asked twice in a day" }
                } else {
                    val v = plan.fresh ?: break
                    have = P.learned(have, v.id, now)
                }
                check(have.keys.containsAll(before.keys)) { "seed $seed: a line was lost" }
                check(P.queue(have, now).drop(1).map { it.since }.zipWithNext().all { (a, b) -> a <= b }) { "seed $seed: not oldest first" }
            }
            check(turns < 60) { "seed $seed: the day never ends" }
        }
        eq(have.size, Surahs.all.sumOf { it.verses.size }, "seed $seed learns them all in a year")
        eq(have.values.all { P.isDue(it, t + 1000) && P.due(it, t) - t <= 1000 }, true, "seed $seed: everything still comes around")
        // the clock that was ahead for a day is the worst that happened, and no line waits longer than one wait after it
        eq(have.values.all { it.last <= t + 1 || P.isDue(it, t) }, true, "seed $seed: nothing is stuck in the future")
    }
}
