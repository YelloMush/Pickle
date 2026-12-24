package io.github.yellomush.pickle.dsp

import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Synthetic test signals. Deterministic: the noise uses a fixed seed. */
object Signals {
    const val SAMPLE_RATE = 44_100

    /**
     * Σ_k a_k · sin(2π · k · f · t + φ_k), normalised to [peak].
     * [harmonics] lists a_1 (the fundamental), a_2, a_3, …
     * Each harmonic gets its own phase, as in a real plucked string.
     */
    fun harmonic(
        frequency: Double,
        harmonics: DoubleArray = doubleArrayOf(1.0),
        samples: Int,
        peak: Double = 0.5,
        phase: Double = 0.3,
        sampleRate: Int = SAMPLE_RATE,
    ): FloatArray {
        val raw = DoubleArray(samples) { n ->
            val t = n.toDouble() / sampleRate
            harmonics.foldIndexed(0.0) { k, acc, amp ->
                acc + amp * sin(2 * PI * (k + 1) * frequency * t + phase * (k + 1))
            }
        }
        val maxAbs = raw.maxOf { kotlin.math.abs(it) }
        return FloatArray(samples) { (raw[it] / maxAbs * peak).toFloat() }
    }

    fun sine(frequency: Double, samples: Int, peak: Double = 0.5, phase: Double = 0.3): FloatArray =
        harmonic(frequency, doubleArrayOf(1.0), samples, peak, phase)

    /** Adds Gaussian white noise at the given signal-to-noise ratio (in dB, by power). */
    fun withNoise(signal: FloatArray, snrDb: Double, seed: Int = 42): FloatArray {
        val signalPower = signal.sumOf { it.toDouble() * it } / signal.size
        val noiseStd = sqrt(signalPower / Math.pow(10.0, snrDb / 10))
        val rng = Random(seed)
        return FloatArray(signal.size) { (signal[it] + noiseStd * rng.nextGaussian()).toFloat() }
    }

    fun whiteNoise(samples: Int, std: Double, seed: Int = 7): FloatArray {
        val rng = Random(seed)
        return FloatArray(samples) { (std * rng.nextGaussian()).toFloat() }
    }

    /** Box–Muller transform: kotlin.random has no Gaussian generator. */
    private fun Random.nextGaussian(): Double {
        val u1 = nextDouble().coerceAtLeast(1e-300)
        val u2 = nextDouble()
        return sqrt(-2.0 * kotlin.math.ln(u1)) * kotlin.math.cos(2 * PI * u2)
    }
}
