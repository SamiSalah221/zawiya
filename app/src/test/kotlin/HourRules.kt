import com.samisalah.zawiya.core.Band
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Palette

/** The five parts of the day: their colors, measured, and which one is on when. */
fun hourRules() {
    fun read(words: Int, bg: Int, need: Double, what: String) { n++; check(Colors.contrast(words, bg) >= need) { "$what: ${"%.2f".format(Colors.contrast(words, bg))} to 1, and it needs $need" } }
    fun page(name: String, p: Palette) {
        for ((on, bg) in listOf("page" to p.bg, "panel" to p.panel)) {
            for ((what, w) in listOf("words" to p.text, "soft words" to p.soft, "gold words" to p.gold, "warning words" to p.warn)) read(w, bg, 4.5, "$name, $what on the $on")
            read(p.edge, bg, 3.0, "$name, a button’s edge on the $on")
        }
        read(p.onAccent, p.accent, 4.5, "$name, words on a button")
        read(Hours.CARD_WORDS, Hours.CARD, 7.0, "a card’s name"); read(Hours.CARD_SOFT, Hours.CARD, 4.5, "a card’s quiet line")
    }
    for (h in Hours.all) {
        page(h.id, h.inside)
        read(h.onBand, h.band, 4.5, "${h.id}, its name on its part"); read(h.softBand, h.band, 4.5, "${h.id}, the quiet line on its part")
        read(h.onSky, h.skyTop, 4.5, "${h.id}, words at the top of its sky")
    }
    // the words on an open sky go all the way down to the ground, with the masjid behind some of them
    for (h in Hours.all) for (down in 0..80 step 5) {
        fun at(s: Int) = Math.round((h.skyTop shr s and 255) * (1 - down / 100f) + (h.skyLow shr s and 255) * down / 100f)
        val sky = Colors.over(h.veil, (0xFF shl 24) or (at(16) shl 16) or (at(8) shl 8) or at(0))
        read(h.onSky, sky, 4.5, "${h.id}, words $down hundredths down its sky")
        read(h.onSky, Colors.over(0x66000000 or (h.dome and 0xFFFFFF), sky), 4.5, "${h.id}, words on the masjid, $down down")
    }
    // the prayer's name is written low in its sky and over the ground
    for (h in Hours.all) { read(h.pen, h.skyLow, 4.0, "${h.id}, its name low in the sky"); read(h.pen, h.land, 4.0, "${h.id}, its name over the ground") }
    page("phone", Hours.PHONE); page("library", Hours.LIBRARY); page("tree", Hours.TREE); page("fountain", Hours.FOUNTAIN); page("quran", Hours.QURAN); page("look back", Hours.BACK)
    fun eq(want: Any?, got: Any?, what: String) { n++; check(want == got) { "$what: wanted $want, got $got" } }
    eq(5, Hours.all.map { it.page }.toSet().size, "no two prayers share a color")
    // six bands, five parts, none lost and none twice
    eq(Band.entries.toList(), Hours.all.flatMap(Hours::bands), "every band in one part, in order"); eq(Hours.FAJR, Hours.of(Band.MORNING), "the morning is with Fajr"); eq(Hours.DHUHR, Hours.of("jumuah"), "Jumu’ah is Dhuhr’s")
    val day = listOf(600L, 1230L, 1511L, 1729L, 1843L)
    day.forEachIndexed { i, a -> eq(Hours.all[i], Hours.at(a, day, 0), "it starts at its adhan"); eq(Hours.all[(i + 4) % 5], Hours.at(a - 1, day, 0), "and not a moment before") }
    eq(Hours.ISHA, Hours.at(0, day, 12), "before Fajr it’s still Isha"); eq(Hours.ISHA, Hours.at(9999, day, 12), "and Isha lasts the night")
    eq(Hours.DHUHR, Hours.at(0, null, 13), "with no times, the clock"); eq(Hours.ISHA, Hours.at(0, listOf(5L, 4L, 3L, 2L, 1L), 2), "times out of order don’t count"); for (h in 0..23) { Hours.at(0, null, h); n++ }
    eq(Hours.LIBRARY, Hours.place("library fasting"), "a page inside keeps the place’s color"); eq(Hours.FOUNTAIN, Hours.place("guide wudu"), "learning too"); eq(null, Hours.place("prayers"), "the rest follow the prayer"); eq(null, Hours.place(null), "and so do the tabs")
}
