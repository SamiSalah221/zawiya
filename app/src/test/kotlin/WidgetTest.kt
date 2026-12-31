import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.graphics.RectF
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.ScrollView
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.Glance
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Rec
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Glances
import com.samisalah.zawiya.ui.ARABIC
import com.samisalah.zawiya.ui.FiveWidget
import com.samisalah.zawiya.ui.MainActivity
import com.samisalah.zawiya.ui.NextWidget
import com.samisalah.zawiya.ui.WidgetActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** Everything under [v] that can be seen, the view itself first. */
internal fun seen(v: View): List<View> = if (v.visibility != View.VISIBLE) emptyList() else listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { seen(v.getChildAt(it)) } else emptyList()

/** Words that don't fit where they were put: shortened with dots, wider than their place, or missing part of their height. */
internal fun cut(v: View): List<String> = seen(v).filterIsInstance<TextView>().mapNotNull { x ->
    val l = x.layout; if (l == null || x.text.isEmpty()) return@mapNotNull null
    val w = x.width - x.totalPaddingLeft - x.totalPaddingRight; val h = x.height - x.extendedPaddingTop - x.extendedPaddingBottom
    val wide = (0 until l.lineCount).maxOf { l.getLineMax(it) }; val dots = (0 until l.lineCount).any { l.getEllipsisCount(it) > 0 }
    if (x.maxLines in 1 until l.lineCount || l.height > h + 2 || dots || wide > w + 2) "${x.text.toString().replace("\n", " / ")} (${wide.toInt()} in $w wide, ${l.height} in $h high, ${l.lineCount} of ${x.maxLines} lines)" else null
}

/** Both widgets, drawn the way a home screen draws them, and what opens from them. */
class WidgetTest : Phone() {
    private fun dp(n: Float) = (n * App.app.resources.displayMetrics.density).toInt()

