package com.samisalah.zawiya.core

import java.io.IOException

/** The small round sticker in the back of the stand, and what's written on it: an address only this phone acts on, and the app that reads it. */
object Sticker {
    const val APP = "com.samisalah.zawiya"
    private const val START = "zawiya://stand/"
    private val LINK = Regex("^zawiya://stand/([a-z0-9]{12,40})")
    private const val LETTERS = "abcdefghijkmnpqrstuvwxyz23456789"

    fun link(id: String) = START + id
    /** Which stand an address belongs to. Null when it isn't one. */
    fun id(link: String?): String? = link?.let { LINK.matchEntire(it)?.groupValues?.get(1) }
    /** Long enough that nobody can guess it, so another app can't pretend to be the stand. */
    fun make(r: java.util.Random = java.security.SecureRandom()): String = String(CharArray(16) { LETTERS[r.nextInt(LETTERS.length)] })
    /** How much of the sticker it takes: the address, then the app's name, each with its few bytes in front. */
    fun bytes(id: String): Int = (3 + 1 + 1 + link(id).length) + (3 + "android.com:pkg".length + APP.length)

    /** A sticker held against the phone. */
    interface Chip {
        /** It can still be written on. */
        val open: Boolean
        /** How many bytes fit. */
        val room: Int
        /** Brand new, so it's prepared first and read back the next time it's held there. */
        val blank: Boolean
        /** The address on it, "" when it holds something else, null when it's empty. */
        fun read(): String?
        fun write(id: String)
        /** Shuts it for good. False when it can't be. */
        fun lock(): Boolean
    }

    enum class Said { READY, WAS_READY, JOINED, AGAIN, OTHER, SHUT, SMALL, UNSURE, SLIPPED, STRANGE, LOCKED, NO_LOCK, NOT_MINE }
    data class Heard(val said: Said, val id: String? = null)

    /**
     * Writes [id] and reads it back. A sticker that's already a stand is kept as it is and only learned, so one stand works for everyone at home.
     * [mine] is every stand this phone knows. [over] is after he said to write over what's there.
     */
    fun write(c: Chip?, id: String, mine: Set<String>, over: Boolean = false): Heard = safely(c) { x ->
        val now = if (x.blank) null else x.read(); val stand = id(now)
        when {
            stand != null -> Heard(if (stand in mine) Said.WAS_READY else Said.JOINED, stand)
            !x.open -> Heard(Said.SHUT)
            now != null && !over -> Heard(Said.OTHER)
            x.room < bytes(id) -> Heard(Said.SMALL)
            else -> { x.write(id); if (x.blank) Heard(Said.AGAIN) else if (id(x.read()) == id) Heard(Said.READY, id) else Heard(Said.UNSURE) }
        }
    }

    /** Only ever a stand this phone knows, so nothing else gets shut by mistake. */
    fun lock(c: Chip?, mine: Set<String>): Heard = safely(c) { x ->
        val stand = if (x.blank) null else id(x.read())
        when { stand == null || stand !in mine -> Heard(Said.NOT_MINE); !x.open -> Heard(Said.LOCKED, stand); x.lock() -> Heard(Said.LOCKED, stand); else -> Heard(Said.NO_LOCK, stand) }
    }

    private fun safely(c: Chip?, f: (Chip) -> Heard): Heard = try { if (c == null) Heard(Said.STRANGE) else f(c) }
        catch (e: IOException) { Heard(Said.SLIPPED) } catch (e: SecurityException) { Heard(Said.SLIPPED) } catch (e: Exception) { Heard(Said.STRANGE) }
}
