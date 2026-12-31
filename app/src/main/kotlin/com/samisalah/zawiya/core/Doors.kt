package com.samisalah.zawiya.core

/** The three doors on the first screen, and which one every page is behind. */
enum class Door(val id: String) { PRAY("pray"), DAY("mine"), PHONE("phone") }

/** One page: its name in room() of the screens, the door, what a person reads at the top of it, and the Levels feature it goes with. */
data class Room(val id: String, val door: Door, val name: String, val feature: String? = null)

object Doors {
    val rooms: List<Room> = buildList {
        fun pray(id: String, name: String, feature: String? = null) = add(Room(id, Door.PRAY, name, feature))
        fun day(id: String, name: String, feature: String? = null) = add(Room(id, Door.DAY, name, feature))
        fun phone(id: String, name: String, feature: String? = null) = add(Room(id, Door.PHONE, name, feature))

        pray("prayers", "Prayers", "log"); pray("qibla", "Qibla", "qibla"); pray("times", "Prayer times", "times")
        pray("masjid", "Masjid and times", "masjid"); pray("iqamah", "Iqamah", "masjid"); pray("at-masjid", "At the masjid", "atmasjid")
        pray("adhan", "Adhan and reminders", "adhan"); pray("makeups", "Make ups", "makeups"); pray("rest", "Days without prayer", "rest")
        pray("quran", "Quran", "quran"); pray("revise", "What you carry", "hifz"); pray("hearts", "For how you feel", "hearts")
        pray("adhkar", "Adhkar", "adhkar"); pray("dhikr", "Dhikr through the day", "dhikr"); pray("duas", "The dua list", "duas")
        pray("library", "Library", "library"); pray("khutbah", "What stayed with you", "khutbah"); pray("recited", "What he recited")
        pray("learn", "Al-Fatihah and short surahs", "learn"); pray("guide", "The prayer guide", "guide")
        pray("stand", "Prayer stand", "stand"); pray("lights", "Lights", "lights")
        // its switches are nearly all about worship
        pray("addons", "Add-ons")
        // the short pages behind three of the tiles
        pray("shelves", "Library"); pray("tree", "The tree"); pray("fountain", "Fountain")

        day("whole", "See the whole day"); day("day", "Your day"); day("calendars", "Calendars", "calendars"); day("semester", "Your semester", "semester")
        day("habits", "Habits", "habits"); day("back", "Look back", "lookback"); day("nights", "Nights", "nights")
        day("lock-ins", "Lock-ins", "lockins"); day("clean", "Clean out"); day("learned", "What it learned", "learned")

        phone("usage", "Phone today", "report"); phone("closes", "How the phone closes", "lock"); phone("closed", "What stays closed", "closed"); phone("strict", "Strict mode", "strict")
        phone("extras", "Others that may open", "extras"); phone("ask", "Apps it asks about", "ask"); phone("try", "Test the adhan and the lock", "try")
        phone("language", "Language", "language"); phone("reading", "Reading size", "reading"); phone("updates", "Updates", "updates")
        phone("data", "Your data", "data"); phone("setup", "Set up", "setup"); phone("suggest", "Suggestions", "feedback")
        phone("about", "About Zawiya", "about"); phone("level", "Level"); phone("pick-level", "Pick what fits you")
        phone("picked", "That’s it"); phone("more", "More in Zawiya")
        phone("apps", "Your apps", "tools")
    }

    /**
     * The doors on the first screen. Someone new to Islam has two, until something of theirs belongs on a day. [simple] is a day
     * that is only the prayers.
     */
    fun shown(level: Int, simple: Boolean): List<Door> = if (level == 1 && simple) listOf(Door.PRAY, Door.PHONE) else Door.entries

    private val byId = rooms.associateBy { it.id }

    /** "adhkar morning", "guide wudu" and "semester/class/x" go where their first word goes. */
    fun of(room: String): Room? = byId[room.substringBefore(' ').substringBefore('/')]

    /** The names widgets, notifications and the stand open the app by, and where each leads now. No door is the first screen. */
    val oldTabs: Map<String, Door?> = mapOf("today" to null, "zawiya" to Door.PRAY, "phone" to Door.PHONE, "apps" to Door.PHONE, "report" to Door.PHONE, "settings" to Door.PHONE)

    /** Where an old name leads. One nobody knows opens the first screen. */
    fun lead(tab: String?): Door? = oldTabs[tab]
}
