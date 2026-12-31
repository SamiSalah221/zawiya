package com.samisalah.zawiya.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Paint
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Gate
import com.samisalah.zawiya.core.Hour
import com.samisalah.zawiya.core.MIN
import com.samisalah.zawiya.core.Plan
import com.samisalah.zawiya.core.Reports
import com.samisalah.zawiya.core.Road
import com.samisalah.zawiya.core.Saying
import com.samisalah.zawiya.core.Slot
import com.samisalah.zawiya.core.Spot
import com.samisalah.zawiya.core.Texts
import com.samisalah.zawiya.core.slot
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.Apps
import com.samisalah.zawiya.guard.Closing
import com.samisalah.zawiya.guard.AtMasjid
import com.samisalah.zawiya.guard.Due
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Heart
import com.samisalah.zawiya.guard.Lock
import com.samisalah.zawiya.guard.OtherMasjid
import com.samisalah.zawiya.guard.Trial
import com.samisalah.zawiya.guard.Walk

/** The closed phone. Drawn by GuardService over everything else. No typing: a keyboard can't appear above it. */
@SuppressLint("ViewConstructor")
class LockView(ctx: Context, private val host: Host) : FrameLayout(ctx) {
    interface Host {
        /** Something was answered, so look again at whether the phone should be closed. */
        fun changed()
        fun openAllowed(which: Apps.Tool, to: Spot? = null)
    }

