package com.samisalah.zawiya.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.samisalah.zawiya.core.Added
import com.samisalah.zawiya.core.Event
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.core.Session
import com.samisalah.zawiya.core.Clear
import com.samisalah.zawiya.core.Task
import com.samisalah.zawiya.core.Timed
import com.samisalah.zawiya.core.Why
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Everything the app remembers. Stays on the phone. */
class Store(ctx: Context) : SQLiteOpenHelper(ctx, "zawiya.db", null, 5) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE prayer(k TEXT PRIMARY KEY, plan TEXT NOT NULL, iqamah INTEGER, arrived INTEGER, done INTEGER, how TEXT)")
        db.execSQL("CREATE TABLE qada(day TEXT NOT NULL, prayer TEXT NOT NULL, n INTEGER NOT NULL, PRIMARY KEY(day, prayer))")
        db.execSQL("CREATE TABLE exits(day TEXT NOT NULL, at INTEGER NOT NULL, reason TEXT NOT NULL)")
        db.execSQL("CREATE TABLE session(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL, at INTEGER NOT NULL, pkg TEXT NOT NULL, kind TEXT NOT NULL, who TEXT, secs INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE used(day TEXT NOT NULL, pkg TEXT NOT NULL, secs INTEGER NOT NULL, PRIMARY KEY(day, pkg))")
        db.execSQL("CREATE TABLE outbox(id INTEGER PRIMARY KEY AUTOINCREMENT, at INTEGER NOT NULL, body TEXT NOT NULL)")
        second(db); third(db); fourth(db); fifth(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) { if (old < 2) second(db); if (old < 3) third(db); if (old < 4) fourth(db); if (old < 5) fifth(db) }

    /** An older Zawiya put back on by hand opens what a newer one left. What was added since is only columns, which it leaves alone. */
    override fun onDowngrade(db: SQLiteDatabase, old: Int, new: Int) = Unit

    /** A column that may be there already, when an older Zawiya was put back on for a while. */
    private fun column(db: SQLiteDatabase, name: String, kind: String) {
        val has = db.rawQuery("PRAGMA table_info(task)", null).use { c -> generateSequence { if (c.moveToNext()) c.getString(1) else null }.any { it == name } }
        if (!has) db.execSQL("ALTER TABLE task ADD COLUMN $name $kind")
    }

    /** Added in 0.7: the part of the day a task was put on, and the day for it. */
    private fun fifth(db: SQLiteDatabase) { column(db, "part", "TEXT"); column(db, "partday", "TEXT") }

    /** Added in 0.7: the picture they picked for a task, and when a task was finished, so it stays in its part of the day. */
    private fun fourth(db: SQLiteDatabase) {
        column(db, "pic", "TEXT")
        column(db, "ended", "INTEGER")
    }

    /** Added in 0.3: which part of the day the phone took, how long work really takes, and what was cleared out. */
    private fun third(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE part(day TEXT NOT NULL, part INTEGER NOT NULL, secs INTEGER NOT NULL, lost INTEGER NOT NULL, PRIMARY KEY(day, part))")
        db.execSQL("CREATE TABLE timed(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL, planned INTEGER NOT NULL, took INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE went(day TEXT NOT NULL, k TEXT NOT NULL, title TEXT NOT NULL, how TEXT NOT NULL, at INTEGER NOT NULL, PRIMARY KEY(day, k))")
        db.execSQL("CREATE TABLE hidden(k TEXT PRIMARY KEY, title TEXT NOT NULL, day TEXT NOT NULL)")
        db.execSQL("ALTER TABLE task ADD COLUMN made INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE task ADD COLUMN began INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE task ADD COLUMN why TEXT")
    }

    /** Added in 0.2: the day, daily minimums and reflection. */
    private fun second(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE task(id TEXT PRIMARY KEY, title TEXT NOT NULL, mins INTEGER, due TEXT, prio INTEGER NOT NULL, doing INTEGER NOT NULL, done TEXT, unload INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE event(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, s INTEGER NOT NULL, e INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE kept(day TEXT NOT NULL, item TEXT NOT NULL, how TEXT NOT NULL, PRIMARY KEY(day, item))")
        db.execSQL("CREATE TABLE added(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL, item TEXT NOT NULL, title TEXT NOT NULL, s INTEGER NOT NULL, e INTEGER NOT NULL, done INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE closed(day TEXT NOT NULL, item TEXT NOT NULL, PRIMARY KEY(day, item))")
        db.execSQL("CREATE TABLE reflection(day TEXT PRIMARY KEY, words TEXT NOT NULL)")
    }

    private fun <T> list(sql: String, vararg a: String, f: (Cursor) -> T): List<T> =
        readableDatabase.rawQuery(sql, a).use { c -> ArrayList<T>().apply { while (c.moveToNext()) add(f(c)) } }

    private fun Cursor.longOrNull(i: Int) = if (isNull(i)) null else getLong(i)

    // prayers
    fun prayers(fromDay: String): Map<String, Rec> =
        list("SELECT k, plan, iqamah, arrived, done, how FROM prayer WHERE k >= ?", fromDay) { c ->
            c.getString(0) to Rec(Plan.valueOf(c.getString(1)), c.longOrNull(2), c.longOrNull(3), c.longOrNull(4), c.getString(5))
        }.toMap()

    fun putPrayer(key: String, r: Rec) {
        writableDatabase.insertWithOnConflict("prayer", null, ContentValues().apply {
            put("k", key); put("plan", r.plan.name); put("iqamah", r.iqamah)
            put("arrived", r.arrivedAt); put("done", r.doneAt); put("how", r.how)
        }, SQLiteDatabase.CONFLICT_REPLACE)
        com.samisalah.zawiya.guard.Glances.soon()
    }

    // make ups
    fun qada(day: String): Map<String, Int> =
        list("SELECT prayer, n FROM qada WHERE day = ?", day) { it.getString(0) to it.getInt(1) }.toMap()

    fun addQada(day: String, p: Prayer, by: Int) {
        val n = ((qada(day)[p.id] ?: 0) + by).coerceAtLeast(0)
        writableDatabase.insertWithOnConflict("qada", null, ContentValues().apply {
            put("day", day); put("prayer", p.id); put("n", n)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // exits
    fun exits(day: String): Int = list("SELECT COUNT(*) FROM exits WHERE day = ?", day) { it.getInt(0) }.first()
    fun addExit(day: String, at: Long, reason: String) {
        writableDatabase.insert("exits", null, ContentValues().apply { put("day", day); put("at", at); put("reason", reason) })
    }

    // what he was doing
    fun addSession(day: String, s: Session): Long = writableDatabase.insert("session", null, ContentValues().apply {
        put("day", day); put("at", s.at); put("pkg", s.pkg); put("kind", s.kind.id); put("who", s.who); put("secs", s.secs)
    })

    fun setSessionSecs(id: Long, secs: Int) {
        writableDatabase.update("session", ContentValues().apply { put("secs", secs) }, "id = ?", arrayOf(id.toString()))
    }

    fun sessions(day: String): List<Session> =
        list("SELECT kind, who, pkg, at, secs FROM session WHERE day = ? ORDER BY at", day) {
            Session(Kind.of(it.getString(0)), it.getString(1), it.getString(2), it.getLong(3), it.getInt(4))
        }

    fun scrollsToday(day: String): Int =
        list("SELECT COUNT(*) FROM session WHERE day = ? AND kind = ?", day, Kind.SCROLL.id) { it.getInt(0) }.first()

    fun people(): List<String> =
        list("SELECT who, COUNT(*) c FROM session WHERE who IS NOT NULL AND kind = 'text' GROUP BY lower(trim(who)) ORDER BY c DESC LIMIT 8") { it.getString(0) }

    // screen time
    fun addUsed(day: String, pkg: String, secs: Int) {
        writableDatabase.execSQL(
            "INSERT INTO used(day, pkg, secs) VALUES(?, ?, ?) ON CONFLICT(day, pkg) DO UPDATE SET secs = secs + excluded.secs",
            arrayOf<Any>(day, pkg, secs))
    }

    fun used(day: String): Map<String, Int> =
        list("SELECT pkg, secs FROM used WHERE day = ?", day) { it.getString(0) to it.getInt(1) }.toMap()

    fun addPart(day: String, part: Int, secs: Int, lost: Int) {
        writableDatabase.execSQL("INSERT INTO part(day, part, secs, lost) VALUES(?, ?, ?, ?) ON CONFLICT(day, part) DO UPDATE SET secs = secs + excluded.secs, lost = lost + excluded.lost",
            arrayOf<Any>(day, part, secs, lost))
    }
    /** Seconds on the phone, and seconds lost to scrolling, for each of the eight parts of a day. */
    fun parts(day: String): Pair<List<Int>, List<Int>> {
        val s = IntArray(8); val l = IntArray(8)
        list("SELECT part, secs, lost FROM part WHERE day = ?", day) { Triple(it.getInt(0), it.getInt(1), it.getInt(2)) }.forEach { (i, a, b) -> if (i in 0..7) { s[i] = a; l[i] = b } }
        return s.toList() to l.toList()
    }

    // ---- the day ----

    fun tasks(): List<Task> = list("SELECT id, title, mins, due, prio, doing, unload, made, began, pic, part, partday FROM task WHERE done IS NULL") {
        Task(it.getString(0), it.getString(1), if (it.isNull(2)) null else it.getInt(2), it.getString(3)?.let(LocalDate::parse), it.getInt(4), it.getInt(5) == 1, it.getInt(6) == 1, it.getLong(7), it.getLong(8), it.getString(9), it.getString(10), it.getString(11)?.let(LocalDate::parse))
    }

    fun putTask(t: Task) {
        writableDatabase.insertWithOnConflict("task", null, ContentValues().apply {
            put("id", t.id); put("title", t.title); put("mins", t.minutes); put("due", t.due?.toString()); put("prio", t.priority)
            put("doing", if (t.doing) 1 else 0); put("unload", if (t.fromUnload) 1 else 0); put("made", t.made); put("began", t.began); put("pic", t.pic); put("part", t.part); put("partday", t.partDay?.toString())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Off the list, and why. Only things he did that day count as work. */
    fun finishTask(id: String, day: String, why: Why = Why.DONE) { writableDatabase.update("task", ContentValues().apply { put("done", day); put("why", why.id); put("doing", 0); put("ended", com.samisalah.zawiya.App.now()) }, "id = ?", arrayOf(id)) }
    fun unfinishTask(id: String) { writableDatabase.update("task", ContentValues().apply { putNull("done"); putNull("why"); putNull("ended") }, "id = ?", arrayOf(id)) }
    /** Cleared on a day without being done that day: id, title, why. */
    fun cleared(day: String): List<Triple<String, String, Why>> = list("SELECT id, title, why FROM task WHERE done = ? AND why IS NOT NULL AND why != 'done'", day) { Triple(it.getString(0), it.getString(1), Why.of(it.getString(2))) }
    /** Title and day of what he really finished since [from]. */
    fun finishedSince(from: String): List<Pair<String, String>> = list("SELECT title, done FROM task WHERE done >= ? AND (why IS NULL OR why IN ('done', 'before')) ORDER BY done DESC", from) { it.getString(0) to it.getString(1) }

    fun addTimed(day: String, planned: Int, took: Int) { writableDatabase.insert("timed", null, ContentValues().apply { put("day", day); put("planned", planned); put("took", took) }) }
    fun timed(): List<Timed> = list("SELECT planned, took FROM timed ORDER BY id") { Timed(it.getInt(0), it.getInt(1)) }
    fun forgetTimed() { writableDatabase.delete("timed", null, null) }

    /** Calendar things he cleared. The key is one time of it, or every time. */
    fun hide(key: String, title: String, day: String) { writableDatabase.insertWithOnConflict("hidden", null, ContentValues().apply { put("k", key); put("title", title); put("day", day) }, SQLiteDatabase.CONFLICT_REPLACE) }
    /** How a lock-in went: there or skipped. */
    fun went(day: String): Map<String, String> = list("SELECT k, how FROM went WHERE day = ?", day) { it.getString(0) to it.getString(1) }.toMap()
    fun setWent(day: String, k: String, title: String, how: String?, at: Long) {
        if (how == null) writableDatabase.delete("went", "day = ? AND k = ?", arrayOf(day, k))
        else writableDatabase.insertWithOnConflict("went", null, ContentValues().apply { put("day", day); put("k", k); put("title", title); put("how", how); put("at", at) }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    /** Title, how, and day, since a date. */
    fun wentSince(from: String): List<Triple<String, String, String>> = list("SELECT title, how, day FROM went WHERE day >= ? ORDER BY at DESC", from) { Triple(it.getString(0), it.getString(1), it.getString(2)) }
    fun unhide(key: String) { writableDatabase.delete("hidden", "k = ?", arrayOf(key)) }
    fun hidden(): List<Triple<String, String, String>> = list("SELECT k, title, day FROM hidden ORDER BY day DESC") { Triple(it.getString(0), it.getString(1), it.getString(2)) }
    fun dropTask(id: String) { writableDatabase.delete("task", "id = ?", arrayOf(id)) }
    /** id and title of what was finished on a day. */
    fun finished(day: String): List<Pair<String, String>> = list("SELECT id, title FROM task WHERE done = ? AND (why IS NULL OR why = 'done')", day) { it.getString(0) to it.getString(1) }

    /** What was finished on a day and is known to have been finished when: the task and the time. */
    fun finishedAt(day: String): List<Pair<Task, Long>> = list("SELECT id, title, pic, ended FROM task WHERE done = ? AND ended IS NOT NULL AND (why IS NULL OR why = 'done') ORDER BY ended", day) {
        Task(it.getString(0), it.getString(1), null, null, pic = it.getString(2)) to it.getLong(3)
    }

    /** Swaps in Unload's current list. Things he added here, and things he already finished here, stay as they are. */
    fun replaceFromUnload(tasks: List<Task>, events: List<Event>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val done = list("SELECT id FROM task WHERE unload = 1 AND done IS NOT NULL") { it.getString(0) }.toSet()
            val old = tasks().associateBy { it.id }
            db.delete("task", "unload = 1 AND done IS NULL", null)
            // things he said aren't real don't come back under a new id, and what he started keeps its start
            val unreal = list("SELECT title FROM task WHERE why = 'unreal'") { Clear.plain(it.getString(0)) }.toSet()
            tasks.filter { it.id !in done && Clear.plain(it.title) !in unreal }.forEach { t -> putTask(old[t.id]?.let { o -> t.copy(made = o.made, began = o.began, doing = t.doing || o.began > 0, pic = o.pic, part = o.part, partDay = o.partDay) } ?: t) }
            db.delete("event", null, null)
            events.forEach { ev -> db.insert("event", null, ContentValues().apply { put("title", ev.title); put("s", ev.s); put("e", ev.e) }) }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun events(from: Long, to: Long): List<Event> =
        list("SELECT title, s, e FROM event WHERE e > ? AND s < ?", from.toString(), to.toString()) { Event(it.getString(0), it.getLong(1), it.getLong(2)) }

    // ---- daily minimums and the library ----

    fun kept(day: String): Map<String, String> = list("SELECT item, how FROM kept WHERE day = ?", day) { it.getString(0) to it.getString(1) }.toMap()
    fun keep(day: String, item: String, how: String?) {
        if (how == null) writableDatabase.delete("kept", "day = ? AND item = ?", arrayOf(day, item))
        else writableDatabase.insertWithOnConflict("kept", null, ContentValues().apply { put("day", day); put("item", item); put("how", how) }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Days since [from] on which each minimum was kept. */
    fun keptSince(from: String): Map<String, Set<String>> =
        list("SELECT item, day FROM kept WHERE day >= ? AND how != 'let go'", from) { it.getString(0) to it.getString(1) }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }

    fun added(day: String): List<Added> = list("SELECT id, item, title, s, e FROM added WHERE day = ? AND done = 0", day) { Added(it.getLong(0), it.getString(1), it.getString(2), it.getLong(3), it.getLong(4)) }
    fun addedDone(day: String): List<Added> = list("SELECT id, item, title, s, e FROM added WHERE day = ? AND done = 1", day) { Added(it.getLong(0), it.getString(1), it.getString(2), it.getLong(3), it.getLong(4)) }
    fun addToDay(day: String, item: String, title: String, s: Long, e: Long) {
        writableDatabase.insert("added", null, ContentValues().apply { put("day", day); put("item", item); put("title", title); put("s", s); put("e", e) })
    }
    fun finishAdded(id: Long) { writableDatabase.update("added", ContentValues().apply { put("done", 1) }, "id = ?", arrayOf(id.toString())) }
    fun unfinishAdded(id: Long) { writableDatabase.update("added", ContentValues().apply { put("done", 0) }, "id = ?", arrayOf(id.toString())) }

    fun closed(day: String): Set<String> = list("SELECT item FROM closed WHERE day = ?", day) { it.getString(0) }.toSet()
    fun close(day: String, item: String) {
        writableDatabase.insertWithOnConflict("closed", null, ContentValues().apply { put("day", day); put("item", item) }, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun reflection(day: String): String = list("SELECT words FROM reflection WHERE day = ?", day) { it.getString(0) }.firstOrNull() ?: ""
    /** Day and words, newest first. */
    fun reflections(): List<Pair<String, String>> = list("SELECT day, words FROM reflection WHERE words != '' ORDER BY day DESC LIMIT 30") { it.getString(0) to it.getString(1) }
    fun finishedDays(from: String): Set<String> = list("SELECT DISTINCT done FROM task WHERE done >= ? AND (why IS NULL OR why = 'done')", from) { it.getString(0) }.toSet()
    /** The tables that have something in them, for working out what someone has used. */
    fun filled(): Set<String> = listOf("task", "qada", "reflection", "session", "used", "timed", "went").filterTo(HashSet()) { t -> list("SELECT COUNT(*) FROM $t") { it.getInt(0) }.first() > 0 }
    fun anyQada(): Boolean = list("SELECT COUNT(*) FROM qada WHERE n > 0") { it.getInt(0) }.first() > 0
    fun reflect(day: String, words: String) {
        writableDatabase.insertWithOnConflict("reflection", null, ContentValues().apply { put("day", day); put("words", words) }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Make ups prayed, and prayers missed, for each prayer since [from]. */
    fun madeSince(from: String): Map<String, Int> = list("SELECT prayer, SUM(n) FROM qada WHERE day >= ? GROUP BY prayer", from) { it.getString(0) to it.getInt(1) }.toMap()
    fun missedSince(from: String): Map<String, Int> =
        list("SELECT substr(k, 12), COUNT(*) FROM prayer WHERE k >= ? AND how = 'missed' GROUP BY substr(k, 12)", from) { it.getString(0) to it.getInt(1) }.toMap()

    // messages waiting for Home Assistant
    fun queue(at: Long, body: String) {
        writableDatabase.insert("outbox", null, ContentValues().apply { put("at", at); put("body", body) })
        writableDatabase.execSQL("DELETE FROM outbox WHERE id NOT IN (SELECT id FROM outbox ORDER BY id DESC LIMIT 40)")
    }

    fun outbox(): List<Pair<Long, String>> = list("SELECT id, body FROM outbox ORDER BY id") { it.getLong(0) to it.getString(1) }
    // ---- a copy of everything ----

    fun dump(): JSONObject {
        val o = JSONObject()
        for (t in TABLES) o.put(t, JSONArray().apply { list("SELECT * FROM $t") { c ->
            put(JSONObject().apply { for (i in 0 until c.columnCount) when (c.getType(i)) { Cursor.FIELD_TYPE_INTEGER -> put(c.getColumnName(i), c.getLong(i)); Cursor.FIELD_TYPE_STRING -> put(c.getColumnName(i), c.getString(i)) } })
        } })
        return o
    }

    /** Swaps everything here for what's in the copy, or changes nothing if the copy is broken. */
    fun restore(o: JSONObject) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (t in TABLES) {
                val a = o.optJSONArray(t) ?: continue
                val cols = db.rawQuery("SELECT * FROM $t LIMIT 0", null).use { it.columnNames.toSet() }
                db.delete(t, null, null)
                for (i in 0 until a.length()) a.getJSONObject(i).let { r -> db.insertOrThrow(t, null, ContentValues().apply {
                    r.keys().forEach { k -> if (k in cols) when (val v = r.get(k)) { is Number -> put(k, v.toLong()); is String -> put(k, v) } }
                }) }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun sent(id: Long) { writableDatabase.delete("outbox", "id = ?", arrayOf(id.toString())) }

    private companion object {
        val TABLES = listOf("prayer", "qada", "exits", "session", "used", "task", "event", "kept", "added", "closed", "reflection", "part", "timed", "hidden", "went")
    }
}
