import com.samisalah.zawiya.core.*
import com.samisalah.zawiya.core.t as say
import java.io.File

/** What people would type, and what has to come first. Written before the scoring was changed. */
private val SAID: Map<Lang, List<Pair<String, String>>> = mapOf(
    Lang.EN to listOf(
        "how do I pray" to "guide", "when is asr" to "times", "turn off the sound at night" to "adhan", "my phone wont open" to "closes",
        "why is my phone locked" to "closes", "I missed fajr" to "prayers", "I’m on my period" to "rest", "I’m travelling" to "travel",
        "change language" to "language", "text too small" to "reading", "stop instagram" to "reels", "locked out" to "closes", "emergency" to "closes",
        "wudu" to "wudu", "wudhu" to "wudu", "wuzu" to "wudu", "ablution" to "wudu", "wdu" to "wudu", "wuduu" to "wudu", "wuud" to "wudu",
        "qibls" to "qibla", "qbila" to "qibla", "qiblaa" to "qibla", "dhuhr" to "times", "zuhr" to "times", "thuhr" to "times", "zohr" to "times",
        "salah" to "times", "salat" to "times", "namaz" to "times", "koran" to "quran", "quaran" to "quran", "azkar" to "adhkar", "adhkar" to "adhkar",
        "esha" to "times", "jummah" to "friday", "jumuah" to "friday", "juma" to "friday", "which way is mecca" to "qibla", "how to make wudu" to "wudu",
        "make it louder" to "adhan", "stop scrolling" to "reels", "bigger text" to "reading", "period" to "rest", "set up" to "setup",
        "at the masjid" to "atmasjid", "what he recited" to "recited", "clean out" to "clean", "what it learned" to "learned", "add-ons" to "addons",
        "test the lock" to "try", "test the adhan" to "try", "dark mode" to "look", "phone today" to "report", "see the whole day" to "whole",
        "the tree" to "tree", "fountain" to "fountain", "others that may open" to "extras", "i forgot to log a prayer" to "prayers",
        "find my mosque" to "masjid", "block websites" to "sites", "delete zawiya" to "strict", "new phone" to "data", "ramadan" to "ramadan"),
    Lang.AR to listOf("كيف أصلي" to "guide", "متى العصر" to "times", "هاتفي لا يفتح" to "closes", "طوارئ" to "closes", "فاتتني الفجر" to "prayers",
        "عندي الدورة" to "rest", "انا مسافر" to "travel", "تغيير اللغة" to "language", "الخط صغير" to "reading", "وقف انستقرام" to "reels",
        "الوضوء" to "wudu", "القبلة" to "qibla", "الأذان" to "adhan", "القرآن" to "quran"),
    Lang.TR to listOf("namaz nasıl kılınır" to "guide", "ikindi ne zaman" to "times", "telefonum açılmıyor" to "closes", "acil" to "closes",
        "sabah namazını kaçırdım" to "prayers", "adet oldum" to "rest", "yolculuktayım" to "travel", "dil değiştir" to "language",
        "yazı çok küçük" to "reading", "instagramı durdur" to "reels", "abdest" to "wudu", "KIBLE" to "qibla", "ezan sesi" to "adhan", "kuran" to "quran"),
    Lang.ES to listOf("cómo rezar" to "guide", "cuándo es asr" to "times", "mi teléfono no se abre" to "closes", "emergencia" to "closes",
        "perdí el fajr" to "prayers", "tengo la regla" to "rest", "estoy de viaje" to "travel", "cambiar idioma" to "language",
        "letra muy pequeña" to "reading", "parar instagram" to "reels", "ablucion" to "wudu", "alquibla" to "qibla", "adhan" to "adhan", "corán" to "quran"),
    Lang.UR to listOf("نماز کیسے پڑھیں" to "guide", "عصر کب ہے" to "times", "فون نہیں کھل رہا" to "closes", "ایمرجنسی" to "closes",
        "فجر چھوٹ گئی" to "prayers", "مجھے حیض ہے" to "rest", "میں سفر میں ہوں" to "travel", "زبان بدلیں" to "language",
        "حروف چھوٹے ہیں" to "reading", "انسٹاگرام روکیں" to "reels", "وضو" to "wudu", "قبلہ" to "qibla", "اذان" to "adhan", "قرآن" to "quran"),
    Lang.FA to listOf("چطور نماز بخوانم" to "guide", "عصر کی است" to "times", "گوشی من باز نمی‌شود" to "closes", "اضطراری" to "closes",
        "نماز صبحم قضا شد" to "prayers", "پریود شدم" to "rest", "مسافرم" to "travel", "تغییر زبان" to "language",
        "متن خیلی کوچک است" to "reading", "توقف اینستاگرام" to "reels", "وضو" to "wudu", "قبله" to "qibla", "اذان" to "adhan", "قرآن" to "quran"))

/** Every line of the list above, with all that missed, so one run shows the whole of it. */
private fun saidRules(assets: File) {
    val everything = Levels.shown(null); val missed = ArrayList<String>()
    for ((l, list) in SAID) {
        val words = if (l == Lang.EN) emptyMap() else Find.parse(assets.resolve("find/${l.id}.txt").readText())
        if (l != Lang.EN) Words.use(l, assets.resolve("words/${l.id}.txt").readText())
        n++; check(list.size >= if (l == Lang.EN) 40 else 12) { "${l.id}: the list is short" }
        for ((q, id) in list) { n++; val got = Find.find(q, everything, words).take(3).map { it.id }; if (got.firstOrNull() != id) missed += "${l.id} \"$q\" wants $id, got $got" }
        Words.use(Lang.EN, null)
    }
    if (missed.isNotEmpty()) throw AssertionError("${missed.size} missed:\n" + missed.joinToString("\n"))
}

