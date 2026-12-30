package com.samisalah.zawiya.guard

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Recite
import com.samisalah.zawiya.core.Voices
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * The recitation, downloaded from the Quran Foundation when someone asks, and kept in the app's private storage for less than a week.
 *
 * A download is one pass over the files that are missing or old, one after another, and it ends at the first one that fails. Nothing
 * tries again by itself for half a day: the time of the try is written down before the try. A file is only played after its size and
 * SHA-256 match the list in core/Voices.kt.
 */
object Recitation {
    private val io = Executors.newSingleThreadExecutor()
    /** So a file is never put down after Stop or Remove. */
    private val lock = Any()

    /** Only tests replace these three. */
    internal var files: Map<String, Voices.Recording> = Voices.all
    internal var fetch: (String, Int) -> ByteArray = ::web
    /** Anything but Wi-Fi counts as metered, and so does Wi-Fi the phone was told is limited. */
    internal var metered: (Context) -> Boolean = { c ->
        val m = c.getSystemService(ConnectivityManager::class.java); val n = m?.getNetworkCapabilities(m.activeNetwork)
        n == null || !n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || !n.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private class Pass(@Volatile var auto: Boolean, val want: List<String>) {
        @Volatile var stopped = false
        @Volatile var done = 0
    }
    @Volatile private var pass: Pass? = null

    /** Told when a download moves on or ends. Called on the main thread. */
    var changed: () -> Unit = {}

    /** How far a download someone asked for has got, out of how many, or null. */
    val progress: Pair<Int, Int>? get() = pass?.takeIf { !it.auto }?.let { it.done to it.want.size }
    val busy: Boolean get() = pass != null

    private const val MISSED = "Couldn’t get it just now. Check your internet and try again."
    private const val WRONG = "A file didn’t match what it should be, so it wasn’t kept."
    private const val FULL = "There isn’t enough room on the phone."

    private fun dir() = File(App.app.filesDir, "recitation")
    private fun path(name: String) = File(dir(), name)
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** A saved file that's still allowed to be here. One that's a week old, dated ahead, the wrong size or not on the list is deleted. */
    private fun kept(name: String): File? {
        val f = path(name); if (!f.isFile) return null
        val size = files[name]?.size
        if (size == null || f.length() != size.toLong() || Recite.gone(f.lastModified(), App.now())) { f.delete(); return null }
        return f
    }

    private fun stale(now: Long) = files.keys.filter { n -> kept(n).let { it == null || Recite.old(it.lastModified(), now) } }

    /** Whether all of [names] are here to play. */
    fun ready(names: List<String>): Boolean = names.isNotEmpty() && names.all { kept(it) != null }

    /** Whether anything is saved. */
    fun any(): Boolean { sweep(); return !dir().list().isNullOrEmpty() }

    /** The only way to a file for playing it. */
    fun file(name: String): File? {
        val f = kept(name) ?: return null
        val good = try { sha(f.readBytes()) == files.getValue(name).sha256 } catch (e: Exception) { false }
        if (!good) { f.delete(); return null }
        return f
    }

    /**
     * Deletes what may not stay. Needs no internet. The files of one download come seconds apart, so once the first has to go the rest of
     * its hour goes with it, and one alarm is enough for all of them.
     */
    fun sweep() {
        val now = App.now(); val saved = dir().listFiles().orEmpty().filter { !it.name.endsWith(".part") }
        if (saved.any { Recite.gone(it.lastModified(), now) }) saved.filter { Recite.goes(it.lastModified(), now) }.forEach { it.delete() }
        for (f in dir().listFiles().orEmpty()) {
            if (!f.name.endsWith(".part")) kept(f.name) else if (pass == null) f.delete()
        }
    }

    /** When the oldest file has to go, if that's still ahead, so the alarm can be set for it. */
    fun ends(now: Long): Long? = dir().listFiles()?.minOfOrNull { it.lastModified() + Recite.KEEP }?.takeIf { it > now }

    /** Someone asked for it. */
    fun get() {
        pass?.let { it.auto = false; return }
        start(false)
    }

    /** From the alarm: clears out what's too old, and fetches it again only when [Recite.again] says so. */
    fun beat() {
        sweep()
        val p = App.prefs; val now = App.now()
        // the clock went back. The half day is counted from here
        if (p.reciteTried > now) { p.reciteTried = now; return }
        if (!p.reciteHave || pass != null) return
        val unmetered = try { !metered(App.app) } catch (e: Exception) { false }
        if (Recite.again(p.reciteHave, p.recitePlayed, stale(now).isNotEmpty(), unmetered, p.reciteTried, now)) start(true)
    }

    private fun start(auto: Boolean) {
        val now = App.now(); val p = App.prefs
        val want = stale(now)
        if (want.isEmpty()) { p.reciteHave = true; return }
        // written down first, so whatever happens next there's no second try for half a day
        p.reciteTried = now; p.reciteSaid = ""
        val mine = Pass(auto, want); pass = mine
        io.execute { fetchAll(mine) }
    }

    private fun fetchAll(mine: Pass) {
        var why: String? = null
        try {
            for (name in mine.want) {
                if (mine.stopped) break
                // Wi-Fi can drop half way, and nobody said yes to using their data for this
                if (mine.auto && metered(App.app)) break
                why = one(mine, name)
                if (why != null) break
                mine.done++
                App.app.mainExecutor.execute { changed() }
            }
        } catch (e: Exception) { Log.w("Zawiya", "recitation", e); why = MISSED }
        App.app.mainExecutor.execute {
            if (pass !== mine) return@execute
            pass = null
            val p = App.prefs
            // a download nobody asked for stays quiet, unless what came was wrong
            why?.let { if (!mine.auto || it == WRONG) p.reciteSaid = it }
            if (files.keys.all { kept(it) != null }) p.reciteHave = true
            changed()
        }
    }

    /** Fetches one file. Null when it went well, or else what to tell them. */
    private fun one(mine: Pass, name: String): String? {
        val want = files.getValue(name)
        val got = try { fetch(Voices.SITE + name, want.size) } catch (e: Exception) { Log.w("Zawiya", "recitation", e); return MISSED }
        return synchronized(lock) {
            val part = path("$name.part")
            if (mine.stopped) null else try {
                dir().mkdirs(); part.writeBytes(got)
                // what's checked is what was written
                if (part.length() != want.size.toLong() || sha(part.readBytes()) != want.sha256) WRONG
                else {
                    Files.move(part.toPath(), path(name).toPath(), StandardCopyOption.REPLACE_EXISTING)
                    path(name).setLastModified(App.now())
                    null
                }
            } catch (e: Exception) { Log.w("Zawiya", "recitation", e); FULL } finally { part.delete() }
        }
    }

    /** What's already here stays, and the next download carries on from it. */
    fun stop() {
        synchronized(lock) { pass?.stopped = true; pass = null }
        changed()
    }

    /** Deletes the recordings, and nothing is fetched again unless they ask. */
    fun remove() {
        Voice.stop()
        synchronized(lock) {
            pass?.stopped = true; pass = null
            dir().listFiles()?.forEach { it.delete() }
        }
        App.prefs.reciteHave = false; App.prefs.recitePlayed = 0L; App.prefs.reciteSaid = ""
        changed()
    }

    internal fun web(u: String, most: Int): ByteArray {
        require(u.startsWith("https://")) { "https only" }
        return read(URL(u).openConnection() as HttpURLConnection, most)
    }

    /** One request. A redirect isn't followed, and nothing longer than [most] bytes is taken. */
    internal fun read(h: HttpURLConnection, most: Int): ByteArray = try {
        h.connectTimeout = 15_000; h.readTimeout = 30_000; h.instanceFollowRedirects = false
        // Android's own would name the phone's model
        h.setRequestProperty("User-Agent", "Zawiya")
        val code = h.responseCode
        if (code != 200) error("answered $code")
        val b = h.inputStream.use { it.readNBytes(most + 1) }
        if (b.size > most) error("too big")
        b
    } finally { h.disconnect() }
}
