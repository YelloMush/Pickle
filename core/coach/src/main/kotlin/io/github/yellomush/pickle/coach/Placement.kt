package io.github.yellomush.pickle.coach

import io.github.yellomush.pickle.theory.NoteName
import kotlinx.serialization.Serializable

@Serializable
enum class Experience(val label: String) {
    Never("Never: I'm brand new"),
    Weeks("A little: under 3 months"),
    Months("Some: 3 to 12 months"),
    Years("Yes: over a year"),
}

@Serializable
enum class ChangeSkill(val label: String) {
    NotYet("Not yet"),
    Slowly("Slowly, with pauses"),
    InTime("Yes, mostly in time"),
}

@Serializable
enum class GuitarType(val label: String) {
    Acoustic("Acoustic (steel strings)"),
    Electric("Electric"),
    Classical("Classical (nylon strings)"),
    Unsure("Not sure"),
}

@Serializable
enum class Goal(val label: String) {
    Songs("Strum songs (maybe sing along)"),
    Riffs("Riffs and solos"),
    Both("A bit of everything"),
}

/** Answers to the first-launch level check. */
@Serializable
data class LearnerProfile(
    val experience: Experience = Experience.Never,
    val knownChords: List<String> = emptyList(),
    val changes: ChangeSkill = ChangeSkill.NotYet,
    val readsCharts: Boolean = false,
    val guitar: GuitarType = GuitarType.Unsure,
    val goal: Goal = Goal.Both,
    val minutesPerDay: Int = 15,
)

/**
 * Turns level-check answers into a starting point: marks what the learner already knows as done
 * and seeds the learner model, so the path starts at the first thing they actually need.
 *
 *   known chord c           → check_c: m = 0.8
 *   changes a ↔ b, a,b known → InTime: best = 1, m = 0.8 · Slowly: best = pass, m = 0.6
 *   loop, all chords known  → InTime: best = 0.8
 *   years + all 8 + in time → whole path done: the open-ended coach takes over
 *
 * Seeding never lowers an existing record, so redoing the check can't erase progress.
 */
object Placement {
    val BEGINNER_CHORDS = listOf("Em", "Am", "D", "A", "E", "G", "C", "Dm")

    private const val SEED_STABILITY_DAYS = 7.0

    fun apply(state: CoachState, p: LearnerProfile, time: PracticeTime): CoachState {
        val known = p.knownChords.toSet()
        val marks = mutableSetOf<String>()
        val seeds = mutableMapOf<String, Pair<Double, Double>>() // exerciseId → (mastery, best)

        if (p.experience >= Experience.Weeks) marks += listOf("welcome", "parts", "hold")
        if (p.experience >= Experience.Months) marks += "tune"
        if (p.readsCharts) marks += "chart"

        known.forEach { seeds["check_$it"] = 0.8 to 0.8 }
        if (p.changes >= ChangeSkill.Slowly) {
            seeds["strum_downs"] = 0.8 to 0.8
            if ("Em" in known) seeds["strum_downs_em"] = 0.8 to 0.8
        }
        if (p.changes == ChangeSkill.InTime) {
            seeds["strum_du"] = 0.8 to 0.8
            if (p.experience >= Experience.Months) seeds["strum_campfire"] = 0.8 to 0.8
        }

        for (lesson in LearningPath.LESSONS) {
            val spec = lesson.exercise?.spec ?: continue
            val chords = when (spec) {
                is ExerciseSpec.ChordChanges -> listOf(spec.chordA, spec.chordB)
                is ExerciseSpec.ChordLoop -> spec.chords
                is ExerciseSpec.ProgressionPlay -> ExerciseCatalog.chordsOf(lesson.exercise!!).map { it.name }
                else -> continue
            }
            if (!known.containsAll(chords)) continue
            when {
                spec is ExerciseSpec.ChordChanges && p.changes == ChangeSkill.InTime -> seeds[lesson.exerciseId!!] = 0.8 to 1.0
                spec is ExerciseSpec.ChordChanges && p.changes == ChangeSkill.Slowly ->
                    seeds[lesson.exerciseId!!] = 0.6 to lesson.passScore
                p.changes == ChangeSkill.InTime -> seeds[lesson.exerciseId!!] = 0.8 to 0.8
            }
        }
        if (known.containsAll(BEGINNER_CHORDS) && p.changes == ChangeSkill.InTime) {
            marks += "songs"
            if (p.experience == Experience.Years) marks += LearningPath.LESSONS.map { it.id }
        }

        var skills = state.skills
        seeds.forEach { (id, seed) ->
            val exercise = ExerciseCatalog.byId(id) ?: return@forEach
            val (mastery, best) = seed
            val old = skills[id]
            skills = skills + (id to (old ?: SkillRecord(id, tempo = exercise.startTempo)).copy(
                mastery = maxOf(old?.mastery ?: 0.0, mastery),
                bestScore = maxOf(old?.bestScore ?: 0.0, best),
                stabilityDays = maxOf(old?.stabilityDays ?: 0.0, SEED_STABILITY_DAYS),
                lastPracticedMs = old?.lastPracticedMs ?: time.nowMs,
            ))
        }
        return state.copy(
            skills = skills,
            learner = p,
            onboarded = true,
            lessonsDone = state.lessonsDone + marks.filter { it !in state.lessonsDone }.associateWith { time.nowMs },
        )
    }

