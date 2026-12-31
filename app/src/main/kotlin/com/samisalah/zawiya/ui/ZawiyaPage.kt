package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.LinearLayout
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Hearts
import com.samisalah.zawiya.core.Juz
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Prophetic
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import java.time.LocalDate
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** The corner itself: what he keeps between him and Allah, one room each. */
internal class ZawiyaPage(private val a: MainActivity) {
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    private val today: LocalDate get() = Engine.currentDay()
    private val adhkar = AdhkarPage(a)
    private val stand = StandPage(a)
    private val learn = LearnPage(a)
    private val front = ZawiyaTab(a)
    private val prayers = PrayersPage(a)
    private val quran = QuranPage(a)
    private val habits = HabitsPage(a)
    private val back = BackPage(a) { prayers.looking = it }
    private fun c(i: Int) = POINTS[i].second

    fun draw() = front.draw()

    /** Out of every room, Prayers and Look back open on today again. */
    fun fresh() { prayers.looking = null; back.picked = null }

    // ---- the rooms ----

    /** The page that is only Days without prayer. */
    fun restOnly() { with(a) { head("Days without prayer", pic = picFor("rest").takeIf { !App.prefs.restOn }); women() } }

    fun room(name: String): Boolean {
        val part = name.substringAfter(' ', "")
        when (name.substringBefore(' ')) {
            "prayers" -> prayers.draw(); "qibla" -> qibla(); "quran" -> quran.draw(); "hearts" -> hearts(); "revise" -> revise(); "adhkar" -> if (part.isEmpty()) adhkar.all() else if (!adhkar.room(part)) return false
            "habits" -> habits.draw(); "library" -> if (part.isEmpty()) library() else Texts.behind.firstOrNull { it.first == part }?.let(::shelf) ?: return false
            "back" -> back.draw(); "nights" -> nights(); "addons" -> addons(); "makeups" -> makeUps(); "clean" -> a.tasks.cleanRoom(page); "lock-ins" -> a.places.room(); "stand" -> stand.draw()
            "rest" -> restOnly(); "recited" -> return RecitedPage(a).room(part); "learn" -> return learn.room(part); "guide" -> return GuidePage(a).room(part); "duas" -> a.duas.room(); "khutbah" -> a.khutbah.room(); "dhikr" -> if (part.isEmpty()) a.moments.all() else if (!adhkar.one(part)) return false
            else -> return false
        }
        return true
    }

    private fun qibla(): Unit = with(a) {
        val p = App.prefs; val b = Qibla.bearing(p.lat, p.lng)
        head("Qibla", "Lay the phone flat, away from metal, and turn until the Kaaba is at the top.")
        val v = QiblaView(this, b, p.lat, p.lng)
        page.put(v, 28)
        page.put(label(t("{0}° from north, clockwise", Math.round(b)), 17f, ink.text, MEDIUM) { gravity = Gravity.CENTER }, 18)
        page.put(small(if (v.works) "If it drifts, move the phone in a figure eight." else "This phone has no compass, so use the angle with one you trust.", ink).apply { gravity = Gravity.CENTER }, 6)
        page.put(picRow(Pic.PIN, "Use where I am now", t("Otherwise it’s from {0}", if (!p.away && p.masajid.isNotEmpty()) p.masajid[0].name else "the last place it knew")) { here { l -> if (l == null) s.say("Couldn’t tell where you are.") else { page.removeView(v); page.addView(QiblaView(this, Qibla.bearing(l.latitude, l.longitude), l.latitude, l.longitude), 2, v.layoutParams); s.say("That’s from right here.") } } }, 24)
    }

