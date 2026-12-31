package com.samisalah.zawiya.ui

import android.content.Context
import android.text.TextPaint
import android.view.Gravity
import android.view.View
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps

/** The picture of where a row, a card or a found thing leads, by the name the page or the answer goes by. */
fun picFor(id: String): Pic = when (id) {
    "qibla" -> Pic.KAABA
    "times", "method" -> Pic.TIMES
    "iqamah" -> Pic.CLOCK
    "masjid", "atmasjid", "at-masjid" -> Pic.MASJID
    "wudu", "wuducheck" -> Pic.DROP
    "guide", "prayers", "sunnah" -> Pic.RUG
    "learn", "quran", "hifz", "revise", "recited" -> Pic.QURAN
    "makeups" -> Pic.MAKEUP
    "rest" -> Pic.MOON
    "travel" -> Pic.PLANE
    "friday", "khutbah" -> Pic.MINBAR
    "adhkar", "after" -> Pic.BEADS
    "morning" -> Pic.MORNING
    "evening" -> Pic.EVENING
    "bedtime", "sleep" -> Pic.SLEEP
    "dhikr" -> Pic.DHIKR
    "duas" -> Pic.DUAS
    "hearts" -> Pic.HEART
    "library", "shelves" -> Pic.BOOKS
    "tasks", "whole", "add" -> Pic.WORK
    "calendars" -> Pic.CALENDAR
    "semester" -> Pic.TERM
    "focus" -> Pic.TIMER
    "lockins", "lock-ins" -> Pic.GYM
    "habits" -> Pic.TICK
    "lookback", "back" -> Pic.BACK
    "nights" -> Pic.LANTERN
    "closes" -> Pic.LOCK
    "apps", "extras" -> Pic.APPS
    "reels", "sites", "closed" -> Pic.REELS
    "gaze", "strict" -> Pic.SHIELD
    "ask" -> Pic.ASK
    "report", "usage" -> Pic.CALL
    "stand" -> Pic.STAND
    "adhan" -> Pic.ADHAN
    "before", "try" -> Pic.LOUD
    "reading" -> Pic.SIZE
    "spell" -> Pic.READ
    "language" -> Pic.LANG
    "level", "tree" -> Pic.TREE
    "hijri" -> Pic.CALMOON
    "ramadan" -> Pic.LANTERN
    "data" -> Pic.SAVE
    "updates" -> Pic.UPDATE
    "lights", "learned" -> Pic.LAMP
    "suggest" -> Pic.PEOPLE
    "about" -> Pic.ABOUT
    "addons" -> Pic.ADDON
    "fountain" -> Pic.DROP
    "yourday", "day" -> Pic.SLEEP
    "clean" -> Pic.BROOM
    "setup" -> Pic.GEAR
    "more" -> Pic.ADDON
    else -> Pic.ABOUT
}

fun picOf(tool: Apps.Tool): Pic = when (tool) { Apps.Tool.QURAN -> Pic.QURAN; Apps.Tool.MAPS -> Pic.PIN; Apps.Tool.CLOCK -> Pic.CLOCK; Apps.Tool.CALLS -> Pic.CALL; Apps.Tool.ADHKAR -> Pic.BEADS }

/** How many cards go across in [wide] pixels, up to [most], without a word of a name or of the line under it being broken in two. */
fun Context.across(list: List<Card>, most: Int, wide: Int): Int {
    val dm = resources.displayMetrics
    val paint = TextPaint()
    fun longest(s: String, size: Float, face: android.graphics.Typeface): Float {
        paint.textSize = size * dm.scaledDensity; paint.typeface = face
        return tr(s).toString().split(' ').maxOfOrNull { paint.measureText(it) } ?: 0f
    }
    val word = list.maxOfOrNull { maxOf(longest(it.name, 16f, BOLD), longest(it.quiet, 13.5f, TEXT)) } ?: 0f
    return (most downTo 2).firstOrNull { n -> (wide - (n - 1) * dp(10)) / n - dp(17) >= word } ?: 1
}

/** A wide cream row with a picture, which leads somewhere. */
fun Context.creamRow(pic: Pic, name: String, quiet: String = "", tap: () -> Unit): View = row {
    pad(dp(12), dp(8), dp(14), dp(8)); minimumHeight = dp(64); background = box(Hours.CARD, 0, 18)
    put(mini(pic, 44), 0, dp(44), dp(44))
    put(col {
        put(label(name, 16f, Hours.CARD_WORDS, BOLD))
        if (quiet.isNotEmpty()) put(label(quiet, 13.5f, Hours.CARD_SOFT), 1)
    }, 12, 0, WRAP, 1f)
    isClickable = true; isFocusable = true; foreground = press(Hours.INK); setOnClickListener { tap() }
    contentDescription = if (quiet.isEmpty()) tr(name) else t("{0}. {1}", tr(name), tr(quiet))
}

/** The one gold button of a page or a sheet. */
fun Context.goldButton(s: CharSequence, tap: () -> Unit): View = label(s, 18f, Hours.INK, BOLD) {
    gravity = Gravity.CENTER; minHeight = dp(56); background = box(Hours.GOLD, 0, 28); pad(dp(18), dp(12), dp(18), dp(12))
    isClickable = true; isFocusable = true; foreground = press(Hours.INK); setOnClickListener { tap() }
}
