package com.samisalah.zawiya.ui

import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Sizes
import com.samisalah.zawiya.core.t
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.fonts.FontStyle
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Colors

const val INK = 0xFF0F1B2D.toInt()
const val WHITE = Color.WHITE

/** One set of colors for words, lines and buttons on a background. */
class Ink(val bg: Int, val panel: Int, val text: Int, val soft: Int, val line: Int, val edge: Int, val accent: Int, val onAccent: Int, val gold: Int, /** For what went wrong, or needs a look. */ val warn: Int = CORAL) {
    /** A light page wants dark words, dark system icons and a date picker to match. */
    val light: Boolean get() = isLight(bg)
}

fun isLight(color: Int): Boolean = Colors.contrast(Color.BLACK, color) > Colors.contrast(Color.WHITE, color)

/** For dialogs and white cards. */
val Day = Ink(0xFFE3EDF4.toInt(), WHITE, INK, 0xFF3D4B5C.toInt(), 0x260F1B2D, 0xFF5C6B7E.toInt(), INK, WHITE, 0xFF1F5F8C.toInt())
/** Right to left, for Arabic, Urdu and Persian. */
val RTL: Boolean get() = Words.lang.rtl
/** Padding from the side a line starts on. Android’s own can settle on left before a view knows which way it reads. */
fun View.pad(start: Int, top: Int, end: Int, bottom: Int) = if (RTL) setPadding(end, top, start, bottom) else setPadding(start, top, end, bottom)
/** The same words in the person’s language, when there’s a translation. */
fun tr(s: CharSequence): CharSequence = if (s is String) Words.find(s) else s

/** This page’s colors right now, for everything except the day’s own bands. */
val Night: Ink get() = Skin.now
const val CORAL = 0xFFF0705A.toInt()

const val FILL = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

private fun file(name: String): Typeface = try { Typeface.createFromAsset(App.app.assets, "fonts/$name.ttf") } catch (e: Exception) { Typeface.DEFAULT }

/**
 * Each letter comes from the first of [files] that has it, so what one hand lacks still comes from a face in the app and not the phone’s own.
 * The last two are always Amiri, for Arabic marks, and the sign for the blessing on the Prophet.
 */
private fun chain(weight: Int, vararg files: Pair<String, Int>): Typeface = try {
    fun family(x: Pair<String, Int>) = FontFamily.Builder(Font.Builder(App.app.assets, "fonts/${x.first}.ttf").setWeight(x.second).build()).build()
    val all = files.toList() + ("amiri" to 400) + ("honor" to 700)
    val b = Typeface.CustomFallbackBuilder(family(all[0]))
    all.drop(1).forEach { b.addCustomFallback(family(it)) }
    b.setStyle(FontStyle(weight, FontStyle.FONT_SLANT_UPRIGHT)).setSystemFallback("sans-serif").build().let { Typeface.create(it, weight, false) }
} catch (e: Exception) { file(files[0].first) }

/**
 * Headings in El Messiri and text in Cairo, Latin and Arabic. Quran stays in Amiri, Urdu in Nastaliq, Persian in Vazirmatn.
 * Numbers and Latin letters always come from [latin], so a clock looks the same in every language.
 */
private fun face(latin: String, weight: Int): Typeface = faces.getOrPut("${Words.lang.id} $latin") {
    // Cairo has what El Messiri lacks, and Alexandria the dotted letters in some place names
    val rest = arrayOf(latin to weight) + (if (latin == "bold") arrayOf("medium" to 600) else emptyArray()) + ("rest" to 400)
    val own = when (Words.lang) {
        Lang.AR -> when (latin) { "text" -> "ar-text" to 400; "medium" -> "ar-medium" to 600; else -> "ar-title" to 700 }
        Lang.UR -> "ur" to 400
        Lang.FA -> if (latin == "text") "fa-text" to 400 else "fa-title" to 700
        else -> null
    }
    chain(weight, *(if (own == null) rest else arrayOf(own, *rest)))
}
private val faces = HashMap<String, Typeface>()
val TEXT: Typeface get() = face("text", 400)
val MEDIUM: Typeface get() = face("medium", 600)
val BOLD: Typeface get() = face("bold", 700)
val ARABIC: Typeface by lazy { chain(400, "amiri" to 400) }

