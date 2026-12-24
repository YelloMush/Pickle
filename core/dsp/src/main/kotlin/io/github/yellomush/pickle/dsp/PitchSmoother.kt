package io.github.yellomush.pickle.dsp

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow

/**
 * Two-stage smoother working in log-frequency (cents relative to a fixed 440 Hz reference):
 *
 *   u_t = 1200 · log2(f_t / 440)
 *   m_t = median(u_{t−k+1..t})                 removes single-frame outliers (octave glitches)
 *   y_t = α · m_t + (1 − α) · y_{t−1}           removes residual jitter
 *
 * Why cents and not Hz: a 1 Hz wobble is 21 cents on low E but only 4 cents on A4.
 * Averaging in Hz would weight strings unequally. In log space every string behaves alike.
 *
 * Note changes: if an input lands more than [jumpCents] from the current output, it is held back
 * as a candidate. Only when [jumpFrames] consecutive inputs agree on the new note does the smoother
 * reset onto it. One-off glitches are ignored, and a genuinely new note snaps into place
 * instead of the needle gliding slowly across from the old one.
 */
class PitchSmoother(
    val medianSize: Int = 5,
    val alpha: Double = 0.35,
    val jumpCents: Double = 80.0,
    val jumpFrames: Int = 2,
) {
    init {
        require(medianSize >= 1) { "medianSize must be >= 1" }
        require(alpha > 0.0 && alpha <= 1.0) { "alpha must be in (0, 1]" }
        require(jumpCents > 0.0 && jumpFrames >= 1) { "invalid jump parameters" }
    }

    private val history = ArrayDeque<Double>(medianSize)
    private val candidates = ArrayList<Double>(jumpFrames)
    private val sortScratch = DoubleArray(medianSize)
    private var ema = 0.0

    val hasValue: Boolean get() = history.isNotEmpty()

    /** Feeds one raw estimate and returns the smoothed frequency in Hz. */
    fun add(frequency: Double): Double {
        require(frequency > 0.0) { "frequency must be > 0" }
        val u = toCents(frequency)

        if (hasValue && abs(u - ema) > jumpCents) {
            // Start a new candidate run if this input disagrees with the previous candidate.
            if (candidates.isNotEmpty() && abs(u - candidates.last()) > jumpCents) candidates.clear()
            candidates += u
            if (candidates.size < jumpFrames) return toHz(ema) // hold: maybe just a glitch
            // Seed only with the latest frame: earlier candidates usually straddle the old and new
            // note (or the pick attack). Seeding with them starts the needle several cents off.
            reset()
            push(u)
            return toHz(ema)
        }

        candidates.clear()
        push(u)
        return toHz(ema)
    }

    fun reset() {
        history.clear()
        candidates.clear()
        ema = 0.0
    }

    private fun push(u: Double) {
        val first = history.isEmpty()
        if (history.size == medianSize) history.removeFirst()
        history.addLast(u)
        val m = median()
        ema = if (first) m else alpha * m + (1.0 - alpha) * ema
    }

    private fun median(): Double {
        val n = history.size
        for (i in 0 until n) sortScratch[i] = history[i]
        sortScratch.sort(0, n)
        return if (n % 2 == 1) sortScratch[n / 2] else (sortScratch[n / 2 - 1] + sortScratch[n / 2]) / 2.0
    }

    private fun toCents(hz: Double) = 1200.0 * log2(hz / REFERENCE_HZ)
    private fun toHz(cents: Double) = REFERENCE_HZ * 2.0.pow(cents / 1200.0)

    private companion object {
        /** Fixed reference for the internal log scale only; independent of the user's A4 setting. */
        const val REFERENCE_HZ = 440.0
    }
}
