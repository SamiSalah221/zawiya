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
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Behind
import com.samisalah.zawiya.core.Duas
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AfterPrayer
import com.samisalah.zawiya.guard.Engine

/** The Zawiya tab: the one thing for now, the arches, the last two weeks as stars, and a saying for the day. */
internal class ZawiyaTab(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page

    private class Door(val name: String, val pic: Pic, val room: String, val shown: Boolean)

    fun draw(): Unit = with(a) {
        val d = Engine.currentDay(); val shape = Engine.shape(d); val p = App.prefs
        page.pad(dp(16), dp(18), dp(16), dp(48))
        val date = label(shape.kind.hijri?.label ?: "", 15f, ink.text, MEDIUM)
        if (big > 1.3f) { page.put(title("Zawiya", ink, 30f)); page.put(date, 4) }
        else page.put(row { put(title("Zawiya", ink, 30f), 0, 0, WRAP, 1f); put(date, 10, WRAP) })
        // without a place there are no prayer times to go by
        step().takeIf { p.placed }?.let { page.put(now(it), 14) }
        if (p.level == 1) page.put(picRow(Pic.RUG, "Learn to pray", "Wudu and the prayer, step by step") { open("guide"); if (!p.guideFirst) open("guide first") }, 12)
        arches(listOf(
            Door("Prayers", Pic.RUG, "prayers", true), Door("Quran", Pic.QURAN, "quran", p.shows("quran")),
            Door("The tree", Pic.TREE, "tree", Behind.tree.any(::inView)), Door("Fountain", Pic.DROP, "fountain", Behind.fountain.any(::inView)),
            // the surahs alone don’t make a library: they’re at the fountain too
            Door("Library", Pic.BOOKS, "shelves", Behind.shelves.any { it != "learn" && inView(it) }), Door("Qibla", Pic.KAABA, "qibla", p.shows("qibla")),
            Door("Habits", Pic.TICK, "habits", p.shows("habits")), Door("Look back", Pic.BACK, "back", p.shows("lookback")),
        ).filter { it.shown })
        if (Behind.shelves.none { it != "learn" && inView(it) }) page.put(picRow(Pic.VOICE, "What he recited", "By prayer and by time, as the reports have it.", "recited") { open("recited") }, 16)
        if (p.shows("duas")) Duas.on(p.duas, d).takeIf { it.isNotEmpty() }?.let { on ->
            val few = on.take(2).joinToString(", ") { it.name }
            page.put(picRow(Pic.DUAS, "The dua list", if (on.size > 2) few + t(", and {0} more", on.size - 2) else few, "duas") { open("duas") }, 16)
        }
        if (p.shows("nights")) page.put(col {
            tag = "nights"; isClickable = true; isFocusable = true; foreground = press(); minimumHeight = dp(48)
            val stars = NightsView(this@with, Engine.nights(14), if (resources.displayMetrics.widthPixels >= dp(360)) 14 else 7)
            contentDescription = t("{0}. {1}", tr("Your last two weeks"), stars.contentDescription)
            put(label("Your last two weeks", 18f, ink.text, BOLD))
            put(stars, 10)
            setOnClickListener { open("nights") }
        }, 24)
        val q = Texts.daily[Math.floorMod(d.toEpochDay(), Texts.daily.size.toLong()).toInt()]
        page.put(View(this).apply { setBackgroundColor(ink.line) }, 28, FILL, dp(1))
        page.put(col { saying(q, ink) }, 22)
        levels.moreRow()
    }

    /** Four across, two with large text or where a name would be broken. */
    private fun arches(all: List<Door>) = with(a) {
        val wide = resources.displayMetrics.widthPixels - dp(32)
        val across = if (big <= 1.3f && widest(all.map { tr(it.name).toString() }, 15.5f) + dp(4) <= (wide - dp(24)) / 4) 4 else 2
        all.chunked(across).forEachIndexed { i, some ->
            page.put(row {
                gravity = Gravity.TOP; isBaselineAligned = false
                some.forEachIndexed { k, x -> put(door(x), if (k == 0) 0 else dp8, 0, WRAP, 1f) }
                repeat(across - some.size) { put(android.widget.Space(context), dp8, 0, FILL, 1f) }
            }, if (i == 0) 16 else 14)
        }
    }

    private val dp8 = 8

    private fun door(x: Door): View = with(a) {
        col {
            tag = x.room; isClickable = true; isFocusable = true; contentDescription = t(x.name); foreground = wash(16)
            put(ArchDoor(this@with, x.pic), 0, FILL)
            put(label(x.name, 15.5f, ink.text, BOLD) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }, 4)
            setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); open(x.room) }
        }
    }

    private class Step(val title: String, val sub: String, val pic: Pic, val go: () -> Unit)

    private fun now(x: Step): View = with(a) {
        row {
            background = rounded(Hours.CARD); clipToOutline = true; minimumHeight = dp(96); isClickable = true; isFocusable = true; foreground = wash(); isBaselineAligned = false
            contentDescription = t("Now: {0}. {1}", tr(x.title), tr(x.sub))
            put(PicTile(this@with, x.pic), 0, dp(if (big > 1.3f) 64 else 116), FILL)
            put(col {
                pad(0, dp(12), dp(10), dp(12))
                put(label("For now", 13.5f, 0xFF8C2F1E.toInt(), BOLD)); put(this@with.onCream(x.title, 19f), 1); if (x.sub.isNotEmpty()) put(this@with.onCream(x.sub, 14f, false), 2)
            }, 14, 0, WRAP, 1f)
            setOnClickListener { x.go() }
        }
    }

    /** One thing that fits this hour. Never more than one. */
    private fun step(): Step? {
        val now = App.now(); val d = Engine.currentDay(); val sh = Engine.shape(d); val kept = App.store.kept(d.toString()); val x = sh.slots
        val p = App.prefs; val mine = p.adhkar == "zawiya" && p.shows("adhkar"); val (read, goal) = Engine.pagesToday(d)
        fun adhkar(id: String, t: String, sub: String) = Step(t, sub, Pic.BEADS) { a.open("adhkar $id") }
        val quran = if (p.shows("quran") && read < goal) Step(t("{0} of Quran", Reports.plural(goal - read, "page")), (p.quran("page").toIntOrNull() ?: 0).let { if (it == 0) "Set the page you’re on first" else t("From page {0}", it) }, Pic.QURAN) { a.open("quran") } else null
        val owed = App.store.kept(d.minusDays(1).toString()).let { k -> p.minimums.firstOrNull { p.shows("habits") && p.minimumsFrom.isNotEmpty() && p.minimumsFrom <= d.minusDays(1).toString() && !it.friday && it.id !in Engine.off() && it.id !in k } }
        val after = if (mine && p.shows("after")) AfterPrayer.waiting(now)?.slot?.prayer else null
        return when {
            after != null -> adhkar("after ${after.id}", t("Adhkar after {0}", after.label), if (AfterPrayer.long(after.id)) "Longer than after the other prayers" else "About 5 minutes")
            p.shows("sleep") && Engine.windingDown(now) -> if (mine && "adhkar-pm" !in kept) adhkar("sleep", "Before sleep", t("A few minutes, then bed by {0}", Engine.hm(sh.bed))) else if (p.shows("lookback") && App.store.reflection(d.toString()).isEmpty()) Step("Look back on the day", "A line or two is plenty", Pic.BACK) { a.open("back") } else null
            now in x[0].adhan until sh.duha.s && mine && "adhkar-am" !in kept -> adhkar("morning", "Morning adhkar", t("He stayed until sunrise, {0}", Engine.hm(sh.sunrise)))
            now >= x[2].adhan && now < x[3].adhan && mine && "dua-asr" !in kept -> adhkar("evening", "Evening adhkar", t("Until Maghrib, {0}", Engine.hm(x[3].adhan)))
            sh.friday && p.fridayOn && p.shows("friday") && "kahf" !in kept && now < x[3].adhan -> Step("Surat al-Kahf", "For Friday, before Maghrib", Pic.QURAN) { a.open("habits") }
            quran != null -> quran
            owed != null -> Step(t("Yesterday’s {0}", t(owed.title).replaceFirstChar { it.lowercase(Words.lang.locale) }), "You can still make it up", Pic.TICK) { a.open("habits") }
            else -> null
        }
    }
}

/** A tall arch in cream, the door’s own color inside it, and its picture standing near the bottom. */
@SuppressLint("ViewConstructor")
private class ArchDoor(c: Context, private val pic: Pic) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path(); private val art = c.getDrawable(pic.res)!!
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    private fun wide(room: Int) = minOf(room, context.dp(112))
    override fun onMeasure(w: Int, h: Int) = MeasureSpec.getSize(w).let { setMeasuredDimension(it, wide(it) * 195 / 100) }
    override fun onDraw(g: Canvas) {
        val w = wide(width).toFloat(); val h = height.toFloat(); val x = (width - w) / 2; val edge = context.dp(5).toFloat()
        p.color = 0xFFFFE6B8.toInt(); tallArch(path, x, 0f, w, h); g.drawPath(path, p)
        p.color = pic.color; tallArch(path, x + edge, edge * 1.7f, w - edge * 2, h - edge * 1.7f); g.drawPath(path, p)
        val s = w * .84f / 100f; val left = x + (w - 100 * s) / 2; val top = h * .68f - 35 * s
        art.setBounds(left.toInt(), top.toInt(), (left + 100 * s).toInt(), (top + 70 * s).toInt()); art.draw(g)
    }
}
