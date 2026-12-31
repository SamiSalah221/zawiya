package com.samisalah.zawiya.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Item
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Seg
import com.samisalah.zawiya.core.TaskPic
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine

/** Habits under a night sky: a string of lanterns for each, one for each of the last ten days, lit where it was kept. */
internal class HabitsPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private fun c(i: Int) = POINTS[i].second
    /** The one just lit, and when, so its lantern comes up softly. */
    private var lit: Pair<String, Long>? = null

    fun draw(): Unit = with(a) {
        page.pad(dp(16), dp(18), dp(16), dp(48))
        head("Habits", "Small and steady. Missing a day resets nothing.")
        val d = Engine.currentDay(); val off = Engine.off(); val all = App.prefs.minimums.filter { it.id !in off }; val kept = App.store.kept(d.toString()); val y = d.minusDays(1)
        if (App.prefs.minimumsFrom.let { it.isNotEmpty() && it <= y.toString() }) {
            val k = App.store.kept(y.toString()); val miss = all.filter { !it.friday && it.id !in k }
            if (miss.isNotEmpty()) page.put(cream {
                pad(dp(14), dp(12), dp(14), dp(8))
                put(onCream("From yesterday", 17f)); put(onCream("When sleep or pain kept him from the night prayer, he made it up by day. Muslim 746", 14f, false), 3)
                miss.forEach { m -> put(row {
                    put(PicTile(context, picOf(m)), 0, dp(40), dp(40))
                    put(col {
                        put(onCream(m.title, 15.5f))
                        put(row { put(creamLink("Made up") { Engine.keep(y, m.id, "makeup"); draw(true) }, 0, WRAP); put(creamLink("Let it go") { Engine.keep(y, m.id, "let go"); draw(true) }, 22, WRAP) })
                    }, 12, 0, WRAP, 1f)
                }, 8) }
            }, 16)
        }
        val now = all.filter { !it.friday || d.dayOfWeek.value == 5 }
        if (all.isEmpty()) page.put(body("None yet. Add one that’s small enough for your worst day.", ink), 22)
        for (m in now) {
            val dots = Engine.consistency(m.id, d).second.takeLast(10); val n = dots.count { it == true }; val lived = dots.count { it != null }
            val said = t("Kept {0} of the last {1}", n, Reports.plural(lived, "day")); val done = m.id in kept
            val since = lit?.takeIf { it.first == m.id }?.second ?: 0L
            page.put(Lanterns(this, dots, since).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, 14, FILL, dp(70))
            val words = col {
                minimumHeight = dp(48); gravity = Gravity.CENTER_VERTICAL; isClickable = true; isFocusable = true; foreground = wash(12)
                contentDescription = t("{0}. {1}", tr(m.title), said)
                put(onCream(m.title, 17f)); put(onCream(said, 14f, false), 2)
                setOnClickListener { about(m) }
            }
            val button = label(if (done) "Lit" else "Light it", 16f, if (done) WHITE else Hours.INK, BOLD) {
                gravity = Gravity.CENTER; minHeight = dp(48); minWidth = dp(72); setPadding(dp(16), dp(6), dp(16), dp(6))
                background = box(if (done) 0xFF1E7A4C.toInt() else Hours.GOLD, 0, 24); isClickable = true; isFocusable = true; isSelected = done
                contentDescription = t("{0}: {1}", tr(if (done) "Lit" else "Light it"), tr(m.title))
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CONFIRM); Engine.keep(d, m.id, if (done) null else "done")
                    lit = if (done) null else m.id to SystemClock.uptimeMillis(); draw(true)
                }
            }
            val large = big > 1.3f
            page.put(cream {
                pad(dp(10), dp(10), dp(10), dp(10))
                put(row {
                    put(PicTile(context, picOf(m)).apply { clipToOutline = true; background = rounded(0, 12) }, 0, dp(46), dp(46))
                    put(words, 12, 0, WRAP, 1f)
                    if (!large) put(button, 8, WRAP)
                })
                if (large) put(button, 8)
            }, 2)
        }
        val later = all.filter { it.friday && d.dayOfWeek.value != 5 }; if (later.isNotEmpty()) page.put(small(t("On Fridays: {0}.", later.joinToString(t(" and ")) { it.title }), ink), 14)
        page.put(button("Add one from his day", ink, true) { pick() }, 22); page.put(button("Add my own", ink, false) { own() }, 10)
    }

    private fun picOf(m: Item): Pic = when (m.id) {
        "adhkar-am" -> Pic.MORNING; "adhkar-pm" -> Pic.SLEEP; "dua-asr" -> Pic.EVENING; "tilawah", "hifz", "murajaah", "kahf" -> Pic.QURAN; "salawat" -> Pic.SALAWAT; "duha" -> Pic.MORNING
        else -> TaskPic.guess(m.title)?.let(Pic::of) ?: Pic.TICK
    }

    /** The longer history, when it fits, and the way to change it. */
    private fun about(m: Item) = s.show {
        val (n, dots) = Engine.consistency(m.id, Engine.currentDay()); val lived = dots.count { it != null }
        val said = t("Kept {0} of the last {1}", n, Reports.plural(lived, "day"))
        put(a.title(m.title, ink, 22f), 18); put(a.small(t("{0}, {1} min", m.seg?.label ?: "Any time", m.minutes), ink), 4)
        put(DotsView(a, dots).apply { contentDescription = said }, 14, FILL, a.dp(14)); put(a.small(said, ink), 6)
        put(a.button(t("Change {0}", m.title), ink, false) { change(m) }, 18)
        put(a.button("Close", ink, true) { s.close() }, 10)
    }

    private fun change(m: Item) = s.list(m.title, m.about, listOf(
        Sheets.Row("Remove it", "The days you kept stay yours", R.drawable.ic_broom, c(6)) { val was = App.prefs.minimums; App.prefs.minimums = was.filter { it.id != m.id }; a.draw(true); s.say(t("{0} is off your habits.", m.title), "Undo") { App.prefs.minimums = was; a.draw(true) } }),
        more = Texts.library[m.id]?.let { x -> { put(a.col { saying(x, ink) }, 16) } })

    fun add(i: Item) { App.prefs.minimums = App.prefs.minimums + i; if (App.prefs.minimumsFrom.isEmpty()) App.prefs.minimumsFrom = Engine.currentDay().toString(); a.draw(true); s.say(t("{0} is on your day now.", i.title)) }

    private fun pick() { val mine = App.prefs.minimums.map { it.id }; s.list("From his day", "All optional.", Library.all.filter { it.id !in mine && it.id !in Engine.off() }.map { i -> Sheets.Row(i.title, t("{0}, {1} min. {2}", if (i.friday) "Fridays" else i.seg?.label ?: "Any time", i.minutes, i.about), R.drawable.ic_add, c(3), habitPic(i.id)) { add(i) } }) }

    fun own(first: String = "") {
        val name = a.field(first, "Like witr before sleep"); var seg: Seg? = null; var mins = 10
        s.show {
            put(a.title("Your own habit", ink, 22f), 18); put(name, 14); val b = a.col(); put(b)
            fun fill() { b.removeAllViews(); with(b) {
                put(a.label("When does it fit?", 15f, ink.soft, MEDIUM), 18); val all = listOf(null to "Any time", Seg.BARAKAH to "After Fajr", Seg.MORNING to "Morning", Seg.AFTERNOON to "Afternoon", Seg.ASR to "After Asr", Seg.ISHA to "After Isha")
                all.chunked(3).forEach { l -> put(a.pills(l, all.first { it.first == seg }, { it.second }) { seg = it.first; fill() }, 8) }
                put(a.label("How long?", 15f, ink.soft, MEDIUM), 18); put(a.pills(listOf(5, 10, 15, 20, 30), mins, { "$it" }) { mins = it; fill() }, 8)
            } }
            fill()
            put(a.button("Add it", ink, true) { val t = name.text.toString().trim(); if (t.isEmpty()) { name.error = "Give it a name"; return@button }; s.close(); add(Item("own${App.now()}", t, seg, mins)) }, 22); put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }
}

