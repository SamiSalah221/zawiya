package com.samisalah.zawiya.ui

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Palette
import com.samisalah.zawiya.core.Shut
import com.samisalah.zawiya.guard.Engine
import java.time.Instant

/** What are this page’s colors right now. */
object Skin {
    val LIGHT = Colors.LIGHT.ink()
    val DARK = Colors.DARK.ink()
    /** The closed phone and the screens that belong with it, by day and by night. */
    val SHUT_DAY = Colors.SHUT_DAY.ink()
    val SHUT_NIGHT = Colors.SHUT_NIGHT.ink()

    /**
     * The closed phone’s colors at [at]: those of the prayer whose time is in. A screen about one prayer takes that prayer’s instead.
     * The guide and setup still go by the Look setting, with [SHUT_DAY] and [SHUT_NIGHT].
     */
    fun shut(at: Long = App.now()): Ink = of((runCatching { hour(at) }.getOrNull() ?: Hours.ISHA).inside)

    private fun Shut.ink() = Ink(floor, tile, words, soft, line, edge, warm, onWarm, warm, warn)

    /** What [Night] answers with. MainActivity settles it at the start of each draw, so one screen never mixes two. */
    var now: Ink = LIGHT

    private fun Palette.ink() = Ink(bg, panel, text, soft, line, edge, accent, onAccent, gold, warn)

    private val made = HashMap<Palette, Ink>()
    /** One Ink for each palette, so a page can tell by identity that its colors changed. */
    fun of(p: Palette): Ink = made.getOrPut(p) { p.ink() }

    /** The prayer whose time it is at [at]. Without a place, or when the times can’t be worked out, the clock decides. */
    fun hour(at: Long = App.now()): Hour {
        val adhans = if (App.prefs.placed) runCatching { Engine.slots(Engine.date(at)).map { it.adhan } }.getOrNull() else null
        return Hours.at(at, adhans, Instant.ofEpochMilli(at).atZone(Engine.zone).hour)
    }

    /** The colors for a page inside the app: the place’s own where [room] has one, and else those of the prayer whose time is in. */
    fun inside(room: String?, at: Long = App.now()): Ink = of(Hours.place(room) ?: hour(at).inside)

    /** True from Maghrib to sunrise by the app’s own times, unless they picked one look. */
    fun dark(at: Long = App.now()): Boolean = Colors.dark(App.prefs.look) {
        // before the app knows where it is, or when the times can’t be worked out, the clock decides
        val day = if (App.prefs.placed) runCatching { Engine.shape(Engine.date(at)) }.getOrNull() else null
        Colors.dark(at, day?.sunrise, day?.slots?.getOrNull(3)?.adhan, Instant.ofEpochMilli(at).atZone(Engine.zone).hour)
    }

    /** Light or dark by the Look setting, for setup and the widget colors page. */
    fun plain(): Ink = if (dark()) DARK else LIGHT
}
