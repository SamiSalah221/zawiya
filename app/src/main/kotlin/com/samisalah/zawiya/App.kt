package com.samisalah.zawiya

import android.app.Application
import android.os.SystemClock
import android.telephony.TelephonyManager
import com.samisalah.zawiya.data.Prefs
import com.samisalah.zawiya.data.Store
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.Notes

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        prefs = Prefs(this)
        store = Store(this)
        prefs.settle { Engine.shipped.firstOrNull()?.first }
        if (prefs.startedAt == 0L) prefs.startedAt = now()
        Notes.channels(this)
        Beat.schedule(this)
    }

    companion object {
        /** False when the phone doesn't know the real time, like after a restart with no signal. */
        fun sure(): Boolean = fixedNow != null || try { SystemClock.currentNetworkTimeClock().millis(); true } catch (e: Exception) { false }

        lateinit var app: App private set
        lateinit var prefs: Prefs private set
        lateinit var store: Store private set

        /** The country the phone is in, or the one it's set to when there's no signal. */
        val country: String by lazy {
            val t = app.getSystemService(TelephonyManager::class.java)
            listOf(t?.networkCountryIso, t?.simCountryIso, java.util.Locale.getDefault().country).firstOrNull { !it.isNullOrBlank() } ?: ""
        }

        /** Only tests set this. */
        internal var fixedNow: Long? = null

        /** Network time when the phone has it, so changing the clock doesn't move prayer times. */
        fun now(): Long = fixedNow ?: try {
            SystemClock.currentNetworkTimeClock().millis()
        } catch (e: Exception) {
            System.currentTimeMillis()
        }
    }
}
