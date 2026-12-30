package com.samisalah.zawiya.guard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Voices
import com.samisalah.zawiya.core.t

/**
 * Plays the downloaded recitation, one thing at a time, on the media volume. It lets go of the sound as soon as the
 * page it was started on is left, the app goes to the back, a prayer comes in, a call or another app takes the sound, headphones come out, or the
 * phone closes for prayer.
 */
object Voice {
    /** One sound file, ready to play. */
    interface Sound {
        val ms: Int
        fun start(done: () -> Unit)
        fun release()
    }

    /** How a file is opened. The tests put their own here. */
    var open: (Context, String) -> Sound? = ::media

    /** What's playing, by the name it was started with, or null. */
    var playing: String? = null
        private set

    /** What happens when a call or another app takes the sound. */
    val lost = AudioManager.OnAudioFocusChangeListener { change -> if (change < 0) stop() }

    private const val BREATH = 700L
    private var room: String? = null
    private var sound: Sound? = null
    private var queue: List<String> = emptyList()
    private var at = 0
    private var gap = false
    private var app: Context? = null
    private var focus: AudioFocusRequest? = null
    private var ended: () -> Unit = {}
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val on by lazy { Runnable { next() } }
    private val unplugged = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = stop() }

    /**
     * Plays [pieces] in order, [times] over. The reciter leaves room after most verses to say them back. With [wait], a
     * verse he leaves none after gets it here. [from] is the page it was
     * started on, and [over] is told when it stops for any reason.
     */
    fun play(c: Context, name: String, from: String?, pieces: List<String>, times: Int = 1, wait: Boolean = false, over: () -> Unit = {}): Boolean {
        stop()
        if (pieces.isEmpty()) return false
        val context = c.applicationContext
        val manager = context.getSystemService(AudioManager::class.java)
        val asked = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributes())
            .setOnAudioFocusChangeListener(lost, main).build()
        // refused during a call, and nothing should talk over one
        if (manager.requestAudioFocus(asked) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        if (manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) Toast.makeText(context, t("Turn up the media volume to hear it."), Toast.LENGTH_LONG).show()
        app = context; focus = asked
        context.registerReceiver(unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), Context.RECEIVER_NOT_EXPORTED)
        queue = List(times.coerceAtLeast(1)) { pieces }.flatten(); at = 0; gap = wait; room = from; playing = name; ended = over
        next()
        if (playing == name) App.prefs.recitePlayed = App.now()
        return playing == name
    }

    private fun next() {
        val c = app ?: return
        sound?.release(); sound = null
        val file = queue.getOrNull(at++) ?: return stop()
        val s = open(c, file) ?: return stop()
        sound = s
        s.start { if (sound === s) main.postDelayed(on, if (gap && at < queue.size && file in Voices.noRoom) s.ms + BREATH else 0L) }
    }

    fun stop() {
        val c = app ?: return
        app = null
        main.removeCallbacks(on)
        sound?.release(); sound = null
        focus?.let { c.getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }; focus = null
        runCatching { c.unregisterReceiver(unplugged) }
        playing = null; room = null; queue = emptyList()
        val over = ended; ended = {}
        main.post(over)
    }

    /** Called with the page that's about to be drawn. */
    fun stopUnless(page: String?) { if (app != null && page != room) stop() }

    private fun attributes() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    private fun media(c: Context, file: String): Sound? {
        // checked against its size, age and SHA-256 every time it's opened
        val f = Recitation.file(file) ?: return null
        val p = MediaPlayer()
        return try {
            p.setAudioAttributes(attributes())
            p.setDataSource(f.path)
            p.prepare()
            object : Sound {
                override val ms get() = p.duration
                override fun start(done: () -> Unit) { p.setOnCompletionListener { done() }; p.setOnErrorListener { _, _, _ -> stop(); true }; p.start() }
                override fun release() = p.release()
            }
        } catch (e: Exception) { p.release(); null }
    }
}
