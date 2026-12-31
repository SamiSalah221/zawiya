package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Colors
import com.samisalah.zawiya.core.DayLevels
import com.samisalah.zawiya.core.Door
import com.samisalah.zawiya.core.Doors
import com.samisalah.zawiya.core.Yard
import com.samisalah.zawiya.core.t

/*
 * The pieces the pages behind the three doors are made of: the wall with the page’s own arch, a tile, a quiet row, and the folded
 * line at the end.
 */

/** Whether this person’s level shows the page [room]. */
internal fun inView(room: String): Boolean = Doors.of(room)?.feature?.let(App.prefs::shows) ?: true

private val dark get() = Night === Skin.DARK
internal fun yard(): Yard = if (dark) Colors.YARD_NIGHT else Colors.YARD_DAY

/** The color of the folded line at the end. */
private fun foldColor() = if (dark) Night.panel else Colors.FIND_BOX

/** Behind a door the wall runs under the status bar, and the fold’s color under the gestures. */
internal fun doorBack(top: Int) = LayerDrawable(arrayOf(ColorDrawable(foldColor()), ColorDrawable(yard().wall))).apply { setLayerGravity(1, Gravity.TOP or Gravity.FILL_HORIZONTAL); setLayerHeight(1, top) }

/** A touch that ticks. The next thing’s circle lands under the same finger, so a second tap within half a second is let go. */
internal fun MainActivity.ticking(v: View, tick: () -> Unit) {
    val at = SystemClock.uptimeMillis()
    if (at - tickedAt < 500L) return
    tickedAt = at; v.performHapticFeedback(HapticFeedbackConstants.CONFIRM); tick()
}

/**
 * The head of the page behind [door]: the wall with that door’s arch on the end side, the round back button, the name, and one quiet
 * line. Gives back the line, for a count that moves. With the largest text the arch goes, so no word is squeezed.
 */
internal fun MainActivity.doorHead(door: Door, name: String, line: String): TextView {
    val y = yard()
    val under = label(line, 15f, y.soft, MEDIUM)
    page.put(row {
        setBackgroundColor(y.wall); gravity = Gravity.BOTTOM; pad(dp(20), dp(10), dp(if (big > 1.4f) 20 else 16), 0); minimumHeight = dp(184)
        put(col {
            put(row {
                gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = t("Back"); setOnClickListener { back() }
                background = RippleDrawable(android.content.res.ColorStateList.valueOf(0x228A2F1D), box(Colors.CARD, 0, 24), null)
                put(icon(R.drawable.ic_back, Colors.CARD_WORDS, 22), 0, dp(22), dp(22))
            }, 0, dp(48), dp(48))
            put(label(name, 34f, y.words, BOLD) { isAccessibilityHeading = true; includeFontPadding = false }, 26)
            put(under, 6)
            pad(0, 0, 0, dp(18))
        }, 0, 0, WRAP, 1f)
        if (big < 1.5f) put(DoorArch(this@doorHead, door, y, dark), 8, dp(if (door == Door.PRAY) 114 else 106), dp(if (door == Door.PRAY) 165 else 161))
    })
    page.put(View(this).apply { setBackgroundColor(y.edge) }, 0, FILL, dp(8))
    return under
}

/** A column for the middle of a door’s page, with the page’s margins. */
internal fun MainActivity.doorMiddle(fill: LinearLayout.() -> Unit) {
    page.put(col { pad(dp(22), dp(18), dp(22), dp(18)); fill() })
}

/**
 * The folded line at the end of a door’s page. It opens in place, and stays open while they visit a room and come back. What a level
 * leaves out has one row at the end of it.
 */
internal fun MainActivity.fold(door: Door, name: String, rows: LinearLayout.() -> Unit) {
    page.put(View(this), 0, FILL, 0, 1f)
    val open = door in foldsOpen
    page.put(col {
        setBackgroundColor(foldColor()); pad(dp(24), dp(4), dp(24), dp(8))
        put(row {
            minimumHeight = dp(56); isClickable = true; isFocusable = true; background = press(); contentDescription = t(name); isSelected = open
            put(label(name, 16.5f, Night.text, MEDIUM), 0, 0, WRAP, 1f)
            put(icon(R.drawable.ic_down, Night.gold, 18).apply { if (open) rotation = 180f }, 10, dp(18), dp(18))
            setOnClickListener {
                if (open) foldsOpen.remove(door) else foldsOpen.add(door)
                draw(true)
                // it stands at the foot of the screen, so what just opened would be out of sight below it
                if (!open) scroll.post { page.getChildAt(page.childCount - 1)?.let { scroll.smoothScrollTo(0, it.top) } }
            }
        })
        if (open) {
            rows()
            val p = App.prefs
            if (DayLevels.more(p.level, p.opened, p.unloadAt != 0L).isNotEmpty()) line("more", R.drawable.ic_add, "More in Zawiya", "") { open("more") }
        }
    })
}

/**
 * One quiet row: its icon or none, its name, and how it stands now at the end. [room] is the page it opens, which the tests go by.
 * With large text the state goes under the name.
 */
