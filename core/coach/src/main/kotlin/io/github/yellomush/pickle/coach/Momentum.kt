package io.github.yellomush.pickle.coach

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------------
// Points, daily goal, streak, and the "guitar moment" reminder time
// ---------------------------------------------------------------------------------------------

@Serializable
enum class XpKind(val label: String) {
    Practice("Practice"),
    PersonalBest("Personal best"),
    TempoUp("Faster tempo"),
    Unlock("New skill unlocked"),
    Lesson("Lesson done"),
    Tune("Tuned up"),
    OnTime("On time for your guitar moment"),
}

/** One award. [ref] = exercise id, lesson id or "tune": what earned it. */
@Serializable
data class XpEvent(val atMs: Long, val day: Long, val points: Int, val kind: XpKind, val ref: String)

/** Daily reminder window in minutes of the day, start < end (e.g. 18:00–21:00 = 1080–1260). */
data class ReminderWindow(val startMinute: Int, val endMinute: Int) {
    init {
        require(startMinute in 0 until 24 * 60 && endMinute in 1..24 * 60 && endMinute > startMinute) { "bad window" }
    }
}

/** What a write earned: the new state, the events added, and whether it pushed today over the goal. */
data class Award(val state: CoachState, val events: List<XpEvent>, val goalReachedNow: Boolean)

enum class DayMark { Goal, Frozen, Some, None }

data class DayStatus(val day: Long, val xp: Int, val mark: DayMark, val isToday: Boolean)

/**
 * Engagement that pays off only through practice:
 *
 *   practice XP   = round(10 · min · (0.5 + 0.5 q)) · 0.5ⁿ      q = session score, n = repeats of it today
 *                   self-rated sessions: q ≤ 0.7 (you can't award yourself the top)
 *   bonuses       personal best +15, faster tempo +5 (both mic-checked only), unlock +20,
 *                 lesson +10, tune-up +10 (once a day), on time for the guitar moment +10 (once a day)
 *   daily goal    G = 8 · minutesPerDay      (15 min → 120 XP)
 *   streak        consecutive days with XP ≥ G; a freeze covers a missed day.
 *                 One freeze per 7-day run, at most 2 in reserve.
 *   moment        a different random minute each day inside the user's window (BeReal-style),
 *                 t(d) = start + h(d) mod (end − start), h = SplitMix64.
 */
object Momentum {
    const val XP_PER_MINUTE = 10
    const val GOAL_XP_PER_MINUTE = 8
    const val PB_BONUS = 15
    const val TEMPO_BONUS = 5
    const val UNLOCK_BONUS = 20
    const val LESSON_XP = 10
    const val TUNE_XP = 10
    const val ON_TIME_BONUS = 10
    const val ON_TIME_MINUTES = 10
    const val SELF_RATED_MAX = 0.7
    const val MAX_FREEZES = 2
    const val FREEZE_EVERY = 7
    const val LOG_DAYS = 60
    const val TUNE_REF = "tune"

    fun goal(state: CoachState): Int = GOAL_XP_PER_MINUTE * (state.learner?.minutesPerDay ?: 15)

    /** Typical length of one session of [e], for points and planning. */
    fun minutes(e: Exercise): Int = when (e.spec) {
        is ExerciseSpec.Pattern -> 4
        is ExerciseSpec.Spider -> 3
        is ExerciseSpec.ChordChanges -> 1
        is ExerciseSpec.ProgressionPlay -> 3
        is ExerciseSpec.ChordCheck -> 2
        is ExerciseSpec.Strum -> 3
        is ExerciseSpec.ChordLoop -> 3
    }

    /** Points a typical (q = 0.75) first session of [e] earns: shown on cards before you start. */
    fun estimate(e: Exercise): Int = base(minutes(e), 0.75)

    fun xpOn(state: CoachState, day: Long): Int = state.xpLog.filter { it.day == day }.sumOf { it.points }

    // --- awards --------------------------------------------------------------------------------

    /** Points for a recorded session. [before] is the state before [update] was applied. */
    fun awardPractice(before: CoachState, update: CoachUpdate, outcome: SessionOutcome, time: PracticeTime): Award {
        val id = update.exercise.id
        val measured = outcome is SessionOutcome.Listened
        val q = if (outcome is SessionOutcome.SelfRated) minOf(update.score, SELF_RATED_MAX) else update.score
        val repeats = before.xpLog.count { it.day == time.epochDay && it.kind == XpKind.Practice && it.ref == id }
        val previous = before.skills[id]
        val events = buildList {
            add(event(time, (base(minutes(update.exercise), q) * 0.5.pow(repeats)).roundToInt().coerceAtLeast(1), XpKind.Practice, id))
            if (measured && previous != null && previous.sessions > 0 && update.score > previous.bestScore + 1e-9) {
                add(event(time, PB_BONUS, XpKind.PersonalBest, id))
            }
            if (measured && update.tempoAfter > update.tempoBefore) add(event(time, TEMPO_BONUS, XpKind.TempoUp, id))
            if (update.unlocked.isNotEmpty()) add(event(time, UNLOCK_BONUS, XpKind.Unlock, update.unlocked.first().id))
        }
        return add(update.state, events, time)
    }

