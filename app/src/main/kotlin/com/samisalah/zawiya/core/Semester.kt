package com.samisalah.zawiya.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit

/**
 * Holds a whole term of classes, or shifts, up against the prayers, before the term starts. Prayer times move a little every day and
 * jump when the clocks change, so a class that's fine in September can sit on Maghrib in November. This says which ones, when, and
 * the simplest way through.
 */
object Semester {
    /** How far ahead it looks. */
    const val WEEKS = 18
    /** Minutes a prayer needs to be unhurried. */
    const val ROOM = 15
    /** Under this many minutes there's no real opening. */
    const val LEAST = 5
    /** The khutbah and the prayer, the same length the day gives it. */
    const val JUMUAH = 35
    /** How long he'd step out for. */
    const val STEP = 10
    /** Anything longer than this isn't a class or a shift. */
    private const val LONGEST = 26 * HOUR

    /** Room for the prayer, a small opening, or none at all. */
    enum class Fit { FINE, TIGHT, PLAN }
    /** The way through, simplest first. The last three are for Jumu'ah. */
    enum class Way { BEFORE, AFTER, BETWEEN, OUT, KHUTBAH, LEAVE, BACK, MISS }

    /** A class typed in by hand. [start] and [end] are minutes after midnight, and an end that isn't later than the start is on the next day. */
    data class Typed(val id: String, val title: String, val days: Set<Int>, val start: Int, val end: Int, val first: LocalDate, val last: LocalDate, val work: Boolean = false) {
        fun events(from: LocalDate, to: LocalDate, zone: ZoneId): List<Event> = generateSequence(maxOf(from, first)) { it.plusDays(1) }.takeWhile { !it.isAfter(minOf(to, last)) }.filter { it.dayOfWeek.value in days }
            .map { d -> Event(title, at(d, start, zone), at(if (end > start) d else d.plusDays(1), end, zone)) }.toList()
        val key: String get() = key(title, start, end)
        private fun at(d: LocalDate, m: Int, z: ZoneId) = Timetable.at(d, LocalTime.of(m / 60 % 24, m % 60), z)
    }

    /** One class, with every time it meets. Something that happens once is a class that meets once. */
    class Course(val id: String, val title: String, val meets: List<Event>, val zone: ZoneId, val work: Boolean) {
        val dates: List<LocalDate> = meets.map { day(it.s, zone) }.distinct()
        val days: List<DayOfWeek> = dates.map { it.dayOfWeek }.distinct().sorted()
        val start: LocalTime = clock(meets[0].s, zone); val end: LocalTime = clock(meets[0].e, zone)
        val first: LocalDate get() = dates.first(); val last: LocalDate get() = dates.last()
        val once: Boolean get() = meets.size == 1
        /** "Mon and Wed, 3:00 to 4:15 PM" */
        val line: String get() = t("{0}, {1}", if (once) Say.short(first) else names(days, TextStyle.SHORT), range(start, end))
        val span: String get() = t("{0} to {1}", Say.short(first), Say.short(last))
    }

    /** What one class does to one prayer on one day. */
    class Check(
        val date: LocalDate, val meet: Event, val slot: Slot, val jumuah: Boolean, val fit: Fit, val way: Way, val mins: Int, val others: List<String>, /** When the prayer has to be done by. */ val by: Long,
        /** Only after the middle of the night, for Isha. */ val late: Boolean = false, val before: Boolean = false, val after: Boolean = false,
        /** Khutbahs he can and can't make. With none, [before] and [after] say whether Dhuhr has room. */ val fits: List<LocalTime> = emptyList(), val misses: List<LocalTime> = emptyList(),
        /** The nearest khutbah when none fits, when he'd leave for it and be back. */ val khutbah: Long = 0, val leave: Long = 0, val back: Long = 0,
    )

