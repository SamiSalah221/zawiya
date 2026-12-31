package com.samisalah.zawiya.core

/** One short group on the page of everything: the door it's behind, its name, and what's in it, by the ids in [Find.all]. */
data class Group(val door: Door, val name: String, val ids: List<String>)

/** Everything Zawiya does, under the three doors, in the order the doors themselves show it (core/Behind.kt). */
object Everything {
    val groups: List<Group> = listOf(
        Group(Door.PRAY, "Read and look up", listOf("shelves", "quran", "learn", "hifz", "library", "khutbah")),
        Group(Door.PRAY, "Dhikr and dua", listOf("tree", "adhkar", "morning", "evening", "bedtime", "after", "dhikr", "duas", "hearts")),
        Group(Door.PRAY, "Learning to pray", listOf("fountain", "wudu", "guide", "qibla")),
        Group(Door.PRAY, "Times and masjid", listOf("masjid", "iqamah", "times", "method", "hijri", "adhan", "before", "atmasjid")),
        Group(Door.PRAY, "Your prayers", listOf("makeups", "prayers", "rest", "travel", "sunnah", "friday", "ramadan", "wuducheck")),
        Group(Door.PRAY, "Around prayer", listOf("stand", "lights", "addons", "recited")),
        Group(Door.DAY, "Your tasks", listOf("whole", "tasks", "add", "focus")),
        Group(Door.DAY, "Calendars and school", listOf("calendars", "semester")),
        Group(Door.DAY, "Habits and places", listOf("habits", "lockins")),
        Group(Door.DAY, "Sleep and looking back", listOf("yourday", "sleep", "lookback", "nights", "clean", "learned")),
        Group(Door.PHONE, "So far", listOf("report")),
        Group(Door.PHONE, "What stays closed", listOf("closed", "reels", "sites", "gaze", "ask")),
        Group(Door.PHONE, "At prayer time", listOf("apps", "closes", "strict", "extras", "try")),
        Group(Door.PHONE, "Reading and language", listOf("language", "reading", "spell", "look", "level")),
        Group(Door.PHONE, "Looking after Zawiya", listOf("data", "updates", "suggest", "setup", "about", "more")),
    )
}
