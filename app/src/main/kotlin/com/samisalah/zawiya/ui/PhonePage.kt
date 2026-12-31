package com.samisalah.zawiya.ui

import android.view.Gravity
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Parts
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import org.json.JSONObject
import java.time.LocalDate

/** Where the phone took his day, in the same eight parts the rest of it is kept in. */
internal class PhonePage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private var back = 0L

    fun draw(): Unit = with(a) {
        val now = Engine.date(); val d = now.minusDays(back); val day = d.toString()
        val r = Reports.build(App.store.used(day), App.store.sessions(day), App.prefs.feeds); val (secs, lost) = App.store.parts(day)
        page.put(row {
            put(title(if (back == 0L) "Phone today" else if (back == 1L) "Yesterday" else Say.long(d), ink, 27f), 0, 0, WRAP, 1f)
            fun arrow(i: Int, what: String, on: Boolean, by: Long) = put(row { gravity = Gravity.CENTER; contentDescription = t(what); alpha = if (on) 1f else .3f; if (on) { isClickable = true; isFocusable = true; background = press(); setOnClickListener { back += by; draw() } }; put(icon(i, ink.text, 20), 0, dp(20), dp(20)) }, 0, dp(48), dp(48))
            arrow(R.drawable.ic_back, "Day before", d.isAfter(Engine.date(App.prefs.startedAt)), 1); arrow(R.drawable.ic_next, "Day after", back > 0, -1)
        })
        page.put(label(if (r.totalSecs < 60) "Nothing yet." else t("{0} on it, {1}.", Reports.dur(r.totalSecs), if (r.lostSecs < 60) "none of it lost to scrolling" else t("{0} lost to scrolling", Reports.dur(r.lostSecs))), 17f, ink.soft), 4)
        val hot = secs.indices.filter { secs[it] >= 60 && lost[it] * 2 > secs[it] }.toSet()
        page.put(PhoneStar(this, Parts.NAMES, secs, hot), 14)
        if (hot.isNotEmpty()) page.put(small("Coral means more than half was scrolling.", ink).apply { gravity = Gravity.CENTER }, 4)
        if (r.lostSecs >= 60) {
            val worst = lost.indices.maxBy { lost[it] }
            page.put(card(ink) {
                put(label(t("Most of the scrolling was {0}.", Parts.WHEN[worst]), 18f, ink.text, BOLD))
                val could = com.samisalah.zawiya.core.Reports.instead(r.lostSecs, Engine.makeUpsOn())
                if (could.isNotEmpty()) { put(small("That time could have been any one of these:", ink), 6); could.forEach { put(label(it, 16f, ink.gold, MEDIUM), 8) } }
            }, 20)
        }
        rows("Who you texted", r.people.map { it.name to t("{0}, {1}", Reports.plural(it.times, "time"), Reports.dur(it.secs)) })
        rows("What you said it was for", r.kinds.map { (k, s) -> k.label to if (s == 0) "Phone closed" else Reports.dur(s) })
        rows("Apps", r.apps.filter { it.second >= 60 }.take(12).map { (p, s) -> appName(this, p) to Reports.dur(s) })
        val ex = App.store.exits(day); if (ex > 0) page.put(small(t("You used the emergency exit {0}.", Reports.plural(ex, "time")), ink), 18)
        if (App.prefs.unloadAt != 0L) page.put(link("Copy this day for Unload", ink) { copyDay(d) }, 18, WRAP)
    }

    private fun rows(name: String, all: List<Pair<String, String>>): Unit = with(a) {
        if (all.isEmpty()) return@with
        section(name)
        page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); all.forEachIndexed { i, (x, y) -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(row { minimumHeight = dp(52); put(label(x, 16f, ink.text), 0, 0, WRAP, 1f); put(label(y, 15f, ink.soft) { gravity = Gravity.END; maxWidth = resources.displayMetrics.widthPixels / 2 }, 12, WRAP) }) } }, 10)
    }

    private fun copyDay(d: LocalDate) = a.copy("Zawiya prayer log\n" + JSONObject().put(d.toString(), Engine.unloadDay(d)).toString(1), "Copied. Paste it into Unload’s brain dump.")
}
