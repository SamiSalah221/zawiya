package com.samisalah.zawiya.data

import android.content.Context
import android.content.SharedPreferences
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Dua
import com.samisalah.zawiya.core.City
import com.samisalah.zawiya.core.Item
import com.samisalah.zawiya.core.Kept
import com.samisalah.zawiya.core.Levels
import com.samisalah.zawiya.core.Library
import com.samisalah.zawiya.core.LockIn
import com.samisalah.zawiya.core.Method
import com.samisalah.zawiya.core.Rules
import com.samisalah.zawiya.core.Seg
import com.samisalah.zawiya.core.Sizes
import com.samisalah.zawiya.core.Semester
import com.samisalah.zawiya.core.Setup
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.Stage
import com.samisalah.zawiya.core.Timetable
import com.samisalah.zawiya.core.Words
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/** A calendar link, and how its last refresh went. */
data class Link(val id: String, val url: String, val name: String, val on: Boolean = true, val at: Long = 0, val error: String = "")
/** [live] is where it posts its iqamah times, like "masjidal AbCdEfGh". Empty when there's nothing to follow. */
data class Masjid(val name: String, val lat: Double, val lng: Double, val radiusM: Int, val live: String = "")

class Prefs(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("zawiya", Context.MODE_PRIVATE)

    private fun long(k: String) = p.getLong(k, 0L)
    private fun put(k: String, v: Long) = p.edit().putLong(k, v).apply()

    var startedAt: Long get() = long("startedAt"); set(v) = put("startedAt", v)
    var exitUntil: Long get() = long("exitUntil"); set(v) = put("exitUntil", v)
    var scrollUntil: Long get() = long("scrollUntil"); set(v) = put("scrollUntil", v)

    // strict mode: can't be switched off in the moment
    var strict: Boolean get() = p.getBoolean("strict", false); set(v) = p.edit().putBoolean("strict", v).apply()
    var releaseAt: Long get() = long("releaseAt"); set(v) = put("releaseAt", v)
    /** True hides feed apps completely, false greys them out. Needs device owner. */
    var hideFeeds: Boolean get() = p.getBoolean("hideFeeds", true); set(v) = p.edit().putBoolean("hideFeeds", v).apply()

    // wudu
    var wudu: Boolean get() = p.getBoolean("wudu", false); set(v) = p.edit().putBoolean("wudu", v).apply()
    var wuduAt: Long get() = long("wuduAt"); set(v) = put("wuduAt", v)
    var wuduEveryMin: Int get() = p.getInt("wuduEvery", 60); set(v) = p.edit().putInt("wuduEvery", v).apply()

    var wuduOn: Boolean get() = p.getBoolean("wuduOn", true); set(v) = p.edit().putBoolean("wuduOn", v).apply()

    // add-ons
    /** Null until he decides. Then it follows whether he already tracks them. */
    var makeUps: Boolean? get() = if (p.contains("makeUps")) p.getBoolean("makeUps", false) else null; set(v) = p.edit().putBoolean("makeUps", v == true).apply()
    var fridayOn: Boolean get() = p.getBoolean("fridayOn", true); set(v) = p.edit().putBoolean("fridayOn", v).apply()

    // which app is which
    fun tool(id: String): String = p.getString("tool-$id", "") ?: ""
    fun setTool(id: String, pkg: String) = p.edit().putString("tool-$id", pkg).apply()
    /** Other apps he lets open while the phone is closed. */
    var extras: Set<String> get() = p.getStringSet("extras", null)?.toSet() ?: emptySet(); set(v) = p.edit().putStringSet("extras", v).apply()
    /** "own", "zawiya" or "none". */
    var adhkar: String get() = p.getString("adhkar", "zawiya") ?: "zawiya"; set(v) = p.edit().putString("adhkar", v).apply()

    private fun flag(k: String, d: Boolean) = p.getBoolean(k, d)
    private fun set(k: String, v: Boolean) = p.edit().putBoolean(k, v).apply()
    private fun set(k: String): Set<String> = p.getStringSet(k, null)?.toSet() ?: emptySet()

    // calendars: ids he turned on or off himself. The rest follow a sensible guess
    var calOn: Set<String> get() = set("calOn"); set(v) = p.edit().putStringSet("calOn", v).apply()
    var calOff: Set<String> get() = set("calOff"); set(v) = p.edit().putStringSet("calOff", v).apply()
    /** Calendar links he pasted in. */
    var links: List<Link>
        get() { val a = JSONArray(p.getString("links", "[]")); return (0 until a.length()).map { i -> a.getJSONObject(i).let { Link(it.getString("id"), it.getString("url"), it.getString("name"), it.getBoolean("on"), it.optLong("at"), it.optString("error")) } } }
        set(v) { val a = JSONArray(); v.forEach { a.put(JSONObject().put("id", it.id).put("url", it.url).put("name", it.name).put("on", it.on).put("at", it.at).put("error", it.error)) }; p.edit().putString("links", a.toString()).apply() }

    /** Places he saved, and what he promised to be at. */
    var spots: List<Spot>
        get() = arr("spots") { Spot(it.getString("id"), it.getString("name"), it.getDouble("lat"), it.getDouble("lng"), it.getInt("r")) }
        set(v) = put("spots", v) { JSONObject().put("id", it.id).put("name", it.name).put("lat", it.lat).put("lng", it.lng).put("r", it.radiusM) }
    var lockIns: List<LockIn>
        get() = arr("lockIns") { o -> LockIn(o.getString("id"), o.getString("title"), o.getString("spot"), o.getJSONArray("days").let { a -> (0 until a.length()).map(a::getInt).toSet() }, o.optString("date").ifEmpty { null },
            if (o.has("at")) o.getInt("at") else null, o.getInt("part"), o.getInt("mins"), o.getInt("go"), o.getBoolean("closes"), o.getBoolean("on")) }
        set(v) = put("lockIns", v) { JSONObject().put("id", it.id).put("title", it.title).put("spot", it.spot).put("days", JSONArray(it.days.sorted())).put("date", it.date ?: "").put("at", it.at).put("part", it.part).put("mins", it.mins).put("go", it.goMin).put("closes", it.closes).put("on", it.on) }
    /** Calendar events that close the phone until he's at a place: one time or every time, to a place id. */
    var eventSpots: Map<String, String> get() = map("eventSpots"); set(v) = p.edit().putString("eventSpots", JSONObject(v).toString()).apply()
    /** Lock-ins he moved to another time that day. */
    var moved: Map<String, String> get() = map("moved"); set(v) = p.edit().putString("moved", JSONObject(v.entries.sortedBy { it.key }.takeLast(20).associate { it.key to it.value }).toString()).apply()

    private fun map(k: String): Map<String, String> = JSONObject(p.getString(k, "{}") ?: "{}").let { o -> o.keys().asSequence().associateWith { o.getString(it) } }
    private fun <T> arr(k: String, f: (JSONObject) -> T): List<T> { val a = JSONArray(p.getString(k, "[]")); return (0 until a.length()).map { f(a.getJSONObject(it)) } }
    private fun <T> put(k: String, v: List<T>, f: (T) -> JSONObject) { val a = JSONArray(); v.forEach { a.put(f(it)) }; p.edit().putString(k, a.toString()).apply() }

    // how prayer times and the day are worked out
    /** Until one is picked, it goes by the country the phone is in. */
    var method: Method get() = p.getString("method", null)?.let(Method::of) ?: Method.near(City.of(place)?.cc ?: App.country, Words.lang.id); set(v) = p.edit().putString("method", v.id).apply()
    var laterAsr: Boolean get() = flag("laterAsr", false); set(v) = set("laterAsr", v)
    /** Minutes from adhan to iqamah, for days no timetable covers. */
    var gaps: List<Int> get() = p.getString("gaps", null)?.split(',')?.map { it.toInt() } ?: Timetable.GAPS; set(v) = p.edit().putString("gaps", v.joinToString(",")).apply()
    var jumuahAt: List<LocalTime> get() = (p.getString("jumuahAt", "") ?: "").split(',').filter { it.isNotEmpty() }.map(LocalTime::parse); set(v) = p.edit().putString("jumuahAt", v.joinToString(",")).apply()
    var hijriShift: Int get() = p.getInt("hijriShift", 0); set(v) = p.edit().putInt("hijriShift", v).apply()
    var ramadanOn: Boolean get() = flag("ramadanOn", true); set(v) = set("ramadanOn", v)
    /** The sunnahs and guiding lines on the day. */
    var sunnahOn: Boolean get() = flag("sunnahOn", true); set(v) = set("sunnahOn", v)
    /** "auto" follows where he is, or he says "on" or "off". */
    var travel: String get() = p.getString("travel", "auto") ?: "auto"; set(v) = p.edit().putString("travel", v).apply()
    var leaveMin: Int get() = p.getInt("leaveMin", 15); set(v) = p.edit().putInt("leaveMin", v).apply()
    var masjidMin: Int get() = p.getInt("masjidMin", 15); set(v) = p.edit().putInt("masjidMin", v).apply()
    /** Minutes of warning before each adhan except Fajr. 0 is none. */
    var before: Int get() = p.getInt("before", 10); set(v) = p.edit().putInt("before", v).apply()
    /** The day he last got back from a journey. */
    var backHome: String get() = p.getString("backHome", "") ?: ""; set(v) = p.edit().putString("backHome", v).apply()
    var adhanOn: Boolean get() = flag("adhanOn", true); set(v) = set("adhanOn", v)
    /** A nudge when it's time to leave for class or start something. */
    var nudges: Boolean get() = flag("nudges", true); set(v) = set("nudges", v)

    // focus: the phone closes while he works on one thing
    var focusUntil: Long get() = long("focusUntil"); set(v) = put("focusUntil", v)
    var focusTask: String get() = p.getString("focusTask", "") ?: ""; set(v) = p.edit().putString("focusTask", v).apply()
    var focusTitle: String get() = p.getString("focusTitle", "") ?: ""; set(v) = p.edit().putString("focusTitle", v).apply()

    // what stays closed
    var reelsOff: Boolean get() = flag("reelsOff", false); set(v) = set("reelsOff", v)
    var sites: Set<String> get() = set("sites"); set(v) = p.edit().putStringSet("sites", v).apply()
    var gazeOn: Boolean get() = flag("gazeOn", false); set(v) = set("gazeOn", v)
    /** Hours between asking to turn it off and it turning off. He picks this himself. */
    var gazeWait: Int get() = p.getInt("gazeWait", 24); set(v) = p.edit().putInt("gazeWait", v).apply()
    var gazeEnds: Long get() = long("gazeEnds"); set(v) = put("gazeEnds", v)

    /** Everything except the lights address, which works like a password. */
    fun dump(): JSONObject = JSONObject().apply { p.all.forEach { (k, v) -> if (k !in PRIVATE) put(k, when (v) { is Set<*> -> JSONObject().put("s", JSONArray(v)); is Int -> JSONObject().put("i", v); is Long -> JSONObject().put("l", v); is Float -> JSONObject().put("f", v.toDouble()); else -> v }) } }
    fun restore(o: JSONObject) {
        val e = p.edit(); p.all.keys.filter { it !in PRIVATE }.forEach(e::remove)
        o.keys().forEach { k -> if (k !in PRIVATE) when (val v = o.get(k)) {
            is Boolean -> e.putBoolean(k, v); is String -> e.putString(k, v)
            is JSONObject -> when { v.has("s") -> e.putStringSet(k, v.getJSONArray("s").let { a -> (0 until a.length()).map(a::getString).toSet() }); v.has("i") -> e.putInt(k, v.getInt("i")); v.has("l") -> e.putLong(k, v.getLong("l")); v.has("f") -> e.putFloat(k, v.getDouble("f").toFloat()) }
        } }
        e.commit()
    }

    // home
    var homeUrl: String get() = p.getString("homeUrl", "") ?: ""; set(v) = p.edit().putString("homeUrl", v.trim()).apply()
    var unloadNotes: Boolean get() = p.getBoolean("unloadNotes", false); set(v) = p.edit().putBoolean("unloadNotes", v).apply()

    // days without prayer
    /** Whether the switch for it is shown at all. */
    var restOn: Boolean get() = p.getBoolean("restOn", false); set(v) = p.edit().putBoolean("restOn", v).apply()
    /** When it began, or 0 while praying. */
    var restFrom: Long get() = long("restFrom"); set(v) = put("restFrom", v)

    var lead: Int get() = p.getInt("lead", 40); set(v) = p.edit().putInt("lead", v).apply()
    /**
     * Runs once on each phone. Before 0.4 one masjid and one way of working out times were built in, so a phone updating from then keeps
     * both as its own. A new phone starts with neither.
     */
    fun settle(first: () -> Masjid?) {
        if (p.contains("since")) return
        if (startedAt != 0L) { if (!p.contains("masajid")) first()?.let { masajid = listOf(it) }; if (!p.contains("method")) method = Method.MASJID }
        p.edit().putInt("since", 5).apply()
    }

    val rules: Rules get() = Rules(leadMin = lead)

    // the day
    var sleepHours: Float get() = p.getFloat("sleepHours", 8f); set(v) = p.edit().putFloat("sleepHours", v).apply()
    var suggestMax: Int get() = p.getInt("suggestMax", 3); set(v) = p.edit().putInt("suggestMax", v).apply()
    /** "2026-12-28 1798526400000": the day he's working late, and until when. */
    var late: String get() = p.getString("late", "") ?: ""; set(v) = p.edit().putString("late", v).apply()
    var unloadAt: Long get() = long("unloadAt"); set(v) = put("unloadAt", v)

    /** First day minimums were counted, so a new one isn't marked down for days before it existed. */
    var minimumsFrom: String get() = p.getString("minimumsFrom", "") ?: ""; set(v) = p.edit().putString("minimumsFrom", v).apply()

    var minimums: List<Item>
        get() {
            val s = p.getString("minimums", null) ?: return listOf(Library.get("adhkar-am")!!, Library.get("tilawah")!!)
            val a = JSONArray(s)
            return (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Library.get(o.getString("id")) ?: Item(o.getString("id"), o.getString("title"), Seg.of(o.optString("seg")), o.optInt("m", 15))
            }
        }
        set(v) {
            val a = JSONArray()
            v.forEach { a.put(JSONObject().put("id", it.id).put("title", it.title).put("seg", it.seg?.id ?: "").put("m", it.minutes)) }
            p.edit().putString("minimums", a.toString()).apply()
        }

    // make up prayers: how many of each were left at the start of [owedFrom]
    var owedFrom: String get() = p.getString("owedFrom", "") ?: ""; set(v) = p.edit().putString("owedFrom", v).apply()
    fun owed(prayer: String): Int = p.getInt("owed-$prayer", 0)
    fun setOwed(prayer: String, n: Int) = p.edit().putInt("owed-$prayer", n).apply()

    // Quran path. Positions are surah and ayah. Pages are the Madani mushaf, 604 pages.
    fun quran(k: String): String = p.getString("quran-$k", "") ?: ""
    fun setQuran(k: String, v: String) = p.edit().putString("quran-$k", v.trim()).apply()

    // place
    var away: Boolean get() = p.getBoolean("away", false); set(v) = p.edit().putBoolean("away", v).apply()
    /** False until Zawiya knows where this phone is, so nobody is locked by another city's prayer times. */
    val placed: Boolean get() = p.contains("lat") || masajid.isNotEmpty()
    val picked: Boolean get() = p.contains("method")
    var lat: Double get() = p.getString("lat", null)?.toDoubleOrNull() ?: masajid.firstOrNull()?.lat ?: 21.4225; set(v) = p.edit().putString("lat", v.toString()).apply()
    var lng: Double get() = p.getString("lng", null)?.toDoubleOrNull() ?: masajid.firstOrNull()?.lng ?: 39.8262; set(v) = p.edit().putString("lng", v.toString()).apply()

    var masajid: List<Masjid>
        get() {
            val s = p.getString("masajid", null) ?: return emptyList()
            val a = JSONArray(s)
            return (0 until a.length()).map { i ->
                a.getJSONObject(i).let { Masjid(it.getString("name"), it.getDouble("lat"), it.getDouble("lng"), it.getInt("r"), it.optString("live")) }
            }
        }
        set(v) {
            val a = JSONArray()
            v.forEach { a.put(JSONObject().put("name", it.name).put("lat", it.lat).put("lng", it.lng).put("r", it.radiusM).put("live", it.live)) }
            p.edit().putString("masajid", a.toString()).apply()
        }

    var feeds: Set<String> get() = p.getStringSet("feeds", null)?.toSet() ?: FEEDS; set(v) = p.edit().putStringSet("feeds", v).apply()
    var chats: Set<String> get() = p.getStringSet("chats", null)?.toSet() ?: CHATS; set(v) = p.edit().putStringSet("chats", v).apply()

    // updates
    /** Looks at the project's page on GitHub for a newer version. */
    var updateLook: Boolean get() = p.getBoolean("updateLook", true); set(v) = p.edit().putBoolean("updateLook", v).apply()
    /** What changed in the version that's waiting. */
    var updateNews: String get() = p.getString("updateNews", "") ?: ""; set(v) = p.edit().putString("updateNews", v).apply()
    var updateAt: Long get() = long("updateAt"); set(v) = put("updateAt", v)
    var updateSaid: String get() = p.getString("updateSaid", "") ?: ""; set(v) = p.edit().putString("updateSaid", v).apply()
    /** The version it already tried to put in by itself, so a failure isn't repeated. */
    var updateTried: Long get() = long("updateTried"); set(v) = put("updateTried", v)
    var updateSelf: Boolean get() = p.getBoolean("updateSelf", true); set(v) = p.edit().putBoolean("updateSelf", v).apply()

    /** How far along today's adhkar are. Each day starts empty. */
    private fun counts(day: String): JSONObject = p.getString("said", null)?.let(::JSONObject)?.takeIf { it.optString("day") == day } ?: JSONObject().put("day", day)
    fun said(day: String, key: String): Int = counts(day).optInt(key)
    fun say(day: String, key: String, n: Int) = p.edit().putString("said", counts(day).put(key, n).toString()).apply()
    fun unsay(day: String, set: String) { val o = counts(day); o.keys().asSequence().filter { it.startsWith("$set ") || it.startsWith("$set-") }.toList().forEach(o::remove); p.edit().putString("said", o.toString()).apply() }
    /** The count he picked, for one that has a few sound ones. Zero until he picks. */
    fun times(id: String): Int = p.getInt("times-$id", 0)
    fun setTimes(id: String, n: Int) = p.edit().putInt("times-$id", n).apply()

    // iqamah times
    /** What he set himself for each prayer: null follows the masjid. */
    var iqamahMine: List<com.samisalah.zawiya.core.IqRule?> get() = (p.getString("iqamahMine", "") ?: "").split(',').let { l -> List(5) { i -> l.getOrNull(i)?.let(com.samisalah.zawiya.core.IqRule::of) } }; set(v) = p.edit().putString("iqamahMine", v.joinToString(",") { it?.toString() ?: "" }).apply()
    /** When the masjid's times were last read, and what came of the last try. */
    var liveAt: Long get() = long("liveAt"); set(v) = put("liveAt", v)
    var liveTried: Long get() = long("liveTried"); set(v) = put("liveTried", v)
    var liveOff: Boolean get() = flag("liveOff", false); set(v) = set("liveOff", v)
    var iqamahNews: Boolean get() = flag("iqamahNews", true); set(v) = set("iqamahNews", v)

    /** Remembers one off things like "asr on Dec 29 was announced". */
    fun once(key: String): Boolean {
        val done = p.getStringSet("once", null) ?: emptySet()
        if (key in done) return false
        val keep = done.toList().sorted().takeLast(120).toMutableSet().apply { add(key) }
        p.edit().putStringSet("once", keep).apply()
        return true
    }

    // the dua list, what stayed from the khutbah, and dhikr through the day. All of it goes in a copy
    var duas: List<Dua>
        get() = arr("duas") { Dua(it.getString("id"), it.getString("name"), it.optString("about"), it.optString("until").ifEmpty { null }?.let(LocalDate::parse), it.optLong("made"), it.optLong("up"), it.optLong("said")) }
        set(v) = put("duas", v) { JSONObject().put("id", it.id).put("name", it.name).put("about", it.about).put("until", it.until?.toString() ?: "").put("made", it.made).put("up", it.up).put("said", it.said) }
    var khutbahs: List<Kept>
        get() = arr("khutbahs") { Kept(LocalDate.parse(it.getString("friday")), it.getString("text"), it.optString("back")) }
        set(v) = put("khutbahs", v) { JSONObject().put("friday", it.friday.toString()).put("text", it.text).put("back", it.back) }
    /** The Friday he skipped the question. */
    var khutbahSkip: String get() = p.getString("khutbahSkip", "") ?: ""; set(v) = p.edit().putString("khutbahSkip", v).apply()
    /** A notification when Friday's line comes back, and the last Friday it was sent for. */
    var khutbahTell: Boolean get() = flag("khutbahTell", false); set(v) = set("khutbahTell", v)
    var khutbahTold: String get() = p.getString("khutbahTold", "") ?: ""; set(v) = p.edit().putString("khutbahTold", v).apply()
    var momentsOn: Boolean get() = flag("momentsOn", false); set(v) = set("momentsOn", v)
    /** Hours between them. */
    var momentsEvery: Int get() = p.getInt("momentsEvery", 2); set(v) = p.edit().putInt("momentsEvery", v).apply()
    var momentAt: Long get() = long("momentAt"); set(v) = put("momentAt", v)
    var momentLast: String get() = p.getString("momentLast", "") ?: ""; set(v) = p.edit().putString("momentLast", v).apply()
    // how the phone closes for prayer, and what it does about an adhan or a lock that let him down. The first three go in a copy
    /** "full", "gentle" or "remind". */
    var closing: String get() = p.getString("closing", "full") ?: "full"; set(v) = p.edit().putString("closing", v).apply()
    /** In the gentle way, how long it stays closed. */
    var gentleMin: Int get() = p.getInt("gentleMin", com.samisalah.zawiya.core.Closes.USUAL); set(v) = p.edit().putInt("gentleMin", v).apply()
    /** Once he's prayed he says "Wallahi, I have prayed", or only "I have prayed". */
    var wallahi: Boolean get() = flag("wallahi", true); set(v) = set("wallahi", v)
    /** Whether to ask for the oath. Someone new to Islam is never asked to swear, whatever the setting says. */
    val swears: Boolean get() = wallahi && level != 1
    /** For each prayer, when the phone closed for it, or -1 once it opened by itself. If it can't be read it's empty, so a broken file never keeps a phone closed. */
    var shut: Map<String, Long>
        get() = (p.getString("shut", "") ?: "").split(';').mapNotNull { x -> x.split(' ').takeIf { it.size == 2 }?.let { (k, v) -> v.toLongOrNull()?.let { k to it } } }.toMap()
        set(v) = p.edit().putString("shut", v.entries.joinToString(";") { "${it.key} ${it.value}" }).apply()
    /** The last few adhans and when each one came. */
    var calls: String get() = p.getString("calls", "") ?: ""; set(v) = p.edit().putString("calls", v).apply()
    /** Since when adhans are expected, and the way of working out times they go by. */
    var callsFrom: Long get() = long("callsFrom"); set(v) = put("callsFrom", v)
    var callsBy: String get() = p.getString("callsBy", "") ?: ""; set(v) = p.edit().putString("callsBy", v).apply()
    var callsSaid: String get() = p.getString("callsSaid", "") ?: ""; set(v) = p.edit().putString("callsSaid", v).apply()
    /** Whether the lock was ever on here. Null until Zawiya has looked. */
    var lockWas: Boolean? get() = if (p.contains("lockWas")) p.getBoolean("lockWas", false) else null; set(v) = p.edit().putBoolean("lockWas", v == true).apply()
    /** How many prayer times in a row it was on but not running. */
    var lockGone: Int get() = p.getInt("lockGone", 0); set(v) = p.edit().putInt("lockGone", v).apply()

    // widgets and reading size
    /** "sun" goes by the sun like the app, "night" is always dark, "clear" lets the wallpaper through, and "phone" goes with the phone’s own light and dark. */
    var widgetLook: String get() = p.getString("widgetLook", "sun") ?: "sun"; set(v) = p.edit().putString("widgetLook", v).apply()
    /** Which version and language the picture in the widget picker was made for. */
    var widgetShown: String get() = p.getString("widgetShown", "") ?: ""; set(v) = p.edit().putString("widgetShown", v).apply()
    /** Steps from Sizes, for the Arabic and for the meaning under it. */
    var arabicStep: Int get() = p.getInt("arabicStep", Sizes.START); set(v) = p.edit().putInt("arabicStep", v).apply()
    var meaningStep: Int get() = p.getInt("meaningStep", Sizes.START); set(v) = p.edit().putInt("meaningStep", v).apply()

    // the prayer stand
    var standOn: Boolean get() = flag("standOn", false); set(v) = set("standOn", v)
    /** Every stand this phone answers to. */
    var stands: Set<String> get() = set("stands"); set(v) = p.edit().putStringSet("stands", v).apply()
    /** What this phone writes on a new sticker. Made once, so all of its own are the same. */
    val standId: String get() = p.getString("standId", null) ?: com.samisalah.zawiya.core.Sticker.make().also { p.edit().putString("standId", it).apply() }
    /** What the phone is doing in it right now, so nothing is left hanging if the app stops. */
    var standNow: String get() = p.getString("standNow", "") ?: ""; set(v) = p.edit().putString("standNow", v).apply()
    /** Who wants the phone silent right now, and the mode Android made for it. */
    var quietFor: Set<String> get() = set("quietFor"); set(v) = p.edit().putStringSet("quietFor", v).apply()
    var quietRule: String get() = p.getString("quietRule", "") ?: ""; set(v) = p.edit().putString("quietRule", v).apply()

    // at the masjid, the adhan's sound, and a city picked by hand
    /** What happens on reaching a masjid he saved. Going quiet waits for him to turn it on, since Android asks about it. */
    var quietOn: Boolean get() = flag("quietOn", false); set(v) = set("quietOn", v)
    var duasOn: Boolean get() = flag("duasOn", true); set(v) = set("duasOn", v)
    var countOn: Boolean get() = flag("countOn", true); set(v) = set("countOn", v)
    /** The suggestion to go quiet is made once. */
    var quietAsked: Boolean get() = flag("quietAsked", false); set(v) = set("quietAsked", v)
    /** The visit going on or the last one, whether the last look had him inside, and what the phone was before it went quiet. See core/Arrive.kt. */
    var visit: String get() = p.getString("visit", "") ?: ""; set(v) = p.edit().putString("visit", v).apply()
    var atIn: Boolean get() = flag("atIn", false); set(v) = set("atIn", v)
    /** Written to storage before anything goes quiet, so it's there even if the phone dies a moment later. */
    var quiet: String get() = p.getString("quiet", "") ?: ""; set(v) { p.edit().putString("quiet", v).commit() }
    var fajrOwn: Boolean get() = flag("fajrOwn", false); set(v) = set("fajrOwn", v)
    /** The one adhan he asked not to hear, like "2026-12-29/asr". */
    var skipAdhan: String get() = p.getString("skipAdhan", "") ?: ""; set(v) = p.edit().putString("skipAdhan", v).apply()
    /** Minutes of warning before iqamah. 0 is none. */
    var iqamahMin: Int get() = p.getInt("iqamahMin", 10); set(v) = p.edit().putInt("iqamahMin", v).apply()
    /** The city he picked by hand, as [City.pack] writes it. Empty while Zawiya follows where he is. */
    var place: String get() = p.getString("place", "") ?: ""; set(v) = p.edit().putString("place", v).apply()
    // the semester check
    /** Classes and shifts typed in by hand. They're only for the check, so trying out a schedule doesn't change the day. */
    var classes: List<Semester.Typed>
        get() = arr("classes") { o -> Semester.Typed(o.getString("id"), o.getString("title"), o.getJSONArray("days").let { a -> (0 until a.length()).map(a::getInt).toSet() }, o.getInt("start"), o.getInt("end"), LocalDate.parse(o.getString("first")), LocalDate.parse(o.getString("last")), o.optBoolean("work")) }
        set(v) = put("classes", v) { JSONObject().put("id", it.id).put("title", it.title).put("days", JSONArray(it.days.sorted())).put("start", it.start).put("end", it.end).put("first", it.first.toString()).put("last", it.last.toString()).put("work", it.work) }
    /** "2027-01-11 2027-05-07", or empty for the next 18 weeks. */
    var semesterRange: String get() = p.getString("semesterRange", "") ?: ""; set(v) = p.edit().putString("semesterRange", v).apply()
    /** Off for anyone who prays Dhuhr on Fridays. */
    var semesterJumuah: Boolean get() = flag("semesterJumuah", true); set(v) = set("semesterJumuah", v)
    /** Things on his calendar he left out of the check. */
    var semesterOut: Set<String> get() = set("semesterOut"); set(v) = p.edit().putStringSet("semesterOut", v).apply()
    /** Classes seen before, so a new term stands out, and the day it did. */
    var semesterKnown: Set<String> get() = set("semesterKnown"); set(v) = p.edit().putStringSet("semesterKnown", v).apply()
    var semesterOffer: String get() = p.getString("semesterOffer", "") ?: ""; set(v) = p.edit().putString("semesterOffer", v).apply()

    // the adhkar after a prayer
    var afterOn: Boolean get() = flag("afterOn", true); set(v) = set("afterOn", v)
    /** Minutes after iqamah, for a prayer at the masjid. */
    var afterMin: Int get() = p.getInt("afterMin", com.samisalah.zawiya.core.Following.WAIT); set(v) = p.edit().putInt("afterMin", v).apply()
    /** When he was last asked, and when he last opened them. */
    var afterShown: Long get() = p.getLong("afterShown", 0L); set(v) = p.edit().putLong("afterShown", v).apply()
    var afterRead: Long get() = p.getLong("afterRead", 0L); set(v) = p.edit().putLong("afterRead", v).apply()

    // levels and habit suggestions. All of it goes in a copy
    /** 1 to 4, and 0 until they pick. See core/Levels.kt. */
    var level: Int get() = p.getInt("level", 0); set(v) = p.edit().putInt("level", v).apply()
    /** Whether someone who was here before and picked the first level was asked if the phone may open by itself. Asked once. */
    var softAsked: Boolean get() = flag("softAsked", false); set(v) = set("softAsked", v)
    /** What they asked for or turned on. It stays in view at every level. */
    var opened: Set<String> get() = set("opened"); set(v) = p.edit().putStringSet("opened", v).apply()
    /** What was suggested and what they said, as Memory in core/Offers.kt packs it. */
    var offers: String get() = p.getString("offers", "") ?: ""; set(v) = p.edit().putString("offers", v).apply()
    /** Every setting as stored, for working out what was in use before there were levels. */
    val stored: Map<String, Any?> get() = p.all

    // what each level shows. See core/DayLevels.kt
    /** Whether they used Zawiya before there were levels. Null until that's been looked at, once. */
    var hadBefore: Boolean? get() = if (p.contains("hadBefore")) p.getBoolean("hadBefore", false) else null; set(v) = p.edit().run { if (v == null) remove("hadBefore") else putBoolean("hadBefore", v) }.apply()
    /** What has said what it does, so it doesn't say it again. */
    var explained: Set<String> get() = set("explained"); set(v) = p.edit().putStringSet("explained", v).apply()
    /** How often the one screen for picking a level was put up, and when. */
    var levelAsks: Int get() = p.getInt("levelAsks", 0); set(v) = p.edit().putInt("levelAsks", v).apply()
    var levelAskedAt: Long get() = long("levelAskedAt"); set(v) = put("levelAskedAt", v)
    /** Writes down what isn't stored yet, and leaves what is. */
    fun freeze(values: Map<String, Any>) {
        val e = p.edit()
        for ((k, v) in values) if (!p.contains(k)) when (v) {
            is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v); is Long -> e.putLong(k, v); is Float -> e.putFloat(k, v); is String -> e.putString(k, v); is Set<*> -> e.putStringSet(k, v.map { it.toString() }.toSet())
        }
        e.apply()
    }
    /** Puts [keys] back the way [was] had them. One that wasn't stored is removed again, so it never looks like something they chose. */
    fun restore(was: Map<String, Any?>, keys: List<String>) {
        p.edit().apply { keys.forEach { remove(it) } }.apply()
        freeze(keys.mapNotNull { k -> was[k]?.let { k to it } }.toMap())
    }

    private var shownKey: Pair<Int, Set<String>>? = null
    private var shownSet: Set<String> = emptySet()
    /** Whether something is in view for this person. */
    fun shows(id: String): Boolean {
        val l = level; val stage = Stage.of(l) ?: return true
        val key = l to opened
        if (key != shownKey) { shownSet = Levels.shown(stage, key.second); shownKey = key }
        return id in shownSet || Levels.get(id) == null
    }

    // a masjid that isn't saved
    /** What they said about being at one, and where the phone was, until there's nothing left to ask. See core/Elsewhere.kt. */
    var elsewhere: String get() = p.getString("elsewhere", "") ?: ""; set(v) = p.edit().putString("elsewhere", v).apply()
    /** The places they didn't want saved. */
    var elsewhereNo: String get() = p.getString("elsewhereNo", "") ?: ""; set(v) = p.edit().putString("elsewhereNo", v).apply()

    // how to say the Arabic, written under it. It goes in a copy
    var spellOn: Boolean get() = flag("spellOn", true); set(v) = set("spellOn", v)

    // the first time setup. See core/Setup.kt. All but askOn stay out of a copy, since they're about this phone
    /** The step they're on, "done", or empty until it's decided whether they get it at all. */
    var setup: String get() = p.getString("setup", "") ?: ""; set(v) = p.edit().putString("setup", v).apply()
    var setupEnded: Boolean get() = flag("setupEnded", false); set(v) = set("setupEnded", v)
    /** Which of Android's pages setup sent them to. */
    var setupWent: String get() = p.getString("setupWent", "") ?: ""; set(v) = p.edit().putString("setupWent", v).apply()
    /** Until when turning the switch on brings Zawiya back. */
    var setupWait: Long get() = long("setupWait"); set(v) = put("setupWait", v)
    /** When they last moved in setup, and whether they were told it isn't finished. */
    var setupAt: Long get() = long("setupAt"); set(v) = put("setupAt", v)
    var setupTold: Boolean get() = flag("setupTold", false); set(v) = set("setupTold", v)
    /** Closing has been on for this phone since setup, so the lock coming back on skips nothing. */
    var closedBefore: Boolean get() = flag("closedBefore", false); set(v) = set("closedBefore", v)
    /** Prayers before this don't close the phone. Zero for anyone who never had a setup. [startedAt] stays the day they began. */
    var closeFrom: Long get() = long("closeFrom"); set(v) = put("closeFrom", v)
    val countFrom: Long get() = maxOf(startedAt, closeFrom)
    /** Nothing closes while this is true. */
    val settingUp: Boolean get() = Setup.holds(setup, setupEnded)
    /** "What are you doing?" Off for people new since there was a setup, until they turn it on. On for everyone who had it. */
    var askOn: Boolean get() = flag("askOn", true); set(v) = set("askOn", v)

    // the short surahs, a line at a time. It goes in a copy
    /** Each line and when it comes back, as SurahPath in core/SurahPath.kt packs it. */
    var learn: String get() = p.getString("learn", "") ?: ""; set(v) = p.edit().putString("learn", v).apply()
    /** The surah they chose to learn from, or 0 for the usual order. */
    var learnAt: Int get() = p.getInt("learnAt", 0); set(v) = p.edit().putInt("learnAt", v).apply()
    /** How many times Listen says a line. */
    var learnTimes: Int get() = p.getInt("learnTimes", 3); set(v) = p.edit().putInt("learnTimes", v).apply()
    // the downloaded recitation. All of it stays out of a copy, since it's about the files on this phone
    /** It was downloaded here, all of it, and not removed since. Only then is it fetched again by itself. */
    var reciteHave: Boolean get() = flag("reciteHave", false); set(v) = set("reciteHave", v)
    /** When a download was last started. Written to storage before the download begins. */
    var reciteTried: Long get() = long("reciteTried"); set(v) { p.edit().putLong("reciteTried", v).commit() }
    /** When they last listened. */
    var recitePlayed: Long get() = long("recitePlayed"); set(v) = put("recitePlayed", v)
    /** What went wrong with the last download, or empty. */
    var reciteSaid: String get() = p.getString("reciteSaid", "") ?: ""; set(v) = p.edit().putString("reciteSaid", v).apply()

    // the prayer guide. All of it goes in a copy
    /** How much each part of the guide shows, as Memory in core/Fade.kt packs it. */
    var guideFade: String get() = p.getString("guideFade", "") ?: ""; set(v) = p.edit().putString("guideFade", v).apply()
    /** "man" or "woman" in the pictures, and empty until they pick. */
    var guideWho: String get() = p.getString("guideWho", "") ?: ""; set(v) = p.edit().putString("guideWho", v).apply()
    /** It has asked that once. Answered or not, it isn't asked again. */
    var guideAsked: Boolean get() = flag("guideAsked", false); set(v) = set("guideAsked", v)
    /** They've been through the first day's cards. */
    var guideFirst: Boolean get() = flag("guideFirst", false); set(v) = set("guideFirst", v)
    /** How many rakat are left stays on screen until they turn it off. */
    var guideRakah: Boolean get() = flag("guideRakah", true); set(v) = set("guideRakah", v)
    /** The short words stand in for al-Fatihah until they say they know it. */
    var guideNotYet: Boolean get() = flag("guideNotYet", false); set(v) = set("guideNotYet", v)

    // how the pages inside look. It goes in a copy
    /** "sun" goes by the sun, dark from Maghrib to sunrise. "light" and "dark" stay as they are. */
    var look: String get() = p.getString("look", "sun") ?: "sun"; set(v) = p.edit().putString("look", v).apply()

    // the first screen. It goes in a copy
    /** They’ve opened the travel note on this trip. Cleared once they’re home. */
    var travelSeen: Boolean get() = flag("travelSeen", false); set(v) = set("travelSeen", v)

    // the card about the new look. It stays on this phone, so a saved copy put back never brings it again
    /** "due" until it’s been on the screen, then "shown". "no" for whoever set up with this look already there. */
    var newLook: String get() = p.getString("newLook", "") ?: ""; set(v) = p.edit().putString("newLook", v).apply()

    companion object {
        private val PRIVATE = setOf("elsewhere", "elsewhereNo", "afterShown", "afterRead", "homeUrl", "exitUntil", "scrollUntil", "focusUntil", "strict", "releaseAt", "gazeEnds", "said", "updateNews", "updateAt", "updateSaid", "updateTried", "since", "shut", "calls", "callsFrom", "callsBy", "callsSaid", "lockWas", "lockGone", "widgetShown", "liveAt", "liveTried", "standNow", "quietFor", "quietRule", "visit", "atIn", "quiet", "skipAdhan", "setup", "setupEnded", "setupWent", "setupWait", "setupAt", "setupTold", "closedBefore", "closeFrom", "reciteHave", "reciteTried", "recitePlayed", "reciteSaid", "newLook")
        val FEEDS = setOf(
            "com.instagram.android", "com.google.android.youtube", "com.zhiliaoapp.musically", "com.twitter.android",
            "com.facebook.katana", "com.reddit.frontpage", "com.snapchat.android", "com.instagram.barcelona",
            "com.netflix.mediaclient", "tv.twitch.android.app", "com.pinterest", "com.linkedin.android",
        )
        val CHATS = setOf(
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.google.android.apps.messaging",
            "com.facebook.orca", "com.discord", "org.thoughtcrime.securesms",
        )
    }
}
