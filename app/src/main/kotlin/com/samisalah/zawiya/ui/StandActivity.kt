package com.samisalah.zawiya.ui

import android.app.Activity
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import com.samisalah.zawiya.guard.Stand
import com.samisalah.zawiya.guard.Stickers

/**
 * What Android opens when the phone touches the sticker. It has nothing to show and closes right away.
 * The manifest lets only the phone's NFC service open it, and Stand checks the address after that.
 */
class StandActivity : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); if (b == null) read(intent); finish() }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); read(i); finish() }

    private fun read(i: Intent) {
        if (i.action != NfcAdapter.ACTION_NDEF_DISCOVERED) return
        try { i.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java) } catch (e: Exception) { null }?.let { Stickers.leave(this, it) }
        when (Stand.read(i.dataString)) {
            Stand.Read.NEW, Stand.Read.OFF -> startActivity(Intent(this, MainActivity::class.java).putExtra("tab", MainActivity.ZAWIYA).putExtra("room", "stand").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            else -> Unit
        }
    }
}
