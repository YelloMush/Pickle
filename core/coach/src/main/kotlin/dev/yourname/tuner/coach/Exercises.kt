package dev.yourname.tuner.coach

import dev.yourname.tuner.theory.Chord
import dev.yourname.tuner.theory.ChordShapes
import dev.yourname.tuner.theory.Degree
import dev.yourname.tuner.theory.FingerExercises
import dev.yourname.tuner.theory.FretNote
import dev.yourname.tuner.theory.Fretboard
import dev.yourname.tuner.theory.NoteName
import dev.yourname.tuner.theory.PatternFamily
import dev.yourname.tuner.theory.Progressions
import dev.yourname.tuner.theory.ScaleTypes

enum class SkillCategory(val title: String) {
    Technique("Technique"),
    Scales("Scales"),
    Arpeggios("Arpeggios"),
    Chords("Chords"),
}

sealed interface ExerciseSpec {
    /** Scale or arpeggio position, played up and down; checked by listening. */
    data class Pattern(val scaleTypeId: String, val position: Int, val defaultRoot: String) : ExerciseSpec

    /** Chromatic finger drill; checked by listening. */
    data class Spider(val permutation: List<Int>, val startFret: Int) : ExerciseSpec

    /** "One-minute changes": switch between two chords for 60 s, report how many clean changes. */
    data class ChordChanges(val chordA: String, val chordB: String, val targetPerMinute: Int) : ExerciseSpec

    /** Play a progression along with the beat, then rate yourself. */
    data class ProgressionPlay(val progressionId: String, val key: String) : ExerciseSpec

    /** Fret a chord and pluck it one string at a time, thickest to thinnest; checked by listening. */
    data class ChordCheck(val chord: String) : ExerciseSpec

    /**
     * Strum a rhythm along with the click, then rate yourself. [pattern]: 8 eighth-note slots per bar,
     * 'D' = down, 'U' = up, '-' = hand keeps moving but misses the strings. [chord] null = open strings.
     */
    data class Strum(val pattern: String, val chord: String?, val bars: Int = 8) : ExerciseSpec {
        init {
            require(pattern.length == 8 && pattern.all { it in "DU-" }) { "pattern must be 8 of D/U/-" }
        }
    }

    /** Loop a fixed list of chords along with the click, then rate yourself. */
    data class ChordLoop(val chords: List<String>, val beatsPerChord: Int = 4, val loops: Int = 2) : ExerciseSpec
}

data class Exercise(
    val id: String,
    val title: String,
    val category: SkillCategory,
    /** 1 (first week) … 10 (advanced). */
    val difficulty: Int,
    val spec: ExerciseSpec,
    val prerequisites: List<String> = emptyList(),
    val startTempo: Int = 60,
    val maxTempo: Int = 160,
    /** Notes per metronome beat: 2 = eighth notes. */
    val notesPerBeat: Int = 2,
    val tip: String = "",
) {
    val isListened: Boolean get() = spec is ExerciseSpec.Pattern || spec is ExerciseSpec.Spider || spec is ExerciseSpec.ChordCheck
}

/** Notes for a listened exercise in a given tuning and key. */
object ExerciseNotes {
    fun sequence(spec: ExerciseSpec, tuning: List<Int>, root: NoteName?): List<FretNote> = when (spec) {
        is ExerciseSpec.Pattern -> {
            val type = ScaleTypes.byId(spec.scaleTypeId)
            val key = root ?: NoteName.parse(spec.defaultRoot)
            val positions = Fretboard.positions(tuning, key.pitchClass, type)
            val position = positions.firstOrNull { it.number == spec.position } ?: positions.first()
            position.practiceSequence()
        }
        is ExerciseSpec.Spider -> FingerExercises.spider(tuning, spec.permutation, spec.startFret)
        is ExerciseSpec.ChordCheck -> chordNotes(Chord.parse(spec.chord), tuning)
        else -> emptyList()
    }

    /** The fretted chord, one note per sounding string, thickest string first. */
    fun chordNotes(chord: Chord, tuning: List<Int>): List<FretNote> {
        val shape = ChordShapes.forChord(chord)
        return shape.frets.mapIndexedNotNull { s, fret ->
            if (fret == null || s >= tuning.size) return@mapIndexedNotNull null
            val midi = tuning[s] + fret
            val semis = Math.floorMod(midi - chord.root.pitchClass, 12)
            FretNote(s, fret, midi, CHORD_DEGREES[semis], finger = shape.fingers[s])
        }
    }

