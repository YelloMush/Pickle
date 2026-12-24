package io.github.yellomush.pickle.coach

import io.github.yellomush.pickle.dsp.Tunings
import io.github.yellomush.pickle.theory.Chord
import io.github.yellomush.pickle.theory.ChordShapes
import io.github.yellomush.pickle.theory.NoteName
import io.github.yellomush.pickle.theory.PatternFamily
import io.github.yellomush.pickle.theory.Progressions
import io.github.yellomush.pickle.theory.ScaleTypes
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * The authoring format of the files in content/ (see content/README.md).
 *
 * Each *Def is what a contributor writes; toX() turns it into the app's model, filling in
 * everything that follows a pattern (ids like "changes_Em_Am", titles like "Chord switch: Em ↔ Am").
 * Parsing is strict: an unknown or misspelled field is an error, not silently ignored.
 */

internal object ContentFiles {
    val json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = false
    }

    inline fun <reified T> read(name: String): T {
        val path = "/content/$name"
        val text = ContentFiles::class.java.getResourceAsStream(path)?.bufferedReader()?.use { it.readText() }
            ?: error("$path is missing from the build")
        return try {
            json.decodeFromString<T>(text)
        } catch (e: Exception) {
            throw IllegalStateException("content/$name: ${e.message}", e)
        }
    }

    /** Wraps a conversion error with where it happened, so a typo points at its line of content. */
    inline fun <T> at(where: String, block: () -> T): T = try {
        block()
    } catch (e: Exception) {
        throw IllegalStateException("$where: ${e.message}", e)
    }
}

// ---- songs.json ----

@Serializable
internal class SongsFile(val songs: List<SongDef>)

@Serializable
internal data class SongDef(
    val title: String,
    val artist: String,
    val tuning: String,
    val difficulty: Int,
    val chords: String,
    val coreChords: List<String> = emptyList(),
    val techniques: String,
    val capo: Int = 0,
) {
    fun toSong() = Song(title, artist, tuning, difficulty, chords, coreChords, techniques, capo)
}

// ---- exercises.json ----

@Serializable
internal class ExercisesFile(val catalog: List<ExerciseDef>, val path: List<ExerciseDef>)

@Serializable
internal sealed class ExerciseDef {
    abstract fun toExercise(): Exercise

    /** Chromatic finger drill: [fingers] in order, starting at [fret]. */
    @Serializable
    @SerialName("spider")
    data class Spider(
        val id: String,
        val fingers: List<Int>,
        val fret: Int,
        val difficulty: Int,
        val after: List<String> = emptyList(),
        val tip: String = "",
    ) : ExerciseDef() {
        override fun toExercise() = Exercise(
            id = id,
            title = "Finger exercise ${fingers.joinToString("-")} · fret $fret",
            category = SkillCategory.Technique,
            difficulty = difficulty,
            spec = ExerciseSpec.Spider(fingers, fret),
            prerequisites = after,
            startTempo = 60,
            maxTempo = 140,
            tip = tip,
        )
    }

    /** A scale or arpeggio shape ([scale] is an id from ScaleTypes), played up and down. */
    @Serializable
    @SerialName("scale")
    data class Scale(
        val id: String,
        val scale: String,
        val shape: Int,
        val key: String,
        val difficulty: Int,
        val after: List<String> = emptyList(),
        val tempo: Int = 60,
        val tip: String = "",
    ) : ExerciseDef() {
        override fun toExercise(): Exercise {
            val type = ScaleTypes.byId(scale)
            return Exercise(
                id = id,
                title = when (type.family) {
                    PatternFamily.Arpeggio -> "${type.name} arpeggio · shape $shape"
                    PatternFamily.Scale -> (if (type.name.endsWith("scale")) type.name else "${type.name} scale") + " · shape $shape"
                },
                category = if (type.family == PatternFamily.Arpeggio) SkillCategory.Arpeggios else SkillCategory.Scales,
                difficulty = difficulty,
                spec = ExerciseSpec.Pattern(scale, shape, key),
                prerequisites = after,
                startTempo = tempo,
                maxTempo = 180,
                tip = tip.ifEmpty { type.summary },
            )
        }
    }

    /** One-minute chord changes between [a] and [b]; [target] = clean changes per minute. */
    @Serializable
    @SerialName("changes")
    data class Changes(
        val a: String,
        val b: String,
        val target: Int,
        val difficulty: Int,
        val after: List<String> = emptyList(),
    ) : ExerciseDef() {
        override fun toExercise() = Exercise(
            id = "changes_${a}_$b",
            title = "Chord switch: $a ↔ $b",
            category = SkillCategory.Chords,
            difficulty = difficulty,
            spec = ExerciseSpec.ChordChanges(a, b, target),
            prerequisites = after,
            tip = "Lift all fingers together and land them as one shape. Count only clean changes.",
        )
    }

