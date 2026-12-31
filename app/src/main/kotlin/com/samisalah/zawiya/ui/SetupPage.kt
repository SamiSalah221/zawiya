package com.samisalah.zawiya.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.RippleDrawable
import android.location.Location
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Cities
import com.samisalah.zawiya.core.City
import com.samisalah.zawiya.core.Closes
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Method
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Setup
import com.samisalah.zawiya.core.SetupFacts
import com.samisalah.zawiya.core.SetupSkies
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.core.Step
import com.samisalah.zawiya.core.Style
import com.samisalah.zawiya.core.Trying
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.SetupGate
import com.samisalah.zawiya.guard.Trial
import com.samisalah.zawiya.guard.Where

/**
 * The first time setup: one question a screen, with no bar along the bottom. It sits over the rest of the app until it's finished.
 * A day passes as they go, from Fajr's sky to Isha's. Words stand on the sky, anything to read at length on paper, and the button that
 * moves someone forward is at the bottom of every screen.
 */
internal class SetupPage(private val a: MainActivity) {
    private val p get() = App.prefs

    private var root: SetupRoom? = null
    private var scroller: ScrollView? = null
    private var drawn: Step? = null
    private var top = 0
    private var bottom = 0

    // what this screen is waiting for, or has to say. None of it needs to outlive the screen
    private var finding = false
    private var notFound = false
    private var refused = false
    private var trying = false
    private var stopped = false
    private var cut = false
    private var fresh = false
    private var itsOn = false
    private var typed = ""
    private var cities: Cities? = null
    /** The words on this step's sky, and on the ground under it. */
    private var ink: Ink = skyInk(Hours.FAJR)
    private var ground: Ink = ink

    /** Where the phone is. Tests stand in for it. */
    var finder: ((Location?) -> Unit) -> Unit = { a.here(it) }

    val up: Boolean get() = p.setup.isNotEmpty() && p.setup != Step.DONE.id
    private val at: Step get() = Step.of(p.setup) ?: Step.HELLO
    /** The page's colors: the sky of the step it's on. */
    fun colors(): Ink = skyInk(SetupSkies.hour(Setup.settle(at, facts())))
    private fun facts() = SetupFacts(Closing.enabled(a), Closing.reminds, p.placed)
    val canGoBack: Boolean get() = Setup.back(at, facts()) != null
    /** Too little height, or letters too big for it, to keep buttons still at the bottom. */
    private val short: Boolean get() = a.resources.configuration.let { it.screenHeightDp / it.fontScale < 520f }

    // ---- moving ----

    private fun move(to: Step, forward: Boolean = true) {
        if (to != at) { finding = false; notFound = false; trying = false; stopped = false; cut = false }
        if (to != Step.CITY) refused = false
        p.setup = to.id
        if (to == Step.DONE) { if (!p.setupEnded) SetupGate.ended(); remove(); a.go(MainActivity.DAY); return }
        // the last screens are where prayers start to count, even if they never tap the button on them
        if (forward && (to == Step.READY || to == Step.NOLOCK)) SetupGate.ended() else SetupGate.moved()
        a.draw()
    }

    private fun next() = move(Setup.next(at, facts()))

    fun goBack() { val to = Setup.back(at, facts()); if (to == null) a.finish() else move(to, false) }

    /** One of Android's own pages. What it was is kept, so coming back lands on the right step, even if Zawiya was closed meanwhile. */
    private fun away(went: String, i: Intent) {
        p.setupWent = went
        if (went == Setup.ACCESS) p.setupWait = App.now() + SetupGate.WAIT
        try { a.leave(i) } catch (e: Exception) { p.setupWent = ""; a.sheets.say("Your phone wouldn’t open that page.") }
    }

