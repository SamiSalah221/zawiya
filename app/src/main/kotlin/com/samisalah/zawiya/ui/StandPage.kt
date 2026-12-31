package com.samisalah.zawiya.ui

import android.content.Intent
import android.net.Uri
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.R
import com.samisalah.zawiya.core.Sticker
import com.samisalah.zawiya.core.Update
import com.samisalah.zawiya.guard.Quiet
import com.samisalah.zawiya.guard.Stand
import com.samisalah.zawiya.guard.Stickers

/** Setting up the stand: a switch, the sticker, and trying it. */
internal class StandPage(private val a: MainActivity) {
    private enum class Doing { NOTHING, WRITE, OVER, LOCK }
    private val ink: Ink get() = Night
    private val page get() = a.page
    private val s get() = a.sheets
    @Volatile private var doing = Doing.NOTHING
    /** What it's saying while it waits for a sticker. */
    @Volatile private var words: TextView? = null
    /** How the last one went. */
    private var said = ""

    fun draw(): Unit = with(a) {
        val p = App.prefs; val nfc = Stickers.nfc(this)
        head("Prayer stand", "Set your phone in it and pray. It goes dark and quiet, and when you pick it up, it asks if you prayed.")
        Stand.stranger?.let { id -> page.put(card(ink) {
            put(label("A stand this phone hasn’t met", 18f, ink.text, BOLD)); put(small("If it’s the one at home, or you just got it, use it here too. It keeps working for everyone else.", ink), 4)
            put(button("Use it with this phone", ink, true) { turn("stand", true) { p.stands = p.stands + id; p.standOn = true; Stand.stranger = null; Stand.pause(); draw(true); s.say("Your phone knows this stand now.") } }, 14)
            put(link("Not mine", ink) { Stand.stranger = null; draw(true) }, 4)
        }, 20) }
        page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); put(switch("Use a stand", "A real one, or any spot where you put your phone down to pray", p.standOn) { on -> turn("stand", on) { p.standOn = on; if (!on) { rest(); Stand.stop(); Quiet.drop() }; draw(true) } }) }, 20)
        if (p.standOn) {
            page.put(button("Try it now", ink, true, "Tap, then set your phone down") { rest(); Stand.put(this) }, 20)
            page.put(small("When a prayer’s time is in, it’s for that prayer. Any other time it only rests, for reading Quran, dinner or sleep.", ink), 10)
            section("Quiet")
            if (Quiet.allowed()) page.put(small("While it rests, only calls and alarms make a sound.", ink), 6)
            else page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); put(item("Let it silence your phone", "Find Zāwiya on the next page and switch it on. Calls and alarms still ring", ink, DoorIcon(this@with, R.drawable.ic_moon, POINTS[7].second, INK, 44)) { leave(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }) }, 12)
            section("The sticker", if (nfc == Stickers.Nfc.NONE) "" else "A small round NFC sticker in the back of the stand starts it by itself. It has to be written once.")
            sticker(nfc)
            section("Without a sticker"); page.put(small("Tap “Phone’s down” on the closed screen, or “Try it now” here. The rest is the same.", ink), 6)
        }
        section("Get a stand")
        page.put(card(ink) { pad(dp(18), dp(4), dp(18), dp(4)); put(item("Print one or get one", "The files are free, on GitHub", ink, DoorIcon(this@with, R.drawable.ic_stand, POINTS[4].second, INK, 44)) { web("${Update.HOME}/tree/main/stand") }) }, 12)
    }

    private fun sticker(nfc: Stickers.Nfc): Unit = with(a) {
        when (nfc) {
            Stickers.Nfc.NONE -> page.put(small("This phone can’t read stickers, and it doesn’t need one.", ink), 6)
            Stickers.Nfc.OFF -> page.put(button("Turn on NFC", ink, false, "Your phone needs it to read the sticker") { leave(Intent(Settings.ACTION_NFC_SETTINGS)) }, 14)
            Stickers.Nfc.REFUSED -> page.put(button("Let stickers open Zawiya", ink, false, "Your phone was told not to") { leave(Intent(NfcAdapter.ACTION_CHANGE_TAG_INTENT_PREFERENCE)) }, 14)
            Stickers.Nfc.READY -> {
                if (doing != Doing.NOTHING) { waiting(); return@with }
                if (said.isNotEmpty()) page.put(label(said, 16f, ink.gold, MEDIUM) { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }, 14)
                page.put(button(if (App.prefs.stands.isEmpty()) "Write the sticker" else "Write another sticker", ink, false) { begin(Doing.WRITE) }, 14)
                if (App.prefs.stands.isNotEmpty()) page.put(item("Lock the sticker", "So nobody can write over it. This can’t be undone", ink, DoorIcon(this, R.drawable.ic_shut, POINTS[6].second, WHITE, 44)) {
                    s.ask("Lock it for good?", "Nobody can write on this sticker again, not even you. It keeps working as your stand. Most people don’t need this.", "Lock it for good") { begin(Doing.LOCK) }
                }, 8)
            }
        }
    }

    private fun waiting(): Unit = with(a) {
        page.put(card(ink) {
            put(label("Hold your phone to the sticker", 18f, ink.text, BOLD))
            put(body("Lay its back against the sticker and slide it slowly until you feel it. On most phones the spot is near the top.", ink, 15.5f).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE; words = this }, 5)
            put(link("Cancel", ink) { rest(); draw(true) }, 6)
            // leaving the page stops it, so nothing is ever written that he isn't looking at
            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener { override fun onViewAttachedToWindow(v: View) = Unit; override fun onViewDetachedFromWindow(v: View) = rest() })
        }, 14)
    }

    private fun begin(d: Doing) { said = ""; doing = d; a.draw(true); Stickers.listen(a, ::found) }
    private fun rest() { if (doing == Doing.NOTHING) return; doing = Doing.NOTHING; words = null; Stand.pause(); Stickers.stop(a) }

    /** A sticker is against the phone. Runs off the main thread. */
    private fun found(tag: Tag) {
        val d = doing; if (d == Doing.NOTHING) return
        val h = try { Stickers.hold(tag) { c -> if (d == Doing.LOCK) Sticker.lock(c, App.prefs.stands) else Sticker.write(c, App.prefs.standId, App.prefs.stands, d == Doing.OVER) } } catch (e: Exception) { Sticker.Heard(Sticker.Said.SLIPPED) }
        Stickers.leave(a, tag); a.runOnUiThread { if (doing == d) heard(h) }
    }

    internal fun heard(h: Sticker.Heard) {
        fun done(x: String) { page.performHapticFeedback(HapticFeedbackConstants.CONFIRM); rest(); said = x; a.draw(true) }
        fun more(x: String) { words?.text = tr(x) }
        when (h.said) {
            Sticker.Said.READY -> { know(h.id); done("The sticker is ready. Put it in the stand and set your phone on it.") }
            Sticker.Said.WAS_READY -> { know(h.id); done("This one is already your stand.") }
            Sticker.Said.JOINED -> { know(h.id); done("This was someone’s stand already, so it stays as it is, and it works with your phone too.") }
            Sticker.Said.LOCKED -> done("It’s locked for good. It still works as your stand.")
            Sticker.Said.AGAIN -> more("Almost. Lift your phone off, then hold it there once more.")
            Sticker.Said.SLIPPED -> more("It moved away too soon. Hold it there until you feel it.")
            Sticker.Said.UNSURE -> more("That didn’t write well. Hold it there once more.")
            Sticker.Said.OTHER -> { rest(); a.draw(true); s.ask("Write over it?", "There’s something else on this sticker. It’s gone once you write over it.", "Write over it") { begin(Doing.OVER) } }
            Sticker.Said.SHUT -> done("This sticker is locked, so nothing can be written on it. Try another one.")
            Sticker.Said.SMALL -> done("This sticker is too small. One that says NTAG213, or a bigger number, works.")
            Sticker.Said.STRANGE -> done("Your phone can’t write on this one. Look for a sticker that says NTAG213.")
            Sticker.Said.NO_LOCK -> done("This kind can’t be locked. It works fine without it.")
            Sticker.Said.NOT_MINE -> done("That isn’t your stand’s sticker, so nothing was locked.")
        }
    }

    private fun know(id: String?) { if (id != null) App.prefs.stands = App.prefs.stands + id }
    private fun web(url: String) = try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: Exception) { a.copy(url, "No browser here, so the link is copied.") }
}
