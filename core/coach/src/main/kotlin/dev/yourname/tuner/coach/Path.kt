package dev.yourname.tuner.coach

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
    private fun read(id: String, title: String, summary: String, minutes: Int, vararg steps: String, chord: String? = null) =
        Lesson(id, title, summary, LessonKind.Read, minutes, steps.toList(), chord = chord)

    private fun chord(name: String, summary: String, vararg tips: String) = Lesson(
        id = "learn_$name",
        title = "Learn the $name chord",
        summary = summary,
        kind = LessonKind.ChordLearn,
        minutes = 5,
        steps = tips.toList(),
        chord = name,
        exerciseId = "check_$name",
    )

    private fun practice(exerciseId: String, summary: String, minutes: Int, pass: Double = 0.7, title: String? = null): Lesson {
        val exercise = requireNotNull(ExerciseCatalog.byId(exerciseId)) { "unknown exercise $exerciseId" }
        return Lesson("do_$exerciseId", title ?: exercise.title, summary, LessonKind.Practice, minutes, exerciseId = exerciseId, passScore = pass)
    }

    val STAGES: List<Stage> = listOf(
        Stage(
            0, "Before your first chord", "Know your guitar, tune it, and strum a steady beat.",
            listOf(
                read(
                    "welcome", "How learning works here", "What to expect and how to practise.", 2,
                    "Short and often beats long and rare. 10 to 20 minutes a day is plenty.",
                    "Each lesson teaches one small thing. Finish it and the next one opens.",
                    "The app listens through the microphone to check your notes, so practise somewhere quiet.",
                    "Sore fingertips in the first weeks are normal. They toughen up in two to three weeks. " +
                        "Stop if anything hurts sharply.",
                ),
                read(
                    "parts", "Meet your guitar", "The names of the parts you'll hear about.", 2,
                    "At the top end, the tuning pegs (the headstock) raise or lower each string.",
                    "The long neck has metal bars across it: the frets. \"Fret 2\" means press just behind the second bar " +
                        "from the top.",
                    "Strings are numbered 1 to 6. String 1 is the thinnest, nearest the floor. String 6 is the thickest.",
                    "From thickest to thinnest the strings are tuned E A D G B E. " +
                        "A way to remember it: Every Apple Does Get Better Eventually.",
                ),
                read(
                    "hold", "Sit and hold it comfortably", "A relaxed position that won't tire you out.", 3,
                    "Sit upright on a chair without arms. Rest the guitar's waist on your strumming-side leg.",
                    "Tilt the neck up a little. Your strumming forearm rests on the top edge of the body.",
                    "Put your fretting thumb behind the neck, roughly behind your middle finger. Keep the wrist loose.",
                    "Check: let go with your fretting hand. If the guitar stays put, your position is good.",
                ),
                Lesson(
                    "tune", "Tune up", "Get all six strings in tune with the Tune tab.", LessonKind.Tune, 3,
                    steps = listOf(
                        "Open the Tune tab and pluck the thickest string.",
                        "If it says \"too low\", turn that string's peg slowly to tighten it. Pluck again and watch the needle.",
                        "When it turns green, move to the next string. Do all six.",
                        "Tune every time you pick up the guitar. Out of tune, even the right chord sounds wrong.",
                    ),
                ),
                read(
                    "chart", "Read a chord chart", "Understand the diagrams used for every chord.", 2,
                    "A chord chart is the neck standing up, facing you. The vertical lines are strings: thickest on the left.",
                    "The thick bar at the top is the top of the neck. The lines below it are frets.",
                    "A dot with a number shows where a finger goes: 1 = index, 2 = middle, 3 = ring, 4 = pinky.",
                    "O above a string: play it open (no finger). × above a string: don't play it.",
                    "This is Em: fingers 2 and 3 on the second fret of strings 5 and 4, every string played.",
                    chord = "Em",
                ),
                practice(
                    "strum_downs", "Keep a steady beat with down strums on the open strings.", 3,
                    title = "Your first strums",
                ),
            ),
        ),
        Stage(
            1, "First two chords: Em and Am", "Play Em and Am cleanly and switch between them in time.",
            listOf(
                chord(
                    "Em", "The easiest full chord: two fingers, all six strings.",
                    "Arch your fingers so only the fingertips touch the strings.",
                    "Strum all six strings. Then pluck them one at a time: each should ring clearly.",
                ),
                practice("strum_downs_em", "Hold Em and strum it in time.", 3),
                chord(
                    "Am", "Your Em shape moved over by one string, plus one finger.",
                    "Don't play string 6.",
                    "From Em, keep fingers 2 and 3 in their shape and move both one string thinner. Then add finger 1.",
                ),
                practice(
                    "changes_Em_Am", "Switch Em ↔ Am for one minute. Aim for 20 switches to pass.", 2, pass = 0.67,
                ),
                practice("loop_em_am", "Your first chord changes in time with a beat.", 3),
            ),
        ),
        Stage(
            2, "D, A and E", "Three bright major chords and down-up strumming.",
            listOf(
                chord(
                    "D", "A small triangle shape on the thin strings.",
                    "Only play the four thinnest strings: start your strum on string 4.",
                ),
                chord(
                    "A", "Three fingers squeezed into one fret.",
                    "Don't play string 6. If the fingers don't fit, angle them slightly.",
                ),
                practice("changes_A_D", "Switch A ↔ D for one minute. Aim for 20 switches.", 2, pass = 0.67),
                chord(
                    "E", "The Am shape moved one string thicker. A big, full sound.",
                    "Play all six strings.",
                ),
                practice("changes_E_A", "Switch E ↔ A for one minute. Aim for 25 switches.", 2, pass = 0.6),
                practice("strum_du", "Add up strums between the beats.", 3),
                practice("loop_a_d_e", "A three-chord pattern behind lots of rock and blues songs.", 3),
            ),
        ),
        Stage(
            3, "G and C", "Two chords you'll find in thousands of songs, plus a real strumming rhythm.",
            listOf(
                chord(
                    "G", "A wide shape that stretches across the neck.",
                    "Play all six strings. Keep finger 3 arched so string 2 can ring open.",
                ),
                practice("changes_G_D", "Switch G ↔ D for one minute. Aim for 20 switches.", 2, pass = 0.67),
                chord(
                    "C", "A diagonal staircase of three fingers.",
                    "Don't play string 6. Keep finger 1 arched so string 1 rings open.",
                ),
                practice("changes_C_G", "Switch C ↔ G for one minute. Aim for 20 switches.", 2, pass = 0.67),
                practice("strum_campfire", "The rhythm you hear around every campfire.", 3),
                practice("loop_g_c_d", "Three chords, one rhythm: a complete song pattern.", 3),
            ),
        ),
        Stage(
            4, "Dm and your first songs", "All eight beginner chords and four-chord songs.",
            listOf(
                chord(
                    "Dm", "A sadder cousin of D, on the thin strings.",
                    "Only play the four thinnest strings.",
                ),
                practice("changes_Am_Dm", "Switch Am ↔ Dm for one minute. Aim for 20 switches.", 2, pass = 0.67),
                practice("changes_C_Am", "Switch C ↔ Am for one minute. Aim for 25 switches.", 2, pass = 0.6),
                practice("loop_g_d_em_c", "The four-chord loop behind countless pop songs.", 3),
                practice("loop_am_dm_e", "A moody minor-key pattern.", 3),
                read(
                    "songs", "Play real songs", "How to learn a song with the chords you know.", 3,
                    "You now know Em, Am, D, A, E, G, C and Dm: enough for a huge number of songs.",
                    "Good first picks that use these chords: Knockin' on Heaven's Door, Heart of Gold, Brown Eyed Girl.",
                    "Look up the chords for a song, then practise the hardest change in it on its own for one minute.",
                    "Play along slowly first. Keep strumming even if a chord isn't perfect: the rhythm matters most.",
                    "After tuning, the Tune tab suggests a song that fits the chords you know.",
                ),
            ),
        ),
        Stage(
            5, "Single notes and the blues", "Finger strength, your first scale, and the blues.",
            listOf(
                practice("spider_1234_f5", "Get each finger working on its own.", 4, pass = 0.6),
                practice("minpent_1", "The scale behind most rock and blues solos.", 5, pass = 0.6),
                chord("E7", "E with a bluesy twist: one finger lifted.", "Play all six strings."),
                chord("A7", "A with one finger lifted. Two fingers only.", "Don't play string 6."),
                chord("D7", "A small, bluesy triangle.", "Only play the four thinnest strings."),
                practice("prog_12-bar-blues_A", "The 12-bar blues: three chords, twelve bars.", 4),
                read(
                    "graduate", "What's next", "How practice works after the path.", 1,
                    "You've finished the beginner path. Well done!",
                    "From now on the coach builds your daily plan from scales, finger work and chords that fit your level.",
                    "It brings back things you're starting to forget, and speeds up the ones you've got.",
                ),
            ),
        ),
    )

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
