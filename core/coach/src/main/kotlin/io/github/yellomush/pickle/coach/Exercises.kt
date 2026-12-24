package io.github.yellomush.pickle.coach

import io.github.yellomush.pickle.theory.Chord
import io.github.yellomush.pickle.theory.ChordShapes
import io.github.yellomush.pickle.theory.Degree
import io.github.yellomush.pickle.theory.FingerExercises
import io.github.yellomush.pickle.theory.FretNote
import io.github.yellomush.pickle.theory.Fretboard
import io.github.yellomush.pickle.theory.NoteName
import io.github.yellomush.pickle.theory.Progressions
import io.github.yellomush.pickle.theory.ScaleTypes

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
 * The exercise graph, read from content/exercises.json. Prerequisites ("after") form a DAG: an exercise unlocks when all its prerequisites
 * reach [Coach.UNLOCK_MASTERY]. Difficulty drives which new material the coach offers next.
 */
object ExerciseCatalog {
    private val file = ContentFiles.read<ExercisesFile>("exercises.json")

    /** The open-ended catalogue, from the "catalog" list in content/exercises.json. */
    val ALL: List<Exercise> = file.catalog.mapIndexed { i, d ->
        ContentFiles.at("content/exercises.json, catalog #${i + 1}") { d.toExercise() }
    }

    /**
     * Exercises used only by the beginner path ([LearningPath]), from the "path" list. Kept out of
     * [ALL] so they never show up in the open-ended plan or count toward the level.
     */
    val PATH: List<Exercise> = file.path.mapIndexed { i, d ->
        ContentFiles.at("content/exercises.json, path #${i + 1}") { d.toExercise() }
    }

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
