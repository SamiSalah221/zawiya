import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.nfc.NfcAdapter
import android.view.View
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Rest
import com.samisalah.zawiya.core.Sticker
import com.samisalah.zawiya.core.Update
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.guard.Quiet
import com.samisalah.zawiya.guard.Stand
import com.samisalah.zawiya.guard.Stickers
import com.samisalah.zawiya.ui.HoldButton
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.RestActivity
import com.samisalah.zawiya.ui.RestView
import com.samisalah.zawiya.ui.StandActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** The prayer stand on a made up phone: the sticker, the resting screen, the question, and everything another app could try. */
class StandTest : Phone() {
    private val nfc = Stickers.nfc
    private val id = "abcdefgh23456789"

    @Before fun ready() { Stand.forget(); App.prefs.standOn = true; App.prefs.stands = setOf(id); Stickers.nfc = { Stickers.Nfc.READY } }
    @After fun clean() { Stand.forget(); Stickers.nfc = nfc; App.prefs.quietFor = emptySet() }

    private fun intent(link: String, action: String = NfcAdapter.ACTION_NDEF_DISCOVERED) = Intent(App.app, StandActivity::class.java).setAction(action).setData(Uri.parse(link))
    private fun sticker(link: String = Sticker.link(id), action: String = NfcAdapter.ACTION_NDEF_DISCOVERED): StandActivity = Robolectric.buildActivity(StandActivity::class.java, intent(link, action)).create().get().also { assertTrue("it closes at once", it.isFinishing) }
    private fun asr() = App.store.prayers("2026-12-29")["2026-12-29/asr"]
    private fun resting(): RestActivity = Robolectric.buildActivity(RestActivity::class.java, Intent(App.app, RestActivity::class.java)).setup().get()
    /** Lies still long enough to rest. */
    private fun settles() { val d = Stand.rest!!.down; for (i in 0..16) { App.fixedNow = d + i * 200L; Stand.felt(false) }; assertEquals(Rest.Phase.RESTING, Stand.rest?.phase) }

    // ---- the way it should go ----

    @Test fun prayingAsrAtHome() {
        at("2026-12-29T15:20"); assertTrue((Engine.lock() as Lock.Prayer).gate is Gate.Ask); sticker(); assertEquals("2026-12-29/asr", Stand.rest?.prayer); assertNull("nothing changes until it lies still", asr()?.plan)
        val v = lockShot("s1_set_down"); assertNotNull("the resting screen covers the closed one", find(v) { it is RestView }); assertTrue(texts(v).any { it == "Pick it up when you’ve prayed." })
        settles(); assertEquals("he's praying here", Plan.HOME, asr()?.plan); assertTrue("and it's quiet", "stand" in App.prefs.quietFor); v.update(Engine.lock()!!, null, 0); save(v, "s2_resting"); assertTrue(texts(v).any { it == "Resting. Double tap when you’re done." })
        assertFalse("no clock counting at him", texts(find(v) { it is RestView }!!).any { x -> x.any { it.isDigit() } })
        at("2026-12-29T15:25"); Stand.handled(); assertTrue(Stand.rest!!.asks); v.update(Engine.lock()!!, null, 0); save(v, "s3_did_you_pray"); assertTrue(texts(v).any { it == "Did you pray Asr?" }); assertNotNull("with the same hold", find(v) { it is HoldButton && it.contentDescription.startsWith("Wallahi, I have prayed Asr") })
        assertNull("still only a question", asr()?.doneAt); assertNotNull(Engine.lock())
        Stand.yes(false); assertEquals("home", asr()?.how); assertNull("and it opens", Engine.lock()); assertFalse(Stand.active); assertFalse("sound is back", Quiet.on)
        sticker(); assertFalse("still beside the sticker, that means nothing", Stand.active); at("2026-12-29T15:26"); sticker(); assertTrue("set down again later it only rests", Stand.active); assertNull(Stand.rest?.prayer)
    }

    @Test fun pickedUpTooSoon() {
        at("2026-12-29T15:20"); Stand.put(App.app); settles(); at("2026-12-29T15:21"); Stand.handled()
        val v = lockShot("s4_still_resting"); assertTrue(texts(v).any { it == "Still resting" }); assertFalse("it doesn't ask, and doesn't blame", texts(find(v) { it is RestView }!!).any { "pray" in it.lowercase() })
        assertTrue("stopping it brings back the closed phone", tap(v, "Stop resting")); v.update(Engine.lock()!!, null, 0); assertNull(find(v) { it is RestView }); assertEquals(View.VISIBLE, v.getChildAt(0).visibility); assertTrue(texts(v).any { it == "Pray Asr" } && texts(v).any { it == "Emergency exit" }); assertNull(asr()?.doneAt); save(v, "s5_closed_with_phones_down")
        assertTrue("the button for a phone with no sticker", tap(v, "Phone’s down")); assertTrue(Stand.active)
        Stand.stop(); App.prefs.standOn = false; assertFalse("not there while the stand is off", texts(lockShot("x")).any { it.startsWith("Phone’s down") })
    }

