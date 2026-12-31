import com.samisalah.zawiya.core.*
import java.io.File

/** Tabs: every page the screens can open is under exactly one, and no page is listed that isn’t there. [main] is app/src/main. */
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

    val files = listOf("AppsPage.kt", "LevelPage.kt", "Rooms.kt", "SemesterPage.kt", "ZawiyaPage.kt")
    eq(ui.listFiles().orEmpty().filter { "fun room(name: String)" in it.readText() }.map { it.name }.sorted(), files, "the files that open pages by name. A new one goes in this list")
    val pages = LinkedHashSet<String>()
    for (f in files) { val x = names(ui.resolve(f).readText()); n++; check(x.isNotEmpty()) { "no pages read from $f" }; pages += x }

    eq(Doors.rooms.map { it.id }.let { it.size - it.distinct().size }, 0, "one tab each")
    // the short pages are built from these lists
    eq((Behind.shelves + Behind.tree + Behind.fountain).filter { Doors.of(it)?.door != Door.ZAWIYA }, emptyList<String>(), "on a short page and not in the Zawiya")
    eq(pages.filter { Doors.of(it) == null }, emptyList<String>(), "pages with no tab")
    eq(Doors.rooms.map { it.id }.filter { it !in pages }, emptyList<String>(), "tabs for no page")
    for (r in Doors.rooms) { n++; check(r.name.isNotBlank() && (r.feature == null || Levels.get(r.feature!!) != null)) { "${r.id}: needs a name, and a feature Levels knows" } }

    // whatever opens a page, a button, a notification or the stand, names one that has a tab
    val opened = code.walk().filter { it.extension == "kt" }.flatMap { f -> Regex("""(?:\bopen\(|putExtra\("room", )"([a-z][a-z-]*)(?=["\s])""").findAll(f.readText()).map { it.groupValues[1] } }.toSet()
    n++; check(opened.size > 20) { "only found $opened" }
    // the search and its page of everything are under no tab: they lead to all four
    eq(opened.filter { Doors.of(it) == null }.sorted(), listOf("everything", "find"), "opened from somewhere, under no tab")

    eq(listOf("adhkar morning", "guide wudu", "learn go", "dhikr salawat", "library sleep", "semester/class/a b", "semester/letter/x").map { Doors.of(it)?.id }, listOf("adhkar", "guide", "learn", "dhikr", "library", "semester", "semester"), "a room with a part follows its first word")
    eq(Doors.of("nowhere"), null, "no tab for a page that isn't there")
    // every page, by its tab. A new one goes on one of these
    val homes = mapOf(
        Door.DAY to "whole clean",
        Door.ZAWIYA to "prayers qibla times makeups quran revise hearts adhkar dhikr duas library khutbah recited learn guide habits back nights shelves tree fountain",
        Door.PHONE to "usage closes closed strict ask extras",
        Door.APPS to "masjid iqamah at-masjid adhan rest stand lights addons calendars semester lock-ins day learned try language reading updates data setup suggest about level pick-level picked more apps")
    for (d in Door.entries) eq(Doors.rooms.filter { it.door == d }.map { it.id }.sorted(), homes.getValue(d).split(' ').sorted(), "under ${d.id}")
    eq(Door.entries.map { it.id }, listOf("today", "zawiya", "phone", "apps"), "four tabs, in the order of the bar")

    // the old names, as MainActivity has them
    val old = Regex("""const val (?:DAY|ZAWIYA|PHONE|APPS) = "(\w+)"""").findAll(ui.resolve("MainActivity.kt").readText()).map { it.groupValues[1] }.toList()
    eq(old.filter { it !in Doors.oldTabs }, emptyList<String>(), "old tab names still answer")
    eq(listOf("today", "zawiya", "phone", "apps", "report", "settings", null, "x").map(Doors::lead), listOf(Door.DAY, Door.ZAWIYA, Door.PHONE, Door.APPS, Door.PHONE, Door.APPS, Door.DAY, Door.DAY), "where the old names lead")

    // widgets, notifications, the stand and the shortcuts
    eq(Home.lead("zawiya", null), Home.Way(Door.ZAWIYA, emptyList()), "the Zawiya")
    eq(Home.lead("report", null), Home.Way(Door.PHONE, emptyList()), "the report")
    eq(Home.lead("settings", null), Home.Way(Door.APPS, emptyList()), "the old settings are on Apps")
    eq(Home.lead("zawiya", "adhkar after asr"), Home.Way(Door.ZAWIYA, listOf("adhkar after asr")), "the adhkar notification")
    eq(Home.lead("apps", "updates"), Home.Way(Door.APPS, listOf("updates")), "the update one")
    eq(Home.lead("today", "calendars"), Home.Way(Door.APPS, listOf("calendars")), "a page goes under its own tab")
    for (r in Doors.rooms) eq(Home.lead("today", r.id), Home.Way(r.door, listOf(r.id)), "${r.id} opens under its tab")
    for (h in Find.all) { n++; check(h.room in Doors.oldTabs || Doors.of(h.room) != null) { "${h.id} leads nowhere: ${h.room}" } }
}
