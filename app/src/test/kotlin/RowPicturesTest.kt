import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.ui.ItemRow
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.Pic
import com.samisalah.zawiya.ui.SwitchView
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** Every switch and every row that can be tapped has a picture of its own, on every page behind the four tabs. */
class RowPicturesTest : Phone() {
    /** Rows that have none, and why. */
    private val without = mapOf("language" to "the languages are one list, and the row that opens it has the picture")

    /** Lists of things of one kind, which share their picture on that page. */
    private val alike = setOf("masjid" to Pic.MASJID, "calendars" to Pic.CALENDAR, "closed" to Pic.WEB, "semester" to Pic.TERM, "try" to Pic.ADHAN, "clean" to Pic.CALENDAR,
        "lock-ins" to Pic.GYM, "lock-ins" to Pic.PIN, "lock-ins" to Pic.BACK, "lock-ins" to Pic.KLASS)

    private fun all(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())

    /** Enough of a life that the lists on the pages have something in them. */
    private fun ready() {
        App.prefs.lat = ICC.lat; App.prefs.lng = ICC.lng; App.prefs.level = 4; App.prefs.setup = "done"; App.prefs.masajid = listOf(ICC); Engine.timesChanged()
        App.prefs.sites = setOf("example.com"); App.prefs.quietOn = true; App.prefs.standOn = true; App.prefs.fajrOwn = true; App.prefs.momentsOn = true
    }

    /** A word broken across two lines. */
    private fun cut(t: TextView): Boolean {
        val l = t.layout ?: return false; val s = l.text
        return (0 until l.lineCount - 1).any { val end = l.getLineEnd(it); end in 1 until s.length && !s[end - 1].isWhitespace() && !s[end].isWhitespace() && s[end - 1] != '-' && s[end - 1] != '/' && s[end - 1] != '.' }
    }

    private fun walk(shot: String?) {
        ready()
        val bare = ArrayList<String>(); val broken = ArrayList<String>(); val twice = ArrayList<String>()
        val pages = listOf<Pair<String, String?>>(MainActivity.DAY to null, MainActivity.ZAWIYA to null, MainActivity.PHONE to null, MainActivity.APPS to null) +
            Doors.rooms.map { MainActivity.APPS to it.id }
        for ((tab, room) in pages) {
            val a = main(tab); val name = room ?: tab
            if (room != null) { a.into(room); if (a.top != room) { a.finish(); continue } }
            if (shot != null && room != null) shot(a, "rows_${shot}_$room", 2.5f)
            val views = all(a.window.decorView); val seen = HashSet<Pic>()
            for (v in views) {
                if (v is SwitchView && (v.parent as? ItemRow)?.pictured != true) bare.add("$name: a switch, ${texts(v.parent as View)}")
                if (v !is ItemRow) continue
                val inside = all(v)
                if (v.isClickable && !v.pictured && name !in without) bare.add("$name: ${inside.filterIsInstance<TextView>().joinToString(" | ") { it.text }}")
                val pic = inside.firstNotNullOfOrNull { it.tag as? Pic }
                if (pic != null && !seen.add(pic) && name to pic !in alike) twice.add("$name: $pic")
                for (t in inside.filterIsInstance<TextView>()) if (cut(t)) broken.add("$name: ${t.text}")
            }
            a.finish()
        }
        assertTrue("with no picture: $bare", bare.isEmpty())
        assertTrue("one picture twice: $twice", twice.isEmpty())
        assertTrue("a word is cut: $broken", broken.isEmpty())
    }

    @Test fun everyRowHasItsPicture() = walk("en")
    @Test @Config(fontScale = 1.3f) fun withLargerText() = walk(null)
    @Test @Config(fontScale = 2f) fun withTheLargestText() = walk("big")
    @Test fun inArabic() { App.app.speak(Lang.AR); walk("ar") }
}