    private fun access() = away(Setup.ACCESS, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    private fun info() = away(Setup.INFO, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.packageName}")))

    /** Called before the screen is drawn again, each time Zawiya comes to the front. */
    fun resumed() {
        if (!up) return
        val from = at; val went = p.setupWent; p.setupWent = ""
        val to = Setup.returned(from, went, facts())
        if (to == from) return
        if (to == Step.ALERTS && from != Step.AWAKE && Closing.enabled(a)) itsOn = true
        p.setup = to.id
        if (to == Step.NOLOCK) SetupGate.ended() else SetupGate.moved()
    }

    /** Android's answer to one of the questions asked here. */
    fun answered(q: Int, r: IntArray) {
        // nothing in it means the question was cut off, not answered
        if (r.isEmpty()) return
        if (q == PLACE && at == Step.PLACE) {
            if (a.has(Manifest.permission.ACCESS_FINE_LOCATION)) find() else { refused = true; move(Step.CITY) }
        }
        if (q == ALERTS && at == Step.ALERTS) next()
    }

    /** A copy picked on hello. It's put back, and setup goes on with what this phone still needs. */
    fun brought(text: String?) {
        if (at != Step.HELLO) return
        try { Copy.bring(text!!) } catch (e: Exception) { a.sheets.say("That isn’t a Zawiya copy. Nothing changed."); return }
        Engine.timesChanged()
        move(Setup.brought(facts()))
        a.sheets.say("It’s all back.")
    }

    private fun locate() {
        if (finding) return
        if (a.has(Manifest.permission.ACCESS_FINE_LOCATION)) find() else a.allow(PLACE, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    private fun find() {
        finding = true; notFound = false; a.draw()
        finder answer@{ l ->
            if (a.isDestroyed || at != Step.PLACE || !finding) return@answer
            finding = false
            if (l == null) { notFound = true; a.draw() }
            else { p.place = ""; p.lat = l.latitude; p.lng = l.longitude; Engine.timesChanged(); Beat.schedule(a); GuardService.poke(); move(Step.TIMES) }
        }
    }

    private fun picked(x: City) { Where.pick(x); typed = ""; hideKeys(); move(Step.TIMES) }
    private fun hideKeys() { root?.let { a.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(it.windowToken, 0) } }

    private fun pickLevel(n: Int) {
        val start = Setup.start(n, p.level)
        p.level = n
        // nothing can close yet, so this is written straight down
        if (start != null) { p.closing = start.style.id; p.gentleMin = start.minutes; p.wallahi = start.wallahi }
        next()
    }

    private fun choose(x: Style) {
        if (x == Style.GENTLE && Closing.style != Style.GENTLE) p.gentleMin = Closes.USUAL
        p.closing = x.id; a.draw()
    }

    /** From the reminder only ending: whoever chose only a reminder gets a way of closing back, then the switch. */
    private fun turnOn() {
        if (Closing.reminds) p.closing = (if (p.level == Stage.NEW.n) Style.GENTLE else Style.FULL).id
        // nothing closes while they're at the switch again, and it brings them back
        p.setupEnded = false; p.setupTold = false
        move(Step.WHY, false)
    }

    private fun test() {
        if (!Closing.enabled(a)) { move(Step.SWITCHON, false); return }
        cut = false
        if (GuardService.trial()) { trying = true; stopped = false } else stopped = true
        a.draw()
    }

    // ---- the frame around every screen ----

    fun insets(t: Int, b: Int) { top = t; bottom = b; root?.let(::margins) }
    /** The sky runs up behind the status bar and down to the edge, so only what's on it is moved in. */
    private fun margins(v: SetupRoom) = v.column.setPadding(0, top, 0, bottom)

    private fun remove() {
        val v = root ?: return
        a.frame.removeView(v); root = null; scroller = null; drawn = null
        a.scroll.visibility = View.VISIBLE
    }

    /** Draws the step they're on. False when there's no setup to show, and the rest of the app draws as usual. */
    fun render(): Boolean {
        if (!up) { remove(); return false }
        val s = Setup.settle(at, facts())
        if (s != at) p.setup = s.id
        fresh = drawn != s
        val keep = if (drawn == s) scroller?.scrollY ?: 0 else 0
        root?.let(a.frame::removeView)

        val hour = SetupSkies.hour(s)
        ink = skyInk(hour)
        // on a short screen the buttons are in the page, up on the sky
        ground = if (short) ink else SetupSkies.foot(hour).let { Ink(it, it, ink.text, ink.text, ink.line, ink.edge, ink.accent, ink.onAccent, ink.gold, ink.warn) }
        val content = a.col { pad(a.dp(16), a.dp(if (short) 6 else 22), a.dp(16), a.dp(16)) }
        val actions = a.col { if (short) pad(0, a.dp(14), 0, 0) else pad(a.dp(16), a.dp(10), a.dp(16), a.dp(14)) }
        // the faded edge says there's more below
        val scroll = ScrollView(a).apply { isVerticalScrollBarEnabled = false; isFillViewport = true; isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(a.dp(36)); addView(content) }
        val header = FrameLayout(a).apply {
            minimumHeight = a.dp(if (short) 50 else 62)
            addView(DayDots(a, Hours.all.indexOf(hour), short), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
            if (s != Step.HELLO) addView(a.row {
                gravity = Gravity.CENTER; background = RippleDrawable(ColorStateList.valueOf(0x33808080), a.box(0, ink.line, 24), a.box(Color.WHITE, 0, 24))
                isClickable = true; isFocusable = true; contentDescription = t("Back"); setOnClickListener { goBack() }
                put(a.icon(R.drawable.ic_back, ink.text, 22), 0, a.dp(22), a.dp(22))
            }, FrameLayout.LayoutParams(a.dp(48), a.dp(48), Gravity.START or Gravity.CENTER_VERTICAL).apply { marginStart = a.dp(8) })
        }
        val all = SetupRoom(a, hour, short, header, scroll, content, actions)
        a.scroll.visibility = View.GONE
        a.frame.addView(all, a.frame.indexOfChild(a.scroll) + 1, FrameLayout.LayoutParams(FILL, FILL))
        margins(all); root = all; scroller = scroll; drawn = s

        screen(s, content, actions)
        if (short) content.put(actions, 0) else if (actions.childCount == 0) actions.visibility = View.GONE
        if (itsOn) { itsOn = false; a.sheets.say("It’s on.") }
        a.each = { if (trying && !Trial.on) { trying = false; if (at == Step.TRY) { if (Trial.seen) next() else { cut = true; a.draw() } } } }
        if (keep > 0) scroll.post { scroll.scrollTo(0, keep) }
        return true
    }

    // ---- pieces ----

    private fun LinearLayout.heading(s: String) {
        put(a.title(s, ink, if (short) 24f else 31f).centred(), 0)
        named(t(s))
    }
    /** A screen reader says the new screen's name, once, and not again when the same screen is drawn over. */
    private fun named(s: String) { if (fresh) root?.accessibilityPaneTitle = s }
    private fun LinearLayout.words(s: String, top: Int = 10) = put(a.label(s, if (short) 15f else 17f, ink.text, MEDIUM).centred(), top)
    private fun LinearLayout.note(s: String) = put(a.label(s, 16f, ink.text, BOLD).centred(), 16)
    private fun LinearLayout.gap() = if (childCount == 0) 0 else 11
    /** The one gold button. */
    private fun LinearLayout.main(s: String, tap: () -> Unit) = put(a.button(s, ground, true, null, tap).apply {
        minimumHeight = a.dp(60)
        // where the gold is nearly the color of what's behind it, an edge in the hour's deep color keeps it a button
        if (Colors.contrast(Hours.GOLD, ground.bg) < 1.6) foreground = a.box(Color.TRANSPARENT, 0, 30).apply { setStroke(a.dp(2), SetupSkies.hour(at).page) }
    }, gap())
    /** The quiet ways out, under it. */
    private fun LinearLayout.other(s: String, tap: () -> Unit) = put(a.link(s, ground, tap).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }, 2)
    /** A wide picture card, ringed in gold when it's the one picked. */
    private fun LinearLayout.pick(s: String, pic: Pic, on: Boolean, top: Int, sub: String? = null, tap: () -> Unit) = put(a.choice(s, ink, true, pic, sub, tap).apply {
        isSelected = on
        if (on) foreground = a.box(Color.TRANSPARENT, 0, 24).apply { setStroke(a.dp(4), Hours.GOLD) }
    }, top)
    private fun LinearLayout.card(f: LinearLayout.() -> Unit) = put(a.card(PAPER) { pad(a.dp(18), a.dp(4), a.dp(16), a.dp(4)); f() }, 16)
    private fun LinearLayout.line() = put(a.rule(PAPER), 0, FILL, a.dp(1))
    private fun tick(on: Boolean) = a.row { put(TickView(a, PAPER.gold, PAPER.edge, on, true).apply { isClickable = false; isFocusable = false }, 0, a.dp(44), a.dp(44)) }

    /** The row to look for in the phone's settings, with its switch on. */
    private fun LinearLayout.settingsRow() {
        val name = a.getString(R.string.service_name)
        put(a.col {
            background = a.box(PAPER.panel, 0, 28); pad(a.dp(12), a.dp(14), a.dp(12), a.dp(12))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES; isFocusable = true; contentDescription = t("{0}. {1}", t("Accessibility"), name)
            put(a.col {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                put(a.label("Accessibility", 15f, PAPER.soft, MEDIUM) { pad(a.dp(6), 0, a.dp(6), 0) })
                put(a.col {
                    background = a.box(WHITE, 0, 20).apply { setStroke(a.dp(4), Hours.GOLD) }; pad(a.dp(12), a.dp(14), a.dp(12), a.dp(14))
                    val pic = ImageView(a).apply { setImageResource(Pic.LOCK.res); background = a.box(Pic.LOCK.color, 0, 14); setPadding(a.dp(5), a.dp(5), a.dp(5), a.dp(5)) }
                    val words = a.label(name, 17f, PAPER.text, BOLD)
                    val on = SwitchView(a, true, SWITCHED)
                    // with large letters the name has a line of its own, so no word of it is broken
                    val stacked = a.big >= 1.3f || a.resources.configuration.screenWidthDp < 340
                    put(a.row {
                        put(pic, 0, a.dp(48), a.dp(48))
                        if (stacked) put(View(a), 0, 0, 1, 1f) else put(words, 12, 0, WRAP, 1f)
                        put(on, 12, WRAP, WRAP)
                    })
                    if (stacked) put(words, 10)
                }, 10)
                put(View(a).apply { background = a.box(0x1F6B4630, 0, 20) }, 10, FILL, a.dp(44))
            })
        }, 22)
    }

    // ---- the screens ----

    private fun screen(s: Step, c: LinearLayout, b: LinearLayout) {
        when (s) {
            Step.HELLO -> hello(c, b); Step.LANGS -> langs(c); Step.LEVEL -> level(c); Step.PLACE -> place(c, b); Step.CITY -> city(c, b)
            Step.TIMES -> times(c, b); Step.METHOD -> method(c, b); Step.FIRM -> firm(c, b); Step.WHY -> why(c, b); Step.HELD -> held(c, b)
            Step.SWITCHON -> switchOn(c, b); Step.ALERTS -> alerts(c, b); Step.AWAKE -> awake(c, b); Step.TRY -> tryIt(c, b)
            Step.READY -> ready(c, b); Step.NOLOCK -> noLock(c, b); Step.DONE -> Unit
        }
    }

    private fun hello(c: LinearLayout, b: LinearLayout) {
        c.addView(KhattView(a, "zawiya", ink.text, if (short) 40 else 52, 220), LinearLayout.LayoutParams(WRAP, WRAP).apply { gravity = Gravity.CENTER_HORIZONTAL })
        c.put(a.title("Welcome to Zawiya", ink, if (short) 24f else 31f).centred(), 8)
        named(t("Welcome to Zawiya"))
        c.words("Zawiya helps you pray on time. At prayer time it can close your phone until you’ve prayed.")
        // by the button, unless it takes too much of the screen there
        val by = if (short || a.big >= 1.3f) c else b
        by.pick(Words.lang.label, Pic.LANG, false, if (by === c) 20 else 0, "Tap to change the language") { move(Step.LANGS) }
        b.main("Continue") { next() }
        b.other("I have a saved copy") { a.file(16, "*/*") }
    }

    private fun langs(c: LinearLayout) {
        c.heading("Language")
        val own = App.app.picked
        c.card {
            fun one(l: Lang?, name: String, sub: String) = put(a.item(name, sub, PAPER, null, tick(own == l)) {
                p.setup = Step.HELLO.id
                // picking draws everything again in the new language, the way the other way round
                if (own == l) a.draw() else { App.app.pick(l); a.recreate() }
            }.apply { isSelected = own == l; startAll(this) })
            one(null, "The same as your phone", "")
            Lang.entries.forEach { line(); one(it, it.label, if (it.checked) "" else "Not checked by a native speaker yet") }
        }
    }

    /** Each language's own name lines up with the line under it, whichever way it's written. */
    private fun startAll(v: View) {
        if (v is TextView) v.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        if (v is ViewGroup) for (i in 0 until v.childCount) startAll(v.getChildAt(i))
    }

    private fun level(c: LinearLayout) {
        c.heading("What fits you today?")
        c.words("You can change this any time. Nothing is lost.")
        val pics = mapOf(Stage.NEW to Pic.RUG, Stage.ON_TIME to Pic.ADHAN, Stage.SUNNAH to Pic.BEADS, Stage.FULL to Pic.WORK)
        Stage.entries.forEachIndexed { i, x -> c.pick(x.label, pics.getValue(x), p.level == x.n, if (i == 0) 20 else 12, LevelPage.about.getValue(x)) { pickLevel(x.n) } }
    }

    private fun place(c: LinearLayout, b: LinearLayout) {
        c.heading("Where are you?")
        c.words("Prayer times depend on where you are. This stays on your phone.")
        if (finding) c.note("Finding you")
        if (notFound) c.note("Couldn’t find you. Try by a window, or type your city.")
        b.main("Use my location") { locate() }
        b.other("Type my city") { finding = false; move(Step.CITY, false) }
    }

    private fun city(c: LinearLayout, b: LinearLayout) {
        c.heading("Type your city")
        if (refused) c.note("That’s fine. Type your city instead.")
        c.words("Any town of about 5,000 people or more. The list is inside Zawiya, so nothing is sent anywhere.")
        val f = a.field(typed, "Type a city", PAPER); val list = a.col()
        var found: List<City> = emptyList()
        fun arabic(q: String) = Words.lang.rtl || q.any { it in '\u0600'..'\u06ff' }
        fun look() {
            val q = f.text.toString(); typed = q; list.removeAllViews(); found = emptyList()
            if (Cities.fold(q).length < 2) return
            val r = cities?.find(q, Words.lang.locale, 12) ?: run { list.put(a.small("Getting the list ready", PAPER), 10); return }
            found = r
            if (r.isEmpty()) list.put(a.small("Nothing by that name. Try another spelling, or the closest bigger town.", PAPER), 10)
            val same = r.groupingBy { Where.name(it, arabic(q)) to it.cc }.eachCount()
            r.forEachIndexed { i, x ->
                val n = Where.name(x, arabic(q))
                if (i > 0) list.put(a.rule(PAPER), 0, FILL, a.dp(1))
                list.put(a.item(n, if (same.getValue(n to x.cc) > 1) Where.about(x, true) else Where.about(x), PAPER) { picked(x) }, if (i == 0) 6 else 0)
            }
        }
        c.put(a.card(PAPER) { pad(a.dp(12), a.dp(12), a.dp(12), a.dp(8)); put(f); put(list, 4) }, 16)
        f.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable) = look()
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        })
        look()
        // read once, and kept only while setup is up
        if (cities == null) Thread {
            val x = try { Where.read(a) } catch (e: Exception) { null }
            a.runOnUiThread { if (f.isAttachedToWindow) { cities = x; if (x == null) a.sheets.say("Couldn’t open the list of cities.") else look() } }
        }.start()
        b.main("Use this city") { found.firstOrNull()?.let(::picked) ?: run { f.requestFocus(); a.sheets.say("Type a few letters, then tap your city.") } }
    }