    private var ink = Skin.shut()
    /** The sky over what's on screen now. The whole screen takes its colors. */
    private var hour: Hour = Hours.ISHA
    private val crown = ctx.col()
    private val content = ctx.col()
    private val dock = ctx.row()
    // the soft edge shows there's more under it
    private val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; isFillViewport = true; isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(ctx.dp(28)) }
    private lateinit var whole: LinearLayout
    /** The prayer guide, in the place of everything between the top of the screen and the apps that stay open. */
    private var guide: GuideView? = null
    private var key = ""
    private var live: () -> Unit = {}
    private lateinit var lock: Lock
    private var metres: Float? = null
    private var since = 0L

    private var reason: String? = null
    private var choosing = false
    private var exitAt = 0L
    /** A tool he tapped before saying which app it is. */
    private var picking: Apps.Tool? = null
    /** The prayer they're saying they're at another masjid for, and the time they tapped for when it starts. */
    private var visiting: String? = null
    private var told: Long? = null
    private val barTop: Int
    private val barBottom: Int

    init {
        isFocusableInTouchMode = true; layoutDirection = if (RTL) LAYOUT_DIRECTION_RTL else LAYOUT_DIRECTION_LTR
        bars().let { barTop = it.first; barBottom = it.second }
        scroll.addView(content)
        addView(ShutColumn(ctx).apply {
            whole = this
            put(crown)
            put(scroll, 0, FILL, 0, 1f)
            put(dock, 6)
            put(ctx.label("Emergency exit", 15f, WHITE, MEDIUM) { gravity = Gravity.CENTER; paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG; minHeight = ctx.dp(52); isClickable = true; isFocusable = true; tag = "exit"; setOnClickListener {
                if (lock is Trial.Shown) host.changed()
                // the phone has already opened by itself and only the guide is holding it, so this just opens it
                else if (guide != null && Engine.lock() == null) { Walk.end(); host.changed() }
                else { choosing = true; redraw() }
            } })
            pad(0, 0, 0, barBottom)
        }, LayoutParams(FILL, FILL))
        content.pad(ctx.dp(24), ctx.dp(12), ctx.dp(24), ctx.dp(8))
    }

    private fun bars(): Pair<Int, Int> = try {
        val i = context.getSystemService(WindowManager::class.java).currentWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        i.top to i.bottom
    } catch (e: Exception) { context.dp(40) to context.dp(24) }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean =
        if (e.keyCode == KeyEvent.KEYCODE_BACK) {
            if (e.action == KeyEvent.ACTION_UP && guide != null) { Walk.touch(); guide?.back() }
            else if (e.action == KeyEvent.ACTION_UP && (choosing || reason != null || picking != null || visiting != null)) cancelExit()
            true
        } else super.dispatchKeyEvent(e)

    fun update(real: Lock, m: Float?, searchingSince: Long) {
        lock = real; metres = m; since = searchingSince
        if (rests { host.changed() }) { reason = null; choosing = false; picking = null; visiting = null; key = ""; return }
        // the prayer on screen moved on, so what they were about to say is dropped
        if (visiting != null && (real as? Lock.Prayer)?.gate?.slot.let { it == null || it.key != visiting || !OtherMasjid.may(it) }) { visiting = null; told = null }
        Walk.aside = choosing || reason != null
        // the next prayer waits while they're in the guide
        val l = Walk.over(real) ?: real
        val here = (l as? Lock.Prayer)?.gate?.slot
        // it moved on to another prayer
        if (!Walk.aside && l is Lock.Prayer && Walk.slot.let { it != null && it.key != here?.key }) Walk.end()
        val walking = here != null && Walk.slot?.key == here.key && !Walk.away && !choosing && reason == null && picking == null && visiting == null
        val k = if (walking) "guide ${here!!.key}" else when {
            reason != null -> "wait"
            choosing -> "why"
            picking != null -> "pick ${picking!!.id}"
            visiting != null -> "there $visiting $told"
            l is Lock.Scroll -> "scroll ${l.until}"
            l is Lock.Focus -> "focus ${l.until}"
            l is Lock.Away -> "away ${l.due.key} ${stuck()}"
            l is Trial.Shown -> "trial"
            else -> gateKey((l as Lock.Prayer).gate) + Heart.key()
        } + AtMasjid.mark()
        if (k != key) {
            key = k; crown.removeAllViews(); content.removeAllViews(); live = {}
            guide?.let(whole::removeView); guide = null; scroll.visibility = VISIBLE
            if (walking) walk() else build()
            tools()
        }
        live()
    }

    private fun redraw() { key = ""; update(lock, metres, since) }

    private fun walk() {
        Walk.up()
        val v = GuideView(context, Walk.closed!!, Walk.slot, object : GuideView.Host {
            override val keeps = true
            override val colors = Walk.slot?.let { Skin.of(Hours.of(it.prayer.id).inside) }
            override fun leave() { Walk.leave(); redraw(); host.changed() }
            override fun prayed() { Walk.end(); redraw(); host.changed() }
            override fun touched() = Walk.touch()
        })
        // the guide settled its colors as it was made
        paint(v.ink)
        crown.put(View(context), 0, FILL, barTop)
        guide = v; scroll.visibility = GONE
        whole.addView(v, whole.indexOfChild(scroll), LinearLayout.LayoutParams(FILL, 0, 1f))
    }

    private fun gateKey(g: Gate): String = when (g) {
        is Gate.Ask -> "ask ${g.slot.key} ${App.now() >= g.slot.adhan}"
        is Gate.GoToMasjid -> "go ${g.slot.key} ${stuck()}"
        is Gate.PrayHome -> "home ${g.slot.key} ${App.now() >= g.oathFrom}"
        is Gate.PrayLate -> "late ${g.slot.key}"
        is Gate.Open -> "open"
    }

    /** GPS has had two minutes and still can't confirm it, or it's close but not close enough. */
    private fun stuck(): Boolean = App.now() - since > 2 * MIN && (metres.let { it == null || it < 500f })

    private fun build() {
        val l = lock
        // one prayer's screen wears that prayer's sky, whatever time it is by now. Anything else goes by the clock
        val about = when (l) { is Lock.Prayer -> l.gate.slot; is Trial.Shown -> l.slot; else -> null }
        hour = about?.let { Hours.of(if (it.jumuah) "jumuah" else it.prayer.id) } ?: Skin.hour()
        paint(Skin.of(hour.inside))
        when {
            reason != null -> waiting()
            choosing -> whyLeave()
            picking != null -> pick(picking!!)
            visiting != null -> there((l as Lock.Prayer).gate.slot!!)
            l is Lock.Scroll -> scroll(l.until)
            l is Lock.Focus -> focus(l)
            l is Lock.Away -> away(l.due)
            l is Trial.Shown -> trial()
            else -> when (val g = (l as Lock.Prayer).gate) {
                is Gate.Ask -> ask(g.slot)
                is Gate.GoToMasjid -> go(g)
                is Gate.PrayHome -> pray(g.slot, g.oathFrom, false)
                is Gate.PrayLate -> pray(g.slot, 0L, true)
                is Gate.Open -> Unit
            }.also { byItself() }
        }
        if (!choosing && reason == null && picking == null && visiting == null) context.masjidCard(ink, ((l as? Lock.Prayer)?.gate)) { host.changed() }?.let { content.addView(it, 0) }
    }

    private fun paint(i: Ink) {
        ink = i; setBackgroundColor(i.bg)
        (findViewWithTag<TextView>("exit"))?.apply { setTextColor(i.text); visibility = if (choosing || reason != null) INVISIBLE else VISIBLE }
        dock.visibility = if (choosing || reason != null || picking != null) GONE else VISIBLE
    }

    /** The apps that open while everything else is closed. */
    private fun tools() {
        dock.removeAllViews(); dock.pad(context.dp(12), 0, context.dp(12), 0)
        val all = Apps.dock().map { t -> Triple(t.label, when (t) { Apps.Tool.QURAN -> Pic.QURAN; Apps.Tool.MAPS -> Pic.PIN; Apps.Tool.ADHKAR -> Pic.BEADS; Apps.Tool.CLOCK -> Pic.CLOCK; Apps.Tool.CALLS -> Pic.CALL }) { tool(t) } }
        // on a short phone the guide needs the room, and the apps stand as their pictures alone
        val short = guide != null && resources.configuration.screenHeightDp < 560
        for ((n, i, f) in all) dock.put(context.col {
            gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = t(n); minimumHeight = context.dp(if (short) 52 else 72)
            put(context.picTile(i), 0, context.dp(52), context.dp(44))
            if (!short) put(context.label(n, 13.5f, ink.text) { gravity = Gravity.CENTER; snug(); setPadding(context.dp(3), 0, context.dp(3), 0) }, 3)
            setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); f() }
        }, 0, 0, WRAP, 1f)
    }

    private fun tool(t: Apps.Tool) {
        if (lock is Trial.Shown) return host.changed()
        if (Apps.mine(context, t) == null && Apps.candidates(context, t).isNotEmpty()) { picking = t; redraw() }
        else host.openAllowed(t, (lock as? Lock.Away)?.due?.spot)
    }

    private fun pick(t: Apps.Tool) {
        plain(t("Which one is your {0} app?", if (t == Apps.Tool.CALLS) "calls" else t.label), "Zawiya remembers it. You can change it under Apps.")
        Apps.candidates(context, t).take(6).forEachIndexed { i, (p, n) -> act(appChoice(p, n) { Apps.pick(t, p); picking = null; redraw(); host.openAllowed(t, (lock as? Lock.Away)?.due?.spot) }, if (i == 0) 24 else 10) }
        content.put(context.link("Never mind", ink) { cancelExit() }, 10)
    }

    /** An app to pick, with its own icon. */
    private fun appChoice(pkg: String, name: String, tap: () -> Unit): View {
        val own = runCatching { context.packageManager.getApplicationIcon(pkg) }.getOrNull() ?: return context.choice(name, ink, false, Pic.APPS, tap = tap)
        return context.choice(name, ink, false, ink.line, own, 48, 48, tap = tap)
    }

    /** The sky with the prayer's name, and a line under it that can change. */
    private fun head(s: Slot, line: String): ArchHead {
        val m = ArchHead(context, ink, if (s.jumuah) "jumuah" else s.prayer.id, minOf(300, resources.configuration.screenHeightDp * 3 / 8), barTop, hour)
        crown.put(m); m.line = line; return m
    }

    /** Screens that aren't about a prayer. */
    private fun plain(big: String, more: String): TextView {
        crown.put(ArchHead(context, ink, null, 150, barTop, hour))
        content.put(context.title(big, ink, 32f).centred())
        return context.body(more, ink, 17f).centred().also { content.put(it, 10) }
    }

    private fun act(v: View, top: Int = 12) = content.put(v, top)

    // ---- prayer ----

    private fun ask(s: Slot) {
        val now = App.now(); val lead = App.prefs.lead * MIN
        val h = head(s, "")
        content.put(context.title("Masjid or home?", ink, 30f).centred())
        if (s.jumuah) {
            h.line = t("Jumu’ah")
            content.put(context.body("Which khutbah are you going to?", ink, 17f).centred(), 6)
            s.iqamahs.filter { it > now - 30 * MIN }.forEachIndexed { i, t ->
                act(context.choice(t("Khutbah at {0}", Engine.hm(t)), ink, i == 0, Pic.MINBAR, closes(t - lead)) { Engine.plan(s, Plan.MASJID, t); host.changed() }, if (i == 0) 20 else 10)
            }
        } else {
            val iq = s.iqamahs.first(); val about = if (s.estimated) t("about ") else ""
            live = {
                val m = (iq - App.now()) / MIN
                h.line = if (m >= 0) t("Iqamah in {0}", Reports.dur((m * 60).toInt().coerceAtLeast(60))) else t("Iqamah was {0}", Engine.hm(iq))
            }
            content.put(context.body(if (now < s.adhan) t("Adhan at {0}. Iqamah is at {1}{2}.", Engine.hm(s.adhan), about, Engine.hm(iq)) else t("Adhan was {0}. Iqamah is at {1}{2}.", Engine.hm(s.adhan), about, Engine.hm(iq)), ink, 17f).centred(), 6)
            act(context.choice("Going to the masjid", ink, true, Pic.MASJID, closes(iq - lead)) { Engine.plan(s, Plan.MASJID, iq); host.changed() }, 20)
        }
        act(context.choice(if (s.jumuah) "Praying Dhuhr at home" else "Praying at home", ink, false, Pic.HOME, if (Closing.gentle) Closing.home(s) else if (now < s.adhan) "Phone closes at the adhan until you’ve prayed" else "Phone stays closed until you’ve prayed") {
            Engine.plan(s, Plan.HOME); host.changed()
        }, 10)
        if (OtherMasjid.may(s)) act(context.choice("I’m already at a masjid", ink, false, Pic.PIN, "One you haven’t saved") { visit(s) }, 10)
        dua(); saying(Texts.onTime)
    }

    /** Between the adhan and the iqamah, a few names to make dua for, under everything he has to do. */
    private fun dua() { Heart.between()?.let { content.put(DuaCard(context, ink, it), 20) } }

    private fun saying(s: Saying) { content.put(context.arabic(s.ar, ink.text, 24f), 20); if (recited(s.ar)) content.spelled(s.ar, ink); content.put(context.label(if (Say.meaning(s.en)) t("{0} {1}", s.en, Say.cite(s.cite)) else Say.cite(s.cite), 14f, ink.soft), 2) }

    private fun closes(at: Long) = if (Closing.gentle) Closing.going(at) else if (at <= App.now()) "Phone stays closed until you get there" else t("Phone closes at {0} until you get there", Engine.hm(at))

    private fun go(g: Gate.GoToMasjid) {
        val s = g.slot
        val h = head(s, "")
        content.put(context.title("Head to the masjid", ink, 30f).centred())
        content.put(context.body(t("{0} is at {1}. Your phone opens when you get there.", if (s.jumuah) "Khutbah" else "Iqamah", Engine.hm(g.iqamah)), ink, 17f).centred(), 6)
        val where = context.label("", 20f, ink.text, BOLD).centred(); content.put(where, 12)
        live = {
            val left = g.iqamah - App.now()
            h.line = if (left > 0) t("{0} left", Reports.dur((left / 1000).toInt())) else t("It has started")
            where.text = metres.let { if (it == null) t("Finding you") else away(it) }
        }
        act(context.choice("Directions", ink, !stuck(), Pic.PIN) { tool(Apps.Tool.MAPS) }, 16)
        if (stuck()) {
            content.put(context.body("GPS can’t confirm you’re there. If you are, hold this.", ink), 18)
            act(HoldButton(context, ink, oath("Wallahi, I’m at the masjid", "I’m at the masjid")) { Engine.arrived(s); host.changed() }, 10)
        }
        wudu()
        if (OtherMasjid.may(s)) content.put(context.link("I’m already at a masjid", ink) { visit(s) }, 6)
        content.put(context.link("I’m praying at home instead", ink) { Engine.plan(s, Plan.HOME); host.changed() }, 6)
        dua(); if (s.prayer == com.samisalah.zawiya.core.Prayer.FAJR) saying(Texts.light)
    }

    /** He chose whether to swear by Allah or to say it plainly. */
    private fun oath(wallahi: String, plain: String) = if (swears) wallahi else plain
    /** Nobody new to Islam is asked to swear, whatever the setting says. */
    private val swears: Boolean get() = App.prefs.swears

    /** The gentle way: when the phone opens without an answer. */
    private fun byItself() {
        if (Closing.opensAt() == null) return
        val v = context.label("", 15.5f, ink.gold, MEDIUM); content.addView(v, minOf(2, content.childCount)); val was = live
        live = { was(); Closing.opensAt()?.let { v.text = t("It opens by itself at {0}.", Engine.hm(it)) } }
    }

    /** The ten second test. Nothing on it logs a prayer, and every button opens the phone. */
    private fun trial() {
        val l = lock as Trial.Shown; val h = head(l.slot, "")
        content.put(context.title("This is a test", ink, 30f).centred())
        content.put(context.body("When it’s time to pray, your phone closes like this. Calls are here, and the emergency exit is at the bottom.", ink, 17f).centred(), 6)
        val clock = context.label("", 60f, ink.gold, BOLD).centred(); content.put(clock, 14)
        live = { val n = (lock as? Trial.Shown)?.left ?: 0; h.line = t("Opens in {0}", Reports.plural(n, "second")); clock.text = "$n" }
        act(context.button("Open it now", ink, true) { host.changed() }, 16)
        saying(Texts.onTime)
    }

    private fun away(m: Float): String {
        return t("{0} away", Say.far(m))
    }

    private fun pray(s: Slot, from: Long, late: Boolean) {
        val name = if (s.jumuah) "Dhuhr" else s.label
        val road = Engine.travelling; val next = Road.with(s.prayer)
        head(s, if (late) t("Its time ended at {0}", Engine.hm(s.ends)) else t("Adhan was {0}", Engine.hm(s.adhan)))
        content.put(context.title(if (late) t("{0} is still waiting", name) else t("Pray {0}", name), ink, 30f).centred())
        if (App.prefs.level == 1) {
            if (Walk.slot?.key == s.key) {
                act(context.choice("Go on where you were", ink, true, Pic.STEPS) { Walk.resume(); redraw() }, 14)
                content.put(context.link("Start again", ink) { Walk.start(s); redraw() }, 6)
            } else act(context.choice("Walk me through it", ink, true, Pic.STEPS, "Wudu first, then each step") { Walk.start(s); redraw() }, 14)
        }
        content.put(context.body(when {
            late -> "Pray it now, then carry on with your day."
            road && s.prayer != com.samisalah.zawiya.core.Prayer.FAJR && Road.rakat(s.prayer) == 2 -> "You’re travelling, so it’s two rakat. Your phone opens once you’ve prayed."
            Closing.gentle -> "Your phone opens once you’ve prayed."
            else -> "Your phone stays closed until you’ve prayed."
        }, ink, 17f).centred(), 6)
        wudu()
        context.phoneDown(ink) { host.changed() }?.let { act(it, 16) }
        if (App.now() < from) content.put(context.body(t("You can confirm from {0}.", Engine.hm(from)), ink), 18)
        else {
            content.put(context.body(oath("You’re swearing by Allah, so only hold this once it’s true.", "Only hold this once it’s true."), ink), 16)
            act(HoldButton(context, ink, if (swears) t("Wallahi, I have prayed {0}", name) else t("I have prayed {0}", name), App.prefs.level == 1) { Engine.swore(s, late); host.changed() }, 10)
            if (road && !late && next != null) act(HoldButton(context, ink, if (swears) t("Wallahi, {0} and {1} together", name, next.label) else t("I have prayed {0} and {1} together", name, next.label), true) { Engine.swore(s, false, true); host.changed() }, 10)
        }
        if (road && !late && next != null && rec(s) != Plan.LATER)
            content.put(context.link(t("I’ll join it with {0}", next.label), ink) { Engine.plan(s, Plan.LATER); host.changed() }, 6)
        if (!late && s.iqamahs.isNotEmpty() && !s.jumuah)
            content.put(context.link("I’m going to the masjid instead", ink) { Engine.plan(s, Plan.MASJID); host.changed() }, 6)
        if (!late && OtherMasjid.may(s)) content.put(context.link("I’m already at a masjid", ink) { visit(s) }, 6)
        dua(); saying(if (road && next != null) Texts.join else Texts.onTime)
    }

    private fun rec(s: Slot) = App.store.prayers(s.date.toString())[s.key]?.plan

    private fun wudu() {
        if (!com.samisalah.zawiya.guard.Levelled.wudu) return
        val has = App.prefs.wudu
        content.put(context.row {
            put(context.body(if (has) "You have wudu." else "Make wudu first.", ink), 0, 0, WRAP, 1f)
            put(context.link(if (has) "I lost it" else "I have it", ink) { App.prefs.wudu = !has; App.prefs.wuduAt = App.now(); redraw() }.apply { minWidth = context.dp(48) }, 12, WRAP)
        }, 10)
    }

    // ---- somewhere he promised to be ----

    private fun away(d: Due) {
        crown.put(ArchHead(context, ink, null, 170, barTop, hour))
        content.put(context.title(t("Time for {0}", d.title), ink, 30f).centred())
        val at = if (App.now() < d.s) t("It starts at {0}.", Engine.hm(d.s)) else t("It started at {0}.", Engine.hm(d.s))
        content.put(context.body(t("{0} Your phone opens when you get to {1}, or at {2}.", at, d.spot.name, Engine.hm(d.e)), ink, 17f).centred(), 6)
        val where = context.label("", 20f, ink.text, BOLD).centred(); content.put(where, 12)
        live = { where.text = metres.let { if (it == null) t("Finding you") else away(it) } }
        act(context.choice("Directions", ink, !stuck(), Pic.PIN) { tool(Apps.Tool.MAPS) }, 16)
        if (stuck()) {
            content.put(context.body("GPS can’t confirm you’re there. If you are, hold this.", ink), 18)
            act(HoldButton(context, ink, t("I’m at {0}", d.spot.name)) { Engine.went(d, "there"); host.changed() }, 10)
        }
        if (!d.key.startsWith("one|")) act(context.choice("Later today", ink, false, Pic.CLOCK, "Moves it to the next open time, clear of every prayer") {
            val at = Engine.tripLater(d.key)
            if (at == null) { live = {}; where.text = t("There’s no open time left today.") } else host.changed()
        }, 10)
        content.put(context.body("Not going today? Hold this.", ink), 18)
        act(HoldButton(context, ink, "Skip it today", true) { Engine.went(d, "skipped"); host.changed() }, 10)
    }

    // ---- focus ----

    private fun focus(l: Lock.Focus) {
        val t = App.store.tasks().firstOrNull { it.id == App.prefs.focusTask }
        val more = plain(l.title, "")
        val clock = context.label("", 54f, ink.gold, BOLD).centred(); content.addView(clock, 0)
        live = {
            val left = ((l.until - App.now()) / 1000).coerceAtLeast(0)
            clock.text = if (left >= 3600) String.format(java.util.Locale.US, "%d:%02d:%02d", left / 3600, left / 60 % 60, left % 60) else String.format(java.util.Locale.US, "%d:%02d", left / 60, left % 60)
            more.text = t("You closed the phone to work on this. It opens at {0}.", Engine.hm(l.until))
        }
        act(context.button(if (t == null) "I’m done" else "It’s done", ink, true) { if (t != null) Engine.leave(t, com.samisalah.zawiya.core.Why.DONE) else Engine.stopFocus(); host.changed() }, 26)
        content.put(context.body("Stopping early? Hold this.", ink), 20)
        act(HoldButton(context, ink, "Open my phone", true) { Engine.stopFocus(); host.changed() }, 10)
        saying(Texts.early)
    }

    // ---- doom scrolling ----

    private fun scroll(until: Long) {
        crown.put(ArchHead(context, ink, null, 170, barTop, hour))
        content.put(context.title(t("Closed until {0}", Engine.hm(until)), ink, 32f).centred())
        content.put(context.body("You said doom scrolling. Here’s what this time could be instead.", ink, 17f).centred(), 8)
        val mins = ((until - App.now()) / MIN).toInt() + 1
        val list = (App.store.tasks().sortedWith(compareBy({ it.priority }, { it.due })).firstOrNull()?.let { listOf(it.title) } ?: emptyList()) +
            Reports.instead(mins * 60, Engine.makeUpsOn()) + t("Time with someone near you")
        list.forEach { s -> content.put(context.row { put(TickView(context, ink.gold, ink.gold, true, mark = ink.bg).apply { isClickable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }, 0, context.dp(30), context.dp(30)); put(context.label(s, 19f, ink.text, MEDIUM), 12, 0, WRAP, 1f) }, 14) }
        saying(Texts.steady)
    }

    // ---- way out ----

    private fun whyLeave() {
        val w = Engine.exitWaitMin()
        plain("What do you need?", t("Phone calls always work, no exit needed. For anything else, wait {0} and the phone opens for 10.", Reports.plural(w, "minute")))
        listOf("Something urgent" to Pic.SHIELD, "Work or school" to Pic.WORK, "I’m travelling" to Pic.PLANE, "I just want my phone" to Pic.APPS).forEachIndexed { i, (r, pic) ->
            act(context.choice(r, ink, false, pic) { reason = r; exitAt = App.now() + w * MIN; redraw() }, if (i == 0) 24 else 10)
        }
        content.put(context.link("Never mind", ink) { cancelExit() }, 12)
    }

    private fun waiting() {
        val text = plain("Emergency exit", "Keep this screen open. The wait doubles each time you use it today.")
        val clock = context.label("", 60f, ink.gold, BOLD).centred(); content.addView(clock, 0)
        live = {
            val left = ((exitAt - App.now()) / 1000).coerceAtLeast(0)
            clock.text = String.format(java.util.Locale.US, "%d:%02d", left / 60, left % 60)
            text.contentDescription = null
            if (left == 0L) reason?.let { r -> reason = null; choosing = false; Engine.exit(r); post { host.changed() } }
        }
        content.put(context.button("Stay closed", ink, true) { cancelExit() }, 28)
    }

    private fun cancelExit() { reason = null; choosing = false; picking = null; visiting = null; told = null; redraw() }

    // ---- a masjid that isn't saved ----

    private fun there(s: Slot) {
        head(s, "")
        content.elsewhere(s, ink, told, { told = it; redraw() }, { visiting = null; told = null; host.changed() }, ::cancelExit)
        byItself()
    }

    private fun visit(s: Slot) { visiting = s.key; told = null; redraw() }
}
