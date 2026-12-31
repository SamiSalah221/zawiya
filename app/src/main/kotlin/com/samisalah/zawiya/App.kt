package com.samisalah.zawiya

import android.app.Activity
import android.app.Application
import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import android.provider.Settings
import android.os.SystemClock
import android.telephony.TelephonyManager
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.data.Prefs
import com.samisalah.zawiya.data.Store
import com.samisalah.zawiya.guard.AtMasjid
import com.samisalah.zawiya.guard.Beat
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.LevelStart
import com.samisalah.zawiya.guard.Notes
import com.samisalah.zawiya.ui.NextWidget

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        prefs = Prefs(this)
        store = Store(this)
        registerActivityLifecycleCallbacks(edges)
        speak()
        prefs.settle { Engine.shipped.firstOrNull()?.first }
        LevelStart.settle(this)
        if (prefs.startedAt == 0L) prefs.startedAt = now()
        named = Words.lang; Notes.channels(this)
        AtMasjid.wake(this)
        Beat.schedule(this)
    }

    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); speak(); NextWidget.update(this); if (Words.lang != named) { named = Words.lang; Notes.channels(this) } }
    private var named = Lang.EN

    /** Android 15 draws every screen behind the clock and the buttons by itself. This is so 13 and 14 do too, since every screen here leaves room for them. */
    private val edges = object : ActivityLifecycleCallbacks {
        override fun onActivityPreCreated(a: Activity, b: Bundle?) { a.window.setDecorFitsSystemWindows(false) }
        override fun onActivityCreated(a: Activity, b: Bundle?) {}
        override fun onActivityStarted(a: Activity) {}
        override fun onActivityResumed(a: Activity) {}
        override fun onActivityPaused(a: Activity) {}
        override fun onActivityStopped(a: Activity) {}
        override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
        override fun onActivityDestroyed(a: Activity) {}
    }

    /** The language picked for Zawiya, or the first one of the phone's that it speaks. Android remembers the pick, so it also shows in the phone's own language settings. */
    val picked: Lang? get() = getSystemService(LocaleManager::class.java)?.applicationLocales?.takeIf { !it.isEmpty }?.let { Lang.of(it[0].language) }

    /** Reads the words of a language. Without [l], the one that's picked, or the phone's. */
    fun speak(l: Lang? = null) {
        val all = getSystemService(LocaleManager::class.java)?.systemLocales ?: LocaleList.getDefault()
        val x = l ?: picked ?: (0 until all.size()).firstNotNullOfOrNull { Lang.of(all[it].language) } ?: Lang.EN
        if (x != Words.lang) Words.use(x, if (x == Lang.EN) null else try { assets.open("words/${x.id}.txt").bufferedReader().use { it.readText() } } catch (e: Exception) { null })
        // the clock follows the phone's own setting, and the language when there isn't one
        Words.h24 = when (Settings.System.getString(contentResolver, Settings.System.TIME_12_24)) { "24" -> true; "12" -> false; else -> null }
        Say.feet = (all.takeIf { it.size() > 0 }?.get(0)?.country ?: "US").let { it.isEmpty() || it in setOf("US", "LR", "MM") }
    }

    /** Null goes back to the phone's language. */
    fun pick(l: Lang?) { getSystemService(LocaleManager::class.java)?.applicationLocales = if (l == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(l.id); speak(l); named = Words.lang; Notes.channels(this); NextWidget.update(this) }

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
