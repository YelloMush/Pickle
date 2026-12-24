package io.github.yellomush.pickle.theory

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

private val STANDARD = listOf(40, 45, 50, 55, 59, 64)
private val DROP_D = listOf(38, 45, 50, 55, 59, 64)
private val DADGAD = listOf(38, 45, 50, 55, 57, 62)

class SpellingTest {
    private fun spell(type: ScaleType, root: String) = type.spell(NoteName.parse(root)).joinToString(" ")

    @Test
    fun `major scales use one of each letter`() {
        assertEquals("C D E F G A B", spell(ScaleTypes.MAJOR, "C"))
        assertEquals("F G A B♭ C D E", spell(ScaleTypes.MAJOR, "F"))
        assertEquals("D E F♯ G A B C♯", spell(ScaleTypes.MAJOR, "D"))
        assertEquals("E♭ F G A♭ B♭ C D", spell(ScaleTypes.MAJOR, "Eb"))
    }

    @Test
    fun `pentatonic and blues spellings`() {
        assertEquals("A C D E G", spell(ScaleTypes.MINOR_PENTATONIC, "A"))
        assertEquals("E G A B♭ B D", spell(ScaleTypes.BLUES, "E"))
        assertEquals("G A B D E", spell(ScaleTypes.MAJOR_PENTATONIC, "G"))
    }

    @Test
    fun `modes and labels`() {
        assertEquals("D E F G A B C", spell(ScaleTypes.DORIAN, "D"))
        assertEquals("1 2 ♭3 4 5 6 ♭7", ScaleTypes.DORIAN.formula)
        assertEquals("1 2 3 ♯4 5 6 7", ScaleTypes.LYDIAN.formula)
        assertEquals("1 ♭3 4 ♭5 5 ♭7", ScaleTypes.BLUES.formula)
    }

    @Test
    fun `every type spells in every key without errors`() {
        ScaleTypes.ALL.forEach { type ->
            NoteName.KEYS.forEach { key ->
                val notes = type.spell(key)
                assertEquals(type.semitones.map { (key.pitchClass + it) % 12 }, notes.map { it.pitchClass }, "${type.id} in $key")
            }
        }
    }
}

class FretboardTest {

    private fun assertValid(positions: List<Position>, rootPc: Int, type: ScaleType, tuning: List<Int>) {
        positions.forEach { p ->
            val midis = p.notes.map { it.midi }
            assertEquals(midis.sorted(), midis, "${type.id} pos ${p.number} not ascending")
            assertEquals(midis.distinct(), midis, "${type.id} pos ${p.number} repeats a pitch")
            p.notes.forEach { n ->
                assertEquals(tuning[n.string] + n.fret, n.midi)
                assertTrue(type.degreeOf(n.midi % 12, rootPc) != null, "foreign note in ${type.id}")
                assertTrue(n.finger in 0..4 && (n.fret == 0) == (n.finger == 0), "bad finger $n")
            }
            assertEquals(type.semitones.toSet(), p.notes.map { Math.floorMod(it.midi - rootPc, 12) }.toSet(),
                "${type.id} pos ${p.number} misses degrees")
        }
    }

    @ParameterizedTest(name = "7-note scales in all keys, tuning {0}")
    @ValueSource(ints = [0, 1, 2])
    fun `three-notes-per-string positions`(tuningIndex: Int) {
        val tuning = listOf(STANDARD, DROP_D, DADGAD)[tuningIndex]
        ScaleTypes.SCALES.filter { it.degrees.size == 7 }.forEach { type ->
            NoteName.KEYS.forEach { key ->
                val positions = Fretboard.positions(tuning, key.pitchClass, type)
                // Standard: all 7. Alternate tunings can make one shape need a >4-fret stretch;
                // such shapes are dropped rather than shown unplayable.
                if (tuning == STANDARD) assertEquals(7, positions.size, "${type.id} in $key")
                else assertTrue(positions.size >= 6, "${type.id} in $key: ${positions.size}")
                positions.forEach { p -> p.notes.groupBy { it.string }.values.forEach { assertEquals(3, it.size) } }
                assertValid(positions, key.pitchClass, type, tuning)
            }
        }
    }

    @Test
    fun `A minor pentatonic box 1 is the classic shape`() {
        val box = Fretboard.positions(STANDARD, 9, ScaleTypes.MINOR_PENTATONIC).first()
        assertEquals(listOf(5, 8, 5, 7, 5, 7, 5, 7, 5, 8, 5, 8), box.notes.map { it.fret })
        assertEquals(listOf(1, 4, 1, 3, 1, 3, 1, 3, 1, 4, 1, 4), box.notes.map { it.finger })
        assertEquals(23, box.practiceSequence().size)
    }

