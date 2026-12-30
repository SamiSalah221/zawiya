package com.samisalah.zawiya.core

/** When a downloaded recording has to go, and when it may be fetched again. */
object Recite {
    /** How far a phone's clock may be set back by the network right after a download without that meaning anything. */
    const val SLACK = 10 * MIN
    /** No copy is kept this long. Short of 7 days by the slack, so none ever gets there. */
    const val KEEP = 7 * 24 * HOUR - SLACK
    /** From this age it's fetched again. */
    const val OLD = 5 * 24 * HOUR
    /** The least time between one try and the next one nobody asked for, whatever came of the first. */
    const val APART = 12 * HOUR

    /** A time well in the future means the clock can't be trusted about it, so that goes too. */
    fun gone(saved: Long, now: Long): Boolean = saved > now + SLACK || now - saved >= KEEP
    /** Goes along when another one is [gone]: less than an hour is left. */
    fun goes(saved: Long, now: Long): Boolean = gone(saved, now) || now - saved >= KEEP - HOUR
    fun old(saved: Long, now: Long): Boolean = gone(saved, now) || now - saved >= OLD

    /**
     * Whether to fetch again without being asked. Only for someone who has it, has listened this week, and isn't paying for the
     * data, and never within half a day of the last try. [stale] is that a file is missing or old.
     */
    fun again(have: Boolean, played: Long, stale: Boolean, unmetered: Boolean, tried: Long, now: Long): Boolean =
        have && stale && unmetered && now - tried >= APART && played <= now && now - played < KEEP
}
