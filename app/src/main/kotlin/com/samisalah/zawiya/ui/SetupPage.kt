package com.samisalah.zawiya.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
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
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Cities
import com.samisalah.zawiya.core.City
import com.samisalah.zawiya.core.Closes
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Method
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Setup
import com.samisalah.zawiya.core.SetupFacts
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.core.Step
import com.samisalah.zawiya.core.Style
import com.samisalah.zawiya.core.Trying
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.core.Colors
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
 * Buttons that move someone forward are at the bottom of every screen.
 */
internal class SetupPage(private val a: MainActivity) {
    /** The same colors as the pages inside the app, cream by day and dark by night. */
    private val ink: Ink get() = a.ink
    private val p get() = App.prefs

    private var root: LinearLayout? = null
    private var wall: ArchHead? = null
    private var onWall: LinearLayout? = null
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

    /** Where the phone is. Tests stand in for it. */
    var finder: ((Location?) -> Unit) -> Unit = { a.here(it) }

    val up: Boolean get() = p.setup.isNotEmpty() && p.setup != Step.DONE.id
    private val at: Step get() = Step.of(p.setup) ?: Step.HELLO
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
    /** The wall runs up behind the status bar, so only what's on it is moved down. */
    private fun margins(v: View) {
        (v.layoutParams as? FrameLayout.LayoutParams)?.apply { bottomMargin = bottom; v.layoutParams = this }
        onWall?.setPadding(0, top, 0, 0); wall?.let { it.bar = top + headHeight; it.requestLayout() }
    }
    /** The progress line and the row with the back button. */
    private val headHeight: Int get() = a.dp(if (short) 8 + 5 + 50 else 16 + 5 + 58)

    private fun remove() {
        val v = root ?: return
        a.frame.removeView(v); root = null; wall = null; onWall = null; scroller = null; drawn = null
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

        val content = a.col { pad(a.dp(24), a.dp(10), a.dp(24), a.dp(16)) }
        val actions = a.col { if (short) pad(0, a.dp(14), 0, 0) else pad(a.dp(24), a.dp(14), a.dp(24), a.dp(14)) }
        // the faded edge says there's more below
        val scroll = ScrollView(a).apply { isVerticalScrollBarEnabled = false; isFillViewport = true; isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(a.dp(36)); addView(content) }
        val look = if (ink === Skin.DARK) Colors.SHUT_NIGHT else Colors.SHUT_DAY
        val art = art(s); val greets = s == Step.HELLO
        // a short screen keeps the calligraphy in the page, and only the strip of wall
        val arched = !short && (art != 0 || greets)
        val head = ArchHead(a, ink, if (arched && greets) "zawiya" else null, 0, top + headHeight)
        head.page(ink === Skin.DARK, arched, art, a.dp(if (greets) 200 else 150), a.dp(if (greets) 108 else 84))
        val over = a.col {
            setPadding(0, top, 0, 0)
            put(progress(Setup.share(s), look.onWall), 0).let { (it.layoutParams as LinearLayout.LayoutParams).apply { marginStart = a.dp(24); marginEnd = a.dp(24); topMargin = a.dp(if (short) 8 else 16) } }
            put(a.row {
                pad(a.dp(18), a.dp(if (short) 2 else 8), a.dp(18), 0); minimumHeight = a.dp(if (short) 50 else 58)
                if (s != Step.HELLO) put(a.row {
                    gravity = Gravity.CENTER; background = a.box(0, look.onWall, 24); isClickable = true; isFocusable = true; contentDescription = t("Back"); setOnClickListener { goBack() }
                    put(a.icon(R.drawable.ic_back, look.onWall, 22), 0, a.dp(22), a.dp(22))
                }, 0, a.dp(48), a.dp(48))
            })
        }
        val all = ShutColumn(a).apply {
            setBackgroundColor(ink.bg); isClickable = true
            addView(FrameLayout(a).apply { addView(head, FrameLayout.LayoutParams(FILL, WRAP)); addView(over, FrameLayout.LayoutParams(FILL, WRAP)) }, LinearLayout.LayoutParams(FILL, WRAP))
            put(scroll, 0, FILL, 0, 1f)
            if (!short) put(actions)
        }
        wall = head; onWall = over
        a.scroll.visibility = View.GONE
        a.frame.addView(all, a.frame.indexOfChild(a.scroll) + 1, FrameLayout.LayoutParams(FILL, FILL))
        margins(all); root = all; scroller = scroll; drawn = s

        screen(s, content, actions)
        if (short) content.put(actions, 0)
        if (itsOn) { itsOn = false; a.sheets.say("It’s on.") }
        a.each = { if (trying && !Trial.on) { trying = false; if (at == Step.TRY) { if (Trial.seen) next() else { cut = true; a.draw() } } } }
        if (keep > 0) scroll.post { scroll.scrollTo(0, keep) }
        return true
    }

