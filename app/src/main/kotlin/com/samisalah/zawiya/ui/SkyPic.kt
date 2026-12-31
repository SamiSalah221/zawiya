package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.Hours

/**
 * The sky of one part of the day at any size: the sun or the moon and stars, a masjid on the ground. [horizon] is how far down the
 * ground begins, and [masjid] can be left off. It turns around for Arabic, Urdu and Persian, all but the moon.
 */
@SuppressLint("ViewConstructor")
class SkyPic(c: Context, private val hour: Hour, private val horizon: Float = .78f, private val masjid: Boolean = true,
    /** Where the sun or the moon stands across, when something else needs its place. */ private val orbX: Float = hour.orbX) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val dp = context.dp(1).toFloat()
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, h, hour.skyTop, hour.skyLow, Shader.TileMode.CLAMP); g.drawRect(0f, 0f, w, h, p); p.shader = null
        val r = minOf(w, h) * .13f; val x = (if (RTL) 1 - orbX else orbX) * w; val y = hour.orbY * h
        if (hour === Hours.ISHA) {
            p.color = WHITE
            val dot = (if (w < 120 * dp) 1.3f else 1.8f) * dp
            for ((sx, sy) in STARS) g.drawCircle((if (RTL) 1 - sx else sx) * w, sy * h, dot, p)
            p.color = hour.orb; g.drawCircle(x, y, r * 1.1f, p)
            // the bite out of the moon, in the color of the sky at the top
            p.color = hour.skyTop; g.drawCircle(x + r * .5f, y - r * .25f, r * .95f, p)
        } else {
            p.color = 0x47FFFFFF; g.drawCircle(x, y, r * 1.7f, p)
            p.color = hour.orb; g.drawCircle(x, y, r, p)
        }
        g.save(); if (RTL) g.scale(-1f, 1f, w / 2, 0f)
        val low = h * horizon
        if (masjid) {
            val q = minOf(w * .3f, h * .62f); val cx = w * .2f
            p.color = hour.dome
            path.reset(); path.moveTo(cx - q / 2, low + 2 * dp); path.lineTo(cx - q / 2, low - q * .18f)
            path.cubicTo(cx - q / 2, low - q * .5f, cx - q * .12f, low - q * .55f, cx, low - q * .85f)
            path.cubicTo(cx + q * .12f, low - q * .55f, cx + q / 2, low - q * .5f, cx + q / 2, low - q * .18f)
            path.lineTo(cx + q / 2, low + 2 * dp); path.close(); g.drawPath(path, p)
            g.drawRect(cx + q * .66f, low - q * .95f, cx + q * .79f, low + q * .05f, p)
        }
        p.color = hour.land
        path.reset(); path.moveTo(0f, low); path.cubicTo(w * .3f, low - h * .09f, w * .6f, low + h * .05f, w, low - h * .05f)
        path.lineTo(w, h); path.lineTo(0f, h); path.close(); g.drawPath(path, p)
        g.restore()
    }

    private companion object {
        // all high up: one lower down reads as a dot on the prayer's name, or sits on the dome
        val STARS = listOf(.1f to .2f, .22f to .1f, .35f to .17f, .47f to .28f, .76f to .1f, .86f to .19f, .94f to .11f)
    }
}
