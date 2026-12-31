package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.SetupSkies

/**
 * One step of setup: its sky behind the whole page, and over it the five small suns, the page and the buttons. The sun or the moon and
 * the masjid stand in whatever room is left between the words and the buttons. When there isn't enough, they give way first: the sky
 * turns to one plain color, and only the ground stays under the buttons.
 */
@SuppressLint("ViewConstructor")
class SetupRoom(c: Context, private val hour: Hour, /** The buttons are in the page. */ private val short: Boolean,
    header: View, private val scroll: ScrollView, private val content: LinearLayout, private val actions: LinearLayout) : FrameLayout(c) {
    private val sky = SkyPic(c, hour)
    val column = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        addView(header, LinearLayout.LayoutParams(FILL, WRAP))
        addView(scroll, LinearLayout.LayoutParams(FILL, 0, 1f))
        if (!short) addView(actions, LinearLayout.LayoutParams(FILL, WRAP))
    }
    /** The sun and the masjid are up. The tests look at this. */
    internal var scene = false
        private set

    init {
        setBackgroundColor(hour.skyTop); isClickable = true
        addView(sky, LayoutParams(FILL, FILL)); addView(column, LayoutParams(FILL, FILL))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        val high = (b - t).toFloat()
        val words = scroll.top + (0 until content.childCount).map { content.getChildAt(it) }.filter { it.visibility != View.GONE }.maxOfOrNull { it.bottom }.let { it ?: 0 }
        val buttons = !short && actions.visibility != View.GONE
        val end = if (buttons) actions.top.toFloat() else high - column.paddingBottom
        val low = end - context.dp(if (buttons) 4 else 36)
        scene = !short && low - words >= context.dp(104) && words <= scroll.bottom
        sky.stage = when {
            scene -> Stage(words.toFloat(), words.toFloat(), low, SetupSkies.foot(hour))
            // the ground stays under the buttons, which are read against it
            buttons -> Stage(high, null, low, SetupSkies.foot(hour))
            else -> Stage(high, null, high, SetupSkies.foot(hour))
        }
    }
}

/** The five small suns at the top: the prayers passed, the one the step wears ringed in gold, and the ones to come faded. */
@SuppressLint("ViewConstructor")
internal class DayDots(c: Context, private val now: Int, private val small: Boolean) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
    private val narrow = small || c.resources.configuration.screenWidthDp < 390
    private val size = c.dp(if (small) 24 else if (narrow) 29 else 34)
    private val gap = c.dp(if (narrow) 7 else 10)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(5 * size + 4 * gap + context.dp(6), size + context.dp(6))

    override fun onDraw(g: Canvas) {
        val r = size / 2f; val edge = context.dp(3).toFloat()
        Hours.all.forEachIndexed { i, h ->
            val at = edge + r + i * (size + gap); val x = if (RTL) width - at else at; val y = height / 2f
            val faded = if (i <= now) 255 else 128
            val layer = g.saveLayerAlpha(x - r - edge, y - r - edge, x + r + edge, y + r + edge, faded)
            g.save(); path.reset(); path.addCircle(x, y, r, Path.Direction.CW); g.clipPath(path)
            p.style = Paint.Style.FILL; p.shader = LinearGradient(0f, y - r, 0f, y + r, h.skyTop, h.skyLow, Shader.TileMode.CLAMP); g.drawCircle(x, y, r, p); p.shader = null
            val sun = y + (h.orbY - .5f) * size * .9f
            p.color = h.orb; g.drawCircle(x, sun, r * .42f, p)
            if (h === Hours.ISHA) { p.color = h.skyTop; g.drawCircle(x + r * .2f, sun - r * .1f, r * .36f, p) }
            p.color = h.land; g.drawRect(x - r, y + r * .45f, x + r, y + r, p)
            g.restore()
            p.style = Paint.Style.STROKE
            p.strokeWidth = if (i == now) edge else context.dp(2).toFloat()
            p.color = if (i == now) Hours.GOLD else 0x99FFFFFF.toInt()
            g.drawCircle(x, y, r, p)
            g.restoreToCount(layer)
        }
    }
}
