package com.samisalah.zawiya.ui

import android.Manifest
import android.graphics.Color
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Band
import com.samisalah.zawiya.core.Kept
import com.samisalah.zawiya.core.Khutbah
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Heart
import java.time.LocalDate

/** One line from each khutbah. It's asked for once, comes back once, and nothing about it is counted. */
internal class KhutbahPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private val today: LocalDate get() = Engine.currentDay()

    /** On the day: the question beside Friday's prayer, or the line coming back midweek in the present part of the day. */
    fun now(box: LinearLayout, b: Band, cur: Boolean, i: Ink) {
        val quiet = Ink(i.bg, i.panel, i.soft, i.soft, i.line, i.edge, i.accent, i.onAccent, i.gold)
        fun card(f: LinearLayout.() -> Unit) = box.put(a.col { background = a.box(Color.TRANSPARENT, i.edge, 16); pad(a.dp(14), a.dp(12), a.dp(14), a.dp(6)); f() }, 11)
        if (b == Band.DHUHR && Heart.asks()) card {
            val f = today
            put(a.label("What stayed with you from the khutbah?", 16f, i.text, MEDIUM))
            put(a.row { put(a.link("Write a line", i) { write(f) }, 0, WRAP); put(a.link("Not this week", quiet) { App.prefs.khutbahSkip = f.toString(); a.draw(true); s.say("That’s fine. It won’t ask again this week.", "Undo") { App.prefs.khutbahSkip = ""; a.draw(true) } }, 24, WRAP) }, 2)
        }
        if (cur) Heart.back()?.let { x -> card {
            put(a.label("From Friday’s khutbah", 14f, i.soft, MEDIUM)); put(a.label(x.text, 17f, i.text, MEDIUM), 3)
            put(a.row { put(a.link("Did it", i) { answer(x, "did", "May Allah accept it.") }, 0, WRAP); put(a.link("Not yet", i) { answer(x, "not", "That’s alright. It’s kept with the others.") }, 24, WRAP) }, 2)
        } }
    }

    private fun answer(x: Kept, how: String, said: String) {
        fun set(b: String) { App.prefs.khutbahs = App.prefs.khutbahs.map { if (it.friday == x.friday) it.copy(back = b) else it }; a.draw(true) }
        set(how); s.say(said, "Undo") { set("") }
    }

    fun room(): Unit = with(a) {
        val p = App.prefs; val all = p.khutbahs.sortedByDescending { it.friday }; val f = Khutbah.friday(today)
        head("What stayed with you", "One line from each khutbah. Midweek it comes back once, in your own words.")
        if (all.none { it.friday == f }) page.put(button(t("Write one for {0}", Say.long(f)), ink, all.isEmpty()) { write(f) }, 22)
        if (all.isNotEmpty()) page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            all.forEachIndexed { i, x -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(item(x.text, if (x.friday.year == today.year) Say.long(x.friday) else Say.full(x.friday), ink) { write(x.friday) }) }
        }, 16)
        page.put(switch("Remind me midweek", "One quiet notification on Tuesday evening. Your words aren’t in it", p.khutbahTell) { on -> turn("khutbah", on) { p.khutbahTell = on; if (on) told(); Beat.schedule(this) } }, 20)
        page.put(small(if (p.fridayOn) "It asks on your day after Jumu’ah, and never twice in a week." else "It isn’t asking now, because Friday extras are off under Add-ons.", ink), 10)
    }

    /** A notification needs Android's yes. */
    private fun told() { if (!a.has(Manifest.permission.POST_NOTIFICATIONS)) a.allow(3, Manifest.permission.POST_NOTIFICATIONS) }

    private fun write(f: LocalDate) {
        val was = App.prefs.khutbahs; val x = was.firstOrNull { it.friday == f }; val line = a.field(x?.text ?: "", "One line is enough", ink, 2)
        s.show {
            put(a.title("What stayed with you from the khutbah?", ink, 22f), 18); put(a.small(Say.long(f), ink), 5); put(line, 14)
            put(a.button("Keep it", ink, true) {
                val w = line.text.toString().replace('\n', ' ').trim().take(300); if (w.isEmpty()) { line.error = t("Write a line first"); return@button }
                App.prefs.khutbahs = Khutbah.put(was, f, w); s.close(); Beat.schedule(a); a.draw(true); s.say(if (x == null) "Kept. It comes back to you midweek." else "Saved.")
            }, 20)
            if (x != null) put(a.button("Remove it", ink, false) { App.prefs.khutbahs = Khutbah.put(was, f, ""); s.close(); a.draw(true); s.say("Removed.", "Undo") { App.prefs.khutbahs = was; a.draw(true) } }, 10)
            put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }
}
