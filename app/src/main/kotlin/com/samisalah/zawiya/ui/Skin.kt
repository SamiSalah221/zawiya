package com.samisalah.zawiya.ui

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Palette
import com.samisalah.zawiya.core.Shut
import com.samisalah.zawiya.guard.Engine
import java.time.Instant

/** What are this page’s colors right now. */
object Skin {
    /** Night and gold, as the app has always looked. Setup, the guide and the widgets still ask for it by name. */
    val OLD = Ink(0xFF1B2145.toInt(), 0xFF262D5C.toInt(), WHITE, 0xFFC9D1EE.toInt(), 0xFF353E70.toInt(), 0xFF8E9BE0.toInt(), 0xFFFFD98A.toInt(), INK, 0xFFFFD98A.toInt())
    val LIGHT = Colors.LIGHT.ink()
    val DARK = Colors.DARK.ink()
    /** The closed phone and the screens that belong with it, by day and by night. */
    val SHUT_DAY = Colors.SHUT_DAY.ink()
    val SHUT_NIGHT = Colors.SHUT_NIGHT.ink()

    /** The closed phone’s colors at [at]. The Look setting counts here too. */
    fun shut(at: Long = App.now()): Ink = if (runCatching { dark(at) }.getOrDefault(false)) SHUT_NIGHT else SHUT_DAY

    private fun Shut.ink() = Ink(floor, tile, words, soft, line, edge, warm, onWarm, warm, warn)

    /** What [Night] answers with. MainActivity settles it at the start of each draw, so one screen never mixes two. */
    var now: Ink = OLD

    private fun Palette.ink() = Ink(bg, panel, text, soft, line, edge, accent, onAccent, gold, warn)

    /** True from Maghrib to sunrise by the app’s own times, unless they picked one look. */
    fun dark(at: Long = App.now()): Boolean = Colors.dark(App.prefs.look) {
        // before the app knows where it is, or when the times can’t be worked out, the clock decides
        val day = if (App.prefs.placed) runCatching { Engine.shape(Engine.date(at)) }.getOrNull() else null
        Colors.dark(at, day?.sunrise, day?.slots?.getOrNull(3)?.adhan, Instant.ofEpochMilli(at).atZone(Engine.zone).hour)
    }

    /** The colors for the pages inside the app. */
    fun inside(): Ink = if (dark()) DARK else LIGHT
}