    private fun todays(c: LinearLayout) {
        val slots = Engine.slots(Engine.date())
        c.card {
            slots.forEachIndexed { i, x ->
                if (i > 0) line()
                // on a short screen all five have to show, so the line under each is left out
                val sub = if (p.level != Stage.NEW.n || short) null else when (x.prayer) {
                    Prayer.FAJR -> "Before sunrise, 2 rakat"; Prayer.DHUHR -> "Midday, 4 rakat"; Prayer.ASR -> "Afternoon, 4 rakat"
                    Prayer.MAGHRIB -> "At sunset, 3 rakat"; Prayer.ISHA -> "At night, 4 rakat"
                }
                put(a.row {
                    minimumHeight = a.dp(if (short) 40 else 52); pad(0, a.dp(if (short) 2 else 6), 0, a.dp(if (short) 2 else 6))
                    put(a.col { put(a.label(x.prayer.label, 17f, PAPER.text, MEDIUM)); if (sub != null) put(a.label(sub, 14f, PAPER.soft), 1) }, 0, 0, WRAP, 1f)
                    put(a.label(Engine.hm(x.adhan), 17f, PAPER.gold, MEDIUM), 12, WRAP)
                })
            }
        }
    }

    private fun times(c: LinearLayout, b: LinearLayout) {
        c.heading("Do these look right?")
        val city = Where.city
        c.words(if (city != null) t("Today in {0}. If you know a masjid nearby, compare with its times.", Where.name(city)) else t("Today where you are. If you know a masjid nearby, compare with its times."))
        if (city != null && Where.clockOff()) c.note(t("Your phone’s clock isn’t on {0}’s time, so prayer times will look off until it is.", Where.name(city)))
        todays(c)
        b.main("These look right") { p.method = p.method; next() }
        b.other("They’re off") { move(Step.METHOD, false) }
    }