    fun awardLesson(state: CoachState, lessonId: String, time: PracticeTime): Award {
        if (state.xpLog.any { it.kind == XpKind.Lesson && it.ref == lessonId }) return Award(state, emptyList(), false)
        return add(state, listOf(event(time, LESSON_XP, XpKind.Lesson, lessonId)), time)
    }

    /** All strings locked in tune: once per day. */
    fun awardTune(state: CoachState, time: PracticeTime): Award {
        if (state.xpLog.any { it.day == time.epochDay && it.kind == XpKind.Tune }) return Award(state, emptyList(), false)
        return add(state, listOf(event(time, TUNE_XP, XpKind.Tune, TUNE_REF)), time)
    }

    /** Opened the app within [ON_TIME_MINUTES] after today's guitar moment: once per day. */
    fun checkIn(state: CoachState, time: PracticeTime, window: ReminderWindow?): Award {
        if (window == null || !isOnTime(time, window)) return Award(rollover(state, time.epochDay), emptyList(), false)
        if (state.xpLog.any { it.day == time.epochDay && it.kind == XpKind.OnTime }) return Award(rollover(state, time.epochDay), emptyList(), false)
        return add(state, listOf(event(time, ON_TIME_BONUS, XpKind.OnTime, "moment")), time)
    }

    fun isOnTime(time: PracticeTime, window: ReminderWindow): Boolean {
        val moment = momentMinute(time.epochDay, window)
        return time.minuteOfDay in moment..moment + ON_TIME_MINUTES
    }

    private fun add(state: CoachState, events: List<XpEvent>, time: PracticeTime): Award {
        val today = time.epochDay
        val s = rollover(state, today)
        val goal = goal(s)
        val before = xpOn(s, today)
        val after = before + events.sumOf { it.points }
        val log = (s.xpLog + events).filter { it.day > today - LOG_DAYS }
        var next = s.copy(xpLog = log)
        val reached = before < goal && after >= goal
        if (reached) {
            next = next.copy(goalDays = (next.goalDays + today).distinct().sorted().takeLast(400))
            if (streak(next, today) % FREEZE_EVERY == 0) next = next.copy(freezes = minOf(MAX_FREEZES, next.freezes + 1))
        }
        return Award(next, events, reached)
    }

    private fun event(time: PracticeTime, points: Int, kind: XpKind, ref: String) = XpEvent(time.nowMs, time.epochDay, points, kind, ref)

    private fun base(minutes: Int, q: Double) = (XP_PER_MINUTE * minutes * (0.5 + 0.5 * q.coerceIn(0.0, 1.0))).roundToInt()

    // --- streak ------------------------------------------------------------------------------

    /**
     * Spends freezes on the days missed since the last kept day, if there are enough of them;
     * otherwise the streak is broken and the freezes stay. Idempotent within a day.
     */
    fun rollover(state: CoachState, today: Long): CoachState {
        val last = (state.goalDays + state.frozenDays).filter { it < today }.maxOrNull() ?: return state
        val missed = (today - last - 1).toInt()
        if (missed <= 0 || missed > state.freezes) return state
        return state.copy(
            frozenDays = (state.frozenDays + (last + 1 until today)).distinct().sorted().takeLast(400),
            freezes = state.freezes - missed,
        )
    }

    /** Days in a row with the goal reached (frozen days keep it going). Today counts once reached. */
    fun streak(state: CoachState, today: Long): Int {
        val kept = (state.goalDays + state.frozenDays).toSet()
        var day = if (today in kept) today else today - 1
        var n = 0
        while (day in kept) {
            n++
            day--
        }
        return n
    }

    /** Last 7 days, oldest first, ending today. */
    fun week(state: CoachState, today: Long): List<DayStatus> = (today - 6..today).map { d ->
        val xp = xpOn(state, d)
        val mark = when {
            d in state.goalDays -> DayMark.Goal
            d in state.frozenDays -> DayMark.Frozen
            xp > 0 -> DayMark.Some
            else -> DayMark.None
        }
        DayStatus(d, xp, mark, d == today)
    }

    // --- the guitar moment -----------------------------------------------------------------------

    /** Today's reminder minute: random-looking but fixed for a given day and window. */
    fun momentMinute(day: Long, window: ReminderWindow): Int {
        val span = window.endMinute - window.startMinute
        return window.startMinute + Math.floorMod(mix(day), span.toLong()).toInt()
    }

    /** SplitMix64 finaliser: spreads consecutive days over the whole window. */
    internal fun mix(x: Long): Long {
        var z = x + -0x61c8864680b583ebL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }
}

// ---------------------------------------------------------------------------------------------
// "Keep going" feed
// ---------------------------------------------------------------------------------------------

data class FeedCard(
    val exercise: Exercise,
    val tag: String,
    val why: String,
    val tempo: Int,
    val xp: Int,
    val explore: Boolean,
)

