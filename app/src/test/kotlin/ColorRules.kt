import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Palette
import com.samisalah.zawiya.core.Role

/** Every pair of words and background, measured. And when the dark look is on. */
fun colorRules() {
    fun measure(name: String, p: Palette) {
        fun atLeast(c: Int, bg: Int, need: Double, what: String) { n++; check(Colors.contrast(c, bg) >= need) { "$name, $what: ${"%.2f".format(Colors.contrast(c, bg))} to 1, and it needs $need" } }
        for ((under, bg) in listOf("page" to p.bg, "card" to p.panel)) {
            for ((what, c) in listOf("words" to p.text, "soft words" to p.soft, "gold words" to p.gold, "warning words" to p.warn, "accent words" to p.accent)) atLeast(c, bg, 4.5, "$what on the $under")
            atLeast(p.edge, bg, 3.0, "a button’s edge on the $under")
        }
        atLeast(p.onAccent, p.accent, 4.5, "words on a button")
        // the second line on a strong button is a little faint
        atLeast((p.onAccent and 0x00FFFFFF) or 0xD9000000.toInt(), p.accent, 4.5, "small words on a button")
        // the short message at the bottom turns the page’s two colors around
        atLeast(p.bg, p.text, 4.5, "words in the message at the bottom")
    }
    measure("light", Colors.LIGHT); measure("dark", Colors.DARK)

    // the pages behind the three doors: the name and its line on the wall, the words on a tile, and on the folded line
    fun read(c: Int, bg: Int, what: String) { n++; check(Colors.contrast(c, bg) >= 4.5) { "$what: ${"%.2f".format(Colors.contrast(c, bg))} to 1" } }
    for ((look, y) in listOf("light" to Colors.YARD_DAY, "dark" to Colors.YARD_NIGHT)) {
        read(y.words, y.wall, "$look, the door’s name on its wall"); read(y.soft, y.wall, "$look, the line under it")
        read(Colors.ON_FLOOR, y.floor, "$look, a tile’s name"); read(Colors.TILE_SOFT, y.floor, "$look, what’s next on a tile")
    }
    for ((what, c) in listOf("words" to Colors.LIGHT.text, "soft words" to Colors.LIGHT.soft, "gold words" to Colors.LIGHT.gold)) read(c, Colors.FIND_BOX, "light, $what on the folded line")

    // the closed phone, by day and by night: the words on the floor and on a tile, the buttons, and the strip of wall
    for ((look, s) in listOf("day" to Colors.SHUT_DAY, "night" to Colors.SHUT_NIGHT)) {
        for ((under, bg) in listOf("floor" to s.floor, "tile" to s.tile)) {
            for ((what, c) in listOf("words" to s.words, "soft words" to s.soft, "warm words" to s.warm, "warning words" to s.warn)) read(c, bg, "closed by $look, $what on the $under")
            n++; check(Colors.contrast(s.edge, bg) >= 3.0) { "closed by $look, a button’s edge on the $under: ${"%.2f".format(Colors.contrast(s.edge, bg))} to 1" }
        }
        read(s.onWarm, s.warm, "closed by $look, words on the main button")
        read((s.onWarm and 0x00FFFFFF) or 0xD9000000.toInt(), s.warm, "closed by $look, small words on the main button")
        // the part of the main button that has been held
        read(s.onWarm, Colors.over((s.floor and 0x00FFFFFF) or 0x59000000, s.warm), "closed by $look, words on a button half held")
        n++; check(Colors.contrast(s.warm, s.floor) >= 3.0) { "closed by $look, the main button on the floor" }
        read(s.onWall, s.wall, "closed by $look, words on the wall")
    }

    // the widgets. See through is read over a white wallpaper too, which is the hardest one
    for ((look, w) in listOf("light" to Colors.WIDGET_LIGHT, "dark" to Colors.WIDGET_DARK, "see through on white" to Colors.WIDGET_CLEAR, "see through on black" to Colors.WIDGET_CLEAR)) {
        val wall = if (look.endsWith("black")) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        val bg = Colors.over(w.bg, wall); val panel = Colors.over(w.panel, bg)
        for ((under, b) in listOf("widget" to bg, "tile" to panel)) for ((what, c) in listOf("words" to w.text, "soft words" to w.soft, "what has passed" to w.quiet, "gold words" to w.gold)) read(c, b, "$look, $what on the $under")
        read(w.onNow, w.now, "$look, words on the filled prayer")
        n++; check(Colors.contrast(w.star, bg) >= 3.0) { "$look, the star" }
    }

    // the person in the guide: every part three to one against the ground behind them, itself or by its edge
    for (ground in listOf(Colors.SHUT_DAY.tile, Colors.SHUT_NIGHT.tile)) for (r in Role.entries) {
        val c = Colors.figureEdge(r) ?: Colors.figure(r)
        n++; check(Colors.contrast(c, ground) >= 3.0) { "the figure’s $r: ${"%.2f".format(Colors.contrast(c, ground))} to 1" }
    }

    eq(Math.round(Colors.contrast(0xFF000000.toInt(), 0xFFFFFFFF.toInt())), 21L, "black on white")
    eq(Math.round(Colors.contrast(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt())), 1L, "white on white")
    eq(Colors.over(0x80000000.toInt(), 0xFFFFFFFF.toInt()), 0xFF7F7F7F.toInt(), "half black over white")

    // sunrise at 7, Maghrib at 17
    fun dark(h: Int) = Colors.dark(h.toLong(), 7L, 17L, h)
    eq(listOf(2, 6, 7, 12, 16, 17, 23).map(::dark), listOf(true, true, false, false, false, true, true), "dark from Maghrib to sunrise")
    // no times: the clock
    eq(listOf(5, 6, 17, 18).map { Colors.dark(0L, null, null, it) }, listOf(true, false, false, true), "dark from 18:00 to 6:00 without times")
    eq(Colors.dark(0L, 10L, 10L, 12), false, "times that make no sense go by the clock")
    eq(Colors.dark("light") { true }, false, "set to light"); eq(Colors.dark("dark") { false }, true, "set to dark"); eq(Colors.dark("sun") { true }, true, "going by the sun")
}
