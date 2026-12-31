package com.samisalah.zawiya.guard

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.telecom.TelecomManager
import android.util.Log
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.core.Parts
import com.samisalah.zawiya.core.ScrollDetector
import com.samisalah.zawiya.core.Sites
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.StrictPages
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.ui.AskActivity
import com.samisalah.zawiya.ui.LockView

/**
 * Watches which app is open and closes the phone when it should be closed.
 *
 * The lock is a full screen accessibility overlay. It sits above every app, the status bar and the
 * navigation bar, so home, back and recents do nothing useful underneath it.
 */
class GuardService : AccessibilityService(), LockView.Host {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private lateinit var keyguard: KeyguardManager
    private lateinit var power: PowerManager
    private lateinit var audio: AudioManager
    private lateinit var location: LocationManager

    private var view: LockView? = null
    private var app = ""
    /** The last screen that opened in it. */
    private var window = ""
    private var graceUntil = 0L
    private var lastTick = 0L
    private var askedAt = 0L
    private val pending = HashMap<String, Int>()
    private var pendingAt = 0L
    private val flicks = ScrollDetector()

    private var listening = false
    /** Metres to the nearest saved masjid. Null until there's a good fix. */
    private var metres: Float? = null
    private var searchingSince = 0L
    private var heading: String? = null

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == Intent.ACTION_SCREEN_OFF) { flush(); hide(); listen(false) }
            lastTick = App.now()
            Stand.turned(i.action)
            check()
        }
    }
    private val modes = AudioManager.OnModeChangedListener { main.post { check() } }

    override fun onServiceConnected() {
        wm = getSystemService(WindowManager::class.java)
        keyguard = getSystemService(KeyguardManager::class.java)
        power = getSystemService(PowerManager::class.java)
        audio = getSystemService(AudioManager::class.java)
        location = getSystemService(LocationManager::class.java)
        me = this
        Trial.end(); SetupGate.decide(); Closing.on()
        registerReceiver(screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT)
        }, Context.RECEIVER_NOT_EXPORTED)
        audio.addOnModeChangedListener(mainExecutor, modes)
        lastTick = App.now()
        if (App.prefs.strict) Owner.harden(this, true)
        updatePlace()
        Beat.run(this)
        main.post(tick)
        SetupGate.switchedOn(this)
    }

    override fun onDestroy() {
        if (me === this) me = null
        Trial.end()
        main.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(screen) }
        runCatching { audio.removeOnModeChangedListener(modes) }
        listen(false); flush(); hide()
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    // ---- the loop ----

    /** Times in a row it couldn't tell whether the phone should be closed. After a few seconds of that it opens. */
    private var failed = 0
    private val tick = object : Runnable {
        override fun run() {
            try { count(); check(); failed = 0; if (view == null) Updates.glance(this@GuardService) } catch (e: Exception) { Log.e("Zawiya", "tick", e); if (++failed >= 5) hide() }
            main.postDelayed(this, if (view != null) 1000L else 3000L)
        }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        if (view == null && (e.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED || e.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED || e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)) close(pkg)
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val cls = e.className?.toString() ?: ""
                if (pkg == "com.android.systemui") {
                    // Holding the power button: get out of the way so the emergency option is reachable.
                    if (cls.contains("GlobalActions")) { graceUntil = App.now() + 10_000; hide(); Trial.end() }
                    return
                }
                if (pkg == keyboard() || pkg == "android") return
                if (pkg == packageName && !cls.endsWith("Activity")) return
                window = cls
                if (pkg != app) { count(); app = pkg; flicks.reset() }
                check()
            }
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> check()
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                val l = Engine.live
                if (view == null && l != null && App.prefs.askOn && pkg == l.pkg && pkg in App.prefs.feeds && l.kind != Kind.SCROLL && flicks.flick(App.now()))
                    ask(pkg, AskActivity.SCROLLING)
            }
        }
    }

    // ---- Reels, Shorts and sites he wants closed ----

    private var lookedAt = 0L
    /** Backs out of Reels and Shorts, and out of sites on his list. Looks at the address bar and nothing else on the page. */
    private fun close(pkg: String) {
        val p = App.prefs; val bar = BARS[pkg]; val feed = REELS[pkg]
        if (bar == null && (feed == null || !p.reelsOff)) return
        if (bar != null && !p.reelsOff && !p.gazeOn && p.sites.isEmpty()) return
        val now = App.now(); if (now - lookedAt < 500) return
        lookedAt = now
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return
        if (feed != null) {
            val open = feed.any { id -> root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").any { it.isVisibleToUser } }
            if (open) { lookedAt = now + 1500; performGlobalAction(GLOBAL_ACTION_BACK); toast(if (pkg.contains("youtube")) "Shorts are closed." else "Reels are closed.") }
            return
        }
        val b = root.findAccessibilityNodeInfosByViewId("$pkg:id/$bar").firstOrNull() ?: return
        if (b.isFocused) return // still typing
        val why = Sites.check(b.text?.toString() ?: return, p.sites, p.reelsOff, p.gazeOn && !gazeOver(now)) ?: return
        lookedAt = now + 1500
        performGlobalAction(GLOBAL_ACTION_BACK)
        if (why == Sites.Why.REELS) { home(); toast("That one is closed.") } else ask(pkg, if (why == Sites.Why.GAZE) AskActivity.PAUSE else AskActivity.SITE)
    }

    private fun gazeOver(now: Long): Boolean {
        val t = App.prefs.gazeEnds
        if (t == 0L || now < t) return false
        App.prefs.gazeOn = false; App.prefs.gazeEnds = 0L
        return true
    }

    private fun keyboard(): String? =
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')

    /** Every app with a window on screen, so split screen and floating video count too. */
    private fun visible(): Set<String> = try {
        windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }.mapNotNull { it.root?.packageName?.toString() }.toSet()
    } catch (e: Exception) { emptySet() }

    private fun usable() = power.isInteractive && !keyguard.isKeyguardLocked

    fun check() {
        Trial.look(!usable() || inCall())
        if (!usable()) { hide(); listen(false); return }
        val now = App.now()
        val real = Engine.lock(now)
        // the guide keeps a screen that's already closed up until they finish or leave it. It never closes one by itself
        val lock = if (view != null) Walk.over(real, now) else real
        val exiting = now < App.prefs.exitUntil
        Owner.feeds(this, lock != null || exiting)
        val to = ((lock as? Lock.Prayer)?.gate as? Gate.GoToMasjid)?.slot?.key ?: (lock as? Lock.Away)?.due?.key
        if (to != heading) { heading = to; metres = null; searchingSince = now }
        listen(to != null)

        if (lock != null) {
            val seen = visible().ifEmpty { setOf(app) }
            val free = now < graceUntil || inCall() || (seen.isNotEmpty() && seen.all { it in allowed() })
            // the ways out of a lock, like a call or the power menu, don't open the way to switching it off
            if (free) { hide(); if (App.prefs.strict) guardSettings() } else show(lock, lock === real)
            return
        }
        // the adhkar go up under the closed screen before it comes down, so whatever was open doesn't show in between
        if (view != null && !exiting && AfterPrayer.show(this, app, allowed(), inCall())) { main.postDelayed({ check() }, 350); return }
        hide()
        if (App.prefs.strict && guardSettings()) return
        Stand.follow(this)
        if (exiting && app in App.prefs.feeds) { home(); toast("Scrolling apps stay closed during an exit."); return }
        if (!exiting && AfterPrayer.show(this, app, allowed(), inCall())) return
        doing(now)
    }

    // ---- what are you doing? ----

    private fun doing(now: Long) {
        if (!App.prefs.askOn) return
        val feed = app in App.prefs.feeds
        if (!feed && app !in App.prefs.chats) return
        if (!App.prefs.shows("ask")) return
        val l = Engine.live
        if (l != null && l.pkg == app && now - l.seenAt < 2 * 60_000) {
            l.seenAt = now
            if (l.budgetSecs in 1..l.secs) ask(app, AskActivity.AGAIN)
            return
        }
        Engine.flushLive(); Engine.live = null
        ask(app, AskActivity.OPEN)
    }

    private fun ask(pkg: String, mode: String) {
        val now = App.now()
        if (now - askedAt < 1500 || AskActivity.up == pkg to mode) return
        askedAt = now
        flush()
        startActivity(Intent(this, AskActivity::class.java).putExtra("pkg", pkg).putExtra("mode", mode)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    /** Adds the seconds since last time to whatever is open. */
    private fun count() {
        val now = App.now()
        val s = ((now - lastTick) / 1000).toInt()
        if (s <= 0) return
        lastTick = now
        if (s > 30 || !usable() || view != null || app.isEmpty() || app == packageName || app == launcher() || AskActivity.up != null) return
        pending[app] = (pending[app] ?: 0) + s
        Engine.live?.let { if (it.pkg == app) { it.secs += s; it.seenAt = now } }
        if (now - pendingAt > 15_000) flush()
    }

    private fun flush() {
        pendingAt = App.now()
        val day = Engine.day()
        if (pending.isNotEmpty()) {
            val l = Engine.live
            val lost = pending.filterKeys { p -> p in App.prefs.feeds && (l == null || l.pkg != p || l.kind == Kind.SCROLL || l.kind == Kind.LOOKUP) }.values.sum()
            App.store.addPart(day, Parts.of(pendingAt, Engine.shape(Engine.currentDay(pendingAt))), pending.values.sum(), lost)
        }
        pending.forEach { (p, s) -> App.store.addUsed(day, p, s) }
        pending.clear()
        Engine.flushLive()
    }

    // ---- strict mode without device owner ----

    /** Leaves any page that could switch Zawiya off or remove it. Updating it is fine. */
    private fun guardSettings(): Boolean {
        if (app !in StrictPages.ALL || Engine.releaseReady()) return false
        val root: AccessibilityNodeInfo = rootInActiveWindow ?: return false
        val names = listOf("Zawiya", getString(R.string.app_name))
        if (!StrictPages.leave(root.packageName?.toString() ?: "", window, names, getString(R.string.service_name), App.now() < sentUntil) { root.findAccessibilityNodeInfosByText(it).isNotEmpty() }) return false
        home(); toast("Strict mode is on. Turn it off inside Zawiya, and it ends 24 hours later.")
        return true
    }

    // ---- calls and allowed apps ----

    private fun inCall() = audio.mode.let {
        it == AudioManager.MODE_RINGTONE || it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION
    }

    private fun launcher(): String? =
        packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName

    private fun dialer(): String? = getSystemService(TelecomManager::class.java).defaultDialerPackage

    private fun allowed(): Set<String> = ALLOWED + setOfNotNull(dialer()) + Apps.allowed(this)

    // ---- the overlay ----

    @SuppressLint("ClickableViewAccessibility")
    private fun show(lock: Lock, counts: Boolean = true) {
        // a prayer that waits behind the guide hasn't been seen, so the gentle way hasn't started counting for it
        if (counts) Closing.shown(lock)
        val v = view ?: LockView(this, this).also {
            Voice.stop()
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.OPAQUE)
            lp.fitInsetsTypes = 0
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            lp.title = "Zawiya lock"
            count(); flush()
            wm.addView(it, lp)
            view = it
        }
        v.update(lock, metres, searchingSince)
    }

    private fun hide() {
        val v = view ?: return
        view = null; Walk.down()
        runCatching { wm.removeViewImmediate(v) }
        lastTick = App.now()
    }

    private fun home() = performGlobalAction(GLOBAL_ACTION_HOME)
    private fun toast(s: String) = Toast.makeText(this, t(s), Toast.LENGTH_LONG).show()

    // LockView.Host
    override fun changed() = check()

    override fun openAllowed(which: Apps.Tool, to: Spot?) {
        val i = Apps.intent(this, which, to) ?: return toast(t("Pick your {0} app in Zawiya, behind My phone.", which.label))
        graceUntil = App.now() + 2500
        hide()
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { toast("Couldn’t open that app.") }
        main.postDelayed({ check() }, 2600)
    }

    // ---- where he is ----

    private val fix = LocationListener { l -> located(l) }

    private fun mayLocate() = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun listen(on: Boolean) {
        if (on == listening) return
        listening = on
        if (!on) { location.removeUpdates(fix); metres = null; return }
        searchingSince = App.now()
        if (!mayLocate()) return
        for (p in listOf(LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER))
            if (location.hasProvider(p)) runCatching { location.requestLocationUpdates(p, 5000L, 0f, mainExecutor, fix) }
    }

    private fun located(l: Location) {
        if (l.accuracy > 200f) return
        AtMasjid.seen(this, l, false)
        val out = FloatArray(1)
        val away = (Engine.lock() as? Lock.Away)?.due
        if (away != null) {
            Location.distanceBetween(l.latitude, l.longitude, away.spot.lat, away.spot.lng, out); metres = out[0]
            if (out[0] <= away.spot.radiusM + minOf(l.accuracy, 50f)) { Engine.went(away, "there"); toast(t("You’re at {0}. Your phone is open.", away.spot.name)) }
            check(); return
        }
        val near = App.prefs.masajid.map { m ->
            Location.distanceBetween(l.latitude, l.longitude, m.lat, m.lng, out); m to out[0]
        }.minByOrNull { it.second } ?: return
        metres = near.second
        val g = (Engine.lock() as? Lock.Prayer)?.gate as? Gate.GoToMasjid ?: return
        if (near.second <= near.first.radiusM + minOf(l.accuracy, 50f)) {
            Engine.arrived(g.slot)
            toast(t("You’re at {0}. May Allah accept it.", near.first.name))
            check()
        } else check()
    }

    /** Works out whether he's away from every saved masjid, so times follow him when he travels. */
    @SuppressLint("MissingPermission")
    private fun updatePlace() {
        if (!mayLocate()) return
        // he typed his city and has no masjid to arrive at, so there's nothing to look for
        if (App.prefs.place.isNotEmpty() && App.prefs.masajid.isEmpty()) return
        val p = LocationManager.FUSED_PROVIDER
        if (!location.hasProvider(p)) return
        runCatching {
            location.getCurrentLocation(p, null, mainExecutor) { l ->
                if (l == null) return@getCurrentLocation
                // a city he picked by hand holds, and only the masjid is looked for
                if (App.prefs.place.isNotEmpty()) { AtMasjid.seen(this, l, true); check(); return@getCurrentLocation }
                val out = FloatArray(1)
                val d = App.prefs.masajid.minOfOrNull { m -> Location.distanceBetween(l.latitude, l.longitude, m.lat, m.lng, out); out[0] } ?: Float.MAX_VALUE
                if (App.prefs.away && d <= AWAY_M) App.prefs.backHome = Engine.currentDay().toString()
                App.prefs.away = d > AWAY_M
                if (d > AWAY_M) { App.prefs.lat = l.latitude; App.prefs.lng = l.longitude }
                else App.prefs.masajid.first().let { App.prefs.lat = it.lat; App.prefs.lng = it.lng; if (App.prefs.travel == "off") App.prefs.travel = "auto" }
                Beat.schedule(this) // the next adhan, and the widgets, go by the new place
                AtMasjid.seen(this, l, true)
                check()
            }
        }
    }

    companion object {
        private var me: GuardService? = null
        val running: Boolean get() = me != null
        /** The ten second test. False when the lock isn't running, so nothing could show it. */
        fun trial(): Boolean = me?.let(Trial::start) ?: false
        /** When it last looked at where he is. */
        val looked: Long get() = me?.placedAt ?: 0L
        /** Looks at where he is again, after a masjid was added or moved. */
        fun moved() { me?.placedAt = 0L; poke() }
        fun poke() { me?.let { s -> s.main.post { s.updatePlaceSometimes(); s.check() } } }

        /** Address bars of common browsers. */
        private val BARS = mapOf("com.android.chrome" to "url_bar", "com.chrome.beta" to "url_bar", "com.brave.browser" to "url_bar", "com.microsoft.emmx" to "url_bar", "com.sec.android.app.sbrowser" to "location_bar_edit_text",
            "org.mozilla.firefox" to "mozac_browser_toolbar_url_view", "com.duckduckgo.mobile.android" to "omnibarTextInput")
        /** The part of each app that plays the endless videos. Messages and everything else stay open. */
        private val REELS = mapOf("com.instagram.android" to listOf("clips_viewer_view_pager"), "com.google.android.youtube" to listOf("reel_recycler", "reel_player_page_container"))

        private const val AWAY_M = 80_000f
        private var sentUntil = 0L
        /** Zawiya is opening one of the phone's own pages for him, so strict mode lets that one be for two minutes. */
        fun letThrough() { sentUntil = App.now() + 2 * 60_000 }

        /** Always reachable, even while the phone is closed. */
        private val ALLOWED = setOf(
            "com.google.android.dialer", "com.android.phone", "com.android.server.telecom", "com.android.incallui",
            "com.google.android.projection.gearhead", "com.google.android.apps.safetyhub", "com.android.emergency")
    }

    private var placedAt = 0L
    private fun updatePlaceSometimes() {
        val now = App.now()
        if (now - placedAt < AtMasjid.pace(now)) return
        placedAt = now
        updatePlace()
    }
}
