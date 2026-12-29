package com.samisalah.zawiya.guard

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.SizeF
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.Entry
import com.samisalah.zawiya.core.Glance
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.ui.FiveWidget
import com.samisalah.zawiya.ui.NextWidget
import com.samisalah.zawiya.ui.Widgets

/** Keeps the widgets right. They're drawn again when something on them changes, and never on a timer. */
object Glances {
    /** Something on a widget is out of date. */
    const val TURN = "com.samisalah.zawiya.TURN"

    /** Null until Zawiya knows where the phone is. */
    fun now(at: Long = App.now()): Glance? = if (!App.prefs.placed) null else Glance.of(at, Engine.around(at), App.store.prayers(Engine.date(at).minusDays(1).toString()), Engine.zone, App.prefs.hijriShift, Engine.resting, App.prefs.sunnahOn)

    private fun planned(at: Long): Entry? = try { Engine.planDay(Engine.currentDay(at), at).entries.firstOrNull { it.e > at && (it.kind == Block.EVENT || it.kind == Block.TASK) } } catch (e: Exception) { null }
    private fun words(e: Entry?, at: Long) = if (e == null) "" else if (e.s <= at) t("Now: {0}", e.title) else t("{0} {1}", Engine.hm(e.s), e.title)
    /** What's on the day now, or coming up. */
    fun plan(at: Long = App.now()): String = words(planned(at), at)

    fun update(c: Context) { try {
        val m = AppWidgetManager.getInstance(c)
        if (m != null) {
            val small = m.getAppWidgetIds(ComponentName(c, NextWidget::class.java)); val five = m.getAppWidgetIds(ComponentName(c, FiveWidget::class.java))
            if (small.isNotEmpty() || five.isNotEmpty()) {
                val at = App.now(); val g = now(at); val e = if (small.isEmpty() || g == null) null else planned(at)
                for (id in small) m.updateAppWidget(id, NextWidget.view(c, Widgets.sizes(m.getAppWidgetOptions(id)), g, words(e, at)))
                for (id in five) m.updateAppWidget(id, FiveWidget.view(c, Widgets.sizes(m.getAppWidgetOptions(id)), g))
                if (g != null) again(c, listOfNotNull(g.until, e?.s, e?.e).filter { it > at }.min(), at)
            }
        }
    } catch (e: Exception) { Log.w("Zawiya", "widgets", e) } }

    /** Doesn't wake the phone. Nobody is looking at a screen that's off, so it comes the next time the screen is on. The adhan's own alarm draws them too. */
    @SuppressLint("ScheduleExactAlarm")
    private fun again(c: Context, t: Long, now: Long) = c.getSystemService(AlarmManager::class.java).setExact(AlarmManager.RTC, t + System.currentTimeMillis() - now + 300,
        PendingIntent.getBroadcast(c, 909, Intent(c, FiveWidget::class.java).setAction(TURN), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))

    private val main = Handler(Looper.getMainLooper())
    private val turn = Runnable { update(App.app); preview(App.app) }
    /** After something changed. A few changes at once draw them one time. */
    fun soon() { main.removeCallbacks(turn); main.post(turn) }

    // ---- the widget picker ----

    private var shown = ""
    /** From Android 15 the picker can show the real thing, in the person's language. Android takes only two of these an hour, so it's once for each version and language. */
    private fun preview(c: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        try {
            val key = "${Words.lang.id} ${App.prefs.widgetLook} ${c.packageManager.getPackageInfo(c.packageName, 0).longVersionCode}"; if (key == shown || key == App.prefs.widgetShown) return
            shown = key; val m = AppWidgetManager.getInstance(c); val g = Glance.sample(Engine.zone, Engine.date(), App.prefs.hijriShift); val home = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
            if (m.setWidgetPreview(ComponentName(c, NextWidget::class.java), home, NextWidget.view(c, listOf(SizeF(203f, 102f)), g, "")) && m.setWidgetPreview(ComponentName(c, FiveWidget::class.java), home, FiveWidget.view(c, listOf(SizeF(276f, 220f)), g))) App.prefs.widgetShown = key
        } catch (e: Exception) { Log.w("Zawiya", "preview", e) }
    }
}
