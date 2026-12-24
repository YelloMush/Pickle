package io.github.yellomush.pickle.coach

import io.github.yellomush.pickle.theory.NoteName
import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

// ---------------------------------------------------------------------------------------------
// Persistent state (serialised to JSON by the app)
// ---------------------------------------------------------------------------------------------

@Serializable
data class SessionEntry(val atMs: Long, val score: Double, val tempo: Int, val achievedBpm: Double? = null)

@Serializable
data class SkillRecord(
    val exerciseId: String,
    /** Exponential moving average of session scores, 0…1. */
    val mastery: Double = 0.0,
    /** Current working tempo (BPM); grows as you get it right. */
    val tempo: Int,
    /** Memory stability in days: how long until recall probability decays to 1/e. */
    val stabilityDays: Double = 0.5,
    val lastPracticedMs: Long? = null,
    val sessions: Int = 0,
    val bestScore: Double = 0.0,
    val history: List<SessionEntry> = emptyList(),
)

@Serializable
data class CoachState(
    val skills: Map<String, SkillRecord> = emptyMap(),
    /** Learned preference per category, 0.7…1.3: rises when you practise it, falls when you skip it. */
    val affinity: Map<String, Double> = emptyMap(),
    /** Consecutive skips per exercise. */
    val skips: Map<String, Int> = emptyMap(),
    /** Local epoch days with at least one session (most recent 120). */
    val practiceDays: List<Long> = emptyList(),
    /** Answers from the level check; null until it's done or skipped. */
    val learner: LearnerProfile? = null,
    /** True once the first-launch level check was answered or skipped. */
    val onboarded: Boolean = false,
    /** Read-type path lessons marked done → when (epoch ms). Exercise lessons are judged from [skills]. */
    val lessonsDone: Map<String, Long> = emptyMap(),
    /** Points earned, most recent [Momentum.LOG_DAYS] days. */
    val xpLog: List<XpEvent> = emptyList(),
    /** Local epoch days on which the daily XP goal was reached. */
    val goalDays: List<Long> = emptyList(),
    /** Missed days covered by a streak freeze. */
    val frozenDays: List<Long> = emptyList(),
    /** Streak freezes in reserve (earned one per 7-day run, at most [Momentum.MAX_FREEZES]). */
    val freezes: Int = 0,
)

/** Wall-clock time plus the local calendar day (and minute of that day), injected so the coach stays testable. */
data class PracticeTime(val nowMs: Long, val epochDay: Long, val minuteOfDay: Int = 0)

// ---------------------------------------------------------------------------------------------
// Inputs and outputs
// ---------------------------------------------------------------------------------------------

sealed interface SessionOutcome {
    data class Listened(val result: PracticeResult) : SessionOutcome
    data class ChordChanges(val changesPerMinute: Int) : SessionOutcome
    data class SelfRated(val rating: Rating) : SessionOutcome
}

enum class Rating(val score: Double, val label: String) {
    Clean(1.0, "Nailed it: chords rang clearly, changes on time"),
    SomeBuzz(0.7, "Mostly OK: some buzzing or late changes"),
    Struggled(0.4, "Struggled: hard to keep up"),
}

data class CoachUpdate(
    val state: CoachState,
    val exercise: Exercise,
    val score: Double,
    val masteryBefore: Double,
    val masteryAfter: Double,
    val tempoBefore: Int,
    val tempoAfter: Int,
    val nextReviewInDays: Double,
    val unlocked: List<Exercise>,
    /** Points this session earned (filled in by [Momentum.awardPractice] via the repository). */
    val xp: List<XpEvent> = emptyList(),
    /** True if this session pushed today over the daily goal. */
    val goalReachedNow: Boolean = false,
)

enum class Reason(val label: String) {
    WarmUp("Warm-up"),
    Improve("Keep improving"),
    Review("Review"),
    New("New"),
    Chords("Chords"),
}

data class Recommendation(
    val exercise: Exercise,
    val reason: Reason,
    val detail: String,
    val tempo: Int,
    /** Key to play a pattern in: the default at first, rotated once you know the shape. */
    val root: NoteName?,
)

