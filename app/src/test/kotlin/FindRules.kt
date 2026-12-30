import com.samisalah.zawiya.core.*
import com.samisalah.zawiya.core.t as say
import java.io.File

/** The search: what people type finds the right thing, in every language. [assets] is app/src/main/assets. */
fun findRules(assets: File) {
    val everything = Levels.shown(null)
    val ids = Find.all.map { it.id }
    eq(ids.size, 59, "one for each line of the drawing"); eq(ids.size, ids.distinct().size, "each with its own id")
    val prefs = assets.resolveSibling("kotlin/com/samisalah/zawiya/data/Prefs.kt").readText()
    for (h in Find.all) {
        n++; check(h.name.isNotBlank() && h.about.isNotBlank() && h.words.isNotBlank()) { "${h.id}: something is empty" }
        n++; check(Doors.of(h.room) != null || h.room in Doors.oldTabs) { "${h.id}: there is no page called ${h.room}" }
        n++; check(h.feature == null || Levels.get(h.feature!!) != null) { "${h.id}: Levels has no ${h.feature}" }
        n++; check(h.setting == null || Regex("var ${h.setting}: Boolean").containsMatchIn(prefs)) { "${h.id}: Prefs has no switch ${h.setting}" }
    }
    // a thing sits behind the same door as its page, but for one: the travel switch is on Your day, and travel is about prayer
    eq(Find.all.filter { h -> Doors.of(h.room).let { it != null && it.door != h.door } }.map { it.id }, listOf("travel"), "behind another door than its page")
    eq(Find.all.filter { it.id in setOf("gaze", "strict", "rest") && it.setting != null }, emptyList<Hit>(), "nothing that holds someone to a promise is flipped from a search")

    fun top(q: String, words: Map<String, String> = emptyMap(), k: Int = 2) = Find.find(q, everything, words).take(k).map { it.id }
    fun finds(q: String, id: String, words: Map<String, String> = emptyMap()) { val got = top(q, words); n++; check(id in got) { "\"$q\" should find $id first or second, got ${top(q, words, 5)} (${Words.lang})" } }

    val must = listOf("wash" to "wudu", "period" to "rest", "make it louder" to "adhan", "stop scrolling" to "reels", "bigger text" to "reading", "text bigger" to "reading",
        "i missed fajr" to "prayers", "kaaba" to "qibla", "mosque" to "masjid", "arabic" to "language", "convert" to "guide", "how to pray" to "guide")
    for ((q, id) in must) finds(q, id)
    eq(top("bank", k = 9), emptyList<String>(), "nothing for a bank")
    eq(Find.asTask(" bank "), "Add “bank” as a task", "so it is offered as a task"); eq(Find.asTask("Prayers"), "Add “Prayers” as a task", "in their own words"); eq(Find.asTask("  "), null, "but not an empty one")
    eq(top("", k = 9) + top("   ", k = 9) + top("?!", k = 9), emptyList<String>(), "nothing typed, nothing found")

    // the order: the name, a word of the name, the other words, the plain words
    finds("Qibla", "qibla"); finds("QIBLA", "qibla"); finds("qib", "qibla"); finds("qibal", "qibla"); finds("wudhu", "wudu"); finds("habbits", "habits"); finds("habit", "habits"); finds("updat", "updates")
    eq(top("how to make wudu", k = 1), listOf("wudu"), "its whole name"); eq(top("quran", k = 1), listOf("quran"), "a name before a mention of it")
    eq(top("lock", k = 1), listOf("lockins"), "the start of a name, as whole words or not")
    // a whole word, in the name or the other words, beats the start of a longer one, so "pray" leads with the guide and not "Prayers"
    eq(top("pray", k = 4), listOf("guide", "duas", "times", "prayers"), "whole words first, then names that start with it")
    eq(top("pra", k = 1), listOf("times"), "half typed, a name that starts with it leads")
    eq(top("the", k = 1).size, 1, "filler alone is still looked for")
    finds("how do i turn off the adhan", "adhan"); finds("travel", "travel"); finds("focus", "focus"); finds("backup", "data"); finds("adult", "gaze"); finds("unlock", "exit"); finds("todo", "tasks")
    eq(top("zzzzzz", k = 9), emptyList<String>(), "nonsense finds nothing")
    // every name finds its own thing
    for (h in Find.all) finds(h.name, h.id)

    // above someone's level it is still found, and says so
    val new = Levels.shown(Stage.NEW)
    eq(Find.find("habits", new).first().let { it.id to it.hidden }, "habits" to true, "hidden, and not dropped")
    eq(Find.find("qibla", new).first().hidden, false, "what shows isn't marked")
    eq(Find.find("habits", Levels.shown(Stage.NEW, setOf("habits"))).first().hidden, false, "nor what they turned on")
    for (l in Stage.entries) eq(Find.find("habits", Levels.shown(l)).map { it.id }, Find.find("habits", everything).map { it.id }, "the same things at ${l.id}")

    eq(Find.plain("أَذَان إلى آية"), Find.plain("اذان الي ايه"), "marks, hamzas, the last ya and the round ta")
    eq(Find.plain("کتاب ی"), Find.plain("كتاب ي"), "Persian and Arabic kaf and ya are one")
    eq(Find.plain("Jumu’ah ŞÜKÜR İkindi ablución"), "jumuah sukur ikindi ablucion", "capitals, apostrophes and accents")

    val typed = mapOf(
        Lang.AR to listOf("وُضوء" to "wudu", "الأذان" to "adhan", "اذان" to "adhan", "القبلة" to "qibla", "القبله" to "qibla", "الحيض" to "rest", "المسجد" to "masjid", "اللغة" to "language", "تكبير الخط" to "reading", "كيف أصلي" to "guide"),
        Lang.TR to listOf("abdest" to "wudu", "ezan sesi" to "adhan", "KIBLE" to "qibla", "kible" to "qibla", "adet" to "rest", "cami" to "masjid", "dil" to "language", "yazı büyüt" to "reading", "namaz nasıl kılınır" to "guide"),
        Lang.ES to listOf("ablución" to "wudu", "ablucion" to "wudu", "adhan" to "adhan", "alquibla" to "qibla", "regla" to "rest", "mezquita" to "masjid", "idioma" to "language", "letra más grande" to "reading", "cómo rezar" to "guide"),
        Lang.UR to listOf("وضو" to "wudu", "اذان" to "adhan", "قبلہ" to "qibla", "حیض" to "rest", "مسجد" to "masjid", "زبان" to "language", "فونٹ بڑا" to "reading", "نماز پڑھنا" to "guide"),
        Lang.FA to listOf("وضو" to "wudu", "اذان" to "adhan", "قبله" to "qibla", "پریود" to "rest", "مسجد" to "masjid", "زبان" to "language", "متن بزرگ" to "reading", "آموزش نماز" to "guide"))
    eq(typed.keys.toList(), Lang.entries - Lang.EN, "every language is tried")
    eq(assets.resolve("find").listFiles().orEmpty().map { it.name }.sorted(), typed.keys.map { "${it.id}.txt" }.sorted(), "a list for each language, and no other")
    for ((l, list) in typed) {
        val file = assets.resolve("find/${l.id}.txt").readText(); val words = Find.parse(file)
        eq(words.keys.toList().filter { it !in ids }, emptyList<String>(), "${l.id}: ids that aren't there")
        eq(ids.filter { words[it].isNullOrBlank() }, emptyList<String>(), "${l.id}: things with no words")
        eq(file.lines().count { it.isNotBlank() && !it.startsWith("#") }, words.size, "${l.id}: an id twice")
        Words.use(l, assets.resolve("words/${l.id}.txt").readText())
        for ((q, id) in list) finds(q, id, words)
        // their names for things, and English still works
        for (h in Find.all) if (say(h.name) != h.name) { n++; check(h.id in top(say(h.name), words, 3)) { "${l.id}: ${say(h.name)} should find ${h.id}, got ${top(say(h.name), words, 5)}" } }
        // the English ones still hold beside their words, and a bank is still nothing to open
        for ((q, id) in must) finds(q, id, words)
        eq(top("bank", words, 9) + top(mapOf(Lang.AR to "البنك", Lang.TR to "banka", Lang.ES to "banco", Lang.UR to "بینک", Lang.FA to "بانک").getValue(l), words, 9), emptyList<String>(), "${l.id}: nothing for a bank")
        Words.use(Lang.EN, null)
    }
}