    /** The same thing happening to one prayer on one or more days. */
    class Finding(val course: Course, val checks: List<Check>) {
        private val c = checks[0]
        val prayer: Prayer get() = c.slot.prayer; val jumuah: Boolean get() = c.jumuah; val fit: Fit get() = c.fit; val way: Way get() = c.way; val others: List<String> get() = c.others; val late: Boolean get() = c.late
        val name: String get() = if (jumuah) "Jumu’ah" else prayer.label
        val dates: List<LocalDate> = checks.map { it.date }.distinct().sorted()
        /** The days of the week it happens on. */
        val days: List<DayOfWeek> = dates.map { it.dayOfWeek }.distinct().sorted()
        /** Every time the class meets, or every Friday it meets for Jumu'ah. */
        val every: Boolean = dates.size == course.dates.count { !jumuah || it.dayOfWeek in days }
        /** Stretches of the term, by the class's own days, so a break or a weekend doesn't split one. */
        val spans: List<Pair<LocalDate, LocalDate>> = buildList {
            val on = dates.toSet(); var a: LocalDate? = null; var b: LocalDate? = null
            for (d in course.dates) { if (d.dayOfWeek !in days) continue; if (d in on) { if (a == null) a = d; b = d } else if (a != null) { add(a to b!!); a = null } }
            if (a != null) add(a to b!!)
        }
        /** The prayer comes in this early and this late on those days. */
        val comes: Pair<LocalTime, LocalTime> get() = checks.map { clock(it.slot.adhan, course.zone) }.let { it.min() to it.max() }
        /** A time to step out that works on every one of those days. */
        val safe: Pair<LocalTime, LocalTime>? get() {
            val a = checks.maxOf { wall(maxOf(it.slot.adhan, it.meet.s), it.date, course.zone) }; val b = checks.minOf { wall(minOf(it.by, it.meet.e), it.date, course.zone) } - STEP
            return if (b - a < STEP) null else minute(a) to minute(b)
        }
        private val low get() = checks.minOf { it.mins }; private val high get() = checks.maxOf { it.mins }
        private fun at(x: Long) = clock(x, course.zone)
        private val by: LocalTime get() = checks.minBy { wall(it.by, it.date, course.zone) }.let { at(it.by) }

        /** What happens, in one sentence. */
        val what: String get() = when {
            jumuah && fit == Fit.FINE -> t("There’s time to get to Jumu’ah.")
            jumuah && fit == Fit.TIGHT -> { val a = times(c.fits); val b = times(c.misses)
                if (c.fits.size == 1) { if (c.misses.size == 1) t("The {0} fits, the {1} doesn’t.", a, b) else t("The {0} fits, the {1} don’t.", a, b) } else if (c.misses.size == 1) t("The {0} fit, the {1} doesn’t.", a, b) else t("The {0} fit, the {1} don’t.", a, b) }
            jumuah && others.isNotEmpty() -> t("Together with {0}, it leaves no time for Jumu’ah.", both(others))
            jumuah -> if (c.misses.size == 1) t("It leaves no time for Jumu’ah, at {0}.", Say.clock(c.misses[0])) else t("It leaves no time for any Jumu’ah at your masjid.")
            fit == Fit.FINE -> if (checks.all { it.before }) t("{0} has room before it starts.", name) else if (checks.all { it.after }) t("{0} has room right after it ends.", name) else t("{0} always has room, before it on some days and after it on others.", name)
            fit == Fit.PLAN -> if (others.isEmpty()) t("The whole time for {0} falls inside it.", name) else t("The whole time for {0} falls inside it and {1}.", name, both(others))
            late -> t("{0} only has room after the middle of the night.", name)
            way == Way.BETWEEN -> if (low == high) t("Only {0} min for {1}, between it and {2}.", low, name, both(others)) else t("Only {0} to {1} min for {2}, between it and {3}.", low, high, name, both(others))
            others.isNotEmpty() -> if (way == Way.BEFORE) t("{0} only fits before {1}.", name, both(others)) else t("{0} only fits after {1}.", name, both(others))
            way == Way.BEFORE -> if (low == high) t("Only {0} min for {1} before it starts.", low, name) else t("Only {0} to {1} min for {2} before it starts.", low, high, name)
            else -> if (low == high) t("Only {0} min for {1} after it ends.", low, name) else t("Only {0} to {1} min for {2} after it ends.", low, high, name)
        }

