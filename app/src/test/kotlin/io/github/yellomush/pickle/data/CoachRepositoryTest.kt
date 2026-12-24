package io.github.yellomush.pickle.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import io.github.yellomush.pickle.coach.ChangeSkill
import io.github.yellomush.pickle.coach.CoachState
import io.github.yellomush.pickle.coach.Experience
import io.github.yellomush.pickle.coach.GuitarType
import io.github.yellomush.pickle.coach.LearnerProfile
import io.github.yellomush.pickle.coach.ExerciseCatalog
import io.github.yellomush.pickle.coach.PracticeTime
import io.github.yellomush.pickle.coach.Rating
import io.github.yellomush.pickle.coach.Momentum
import io.github.yellomush.pickle.coach.XpKind
import io.github.yellomush.pickle.coach.SessionOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class CoachRepositoryTest {

    /** In-memory DataStore: same contract (atomic transform), no files. */
    private class MemoryStore(initial: CoachState = CoachState()) : DataStore<CoachState> {
        private val flow = MutableStateFlow(initial)
        override val data: Flow<CoachState> = flow
        override suspend fun updateData(transform: suspend (t: CoachState) -> CoachState): CoachState =
            transform(flow.value).also { flow.value = it }
    }

    private val day0 = PracticeTime(nowMs = 1_700_000_000_000, epochDay = 19_675)

    @Test
    fun `state survives a JSON round trip`() = runTest {
        val repo = CoachRepository(MemoryStore(), clock = { day0 })
        val exercise = ExerciseCatalog.byId("changes_Em_Am")!!
        repo.record(exercise, SessionOutcome.ChordChanges(24))
        repo.record(ExerciseCatalog.byId("prog_I-IV-V-I_G")!!, SessionOutcome.SelfRated(Rating.Clean))
        repo.skip(ExerciseCatalog.byId("spider_1234_f5")!!)
        repo.saveLevelCheck(LearnerProfile(Experience.Weeks, listOf("Em"), ChangeSkill.Slowly, guitar = GuitarType.Electric))
        repo.completeLesson("tune")
        val state = repo.state.first()
        assertTrue(state.onboarded && "tune" in state.lessonsDone && state.learner?.guitar == GuitarType.Electric)

        val bytes = ByteArrayOutputStream().also { CoachStateSerializer.writeTo(state, it) }.toByteArray()
        val back = CoachStateSerializer.readFrom(ByteArrayInputStream(bytes))

        assertEquals(state, back)
    }

    @Test
    fun `corrupt file is reported as CorruptionException so the handler can reset it`() = runTest {
        assertThrows<CorruptionException> {
            CoachStateSerializer.readFrom(ByteArrayInputStream("{\"skills\": 42".toByteArray()))
        }
    }

    @Test
    fun `unknown keys from a newer app version are ignored`() = runTest {
        val json = """{"skills":{},"futureField":true,"practiceDays":[19675]}"""
        val state = CoachStateSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
        assertEquals(listOf(19_675L), state.practiceDays)
    }

    @Test
    fun `record returns the update and persists it`() = runTest {
        val repo = CoachRepository(MemoryStore(), clock = { day0 })
        val exercise = ExerciseCatalog.byId("changes_Em_Am")!!
        val update = repo.record(exercise, SessionOutcome.ChordChanges(30))

        assertTrue(update.masteryAfter > update.masteryBefore)
        assertEquals(update.state, repo.state.first())
        assertEquals(1, repo.state.first().skills.getValue(exercise.id).sessions)

        repo.reset()
        assertEquals(CoachState(), repo.state.first())
    }

    @Test
    fun `sessions, lessons and tune-ups earn points that are saved with the state`() = runTest {
        val repo = CoachRepository(MemoryStore(), clock = { day0 })
        val update = repo.record(ExerciseCatalog.byId("changes_Em_Am")!!, SessionOutcome.ChordChanges(30))
        assertTrue(update.xp.any { it.kind == XpKind.Practice && it.points > 0 })
        repo.completeLesson("basics_parts")
        repo.completeLesson("basics_parts") // twice: points once
        assertEquals(Momentum.TUNE_XP, repo.awardTune().events.single().points)
        assertTrue(repo.awardTune().events.isEmpty())

        val state = repo.state.first()
        assertEquals(update.xp.sumOf { it.points } + Momentum.LESSON_XP + Momentum.TUNE_XP, Momentum.xpOn(state, day0.epochDay))
        assertEquals(update.state.xpLog, update.xp) // the update carries the saved state

        val bytes = ByteArrayOutputStream().also { CoachStateSerializer.writeTo(state, it) }.toByteArray()
        assertEquals(state, CoachStateSerializer.readFrom(ByteArrayInputStream(bytes)))
    }

    @Test
    fun `check-in is a no-op without a reminder`() = runTest {
        val repo = CoachRepository(MemoryStore(), clock = { day0 })
        assertTrue(repo.checkIn(null).events.isEmpty())
        assertEquals(CoachState(), repo.state.first())
    }
}
