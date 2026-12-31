package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Color
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Dua
import com.samisalah.zawiya.core.Duas
import com.samisalah.zawiya.core.HeartTexts
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Span
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Heart
import java.time.LocalDate

/** The people he makes dua for. The list is his alone, so it's never in a notification. */
internal class DuaPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private val today: LocalDate get() = Engine.currentDay()
    private fun door(size: Int) = DoorIcon(a, R.drawable.ic_heart, POINTS[2].second, WHITE, size)

    /** On the day, between the adhan and the iqamah. */
    fun now(box: LinearLayout, i: Ink) {
        val x = Heart.between() ?: return
        box.put(DuaCard(a, i, x), 11)
        // the count above it only knows about iqamahs, so this takes itself away
        val was = a.each; var gone = false
        a.each = { was(); if (!gone && App.now() >= x.e) { gone = true; a.draw(true) } }
    }

    /** Under the doors, once there's someone on it. */
    fun front() { if (Duas.on(App.prefs.duas, today).isNotEmpty()) page.put(a.card(ink) { pad(a.dp(18), a.dp(4), a.dp(18), a.dp(4)); put(item(46)) }, 22) }

    /** The way in, from anywhere. */
    fun item(size: Int): View {
        val on = Duas.on(App.prefs.duas, today); val few = on.take(2).joinToString(", ") { it.name }
        return a.item("The dua list", if (on.isEmpty()) "People to make dua for, between the adhan and the iqamah" else if (on.size > 2) few + t(", and {0} more", on.size - 2) else few, ink, door(size)) { a.open("duas") }.apply { tag = "duas" }
    }

    fun room(): Unit = with(a) {
        val all = App.prefs.duas; val on = Duas.on(all, today); val past = Duas.past(all, today)
        head("The dua list", "The people you make dua for. They come up a few at a time between the adhan and the iqamah, on your day and on the closed phone.")
        page.put(button(if (on.isEmpty()) "Add someone" else "Add someone else", ink, on.isEmpty()) { edit(null) }, 22)
        fun people(l: List<Dua>, sub: (Dua) -> String) = page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); l.forEachIndexed { i, x -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(item(x.name, sub(x), ink) { edit(x) }) } }, 14)
        if (on.isNotEmpty()) people(on) { x -> listOfNotNull(x.about.ifEmpty { null }, x.until?.let { t("until {0}", Say.short(it)) }).joinToString(", ") }
        page.put(col { saying(HeartTexts.answered, ink) }, 26); page.put(col { saying(HeartTexts.ameen, ink) }, 22)
        if (past.isNotEmpty()) { section("Past", "Their day has gone by. Tap one to bring it back."); people(past) { x -> listOfNotNull(x.about.ifEmpty { null }, Say.full(x.until!!)).joinToString(", ") } }
        page.put(small("This stays on your phone, and in a copy you save. No notification ever says a name.", ink), 26)
    }

    /** Adding someone, or changing them. */
    fun edit(x: Dua?) {
        val now = today; val old = x != null && Duas.past(listOf(x), now).isNotEmpty(); var until = if (old) null else x?.until
        val name = a.field(x?.name ?: "", "Their name"); val about = a.field(x?.about ?: "", "What for? You can leave this empty")
        s.show {
            put(a.title(if (x == null) "Someone to make dua for" else if (old) "Bring back" else "Change it", ink, 22f), 18); put(name, 14); put(about, 10)
            put(a.label("Until when?", 15f, ink.soft, MEDIUM), 18); val box = a.col(); put(box, 8)
            fun fill() {
                val week = now.plusDays(7); val month = now.plusMonths(1)
                box.removeAllViews(); box.put(a.pills(listOf(0, 1, 2, 3), when (until) { null -> 0; week -> 1; month -> 2; else -> 3 }, { when (it) { 0 -> "Always"; 1 -> "A week"; 2 -> "A month"; else -> until?.takeIf { d -> d != week && d != month }?.let(Say::short) ?: "Pick a day" } }) {
                    when (it) { 0 -> until = null; 1 -> until = week; 2 -> until = month; else -> { day(until ?: now) { d -> until = d; fill() }; return@pills } }; fill()
                })
            }
            fill()
            put(a.button(if (x == null) "Add to the list" else "Save", ink, true) {
                val n = name.text.toString().trim().take(80); if (n.isEmpty()) { name.error = t("Write a name"); return@button }
                val w = about.text.toString().trim().take(200); val was = App.prefs.duas
                App.prefs.duas = if (x == null) was + Dua("d${App.now()}-${was.size}", n, w, until, App.now()) else was.map { if (it.id == x.id) it.copy(name = n, about = w, until = until) else it }
                s.close(); a.draw(true); s.say(if (x == null) t("{0} is on your dua list. They’ll come up between the adhan and the iqamah.", n) else "Saved.")
            }, 22)
            if (x != null) put(a.button("Take off the list", ink, false) { val was = App.prefs.duas; App.prefs.duas = was.filter { it.id != x.id }; s.close(); a.draw(true); s.say(t("{0} is off the list.", x.name), "Undo") { App.prefs.duas = was; a.draw(true) } }, 10)
            put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }

    private fun day(from: LocalDate, f: (LocalDate) -> Unit) = DatePickerDialog(a, picker(), { _, y, m, n -> f(LocalDate.of(y, m + 1, n)) }, from.year, from.monthValue - 1, from.dayOfMonth).apply { datePicker.minDate = today.atStartOfDay(Engine.zone).toInstant().toEpochMilli() }.show()
}

