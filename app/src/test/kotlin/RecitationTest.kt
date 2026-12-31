import android.content.Context
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Recite
import com.samisalah.zawiya.core.Voices
import com.samisalah.zawiya.core.t as say
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Copy
import com.samisalah.zawiya.guard.Recitation
import com.samisalah.zawiya.guard.Voice
import com.samisalah.zawiya.ui.MainActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Made up stand-ins under the real names, since the real sound is never here. */
object Pretend {
    fun bytes(name: String): ByteArray = "pretend $name ".repeat(80).toByteArray()
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    val table: Map<String, Voices.Recording> by lazy { Voices.all.keys.associateWith { Voices.Recording(bytes(it).size, sha(bytes(it))) } }
    fun file(name: String) = File(File(App.app.filesDir, "recitation"), name)
    /** As if [names] were downloaded at [at]. */
    fun save(names: Collection<String> = Voices.all.keys, at: Long = App.now()) {
        Recitation.files = table
        for (n in names) file(n).apply { parentFile!!.mkdirs(); writeBytes(bytes(n)); setLastModified(at) }
    }
    fun name(url: String) = url.substringAfterLast('/')
}

/** The recitation is downloaded once when asked, never tried again in a hurry, and only played when it's whole and new enough. */
class RecitationTest : Phone() {
    private val day = 24 * 3_600_000L
    private val asked = AtomicInteger()
    private val gate = Semaphore(0)

    @Before fun standIns() { Recitation.files = Pretend.table; Recitation.metered = { false } }
    @After fun letAllGo() { gate.release(1000); Recitation.stop(); Voice.stop() }

    private fun good() { Recitation.fetch = { u, _ -> asked.incrementAndGet(); Pretend.bytes(Pretend.name(u)) } }
    /** Each file waits to be let through. */
    private fun slow() { Recitation.fetch = { u, _ -> asked.incrementAndGet(); gate.tryAcquire(20, TimeUnit.SECONDS); Pretend.bytes(Pretend.name(u)) } }

    private fun wait(f: () -> Boolean = { !Recitation.busy }) {
        val end = System.currentTimeMillis() + 20_000
        while (!f()) { assertTrue("it never finished", System.currentTimeMillis() < end); Thread.sleep(10); settle() }
        settle()
    }
    private fun saved() = Pretend.file("x").parentFile!!.list()?.sorted().orEmpty()

    @Test fun noneThenTheSheetThenProgressThenAfter() {
        for (l in listOf(Lang.EN, Lang.AR)) {
            App.app.speak(l); Recitation.remove(); slow(); asked.set(0); gate.drainPermits()
            val a = main(MainActivity.ZAWIYA, "learn surah 112")
            assertTrue(a.shows(say("Get the recitation")))
            assertFalse("no Listen until it's here", a.shows(say("Listen")))
            shot(a, "recite_none_${l.id}", 1.8f)
            a.press(say("Get the recitation")); assertTrue(a.shows("Quran Foundation")); shot(a, "recite_sheet_${l.id}")
            a.press(say("Not now")); assertEquals("nothing without a yes", 0, asked.get())
            a.press(say("Get the recitation")); a.press(say("Download"))
            gate.release(12); wait { (Recitation.progress?.first ?: 0) == 12 }
            assertTrue(a.shows(say("Getting the recitation, {0} of {1}", 12, 53)) && a.shows(say("Stop"))); shot(a, "recite_progress_${l.id}", 1.8f)
            // the last file is in a moment before the page is drawn with it
            gate.release(100); wait { !Recitation.busy && a.shows(say("Listen to the whole surah")) }
            assertEquals(53, asked.get()); assertTrue(App.prefs.reciteHave)
            assertTrue(a.shows(say("Listen to the whole surah")) && !a.shows(say("Get the recitation"))); shot(a, "recite_after_${l.id}", 2.2f)
        }
    }

    @Test fun learningWorksWithoutItAndTheLineScreenAsksNothing() {
        val a = main(MainActivity.ZAWIYA, "learn"); a.press("Learn it")
        assertTrue(a.shows("Say it a few times.") && a.shows("Get the recitation"))
        a.press("Hide it"); a.press("I had it"); assertTrue(a.shows("That’s enough for today"))
        assertEquals(0, asked.get())
    }