    private fun method(c: LinearLayout, b: LinearLayout) {
        fun again() { Engine.timesChanged(); Beat.schedule(a); GuardService.poke(); a.draw() }
        c.heading("How they’re worked out")
        c.words("If one is off by more than a few minutes, try another way.")
        c.put(a.card(PAPER) {
            pad(a.dp(12), a.dp(4), a.dp(12), a.dp(4))
            Method.entries.chunked(3).forEach { l -> put(a.pills(l, p.method, { it.label }, PAPER) { p.method = it; again() }, 10) }
            put(a.switch("Later Asr", "When a shadow is twice its length, as the Hanafi school holds", p.laterAsr, PAPER) { p.laterAsr = it; again() }, 10)
        }, 16)
        todays(c)
        b.main("Done") { p.method = p.method; next() }
    }

    private fun firm(c: LinearLayout, b: LinearLayout) {
        c.heading("When it’s time to pray")
        c.words("Calls, maps, your Quran and the clock stay open. There’s always an emergency exit.")
        val on = Closing.style
        val minutes = if (on == Style.GENTLE) Closes.minutes(p.gentleMin) else Closes.USUAL
        c.pick("Close my phone until I’ve prayed", Pic.LOCK, on == Style.FULL, 20) { choose(Style.FULL) }
        c.pick(t("Close it, then open by itself after {0}", Reports.plural(minutes, "minute")), Pic.TIMER, on == Style.GENTLE, 12) { choose(Style.GENTLE) }
        c.pick("Only remind me", Pic.LOUD, on == Style.REMIND, 12) { choose(Style.REMIND) }
        b.main("Continue") { next() }
    }

