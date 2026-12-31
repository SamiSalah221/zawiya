package com.samisalah.zawiya.ui

import android.view.Gravity
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Behind
import com.samisalah.zawiya.core.Closes
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Sizes
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.core.Style
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.guard.Updates

/** Behind My phone: how long it’s been used, the four things that close it, and the rest folded at the end. */
internal class MyPhoneDoor(private val a: MainActivity) {
    private val page get() = a.page
    private val closes = ClosesPage(a)
    private val phone = PhonePage(a)

    fun draw(): Unit = with(a) {
        val first = App.prefs.level == Stage.NEW.n
        val line = doorHead(Door.PHONE, "My phone", state())
        val rows = if (first) listOf("closes", "language", "reading", "rest", "usage", "closed", "ask") else Behind.phone - "usage"

        doorMiddle {
            if (first) {
                put(label("At prayer time", 15f, Night.gold, MEDIUM))
                put(label(atPrayer(), 25f, Night.text, BOLD), 1)
            } else if (inView("usage")) put(col {
                tag = "usage"; isClickable = true; isFocusable = true; background = press()
                val today = Engine.date().toString(); val used = Reports.build(App.store.used(today), App.store.sessions(today), App.prefs.feeds).totalSecs
                put(label("So far", 15f, Night.gold, MEDIUM))
                put(label(if (used < 60) "Nothing yet." else t("{0} today", Reports.dur(used)), 27f, Night.text, BOLD), 1)
                if (used >= 60) put(label("on your phone", 15.5f, Night.soft), 1)
                setOnClickListener { open("usage") }
            })
            put(col { rows.filter(::inView).forEach { row(it, first, true) } }, 16)
        }

        fold(Door.PHONE, if (first) "More, when you want it" else "Language, text size and more") {
            if (first) {
                line(null, R.drawable.ic_day, "My day, for tasks and classes") { goDoor(Door.DAY, from = Door.PHONE) }
                line(null, R.drawable.ic_adhkar, "Adhkar and extra prayers") { open("more") }
            }
            // what’s already above isn’t said twice, and More has its own row at the end
            (if (first) listOf("apps") + Behind.phoneFold else Behind.phoneFold).filter { it != "more" && (!first || it !in rows || !inView(it)) && inView(it) }.forEach { row(it, first, false) }
            put(small(t("Zawiya {0}. Nothing about you leaves this phone, except to what you connect yourself.", version()), Night), 14)
        }

        a.each = { state().let { if (line.text.toString() != it) line.text = it } }
    }

    /** Whether the phone is open now, and until when, by the same rules that close it. */
    private fun state(): String {
        if (!GuardService.running) return t("The prayer lock is off")
        return when (val l = Engine.lock()) {
            is Lock.Prayer -> t(Closing.untilThen())
            is Lock.Away -> t("Closed until you get there")
            is Lock.Focus -> t("Closed until {0}", Engine.hm(l.until))
            is Lock.Scroll -> t("Closed until {0}", Engine.hm(l.until))
            else -> a.levels.openUntil(App.now())?.let { t("Open until {0}", Engine.hm(it)) } ?: t("Open")
        }
    }

    private fun atPrayer(): String = when {
        !GuardService.running -> "The prayer lock is off"
        Engine.resting -> "Nothing closes for prayer"
        Closing.style == Style.FULL -> "It closes until you’ve prayed"
        Closing.style == Style.GENTLE -> t("It closes, then opens by itself after {0}", Reports.plural(Closes.minutes(App.prefs.gentleMin), "minute"))
        else -> "It only reminds you"
    }

    /** [up] is a row above the fold, where a page can be named for what it does. */
    private fun LinearLayout.row(room: String, first: Boolean, up: Boolean) {
        val p = App.prefs
        fun go(icon: Int, name: String, state: String = "") { line(room, icon, name, state) { a.open(room) } }
        fun on(x: Boolean) = if (x) "On" else "Off"
        when (room) {
            "usage" -> go(R.drawable.ic_phone, "Phone today")
            // the same page, named for what it does up here and for what it holds down there
            "closed" -> if (up && !first) go(R.drawable.ic_shut, "Close Reels and Shorts", on(p.reelsOff)) else go(R.drawable.ic_shut, "What stays closed")
            "ask" -> go(R.drawable.ic_phone, "Ask before I scroll", on(p.askOn))
            "apps" -> go(R.drawable.ic_apps, "Apps that stay open", (Apps.Tool.entries.mapNotNull { Apps.mine(a, it) } + p.extras).distinct().size.let { if (it == 0) "None" else Reports.plural(it, "app") })
            "closes" -> go(R.drawable.ic_lock, if (first) "How the phone closes" else "How it closes", closes.now())
            "language" -> go(R.drawable.ic_language, "Language", App.app.picked?.label ?: "")
            "reading" -> go(R.drawable.ic_adhkar, "Text size", Sizes.STEPS[p.arabicStep])
            // whether it’s on stays off this page, which anyone beside them can read
            "rest" -> go(R.drawable.ic_moon, "Days without prayer")
            "level" -> go(R.drawable.ic_zawiya, "Level", a.levels.now())
            "strict" -> go(R.drawable.ic_shut, "Strict mode", on(p.strict))
            "extras" -> go(R.drawable.ic_apps, "Others that may open", if (p.extras.isEmpty()) "None" else Say.number(p.extras.size))
            "try" -> go(R.drawable.ic_adhan, "Test the adhan and the lock")
            "data" -> go(R.drawable.ic_library, "Save a copy")
            "updates" -> go(R.drawable.ic_update, "Updates", Updates.ready(a)?.let { t("{0} is ready", it.name) } ?: "")
            "suggest" -> go(R.drawable.ic_pen, "Suggestions")
            "setup" -> a.todo().size.let { go(R.drawable.ic_gear, if (it == 0) "Set up" else "Finish setting up", if (it == 0) "" else t("{0} left", Reports.plural(it, "thing"))) }
            "about" -> go(R.drawable.ic_zawiya, "About Zawiya")
        }
    }

    // ---- where today went ----

    fun room(name: String): Boolean {
        when (name) { "usage" -> { a.wayOut(); phone.draw() }; else -> return false }
        return true
    }
}
