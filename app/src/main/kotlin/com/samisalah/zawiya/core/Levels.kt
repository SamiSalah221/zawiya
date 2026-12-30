package com.samisalah.zawiya.core

/** How much of Zawiya someone asked for. Picking one only changes what's shown. It never touches the lock or a logged prayer. */
enum class Stage(val n: Int, val id: String, val label: String) {
    NEW(1, "new", "I am new to Islam"), ON_TIME(2, "ontime", "Just pray on time"), SUNNAH(3, "sunnah", "Prayers plus sunnah and adhkar"),
    FULL(4, "full", "The full day, built around the Prophet’s ﷺ way");

    companion object { fun of(n: Int): Stage? = entries.firstOrNull { it.n == n } }
}

/** One thing in Zawiya. [needs] are what it sits inside, and they're shown whenever it is. [always] can't be hidden. */
data class Feature(val id: String, val name: String, val level: Stage, val needs: List<String> = emptyList(), val always: Boolean = false)

/**
 * Which things belong to which level. What's above someone's level stays hidden until they ask for it, or a suggestion they say yes to
 * opens it. Anything they turned on or used is shown whatever the level, so hidden never means lost.
 */
object Levels {
    val all: List<Feature> = buildList {
        fun add(l: Stage, id: String, name: String, vararg needs: String) = add(Feature(id, name, l, needs.toList()))
        fun always(id: String, name: String, vararg needs: String) = add(Feature(id, name, Stage.NEW, needs.toList(), true))

        // prayer times, the lock, calls and the way out, at every level
        always("times", "Prayer times"); always("masjid", "Masjid and prayer times", "times"); always("travel", "Travel", "times")
        always("lock", "How the phone closes"); always("calls", "Calls"); always("exit", "Emergency exit", "lock")
        always("log", "Prayers"); always("try", "Test the adhan and the lock", "lock"); always("tools", "Which app is which", "lock")
        always("extras", "Others that may open", "lock")
        always("rest", "Days without prayer"); always("adhan", "Adhan and reminders", "times")
        // the app itself
        always("setup", "Finish setting up"); always("language", "Language"); always("reading", "Reading size"); always("updates", "Updates")
        always("data", "Your data"); always("about", "About Zawiya"); always("feedback", "Suggestions")

        add(Stage.NEW, "day", "Your day"); add(Stage.NEW, "qibla", "Qibla")
        add(Stage.NEW, "guide", "The prayer guide"); add(Stage.NEW, "learn", "Al-Fatihah and short surahs")
        add(Stage.NEW, "spelling", "How to say it", "reading"); add(Stage.NEW, "elsewhere", "Already at a masjid", "masjid")

        add(Stage.ON_TIME, "strict", "Strict mode", "lock"); add(Stage.ON_TIME, "closed", "What stays closed", "lock")
        add(Stage.FULL, "lockins", "Lock-ins", "lock"); add(Stage.FULL, "focus", "Work on one thing", "lock")
        add(Stage.ON_TIME, "widgets", "Widgets"); add(Stage.ON_TIME, "atmasjid", "At the masjid", "masjid")
        add(Stage.ON_TIME, "stand", "Prayer stand"); add(Stage.ON_TIME, "lights", "Lights")
        add(Stage.ON_TIME, "makeups", "Make ups", "log"); add(Stage.ON_TIME, "wudu", "Wudu check")
        add(Stage.ON_TIME, "ramadan", "Ramadan days", "day"); add(Stage.ON_TIME, "calendars", "Calendars", "day")
        add(Stage.ON_TIME, "semester", "Check my semester", "times"); add(Stage.ON_TIME, "ask", "Apps it asks about")
        add(Stage.ON_TIME, "report", "Phone"); add(Stage.ON_TIME, "nights", "Nights", "log")

        add(Stage.SUNNAH, "adhkar", "Adhkar"); add(Stage.SUNNAH, "after", "Adhkar after prayer", "adhkar")
        add(Stage.SUNNAH, "dhikr", "Dhikr through the day"); add(Stage.SUNNAH, "duas", "The dua list")
        add(Stage.SUNNAH, "sunnah", "The sunnahs on your day", "day")
        add(Stage.SUNNAH, "s-fajr2", "Two rakat before Fajr", "sunnah"); add(Stage.SUNNAH, "s-dhuhr", "Four before, two after", "sunnah")
        add(Stage.SUNNAH, "s-maghrib2", "Two rakat after, at home", "sunnah"); add(Stage.SUNNAH, "s-isha2", "Two rakat after", "sunnah")
        add(Stage.SUNNAH, "witr", "Witr", "sunnah"); add(Stage.SUNNAH, "duha", "Duha", "sunnah")
        add(Stage.SUNNAH, "night", "The last third of the night", "sunnah"); add(Stage.SUNNAH, "taraweeh", "Taraweeh", "sunnah", "ramadan")
        add(Stage.SUNNAH, "fasting", "Fasting", "sunnah"); add(Stage.SUNNAH, "friday", "Friday extras", "day")
        add(Stage.SUNNAH, "habits", "Habits"); add(Stage.SUNNAH, "quran", "Quran"); add(Stage.SUNNAH, "hearts", "For how you feel", "quran")
        add(Stage.SUNNAH, "library", "Library"); add(Stage.SUNNAH, "khutbah", "What stayed with you", "friday")

        add(Stage.FULL, "tasks", "Something to do", "day"); add(Stage.FULL, "unload", "Tasks from Unload", "tasks")
        add(Stage.FULL, "open-time", "In your open time", "day"); add(Stage.FULL, "sleep", "Sleep", "day")
        add(Stage.FULL, "nudges", "Leaving and starting", "day"); add(Stage.FULL, "export", "Send today to another calendar", "day", "data")
        add(Stage.FULL, "hifz", "Memorizing", "quran"); add(Stage.FULL, "khatmah", "Finish by a date", "quran")
        add(Stage.FULL, "lookback", "Look back"); add(Stage.FULL, "learned", "What it learned", "tasks")
    }
    private val byId = all.associateBy { it.id }

