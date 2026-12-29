package com.samisalah.zawiya.guard

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Hand
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Rest
import com.samisalah.zawiya.core.Rests
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Sticker
import com.samisalah.zawiya.ui.RestActivity
import org.json.JSONObject
import java.time.LocalDate

/**
 * The phone in its stand: set down by a sticker, a button or from the app, and picked up again. The rules are in core/Rest.kt.
 *
 * It never opens or closes the phone. The lock goes by the prayer alone and doesn't look in here, and the only thing here that
 * logs a prayer is [yes], which only the button he holds can reach. Everything runs on the main thread.
 */
object Stand {
    /** What reading a sticker came to: resting, one this phone hasn't met, one it knows with the stand switched off, or nothing. */
    enum class Read { RESTS, NEW, OFF, NOTHING }

    private const val WHY = "stand"
    private val main = Handler(Looper.getMainLooper())
    private var loaded = false
    private var now: Rest? = null
    private var ended = 0L
    private var shown = 0L
    /** A sticker this phone hasn't met, until he says whether to use it. */
    var stranger: String? = null
    /** The resting screen, while it's the one in front. */
    internal var screen: (() -> Unit)? = null

    val rest: Rest? get() {
        // it's kept over the app being stopped, but not over the phone restarting: then the closed phone asks as it always does
        if (!loaded) { loaded = true; now = try { bring(App.prefs.standNow) } catch (e: Exception) { null }; if (now == null && App.prefs.standNow.isNotEmpty()) App.prefs.standNow = "" }
        return now
    }
    val active: Boolean get() = rest != null

    // ---- setting it down ----

    /** What a sticker says. Android only lets its own NFC service send these, and past that, only an address this phone knows does anything. */
    fun read(link: String?): Read {
        val id = Sticker.id(link) ?: return Read.NOTHING
        if (id !in App.prefs.stands) { stranger = id; return Read.NEW }
        if (!App.prefs.standOn) return Read.OFF
        return if (put(App.app, true)) Read.RESTS else Read.NOTHING
    }

    /** Sets it down. False when it was a sticker read just after he picked the phone up. */
    fun put(c: Context, sticker: Boolean = false): Boolean {
        tick()
        val t = App.now(); val r = rest
        if (r != null) set(r.again(t))
        else {
            if (sticker && t - ended in 0 until Rest.AFTER) return false
            // until Zawiya knows where the phone is, no prayer times are its own
            val slots = if (App.prefs.placed) Engine.around(t) else emptyList()
            val m = Rests.meant(Engine.gate(t), t, slots, App.store.prayers(Engine.date(t).minusDays(1).toString()), Engine.resting)
            hand.forget(); set(Rests.start(t, m, Engine.travelling, slots.map { it.adhan }.filter { it > t }.minOrNull()))
        }
        show(c); return true
    }

    /** Under the closed phone too, so it's already there if the lock opens while the phone still rests. */
    private fun show(c: Context) { shown = App.now(); try { c.startActivity(Intent(c, RestActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)) } catch (e: Exception) { } }

    /** He's holding the phone to the sticker to write it, so reading it means nothing for a moment. */
    fun pause() { ended = App.now() }

    // ---- picking it up ----

    fun tap() { rest?.let { set(it.tap(App.now())) } }
    fun touch() { rest?.let { now = it.touch(App.now()) } }
    /** Unlocked, or carried while the screen was off. */
    fun handled() { rest?.let { set(it.handled(App.now())) } }
    /** Looks at the time. */
    fun tick() { rest?.let { r -> val n = r.tick(App.now(), eyes.isEmpty() || accelerometer != null); set(if (n.asks && done(n)) n.done() else n) } }
    /** He'd rather stop, or he hasn't prayed yet. */
    fun stop() { rest?.let { set(it.done()) } }

    /** His word, after holding the button. [both] is for a journey. */
    fun yes(both: Boolean) { val r = rest ?: return; if (!r.asks) return; slot(r)?.let { Engine.swore(it, r.late, both) }; stop() }

    fun slot(r: Rest): Slot? = r.prayer?.let { k -> try { Engine.slots(LocalDate.parse(k.substringBefore('/'))).firstOrNull { it.key == k } } catch (e: Exception) { null } }
    private fun rec(r: Rest) = r.prayer?.let { App.store.prayers(it.substringBefore('/'))[it] }
    private fun done(r: Rest) = rec(r)?.doneAt != null

    /** He went somewhere else on his phone. A closed phone has nowhere to go, so there it stays. */
    fun left() { if (!(GuardService.running && Engine.lock() != null)) stop() }

    /** The lock service looks here when nothing is closed. Being in another app, with no call going, means the phone was picked up. */
    fun follow(c: Context) {
        val r = rest ?: return; val t = App.now()
        if (screen != null || busy() || t - shown in 0..4_000L) return
        val n = r.handled(t); if (n.asks) { set(n); show(c) } else stop()
    }

