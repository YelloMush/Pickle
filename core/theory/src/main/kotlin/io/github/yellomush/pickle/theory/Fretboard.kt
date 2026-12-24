package io.github.yellomush.pickle.theory

/**
 * One note on the neck. Strings are indexed from the lowest-pitched (0) upwards.
 * [finger]: 0 = open string, 1 = index … 4 = pinky.
 */
data class FretNote(
    val string: Int,
    val fret: Int,
    val midi: Int,
    val degree: Degree?,
    val finger: Int,
)

/** A playable shape: notes in ascending pitch order, one hand position (with small shifts). */
data class Position(val number: Int, val notes: List<FretNote>) {
    val minFret: Int get() = notes.minOf { it.fret }
    val maxFret: Int get() = notes.maxOf { it.fret }

    /** Up and back down, without repeating the top note: the standard practice order. */
    fun practiceSequence(): List<FretNote> = notes + notes.asReversed().drop(1)
}

/**
 * Generates scale and arpeggio positions for any tuning.
 *
 * A note at (string s, fret f) has MIDI m = tuning[s] + f and belongs to a pattern with root r iff
 * (m − r) mod 12 ∈ S. Shapes are computed, not stored, so they work in Drop D, DADGAD and custom tunings.
 */
object Fretboard {
    const val DEFAULT_MAX_FRET = 17

    /** Every pattern note between [fromFret] and [toFret]: the "whole neck" view. */
    fun allNotes(tuning: List<Int>, rootPc: Int, type: ScaleType, fromFret: Int = 0, toFret: Int = 15): List<FretNote> =
        tuning.indices.flatMap { s ->
            (fromFret..toFret).mapNotNull { f ->
                val midi = tuning[s] + f
                type.degreeOf(midi % 12, rootPc)?.let { FretNote(s, f, midi, it, finger = 0) }
            }
        }

    fun positions(tuning: List<Int>, rootPc: Int, type: ScaleType, maxFret: Int = DEFAULT_MAX_FRET): List<Position> =
        when {
            type.family == PatternFamily.Arpeggio -> arpeggioPositions(tuning, rootPc, type, maxFret)
            type.id == ScaleTypes.BLUES.id -> bluesPositions(tuning, rootPc, maxFret)
            type.degrees.size == 7 -> notesPerString(tuning, rootPc, type, perString = 3, maxFret)
            type.degrees.size == 5 -> notesPerString(tuning, rootPc, type, perString = 2, maxFret)
            else -> emptyList()
        }

    /**
     * N-notes-per-string positions: 3 for 7-note scales (the "3NPS" system: 7 positions),
     * 2 for pentatonics (the classic 5 boxes). Position k starts on scale degree k on the lowest string.
     */
    private fun notesPerString(
        tuning: List<Int>, rootPc: Int, type: ScaleType, perString: Int, maxFret: Int,
    ): List<Position> {
        val semis = type.semitones
        return semis.indices.mapNotNull { start ->
            val firstFret = Math.floorMod(rootPc + semis[start] - tuning[0], 12)
            // Try the lowest occurrence, then an octave up if the shape would need negative frets.
            listOf(firstFret, firstFret + 12).firstNotNullOfOrNull { fret ->
                buildNps(tuning, type, rootPc, start, tuning[0] + fret, perString, maxFret)
            }?.let { notes -> Position(start + 1, assignFingers(notes, perString)) }
        }
    }

    private fun buildNps(
        tuning: List<Int>, type: ScaleType, rootPc: Int, startIndex: Int, startMidi: Int, perString: Int, maxFret: Int,
    ): List<FretNote>? {
        val semis = type.semitones
        val n = semis.size
        val notes = ArrayList<FretNote>(tuning.size * perString)
        var index = startIndex
        var midi = startMidi
        for (s in tuning.indices) {
            repeat(perString) {
                val fret = midi - tuning[s]
                if (fret < 0 || fret > maxFret) return null
                notes += FretNote(s, fret, midi, type.degreeOf(midi % 12, rootPc), finger = 0)
                val next = (index + 1) % n
                midi += Math.floorMod(semis[next] - semis[index], 12).let { if (it == 0) 12 else it }
                index = next
            }
        }
        // Reject shapes that would need an unplayable stretch on one string.
        val widest = notes.groupBy { it.string }.values.maxOf { it.last().fret - it.first().fret }
        return if (widest <= 4) notes else null
    }