        /** Which days, in one sentence. */
        val whenever: String get() {
            val n = Reports.plural(dates.size, "day"); val a = Say.short(dates.first()); val b = Say.short(dates.last())
            val x = when {
                dates.size == 1 -> t("On {0}.", a)
                every && jumuah && course.days.size > 1 -> return t("Every Friday, {0} to {1}.", a, b)
                every -> t("Every time, {0} to {1}.", a, b)
                spans.size == 1 -> t("From {0} to {1}, on {2}.", a, b, n)
                spans.size == 2 && spans.all { it.first != it.second } -> t("From {0} to {1} and {2} to {3}, on {4}.", a, Say.short(spans[0].second), Say.short(spans[1].first), b, n)
                else -> t("Between {0} and {1}, on {2}.", a, b, n)
            }
            return if (dates.size > 1 && days.size < course.days.size) t("{0} Only on {1}.", x, names(days)) else x
        }

        /** The simplest way through, in a sentence or two. */
        val how: String get() = way() + if (jumuah && fit == Fit.PLAN) { if (checks.all { it.before }) t(" If you pray Dhuhr that day, there’s room before it.") else if (checks.all { it.after }) t(" If you pray Dhuhr that day, there’s room right after it.") else "" } else ""

        private fun way(): String = when {
            fit == Fit.FINE -> ""
            way == Way.KHUTBAH && fit == Fit.PLAN -> t("The {0} is the closest, and {1} is what’s in its way.", bare(at(c.khutbah)), both(others))
            way == Way.KHUTBAH -> if (checks.all { it.meet.e <= it.leave }) t("Head there right after it ends, for the {0}.", bare(at(c.khutbah))) else t("Go to the {0}, and you’re back before it starts.", bare(at(c.khutbah)))
            way == Way.LEAVE -> t("For the {0}, leave at {1}. That’s {2} min early.", bare(at(c.khutbah)), Say.clock(at(c.leave)), high)
            way == Way.BACK -> t("Go to the {0}. You’d be about {1} min late.", bare(at(c.khutbah)), high)
            way == Way.MISS -> t("Going to the {0} would mean missing most of it.", bare(at(c.khutbah)))
            jumuah -> t("Go to the {0}. You’d be away from about {1}.", bare(at(c.khutbah)), range(at(c.leave), at(c.back)))
            way == Way.OUT -> out() + if (late) t(" Scholars differ on leaving Isha until that late, so ask yours.") else ""
            way == Way.BETWEEN -> t("Have your wudu ready, and pray between the two.")
            way == Way.BEFORE -> if (others.isEmpty()) t("Have your wudu ready, and pray as soon as it comes in.") else t("Pray before you go in to {0}. It comes in by {1}.", both(others), Say.clock(comes.second))
            else -> (if (others.isEmpty()) t("Pray right after it ends, before anything else.") else t("Pray right after {0}.", both(others))) + if (prayer == Prayer.ISHA) t(" The middle of the night is {0}.", Say.clock(by)) else t(" Its time is over at {0}.", Say.clock(by))
        }

        private fun out(): String {
            val s = safe
            val x = if (s == null) comes.let { (a, b) -> if (a == b) t("Step out for about {0} minutes once it comes in, at {1}.", STEP, Say.clock(a)) else t("Step out for about {0} minutes once it comes in. That’s {1} at the earliest and {2} at the latest.", STEP, Say.clock(a), Say.clock(b)) }
            else if (dates.size == 1) t("Step out for about {0} minutes, some time from {1}.", STEP, range(s.first, s.second))
            else t("Step out for about {0} minutes. Any time from {1} works on all of those days.", STEP, range(s.first, s.second))
            return if (others.isEmpty()) x else x + t(" Stepping out of one of them is enough.")
        }

        /** Worth writing to someone about. */
        val ask: Boolean get() = late || (fit == Fit.PLAN && way != Way.KHUTBAH)
    }

    /** A class and how every prayer it touches comes out. */
    class Judged(val course: Course, val findings: List<Finding>) {
        val fit: Fit = findings.maxOfOrNull { it.fit } ?: Fit.FINE
        /** What needs something, worst first. */
        val hard: List<Finding> get() = findings.filter { it.fit != Fit.FINE }
    }

