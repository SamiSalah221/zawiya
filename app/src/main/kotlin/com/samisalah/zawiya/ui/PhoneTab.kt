package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Parts
import com.samisalah.zawiya.core.PhoneFive
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Engine
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The phone and the scrolling, part by part of the day, and nothing about what got done. */
internal class PhoneTab(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private var back = 0L

    private val names = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

    private fun inset(top: Int = 0, f: LinearLayout.() -> Unit) = page.put(a.col { pad(a.dp(14), 0, a.dp(14), 0); f() }, top)

    fun draw(): Unit = with(a) {
        page.pad(0, 0, 0, dp(28))
        val now = Engine.date(); val d = now.minusDays(back); val day = d.toString()
        val (eight, scrolled) = App.store.parts(day)
        val secs = PhoneFive.fold(eight); val lost = PhoneFive.fold(scrolled)
        val mins = PhoneFive.minutes(secs); val lostMins = PhoneFive.minutes(lost, mins)
        val total = mins.sum(); val scrolling = lostMins.sum()
        head(d, now, if (secs.sum() in 1..59) Reports.dur(secs.sum()) else Reports.dur(total * 60))

        // without the prayer lock nothing is counted
        val off = a.todo().firstOrNull { it.id == "lock" }
        if (off != null) inset(12) {
            put(col {
                background = box(Hours.CARD, 0, 20); pad(dp(16), dp(16), dp(16), dp(16)); gravity = Gravity.CENTER_HORIZONTAL; tag = "not-counted"
                put(mini(Pic.LOCK, 64), 0, dp(64), dp(64))
                put(label("Phone time isn’t being counted. It’s counted while the prayer lock is on.", 16f, Hours.CARD_WORDS, BOLD) { gravity = Gravity.CENTER }, 10)
                put(goldButton("Turn on the prayer lock") { off.tap() }, 12)
            })
        }

        if (off == null || secs.sum() > 0) {
            val key = Flow(a, dp(16))
            key.addView(swatch(Hours.SCROLLED, t("Scrolling, {0}", Reports.dur(scrolling * 60))))
            key.addView(swatch(WHITE, t("Everything else, {0}", Reports.dur((total - scrolling) * 60))))
            page.put(col { pad(dp(18), 0, dp(18), 0); put(key) }, 12)
            val top = maxOf(1, secs.max())
            Hours.all.forEachIndexed { i, h -> strip(h, names[i], secs[i], lost[i], mins[i], lostMins[i], top, if (i == 0) 10 else 0) }
        }

        cards()
        inset(12) { put(creamRow(Pic.PEOPLE, "Who you texted, and your apps") { open("usage more $day") }.apply { tag = "usage more" }) }
    }

    private fun head(d: LocalDate, now: LocalDate, total: String): Unit = with(a) {
        val name = if (back == 0L) "Phone today" else if (back == 1L) "Yesterday" else Say.long(d)
        val narrow = big > 1.15f || resources.displayMetrics.widthPixels < dp(400)
        fun arrow(i: Int, what: String, on: Boolean, by: Long) = row {
            gravity = Gravity.CENTER; contentDescription = t(what); alpha = if (on) 1f else .3f
            if (on) { isClickable = true; isFocusable = true; background = press(); setOnClickListener { back += by; draw(true) } }
            put(icon(i, ink.text, 20), 0, dp(20), dp(20))
        }
        page.put(row {
            pad(dp(18), dp(14), dp(6), 0)
            put(col {
                put(title(name, ink, 29f))
                if (narrow) put(label(total, 17f, ink.text, BOLD), 2)
            }, 0, 0, WRAP, 1f)
            if (!narrow) put(label(total, 17f, ink.text, BOLD), 8, WRAP)
            put(arrow(R.drawable.ic_back, "Day before", d.isAfter(Engine.date(App.prefs.startedAt)), 1), 4, dp(48), dp(48))
            put(arrow(R.drawable.ic_next, "Day after", back > 0, -1), 0, dp(48), dp(48))
        })
    }

    private fun swatch(color: Int, words: String): View = a.row {
        put(View(a).apply { background = a.box(color, 0, 5) }, 0, a.dp(18), a.dp(18))
        put(a.label(words, 15f, ink.text, MEDIUM), 8, WRAP)
    }

    /** Its sky, its name, one bar as long as the time, the scrolling first, and the time. */
    private fun strip(h: Hour, name: String, secs: Int, lost: Int, mins: Int, lostMins: Int, top: Int, above: Int): Unit = with(a) {
        val time = if (secs == 0) tr("None").toString() else Reports.dur(if (mins == 0) secs else mins * 60)
        val under = big > 1.15f || resources.displayMetrics.widthPixels < dp(350)
        val bar = UseBar(a, secs.toFloat() / top, if (secs == 0) 0f else lost.toFloat() / secs)
        page.put(row {
            background = box(h.band, 0, 0); minimumHeight = dp(70); isBaselineAligned = false; tag = "used-${h.id}"; isFocusable = true
            contentDescription = if (secs == 0) t("{0}. {1}", tr(name), time) else t("{0}. {1} on the phone, {2} scrolling", tr(name), time, Reports.dur(if (lostMins == 0) lost else lostMins * 60))
            put(SkyPic(a, h, .72f, false, 11), 0, dp(62), FILL)
            if (under) put(col {
                pad(dp(14), dp(10), 0, dp(10))
                put(label(name, 18f, h.onBand, BOLD))
                put(label(time, 16f, h.onBand, BOLD), 2)
                put(bar, 6, FILL, dp(20))
            }, 0, 0, WRAP, 1f)
            else {
                val paint = android.text.TextPaint().apply { textSize = 18f * resources.displayMetrics.scaledDensity; typeface = BOLD }
                val wide = names.maxOf { paint.measureText(tr(it).toString()) }.toInt() + dp(6)
                put(label(name, 18f, h.onBand, BOLD), 14, wide)
                put(bar, 10, 0, dp(22), 1f)
                put(label(time, 16f, h.onBand, BOLD) { gravity = Gravity.END; minWidth = dp(72) }, 10, WRAP)
            }
            pad(0, 0, dp(16), 0)
        }, above)
    }

    /** How each of the four stands, and the way to its page. What the level leaves out isn’t here. */
    private fun cards(): Unit = with(a) {
        val p = App.prefs
        fun onOff(x: Boolean) = if (x) "On" else "Off"
        val open = p.extras.size + Apps.Tool.entries.count { it != Apps.Tool.ADHKAR && Apps.mine(a, it) != null }
        val list = listOfNotNull(
            if (p.shows("closed")) Card("Close Reels", Pic.REELS, onOff(p.reelsOff), tag = "closed") { open("closed") } else null,
            if (p.shows("ask")) Card("Ask before I scroll", Pic.ASK, onOff(p.askOn), tag = "ask") { open("ask") } else null,
            Card("Apps left open", Pic.APPS, Reports.plural(open, "app"), tag = "apps") { open("apps") },
            Card("How it closes", Pic.LOCK, ClosesPage(a).now(), tag = "closes") { open("closes") })
        inset(14) { cards(across(list, 2, resources.displayMetrics.widthPixels - dp(28)), list) }
        // two of them are only there from a later level, and this is the way to them
        if (list.size < 4) levels.inset { levels.moreRow(14) }
    }

    /** The rest of the report, for the day that was being looked at: who, what for, which apps, and what the time could have been. */
    fun more(day: String): Unit = with(a) {
        val d = runCatching { LocalDate.parse(day) }.getOrNull() ?: Engine.date()
        val r = Reports.build(App.store.used(d.toString()), App.store.sessions(d.toString()), App.prefs.feeds)
        val (secs, lost) = App.store.parts(d.toString())
        val ago = ChronoUnit.DAYS.between(d, Engine.date())
        head("Who you texted, and your apps", (if (ago == 0L) tr("Today").toString() else if (ago == 1L) tr("Yesterday").toString() else Say.long(d)), pic = Pic.PEOPLE.takeIf { r.totalSecs < 60 })
        if (r.totalSecs < 60) page.put(body("Nothing yet.", ink), 18)
        if (r.lostSecs >= 60) {
            val worst = lost.indices.maxBy { lost[it] }
            page.put(col {
                background = box(Hours.CARD, 0, 20); pad(dp(16), dp(14), dp(16), dp(14))
                if (secs.sum() > 0) put(label(t("Most of the scrolling was {0}.", Parts.WHEN[worst]), 18f, Hours.CARD_WORDS, BOLD))
                val could = Reports.instead(r.lostSecs, Engine.makeUpsOn())
                if (could.isNotEmpty()) { put(label("That time could have been any one of these:", 14f, Hours.CARD_SOFT), 6); could.forEach { put(label(it, 16f, Hours.CARD_WORDS, MEDIUM), 8) } }
            }, 18)
        }
        rows("Who you texted", r.people.map { it.name to t("{0}, {1}", Reports.plural(it.times, "time"), Reports.dur(it.secs)) })
        rows("What you said it was for", r.kinds.map { (k, s) -> k.label to if (s == 0) "Phone closed" else Reports.dur(s) })
        rows("Apps", r.apps.filter { it.second >= 60 }.take(12).map { (p, s) -> appName(this, p) to Reports.dur(s) })
        val ex = App.store.exits(d.toString()); if (ex > 0) page.put(small(t("You used the emergency exit {0}.", Reports.plural(ex, "time")), ink), 18)
        if (App.prefs.unloadAt != 0L) page.put(link("Copy this day for Unload", ink) { copy("Zawiya prayer log\n" + JSONObject().put(d.toString(), Engine.unloadDay(d)).toString(1), "Copied. Paste it into Unload’s brain dump.") }, 18, WRAP)
    }

    private fun rows(name: String, all: List<Pair<String, String>>): Unit = with(a) {
        if (all.isEmpty()) return@with
        section(name)
        page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); all.forEachIndexed { i, (x, y) -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(row { minimumHeight = dp(52); put(label(x, 16f, ink.text), 0, 0, WRAP, 1f); put(label(y, 15f, ink.soft) { gravity = Gravity.END; maxWidth = resources.displayMetrics.widthPixels / 2 }, 12, WRAP) }) } }, 10)
    }
}

/** A bar [part] of the way across, the first [red] of it scrolling and the rest white. It starts where a line starts. */
@SuppressLint("ViewConstructor")
private class UseBar(c: Context, private val part: Float, private val red: Float) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val box = RectF()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) {
        if (part <= 0f) return
        val h = height.toFloat(); val long = maxOf(h, width * part.coerceAtMost(1f))
        if (RTL) g.scale(-1f, 1f, width / 2f, 0f)
        box.set(0f, 0f, long, h); path.reset(); path.addRoundRect(box, h / 2, h / 2, Path.Direction.CW); g.clipPath(path)
        p.color = WHITE; g.drawRect(box, p)
        p.color = Hours.SCROLLED; g.drawRect(0f, 0f, long * red.coerceIn(0f, 1f), h, p)
    }
}
