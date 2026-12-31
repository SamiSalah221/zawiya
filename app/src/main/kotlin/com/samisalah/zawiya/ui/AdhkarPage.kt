package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.Dhikr
import com.samisalah.zawiya.core.DhikrSet
import com.samisalah.zawiya.core.HeartTexts
import com.samisalah.zawiya.core.Level
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Suggest
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Engine
import java.time.LocalDate

/** The adhkar, each with its own counter, and the whole of where it comes from. */
internal class AdhkarPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private val today: LocalDate get() = Engine.currentDay()
    private fun c(i: Int) = POINTS[i].second
    /** Sets whose disputed ones are open. */
    private val opened = HashSet<String>()

    fun all(): Unit = with(a) {
        which = null
        head("Adhkar", "Tap to count. Each one opens the whole report behind it: who told it, every word of it, and what scholars said.")
        if (App.prefs.adhkar == "own") Apps.mine(this, Apps.Tool.ADHKAR)?.let { p -> page.put(button(t("Open {0}", appName(this, p)), ink, true, "Your own adhkar app") { Apps.intent(this, Apps.Tool.ADHKAR)?.let(::startActivity) }, 18) }
        val kept = App.store.kept(today.toString()).keys; val icons = listOf(R.drawable.ic_prayers, R.drawable.ic_day, R.drawable.ic_day, R.drawable.ic_moon, R.drawable.ic_clock, R.drawable.ic_maps, R.drawable.ic_heart, R.drawable.ic_adhkar); val order = listOf(0, 1, 4, 7, 3, 2, 5, 6)
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            Adhkar.sets.forEachIndexed { i, x -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); val done = x.item != null && x.item in kept; val n = now(x).count { full(x, it) }; val of = now(x).size
                put(item(x.title, if (done) "Said today" else if (n in 1 until of) t("{0} of {1} so far", n, of) else x.about, ink, DoorIcon(this@with, if (done) R.drawable.ic_check else icons[i % icons.size], c(order[i % 8]), if (order[i % 8] in setOf(2, 6)) WHITE else INK, 46)) { open("adhkar ${x.id}") }) }
            put(rule(ink), 0, FILL, dp(1)); put(duas.item(46))
        }, 20)
        page.put(link("Use your own adhkar app, or none", ink) { go(MainActivity.APPS) }, 12, WRAP)
    }

    /** "after" is for the prayer whose time it is, and "after asr" for that one. */
    fun room(id: String): Boolean { which = Prayer.entries.firstOrNull { it.id == id.substringAfter(' ', "") }; set(Adhkar.sets.firstOrNull { it.id == id.substringBefore(' ') } ?: return false); return true }
    private var which: Prayer? = null

    /** One on its own, from Dhikr through the day, with everything behind it under it. */
    fun one(id: String): Boolean = with(a) {
        val y = HeartTexts.all.firstOrNull { it.id == id } ?: return@with false
        head("Dhikr through the day", "Tap to count, and hold to take one back.")
        page.put(card(DhikrSet("moments", "Dhikr through the day", "", null, HeartTexts.all, emptyList()), y) { }, 20); page.put(col { behind(y) }, 8); true
    }

    // ---- counting ----

    /** The prayer whose time it is, so the ones after salah start over with each prayer. */
    private fun prayer(): Prayer = which ?: Engine.around(App.now()).lastOrNull { it.adhan <= App.now() }?.prayer ?: Prayer.ISHA
    private fun key(x: DhikrSet, y: Dhikr) = "${x.id}${if (x.id == "after") "-${prayer().id}" else ""} ${y.id}"
    private fun said(x: DhikrSet, y: Dhikr) = App.prefs.said(today.toString(), key(x, y))
    /** Fajr and Maghrib have more after them than the other three. */
    private val ends: Boolean get() = prayer().let { it == Prayer.FAJR || it == Prayer.MAGHRIB }
    private fun times(x: DhikrSet, y: Dhikr) = if (x.id == "after" && y.ends > 0 && ends) y.ends else if (y.choices.isEmpty()) y.times else App.prefs.times(y.id).takeIf { it in y.choices } ?: y.times
    private fun full(x: DhikrSet, y: Dhikr) = said(x, y) >= times(x, y)
    /** Leaves out the ones that only follow another prayer. */
    private fun now(x: DhikrSet) = x.all.filter { it.at.isEmpty() || prayer().id in it.at }

    private fun set(x: DhikrSet): Unit = with(a) {
        val after = x.id == "after"; if (after) AfterPrayer.read()
        head(if (after) t("After {0}", prayer().label) else x.title, t("{0}. Tap to count, and hold to take one back.", if (!after) x.about else if (ends) "Longer than after the other prayers" else "About 5 minutes"))
        val day = today.toString(); val mine = now(x); val cards = LinkedHashMap<Dhikr, View>()
        val bar = Bar(this, 0f); val how = label("", 14f, ink.soft, MEDIUM); page.put(bar, 16, FILL, dp(6)); page.put(how, 8)
        val end = col(); var shown: List<Boolean>? = null
        fun finish() {
            val n = mine.count { full(x, it) }; val all = n == mine.size
            bar.part = mine.sumOf { minOf(said(x, it), times(x, it)).toDouble() / times(x, it) }.toFloat() / mine.size; how.text = if (all) t("All {0} said", mine.size) else t("{0} of {1}", n, mine.size)
            val item = x.item; val had = item != null && item in App.store.kept(day)
            if (item != null && all && !had) { Engine.keep(today, item, "done"); s.say(t("{0} kept for today.", when (x.id) { "sleep" -> "Bedtime adhkar"; "salawat" -> "Salawat"; else -> t("{0} adhkar", x.title) })) }
            // the buttons only change with these, and counting shouldn't rebuild them each time
            val now = listOf(all, had, mine.any { said(x, it) > 0 }); if (now == shown) return; shown = now; end.removeAllViews()
            end.put(if (item != null && !had && !all) button("I’ve said them", ink, false) { Engine.keep(today, item, "done"); back() } else button("Back", ink, all) { back() })
            if (now[2]) end.put(link("Start these over", ink) { App.prefs.unsay(day, x.id); draw(true) }, 6, WRAP)
        }
        /** After a full count, moves on to the next one that's left. */
        fun moved(y: Dhikr) { finish(); if (full(x, y)) { val l = mine.dropWhile { it !== y }.drop(1).firstOrNull { !full(x, it) }; cards[l]?.let { v -> page.postDelayed({ if (v.isAttachedToWindow) show(v) }, 380) } } }
        val own = mine.firstOrNull { it.at.isNotEmpty() }
        mine.forEachIndexed { i, y -> if (y === own) section(t("Only after {0}", y.at.joinToString(t(" and ")) { at(it) })); val v = card(x, y, ::moved); cards[y] = v; page.put(v, if (i == 0) 16 else 12) }
        page.put(end, 24)
        val other = x.all - mine.toSet()
        if (other.isNotEmpty()) { section(t("After {0}", other.flatMap { it.at }.distinct().joinToString(t(" and ")) { at(it) }), "The other prayers don’t have these."); other.forEach { page.put(card(x, it) { }, 12) } }
        if (x.more.isNotEmpty()) {
            section("Scholars differ on these", "Many people say them, and some scholars call their chains weak. Each one tells you who said what. The ones above don’t depend on them.")
            if (x.id in opened) x.more.forEach { page.put(card(x, it) { }, 12) } else page.put(button(t("Show {0} more", x.more.size), ink, false) { opened += x.id; draw(true) }, 14)
        }
        finish()
    }

    private fun quran(y: Dhikr) = y.cite.startsWith("Quran")
    private fun at(id: String) = Prayer.entries.first { it.id == id }.label

    /** One dhikr. A tap anywhere counts. A full count stays put, so one tap too many never loses it. */
    private fun card(x: DhikrSet, y: Dhikr, moved: (Dhikr) -> Unit): View = with(a) { card(ink) {
        val ring = Ring(this@with); val day = today.toString()
        fun show() { val k = said(x, y); val n = times(x, y); ring.at = k; ring.of = n; alpha = if (k >= n) .55f else 1f; contentDescription = t("{0}. {1}. {2}", y.name, if (k >= n) "Said" else if (n == 1) "Once" else t("{0} of {1}", k, n), y.en) }
        put(row { put(label(y.name, 16.5f, ink.text, BOLD), 0, 0, WRAP, 1f); if (times(x, y) > 1) put(label(Reports.plural(times(x, y), "time"), 14f, ink.soft, MEDIUM), 10, WRAP) })
        put(arabic(y.ar, ink.text, if (y.ar.length > 220) 22f else 26f), 6); spelled(y.ar, ink); if (Say.meaning(y.en)) put(label(y.en, 15f, ink.soft), 8)
        val tip = y.tip.ifEmpty { if (x.id == "after" && y.ends > 0) (if (ends) "Three times after Fajr and Maghrib. Once after the others." else "") else if (y.at.isEmpty() || y in x.all) "" else t("After {0}.", y.at.joinToString(t(" and ")) { at(it) }) }
        if (tip.isNotEmpty()) put(label(tip, 14.5f, ink.gold, MEDIUM), 8)
        if (y.choices.isNotEmpty()) put(pills(y.choices, times(x, y), { if (it == 1) "Once" else Reports.plural(it, "time") }) { App.prefs.setTimes(y.id, it); a.draw(true) }, 12)
        val o = HeartTexts.source(y.src[0]); val book = o.at.substringBefore(",")
        // a surah is the Quran, so its report is only about when to say it
        val top = if (quran(y)) Say.cite(y.cite) else o.level.title; val under = if (!quran(y)) Say.cite(y.cite) else if (o.level == Level.BUKHARI || o.level == Level.MUSLIM) book else t("{0}, {1}", Say.cite(book), t(o.level.title).lowercase())
        put(row {
            put(row {
                minimumHeight = dp(56); isClickable = true; isFocusable = true; background = press(); contentDescription = t("Where {0} comes from. {1}, {2}", y.name, top, under); setOnClickListener { source(y) }
                put(col { put(label(top, 14f, if (o.level == Level.DIFFER) ink.warn else ink.gold, BOLD)); put(label(under, 14f, ink.soft), 1) }, 0, 0, WRAP, 1f)
                put(icon(R.drawable.ic_next, ink.soft, 18), 6, WRAP)
            }, 0, 0, WRAP, 1f)
            put(ring, 14, dp(64), dp(64))
        }, 10)
        isClickable = true; isFocusable = true; isLongClickable = true; show()
        setOnClickListener {
            val k = said(x, y); val n = times(x, y); if (k >= n) return@setOnClickListener
            App.prefs.say(day, key(x, y), k + 1); performHapticFeedback(if (k + 1 == n) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK); show(); moved(y)
        }
        setOnLongClickListener { val k = said(x, y); if (k > 0) { App.prefs.say(day, key(x, y), k - 1); show(); moved(y) }; true }
    } }

    // ---- where it comes from ----

    private fun LinearLayout.part(t: String, f: LinearLayout.() -> Unit) { put(a.label(t, 15f, ink.gold, BOLD), 22); f() }

    private fun source(y: Dhikr) = s.show { with(a) {
        put(title(y.name, ink, 22f), 18); behind(y)
        put(button("Close", ink, true) { s.close() }, 20)
        put(link("Something wrong here? Tell us", ink) { s.close(); a.suggest(Suggest.Kind.TEXT, t("{0}, {1}: ", y.name, y.cite)) }, 8, WRAP)
    } }

    private fun LinearLayout.behind(y: Dhikr) { with(a) {
        if (quran(y)) put(label(t("{0}. The words are the Quran. This is the report about saying them at this time.", Say.cite(y.cite)), 15f, ink.soft), 6)
        y.src.map(HeartTexts::source).forEachIndexed { i, o ->
            if (i > 0) put(rule(ink), 26, FILL, dp(1))
            put(label(o.level.title, 19f, if (o.level == Level.DIFFER) ink.warn else ink.gold, BOLD), if (i == 0) 10 else 22); put(label(o.level.about, 15f, ink.soft), 4)
            if (o.promise.isNotEmpty()) part("What it’s worth") { put(label(o.promise, 16f, ink.text, MEDIUM), 5) }
            part("Who told it") { put(label(o.who, 15.5f, ink.text), 5) }
            part("The whole report") { put(arabic(o.ar, ink.text, 22f), 8); if (Say.meaning(o.story)) put(label(o.story, 15.5f, ink.text), 12) }
            part("Where it’s written") { (listOf(o.at) + o.also).forEachIndexed { n, t -> put(label(Say.cite(t), 15.5f, if (n == 0) ink.text else ink.soft, if (n == 0) MEDIUM else TEXT), if (n == 0) 5 else 7) } }
            if (o.grades.isNotEmpty()) part("What scholars said") { o.grades.forEach { (who, said) -> put(row { gravity = Gravity.TOP; put(label(who, 15.5f, ink.text, MEDIUM), 0, 0, WRAP, .8f); put(label(said, 15.5f, ink.soft), 12, 0, WRAP, 1f) }, 8) } }
            if (o.note.isNotEmpty()) part("Good to know") { put(label(o.note, 15.5f, ink.text), 5) }
            if (o.chain.isNotEmpty()) part("The people it came through") { put(small("From the one who wrote it down, back to the one who heard it.", ink), 5); put(arabic(o.chain, ink.soft, 19f), 8) }
        }
        put(rule(ink), 26, FILL, dp(1)); put(small("Sahih means authentic. Hasan means good, a step below, and scholars act on it. Daif means weak. The English is Zawiya’s own, for the meaning.", ink), 14)
    } }
}