    class Term(
        val from: LocalDate, val to: LocalDate, val zone: ZoneId, val all: List<Judged>, val days: Map<LocalDate, List<Slot>>,
        /** Days with no prayer times, very far north or south. */ val missing: Int,
        /** Something is on at midday on a Friday, and no khutbah times are known. */ val fridays: Boolean, /** How many he left out. */ val left: Int,
    ) {
        val classes: List<Judged> = all.filter { !it.course.once }
        /** Things that happen once, only when they need a look. */
        val once: List<Judged> = all.filter { it.course.once && it.fit != Fit.FINE }
        fun find(id: String): Judged? = all.firstOrNull { it.course.id == id }

        /** The answer in one sentence. */
        val summary: String get() {
            val n = classes.size; val p = classes.count { it.fit == Fit.PLAN }; val q = classes.count { it.fit == Fit.TIGHT }
            val x = if (n > 0 && classes.all { it.course.work }) Reports.plural(n, "shift") else Reports.plural(n, "class")
            return when {
                p == 1 && q == 0 -> t("{0}, 1 needs a plan.", x)
                p > 1 && q == 0 -> t("{0}, {1} need a plan.", x, p)
                p == 1 -> t("{0}, 1 needs a plan and {1} more to know about.", x, q)
                p > 1 -> t("{0}, {1} need a plan and {2} more to know about.", x, p, q)
                q == 1 -> t("{0}, 1 to know about.", x)
                q > 1 -> t("{0}, {1} to know about.", x, q)
                missing > 0 -> t("{0}, with room on every day that could be checked.", x)
                else -> t("{0}, and every prayer has room.", x)
            }
        }
        /** The next time the clocks change while [c] is on, or null. */
        fun clocks(c: Course): LocalDate? = zone.rules.nextTransition(Timetable.at(c.first, LocalTime.MIN, zone).let(Instant::ofEpochMilli))?.instant?.atZone(zone)?.toLocalDate()?.takeIf { !it.isAfter(c.last) }
    }

    // ---- which events are one class ----

    /** A section, a week or a lecture number, which doesn't make it another class. */
    private val NUMBER = Regex("[\\s,:;|(\\[-]*\\b(?:section|sect|sec|week|wk|lecture|lec|session|meeting)\\b\\.?\\s*#?\\s*\\d{1,4}[a-z]?\\b[)\\]]*|\\s*[(\\[]\\s*#?\\d{2,6}\\s*[)\\]]|(?<=\\d)-\\d{2,4}\\b|\\s+#\\d{1,4}\\b", RegexOption.IGNORE_CASE)
    private fun base(s: String): String = NUMBER.replace(s, "").trim(' ', ',', ':', ';', '-', '|').ifEmpty { s.trim() }
    /** "BIO 210: Cells" and "BIO 210: Genes" are one class when they're at the same time. */
    private val CODE = Regex("^[A-Za-z]{2,5}[ -]?\\d{2,4}[A-Za-z]{0,2}\\b")
    /** The same class has the same name, or the same course code, and the same time of day. */
    fun key(title: String, start: Int, end: Int): String = "${base(title).let { b -> CODE.find(b)?.value ?: b }.let { b -> Clear.plain(b.replace('-', ' ')).ifEmpty { b } }}|$start|${end % 1440}"

    private val SURE = setOf("fajr", "dhuhr", "zuhr", "duhr", "thuhr", "maghrib", "jumuah", "jumua", "jumah", "jummah", "jumma", "jumaah", "juma", "khutbah", "khutba", "taraweeh", "tarawih", "namaz")
    private val MAYBE = setOf("asr", "isha", "salah", "salat", "salaah", "prayer", "prayers", "pray", "صلاة", "الصلاة")
    private val WITH = setOf("the", "at", "and", "time", "times", "adhan", "athan", "azan", "iqamah", "iqama", "friday", "night", "first", "second", "1st", "2nd", "masjid", "mosque", "congregation", "jamaah", "الفجر", "الظهر", "العصر", "المغرب", "العشاء", "الجمعة")
    /** A prayer someone put on their calendar. Zawiya already has those, and they aren't in the way of themselves. */
    fun isPrayer(title: String): Boolean = Clear.plain(title).split(' ').let { w -> (w.size <= 6 && w.any { it in SURE }) || (w.any { it in MAYBE } && w.all { it in MAYBE || it in WITH || it in SURE || it.all(Char::isDigit) }) }