/** The search: what people type finds the right thing, in every language. [assets] is app/src/main/assets. */
fun findRules(assets: File) {
    saidRules(assets)
    val everything = Levels.shown(null)
    val ids = Find.all.map { it.id }
    eq(ids.size, 75, "the drawing’s lines, and every page since"); eq(ids.size, ids.distinct().size, "each with its own id")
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
    eq(top("pray", k = 1), listOf("guide"), "a whole word goes before the start of a longer one")
    eq(top("pra", k = 1), listOf("times"), "half typed, a name that starts with it leads")
    eq(top("the", k = 1).size, 1, "filler alone is still looked for")
    finds("how do i turn off the adhan", "adhan"); finds("travel", "travel"); finds("focus", "focus"); finds("backup", "data"); finds("adult", "gaze"); finds("unlock", "closes"); finds("todo", "tasks")
    eq(top("zzzzzz", k = 9), emptyList<String>(), "nonsense finds nothing")
    // every name finds its own thing
    for (h in Find.all) finds(h.name, h.id)

    // what opens a closed phone is explained on one page, and nothing beside it may look like a way out from here
    for (q in listOf("my phone wont open", "My phone won’t open", "locked out", "emergency", "Emergency exit", "unlock", "why is my phone locked",
        "unlock my phone", "how do I open my phone", "my phone will not open", "I can’t unlock it", "my phone won’t unlock",
        "how do I get my phone back", "let me in", "I can’t get into my phone", "turn off the lock"))
        eq(top(q, k = 9), listOf("closes"), "\"$q\" leads to how it closes, and only there")

    // every page finds itself by the name at its top, in every language
    for (l in Lang.entries) {
        val words = if (l == Lang.EN) emptyMap() else Find.parse(assets.resolve("find/${l.id}.txt").readText())
        if (l != Lang.EN) Words.use(l, assets.resolve("words/${l.id}.txt").readText())
        for (r in Doors.rooms) {
            val got = Find.find(say(r.name), everything, words).take(6)
            // the two pages that come up by themselves are answered by the level page, which is where their choice is made
            val want = if (r.id in Behind.asked) "level" else r.id
            n++; check(got.any { it.room.substringBefore(' ') == want }) { "${l.id}: the page ${r.id} isn't found as \"${say(r.name)}\", got ${got.map { it.id }}" }
        }
        // what the empty box offers leads where it says, at every level, and never to what the level leaves out
        for (level in listOf(null) + Stage.entries) {
            val shown = Levels.shown(level); val chips = Find.chips(level, shown, words)
            n++; check(chips.size == if (level == Stage.NEW) 6 else chips.size.coerceIn(5, 6)) { "${l.id} ${level?.id}: ${chips.map { it.second }}" }
            for ((text, id) in chips) { val first = Find.find(text, shown, words).firstOrNull(); n++; check(first?.id == id && !first.hidden) { "${l.id} ${level?.id}: the chip \"$text\" should lead to $id, got ${first?.id}" } }
        }
        Words.use(Lang.EN, null)
    }
    eq(Find.chips(null, everything).map { it.first }, listOf("wudu", "qibla", "bigger text", "stop scrolling", "period", "make it louder"), "the drawing’s six")

    // everything is on the page of everything, once, under its own door
    eq(Everything.groups.flatMap { it.ids }.sorted(), ids.sorted(), "each in one group")
    for (g in Everything.groups) eq(g.ids.filter { id -> Find.all.first { it.id == id }.door != g.door }, emptyList<String>(), "${g.name}: behind its own door")
    eq(Everything.groups.map { it.door }.distinct(), Door.entries.toList(), "the three doors in order")

    // one letter out, in a word of four or more, and the many spellings of one word
    for ((q, id) in listOf("wdu" to "wudu", "wuduu" to "wudu", "wduu" to "wudu", "wudi" to "wudu", "zohr" to "times", "quraan" to "quran", "azkar" to "adhkar", "juma" to "friday")) finds(q, id)
    eq(Find.plain("می\u200Cشود a\u200Bb"), Find.plain("میشود ab"), "what can't be seen doesn't count")

    // above someone's level it is still found, and says so
    val new = Levels.shown(Stage.NEW)
    eq(Find.find("habits", new).first().let { it.id to it.hidden }, "habits" to true, "hidden, and not dropped")
    eq(Find.find("qibla", new).first().hidden, false, "what shows isn't marked")
    eq(Find.find("habits", Levels.shown(Stage.NEW, setOf("habits"))).first().hidden, false, "nor what they turned on")
    for (l in Stage.entries) eq(Find.find("habits", Levels.shown(l)).map { it.id }, Find.find("habits", everything).map { it.id }, "the same things at ${l.id}")

    eq(Find.plain("أَذَان إلى آية"), Find.plain("اذان الي ايه"), "marks, hamzas, the last ya and the round ta")
    eq(Find.plain("کتاب ی"), Find.plain("كتاب ي"), "Persian and Arabic kaf and ya are one")
    eq(Find.plain("Jumu’ah ŞÜKÜR İkindi ablución"), "jumuah sukur ikindi ablucion", "capitals, apostrophes and accents")

    val few = Levels.shown(Stage.NEW, emptySet())
    for (q in listOf("prayer", "adhkar", "day", "phone", "masjid")) { n++; check(Find.find(q, few).drop(1).map { it.hidden }.zipWithNext().none { (x, y) -> x && !y }) { "$q: what the level leaves out comes last" } }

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
        eq(words.keys.map { it.removeSuffix(".say").removeSuffix(".chip") }.filter { it !in ids }, emptyList<String>(), "${l.id}: ids that aren't there")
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
