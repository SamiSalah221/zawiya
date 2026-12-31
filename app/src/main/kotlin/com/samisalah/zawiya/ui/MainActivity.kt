package com.samisalah.zawiya.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.DayLevels
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.core.Home
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Suggest
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.Update
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Glances
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.LevelStart
import com.samisalah.zawiya.guard.SetupGate
import com.samisalah.zawiya.guard.Updates
import com.samisalah.zawiya.guard.Voice
import com.samisalah.zawiya.guard.Walk
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The four tabs on the bar, and the rooms on top of them. */
class MainActivity : Activity() {
    internal lateinit var page: LinearLayout
    internal lateinit var sheets: Sheets
    internal lateinit var frame: FrameLayout
    internal lateinit var scroll: ScrollView
    internal lateinit var bar: BottomBar
    private var tab = DAY
    /** The guide, over the whole screen while it's open. */
    internal var cover: GuideView? = null; private set
    private var clearTop = 0
    private var clearBottom = 0
    private var keyboard = 0
    private val rooms = ArrayDeque<String>()
    /** The room on top, or null on one of the four tabs. */
    internal val top: String? get() = rooms.lastOrNull()
    internal val ink: Ink get() = Night
    /** The colors of the pages inside, as settled at the start of the last draw. */
    private var inside = Skin.DARK
    /** The day being looked at. Null means today, whatever today is. */
    internal var day: LocalDate? = null
    /** Runs every second while the screen is open. */
    internal var each: () -> Unit = {}
    /** Where today's page should open. */
    internal var nowAt: View? = null

    internal val tasks = TaskSheets(this)
    internal val places = Places(this)
    internal val duas = DuaPage(this)
    internal val khutbah = KhutbahPage(this)
    internal val moments = MomentPage(this)
    internal val masjidPage = MasjidPage(this)
    internal val dayPage = DayPage(this)
    internal val setup = SetupPage(this)
    private val zawiya = ZawiyaPage(this)
    private val phone = PhoneTab(this)
    private val apps = AppsPage(this)
    private val more = Rooms(this)
    internal val levels = LevelPage(this)
    private val search = FindPage(this)
    /** Find, with what was already typed somewhere else. */
    internal fun find(words: String) { open("find"); search.look(words) }