    /** Puts a widget in a place of that size, on a plain bit of sky, and saves a picture. */
    private fun place(r: RemoteViews, s: SizeF, name: String): View {
        val box = FrameLayout(App.app).apply { setBackgroundColor(0xFF7DBDE0.toInt()) }; val v = r.apply(App.app, box); box.addView(v, FrameLayout.LayoutParams(dp(s.width), dp(s.height)))
        val w = dp(s.width); val h = dp(s.height); box.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); box.layout(0, 0, w, h)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); box.draw(Canvas(b)); File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return v
    }
    private fun five(w: Float, h: Float, name: String) = SizeF(w, h).let { place(FiveWidget.view(App.app, listOf(it)), it, name) }
    private fun small(w: Float, h: Float, name: String) = SizeF(w, h).let { place(NextWidget.view(App.app, listOf(it)), it, name) }
    private fun words(v: View) = seen(v).filterIsInstance<TextView>().map { it.text.toString() }.filter { it.isNotEmpty() }

    // up and sideways, from Android's own table of what launchers give
    private val fives = listOf(203f to 220f, 276f to 220f, 349f to 220f, 276f to 337f, 349f to 455f, 412f to 117f, 697f to 117f, 697f to 250f)
    private val smalls = listOf(130f to 102f, 203f to 102f, 276f to 102f, 203f to 220f, 269f to 51f, 554f to 51f)

    @Test fun everySizeInThreeLanguages() {
        at("2026-12-29T16:20"); val bad = ArrayList<String>()
        for (l in listOf(Lang.EN, Lang.AR, Lang.UR, Lang.FA)) {
            App.app.speak(l); Engine.timesChanged(); val side = if (l.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            // side by side or a list, depending on the letters
            for ((w, h) in fives) { val v = five(w, h, "90_five_${l.id}_${w.toInt()}x${h.toInt()}"); cut(v).mapTo(bad) { "five ${w.toInt()}x${h.toInt()} ${l.id}: $it" }; assertEquals(side, v.layoutDirection)
                val all = v.findViewById<ViewGroup>(R.id.five_all); val row = (0 until all.childCount).map(all::getChildAt).filter { it.findViewById<View>(R.id.five_star).visibility == View.VISIBLE }; assertEquals("the two he prayed have a star", 2, row.size)
                if ((all as android.widget.LinearLayout).orientation == android.widget.LinearLayout.HORIZONTAL) assertEquals("Fajr is on the side the language starts from", l.rtl, all.getChildAt(0).left > all.getChildAt(4).left) }
            for ((w, h) in smalls) { val v = small(w, h, "91_small_${l.id}_${w.toInt()}x${h.toInt()}"); cut(v).mapTo(bad) { "small ${w.toInt()}x${h.toInt()} ${l.id}: $it" }; assertEquals(side, v.layoutDirection) }
        }
        assertTrue("nothing is cut\n${bad.joinToString("\n")}", bad.isEmpty())
    }

    /** Where the arch is drawn, in the widget, which can be narrower than the view that holds it. */
    private fun drawn(root: View, v: ImageView): RectF {
        val r = RectF(v.drawable.bounds); v.imageMatrix.mapRect(r); r.offset(v.paddingLeft.toFloat(), v.paddingTop.toFloat()); return r.apply { offset(left(root, v), top(root, v)) }
    }
    private fun left(root: View, v: View): Float = if (v === root) 0f else v.left + left(root, v.parent as View)
    private fun top(root: View, v: View): Float = if (v === root) 0f else v.top + top(root, v.parent as View)

    /** Each arch, its tick and its name on one middle line, the five arches one size on one ground, and the names and times level. */
    private fun level(v: View, what: String) {
        val all = v.findViewById<ViewGroup>(R.id.five_all); val columns = (0 until all.childCount).map(all::getChildAt)
        val arches = columns.map { drawn(v, it.findViewById(R.id.five_sky)) }
        columns.forEachIndexed { i, c ->
            val middle = left(v, c) + c.width / 2f; val a = arches[i]
            for (id in listOf(R.id.five_name, R.id.five_star)) { val x = c.findViewById<View>(id); assertEquals("$what, column $i off center", middle, left(v, x) + x.width / 2f, 1.5f) }
            assertEquals("$what, arch $i off center", middle, a.centerX(), 1.5f)
            val holder = c.findViewById<ImageView>(R.id.five_sky).parent as View
            assertEquals("$what, arch $i off the ground", top(v, holder) + holder.height, a.bottom, 1.5f)
            assertTrue("$what, arch $i is smaller than its room, $a", a.height() >= holder.height - 2 || a.width() >= c.width - 2)
            assertEquals("$what, arch $i is another height", arches[0].height(), a.height(), 1.5f)
            for (id in listOf(R.id.five_name, R.id.five_time)) assertEquals("$what, the words of column $i", top(v, columns[0].findViewById(id)), top(v, c.findViewById(id)), 1.5f)
        }
    }

    @Test fun theFiveStandLevel() {
        val sizes = listOf(276f to 117f, 349f to 220f, 412f to 117f); val plain = HashMap<String, Float>()
        fun each(name: String, g: () -> Glance, seen: (String, Float) -> Unit) {
            for ((w, h) in sizes) {
                val s = SizeF(w, h); val v = place(FiveWidget.view(App.app, listOf(s), g()), s, "90_${name}_${w.toInt()}x${h.toInt()}")
                level(v, "$name ${w.toInt()}x${h.toInt()}"); assertTrue("$name ${w.toInt()}x${h.toInt()}: ${cut(v)}", cut(v).isEmpty())
                seen("${w.toInt()}x${h.toInt()}", drawn(v, v.findViewById<ViewGroup>(R.id.five_all).getChildAt(0).findViewById(R.id.five_sky)).height())
            }
        }
        val langs = listOf(Lang.EN, Lang.AR, Lang.UR)
        for (l in langs) {
            App.app.speak(l); Engine.timesChanged()
            at("2026-12-29T16:20"); each("level_${l.id}", { Glances.now()!! }) { size, tall -> plain["${l.id} $size"] = tall }
            if (l == Lang.EN) assertTrue("the arches on a short wide widget are ${plain["en 412x117"]}", plain.getValue("en 412x117") >= 28 * App.app.resources.displayMetrics.density)
            // one prayer with no iqamah among four that have one
            each("no_iqamah_${l.id}", { without(Glances.now()!!, Prayer.MAGHRIB) }) { _, _ -> }
        }
        // Friday last, since it starts the day over. Where there's height to spare, its khutbahs don't squash the arches
        App.prefs.startedAt = t("2027-01-01T00:00")
        for (l in langs) {
            App.app.speak(l); Engine.timesChanged()
            at("2027-01-01T12:45"); each("friday_three_${l.id}", { Glances.now()!! }) { size, tall -> if (size == "349x220") assertTrue("in ${l.id} the arches are $tall", tall >= 40 * App.app.resources.displayMetrics.density) }
        }
    }

    /** A short widget has room for one khutbah: the one ahead, with how many come after it when that fits on its line, and at the end the last. */
    @Test fun theKhutbahAhead() {
        App.prefs.startedAt = t("2027-01-01T00:00")
        fun said(time: String): List<String> { at("2027-01-01T$time"); return words(place(FiveWidget.view(App.app, listOf(SizeF(412f, 117f)), Glances.now()!!), SizeF(412f, 117f), "90_khutbah_${time.replace(":", "")}")) }
        for ((time, ahead, after) in listOf(Triple("12:00", "12:30", "+2"), Triple("12:30", "1:30", "+1"), Triple("13:45", "2:40", ""), Triple("14:50", "2:40", ""))) {
            val all = said(time); val it = all.single { s -> ahead in s }
            if (after.isEmpty()) assertTrue("$time: $all", all.none { s -> "+" in s }) else assertTrue("$time: $all", after in it || it == ahead)
        }
    }

    private fun without(g: Glance, p: Prayer) = Glance(g.at, g.zone, g.date, g.hijri,
        g.lines.map { if (it.slot.prayer == p) Glance.Line(it.slot.copy(iqamahs = emptyList()), it.state, it.prayed, it.with) else it }, g.sunrise, g.next, g.waiting, g.third, g.until)

    @Test fun whatTheySay() {
        at("2026-12-29T16:20")
        words(small(276f, 102f, "x")).let { assertTrue("$it", "Asr, until 5:29 PM" in it); assertTrue("$it", it.any { s -> s.startsWith("Maghrib in ") }) }
        words(small(130f, 102f, "x")).let { assertTrue("$it", it.any { s -> s.startsWith("Asr, until 5:29") } && "until Maghrib" in it) }
        val v = five(349f, 455f, "x"); words(v).let { assertTrue("$it", it.containsAll(listOf("Tuesday, 20 Rajab 1448", "Fajr", "6:02", "Sunrise", "7:31", "Isha", "6:43", "Iqamah 4:00"))) }; assertTrue(texts(v).any { it == "Asr, 3:11 PM. Until 5:29 PM. Iqamah 4:00" })
        App.store.putPrayer("2026-12-29/dhuhr", Rec()); at("2026-12-29T09:00"); words(small(276f, 102f, "91_morning")).let { assertTrue("$it", "Dhuhr, 12:30 PM" in it) }; five(349f, 220f, "90_morning")
        at("2026-12-30T01:55"); pray("2026-12-29/isha"); words(small(203f, 220f, "91_last_third")).let { assertTrue("$it", "The last third of the night" in it) }; five(349f, 220f, "90_night")
        App.prefs.startedAt = t("2027-01-01T00:00"); at("2027-01-01T12:45"); words(five(276f, 337f, "90_friday_tall")).let { assertTrue("$it", "Jumu’ah" in it && it.any { s -> "12:30, 1:30, 2:40" in s }) }; words(five(349f, 220f, "90_friday")).let { assertTrue("$it", it.any { s -> "1:30" in s && "2:40" in s }) }
    }

    @Test fun onAJourneyAndDaysOff() {
        App.prefs.away = true; App.prefs.lat = 51.5074; App.prefs.lng = -.1278; Engine.timesChanged(); App.store.putPrayer("2026-12-29/dhuhr", Rec(Plan.LATER)); val d = Engine.slots(today)
        App.fixedNow = d[1].adhan + 20 * 60_000; words(five(276f, 337f, "90_later")).let { assertTrue("$it", "With Asr" in it) }; App.fixedNow = d[2].adhan + 20 * 60_000; words(small(276f, 102f, "91_joined")).let { assertTrue("$it", it.any { s -> s.startsWith("Dhuhr and Asr, until ") }) }
        App.prefs.away = false; App.prefs.masajid.first().let { App.prefs.lat = it.lat; App.prefs.lng = it.lng }; Engine.timesChanged(); at("2026-12-29T16:20"); App.prefs.restFrom = App.now() - 1
        val v = five(349f, 220f, "90_rest"); val all = v.findViewById<ViewGroup>(R.id.five_all); assertTrue("the times stay", words(v).contains("3:11")); assertTrue("and nothing is marked", (0 until 5).all { all.getChildAt(it).findViewById<View>(R.id.five_star).visibility != View.VISIBLE }); App.prefs.restFrom = 0
    }

    @Test fun beforeThereIsAPlace() {
        App.app.getSharedPreferences("zawiya", 0).edit().remove("masajid").remove("lat").remove("lng").commit(); Engine.timesChanged()
        for ((v, n) in listOf(small(203f, 102f, "91_ask") to "small", five(276f, 220f, "90_ask") to "five")) assertEquals("the $n one asks, and shows no times", listOf("Open Zawiya to set your place"), words(v))
    }

    @Test fun theyChangeWhenSomethingDoes() {
        at("2026-12-29T16:20"); val m = AppWidgetManager.getInstance(App.app); m.bindAppWidgetIdIfAllowed(71, ComponentName(App.app, FiveWidget::class.java)); m.bindAppWidgetIdIfAllowed(72, ComponentName(App.app, NextWidget::class.java))
        Glances.soon(); settle()
        fun asr() = texts(shadowOf(m).getViewFor(71)).first { it.startsWith("Asr, ") }
        assertFalse(asr(), "Prayed" in asr()); assertTrue(words(shadowOf(m).getViewFor(72)).any { "Asr, until" in it })
        Engine.fix(Engine.slots(today)[2], "home"); settle(); assertTrue(asr(), "Prayed" in asr()); Engine.fix(Engine.slots(today)[2], null); settle(); assertFalse("and it comes off again", "Prayed" in asr())
        val quiet = shadowOf(App.app.getSystemService(AlarmManager::class.java)).scheduledAlarms.filter { it.type == AlarmManager.RTC }; assertEquals("one alarm, that doesn't wake the phone", 1, quiet.size)
        val planned = Engine.planDay(today).entries.map { it.s } + Engine.planDay(today).entries.map { it.e }; val left = quiet[0].triggerAtTime - System.currentTimeMillis(); assertTrue("at Maghrib or before, in ${left / 60_000} min", left in 1 until 70 * 60_000L); assertTrue(planned.isNotEmpty())
        App.app.pick(Lang.AR); settle(); assertEquals("a new language", View.LAYOUT_DIRECTION_RTL, shadowOf(m).getViewFor(71).layoutDirection); App.app.pick(null)
    }

    @Test fun aTapOpensOnThePrayerAndMarksNothing() {
        at("2026-12-29T16:20"); fun open(k: String) = Robolectric.buildActivity(MainActivity::class.java, Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java).putExtra("tab", MainActivity.DAY).putExtra("prayer", k)).setup().get().also { settle() }
        val a = open("2026-12-29/asr"); assertTrue(a.sheets.showing); assertTrue(a.shows("Asr, Dec 29")); assertTrue(a.shows("I prayed it at home")); assertNull(App.store.prayers("2026-12-29")["2026-12-29/asr"]?.doneAt); shot(a, "93_from_widget")
        a.press("I prayed it at home"); assertEquals("home", App.store.prayers("2026-12-29")["2026-12-29/asr"]?.how); assertTrue(open("2026-12-28/isha").shows("Isha, Dec 28")); assertFalse("something that isn't a prayer only opens the day", open("nonsense").sheets.showing); assertFalse(main().sheets.showing)
    }

    @Test fun itsColors() {
        at("2026-12-29T16:20"); val a = Robolectric.buildActivity(WidgetActivity::class.java, Intent(RuntimeEnvironment.getApplication(), WidgetActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 71)).setup().get(); shot(a, "92_look_night")
        a.press("See through"); assertEquals("clear", App.prefs.widgetLook); shot(a, "92_look_clear"); a.press("Like the phone"); assertEquals("phone", App.prefs.widgetLook); shot(a, "92_look_phone"); a.press("Done"); assertTrue(a.isFinishing)
        for (x in listOf("clear", "phone")) { App.prefs.widgetLook = x; five(276f, 337f, "90_$x"); small(203f, 102f, "91_$x") }
    }

    // ---- reading size ----

    private fun arabic(v: View) = seen(v).filterIsInstance<TextView>().filter { it.typeface === ARABIC }

    @Test fun readingSize() {
        val was = main(room = "adhkar morning").let { arabic(it.window.decorView)[0].textSize }; val a = main(MainActivity.APPS); a.press("Reading size"); shot(a, "94_reading", 1.2f); val words = Adhkar.sets.first { it.id == "morning" }.all.first { it.id == "noharm" }.en
        fun step(n: Int) = seen(a.window.decorView).filterIsInstance<TextView>().filter { it.text.toString() == "Largest" }[n].performClick()
        fun meaning() = seen(a.window.decorView).filterIsInstance<TextView>().first { it.text.toString() == words }.textSize
        val before = arabic(a.window.decorView)[0].textSize; val small = meaning(); step(0); settle(); assertEquals(3, App.prefs.arabicStep); assertTrue("the example grows", arabic(a.window.decorView)[0].textSize > before * 1.4f); assertEquals("the meaning stays", small, meaning())
        step(1); settle(); assertEquals(3, App.prefs.meaningStep); assertTrue(meaning() > small * 1.3f); shot(a, "94_reading_largest", 1.6f); val b = main(room = "adhkar morning"); assertTrue("and so do the adhkar", arabic(b.window.decorView)[0].textSize > was * 1.4f); shot(b, "95_largest_adhkar", 2.4f)
    }

    /** The largest Arabic makes the page longer, and everything on it can still be reached. */
    private fun reachable(v: View) {
        val s = seen(v).first { it is ScrollView } as ScrollView; val exit = seen(v).filterIsInstance<TextView>().first { it.text.toString() == "Emergency exit" }
        assertTrue("room to scroll in, ${s.height}", s.height > dp(140f)); assertTrue("the exit is on the screen", exit.height >= dp(48f) && exit.top + (exit.parent as View).top + exit.height <= v.height)
        val words = arabic(v).first(); val button = seen(v).filter { it.isClickable && it.contentDescription?.startsWith("Praying at home") == true }[0]; assertTrue("the buttons come before the Arabic", button.bottom <= words.top); assertTrue("all of it is on the page", words.bottom <= s.getChildAt(0).height)
    }
    @Test fun theLockAtTheLargest() { App.prefs.arabicStep = 3; App.prefs.meaningStep = 3; at("2026-12-29T15:12"); reachable(lockShot("96_lock_largest")) }
    @Test @Config(fontScale = 2f) fun theLockAtTheLargestOnLargeText() { App.prefs.arabicStep = 3; App.prefs.meaningStep = 3; at("2026-12-29T15:12"); reachable(lockShot("96_lock_largest_big")) }
    @Test @Config(qualifiers = "w360dp-h640dp-notlong-320dpi", fontScale = 1.3f) fun theLockOnASmallPhone() { App.prefs.arabicStep = 3; at("2026-12-29T15:12"); reachable(lockShot("96_lock_small_phone")) }
}