    private val SHIFT = setOf("shift", "shifts", "roster", "duty", "دوام", "وردية", "vardiya", "mesai", "turno", "شفٹ", "ڈیوٹی")
    private fun isWork(title: String): Boolean = Clear.plain(title).split(' ').let { w -> w.any { it in SHIFT } || (w[0] == "work" && w.size <= 3) || "on call" in w.joinToString(" ") }

    /** Puts every meeting of a class together. One extra meeting on another day of the week stands on its own. */
    fun courses(events: List<Event>, zone: ZoneId, work: Set<String> = emptySet()): List<Course> {
        val out = ArrayList<Course>()
        val all = events.filter { it.solid && it.e - it.s <= LONGEST && !isPrayer(it.title) }.sortedBy { it.s }
        fun mins(x: Long) = clock(x, zone).let { it.hour * 60 + it.minute }
        for ((k, g) in all.groupBy { key(it.title, mins(it.s), mins(it.e)) }) {
            val l = g.distinctBy { it.s }
            val names = l.map { it.title.trim() }; val top = names.groupingBy { base(it) }.eachCount().maxBy { it.value }
            val name = if (names.distinct().size == 1) names[0] else if (top.value * 5 >= names.size * 4) top.key else CODE.find(top.key)?.value ?: top.key
            val by = l.groupBy { day(it.s, zone).dayOfWeek }; val most = by.values.maxOf { it.size }
            val (week, odd) = l.partition { most < 3 || by.getValue(day(it.s, zone).dayOfWeek).size > 1 }
            val w = k in work || isWork(name)
            if (week.isNotEmpty()) out += Course(k, name, week, zone, w)
            for (x in odd) out += Course("$k|${day(x.s, zone)}", name, listOf(x), zone, w)
        }
        return out
    }

    // ---- the check ----

    /** The prayers of every day in a range, and one day either side for what crosses midnight. A day whose times can't be worked out is left out. Times are whole minutes, so the same term always gives the same answer. */
    fun days(from: LocalDate, to: LocalDate, day: (LocalDate) -> List<Slot>): Map<LocalDate, List<Slot>> =
        generateSequence(from.minusDays(1)) { it.plusDays(1) }.takeWhile { !it.isAfter(to.plusDays(1)) }.mapNotNull { d -> runCatching { day(d) }.getOrNull()?.takeIf { it.size == 5 }?.let { l -> d to l.map { it.copy(adhan = it.adhan / MIN * MIN, ends = it.ends / MIN * MIN) } } }.toMap(LinkedHashMap())

    private class Meet(val e: Event, val c: Course) { val s get() = e.s; val x get() = e.e }
    /** An opening between things. [prev] and [next] are what it's between, when it is. */
    private class Gap(val s: Long, val e: Long, val prev: Meet?, val next: Meet?) { val mins = ((e - s) / MIN).toInt(); val good get() = mins >= if (prev != null && next != null) 2 * ROOM else ROOM }
    private class Verdict(val fit: Fit, val way: Way, val mins: Int = 0, val others: List<String> = emptyList(), val before: Boolean = false, val after: Boolean = false)

