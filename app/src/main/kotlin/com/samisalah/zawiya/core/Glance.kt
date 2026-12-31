package com.samisalah.zawiya.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle

/**
 * What the home screen shows: the prayer that's on now, the one after it, and the day's five. Made from the same times and records the
 * rest of Zawiya goes by, and it knows when it next goes out of date, so nothing has to keep checking.
 */
class Glance(
    val at: Long, val zone: ZoneId,
    /** Today by the clock. It turns at midnight. */ val date: LocalDate, /** This one turns at Maghrib. */ val hijri: Hijri,
    /** Fajr to Fajr, so Isha after midnight is still last night's. */ val lines: List<Line>, val sunrise: Long,
    val next: Slot, /** Dhuhr or Maghrib, kept on a journey to be prayed with the one that's on now. */ val waiting: Slot?,
    /** The last third of the night. */ val third: Boolean, /** When any of this changes next. */ val until: Long, /** A made up one, for a picture, so its countdown stands still. */ val still: Boolean = false, /** A day without prayer. */ val resting: Boolean = false,
) {
    enum class State { PAST, NOW, AHEAD }
    class Line(val slot: Slot, val state: State, val prayed: Boolean, /** The one it's being kept to be prayed with. */ val with: Prayer?)

    /** Null between sunrise and Dhuhr, when no prayer's time is on. */
    val now: Line? = lines.lastOrNull { it.state == State.NOW }

    /** The one to pray, as behind Pray: what’s on until it’s prayed, then the next one. Nothing on a day without prayer. */
    fun filled(l: Line): Boolean = !resting && if (lines.any { it.state == State.NOW && !it.prayed }) l.state == State.NOW && !l.prayed else l.slot.key == next.key

    // ---- in words ----

    private fun clock(t: Long) = Say.clock(t, zone)
    private fun bare(t: Long) = Say.bare(t, zone)

    fun day(short: Boolean = false): String = t("{0}, {1}", Say.weekday(date.dayOfWeek, if (short) TextStyle.SHORT else TextStyle.FULL), hijri.label)

    /** "Asr, until 5:29 PM". When none is on, the next one and its time. */
    fun line(short: Boolean = false): String {
        val n = now?.slot ?: return t("{0}, {1}", next.label, clock(next.adhan))
        return t("{0}, until {1}", waiting?.let { t("{0} and {1}", it.label, n.label) } ?: n.label, if (short) bare(n.ends) else clock(n.ends))
    }

    /** What stands around the countdown, with %s where it goes. */
    fun lead(): String = t("{0} in {1}", next.label, "%s")
    /** What's under it when it stands alone. */
    fun left(): String = t("until {0}", next.label)

    /** Iqamah, or each khutbah on a Friday. [how] 0 says which it is, 1 has only the times, 2 only the one that's still ahead, and 3 nothing. */
    fun iqamah(l: Line, how: Int, between: String = ", "): String {
        if (how > 2) return ""
        if (l.with != null) return t("With {0}", l.with.label)
        val all = l.slot.iqamahs; if (all.isEmpty()) return ""
        if (how == 2) return bare(all.firstOrNull { it > at } ?: all.last())
        val s = all.joinToString(between, transform = ::bare); if (how == 1) return s
        val name = t(if (l.slot.jumuah) "Khutbah" else "Iqamah"); return if (between == "\n") "$name\n$s" else t("{0} {1}", name, s)
    }

    /** Read out loud. */
    fun said(l: Line): String = listOf(t("{0}, {1}", l.slot.label, clock(l.slot.adhan)), if (l.prayed) t("Prayed") else if (l.state == State.NOW) t("Until {0}", clock(l.slot.ends)) else "", iqamah(l, 0)).filter { it.isNotEmpty() }.joinToString(". ")

    // ---- how it fits ----

    /** Room for the widest countdown there can be. */
    private val digits = "10:02:03"
    private fun sizes(top: Float, low: Float) = generateSequence(top) { it * .96f }.takeWhile { it > low } + low

    /** The small one. It says what's on, then what's next, then what's planned, for as long as there's room. */
    fun small(r: Room, plan: Boolean): Small {
        val star = if (now?.prayed == true) STAR else 0f; val iw = r.w - 2 * PAD
        val long = r.em(line()); val brief = r.em(line(true)); val num = r.em(digits) * BOLD; val named = r.em(lead().replace("%s", digits)) * BOLD; val left = r.em(left())
        if (r.h < 72 && iw >= 200) {
            for (s in sizes(1.15f * r.scale, .7f)) for (n in if (now == null) listOf(false) else listOf(true, false)) for (b in listOf(false, true))
                if (star + (if (b) brief else long) * 15 * s + 14 + (if (n) named else num) * 16 * s <= iw && r.line * 16 * s <= r.h - 8) return Small(true, 15 * s, b, 16 * s, n, 0f, 0f)
            return Small(true, 10f, true, 11f, false, 0f, 0f)
        }
        val ih = r.h - 2 * edge(r.h); val high = r.h >= 150
        class Try(val named: Boolean, val left: Boolean, val plan: Boolean)
        val all = if (now == null) listOf(Try(false, false, true), Try(false, false, false))
            else (if (high) listOf(Try(false, true, true), Try(false, true, false)) else emptyList()) + listOf(Try(true, false, true), Try(true, false, false), Try(false, true, false), Try(false, false, false))
        for (y in all.filter { plan || !it.plan }) for (s in sizes((if (high) 1.5f else 1.15f) * r.scale, .8f)) {
            var n = minOf(15 * s, (iw - star) / long); val b = n < 12.5f; if (b) n = minOf(15 * s, (iw - star) / brief)
            val c = if (y.named) minOf(22 * s, iw / named) else minOf(27 * s, iw / num); if (y.named && c < 15) break
            val l = if (y.left) minOf(13.5f * s, iw / left) else 0f; val p = if (y.plan) 13 * s else 0f
            if (r.line * (n + l + p + if (y.named) c else 0f) + (if (y.named) 0f else c * DIGIT) + 4 <= ih) return Small(false, n, b, c, y.named, l, p)
        }
        // hardly any room, so what's on and the countdown share what there is
        val k = ih / (r.line + 1.7f * DIGIT); return Small(false, minOf(k, iw / brief), true, minOf(k * 1.7f, iw / num), false, 0f, 0f)
    }

    /** The five, side by side when there's more width than height, or one under the other. */
    fun five(r: Room): Five {
        val name = lines.maxOf { r.em(t(it.slot.label)) }
        return if (r.w >= r.h * 1.1f && column(r) / name >= 10) wide(r, name) else tall(r, name)
    }

    private fun column(r: Room) = (r.w - 2 * PAD) / 5 - GAP - 6

    private fun wide(r: Room, name: Float): Five {
        val col = column(r); val iw = r.w - 2 * PAD; val ih = r.h - 2 * edge(r.h); val time = lines.maxOf { r.em(bare(it.slot.adhan)) } * BOLD
        val day = r.em(day()); val brief = r.em(day(true)); val lead = r.em(lead().replace("%s", digits)) * BOLD
        // how the iqamahs are written, and how the khutbahs are, from the fullest to none
        val ways = if (lines.all { iqamah(it, 0).isEmpty() }) listOf(3 to 3) else listOf(0 to 0, 0 to 1, 1 to 1, 2 to 2, 3 to 3)
        fun more(w: Pair<Int, Int>) = lines.map { l -> iqamah(l, if (l.slot.jumuah) w.second else w.first, "\n").split('\n').filter { it.isNotEmpty() } }
        for (head in listOf(true, false)) for (w in ways) {
            val m = more(w); val em = m.flatten().maxOfOrNull { r.em(it) } ?: 0f; val rows = m.maxOf { it.size }
            for (s in sizes(1.15f * r.scale, if (!head && w.first == 3) .6f else .85f * minOf(1f, r.scale))) {
                val n = minOf(14 * s, col / name); val t = minOf(17.5f * s, col / time); val q = if (rows == 0) 0f else minOf(12.5f * s, col / em); if (rows > 0 && q < 9.5f) break
                val d = 13.5f * s; val c = 14.5f * s; val one = day * d + 14 + lead * c <= iw; val tight = !one && brief * d + 14 + lead * c <= iw
                val top = if (!head) r.line * c + 6 else if (one || tight) r.line * c + 7 else r.line * (d + c) + 11
                val tile = ih - top; val w1 = col + 6; val arch = tile >= w1 * 1.4f; val star = minOf(13 * s, 15f)
                val need = (if (arch) tile * .17f else 5f) + star + 2 + r.line * n + DIGIT * t + (if (rows == 0) 0f else r.line * q + (rows - 1) * DIGIT * q) + 5
                if (need <= tile) return Five(true, if (head) minOf(d, iw / brief) else 0f, !one && (tight || day * d > iw), head && (one || tight), minOf(c, iw / lead), n, t, q, w.first, w.second, 0f, star, arch)
            }
        }
        return Five(true, 0f, true, false, minOf(11f, iw / lead), minOf(9f, col / name), minOf(11f, col / time), 0f, 3, 3, 0f, 9f, false)
    }

    private fun tall(r: Room, name: Float): Five {
        val iw = r.w - 2 * PAD; val ih = r.h - 2 * edge(r.h); val time = lines.maxOf { r.em(bare(it.slot.adhan)) } * BOLD
        val day = r.em(day()); val brief = r.em(day(true)); val lead = r.em(lead().replace("%s", digits)) * BOLD
        val all = listOf(true to true, false to true, false to false)
        val said = lines.any { it.with != null || !it.slot.jumuah && it.slot.iqamahs.isNotEmpty() }
        // a time on its own doesn't say it's the iqamah, so having room for the word, and for every khutbah, comes before larger letters
        for (want in if (said) 0..2 else 2..2) for ((sun, head) in if (want < 2) all.take(1) else all) for (s in sizes(1.35f * r.scale, if (want < 2) r.scale else if (head) .85f * minOf(1f, r.scale) else .6f)) {
            val n = 15.5f * s; val star = minOf(13 * s, 18f); val room = iw - 16 - star - 7 - name * n - 8 - time * 16.5f * s; if (room < 0) continue
            val d = if (head) minOf(13.5f * s, iw / brief) else 0f; val c = minOf(16 * s, iw / lead)
            if (5 * (r.line * n + 4) + (if (sun) r.line * 12.5f * s + 3 else 0f) + (if (head) r.line * d + 5 else 0f) + r.line * c + 6 > ih) continue
            val q = 12.5f * s
            fun how(l: List<Line>) = (0..2).firstOrNull { h -> l.all { r.em(iqamah(it, h)) * q + 10 <= room } } ?: 3
            val plain = how(lines.filter { !it.slot.jumuah }); val khutbah = how(lines.filter { it.slot.jumuah }); if (want < 2 && plain > 0 || want == 0 && khutbah > 1) continue
            return Five(false, d, day * d > iw, false, c, n, 16.5f * s, q, plain, khutbah, if (sun) 12.5f * s else 0f, star, false)
        }
        return Five(false, 0f, true, false, minOf(10f, iw / lead), 9f, 9f, 0f, 3, 3, 0f, 8f, false)
    }

    /** The room a widget has, in dp. [scale] is the phone's own text size. [line] is how tall a line of names is and [em] how wide a phrase is, both as a part of the size it's set in. */
    class Room(val w: Float, val h: Float, val scale: Float = 1f, val line: Float = 1.2f, val em: (String) -> Float = { it.length * .52f })

    /** Text sizes in dp, and 0 for what there's no room for. */
    class Small(/** All on one line. */ val flat: Boolean, val now: Float, /** Without AM or PM. */ val short: Boolean, val count: Float, /** The countdown says what it's to. */ val named: Boolean, val left: Float, val plan: Float)
    class Five(/** Side by side. */ val wide: Boolean, val day: Float, val short: Boolean, /** The date and the countdown share a line. */ val one: Boolean, val count: Float, val name: Float, val time: Float, val more: Float,
        /** How much of the iqamah is said, and of the khutbahs. 3 is none. */ val iqamah: Int, val khutbah: Int, val sun: Float, val star: Float, val arch: Boolean)

    companion object {
        const val PAD = 12f; const val GAP = 4f; private const val BOLD = 1.07f; private const val DIGIT = 1.2f; private const val STAR = 20f
        fun edge(h: Float) = if (h < 72) 4f else if (h < 90) 7f else 11f
        private val KEPT = setOf("mosque", "home", "late")

        /** [slots] must cover yesterday through tomorrow. [resting] is a day without prayer: the times stay, and nothing is marked. Pure: same inputs, same answer. */
        fun of(at: Long, slots: List<Slot>, recs: Map<String, Rec>, zone: ZoneId, shift: Int = 0, resting: Boolean = false, /** Whether the last third of the night is pointed out. */ night: Boolean = true, still: Boolean = false): Glance {
            fun prayed(s: Slot) = !resting && recs[s.key]?.let { it.doneAt != null && it.how in KEPT } == true
            fun with(s: Slot) = if (!resting && recs[s.key]?.let { it.plan == Plan.LATER && it.doneAt == null } == true) Road.with(s.prayer) else null
            val day = (slots.lastOrNull { it.adhan <= at } ?: slots.first()).date; val five = slots.filter { it.date == day }
            val on = five.firstOrNull { at >= it.adhan && at < it.ends }; val waiting = five.firstOrNull { it.ends <= at && on != null && with(it) == on.prayer }
            val lines = five.map { Line(it, if (it === on || it === waiting) State.NOW else if (it.ends <= at) State.PAST else State.AHEAD, prayed(it), with(it)) }
            // one already prayed together with the one before it isn't what's next
            val ahead = slots.filter { it.adhan > at }; val next = ahead.firstOrNull { !prayed(it) } ?: ahead.first()
            val date = Instant.ofEpochMilli(at).atZone(zone).toLocalDate(); val sunset = slots.firstOrNull { it.date == date && it.prayer == Prayer.MAGHRIB }?.adhan ?: Long.MAX_VALUE
            val fajr = five[4].ends; val third = five[3].adhan + (fajr - five[3].adhan) * 2 / 3
            val turns = ahead.map { it.adhan } + five[0].ends + Timetable.at(date.plusDays(1), java.time.LocalTime.MIDNIGHT, zone) + (if (night) listOf(third) else emptyList()) + five.filter { it.jumuah }.flatMap { it.iqamahs }
            return Glance(at, zone, date, Hijri.of(if (at >= sunset) date.plusDays(1) else date, shift), lines, five[0].ends, next, waiting, night && at >= third && at < fajr, turns.filter { it > at }.min(), still, resting)
        }

        /** A made up afternoon, for the widget picker. */
        fun sample(zone: ZoneId, date: LocalDate, shift: Int = 0): Glance {
            fun day(d: LocalDate) = listOf(5 * 60 + 12, 12 * 60 + 20, 15 * 60 + 35, 17 * 60 + 58, 19 * 60 + 20).let { m ->
                fun x(i: Int, more: Int = 0) = d.atStartOfDay(zone).plusMinutes((m[i] + more).toLong()).toInstant().toEpochMilli()
                val gap = listOf(23, 25, 20, 7, 25)
                Prayer.entries.mapIndexed { i, p -> Slot(d, p, x(i), listOf(x(i, gap[i])), when (i) { 0 -> x(0, 84); 4 -> x(0, 24 * 60); else -> x(i + 1) }) } }
            val all = (-1L..1L).flatMap { day(date.plusDays(it)) }; val done = Rec(doneAt = 1, how = "mosque")
            return of(all[7].adhan + 40 * MIN, all, mapOf(all[5].key to done, all[6].key to done), zone, shift, still = true)
        }
    }
}
