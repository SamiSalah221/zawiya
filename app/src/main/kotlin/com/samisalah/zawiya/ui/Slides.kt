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
    override fun fling(velocity: Int) = rest(scrollX + velocity / 6)
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val up = e.actionMasked == MotionEvent.ACTION_UP
        val took = super.onTouchEvent(e)
        if (up) post { rest(scrollX) }
        return took
    }
}