data class SkillProfile(
    val level: Int,
    /** 0…1 progress from the current level to the next. */
    val levelProgress: Double,
    val categories: Map<SkillCategory, Double>,
    val streakDays: Int,
    val totalSessions: Int,
    val mastered: Int,
)

// ---------------------------------------------------------------------------------------------
// The coach
// ---------------------------------------------------------------------------------------------

/**
 * Adaptive practice model. Pure functions of (state, input, time) → new state, so every
 * decision is unit-testable and explainable.
 *
 *   mastery    m ← m + α (s − m)                         α = 0.35, s = session score
 *   tempo      s ≥ 0.9 at ≥ 90 % of target → +5 BPM; s < 0.7 → −5 BPM
 *   memory     R(Δt) = exp(−Δt / S); success (s ≥ 0.8): S ← S · (1.5 + 1.5 s), fail: S ← S / 2
 *              due for review when R < 0.85
 *   unlocking  all prerequisites reach m ≥ 0.7
 *   new items  preferred near your level: zpd(d) = exp(−(d − (L + 1))² / 2)
 *   preference affinity per category drifts toward 1.3 when practised (rate 0.1), 0.7 when skipped (0.2)
 */
class Coach(private val catalog: List<Exercise> = ExerciseCatalog.ALL) {

    fun record(state: CoachState, exercise: Exercise, outcome: SessionOutcome, time: PracticeTime): CoachUpdate {
        val before = state.skills[exercise.id] ?: SkillRecord(exercise.id, tempo = exercise.startTempo)
        val score = scoreOf(exercise, outcome).coerceIn(0.0, 1.0)

        val mastery = before.mastery + ALPHA * (score - before.mastery)
        val tempo = adaptTempo(exercise, before.tempo, score, outcome)
        val stability = if (score >= SUCCESS) {
            (maxOf(1.0, before.stabilityDays) * (1.5 + 1.5 * score)).coerceAtMost(MAX_STABILITY_DAYS)
        } else {
            maxOf(0.5, before.stabilityDays * 0.5)
        }
        val achieved = (outcome as? SessionOutcome.Listened)?.result?.achievedBpm
        val after = before.copy(
            mastery = mastery,
            tempo = tempo,
            stabilityDays = stability,
            lastPracticedMs = time.nowMs,
            sessions = before.sessions + 1,
            bestScore = maxOf(before.bestScore, score),
            history = (before.history + SessionEntry(time.nowMs, score, before.tempo, achieved)).takeLast(HISTORY),
        )

        val category = exercise.category.name
        val affinity = state.affinity[category] ?: 1.0
        val newState = state.copy(
            skills = state.skills + (exercise.id to after),
            affinity = state.affinity + (category to affinity + 0.1 * (1.3 - affinity)),
            skips = state.skips - exercise.id,
            practiceDays = (state.practiceDays + time.epochDay).distinct().sorted().takeLast(120),
        )
        val unlocked = catalog.filter { !isUnlocked(state, it) && isUnlocked(newState, it) }
        return CoachUpdate(
            state = newState,
            exercise = exercise,
            score = score,
            masteryBefore = before.mastery,
            masteryAfter = mastery,
            tempoBefore = before.tempo,
            tempoAfter = tempo,
            nextReviewInDays = stability * ln(1 / REVIEW_AT), // R = 0.85 after S·ln(1/0.85) days
            unlocked = unlocked,
        )
    }

    /** "Not now": the coach learns you'd rather do something else and lowers this item and category. */
    fun skip(state: CoachState, exercise: Exercise): CoachState {
        val category = exercise.category.name
        val affinity = state.affinity[category] ?: 1.0
        return state.copy(
            skips = state.skips + (exercise.id to (state.skips[exercise.id] ?: 0) + 1),
            affinity = state.affinity + (category to affinity + SKIP_LEARNING_RATE * (0.7 - affinity)),
        )
    }