    @Test fun stopKeepsWhatCameAndTheNextTapCarriesOn() {
        slow(); val a = main(MainActivity.ZAWIYA, "learn surah 112"); a.press("Get the recitation"); a.press("Download")
        gate.release(2); wait { Recitation.progress?.first == 2 && asked.get() == 3 }
        a.press("Stop"); assertFalse(Recitation.busy); assertTrue(a.shows("Get the recitation"))
        gate.release(100); a.press("Get the recitation"); a.press("Download"); wait()
        assertEquals("the two that came aren't asked for again", 3 + 51, asked.get()); assertEquals(Voices.all.keys.sorted(), saved())
    }

    @Test fun removeDeletesAndStopsFetching() {
        Pretend.save(); App.prefs.reciteHave = true; App.prefs.recitePlayed = App.now(); good()
        val a = main(MainActivity.ZAWIYA, "learn"); a.press("Remove the recordings")
        assertTrue(saved().isEmpty()); assertFalse(App.prefs.reciteHave); assertFalse(a.shows("Remove the recordings"))
        at("2026-12-31T14:00"); Beat.run(App.app); wait(); assertEquals(0, asked.get())
    }

    /** Someone who has it and listens, whose files are gone, on Wi-Fi. One try, then none for half a day. */
    private fun oncePerHalfDay(answer: (String, Int) -> ByteArray) {
        Recitation.fetch = { u, most -> asked.incrementAndGet(); answer(u, most) }
        App.prefs.reciteHave = true; App.prefs.recitePlayed = App.now()
        Beat.run(App.app); wait(); assertEquals(1, asked.get())
        repeat(30) { Beat.run(App.app); wait() }
        main(MainActivity.ZAWIYA, "learn"); main(MainActivity.ZAWIYA, "learn surah 1")
        assertEquals("not again, however often it's poked", 1, asked.get())
        at("2026-12-30T01:59"); Beat.run(App.app); wait(); assertEquals("nor a minute early", 1, asked.get())
        at("2026-12-30T02:00"); Beat.run(App.app); wait(); assertEquals("half a day later, once", 2, asked.get())
        repeat(10) { Beat.run(App.app); wait() }; assertEquals(2, asked.get())
        assertTrue("and nothing was kept", saved().isEmpty())
    }

