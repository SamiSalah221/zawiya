package com.samisalah.zawiya.guard

import android.annotation.SuppressLint
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.WindowManager
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.Trying
import com.samisalah.zawiya.ui.LockView

/**
 * The closed phone for ten seconds, to see that it works.
 *
 * It's kept apart from the real lock on purpose. It's a window of its own, it only exists in memory, and nothing it does is written
 * down or logs a prayer. It comes down by its own timer, by the count on the screen, by the lock's own loop, when the screen goes off,
 * when a call comes, and when the lock service stops or starts. If all of that is stuck, the app closes itself, and the window goes with it.
 */
object Trial {
    /** What LockView is told to draw. [began] is milliseconds since the phone started. */
    data class Shown(val slot: Slot, val began: Long) : Lock { val left: Int get() = Trying.left(began, SystemClock.elapsedRealtime()) }

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var view: View? = null
    private var wm: WindowManager? = null
    @Volatile private var began = 0L
    val on: Boolean get() = view != null

    /** Whether the last one was seen: it ran its full time, or they tapped something on it. A call or the screen going off doesn't count. */
    var seen = false; private set
    private fun done() { if (on) seen = true; end() }
    private val host = object : LockView.Host {
        override fun changed() = done()
        override fun openAllowed(which: Apps.Tool, to: Spot?) = done()
    }
    private val down = Runnable { done() }
    private var step: Runnable? = null

    /** The prayer it shows as an example. */
    fun example(now: Long = App.now()): Slot = Engine.around(now).first { it.adhan > now }

    @SuppressLint("InlinedApi")
    fun start(s: GuardService): Boolean {
        end(); seen = false
        try {
            val lock = Shown(example(), SystemClock.elapsedRealtime()); val v = LockView(s, host).apply { update(lock, null, 0L) }
            val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.OPAQUE)
            lp.fitInsetsTypes = 0; lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; lp.title = "zawiya-test"
            // the ways down are set before it goes up
            began = lock.began; main.postDelayed(down, Trying.SECS * 1000L)
            step = object : Runnable { override fun run() { look(false); if (on) { try { v.update(lock, null, 0L) } catch (e: Exception) { end() }; main.postDelayed(this, 250) } } }.also { main.postDelayed(it, 250) }
            wm = s.getSystemService(WindowManager::class.java); view = v; wm!!.addView(v, lp)
            if (App.fixedNow == null) last(lock.began)
            return true
        } catch (e: Exception) { Log.e("Zawiya", "test", e); end(); return false }
    }

    /** Only for a main thread that hangs with the test up. Android takes an app's windows down when it closes. */
    private fun last(mine: Long) = Thread { SystemClock.sleep(Trying.SECS * 1000L + 8000); if (view != null && began == mine) Process.killProcess(Process.myPid()) }.apply { isDaemon = true }.start()

    /** [free] is anything that should win over a test, like a call. */
    fun look(free: Boolean) { if (!on) return; if (Trying.over(began, SystemClock.elapsedRealtime())) done() else if (free) end() }

    fun end() {
        main.removeCallbacks(down); step?.let(main::removeCallbacks); step = null
        val v = view ?: return
        view = null
        v.visibility = View.GONE
        try { wm?.removeViewImmediate(v) } catch (e: Exception) { Log.w("Zawiya", "test", e); runCatching { wm?.removeView(v) } }
        wm = null
    }
}
