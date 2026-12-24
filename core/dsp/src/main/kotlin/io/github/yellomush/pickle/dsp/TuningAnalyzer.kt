package io.github.yellomush.pickle.dsp

/** Which string the tuner measures against. */
sealed interface TargetMode {
    /** Pick the string closest to the detected pitch. */
    data object Auto : TargetMode

    /** Always measure against one string (index into [Tuning.strings], low → high). */
    data class Manual(val stringIndex: Int) : TargetMode
}

/** A detected pitch, interpreted relative to a target string. */
data class NoteReading(
    val frequency: Double,
    val stringIndex: Int,
    val targetMidi: Int,
    val targetFrequency: Double,
    /** c = 1200 · log2(f / f_target). Negative = flat (tune up), positive = sharp (tune down). */
    val cents: Double,
    /** Nearest chromatic note. Differs from [targetMidi] when a string is more than 50 cents off. */
    val detectedMidi: Int,
)

object TuningAnalyzer {
    fun analyze(frequency: Double, tuning: Tuning, mode: TargetMode, a4: Double): NoteReading {
        val index = when (mode) {
            TargetMode.Auto -> tuning.closestStringIndex(frequency, a4)
            is TargetMode.Manual -> mode.stringIndex.coerceIn(tuning.strings.indices)
        }
        val targetMidi = tuning.strings[index]
        val target = NoteMath.frequencyOf(targetMidi, a4)
        return NoteReading(
            frequency = frequency,
            stringIndex = index,
            targetMidi = targetMidi,
            targetFrequency = target,
            cents = NoteMath.cents(frequency, target),
            detectedMidi = NoteMath.nearestMidi(frequency, a4),
        )
    }
}