    /** A real little web server, so the part that talks to the internet is the part under test. */
    private fun serve(status: String, body: ByteArray, extra: String = "", f: ((String, Int) -> ByteArray) -> Unit) = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")).use { s ->
        val hits = AtomicInteger()
        Thread { while (!s.isClosed) try { s.accept().use { c ->
            val r = c.getInputStream().bufferedReader(); while (!r.readLine().isNullOrEmpty()) Unit
            hits.incrementAndGet()
            c.getOutputStream().apply { write("HTTP/1.1 $status\r\n${extra}Content-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(body); flush() }
        } } catch (e: Exception) { } }.apply { isDaemon = true }.start()
        val url = "http://127.0.0.1:${s.localPort}/"
        f { _, most -> Recitation.read(URL(url).openConnection() as HttpURLConnection, most) }
        assertEquals("the server heard from it as often as it was asked to", asked.get(), hits.get())
    }

    @Test fun aMissingFileIsTriedOnce() = serve("404 Not Found", ByteArray(3)) { oncePerHalfDay(it) }
    @Test fun aRedirectIsNotFollowed() = serve("302 Found", ByteArray(0), "Location: /elsewhere\r\n") { oncePerHalfDay(it) }
    @Test fun aFileThatIsTooBigIsTriedOnce() = serve("200 OK", ByteArray(100_000)) { oncePerHalfDay(it) }
    @Test fun aTimeoutIsTriedOnce() = oncePerHalfDay { _, _ -> throw SocketTimeoutException("timed out") }
    @Test fun aWrongHashIsTriedOnce() {
        oncePerHalfDay { u, _ -> Pretend.bytes(Pretend.name(u)).also { it[0] = 'X'.code.toByte() } }
        assertTrue("they're told", main(MainActivity.ZAWIYA, "learn").shows("didn’t match"))
    }

    @Test fun aTapThatFailsSaysSoAndIsNotRetried() {
        Recitation.fetch = { _, _ -> asked.incrementAndGet(); throw SocketTimeoutException("timed out") }
        App.prefs.reciteHave = true; App.prefs.recitePlayed = App.now()
        val a = main(MainActivity.ZAWIYA, "learn surah 112"); a.press("Get the recitation"); a.press("Download"); wait()
        assertTrue(a.shows("Couldn’t get it just now.") && a.shows("Get the recitation"))
        Beat.run(App.app); wait(); assertEquals(1, asked.get())
        a.press("Get the recitation"); a.press("Download"); wait(); assertEquals("a tap is theirs to make", 2, asked.get())
    }

    @Test fun onlyHttps() {
        assertTrue(runCatching { Recitation.web("http://127.0.0.1:9/001001.mp3", 10) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun aClockSetBackWaitsHalfADayFromNow() {
        good(); App.prefs.reciteHave = true; App.prefs.recitePlayed = App.now(); App.prefs.reciteTried = App.now() + 30 * day
        Beat.run(App.app); wait(); assertEquals(0, asked.get()); assertEquals(App.now(), App.prefs.reciteTried)
    }

    @Test fun fetchedAgainOnlyWhenEverythingSaysSo() {
        good(); App.prefs.reciteHave = true
        Pretend.save(at = App.now() - 4 * day); App.prefs.recitePlayed = App.now(); Beat.run(App.app); wait(); assertEquals("four days old is fine", 0, asked.get())
        Pretend.save(at = App.now() - 5 * day)
        Recitation.metered = { true }; Beat.run(App.app); wait(); assertEquals("not on their data", 0, asked.get())
        Recitation.metered = { error("no telling") }; Beat.run(App.app); wait(); assertEquals("nor when it can't tell", 0, asked.get())
        Recitation.metered = { false }; App.prefs.recitePlayed = App.now() - 7 * day; Beat.run(App.app); wait(); assertEquals("nor in a week without listening", 0, asked.get())
        App.prefs.recitePlayed = App.now() - day; Beat.run(App.app); wait(); assertEquals(53, asked.get())
        assertEquals(App.now(), Pretend.file("001001.mp3").lastModified())
        Beat.run(App.app); wait(); assertEquals(53, asked.get())
    }

    @Test fun aWeekOldIsDeletedWithNoInternet() {
        Pretend.save(listOf("001001.mp3"), App.now() - 7 * day); Pretend.save(listOf("001002.mp3"), App.now() - Recite.KEEP + 2 * HOUR)
        Pretend.save(listOf("001004.mp3", "001005.mp3"), App.now() - Recite.KEEP + 5_000)
        Pretend.save(listOf("001003.mp3"), App.now() + day)
        Beat.run(App.app); assertEquals("the old one, those seconds behind it, and the one from the future", listOf("001002.mp3"), saved())
        assertEquals("and the alarm knows when the next one goes", App.now() + 2 * HOUR, Recitation.ends(App.now()))
    }

    @Test fun onlyAGoodFileCanBePlayed() {
        val name = "112001.mp3"
        Pretend.save(listOf(name)); assertNotNull(Recitation.file(name))
        val changed = Pretend.bytes(name).also { it[0] = 'X'.code.toByte() }
        Pretend.file(name).apply { writeBytes(changed); setLastModified(App.now()) }
        assertNull("changed since it came", Recitation.file(name)); assertFalse(Pretend.file(name).exists())
        Pretend.save(listOf(name), App.now() - 7 * day)
        val context: Context = RuntimeEnvironment.getApplication()
        assertNull("too old for the player too", Voice.open(context, name)); assertFalse(Pretend.file(name).exists())
        assertNull("and one that was never here", Recitation.file("112002.mp3"))
    }

    @Test fun noneOfItGoesInACopy() {
        App.prefs.reciteHave = true; App.prefs.recitePlayed = 5; App.prefs.reciteTried = 6; App.prefs.reciteSaid = "x"; Pretend.save()
        val copy = Copy.save()
        for (k in listOf("reciteHave", "recitePlayed", "reciteTried", "reciteSaid", ".mp3")) assertFalse(k, k in copy)
    }
}