/** A few names, and why now is the time. The same card on the day and on the closed phone. A tap marks someone as said for now. */
@SuppressLint("ViewConstructor")
class DuaCard(c: Context, private val ink: Ink, private val span: Span) : LinearLayout(c) {
    init {
        orientation = VERTICAL; background = c.box(Color.TRANSPARENT, ink.edge, 16); pad(c.dp(14), c.dp(12), c.dp(14), c.dp(12)); fill()
    }

    private fun fill() {
        removeAllViews(); put(context.label("Make dua for", 15.5f, ink.text, BOLD))
        Heart.up(span).forEach { put(person(it), 2) }
        val y = HeartTexts.answered
        put(context.arabic(y.ar, ink.text, 20f), 6); put(context.label(if (Say.meaning(y.en)) t("{0} {1}", y.en, Say.cite(y.cite)) else Say.cite(y.cite), 13.5f, ink.soft), 2)
    }

    private fun person(d: Dua): View = context.row {
        val said = d.said >= span.s; val who = if (d.about.isEmpty()) d.name else t("{0}. {1}", d.name, d.about)
        minimumHeight = context.dp(50); isClickable = true; isFocusable = true; background = press(ink.text); contentDescription = if (said) t("{0}. {1}", who, "Said") else who
        put(TickView(context, ink.text, ink.text, said, mark = ink.bg).apply { isClickable = false; isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }, 0, context.dp(30), context.dp(30))
        put(context.col { alpha = if (said) .6f else 1f; put(context.label(d.name, 16f, ink.text, MEDIUM)); if (d.about.isNotEmpty()) put(context.label(d.about, 14f, ink.soft), 1) }, 10, 0, WRAP, 1f)
        setOnClickListener { v ->
            performHapticFeedback(HapticFeedbackConstants.CONFIRM); Heart.said(d.id, span)
            val i = this@DuaCard.indexOfChild(v); if (i < 0) return@setOnClickListener
            this@DuaCard.removeViewAt(i); this@DuaCard.addView(person(App.prefs.duas.firstOrNull { it.id == d.id } ?: d), i, v.layoutParams)
            // the tick is there for a moment before the next few come
            this@DuaCard.postDelayed({ if (this@DuaCard.isAttachedToWindow) fill() }, 420)
        }
    }
}