    /** [to] is the last day. [out] are the ids he left out, [work] the ones he said are shifts. */
    fun check(events: List<Event>, days: Map<LocalDate, List<Slot>>, from: LocalDate, to: LocalDate, zone: ZoneId, travelMin: Int = DayShape.TRAVEL, out: Set<String> = emptySet(), work: Set<String> = emptySet()): Term {
        val a = Timetable.at(from, LocalTime.MIN, zone); val b = Timetable.at(to.plusDays(1), LocalTime.MIN, zone)
        val found = courses(events.filter { it.s in a until b }, zone, work); val kept = found.filter { it.id !in out && it.id.substringBeforeLast("|20") !in out }
        val all = kept.flatMap { c -> c.meets.map { Meet(it, c) } }.sortedBy { it.s }; val starts = LongArray(all.size) { all[it].s }
        val got = HashMap<Course, ArrayList<Check>>(); var fridays = false
        fun over(s: Long, e: Long): List<Meet> {
            var i = starts.binarySearch(s - LONGEST).let { if (it < 0) -it - 1 else it }; while (i > 0 && starts[i - 1] >= s - LONGEST) i--
            val o = ArrayList<Meet>(4); while (i < all.size && starts[i] < e) { if (all[i].x > s) o += all[i]; i++ }
            return o
        }
        fun add(m: Meet, k: Check) { got.getOrPut(m.c) { ArrayList() } += k }
        for (l in days.values) for ((i, s) in l.withIndex()) {
            val end = maxOf(s.ends, s.adhan + ROOM * MIN)
            if (s.jumuah && s.iqamahs.isNotEmpty()) { friday(s, end, travelMin * MIN, zone, ::over, ::add); continue }
            val hit = over(s.adhan, end); if (hit.isEmpty()) continue
            if (i == 1 && s.date.dayOfWeek == DayOfWeek.FRIDAY) fridays = true
            plain(hit, s, end, if (i == 4) (l[3].adhan + s.ends) / 2 else end).forEach { (m, k) -> add(m, k) }
        }
        val judged = kept.map { c -> Judged(c, findings(c, got[c] ?: emptyList())) }
        val gone = ChronoUnit.DAYS.between(from, to).toInt() + 3 - days.size
        return Term(from, to, zone, judged.sortedWith(compareByDescending<Judged> { it.fit }.thenByDescending { j -> j.hard.filter { it.fit == j.fit }.sumOf { it.dates.size } }.thenBy { it.course.days.firstOrNull() }.thenBy { it.course.start }), days, gone.coerceAtLeast(0), fridays, found.size - kept.size)
    }

    private fun hits(m: Meet, s: Long, e: Long) = minOf(m.x, e) - maxOf(m.s, s)

    /** The five prayers. [mid] is the middle of the night, for Isha. */
    private fun plain(hit: List<Meet>, s: Slot, end: Long, mid: Long): List<Pair<Meet, Check>> {
        // something that only brushes the edge of a prayer's time isn't what takes it
        val real = hit.filter { hits(it, s.adhan, end) >= ROOM * MIN }; val most = hit.maxOf { hits(it, s.adhan, end) }
        return hit.mapNotNull { m ->
            val full = judge(m, hit, s.adhan, end); var v = full; var by = end; var late = false
            if (mid < end && mid - s.adhan >= ROOM * MIN) {
                if (m.s >= mid) return@mapNotNull null
                val half = judge(m, hit.filter { it.s < mid }, s.adhan, mid)
                by = mid
                if (half.fit != Fit.PLAN) v = half else if (full.fit != Fit.PLAN) { v = Verdict(Fit.TIGHT, Way.OUT); late = true }
            }
            if (v.fit != Fit.FINE && m !in real && real.isNotEmpty()) return@mapNotNull null
            // when several fill it together, it's for the ones that take the most of it
            if (v.fit == Fit.PLAN && hits(m, s.adhan, end) * 2 < most) return@mapNotNull null
            m to Check(day(m.s, m.c.zone), m.e, s, false, v.fit, v.way, v.mins, v.others, by, late, v.before, v.after)
        }
    }

    private fun gaps(hit: List<Meet>, a: Long, b: Long): List<Gap> {
        val o = ArrayList<Gap>(); var cur = a; var last: Meet? = null
        for (x in hit) { if (x.s > cur) o += Gap(cur, minOf(x.s, b), last, x); if (x.x > cur) { cur = x.x; last = x } }
        if (cur < b) o += Gap(cur, b, last, null)
        return o
    }