    private fun why(c: LinearLayout, b: LinearLayout) {
        c.heading("One switch lets Zawiya close your phone")
        c.words("Android calls it Accessibility. Zawiya uses it to see which app is open, so it can close it at prayer time. It never reads your messages.")
        c.words("Android will warn you in strong words. That is normal for any app that can do this.")
        c.settingsRow()
        b.main("Open Accessibility") { access() }
        b.other("Not now") { move(Step.NOLOCK) }
    }

    private fun held(c: LinearLayout, b: LinearLayout) {
        c.heading("Android is holding it back")
        c.words("That happens with apps that don’t come from the store. Open Zawiya’s page, tap the three dots at the top, and choose Allow restricted settings.")
        c.put(MenuDotsView(a), 16)
        c.words(t("On that page the name is {0}.", a.getString(R.string.app_name)))
        b.main("Open that page") { info() }
        b.other("I didn’t see a warning") { move(Step.SWITCHON) }
        b.other("Not now") { move(Step.NOLOCK) }
    }

    private fun switchOn(c: LinearLayout, b: LinearLayout) {
        c.heading("Now switch it on")
        c.words(t("Open Accessibility, tap {0}, switch it on, and choose Allow.", a.getString(R.string.service_name)))
        c.settingsRow()
        b.main("Open Accessibility") { access() }
        b.other("Show me the three dots again") { move(Step.HELD, false) }
        b.other("Not now") { move(Step.NOLOCK) }
    }