    /** The thirty juz, and what comes around today. */
    private fun revise(): Unit = with(a) {
        val p = App.prefs; val map = Juz.map(p.quran("juz")); val every = p.quran("every").toIntOrNull() ?: 30; val rev = Engine.revise(today); val held = Juz.carried(map); val done = "murajaah" in App.store.kept(today.toString())
        head("What you carry", "Tap a juz once when you’re working on it, and again when you know it.")
        page.put(JuzView(this, map) { n -> p.setQuran("juz", Juz.turn(map, n)); draw(true) }, 20)
        if (held > 0) page.put(card(ink) {
            put(label("To revise today", 14f, ink.gold, MEDIUM)); put(label(Juz.label(rev), 19f, ink.text, BOLD), 2); put(small(t("{0}. {1} around within {2}.", Reports.plural(rev.size, "page"), if (held == 1) "All of it comes" else t("All {0} juz come", held), Reports.plural(every, "day")), ink), 4)
            put(button(if (done) "Revised today" else "I revised it", ink, !done) { Engine.keep(today, "murajaah", if (done) null else "done"); draw(true) }, 14)
        }, 20)
        section("Everything comes around in"); page.put(pills(listOf(7, 15, 30, 60), every, { Reports.plural(it, "day") }) { p.setQuran("every", "$it"); draw(true) }, 10)
        section("Three kinds of revising", "How hifz schools do it. It’s a method, not a sunnah. The sunnah is to keep refreshing what you know.")
        val new = listOf(p.quran("hifz"), p.quran("amount")).filter { it.isNotEmpty() }.joinToString(t(", ")) { t(it) }
        page.put(item("New, today", new.ifEmpty { "Set where you are" }, ink, rowTile(Pic.PLUS)) { quran.edit("Memorizing", "hifz" to "Where you are, like 67:1", "amount" to "New each day, like 5 lines") }, 8)
        page.put(item("Recent, every day", p.quran("revising").ifEmpty { "The last week of new lines, until they’re firm" }, ink, rowTile(Pic.CALENDAR)) { quran.edit("Recent", "revising" to "What you repeat every day for now") }, 2)
        page.put(item("Old, in turn", if (held == 0) "Mark a juz above to start" else Juz.label(rev), ink, rowTile(Pic.BOOKS)), 2)
        page.put(col { saying(Texts.refresh, ink) }, 24)
    }

    private fun hearts(): Unit = with(a) {
        head("For how you feel", "Tap what’s closest. Links that come from the text itself or an authentic report come first, and popular habits are marked as that.")
        val pics = mapOf("Anxious" to Pic.WIND, "Sad" to Pic.RAIN, "Overwhelmed" to Pic.WAVE, "Guilty" to Pic.CRACKED, "Alone" to Pic.PALM, "Angry" to Pic.FLAME,
            "Stuck" to Pic.WALL, "Grieving" to Pic.WILTED, "Afraid" to Pic.STORM, "Grateful" to Pic.BLOOM)
        page.cards(2, Hearts.all.map { (f, turns) -> Card(f, pics[f] ?: Pic.HEART) { s.show {
                put(title(f, ink, 24f), 18)
                turns.forEach { t -> put(col {
                    put(label(t("{0}, surah {1}", t.name, t.surah), 17f, ink.text, BOLD)); put(small(t.why, ink), 2); put(arabic(t.ar, ink.text, 24f), 10); spelled(t.ar, ink); if (Say.meaning(t.en)) put(label(t.en, 15f, ink.soft), 6)
                    put(label(t("{0}. {1}", t.verse, t.note), 13.5f, if (t.firm) ink.gold else ink.soft, MEDIUM), 4)
                }, 22) }
                put(small(Hearts.CARE, ink), 22); put(button("Close", ink, false) { s.close() }, 16)
            } } }, 22)
        page.put(small(Hearts.CARE, ink), 22)
    }

    // ---- library ----

