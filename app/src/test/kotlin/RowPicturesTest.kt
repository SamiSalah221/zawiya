import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.ui.APP_ICON
import com.samisalah.zawiya.ui.ItemRow
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.Pic
import com.samisalah.zawiya.ui.PicRow
import com.samisalah.zawiya.ui.PlainButton
import com.samisalah.zawiya.ui.SkyArt
import com.samisalah.zawiya.ui.SwitchView
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

private const val SMALL = "w320dp-h640dp-notlong-320dpi"

/**
 * Every switch, every settings row, every picture row and everything else that stands as a row and can be tapped has a picture, on
 * every page behind the four tabs, and no word in a row is broken in two. A picture is one of the app’s own, an app’s icon, or art the
 * app draws itself (a sky, a figure, a place). A line icon is not one.
 */
class RowPicturesTest : Phone() {
    /** Pages whose rows have none, and why. */
    private val without = mapOf("language" to "the languages are one list, and the row that opens it has the picture")

    /**
     * What can be tapped and is no row to choose from. Links in a line of words and pills are plain text, so they aren’t looked at.
     * A button is one action on one line, Save, Cancel, Close and their like: anything with a line under its name is a picture row.
     */
    private fun exempt(v: View): Boolean = v is PlainButton ||
        v.tag == "find" || // the search field
        v.tag == "day-pick" || // picking a date, like the pills beside it
        all(v).any { it.javaClass.simpleName == "TickView" } // a tick row, whose tick is its mark

    /** The classes that draw a picture of their own. */
    private val art = setOf("PicArt", "PicTile", "SkyPic", "PrayerArch", "GuideFigure", "FruitBall", "ArchDoor", "SpotView", "NightsView")

    /** Things of one kind, which share their picture on that page. */
    private val alike = setOf("masjid" to Pic.MASJID, "calendars" to Pic.CALENDAR, "closed" to Pic.WEB, "semester" to Pic.TERM, "try" to Pic.ADHAN, "clean" to Pic.CALENDAR,
        "lock-ins" to Pic.GYM, "lock-ins" to Pic.PIN, "lock-ins" to Pic.BACK, "lock-ins" to Pic.KLASS,
        "addons" to Pic.MAKEUP, // the switch for make ups and the row that opens them
        "more" to Pic.BEADS, "more" to Pic.CALENDAR) // adhkar and those after prayer, the calendars and sending to one

    private fun all(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())

