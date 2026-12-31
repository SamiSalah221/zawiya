package com.samisalah.zawiya.core

/** The widgets as they look with no other choice made: the color of the prayer whose time it is, white words and gold for what’s next. */
fun widgetSky(h: Hour): Tone {
    val soft = Hours.page(h.edge, h.page, h.trim).soft
    return Tone(h.edge, h.page, 0xFFFFFFFF.toInt(), soft, soft, Hours.GOLD, Hours.GOLD, Hours.GOLD, Hours.INK)
}
