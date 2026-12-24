package io.github.yellomush.pickle.dsp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TuningTest {

    @Test
    fun `preset note names`() {
        fun names(t: Tuning) = t.strings.joinToString(" ") { NoteMath.noteName(it) }
        assertEquals("E2 A2 D3 G3 B3 E4", names(Tunings.STANDARD))
        assertEquals("D2 A2 D3 G3 B3 E4", names(Tunings.DROP_D))
        assertEquals("D2 A2 D3 G3 A3 D4", names(Tunings.DADGAD))
        assertEquals("D2 G2 D3 G3 B3 D4", names(Tunings.OPEN_G))
        assertEquals("D#2 G#2 C#3 F#3 A#3 D#4", names(Tunings.HALF_STEP_DOWN))
    }

    @Test
    fun `preset ids are unique`() {
        assertEquals(Tunings.PRESETS.size, Tunings.PRESETS.map { it.id }.toSet().size)
    }

    @Test
    fun `closest string picks by cents`() {
        val t = Tunings.STANDARD
        assertEquals(0, t.closestStringIndex(80.0))   // slightly flat low E
        assertEquals(1, t.closestStringIndex(112.0))  // slightly sharp A
        assertEquals(5, t.closestStringIndex(335.0))  // high E
        assertEquals(3, t.closestStringIndex(200.0))  // G
    }

    @Test
    fun `frequencies follow A4 calibration`() {
        assertEquals(82.4069 * 432 / 440, Tunings.STANDARD.frequencies(432.0)[0], 1e-3)
    }

    @Test
    fun `invalid tunings are rejected`() {
        assertThrows<IllegalArgumentException> { Tuning("x", "Empty", emptyList()) }
        assertThrows<IllegalArgumentException> { Tuning("x", "Bad", listOf(200)) }
        assertThrows<IllegalArgumentException> { Tuning(" ", "Blank id", listOf(40)) }
    }
}
