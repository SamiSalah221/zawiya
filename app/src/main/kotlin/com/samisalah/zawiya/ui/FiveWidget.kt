package com.samisalah.zawiya.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.os.SystemClock
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Tone
import com.samisalah.zawiya.core.Glance
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.core.widgetSky
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Glances

/** The five prayers on the home screen: arches side by side when it's wide, a list when it's tall. It shows and it opens, and it never marks anything. */
class FiveWidget : AppWidgetProvider() {
    override fun onReceive(c: Context, i: Intent) { if (i.action == Glances.TURN) Glances.update(c) else super.onReceive(c, i) }
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = Glances.update(c)
    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle?) = Glances.update(c)

    companion object {
        private val SIZES = listOf(203f to 220f, 276f to 220f, 349f to 220f, 203f to 337f, 276f to 337f, 349f to 337f, 349f to 455f, 412f to 117f, 554f to 117f, 697f to 117f, 554f to 184f, 697f to 250f).map { (w, h) -> SizeF(w, h) }

        /** Each prayer's sky, and the same one when it's on. */
        private val SKIES = listOf(R.drawable.widget_sky_fajr to R.drawable.widget_sky_fajr_on, R.drawable.widget_sky_dhuhr to R.drawable.widget_sky_dhuhr_on,
            R.drawable.widget_sky_asr to R.drawable.widget_sky_asr_on, R.drawable.widget_sky_maghrib to R.drawable.widget_sky_maghrib_on, R.drawable.widget_sky_isha to R.drawable.widget_sky_isha_on)

        fun view(c: Context, sizes: List<SizeF> = emptyList(), g: Glance? = Glances.now()): RemoteViews = Widgets.sized(sizes.ifEmpty { SIZES }) { one(c, g, it) }

        private fun one(c: Context, g: Glance?, size: SizeF): RemoteViews {
            if (g == null) return Widgets.ask(c, size)
            val f = g.five(Widgets.room(c, g, size)); val look = Widgets.look(g.at); val px = c.resources.displayMetrics.density
            // five skies side by side, unless they picked one of the other looks
            val skies = f.wide && Widgets.skies
            return RemoteViews(c.packageName, if (skies) R.layout.five_sky else if (f.wide) R.layout.five_wide else R.layout.five_tall).apply {
                Widgets.root(this, c, size, look)
                setViewVisibility(R.id.five_head, if (f.day > 0) View.VISIBLE else View.GONE)
                Widgets.text(this, R.id.five_day, g.day(f.short), f.day, look) { it.soft }
                // the countdown sits next to the date, or under everything
                Widgets.count(this, R.id.five_beside, g, if (f.one) f.count else 0f, g.lead(), look); Widgets.count(this, R.id.five_under, g, if (f.one) 0f else f.count, g.lead(), look)
                removeAllViews(R.id.five_all)
                g.lines.forEachIndexed { i, l ->
                    addView(R.id.five_all, prayer(c, g, l, i, f, skies, look, if (!f.arch) 0 else (px * .17f * (size.height - 2 * Glance.edge(size.height) - (if (f.one) f.count * 1.2f + 7 else (f.day + f.count) * 1.2f + 11))).toInt()))
                    if (i == 0 && f.sun > 0) addView(R.id.five_all, RemoteViews(c.packageName, R.layout.five_sun).apply {
                        setViewLayoutWidth(R.id.five_star, f.star, TypedValue.COMPLEX_UNIT_DIP)
                        val tone: (Tone) -> Int = { if (g.at >= g.sunrise) it.quiet else it.soft }; Widgets.text(this, R.id.five_name, t("Sunrise"), f.sun, look, tone); Widgets.text(this, R.id.five_time, Engine.bare(g.sunrise), f.sun, look, tone)
                    })
                }
            }
        }

        /** One prayer. Tapping it opens Zawiya on it, where it can be marked or fixed. */
        private fun prayer(c: Context, g: Glance, l: Glance.Line, i: Int, f: Glance.Five, skies: Boolean, look: Pair<Tone, Tone>, point: Int) = RemoteViews(c.packageName, if (skies) R.layout.five_sky_arch else if (f.wide) R.layout.five_arch else R.layout.five_line).apply {
            val on = g.filled(l); val gone = l.state == Glance.State.PAST; val dp = c.resources.displayMetrics.density
            // under a sky nothing is filled in: the one that's on is taller, edged in gold and its name is bold
            val filled = on && !skies; val past = gone && !skies
            val star = if (skies) (f.star * 1.4f).coerceAtMost(20f) else f.star
            if (skies) setImageViewResource(R.id.five_sky, SKIES[l.slot.prayer.ordinal].let { if (on) it.second else it.first })
            else {
                setInt(R.id.five_one, "setBackgroundResource", if (f.wide && f.arch) R.drawable.widget_arch else if (f.wide || on) R.drawable.widget_tile else 0)
                Widgets.fill(this, R.id.five_one, look) { if (on) it.now else it.panel }
                if (f.wide) setViewPadding(R.id.five_one, (3 * dp).toInt(), if (f.arch) point else (4 * dp).toInt(), (3 * dp).toInt(), (4 * dp).toInt())
                setColorStateList(R.id.five_star, "setImageTintList", ColorStateList.valueOf(look.first.let { if (on) it.onNow else it.star }), ColorStateList.valueOf(look.second.let { if (on) it.onNow else it.star }))
            }
            setViewLayoutWidth(R.id.five_star, star, TypedValue.COMPLEX_UNIT_DIP); setViewLayoutHeight(R.id.five_star, star, TypedValue.COMPLEX_UNIT_DIP)
            setViewVisibility(R.id.five_star, if (l.prayed) View.VISIBLE else View.INVISIBLE)
            Widgets.text(this, R.id.five_name, l.slot.label, f.name, look) { if (filled) it.onNow else if (past) it.quiet else it.text }
            if (skies && on) setTextViewText(R.id.five_name, SpannableString(t(l.slot.label)).apply { setSpan(StyleSpan(Typeface.BOLD), 0, length, 0) })
            Widgets.text(this, R.id.five_time, Engine.bare(l.slot.adhan), f.time, look) { if (filled) it.onNow else if (past) it.quiet else it.text }
            Widgets.text(this, R.id.five_more, g.iqamah(l, if (l.slot.jumuah) f.khutbah else f.iqamah, if (f.wide) "\n" else ", "), f.more, look) { if (filled) it.onNow else if (past) it.quiet else it.soft }
            setContentDescription(R.id.five_one, g.said(l))
            setOnClickPendingIntent(R.id.five_one, Widgets.open(c, i + 1, l.slot.key))
        }
    }
}

