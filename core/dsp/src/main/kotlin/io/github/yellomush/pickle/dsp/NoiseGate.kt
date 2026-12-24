package io.github.yellomush.pickle.dsp

import kotlin.math.log10
import kotlin.math.sqrt

/**
 * RMS noise gate with hysteresis, in dBFS (0 dBFS = full-scale square wave).
 *
 *   L = 20 · log10( sqrt( (1/N) Σ x_i² ) )
 *   closed → open   when L > [openDb]
 *   open   → closed when L < [closeDb]
 *
 * Two thresholds stop the display from flickering while a decaying note hovers near the limit.
 */
class NoiseGate(
    val openDb: Double = -45.0,
    val closeDb: Double = -50.0,
) {
    init {
        require(closeDb <= openDb) { "closeDb ($closeDb) must be <= openDb ($openDb)" }
    }

    var isOpen: Boolean = false
        private set

    /** Updates the gate with [levelDb] and returns whether it is now open. */
    fun update(levelDb: Double): Boolean {
        isOpen = if (isOpen) levelDb >= closeDb else levelDb > openDb
        return isOpen
    }

    fun reset() {
        isOpen = false
    }

    companion object {
        /** Floor for digital silence, so we never return -Infinity. */
        const val SILENCE_DB = -120.0

        fun rmsDbfs(samples: FloatArray, from: Int = 0, until: Int = samples.size): Double {
            require(from in 0..until && until <= samples.size) { "bad range $from..$until" }
            if (until == from) return SILENCE_DB
            var sumSquares = 0.0
            for (i in from until until) {
                val s = samples[i].toDouble()
                sumSquares += s * s
            }
            val rms = sqrt(sumSquares / (until - from))
            return if (rms > 0.0) maxOf(20.0 * log10(rms), SILENCE_DB) else SILENCE_DB
        }
    }
}
