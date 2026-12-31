package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hijri
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Juz
import com.samisalah.zawiya.core.Khatmah
import com.samisalah.zawiya.core.Mushaf
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Engine
import java.time.LocalDate
import java.util.Locale

/** Quran: the book open at their page, one button for a page read, and picture cards for the rest. */
internal class QuranPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private fun c(i: Int) = POINTS[i].second

    fun draw(): Unit = with(a) {
        val p = App.prefs; val at = p.quran("page").toIntOrNull() ?: 0; val d = Engine.currentDay(); val (read, goal) = Engine.pagesToday(d)
        page.pad(dp(16), dp(18), dp(16), dp(48))
        head("Quran", if (at == 0) "Give it the page you’re on, and it keeps your place." else "")
        if (at > 0) page.put(arabic(Mushaf.surah(at), ink.gold, 30f), 10)
        book(at, read, goal)
        if (at == 0) page.put(big("Set my page") { place() }, 12)
        else {
            page.put(big("I read a page") { readOn(1, read, goal) }, 12)
            page.put(row {
                listOf(-1, 2, 5, 10).forEachIndexed { i, n -> put(label(if (n < 0) "\u22121" else "+$n", 16f, ink.text, MEDIUM) {
                    gravity = Gravity.CENTER; minHeight = dp(48); isClickable = true; isFocusable = true; background = box(0, ink.edge, 24)
                    contentDescription = if (n < 0) t("One page back") else t("Read {0}", Reports.plural(n, "page"))
                    setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); s.hush(); /* its Undo would take these back too */ if (Engine.readPages(n)) s.say("You finished the Quran. Alhamdulillah. Back to page 1.") else if (n > 0 && read < goal && read + n >= goal) s.say("That’s today’s pages."); draw(true) }
                }, if (i == 0) 0 else 8, 0, WRAP, 1f) }
            }, 10)
            val by = runCatching { LocalDate.parse(p.quran("by")) }.getOrNull(); val per = by?.let { Khatmah.perDay(at, d, it) }
            page.put(label(t("Page {0} of {1}{2}", at, Khatmah.PAGES, p.quran("pos").let { if (it.isEmpty()) "" else t(", at {0}", it) }), 15f, ink.text, MEDIUM), 14)
            page.put(Bar(this, at / Khatmah.PAGES.toFloat()), 8, FILL, dp(6))
            page.put(label(t("{0} of {1} today", read, Reports.plural(goal, "page")) + when { by == null -> ""; per == null -> t(". That finish date has passed"); else -> t(". Finishes {0}, about {1} after each prayer", Say.short(by), Math.ceil(goal / 5.0).toInt()) }, 14f, ink.soft), 8)
        }
        val rev = Engine.revise(d); val held = Juz.carried(p.quran("juz"))
        page.cards(3, listOf(
            Card("Short surahs", Pic.VOICE, tag = "learn") { open("learn") },
            Card("What you carry", Pic.BAG, if (rev.isNotEmpty()) t("Today: {0}", Juz.label(rev)) else if (held > 0) t("{0} juz", held) else "", tag = "revise") { open("revise") },
            Card("For how you feel", Pic.HEART, tag = "hearts") { open("hearts") },
        ), 16)
        page.cards(2, listOf(
            Card("Finish by a date", Pic.CALMOON, p.quran("by").let { x -> if (x.isEmpty()) t("Or keep {0} a day", Reports.plural(goal, "page")) else Say.full(LocalDate.parse(x)) }) { finishBy() },
            Card("Change my place", Pic.PIN, "Page, surah and ayah") { place() },
            Card("Memorizing", Pic.READ, listOf(p.quran("hifz"), p.quran("amount")).filter { it.isNotEmpty() }.joinToString(t(", ")) { t(it) }.ifEmpty { "New ayat after Fajr, the hour teachers kept for it" }) { memorizing() },
        ), 10)
        page.put(button(t("Open {0}", Apps.mine(this, Apps.Tool.QURAN)?.let { x -> appName(this, x) } ?: "your Quran app"), ink, false) {
            val i = Apps.intent(this, Apps.Tool.QURAN); if (i == null) { open("apps"); s.say("Say which app is your Quran first.") } else startActivity(i)
        }, 16)
        page.put(col { saying(Texts.refresh, ink) }, 26)
    }

    private fun big(words: String, tap: () -> Unit) = a.label(words, 18f, Hours.INK, BOLD) {
        gravity = Gravity.CENTER; minHeight = a.dp(60); background = a.box(Hours.GOLD, 0, 30); setPadding(a.dp(18), a.dp(10), a.dp(18), a.dp(10))
        isClickable = true; isFocusable = true; foreground = a.wash(30); setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONFIRM); tap() }
    }

    private fun readOn(n: Int, read: Int, goal: Int) {
        val day = Engine.currentDay(); val was = listOf("page", "pos", "read").map { it to App.prefs.quran(it) }; val tick = App.store.kept(day.toString())["tilawah"]
        val done = Engine.readPages(n)
        a.draw(true)
        s.say(if (done) "You finished the Quran. Alhamdulillah. Back to page 1." else if (read < goal && read + n >= goal) "That’s today’s pages." else t("Read {0}", Reports.plural(n, "page")), "Undo") {
            was.forEach { (k, v) -> App.prefs.setQuran(k, v) }; Engine.keep(day, "tilawah", tick); a.draw(true)
        }
    }

    /** The book on its stand, with the page they’re on and today’s pages written on it. With large text they go under it. */
    private fun book(at: Int, read: Int, goal: Int) = with(a) {
        val inside = big <= 1.3f
        fun side(what: String, figure: String) = col {
            gravity = Gravity.CENTER_HORIZONTAL
            // the same cream as the page of the book it’s written on
            if (inside) setBackgroundColor(0xFFFFF6E6.toInt())
            val color = if (inside) Hours.INK else ink.text
            put(label(what, 15f, if (inside) Hours.CARD_SOFT else ink.soft, MEDIUM) { gravity = Gravity.CENTER })
            if (figure.isNotEmpty()) put(label(figure, 32f, color, BOLD) { gravity = Gravity.CENTER; if (inside) snug() })
        }
        val words = if (at == 0) listOf(side("Where are you?", "")) else listOf(side("Page", Say.number(at)), side("Today", t("{0} of {1}", read, goal)))
        page.put(FrameLayout(this).apply {
            addView(BookArt(this@with), FrameLayout.LayoutParams(FILL, dp(210)))
            if (inside) addView(row {
                words.forEach { put(it, 0, 0, WRAP, 1f) }
                setPadding(dp(46), dp(30), dp(46), 0); gravity = Gravity.TOP
            }, FrameLayout.LayoutParams(minOf(resources.displayMetrics.widthPixels - dp(32), dp(360)), dp(150), Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(20) })
        }, 12)
        if (!inside) page.put(row { words.forEach { put(it, 0, 0, WRAP, 1f) } }, 8)
    }

    private fun place() = edit("Where are you?", "page" to "Madani page, 1 to 604", "pos" to "Surah and ayah, like 2:142")

    fun memorizing() = edit("Memorizing", "hifz" to "Where you are, like 67:1", "amount" to "New each day, like 5 lines")

    fun edit(t: String, vararg fields: Pair<String, String>) = s.show {
        put(a.title(t, ink, 22f), 18)
        val v = fields.map { (k, hint) -> val over = a.label(hint, 15f, ink.soft, MEDIUM); put(over, 16); k to a.field(App.prefs.quran(k), "").apply { id = android.view.View.generateViewId(); over.labelFor = id; if (k == "page") inputType = InputType.TYPE_CLASS_NUMBER }.also { put(it, 6) } }
        put(a.button("Save", ink, true) { v.forEach { (k, f) -> val x = f.text.toString().trim(); App.prefs.setQuran(k, if (k == "page") x.toIntOrNull()?.coerceIn(1, Khatmah.PAGES)?.toString() ?: "" else x) }; s.hush(); s.close(); a.draw(true) }, 22)
        put(a.button("Cancel", ink, false) { s.close() }, 10)
    }

    private fun finishBy() {
        val d = Engine.currentDay(); fun set(x: LocalDate?) { App.prefs.setQuran("by", x?.toString() ?: ""); a.draw(true) }
        val h = Hijri.of(d, App.prefs.hijriShift); val end = (0L..400L).map { d.plusDays(it) }.first { x -> Hijri.of(x, App.prefs.hijriShift).let { it.m == 10 && it.d == 1 } }.minusDays(1)
        val at = App.prefs.quran("page").toIntOrNull() ?: 1; fun pace(x: LocalDate) = Khatmah.perDay(at, d, x)?.let { t("{0} pages a day", String.format(Locale.US, "%.1f", it)) } ?: ""
        s.list("Finish by when?", rows = listOf(
            Sheets.Row(if (h.ramadan) "The end of this Ramadan" else "The end of next Ramadan", pace(end), R.drawable.ic_moon, c(7), Pic.LANTERN) { set(end) }, Sheets.Row("In 30 days", pace(d.plusDays(30)), R.drawable.ic_calendar, c(1)) { set(d.plusDays(30)) }, Sheets.Row("In 3 months", pace(d.plusMonths(3)), R.drawable.ic_calendar, c(3), Pic.TERM) { set(d.plusMonths(3)) },
            Sheets.Row("Another date", "", R.drawable.ic_calendar, c(4), Pic.CALMOON) { val x = d.plusDays(60); DatePickerDialog(a, picker(), { _, y, m, n -> set(LocalDate.of(y, m + 1, n)) }, x.year, x.monthValue - 1, x.dayOfMonth).show() },
            Sheets.Row("No date, just steady", "Choose how many pages a day", R.drawable.ic_check, c(0), Pic.STEPS) { var n = (App.prefs.quran("goal").toIntOrNull() ?: 2)
                s.show { put(a.title("Pages a day", ink, 22f), 18); val b = a.col(); put(b, 14); fun fill() { b.removeAllViews(); b.put(a.stepper("pages a day", "$n", ink, if (n > 1) ({ n--; fill() }) else null) { n++; fill() }) }; fill(); put(a.button("Save", ink, true) { App.prefs.setQuran("goal", "$n"); s.close(); set(null) }, 20) } }))
    }
}

