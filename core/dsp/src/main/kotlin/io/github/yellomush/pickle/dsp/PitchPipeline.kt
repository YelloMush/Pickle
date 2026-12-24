package io.github.yellomush.pickle.dsp

/** Result of analysing one frame. Every variant carries the input level for an optional level meter. */
sealed interface PitchResult {
    val levelDb: Double

    /** Below the noise gate: nothing is being played. */
    data class Silent(override val levelDb: Double) : PitchResult

    /** Loud enough, but no clear period (pick attack, string noise, talking). */
    data class Unpitched(override val levelDb: Double) : PitchResult

    data class Pitched(
        override val levelDb: Double,
        /** Smoothed fundamental in Hz: use this for display. */
        val frequency: Double,
        /** This frame's unsmoothed YIN estimate. */
        val rawFrequency: Double,
        val confidence: Double,
    ) : PitchResult
}

/**
 * Per-frame chain: noise gate → YIN → smoother.
 *
 * Stateful (gate hysteresis, smoother history) and not thread-safe: one instance per audio stream,
 * driven from a single coroutine.
 */
class PitchPipeline(
    val detector: YinPitchDetector = YinPitchDetector(),
    private val gate: NoiseGate = NoiseGate(),
    private val smoother: PitchSmoother = PitchSmoother(),
) {
    /** Recommended frame size: exactly what the detector needs (2784 samples ≈ 63 ms at 44.1 kHz). */
    val frameSize: Int get() = detector.requiredFrameSize

    fun process(frame: FloatArray): PitchResult {
        val levelDb = NoiseGate.rmsDbfs(frame, 0, frameSize)
        if (!gate.update(levelDb)) {
            // Silence ends the current note. The next pluck starts fresh instead of
            // easing in from the previous string's pitch.
            smoother.reset()
            return PitchResult.Silent(levelDb)
        }
        // Unpitched frames do not reset the smoother: a brief noisy frame mid-note should not
        // throw away the history.
        val estimate = detector.detect(frame) ?: return PitchResult.Unpitched(levelDb)
        return PitchResult.Pitched(
            levelDb = levelDb,
            frequency = smoother.add(estimate.frequency),
            rawFrequency = estimate.frequency,
            confidence = estimate.confidence,
        )
    }

    fun reset() {
        gate.reset()
        smoother.reset()
    }
}
