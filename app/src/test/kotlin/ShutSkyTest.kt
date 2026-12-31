import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.ui.ArchHead
import com.samisalah.zawiya.ui.LockView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The first question on the closed phone under each prayer’s sky, and on Friday, with a picture of each. */
class ShutSkyTest : Phone() {
    private fun first(name: String, id: String) {
        val v = LockView(RuntimeEnvironment.getApplication(), host).also { it.update(Engine.lock() ?: error("not locked at $name"), null, App.now()) }
        assertTrue("$name: the question", (Engine.lock() as Lock.Prayer).gate is Gate.Ask)
        save(v, "sky_$name")
        assertEquals("$name: that prayer’s colors", Hours.of(id).page, (v.background as ColorDrawable).color)
        assertTrue("$name: its sky", find(v) { it is ArchHead } != null)
        // the exit stays on the screen however tall the words are
        val exit = find(v) { it.tag == "exit" }!!
        var y = exit.height; var at: View = exit; while (at !== v) { y += at.top; at = at.parent as ViewGroup }
        assertTrue("$name: the way out", exit.visibility == View.VISIBLE && y <= v.height)
    }

    private fun all(variant: String) {
        val day = Engine.shape(today).slots.map { it.adhan }
        for ((i, p) in Prayer.entries.withIndex()) {
            App.prefs.startedAt = t("2026-12-29T00:00")
            for (x in Prayer.entries) App.store.putPrayer("2026-12-29/${x.id}", Rec())
            for (before in Prayer.entries.take(i)) pray("2026-12-29/${before.id}")
            App.fixedNow = day[i] + 60_000; Engine.tripsChanged()
            first("${p.id}_$variant", p.id)
        }
        App.prefs.startedAt = t("2027-01-01T07:00"); at("2027-01-01T11:55")
        first("friday_$variant", "jumuah")
    }

    @Test fun inEnglish() = all("en")
    @Test fun inArabic() { App.app.speak(Lang.AR); all("ar") }
    @Test fun inUrdu() { App.app.speak(Lang.UR); all("ur") }
    @Test @Config(fontScale = 2f) fun withTheLargestText() = all("large")
    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi", fontScale = 2f) fun onANarrowPhoneWithTheLargestText() = all("narrow")
}
