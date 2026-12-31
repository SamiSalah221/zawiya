import android.view.View
import android.view.ViewGroup
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Test

/** Nothing is lost: from the four tabs, by tapping rows, every page is reached within three taps. */
class ReachTest : Phone() {
    /** Pages that only open by themselves. More in Zawiya has its row only while a level leaves something out. */
    private val byThemselves = Doors.asked + "more"

    /** The rows on the screen that say which page they open. */
    private fun rows(v: View, out: LinkedHashSet<String> = LinkedHashSet()): Set<String> {
        if (v.visibility != View.VISIBLE) return out
        (v.tag as? String)?.let { if (v.isClickable && Doors.of(it) != null) out += it }
        if (v is ViewGroup) (0 until v.childCount).forEach { rows(v.getChildAt(it), out) }
        return out
    }

    /** From a tab, along [path]. */
    private fun walk(a: MainActivity, tab: String, path: List<String>) {
        if (a.sheets.showing) a.sheets.close()
        a.go(tab); settle()
        for (tag in path) { find(a.window.decorView) { it.tag == tag && it.isClickable }!!.performClick(); settle() }
    }

    @Test fun everyPageIsReached() {
        // everything on, so every row is there
        App.prefs.level = 4; App.prefs.momentsOn = true; App.prefs.fridayOn = true; App.prefs.makeUps = true
        // the pages that are a tab themselves
        val found = LinkedHashSet(listOf("whole", "usage", "apps"))
        val a = main()
        for (tab in listOf(MainActivity.DAY, MainActivity.ZAWIYA, MainActivity.PHONE, MainActivity.APPS)) {
            val seen = HashSet<String>(); var paths = listOf(emptyList<String>())
            repeat(3) {
                paths = paths.flatMap { path ->
                    walk(a, tab, path)
                    rows(a.window.decorView).mapNotNull { tag ->
                        walk(a, tab, path)
                        find(a.window.decorView) { it.tag == tag && it.isClickable }?.performClick(); settle()
                        val now = a.top ?: return@mapNotNull null
                        found += Doors.of(now)?.id ?: return@mapNotNull null
                        if (seen.add(now)) path + tag else null
                    }
                }
            }
        }
        assertEquals("no way to these", emptyList<String>(), Doors.rooms.map { it.id }.filter { it !in found && it !in byThemselves })
    }
}
