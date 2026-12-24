package io.github.yellomush.pickle.coach

import io.github.yellomush.pickle.theory.Chord
import io.github.yellomush.pickle.theory.ChordShapes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PathTest {
    private val coach = Coach()
    private val day = 20_000L
    private val time = PracticeTime(day * 86_400_000L, day)
    private val standard = listOf(40, 45, 50, 55, 59, 64)

    @Test
    fun `every path lesson is well formed`() {
        val ids = LearningPath.LESSONS.map { it.id }
        assertEquals(ids.size, ids.toSet().size, "duplicate lesson ids")
        LearningPath.LESSONS.forEach { l ->
            when (l.kind) {
                LessonKind.Practice -> assertNotNull(l.exercise, l.id)
                LessonKind.ChordLearn -> {
                    assertNotNull(l.chord, l.id)
                    assertTrue(ChordShapes.isOpenChord(Chord.parse(l.chord!!)), "${l.id} needs an open shape")
                    assertNotNull(l.exercise, l.id)
                }
                LessonKind.Read, LessonKind.Tune -> assertTrue(l.steps.isNotEmpty(), l.id)
            }
            assertTrue(l.minutes in 1..6, l.id)
        }
        // Chords are taught before they're used.
        val taught = mutableSetOf<String>()
        LearningPath.LESSONS.forEach { l ->
            l.chord?.takeIf { l.kind == LessonKind.ChordLearn }?.let { taught += it }
            val used = l.exercise?.let(ExerciseCatalog::chordsOf)?.map { it.name }.orEmpty()
            assertTrue(taught.containsAll(used), "${l.id} uses ${used - taught} before teaching it")
        }
    }

    @Test
    fun `fresh learner starts at the very first lesson`() {
        val p = LearningPath.progress(CoachState())
        assertEquals(0, p.stage?.number)
        assertEquals("welcome", p.next?.id)
        assertEquals(LessonStatus.Next, p.status(LearningPath.lesson("welcome")!!))
        assertEquals(LessonStatus.Locked, p.status(LearningPath.lesson("learn_Em")!!))
    }

    @Test
    fun `practice lessons complete from the learner model`() {
        var state = CoachState(lessonsDone = LearningPath.STAGES[0].lessons.associate { it.id to 0L })
        assertEquals("learn_Em", LearningPath.progress(state).next?.id)

        // A clean mic check passes the chord lesson.
        val check = ExerciseCatalog.byId("check_Em")!!
        state = coach.record(state, check, SessionOutcome.Listened(PracticeResult(6, 6, 0, 0, true, 50.0, 0.9, 8.0)), time).state
        assertEquals("do_strum_downs_em", LearningPath.progress(state).next?.id)

        // 15 of 30 changes isn't enough; 21 is.
        val changes = ExerciseCatalog.byId("changes_Em_Am")!!
        state = coach.record(state, changes, SessionOutcome.ChordChanges(15), time).state
        assertFalse(LearningPath.isDone(state, LearningPath.lesson("do_changes_Em_Am")!!))
        state = coach.record(state, changes, SessionOutcome.ChordChanges(21), time).state
        assertTrue(LearningPath.isDone(state, LearningPath.lesson("do_changes_Em_Am")!!))
    }

    @Test
    fun `chord check plays the fretted chord string by string`() {
        val notes = ExerciseNotes.chordNotes(Chord.parse("C"), standard)
        assertEquals(listOf(48, 52, 55, 60, 64), notes.map { it.midi }) // C E G C E, string 6 muted
        assertEquals(listOf(3, 2, 0, 1, 0), notes.map { it.finger })
        assertEquals(listOf(1, 3, 5, 1, 3), notes.map { it.degree?.number })
    }

    @Test
    fun `brand new player is placed at stage 0`() {
        val s = Placement.apply(CoachState(), LearnerProfile(), time)
        assertTrue(s.onboarded)
        assertEquals("welcome", LearningPath.progress(s).next?.id)
    }

    @Test
    fun `some chords and slow changes skip what is already known`() {
        val p = LearnerProfile(
            experience = Experience.Weeks, knownChords = listOf("Em", "Am"), changes = ChangeSkill.Slowly, readsCharts = true,
        )
        val s = Placement.apply(CoachState(), p, time)
        val progress = LearningPath.progress(s)
        // Basics known except tuning; Em/Am and their changes are done, the play-along isn't (not in time yet).
        assertEquals("tune", progress.next?.id)
        listOf("learn_Em", "learn_Am", "do_changes_Em_Am", "do_strum_downs", "chart").forEach { assertTrue(it in progress.doneIds, it) }
        assertFalse("do_loop_em_am" in progress.doneIds)
    }

    @Test
    fun `experienced player who knows every beginner chord skips the path`() {
        val p = LearnerProfile(Experience.Years, Placement.BEGINNER_CHORDS, ChangeSkill.InTime, readsCharts = true)
        val s = Placement.apply(CoachState(), p, time)
        assertTrue(LearningPath.progress(s).complete)
        // Seeded skills raise the coach's level estimate too.
        assertTrue(coach.profile(s, time).level >= 1)
    }

    @Test
    fun `redoing the level check never lowers progress`() {
        val strong = Placement.apply(CoachState(), LearnerProfile(Experience.Months, listOf("G", "C", "D"), ChangeSkill.InTime), time)
        val again = Placement.apply(strong, LearnerProfile(), time)
        assertEquals(strong.skills["check_G"]?.mastery, again.skills["check_G"]?.mastery)
        assertTrue("tune" in again.lessonsDone)
    }

    @Test
    fun `routine fits the daily time and always starts with tuning and the new lesson`() {
        val base = Placement.apply(CoachState(), LearnerProfile(Experience.Months, listOf("Em", "Am", "D", "A"), ChangeSkill.Slowly), time)
        for (minutes in listOf(5, 10, 20, 30)) {
            val state = base.copy(learner = base.learner!!.copy(minutesPerDay = minutes))
            val items = DailyRoutine.build(state, time, coach, standardTuning = true)
            assertEquals(RoutineAction.Tune, items[0].action)
            assertTrue(items[1].action is RoutineAction.OpenLesson, "minutes=$minutes")
            val total = items.sumOf { it.minutes }
            assertTrue(total <= maxOf(minutes, items.take(2).sumOf { it.minutes }), "minutes=$minutes total=$total")
            assertEquals(items.size, items.map { it.key }.toSet().size)
        }
        val long = DailyRoutine.build(base.copy(learner = base.learner!!.copy(minutesPerDay = 30)), time, coach, true)
        assertTrue(long.any { it.label == "Chord switching" }, long.toString())
    }

    @Test
    fun `after the path the routine is the coach's plan`() {
        val s = Placement.apply(CoachState(), LearnerProfile(Experience.Years, Placement.BEGINNER_CHORDS, ChangeSkill.InTime, minutesPerDay = 20), time)
        val items = DailyRoutine.build(s, time, coach, standardTuning = true)
        assertEquals(RoutineAction.Tune, items[0].action)
        assertTrue(items.drop(1).all { it.recommendation != null })
        assertTrue(items.size >= 3)
    }

    @Test
    fun `tips follow the answers`() {
        assertTrue(Placement.tips(LearnerProfile(guitar = GuitarType.Electric)).any { "amp" in it })
        assertTrue(Placement.tips(LearnerProfile(experience = Experience.Years, minutesPerDay = 20, goal = Goal.Songs)).isEmpty())
    }
}
