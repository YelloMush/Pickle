package io.github.yellomush.pickle.coach

import kotlinx.serialization.SerializationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * Checks everything in content/. If you added or changed content and this fails,
 * the message lists each problem with the file and entry it's in.
 */
class ContentTest {
    @Test
    fun `content files are valid and consistent`() {
        val problems = ContentCheck.problems()
        assertTrue(problems.isEmpty()) {
            "Problems in content/ (${problems.size}):\n" + problems.joinToString("\n") { "  • $it" }
        }
    }

    @Test
    fun `everything loads`() {
        assertTrue(SongCatalog.ALL.isNotEmpty())
        assertTrue(ExerciseCatalog.ALL.isNotEmpty())
        assertTrue(LearningPath.LESSONS.isNotEmpty())
        // Stages are numbered by their position in path.json.
        assertEquals(LearningPath.STAGES.indices.toList(), LearningPath.STAGES.map { it.number })
    }

    @Test
    fun `patterned ids and titles are filled in`() {
        val changes = ExerciseDef.Changes("Em", "Am", 30, 1).toExercise()
        assertEquals("changes_Em_Am", changes.id)
        assertEquals("Chord switch: Em ↔ Am", changes.title)
        val lesson = LessonDef.ChordLesson("Em", "Two fingers.").toLesson()
        assertEquals("learn_Em", lesson.id)
        assertEquals("check_Em", lesson.exerciseId)
    }

    @Test
    fun `a misspelled field is an error, not ignored`() {
        assertThrows<SerializationException> {
            val song: SongDef = ContentFiles.json.decodeFromString(
                """{"title":"X","artist":"Y","tuning":"standard","difficulty":1,"chords":"G","techniques":"","capoo":2}""",
            )
            song.toSong()
        }
    }

    @Test
    fun `a practice lesson naming a missing exercise says which one`() {
        val e = assertThrows<IllegalArgumentException> { LessonDef.Practice("no_such_exercise", "x", 2).toLesson() }
        assertTrue("no_such_exercise" in e.message.orEmpty())
    }
}