    private fun library(): Unit = with(a) {
        head("Library", "What your day is built on, in Arabic and English, with where each one is from.")
        val pics = mapOf("The prayers" to Pic.RUG, "The morning" to Pic.MORNING, "The evening and night" to Pic.MOON, "Quran" to Pic.QURAN, "Friday" to Pic.MINBAR, "Ramadan" to Pic.LANTERN, "Fasting" to Pic.CALMOON, "Food" to Pic.MEAL, "Travel" to Pic.PLANE)
        page.cards(2, Texts.behind.map { (t, l) -> Card(t, pics[t] ?: Pic.BOOKS, l.take(2).joinToString(t(", ")) { it.first } + if (l.size > 2) t(", and {0} more", l.size - 2) else "") { open("library $t") } }, 20)
        page.put(small("Each one is quoted from the collection named under it. Have a scholar you trust look them over before you teach from them.", ink), 14)
    }

    private fun shelf(x: Pair<String, List<Pair<String, com.samisalah.zawiya.core.Saying>>>): Unit = with(a) {
        head(x.first)
        x.second.forEachIndexed { i, (t, y) -> page.put(col { put(label(t, 18f, ink.text, BOLD)); put(col { saying(y, ink) }, 10) }, if (i == 0) 24 else 22); if (i < x.second.lastIndex) page.put(View(this), 22, FILL, dp(1)).setBackgroundColor(ink.line) }
        val mine = App.prefs.minimums.map { it.id }; val segs = mapOf("The morning" to listOf("adhkar-am", "duha", "qaylulah"), "The evening and night" to listOf("dua-asr", "adhkar-pm"), "Quran" to listOf("tilawah", "hifz", "murajaah"), "Friday" to listOf("kahf", "salawat"))[x.first] ?: return@with
        section("Make it a habit"); segs.mapNotNull(Library::get).forEach { i -> page.put(picRow(Pic.TICK, i.title, if (i.id in mine) "On your day" else t("{0} min", i.minutes), end = if (i.id in mine) doneBadge() else creamLink("Add") { habits.add(i) }), 8) }
    }

    private fun nights(): Unit = with(a) {
        val all = Engine.nights(28); head("Nights", "Each day is a star with eight points. Every part of it you keep lights one up.")
        page.put(NightsView(this, all), 24)
        val lit = all.filterNotNull(); page.put(label(if (lit.isEmpty()) "Your first star starts today." else t("{0} full, {1} points lit in {2}", lit.count { it.size == 8 }, lit.sumOf { it.size }, Reports.plural(lit.size, "day")), 16f, ink.text, MEDIUM), 16)
        val why = listOf("Prayed", "Read, memorized or revised", "Prayed", "Finished something", "Prayed", "Prayed", "Time with your family", "Prayed")
        page.put(col { POINTS.forEachIndexed { i, (n, k) -> put(row { minimumHeight = dp(40); put(View(this@with).apply { background = box(k, 0, 7) }, 0, dp(14), dp(14)); put(label(n, 15.5f, ink.text, MEDIUM), 12, dp(92)); put(label(why[i], 15f, ink.soft), 0, 0, WRAP, 1f) }) } }, 18)
        page.put(small("Family lights up when you tick family time on your day.", ink), 10)
    }

    // ---- add-ons ----