fun Context.dp(v: Number): Int = (v.toFloat() * resources.displayMetrics.density + .5f).toInt()

fun Context.col(pad: Int = 0, f: LinearLayout.() -> Unit = {}): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL; dp(pad).let { pad(it, it, it, it) }; f()
}

fun Context.row(f: LinearLayout.() -> Unit = {}): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; f()
}

fun LinearLayout.put(v: View, top: Int = 0, w: Int = FILL, h: Int = WRAP, weight: Float = 0f): View {
    // plain text right under the Arabic is what it means, and that has a size of its own
    if (v is TextView && v.typeface === TEXT && (getChildAt(childCount - if (getChildAt(childCount - 1)?.tag == SPELLED) 2 else 1) as? TextView)?.typeface === ARABIC) v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Sizes.meaning(v.textSize, App.prefs.meaningStep))
    addView(v, LinearLayout.LayoutParams(if (weight > 0 && orientation == LinearLayout.HORIZONTAL) 0 else w, h, weight).apply {
        if (orientation == LinearLayout.VERTICAL) topMargin = context.dp(top) else marginStart = context.dp(top)
    })
    return v
}

/**
 * The side margins of something that is on a page already, in pixels. They have to be handed back to it: changed where they are,
 * Android can lay the page out without them, and only a second look at the page puts them right.
 */
fun View.sides(start: Int, end: Int = start, top: Int? = null) {
    layoutParams = (layoutParams as LinearLayout.LayoutParams).apply { marginStart = start; marginEnd = end; if (top != null) topMargin = top }
}

fun Context.label(s: CharSequence, size: Float, color: Int, face: Typeface = TEXT, f: TextView.() -> Unit = {}): TextView =
    TextView(this).apply { text = tr(s); textSize = size; setTextColor(color); typeface = face; setLineSpacing(0f, if (Words.lang == Lang.UR) 1f else 1.15f); f()
        // English that isn’t translated yet still starts on the right in Arabic, Urdu and Persian
        if (RTL && textDirection == View.TEXT_DIRECTION_FIRST_STRONG) textDirection = View.TEXT_DIRECTION_RTL
        if (RTL && textAlignment == View.TEXT_ALIGNMENT_GRAVITY && gravity and Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK == Gravity.START) textAlignment = View.TEXT_ALIGNMENT_VIEW_START }

fun Context.title(s: CharSequence, ink: Ink, size: Float = 28f) =
    label(s, size, ink.text, BOLD) { setLineSpacing(0f, if (RTL) 1f else 1.02f); if (!RTL) letterSpacing = -.02f; isAccessibilityHeading = true }

/** Quran, hadith and dua, set large enough to read with every mark. */
fun Context.arabic(s: CharSequence, color: Int, size: Float = 25f, center: Boolean = false) = label(s, Sizes.arabic(size, App.prefs.arabicStep), color, ARABIC) {
    textDirection = View.TEXT_DIRECTION_RTL; gravity = if (center) Gravity.CENTER_HORIZONTAL else Gravity.START
    textAlignment = if (center) View.TEXT_ALIGNMENT_CENTER else View.TEXT_ALIGNMENT_TEXT_START
    setLineSpacing(0f, Sizes.space(App.prefs.arabicStep, Sizes.pauses(s))); textLocale = java.util.Locale("ar"); breakStrategy = android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED
}

/** The phone's own text size, and 1 when it's plain. */
val Context.big: Float get() = resources.configuration.fontScale.coerceAtLeast(1f)

