package com.samisalah.zawiya.guard

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Update
import com.samisalah.zawiya.core.t
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Zawiya updating itself, from the project's page on GitHub, or from a file picked or shared by hand. It only takes a newer version
 * signed with the same key, so someone who got into the page still couldn't send a fake one. It never happens while the phone is
 * closed. Everything on the phone stays, because it's the same app.
 */
object Updates {
    private val work = Executors.newSingleThreadExecutor()
    private fun file(c: Context) = File(c.filesDir, "update.apk")
    private const val LIMIT = 80_000_000L
    /** True while one of his screens is open, so nothing closes under his hands. */
    @Volatile var looking = false
    @Volatile private var going = false
    private var known: Pair<Long, Update.Found?>? = null

    // ---- reading an app file ----

    private fun keys(i: PackageInfo): Set<String> = i.signingInfo?.apkContentsSigners?.map { s -> MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }?.toSet() ?: emptySet()
    private fun found(i: PackageInfo?) = i?.let { Update.Found(it.packageName, it.longVersionCode, it.versionName ?: "", keys(it)) }
    /** Only tests replace these two. */
    internal var own: (Context) -> Update.Found = { c -> found(c.packageManager.getPackageInfo(c.packageName, PackageManager.GET_SIGNING_CERTIFICATES))!! }
    fun mine(c: Context): Update.Found = own(c)
    internal var read: (Context, File) -> Update.Found? = { c, f -> try { found(c.packageManager.getPackageArchiveInfo(f.path, PackageManager.GET_SIGNING_CERTIFICATES)) } catch (e: Exception) { null } }

    /** The newer version waiting here, if there is one. */
    fun ready(c: Context): Update.Found? {
        val f = file(c); if (!f.exists()) return null
        val k = known?.takeIf { it.first == f.lastModified() } ?: (f.lastModified() to read(c, f)).also { known = it }
        return k.second?.takeIf { Update.judge(mine(c), it) == Update.Answer.NEWER } ?: null.also { f.delete(); known = null }
    }

    /** Copies one in and checks it. Anything that isn't a newer Zawiya is thrown away. */
    internal fun take(c: Context, open: () -> InputStream?): Pair<Update.Answer, Update.Found?> {
        val tmp = File(c.cacheDir, "incoming.apk")
        try {
            open()?.use { i -> tmp.outputStream().use { o -> val b = ByteArray(65536); var n = 0L; while (true) { val k = i.read(b); if (k < 0) break; n += k; check(n <= LIMIT) { "too big" }; o.write(b, 0, k) } } } ?: return Update.Answer.BROKEN to null
            val f = read(c, tmp); val a = Update.judge(mine(c), f)
            if (a == Update.Answer.NEWER && (ready(c)?.code ?: 0) < f!!.code) { tmp.copyTo(file(c), overwrite = true); known = null }
            return a to f
        } catch (e: Exception) { Log.w("Zawiya", "update", e); return Update.Answer.BROKEN to null } finally { tmp.delete() }
    }

    /** A file he picked, or shared to Zawiya. */
    fun file(c: Context, u: Uri, done: (Update.Answer, String) -> Unit) = work.execute {
        val (a, f) = take(c) { c.contentResolver.openInputStream(u) }
        App.app.mainExecutor.execute { done(a, Update.say(a, f)) }
    }

    // ---- the project's page ----

    /** How it reaches GitHub. Only tests replace this. */
    internal var net: Net = Web
    internal interface Net { /** Where the newest version's page is. */ fun latest(): String?; fun <T> open(url: String, f: (InputStream) -> T): T }
    private object Web : Net {
        private fun <T> ask(url: String, follow: Boolean, f: (HttpURLConnection) -> T): T {
            val h = URL(url).openConnection() as HttpURLConnection
            try { h.connectTimeout = 15_000; h.readTimeout = 60_000; h.instanceFollowRedirects = follow; return f(h) } finally { h.disconnect() }
        }
        override fun latest() = ask(Update.LATEST, false) { h -> h.requestMethod = "HEAD"; h.responseCode; h.getHeaderField("Location") }
        override fun <T> open(url: String, f: (InputStream) -> T) = ask(url, true) { h -> check(h.responseCode == 200) { t("it answered {0}", h.responseCode) }; h.inputStream.use(f) }
    }

