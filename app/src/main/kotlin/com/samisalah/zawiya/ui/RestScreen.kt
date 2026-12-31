package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.media.AudioManager
import android.os.Bundle
import android.os.PowerManager
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ScrollView
import android.window.OnBackInvokedDispatcher
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Drift
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Rest
import com.samisalah.zawiya.core.Road
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Stand

/**
 * What the phone shows in its stand: the prayer's name, barely lit, and nothing else. Picked up, it becomes the question.
 * The same view sits over the closed phone and in [RestActivity].
 */
@SuppressLint("ViewConstructor")
class RestView(c: Context, private val changed: () -> Unit) : FrameLayout(c) {
    private var key = ""
    private var face: View? = null
    private var hint: View? = null
    private val beat = object : Runnable { override fun run() { Stand.tick(); look(); postDelayed(this, 1000L) } }

    init { layoutDirection = if (RTL) LAYOUT_DIRECTION_RTL else LAYOUT_DIRECTION_LTR; isClickable = true; setBackgroundColor(Color.BLACK); setOnClickListener { Stand.tap(); look() } }

    // the motion sensor runs only while this can be seen
    override fun onVisibilityAggregated(seen: Boolean) { super.onVisibilityAggregated(seen); see(seen) }
    override fun onDetachedFromWindow() { see(false); super.onDetachedFromWindow() }
    private fun see(on: Boolean) { Stand.watch(this, on); removeCallbacks(beat); if (on) post(beat) }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean { Stand.touch(); return super.dispatchTouchEvent(e) }

    fun look() {
        val r = Stand.rest ?: return
        val dark = r.phase == Rest.Phase.PLACED || r.phase == Rest.Phase.RESTING
        // a rest with no prayer can last all night, so the screen goes off by itself after a while. A question can too
        keepScreenOn = if (dark) r.prayer != null || App.now() - r.from < 2 * MIN else r.early
        light(if (dark && !Stand.busy()) DIM else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        val k = "${if (dark) "dark" else if (r.asks) "asks" else "early"} ${r.prayer}"
        if (k != key) { key = k; removeAllViews(); face = null; hint = null; if (dark) dark(r) else if (r.asks) asks(r) else early(r); if (isAttachedToWindow) { alpha = .3f; animate().alpha(1f).setDuration(350).start() } }
        if (dark) {
            // the closed phone's wall is pale by day and had turned the clock's letters dark
            runCatching { windowInsetsController?.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS) }
            val (x, y) = Drift.at((App.now() - r.from) / 4_000 * 4_000); face?.translationX = context.dp(x).toFloat(); face?.translationY = context.dp(y).toFloat()
            hint?.let { h -> if (r.phase == Rest.Phase.RESTING && h.alpha == 1f) h.animate().alpha(0f).setDuration(1500).start() else if (r.phase == Rest.Phase.PLACED) h.alpha = 1f }
        }
    }

    private fun name(r: Rest) = r.prayer?.substringAfter('/') ?: "zawiya"

    private fun dark(r: Rest) {
        setBackgroundColor(Color.BLACK); contentDescription = t("Resting. Double tap when you’re done.")
        val light = Skin.SHUT_DAY.gold
        face = KhattView(context, name(r), mix(Color.BLACK, light, .62f), 104, 250).also { addView(it, LayoutParams(WRAP, WRAP, Gravity.CENTER)) }
        hint = context.label(if (r.prayer == null) "Quiet until you pick it up." else "Pick it up when you’ve prayed.", 15f, mix(Color.BLACK, WHITE, .62f)) { gravity = Gravity.CENTER; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
            .also { addView(it, LayoutParams(FILL, WRAP, Gravity.BOTTOM).apply { setMargins(context.dp(32), 0, context.dp(32), context.dp(96)) }) }
    }

    /** Everything that isn't dark, under the same wall and arch as the closed phone. */
    private fun lit(r: Rest, f: android.widget.LinearLayout.(Ink) -> Unit) {
        val hour = r.prayer?.let { Hours.of(name(r)) } ?: Skin.hour()
        val ink = Skin.of(hour.inside); setBackgroundColor(ink.bg); contentDescription = null
        addView(ShutColumn(context).apply {
            put(ArchHead(context, ink, name(r), minOf(300, resources.configuration.screenHeightDp * 3 / 8), context.statusTop(), hour))
            addView(ScrollView(context).apply { isFillViewport = true; isVerticalScrollBarEnabled = false; addView(context.col {
                gravity = Gravity.CENTER_VERTICAL; pad(context.dp(28), 0, context.dp(28), context.dp(40))
                f(ink)
            }) }, android.widget.LinearLayout.LayoutParams(FILL, 0, 1f))
        }, LayoutParams(FILL, FILL))
    }

    private fun asks(r: Rest) = lit(r) { ink ->
        val s = Stand.slot(r); val name = s?.prayer?.label ?: ""; val next = s?.let { Road.with(it.prayer) }
        put(context.title(t("Did you pray {0}?", name), ink, 30f).apply { gravity = Gravity.CENTER; accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE }, 26)
        // the same words and the same hold as the closed phone
        put(context.body(if (App.prefs.swears) "You’re swearing by Allah, so only hold this once it’s true." else "Only hold this once it’s true.", ink).apply { gravity = Gravity.CENTER }, 10)
        put(HoldButton(context, ink, if (App.prefs.swears) t("Wallahi, I have prayed {0}", name) else t("I have prayed {0}", name)) { answer { Stand.yes(false) } }, 26)
        if (Engine.travelling && !r.late && next != null) put(HoldButton(context, ink, if (App.prefs.swears) t("Wallahi, {0} and {1} together", name, next.label) else t("I have prayed {0} and {1} together", name, next.label), true) { answer { Stand.yes(true) } }, 10)
        put(context.link("Not yet", ink) { answer { Stand.stop() } }.apply { gravity = Gravity.CENTER; minWidth = context.dp(48) }, 14, WRAP)
        (getChildAt(childCount - 1).layoutParams as android.widget.LinearLayout.LayoutParams).gravity = Gravity.CENTER_HORIZONTAL
    }

    /** Too soon to have prayed. It doesn't say so. */
    private fun early(r: Rest) = lit(r) { ink ->
        put(context.title("Still resting", ink, 28f).apply { gravity = Gravity.CENTER; accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE }, 26)
        put(context.body("Set it back down whenever you’re ready, and it carries on.", ink, 17f).apply { gravity = Gravity.CENTER }, 10)
        put(context.button("Stop resting", ink, false) { answer { Stand.stop() } }, 28)
    }

    private fun answer(f: () -> Unit) { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); f(); changed() }