/** A string across the sky with a lantern for each day, the newest at the end side. [since] is when the last one was just lit. */
@SuppressLint("ViewConstructor")
private class Lanterns(c: Context, private val days: List<Boolean?>, private val since: Long) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val cell = w / days.size; val k = minOf(cell * .026f, height / 76f)
        p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(2).toFloat(); p.color = 0xFF5D66A8.toInt()
        path.rewind(); path.moveTo(0f, 4 * k); path.quadTo(w / 2, 34 * k, w, 4 * k); g.drawPath(path, p)
        p.style = Paint.Style.FILL
        days.forEachIndexed { i, kept ->
            val at = (i + .5f) / days.size; val x = if (RTL) w * (1 - at) else w * at
            val y = 4 * k + 60 * k * at * (1 - at)
            // the newest comes up over a second or so
            val on = if (kept != true) 0f else if (i == days.lastIndex && since > 0 && ValueAnimator.areAnimatorsEnabled()) ((SystemClock.uptimeMillis() - since) / 1100f).coerceIn(0f, 1f) else 1f
            if (on > 0f && on < 1f) postInvalidateOnAnimation()
            g.save(); g.translate(x, y + 34 * k); g.scale(k, k)
            p.color = 0xFFC79A6B.toInt(); g.drawRect(-1.3f, -34f, 1.3f, -18f, p)
            path.rewind(); path.moveTo(-9f, -14f); path.quadTo(0f, -26f, 9f, -14f); path.close(); g.drawPath(path, p)
            body(); p.color = 0xFF3E4683.toInt(); g.drawPath(path, p)
            if (on > 0f) {
                p.color = 0xFFFFD98A.toInt(); p.alpha = (70 * on).toInt(); g.drawCircle(0f, 6f, 24f, p)
                p.alpha = (255 * on).toInt(); body(); g.drawPath(path, p)
                p.color = 0xFFE0662F.toInt(); p.alpha = (255 * on).toInt()
                path.rewind(); path.moveTo(0f, 0f); path.cubicTo(6f, 8f, 5f, 16f, 0f, 16f); path.cubicTo(-5f, 16f, -6f, 8f, 0f, 0f); g.drawPath(path, p)
                p.alpha = 255
            }
            p.color = 0xFFC79A6B.toInt(); g.drawRoundRect(-11f, 27f, 11f, 32f, 2f, 2f, p)
            g.restore()
        }
    }
    private fun body() { path.rewind(); path.moveTo(-10f, -14f); path.lineTo(-16f, 6f); path.lineTo(-10f, 26f); path.lineTo(10f, 26f); path.lineTo(16f, 6f); path.lineTo(10f, -14f); path.close() }
}