    fun isUnlocked(state: CoachState, exercise: Exercise): Boolean =
        exercise.prerequisites.all { (state.skills[it]?.mastery ?: 0.0) >= UNLOCK_MASTERY }

    fun retention(record: SkillRecord, time: PracticeTime): Double {
        val last = record.lastPracticedMs ?: return 0.0
        val days = (time.nowMs - last).coerceAtLeast(0) / DAY_MS
        return exp(-days / record.stabilityDays)
    }

    fun profile(state: CoachState, time: PracticeTime): SkillProfile {
        val points = catalog.sumOf { (state.skills[it.id]?.mastery ?: 0.0) * it.difficulty }
        val rawLevel = 1 + points / POINTS_PER_LEVEL
        val categories = SkillCategory.entries.associateWith { cat ->
            val items = catalog.filter { it.category == cat }
            items.sumOf { (state.skills[it.id]?.mastery ?: 0.0) * it.difficulty } / items.sumOf { it.difficulty }
        }
        return SkillProfile(
            level = rawLevel.toInt().coerceAtMost(MAX_LEVEL),
            levelProgress = if (rawLevel >= MAX_LEVEL) 1.0 else rawLevel - rawLevel.toInt(),
            categories = categories,
            streakDays = streak(state.practiceDays, time.epochDay),
            totalSessions = state.skills.values.sumOf { it.sessions },
            mastered = state.skills.values.count { it.mastery >= MASTERED },
        )
    }

    /**
     * Today's plan: up to five slots (warm-up, improve, review, new, chords), each filled with the
     * highest-priority eligible exercise not already chosen. Empty slots fall back to the best remaining item.
     */
    fun plan(state: CoachState, time: PracticeTime, standardTuning: Boolean): List<Recommendation> {
        val level = profile(state, time).level
        val eligible = catalog.filter { isUnlocked(state, it) && (standardTuning || it.category != SkillCategory.Chords) }
        fun record(e: Exercise) = state.skills[e.id]
        fun preference(e: Exercise) = (state.affinity[e.category.name] ?: 1.0) * 0.7.pow(state.skips[e.id] ?: 0)
        fun zpd(e: Exercise) = exp(-(e.difficulty - (level + 1.0)).pow(2) / 2)

        val chosen = LinkedHashMap<String, Recommendation>()
        fun pick(reason: Reason, candidates: List<Exercise>, priority: (Exercise) -> Double, detail: (Exercise) -> String) {
            candidates.filter { it.id !in chosen }.maxByOrNull { priority(it) * preference(it) }?.let {
                chosen[it.id] = recommend(it, reason, detail(it), state, time)
            }
        }

        val practised = eligible.filter { record(it) != null }
        val fresh = eligible.filter { record(it) == null }

        // 1. Warm-up: a technique drill, ideally one you are working on.
        pick(Reason.WarmUp, eligible.filter { it.category == SkillCategory.Technique },
            { e -> record(e)?.let { 1.0 + (1 - it.mastery) } ?: zpd(e) },
            { e -> record(e)?.let { "${percent(it.mastery)} mastered · ${it.tempo} BPM" } ?: "New drill" })
        // 2. Improve: the practised, not-yet-mastered item with most room to grow.
        pick(Reason.Improve, practised.filter { record(it)!!.mastery < MASTERED && it.category != SkillCategory.Technique },
            { e -> 1 - record(e)!!.mastery },
            { e -> record(e)!!.let { "${percent(it.mastery)} mastered · next at ${it.tempo} BPM" } })
        // 3. Review: mastered items your memory is about to lose.
        pick(Reason.Review, practised.filter { retention(record(it)!!, time) < REVIEW_AT },
            { e -> 1 - retention(record(e)!!, time) },
            { e -> "Last practised ${daysAgo(record(e)!!, time)}" })
        // 4. New: unlocked material near your level.
        pick(Reason.New, fresh.filter { it.category != SkillCategory.Chords }, ::zpd,
            { e -> unlockedBy(e)?.let { "Unlocked by $it" } ?: "New" })
        // 5. Chords.
        if (standardTuning) {
            pick(Reason.Chords, eligible.filter { it.category == SkillCategory.Chords },
                { e -> record(e)?.let { 1 - it.mastery + 0.5 * (1 - retention(it, time)) } ?: (0.8 * zpd(e)) },
                { e -> record(e)?.let { "${percent(it.mastery)} mastered" } ?: "New" })
        }
        // Fill gaps (e.g. nothing due for review) with the best remaining items.
        while (chosen.size < PLAN_SIZE) {
            val before = chosen.size
            pick(Reason.Improve, practised.filter { record(it)!!.mastery < MASTERED }, { 1 - record(it)!!.mastery },
                { "${percent(record(it)!!.mastery)} mastered" })
            if (chosen.size == before) pick(Reason.New, fresh, ::zpd) { "New" }
            if (chosen.size == before) break
        }
        return chosen.values.toList()
    }

