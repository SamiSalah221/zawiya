package com.samisalah.zawiya.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.ScrollView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Glance
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Glances

/** The widgets' colors. The home screen opens this when someone holds a widget and picks its settings. Leaving at any point keeps the widget. */
class WidgetActivity : Activity() {
    /** The page's own colors, like the pages inside the app. */
    private lateinit var ink: Ink
    private lateinit var page: android.widget.LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        ink = Skin.inside()
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)))
        page = col().apply { pad(dp(22), dp(26), dp(22), dp(26)) }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(ink.bg); isFillViewport = true; clipToPadding = false; layoutDirection = if (RTL) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR; addView(page)
            setOnApplyWindowInsetsListener { v, i -> val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()); v.setPadding(s.left, s.top, s.right, s.bottom); i }
        })
        val icons = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (ink === Skin.LIGHT) icons else 0, icons)
        draw()
    }

    private fun draw() {
        page.removeAllViews()
        page.put(title("Widget colors", ink, 27f)); page.put(body("Both of Zawiya’s widgets follow this.", ink), 6)
        // two rows of two, so every name has room
        fun name(x: String) = when (x) { "sun" -> "With the sun"; "night" -> "Night"; "clear" -> "See through"; else -> "Like the phone" }
        listOf(listOf("sun", "night"), listOf("clear", "phone")).forEachIndexed { i, two ->
            page.put(pills(two, App.prefs.widgetLook, ::name, ink) { App.prefs.widgetLook = it; Glances.soon(); draw() }, if (i == 0) 22 else 7)
        }
        page.put(small(when (App.prefs.widgetLook) { "night" -> "Dark and gold, all day."; "clear" -> "Your wallpaper shows behind it, dimmed so the times still read."; "phone" -> "Light by day and dark by night, when your phone changes."; else -> "They change with the sun, like Zawiya." }, ink), 10)
        // the real thing on a piece of sky, and a touch on it does nothing here
        val w = resources.configuration.screenWidthDp - 84f; val h = 220f; val frame = FrameLayout(this).apply { background = box(0xFF7DBDE0.toInt(), 0, 24); setPadding(dp(20), dp(20), dp(20), dp(20)); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS }
        val g = Glances.now() ?: Glance.sample(Engine.zone, Engine.date(), App.prefs.hijriShift)
        frame.addView(FiveWidget.view(this, listOf(SizeF(w, h)), g).apply(this, frame), FrameLayout.LayoutParams(FILL, dp(h))); frame.addView(View(this).apply { isClickable = true }, FrameLayout.LayoutParams(FILL, dp(h)))
        page.put(frame, 24); page.put(button("Done", ink, true) { finish() }, 26)
    }
}
