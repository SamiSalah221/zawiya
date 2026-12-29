package com.samisalah.zawiya.guard

import android.app.Activity
import android.content.Context
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import com.samisalah.zawiya.core.Sticker

/** The phone's own side of the sticker: whether it can read one, and writing it. The rules are in core/Sticker.kt. */
object Stickers {
    /** [REFUSED] is when the person told Android not to let stickers open Zawiya, from Android 16 on. */
    enum class Nfc { NONE, OFF, REFUSED, READY }

    /** Tests set this. */
    internal var nfc: (Context) -> Nfc = { c -> try {
        val n = adapter(c)
        when { n == null -> Nfc.NONE; !n.isEnabled -> Nfc.OFF; Build.VERSION.SDK_INT >= 36 && !n.isTagIntentAllowed -> Nfc.REFUSED; else -> Nfc.READY }
    } catch (e: Exception) { Nfc.NONE } }

    fun adapter(c: Context): NfcAdapter? = try { NfcAdapter.getDefaultAdapter(c) } catch (e: Exception) { null }

    /** The address comes first, since Android opens an app by the first record. The app's name after it keeps any other app from answering. */
    fun message(id: String) = NdefMessage(NdefRecord.createUri(Sticker.link(id)), NdefRecord.createApplicationRecord(Sticker.APP))

    /** While [a] is on screen, every sticker comes here and opens nothing. [f] runs off the main thread. */
    fun listen(a: Activity, f: (Tag) -> Unit) { runCatching { adapter(a)?.enableReaderMode(a, { f(it) }, ANY, null) } }
    fun stop(a: Activity) { runCatching { adapter(a)?.disableReaderMode(a) } }
    /** The radio rests while the phone stays on this sticker, and it isn't read again until it's been away. */
    fun leave(c: Context, tag: Tag) { runCatching { adapter(c)?.ignore(tag, 1500, null, null) } }

    /** Blocks while it talks to the sticker, so never on the main thread. */
    fun <T> hold(tag: Tag, f: (Sticker.Chip?) -> T): T {
        val n = Ndef.get(tag); val b = if (n == null) NdefFormatable.get(tag) else null
        return try { f(if (n != null) Written(n) else if (b != null) Blank(b) else null) } finally { runCatching { n?.close() }; runCatching { b?.close() } }
    }

    private class Written(private val n: Ndef) : Sticker.Chip {
        private fun ready() { if (!n.isConnected) n.connect() }
        override val open get() = n.isWritable
        override val room get() = n.maxSize
        override val blank = false
        override fun read(): String? { ready(); val m = n.ndefMessage ?: return null; return m.records.firstOrNull()?.takeIf { it.tnf != NdefRecord.TNF_EMPTY }?.let { it.toUri()?.toString() ?: "" } }
        override fun write(id: String) { ready(); n.writeNdefMessage(message(id)) }
        override fun lock(): Boolean { ready(); return n.canMakeReadOnly() && n.makeReadOnly() }
    }
    private class Blank(private val b: NdefFormatable) : Sticker.Chip {
        override val open = true
        // it doesn't say how big it is, and writing fails by itself when it's too small
        override val room = Int.MAX_VALUE
        override val blank = true
        override fun read(): String? = null
        override fun write(id: String) { b.connect(); b.format(message(id)) }
        override fun lock() = false
    }

    private const val ANY = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V
}