    /** Strum along to a progression (an id from Progressions) in [key]. */
    @Serializable
    @SerialName("progression")
    data class Progression(
        val progression: String,
        val key: String,
        val difficulty: Int,
        val after: List<String> = emptyList(),
        val tempo: Int,
    ) : ExerciseDef() {
        override fun toExercise(): Exercise {
            val template = Progressions.ALL.firstOrNull { it.id == progression }
                ?: throw IllegalArgumentException("unknown progression \"$progression\"")
            return Exercise(
                id = "prog_${progression}_$key",
                title = "Strum along: " + template.realize(NoteName.parse(key)).joinToString(" – ") { it.name },
                category = SkillCategory.Chords,
                difficulty = difficulty,
                spec = ExerciseSpec.ProgressionPlay(progression, key),
                prerequisites = after,
                startTempo = tempo,
                maxTempo = 140,
                tip = template.description,
            )
        }
    }

    /** Fret [chord] and pluck it string by string while the app listens. Id: check_<chord>. */
    @Serializable
    @SerialName("chordCheck")
    data class ChordCheck(val chord: String) : ExerciseDef() {
        override fun toExercise() = Exercise(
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
    }

    /** A strumming rhythm: 8 slots of D (down), U (up) or - (miss). [chord] null = open strings. */
    @Serializable
    @SerialName("strum")
    data class Strum(
        val id: String,
        val title: String,
        val pattern: String,
        val chord: String? = null,
        val tempo: Int,
        val tip: String,
    ) : ExerciseDef() {
        override fun toExercise() = Exercise(
            id = id,
            title = title,
            category = SkillCategory.Chords,
            difficulty = 1,
            spec = ExerciseSpec.Strum(pattern, chord),
            startTempo = tempo,
            maxTempo = 120,
            tip = tip,
        )
    }

    /** Loop [chords] in time with the click. */
    @Serializable
    @SerialName("loop")
    data class Loop(val id: String, val chords: List<String>, val tempo: Int) : ExerciseDef() {
        override fun toExercise() = Exercise(
            id = id,
            title = "Play along: " + chords.joinToString(" – "),
            category = SkillCategory.Chords,
            difficulty = 1,
            spec = ExerciseSpec.ChordLoop(chords),
            startTempo = tempo,
            maxTempo = 120,
            tip = "Strum down once per click. Start moving to the next chord a moment early.",
        )
    }
}

// ---- path.json ----

@Serializable
internal class PathFile(val stages: List<StageDef>)

@Serializable
internal class StageDef(val title: String, val goal: String, val lessons: List<LessonDef>)

@Serializable
internal sealed class LessonDef {
    abstract fun toLesson(): Lesson

    /** Cards to read, one [steps] entry per card; [chord] shows an example chart. */
    @Serializable
    @SerialName("read")
    data class Read(
        val id: String,
        val title: String,
        val summary: String,
        val minutes: Int,
        val steps: List<String>,
        val chord: String? = null,
    ) : LessonDef() {
        override fun toLesson() = Lesson(id, title, summary, LessonKind.Read, minutes, steps, chord = chord)
    }

    /** Points the learner to the tuner, with [steps] as instructions. */
    @Serializable
    @SerialName("tune")
    data class Tune(val id: String, val title: String, val summary: String, val minutes: Int, val steps: List<String>) : LessonDef() {
        override fun toLesson() = Lesson(id, title, summary, LessonKind.Tune, minutes, steps)
    }

    /** Learn [chord] (chart + [tips]), checked by the chordCheck exercise for it. Id: learn_<chord>. */
    @Serializable
    @SerialName("chord")
    data class ChordLesson(val chord: String, val summary: String, val tips: List<String> = emptyList()) : LessonDef() {
        override fun toLesson() = Lesson(
            id = "learn_$chord",
            title = "Learn the $chord chord",
            summary = summary,
            kind = LessonKind.ChordLearn,
            minutes = 5,
            steps = tips,
            chord = chord,
            exerciseId = "check_$chord",
        )
    }

