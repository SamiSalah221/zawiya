import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.samisalah.zawiya.core.Guide
import com.samisalah.zawiya.core.GuideText
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.App
import com.samisalah.zawiya.ui.GuideFigure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import android.app.Activity
import java.io.File

/** The moving pictures of the guide, on a phone: they draw, they stop by themselves, and they can be stopped and played again. */
class MotionTest : Phone() {
    private val W = 480; private val H = 412
    private fun lay(v: View) { v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); v.layout(0, 0, W, H) }
    private fun button(v: GuideFigure) = (0 until v.childCount).map { v.getChildAt(it) }.first { it is ImageView }

    /** Five moments of each, one row a step. */
    private fun strip(name: String, steps: List<String>, woman: Boolean, sitting: Boolean = false) {
        val b = Bitmap.createBitmap(W * 5, H * steps.size, Bitmap.Config.ARGB_8888); val g = Canvas(b); g.drawColor(0xFF1B2145.toInt())
        for ((r, id) in steps.withIndex()) { val v = GuideFigure(App.app, id, woman, sitting); lay(v)
            for (i in 0..4) { v.held = if (i == 4) v.clip.rest else v.clip.secs * (i + .6f) / 4.4f; g.save(); g.translate((i * W).toFloat(), (r * H).toFloat()); v.draw(g); g.restore() } }
        val f = File("build/shots/$name.png"); f.parentFile.mkdirs(); f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun wuduMoves() { strip("motion_wudu", listOf("hands", "mouth", "face", "arms", "head", "feet"), false); strip("motion_wudu_woman", listOf("mouth", "face"), true) }
    @Test fun prayerMoves() { for (w in listOf(false, true)) strip("motion_prayer" + if (w) "_woman" else "", listOf("p-open", "p-hands", "p-ruku", "p-rise", "p-sujud", "p-between", "p-second", "p-tashahhud", "p-salam"), w) }
    @Test fun inArabic() { App.app.speak(Lang.AR); strip("motion_ar", listOf("arms", "feet", "p-salam"), false) }

    @Test fun nothingBreaksAtAnyMoment() {
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); val g = Canvas(b)
        for (id in GuideText.steps.keys + Guide.WHOLE_WUDU) for (w in listOf(false, true)) { val v = GuideFigure(App.app, id, w); lay(v); for (i in 0..12) { v.held = v.clip.secs * i / 12; v.draw(g) } }
    }

    @Test fun itStopsByItself() {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get(); val v = GuideFigure(a, "p-ruku", false)
        a.setContentView(FrameLayout(a).apply { addView(v, 480, 412) }); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); lay(v)
        v.play(); assertTrue(v.playing); assertEquals("Stop the picture", button(v).contentDescription)
        val g = Canvas(Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888))
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(4)); v.draw(g); assertTrue("still going", v.playing)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(9)); v.draw(g); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("it rests after two times", false, v.playing); assertEquals("Show it again", button(v).contentDescription)
        button(v).performClick(); assertTrue("and plays again", v.playing); button(v).performClick(); assertEquals("or stops", false, v.playing)
    }

    @Test fun whatDoesNotMoveHasNoButton() { val v = GuideFigure(App.app, "p-fatihah", false); assertEquals(1, v.childCount) }
}