    @Test fun withoutALock() {
        // the phone isn't closed: between prayers, or with a lock that only reminds
        Stand.put(App.app); val a = resting(); assertNull(Stand.rest?.prayer); shot(a, "s6_only_resting"); assertTrue(a.shows("Quiet until you pick it up."))
        Stand.tap(); assertTrue("a finger that brushed it on the way down", Stand.active); at("2026-12-29T14:01"); settles(); Stand.tap(); settle(); assertFalse("picked up with nothing to ask", Stand.active); assertTrue("and it's gone", a.isFinishing)
        // he said the masjid and isn't due to leave, so nothing is closed, but Asr is in
        at("2026-12-29T15:12"); Engine.plan(((Engine.lock() as Lock.Prayer).gate as Gate.Ask).slot, Plan.MASJID); assertNull(Engine.lock()); Stand.put(App.app); val b = resting(); settles(); assertEquals("his plan stays", Plan.MASJID, asr()?.plan)
        at("2026-12-29T15:18"); Stand.handled(); settle(); shot(b, "s7_asks_without_a_lock"); assertTrue(b.shows("Did you pray Asr?")); b.press("Not yet"); assertTrue(b.isFinishing); assertNull(asr()?.doneAt); assertEquals(Plan.MASJID, asr()?.plan)
    }

    @Test fun turningTheScreenOffByHand() {
        at("2026-12-29T15:20"); sticker(); App.fixedNow = App.fixedNow!! + 1000; Stand.turned(Intent.ACTION_SCREEN_OFF); assertEquals("that counts as set down", Rest.Phase.RESTING, Stand.rest?.phase); assertTrue("stand" in App.prefs.quietFor)
        at("2026-12-29T15:26"); Stand.turned(Intent.ACTION_USER_PRESENT); assertTrue("unlocking it asks", Stand.rest!!.asks); assertNull(asr()?.doneAt)
    }

    @Test fun onAJourney() {
        App.prefs.travel = "on"; Engine.timesChanged(); App.store.putPrayer("2026-12-29/dhuhr", com.samisalah.zawiya.core.Rec()); at("2026-12-29T13:00"); assertNotNull(Engine.lock())
        Stand.put(App.app); settles(); assertEquals(2 * 60_000L, Stand.rest!!.needs); at("2026-12-29T13:03"); Stand.handled(); val v = lockShot("s8_together"); assertNotNull(find(v) { it is HoldButton && it.contentDescription.startsWith("Wallahi, Dhuhr and Asr together") })
        Stand.yes(true); assertEquals("home", App.store.prayers("2026-12-29")["2026-12-29/dhuhr"]?.how); assertEquals("home", asr()?.how)
    }

    @Test fun daysWithoutPrayerHaveNoQuestion() { at("2026-12-29T15:20"); App.prefs.restOn = true; Engine.setRest(true); sticker(); assertNull(Stand.rest?.prayer); settles(); at("2026-12-29T15:40"); Stand.handled(); assertFalse(Stand.active); assertEquals(Engine.EXCUSED, asr()?.how) }

    // ---- it never leaves a phone hanging ----