    private fun alerts(c: LinearLayout, b: LinearLayout) {
        c.heading("Hear when it’s time")
        c.words("Zawiya can tell you when each prayer starts.")
        b.main("Allow alerts") { if (a.has(Manifest.permission.POST_NOTIFICATIONS)) next() else a.allow(ALERTS, Manifest.permission.POST_NOTIFICATIONS) }
        b.other("Skip") { next() }
    }

    @SuppressLint("BatteryLife")
    private fun awake(c: LinearLayout, b: LinearLayout) {
        c.heading("Keep Zawiya on time")
        c.words("Some phones put apps to sleep to save battery, and then the lock comes late.")
        b.main("Allow") {
            if (a.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(a.packageName)) next()
            else away(Setup.BATTERY, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${a.packageName}")))
        }
        b.other("Skip") { next() }
    }

    private fun tryIt(c: LinearLayout, b: LinearLayout) {
        c.heading("See what closing looks like")
        c.words("This takes ten seconds. It opens by itself, and nothing counts.")
        if (stopped) c.note("The switch is on but not running. Turn it off and on again.")
        if (cut) {
            c.note("The test was cut short.")
            b.main("Try again") { test() }
            b.other("Go on") { next() }
        } else b.main(t("Close my phone for {0} seconds", Trying.SECS)) { test() }
        // only when the test can't run, so nobody is stuck here
        if (stopped) { b.other("Open Accessibility") { access() }; b.other("Not now") { move(Step.NOLOCK) } }
    }

    private fun ready(c: LinearLayout, b: LinearLayout) {
        c.heading("You’re ready")
        val now = App.now()
        val r = Setup.ready(now, Engine.around(now), App.store.prayers(Engine.date(now).minusDays(2).toString()), p.rules, Closing.style, p.countFrom)
        if (r != null) {
            val on = r.on
            c.words(if (on != null) t("{0} is on now. Zawiya starts with {1}, at {2}.", on.label, r.next.label, Engine.hm(r.at)) else t("Your phone closes next at {0}, for {1}.", Engine.hm(r.at), r.next.label), 12)
        }
        b.main("Go to today") { move(Step.DONE) }
    }

    private fun noLock(c: LinearLayout, b: LinearLayout) {
        val told = a.has(Manifest.permission.POST_NOTIFICATIONS)
        c.heading(if (told) "Zawiya will only remind you" else "Your phone won’t close")
        c.words(if (told) "Your phone won’t close. You can turn that on any time on the Apps tab." else "You’ll see prayer times when you open Zawiya. You can turn closing on any time on the Apps tab.")
        b.main("Turn it on") { turnOn() }
        if (!told) b.other("Allow alerts") { a.leave(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.packageName)) }
        b.other("Go to today") { move(Step.DONE) }
    }

