package io.github.yellomush.pickle.theory

enum class ChordQuality(val symbol: String, val semitones: List<Int>) {
    Major("", listOf(0, 4, 7)),
    Minor("m", listOf(0, 3, 7)),
    Diminished("°", listOf(0, 3, 6)),
    Dominant7("7", listOf(0, 4, 7, 10)),
    Major7("maj7", listOf(0, 4, 7, 11)),
    Minor7("m7", listOf(0, 3, 7, 10)),
    HalfDiminished("m7♭5", listOf(0, 3, 6, 10)),
}

data class Chord(val root: NoteName, val quality: ChordQuality) {
    val name: String get() = "$root${quality.symbol}"
    val pitchClasses: Set<Int> get() = quality.semitones.map { Math.floorMod(root.pitchClass + it, 12) }.toSet()

    override fun toString() = name

    companion object {
        private val PATTERN = Regex("^([A-G])([#♯b♭]?)(maj7|m7b5|m7♭5|m7|m|7|°|dim)?$")

        /** Parses "C", "F#m", "Bbmaj7", "Bm7b5", "F#°". */
        fun parse(text: String): Chord {
            val match = PATTERN.matchEntire(text) ?: throw IllegalArgumentException("unknown chord $text")
            val (letter, accidental, suffix) = match.destructured
            val quality = when (suffix) {
                "" -> ChordQuality.Major
                "m" -> ChordQuality.Minor
                "7" -> ChordQuality.Dominant7
                "maj7" -> ChordQuality.Major7
                "m7" -> ChordQuality.Minor7
                "m7b5", "m7♭5" -> ChordQuality.HalfDiminished
                else -> ChordQuality.Diminished
            }
            return Chord(NoteName.parse(letter + accidental), quality)
        }
    }
}

/**
 * A chord fingering in standard tuning, strings low E → high E.
 * [frets]: null = muted, 0 = open. [fingers]: 0 = open/none, 1–4.
 */
data class ChordShape(val frets: List<Int?>, val fingers: List<Int>, val barreFret: Int? = null) {
    val isOpen: Boolean get() = barreFret == null && frets.filterNotNull().all { it <= 4 }

    /** MIDI notes that sound, low to high. */
    fun sounding(tuning: List<Int> = STANDARD_TUNING): List<Int> =
        frets.mapIndexedNotNull { s, f -> f?.let { tuning[s] + it } }

    companion object {
        val STANDARD_TUNING = listOf(40, 45, 50, 55, 59, 64)
    }
}

object ChordShapes {
    private fun shape(frets: String, fingers: String): ChordShape = ChordShape(
        frets = frets.map { if (it == 'x') null else it.digitToInt() },
        fingers = fingers.map { if (it == 'x') 0 else it.digitToInt() },
    )

    /** Common open-position voicings (standard tuning), keyed by chord name. */
    val OPEN: Map<String, ChordShape> = mapOf(
        "C" to shape("x32010", "x32010"),
        "A" to shape("x02220", "x01230"),
        "G" to shape("320003", "210003"),
        "E" to shape("022100", "023100"),
        "D" to shape("xx0232", "xx0132"),
        "Am" to shape("x02210", "x02310"),
        "Em" to shape("022000", "023000"),
        "Dm" to shape("xx0231", "xx0231"),
        "E7" to shape("020100", "020100"),
        "A7" to shape("x02020", "x02030"),
        "D7" to shape("xx0212", "xx0213"),
        "G7" to shape("320001", "320001"),
        "C7" to shape("x32310", "x32410"),
        "B7" to shape("x21202", "x21304"),
        "Am7" to shape("x02010", "x02010"),
        "Em7" to shape("022030", "012030"),
        "Dm7" to shape("xx0211", "xx0211"),
        "Cmaj7" to shape("x32000", "x32000"),
        "Fmaj7" to shape("xx3210", "xx3210"),
        "Gmaj7" to shape("320002", "320001"),
        "Amaj7" to shape("x02120", "x02130"),
        "Dmaj7" to shape("xx0222", "xx0111"),
    )

    /** Movable barre shapes as offsets from the barre fret r; null = muted. */
    private data class Movable(val rootString: Int, val offsets: List<Int?>, val fingers: List<Int>)

    private val E_SHAPE = mapOf(
        ChordQuality.Major to Movable(0, listOf(0, 2, 2, 1, 0, 0), listOf(1, 3, 4, 2, 1, 1)),
        ChordQuality.Minor to Movable(0, listOf(0, 2, 2, 0, 0, 0), listOf(1, 3, 4, 1, 1, 1)),
        ChordQuality.Dominant7 to Movable(0, listOf(0, 2, 0, 1, 0, 0), listOf(1, 3, 1, 2, 1, 1)),
        ChordQuality.Minor7 to Movable(0, listOf(0, 2, 0, 0, 0, 0), listOf(1, 3, 1, 1, 1, 1)),
        ChordQuality.Major7 to Movable(0, listOf(0, null, 1, 1, 0, null), listOf(1, 0, 3, 4, 2, 0)),
    )
    private val A_SHAPE = mapOf(
        ChordQuality.Major to Movable(1, listOf(null, 0, 2, 2, 2, 0), listOf(0, 1, 3, 3, 3, 1)),
        ChordQuality.Minor to Movable(1, listOf(null, 0, 2, 2, 1, 0), listOf(0, 1, 3, 4, 2, 1)),
        ChordQuality.Dominant7 to Movable(1, listOf(null, 0, 2, 0, 2, 0), listOf(0, 1, 3, 1, 4, 1)),
        ChordQuality.Minor7 to Movable(1, listOf(null, 0, 2, 0, 1, 0), listOf(0, 1, 3, 1, 2, 1)),
        ChordQuality.Major7 to Movable(1, listOf(null, 0, 2, 1, 2, 0), listOf(0, 1, 3, 2, 4, 1)),
        ChordQuality.Diminished to Movable(1, listOf(null, 0, 1, 2, 1, null), listOf(0, 1, 2, 4, 3, 0)),
        ChordQuality.HalfDiminished to Movable(1, listOf(null, 0, 1, 0, 1, null), listOf(0, 1, 3, 2, 4, 0)),
    )

