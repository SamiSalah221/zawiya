package com.samisalah.zawiya.ui

import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Fade
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Run
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Walk

/** The way into the guide from a list. The first time, the short cards for the first day come first. */
internal fun guideRow(a: MainActivity): View = a.item("Learn to pray", "Wudu and the prayer, step by step", Night, DoorIcon(a, R.drawable.ic_prayers, POINTS[1].second, INK, 44)) {
    a.open("guide")
    if (!App.prefs.guideFirst) a.open("guide first")
}

/** The guide's pages: `guide`, and `guide first`, `guide wudu`, `guide pray` or `guide pray maghrib`. */
internal class GuidePage(private val a: MainActivity) {
    private val ink: Ink get() = Night

    fun room(what: String): Boolean {
        if (what.isEmpty()) { list(); return true }
        val part = what.split(' ')
        val named = part.getOrNull(1)?.let { n -> Prayer.entries.firstOrNull { it.id == n } ?: return false }
        val now = App.now()
        // the prayer whose time it is, or the next one once that time is over
        val current = Engine.around(now).filter { it.adhan <= now }.maxByOrNull { it.adhan }?.takeIf { now < it.ends }
        // the prayer a `guide pray` is about. A page left open moves to it, unless they're in the middle
        val p = if (part[0] != "pray") null else named ?: current?.prayer ?: Engine.around(now).filter { it.adhan > now }.minByOrNull { it.adhan }?.prayer ?: Prayer.FAJR
        val who = App.prefs.guideWho
        val run = Walk.page?.takeIf { it.name == what && (p == null || it.prayer == p || Walk.recent(now)) } ?: when (part[0]) {
            "first" -> Run(what, Guide.first() + Guide.cards(who))
            "wudu" -> Run(what, Guide.cards(who) + Guide.wudu(Fade.Memory.read(App.prefs.guideFade).help(Guide.WHOLE_WUDU)))
            "pray" -> Run(what, Guide.prayer(p!!, Engine.travelling, App.prefs.guideNotYet), p)
            else -> return false
        }
        // a page drawn again can move on to another prayer. It keeps the colors it opened with
        Walk.page?.takeIf { it !== run && it.name == what }?.let { run.night = it.night }
        Walk.page = run
        if (part[0] == "first") App.prefs.guideFirst = true
        // only the prayer whose time it is can be asked about, and never on days without prayer
        val slot: Slot? = current?.takeIf { it.prayer == run.prayer && !Engine.resting }
        a.head(if (part[0] == "first") "Your first day" else "The prayer guide")
        a.cover(GuideView(a, run, slot, object : GuideView.Host {
            override fun leave() { Walk.page = null; a.cover(null); a.back() }
            override fun touched() = Walk.touch()
            override fun open(room: String) { Walk.page = null; a.cover(null); a.back(); a.open(room) }
        }))
        return true
    }

    private fun list(): Unit = with(a) {
        val p = App.prefs
        head("The prayer guide", "Wudu and the prayer, one step at a time. Stand the phone in front of you.")
        page.put(small("No scholar has read this yet.", ink), 8)
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            put(item("Your first day", "Short cards to start with", ink) { open("guide first") }); put(rule(ink), 0, FILL, dp(1))
            put(item("How to make wudu", "Washing before you pray", ink) { open("guide wudu") }); put(rule(ink), 0, FILL, dp(1))
            put(item("Walk me through a prayer", "The one whose time it is", ink) { open("guide pray") })
        }, 16)
        section("Any of the five")
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            Prayer.entries.forEachIndexed { i, x ->
                if (i > 0) put(rule(ink), 0, FILL, dp(1))
                put(item(x.label, t("{0} rakat", Guide.rakat(x, Engine.travelling)), ink) { open("guide pray ${x.id}") })
            }
        }, 10)
        section("The person in the pictures")
        page.put(pills(listOf("man", "woman"), p.guideWho.ifEmpty { "man" }, { if (it == "man") "A man" else "A woman" }) { p.guideWho = it; draw(true) }, 10)
        page.put(switch("Show which rakah it is", null, p.guideRakah) { p.guideRakah = it }, 16)
        if (p.guideFade.isNotEmpty()) page.put(link("Show everything again", ink) { p.guideFade = ""; draw(true) }, 6)
        Unit
    }
}
