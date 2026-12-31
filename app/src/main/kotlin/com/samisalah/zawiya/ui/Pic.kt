package com.samisalah.zawiya.ui

import com.samisalah.zawiya.R

/** Every picture in the app and the color it stands on. Made by tools/pics.py, so change them there. */
enum class Pic(val id: String, val res: Int, val color: Int) {
    QURAN("quran", R.drawable.pic_quran, 0xFF2E7D5B.toInt()),
    BEADS("beads", R.drawable.pic_beads, 0xFFA8456F.toInt()),
    MEAL("meal", R.drawable.pic_meal, 0xFFD9652F.toInt()),
    WORK("work", R.drawable.pic_work, 0xFF2F7FB5.toInt()),
    CALL("call", R.drawable.pic_call, 0xFF1E8A8A.toInt()),
    KLASS("klass", R.drawable.pic_klass, 0xFF4A5BB0.toInt()),
    PEOPLE("people", R.drawable.pic_people, 0xFFB24A5E.toInt()),
    SLEEP("sleep", R.drawable.pic_sleep, 0xFF3A3F86.toInt()),
    BAG("bag", R.drawable.pic_bag, 0xFF5B8A3A.toInt()),
    RUG("rug", R.drawable.pic_rug, 0xFF7A4B9A.toInt()),
    BOOKS("books", R.drawable.pic_books, 0xFF8A5A34.toInt()),
    TREE("tree", R.drawable.pic_tree, 0xFF4F8F6B.toInt()),
    KAABA("kaaba", R.drawable.pic_kaaba, 0xFFB98A3A.toInt()),
    ADHAN("adhan", R.drawable.pic_adhan, 0xFFC4822A.toInt()),
    MASJID("masjid", R.drawable.pic_masjid, 0xFF2B8C86.toInt()),
    HOME("home", R.drawable.pic_home, 0xFFC2574B.toInt()),
    PIN("pin", R.drawable.pic_pin, 0xFF6B57B0.toInt()),
    MAKEUP("makeup", R.drawable.pic_makeup, 0xFF8C5A8F.toInt()),
    CALMOON("calmoon", R.drawable.pic_calmoon, 0xFFB05B86.toInt()),
    REELS("reels", R.drawable.pic_reels, 0xFFD1453B.toInt()),
    ASK("ask", R.drawable.pic_ask, 0xFFE09A2B.toInt()),
    APPS("apps", R.drawable.pic_apps, 0xFF3C8D5A.toInt()),
    LOCK("lock", R.drawable.pic_lock, 0xFF5A3B6E.toInt()),
    LANG("lang", R.drawable.pic_lang, 0xFF2F6FA8.toInt()),
    SIZE("size", R.drawable.pic_size, 0xFFA0602C.toInt()),
    LOUD("loud", R.drawable.pic_loud, 0xFFC98A1E.toInt()),
    SAVE("save", R.drawable.pic_save, 0xFF4C7A8F.toInt()),
    PERIOD("period", R.drawable.pic_period, 0xFFB05B86.toInt()),
    DROP("drop", R.drawable.pic_drop, 0xFF2389B8.toInt()),
    TICK("tick", R.drawable.pic_tick, 0xFF4F8F6B.toInt()),
    SHIELD("shield", R.drawable.pic_shield, 0xFF8C2F4E.toInt()),
    READ("read", R.drawable.pic_read, 0xFF2E6E7A.toInt()),
    ADDON("addon", R.drawable.pic_addon, 0xFF5B7F2E.toInt()),
    ABOUT("about", R.drawable.pic_about, 0xFF3D5AA0.toInt()),
    CLOCK("clock", R.drawable.pic_clock, 0xFF3F7FA5.toInt()),
    DHIKR("dhikr", R.drawable.pic_dhikr, 0xFF7D4B8E.toInt()),
    DUAS("duas", R.drawable.pic_duas, 0xFF2F7A6B.toInt()),
    MINBAR("minbar", R.drawable.pic_minbar, 0xFF8A5A34.toInt()),
    VOICE("voice", R.drawable.pic_voice, 0xFF1F7268.toInt()),
    STAND("stand", R.drawable.pic_stand, 0xFFA0602C.toInt()),
    LAMP("lamp", R.drawable.pic_lamp, 0xFFB07D12.toInt()),
    PLANE("plane", R.drawable.pic_plane, 0xFF2F7FB5.toInt()),
    MOON("moon", R.drawable.pic_moon, 0xFF525AA8.toInt()),
    MORNING("morning", R.drawable.pic_morning, 0xFFD0802A.toInt()),
    EVENING("evening", R.drawable.pic_evening, 0xFFA8482C.toInt()),
    WAKING("waking", R.drawable.pic_waking, 0xFF4C86B8.toInt()),
    HEART("heart", R.drawable.pic_heart, 0xFFC2574B.toInt()),
    SALAWAT("salawat", R.drawable.pic_salawat, 0xFFC2963E.toInt()),
    GYM("gym", R.drawable.pic_gym, 0xFF5A3B6E.toInt()),
    GEAR("gear", R.drawable.pic_gear, 0xFF5C6B7E.toInt()),
    BROOM("broom", R.drawable.pic_broom, 0xFF6B7F3A.toInt()),
    TERM("term", R.drawable.pic_term, 0xFF4A5BB0.toInt()),
    LETTER("letter", R.drawable.pic_letter, 0xFFB24A5E.toInt()),
    UPDATE("update", R.drawable.pic_update, 0xFF3C8D5A.toInt()),
    BACK("back", R.drawable.pic_back, 0xFF7A2F55.toInt()),
    STEPS("steps", R.drawable.pic_steps, 0xFF3F8A7A.toInt()),
    CALENDAR("calendar", R.drawable.pic_calendar, 0xFFB05B86.toInt()),
    TIMER("timer", R.drawable.pic_timer, 0xFF9A5A28.toInt()),
    TIMES("times", R.drawable.pic_times, 0xFF3F7FA5.toInt()),
    LANTERN("lantern", R.drawable.pic_lantern, 0xFF5A2F78.toInt());

    companion object {
        /** The words for a kind of task that isn’t also the name of its picture. */
        private val also = mapOf("study" to "klass", "errand" to "bag", "family" to "people", "travel" to "plane", "clean" to "broom")

        fun of(id: String): Pic? = (also[id] ?: id).let { n -> entries.firstOrNull { it.id == n } }
    }
}
