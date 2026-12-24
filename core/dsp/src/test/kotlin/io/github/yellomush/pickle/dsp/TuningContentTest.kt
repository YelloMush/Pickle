package io.github.yellomush.pickle.dsp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TuningContentTest {
    @Test
    fun `presets load from content with the same notes as before`() {
        // MIDI: D2=38 Eb2=39 E2=40 G2=43 Ab2=44 A2=45 Db3=49 D3=50 Gb3=54 G3=55 A3=57 Bb3=58 B3=59 D4=62 Eb4=63 E4=64
        assertEquals(
            mapOf(
                "standard" to listOf(40, 45, 50, 55, 59, 64),
                "drop_d" to listOf(38, 45, 50, 55, 59, 64),
                "dadgad" to listOf(38, 45, 50, 55, 57, 62),
                "open_g" to listOf(38, 43, 50, 55, 59, 62),
                "half_step_down" to listOf(39, 44, 49, 54, 58, 63),
            ),
            Tunings.PRESETS.associate { it.id to it.strings },
        )
        assertEquals("Standard", Tunings.STANDARD.name)
    }

    @Test
    fun `note names parse in scientific pitch notation`() {
        assertEquals(40, NoteMath.parseNote("E2"))
        assertEquals(39, NoteMath.parseNote("Eb2"))
        assertEquals(39, NoteMath.parseNote("D#2"))
        assertEquals(39, NoteMath.parseNote("E♭2"))
        assertEquals(60, NoteMath.parseNote("C4"))
        assertEquals(23, NoteMath.parseNote("B0")) // 5-string bass low B
        assertThrows<IllegalArgumentException> { NoteMath.parseNote("H2") }
        assertThrows<IllegalArgumentException> { NoteMath.parseNote("E") }
    }
}