    /** Looks for a newer version twice a day at most, and only downloads when there is one. */
    fun check(c: Context, now: Boolean = false, done: ((String) -> Unit)? = null) {
        val p = App.prefs; if (!now && !p.updateLook) return
        val t = System.currentTimeMillis(); if (!now && t - p.updateAt < 12 * HOUR) return
        p.updateAt = t
        work.execute {
            val s = try { fetch(c) } catch (e: Exception) { Log.w("Zawiya", "look", e); "Couldn’t look just now. It tries again later." }
            App.app.mainExecutor.execute { p.updateSaid = s; done?.invoke(s); offer(c) }
        }
    }

    private fun fetch(c: Context): String {
        val tag = Update.tag(net.latest()) ?: return "No newer version yet."
        if (!Update.later(tag, ready(c)?.name ?: mine(c).name)) return ready(c)?.let { t("Zawiya {0} is ready.", it.name) } ?: "You have the newest."
        val (a, f) = net.open(Update.file(tag)) { i -> take(c) { i } }
        if (a == Update.Answer.NEWER) App.prefs.updateNews = runCatching { net.open(Update.news(tag)) { it.readBytes().decodeToString().trim().take(1500) } }.getOrDefault("")
        return if (a == Update.Answer.SAME || a == Update.Answer.OLDER) "You have the newest." else Update.say(a, f)
    }

    // ---- installing ----

    fun allowed(c: Context) = c.packageManager.canRequestPackageInstalls()

    /** Once a version is here: puts it in by itself when he's let it and it's a good moment, or tells him once. */
    fun offer(c: Context) {
        val r = ready(c) ?: return; val p = App.prefs
        if (p.updateSelf && allowed(c)) { if (!looking && Engine.lock() == null && !Stand.active && p.updateTried != r.code) { p.updateTried = r.code; install(c) } }
        else if (p.once("update ${r.code}")) Notes.update(c, t("Zawiya {0} is ready", r.name), "Tap to update. Everything you have stays.")
    }

    private var glanced = 0L
    /** Called often while the phone is in use, and does almost nothing most of the time. */
    fun glance(c: Context) { val t = System.currentTimeMillis(); if (t - glanced < 2 * MIN) return; glanced = t; if (file(c).exists()) offer(c) }

    /** Hands the file to Android. With his one time permission there's nothing to confirm. Without it, Android asks. */
    fun install(c: Context, said: (String) -> Unit = {}) {
        if (Engine.lock() != null) { said("It updates once the phone opens."); return }
        if (going || ready(c) == null) return
        going = true
        work.execute {
            try {
                val pi = c.packageManager.packageInstaller; val f = file(c)
                pi.mySessions.forEach { runCatching { pi.abandonSession(it.sessionId) } }
                val id = pi.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(c.packageName); setSize(f.length()); setInstallReason(PackageManager.INSTALL_REASON_USER); setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                })
                pi.openSession(id).use { s ->
                    s.openWrite("zawiya", 0, f.length()).use { o -> f.inputStream().use { it.copyTo(o) }; s.fsync(o) }
                    s.commit(PendingIntent.getBroadcast(c, 91, Intent(c, BeatReceiver::class.java).setAction(BeatReceiver.UPDATE), PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT).intentSender)
                }
            } catch (e: Exception) { Log.w("Zawiya", "install", e); going = false; App.app.mainExecutor.execute { said(t("Android wouldn’t take it: {0}", e.message ?: "try again")) } }
        }
    }

    /** What Android said back. */
    fun answer(c: Context, i: Intent) {
        when (val s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                going = false
                val go = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) ?: return
                GuardService.letThrough()
                try { c.startActivity(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { Notes.update(c, "Zawiya is ready to update", "Tap to confirm it.", go) }
            }
            PackageInstaller.STATUS_SUCCESS -> going = false
            else -> {
                going = false; if (s == PackageInstaller.STATUS_FAILURE_ABORTED) return
                val why = if (s == PackageInstaller.STATUS_FAILURE_STORAGE) "There isn’t enough room on the phone." else "Android wouldn’t take it. Open Updates to try again."
                App.prefs.updateSaid = why; Notes.update(c, "Zawiya didn’t update", why)
            }
        }
    }

    /** Runs in the new version, right after it replaced the old one. */
    fun done(c: Context) {
        going = false; file(c).delete(); known = null; App.prefs.updateTried = 0; App.prefs.updateSaid = ""; App.prefs.updateNews = ""
        Notes.update(c, t("Zawiya is now {0}", mine(c).name), "Everything you had is still here.")
    }
}
