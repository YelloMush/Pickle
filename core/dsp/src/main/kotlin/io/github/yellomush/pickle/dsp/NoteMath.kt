package io.github.yellomush.pickle.dsp

import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Equal-temperament note math, parameterised by the A4 reference.
 *
 *   f_n = A4 · 2^((n − 69) / 12)        n = MIDI note number (A4 = 69, E2 = 40)
 *   n(f) = 69 + 12 · log2(f / A4)
 *   c   = 1200 · log2(f / f_target)
 */
object NoteMath {
    const val MIDI_A4 = 69
    const val DEFAULT_A4 = 440.0
    val A4_RANGE: ClosedFloatingPointRange<Double> = 430.0..450.0

    /** |cents| at or below this counts as "in tune". */
    const val IN_TUNE_CENTS = 5.0

    private val PITCH_CLASSES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun frequencyOf(midi: Int, a4: Double = DEFAULT_A4): Double =
        a4 * 2.0.pow((midi - MIDI_A4) / 12.0)

    /** Fractional MIDI number; useful for drawing positions between notes. */
    fun midiOf(frequency: Double, a4: Double = DEFAULT_A4): Double {
        require(frequency > 0.0) { "frequency must be > 0, was $frequency" }
        return MIDI_A4 + 12.0 * log2(frequency / a4)
    }

    fun nearestMidi(frequency: Double, a4: Double = DEFAULT_A4): Int =
        midiOf(frequency, a4).roundToInt()

    fun cents(frequency: Double, target: Double): Double {
        require(frequency > 0.0 && target > 0.0) { "frequencies must be > 0 ($frequency, $target)" }
        return 1200.0 * log2(frequency / target)
    }

    /** Pitch class without octave, e.g. 61 → "C#". */
    fun pitchClass(midi: Int): String = PITCH_CLASSES[Math.floorMod(midi, 12)]

    /** Scientific pitch notation octave: MIDI 60 = C4, so E2 = 40. */
    fun octave(midi: Int): Int = Math.floorDiv(midi, 12) - 1

    /** e.g. 40 → "E2", 61 → "C#4". */
    fun noteName(midi: Int): String = pitchClass(midi) + octave(midi)

    private val NOTE = Regex("^([A-Ga-g])([#♯b♭]?)(-?\\d)$")

    /** Parses scientific pitch notation: "E2" → 40, "Eb2" / "D#2" → 39, "C4" → 60. */
    fun parseNote(text: String): Int {
        val match = NOTE.matchEntire(text.trim()) ?: throw IllegalArgumentException("not a note: \"$text\" (use e.g. E2, Eb2, F#3)")
        val (letter, accidental, octave) = match.destructured
        val natural = "C D EF G A B".indexOf(letter.uppercase())
        val shift = when (accidental) { "#", "♯" -> 1; "b", "♭" -> -1; else -> 0 }
        return 12 * (octave.toInt() + 1) + natural + shift
    }
}
