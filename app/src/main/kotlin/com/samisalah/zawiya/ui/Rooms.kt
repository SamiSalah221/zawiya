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

/**
 * One quiet row: its icon or none, its name, and how it stands now at the end. [room] is the page it opens, which the tests go by.
 * With large text the state goes under the name.
 */
internal fun LinearLayout.line(room: String?, icon: Int, name: String, state: String = "", end: View? = null, tap: () -> Unit): View {
    val c = context; val under = c.big > 1.3f
    if (childCount > 0) put(View(c).apply { setBackgroundColor(Night.line) }, 0, FILL, c.dp(1))
    return put(c.row {
        tag = room; minimumHeight = c.dp(52); pad(0, c.dp(6), 0, c.dp(6)); isClickable = true; isFocusable = true; background = press()
        contentDescription = if (state.isEmpty()) tr(name) else t("{0}. {1}", tr(name), tr(state))
        if (icon != 0) put(c.icon(icon, Night.gold, 22), 0, c.dp(22), c.dp(22))
        put(c.col {
            put(c.label(name, 16.5f, Night.text, MEDIUM))
            if (under && state.isNotEmpty()) put(c.label(state, 14.5f, Night.soft), 1)
        }, if (icon != 0) 14 else 0, 0, WRAP, 1f)
        if (!under && state.isNotEmpty()) put(c.label(state, 14.5f, Night.soft) { gravity = Gravity.END; maxWidth = resources.displayMetrics.widthPixels * 2 / 5 }, 10, WRAP)
        if (end != null) put(end, 6, c.dp(48), c.dp(48))
        setOnClickListener { tap() }
    })
}
