package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.widget.HorizontalScrollView

/** A row of cards that slides and comes to rest on the start of one, in either direction of reading. */
@SuppressLint("ViewConstructor")
internal class Slides(c: Context, private val step: Int) : HorizontalScrollView(c) {
    init { isHorizontalScrollBarEnabled = false; isFillViewport = false }
    private fun far() = maxOf(0, (getChildAt(0)?.width ?: 0) - width)
    private fun rest(at: Int) {
        val from = if (RTL) far() - at else at
        val to = ((from + step / 2) / step * step).coerceIn(0, far())
        smoothScrollTo(if (RTL) far() - to else to, 0)
    }
    private var flung = false
    override fun fling(velocity: Int) { flung = true; rest(scrollX + velocity / 6) }
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val up = e.actionMasked == MotionEvent.ACTION_UP
        // cleared here and not on the way down, which a card takes for itself before the row starts to slide
        if (up) flung = false
        val took = super.onTouchEvent(e)
        // a fling is already on its way to a card, and a second scroll here would stop it where it started
        if (up && !flung) post { rest(scrollX) }
        return took
    }
}