    private fun hasPicture(v: View) = all(v).any { it.tag is Pic || it.tag == APP_ICON || it.javaClass.simpleName in art || it.background is SkyArt }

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
        val shut = ArrayList<String>(); val bare = ArrayList<String>(); val broken = ArrayList<String>(); val twice = ArrayList<String>()
        val pages = listOf<Pair<String, String?>>(MainActivity.DAY to null, MainActivity.ZAWIYA to null, MainActivity.PHONE to null, MainActivity.APPS to null) +
            Doors.rooms.map { MainActivity.APPS to it.id }
        var seenRows = 0
        for ((tab, room) in pages) {
            val a = main(tab); val name = room ?: tab
            if (room != null) { a.into(room); if (a.top != room) { shut.add(room); a.finish(); continue } }
            if (shot != null && room != null) shot(a, "rows_${shot}_$room", 2.5f)
            val wide = a.resources.displayMetrics.widthPixels * 3 / 5
            val seen = HashSet<Pic>()
            for (v in all(a.window.decorView)) {
                if (v is SwitchView && (v.parent as? ItemRow)?.let(::hasPicture) != true) bare.add("$name: a switch, ${texts(v.parent as View)}")
                val row = v is ItemRow || v is PicRow || v is ViewGroup && v.isClickable && v.hasOnClickListeners() && v.width >= wide
                if (!row || !v.isShown) continue
                seenRows++
                val inside = all(v)
                // a tappable part of a row may have its picture beside it
                val beside = v !is ItemRow && (v.parent as? android.widget.LinearLayout)?.let { it.orientation == android.widget.LinearLayout.HORIZONTAL && hasPicture(it) } == true
                if (name !in without && !exempt(v) && !hasPicture(v) && !beside && texts(v).isNotEmpty()) bare.add("$name: ${texts(v).take(3)}")
                if (v is ItemRow) inside.firstNotNullOfOrNull { it.tag as? Pic }?.let { pic -> if (!seen.add(pic) && name to pic !in alike) twice.add("$name: $pic") }
                if (v is ItemRow || v is PicRow) for (t in inside.filterIsInstance<TextView>()) if (cut(t)) broken.add("$name: ${t.text}")
            }
            a.finish()
        }
        assertTrue("pages that didn’t open: $shut", shut.isEmpty())
        assertTrue("only $seenRows rows found", seenRows > 60)
        assertTrue("with no picture: $bare", bare.isEmpty())
        assertTrue("one picture twice: $twice", twice.isEmpty())
        assertTrue("a word is cut: $broken", broken.isEmpty())
    }

    /** The wide picture on a page with little on it never pushes the first thing to tap off a small phone. */
    @Test @Config(qualifiers = SMALL) fun theWidePictureLeavesTheButtonInSight() {
        ready(); App.prefs.standOn = false
        for (room in listOf("strict", "lights", "data", "updates", "stand")) {
            val a = main(MainActivity.APPS); a.into(room)
            val views = all(a.window.decorView)
            assertTrue("$room has no wide picture", views.any { it.javaClass.simpleName == "PicTile" && it.width == a.resources.displayMetrics.widthPixels })
            val first = views.first { it is PicRow || it is PlainButton || it is ItemRow }
            val at = IntArray(2); first.getLocationInWindow(at)
            assertTrue("$room: the first thing to tap starts at ${at[1]}", at[1] + first.height <= a.resources.displayMetrics.heightPixels)
            a.finish()
        }
    }

    /**
     * Every page is laid out right the first time, as a person sees it. A picture of a page lays it out once more, which hid a wide
     * picture that stopped short of the edge on every page long enough to scroll.
     */
    private fun settled() {
        ready(); App.prefs.standOn = false
        val moved = ArrayList<String>(); var looked = 0
        val pages = listOf<Pair<String, String?>>(MainActivity.DAY to null, MainActivity.ZAWIYA to null, MainActivity.PHONE to null, MainActivity.APPS to null) + Doors.rooms.map { MainActivity.APPS to it.id }
        for ((tab, room) in pages) {
            val a = main(tab); if (room != null) a.into(room)
            val top = a.window.decorView; val views = all(top).filter { it.isShown }
            fun at() = views.map { v -> IntArray(2).also { v.getLocationInWindow(it) }.let { Triple(it[0], v.width, v.height) } }
            val once = at()
            all(top).forEach { it.forceLayout() }
            top.measure(View.MeasureSpec.makeMeasureSpec(top.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(top.height, View.MeasureSpec.EXACTLY)); top.layout(0, 0, top.width, top.height)
            val twice = at(); looked += views.size
            val dot = a.resources.displayMetrics.density // rounding can move a line of letters by less than a point, which nobody sees
            fun far(x: Triple<Int, Int, Int>, y: Triple<Int, Int, Int>) = maxOf(Math.abs(x.first - y.first), Math.abs(x.second - y.second), Math.abs(x.third - y.third)) > dot
            views.indices.filter { far(once[it], twice[it]) }.take(3).forEach { moved.add("${room ?: tab}: ${views[it].javaClass.simpleName} ${texts(views[it]).take(1)} from ${once[it]} to ${twice[it]}") }
            a.finish()
        }
        assertTrue("only $looked things looked at", looked > 800)
        assertTrue("moved when laid out again: $moved", moved.isEmpty())
    }

    /** What scrolls up stops under the clock, and never runs behind it. */
    @Test fun nothingRunsBehindTheClock() {
        ready(); val high = 120; var scrolled = 0
        for ((tab, room) in listOf(MainActivity.DAY to null, MainActivity.ZAWIYA to null, MainActivity.PHONE to null, MainActivity.APPS to null, MainActivity.APPS to "try", MainActivity.APPS to "adhan")) {
            val a = main(tab); if (room != null) a.into(room)
            val top = a.window.decorView; val scroll = all(top).first { it is android.widget.ScrollView && it.isShown }
            (scroll.parent.parent as View).dispatchApplyWindowInsets(android.view.WindowInsets.Builder().setInsets(android.view.WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, high, 0, 0)).build())
            settle(); assertTrue("${room ?: tab} starts at ${(scroll.parent as View).top}, not under the clock", (scroll.parent as View).top == high)
            scroll.scrollTo(0, 500); settle()
            if (scroll.scrollY == 0) { a.finish(); continue } // short enough to fit
            scrolled++
            val b = android.graphics.Bitmap.createBitmap(top.width, high, android.graphics.Bitmap.Config.ARGB_8888); top.draw(android.graphics.Canvas(b))
            val seen = HashSet<Int>(); for (y in 0 until high step 3) for (x in 0 until b.width step 3) seen.add(b.getPixel(x, y))
            assertTrue("${room ?: tab}: ${seen.size} colors behind the clock", seen.size == 1)
            a.finish()
        }
        assertTrue("only $scrolled pages scrolled", scrolled >= 4)
    }

    @Test fun laidOutRightTheFirstTime() = settled()
    @Test @Config(qualifiers = SMALL, fontScale = 1.3f) fun laidOutRightOnASmallPhone() = settled()
    @Test fun laidOutRightInArabic() { App.app.speak(Lang.AR); settled() }

    @Test fun everyRowHasItsPicture() = walk("en")
    @Test @Config(fontScale = 1.3f) fun withLargerText() = walk(null)
    @Test @Config(fontScale = 2f) fun withTheLargestText() = walk("big")
    @Test @Config(qualifiers = SMALL, fontScale = 1.3f) fun onASmallPhoneWithLargerText() = walk("small")
    @Test @Config(qualifiers = SMALL, fontScale = 2f) fun onASmallPhoneWithTheLargestText() = walk("smallbig")
    @Test fun inArabic() { App.app.speak(Lang.AR); walk("ar") }
    @Test @Config(qualifiers = SMALL, fontScale = 2f) fun inArabicOnASmallPhone() { App.app.speak(Lang.AR); walk(null) }
}