/** One line that gets smaller rather than being cut, for the few places that can't grow. */
fun TextView.snug() { maxLines = 1; val top = textSize.toInt(); setAutoSizeTextTypeUniformWithPresetSizes(IntArray(top - top / 2 + 1) { top / 2 + it }, android.util.TypedValue.COMPLEX_UNIT_PX) }

fun Context.body(s: CharSequence, ink: Ink, size: Float = 16f) = label(s, size, ink.soft)
fun Context.small(s: CharSequence, ink: Ink) = label(s, 14f, ink.soft)

fun Context.box(fill: Int, stroke: Int = 0, r: Int = 18): GradientDrawable = GradientDrawable().apply {
    setColor(fill); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1.5f), stroke)
}

/** [strong] is the main action, otherwise an outlined one. */
/** One action on one line. Something with a line under its name is a [picRow], which has a picture. */
fun Context.button(s: CharSequence, ink: Ink, strong: Boolean, tap: () -> Unit): View = PlainButton(this).apply {
    val fg = if (strong) ink.onAccent else ink.text
    minimumHeight = dp(58); gravity = Gravity.CENTER
    pad(dp(if (big > 1.4f) 12 else 22), dp(11), dp(if (big > 1.4f) 12 else 22), dp(11))
    background = RippleDrawable(ColorStateList.valueOf(0x33808080), box(if (strong) ink.accent else Color.TRANSPARENT, if (strong) 0 else ink.edge, 30), box(Color.WHITE, 0, 30))
    put(label(s, 17f, fg, MEDIUM) { gravity = Gravity.CENTER })
    isClickable = true; isFocusable = true
    contentDescription = tr(s)
    setOnClickListener { tap() }
}

fun Context.link(s: CharSequence, ink: Ink, tap: () -> Unit): TextView = label(s, 15f, ink.text, MEDIUM) {
    minHeight = dp(48); gravity = Gravity.CENTER_VERTICAL; paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
    isClickable = true; isFocusable = true; setOnClickListener { tap() }
}

fun Context.card(ink: Ink, f: LinearLayout.() -> Unit): LinearLayout = col(18) { background = box(ink.panel); f() }

fun Context.rule(ink: Ink): View = View(this).apply { setBackgroundColor(ink.line); layoutParams = LinearLayout.LayoutParams(FILL, dp(1)) }

/** A row that goes somewhere. [end] sits on the right, a chevron when there's nothing else. */
fun Context.item(title: CharSequence, sub: CharSequence? = null, ink: Ink = Night, /** Its picture. Null only where a row is one of a list that has its picture on the row that opens it. */ icon: View?, end: View? = null, tap: (() -> Unit)? = null): View = ItemRow(this).apply {
    pictured = icon != null
    minimumHeight = dp(64); pad(0, dp(9), 0, dp(9))
    if (icon != null) put(icon, 0, WRAP)
    words = col { put(label(title, 16f, ink.text, MEDIUM)); if (!sub.isNullOrEmpty()) put(label(sub, 14f, ink.soft), 1) }
    put(words!!, if (icon != null) 14 else 0, 0, WRAP, 1f)
    (end ?: if (tap != null) icon(com.samisalah.zawiya.R.drawable.ic_next, ink.soft, 20) else null)?.let { put(it, 10, WRAP, WRAP) }
    if (tap != null) { isClickable = true; isFocusable = true; background = press(ink.text); contentDescription = if (sub.isNullOrEmpty()) tr(title) else t("{0}. {1}", tr(title), tr(sub)); setOnClickListener { tap() } }
}

/** A [button], which the tests know by its kind. */
class PlainButton(c: Context) : LinearLayout(c) {
    init { orientation = VERTICAL }
}

/** A row of settings, which says whether it came with a picture. */
class ItemRow(c: Context) : FitRow(c) {
    var pictured = false
}

/** A touch shows as a faint wash of the color of the words. */
fun press(words: Int = Night.text) = RippleDrawable(ColorStateList.valueOf((words and 0x00FFFFFF) or 0x22000000), null, android.graphics.drawable.ColorDrawable(Color.WHITE))