    private var level = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    /** The window's own brightness, in the lock's window or the activity's. The phone's setting isn't touched. */
    internal fun light(x: Float) {
        if (x == level || !isAttachedToWindow) return
        level = x
        val a = context as? Activity
        if (a != null) { a.window.attributes = a.window.attributes.apply { screenBrightness = x }; return }
        val lp = rootView.layoutParams as? WindowManager.LayoutParams ?: return
        lp.screenBrightness = x; runCatching { context.getSystemService(WindowManager::class.java).updateViewLayout(rootView, lp) }
    }

    private companion object { const val DIM = .04f }
}

/** Lays the resting screen over the closed one while the phone is in its stand. True while it's there. */
internal fun FrameLayout.rests(changed: () -> Unit): Boolean {
    Stand.tick()
    val v = findViewWithTag<RestView>("rest"); val under = getChildAt(0)
    if (!Stand.active) { if (v != null) { v.light(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE); removeView(v); under?.visibility = View.VISIBLE }; return false }
    (v ?: RestView(context, changed).also { it.tag = "rest"; under?.visibility = View.INVISIBLE; addView(it, FrameLayout.LayoutParams(FILL, FILL)) }).look()
    return true
}

/** "Phone's down", for a phone that doesn't read stickers or a person who doesn't have one. Null while the stand is off. */
internal fun Context.phoneDown(ink: Ink, changed: () -> Unit): View? =
    if (!App.prefs.standOn) null else choice("Phone’s down", ink, false, Pic.STAND, "Goes quiet until you pick it up") { Stand.put(this); changed() }

/** The resting screen when the phone isn't closed, and what's under it when it is. Only Zawiya can open it. */
class RestActivity : Activity() {
    private lateinit var view: RestView
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val modes = AudioManager.OnModeChangedListener { runOnUiThread { look() } }
    private val here: () -> Unit = { look() }
    private var slept = false
    private var leaving = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.setBackgroundDrawable(ColorDrawable(Color.BLACK)); window.setDecorFitsSystemWindows(false)
        window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
        view = RestView(this) { look() }; setContentView(view)
        window.insetsController?.apply { hide(WindowInsets.Type.systemBars()); systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { if (Stand.rest?.phase == Rest.Phase.LIFTED) Stand.stop() else Stand.tap(); look() }
    }

    override fun onStart() {
        super.onStart(); Stand.screen = here; runCatching { audio.addOnModeChangedListener(mainExecutor, modes) }
        // it comes back only once the phone is unlocked, and nobody unlocks a phone they aren't holding
        if (slept) { slept = false; Stand.handled() }
        look()
    }
    override fun onNewIntent(i: android.content.Intent) { super.onNewIntent(i); look() }
    override fun onResume() { super.onResume(); leaving = false }
    override fun onUserLeaveHint() { super.onUserLeaveHint(); leaving = true }

    override fun onStop() {
        super.onStop(); if (Stand.screen === here) Stand.screen = null
        runCatching { audio.removeOnModeChangedListener(modes) }
        when {
            isFinishing || isChangingConfigurations || !Stand.active -> Unit
            !getSystemService(PowerManager::class.java).isInteractive -> { slept = true; Stand.turned(android.content.Intent.ACTION_SCREEN_OFF) }
            // a call comes over it and goes again
            Stand.busy() -> Unit
            // an alarm or another app over a rest with no prayer means he's up
            leaving || Stand.rest?.prayer == null -> Stand.left()
        }
    }

    private fun look() { if (Stand.active) view.look() else if (!isFinishing) finishAndRemoveTask() }
}
