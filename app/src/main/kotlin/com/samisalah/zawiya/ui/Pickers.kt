package com.samisalah.zawiya.ui

import com.samisalah.zawiya.R

/** The colors of a date or time picker, which are the ones of the page it opens from. */
fun picker(): Int = if (Night === Skin.DARK) R.style.PickerNight else R.style.PickerDay
