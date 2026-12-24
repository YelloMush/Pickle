package io.github.yellomush.pickle.dsp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class NoteMathTest {

    @ParameterizedTest
    @ValueSource(doubles = [430.0, 440.0, 450.0])
    fun `A4 maps to the reference for any calibration`(a4: Double) {
        assertEquals(a4, NoteMath.frequencyOf(69, a4), 1e-12)
        assertEquals(69, NoteMath.nearestMidi(a4, a4))
    }

    @Test
    fun `guitar open strings at A4 = 440`() {
        val expected = listOf(82.4069, 110.0, 146.8324, 195.9977, 246.9417, 329.6276)
        Tunings.STANDARD.frequencies().zip(expected).forEach { (actual, exp) -> assertEquals(exp, actual, 1e-3) }
    }

    @Test
    fun `octave doubles frequency`() {
        assertEquals(2.0 * NoteMath.frequencyOf(40), NoteMath.frequencyOf(52), 1e-9)
    }

    @ParameterizedTest
    @ValueSource(doubles = [430.0, 440.0, 450.0])
    fun `frequency to MIDI round trip`(a4: Double) {
        for (midi in 28..96) assertEquals(midi, NoteMath.nearestMidi(NoteMath.frequencyOf(midi, a4), a4))
    }

    @Test
    fun `nearest note switches at the quarter-tone`() {
        val e2 = NoteMath.frequencyOf(40)
        assertEquals(40, NoteMath.nearestMidi(e2 * Math.pow(2.0, 49.0 / 1200)))
        assertEquals(41, NoteMath.nearestMidi(e2 * Math.pow(2.0, 51.0 / 1200)))
    }

    @Test
    fun `cents formula`() {
        assertEquals(0.0, NoteMath.cents(440.0, 440.0), 1e-12)
        assertEquals(1200.0, NoteMath.cents(880.0, 440.0), 1e-9)
        assertEquals(100.0, NoteMath.cents(NoteMath.frequencyOf(70), NoteMath.frequencyOf(69)), 1e-9)
        assertEquals(3.9302, NoteMath.cents(441.0, 440.0), 1e-4)
        assertEquals(-NoteMath.cents(441.0, 440.0), NoteMath.cents(440.0, 441.0), 1e-12)
    }

    @Test
    fun `note names use scientific pitch notation`() {
        assertEquals("E2", NoteMath.noteName(40))
        assertEquals("A4", NoteMath.noteName(69))
        assertEquals("C4", NoteMath.noteName(60))
        assertEquals("C#4", NoteMath.noteName(61))
        assertEquals("B3", NoteMath.noteName(59))
    }

    @Test
    fun `non-positive frequency is rejected`() {
        assertThrows<IllegalArgumentException> { NoteMath.cents(0.0, 440.0) }
        assertThrows<IllegalArgumentException> { NoteMath.midiOf(-1.0) }
    }
}
