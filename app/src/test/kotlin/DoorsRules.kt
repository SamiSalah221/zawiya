import com.samisalah.zawiya.core.*
import java.io.File

/** Doors: every page the screens can open is behind exactly one, and there is no door to nowhere. [main] is app/src/main. */
fun doorsRules(main: File) {
    val code = main.resolve("kotlin/com/samisalah/zawiya")
    val ui = code.resolve("ui")

    // the body of room(), from its first brace to the one that closes it
    fun body(src: String): String {
        val from = src.indexOf('{', src.indexOf("fun room(name: String)")); var depth = 0
        for (i in from until src.length) { if (src[i] == '{') depth++ else if (src[i] == '}' && --depth == 0) return src.substring(from, i) }
        return ""
    }
    // the four ways a page is named there: "x" ->, "x", "y" ->, name == "x" and name.startsWith(X)
    fun names(src: String): Set<String> {
        val b = body(src); val out = LinkedHashSet<String>()
        for (arm in Regex("""((?:"[^"]*"\s*,\s*)*"[^"]*")\s*->""").findAll(b)) Regex("\"([^\"]*)\"").findAll(arm.groupValues[1]).forEach { out += it.groupValues[1] }
        Regex("""name == "([^"]+)"""").findAll(b).forEach { out += it.groupValues[1] }
        for (c in Regex("""startsWith\((\w+)\)""").findAll(b)) { val v = Regex("""const val ${c.groupValues[1]} = "([^"]+)"""").find(src); n++; check(v != null) { "room() starts with ${c.groupValues[1]}, which this test can't read" }; out += v!!.groupValues[1].substringBefore('/') }
        return out
    }

    val files = listOf("AppsPage.kt", "DayDoor.kt", "LevelPage.kt", "MyPhoneDoor.kt", "PrayDoor.kt", "SemesterPage.kt", "ZawiyaPage.kt")
    eq(ui.listFiles().orEmpty().filter { "fun room(name: String)" in it.readText() }.map { it.name }.sorted(), files, "the files that open pages by name. A new one goes in this list")
    val pages = LinkedHashSet<String>()
    for (f in files) { val x = names(ui.resolve(f).readText()); n++; check(x.isNotEmpty()) { "no pages read from $f" }; pages += x }

    eq(Doors.rooms.map { it.id }.let { it.size - it.distinct().size }, 0, "one door each")
    // the screens are built from these lists, so a page on none of them would be lost
    eq(Doors.rooms.filter { it.id !in Behind.of(it.door) && it.id !in Behind.asked }.map { it.id }, emptyList<String>(), "behind its door, and on none of its lists")
    eq(Door.entries.flatMap { d -> Behind.of(d).filter { Doors.of(it)?.door != d } }, emptyList<String>(), "listed behind the wrong door")
    eq(pages.filter { Doors.of(it) == null }, emptyList<String>(), "pages with no door")
    eq(Doors.rooms.map { it.id }.filter { it !in pages }, emptyList<String>(), "doors with no page")
    for (r in Doors.rooms) { n++; check(r.name.isNotBlank() && (r.feature == null || Levels.get(r.feature!!) != null)) { "${r.id}: needs a name, and a feature Levels knows" } }

    // whatever opens a page, a button, a notification or the stand, names one that has a door
    val opened = code.walk().filter { it.extension == "kt" }.flatMap { f -> Regex("""(?:\bopen\(|putExtra\("room", )"([a-z][a-z-]*)(?=["\s])""").findAll(f.readText()).map { it.groupValues[1] } }.toSet()
    n++; check(opened.size > 20) { "only found $opened" }
    // the search and its page of everything are behind no door: they lead to all three
    eq(opened.filter { Doors.of(it) == null }.sorted(), listOf("everything", "find"), "opened from somewhere, behind no door")

    eq(listOf("adhkar morning", "guide wudu", "learn go", "dhikr salawat", "library sleep", "semester/class/a b", "semester/letter/x").map { Doors.of(it)?.id }, listOf("adhkar", "guide", "learn", "dhikr", "library", "semester", "semester"), "a room with a part follows its first word")
    eq(Doors.of("nowhere"), null, "no door for a page that isn't there")
    eq(listOf("qibla", "iqamah", "stand", "lights", "rest", "makeups", "library", "shelves", "tree", "fountain").map { Doors.of(it)?.door }.distinct(), listOf(Door.PRAY), "praying things")
    eq(listOf("calendars", "semester", "habits", "nights", "back", "lock-ins", "learned", "whole", "clean").map { Doors.of(it)?.door }.distinct(), listOf(Door.DAY), "the day's things")
    eq(listOf("closes", "closed", "strict", "extras", "language", "reading", "updates", "data", "level", "more", "about", "suggest", "setup", "usage").map { Doors.of(it)?.door }.distinct(), listOf(Door.PHONE), "the phone's things")
    eq(Door.entries.map { it.id }, listOf("pray", "mine", "phone"), "three doors")

    // the old names, as MainActivity has them
    val old = Regex("""const val (?:DAY|ZAWIYA|PHONE|APPS) = "(\w+)"""").findAll(ui.resolve("MainActivity.kt").readText()).map { it.groupValues[1] }.toList()
    eq(old.filter { it !in Doors.oldTabs }, emptyList<String>(), "old tab names still answer")
    eq(listOf("today", "zawiya", "phone", "apps", "report", "settings", null, "x").map(Doors::lead), listOf(null, Door.PRAY, Door.PHONE, Door.PHONE, Door.PHONE, Door.PHONE, null, null), "where the old names lead")
}
