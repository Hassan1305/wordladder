package app.wordladder.audio

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import android.util.Log
import app.wordladder.Fb
import app.wordladder.library.Library
import java.io.File
import java.util.Locale

/**
 * Two voices: the bundled Gemini TTS clips for whole words (natural, offline), and the
 * phone's own text-to-speech for hints and sentences (instant, offline, private).
 */
object Speech {
    private const val TAG = "Speech"
    private lateinit var app: Context
    private var tts: TextToSpeech? = null
    private var ready = false
    private var player: MediaPlayer? = null

    fun init(context: Context) {
        app = context.applicationContext
        tts = TextToSpeech(app) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.language = Locale.UK
                tts?.setSpeechRate(0.85f)
            }
        }
    }

    /** Speak text with the phone voice. Can be switched off with the `use_os_tts` Remote Config flag. */
    fun speak(text: String, onDone: (() -> Unit)? = null) {
        if (!Fb.rc.bool("use_os_tts") || !ready || text.isBlank()) { onDone?.invoke(); return }
        stopPlayer()
        val id = "u${System.nanoTime()}"
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { if (utteranceId == id) onDone?.invoke() }
            @Deprecated("Deprecated in Java") override fun onError(utteranceId: String?) {}
        })
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    fun stop() {
        tts?.stop()
        stopPlayer()
    }

    private fun stopPlayer() {
        player?.runCatching { stop(); release() }
        player = null
    }

    /** Play a bundled clip ("library/x.wav", "/demo/x.wav") or a data: URL. */
    fun play(path: String, onDone: (() -> Unit)? = null): Boolean {
        tts?.stop()
        stopPlayer()
        return runCatching {
            val mp = MediaPlayer()
            if (path.startsWith("data:")) {
                val f = File(app.cacheDir, "clip.wav")
                f.writeBytes(Base64.decode(path.substringAfter(","), Base64.DEFAULT))
                mp.setDataSource(f.absolutePath)
            } else {
                app.assets.openFd(path.removePrefix("/")).use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            }
            mp.setOnCompletionListener { stopPlayer(); onDone?.invoke() }
            mp.prepare()
            mp.start()
            player = mp
        }.onFailure { Log.w(TAG, "play $path", it) }.isSuccess
    }

    /** Say a word in the bundled Gemini voice, then optionally a sentence in the phone voice. */
    fun sayWord(word: String, then: String? = null) {
        val clip = Library.voicePath(word)
        if (clip != null && play(clip) { then?.let { speak(it) } }) return
        speak(if (then != null) "$word. $then" else word)
    }
}