    /** Blues = minor pentatonic boxes + the ♭5 placed between the 4 and the 5 where it fits the box. */
    private fun bluesPositions(tuning: List<Int>, rootPc: Int, maxFret: Int): List<Position> {
        val blueDegree = ScaleTypes.BLUES.degrees.first { it.semitones == 6 }
        return notesPerString(tuning, rootPc, ScaleTypes.MINOR_PENTATONIC, 2, maxFret).map { box ->
            val withBlue = ArrayList<FretNote>(box.notes)
            box.notes.zipWithNext().filter { (a, b) -> a.degree?.semitones == 5 && b.degree?.semitones == 7 }
                .forEach { (four, five) ->
                    val candidates = listOf(
                        FretNote(four.string, four.fret + 1, four.midi + 1, blueDegree, 0),
                        FretNote(five.string, five.fret - 1, five.midi - 1, blueDegree, 0),
                    )
                    val fits = candidates.firstOrNull { it.fret in box.minFret..box.maxFret && it.fret >= 0 }
                        ?: candidates.first()
                    withBlue += fits
                }
            Position(box.number, assignFingers(withBlue.sortedBy { it.midi }, perString = 2))
        }
    }

    /**
     * Arpeggio positions: all chord tones inside a 5-fret window [f0, f0 + 4], one window per root
     * on the three lowest strings (the root-on-6th/5th/4th-string shapes).
     */
    private fun arpeggioPositions(tuning: List<Int>, rootPc: Int, type: ScaleType, maxFret: Int): List<Position> {
        val starts = (0..minOf(2, tuning.lastIndex)).flatMap { s ->
            val r = Math.floorMod(rootPc - tuning[s], 12)
            listOf(r, r + 12).filter { it + 3 <= maxFret }.map { maxOf(0, it - 1) }
        }.sorted()
        // Merge windows that start within one fret of each other.
        val windows = starts.fold(mutableListOf<Int>()) { acc, f -> if (acc.isEmpty() || f - acc.last() > 1) acc += f; acc }

        return windows.mapIndexedNotNull { i, f0 ->
            val notes = tuning.indices.flatMap { s ->
                (f0..minOf(f0 + 4, maxFret)).mapNotNull { f ->
                    val midi = tuning[s] + f
                    type.degreeOf(midi % 12, rootPc)?.let { FretNote(s, f, midi, it, 0) }
                }
            }.sortedWith(compareBy({ it.midi }, { it.string })).distinctBy { it.midi }
            val base = if (f0 == 0) 1 else f0
            val fingered = notes.map { it.copy(finger = if (it.fret == 0) 0 else (it.fret - base + 1).coerceIn(1, 4)) }
            if (fingered.count { it.degree?.semitones == 0 } >= 1 && fingered.size >= type.degrees.size + 1) {
                Position(i + 1, fingered)
            } else {
                null
            }
        }
    }

    /**
     * Suggested fingering.
     * 3 notes per string: first = 1, last = 4, middle = 2 after a half step, 3 before one, else 2
     * (W-W → 1-2-4, W-H → 1-3-4, H-W → 1-2-4).
     * Otherwise one finger per fret from the lowest fretted note of the shape.
     * Open strings get 0.
     */
    internal fun assignFingers(notes: List<FretNote>, perString: Int): List<FretNote> {
        val base = notes.filter { it.fret > 0 }.minOfOrNull { it.fret } ?: 1
        if (perString != 3) {
            return notes.map { it.copy(finger = if (it.fret == 0) 0 else (it.fret - base + 1).coerceIn(1, 4)) }
        }
        val byString = notes.groupBy { it.string }
        return notes.map { note ->
            val group = byString.getValue(note.string)
            val finger = when {
                note.fret == 0 -> 0
                group.first().fret == 0 -> note.fret.coerceIn(1, 4) // open position: finger = fret
                note === group.first() -> 1
                note === group.last() -> 4
                note.fret - group.first().fret == 1 -> 2
                group.last().fret - note.fret == 1 -> 3
                else -> 2
            }
            note.copy(finger = finger)
        }
    }
}

/** Chromatic finger-independence drills ("spider" exercises). */
object FingerExercises {
    /** Finger orders, roughly from easiest to hardest (3–4 independence is the hard part). */
    val PERMUTATIONS: List<List<Int>> = listOf(
        listOf(1, 2, 3, 4), listOf(4, 3, 2, 1), listOf(1, 3, 2, 4), listOf(1, 2, 4, 3),
        listOf(2, 1, 4, 3), listOf(1, 4, 2, 3), listOf(1, 3, 4, 2), listOf(2, 4, 1, 3), listOf(3, 1, 4, 2),
    )

    /**
     * One finger per fret starting at [startFret]: up across all strings in [permutation] order,
     * then back down with the order reversed. Lower start frets mean wider stretches.
     */
    fun spider(tuning: List<Int>, permutation: List<Int>, startFret: Int): List<FretNote> {
        require(permutation.sorted() == listOf(1, 2, 3, 4)) { "permutation must use fingers 1–4 once each" }
        require(startFret >= 1) { "startFret must be >= 1" }
        fun note(s: Int, finger: Int) = FretNote(s, startFret + finger - 1, tuning[s] + startFret + finger - 1, null, finger)
        val up = tuning.indices.flatMap { s -> permutation.map { note(s, it) } }
        val down = tuning.indices.reversed().flatMap { s -> permutation.reversed().map { note(s, it) } }
        return up + down.drop(1)
    }
}
