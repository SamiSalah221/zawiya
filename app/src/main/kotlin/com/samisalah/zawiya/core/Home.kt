package com.samisalah.zawiya.core

/** Where the ways into the app lead, as plain rules. */
object Home {
    /** A tab, and the pages open on top of it. */
    data class Way(val door: Door, val rooms: List<String>)

    /**
     * Widgets, notifications, the stand and the shortcuts open the app by a [tab] name and maybe a [room]. A room goes under its own
     * tab, so back lands there. What the old settings tab held is on the Apps tab.
     */
    fun lead(tab: String?, room: String?): Way = when {
        room != null -> Way(Doors.of(room)?.door ?: Doors.lead(tab), listOf(room))
        else -> Way(Doors.lead(tab), emptyList())
    }
}