    /** The screen went off, or he unlocked it. */
    fun turned(action: String?) = when (action) { Intent.ACTION_SCREEN_OFF -> dark(); Intent.ACTION_USER_PRESENT -> { disarm(); handled() }; else -> Unit }

    /** When it ends by itself, for the alarm. */
    val ends: Long? get() = rest?.until

    /** Runs with every alarm, and first thing after a restart. */
    fun tidy() { tick(); if (!active) Quiet.off(WHY) }

    private fun set(n: Rest) {
        val was = now; now = n.takeIf { !it.over }
        if (was?.phase == now?.phase && was?.down == now?.down) return
        if (was?.phase == Rest.Phase.PLACED && n.phase == Rest.Phase.RESTING) settled(n)
        App.prefs.standNow = now?.let(::keep) ?: ""
        if (was != null && now == null) { ended = App.now(); disarm(); Quiet.off(WHY) }
        if (was == null || now == null) Beat.schedule(App.app)
        sense(); screen?.invoke(); GuardService.poke()
    }

    /** It lies still. Only now does anything change: a sticker brushed in passing leaves no trace. */
    private fun settled(r: Rest) {
        hand.rests(); Quiet.on(WHY)
        if (r.home && rec(r).let { it?.doneAt == null && it?.plan != Plan.HOME }) slot(r)?.let { Engine.plan(it, Plan.HOME) }
    }

    // ---- over a restart ----

    private fun boots() = Settings.Global.getInt(App.app.contentResolver, Settings.Global.BOOT_COUNT, 0)
    private fun keep(r: Rest) = JSONObject().put("boots", boots()).put("phase", r.phase.name).put("prayer", r.prayer ?: "").put("late", r.late).put("home", r.home).put("needs", r.needs).put("from", r.from).put("until", r.until).put("down", r.down).put("lifted", r.lifted).toString()
    private fun bring(s: String): Rest? { if (s.isEmpty()) return null; val o = JSONObject(s); if (o.getInt("boots") != boots()) return null
        return Rest(Rest.Phase.valueOf(o.getString("phase")), o.getString("prayer").ifEmpty { null }, o.getBoolean("late"), o.getBoolean("home"), o.getLong("needs"), o.getLong("from"), o.getLong("until"), o.getLong("down"), o.getLong("lifted")) }
    /** As if the app had just started. */
    internal fun forget() { main.removeCallbacksAndMessages(null); eyes.clear(); now = null; sense(); disarm(); loaded = false; ended = 0L; shown = 0L; stranger = null; screen = null; hand.forget() }

    // ---- noticing it move ----

    private val hand = Hand()
    private val eyes = HashSet<Any>()
    private var feeling = false
    private val sensors: SensorManager? get() = App.app.getSystemService(SensorManager::class.java)
    private val accelerometer: Sensor? get() = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val feel = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val r = rest ?: return
            // a ringing phone shakes itself, and answering it isn't leaving
            if (busy()) return
            felt(hand.moving(e.timestamp / 1_000_000, e.values[0], e.values[1], e.values[2], r.phase == Rest.Phase.RESTING))
        }
        override fun onAccuracyChanged(s: Sensor, a: Int) = Unit
    }

    internal fun felt(moving: Boolean) { rest?.let { set(it.feel(App.now(), moving)) } }

    /** A resting screen came into view, or went. The sensor runs only while one is showing. */
    fun watch(who: Any, on: Boolean) { if (on) eyes.add(who) else eyes.remove(who); sense() }
    private fun sense() {
        val want = active && eyes.isNotEmpty(); if (want == feeling) return
        feeling = want
        if (!want) sensors?.unregisterListener(feel) else accelerometer?.let { sensors?.registerListener(feel, it, SensorManager.SENSOR_DELAY_NORMAL, main) }
    }
    internal val watching: Boolean get() = feeling

    /** With the screen off Android stops sending this to apps, so it waits for a sensor that can wake the phone, where there is one. Unlocking does the same job. */
    private val carried = object : TriggerEventListener() { override fun onTrigger(e: TriggerEvent) { armed = null; main.post { handled() } } }
    private var armed: Sensor? = null
    private fun dark() {
        rest?.let { set(it.slept(App.now())) }
        if (armed != null || rest?.phase != Rest.Phase.RESTING) return
        val s = sensors?.getDefaultSensor(Sensor.TYPE_MOTION_DETECT, true) ?: sensors?.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION) ?: return
        if (runCatching { sensors?.requestTriggerSensor(carried, s) }.getOrNull() == true) armed = s
    }
    private fun disarm() { armed?.let { s -> runCatching { sensors?.cancelTriggerSensor(carried, s) } }; armed = null }

    /** Ringing, or in a call. */
    fun busy(): Boolean = App.app.getSystemService(AudioManager::class.java).mode.let { it == AudioManager.MODE_RINGTONE || it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION }
}