    private val CHORD_DEGREES: Map<Int, Degree> = mapOf(
        0 to Degree(1, 0), 3 to Degree(3, 3), 4 to Degree(3, 4), 6 to Degree(5, 6), 7 to Degree(5, 7),
        10 to Degree(7, 10), 11 to Degree(7, 11),
    )
}

/**
 * The exercise graph. Prerequisites form a DAG: an exercise unlocks when all its prerequisites
 * reach [Coach.UNLOCK_MASTERY]. Difficulty drives which new material the coach offers next.
 */
object ExerciseCatalog {
    private fun spider(id: String, perm: List<Int>, fret: Int, diff: Int, pre: List<String>, tip: String) = Exercise(
        id = id,
        title = "Finger exercise ${perm.joinToString("-")} · fret $fret",
        category = SkillCategory.Technique,
        difficulty = diff,
        spec = ExerciseSpec.Spider(perm, fret),
        prerequisites = pre,
        startTempo = 60,
        maxTempo = 140,
        tip = tip,
    )

    private fun pattern(
        id: String, typeId: String, pos: Int, root: String, cat: SkillCategory, diff: Int, pre: List<String>,
        tempo: Int = 60, tip: String = "",
    ): Exercise {
        val type = ScaleTypes.byId(typeId)
        return Exercise(
            id = id,
            title = when (type.family) {
                PatternFamily.Arpeggio -> "${type.name} arpeggio · shape $pos"
                PatternFamily.Scale -> (if (type.name.endsWith("scale")) type.name else "${type.name} scale") + " · shape $pos"
            },
            category = cat,
            difficulty = diff,
            spec = ExerciseSpec.Pattern(typeId, pos, root),
            prerequisites = pre,
            startTempo = tempo,
            maxTempo = 180,
            tip = tip.ifEmpty { type.summary },
        )
    }

    private fun changes(a: String, b: String, target: Int, diff: Int, pre: List<String> = emptyList()) = Exercise(
        id = "changes_${a}_$b",
        title = "Chord switch: $a ↔ $b",
        category = SkillCategory.Chords,
        difficulty = diff,
        spec = ExerciseSpec.ChordChanges(a, b, target),
        prerequisites = pre,
        tip = "Lift all fingers together and land them as one shape. Count only clean changes.",
    )

    private fun progression(id: String, key: String, diff: Int, pre: List<String>, tempo: Int) = Exercise(
        id = "prog_${id}_$key",
        title = "Strum along: " + Progressions.byId(id).realize(NoteName.parse(key)).joinToString(" – ") { it.name },
        category = SkillCategory.Chords,
        difficulty = diff,
        spec = ExerciseSpec.ProgressionPlay(id, key),
        prerequisites = pre,
        startTempo = tempo,
        maxTempo = 140,
        tip = Progressions.byId(id).description,
    )