    companion object {
        /** The numbers Android's questions come back with. */
        const val PLACE = 21
        const val ALERTS = 22

        /** Cream paper, for anything read at length. */
        private val PAPER = Ink(Hours.CARD, Hours.CARD, Hours.CARD_WORDS, Hours.CARD_SOFT, 0x262A1430, 0xFF8A6A5A.toInt(), Hours.CARD_WORDS, WHITE, 0xFF7A4A12.toInt(), 0xFF8A2F1D.toInt())
        /** The switch in the picture of the phone's settings. */
        private val SWITCHED = Ink(Hours.CARD, Hours.CARD, Hours.CARD_WORDS, Hours.CARD_SOFT, 0, 0, 0xFF2E7D5B.toInt(), WHITE, 0)

        private val skies = HashMap<Hour, Ink>()
        /** One for each sky, so the page can tell by identity that its colors changed. */
        fun skyInk(h: Hour): Ink = skies.getOrPut(h) {
            val soft = h.onSky and 0x00FFFFFF
            Ink(h.skyTop, h.skyTop, h.onSky, h.onSky, soft or 0x40000000, soft or 0x99000000.toInt(), Hours.GOLD, Hours.INK, h.onSky, h.onSky)
        }
    }
}

/** Where the three dots are on the app's own page in the phone's settings. */
@SuppressLint("ViewConstructor")
private class MenuDotsView(c: Context) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val title = t("App info")
    private val menu = t("Allow restricted settings")

    init { contentDescription = t("The three dots are at the top of the page."); minimumHeight = c.dp(120) }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), context.dp(120))

    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val u = context.resources.displayMetrics.density
        fun x(start: Float) = if (RTL) w - start else start
        paint.style = Paint.Style.FILL; paint.color = 0xFFF1F0F4.toInt(); g.drawRoundRect(0f, 0f, w, 120 * u, 18 * u, 18 * u, paint)
        paint.color = 0xFF1B1B1F.toInt(); paint.typeface = MEDIUM; paint.textSize = 17 * u; paint.textAlign = if (RTL) Paint.Align.RIGHT else Paint.Align.LEFT
        g.drawText(title, x(20 * u), 44 * u, paint)
        for (i in 0..2) g.drawCircle(x(w - 32 * u), (26 + i * 12) * u, 3.5f * u, paint)
        paint.color = CORAL; paint.style = Paint.Style.STROKE; paint.strokeWidth = 4 * u; g.drawCircle(x(w - 32 * u), 38 * u, 22 * u, paint)
        paint.style = Paint.Style.FILL; paint.color = WHITE
        g.drawRoundRect(minOf(x(56 * u), x(w - 14 * u)), 70 * u, maxOf(x(56 * u), x(w - 14 * u)), 108 * u, 8 * u, 8 * u, paint)
        paint.color = 0xFF1B1B1F.toInt()
        var size = 16 * u; paint.textSize = size
        while (paint.measureText(menu) > w - 90 * u && size > 9 * u) { size -= u; paint.textSize = size }
        g.drawText(menu, x(70 * u), 95 * u, paint)
    }
}