    @Test
    fun `pentatonic has 5 boxes in every key`() {
        NoteName.KEYS.forEach { key ->
            listOf(ScaleTypes.MINOR_PENTATONIC, ScaleTypes.MAJOR_PENTATONIC).forEach { type ->
                val positions = Fretboard.positions(STANDARD, key.pitchClass, type)
                assertEquals(5, positions.size)
                assertValid(positions, key.pitchClass, type, STANDARD)
            }
        }
    }

    @Test
    fun `blues box 1 adds the blue note on the A and G strings`() {
        val box = Fretboard.positions(STANDARD, 9, ScaleTypes.BLUES).first()
        val blue = box.notes.filter { it.degree?.label == "♭5" }.map { it.string to it.fret }
        assertEquals(listOf(1 to 6, 3 to 8), blue)
        assertValid(listOf(box), 9, ScaleTypes.BLUES, STANDARD)
    }

    @Test
    fun `arpeggio positions contain only chord tones`() {
        ScaleTypes.ARPEGGIOS.forEach { type ->
            NoteName.KEYS.forEach { key ->
                val positions = Fretboard.positions(STANDARD, key.pitchClass, type)
                assertTrue(positions.size >= 2, "${type.id} in $key has ${positions.size} positions")
                assertValid(positions, key.pitchClass, type, STANDARD)
                positions.forEach { p -> assertTrue(p.maxFret - p.minFret <= 4) }
            }
        }
    }

    @Test
    fun `spider exercise goes up and down one finger per fret`() {
        val notes = FingerExercises.spider(STANDARD, listOf(1, 2, 3, 4), startFret = 5)
        assertEquals(47, notes.size)
        assertEquals(listOf(5, 6, 7, 8), notes.take(4).map { it.fret })
        assertEquals(listOf(45, 46, 47, 48), notes.take(4).map { it.midi })
        assertEquals(notes.first(), notes.last())
    }
}

class ChordTest {

    @Test
    fun `every open shape sounds only chord tones and includes root and third`() {
        ChordShapes.OPEN.forEach { (name, shape) ->
            val chord = Chord.parse(name)
            val pcs = shape.sounding().map { it % 12 }.toSet()
            assertTrue(chord.pitchClasses.containsAll(pcs), "$name has foreign notes")
            assertTrue(chord.root.pitchClass in pcs, "$name lacks root")
            assertTrue((chord.root.pitchClass + chord.quality.semitones[1]) % 12 in pcs, "$name lacks third")
        }
    }

    @Test
    fun `movable shapes sound every chord tone in every key`() {
        NoteName.KEYS.forEach { key ->
            ChordQuality.entries.forEach { quality ->
                val chord = Chord(key, quality)
                if (ChordShapes.isOpenChord(chord)) return@forEach
                val shape = ChordShapes.forChord(chord)
                assertEquals(chord.pitchClasses, shape.sounding().map { it % 12 }.toSet(), chord.name)
                assertTrue(shape.barreFret!! in 1..12)
            }
        }
    }

    @Test
    fun `chord parsing`() {
        assertEquals("F♯m", Chord.parse("F#m").name)
        assertEquals("B♭maj7", Chord.parse("Bbmaj7").name)
        assertEquals("Bm7♭5", Chord.parse("Bm7b5").name)
    }

    @Test
    fun `progressions realise in a key`() {
        fun names(t: ProgressionTemplate, key: String) = t.realize(NoteName.parse(key)).joinToString(" ")
        assertEquals("C G Am F", names(Progressions.POP, "C"))
        assertEquals("G D Em C", names(Progressions.POP, "G"))
        assertEquals("Dm7 G7 Cmaj7 Cmaj7", names(Progressions.TWO_FIVE_ONE, "C"))
        assertEquals("Am G F G", names(Progressions.MINOR_ROCK, "A"))
        assertEquals("A7 A7 A7 A7 D7 D7 A7 A7 E7 D7 A7 E7", names(Progressions.TWELVE_BAR, "A"))
        assertEquals("B♭ F Gm E♭", names(Progressions.POP, "Bb"))
        assertEquals("F♯°", Harmony.chordFor("vii°", NoteName.parse("G")).name)
    }
}