    val ALL: List<Exercise> = listOf(
        // Technique: start mid-neck (narrower frets), move toward fret 1 (widest stretch).
        spider("spider_1234_f5", listOf(1, 2, 3, 4), 5, 1, emptyList(), "One finger per fret. Keep fingers close to the strings."),
        spider("spider_4321_f5", listOf(4, 3, 2, 1), 5, 2, listOf("spider_1234_f5"), "Leave the lower fingers down as you go backwards."),
        spider("spider_1324_f5", listOf(1, 3, 2, 4), 5, 3, listOf("spider_4321_f5"), "Crossing fingers: go slow, aim for even volume."),
        spider("spider_1234_f1", listOf(1, 2, 3, 4), 1, 4, listOf("spider_1234_f5"), "Widest stretch on the neck: relax the thumb behind the neck."),
        spider("spider_1243_f5", listOf(1, 2, 4, 3), 5, 4, listOf("spider_1324_f5"), "Trains the weak 3–4 finger pair."),
        spider("spider_2143_f5", listOf(2, 1, 4, 3), 5, 5, listOf("spider_1243_f5"), "Pairs of fingers in reverse: a real independence workout."),
        spider("spider_1423_f3", listOf(1, 4, 2, 3), 3, 6, listOf("spider_2143_f5", "spider_1234_f1"), "Big jumps between fingers at a wider stretch."),
        spider("spider_2413_f3", listOf(2, 4, 1, 3), 3, 7, listOf("spider_1423_f3"), "The hardest order: every finger move is a skip."),

        // Pentatonic & blues (A minor / C major: shapes everyone uses for rock and blues).
        pattern("minpent_1", "minor_pentatonic", 1, "A", SkillCategory.Scales, 1, emptyList(), tempo = 60),
        pattern("blues_1", "blues", 1, "A", SkillCategory.Scales, 2, listOf("minpent_1")),
        pattern("majpent_1", "major_pentatonic", 1, "C", SkillCategory.Scales, 2, listOf("minpent_1")),
        pattern("minpent_2", "minor_pentatonic", 2, "A", SkillCategory.Scales, 3, listOf("minpent_1")),
        pattern("minpent_3", "minor_pentatonic", 3, "A", SkillCategory.Scales, 3, listOf("minpent_2")),
        pattern("minpent_4", "minor_pentatonic", 4, "A", SkillCategory.Scales, 4, listOf("minpent_3")),
        pattern("minpent_5", "minor_pentatonic", 5, "A", SkillCategory.Scales, 4, listOf("minpent_4")),

        // Major scale, 3 notes per string (G major), then modes.
        pattern("major_1", "major", 1, "G", SkillCategory.Scales, 4, listOf("minpent_2", "spider_4321_f5")),
        pattern("major_2", "major", 2, "G", SkillCategory.Scales, 5, listOf("major_1")),
        pattern("major_3", "major", 3, "G", SkillCategory.Scales, 5, listOf("major_2")),
        pattern("major_5", "major", 5, "G", SkillCategory.Scales, 6, listOf("major_3")),
        pattern("minor_1", "natural_minor", 1, "A", SkillCategory.Scales, 5, listOf("major_1")),
        pattern("dorian_1", "dorian", 1, "D", SkillCategory.Scales, 6, listOf("minor_1")),
        pattern("mixolydian_1", "mixolydian", 1, "G", SkillCategory.Scales, 6, listOf("major_2")),
        pattern("lydian_1", "lydian", 1, "F", SkillCategory.Scales, 7, listOf("major_3")),
        pattern("phrygian_1", "phrygian", 1, "E", SkillCategory.Scales, 7, listOf("minor_1")),
        pattern("locrian_1", "locrian", 1, "B", SkillCategory.Scales, 8, listOf("phrygian_1")),

        // Arpeggios.
        pattern("arp_major_1", "arp_major", 1, "C", SkillCategory.Arpeggios, 3, listOf("minpent_1")),
        pattern("arp_minor_1", "arp_minor", 1, "A", SkillCategory.Arpeggios, 3, listOf("arp_major_1")),
        pattern("arp_major_2", "arp_major", 2, "C", SkillCategory.Arpeggios, 4, listOf("arp_major_1")),
        pattern("arp_dim_1", "arp_dim", 1, "B", SkillCategory.Arpeggios, 5, listOf("arp_minor_1")),
        pattern("arp_dom7_1", "arp_dom7", 1, "G", SkillCategory.Arpeggios, 6, listOf("arp_major_2")),
        pattern("arp_min7_1", "arp_min7", 1, "A", SkillCategory.Arpeggios, 6, listOf("arp_minor_1")),
        pattern("arp_maj7_1", "arp_maj7", 1, "C", SkillCategory.Arpeggios, 6, listOf("arp_dom7_1")),
        pattern("arp_m7b5_1", "arp_m7b5", 1, "B", SkillCategory.Arpeggios, 7, listOf("arp_min7_1")),

        // Chords: changes first, then progressions that use them.
        changes("Em", "Am", 30, 1),
        changes("C", "G", 30, 2, listOf("changes_Em_Am")),
        changes("G", "D", 30, 2, listOf("changes_Em_Am")),
        changes("D", "A", 30, 2, listOf("changes_G_D")),
        changes("C", "Am", 40, 2, listOf("changes_C_G")),
        changes("E", "A", 40, 3, listOf("changes_D_A")),
        progression("I-IV-V-I", "G", 2, listOf("changes_C_G", "changes_G_D"), 70),
        progression("I-V-vi-IV", "C", 3, listOf("changes_C_Am"), 70),
        progression("vi-IV-I-V", "G", 3, listOf("prog_I-IV-V-I_G"), 75),
        progression("i-bVII-bVI-bVII", "A", 4, listOf("prog_I-V-vi-IV_C"), 80),
        progression("12-bar-blues", "A", 4, listOf("changes_E_A"), 80),
        changes("C", "F", 40, 5, listOf("prog_I-V-vi-IV_C")),
        progression("ii7-V7-Imaj7", "C", 6, listOf("changes_C_F", "prog_12-bar-blues_A"), 70),
        progression("I-V-vi-IV", "Bb", 7, listOf("changes_C_F"), 70),
    )