internal fun LinearLayout.line(room: String?, icon: Int, name: String, state: String = "", end: View? = null, tap: () -> Unit): View {
    val c = context; val under = c.big > 1.3f
    if (childCount > 0) put(View(c).apply { setBackgroundColor(Night.line) }, 0, FILL, c.dp(1))
    return put(c.row {
        tag = room; minimumHeight = c.dp(52); pad(0, c.dp(6), 0, c.dp(6)); isClickable = true; isFocusable = true; background = press()
        contentDescription = if (state.isEmpty()) tr(name) else t("{0}. {1}", tr(name), tr(state))
        if (icon != 0) put(c.icon(icon, Night.gold, 22), 0, c.dp(22), c.dp(22))
        put(c.col {
            put(c.label(name, 16.5f, Night.text, MEDIUM))
            if (under && state.isNotEmpty()) put(c.label(state, 14.5f, Night.soft), 1)
        }, if (icon != 0) 14 else 0, 0, WRAP, 1f)
        if (!under && state.isNotEmpty()) put(c.label(state, 14.5f, Night.soft) { gravity = Gravity.END; maxWidth = resources.displayMetrics.widthPixels * 2 / 5 }, 10, WRAP)
        if (end != null) put(end, 6, c.dp(48), c.dp(48))
        setOnClickListener { tap() }
    })
}

/** One tile: a small picture, a name, and what’s next there. */
internal class Tile(val room: String, val name: String, val next: String, val art: String)

/** Tiles two by two, and one to a line with the largest text. */
internal fun MainActivity.tiles(all: List<Tile>, top: Int) {
    val across = if (big >= 1.5f) 1 else 2
    val y = yard()
    all.chunked(across).forEachIndexed { i, two ->
        page.put(row {
            pad(dp(22), 0, dp(22), 0); isBaselineAligned = false
            two.forEachIndexed { k, x ->
                put(col {
                    tag = x.room; background = box(y.floor, 0, 20); clipToOutline = true; isClickable = true; isFocusable = true
                    foreground = press(Colors.ON_FLOOR)
                    contentDescription = t("{0}. {1}", tr(x.name), tr(x.next))
                    put(TileArt(this@tiles, x.art), 0, FILL, dp(76))
                    put(col {
                        pad(dp(14), dp(2), dp(14), dp(12))
                        put(label(x.name, 19f, Colors.ON_FLOOR, BOLD))
                        put(label(x.next, 14f, Colors.TILE_SOFT))
                    })
                    setOnClickListener { open(x.room) }
                }, if (k == 0) 0 else 12, 0, FILL, 1f)
            }
            if (two.size < across) put(View(this@tiles), 12, 0, 1, 1f)
        }, if (i == 0) top else 12)
    }
}

/** An arch with its point [h] above [base], starting at [x]. */
private fun Path.arch(x: Float, base: Float, w: Float, h: Float) {
    val t = base - h
    moveTo(x, base); lineTo(x, t + h * .46f)
    cubicTo(x, t + h * .24f, x + w * .27f, t + h * .16f, x + w / 2, t)
    cubicTo(x + w * .73f, t + h * .16f, x + w, t + h * .24f, x + w, t + h * .46f)
    lineTo(x + w, base); close()
}

private class Brush {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    fun arch(g: Canvas, color: Int, x: Float, base: Float, w: Float, h: Float) { path.reset(); path.arch(x, base, w, h); p.style = Paint.Style.FILL; p.color = color; g.drawPath(path, p) }
    fun circle(g: Canvas, color: Int, x: Float, y: Float, r: Float) { p.style = Paint.Style.FILL; p.color = color; g.drawCircle(x, y, r, p) }
    fun block(g: Canvas, color: Int, l: Float, t: Float, r: Float, b: Float, round: Float = 0f) { p.style = Paint.Style.FILL; p.color = color; g.drawRoundRect(l, t, r, b, round, round, p) }
    fun oval(g: Canvas, color: Int, x: Float, y: Float, rx: Float, ry: Float) { p.style = Paint.Style.FILL; p.color = color; g.drawOval(x - rx, y - ry, x + rx, y + ry, p) }
    fun tree(g: Canvas, x: Float, base: Float, s: Float) {
        block(g, Colors.TRUNK, x - 2.5f * s, base - 40 * s, x + 2.5f * s, base)
        circle(g, Colors.LEAF, x, base - 52 * s, 22 * s)
        circle(g, Colors.LEAF, x - 15 * s, base - 39 * s, 14 * s)
        circle(g, Colors.LEAF_DARK, x + 15 * s, base - 40 * s, 15 * s)
    }
}