    /** Do an [exercise] (an id from exercises.json) until its score reaches [pass]. Id: do_<exercise>. */
    @Serializable
    @SerialName("practice")
    data class Practice(
        val exercise: String,
        val summary: String,
        val minutes: Int,
        val pass: Double = 0.7,
        val title: String? = null,
    ) : LessonDef() {
        override fun toLesson(): Lesson {
            val ex = ExerciseCatalog.byId(exercise) ?: throw IllegalArgumentException("unknown exercise \"$exercise\"")
            return Lesson("do_$exercise", title ?: ex.title, summary, LessonKind.Practice, minutes, exerciseId = exercise, passScore = pass)
        }
    }
}

/**
 * Cross-checks across all content files. Every problem comes back as one readable line;
 * the content test fails with the full list, so a contributor sees everything to fix at once.
 */
object ContentCheck {
    fun problems(): List<String> = buildList {
        fun chord(where: String, name: String) {
            val parsed = runCatching { Chord.parse(name) }.getOrNull()
            if (parsed == null) add("$where: \"$name\" is not a chord the app knows (e.g. C, Am, E7, Fmaj7, Bm7b5)")
            else runCatching { ChordShapes.forChord(parsed) }.onFailure { add("$where: no chord shape for \"$name\"") }
        }

        // Exercises
        val all = ExerciseCatalog.ALL + ExerciseCatalog.PATH
        all.groupBy { it.id }.filterValues { it.size > 1 }.keys.forEach { add("exercises.json: id \"$it\" is used more than once") }
        val ids = all.map { it.id }.toSet()
        for (e in all) {
            val where = "exercises.json, \"${e.id}\""
            e.prerequisites.filter { it !in ids }.forEach { add("$where: \"after\" names unknown exercise \"$it\"") }
            if (e.difficulty !in 1..10) add("$where: difficulty must be 1 to 10, not ${e.difficulty}")
            if (e.startTempo !in 30..240) add("$where: tempo must be 30 to 240, not ${e.startTempo}")
            when (val spec = e.spec) {
                is ExerciseSpec.Spider -> {
                    if (spec.permutation.sorted() != listOf(1, 2, 3, 4)) add("$where: fingers must use 1, 2, 3 and 4 once each")
                    if (spec.startFret !in 1..12) add("$where: fret must be 1 to 12")
                }
                is ExerciseSpec.Pattern -> runCatching { NoteName.parse(spec.defaultRoot) }.onFailure { add("$where: key \"${spec.defaultRoot}\" is not a note") }
                is ExerciseSpec.ChordChanges -> { chord(where, spec.chordA); chord(where, spec.chordB) }
                is ExerciseSpec.ProgressionPlay -> runCatching { NoteName.parse(spec.key) }.onFailure { add("$where: key \"${spec.key}\" is not a note") }
                is ExerciseSpec.ChordCheck -> chord(where, spec.chord)
                is ExerciseSpec.Strum -> spec.chord?.let { chord(where, it) }
                is ExerciseSpec.ChordLoop -> spec.chords.forEach { chord(where, it) }
            }
        }
        // Prerequisites must not loop back on themselves, or the exercise could never unlock.
        val byId = all.associateBy { it.id }
        fun reaches(from: String, target: String, seen: MutableSet<String> = mutableSetOf()): Boolean =
            byId[from]?.prerequisites.orEmpty().any { it == target || (seen.add(it) && reaches(it, target, seen)) }
        all.filter { reaches(it.id, it.id) }.forEach { add("exercises.json, \"${it.id}\": its \"after\" chain loops back to itself") }

        // Path
        val lessons = LearningPath.LESSONS
        lessons.groupBy { it.id }.filterValues { it.size > 1 }.keys.forEach { add("path.json: lesson id \"$it\" is used more than once") }
        for (l in lessons) {
            val where = "path.json, lesson \"${l.id}\""
            if (l.minutes !in 1..30) add("$where: minutes must be 1 to 30")
            l.chord?.let { chord(where, it) }
            l.exerciseId?.let { if (it !in ids) add("$where: needs exercise \"$it\" (add a chordCheck for it to exercises.json)") }
            if (l.passScore !in 0.1..1.0) add("$where: pass must be between 0.1 and 1.0")
            if (l.kind != LessonKind.Practice && l.steps.isEmpty()) add("$where: needs at least one step or tip")
        }

        // Songs
        val tunings = Tunings.PRESETS.map { it.id }.toSet()
        SongCatalog.ALL.groupBy { it.title to it.artist }.filterValues { it.size > 1 }.keys
            .forEach { add("songs.json: \"${it.first}\" by ${it.second} is listed twice") }
        for (s in SongCatalog.ALL) {
            val where = "songs.json, \"${s.title}\""
            if (s.tuningId !in tunings) add("$where: tuning \"${s.tuningId}\" is not in tunings.json")
            if (s.difficulty !in 1..10) add("$where: difficulty must be 1 to 10")
            if (s.capo !in 0..12) add("$where: capo must be 0 to 12")
            s.coreChords.forEach { chord(where, it) }
        }
    }
}
