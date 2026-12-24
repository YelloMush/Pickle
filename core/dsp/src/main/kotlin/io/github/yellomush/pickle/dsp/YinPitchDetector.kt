package io.github.yellomush.pickle.dsp

import kotlin.math.ceil
import kotlin.math.floor

/** One YIN estimate. [confidence] = 1 − d'(τ*), in (0, 1]; higher means more periodic. */
data class PitchEstimate(val frequency: Double, val confidence: Double)

/**
 * YIN fundamental-frequency estimator (de Cheveigné & Kawahara, 2002).
 *
 *   d(τ)  = Σ_{j=0}^{W−1} (x_j − x_{j+τ})²                       difference function
 *   d'(τ) = d(τ) / ((1/τ) Σ_{k=1}^{τ} d(k)),  d'(0) = 1          cumulative-mean normalised difference (CMND)
 *   τ*    = first local minimum of d' below [threshold]
 *   τ̂     = parabolic refinement of τ* on d
 *   f0    = fs / τ̂
 *
 * Not thread-safe: scratch buffers are reused across calls to avoid allocation in the audio loop.
 * Use one instance per audio stream.
 */
class YinPitchDetector(
    val sampleRate: Int = 44_100,
    /** Integration window W. Longer means more stable but higher latency and cost. */
    val windowSize: Int = 2048,
    minFrequency: Double = 60.0,
    maxFrequency: Double = 1200.0,
    /**
     * Absolute threshold on d'. A strong 2nd harmonic produces a sub-period dip at τ = T/2.
     * For a fundamental:2nd-harmonic amplitude ratio of 0.3 that dip sits at d' ≈ 0.165,
     * so 0.10 leaves margin against octave-up errors; true-period dips are typically < 0.05.
     */
    val threshold: Double = 0.10,
) {
    /** Shortest lag that is still in range: fs / f_max. */
    val tauMin: Int = floor(sampleRate / maxFrequency).toInt()

    /** Longest lag searched: fs / f_min. */
    val tauMax: Int = ceil(sampleRate / minFrequency).toInt()

    /** Samples the detector reads per call: W + τmax + 1 (the +1 is the right neighbour for interpolation). */
    val requiredFrameSize: Int = windowSize + tauMax + 1

    private val diff = DoubleArray(tauMax + 2)
    private val cmnd = DoubleArray(tauMax + 2)

    init {
        require(sampleRate > 0 && windowSize > 0) { "sampleRate and windowSize must be positive" }
        require(minFrequency > 0 && maxFrequency > minFrequency) { "invalid range $minFrequency..$maxFrequency" }
        require(tauMin >= 2) { "maxFrequency too high for this sample rate" }
        require(threshold in 0.0..1.0) { "threshold must be in 0..1" }
    }

    /**
     * Returns the estimated fundamental, or null if the frame is not clearly periodic
     * or its period lies outside [minFrequency, maxFrequency].
     * Reads the first [requiredFrameSize] samples of [frame].
     */
    fun detect(frame: FloatArray): PitchEstimate? {
        require(frame.size >= requiredFrameSize) {
            "frame has ${frame.size} samples, needs $requiredFrameSize"
        }
        val maxLag = tauMax + 1
        computeDifference(frame, maxLag)
        computeCmnd(maxLag)

        // Search from τ = 2, not from τmin. Searching from τmin would let an above-range pitch
        // (e.g. 1300 Hz, T ≈ 34) lock onto its 2nd period (τ ≈ 68 → 650 Hz): a silent octave error.
        // Finding its true dip first lets us reject it explicitly instead.
        var tau = 2
        while (tau <= tauMax && cmnd[tau] >= threshold) tau++
        if (tau > tauMax) return null

        // Walk down to the bottom of this dip.
        while (tau + 1 <= maxLag && cmnd[tau + 1] < cmnd[tau]) tau++

        // Bottom below the range (pitch too high) or still falling at the edge (pitch too low,
        // e.g. 55 Hz whose dip at τ ≈ 802 is beyond τmax): out of range, not a valid estimate.
        if (tau < tauMin || tau >= maxLag) return null

        val refinedTau = parabolicMinimum(diff, tau)
        return PitchEstimate(
            frequency = sampleRate / refinedTau,
            confidence = (1.0 - cmnd[tau]).coerceIn(0.0, 1.0),
        )
    }

    /** O(W · τmax) direct form: ~1.5 M multiply-adds for the defaults. */
    private fun computeDifference(x: FloatArray, maxLag: Int) {
        diff[0] = 0.0
        for (lag in 1..maxLag) {
            var sum = 0.0
            for (j in 0 until windowSize) {
                val delta = (x[j] - x[j + lag]).toDouble()
                sum += delta * delta
            }
            diff[lag] = sum
        }
    }

    private fun computeCmnd(maxLag: Int) {
        cmnd[0] = 1.0
        var runningSum = 0.0
        for (lag in 1..maxLag) {
            runningSum += diff[lag]
            // Digital silence: d ≡ 0. Report "not periodic" rather than 0/0.
            cmnd[lag] = if (runningSum > 0.0) diff[lag] * lag / runningSum else 1.0
        }
    }

    /**
     * Vertex of the parabola through (τ−1, y₋), (τ, y₀), (τ+1, y₊):
     *   τ̂ = τ + (y₋ − y₊) / (2 (y₋ − 2y₀ + y₊))
     *
     * Fitted on the raw d, not d': d' divides by a running mean that changes with τ,
     * and that tilts the dip and biases the vertex. Precision matters here:
     * 1 cent at 440 Hz is only Δτ ≈ 0.058 samples.
     */
    private fun parabolicMinimum(y: DoubleArray, tau: Int): Double {
        val left = y[tau - 1]
        val mid = y[tau]
        val right = y[tau + 1]
        val curvature = left - 2.0 * mid + right
        if (curvature <= 0.0) return tau.toDouble() // flat or not a minimum: no refinement
        val offset = (left - right) / (2.0 * curvature)
        return tau + offset.coerceIn(-1.0, 1.0)
    }
}