fun Context.icon(res: Int, tint: Int, size: Int = 24): View = android.widget.ImageView(this).apply {
    setImageResource(res); imageTintList = ColorStateList.valueOf(tint); layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)); minimumWidth = dp(size); minimumHeight = dp(size)
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

/** A setting that's on or off. */
fun Context.switch(title: CharSequence, sub: CharSequence?, on: Boolean, ink: Ink = Night, icon: View?, set: (Boolean) -> Unit): View {
    val s = SwitchView(this, on, ink)
    return (item(title, sub, ink, icon, s) { performSwitch(s, set) } as LinearLayout).apply {
        accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(v: View, i: AccessibilityNodeInfo) { super.onInitializeAccessibilityNodeInfo(v, i); i.className = "android.widget.Switch"; i.isCheckable = true; i.isChecked = s.on }
        }
    }
}
private fun performSwitch(s: SwitchView, set: (Boolean) -> Unit) { s.on = !s.on; s.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); set(s.on) }

@SuppressLint("ViewConstructor")
class SwitchView(c: Context, on: Boolean, private val ink: Ink) : View(c) {
    var on = on; set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(context.dp(56), context.dp(32))
    override fun onDraw(g: Canvas) {
        val h = height.toFloat(); val r = h / 2
        p.color = if (on) ink.accent else mix(ink.panel, ink.edge, if (ink.light) .8f else .45f); g.drawRoundRect(0f, 0f, width.toFloat(), h, r, r, p)
        p.color = if (on) ink.onAccent else WHITE; g.drawCircle(if (on != RTL) width - r else r, r, r - context.dp(4), p)
    }
}

/** Pick one of a few. */
fun <T> Context.pills(all: List<T>, now: T, name: (T) -> String, ink: Ink = Night, edge: Int = mix(ink.bg, ink.edge, .6f), set: (T) -> Unit): View = row {
    val measure = Paint().apply { typeface = MEDIUM; textSize = 15f * resources.displayMetrics.scaledDensity }
    all.forEachIndexed { i, v ->
        val t = tr(name(v)).toString()
        put(label(t, 15f, if (v == now) ink.onAccent else ink.text, MEDIUM) {
            gravity = Gravity.CENTER; height = dp(maxOf(48f, 36 * big)); isClickable = true; isFocusable = true; isSelected = v == now; pad(dp(5), 0, dp(5), 0)
            val long = t.length > 14; if (long) { maxLines = 2; textSize = 14f; setLineSpacing(0f, .95f) } else maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration((11 / big).toInt(), if (long) 14 else 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            background = box(if (v == now) ink.accent else Color.TRANSPARENT, if (v == now) 0 else edge, 24)
            setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); set(v) }
        }, if (i == 0) 0 else 7, 0, WRAP, (if (t.length > 14) measure.measureText(t) * .56f else measure.measureText(t)) + dp(34))
    }
}

/** A number with a minus and a plus. */
fun Context.stepper(what: String, value: String, ink: Ink, less: (() -> Unit)?, more: (() -> Unit)?): View = row {
    fun b(sign: String, d: String, f: (() -> Unit)?) = label(sign, 22f, if (f == null) mix(ink.panel, ink.text, .35f) else ink.text, MEDIUM) {
        gravity = Gravity.CENTER; minWidth = dp(48); minHeight = dp(48); background = box(Color.TRANSPARENT, if (f == null) ink.line else ink.edge, 24); contentDescription = d; isEnabled = f != null
        if (f != null) { isClickable = true; isFocusable = true; setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); f() } }
    }
    put(b("\u2212", t("Less: {0}", what), less), 0, WRAP); put(label(value, 16f, ink.text, MEDIUM) { gravity = Gravity.CENTER; minWidth = dp(64); maxWidth = dp(100) }, 4, WRAP); put(b("+", t("More: {0}", what), more), 4, WRAP)
}