    private fun judge(m: Meet, hit: List<Meet>, a: Long, b: Long): Verdict {
        val g = gaps(hit, a, b)
        val pre = g.lastOrNull { it.e == m.s }; val post = g.firstOrNull { it.s == m.x }
        if (pre?.good == true || post?.good == true) return Verdict(Fit.FINE, if (pre?.good == true) Way.BEFORE else Way.AFTER, before = pre?.good == true, after = post?.good == true)
        // the only real opening is on the far side of something else
        g.lastOrNull { it.good && it.e <= m.s }?.let { return Verdict(Fit.TIGHT, Way.BEFORE, it.mins, listOf(it.next!!.c.title)) }
        g.firstOrNull { it.good && it.s >= m.x }?.let { return Verdict(Fit.TIGHT, Way.AFTER, it.mins, listOf(it.prev!!.c.title)) }
        val near = listOfNotNull(pre, post).filter { it.mins >= LEAST }.maxByOrNull { it.mins }
        if (near != null) { val o = if (near === pre) near.prev else near.next; return Verdict(Fit.TIGHT, if (o != null) Way.BETWEEN else if (near === pre) Way.BEFORE else Way.AFTER, near.mins, listOfNotNull(o?.c?.title)) }
        g.filter { it.mins >= LEAST }.maxByOrNull { it.mins }?.let { x -> return if (x.e <= m.s) Verdict(Fit.TIGHT, Way.BEFORE, x.mins, listOf(x.next!!.c.title)) else Verdict(Fit.TIGHT, Way.AFTER, x.mins, listOf(x.prev!!.c.title)) }
        val alone = gaps(listOf(m), a, b).none { it.mins >= LEAST }
        return Verdict(Fit.PLAN, Way.OUT, 0, if (alone) emptyList() else hit.filter { it !== m && hits(it, a, b) >= LEAST * MIN }.map { it.c.title }.distinct().filter { it != m.c.title })
    }

    /** Getting there, the khutbah and the prayer, and getting back. */
    private fun friday(s: Slot, end: Long, go: Long, zone: ZoneId, over: (Long, Long) -> List<Meet>, add: (Meet, Check) -> Unit) {
        val ks = s.iqamahs.sorted()
        fun leave(k: Long) = k - go
        fun back(k: Long) = k + JUMUAH * MIN + go
        val hit = over(minOf(leave(ks.first()), s.adhan), maxOf(back(ks.last()), end)); if (hit.isEmpty()) return
        val open = ks.filter { k -> hit.none { hits(it, leave(k), back(k)) > 0 } }; val shut = ks - open.toSet()
        fun local(l: List<Long>) = l.map { clock(it, zone) }
        // with no Jumu'ah in reach, or for someone praying Dhuhr, its time still has to be somewhere
        val dhuhr = if (open.isNotEmpty()) emptyMap() else plain(hit.filter { hits(it, s.adhan, end) > 0 }, s, end, end).toMap()
        for (m in hit) {
            fun put(f: Fit, w: Way, mins: Int, k: Long, others: List<String> = emptyList()) = add(m, Check(day(m.s, zone), m.e, s, true, f, w, mins, others, end, before = dhuhr[m]?.before == true, after = dhuhr[m]?.after == true, fits = local(open), misses = local(shut), khutbah = k, leave = leave(k), back = back(k)))
            if (ks.none { hits(m, leave(it), back(it)) > 0 }) { if (hits(m, s.adhan, end) > 0) put(Fit.FINE, Way.KHUTBAH, 0, ks.first()); continue }
            if (open.isNotEmpty()) { put(Fit.TIGHT, Way.KHUTBAH, 0, open.firstOrNull { leave(it) >= m.x } ?: open.last()); continue }
            // none fit, so the one that takes the least from everything that day
            val k = ks.minBy { k -> hit.sumOf { hits(it, leave(k), back(k)).coerceAtLeast(0) } }; val lost = (hits(m, leave(k), back(k)) / MIN).toInt(); val rest = hit.filter { it !== m && hits(it, leave(k), back(k)) > 0 }.map { it.c.title }.distinct()
            val much = lost > 20 && lost * 3 > (m.x - m.s) / MIN
            val w = when { lost <= 0 -> Way.KHUTBAH; m.s < leave(k) && m.x > back(k) && !much -> Way.OUT; much -> Way.MISS; m.s < leave(k) -> Way.LEAVE; m.x > back(k) -> Way.BACK; else -> Way.MISS }
            put(Fit.PLAN, w, lost, k, rest)
        }
        for ((m, k) in dhuhr) if (k.fit == Fit.PLAN) add(m, k)
    }

    /** Days that come out the same way go together. A prayer that's fine all term is one line. */
    private fun findings(c: Course, l: List<Check>): List<Finding> {
        val (fine, hard) = l.sortedBy { it.meet.s }.partition { it.fit == Fit.FINE }
        val h = hard.groupBy { listOf(it.jumuah, it.slot.prayer, it.fit, it.way, it.others, it.late, it.fits, it.misses, if (it.jumuah) clock(it.khutbah, c.zone) else 0) }.values.map { Finding(c, it) }
        val f = fine.filter { x -> h.none { it.prayer == x.slot.prayer && it.jumuah == x.jumuah } }.groupBy { it.jumuah to it.slot.prayer }.values.map { Finding(c, it) }
        return h.sortedWith(compareByDescending<Finding> { it.fit }.thenByDescending { it.dates.size }.thenBy { it.prayer }) + f.sortedBy { it.prayer }
    }