    private val main = Handler(Looper.getMainLooper())
    private val clock = object : Runnable { override fun run() { each(); turned(); main.postDelayed(this, 1000L) } }
    private val onBack = OnBackInvokedCallback { back() }
    private var catching = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        SetupGate.decide()
        inside = colors(); Skin.now = inside
        page = col()
        scroll = ScrollView(this).apply { addView(page); isVerticalScrollBarEnabled = false; isFillViewport = true }
        // the frame lets the plus rise over the bar, so the page has to be held under the clock by itself
        scroll.addOnLayoutChangeListener { v, l, t, r, b, _, _, _, _ -> v.clipBounds = android.graphics.Rect(0, 0, r - l, b - t) }
        bar = BottomBar(this, listOf(Triple(DAY, "Day", Pic.WORK), Triple(ZAWIYA, "Zawiya", Pic.MASJID), Triple(PHONE, "Phone", Pic.CALL), Triple(APPS, "Apps", Pic.APPS)), ::go) { tasks.add() }
        // the scroll stops where the bar starts, however tall its names make it
        bar.addOnLayoutChangeListener { v, _, t, _, b, _, ot, _, ob -> if (b - t != ob - ot) v.post(::fit) }
        frame = FrameLayout(this).apply {
            clipChildren = false; layoutDirection = if (RTL) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            addView(scroll, FrameLayout.LayoutParams(FILL, FILL))
            addView(bar, FrameLayout.LayoutParams(FILL, WRAP, Gravity.BOTTOM))
        }
        sheets = Sheets(this, frame).apply { onChange = { catchBack(); icons(); search.focusBack() } }
        frame.setOnApplyWindowInsetsListener { _, i ->
            val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()); val k = i.getInsets(WindowInsets.Type.ime()).bottom
            // with the keyboard up, everything sits above it and the bar steps aside
            frame.setPadding(s.left, 0, s.right, k)
            setup.insets(s.top, if (k > 0) 0 else s.bottom)
            sheets.bottom = if (k > 0) 0 else s.bottom
            keyboard = k; clearTop = s.top; clearBottom = s.bottom
            wide?.let { w ->
                w.visibility = if (k > 0) View.GONE else View.VISIBLE
                // the page moved up by the picture, so bring the field being typed in back into sight once it’s laid out
                if (k > 0) scroll.post { currentFocus?.let { f -> f.requestRectangleOnScreen(android.graphics.Rect(0, 0, f.width, f.height), true) } }
            }
            scroll.layoutParams = (scroll.layoutParams as FrameLayout.LayoutParams).apply { topMargin = s.top }
            bar.setPadding(0, 0, 0, s.bottom); bars()
            cover?.setPadding(0, clearTop, 0, clearBottom); paint(); i
        }
        setContentView(frame)
        paint()
        if (b == null) enter(intent.getStringExtra("tab"), intent.getStringExtra("room"))
        else { tab = Doors.lead(b.getString("tab")).id; b.getStringArrayList("rooms")?.let(rooms::addAll) }
        if (b == null) { shared(intent); if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) tapped = intent.getStringExtra("prayer") }
    }

    /** In from outside, by the names widgets, notifications and the stand use. */
    private fun enter(tab: String?, room: String?) { if (room?.startsWith("guide") == true) Walk.page?.night = null; val way = Home.lead(tab, room); this.tab = way.door.id; day = null; rooms.clear(); rooms.addAll(way.rooms) }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); i.getStringExtra("tab")?.let { enter(it, i.getStringExtra("room")) }; tapped = i.getStringExtra("prayer"); shared(i) }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putString("tab", tab); o.putStringArrayList("rooms", ArrayList(rooms)) }
    override fun onResume() { super.onResume(); Updates.looking = true; day = null; dayPage.reopened(); LevelStart.settle(this); setup.resumed(); Calendars.refresh { if (page.childCount > 0 && !sheets.showing && currentFocus !is android.widget.EditText) draw(true) }; val asked = tapped != null; if (!asked) main.post(::askLevel); draw(); jump(); tapped(); main.removeCallbacks(clock); main.post(clock) }
    override fun onPause() { super.onPause(); Voice.stop(); Updates.looking = false; main.removeCallbacks(clock); Glances.soon() }
    // not on a turn of the phone, and a permission prompt or a sheet only pauses
    override fun onStop() { super.onStop(); if (!isChangingConfigurations) search.wipe() }

    /** A prayer tapped on a widget. The page opens on it, and marking it is still up to him. */
    private var tapped: String? = null
    private fun tapped() { val k = tapped ?: return; tapped = null; if (App.prefs.placed && !setup.up && tab == DAY && rooms.isEmpty()) runCatching { Engine.slots(LocalDate.parse(k.substringBefore('/'))).first { it.key == k } }.getOrNull()?.let(dayPage::prayerSheet) }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(c: Int, p: Array<String>, r: IntArray) { Calendars.forget(); GuardService.poke(); if (setup.up) setup.answered(c, r); draw(true) }

    /** Someone who was here before there were levels is asked once which fits them, and once more if they left it. */
    private fun askLevel() {
        val p = App.prefs; val now = App.now()
        // where they are comes first: without it there are no prayer times at all
        if (p.hadBefore != true || setup.up || !p.placed) return
        if (p.level != 0) { if (!isFinishing && !isDestroyed && rooms.isEmpty() && tab == DAY && !sheets.showing) levels.softer(); return }
        // the slots around now, only worked out while there's still something to ask
        val closed = Engine.lock() != null
        val busy = runCatching { DayLevels.busy(Engine.around(now), App.store.prayers(Engine.date(now).minusDays(1).toString()), now) }.getOrDefault(true)
        // it was left up, and now isn't the moment: it goes away by itself
        if (rooms.lastOrNull() == "pick-level") { if (closed || busy) back(); return }
        if (isFinishing || isDestroyed || rooms.isNotEmpty() || tab != DAY || sheets.showing) return
        if (!DayLevels.mayAsk(true, p.level, p.levelAsks, p.levelAskedAt, now, closed, busy)) return
        p.levelAsks += 1; p.levelAskedAt = now
        open("pick-level")
    }

    // ---- its colors ----

    /**
     * Every page wears the colors of the prayer whose time it is, and a place with its own keeps them. The Phone tab is one of those
     * places. Setup wears the sky of the step it’s on.
     */
    private fun colors(): Ink = if (setup.up) setup.colors() else Skin.inside(top ?: if (tab == PHONE) "usage" else null)

    /** The next adhan came while a page was open. It waits while they’re typing, or a sheet or the guide is up. */
    private fun turned() {
        if (sheets.showing || setup.up || cover != null || colors() === inside) return
        if (currentFocus !is android.widget.EditText) draw(true)
    }

    /** The guide wears the closed phone’s colors. Everything else takes the page’s, and so do the system’s own icons. */
    private fun paint() {
        Skin.now = cover?.ink ?: inside
        frame.setBackgroundColor(ink.bg)
        icons()
    }

    /** The system’s icons, dark on a light page. Behind a sheet the top of the screen is dimmed, so there they go light. */
    private fun icons() {
        val top = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS; val low = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS; val light = ink.light
        window.insetsController?.setSystemBarsAppearance((if (light && !sheets.showing) top else 0) or (if (light) low else 0), top or low)
    }

    /** The bar is there on the tabs and the rooms, and out of the way during setup, the guide and typing. */
    private fun bars() {
        bar.visibility = if (keyboard > 0 || setup.up) View.GONE else if (cover != null) View.INVISIBLE else View.VISIBLE
        fit()
    }

    private fun fit() {
        val tall = if (bar.height > 0) bar.height - bar.rise else dp(72) + clearBottom
        val under = if (keyboard > 0) 0 else if (bar.visibility == View.GONE) clearBottom else tall
        sheets.lift = if (bar.visibility == View.VISIBLE) tall - clearBottom else 0
        val at = scroll.layoutParams as FrameLayout.LayoutParams
        if (at.bottomMargin != under) { at.bottomMargin = under; scroll.layoutParams = at }
    }

    // ---- moving around ----

    internal fun cover(v: GuideView?) {
        // every redraw comes by here, and with no guide open there is nothing to take down
        if (v == null && cover == null) return
        cover?.let(frame::removeView); cover = v
        paint(); bars()
        scroll.visibility = if (v == null) View.VISIBLE else View.INVISIBLE
        if (v != null) { v.setPadding(0, clearTop, 0, clearBottom); v.setBackgroundColor(ink.bg); v.isClickable = true; frame.addView(v, FrameLayout.LayoutParams(FILL, FILL)) }
    }

    /** To one of the four tabs, by the bar or by one of the old names. */
    internal fun go(t: String) {
        Walk.page = null; sheets.hush()
        val to = Doors.lead(t).id; val same = to == tab && rooms.isEmpty()
        tab = to; rooms.clear(); day = null
        draw()
        // another tab's place never comes along, and on the same tab it glides back
        if (!same) scroll.scrollTo(0, 0)
        if (to == DAY) jump() else if (same) scroll.smoothScrollTo(0, 0)
    }

    internal fun open(room: String) { sheets.hush(); if (room.startsWith("guide")) Walk.page?.night = null; if (room == "whole") day = null; rooms.addLast(room); draw(); scroll.scrollTo(0, 0); jump(); page.translationX = dp(if (RTL) -28 else 28).toFloat(); page.alpha = .4f; page.animate().translationX(0f).alpha(1f).setDuration(170).start() }

    internal fun back() {
        when {
            sheets.showing -> sheets.close()
            setup.up -> setup.goBack()
            cover != null -> cover!!.back()
            // another day of the week goes back to today before the page closes
            top == "whole" && day != null -> { day = null; draw(); jump() }
            rooms.isNotEmpty() -> { sheets.hush(); rooms.removeLast(); draw(); scroll.scrollTo(0, 0) }
            day != null -> { day = null; draw(); jump() }
            tab != DAY -> go(DAY)
            else -> finish()
        }
    }

    /** Only takes over the back gesture when there's something to go back to. */
    private fun catchBack() {
        val want = sheets.showing || if (setup.up) setup.canGoBack else rooms.isNotEmpty() || tab != DAY || day != null
        if (want == catching) return
        catching = want
        if (want) onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, onBack) else onBackInvokedDispatcher.unregisterOnBackInvokedCallback(onBack)
    }

    /** Today opens at the top, or far enough down that the present part of the day is in sight. */
    internal fun jump() { if (day == null && (top == "whole" || top == null && tab == DAY)) scroll.post { nowAt?.let { reveal(it, 0) } ?: scroll.scrollTo(0, 0) } }

    /** Scrolls as little as it takes from [from] for all of [v] to be in sight, or for its top to lead when it's taller than the page. */
    internal fun reveal(v: View, from: Int) {
        val most = (v.top - dp(6)).coerceAtLeast(0); val least = (v.bottom + dp(6) - scroll.height).coerceIn(0, most)
        scroll.scrollTo(0, from.coerceIn(least, most))
    }

    /** Brings something on the page near the top. */
    internal fun show(v: View) = scroll.smoothScrollTo(0, (v.top - dp(14)).coerceAtLeast(0))

    /** [keep] stays at the same place on the page, for small changes. */
    internal fun draw(keep: Boolean = false) {
        val y = scroll.scrollY
        cover(null)
        val shows = App.prefs::shows
        if (tab == PHONE && !shows("report")) tab = DAY
        // a sheet left open over an adhan keeps its colors until it closes, since its rows are filled in with whatever the page has,
        // and so does the search while they’re typing, so the keyboard stays up
        if (!sheets.showing && !(top == "find" && currentFocus is android.widget.EditText)) inside = colors()
        paint()
        // what was typed is forgotten once the search is gone, however it went
        if ("find" !in rooms) search.forget()
        // with the search already up only what it found is filled in again, so the box, the cursor and the keyboard stay as they are
        else if (rooms.lastOrNull() == "find" && !setup.up && search.refresh()) { catchBack(); return }
        else search.leave()
        page.removeAllViews(); each = {}; nowAt = null; page.pad(0, 0, 0, dp(36))
        if (setup.render()) { bars(); catchBack(); return }
        // setup may have just ended
        if (!sheets.showing) inside = colors()
        paint()
        bar.only(if (shows("report")) emptySet() else setOf(PHONE), listOf("tasks", "lockins", "focus", "habits", "duas").any(shows))
        bar.mark(tab, ink); bars()
        val room = rooms.lastOrNull()
        if (room == null) zawiya.fresh()
        Voice.stopUnless(room)
        page.keepScreenOn = Voice.playing != null
        // the whole day runs to the edges for its colors
        if (room != null && room != "whole" || room == null && tab != DAY) page.pad(dp(22), dp(18), dp(22), dp(48))
        when {
            room == "find" -> search.draw()
            room == "everything" -> search.everything()
            room != null -> if (!levels.room(room) && !zawiya.room(room) && !apps.room(room) && !more.room(room)) { rooms.clear(); draw(); return }
            tab == ZAWIYA -> zawiya.draw()
            tab == PHONE -> phone.draw()
            tab == APPS -> apps.draw()
            else -> dayPage.draw()
        }
        each(); catchBack()
        if (keep) scroll.post { scroll.scrollTo(0, y) }
    }

    private fun roundButton(icon: Int, what: String, tap: () -> Unit) = row {
        gravity = Gravity.CENTER; background = box(Color.TRANSPARENT, ink.line, 24); isClickable = true; isFocusable = true; contentDescription = t(what); setOnClickListener { tap() }
        put(icon(icon, ink.text, 22), 0, dp(22), dp(22))
    }

    /** The round button that leads back, at the top of a page without a name of its own. */
    internal fun wayOut(add: (() -> Unit)? = null, inset: Int = 0) {
        page.put(row {
            pad(dp(inset), dp(if (inset == 0) 0 else 8), dp(inset), 0)
            put(backButton(::back), 0, dp(48), dp(48))
            put(View(this@MainActivity), 0, 0, 1, 1f)
            if (add != null) put(roundButton(R.drawable.ic_add, "Add", add), 0, dp(48), dp(48))
        })
    }

    /** The picture across the head of a page that would be mostly empty without it. It steps aside while the keyboard is up. */
    private var wide: View? = null

    /** A page’s way back and its name. [pic] goes wide under them, on the pages that have little else. */
    internal fun head(title: String, sub: String = "", pic: Pic? = null) {
        wide = null
        page.put(row {
            put(backButton(::back), 0, dp(48), dp(48))
            put(title(title, ink, 27f), 14, 0, WRAP, 1f)
        })
        if (pic != null) {
            val c = resources.configuration; val low = c.screenHeightDp < 600 || c.screenWidthDp < 340 || big > 1.3f
            val art = PicTile(this, pic, .9f); wide = art; art.visibility = if (keyboard > 0) View.GONE else View.VISIBLE
            // edge to edge, out past the page’s own sides
            page.clipToPadding = false
            page.put(art, 16, FILL, dp(if (low) 110 else 200))
            art.sides(-page.paddingStart, -page.paddingEnd)
        }
        if (sub.isNotEmpty()) page.put(body(sub, ink), 12)
    }

    internal fun section(s: String, sub: String = "", top: Int = 30) { page.put(label(s, 18f, ink.text, BOLD), top); if (sub.isNotEmpty()) page.put(small(sub, ink), 4) }

    // a sideways swipe moves between the four tabs, and out of a room. A row that slides sideways keeps its own.
    private var downX = 0f; private var downY = 0f; private var slides = false
    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; slides = sideways(page, e.rawX.toInt(), e.rawY.toInt()) }
            MotionEvent.ACTION_UP -> {
                val dx = (e.x - downX) * if (RTL) -1 else 1; val dy = e.y - downY; val edge = dp(36)
                if (!slides && !sheets.showing && !setup.up && cover == null && Math.abs(dx) > dp(110) && Math.abs(dx) > Math.abs(dy) * 2.4f && downX > edge && downX < frame.width - edge) {
                    val c = MotionEvent.obtain(e).apply { action = MotionEvent.ACTION_CANCEL }; super.dispatchTouchEvent(c); c.recycle()
                    if (rooms.isNotEmpty()) { if (dx > 0) back() } else { val order = listOf(DAY, ZAWIYA, PHONE, APPS) - if (App.prefs.shows("report")) emptySet() else setOf(PHONE); order.getOrNull(order.indexOf(tab) + if (dx < 0) 1 else -1)?.let(::go) }
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(e)
    }

    /** Whether something under the finger moves sideways by itself. */
    private fun sideways(v: View, x: Int, y: Int): Boolean {
        val r = android.graphics.Rect()
        if (v.visibility != View.VISIBLE || !v.getGlobalVisibleRect(r) || !r.contains(x, y)) return false
        if (v.canScrollHorizontally(1) || v.canScrollHorizontally(-1) || v is android.widget.SeekBar) return true
        return v is android.view.ViewGroup && (0 until v.childCount).any { sideways(v.getChildAt(it), x, y) }
    }

    // ---- setting up ----

    /** Asks Android for something. Strict mode lets the question through, because Zawiya asked it. */
    internal fun allow(q: Int, vararg p: String) { GuardService.letThrough(); requestPermissions(arrayOf(*p), q) }
    /** Opens one of the phone's own pages, the same way. */
    internal fun leave(i: Intent) { GuardService.letThrough(); startActivity(i) }
    internal fun letUpdate() = leave(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
    internal fun has(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun serviceOn(): Boolean = (Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains("$packageName/")

    class Todo(val title: String, val sub: String, val must: Boolean, val pic: Pic, /** For the test room, which looks for some of these. */ val id: String = "", val tap: () -> Unit)

    /** What's still missing, most needed first. */
    internal fun todo(): List<Todo> = buildList {
        if (!serviceOn()) add(Todo("Turn on the prayer lock", "In Accessibility, open Zawiya prayer lock and switch it on. Nothing locks until this is done", !Closing.reminds, Pic.LOCK, "lock") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) add(Todo("Allow precise location", "So the phone opens when you reach the masjid", true, Pic.PIN, "location") { allow(1, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) })
        else if (!has(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) add(Todo("Allow location all the time", "The lock checks from the background, only on the way somewhere and once in a while for prayer times", true, Pic.PIN, "location") { allow(2, Manifest.permission.ACCESS_BACKGROUND_LOCATION) })
        if (!has(Manifest.permission.POST_NOTIFICATIONS)) add(Todo("Allow notifications", "For the adhan, leaving for class, and the day’s report", true, Pic.BELL, "notes") { allow(3, Manifest.permission.POST_NOTIFICATIONS) })
        if (!Updates.allowed(this@MainActivity)) add(Todo("Let Zawiya update itself", "One switch in the phone’s settings. After that, newer versions go in from the phone alone", false, Pic.UPDATE) { letUpdate() })
        if (!getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) add(Todo("Keep it from being put to sleep", "Some phones stop apps to save battery, and then the adhan and the lock come late or not at all", true, Pic.BATTERY, "battery") { @SuppressLint("BatteryLife") val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")); leave(i) })
        if (App.prefs.placed && !App.prefs.picked) add(Todo("Check your prayer times", t("Set to {0} for where you are. Hold them up against your masjid’s, and pick your Asr", App.prefs.method.label), false, Pic.TIMES) { open("times") })
        if (App.prefs.masajid.isEmpty()) add(Todo("Add your masjid", "For iqamah times, and for opening the phone when you arrive", false, Pic.MASJID) { places.masjid(null) })
        if (App.prefs.shows("calendars") && !Calendars.any(this@MainActivity)) add(Todo("Bring in your calendars", "Classes, meetings and deadlines, from your phone or any calendar link", false, Pic.CALENDAR) { open("calendars") })
        if (Apps.dock().any { Apps.mine(this@MainActivity, it) == null && Apps.candidates(this@MainActivity, it).size > 1 }) add(Todo("Say which app is which", "Your Quran, maps and clock, so the right one opens", false, Pic.APPS) { open("apps") })
    }

    // ---- bringing things in ----

    /** Something shared to Zawiya from another app: Unload's file, a calendar link, or words that become a task. */
    private fun shared(i: Intent) {
        if (i.action != Intent.ACTION_SEND) return
        i.action = null
        val text = i.getStringExtra(Intent.EXTRA_TEXT)
        @Suppress("DEPRECATION") val u = i.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        main.post { if (u != null && i.type == APK) newer(u) else take(if (u != null) read(u) else text, i.getStringExtra(Intent.EXTRA_SUBJECT)) }
    }

    /** A file that might be a newer Zawiya. */
    private fun newer(u: Uri) { sheets.say("Checking that file"); Updates.file(this, u) { ans, said -> if (isDestroyed) return@file; go(APPS); open("updates"); sheets.say(said); if (ans == Update.Answer.NEWER) App.prefs.updateTried = 0 } }

    private fun read(u: Uri): String? = try { contentResolver.openInputStream(u)?.bufferedReader()?.use { it.readText() } } catch (e: Exception) { null }

    internal fun take(text: String?, subject: String? = null) {
        val t = text?.trim() ?: ""
        try { val n = Engine.fromUnload(t); go(DAY); sheets.say(t("Brought in {0} from Unload.", Reports.plural(n, "task"))); return } catch (e: Exception) { }
        when {
            t.isEmpty() -> sheets.say("There was nothing in that.")
            Regex("^(webcal|https?)://\\S+$").matches(t) && (t.startsWith("webcal") || ".ics" in t || "/ical" in t || "/feeds/calendars" in t) -> { go(DAY); open("calendars"); link(t) }
            '{' in t && "\"tasks\"" in t -> sheets.say("Zawiya couldn’t read that file.")
            else -> tasks.edit(null, (subject?.takeIf { it.isNotBlank() } ?: t.lineSequence().first()).take(140))
        }
    }

    internal fun link(url: String) { sheets.say("Checking that calendar"); Calendars.add(url) { s -> sheets.say(s); if (page.childCount > 0) draw(true) } }

    /** Opens the suggestions box with a start already written. */
    internal fun suggest(k: Suggest.Kind, first: String) { go(APPS); apps.more.start(k, first); open("suggest") }
    internal fun version(): String = packageManager.getPackageInfo(packageName, 0).versionName ?: ""

    /** Tasks from somewhere else: one on each line, or Unload's file. */
    private fun bring(text: String?) {
        val t = text?.trim() ?: ""
        if (t.startsWith("{") || "\"tasks\"" in t) { take(t); return }
        val all = t.lineSequence().map { it.trim().trimStart('-', '*', '•', '[', ']', ' ').take(140) }.filter { it.isNotEmpty() }.take(60).toList()
        if (all.isEmpty()) { sheets.say("There was nothing in that."); return }
        val made = all.mapIndexed { i, l -> Task("z${App.now()}-$i", l, null, null, 2, made = App.now()) }.onEach(App.store::putTask)
        go(DAY); sheets.say(t("Brought in {0}.", Reports.plural(all.size, "task")), "Undo") { made.forEach { App.store.dropTask(it.id) }; draw(true) }
    }

    internal fun fromUnload() = sheets.list("Bring in tasks", "A list with one task on each line.", listOf(
        Sheets.Row("Choose the file", icon = R.drawable.ic_apps, color = POINTS[2].second, pic = Pic.FILE) { file(12, "*/*") },
        Sheets.Row("Paste what I copied", icon = R.drawable.ic_pen, color = POINTS[5].second, pic = Pic.PASTE) { bring(pasted()) }))

    internal fun pasted(): String? = getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
    internal fun copy(s: String, said: String) { getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Zawiya", s)); sheets.say(said) }

    @Suppress("DEPRECATION")
    internal fun file(q: Int, type: String) = startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type), q)
    private var saving = ""
    @Suppress("DEPRECATION")
    internal fun save(name: String, type: String, text: String) { saving = text; startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_TITLE, name), 13) }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(q: Int, r: Int, d: Intent?) {
        val u: Uri = d?.data ?: return
        if (r != RESULT_OK) return
        when (q) {
            11 -> try { val last = Engine.importTimetable(read(u)!!); sheets.say(t("Timetable covers through {0}.", Say.short(last!!))) } catch (e: Exception) { sheets.say("That file isn’t a masjid timetable.") }
            12 -> { bring(read(u)); return }
            15 -> { newer(u); return }
            16 -> { setup.brought(read(u)); return }
            13 -> { val ok = try { contentResolver.openOutputStream(u, "wt")!!.use { it.write(saving.toByteArray()) }; true } catch (e: Exception) { false }; saving = ""; sheets.say(if (ok) "Saved." else "Couldn’t save it there.") }
            14 -> { val t = read(u); sheets.ask("Replace everything with this copy?", "What’s on this phone now goes away, and the copy takes its place.", "Replace") { try { Copy.bring(t!!); Beat.schedule(this); draw(); sheets.say("It’s all back.") } catch (e: Exception) { sheets.say("That isn’t a Zawiya copy. Nothing changed.") } }; return }
        }
        draw(true)
    }

    /** Learns where the phone is, for someone who hasn't added a masjid. */
    internal fun locate() {
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) { allow(1, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION); return }
        sheets.say("Finding you"); here { l -> if (isDestroyed) return@here; if (l == null) sheets.say("Couldn’t find you. Try again by a window, or add your masjid.") else { App.prefs.place = ""; App.prefs.lat = l.latitude; App.prefs.lng = l.longitude; Engine.timesChanged(); Beat.schedule(this); GuardService.poke(); draw(true); sheets.say("Got it. Check the times against your masjid’s.") } }
    }


    /** Where the phone is right now, if it can tell well enough. */
    @SuppressLint("MissingPermission")
    internal fun here(f: (Location?) -> Unit) {
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) { allow(1, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION); f(null); return }
        val m = getSystemService(LocationManager::class.java)
        try { m.getCurrentLocation(if (m.hasProvider(LocationManager.FUSED_PROVIDER)) LocationManager.FUSED_PROVIDER else LocationManager.GPS_PROVIDER, null, mainExecutor) { l -> f(l) } } catch (e: Exception) { f(null) }
    }

    companion object {
        const val DAY = "today"
        const val ZAWIYA = "zawiya"
        const val PHONE = "phone"
        const val APPS = "apps"
        private const val APK = "application/vnd.android.package-archive"
    }
}
