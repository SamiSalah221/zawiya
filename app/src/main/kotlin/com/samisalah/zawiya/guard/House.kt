package com.samisalah.zawiya.guard

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.t
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Tells Home Assistant about prayers so it can handle the lights. Home Assistant does the timing,
 * so the lights still speak up when the phone is dead or in another room.
 * Messages wait in a queue when home can't be reached.
 */
object House {
    private val io = Executors.newSingleThreadExecutor()

    fun send(event: String, day: String, prayer: String, how: String?) {
        if (App.prefs.homeUrl.isEmpty()) return
        App.store.queue(App.now(), JSONObject().put("event", event).put("date", day).put("prayer", prayer).put("how", how ?: "").toString())
        flush()
    }

    /** Today's closing times. Isha closes at the middle of the night, not at Fajr. */
    fun sendDay(now: Long) {
        if (App.prefs.homeUrl.isEmpty()) return
        val s = Engine.slots(Engine.date(now))
        val maghrib = s[3].adhan
        val ends = JSONObject()
        s.forEach { ends.put(it.prayer.id, hm24(if (it.prayer == Prayer.ISHA) maghrib + (it.ends - maghrib) / 2 else it.ends)) }
        App.store.queue(now, JSONObject().put("event", "day").put("date", Engine.day(now)).put("ends", ends).toString())
        flush()
    }

    private fun hm24(t: Long): String =
        java.time.Instant.ofEpochMilli(t).atZone(Engine.zone).toLocalTime().withSecond(0).withNano(0)
            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))

    fun flush(done: ((String) -> Unit)? = null) {
        val url = App.prefs.homeUrl
        if (url.isEmpty()) return
        io.execute {
            val r = try {
                for ((id, body) in App.store.outbox()) { post(url, body); App.store.sent(id) }
                "Home Assistant got it."
            } catch (e: Exception) { t("Couldn’t reach it: {0}", e.message ?: e.javaClass.simpleName) }
            done?.invoke(r)
        }
    }

    private fun post(url: String, body: String) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.connectTimeout = 5000; c.readTimeout = 5000; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray()) }
            check(c.responseCode in 200..299) { t("it answered {0}", c.responseCode) }
        } finally { c.disconnect() }
    }
}