    /** Open voicing if one exists, otherwise the lowest-fret movable barre shape. */
    fun forChord(chord: Chord): ChordShape {
        OPEN[canonicalName(chord)]?.let { return it }
        val candidates = listOfNotNull(E_SHAPE[chord.quality], A_SHAPE[chord.quality]).map { movable ->
            val open = ChordShape.STANDARD_TUNING[movable.rootString]
            val r = Math.floorMod(chord.root.pitchClass - open, 12).let { if (it == 0) 12 else it }
            ChordShape(
                frets = movable.offsets.map { it?.plus(r) },
                fingers = movable.fingers,
                barreFret = r,
            )
        }
        return candidates.minBy { it.barreFret ?: 0 }
    }

    fun isOpenChord(chord: Chord): Boolean = OPEN.containsKey(canonicalName(chord))

    /** Map enharmonic roots to the spelling used in [OPEN] (only naturals have open shapes). */
    private fun canonicalName(chord: Chord): String =
        if (chord.root.accidental == 0) chord.name else NoteName.simplest(chord.root.pitchClass).toString() + chord.quality.symbol
}

/** Roman-numeral harmony: "I", "vi", "V7", "ii7", "Imaj7", "♭VII", "vii°", "iiø". */
object Harmony {
    private val NUMERAL = Regex("^([♭b♯#]?)(VII|VI|IV|V|III|II|I|vii|vi|iv|v|iii|ii|i)(°|ø)?(maj7|7)?$")
    private val ROMANS = listOf("i", "ii", "iii", "iv", "v", "vi", "vii")

    fun chordFor(numeral: String, key: NoteName): Chord {
        val match = NUMERAL.matchEntire(numeral) ?: throw IllegalArgumentException("bad numeral $numeral")
        val (acc, roman, dim, seventh) = match.destructured
        val degree = ROMANS.indexOf(roman.lowercase()) + 1
        val alteration = when (acc) { "♭", "b" -> -1; "♯", "#" -> 1; else -> 0 }
        val upper = roman[0].isUpperCase()
        val root = NoteName.spell(
            key.letter.shift(degree - 1),
            key.pitchClass + Degree.MAJOR_SEMITONES[degree - 1] + alteration,
        )
        val quality = when {
            dim == "ø" -> ChordQuality.HalfDiminished
            dim == "°" -> ChordQuality.Diminished
            seventh == "maj7" -> ChordQuality.Major7
            seventh == "7" && upper -> ChordQuality.Dominant7
            seventh == "7" -> ChordQuality.Minor7
            upper -> ChordQuality.Major
            else -> ChordQuality.Minor
        }
        return Chord(root, quality)
    }
}

data class ProgressionTemplate(
    val id: String,
    val name: String,
    val numerals: List<String>,
    val description: String,
    val beatsPerChord: Int = 4,
) {
    fun realize(key: NoteName): List<Chord> = numerals.map { Harmony.chordFor(it, key) }
}

object Progressions {
    val ONE_FOUR_FIVE = ProgressionTemplate("I-IV-V-I", "I – IV – V – I", listOf("I", "IV", "V", "I"),
        "The foundation of rock, folk and country.")
    val POP = ProgressionTemplate("I-V-vi-IV", "I – V – vi – IV", listOf("I", "V", "vi", "IV"),
        "The most-used pop progression of the last 40 years.")
    val SAD_POP = ProgressionTemplate("vi-IV-I-V", "vi – IV – I – V", listOf("vi", "IV", "I", "V"),
        "The same four chords starting on the minor vi: more wistful.")
    val FIFTIES = ProgressionTemplate("I-vi-IV-V", "I – vi – IV – V", listOf("I", "vi", "IV", "V"),
        "The 1950s doo-wop progression.")
    val TWO_FIVE_ONE = ProgressionTemplate("ii7-V7-Imaj7", "ii7 – V7 – Imaj7", listOf("ii7", "V7", "Imaj7", "Imaj7"),
        "The core cadence of jazz.")
    val TWELVE_BAR = ProgressionTemplate(
        "12-bar-blues", "12-bar blues",
        listOf("I7", "I7", "I7", "I7", "IV7", "IV7", "I7", "I7", "V7", "IV7", "I7", "V7"),
        "Twelve bars, three dominant chords: the blues form behind countless songs.",
    )
    val MINOR_ROCK = ProgressionTemplate("i-bVII-bVI-bVII", "i – ♭VII – ♭VI – ♭VII", listOf("i", "♭VII", "♭VI", "♭VII"),
        "The 'Aeolian' minor rock progression.")
    val MINOR_ONE_FOUR_FIVE = ProgressionTemplate("i-iv-v-i", "i – iv – v – i", listOf("i", "iv", "v", "i"),
        "The minor-key version of I–IV–V.")

    val ALL: List<ProgressionTemplate> =
        listOf(ONE_FOUR_FIVE, POP, SAD_POP, FIFTIES, TWO_FIVE_ONE, TWELVE_BAR, MINOR_ROCK, MINOR_ONE_FOUR_FIVE)

    fun byId(id: String): ProgressionTemplate = ALL.first { it.id == id }
}
