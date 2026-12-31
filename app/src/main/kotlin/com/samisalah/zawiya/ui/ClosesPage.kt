package com.samisalah.zawiya.ui

import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Closes
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Style
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.GuardService

/** How the phone closes for prayer, and what he says once he's prayed. */
internal class ClosesPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets

    /** The one that's on, in a few words. */
    fun now(): String = when (Closing.style) {
        Style.FULL -> "Closed until you’ve prayed"
        Style.GENTLE -> t("Opens by itself after {0}", Reports.plural(Closes.minutes(App.prefs.gentleMin), "minute"))
        Style.REMIND -> "Only a reminder"
    }

    private fun set(to: Style, minutes: Int = App.prefs.gentleMin) {
        val r = Closing.set(to, minutes); a.draw(true)
        if (r == Closing.Said.NO) s.say("Turn strict mode off first, then make this easier.") else if (r == Closing.Said.NEXT) s.say("It starts with the next prayer.")
    }

    private fun LinearLayout.pick(pic: Pic, title: String, sub: String, on: Boolean, tap: () -> Unit) = put(a.item(title, sub, ink, a.rowTile(pic), a.row {
        put(TickView(a, ink.gold, ink.edge, on, true).apply { isClickable = false; isFocusable = false }, 0, a.dp(44), a.dp(44))
    }) { if (!on) tap() }.apply { isSelected = on })

    private fun box(f: LinearLayout.() -> Unit) = page.put(a.card(ink) { pad(a.dp(18), a.dp(4), a.dp(12), a.dp(4)); f() }, 14)
    private fun LinearLayout.line() = put(a.rule(ink), 0, FILL, a.dp(1))

    fun draw(): Unit = with(a) {
        val p = App.prefs; val on = Closing.style
        head("How the phone closes", "When it’s time to pray. Calls and the emergency exit work in all of them.")
        box {
            pick(Pic.LOCK, "Full", "It stays closed until you’ve prayed", on == Style.FULL) { set(Style.FULL) }; line()
            pick(Pic.TIMER, "Gentle", "It closes when it’s time, and opens by itself after a while", on == Style.GENTLE) { set(Style.GENTLE) }; line()
            pick(Pic.ADHAN, "Only remind me", "It never closes for prayer. You get a notification", on == Style.REMIND) { set(Style.REMIND) }
        }
        if (p.strict && on != Style.FULL) page.put(small("Strict mode is on, so this can only get stricter.", ink), 10)
        else if (p.strict) page.put(small("Strict mode is on, so it stays full.", ink), 10)
        if (on == Style.GENTLE) {
            section("Opens by itself after")
            page.put(pills(Closes.MINUTES, Closes.minutes(p.gentleMin), { t("{0} min", it) }) { set(Style.GENTLE, it) }, 10)
            page.put(small("It counts from when you first see the closed screen, and it always opens when that prayer’s time ends. It won’t close again for the same prayer. A quiet notification says it’s still waiting.", ink), 10)
            page.put(small("If you say you’re going to the masjid, it closes before iqamah for that long at most.", ink), 8)
        }
        // nobody new to Islam is asked to swear, so there is nothing to pick
        if (on != Style.REMIND && p.level != 1) {
            section("What you say when you’ve prayed", "And when GPS can’t tell that you’re at the masjid. You hold it for three seconds either way.")
            fun say(wallahi: Boolean) { p.wallahi = wallahi; GuardService.poke(); draw(true) }
            box {
                pick(Pic.DUAS, t("Wallahi, I have prayed {0}", "Asr"), "Swearing by Allah", p.wallahi) { say(true) }; line()
                pick(Pic.VOICE, t("I have prayed {0}", "Asr"), "Plain words", !p.wallahi) { say(false) }
            }
            page.put(small("Scholars warn against swearing by Allah often, and the plain words are enough.", ink), 10)
        }
        page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); put(item("Test the adhan and the lock", "Close the phone for 10 seconds, and hear the adhan", ink, mini(Pic.LOUD, 44)) { open("try") }.apply { tag = "try" }) }, 26)
    }
}