    private fun addons(): Unit = with(a) {
        val p = App.prefs; head("Add-ons", "Extras you can turn on or leave off. The day works without any of them.")
        if (p.shows("lockins") || p.shows("closed")) section("Places and focus", top = 26)
        rows(14,
            "lockins" gives { put(item("Lock-ins", if (p.lockIns.isEmpty()) "The gym, or anywhere you promised to be" else p.lockIns.joinToString(t(", ")) { it.title }, ink, rowTile(picFor("lock-ins"))) { open("lock-ins") }.apply { tag = "lock-ins" }) },
            "closed" gives { put(item("What stays closed", "Reels, Shorts, sites, and lowering your gaze", ink, rowTile(picFor("closed"))) { open("closed") }.apply { tag = "closed" }) },
        )
        // at level 1 it has its own row at the top of the Zawiya page
        val guide = if (p.level != 1) arrayOf<Pair<String?, LinearLayout.() -> Unit>>("guide" gives { put(guideRow(this@with)) }) else emptyArray()
        if (guide.isNotEmpty() || listOf("sunnah", "friday", "ramadan", "wudu", "makeups", "duas", "khutbah", "dhikr").any(p::shows)) section("Worship")
        rows(14, *guide,
            "sunnah" gives { put(switch("The sunnahs on your day", "The twelve rakat, Duha, witr and the last third", p.sunnahOn, icon = rowTile(picFor("sunnah"))) { on -> flip("sunnahOn", on) }) },
            "friday" gives { put(switch("Friday extras", "Ghusl, al-Kahf and salawat", p.fridayOn, icon = rowTile(picFor("friday"))) { on -> flip("fridayOn", on) }) },
            "ramadan" gives { put(switch("Ramadan days", "Suhoor, iftar and Taraweeh, by the Hijri date", p.ramadanOn, icon = rowTile(picFor("ramadan"))) { on -> flip("ramadanOn", on) }) },
            "wudu" gives {
                put(switch("Wudu check", "Asks now and then if you still have it", p.wuduOn, icon = rowTile(picFor("wuducheck"))) { on -> flip("wuduOn", on) })
                if (p.wuduOn) put(col { put(small("Ask every", ink)); put(pills(listOf(60, 90, 120), p.wuduEveryMin, { if (it % 60 == 0) t("{0} h", it / 60) else t("{0} min", it) }) { p.wuduEveryMin = it; com.samisalah.zawiya.guard.Beat.schedule(this@with); draw(true) }, 6); pad(0, 0, 0, dp(14)) })
            },
            "makeups" gives {
                put(switch("Make ups", "Count down prayers you missed when you were younger", Engine.makeUpsOn(), icon = rowTile(picFor("makeups"))) { on -> flip("makeUps", on) })
                if (Engine.makeUpsOn()) put(item("Open make ups", t("{0} left", Say.number(Engine.owed().values.sum())), ink, rowTile(picFor("makeups"))) { open("makeups") }.apply { tag = "makeups" })
            },
            (listOf("duas", "khutbah", "dhikr").firstOrNull(p::shows) ?: "dhikr") gives { moments.worship(this) },
        )
        women()
        if (p.shows("stand") || p.shows("lights")) section("At home")
        rows(14,
            "stand" gives { put(item("Prayer stand", if (p.standOn) "On" else "Set your phone down to pray, and it goes quiet", ink, rowTile(picFor("stand"))) { open("stand") }.apply { tag = "stand" }) },
            "lights" gives { put(item("Lights", if (p.homeUrl.isEmpty()) "They change as a prayer’s time runs out" else "Connected to Home Assistant", ink, rowTile(picFor("lights"))) { open("lights") }.apply { tag = "lights" }) },
        )
        page.put(small("On the Home Screen, hold an empty spot and look under Widgets for Zawiya, for the next prayer at a glance.", ink), 18)
    }

    /** Days without prayer. It lives in Add-ons and under Apps. */
    private fun MainActivity.women() {
        val p = App.prefs
        section("For women")
        page.put(card(ink) {
            pad(dp(18), dp(4), dp(18), dp(4))
            put(switch("Days without prayer", "For a period, or after birth", p.restOn, icon = rowTile(picFor("rest"))) { on ->
                // otherwise it would be a way around strict mode
                if (on && p.strict) { s.say("Turn strict mode off first, then turn this on."); draw(true); return@switch }
                // no panel here: nothing may stand between this and the switch under it
                p.restOn = on; if (!on) Engine.setRest(false); draw(true)
            })
            if (p.restOn) {
                if (!Engine.resting) put(small("Nothing changes until you switch on “I’m not praying these days”.", ink).apply { pad(0, 0, 0, dp(8)) })
                put(rule(ink), 0, FILL, dp(1))
                put(switch("I’m not praying these days", if (Engine.resting) t("Since {0}. Turn it off when you’re praying again", Say.short(Engine.date(p.restFrom))) else "Nothing closes for prayer, no adhan, and nothing counts as missed", Engine.resting, icon = rowTile(Pic.PERIOD)) { Engine.setRest(it); draw(true) })
                put(small("Adhkar, dua and the rest of your day stay as they are. If it began or ended during a prayer’s time, ask someone you trust whether to make that one up. Scholars differ. Fasts missed in Ramadan are made up, prayers aren’t. Bukhari 321, Muslim 335. This stays on your phone.", ink).apply { pad(0, dp(4), 0, dp(14)) })
            }
        }, 14)
    }

