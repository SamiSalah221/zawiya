package com.samisalah.zawiya.core

/** One short group on the page of everything: the tab it's under, its name, and what's in it, by the ids in [Find.all]. */
data class Group(val door: Door, val name: String, val ids: List<String>)

/** Everything Zawiya does, under the four tabs, in the order of the bar. */
object Everything {
    val groups: List<Group> = listOf(
        Group(Door.DAY, "Your tasks", listOf("whole", "tasks", "add", "focus")),
        Group(Door.ZAWIYA, "Read and look up", listOf("shelves", "quran", "learn", "hifz", "library", "khutbah")),
        Group(Door.ZAWIYA, "Dhikr and dua", listOf("tree", "adhkar", "morning", "evening", "bedtime", "after", "dhikr", "duas", "hearts")),
        Group(Door.ZAWIYA, "Learning to pray", listOf("fountain", "wudu", "guide", "qibla")),
        Group(Door.ZAWIYA, "Your prayers", listOf("times", "method", "prayers", "makeups", "recited")),
        Group(Door.ZAWIYA, "Habits and looking back", listOf("habits", "lookback", "nights")),
        Group(Door.PHONE, "So far", listOf("report")),
        Group(Door.PHONE, "What stays closed", listOf("closed", "reels", "sites", "gaze", "ask")),
        Group(Door.PHONE, "At prayer time", listOf("closes", "strict", "extras")),
        Group(Door.APPS, "At prayer time", listOf("apps", "try")),
        Group(Door.APPS, "Times and masjid", listOf("masjid", "iqamah", "hijri", "adhan", "before", "atmasjid", "rest", "travel")),
        Group(Door.APPS, "Around prayer", listOf("stand", "lights", "addons", "wuducheck", "sunnah", "friday", "ramadan")),
        Group(Door.APPS, "Calendars and school", listOf("calendars", "semester")),
        Group(Door.APPS, "Your day and places", listOf("yourday", "sleep", "lockins", "clean", "learned")),
        Group(Door.APPS, "Reading and language", listOf("language", "reading", "spell", "look", "level")),
        Group(Door.APPS, "Looking after Zawiya", listOf("data", "updates", "suggest", "setup", "about", "more")),
    )
}