    /** Short, personal tips from the answers. */
    fun tips(p: LearnerProfile): List<String> = buildList {
        when (p.guitar) {
            GuitarType.Electric -> add("Electric guitar: play through an amp, or unplugged with the phone close to the strings, so the mic can hear you.")
            GuitarType.Classical -> add("Nylon strings are kind to fingertips, but the neck is wider: take your time with stretchy chords like G and C.")
            else -> Unit
        }
        if (p.minutesPerDay <= 5) add("Five minutes every day beats an hour once a week. Your plan fits in five minutes.")
        if (p.goal == Goal.Riffs) add("You want riffs and solos: single-note practice joins your plan once you know a few chords.")
        if (p.experience == Experience.Never) add("Brand new? Fingertips hurt for the first couple of weeks. That's normal and passes.")
    }
}

// ---------------------------------------------------------------------------------------------
// Today's routine
// ---------------------------------------------------------------------------------------------

sealed interface RoutineAction {
    data object Tune : RoutineAction
    data class OpenLesson(val lesson: Lesson) : RoutineAction
    data class Start(val exercise: Exercise, val tempo: Int, val root: NoteName?) : RoutineAction
}

data class RoutineItem(
    val label: String,
    val title: String,
    val why: String,
    val minutes: Int,
    val action: RoutineAction,
    /** Set for coach picks: lets the UI offer "Skip today". */
    val recommendation: Recommendation? = null,
) {
    val key: String
        get() = when (action) {
            RoutineAction.Tune -> "tune"
            is RoutineAction.OpenLesson -> action.lesson.exerciseId ?: action.lesson.id
            is RoutineAction.Start -> action.exercise.id
        }
}

/**
 * A daily session shaped like a teacher's practice schedule and sized to the learner's time:
 *
 *   tune (1′) → new lesson → one-minute changes (2′) → strumming (3′) → play-along (3′)
 *   → chord review (2′) → riffs (4′, if wanted) → coach picks (4′ each)
 *
 * Tune and the new lesson are always included; the rest are added in order while Σ minutes ≤ budget.
 * After the path, the session is tune + [Coach.plan] items.
 */