    fun get(id: String): Feature? = byId[id]

    /** What shows at [level] with [on] turned on by the person. No level picked yet shows everything, as before there were levels. */
    fun shown(level: Stage?, on: Set<String> = emptySet()): Set<String> {
        val out = LinkedHashSet<String>()
        fun add(f: Feature) { if (out.add(f.id)) f.needs.forEach { add(byId.getValue(it)) } }
        all.filter { level == null || it.always || it.level <= level || it.id in on }.forEach(::add)
        return out
    }

    fun hidden(level: Stage?, on: Set<String> = emptySet()): Set<String> = shown(level, on).let { s -> all.mapTo(LinkedHashSet()) { it.id }.apply { removeAll(s) } }

    fun shows(id: String, level: Stage?, on: Set<String> = emptySet()): Boolean = id in shown(level, on)

    /**
     * What someone already turned on or used, for whoever had Zawiya before there were levels. [prefs] is every setting as it's stored,
     * [kept] every habit and sunnah ever ticked, and [tables] the database tables that have something in them. A default nobody
     * touched isn't counted.
     */
    fun found(prefs: Map<String, Any?>, kept: Set<String> = emptySet(), tables: Set<String> = emptySet()): Set<String> {
        val out = LinkedHashSet<String>()
        fun yes(k: String) = prefs[k] == true
        fun set(k: String) = when (val v = prefs[k]) { null -> false; is String -> v.isNotEmpty() && v != "[]" && v != "{}"; is Set<*> -> v.isNotEmpty(); is Number -> v.toLong() != 0L; else -> true }
        fun on(id: String, used: Boolean) { if (used) out += id }
        fun picked(k: String, usual: Any) = k in prefs && prefs[k] != usual

        on("strict", yes("strict")); on("closed", yes("reelsOff") || set("sites") || yes("gazeOn")); on("focus", set("focusUntil"))
        on("lockins", set("lockIns") || set("eventSpots") || set("spots")); on("extras", set("extras")); on("ask", "feeds" in prefs || "chats" in prefs)
        on("wudu", set("wuduAt") || yes("wudu") || yes("wuduOn") || "wuduEvery" in prefs)
        on("makeups", yes("makeUps") || set("owedFrom") || "qada" in tables)
        on("friday", yes("fridayOn")); on("ramadan", yes("ramadanOn")); on("sunnah", yes("sunnahOn"))
        on("stand", yes("standOn") || set("stands")); on("lights", set("homeUrl"))
        on("atmasjid", yes("quietOn") || yes("countOn") || yes("duasOn"))
        on("adhkar", picked("adhkar", "none") || "said" in prefs || prefs.keys.any { it.startsWith("times-") })
        on("after", yes("afterOn") || "afterMin" in prefs || set("afterRead"))
        on("dhikr", yes("momentsOn")); on("duas", set("duas")); on("khutbah", set("khutbahs") || yes("khutbahTell"))
        on("calendars", set("calOn") || set("links")); on("semester", set("classes") || set("semesterRange"))
        on("tasks", "task" in tables); on("unload", set("unloadAt") || yes("unloadNotes"))
        on("sleep", "sleepHours" in prefs); on("open-time", "suggestMax" in prefs && prefs["suggestMax"] != 0)
        on("nudges", yes("nudges")); on("lookback", "reflection" in tables)
        on("quran", set("quran-page") || set("quran-pos") || set("quran-goal") || set("quran-juz"))
        on("hifz", set("quran-hifz") || set("quran-juz") || set("quran-revising")); on("khatmah", set("quran-by"))
        on("learn", set("learn"))
        on("habits", "minimums" in prefs && set("minimums"))

        val habits = Library.all.mapTo(HashSet()) { it.id }
        for (k in kept) {
            if (k in byId) out += k
            when (k) {
                "fast" -> out += "fasting"; "kahf", "salawat", "s-ghusl" -> out += "friday"; "tilawah" -> out += "quran"; "murajaah", "hifz" -> out += "hifz"
                "adhkar-am", "adhkar-pm" -> out += "adhkar"; "s-sit", "s-jumuah", "home2", "qaylulah" -> out += "sunnah"
            }
            if (k in habits || k.startsWith("own")) out += "habits"
        }
        return out
    }
}