    private fun makeUps(): Unit = with(a) {
        val left = Engine.owed(); val total = left.values.sum(); val done = App.store.qada(today.toString())
        head("Make ups", "One with each prayer is a fine pace. Steady is the goal, not fast.")
        if (left.isEmpty() || total == 0 && App.prefs.owedFrom.isEmpty()) {
            page.put(card(ink) { put(label("How many are there?", 19f, ink.text, BOLD)); put(small("An honest estimate is enough. You can change it any time.", ink), 4); put(button("Work it out", ink, true) { estimate() }, 16); if (App.prefs.unloadAt != 0L) put(button("Bring it from Unload", ink, false) { fromUnload() }, 10) }, 22); return@with
        }
        page.put(label(Say.number(total), 46f, ink.text, BOLD), 20); page.put(label(t("left. {0}", if (done.values.sum() == 0) "None yet today" else t("{0} today", done.values.sum())), 16f, ink.soft))
        val days = (29 downTo 0).map { App.store.qada(today.minusDays(it.toLong()).toString()).values.sum() }; val per = days.sum() / 30.0
        if (total > 0) page.put(small(if (per < .5) t("With one after each prayer, you’d finish around {0}.", Say.month(today.plusDays((left.values.max()).toLong()))) else t("At your pace, {0} a day, you’d finish around {1}.", String.format(Locale.US, "%.0f", per), Say.month(today.plusDays((total / per).toLong()))), ink), 6)
        page.put(card(ink) { pad(dp(18), dp(6), dp(12), dp(6)); left.entries.forEachIndexed { i, (x, n) -> if (i > 0) put(rule(ink), 0, FILL, dp(1)); put(row { minimumHeight = dp(66)
            put(col { put(label(x.label, 17f, ink.text, MEDIUM)); put(small(t("{0} left", Say.number(n)), ink), 1) }, 0, 0, WRAP, 1f)
            put(stepper(t("{0} make ups prayed today", x.label), "${done[x.id] ?: 0}", ink, if ((done[x.id] ?: 0) > 0) ({ Engine.giveBack(x); draw(true) }) else null, if (n > 0) ({ Engine.madeUp(x); draw(true) }) else null), 8, WRAP) }) } }, 20)
        page.put(small("The number between the buttons is how many you made up today.", ink), 8)
        page.put(col { saying(Texts.steady, ink) }, 24); page.put(link("Change how many are left", ink) { estimate() }, 14, WRAP)
    }