/** A counter that fills as it goes around. */
@SuppressLint("ViewConstructor")
class Ring(c: Context) : View(c) {
    var at = 0; set(v) { field = v; invalidate() }
    var of = 1; set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = BOLD }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(g: Canvas) {
        val w = minOf(width, height).toFloat(); val x = width / 2f; val y = height / 2f; val line = w * .085f; val r = w / 2 - line
        if (at >= of) {
            p.style = Paint.Style.FILL; p.color = Night.accent; g.drawCircle(x, y, w / 2 - line / 2, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = w * .08f; p.color = Night.onAccent; p.strokeJoin = Paint.Join.ROUND
            g.drawPath(Path().apply { moveTo(x - w * .17f, y + w * .01f); lineTo(x - w * .04f, y + w * .14f); lineTo(x + w * .18f, y - w * .12f) }, p); return
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = line; p.color = Night.edge; p.alpha = 110; g.drawCircle(x, y, r, p)
        p.alpha = 255; p.color = Night.gold; if (at > 0) g.drawArc(x - r, y - r, x + r, y + r, -90f, 360f * at / of, false, p)
        t.color = Night.text; t.textSize = w * .34f; if (of == 1) { t.textSize = w * .3f; g.drawText("1", x, y - (t.ascent() + t.descent()) / 2, t); return }
        g.drawText("$at", x, y + w * .06f, t); t.color = Night.soft; t.textSize = w * .17f; g.drawText(com.samisalah.zawiya.core.t("of {0}", of), x, y + w * .26f, t)
    }
}
