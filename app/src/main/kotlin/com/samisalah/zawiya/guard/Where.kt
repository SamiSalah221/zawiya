package com.samisalah.zawiya.guard

import android.content.Context
import android.location.Location
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Cities
import com.samisalah.zawiya.core.City
import com.samisalah.zawiya.core.Lang
import com.samisalah.zawiya.core.Words
import com.samisalah.zawiya.core.t

/** Where prayer times are worked out for: a city picked by hand, or wherever the phone is. */
object Where {
    /** The city he picked, or null while it follows him. */
    val city: City? get() = City.of(App.prefs.place)

    /** The same distance GuardService goes by, past which the masjids he saved aren't his for now. */
    private const val AWAY_M = 80_000f

    /** Holds until he turns following back on. */
    fun pick(x: City) { App.prefs.place = x.pack(); hold(); changed() }

    /** Puts prayer times back on the picked city. Called again when his masjids change. */
    fun hold() {
        val x = city ?: return; val o = FloatArray(1); val p = App.prefs
        val near = p.masajid.minOfOrNull { m -> Location.distanceBetween(x.lat, x.lng, m.lat, m.lng, o); o[0] } ?: Float.MAX_VALUE
        // close to a masjid of his, times are the masjid's own, the same as when GPS says so
        val m = p.masajid.firstOrNull().takeIf { near <= AWAY_M }
        p.away = m == null; p.lat = m?.lat ?: x.lat; p.lng = m?.lng ?: x.lng
    }

    /** Lets go of the city and goes by the phone again, starting from [l]. */
    fun follow(l: Location) {
        App.prefs.place = ""; App.prefs.lat = l.latitude; App.prefs.lng = l.longitude
        changed(); GuardService.moved()
    }

    private fun changed() { Engine.timesChanged(); Engine.tripsChanged(); Beat.schedule(App.app); GuardService.poke() }

    /** Whether the phone's clock is on another time than the picked city's. */
    fun clockOff(now: Long = App.now()): Boolean = city?.off(Engine.zone, now) == true

    fun name(x: City, arabic: Boolean = Words.lang == Lang.AR || Words.lang == Lang.UR || Words.lang == Lang.FA) = x.called(arabic)

    /** What tells it apart from others with its name. GeoNames writes regions in Latin letters, so in Arabic, Urdu and Persian one only shows when it's needed, or [full] asks for it. */
    fun about(x: City, full: Boolean = !Words.lang.rtl || x.ar.isEmpty()): String {
        // GeoNames files this one under one side. Zawiya doesn't say whose it is
        if (x.cc == "IL" && x.name == "Jerusalem") return ""
        val land = City.country(x.cc, Words.lang.locale)
        return if (!full || x.region.isEmpty() || x.region == x.name) land else t("{0}, {1}", x.region, land)
    }

    /** Reads the list from the app itself. Takes a moment, so not on the main thread. */
    fun read(c: Context): Cities = c.assets.open("cities.txt").bufferedReader().use { Cities.read(it.readText()) }
}
