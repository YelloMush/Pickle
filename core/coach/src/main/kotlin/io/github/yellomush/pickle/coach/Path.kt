package io.github.yellomush.pickle.coach

/**
 * The beginner path: a fixed curriculum of small lessons, in the order beginner courses
 * commonly use (basics → two easy chords → one-minute changes → strumming → more chords → songs).
 *
 *   stage k is open  ⇔ every lesson of stages 0…k−1 is done
 *   Read / Tune      done ⇔ marked done (CoachState.lessonsDone)
 *   ChordLearn       done ⇔ marked done, or the mic check scored ≥ passScore
 *   Practice         done ⇔ best score of its exercise ≥ passScore
 *
 * Once every stage is done the path is complete and the open-ended [Coach.plan] takes over.
 */
enum class LessonKind { Read, Tune, ChordLearn, Practice }

data class Lesson(
    val id: String,
    val title: String,
    /** One line: what you'll be able to do afterwards. */
    val summary: String,
    val kind: LessonKind,
    val minutes: Int,
    /** Read / Tune / ChordLearn: the step-by-step cards. */
    val steps: List<String> = emptyList(),
    /** ChordLearn: the chord; Read: an optional example chart. */
    val chord: String? = null,
    /** Practice: the exercise; ChordLearn: the optional mic check. */
    val exerciseId: String? = null,
    val passScore: Double = 0.7,
) {
    val exercise: Exercise? get() = exerciseId?.let(ExerciseCatalog::byId)
}

data class Stage(val number: Int, val title: String, val goal: String, val lessons: List<Lesson>)

enum class LessonStatus { Done, Next, Open, Locked }

data class PathProgress(
    /** First stage with unfinished lessons; null once the path is complete. */
    val stage: Stage?,
    val next: Lesson?,
    val doneIds: Set<String>,
    val lessonsDone: Int,
    val lessonsTotal: Int,
) {
    val complete: Boolean get() = stage == null

    fun status(lesson: Lesson): LessonStatus {
        val stageOf = LearningPath.stageOf(lesson.id) ?: return LessonStatus.Locked
        return when {
            lesson.id in doneIds -> LessonStatus.Done
            lesson.id == next?.id -> LessonStatus.Next
            stage == null || stageOf.number <= stage.number -> LessonStatus.Open
            else -> LessonStatus.Locked
        }
    }

    fun stageDone(stage: Stage): Int = stage.lessons.count { it.id in doneIds }
}

object LearningPath {
    /** From content/path.json; a stage's number is its position in the file. */
    val STAGES: List<Stage> = ContentFiles.read<PathFile>("path.json").stages.mapIndexed { i, stage ->
        Stage(
            number = i,
            title = stage.title,
            goal = stage.goal,
            lessons = stage.lessons.mapIndexed { j, lesson ->
                ContentFiles.at("content/path.json, stage ${i + 1} \"${stage.title}\", lesson #${j + 1}") { lesson.toLesson() }
            },
        )
    }

    val LESSONS: List<Lesson> = STAGES.flatMap { it.lessons }
    private val byId = LESSONS.associateBy { it.id }
    private val stageById = STAGES.flatMap { s -> s.lessons.map { it.id to s } }.toMap()

    fun lesson(id: String): Lesson? = byId[id]
    fun stageOf(lessonId: String): Stage? = stageById[lessonId]

    fun isDone(state: CoachState, lesson: Lesson): Boolean {
        if (lesson.id in state.lessonsDone) return true
        val best = lesson.exerciseId?.let { state.skills[it]?.bestScore } ?: return false
        return when (lesson.kind) {
            LessonKind.Practice, LessonKind.ChordLearn -> best >= lesson.passScore - 1e-9
            else -> false
        }
    }

    fun progress(state: CoachState): PathProgress {
        val done = LESSONS.filter { isDone(state, it) }.map { it.id }.toSet()
        val stage = STAGES.firstOrNull { s -> s.lessons.any { it.id !in done } }
        return PathProgress(
            stage = stage,
            next = stage?.lessons?.first { it.id !in done },
            doneIds = done,
            lessonsDone = done.size,
            lessonsTotal = LESSONS.size,
        )
    }

    /** The chords a learner has learned (by lesson or by placement). */
    fun knownChords(state: CoachState): List<String> =
        LESSONS.filter { it.kind == LessonKind.ChordLearn && isDone(state, it) }.mapNotNull { it.chord }
}
