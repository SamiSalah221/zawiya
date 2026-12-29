package com.samisalah.zawiya.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine

/** The next prayer on the home screen, counting down, and what's planned before it. */
class NextWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { m.updateAppWidget(ids, view(c)) }

    companion object {
        fun update(c: Context) = try {
            val m = AppWidgetManager.getInstance(c); val ids = m.getAppWidgetIds(ComponentName(c, NextWidget::class.java))
            if (ids.isNotEmpty()) m.updateAppWidget(ids, view(c)) else Unit
        } catch (e: Exception) { Unit }

        fun view(c: Context): RemoteViews {
            val now = App.now(); val s = Engine.around(now).first { it.adhan > now }
            val next = try { Engine.planDay(Engine.currentDay(now), now).entries.firstOrNull { it.e > now && (it.kind == Block.EVENT || it.kind == Block.TASK) } } catch (e: Exception) { null }
            return RemoteViews(c.packageName, R.layout.next_widget).apply {
                setTextViewText(R.id.w_name, if (App.prefs.placed) t("{0}, {1}", s.label, Engine.hm(s.adhan)) else t("Open Zawiya to set your place"))
                setChronometer(R.id.w_count, SystemClock.elapsedRealtime() + (s.adhan - now), null, true)
                setTextViewText(R.id.w_more, if (next == null) "" else if (next.s <= now) t("Now: {0}", next.title) else t("{0} {1}", Engine.hm(next.s), next.title))
                setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 90, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }
}