    private fun estimate() {
        var y = 1; var m = 0
        s.show {
            put(a.title("About how long did you miss?", ink, 22f), 18); put(a.small("It sets the same number for each of the five. You can fix one prayer on its own below.", ink), 5); val b = a.col(); put(b, 12)
            fun n() = Math.round(y * 365.25 + m * 30.4).toInt()
            fun fill() { b.removeAllViews(); with(b) {
                put(a.row { put(a.label("Years", 16f, ink.text), 0, 0, WRAP, 1f); put(a.stepper("years", "$y", ink, if (y > 0) ({ y--; fill() }) else null) { y++; fill() }, 0, WRAP) }); put(a.row { put(a.label("Months", 16f, ink.text), 0, 0, WRAP, 1f); put(a.stepper("months", "$m", ink, if (m > 0) ({ m--; fill() }) else null, if (m < 11) ({ m++; fill() }) else null), 0, WRAP) }, 10)
                put(a.label(t("{0} of each, {1} in all", Say.number(n()), Say.number(n() * 5)), 17f, ink.gold, MEDIUM), 14)
            } }
            fill(); put(a.button("Set them all", ink, true) { val k = n(); Prayer.entries.forEach { Engine.setLeft(it, k) }; App.prefs.makeUps = true; s.close(); a.draw(true) }, 20)
            put(a.button("Set them one by one", ink, false) { each5() }, 10); put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }

    private fun each5() {
        val now = Engine.owed()
        s.show {
            put(a.title("How many are left?", ink, 22f), 18)
            val v = Prayer.entries.map { p -> val f = a.field("${now[p] ?: 0}", p.label).apply { inputType = InputType.TYPE_CLASS_NUMBER; id = android.view.View.generateViewId() }; put(a.row { put(a.label(p.label, 16f, ink.text, MEDIUM).apply { labelFor = f.id }, 0, 0, WRAP, 1f); put(f, 12, a.dp(140)) }, 10); p to f }
            put(a.button("Save", ink, true) { v.forEach { (p, f) -> f.text.toString().trim().toIntOrNull()?.let { Engine.setLeft(p, it.coerceIn(0, 99_999)) } }; App.prefs.makeUps = true; s.close(); a.draw(true) }, 20); put(a.button("Cancel", ink, false) { s.close() }, 10)
        }
    }

}

/** Thirty doorways, one for each juz: empty, half lit while he works on it, and full once he knows it. */
@SuppressLint("ViewConstructor")
class JuzView(c: Context, private val map: String, private val tap: (Int) -> Unit) : android.view.ViewGroup(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path(); private val cols = 6
    init {
        setWillNotDraw(false)
        for (n in 1..30) addView(View(c).apply { isClickable = true; isFocusable = true; background = press(); contentDescription = t("Juz {0}, {1}", n, when (map[n - 1]) { '#' -> "memorized"; '-' -> "working on it"; else -> "not yet" }); setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); tap(n) } })
    }
    private val rowH get() = context.dp(64)
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), rowH * 5)
    override fun onLayout(ch: Boolean, l: Int, t: Int, r: Int, b: Int) { val w = width / cols; for (i in 0 until childCount) getChildAt(i).layout(i % cols * w, i / cols * rowH, (i % cols + 1) * w, (i / cols + 1) * rowH) }
    override fun onDraw(g: Canvas) {
        val w = width / cols.toFloat(); val dp = context.dp(1).toFloat(); val dw = minOf(w - 8 * dp, 50 * dp); val dh = rowH - 8 * dp
        for (i in 0 until 30) {
            val x = (i % cols + .5f) * w; val base = (i / cols + 1f) * rowH - 3 * dp; val s = map[i]
            Niche.carve(g, p, path, x, base, dw, dh, if (s == '#') Night.accent else mix(Night.bg, Night.edge, .35f))
            if (s == '-') { g.save(); g.clipRect(x - dw, base - dh * .45f, x + dw, base); Niche.carve(g, p, path, x, base, dw, dh, 0xFFE2A94C.toInt()); g.restore() }
            p.style = Paint.Style.FILL; p.color = if (s == '#') Night.onAccent else if (s == '-') INK else Night.text; p.typeface = MEDIUM; p.textAlign = Paint.Align.CENTER; p.textSize = 15f * resources.displayMetrics.scaledDensity
            g.drawText("${i + 1}", x + 1.5f * dp, base - dh * .30f, p)
        }
    }
}

/** How far along something is. */
@SuppressLint("ViewConstructor")
class Bar(c: Context, part: Float) : View(c) {
    var part = part; set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) { val h = height.toFloat(); p.color = mix(Night.bg, Night.edge, .35f); g.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2, h / 2, p); if (part > 0) { p.color = Night.gold; g.drawRoundRect(0f, 0f, maxOf(h, width * part), h, h / 2, h / 2, p) } }
}

