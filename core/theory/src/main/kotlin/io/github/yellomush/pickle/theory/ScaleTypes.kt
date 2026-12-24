package io.github.yellomush.pickle.theory

enum class PatternFamily { Scale, Arpeggio }

/** A scale or arpeggio formula, e.g. minor pentatonic = 1 ♭3 4 5 ♭7. */
data class ScaleType(
    val id: String,
    val name: String,
    val family: PatternFamily,
    val degrees: List<Degree>,
    /** One or two sentences: sound, character, typical use. */
    val summary: String,
) {
    val semitones: List<Int> get() = degrees.map { it.semitones }

    val formula: String get() = degrees.joinToString(" ") { it.label }

    /** Correctly spelled notes: each degree gets the letter (degree − 1) steps above the root's letter. */
    fun spell(root: NoteName): List<NoteName> = degrees.map { degree ->
        NoteName.spell(root.letter.shift(degree.number - 1), root.pitchClass + degree.semitones)
    }

    /** Degree of a pitch class relative to [rootPc], or null if it is not in this pattern. */
    fun degreeOf(pitchClass: Int, rootPc: Int): Degree? {
        val interval = Math.floorMod(pitchClass - rootPc, 12)
        return degrees.firstOrNull { it.semitones == interval }
    }
}

object ScaleTypes {
    private fun scale(id: String, name: String, formula: String, summary: String) =
        ScaleType(id, name, PatternFamily.Scale, formula.split(" ").map(Degree::parse), summary)

    private fun arpeggio(id: String, name: String, formula: String, summary: String) =
        ScaleType(id, name, PatternFamily.Arpeggio, formula.split(" ").map(Degree::parse), summary)

    val MINOR_PENTATONIC = scale(
        "minor_pentatonic", "Minor pentatonic", "1 b3 4 5 b7",
        "The backbone of rock and blues soloing. No half steps, so every note sounds safe over a minor or blues backing.",
    )
    val MAJOR_PENTATONIC = scale(
        "major_pentatonic", "Major pentatonic", "1 2 3 5 6",
        "Bright and open: country, folk and pop melodies. Same shapes as the minor pentatonic, three frets lower.",
    )
    val BLUES = scale(
        "blues", "Blues scale", "1 b3 4 b5 5 b7",
        "Minor pentatonic plus the ♭5 'blue note'. Use the ♭5 as a passing tone, not a note to rest on.",
    )
    val MAJOR = scale(
        "major", "Major (Ionian)", "1 2 3 4 5 6 7",
        "The reference scale every other one is measured against. Happy, resolved, the sound of do-re-mi.",
    )
    val NATURAL_MINOR = scale(
        "natural_minor", "Natural minor (Aeolian)", "1 2 b3 4 5 b6 b7",
        "Sad and serious. The 6th mode of the major scale: A minor uses the same notes as C major.",
    )
    val DORIAN = scale(
        "dorian", "Dorian", "1 2 b3 4 5 6 b7",
        "Minor with a raised 6th: jazzy, funky, hopeful minor. Think Santana and many funk grooves.",
    )
    val PHRYGIAN = scale(
        "phrygian", "Phrygian", "1 b2 b3 4 5 b6 b7",
        "Minor with a ♭2: dark, Spanish/flamenco and metal flavour. The ♭2 → 1 half step is its signature.",
    )
    val LYDIAN = scale(
        "lydian", "Lydian", "1 2 3 #4 5 6 7",
        "Major with a ♯4: dreamy and floating. Common in film music.",
    )
    val MIXOLYDIAN = scale(
        "mixolydian", "Mixolydian", "1 2 3 4 5 6 b7",
        "Major with a ♭7: the sound of dominant chords, classic rock and blues-rock riffs.",
    )
    val LOCRIAN = scale(
        "locrian", "Locrian", "1 b2 b3 4 b5 b6 b7",
        "The unstable mode with a ♭5. Rarely a home key; useful over m7♭5 chords.",
    )

    val MAJOR_TRIAD = arpeggio("arp_major", "Major triad", "1 3 5", "The three notes of a major chord, played one at a time.")
    val MINOR_TRIAD = arpeggio("arp_minor", "Minor triad", "1 b3 5", "Minor chord tones. The ♭3 is what makes it sound minor.")
    val DIMINISHED_TRIAD = arpeggio("arp_dim", "Diminished triad", "1 b3 b5", "Tense, stacked minor thirds. Wants to resolve up a half step.")
    val MAJOR7 = arpeggio("arp_maj7", "Major 7th", "1 3 5 7", "Lush and jazzy: a major triad plus the major 7th.")
    val DOMINANT7 = arpeggio("arp_dom7", "Dominant 7th", "1 3 5 b7", "The V7 sound: bluesy, wants to resolve to the I chord.")
    val MINOR7 = arpeggio("arp_min7", "Minor 7th", "1 b3 5 b7", "Smooth minor colour: the ii chord in jazz, the i chord in funk.")
    val HALF_DIMINISHED = arpeggio("arp_m7b5", "Minor 7♭5", "1 b3 b5 b7", "Half-diminished: the ii chord of a minor ii–V–i.")

    val SCALES: List<ScaleType> = listOf(
        MINOR_PENTATONIC, MAJOR_PENTATONIC, BLUES, MAJOR, NATURAL_MINOR, DORIAN, PHRYGIAN, LYDIAN, MIXOLYDIAN, LOCRIAN,
    )
    val ARPEGGIOS: List<ScaleType> = listOf(
        MAJOR_TRIAD, MINOR_TRIAD, DIMINISHED_TRIAD, MAJOR7, DOMINANT7, MINOR7, HALF_DIMINISHED,
    )
    val ALL: List<ScaleType> = SCALES + ARPEGGIOS

    fun byId(id: String): ScaleType = ALL.firstOrNull { it.id == id } ?: throw IllegalArgumentException("unknown scale $id")
}
