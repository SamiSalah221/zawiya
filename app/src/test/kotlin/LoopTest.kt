import android.app.AlarmManager
import android.os.Looper
import com.samisalah.zawiya.App
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.MasjidTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger

/** In 0.5.0 and 0.5.1 every download of the iqamah times asked for two more, and the alarm for the adhan was pushed back each time, so it never went off. */
class LoopTest : Phone() {
    private val page = """{"data":{"salah":[{"date":"Tuesday, Dec 29, 2026","fajr":"6:02AM","sunrise":"7:31AM","zuhr":"12:30PM","asr":"3:11PM","maghrib":"5:29PM","isha":"6:43PM"}],"iqamah":[{"date":"Tuesday, Dec 29, 2026","fajr":"6:30AM","zuhr":"1:15PM","asr":"4:00PM","maghrib":"5:36PM","isha":"7:00PM"}],"masjid_info":{"name":"A Masjid","location":"1 Main St"}}}"""

    /** A real little web server on this computer, since the mistake was in the part that other tests replace. */
    private fun serve(answer: Int, f: (String, AtomicInteger) -> Unit) = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")).use { s ->
        val asked = AtomicInteger()
        Thread { while (!s.isClosed) try { s.accept().use { c ->
            val r = c.getInputStream().bufferedReader(); while (!r.readLine().isNullOrEmpty()) Unit
            asked.incrementAndGet(); val b = page.toByteArray()
            c.getOutputStream().apply { write("HTTP/1.1 $answer X\r\nContent-Type: application/json\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(b); flush() }
        } } catch (e: Exception) { } }.apply { isDaemon = true }.start()
        f("http://127.0.0.1:${s.localPort}/", asked)
    }

    private fun pump(times: Int, until: () -> Boolean = { false }) { repeat(times) { if (until()) return; Thread.sleep(20); shadowOf(Looper.getMainLooper()).idle() } }

    @Test fun oneLookIsOneDownload() = serve(200) { u, asked ->
        MasjidTimes.fetch = { MasjidTimes.web(u) }; var said: String? = null
        assertNotNull("a masjid is being followed", MasjidTimes.id()); MasjidTimes.look(true) { said = it }
        pump(250) { said != null }; assertEquals("These are the newest.", said)
        pump(25); assertEquals("one look asks once", 1, asked.get())
        repeat(20) { MasjidTimes.look() }; pump(25); assertEquals("and not again for half a day", 1, asked.get())
    }

    @Test fun aPageThatFailsIsNotTheTimes() = serve(500) { u, asked ->
        assertTrue("it says what went wrong", runCatching { MasjidTimes.web(u) }.exceptionOrNull()?.message.orEmpty().contains("500"))
        pump(25); assertEquals(1, asked.get())
    }

    @Test fun askingAgainNeverPushesTheAlarmBack() {
        fun next() = shadowOf(App.app.getSystemService(AlarmManager::class.java)).scheduledAlarms.single { it.type == AlarmManager.RTC_WAKEUP }.triggerAtTime
        App.prefs.wuduOn = true; App.prefs.wuduAt = 0L // something is due right now
        Beat.schedule(App.app); val first = next(); assertTrue(first - System.currentTimeMillis() in 1..5_000L)
        repeat(5) { Thread.sleep(30); Beat.schedule(App.app) }
        assertEquals("the alarm stays where it was", first, next())
    }
}