object Qibla {
    private const val LAT = 21.4225241; private const val LNG = 39.8261818
    /** Degrees clockwise from true north, along the shortest way around the earth. */
    fun bearing(lat: Double, lng: Double): Double { val a = Math.toRadians(lat); val b = Math.toRadians(LAT); val d = Math.toRadians(LNG - lng); return (Math.toDegrees(atan2(sin(d), cos(a) * tan(b) - sin(a) * cos(d))) + 360) % 360 }
}

/** A compass whose doorway faces the Kaaba. */
@SuppressLint("ViewConstructor")
class QiblaView(c: Context, private val bearing: Double, lat: Double, lng: Double) : View(c), SensorEventListener {
    private val sm = c.getSystemService(SensorManager::class.java); private val sensor: Sensor? = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    val works get() = sensor != null
    private val off = GeomagneticField(lat.toFloat(), lng.toFloat(), 0f, System.currentTimeMillis()).declination
    private var north = 0f; private var near = false; private val m = FloatArray(9); private val o = FloatArray(3)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path(); private val kaaba = c.getDrawable(R.drawable.ic_kaaba)!!.mutate()
    init { contentDescription = t("Compass. The qibla is {0} degrees from north", Math.round(bearing)) }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); sensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) } }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); sm.unregisterListener(this) }
    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
    override fun onSensorChanged(e: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(m, e.values); SensorManager.getOrientation(m, o)
        val t = Math.toDegrees(o[0].toDouble()).toFloat() + off; var d = (t - north) % 360; if (d > 180) d -= 360; if (d < -180) d += 360; north += d * .25f
        val on = Math.abs(((bearing - north) % 360 + 540) % 360 - 180) < 4
        if (on && !near) performHapticFeedback(HapticFeedbackConstants.CONFIRM); near = on; invalidate()
    }
    override fun onMeasure(w: Int, h: Int) = MeasureSpec.getSize(w).let { val k = minOf(it, context.dp(320)); setMeasuredDimension(it, k) }
    override fun onDraw(g: Canvas) {
        val x = width / 2f; val y = height / 2f; val r = height * .46f; val dp = context.dp(1).toFloat()
        p.style = Paint.Style.FILL; p.color = Night.panel; g.drawCircle(x, y, r, p)
        g.save(); g.rotate(-north, x, y)
        for (i in 0 until 72) { p.color = if (i % 18 == 0) Night.text else Night.edge; p.strokeWidth = (if (i % 18 == 0) 2.4f else 1.2f) * dp; g.drawLine(x, y - r + 6 * dp, x, y - r + (if (i % 18 == 0) 18 else if (i % 6 == 0) 13 else 10) * dp, p); g.rotate(5f, x, y) }
        p.typeface = BOLD; p.textAlign = Paint.Align.CENTER; p.textSize = 17 * dp
        listOf("N", "E", "S", "W").forEach { p.color = if (it == "N") Night.warn else Night.text; g.drawText(it, x, y - r + 38 * dp, p); g.rotate(90f, x, y) }
        g.rotate(bearing.toFloat(), x, y)
        val base = y - r * .12f; p.color = if (near) Night.accent else 0xFF6C82C4.toInt(); Niche.path(path, x, base, r * .46f, r * .62f, .84f); g.drawPath(path, p)
        val k = (r * .13f).toInt(); kaaba.setTint(if (near) Night.onAccent else WHITE); kaaba.setBounds(x.toInt() - k, (base - r * .12f).toInt() - 2 * k, x.toInt() + k, (base - r * .12f).toInt()); kaaba.draw(g); g.restore()
        p.color = if (near) Night.gold else Night.text; path.reset(); path.moveTo(x, y - r - 1 * dp); path.lineTo(x - 9 * dp, y - r - 15 * dp); path.lineTo(x + 9 * dp, y - r - 15 * dp); path.close(); g.drawPath(path, p)
    }
}