/** What both widgets are made with. They're drawn by the launcher, in the phone's own letters, so everything is measured here first. */
object Widgets {
    /** The look they have unless another was picked: the colors of the prayer whose time it is, with its five skies. */
    val skies: Boolean get() = App.prefs.widgetLook !in listOf("clear", "phone", "night")

    /** The colors by day and by night. They only differ when it follows the phone. A widget is drawn again at every adhan. */
    fun look(at: Long = App.now()): Pair<Tone, Tone> = when (App.prefs.widgetLook) {
        "clear" -> Colors.WIDGET_CLEAR to Colors.WIDGET_CLEAR; "phone" -> Colors.WIDGET_LIGHT to Colors.WIDGET_DARK; "night" -> Colors.WIDGET_DARK to Colors.WIDGET_DARK
        else -> widgetSky(Skin.hour(at)).let { it to it }
    }

    /** One view for each size. They're kept under a slightly smaller name, because a launcher can give a little less than it said. */
    fun sized(sizes: List<SizeF>, f: (SizeF) -> RemoteViews): RemoteViews = RemoteViews(sizes.distinct().take(16).associate { SizeF(it.width * .92f, it.height * .92f) to f(it) })

    /** The sizes the launcher will show it at: held up and sideways, and more on a phone that folds. Empty when it doesn't say. */
    fun sizes(o: Bundle?): List<SizeF> {
        if (o == null) return emptyList()
        val all = o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)?.filter { it.width > 0 && it.height > 0 }; if (!all.isNullOrEmpty()) return all
        fun n(k: String) = o.getInt(k).toFloat()
        val w = n(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH); val h = n(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return listOf(SizeF(w, h), SizeF(n(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), n(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT))).filter { it.width > 0 && it.height > 0 }
    }