    // ---- a picture of the term ----

    /** One week: when the prayer came in and ended on the class's own day, in minutes from that day's midnight. */
    class Week(val date: LocalDate, val adhan: Int, val ends: Int, /** False in a week off. */ val held: Boolean, val fit: Fit)
    class Picture(val name: String, val weeks: List<Week>, val start: Int, val end: Int)

    /** The prayer's time moving through the term, against a class that doesn't move. */
    fun picture(term: Term, j: Judged, p: Prayer): Picture {
        val c = j.course; val z = term.zone; val s0 = c.start.hour * 60 + c.start.minute; val e0 = (c.end.hour * 60 + c.end.minute).let { if (it <= s0) it + 1440 else it }
        val bad = HashMap<LocalDate, Fit>(); for (f in j.findings) if (f.prayer == p) for (k in f.checks) if ((bad[k.date] ?: Fit.FINE) <= k.fit) bad[k.date] = k.fit
        val on = c.dates.groupBy { monday(it) }; val out = ArrayList<Week>(); var w = monday(c.first)
        while (!w.isAfter(c.last)) {
            val held = on[w]; val d = held?.maxBy { bad[it] ?: Fit.FINE } ?: w.plusDays(c.days[0].value - 1L)
            // for a night shift, the prayer of the day after can be the one in it
            val near = (-1L..1L).mapNotNull { term.days[d.plusDays(it)]?.get(p.ordinal) }.map { wall(it.adhan, d, z) to wall(it.ends, d, z) }.minByOrNull { (a, b) -> val over = minOf(b, e0) - maxOf(a, s0); -over }
            if (near != null) out += Week(d, near.first, near.second, held != null, bad[d] ?: Fit.FINE)
            w = w.plusWeeks(1)
        }
        return Picture(p.label, out, s0, e0)
    }

    // ---- small things ----

    private fun monday(d: LocalDate) = d.minusDays(d.dayOfWeek.value - 1L)
    private fun day(x: Long, z: ZoneId): LocalDate = Instant.ofEpochMilli(x).atZone(z).toLocalDate()
    private fun clock(x: Long, z: ZoneId): LocalTime = Instant.ofEpochMilli(x).atZone(z).toLocalTime().truncatedTo(ChronoUnit.MINUTES)
    /** Minutes from [d]'s midnight by the clock on the wall. */
    private fun wall(x: Long, d: LocalDate, z: ZoneId): Int = Instant.ofEpochMilli(x).atZone(z).let { ChronoUnit.DAYS.between(d, it.toLocalDate()).toInt() * 1440 + it.hour * 60 + it.minute }
    fun minute(m: Int): LocalTime = Math.floorMod(m, 1440).let { LocalTime.of(it / 60, it % 60) }
    private fun bare(x: LocalTime): String = Say.bare(x.toSecondOfDay() * 1000L, ZoneOffset.UTC)
    /** "3:00 to 4:15 PM", and "11:00 AM to 12:15 PM" when it crosses noon. */
    fun range(a: LocalTime, b: LocalTime): String = t("{0} to {1}", if ((a.hour < 12) == (b.hour < 12) && a < b) bare(a) else Say.clock(a), Say.clock(b))
    private fun times(l: List<LocalTime>) = both(l.map(::bare))
    /** "A", "A and B", "A, B and C" */
    fun both(l: List<String>): String = if (l.size < 2) t(l.firstOrNull() ?: "") else t("{0} and {1}", l.dropLast(1).joinToString(", ") { t(it) }, l.last())
    fun names(l: List<DayOfWeek>, s: TextStyle = TextStyle.FULL): String = when { l.size == 7 -> t("Every day"); l.size == 5 && l.all { it.value < 6 } -> t("Every weekday"); else -> both(l.map { Say.weekday(it, s) }) }
}
