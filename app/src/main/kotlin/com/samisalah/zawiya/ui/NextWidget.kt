package com.samisalah.zawiya.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.Glance
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Glances

/** The prayer that's on now, the next one counting down, and what's planned before it. */
class NextWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = Glances.update(c)
    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle?) = Glances.update(c)

    companion object {
        /** What launchers give it, for the ones that don't say: two to five cells wide on a phone held up, and sideways. */
        private val SIZES = listOf(130f to 102f, 203f to 102f, 276f to 102f, 349f to 102f, 203f to 220f, 276f to 220f, 269f to 51f, 412f to 51f, 554f to 51f).map { (w, h) -> SizeF(w, h) }

        fun update(@Suppress("UNUSED_PARAMETER") c: Context) = Glances.soon()

        fun view(c: Context, sizes: List<SizeF> = emptyList(), g: Glance? = Glances.now(), plan: String = Glances.plan()): RemoteViews = Widgets.sized(sizes.ifEmpty { SIZES }) { one(c, g, plan, it) }

        private fun one(c: Context, g: Glance?, plan: String, size: SizeF): RemoteViews {
            if (g == null) return Widgets.ask(c, size)
            val more = if (g.third) t("The last third of the night") else plan; val f = g.small(Widgets.room(c, g, size), more.isNotEmpty()); val look = Widgets.look(g.at)
            return RemoteViews(c.packageName, if (f.flat) R.layout.next_widget_line else R.layout.next_widget).apply {
                Widgets.root(this, c, size, look)
                Widgets.text(this, R.id.w_name, g.line(f.short), f.now, look) { it.text }
                setTextViewCompoundDrawablesRelative(R.id.w_name, if (g.now?.prayed != true) 0 else when {
                    // one that follows the phone, for the colors that do
                    look.first !== look.second -> R.drawable.widget_star_phone
                    look.first === Colors.WIDGET_LIGHT -> R.drawable.widget_star_mid
                    else -> R.drawable.widget_star
                }, 0, 0, 0)
                setContentDescription(R.id.w_name, g.line() + if (g.now?.prayed == true) ". " + t("Prayed") else "")
                Widgets.count(this, R.id.w_count, g, f.count, if (f.named) g.lead() else null, look)
                Widgets.text(this, R.id.w_left, g.left(), f.left, look) { it.soft }
                Widgets.text(this, R.id.w_more, more, f.plan, look) { it.soft }
            }
        }
    }
}