object DailyRoutine {
    fun build(state: CoachState, time: PracticeTime, coach: Coach, standardTuning: Boolean): List<RoutineItem> {
        val budget = state.learner?.minutesPerDay ?: 15
        val path = LearningPath.progress(state)
        val tune = RoutineItem("Warm up", "Tune your guitar", "A tuned guitar makes your chords sound right.", 1, RoutineAction.Tune)
        val coachPicks = coach.plan(state, time, standardTuning).map { rec ->
            RoutineItem(label(rec.reason), rec.exercise.title, rec.detail, 4, RoutineAction.Start(rec.exercise, rec.tempo, rec.root), rec)
        }

        if (path.complete) return fit(listOf(tune) + coachPicks, budget, required = 3)

        val current = path.stage!!
        val newLesson = todaysLesson(state, time, path)
        // Lessons reached so far: the open stages, plus anything already done (e.g. via the level check).
        val open = LearningPath.LESSONS.filter { LearningPath.stageOf(it.id)!!.number <= current.number || it.id in path.doneIds }
        fun start(e: Exercise) = RoutineAction.Start(e, state.skills[e.id]?.tempo ?: e.startTempo, null)
        fun practiceOf(pred: (ExerciseSpec) -> Boolean) =
            open.filter { it.kind == LessonKind.Practice && it.id != newLesson?.id && it.exercise?.spec?.let(pred) == true }
        fun started(l: Lesson) = l.id in path.doneIds || state.skills[l.exerciseId]?.sessions?.let { it > 0 } == true

        val items = mutableListOf<RoutineItem>()
        if (newLesson?.kind != LessonKind.Tune) items += tune
        newLesson?.let { items += RoutineItem("New today", it.title, it.summary, it.minutes, RoutineAction.OpenLesson(it)) }

        // One-minute changes: the started pair with the most room to improve.
        practiceOf { it is ExerciseSpec.ChordChanges }.filter(::started)
            .minByOrNull { state.skills[it.exerciseId]?.mastery ?: 0.0 }
            ?.let { l ->
                val best = state.skills[l.exerciseId]?.bestScore ?: 0.0
                val why = if (l.id in path.doneIds) "Faster changes = smoother songs." else "Not passed yet: ${(best * 100).toInt()} % of the goal."
                items += RoutineItem("Chord switching", l.title, why, 2, start(l.exercise!!))
            }
        // Strumming and play-along: the most recent one you've reached.
        practiceOf { it is ExerciseSpec.Strum }.lastOrNull(::started)?.let { l ->
            items += RoutineItem("Strumming", l.title, "Rhythm is what makes it sound like music.", 3, start(l.exercise!!))
        }
        practiceOf { it is ExerciseSpec.ChordLoop || it is ExerciseSpec.ProgressionPlay }.lastOrNull(::started)?.let { l ->
            items += RoutineItem("Play along", l.title, "Put chords and rhythm together.", 3, start(l.exercise!!))
        }
        // Review the learned chord you're most likely to be forgetting.
        LearningPath.knownChords(state)
            .mapNotNull { c -> state.skills["check_$c"]?.let { c to coach.retention(it, time) } }
            .filter { it.second < Coach.REVIEW_AT }
            .minByOrNull { it.second }
            ?.let { (c, _) ->
                ExerciseCatalog.byId("check_$c")?.let { items += RoutineItem("Review", "Check your $c chord", "Keep it from slipping away.", 2, start(it)) }
            }
        if (state.learner?.goal != Goal.Songs && current.number >= 2) {
            listOf("spider_1234_f5", "minpent_1").mapNotNull(ExerciseCatalog::byId)
                .firstOrNull { (state.skills[it.id]?.mastery ?: 0.0) < Coach.MASTERED }
                ?.let { items += RoutineItem("Riff skills", it.title, "Single notes for riffs and solos.", 4, start(it)) }
        }
        if (current.number >= 3) items += coachPicks.filter { it.action is RoutineAction.Start }.take(2)

        val required = if (items.firstOrNull()?.action == RoutineAction.Tune) 2 else 1
        return fit(items.distinctBy { it.key }, budget, required)
    }

    /**
     * Today's new lesson stays put for the whole day: once you finish it, it shows as done
     * instead of being replaced by the next one (that one waits until tomorrow, or the feed).
     */
    fun todaysLesson(state: CoachState, time: PracticeTime, path: PathProgress = LearningPath.progress(state)): Lesson? {
        val earnedToday = state.xpLog
            .filter { it.day == time.epochDay && (it.kind == XpKind.Lesson || it.kind == XpKind.Practice) }
            .map { it.ref }.toSet()
        return LearningPath.LESSONS.firstOrNull { it.id in path.doneIds && (it.id in earnedToday || it.exerciseId in earnedToday) }
            ?: path.next
    }

    private fun label(reason: Reason) = when (reason) {
        Reason.WarmUp -> "Finger warm-up"
        Reason.Improve -> "Keep going"
        Reason.Review -> "Refresh"
        Reason.New -> "New for you"
        Reason.Chords -> "Chords"
    }

    /** Keeps the first [required] items, then adds the rest in order while they fit the budget. */
    private fun fit(items: List<RoutineItem>, budget: Int, required: Int): List<RoutineItem> {
        val chosen = mutableListOf<RoutineItem>()
        var total = 0
        items.forEachIndexed { i, item ->
            if (i < required || total + item.minutes <= budget) {
                chosen += item
                total += item.minutes
            }
        }
        return chosen
    }
}