/** The main screens with the phone's text made larger, each with a picture, and nothing on them cut. */
@Config(fontScale = 1.3f)
class BigTextTest : Phone() {
    private fun screens(n: String) {
        val left = StringBuilder(); fun look(v: View, s: String) { val c = cut(v); if (c.isNotEmpty()) left.append("$s: ${c.joinToString(" | ")}\n") }
        fun screen(tab: String, room: String?, s: String, tall: Float) { val a = main(tab, room); shot(a, "big_${n}_$s", tall); look(a.window.decorView, s)
            if (s != "today") return
            val tabs = seen(a.window.decorView).filterIsInstance<TextView>().filter { it.text.toString() in setOf("Day", "Zawiya", "Phone", "Apps") }; assertTrue("the bar", tabs.size >= 4 && tabs.none { cut(it).isNotEmpty() }) }
        screen(MainActivity.DAY, null, "today", 2.6f); day().let { shot(it, "big_${n}_my_day", 2.6f); look(it.window.decorView, "my day") }; screen(MainActivity.ZAWIYA, null, "zawiya", 1.8f); screen(MainActivity.PHONE, null, "phone", 1.4f); screen(MainActivity.APPS, null, "apps", 2.8f)
        for ((t, r) in listOf(MainActivity.ZAWIYA to "prayers", MainActivity.ZAWIYA to "quran", MainActivity.ZAWIYA to "hearts", MainActivity.ZAWIYA to "adhkar after", MainActivity.ZAWIYA to "habits", MainActivity.ZAWIYA to "back", MainActivity.APPS to "masjid", MainActivity.APPS to "times", MainActivity.APPS to "day", MainActivity.APPS to "reading")) screen(t, r, r.replace(' ', '_'), if (r == "masjid") 2.8f else 1.7f)
        val a = day(); a.press("Add"); shot(a, "big_${n}_task"); look(a.window.decorView, "task")
        at("2026-12-29T15:12"); look(lockShot("big_${n}_lock"), "lock"); App.store.putPrayer("2026-12-29/asr", Rec(Plan.HOME)); at("2026-12-29T15:25"); look(lockShot("big_${n}_oath"), "oath")
        assertTrue("nothing is cut\n$left", left.isEmpty())
    }
    @Test fun aLittleLarger() = screens("13")
    @Test @Config(fontScale = 2f) fun twiceAsLarge() = screens("20")
}
