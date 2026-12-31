package com.samisalah.zawiya.core

/** How tall the top of the closed phone is. All in the same unit, whichever it is. */
object Arch {
    /**
     * [room] is what's left of the screen once every word and button has its place, and below zero when nothing limits it.
     * The arch is [ideal] tall when there's room, gets smaller down to [least], and under that it goes and only a [bare] strip is left.
     */
    fun height(room: Int, ideal: Int, least: Int, bare: Int): Int = when {
        room < 0 || room >= maxOf(ideal, least) -> maxOf(ideal, least)
        room >= least -> room
        else -> bare
    }
}
