package io.github.yellomush.pickle.dsp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.math.abs

class YinPitchDetectorTest {

    private val detector = YinPitchDetector()
    private val frameSize = detector.requiredFrameSize

    private fun assertWithinCents(expectedHz: Double, signal: FloatArray, toleranceCents: Double = 1.0) {
        val estimate = detector.detect(signal)
        assertNotNull(estimate, "no pitch detected for $expectedHz Hz")
        estimate!!
        val cents = NoteMath.cents(estimate.frequency, expectedHz)
        println("expected %8.3f Hz  got %9.4f Hz  error %+7.4f cents  confidence %.3f"
            .format(expectedHz, estimate.frequency, cents, estimate.confidence))
        assertTrue(abs(cents) <= toleranceCents, "error $cents cents exceeds ±$toleranceCents for $expectedHz Hz")
    }

    // Open strings of a standard-tuned guitar, plus A4 and A5.
    @ParameterizedTest(name = "pure sine {0} Hz")
    @ValueSource(doubles = [82.41, 110.0, 146.83, 196.0, 246.94, 329.63, 440.0, 880.0])
    fun `pure sine within 1 cent`(hz: Double) {
        assertWithinCents(hz, Signals.sine(hz, frameSize))
    }

    // Decaying harmonic series, typical of a plucked string.
    @ParameterizedTest(name = "harmonic-rich {0} Hz")
    @ValueSource(doubles = [82.41, 110.0, 146.83, 196.0, 246.94, 329.63, 440.0, 880.0])
    fun `sine with harmonics within 1 cent`(hz: Double) {
        val signal = Signals.harmonic(hz, doubleArrayOf(1.0, 0.5, 0.33, 0.25), frameSize)
        assertWithinCents(hz, signal)
    }

    // On low strings the 2nd harmonic is often louder than the fundamental. Naive FFT peak-picking
    // reports the octave above; YIN must still find the true period.
    @ParameterizedTest(name = "weak fundamental {0} Hz")
    @ValueSource(doubles = [82.41, 110.0, 146.83])
    fun `weak fundamental does not cause octave error`(hz: Double) {
        val signal = Signals.harmonic(hz, doubleArrayOf(0.3, 1.0, 0.6, 0.3), frameSize)
        assertWithinCents(hz, signal)
    }

    @ParameterizedTest(name = "noisy sine {0} Hz")
    @ValueSource(doubles = [82.41, 110.0, 440.0])
    fun `harmonic signal with 20 dB SNR noise within 1 cent`(hz: Double) {
        val clean = Signals.harmonic(hz, doubleArrayOf(1.0, 0.5, 0.33), frameSize)
        assertWithinCents(hz, Signals.withNoise(clean, snrDb = 20.0))
    }

    @ParameterizedTest(name = "phase {0}")
    @ValueSource(doubles = [0.0, 1.0, 2.0, 3.0, 4.0, 5.0])
    fun `result does not depend on starting phase`(phase: Double) {
        assertWithinCents(110.0, Signals.sine(110.0, frameSize, phase = phase))
    }

    @Test
    fun `quiet signal is detected - YIN is amplitude invariant`() {
        assertWithinCents(196.0, Signals.sine(196.0, frameSize, peak = 0.005)) // ≈ −49 dBFS
    }

    @Test
    fun `tuning slightly off is measured accurately`() {
        val flat = NoteMath.frequencyOf(45) * Math.pow(2.0, -12.0 / 1200) // A2, 12 cents flat
        val estimate = detector.detect(Signals.harmonic(flat, doubleArrayOf(1.0, 0.5, 0.3), frameSize))!!
        assertEquals(-12.0, NoteMath.cents(estimate.frequency, NoteMath.frequencyOf(45)), 1.0)
    }

    @Test
    fun `digital silence returns null`() {
        assertNull(detector.detect(FloatArray(frameSize)))
    }

    @Test
    fun `white noise returns null`() {
        assertNull(detector.detect(Signals.whiteNoise(frameSize, std = 0.1)))
    }

    // 58 Hz: period 760 > τmax 735, but d' at τmax is already < threshold and still falling.
    // Without the edge check this would be reported as ~60 Hz.
    @ParameterizedTest(name = "below range {0} Hz")
    @ValueSource(doubles = [40.0, 50.0, 55.0, 58.0])
    fun `below range returns null instead of a wrong pitch`(hz: Double) {
        assertNull(detector.detect(Signals.sine(hz, frameSize)))
    }

    // 1400 Hz: period 31.5 < τmin 36. Its 2nd period (63) is in range: without the
    // search-from-τ=2 rule this would be reported as 700 Hz.
    @ParameterizedTest(name = "above range {0} Hz")
    @ValueSource(doubles = [1250.0, 1400.0, 2000.0])
    fun `above range returns null instead of an octave-down pitch`(hz: Double) {
        assertNull(detector.detect(Signals.harmonic(hz, doubleArrayOf(1.0, 0.4), frameSize)))
    }

    @Test
    fun `confidence is high for a clean tone`() {
        val estimate = detector.detect(Signals.sine(220.0, frameSize))!!
        assertTrue(estimate.confidence > 0.95, "confidence ${estimate.confidence}")
    }

    @Test
    fun `lag bounds follow from the frequency range`() {
        assertEquals(36, detector.tauMin)   // ⌊44100 / 1200⌋
        assertEquals(735, detector.tauMax)  // ⌈44100 / 60⌉
        assertEquals(2048 + 735 + 1, detector.requiredFrameSize)
    }

    @Test
    fun `too-short frame is rejected`() {
        assertThrows<IllegalArgumentException> { detector.detect(FloatArray(frameSize - 1)) }
    }
}
