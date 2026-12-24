package io.github.yellomush.pickle.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import io.github.yellomush.pickle.coach.Coach
import io.github.yellomush.pickle.coach.CoachState
import io.github.yellomush.pickle.coach.CoachUpdate
import io.github.yellomush.pickle.coach.Exercise
import io.github.yellomush.pickle.coach.Award
import io.github.yellomush.pickle.coach.Momentum
import io.github.yellomush.pickle.coach.ReminderWindow
import io.github.yellomush.pickle.coach.LearnerProfile
import io.github.yellomush.pickle.coach.Placement
import io.github.yellomush.pickle.coach.PracticeTime
import io.github.yellomush.pickle.coach.SessionOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

/** CoachState ⇄ JSON file. Unknown keys are ignored, so older app versions can read newer files. */
object CoachStateSerializer : Serializer<CoachState> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue: CoachState = CoachState()

    override suspend fun readFrom(input: InputStream): CoachState = try {
        json.decodeFromString(CoachState.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("coach.json unreadable", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("coach.json invalid", e)
    }

    override suspend fun writeTo(t: CoachState, output: OutputStream) {
        output.write(json.encodeToString(CoachState.serializer(), t).encodeToByteArray())
    }
}

/**
 * Persists the coach's learner model. All logic lives in the pure [Coach]; this class only adds
 * the clock and atomic read-modify-write via DataStore.updateData.
 */
class CoachRepository(
    private val store: DataStore<CoachState>,
    val coach: Coach = Coach(),
    private val clock: () -> PracticeTime = ::systemTime,
) {
    val state: Flow<CoachState> = store.data

    fun now(): PracticeTime = clock()

    /** Records a session and its points in one atomic write. */
    suspend fun record(exercise: Exercise, outcome: SessionOutcome): CoachUpdate {
        var update: CoachUpdate? = null
        store.updateData { state ->
            val time = clock()
            val u = coach.record(state, exercise, outcome, time)
            val award = Momentum.awardPractice(state, u, outcome, time)
            update = u.copy(state = award.state, xp = award.events, goalReachedNow = award.goalReachedNow)
            award.state
        }
        return checkNotNull(update)
    }

    /** All strings locked in tune: tune-up points, once a day. */
    suspend fun awardTune(): Award {
        var award: Award? = null
        store.updateData { s -> Momentum.awardTune(s, clock()).also { award = it }.state }
        return checkNotNull(award)
    }

    /**
     * Opening today's session: spends streak freezes on missed days and, within ten minutes of
     * today's guitar moment, adds the on-time bonus. Writes only if something changed.
     */
    suspend fun checkIn(window: ReminderWindow?): Award {
        var award: Award? = null
        store.updateData { s -> Momentum.checkIn(s, clock(), window).also { award = it }.state }
        return checkNotNull(award)
    }

    suspend fun skip(exercise: Exercise) {
        store.updateData { coach.skip(it, exercise) }
    }

    /** Marks a read-type path lesson as done (exercise lessons complete from their scores). */
    suspend fun completeLesson(lessonId: String) {
        store.updateData { s ->
            if (lessonId in s.lessonsDone) {
                s
            } else {
                val time = clock()
                Momentum.awardLesson(s.copy(lessonsDone = s.lessonsDone + (lessonId to time.nowMs)), lessonId, time).state
            }
        }
    }

    /** Saves level-check answers and places the learner on the path. */
    suspend fun saveLevelCheck(profile: LearnerProfile) {
        store.updateData { Placement.apply(it, profile, clock()) }
    }

    /** "Skip for now": no answers, start from the beginning. Can be redone from Settings. */
    suspend fun skipLevelCheck() {
        store.updateData { it.copy(onboarded = true) }
    }

    suspend fun reset() {
        store.updateData { CoachState() }
    }

    companion object {
        fun systemTime(): PracticeTime {
            val now = java.time.LocalDateTime.now()
            return PracticeTime(System.currentTimeMillis(), now.toLocalDate().toEpochDay(), now.hour * 60 + now.minute)
        }
    }
}
