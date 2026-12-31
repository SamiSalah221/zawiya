package com.samisalah.zawiya.core

/**
 * What stands behind each of the three doors, as room names, in the order it’s shown. The screens are built from these lists, so a
 * page that’s on none of them shows up in the rules before it gets lost.
 */
object Behind {
    // the three short pages behind the first three tiles. Surahs are with the library and at the fountain
    val shelves = listOf("quran", "learn", "revise", "library", "khutbah")
    val tree = listOf("adhkar", "dhikr", "duas", "hearts")
    val fountain = listOf("guide wudu", "guide", "learn")

    val tiles = listOf("shelves", "tree", "fountain", "qibla")
    val prayFold = listOf("masjid", "iqamah", "times", "adhan", "at-masjid", "makeups", "prayers", "rest", "stand", "lights", "addons", "recited")

    val day = listOf("whole")
    val dayFold = listOf("calendars", "semester", "habits", "lock-ins", "day", "back", "nights", "clean", "learned")

    val phone = listOf("usage", "closed", "ask", "apps", "closes")
    val phoneFold = listOf("language", "reading", "level", "strict", "closed", "extras", "try", "data", "updates", "suggest", "setup", "about", "more")

    /** Pages that come to the person by themselves, so no row leads to them. */
    val asked = listOf("pick-level", "picked")

    fun of(door: Door): List<String> = when (door) {
        Door.PRAY -> tiles + prayFold + shelves + tree + fountain
        Door.DAY -> day + dayFold
        Door.PHONE -> phone + phoneFold
    }
}
