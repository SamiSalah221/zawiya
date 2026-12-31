import android.view.View
import android.view.ViewGroup
import com.samisalah.zawiya.App
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.fail
import org.junit.Test
import org.robolectric.annotation.Config

/** Says what is on the page. Only for finding out, never joined. */
class WideDiagTest : Phone() {
    private fun all(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())
    private fun look(rooms: List<String>) {
        App.prefs.lat = ICC.lat; App.prefs.lng = ICC.lng; App.prefs.level = 4; App.prefs.setup = "done"; App.prefs.masajid = listOf(ICC); Engine.timesChanged()
        App.prefs.sites = setOf("example.com"); App.prefs.quietOn = true; App.prefs.fajrOwn = true; App.prefs.momentsOn = true
        val o = StringBuilder()
        for (r in rooms) {
            val a = main(MainActivity.APPS); a.into(r); val v = all(a.window.decorView)
            o.append("[$r top=${a.top} views=${v.size} screen=${a.resources.displayMetrics.widthPixels}")
            for (x in v) if (x.javaClass.simpleName == "PicTile") o.append(" tile ${x.width}x${x.height} at ${x.left},${x.top} vis=${x.visibility} asked=${x.isLayoutRequested} lp=${x.layoutParams.width}")
            for (x in v) if (x.javaClass.simpleName == "PicRow") o.append(" row ${x.width}x${x.height} asked=${x.isLayoutRequested} up=${(x as android.widget.LinearLayout).orientation}")
            generateSequence(v.first { it.javaClass.simpleName == "PicTile" } as View?) { it.parent as? View }.drop(1).forEach { o.append(" in ${it.javaClass.simpleName} ${it.width}x${it.height} asked=${it.isLayoutRequested}") }
            o.append("]\n"); a.finish()
        }
        fail(o.toString())
    }
    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi") fun inOrder() = look(listOf("strict", "lights", "data", "updates", "stand"))
    @Test @Config(qualifiers = "w320dp-h640dp-notlong-320dpi") fun dataFirst() = look(listOf("data", "strict", "data"))
    @Test fun onABigPhone() = look(listOf("strict", "data", "updates", "stand"))
}
