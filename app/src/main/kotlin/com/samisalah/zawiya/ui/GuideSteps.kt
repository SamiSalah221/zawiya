package com.samisalah.zawiya.ui

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Move
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Reel
import com.samisalah.zawiya.core.Run
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Walk

/** All the steps of wudu or of a prayer as numbered picture cards. A tap opens that step on the whole screen, moving. */
internal class GuideSteps(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page

    /** [what] is "wudu", "pray" for the prayer whose time it is or the next, or a prayer’s id. */
    fun draw(what: String): Unit = with(a) {
        val now = App.now()
        val prayer = if (what == "wudu") null else Prayer.entries.firstOrNull { it.id == what }
            ?: Engine.around(now).filter { it.adhan <= now && now < it.ends }.maxByOrNull { it.adhan }?.prayer
            ?: Engine.around(now).filter { it.adhan > now }.minByOrNull { it.adhan }?.prayer ?: Prayer.FAJR
        val name = if (prayer == null) "wudu" else "pray ${prayer.id}"
        fun moves() = if (prayer == null) Guide.cards(App.prefs.guideWho) + Guide.wudu() else Guide.prayer(prayer, Engine.travelling, App.prefs.guideNotYet)
        head(if (prayer == null) "How to make wudu" else t(prayer.label), "Tap a step to see it done.")
        page.put(small("No scholar has read this yet.", ink), 8)
        fun walk(at: Int) { Walk.page = Run(name, moves(), prayer).apply { this.at = at }; open("guide $name") }
        page.put(label("Walk me through it", 18f, Hours.INK, BOLD) {
            gravity = Gravity.CENTER; minHeight = dp(60); background = box(Hours.GOLD, 0, 30); setPadding(dp(18), dp(10), dp(18), dp(10))
            isClickable = true; isFocusable = true; foreground = wash(30); setOnClickListener { Walk.page = null; open("guide $name") }
        }, 14)
        val all = moves()
        val shown = all.withIndex().filter { prayer != null || it.value.step in Guide.WUDU }
        val across = if (big > 1.3f) 1 else 2
        var n = 0
        // a new rakah starts a row of its own
        val parts = ArrayList<ArrayList<IndexedValue<Move>>>()
        for (x in shown) { if (parts.isEmpty() || (x.value.rakah > 0 && x.value.rakah != parts.last().last().value.rakah)) parts.add(ArrayList()); parts.last().add(x) }
        for (part in parts) {
            val first = part.first().value
            if (first.rakah > 0) page.put(label(t("Rakah {0} of {1}", first.rakah, first.of), 17f, ink.text, BOLD).apply { isAccessibilityHeading = true }, 18)
            for (some in part.chunked(across)) {
                if (some.size < across) some.forEach { (at, m) -> page.put(step(m, ++n, wide = true) { walk(at) }, 10) }
                else page.put(row {
                    gravity = Gravity.TOP; isBaselineAligned = false
                    some.forEachIndexed { i, (at, m) -> put(step(m, ++n) { walk(at) }, if (i == 0) 0 else 10, 0, FILL, 1f) }
                }, 10)
            }
        }
    }

    private fun step(m: Move, n: Int, wide: Boolean = false, tap: () -> Unit): View = with(a) {
        col {
            if (wide) { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            background = rounded(Hours.CARD); clipToOutline = true; isClickable = true; isFocusable = true; foreground = wash()
            contentDescription = t("{0}. {1}", Say.number(n), t(m.title))
            val woman = when (m.step) { "clothes-women" -> true; "clothes-men" -> false; else -> App.prefs.guideWho == "woman" }
            put(GuideFigure(this@with, m.step, woman, sitting = m.rakah == 3, reel = Reel().apply { done = true }, ink = Skin.SHUT_DAY, still = true).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS; held = 0f
            }, 0, if (wide) 0 else FILL, dp(130), if (wide) 1f else 0f)
            put(row {
                gravity = Gravity.TOP; pad(dp(10), dp(8), dp(10), dp(10))
                put(label(Say.number(n), 14f, WHITE, BOLD) { gravity = Gravity.CENTER; minWidth = dp(26); minHeight = dp(26); background = box(0xFF17505F.toInt(), 0, 13) }, 0, WRAP)
                put(onCream(m.title, 15.5f), 8, 0, WRAP, 1f)
            }, 0, if (wide) 0 else FILL, WRAP, if (wide) 1f else 0f)
            setOnClickListener { tap() }
        }
    }
}
