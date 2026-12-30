package com.samisalah.zawiya.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The languages Zawiya speaks. [checked] turns true once someone who grew up with it has read the whole file. */
enum class Lang(val id: String, val label: String, val rtl: Boolean = false, val checked: Boolean = false, /** "Monday, January 5" the way this language puts it. */ val long: String, val short: String, /** How many forms a counted word has. */ val forms: Int = 2, val h24: Boolean = false) {
    EN("en", "English", checked = true, long = "EEEE, MMMM d", short = "MMM d"),
    AR("ar", "العربية", rtl = true, long = "EEEE d MMMM", short = "d MMM", forms = 4),
    TR("tr", "Türkçe", long = "d MMMM EEEE", short = "d MMM", h24 = true),
    ES("es", "Español", long = "EEEE d 'de' MMMM", short = "d MMM", h24 = true),
    UR("ur", "اردو", rtl = true, long = "EEEE d MMMM", short = "d MMM"),
    FA("fa", "فارسی", rtl = true, long = "EEEE d MMMM", short = "d MMM", h24 = true);

    val locale: Locale by lazy { if (this == EN) Locale.US else Locale.forLanguageTag(id) }

    companion object { fun of(id: String?): Lang? = entries.firstOrNull { it.id == id } }
}

/**
 * Every phrase in the app is written in English in the code, and looked up here. The files are assets/words/xx.txt:
 * the English line, the translation under it, then an empty line. A phrase nobody has translated yet shows in English.
 */
object Words {
    @Volatile var lang: Lang = Lang.EN; private set
    @Volatile private var map: Map<String, String> = emptyMap()
    /** The phone's own choice between 1:30 PM and 13:30. Null follows the language. */
    @Volatile var h24: Boolean? = null

    fun use(l: Lang, file: String?) { lang = l; map = if (l == Lang.EN || file == null) emptyMap() else parse(file).toMap() }

    /** Pairs of phrase and translation, in the order they're in the file. Lines that start with "# " are notes. */
    fun parse(file: String): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>(); var key: String? = null
        for (raw in file.removePrefix("\uFEFF").lineSequence()) {
            val x = raw.trim()
            when {
                x.startsWith("# ") && key == null && !x.startsWith(COUNT) -> Unit
                x.isEmpty() -> key = null
                key == null -> key = x
                else -> { out += key.replace("\\n", "\n") to x.replace("\\n", "\n"); key = null }
            }
        }
        return out
    }

    /** The translation, or the English when there isn't one. Spaces around it stay where they are. */
    fun find(s: String): String {
        if (map.isEmpty() || s.isEmpty()) return s
        map[s]?.let { return it }
        val core = s.trim(); if (core.isEmpty()) return s
        // in Arabic "and" is written onto the next word
        if (lang == Lang.AR && core == "and") return map[core]?.let { " $it" } ?: s
        if (core.length < s.length) map[core]?.let { return s.replace(core, it) }
        // "today" finds "Today", and stays small where the language has small letters
        if (core[0].isLowerCase()) map[core.replaceFirstChar { it.uppercaseChar() }]?.let { x -> return s.replace(core, x.replaceFirstChar { it.lowercase(lang.locale) }) }
        // only signs, like the comma between two names
        return if (lang.rtl && core.none { it.isLetter() } && (core[0] == ',' || '{' in core)) s.replace(",", "،").let { if (lang == Lang.UR) it.replace(". ", "۔ ").replace(Regex("\\.$"), "۔") else it } else s
    }

    fun has(s: String): Boolean = lang == Lang.EN || s in map

    /** "1 page", "3 pages", with as many forms as the language needs: one | two | 3 to 10 | 11 and up in Arabic, one | many elsewhere. */
    fun count(n: Int, w: String): String {
        val f = map["$COUNT$w"]?.split('|')?.map { it.trim() } ?: return if (n == 1) "1 $w" else "$n $w${if (w.endsWith("s")) "es" else "s"}"
        val i = if (f.size == 4) { val r = n % 100; when { n == 1 -> 0; n == 2 -> 1; r in 3..10 -> 2; else -> 3 } } else if (n == 1) 0 else f.lastIndex
        return f[i.coerceAtMost(f.lastIndex)].replace("#", "$n")
    }

    const val COUNT = "# of "
}

/** One o'clock is singular in Spanish, "y" becomes "e" before an i, and "p. m." already ends with a period. */
private fun spanish(s: String) = s.replace(ONE, "$1a 1:").replace(AND, " e ").replace("m..", "m.")
private val ONE = Regex("""\b([Ll])as 1:""")
private val AND = Regex(""" y (?=[Ii])""")

