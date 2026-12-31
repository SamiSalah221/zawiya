package com.samisalah.zawiya.ui

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.core.t

/** The short pages that gather the books, the remembrance and the learning, and the two pages that are also a tab. */
internal class Rooms(private val a: MainActivity) {
    private val page get() = a.page
    private val phone = PhoneTab(a)
    private val places = PlacePage(a)

    fun room(name: String): Boolean {
        if (name.startsWith("usage more")) { phone.more(name.substringAfterLast(' ')); return true }
        when (name) {
            "shelves" -> places.library(); "tree" -> places.tree(); "fountain" -> places.fountain()
            "usage" -> { a.wayOut(inset = 14); phone.draw() }
            "whole" -> { a.wayOut(inset = 14); a.dayPage.draw() }
            else -> return false
        }
        return true
    }

}

/** Whether this person’s level shows the page [room]. */
internal fun inView(room: String): Boolean = Doors.of(room)?.feature?.let(App.prefs::shows) ?: true
