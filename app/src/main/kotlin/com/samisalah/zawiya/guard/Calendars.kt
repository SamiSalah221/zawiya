package com.samisalah.zawiya.guard

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Calendars as Cal
import android.provider.CalendarContract.Instances
import android.util.Log
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Event
import com.samisalah.zawiya.core.HOUR
import com.samisalah.zawiya.core.Ical
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.data.Link
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.Executors

/** The calendars he brings in: ones already on the phone, and any link he pastes. Zawiya only reads them. */
object Calendars {
    data class Phone(val id: String, val name: String, val account: String, val on: Boolean)

    fun allowed(c: Context) = c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** On until he says otherwise: his own main calendar, and class feeds. Off: other people's, holidays, birthdays, and prayer times, which Zawiya already has. */
    private fun guess(name: String, owner: String, account: String, main: Boolean): Boolean {
        val n = name.lowercase()
        if (listOf("holiday", "birthday", "prayer", "salah", "salat").any { it in n } || "#holiday" in owner || "#contacts" in owner) return false
        return main || owner.equals(account, true) || "canvas" in n
    }

    fun phone(c: Context): List<Phone> {
        if (!allowed(c)) return emptyList()
        val on = App.prefs.calOn; val off = App.prefs.calOff
        return try {
            c.contentResolver.query(Cal.CONTENT_URI, arrayOf(Cal._ID, Cal.CALENDAR_DISPLAY_NAME, Cal.ACCOUNT_NAME, Cal.OWNER_ACCOUNT, Cal.IS_PRIMARY), null, null, null)?.use { q ->
                ArrayList<Phone>().apply { while (q.moveToNext()) {
                    val id = q.getLong(0).toString(); val name = q.getString(1) ?: "Calendar"; val acc = q.getString(2) ?: ""
                    add(Phone(id, name, acc, if (id in on) true else if (id in off) false else guess(name, q.getString(3) ?: "", acc, q.getInt(4) == 1)))
                } }
            }?.sortedWith(compareByDescending<Phone> { it.on }.thenBy { it.account }.thenBy { it.name }) ?: emptyList()
        } catch (e: Exception) { Log.w("Zawiya", "calendars", e); emptyList() }
    }

    fun turn(id: String, on: Boolean) {
        App.prefs.calOn = if (on) App.prefs.calOn + id else App.prefs.calOn - id
        App.prefs.calOff = if (on) App.prefs.calOff - id else App.prefs.calOff + id
        forget()
    }

    /** True once anything at all is feeding the day. */
    fun any(c: Context): Boolean = App.prefs.links.any { it.on } || phone(c).any { it.on }

