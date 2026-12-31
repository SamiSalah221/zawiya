import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.SetupSkies
import com.samisalah.zawiya.core.Step
import com.samisalah.zawiya.core.widgetSky

/** The day that passes during setup, and the words on it and on the widgets. */
fun setupSkyRules() {
    val line = listOf(Step.HELLO, Step.LEVEL, Step.PLACE, Step.TIMES, Step.FIRM, Step.WHY, Step.HELD, Step.SWITCHON, Step.ALERTS, Step.AWAKE, Step.TRY, Step.READY)
    val parts = line.map { Hours.all.indexOf(SetupSkies.hour(it)) }
    eq(parts, parts.sorted(), "the day never goes backwards"); eq(parts.distinct(), listOf(0, 1, 2, 3, 4), "and every prayer has its turn")
    eq(SetupSkies.hour(Step.HELLO), Hours.FAJR, "it starts at Fajr"); eq(SetupSkies.hour(Step.READY), Hours.ISHA, "and ready is at Isha")
    fun read(c: Int, bg: Int, what: String) { n++; check(Colors.contrast(c, bg) >= 4.5) { "$what: ${"%.2f".format(Colors.contrast(c, bg))} to 1" } }
    for (h in Hours.all) {
        read(h.onSky, h.skyTop, "setup, words on the ${h.id} sky"); read(h.onSky, SetupSkies.foot(h), "setup, words on the ${h.id} ground")
        val w = widgetSky(h)
        for ((under, bg) in listOf("widget" to w.bg, "tile" to w.panel)) for ((what, c) in listOf("words" to w.text, "soft words" to w.soft, "gold words" to w.gold)) read(c, bg, "${h.id} $what on the $under")
        read(w.onNow, w.now, "${h.id}, words on the filled prayer")
    }
}
