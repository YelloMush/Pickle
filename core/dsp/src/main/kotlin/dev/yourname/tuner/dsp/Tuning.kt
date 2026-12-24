package dev.yourname.tuner.dsp

import kotlin.math.abs

/**
 * A tuning is stored as MIDI note numbers, from the lowest string to the highest, not as Hz.
 * Frequencies are derived on demand, so they always follow the current A4 calibration.
 */
data class Tuning(
    val id: String,
    val name: String,
    val strings: List<Int>,
    val isCustom: Boolean = false,
) {
    init {
        require(id.isNotBlank()) { "id must not be blank" }
        require(strings.isNotEmpty()) { "a tuning needs at least one string" }
        require(strings.all { it in 0..127 }) { "MIDI notes must be in 0..127: $strings" }
    }

    fun frequencies(a4: Double = NoteMath.DEFAULT_A4): List<Double> =
        strings.map { NoteMath.frequencyOf(it, a4) }

    /** Index of the string whose target pitch is closest to [frequency], measured in cents. */
    fun closestStringIndex(frequency: Double, a4: Double = NoteMath.DEFAULT_A4): Int =
        strings.indices.minBy { abs(NoteMath.cents(frequency, NoteMath.frequencyOf(strings[it], a4))) }
}

object Tunings {
    // MIDI: D2=38 Eb2=39 E2=40 G2=43 Ab2=44 A2=45 Db3=49 D3=50 Gb3=54 G3=55 A3=57 Bb3=58 B3=59 D4=62 Eb4=63 E4=64
    val STANDARD = Tuning("standard", "Standard", listOf(40, 45, 50, 55, 59, 64))
    val DROP_D = Tuning("drop_d", "Drop D", listOf(38, 45, 50, 55, 59, 64))
    val DADGAD = Tuning("dadgad", "DADGAD", listOf(38, 45, 50, 55, 57, 62))
    val OPEN_G = Tuning("open_g", "Open G", listOf(38, 43, 50, 55, 59, 62))
    val HALF_STEP_DOWN = Tuning("half_step_down", "Half-step down", listOf(39, 44, 49, 54, 58, 63))

    val PRESETS: List<Tuning> = listOf(STANDARD, DROP_D, DADGAD, OPEN_G, HALF_STEP_DOWN)
}