    /** What stands in the arch on each screen that has one. */
    private fun art(s: Step): Int = when (s) {
        Step.PLACE -> R.drawable.ic_maps; Step.WHY, Step.TRY -> R.drawable.ic_shut; Step.SWITCHON, Step.READY -> R.drawable.ic_check
        Step.ALERTS, Step.NOLOCK -> R.drawable.ic_note; Step.AWAKE -> R.drawable.ic_clock
        else -> 0
    }

    private fun progress(full: Float, color: Int) = a.row {
        background = a.box(color and 0x00FFFFFF or 0x40000000, 0, 3); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        put(View(a).apply { background = a.box(color, 0, 3) }, 0, 0, a.dp(5), full)
        put(View(a), 0, 0, a.dp(5), 1f - full)
    }

    // ---- pieces ----

    private fun LinearLayout.heading(s: String) {
        put(a.title(s, ink, if (short) 24f else 29f), 0)
        named(t(s))
    }
    /** A screen reader says the new screen's name, once, and not again when the same screen is drawn over. */
    private fun named(s: String) { if (fresh) root?.accessibilityPaneTitle = s }
    private fun LinearLayout.words(s: String, top: Int = 10) = put(a.body(s, ink, if (short) 15f else 17f), top)
    private fun LinearLayout.note(s: String) = put(a.label(s, 15f, ink.gold, MEDIUM), 16)
    private fun LinearLayout.main(s: String, tap: () -> Unit) = put(a.button(s, ink, true, null, tap), if (childCount == 0) 0 else 11)
    private fun LinearLayout.other(s: String, tap: () -> Unit) = put(a.button(s, ink, false, null, tap), if (childCount == 0) 0 else 11)
    private fun LinearLayout.small(s: String, tap: () -> Unit) = put(a.link(s, ink, tap).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER }, 4)
    private fun LinearLayout.choice(s: String, on: Boolean, top: Int, tap: () -> Unit) = put(a.button(s, ink, false, null, tap).apply {
        isSelected = on
        if (on) background = a.box(ink.panel, ink.gold, 30)
    }, top)
    private fun LinearLayout.card(f: LinearLayout.() -> Unit) = put(a.card(ink) { pad(a.dp(18), a.dp(4), a.dp(16), a.dp(4)); f() }, 16)
    private fun LinearLayout.line() = put(a.rule(ink), 0, FILL, a.dp(1))
    private fun tick(on: Boolean) = a.row { put(TickView(a, ink.gold, ink.edge, on, true).apply { isClickable = false; isFocusable = false }, 0, a.dp(44), a.dp(44)) }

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
        // it's here unless it's up in the arch, and it comes back when there's no room for that
        val name = KhattView(a, "zawiya", ink.gold, 48, 220)
        if (!short) wall?.let { name.out = true; it.spare = name }
        name.above = a.dp(6); name.below = a.dp(if (short) 12 else 8)
        c.put(name, 0, WRAP)
        c.put(a.title("Welcome to Zawiya", ink, if (short) 24f else 29f), if (short) 0 else 4)
        named(t("Welcome to Zawiya"))
        c.words("Zawiya helps you pray on time. At prayer time it can close your phone until you’ve prayed.")
        val own = App.app.picked
        c.card { put(a.item("Language", own?.label ?: "The same as your phone", ink, null, a.label(Words.lang.label, 15f, ink.gold, MEDIUM)) { move(Step.LANGS) }) }
        b.main("Continue") { next() }
        b.small("I have a saved copy") { a.file(16, "*/*") }
    }

    private fun langs(c: LinearLayout) {
        c.heading("Language")
        val own = App.app.picked
        c.card {
            fun one(l: Lang?, name: String, sub: String) = put(a.item(name, sub, ink, null, tick(own == l)) {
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
        Stage.entries.forEachIndexed { i, x -> c.choice(x.label, p.level == x.n, if (i == 0) 20 else 11) { pickLevel(x.n) } }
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
        val f = a.field(typed, "Type a city", ink); val list = a.col()
        var found: List<City> = emptyList()
        fun arabic(q: String) = Words.lang.rtl || q.any { it in '\u0600'..'\u06ff' }
        fun look() {
            val q = f.text.toString(); typed = q; list.removeAllViews(); found = emptyList()
            if (Cities.fold(q).length < 2) return
            val r = cities?.find(q, Words.lang.locale, 12) ?: run { list.put(a.small("Getting the list ready", ink), 10); return }
            found = r
            if (r.isEmpty()) list.put(a.small("Nothing by that name. Try another spelling, or the closest bigger town.", ink), 10)
            val same = r.groupingBy { Where.name(it, arabic(q)) to it.cc }.eachCount()
            r.forEachIndexed { i, x ->
                val n = Where.name(x, arabic(q))
                if (i > 0) list.put(a.rule(ink), 0, FILL, a.dp(1))
                list.put(a.item(n, if (same.getValue(n to x.cc) > 1) Where.about(x, true) else Where.about(x), ink) { picked(x) }, if (i == 0) 6 else 0)
            }
        }
        c.put(f, 16); c.put(list, 4)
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
                    put(a.col { put(a.label(x.prayer.label, 17f, ink.text, MEDIUM)); if (sub != null) put(a.label(sub, 14f, ink.soft), 1) }, 0, 0, WRAP, 1f)
                    put(a.label(Engine.hm(x.adhan), 17f, ink.gold, MEDIUM), 12, WRAP)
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
        b.small("They’re off") { move(Step.METHOD, false) }
    }

    private fun method(c: LinearLayout, b: LinearLayout) {
        fun again() { Engine.timesChanged(); Beat.schedule(a); GuardService.poke(); a.draw() }
        c.heading("How they’re worked out")
        c.words("If one is off by more than a few minutes, try another way.")
        Method.entries.chunked(3).forEach { l -> c.put(a.pills(l, p.method, { it.label }, ink) { p.method = it; again() }, 10) }
        c.put(a.switch("Later Asr", "When a shadow is twice its length, as the Hanafi school holds", p.laterAsr, ink) { p.laterAsr = it; again() }, 10)
        todays(c)
        b.main("Done") { p.method = p.method; next() }
    }

    private fun firm(c: LinearLayout, b: LinearLayout) {
        c.heading("When it’s time to pray")
        c.words("Calls, maps, your Quran and the clock stay open. There’s always an emergency exit.")
        val on = Closing.style
        val minutes = if (on == Style.GENTLE) Closes.minutes(p.gentleMin) else Closes.USUAL
        c.choice("Close my phone until I’ve prayed", on == Style.FULL, 20) { choose(Style.FULL) }
        c.choice(t("Close it, then open by itself after {0}", Reports.plural(minutes, "minute")), on == Style.GENTLE, 11) { choose(Style.GENTLE) }
        c.choice("Only remind me", on == Style.REMIND, 11) { choose(Style.REMIND) }
        b.main("Continue") { next() }
    }

    private fun why(c: LinearLayout, b: LinearLayout) {
        c.heading("One switch lets Zawiya close your phone")
        c.words("Android calls it Accessibility. Zawiya uses it to see which app is open, so it can close it at prayer time. It never reads your messages.")
        c.words("Android will warn you in strong words. That is normal for any app that can do this.")
        b.main("Open Accessibility") { access() }
        b.other("Not now") { move(Step.NOLOCK) }
    }

    private fun held(c: LinearLayout, b: LinearLayout) {
        c.heading("Android is holding it back")
        c.words("That happens with apps that don’t come from the store. Open Zawiya’s page, tap the three dots at the top, and choose Allow restricted settings.")
        c.put(MenuDotsView(a), 16)
        c.put(a.small(t("On that page the name is {0}.", a.getString(R.string.app_name)), ink), 10)
        b.main("Open that page") { info() }
        b.other("I didn’t see a warning") { move(Step.SWITCHON) }
        b.small("Not now") { move(Step.NOLOCK) }
    }

    private fun switchOn(c: LinearLayout, b: LinearLayout) {
        c.heading("Now switch it on")
        c.words(t("Open Accessibility, tap {0}, switch it on, and choose Allow.", a.getString(R.string.service_name)))
        b.main("Open Accessibility") { access() }
        b.other("Show me the three dots again") { move(Step.HELD, false) }
        b.small("Not now") { move(Step.NOLOCK) }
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
        if (stopped) { b.other("Open Accessibility") { access() }; b.small("Not now") { move(Step.NOLOCK) } }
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
        c.words(if (told) "Your phone won’t close. You can turn that on any time behind My phone." else "You’ll see prayer times when you open Zawiya. You can turn closing on any time behind My phone.")
        b.main("Turn it on") { turnOn() }
        if (!told) b.other("Allow alerts") { a.leave(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.packageName)) }
        b.other("Go to today") { move(Step.DONE) }
    }

    companion object {
        /** The numbers Android's questions come back with. */
        const val PLACE = 21
        const val ALERTS = 22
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
