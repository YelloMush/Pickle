package io.github.yellomush.pickle.audio

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log

/**
 * Metronome click via ToneGenerator: no audio files, no extra permission. Only used where the
 * mic isn't listening (play-along), so the click can't be mistaken for a played note.
 */
class ClickPlayer {
    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 70)
    } catch (e: RuntimeException) {
        Log.w("ClickPlayer", "no tone generator", e) // some devices refuse: metronome stays visual
        null
    }

    fun click(accent: Boolean) {
        tone?.startTone(if (accent) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, if (accent) 60 else 35)
    }

    fun release() {
        tone?.release()
    }
}