    /** Measures with the letters the phone itself uses, since that's what the launcher will draw with. */
    fun room(c: Context, g: Glance, s: SizeF): Glance.Room {
        val p = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = 100f }; val names = g.lines.joinToString(" ") { t(it.slot.label) }
        val tall = StaticLayout.Builder.obtain(names, 0, names.length, p, 100_000).setIncludePad(true).setUseLineSpacingFromFallbacks(true).build().height / 100f
        return Glance.Room(s.width, s.height, c.resources.configuration.fontScale, tall.coerceIn(1.1f, 3f)) { p.measureText(it) / 100f }
    }

    /** [n] is the prayer it opens on, and 0 is only today. */
    fun open(c: Context, n: Int = 0, prayer: String? = null): PendingIntent = PendingIntent.getActivity(c, 900 + n, Intent(c, MainActivity::class.java).putExtra("tab", MainActivity.DAY).putExtra("prayer", prayer).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun root(v: RemoteViews, c: Context, s: SizeF, look: Pair<Tone, Tone>) {
        val dp = c.resources.displayMetrics.density; val side = (Glance.PAD * dp).toInt(); val edge = (Glance.edge(s.height) * dp).toInt()
        v.setInt(R.id.w_root, "setLayoutDirection", if (RTL) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR); v.setViewPadding(R.id.w_root, side, edge, side, edge)
        fill(v, R.id.w_root, look) { it.bg }; v.setOnClickPendingIntent(R.id.w_root, open(c))
    }

    fun fill(v: RemoteViews, id: Int, look: Pair<Tone, Tone>, f: (Tone) -> Int) = v.setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(f(look.first)), ColorStateList.valueOf(f(look.second)))
    private fun style(v: RemoteViews, id: Int, size: Float, look: Pair<Tone, Tone>, f: (Tone) -> Int) { v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size); v.setColorInt(id, "setTextColor", f(look.first), f(look.second)) }

    /** Hidden when there's no size for it, or nothing to say. The size already has the phone's own text size in it. */
    fun text(v: RemoteViews, id: Int, s: String, size: Float, look: Pair<Tone, Tone>, f: (Tone) -> Int) {
        v.setViewVisibility(id, if (size > 0 && s.isNotEmpty()) View.VISIBLE else View.GONE); if (size <= 0 || s.isEmpty()) return
        v.setTextViewText(id, t(s)); style(v, id, size, look, f)
    }

    /** Counts down by itself, without waking anything. */
    fun count(v: RemoteViews, id: Int, g: Glance, size: Float, around: String?, look: Pair<Tone, Tone>) {
        v.setViewVisibility(id, if (size > 0) View.VISIBLE else View.GONE)
        if (g.still) v.setTextViewText(id, (around ?: "%s").replace("%s", android.text.format.DateUtils.formatElapsedTime((g.next.adhan - g.at) / 1000)))
        // the words first, so they're there from the first moment and not only once it ticks
        else { v.setString(id, "setFormat", around); v.setChronometer(id, SystemClock.elapsedRealtime() + (g.next.adhan - g.at), around, size > 0) }
        if (size > 0) style(v, id, size, look) { it.gold }
    }

    /** Before Zawiya knows where it is, any time would be wrong. */
    fun ask(c: Context, s: SizeF): RemoteViews = RemoteViews(c.packageName, R.layout.widget_ask).apply { root(this, c, s, look()); text(this, R.id.w_ask, "Open Zawiya to set your place", 14f * c.resources.configuration.fontScale.coerceAtMost(s.height / 60f).coerceIn(1f, 2f), look()) { it.text } }
}