    @Test fun itAlwaysEnds() {
        shadowOf(App.app.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        at("2026-12-29T15:20"); Stand.put(App.app); settles(); assertTrue(Quiet.on); at("2026-12-29T15:59"); Beat.run(App.app); assertTrue(Stand.active); at("2026-12-29T16:00"); Beat.run(App.app); assertFalse("forty minutes", Stand.active); assertFalse(Quiet.on); assertNotNull("closed as it was", Engine.lock()); assertNull(asr()?.doneAt)
        // the app stops and starts again
        at("2026-12-29T16:10"); Stand.put(App.app); settles(); Stand.forget(); assertTrue("it carries on", Stand.active); assertEquals("2026-12-29/asr", Stand.rest?.prayer)
        // the battery dies, and the phone starts again
        android.provider.Settings.Global.putInt(App.app.contentResolver, android.provider.Settings.Global.BOOT_COUNT, 41); Stand.forget(); assertFalse("nothing carries over a restart", Stand.active); assertTrue(Quiet.on); Beat.run(App.app); assertFalse("and the sound comes back by itself", Quiet.on); assertNotNull("the closed phone asks as it always does", Engine.lock())
        // a rest with no prayer ends when one comes in, so its adhan is heard
        App.store.putPrayer("2026-12-29/asr", com.samisalah.zawiya.core.Rec(doneAt = 1, how = "home")); at("2026-12-29T16:20"); Stand.put(App.app); settles(); at("2026-12-29T17:29"); Beat.run(App.app); assertFalse(Stand.active); assertFalse(Quiet.on)
        assertFalse("none of this goes into a copy", "standNow" in Copy.save() || "quietFor" in Copy.save()); assertTrue("the stand itself does", id in Copy.save())
    }

    // ---- what another app could try ----

    @Test fun onlyThePhoneItselfCanReadASticker() {
        val pm = App.app.packageManager; fun info(c: Class<*>) = pm.getActivityInfo(ComponentName(App.app, c), 0)
        assertEquals("only Android's own NFC service holds this one", "android.permission.DISPATCH_NFC_MESSAGE", info(StandActivity::class.java).permission); assertFalse("nobody opens the resting screen from outside", info(RestActivity::class.java).exported)
        val f = pm.getPackageInfo(App.app.packageName, PackageManager.GET_CONFIGURATIONS).reqFeatures.orEmpty().filter { it.name == "android.hardware.nfc" }; assertTrue("a phone with no NFC can still have Zawiya", f.all { it.flags and android.content.pm.FeatureInfo.FLAG_REQUIRED == 0 })
    }

    @Test fun aFakeStickerDoesNothing() {
        at("2026-12-29T15:20"); App.prefs.strict = true; val before = App.store.prayers("2026-12-29")
        for (x in listOf("zawiya://stand/", "zawiya://stand/$id/yes", "zawiya://stand/$id?prayed=asr", "zawiya://pray/asr", "https://stand/$id")) { sticker(x); assertFalse(x, Stand.active) }
        sticker(Sticker.link(id), Intent.ACTION_VIEW); assertFalse("the wrong kind of message", Stand.active)
        sticker(Sticker.link("zzzzzzzzzzzzzzzz")); assertFalse("one this phone hasn't met", Stand.active); assertEquals("only asks him about it", "zzzzzzzzzzzzzzzz", Stand.stranger); assertEquals(setOf(id), App.prefs.stands)
        assertFalse(Quiet.on); assertEquals("nothing is written down", before, App.store.prayers("2026-12-29")); assertNotNull(Engine.lock())
        // and even with the right address, the most it can do is rest
        sticker(); assertTrue(Stand.active); assertFalse("not silent until it lies still", Quiet.on); assertNotNull(Engine.lock()); settles(); assertNotNull(Engine.lock()); Stand.yes(false); assertNull("no yes without a question", asr()?.doneAt)
        at("2026-12-29T15:21"); Stand.handled(); Stand.yes(true); assertNull("nor when it was too soon", asr()?.doneAt); at("2026-12-29T15:30"); assertNotNull("the lock never looked", Engine.lock()); assertTrue(App.prefs.strict)
        App.prefs.standOn = false; Stand.stop(); at("2026-12-29T15:40"); sticker(); assertFalse("off is off", Stand.active)
    }

    // ---- setting it up ----

    @Test fun settingUp() {
        App.prefs.standOn = false; App.prefs.stands = emptySet(); val a = main(MainActivity.ZAWIYA, "addons"); a.press("Prayer stand"); shot(a, "s9_stand_off"); assertFalse(a.shows("Write the sticker")); a.press("Use a stand"); assertTrue(App.prefs.standOn); shot(a, "s10_stand", 1.6f)
        a.press("Write the sticker"); shot(a, "s11_hold_it", 1.6f); assertTrue(a.shows("Hold your phone to the sticker")); a.press("Cancel"); assertFalse(a.shows("Hold your phone to the sticker"))
        a.press("Print one or get one"); assertEquals("${Update.HOME}/tree/main/stand", shadowOf(a).nextStartedActivity.dataString); for (w in listOf("Tshkeel", "$", "buy", "price", "shop")) assertFalse("nothing is sold in here: $w", a.shows(w))
        App.prefs.stands = setOf(id); a.draw(); a.press("Lock the sticker"); shot(a, "s12_lock_it", 1.2f); assertTrue(a.shows("not even you")); a.press("Cancel")
        a.press("Try it now"); assertEquals(RestActivity::class.java.name, shadowOf(a).nextStartedActivity.component?.className); Stand.stop()
        Stickers.nfc = { Stickers.Nfc.NONE }; a.draw(); shot(a, "s13_no_nfc", 1.4f); assertTrue(a.shows("it doesn’t need one")); assertFalse(a.shows("Write")); assertTrue(a.shows("Phone’s down")); Stickers.nfc = { Stickers.Nfc.OFF }; a.draw(); assertTrue(a.shows("Turn on NFC"))
        Stand.stranger = "zzzzzzzzzzzzzzzz"; a.draw(); shot(a, "s14_new_stand", 1.6f); a.press("Use it with this phone"); assertTrue("zzzzzzzzzzzzzzzz" in App.prefs.stands && id in App.prefs.stands); assertNull(Stand.stranger)
    }

    @Test fun whatIsWrittenOnIt() {
        val m = Stickers.message(id); assertEquals("the address comes first", Sticker.link(id), m.records[0].toUri().toString()); assertEquals("then the app", Sticker.APP, String(m.records[1].payload)); assertEquals(App.app.packageName, Sticker.APP); assertEquals("as small as it says", Sticker.bytes(id), m.toByteArray().size)
        assertEquals("one address for all of his own", App.prefs.standId, App.prefs.standId); assertNotNull(Sticker.id(Sticker.link(App.prefs.standId)))
    }
}
