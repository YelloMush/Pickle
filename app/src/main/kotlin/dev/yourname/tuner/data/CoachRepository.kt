package dev.yourname.tuner.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import dev.yourname.tuner.coach.Coach
import dev.yourname.tuner.coach.CoachState
import dev.yourname.tuner.coach.CoachUpdate
import dev.yourname.tuner.coach.Exercise
import dev.yourname.tuner.coach.LearnerProfile
import dev.yourname.tuner.coach.Placement
import dev.yourname.tuner.coach.PracticeTime
import dev.yourname.tuner.coach.SessionOutcome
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

    suspend fun record(exercise: Exercise, outcome: SessionOutcome): CoachUpdate {
        var update: CoachUpdate? = null
        store.updateData { state -> coach.record(state, exercise, outcome, clock()).also { update = it }.state }
        return checkNotNull(update)
    }

    suspend fun skip(exercise: Exercise) {
        store.updateData { coach.skip(it, exercise) }
    }

    /** Marks a read-type path lesson as done (exercise lessons complete from their scores). */
    suspend fun completeLesson(lessonId: String) {
        store.updateData { s ->
            if (lessonId in s.lessonsDone) s else s.copy(lessonsDone = s.lessonsDone + (lessonId to clock().nowMs))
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
        fun systemTime() = PracticeTime(System.currentTimeMillis(), LocalDate.now().toEpochDay())
    }
}