    private val cache = object : LinkedHashMap<String, Pair<Long, List<Event>>>() { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Pair<Long, List<Event>>>) = size > 16 }
    fun forget() = cache.clear()

    /** Everything between two times, without what he cleared. */
    fun events(c: Context, from: Long, to: Long): List<Event> {
        val k = "$from $to"; val now = System.currentTimeMillis()
        val all = cache[k]?.takeIf { now - it.first < 60_000 }?.second ?: (fromPhone(c, from, to) + fromLinks(from, to)).ifEmpty { if (any(c)) emptyList() else App.store.events(from, to) }
            .distinctBy { it.title.trim().lowercase() to it.s }.sortedBy { it.s }.also { cache[k] = now to it }
        val hidden = App.store.hidden().map { it.first }.toSet()
        return if (hidden.isEmpty()) all else all.filter { one(it) !in hidden && every(it) !in hidden }
    }

    /** The same, read now and kept nowhere, for a whole term away from the main thread. */
    fun fresh(c: Context, from: Long, to: Long): List<Event> {
        val hidden = App.store.hidden().map { it.first }.toSet()
        return (fromPhone(c, from, to) + fromLinks(from, to)).ifEmpty { if (any(c)) emptyList() else App.store.events(from, to) }.distinctBy { it.title.trim().lowercase() to it.s }.filter { one(it) !in hidden && every(it) !in hidden }
    }

    fun one(e: Event) = "one|${com.samisalah.zawiya.core.Clear.plain(e.title)}|${e.s}"
    fun every(e: Event) = "all|${com.samisalah.zawiya.core.Clear.plain(e.title)}"

    private fun fromPhone(c: Context, from: Long, to: Long): List<Event> {
        val on = phone(c).filter { it.on }.map { it.id }.toSet()
        if (on.isEmpty()) return emptyList()
        val u = Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, from); ContentUris.appendId(it, to) }.build()
        return try {
            c.contentResolver.query(u, arrayOf(Instances.CALENDAR_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.EVENT_LOCATION, Instances.ALL_DAY, Instances.STATUS, Instances.SELF_ATTENDEE_STATUS), null, null, null)?.use { q ->
                ArrayList<Event>().apply { while (q.moveToNext()) {
                    if (q.getLong(0).toString() !in on || q.getInt(6) == Instances.STATUS_CANCELED || q.getInt(7) == android.provider.CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                    val whole = q.getInt(5) == 1; val title = q.getString(1)?.trim().takeUnless { it.isNullOrEmpty() } ?: "Busy"
                    // whole days are kept in UTC, so they're moved to the same date here
                    fun local(t: Long) = if (whole) Instant.ofEpochMilli(t).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(Engine.zone).toInstant().toEpochMilli() else t
                    val s = local(q.getLong(2)); val e = local(q.getLong(3))
                    if (e < from || s >= to || (whole && e <= from)) continue
                    // Canvas gives its assignments a course in brackets, and no length
                    val due = s == e || (whole && Regex("\\[[^]]*\\d[^]]*]\\s*$").containsMatchIn(title))
                    add(Event(title, s, if (due) s else e, q.getString(4) ?: "", due, whole && !due))
                } }
            } ?: emptyList()
        } catch (e: Exception) { Log.w("Zawiya", "events", e); emptyList() }
    }

    // ---- links ----

    private val io = Executors.newSingleThreadExecutor()
    private fun file(id: String) = File(App.app.filesDir, "link-$id.ics")

    private fun fromLinks(from: Long, to: Long): List<Event> = App.prefs.links.filter { it.on }.flatMap { l ->
        try { file(l.id).takeIf { it.exists() }?.let { Ical.parse(it.readText(), from, to, Engine.zone) } ?: emptyList() } catch (e: Exception) { emptyList() }
    }

    fun add(url: String, done: (String) -> Unit) {
        val u = url.trim().replaceFirst(Regex("^webcals?://", RegexOption.IGNORE_CASE), "https://")
        if (!u.startsWith("https://", true)) { done("Paste the whole link. It starts with https:// or webcal://"); return }
        if (App.prefs.links.any { it.url == u }) { done("That one is already here."); return }
        fetch(Link(System.currentTimeMillis().toString(36), u, ""), true, done)
    }

    fun remove(l: Link) { App.prefs.links = App.prefs.links.filter { it.id != l.id }; file(l.id).delete(); forget() }
    fun turn(l: Link, on: Boolean) { App.prefs.links = App.prefs.links.map { if (it.id == l.id) it.copy(on = on) else it }; forget() }

    /** Fetches links that are due. These requests are the only thing Zawiya sends out for calendars, and they carry nothing about him. */
    fun refresh(force: Boolean = false, done: ((String) -> Unit)? = null) {
        val now = System.currentTimeMillis()
        val due = App.prefs.links.filter { it.on && (force || now - it.at > 6 * HOUR) }
        due.forEach { fetch(it, false, done ?: {}) }
    }

    private fun fetch(l: Link, new: Boolean, done: (String) -> Unit) = io.execute {
        val (text, error) = try { get(l.url) to "" } catch (e: Exception) { null to (e.message ?: "Couldn’t reach it") }
        App.app.mainExecutor.execute {
            if (text == null) {
                if (!new) App.prefs.links = App.prefs.links.map { if (it.id == l.id) it.copy(error = error, at = System.currentTimeMillis()) else it }
                done(error)
            } else {
                file(l.id).writeText(text)
                val name = l.name.ifEmpty { Ical.name(text) ?: URL(l.url).host }
                val ok = l.copy(name = name, at = System.currentTimeMillis(), error = "")
                App.prefs.links = if (new) App.prefs.links + ok else App.prefs.links.map { if (it.id == l.id) ok.copy(on = it.on) else it }
                forget(); done(t("{0} is in.", name))
            }
        }
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            check(c.responseCode == 200) { t("It answered {0}. Check the link", c.responseCode) }
            val b = c.inputStream.use { it.readNBytes(LIMIT + 1) }
            check(b.size <= LIMIT) { "That calendar is too big" }
            return b.toString(Charsets.UTF_8).also { check(Ical.isCalendar(it)) { "That link isn’t a calendar. Look for one ending in .ics" } }
        } finally { c.disconnect() }
    }
    private const val LIMIT = 8_000_000
}