    /**
     * Exercises used only by the beginner path ([LearningPath]). Kept out of [ALL] so they never
     * show up in the open-ended plan or count toward the level, which is about the wider catalogue.
     */
    val PATH: List<Exercise> = buildList {
        listOf("Em", "Am", "D", "A", "E", "G", "C", "Dm", "E7", "A7", "D7").forEach { add(chordCheck(it)) }
        add(strum("strum_downs", "Steady down strums", "D-D-D-D-", chord = null, tempo = 60,
            tip = "Move from the elbow, not the wrist. Brush all six strings with the pick, in time with the click."))
        add(strum("strum_downs_em", "Down strums on Em", "D-D-D-D-", chord = "Em", tempo = 60,
            tip = "Keep the Em shape pressed the whole time. Listen: does every string still ring?"))
        add(strum("strum_du", "Down-up strumming", "DUDUDUDU", chord = "A", tempo = 60,
            tip = "Down on the click, up between clicks. The up strum is lighter and only needs the thinner strings."))
        add(strum("strum_campfire", "The campfire rhythm", "D-DU-UDU", chord = "G", tempo = 60,
            tip = "Your hand never stops moving down-up. On the gaps it simply misses the strings."))
        add(changes("A", "D", 30, 1))
        add(changes("Am", "Dm", 30, 2))
        add(loop("loop_em_am", listOf("Em", "Am"), tempo = 60))
        add(loop("loop_a_d_e", listOf("A", "D", "E", "A"), tempo = 60))
        add(loop("loop_g_c_d", listOf("G", "C", "D", "G"), tempo = 65))
        add(loop("loop_g_d_em_c", listOf("G", "D", "Em", "C"), tempo = 70))
        add(loop("loop_am_dm_e", listOf("Am", "Dm", "E", "Am"), tempo = 70))
    }

    private fun chordCheck(chord: String) = Exercise(
        id = "check_$chord",
        title = "Check your $chord chord",
        category = SkillCategory.Chords,
        difficulty = 1,
        spec = ExerciseSpec.ChordCheck(chord),
        startTempo = 50,
        maxTempo = 50,
        notesPerBeat = 1,
        tip = "Press with your fingertips, just behind the metal fret. If a string sounds dull, that finger is touching it.",
    )

    private fun strum(id: String, title: String, pattern: String, chord: String?, tempo: Int, tip: String) = Exercise(
        id = id,
        title = title,
        category = SkillCategory.Chords,
        difficulty = 1,
        spec = ExerciseSpec.Strum(pattern, chord),
        startTempo = tempo,
        maxTempo = 120,
        tip = tip,
    )

    private fun loop(id: String, chords: List<String>, tempo: Int) = Exercise(
        id = id,
        title = "Play along: " + chords.joinToString(" – "),
        category = SkillCategory.Chords,
        difficulty = 1,
        spec = ExerciseSpec.ChordLoop(chords),
        startTempo = tempo,
        maxTempo = 120,
        tip = "Strum down once per click. Start moving to the next chord a moment early.",
    )

    private val byId = (ALL + PATH).associateBy { it.id }

    fun byId(id: String): Exercise? = byId[id]

    /** Chords used by a chord exercise, for song matching. */
    fun chordsOf(exercise: Exercise): List<Chord> = when (val spec = exercise.spec) {
        is ExerciseSpec.ChordChanges -> listOf(Chord.parse(spec.chordA), Chord.parse(spec.chordB))
        is ExerciseSpec.ProgressionPlay -> Progressions.byId(spec.progressionId).realize(NoteName.parse(spec.key))
        is ExerciseSpec.ChordCheck -> listOf(Chord.parse(spec.chord))
        is ExerciseSpec.ChordLoop -> spec.chords.map(Chord::parse)
        is ExerciseSpec.Strum -> listOfNotNull(spec.chord?.let(Chord::parse))
        else -> emptyList()
    }
}
