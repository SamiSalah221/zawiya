package com.samisalah.zawiya.ui

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Behind
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.Engine
import java.time.LocalDate

/** The short pages that gather the books, the remembrance and the learning, and the two pages that are also a tab. */
internal class Rooms(private val a: MainActivity) {
    private val page get() = a.page
    private val phone = PhoneTab(a)
    private val today: LocalDate get() = Engine.currentDay()

    fun room(name: String): Boolean {
        if (name.startsWith("usage more")) { phone.more(name.substringAfterLast(' ')); return true }
        when (name) {
            "shelves" -> shelves(); "tree" -> tree(); "fountain" -> fountain()
            "usage" -> { a.wayOut(inset = 14); phone.draw() }
            "whole" -> { a.wayOut(inset = 14); a.dayPage.draw() }
            else -> return false
        }
        return true
    }

    private fun there(room: String) = inView(room)

    private fun shelves(): Unit = with(a) {
        head("Library")
        val p = App.prefs; val (read, goal) = Engine.pagesToday(today)
        page.put(col {
            Behind.shelves.filter(::there).forEach { x ->
                when (x) {
                    "quran" -> line(x, R.drawable.ic_quran, "Quran", if (read < goal && !Engine.resting) t("{0} today", Reports.plural(goal - read, "page")) else "") { open(x) }
                    "learn" -> line(x, R.drawable.ic_quran, "Al-Fatihah and short surahs") { open(x) }
                    "revise" -> Engine.revise(today).let { r -> line(x, R.drawable.ic_again, "What you carry", if (r.isNotEmpty()) com.samisalah.zawiya.core.Juz.label(r) else "") { open(x) } }
                    "library" -> line(x, R.drawable.ic_library, "Where each thing is from") { open(x) }
                    "khutbah" -> line(x, R.drawable.ic_pen, "What stayed with you") { open(x) }
                }
            }
        }, 14)
        // one saying for the day
        val q = Texts.daily[Math.floorMod(today.toEpochDay(), Texts.daily.size.toLong()).toInt()]
        page.put(View(this).apply { setBackgroundColor(Night.line) }, 24, FILL, dp(1))
        page.put(col { saying(q, Night) }, 20)
    }

    private fun tree(): Unit = with(a) {
        head("The tree")
        val p = App.prefs
        page.put(col {
            // what fits this hour, first
            adhkarNow(App.now())?.let { (room, name) -> line(room, R.drawable.ic_adhkar, name, "Now") { open(room) } }
            Behind.tree.filter(::there).forEach { x ->
                when (x) {
                    "adhkar" -> line(x, R.drawable.ic_adhkar, "Adhkar") { open(x) }
                    "dhikr" -> line(x, R.drawable.ic_again, "Dhikr through the day", if (p.momentsOn) "On" else "") { open(x) }
                    "duas" -> com.samisalah.zawiya.core.Duas.on(p.duas, today).let { on ->
                        line(x, R.drawable.ic_heart, "The dua list", if (on.isEmpty()) "" else on.take(2).joinToString(", ") { it.name } + if (on.size > 2) t(", and {0} more", on.size - 2) else "") { open(x) }
                    }
                    "hearts" -> line(x, R.drawable.ic_heart, "For how you feel") { open(x) }
                }
            }
        }, 14)
    }

    private fun fountain(): Unit = with(a) {
        head("Fountain")
        page.put(col {
            Behind.fountain.filter(::there).forEach { x ->
                when (x) {
                    "guide wudu" -> line(x, R.drawable.ic_prayers, "How to make wudu") { open(x) }
                    // the first time, the short cards for the first day come first
                    "guide" -> line(x, R.drawable.ic_prayers, "Learn to pray") { open("guide"); if (!App.prefs.guideFirst) open("guide first") }
                    "learn" -> line(x, R.drawable.ic_quran, "Al-Fatihah and short surahs") { open(x) }
                }
            }
        }, 14)
    }

    /** The adhkar that fit this hour and aren’t done, as the room to open and its name. */
    private fun adhkarNow(now: Long): Pair<String, String>? {
        val p = App.prefs
        if (p.adhkar != "zawiya" || !p.shows("adhkar")) return null
        val sh = Engine.shape(today); val kept = App.store.kept(today.toString()); val x = sh.slots
        val after = if (p.shows("after")) AfterPrayer.waiting(now)?.slot?.prayer else null
        return when {
            after != null -> "adhkar after ${after.id}" to t("Adhkar after {0}", after.label)
            p.shows("sleep") && Engine.windingDown(now) && "adhkar-pm" !in kept -> "adhkar sleep" to "Bedtime adhkar"
            now in x[0].adhan until sh.duha.s && "adhkar-am" !in kept -> "adhkar morning" to "Morning adhkar"
            now >= x[2].adhan && now < x[3].adhan && "dua-asr" !in kept -> "adhkar evening" to "Evening adhkar"
            else -> null
        }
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
