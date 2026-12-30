import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.OtherMasjid
import com.samisalah.zawiya.ui.ElsewhereActivity
import com.samisalah.zawiya.ui.HoldButton
import com.samisalah.zawiya.ui.LockView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** "I'm already at a masjid", for one that isn't saved, and the question about saving it. */
class ElsewhereTest : Phone() {
    private val nm get() = shadowOf(App.app.getSystemService(NotificationManager::class.java))
    private fun said() = nm.allNotifications.map { it.extras.getString("android.title") }
    private fun rec(p: String = "asr") = App.store.prayers("2026-12-29")["2026-12-29/$p"]
    private fun asr() = Engine.slots(today).first { it.prayer == Prayer.ASR }

    private fun here(lat: Double = 33.5, lng: Double = -112.1) {
        shadowOf(App.app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val lm = shadowOf(App.app.getSystemService(LocationManager::class.java))
        lm.setLocationEnabled(true); lm.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        lm.setLastKnownLocation(LocationManager.GPS_PROVIDER, Location(LocationManager.GPS_PROVIDER).apply { latitude = lat; longitude = lng; accuracy = 20f; elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() })
    }

    /** Attached to a window, so what a hold posts gets run. */
    private fun closed(): Pair<Activity, LockView> {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        val v = LockView(a, host); a.setContentView(v); v.update(Engine.lock()!!, null, App.now()); settle()
        return a to v
    }

    private fun hold(v: View, what: String) {
        settle()
        val b = find(v) { it is HoldButton && it.contentDescription.startsWith(what) } ?: error("no button to hold called $what in ${texts(v)}")
        fun draw() = v.draw(Canvas(Bitmap.createBitmap(1100, 2400, Bitmap.Config.ARGB_8888)))
        draw()
        val now = SystemClock.uptimeMillis(); b.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1f, 1f, 0))
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(4)); draw(); settle()
    }

    @Test fun someoneNewIsNotAskedToSwear() {
        App.prefs.level = 1; App.prefs.guideAsked = true; assertTrue("as kept from before", App.prefs.wallahi)
        at("2026-12-29T15:20"); val (_, v) = closed(); assertTrue(tap(v, "I’m already at a masjid")); settle()
        assertTrue(texts(v).none { "Wallahi" in it || "swearing" in it }); assertNotNull(find(v) { it is HoldButton && it.contentDescription.startsWith("I’m at a masjid") })
    }

    @Test fun theThirdChoice() {
        at("2026-12-29T15:20")
        val (_, v) = closed(); save(v, "el_ask"); assertTrue(tap(v, "I’m already at a masjid")); save(v, "el_there", 1.4f)
        assertTrue(texts(v).any { it == "Iqamah there isn’t known, so about 3:56 PM." })
        assertNull("opening this screen logs nothing", rec()?.arrivedAt)
        assertTrue(tap(v, "3:45")); save(v, "el_there_told", 1.4f); assertTrue(texts(v).any { it == "Iqamah is at 3:45 PM." })
        hold(v, "Wallahi, I’m at a masjid")
        assertNull("open right away", Engine.lock()); assertNotNull(rec()?.arrivedAt); assertNull("not logged yet", rec()?.doneAt)
        at("2026-12-29T15:55"); Engine.gate(); assertEquals("mosque", rec()?.how); assertEquals(t("2026-12-29T15:45"), rec()?.doneAt)
    }

    @Test fun fromTheOtherScreens() {
        at("2026-12-29T15:25"); Engine.plan(asr(), Plan.MASJID)
        lockShot("el_go").let { assertTrue(texts(it).any { s -> s == "I’m already at a masjid" }) }
        Engine.plan(asr(), Plan.HOME)
        lockShot("el_pray").let { assertTrue(texts(it).any { s -> s == "I’m already at a masjid" }) }
    }

    @Test fun locationOffStillOpensAndAsksNothing() {
        at("2026-12-29T15:20"); assertTrue(OtherMasjid.take(App.app, asr()))
        assertNull(Engine.lock()); assertNull(OtherMasjid.said?.lat)
        at("2026-12-29T16:30"); Beat.run(App.app); assertEquals("mosque", rec()?.how); assertFalse("Save this masjid?" in said()); assertEquals("", App.prefs.elsewhere)
    }

    @Test fun savingIt() {
        here(); at("2026-12-29T15:20"); OtherMasjid.take(App.app, asr())
        assertFalse("never in a saved copy", "elsewhere" in Copy.save())
        at("2026-12-29T16:00"); Beat.run(App.app); assertFalse("not in the middle of the prayer", "Save this masjid?" in said())
        at("2026-12-29T16:12"); Beat.run(App.app); assertEquals(1, said().count { it == "Save this masjid?" }); Beat.run(App.app); assertEquals("once", 1, said().count { it == "Save this masjid?" })
        main().let { assertTrue(it.shows("Save this masjid?")); shot(it, "el_card") }
        val a = Robolectric.buildActivity(ElsewhereActivity::class.java).setup().get(); settle(); shot(a, "el_save")
        a.press("Save it"); assertEquals("a name first", 1, App.prefs.masajid.size)
        a.type("The other one"); a.press("Save it")
        assertEquals(listOf("ICC Tempe", "The other one"), App.prefs.masajid.map { it.name }); assertEquals("", App.prefs.elsewhere); assertNull(OtherMasjid.question())
    }

    @Test fun sayingNo() {
        here(); at("2026-12-29T15:20"); OtherMasjid.take(App.app, asr()); at("2026-12-29T16:12"); Engine.gate()
        val a = Robolectric.buildActivity(ElsewhereActivity::class.java).setup().get(); settle(); a.press("No, thanks")
        assertEquals("", App.prefs.elsewhere); assertEquals(1, App.prefs.masajid.size); assertFalse("never in a saved copy", "elsewhereNo" in Copy.save())
        here(); at("2026-12-29T17:30"); val maghrib = Engine.slots(today).first { it.prayer == Prayer.MAGHRIB }; assertTrue(OtherMasjid.take(App.app, maghrib))
        assertNull("that place isn't kept again", OtherMasjid.said?.lat)
    }

    @Test fun takingItBack() {
        here(); at("2026-12-29T15:20"); OtherMasjid.take(App.app, asr()); assertTrue(OtherMasjid.taken(asr()))
        main().let { it.press("Asr"); shot(it, "el_sheet"); it.press("I’m not there after all") }
        assertNull(rec()?.arrivedAt); assertEquals("", App.prefs.elsewhere); assertNotNull("and it asks again", Engine.lock())
    }

    @Test fun beforeTheAdhanInTheGentleWay() {
        App.prefs.closing = "gentle"; pray("2026-12-29/asr"); at("2026-12-29T16:57"); Beat.run(App.app)
        val n = nm.allNotifications.first { it.extras.getString("android.title") == "Maghrib: masjid or home?" }
        assertEquals("I’m already at a masjid", n.actions[2].title.toString())
        val i = shadowOf(n.actions[2].actionIntent).savedIntent
        val a = Robolectric.buildActivity(ElsewhereActivity::class.java, i).setup().get(); settle(); shot(a, "el_from_note", 1.4f)
        assertNull("tapping the notification logs nothing", rec("maghrib")?.arrivedAt)
        hold(a.window.decorView, "Wallahi, I’m at a masjid"); assertNotNull(rec("maghrib")?.arrivedAt)
        at("2026-12-29T17:29"); assertNull("and nothing closes at the adhan", Engine.lock())
    }

    @Test fun aJoinedPairLogsTogether() {
        App.prefs.travel = "on"; App.store.putPrayer("2026-12-29/dhuhr", Rec()); at("2026-12-29T12:45")
        assertTrue(OtherMasjid.take(App.app, Engine.slots(today).first { it.prayer == Prayer.DHUHR }, both = true))
        at("2026-12-29T13:20"); Engine.gate(); assertEquals("mosque", rec("dhuhr")?.how); assertEquals("before its own adhan", "mosque", rec()?.how)
    }

    @Test fun onlyAFreshStillFix() {
        at("2026-12-29T15:20")
        for ((what, change) in listOf<Pair<String, Location.() -> Unit>>("from a minute ago" to { elapsedRealtimeNanos -= 60_000_000_000L }, "on the road" to { speed = 12f })) {
            App.store.putPrayer("2026-12-29/asr", Rec()); here()
            val lm = App.app.getSystemService(LocationManager::class.java)
            shadowOf(lm).setLastKnownLocation(LocationManager.GPS_PROVIDER, Location(lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)!!).apply(change))
            assertTrue(OtherMasjid.take(App.app, asr())); assertNull(what, OtherMasjid.said?.lat)
        }
        OtherMasjid.place(Location(LocationManager.GPS_PROVIDER).apply { latitude = 33.5; longitude = -112.1; accuracy = 20f; speed = 12f }); assertNull("nor a later one on the road", OtherMasjid.said?.lat)
    }

    @Test fun noAdhanOnceTheyAreThere() {
        pray("2026-12-29/asr"); at("2026-12-29T17:00"); val maghrib = Engine.slots(today).first { it.prayer == Prayer.MAGHRIB }
        assertTrue(OtherMasjid.take(App.app, maghrib)); at("2026-12-29T17:29"); Beat.run(App.app); assertFalse("Maghrib" in said())
        OtherMasjid.undo(); assertEquals("taken back, so it can call again", "", App.prefs.skipAdhan)
    }

    @Test fun notForOneFromBeforeSetup() {
        App.prefs.startedAt = t("2026-12-29T16:00"); at("2026-12-29T16:05")
        assertFalse(OtherMasjid.may(asr())); assertFalse(OtherMasjid.take(App.app, asr())); assertNull(rec()?.arrivedAt)
    }

    @Test fun jumuahIsNotJoined() {
        for (k in listOf("2026-12-31/asr", "2026-12-31/maghrib", "2026-12-31/isha", "2027-01-01/fajr")) pray(k)
        App.prefs.travel = "on"; at("2027-01-01T12:45"); assertTrue(Engine.slots(Engine.date()).first { it.prayer == Prayer.DHUHR }.jumuah)
        val (_, v) = closed(); assertTrue(tap(v, "I’m already at a masjid")); settle()
        assertNotNull(find(v) { it is HoldButton && it.contentDescription.startsWith("Wallahi, I’m at a masjid.") })
        assertNull(find(v) { it is HoldButton && it.contentDescription.startsWith("Wallahi, I’m at a masjid for") })
    }

    @Test fun inArabic() {
        App.app.speak(Lang.AR); here(); at("2026-12-29T15:20")
        val (_, v) = closed(); save(v, "el_ask_ar"); val third = com.samisalah.zawiya.core.t("I’m already at a masjid"); assertTrue(tap(v, third)); save(v, "el_there_ar", 1.4f)
        OtherMasjid.take(App.app, asr()); at("2026-12-29T16:12"); Engine.gate()
        val a = Robolectric.buildActivity(ElsewhereActivity::class.java).setup().get(); settle(); shot(a, "el_save_ar")
        main().let { shot(it, "el_card_ar") }
    }
}
