package io.github.yellomush.pickle.dsp

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SlidingWindowTest {

    /** Ramp 0, 1, 2, … so every sample's position is checkable. */
    private fun ramp(n: Int) = FloatArray(n) { it.toFloat() }

    @Test
    fun `emits frames of the last frameSize samples every hop`() {
        val w = SlidingWindow(frameSize = 10, hopSize = 4)
        val frames = mutableListOf<FloatArray>()
        w.push(ramp(30)) { frames += it.copyOf() }
        // Hops end at 4, 8, 12, …, 28; first full frame at 12 samples.
        assertEquals(listOf(12, 16, 20, 24, 28), frames.map { it.last().toInt() + 1 })
        frames.forEach { f -> assertArrayEquals(FloatArray(10) { f[0] + it }, f) } // contiguous
    }

    @Test
    fun `result is independent of chunk sizes`() {
        val input = ramp(5000)
        fun run(chunk: Int): List<FloatArray> {
            val w = SlidingWindow(frameSize = 2784, hopSize = 1024)
            val out = mutableListOf<FloatArray>()
            var i = 0
            while (i < input.size) {
                val n = minOf(chunk, input.size - i)
                w.push(input.copyOfRange(i, i + n)) { out += it.copyOf() }
                i += n
            }
            return out
        }
        val reference = run(5000)
        listOf(1, 7, 256, 1000, 3000).forEach { chunk ->
            val got = run(chunk)
            assertEquals(reference.size, got.size, "chunk=$chunk")
            reference.zip(got).forEach { (a, b) -> assertArrayEquals(a, b, "chunk=$chunk") }
        }
    }

    @Test
    fun `respects length argument`() {
        val w = SlidingWindow(frameSize = 4, hopSize = 4)
        var count = 0
        w.push(ramp(100), length = 7) { count++ }
        assertEquals(1, count)
    }

    @Test
    fun `pcm conversion maps full scale to plus-minus one`() {
        val out = shortArrayOf(Short.MIN_VALUE, 0, 16384, Short.MAX_VALUE).toFloatSamples()
        assertArrayEquals(floatArrayOf(-1f, 0f, 0.5f, 32767f / 32768f), out)
    }
}
