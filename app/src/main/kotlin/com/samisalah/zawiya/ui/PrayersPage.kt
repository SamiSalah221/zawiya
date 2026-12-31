package com.samisalah.zawiya.ui

import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Prophetic
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import java.time.LocalDate

/** Prayers: the five skies of a day with what was prayed, and picture cards for all that goes with them. */
internal class PrayersPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    internal var looking: LocalDate? = null

    fun draw(): Unit = with(a) {
        val now = App.now(); val today = Engine.currentDay()
        val d = looking?.takeIf { !it.isAfter(today) } ?: today; val first = Engine.date(App.prefs.startedAt)
        val h = Skin.hour(now); val p = App.prefs
        page.pad(0, 0, 0, 0)
        head("Prayers")
        (page.getChildAt(0).layoutParams as LinearLayout.LayoutParams).apply { marginStart = dp(16); marginEnd = dp(16); topMargin = dp(18) }
        dayPage.look(today)
        val count = label("", 15f, ink.text, MEDIUM)
        dayPage.count(count)
        page.put(count, 8); (count.layoutParams as LinearLayout.LayoutParams).apply { marginStart = dp(16); marginEnd = dp(16) }
        dayPage.look(d)
        page.put(col {
            setBackgroundColor(h.band); pad(dp(14), dp(16), dp(14), dp(40))
            suns(this, Engine.slots(d), d == today, h)
            // the days before are a step away
            put(row {
                fun arrow(i: Int, what: String, on: Boolean, to: LocalDate) = put(row {
                    gravity = Gravity.CENTER; contentDescription = t(what); alpha = if (on) 1f else .3f
                    if (on) { isClickable = true; isFocusable = true; background = press(h.onBand); setOnClickListener { looking = to; draw(true) } }
                    put(icon(i, h.onBand, 20), 0, dp(20), dp(20))
                }, 0, dp(48), dp(48))
                arrow(R.drawable.ic_back, "Day before", d.isAfter(first), d.minusDays(1))
                put(label(if (d == today) "Today" else Say.long(d), 17f, h.onBand, BOLD) { gravity = Gravity.CENTER }, 4, 0, WRAP, 1f)
                arrow(R.drawable.ic_next, "Day after", d.isBefore(today), d.plusDays(1))
            }, 10)
            cards(2, main(), 8)
            put(cream {
                pad(dp(14), dp(8), dp(14), dp(10))
                Engine.slots(d).forEach { x -> put(row {
                    minimumHeight = dp(48); isClickable = true; isFocusable = true; foreground = wash(10); setOnClickListener { dayPage.prayerSheet(x) }
                    put(onCream(x.label, 15.5f), 0, 0, WRAP, 1f)
                    put(onCream(dayPage.state(x), 14f, false).apply { gravity = Gravity.END }, 10, 0, WRAP, 1.6f)
                }, 4) }
                put(onCream("Tap one to fix how it was logged.", 13.5f, false), 10)
            }, 12)
            cards(2, rest(d), 12)
        }, 14, FILL, 0, 1f)
    }

    private fun prayed(x: Slot) = App.store.prayers(x.date.toString())[x.key]?.how.let { it == "mosque" || it == "home" || it == "late" }

    /** Five across, each under its sky. Where the names won’t sit whole, one under the other. */
    private fun suns(box: LinearLayout, slots: List<Slot>, live: Boolean, h: Hour) = with(a) {
        val now = App.now()
        val on = if (live) slots.lastOrNull { it.adhan <= now && now < it.ends } else null
        val cell = (resources.displayMetrics.widthPixels - dp(28)) / 5
        val across = big <= 1.3f && widest(slots.map { tr(it.label).toString() }, 14.5f) + dp(4) <= cell
        fun sky(x: Slot): View = FrameLayout(this).apply {
            val of = Hours.of(x.prayer.id); val top = dp(30).toFloat(); val low = dp(8).toFloat()
            background = SkyArt(this@with, of, .72f, false, 9)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) {
                    val path = android.graphics.Path()
                    path.addRoundRect(0f, 0f, v.width.toFloat(), v.height.toFloat(), floatArrayOf(top, top, top, top, low, low, low, low), android.graphics.Path.Direction.CW)
                    o.setPath(path)
                }
            }
            if (x.key == on?.key) foreground = GradientDrawable().apply { setStroke(dp(3), WHITE); cornerRadii = floatArrayOf(top, top, top, top, low, low, low, low) }
            if (prayed(x)) addView(doneBadge(), FrameLayout.LayoutParams(dp(26), dp(26), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(10) })
        }
        fun tile(x: Slot, f: LinearLayout.() -> Unit) = LinearLayout(this).apply {
            isClickable = true; isFocusable = true; foreground = press(h.onBand)
            contentDescription = t("{0}, {1}. {2}", x.label, Engine.hm(x.adhan), dayPage.state(x))
            setOnClickListener { dayPage.prayerSheet(x) }; f()
        }
        fun name(x: Slot) = label(x.label, 15f, h.onBand, BOLD) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }
        fun time(x: Slot) = label(Engine.bare(x.adhan), 13.5f, h.onBand) { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }
        if (across) box.put(row {
            gravity = Gravity.TOP; isBaselineAligned = false
            slots.forEachIndexed { i, x -> put(tile(x) {
                orientation = LinearLayout.VERTICAL; pad(dp(2), 0, dp(2), dp(2))
                put(sky(x), 0, FILL, dp(96)); put(name(x), 4); put(time(x), 0)
            }, 0, 0, WRAP, 1f) }
        }) else slots.forEachIndexed { i, x -> box.put(tile(x) {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(72)
            put(sky(x), 0, dp(60), dp(68))
            put(col { put(label(x.label, 18f, h.onBand, BOLD)); put(label(Engine.hm(x.adhan), 15f, h.onBand), 1) }, 14, 0, WRAP, 1f)
        }, if (i == 0) 0 else 8) }
    }

    private fun main(): List<Card> = with(a) {
        val p = App.prefs; val now = App.now(); val m = p.masajid.firstOrNull()
        val next = Engine.slots(Engine.currentDay()).firstOrNull { x -> x.iqamahs.any { it > now } }
        listOfNotNull(
            Card("Your masjid", Pic.MASJID, next?.let { x -> t("Iqamah {0}", Engine.hm(x.iqamahs.first { it > now })) } ?: m?.name ?: "No masjid saved yet", tag = "masjid", start = true) { open("masjid") },
            if (Engine.makeUpsOn()) Card("To make up", Pic.MAKEUP, t("{0} left", Say.number(Engine.owed().values.sum())), tag = "makeups", start = true) { open("makeups") } else null,
            if (inView("adhan")) Card("Adhan sound", Pic.ADHAN, "Test it here", tag = "adhan", start = true) { open("adhan") } else null,
            if (inView("rest")) Card("Days off", Pic.PERIOD, if (Engine.resting) "On now" else "For a period, or after birth", tag = "rest", start = true) { open("rest") } else null,
        )
    }

    private fun rest(d: LocalDate): List<Card> = with(a) {
        val p = App.prefs
        val rakat = Prophetic.twelve(App.store.kept(d.toString()).keys)
        listOfNotNull(
            Card("Prayer times", Pic.CLOCK, "Today’s, and how they’re worked out", tag = "times", start = true) { open("times") },
            if (inView("qibla")) Card("Qibla", Pic.KAABA, "Point the phone and turn", tag = "qibla", start = true) { open("qibla") } else null,
            if (p.sunnahOn && p.shows("sunnah") && !Engine.resting) Card(t("{0} of {1} sunnah rakat", rakat, Prophetic.TWELVE), Pic.RUG,
                if (rakat == Prophetic.TWELVE) "A house in Paradise is promised for these twelve" else "Tick them on the day, beside each prayer", start = true) { twelve() } else null,
            if (inView("stand")) Card("Prayer stand", Pic.STAND, if (p.standOn) "On" else "Set your phone down to pray, and it goes quiet", tag = "stand", start = true) { open("stand") } else null,
            if (inView("lights")) Card("Lights", Pic.LAMP, if (p.homeUrl.isEmpty()) "They change as a prayer’s time runs out" else "Connected to Home Assistant", tag = "lights", start = true) { open("lights") } else null,
            if (inView("at-masjid")) Card("At the masjid", Pic.MINBAR, if (p.quietOn) "Goes quiet, the duas, a countdown" else "The duas, and a countdown to iqamah", tag = "at-masjid", start = true) { open("at-masjid") } else null,
        )
    }

    private fun twelve() = s.show {
        put(a.title("The twelve rakat", ink, 22f), 18)
        put(a.col { saying(Texts.behind.flatMap { it.second }.first { it.first == "The twelve rakat" }.second, ink) }, 16)
        put(a.button("Close", ink, false) { s.close() }, 20)
    }
}
