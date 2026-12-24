package io.github.yellomush.pickle.dsp

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

/** End-to-end: continuous PCM stream → SlidingWindow → PitchPipeline, the same path the app uses. */
class PitchPipelineTest {

    private fun runStream(signal: FloatArray, chunk: Int = 1792): List<PitchResult> {
        val pipeline = PitchPipeline()
        val window = SlidingWindow(pipeline.frameSize, hopSize = 1024)
        val results = mutableListOf<PitchResult>()
        var i = 0
        while (i < signal.size) { // feed in device-sized chunks, as AudioRecord.read() would
            val n = minOf(chunk, signal.size - i)
            window.push(signal.copyOfRange(i, i + n)) { results += pipeline.process(it) }
            i += n
        }
        return results
    }

    @Test
    fun `silence produces only Silent`() {
        val results = runStream(FloatArray(44_100))
        assertTrue(results.isNotEmpty() && results.all { it is PitchResult.Silent })
    }

    @Test
    fun `quiet room noise below the gate is Silent`() {
        val results = runStream(Signals.whiteNoise(44_100, std = 0.001)) // ≈ −60 dBFS
        assertTrue(results.all { it is PitchResult.Silent })
    }

    @Test
    fun `one second of low E gives stable readings within 1 cent`() {
        val e2 = NoteMath.frequencyOf(40)
        val signal = Signals.withNoise(Signals.harmonic(e2, doubleArrayOf(0.6, 1.0, 0.5, 0.3), 44_100), 25.0)
        val pitched = runStream(signal).filterIsInstance<PitchResult.Pitched>()
        assertTrue(pitched.size >= 38, "expected ~40 frames per second, got ${pitched.size}")
        val maxErr = pitched.maxOf { abs(NoteMath.cents(it.frequency, e2)) }
        println("low E: ${pitched.size} frames, max smoothed error %.4f cents".format(maxErr))
        assertTrue(maxErr <= 1.0, "max error $maxErr cents")
    }

    @Test
    fun `note change from A to D is followed within a few frames`() {
        val a2 = NoteMath.frequencyOf(45)
        val d3 = NoteMath.frequencyOf(50)
        val signal = Signals.harmonic(a2, doubleArrayOf(1.0, 0.5), 22_050) +
            Signals.harmonic(d3, doubleArrayOf(1.0, 0.5), 22_050)
        val pitched = runStream(signal).filterIsInstance<PitchResult.Pitched>()
        // Once the smoothed value leaves A2, it must land on D3 (±1 cent) within 3 frames (~70 ms)
        // and never drift away again: no slow glide that would make the needle creep after a pluck.
        val lastOnA = pitched.indexOfLast { abs(NoteMath.cents(it.frequency, a2)) <= 1.0 }
        val firstOnD = pitched.indexOfFirst { abs(NoteMath.cents(it.frequency, d3)) <= 1.0 }
        assertTrue(firstOnD - lastOnA in 1..3, "switch took ${firstOnD - lastOnA} frames")
        assertTrue(
            pitched.drop(firstOnD).all { abs(NoteMath.cents(it.frequency, d3)) <= 1.0 },
            "smoothed pitch left D3 after settling",
        )
    }
}
