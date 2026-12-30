import com.samisalah.zawiya.core.*

/** The prayer guide: every screen of every prayer in order, and how help comes and goes. */
fun guideRules() {
    fun names(m: List<Move>) = m.joinToString(" ") { it.step.removePrefix("p-") }
    fun of(n: Int) = Guide.prayer(listOf(Prayer.FAJR, Prayer.MAGHRIB, Prayer.DHUHR)[n - 2])

    val opening = "intend open hands start refuge fatihah amin surah ruku rise sujud between sujud-2"
    val second = "second refuge fatihah amin surah ruku rise sujud between sujud-2"
    val later = "second refuge fatihah amin ruku rise sujud between sujud-2"
    val end = "tashahhud salawat dua salam"
    eq(names(of(2)), "$opening $second $end", "two rakat, one sitting")
    eq(names(of(3)), "$opening $second tashahhud $later $end", "three rakat, sitting after two and at the end")
    eq(names(of(4)), "$opening $second tashahhud $later $later $end", "four rakat, sitting after two and at the end")

    for (p in Prayer.entries) {
        val all = Guide.prayer(p); val n = Guide.rakat(p, false)
        eq(n, mapOf(Prayer.FAJR to 2, Prayer.MAGHRIB to 3).getOrDefault(p, 4), "rakat of $p")
        eq(all.map { it.rakah }, all.map { it.rakah }.sorted(), "$p never goes back a rakah"); eq(all.map { it.of }.toSet(), setOf(n), "$p says how many there are")
        eq((1..n).map { r -> all.count { it.rakah == r && it.step == "p-fatihah" } }, List(n) { 1 }, "al-Fatihah in every rakah of $p")
        eq((1..n).map { r -> all.count { it.rakah == r && it.step == "p-surah" } }, List(n) { if (it < 2) 1 else 0 }, "a surah in the first two of $p")
        eq((1..n).map { r -> all.count { it.rakah == r && (it.step == "p-sujud" || it.step == "p-sujud-2") } }, List(n) { 2 }, "two prostrations in every rakah of $p")
        eq(all.filter { it.step == "p-tashahhud" }.map { it.rakah }, if (n == 2) listOf(2) else listOf(2, n), "where $p sits")
        val travel = Guide.prayer(p, travelling = true)
        eq(travel.first().of, if (p == Prayer.MAGHRIB) 3 else 2, "$p on a journey")
        eq(names(travel), names(of(travel.first().of)), "$p on a journey is the short order")
        val loud = p == Prayer.FAJR || p == Prayer.MAGHRIB || p == Prayer.ISHA
        eq(all.filter { it.step == "p-fatihah" }.map { it.loud }, List(n) { loud && it < 2 }, "what's said out loud in $p")
        eq(all.all { (it.loud == null) == (it.step != "p-fatihah" && it.step != "p-surah" && !(it.step == "p-refuge" && it.rakah > 1)) }, true, "only reciting is loud or quiet")
        eq(all.filter { it.step == "p-refuge" && it.rakah > 1 }.map { Triple(it.loud, it.title, it.said.map { s -> s.id }) }, List(n - 1) { Triple(false, "Say bismillah", listOf(GuideText.bismillah.id)) }, "bismillah on its own, quietly, in the later rakat of $p")
        eq(all.filter { it.step == "p-fatihah" }.none { m -> m.said.any { it.id == GuideText.bismillah.id } }, true, "so it isn't under Out loud")

        val short = Guide.prayer(p, notYet = true)
        eq(short.count { it.step == "p-not-yet" }, n, "the short words in every rakah of $p")
        eq(short.none { it.step == "p-fatihah" || it.step == "p-surah" || it.step == "p-amin" }, true, "and nothing that needs al-Fatihah")
    }
    val four = of(4)
    eq(four.first { it.rakah == 1 && it.step == "p-fatihah" }.said.size, 1, "the first rakah has said bismillah just before")
    eq(four.none { it.rakah > 1 && it.step == "p-start" }, true, "the opening praise is once")

    // the words of each step, not only its name. Every screen says what the content says, but for the ones written out here
    val hands = "Rest your hands on your thighs or knees and raise your right index finger."
    eq(hands in GuideText.steps.getValue("p-tashahhud").text, true, "the sentence is the content's")
    val own = mapOf(
        "3 p-second" to ("Stand up" to "Say Allahu akbar and stand. This rakah has al-Fatihah alone."),
        "4 p-second" to ("Stand up" to "Say Allahu akbar and stand. This rakah has al-Fatihah alone."),
        "middle" to ("Sit and say the tashahhud" to "After the second rakah, say Allahu akbar and sit. $hands Say the tashahhud only, then stand."),
        "last" to ("The last sitting" to "Say Allahu akbar and sit. $hands Say the tashahhud again."),
    )
    for (p in Prayer.entries) {
        val all = Guide.prayer(p)
        for (m in all) {
            val key = when {
                m.step == "p-tashahhud" && m.of > 2 -> if (m.rakah == 2) "middle" else "last"
                m.step == "p-second" && m.rakah > 2 -> "${m.rakah} p-second"
                else -> null
            }
            val step = GuideText.steps.getValue(m.step)
            val want = own[key] ?: if (m.step == "p-refuge" && m.rakah > 1) "Say bismillah" to "" else step.title to step.text
            eq(m.title to m.text, want, "${m.step} in rakah ${m.rakah} of $p")
        }
        eq(all.filter { it.step == "p-tashahhud" }.all { hands in it.text }, true, "both sittings of $p say where the hands go")
        eq(Guide.prayer(p, notYet = true).filter { it.step == "p-second" && it.rakah > 2 }.all { "al-Fatihah" !in it.text }, true, "without al-Fatihah it isn't promised")
    }
    eq(GuideText.steps.getValue("p-loud").text, "On your own, reading the loud ones quietly is fine.", "under Out loud")

    // the cards
    eq(Guide.cards("man").map { it.step }, listOf("full-bath", "breaks-sure", "clothes-men"), "his cards")
    eq(Guide.cards("woman").map { it.step }, listOf("full-bath", "breaks-sure", "clothes-women"), "her cards")
    eq(Guide.cards("").map { it.step }, Guide.CARDS, "both until it's said")
    for (m in Guide.cards("")) { val s = GuideText.steps.getValue(m.step); eq(m.text == s.text && s.text.isNotEmpty() && s.cited.isNotEmpty(), true, "${m.step} has its words and its source") }
    val carded = Run("closed", Guide.cards("") + Guide.wudu() + of(2), Prayer.FAJR)
    eq(carded.hides { Fade.ALONE }, false, "a card that shows, shows in full")
    carded.drop("clothes-men"); eq(carded.moves.take(4).map { it.step }, listOf("full-bath", "breaks-sure", "clothes-women", "intention"), "the other card goes")
    eq(carded.skipCards() && carded.move.step == "intention" && carded.seen.isEmpty(), true, "one tap past them, and nothing counted")
    Run("first", Guide.first() + Guide.cards("man")).let { r -> r.at = 5; eq(r.skipCards() to r.at, false to r.moves.lastIndex, "with nothing after, they finish it") }

    eq(Guide.wudu().map { it.step }, Guide.WUDU, "wudu in order"); eq(Guide.WUDU.size, Guide.NAMES.size, "a name for each")
    eq(Guide.wudu(2).map { it.step }, listOf("wudu"), "faded it's one screen")
    eq(Guide.first().map { it.step }, listOf("welcome", "one-thing", "private", "guide", "start-now"), "the five cards")

    // every step it walks through has a source to show, or says there is none, and every word can be spelled
    val every = Guide.first() + Guide.cards("") + Guide.wudu() + Prayer.entries.flatMap { Guide.prayer(it) + Guide.prayer(it, notYet = true) }
    for (m in every) eq(GuideText.steps[m.step] != null, true, "${m.step} has its words")
    for (s in every.flatMap { it.said }.distinctBy { it.id }) {
        eq(s.chunks.isNotEmpty(), true, "${s.id} says something")
        for (c in s.chunks) {
            eq(c.ar.any { it in '\u0621'..'\u064a' } && c.en.isNotEmpty(), true, "${s.id} has words and a meaning")
            for (l in listOf(Lang.EN, Lang.ES, Lang.TR)) eq(Spell.say(c.ar, l) != null, true, "${c.en} can be spelled for ${l.id}")
        }
    }
    eq(every.flatMap { it.said }.filter { it.chunks.first().ar == GuideText.steps.getValue("p-open").said[0].chunks[0].ar }.map { it.id }.toSet().size, 1, "the same words are one part")

    // a go through it
    val run = Run("pray fajr", of(2), Prayer.FAJR)
    eq(run.back(), false, "back on the first screen leaves")
    var n = 1; while (run.next()) n++
    eq(n, run.moves.size, "next reaches every screen once"); eq("p-salam" in run.seen && "p-ruku" in run.seen, true, "and writes down what came up")
    run.end = End.PRAYED; eq(run.back() && run.end == null && run.at == run.moves.lastIndex, true, "back from the question is the last step")
    run.why = true; eq(run.back() && !run.why && run.at == run.moves.lastIndex, true, "back from why is the same step")

    val both = Run("closed", Guide.wudu() + of(2), Prayer.FAJR)
    both.skipWudu(); eq(both.move.step, "p-intend", "I already have wudu")
    both.moves.indexOfFirst { it.step == "p-fatihah" && it.rakah == 2 }.let { both.at = it }
    both.swap(Guide.prayer(Prayer.FAJR, notYet = true)); eq(both.move.step to both.move.rakah, "p-not-yet" to 2, "the short words, in the same rakah")
    eq(both.moves.first().wudu, true, "wudu stays"); both.swap(Guide.prayer(Prayer.FAJR)); eq(both.move.step to both.move.rakah, "p-fatihah" to 2, "and back again")

    // help
    val start = Fade.Memory()
    var m = start
    fun go(day: Long, part: String = "p-ruku", helped: Boolean = false) { m = Fade.ran(m, setOf(part), if (helped) setOf(part) else emptySet(), day) }
    eq(m.help("p-ruku"), Fade.FULL, "everything at first")
    go(1); go(1); go(2); go(2)
    eq(Fade.ask(m, listOf("p-ruku"), 2), null, "two days isn't enough")
    go(3)
    eq(Fade.ask(m, listOf("p-ruku"), 3), "p-ruku", "three days and five times")
    go(10, "p-rise"); go(11, "p-rise"); go(12, "p-rise")
    eq(Fade.ask(m, listOf("p-rise"), 12), null, "three days but only three times")
    eq(m.help("p-ruku"), Fade.FULL, "nothing fades without a yes")
    eq(Fade.ask(m, listOf("p-sujud", "p-ruku"), 12), "p-ruku", "one part, the first that's ready")
    val no = Fade.answer(m, "p-ruku", false, 12)
    eq(no.help("p-ruku"), Fade.FULL, "not yet changes nothing"); eq(Fade.ask(no, listOf("p-ruku"), 12), null, "once a day"); eq(Fade.ask(no, listOf("p-ruku"), 13), null, "and it counts again from the start")
    m = Fade.answer(m, "p-ruku", true, 12)
    eq(m.help("p-ruku"), Fade.LESS, "yes shows less")
    for (d in 13L..17L) go(d)
    eq(Fade.ask(m, listOf("p-ruku"), 17), "p-ruku", "ready again")
    eq(Fade.ask(m.copy(asked = 17), listOf("p-ruku"), 17), null, "not twice in a day")

    go(20, helped = true); eq(m.help("p-ruku"), Fade.LESS, "one day of help changes nothing"); eq(Fade.ask(m, listOf("p-ruku"), 20), null, "but it isn't ready")
    go(20, helped = true); eq(m.help("p-ruku"), Fade.LESS, "twice on one day is one day")
    go(20); eq(m.parts.getValue("p-ruku").cleanDays, 0, "a day with help isn't a day without")
    go(21, helped = true); eq(m.help("p-ruku"), Fade.FULL, "two days running brings one amount back")
    go(22, helped = true); go(24, helped = true); eq(m.parts.getValue("p-ruku").helpRun, 1, "days apart aren't running")

    var a = Fade.Memory(mapOf("p-ruku" to Fade.Part(help = Fade.ALONE, cleanDays = 9, times = 9)))
    eq(Fade.ask(a, listOf("p-ruku"), 1), null, "nothing below on your own")
    a = Fade.Memory(mapOf(Guide.WHOLE_WUDU to Fade.Part(help = Fade.NUDGE, cleanDays = 9, times = 9)))
    eq(Fade.ask(a, listOf(Guide.WHOLE_WUDU), 1), null, "wudu ends at Show me")

    eq(Fade.Memory.read(m.pack()), m, "what's kept comes back"); eq(Fade.Memory.read(""), Fade.Memory(), "nothing kept is everything shown")
    eq(Fade.Memory.read("x;p-ruku,9,1,1,1,1,1;broken;a,b,c,d,e,f,g").help("p-ruku"), Fade.ALONE, "rubbish is left out")

    val low = Fade.Memory(mapOf("p-ruku" to Fade.Part(help = Fade.LESS), Guide.WHOLE_WUDU to Fade.Part(help = Fade.LESS)))
    val r = Run("closed", Guide.wudu(low.help(Guide.WHOLE_WUDU)) + of(2), Prayer.FAJR)
    eq(r.hides(low::help), true, "the faded wudu hides something"); r.reveal(low::help)
    eq(r.moves.take(9).map { it.step }, Guide.WUDU, "a tap for help opens every step"); eq(r.hides(low::help), false, "shown in full for this moment"); eq(Guide.WHOLE_WUDU in r.helped, true, "and it counts as help")
    r.at = r.moves.indexOfFirst { it.step == "p-ruku" }; r.reveal(low::help); eq("p-ruku" in r.helped, true, "on a motion too")
}
