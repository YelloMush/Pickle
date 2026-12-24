package io.github.yellomush.pickle.dsp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

class PitchSmootherTest {

    private fun cents(a: Double, b: Double) = NoteMath.cents(a, b)

    @Test
    fun `constant input passes through unchanged`() {
        val s = PitchSmoother()
        repeat(20) { assertEquals(110.0, s.add(110.0), 1e-9) }
    }

    @Test
    fun `single octave glitch is rejected`() {
        val s = PitchSmoother()
        repeat(10) { s.add(110.0) }
        val out = s.add(220.0) // one-frame octave error
        assertEquals(0.0, cents(out, 110.0), 1e-9)
        assertEquals(0.0, cents(s.add(110.0), 110.0), 1e-9)
    }

    @Test
    fun `small single outlier is removed by the median`() {
        val s = PitchSmoother()
        repeat(10) { s.add(110.0) }
        val out = s.add(110.0 * Math.pow(2.0, 40.0 / 1200)) // +40 cents: under the jump limit
        assertEquals(0.0, cents(out, 110.0), 1e-9)          // median of [0,0,0,0,40] = 0
    }

    @Test
    fun `new note snaps in after jumpFrames consistent frames`() {
        val s = PitchSmoother(jumpFrames = 2)
        repeat(10) { s.add(110.0) }
        s.add(146.83)                         // 1st frame of new note: held
        val out = s.add(146.83)               // 2nd consistent frame: reset onto the new note
        assertTrue(abs(cents(out, 146.83)) < 1e-6, "got $out")
    }

    @Test
    fun `transition frame before a new note does not bias it`() {
        val s = PitchSmoother(jumpFrames = 2)
        repeat(10) { s.add(110.0) }
        s.add(145.8)              // mixed frame straddling both notes, ~12 cents flat of D3
        val out = s.add(146.83)   // first clean D3 frame triggers the reset
        assertEquals(0.0, cents(out, 146.83), 1e-9)
    }

    @Test
    fun `alternating disagreeing jumps never reset`() {
        val s = PitchSmoother(jumpFrames = 2)
        repeat(10) { s.add(110.0) }
        repeat(6) { i -> s.add(if (i % 2 == 0) 220.0 else 330.0) }
        assertEquals(0.0, cents(s.add(110.0), 110.0), 1e-9)
    }

    @Test
    fun `gradual tuning change is tracked by the EMA`() {
        val s = PitchSmoother()
        var f = 108.0
        var out = 0.0
        while (f < 110.0) { out = s.add(f); f += 0.05 } // slow tuning-peg turn, ~31 cents total
        repeat(30) { out = s.add(110.0) }
        assertEquals(0.0, cents(out, 110.0), 0.01)
    }

    @Test
    fun `jitter is reduced`() {
        val s = PitchSmoother()
        val inputs = (0 until 200).map { 110.0 * Math.pow(2.0, (if (it % 2 == 0) 3.0 else -3.0) / 1200) }
        val outputs = inputs.map { s.add(it) }.drop(10)
        val maxDev = outputs.maxOf { abs(cents(it, 110.0)) }
        assertTrue(maxDev < 1.5, "output jitter $maxDev cents vs ±3 input")
    }

    @Test
    fun `reset clears state`() {
        val s = PitchSmoother()
        s.add(110.0)
        s.reset()
        assertFalse(s.hasValue)
        assertEquals(440.0, s.add(440.0), 1e-9)
    }
}