/**
 * Ranks what to practise after the daily goal, the way a recommendation feed ranks posts —
 * but by expected learning value instead of expected watch time:
 *
 *   v(e) = [ due: 0.3 + 1.2 (1 − R) | almost: 1 − |m − 0.6|, m ∈ [0.3, 0.8) | new: 0.8 · zpd(d) | else 0.1 ]
 *          × affinity(cat) · 0.7^skips · goalBoost · 0.4^(times today)
 *
 * Exploration: each slot k has a 10 % chance (fixed per day, h(day, k)) of showing something from
 * another category, so the feed doesn't narrow into one habit. The feed stops at 2 × the daily goal.
 */
object Feed {
    const val CAP_FACTOR = 2
    const val EXPLORE_PERCENT = 10

    fun capReached(state: CoachState, today: Long): Boolean =
        Momentum.xpOn(state, today) >= CAP_FACTOR * Momentum.goal(state)

    fun build(
        state: CoachState,
        time: PracticeTime,
        coach: Coach,
        standardTuning: Boolean,
        exclude: Set<String> = emptySet(),
        limit: Int = 3,
    ): List<FeedCard> {
        if (capReached(state, time.epochDay)) return emptyList()
        val level = coach.profile(state, time).level
        val reached = reachedPathExercises(state)
        val pool = (ExerciseCatalog.ALL + reached).distinctBy { it.id }.filter { e ->
            e.id !in exclude && coach.isUnlocked(state, e) &&
                (standardTuning || (e.category != SkillCategory.Chords && e.spec !is ExerciseSpec.ChordCheck && e.spec !is ExerciseSpec.Strum && e.spec !is ExerciseSpec.ChordLoop))
        }
        val goalBoost = { e: Exercise ->
            when (state.learner?.goal) {
                Goal.Riffs -> if (e.category == SkillCategory.Technique || e.category == SkillCategory.Scales) 1.25 else 1.0
                Goal.Songs -> if (e.category == SkillCategory.Chords) 1.25 else 1.0
                else -> 1.0
            }
        }
        val today = { e: Exercise -> state.xpLog.count { it.day == time.epochDay && it.kind == XpKind.Practice && it.ref == e.id } }

        data class Scored(val e: Exercise, val v: Double, val tag: String, val why: String)
        val scored = pool.map { e ->
            val r = state.skills[e.id]
            val (raw, tag, why) = when {
                r == null || r.sessions == 0 -> Triple(0.8 * zpd(e.difficulty, level), "New for you", "Fresh material near your level.")
                coach.retention(r, time) < Coach.REVIEW_AT ->
                    Triple(0.3 + 1.2 * (1 - coach.retention(r, time)), "Refresh", "Due for review: keep it from slipping.")
                r.mastery >= 0.3 && r.mastery < Coach.MASTERED ->
                    Triple(1 - abs(r.mastery - 0.6), "Almost there", "${(r.mastery * 100).roundToInt()} % mastered: one more push.")
                else -> Triple(0.1, "Keep it sharp", "You know this one: play it faster or cleaner.")
            }
            val pref = (state.affinity[e.category.name] ?: 1.0) * 0.7.pow(state.skips[e.id] ?: 0)
            Scored(e, raw * pref * goalBoost(e) * 0.4.pow(today(e)), tag, why)
        }.sortedByDescending { it.v }

        val out = mutableListOf<FeedCard>()
        val used = mutableSetOf<String>()
        fun card(s: Scored, explore: Boolean) = FeedCard(
            s.e,
            if (explore) "Something different" else s.tag,
            if (explore) "A change of scene keeps practice fresh." else s.why,
            state.skills[s.e.id]?.tempo ?: s.e.startTempo,
            Momentum.estimate(s.e),
            explore,
        )
        for (k in 0 until limit) {
            val top = scored.firstOrNull { it.e.id !in used } ?: break
            val explore = Math.floorMod(Momentum.mix(time.epochDay * 31 + k), 100L) < EXPLORE_PERCENT
            val pick = if (explore) {
                val others = scored.filter { it.e.id !in used && it.e.category != top.e.category }
                if (others.isEmpty()) null else others[Math.floorMod(Momentum.mix(time.epochDay * 97 + k), others.size.toLong()).toInt()]
            } else null
            val chosen = pick ?: top
            used += chosen.e.id
            out += card(chosen, pick != null)
        }
        return out
    }

    private fun zpd(difficulty: Int, level: Int) = kotlin.math.exp(-(difficulty - (level + 1.0)).pow(2) / 2)

    /** Path exercises from stages already reached (the current one included). */
    private fun reachedPathExercises(state: CoachState): List<Exercise> {
        val progress = LearningPath.progress(state)
        val current = progress.stage?.number ?: Int.MAX_VALUE
        return LearningPath.LESSONS
            .filter { (LearningPath.stageOf(it.id)?.number ?: 0) <= current || it.id in progress.doneIds }
            .mapNotNull { it.exercise }
    }
}