    private fun recommend(e: Exercise, reason: Reason, detail: String, state: CoachState, time: PracticeTime): Recommendation {
        val record = state.skills[e.id]
        val root = (e.spec as? ExerciseSpec.Pattern)?.let { spec ->
            // Once a shape is known, practise it in other keys: same fingers, new notes.
            if ((record?.mastery ?: 0.0) >= ROTATE_KEYS_AT) {
                NoteName.KEYS[Math.floorMod((e.id.hashCode() + time.epochDay).toInt(), NoteName.KEYS.size)]
            } else {
                NoteName.parse(spec.defaultRoot)
            }
        }
        return Recommendation(e, reason, detail, record?.tempo ?: e.startTempo, root)
    }

    private fun scoreOf(exercise: Exercise, outcome: SessionOutcome): Double = when (outcome) {
        is SessionOutcome.Listened -> outcome.result.score
        is SessionOutcome.SelfRated -> outcome.rating.score
        is SessionOutcome.ChordChanges -> {
            val target = (exercise.spec as? ExerciseSpec.ChordChanges)?.targetPerMinute ?: 30
            outcome.changesPerMinute.toDouble() / target
        }
    }

    private fun adaptTempo(exercise: Exercise, tempo: Int, score: Double, outcome: SessionOutcome): Int {
        val achieved = (outcome as? SessionOutcome.Listened)?.result?.achievedBpm
        val keptUp = achieved == null || achieved >= 0.9 * tempo
        return when {
            score >= 0.9 && keptUp -> (tempo + TEMPO_STEP).coerceAtMost(exercise.maxTempo)
            score < 0.7 -> (tempo - TEMPO_STEP).coerceAtLeast(maxOf(40, exercise.startTempo - 20))
            else -> tempo
        }
    }

    private fun unlockedBy(e: Exercise): String? =
        e.prerequisites.lastOrNull()?.let { id -> catalog.firstOrNull { it.id == id }?.title }

    private fun streak(days: List<Long>, today: Long): Int {
        val set = days.toSet()
        var day = if (today in set) today else today - 1 // today not practised yet: streak still alive
        var count = 0
        while (day in set) {
            count++
            day--
        }
        return count
    }

    private fun percent(x: Double) = "${(x * 100).toInt()} %"

    private fun daysAgo(record: SkillRecord, time: PracticeTime): String {
        val days = ((time.nowMs - (record.lastPracticedMs ?: time.nowMs)) / DAY_MS).toInt()
        return when (days) {
            0 -> "today"
            1 -> "yesterday"
            else -> "$days days ago"
        }
    }

    companion object {
        const val ALPHA = 0.35
        const val SKIP_LEARNING_RATE = 0.2
        const val SUCCESS = 0.8
        const val UNLOCK_MASTERY = 0.7
        const val MASTERED = 0.8
        const val ROTATE_KEYS_AT = 0.6
        const val REVIEW_AT = 0.85
        const val TEMPO_STEP = 5
        const val MAX_STABILITY_DAYS = 90.0
        const val HISTORY = 30
        const val POINTS_PER_LEVEL = 6.0
        const val MAX_LEVEL = 10
        const val PLAN_SIZE = 5
        const val DAY_MS = 86_400_000.0
    }
}