/** An open book on a wooden stand, with a soft light behind it. */
@SuppressLint("ViewConstructor")
private class BookArt(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) {
        val w = minOf(width.toFloat(), context.dp(360).toFloat()); val k = w / 360f; val h = height.toFloat(); val x = width / 2f
        p.style = Paint.Style.FILL; p.color = 0x22FFD98A; g.drawCircle(x, h * .5f, h * .5f, p); g.drawCircle(x, h * .5f, h * .38f, p)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 14 * k; p.color = 0xFF8A5A34.toInt()
        g.drawLine(x - 90 * k, h - 12 * k, x + 80 * k, h - 62 * k, p); g.drawLine(x + 90 * k, h - 12 * k, x - 80 * k, h - 62 * k, p)
        p.style = Paint.Style.FILL; p.color = 0xFFFFF6E6.toInt()
        val top = h * .16f; val low = h - 36 * k
        for (side in listOf(-1f, 1f)) {
            path.rewind(); path.moveTo(x, top + 16 * k)
            path.cubicTo(x + side * 40 * k, top - 6 * k, x + side * 100 * k, top - 8 * k, x + side * 140 * k, top + 2 * k)
            path.lineTo(x + side * 140 * k, low - 14 * k)
            path.cubicTo(x + side * 100 * k, low - 24 * k, x + side * 40 * k, low - 20 * k, x, low)
            path.close(); g.drawPath(path, p)
        }
        p.color = 0xFFC9A86A.toInt(); g.drawRect(x - 1.5f * k, top + 16 * k, x + 1.5f * k, low, p)
    }
}