fun Context.field(v: String, hint: String, ink: Ink = Night, lines: Int = 1) = android.widget.EditText(this).apply {
    setText(v); setHint(tr(hint)); textSize = 17f; typeface = TEXT; isSingleLine = lines == 1; if (lines > 1) { minLines = lines; gravity = Gravity.TOP }
    setTextColor(ink.text); setHintTextColor(mix(ink.panel, ink.soft, if (ink.light) .85f else .75f)); background = box(ink.panel, ink.edge, 14); pad(dp(16), dp(14), dp(16), dp(14)); minimumHeight = dp(52)
    textCursorDrawable = textCursorDrawable?.mutate()?.apply { setTint(ink.accent) }
    inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or if (lines > 1) android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0
}

/** Arabic, its meaning, and where it's from. */
fun LinearLayout.saying(s: com.samisalah.zawiya.core.Saying, ink: Ink, size: Float = 24f) {
    put(context.arabic(s.ar, ink.text, size)); if (recited(s.ar)) spelled(s.ar, ink); if (Say.meaning(s.en)) put(context.label(s.en, 15f, ink.soft), 6); put(context.label(Say.cite(s.cite), 13.5f, ink.gold, MEDIUM), 4)
}

/** Press and hold for three seconds. Used for the oath, so it can't happen by accident. */
@SuppressLint("ViewConstructor")
class HoldButton(c: Context, private val ink: Ink, what: String, /** Drawn as an edge only, for a hold that isn’t the main thing on the screen. */ private val outlined: Boolean = false, private val done: () -> Unit) : View(c) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = MEDIUM; textSize = c.resources.displayMetrics.scaledDensity * 17f }
    private val text = tr(what).toString()
    private var from = 0L
    private var fired = false

    init {
        isClickable = true; isFocusable = true
        contentDescription = t("{0}. Press and hold for three seconds.", text)
        minimumHeight = c.dp(68)
        accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(v: View, i: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(v, i); i.className = "android.widget.Button"
            }
        }
    }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), context.dp(68))

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { from = e.eventTime; fired = false; invalidate() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { from = 0; invalidate() }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onDraw(g: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val r = h / 2
        val part = if (from == 0L) 0f else ((android.os.SystemClock.uptimeMillis() - from) / HOLD_MS).coerceIn(0f, 1f)
        fun held(draw: () -> Unit) { g.save(); if (RTL) g.clipRect(w * (1 - part), 0f, w, h) else g.clipRect(0f, 0f, w * part, h); draw(); g.restore() }
        if (outlined) {
            val s = context.dp(1.5f).toFloat()
            fill.style = Paint.Style.STROKE; fill.strokeWidth = s; fill.color = ink.edge; g.drawRoundRect(s / 2, s / 2, w - s / 2, h - s / 2, r, r, fill); fill.style = Paint.Style.FILL
        } else {
            fill.color = ink.accent; g.drawRoundRect(0f, 0f, w, h, r, r, fill)
            fill.color = mix(ink.accent, ink.bg, .35f); held { g.drawRoundRect(0f, 0f, w, h, r, r, fill) }
        }
        words.color = if (outlined) ink.text else ink.onAccent
        var size = context.resources.displayMetrics.scaledDensity * 17f
        words.textSize = size
        while (words.measureText(text) > w - context.dp(28) && size > 20) { size -= 1f; words.textSize = size }
        val y = h / 2 - (words.descent() + words.ascent()) / 2
        g.drawText(text, w / 2, y, words)
        // on an edge only button the part held fills in warm, and the words turn dark on it
        if (outlined && part > 0f) held { fill.color = ink.accent; g.drawRoundRect(0f, 0f, w, h, r, r, fill); words.color = ink.onAccent; g.drawText(text, w / 2, y, words) }
        if (from != 0L && !fired) {
            if (part >= 1f) { fired = true; performHapticFeedback(HapticFeedbackConstants.CONFIRM); post(done) } else postInvalidateOnAnimation()
        }
    }

    private companion object { const val HOLD_MS = 3000f }
}
