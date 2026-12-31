package com.samisalah.zawiya.core

/** The four tabs on the bar, and which one every page is under. */
enum class Door(val id: String) { DAY("today"), ZAWIYA("zawiya"), PHONE("phone"), APPS("apps") }

/** One page: its name in room() of the screens, the tab, what a person reads at the top of it, and the Levels feature it goes with. */
data class Room(val id: String, val door: Door, val name: String, val feature: String? = null)

object Doors {
    val rooms: List<Room> = buildList {
        fun day(id: String, name: String, feature: String? = null) = add(Room(id, Door.DAY, name, feature))
        fun zawiya(id: String, name: String, feature: String? = null) = add(Room(id, Door.ZAWIYA, name, feature))
        fun phone(id: String, name: String, feature: String? = null) = add(Room(id, Door.PHONE, name, feature))
        fun apps(id: String, name: String, feature: String? = null) = add(Room(id, Door.APPS, name, feature))

        day("whole", "See the whole day")

        zawiya("prayers", "Prayers", "log"); zawiya("qibla", "Qibla", "qibla"); zawiya("times", "Prayer times", "times")
        zawiya("makeups", "Make ups", "makeups"); zawiya("quran", "Quran", "quran"); zawiya("revise", "What you carry", "hifz")
        zawiya("hearts", "For how you feel", "hearts"); zawiya("adhkar", "Adhkar", "adhkar"); zawiya("dhikr", "Dhikr through the day", "dhikr")
        zawiya("duas", "The dua list", "duas"); zawiya("library", "Library", "library"); zawiya("khutbah", "What stayed with you", "khutbah")
        zawiya("recited", "What he recited"); zawiya("learn", "Al-Fatihah and short surahs", "learn"); zawiya("guide", "The prayer guide", "guide")
        zawiya("habits", "Habits", "habits"); zawiya("back", "Look back", "lookback"); zawiya("nights", "Nights", "nights")
        // the short pages that gather the books, the remembrance and the learning
        zawiya("shelves", "Library"); zawiya("tree", "The tree"); zawiya("fountain", "Fountain")

        phone("usage", "Phone today", "report"); phone("closes", "How the phone closes", "lock"); phone("closed", "What stays closed", "closed")
        phone("strict", "Strict mode", "strict"); phone("ask", "Apps it asks about", "ask"); phone("extras", "Others that may open", "extras")

        apps("masjid", "Masjid and times", "masjid"); apps("iqamah", "Iqamah", "masjid"); apps("at-masjid", "At the masjid", "atmasjid")
        apps("adhan", "Adhan and reminders", "adhan"); apps("rest", "Days without prayer", "rest")
        apps("stand", "Prayer stand", "stand"); apps("lights", "Lights", "lights")
        // its switches are nearly all about worship
        apps("addons", "Add-ons")
        apps("calendars", "Calendars", "calendars"); apps("semester", "Your semester", "semester"); apps("lock-ins", "Lock-ins", "lockins")
        apps("day", "Your day"); apps("clean", "Clean out"); apps("learned", "What it learned", "learned")
        apps("try", "Test the adhan and the lock", "try")
        apps("language", "Language", "language"); apps("reading", "Reading size", "reading"); apps("updates", "Updates", "updates")
        apps("data", "Your data", "data"); apps("setup", "Set up", "setup"); apps("suggest", "Suggestions", "feedback")
        apps("about", "About Zawiya", "about"); apps("level", "Level"); apps("pick-level", "Pick what fits you")
        apps("picked", "That’s it"); apps("more", "More in Zawiya")
        apps("apps", "Your apps", "tools")
    }

    /** Pages that come to the person by themselves, so no row leads to them. */
    val asked = listOf("pick-level", "picked")

    private val byId = rooms.associateBy { it.id }

    /** "adhkar morning", "guide wudu" and "semester/class/x" go where their first word goes. */
    fun of(room: String): Room? = byId[room.substringBefore(' ').substringBefore('/')]

    /** The names widgets, notifications and the stand open the app by, and the tab each is now. */
    val oldTabs: Map<String, Door> = mapOf("today" to Door.DAY, "zawiya" to Door.ZAWIYA, "phone" to Door.PHONE, "report" to Door.PHONE, "apps" to Door.APPS, "settings" to Door.APPS)

    /** Where a name leads. One nobody knows opens on the day. */
    fun lead(tab: String?): Door = oldTabs[tab] ?: Door.DAY
}
