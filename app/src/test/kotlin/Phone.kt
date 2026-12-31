import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.LockIn
import com.samisalah.zawiya.core.Method
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.Suggest
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.Update
import com.samisalah.zawiya.core.Why
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.data.Link
import com.samisalah.zawiya.data.Masjid
import com.samisalah.zawiya.data.Store
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Calendars
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.guard.Updates
import com.samisalah.zawiya.ui.AskActivity
import com.samisalah.zawiya.ui.LockView
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.NextWidget
import com.samisalah.zawiya.ui.Qibla
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.util.TimeZone

/** What every test on a made up phone needs: a set day, a masjid, and ways to look at a screen, tap it and save a picture of it. Write yours as `class YourTest : Phone()`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-notlong-420dpi")
abstract class Phone {
    protected val out = File("build/shots").apply { mkdirs() }
    protected val host = object : LockView.Host { override fun changed() = Unit; override fun openAllowed(which: Apps.Tool, to: Spot?) = Unit }
    protected val today: LocalDate = LocalDate.parse("2026-12-29")
    protected val ICC = Masjid("ICC Tempe", 33.4240604, -111.9369396, 120)

    @Before fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Phoenix")); com.samisalah.zawiya.guard.MasjidTimes.fetch = { error("no internet in tests") }
        with(com.samisalah.zawiya.guard.Recitation) { changed = {}; stop(); files = com.samisalah.zawiya.core.Voices.all; fetch = { _, _ -> error("no internet in tests") }; metered = { true } }
        App.prefs.startedAt = t("2026-12-29T00:00"); App.prefs.masajid = listOf(ICC); App.prefs.method = Method.MASJID
        App.prefs.hadBefore = false   // nobody here is asked to pick a level, unless a test says they are
        org.robolectric.Shadows.shadowOf(App.app.packageManager).setCanRequestPackageInstalls(false)   // it outlives the test that sets it
        Engine.timesChanged(); Engine.tripsChanged(); Calendars.forget()
        at("2026-12-29T14:00")
        for (p in listOf("fajr", "dhuhr")) pray("2026-12-29/$p")
    }

    @After fun tearDown() { App.app.speak(Lang.EN); App.fixedNow = null; Engine.live = null; Engine.timesChanged(); Engine.tripsChanged(); Calendars.forget() }

    protected fun at(s: String) { App.fixedNow = t(s); Engine.tripsChanged() }
    protected fun pray(k: String, how: String = "mosque") = App.store.putPrayer(k, Rec(if (how == "mosque") Plan.MASJID else Plan.HOME, doneAt = App.now(), how = how))
    /** The lock switched on and running, as far as anything asking can tell. */
    protected fun locking(f: () -> Unit) {
        val me = GuardService::class.java.getDeclaredField("me").apply { isAccessible = true }
        val on = android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES; val all = App.app.contentResolver
        me.set(null, Robolectric.buildService(GuardService::class.java).get())
        android.provider.Settings.Secure.putString(all, on, "${App.app.packageName}/.guard.GuardService")
        try { f() } finally { me.set(null, null); android.provider.Settings.Secure.putString(all, on, "") }
    }

    protected fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(450))

    protected fun save(v: View, name: String, tall: Float = 1f) {
        settle()
        val m = RuntimeEnvironment.getApplication().resources.displayMetrics
        val h = (m.heightPixels * tall).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(m.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, m.widthPixels, h)
        val b = Bitmap.createBitmap(m.widthPixels, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    protected fun lockShot(name: String, metres: Float? = null, since: Long = App.now(), then: (LockView) -> Unit = {}): LockView {
        val l = Engine.lock() ?: error("not locked at $name")
        return LockView(RuntimeEnvironment.getApplication(), host).also { it.update(l, metres, since); then(it); save(it, name) }
    }

    protected fun texts(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> listOfNotNull(v.contentDescription?.toString()) + (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> listOfNotNull(v.contentDescription?.toString())
    }

    /** The top thing on the screen wins, the way a finger would find it. */
    protected fun tap(v: View, s: String): Boolean {
        if (v is ViewGroup && (v.childCount - 1 downTo 0).any { tap(v.getChildAt(it), s) }) return true
        return v.isClickable && (v.contentDescription?.trimStart('\u2068')?.startsWith(s) == true || (v as? TextView)?.text?.toString() == s) && v.performClick()
    }
    protected fun find(v: View, f: (View) -> Boolean): View? = if (f(v)) v else (v as? ViewGroup)?.let { g -> (g.childCount - 1 downTo 0).firstNotNullOfOrNull { find(g.getChildAt(it), f) } }

    protected fun Activity.shows(s: String) = texts(window.decorView).any { s in it }
    protected fun Activity.press(s: String) { settle(); assertTrue("nothing to tap called \"$s\" in ${texts(window.decorView).filter { it.length < 60 }.distinct().take(80)}", tap(window.decorView, s)); settle() }
    /** Opens a part of My day by the prayer’s id, when it’s shut. */
    protected fun Activity.unfold(part: String) { settle(); find(window.decorView) { it.tag == "strip-$part" }?.let { it.performClick(); settle() } }
    /** Taps [s] wherever it is on My day, opening one part after another until it turns up. */
    protected fun Activity.reach(s: String) {
        settle(); if (tap(window.decorView, s)) { settle(); return }
        for (part in listOf("fajr", "dhuhr", "asr", "maghrib", "isha")) { unfold(part); if (tap(window.decorView, s)) { settle(); return } }
        press(s)
    }
    /** The sheet for a prayer, from its sky. */
    protected fun Activity.sheet(part: String) { unfold(part); find(window.decorView) { it.tag == "sky-$part" }!!.performClick(); settle() }
    /** Opens the first idea on the day, in whichever part it is. */
    protected fun Activity.idea() {
        for (part in listOf("", "fajr", "dhuhr", "asr", "maghrib", "isha")) { unfold(part); find(window.decorView) { it.tag == "idea" }?.let { it.performClick(); settle(); return } }
        throw AssertionError("no idea on the day")
    }
    protected fun Activity.type(s: String) { (find(window.decorView) { it is EditText } as EditText).setText(s) }
    protected fun shot(a: Activity, name: String, tall: Float = 1f) = save(a.window.decorView, name, tall)
    protected fun main(tab: String = MainActivity.DAY, room: String? = null): MainActivity =
        Robolectric.buildActivity(MainActivity::class.java, Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java).putExtra("tab", tab)).setup().get().also { if (room != null) it.open(room); settle() }
    /** The whole day, which is the first tab. */
    protected fun day(): MainActivity = main().also { settle() }
    /** A page on top of a tab, from wherever they are, so that back leads to the tab. */
    protected fun MainActivity.into(room: String) { settle(); open(room); settle() }
}