/** A phrase in the person's language. {0}, {1} are filled from [a], and those are looked up too. */
fun t(s: String, vararg a: Any?): String {
    val f = Words.find(s)
    if (a.isEmpty()) return f
    val b = StringBuilder(f.length + 24); var i = 0
    while (i < f.length) {
        val e = if (f[i] == '{') f.indexOf('}', i) else -1
        val n = if (e > 0) f.substring(i + 1, e).toIntOrNull() else null
        if (n != null && n in a.indices) { b.append(a[n].let { if (it is String) apart(Words.find(it)) else it.toString() }); i = e + 1
            // something filled in that already ended its sentence
            if (i < f.length && f[i] in ".۔" && (b.lastOrNull { it != '\u2069' } ?: ' ') in ".۔؟?!") i++ } else b.append(f[i++])
    }
    return if (Words.lang == Lang.ES) spanish(b.toString()) else b.toString()
}

/** Keeps a name in Latin letters from turning the Arabic, Urdu or Persian sentence around it. */
private fun apart(s: String): String = if (!Words.lang.rtl || s.none { it in 'A'..'Z' || it in 'a'..'z' } || s.any { it in '\u0600'..'\u06ff' }) s else "\u2068$s\u2069"

/** Dates and times the way the person's language writes them. Always in 0 to 9, so a clock reads the same everywhere. */
object Say {
    private val made = java.util.concurrent.ConcurrentHashMap<String, DateTimeFormatter>()
    private fun f(p: String): DateTimeFormatter = made.getOrPut("${Words.lang.id} $p") { DateTimeFormatter.ofPattern(p, Words.lang.locale).withDecimalStyle(java.time.format.DecimalStyle.STANDARD) }
    private val day24: Boolean get() = Words.h24 ?: Words.lang.h24

    fun clock(x: LocalTime): String = x.format(f(if (day24) "H:mm" else "h:mm a"))
    fun clock(at: Long, z: ZoneId): String = clock(Instant.ofEpochMilli(at).atZone(z).toLocalTime())
    /** Without AM or PM, where it's plain which one it is. */
    fun bare(at: Long, z: ZoneId): String = Instant.ofEpochMilli(at).atZone(z).format(f(if (day24) "H:mm" else "h:mm"))

    fun long(d: LocalDate): String = d.format(f(Words.lang.long))
    fun short(d: LocalDate): String = d.format(f(Words.lang.short))
    fun full(d: LocalDate): String = d.format(f(if (Words.lang == Lang.EN) "MMMM d, yyyy" else "d MMMM yyyy"))
    /** What is left of a countdown, as the phone writes it (05:09, 1:02:03) but always in 0 to 9. */
    fun count(ms: Long): String { val s = maxOf(ms / 1000, 0); return if (s >= 3600) String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format(java.util.Locale.US, "%02d:%02d", s / 60, s % 60) }
    fun month(d: LocalDate): String = YearMonth.from(d).format(f("LLLL yyyy"))
    fun weekday(d: java.time.DayOfWeek, s: TextStyle = TextStyle.FULL): String = d.getDisplayName(s, Words.lang.locale)
    /** Arabic already says it. Its meaning is only shown under it in the other languages. */
    fun meaning(s: String): Boolean = Words.lang != Lang.AR || Words.has(s)
    /** Ends a sentence once, with the mark this language uses. */
    fun stop(s: String): String = if (s.isEmpty() || s.last() in ".۔؟?!") s else s + if (Words.lang == Lang.UR) "۔" else "."
    /** "Muslim 2322" with the book's name in the person's language. The numbers stay. */
    fun cite(s: String): String { if (Words.lang == Lang.EN || Words.has(s)) return s; var x = s; for (b in BOOKS) if (b in x) x = x.replace(b, t(b)); return if (Words.lang.rtl) x.replace(", ", "، ") else x }
    private val BOOKS = listOf("Sahih al-Bukhari", "Sahih Muslim", "Sunan Abi Dawud", "Jami at-Tirmidhi", "Sunan an-Nasa’i", "Sunan Ibn Majah", "Musnad Ahmad", "Bukhari", "Muslim", "Abu Dawud", "Tirmidhi", "Nasa’i", "Ibn Majah", "Ahmad", "al-Tabarani", "Quran", "Surah")
    /** Set from where the phone is from. */
    var feet = true
    /** How far, rounded to what the eye can tell. */
    fun far(m: Float): String = if (feet) { val mi = m / 1609.34f; if (mi < 0.2f) t("{0} feet", (m * 3.28084f / 10).toInt() * 10) else t("{0} miles", String.format(Locale.US, "%.1f", mi)) }
        else if (m < 1000) t("{0} m", (m / 5).toInt() * 5) else t("{0} km", String.format(Locale.US, "%.1f", m / 1000))
    fun number(n: Number): String = java.text.NumberFormat.getIntegerInstance(if (Words.lang == Lang.TR || Words.lang == Lang.ES) Words.lang.locale else Locale.US).format(n)
}
