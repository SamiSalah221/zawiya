package com.samisalah.zawiya.guard

import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Block
import com.samisalah.zawiya.core.DayPlan
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** His data, in a file he keeps: everything for a new phone, or one day for another calendar. */
object Copy {
    fun save(): String = JSONObject().put("zawiyaCopy", 1).put("made", Instant.ofEpochMilli(App.now()).toString()).put("prefs", App.prefs.dump()).put("data", App.store.dump()).toString(1)

    /** Throws if it isn't a Zawiya copy. What's on the phone stays as it is in that case. */
    fun bring(text: String) {
        val o = JSONObject(text)
        require(o.optInt("zawiyaCopy") == 1) { "Not a Zawiya copy" }
        // both halves have to be there before either one is written
        val data = o.getJSONObject("data"); val prefs = o.getJSONObject("prefs")
        val was = Closing.how(); App.store.restore(data); App.prefs.restore(prefs); Closing.restored(was)
        Apps.forget(); Calendars.forget()
        // a copy from before there were levels is someone who was here already, on a new phone too
        LevelStart.settle(App.app)
        Calendars.refresh(true); Beat.schedule(App.app)
    }

    private val T = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
    private fun t(x: Long) = T.format(Instant.ofEpochMilli(x))
    private fun safe(s: String) = s.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n")

    /** The day as a calendar file. Things that came from a calendar are left out, so nothing shows up twice. */
    fun ics(p: DayPlan): String = buildString {
        append("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Zawiya//EN\r\n")
        for (e in p.entries) if (e.kind != Block.EVENT && e.kind != Block.REST)
            append("BEGIN:VEVENT\r\nUID:${e.s}-${e.kind}@zawiya\r\nDTSTAMP:${t(App.now())}\r\nDTSTART:${t(e.s)}\r\nDTEND:${t(e.e)}\r\nSUMMARY:${safe(e.title)}\r\nEND:VEVENT\r\n")
        append("END:VCALENDAR\r\n")
    }
}
