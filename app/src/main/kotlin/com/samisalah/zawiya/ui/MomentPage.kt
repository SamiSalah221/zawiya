package com.samisalah.zawiya.ui

import android.Manifest
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.HeartTexts
import com.samisalah.zawiya.core.Moments
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Heart

/** Dhikr through the day, and where all three of these are turned on. */
internal class MomentPage(private val a: MainActivity) {
    private val ink: Ink get() = Night

    /** The last rows of Worship in Add-ons. */
    fun worship(box: LinearLayout): Unit = with(a) {
        val p = App.prefs
        val from = box.childCount
        fun line() { if (box.childCount > from) box.put(rule(ink), 0, FILL, dp(1)) }
        if (p.shows("duas")) { line(); box.put(duas.item(44)) }
        if (p.shows("khutbah") && (p.fridayOn || p.khutbahs.isNotEmpty())) { line(); box.put(item("What stayed with you", "One line from each khutbah, back again midweek", ink, DoorIcon(this, R.drawable.ic_pen, POINTS[5].second, INK, 44)) { open("khutbah") }) }
        if (!p.shows("dhikr")) return@with
        line(); box.put(switch("Dhikr through the day", "One short dhikr at a time, without a sound. Never near a prayer or during a class", p.momentsOn) { on ->
            turn("dhikr", on) {
                Heart.moments(on, this); draw(true)
                if (on && !has(Manifest.permission.POST_NOTIFICATIONS)) allow(3, Manifest.permission.POST_NOTIFICATIONS) else if (on && p.placed) sheets.say(first())
            }
        })
        if (p.momentsOn) box.put(col {
            put(small("One every", ink)); put(pills(Moments.EVERY, p.momentsEvery, { t("{0} h", it) }) { p.momentsEvery = it; Beat.schedule(this@with); draw(true) }, 6)
            put(link("See which ones", ink) { open("dhikr") }, 4, WRAP); pad(0, 0, 0, dp(8))
        })
    }

    private fun first(): String = try { Heart.moment()?.let { t("The first one comes around {0}.", Engine.hm(it)) } ?: "The first one comes tomorrow." } catch (e: Exception) { "It’s on." }

    /** All of them, in the order they come around. */
    fun all(): Unit = with(a) {
        head("Dhikr through the day", "The ones that come around, each with its source. None of them is tied to a time or a place.")
        page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); HeartTexts.all.forEachIndexed { i, y -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(item(y.name, if (Say.meaning(y.en)) y.en else y.ar, ink) { open("dhikr ${y.id}") }) } }, 20)
    }
}
