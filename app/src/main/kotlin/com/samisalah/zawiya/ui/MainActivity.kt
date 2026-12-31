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

/** Four places along the bottom, rooms inside them, and one doorway to add anything. */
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
    private val rooms = ArrayDeque<String>()
    /** The room on top, or null on one of the four places. */
    internal val top: String? get() = rooms.lastOrNull()
    internal val ink: Ink get() = Night
    /** The colors of the pages inside, as settled at the start of the last draw. */
    private var inside = Skin.OLD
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
    private val phone = PhonePage(this)
    private val apps = AppsPage(this)
    internal val levels = LevelPage(this)

    private val main = Handler(Looper.getMainLooper())
    private val clock = object : Runnable { override fun run() { each(); main.postDelayed(this, 1000L) } }
    private val onBack = OnBackInvokedCallback { back() }
    private var catching = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        SetupGate.decide()
        inside = Skin.inside(); Skin.now = inside
        page = col()
        scroll = ScrollView(this).apply { addView(page); isVerticalScrollBarEnabled = false; isFillViewport = true }
        bar = BottomBar(this, listOf(Triple(DAY, "Day", R.drawable.ic_day), Triple(ZAWIYA, "Zawiya", R.drawable.ic_prayers), Triple(PHONE, "Phone", R.drawable.ic_phone), Triple(APPS, "Apps", R.drawable.ic_apps)), ::go) { tasks.add() }
        frame = FrameLayout(this).apply {
            clipChildren = false; layoutDirection = if (RTL) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            addView(scroll, FrameLayout.LayoutParams(FILL, FILL))
            addView(bar, FrameLayout.LayoutParams(FILL, WRAP, Gravity.BOTTOM))
        }
        sheets = Sheets(this, frame).apply { onChange = { catchBack(); icons() } }
        frame.setOnApplyWindowInsetsListener { _, i ->
            val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()); val k = i.getInsets(WindowInsets.Type.ime()).bottom
            // with the keyboard up, everything sits above it and the bar steps aside
            frame.setPadding(s.left, 0, s.right, k); bar.visibility = if (k > 0 || setup.up) View.GONE else if (cover != null) View.INVISIBLE else View.VISIBLE
            setup.insets(s.top, if (k > 0) 0 else s.bottom)
            sheets.bottom = if (k > 0) 0 else s.bottom; bar.pad(0, 0, 0, s.bottom)
            (scroll.layoutParams as FrameLayout.LayoutParams).apply { topMargin = s.top; bottomMargin = if (k > 0) 0 else s.bottom + dp(66) }
            scroll.requestLayout()
            clearTop = s.top; clearBottom = s.bottom; cover?.setPadding(0, clearTop, 0, clearBottom); i
        }
        setContentView(frame)
        paint()
        tab = b?.getString("tab") ?: place(intent.getStringExtra("tab"))
        b?.getStringArrayList("rooms")?.let(rooms::addAll)
        if (b == null) { intent.getStringExtra("room")?.let(rooms::addLast); shared(intent); if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) tapped = intent.getStringExtra("prayer") }
    }

    private fun place(s: String?) = when (s) { "report", PHONE -> PHONE; "settings", APPS -> APPS; ZAWIYA -> ZAWIYA; else -> DAY }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); i.getStringExtra("tab")?.let { tab = place(it); rooms.clear(); i.getStringExtra("room")?.let(rooms::addLast) }; tapped = i.getStringExtra("prayer"); shared(i) }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putString("tab", tab); o.putStringArrayList("rooms", ArrayList(rooms)) }
    override fun onResume() { super.onResume(); Updates.looking = true; day = null; LevelStart.settle(this); setup.resumed(); Calendars.refresh { if (page.childCount > 0 && !sheets.showing && currentFocus !is android.widget.EditText) draw(true) }; val asked = tapped != null; draw(); jump(); tapped(); if (!asked) main.post(::askLevel); main.removeCallbacks(clock); main.post(clock) }
    override fun onPause() { super.onPause(); Voice.stop(); Updates.looking = false; main.removeCallbacks(clock); Glances.soon() }

    /** A prayer tapped on a widget. The page opens on it, and marking it is still up to him. */
    private var tapped: String? = null
    private fun tapped() { val k = tapped ?: return; tapped = null; if (App.prefs.placed && !setup.up && tab == DAY) runCatching { Engine.slots(LocalDate.parse(k.substringBefore('/'))).first { it.key == k } }.getOrNull()?.let(dayPage::prayerSheet) }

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

    /** Setup and the guide keep the night until their own turn. Everything else takes the light or the dark, and so do the system’s own icons. */
    private fun paint() {
        Skin.now = if (setup.up || cover != null) Skin.OLD else inside
        frame.setBackgroundColor(ink.bg); bar.paint()
        icons()
    }

    /** The system’s icons, dark on a light page. Behind a sheet the top of the screen is dimmed, so there they go light. */
    private fun icons() {
        val top = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS; val low = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS; val light = ink === Skin.LIGHT
        window.insetsController?.setSystemBarsAppearance((if (light && !sheets.showing) top else 0) or (if (light) low else 0), top or low)
    }

    // ---- moving around ----

    internal fun cover(v: GuideView?) {
        // every redraw comes by here, and with no guide open the bar is setup's and the keyboard's to hide
        if (v == null && cover == null) return
        cover?.let(frame::removeView); cover = v
        paint()
        val under = if (v == null) View.VISIBLE else View.INVISIBLE
        scroll.visibility = under; bar.visibility = under
        if (v != null) { v.setPadding(0, clearTop, 0, clearBottom); v.setBackgroundColor(ink.bg); v.isClickable = true; frame.addView(v, FrameLayout.LayoutParams(FILL, FILL)) }
    }

    internal fun go(t: String) {
        Walk.page = null
        sheets.hush(); val same = t == tab && rooms.isEmpty()
        tab = t; rooms.clear(); if (t == DAY) day = null
        draw(); if (t == DAY) jump() else scroll.scrollTo(0, 0)
        if (same) scroll.smoothScrollTo(0, if (t == DAY) nowAt?.top ?: 0 else 0)
    }

    internal fun open(room: String) { sheets.hush(); rooms.addLast(room); draw(); scroll.scrollTo(0, 0); page.translationX = dp(if (RTL) -28 else 28).toFloat(); page.alpha = .4f; page.animate().translationX(0f).alpha(1f).setDuration(170).start() }

    internal fun back() {
        when {
            sheets.showing -> sheets.close()
            setup.up -> setup.goBack()
            cover != null -> cover!!.back()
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

    /** Today opens at the present part of the day. */
    internal fun jump() { if (tab == DAY && rooms.isEmpty() && day == null) scroll.post { nowAt?.let { scroll.scrollTo(0, (it.top - dp(6)).coerceAtLeast(0)) } } }

    /** Brings something on the page near the top. */
    internal fun show(v: View) = scroll.smoothScrollTo(0, (v.top - dp(14)).coerceAtLeast(0))

    /** [keep] stays at the same place on the page, for small changes. */
    internal fun draw(keep: Boolean = false) {
        val y = scroll.scrollY
        cover(null)
        // a sheet left open over sunset keeps its colors until it closes, since its rows are filled in with whatever the page has
        if (!sheets.showing) inside = Skin.inside()
        paint()
        val shows = App.prefs::shows
        if (tab == PHONE && !shows("report")) tab = DAY
        bar.only(if (shows("report")) emptySet() else setOf(PHONE), listOf("tasks", "lockins", "focus", "habits", "duas").any(shows))
        page.removeAllViews(); each = {}; nowAt = null; bar.mark(tab); page.pad(0, 0, 0, dp(36))
        if (setup.render()) { catchBack(); return }
        paint()  // setup may have just ended
        val room = rooms.lastOrNull()
        Voice.stopUnless(room)
        page.keepScreenOn = Voice.playing != null
        if (room != null || tab != DAY) page.pad(dp(22), dp(18), dp(22), dp(48))
        when {
            room != null -> if (!levels.room(room) && !zawiya.room(room) && !apps.room(room)) { rooms.clear(); draw(); return }
            tab == ZAWIYA -> zawiya.draw()
            tab == PHONE -> phone.draw()
            tab == APPS -> apps.draw()
            else -> dayPage.draw()
        }
        each(); catchBack()
        if (keep) scroll.post { scroll.scrollTo(0, y) }
    }

    /** The top of a room: back, its name, and one line about it. */
    internal fun head(title: String, sub: String = "") {
        page.put(row {
            put(row {
                gravity = Gravity.CENTER; background = box(Color.TRANSPARENT, ink.line, 24); isClickable = true; isFocusable = true; contentDescription = t("Back"); setOnClickListener { back() }
                put(icon(R.drawable.ic_back, ink.text, 22), 0, dp(22), dp(22))
            }, 0, dp(48), dp(48))
            put(title(title, ink, 27f), 14, 0, WRAP, 1f)
        })
        if (sub.isNotEmpty()) page.put(body(sub, ink), 12)
    }

    internal fun section(s: String, sub: String = "", top: Int = 30) { page.put(label(s, 18f, ink.text, BOLD), top); if (sub.isNotEmpty()) page.put(small(sub, ink), 4) }

    // a sideways swipe moves between the four places
    private var downX = 0f; private var downY = 0f
    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y }
            MotionEvent.ACTION_UP -> {
                val dx = (e.x - downX) * if (RTL) -1 else 1; val dy = e.y - downY; val edge = dp(36)
                if (!sheets.showing && !setup.up && Math.abs(dx) > dp(110) && Math.abs(dx) > Math.abs(dy) * 2.4f && downX > edge && downX < frame.width - edge) {
                    val c = MotionEvent.obtain(e).apply { action = MotionEvent.ACTION_CANCEL }; super.dispatchTouchEvent(c); c.recycle()
                    if (rooms.isNotEmpty()) { if (dx > 0) back() } else { val order = if (App.prefs.shows("report")) ORDER else ORDER - PHONE; order.getOrNull(order.indexOf(tab) + if (dx < 0) 1 else -1)?.let(::go) }
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(e)
    }

    // ---- setting up ----

    /** Asks Android for something. Strict mode lets the question through, because Zawiya asked it. */
    internal fun allow(q: Int, vararg p: String) { GuardService.letThrough(); requestPermissions(arrayOf(*p), q) }
    /** Opens one of the phone's own pages, the same way. */
    internal fun leave(i: Intent) { GuardService.letThrough(); startActivity(i) }
    internal fun letUpdate() = leave(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
    internal fun has(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun serviceOn(): Boolean = (Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains("$packageName/")

    class Todo(val title: String, val sub: String, val must: Boolean, /** For the test room, which looks for some of these. */ val id: String = "", val tap: () -> Unit)

    /** What's still missing, most needed first. */
    internal fun todo(): List<Todo> = buildList {
        if (!serviceOn()) add(Todo("Turn on the prayer lock", "In Accessibility, open Zawiya prayer lock and switch it on. Nothing locks until this is done", !Closing.reminds, "lock") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) add(Todo("Allow precise location", "So the phone opens when you reach the masjid", true, "location") { allow(1, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) })
        else if (!has(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) add(Todo("Allow location all the time", "The lock checks from the background, only on the way somewhere and once in a while for prayer times", true, "location") { allow(2, Manifest.permission.ACCESS_BACKGROUND_LOCATION) })
        if (!has(Manifest.permission.POST_NOTIFICATIONS)) add(Todo("Allow notifications", "For the adhan, leaving for class, and the day’s report", true, "notes") { allow(3, Manifest.permission.POST_NOTIFICATIONS) })
        if (!Updates.allowed(this@MainActivity)) add(Todo("Let Zawiya update itself", "One switch in the phone’s settings. After that, newer versions go in from the phone alone", false) { letUpdate() })
        if (!getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) add(Todo("Keep it from being put to sleep", "Some phones stop apps to save battery, and then the adhan and the lock come late or not at all", true, "battery") { @SuppressLint("BatteryLife") val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")); leave(i) })
        if (App.prefs.placed && !App.prefs.picked) add(Todo("Check your prayer times", t("Set to {0} for where you are. Hold them up against your masjid’s, and pick your Asr", App.prefs.method.label), false) { open("times") })
        if (App.prefs.masajid.isEmpty()) add(Todo("Add your masjid", "For iqamah times, and for opening the phone when you arrive", false) { places.masjid(null) })
        if (App.prefs.shows("calendars") && !Calendars.any(this@MainActivity)) add(Todo("Bring in your calendars", "Classes, meetings and deadlines, from your phone or any calendar link", false) { open("calendars") })
        if (Apps.dock().any { Apps.mine(this@MainActivity, it) == null && Apps.candidates(this@MainActivity, it).size > 1 }) add(Todo("Say which app is which", "Your Quran, maps and clock, so the right one opens", false) { go(APPS) })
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
        Sheets.Row("Choose the file", icon = R.drawable.ic_apps, color = POINTS[2].second) { file(12, "*/*") },
        Sheets.Row("Paste what I copied", icon = R.drawable.ic_pen, color = POINTS[5].second) { bring(pasted()) }))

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
        private val ORDER = listOf(DAY, ZAWIYA, PHONE, APPS)
    }
}