/** The page’s own door, standing on the foot of its wall: light for Pray, the garden for My day, the phone for My phone. */
@SuppressLint("ViewConstructor")
private class DoorArch(c: Context, private val door: Door, private val y: Yard, private val night: Boolean) : View(c) {
    private val b = Brush()
    private val hill = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) {
        val pray = door == Door.PRAY
        val w = if (pray) 96f else 88f; val h = if (pray) 150f else 146f
        val s = width / (w + 18f); val x = 9 * s; val base = height.toFloat()
        b.arch(g, y.trim, 0f, base, (w + 18) * s, h * s + 15 * s)
        b.arch(g, y.jamb, x, base, w * s, h * s)
        b.arch(g, when (door) { Door.DAY -> y.dayDoor; Door.PRAY -> y.glow; Door.PHONE -> y.phoneDoor }, x + w * .1f * s, base, w * .9f * s, (h - 8) * s)
        if (door == Door.DAY) {
            hill.reset(); hill.moveTo(x + 9 * s, base); hill.lineTo(x + 9 * s, base - 30 * s); hill.cubicTo(x + 28 * s, base - 40 * s, x + 58 * s, base - 38 * s, x + 88 * s, base - 28 * s); hill.lineTo(x + 88 * s, base); hill.close()
            b.p.style = Paint.Style.FILL; b.p.color = y.hill; g.drawPath(hill, b.p)
            b.tree(g, x + 49 * s, base - 22 * s, .9f * s)
        }
        if (door == Door.PHONE) {
            val at = x + 48 * s; val foot = base - 8 * s
            b.block(g, Colors.HANDSET, at - 14 * s, foot - 58 * s, at + 14 * s, foot - 8 * s, 5 * s)
            b.block(g, if (night) Colors.HANDSET_NIGHT else Colors.HANDSET_DAY, at - 10.5f * s, foot - 53 * s, at + 10.5f * s, foot - 14 * s, 2.5f * s)
            b.block(g, Colors.HANDSET_STAND, at - 22 * s, foot - 8 * s, at + 22 * s, foot)
        }
    }
}

/** The small picture on a tile, drawn in a space 160 wide and 76 tall. */
@SuppressLint("ViewConstructor")
private class TileArt(c: Context, private val art: String) : View(c) {
    private val b = Brush()
    private val spray = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) {
        val s = height / 76f
        g.save(); g.translate((width - 160 * s) / 2, 0f); g.scale(s, s)
        when (art) {
            "shelves" -> {
                val colors = intArrayOf(0xFF8A2F1D.toInt(), 0xFFF0B45C.toInt(), 0xFF2C727A.toInt(), 0xFFF4C6A4.toInt(), 0xFF8A2F1D.toInt(), 0xFF2C727A.toInt(), 0xFFF0B45C.toInt())
                for (i in colors.indices) b.block(g, colors[i], 38f + i * 12, 26f + i % 3 * 5, 47f + i * 12, 66f)
                b.block(g, 0xFFF4C6A4.toInt(), 30f, 66f, 130f, 72f)
            }
            "tree" -> b.tree(g, 80f, 72f, .82f)
            "fountain" -> {
                b.oval(g, 0xFFC97B62.toInt(), 80f, 62f, 42f, 12f); b.oval(g, 0xFFF4C6A4.toInt(), 80f, 56f, 42f, 12f); b.oval(g, 0xFF7FD0D3.toInt(), 80f, 56f, 35f, 9f)
                b.block(g, 0xFFF4C6A4.toInt(), 77f, 34f, 83f, 55f)
                spray.reset(); spray.moveTo(80f, 34f); spray.cubicTo(80f, 20f, 68f, 20f, 64f, 32f); spray.moveTo(80f, 34f); spray.cubicTo(80f, 20f, 92f, 20f, 96f, 32f)
                b.p.style = Paint.Style.STROKE; b.p.strokeWidth = 3f; b.p.strokeCap = Paint.Cap.ROUND; b.p.color = 0xFFD8F3F3.toInt(); g.drawPath(spray, b.p)
            }
            else -> { b.arch(g, 0xFFFFD98A.toInt(), 56f, 72f, 48f, 60f); b.arch(g, 0xFFF0B45C.toInt(), 66f, 72f, 28f, 40f) }
        }
        g.restore()
    }
}

/** A prayer’s small arch: filled with a tick once prayed, gold for the one that is in or comes next, and an outline for the rest. */
@SuppressLint("ViewConstructor")
internal class PrayerArch(c: Context, private val prayed: Boolean, private val now: Boolean) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val tick = c.getDrawable(R.drawable.ic_check)!!.mutate()
    private val ink = Night
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val line = context.dp(2).toFloat()
        path.reset(); path.arch(line / 2, h - line / 2, w - line, h - line)
        if (prayed || now) { p.style = Paint.Style.FILL; p.color = if (prayed) ink.gold else 0xFFFFD98A.toInt(); g.drawPath(path, p) }
        p.style = Paint.Style.STROKE; p.strokeWidth = line; p.color = if (now && !prayed && ink === Skin.DARK) Color.WHITE else ink.gold; g.drawPath(path, p)
        if (prayed) {
            val k = context.dp(20); tick.setTint(ink.bg); tick.setBounds((width - k) / 2, height - k - context.dp(8), (width + k) / 2, height - context.dp(8)); tick.draw(g)
        }
    }
}
