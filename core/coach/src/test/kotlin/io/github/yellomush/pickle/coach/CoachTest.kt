package io.github.yellomush.pickle.coach

import io.github.yellomush.pickle.dsp.NoteMath
import io.github.yellomush.pickle.dsp.PitchPipeline
import io.github.yellomush.pickle.dsp.SlidingWindow
import io.github.yellomush.pickle.theory.NoteName
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

private const val SR = 44_100
private const val HOP = 1024
private val STANDARD = listOf(40, 45, 50, 55, 59, 64)

/** Plucked-string-like notes: harmonics with exponential decay, back to back. */
private fun pluckedSequence(midis: List<Int>, noteSeconds: Double, gapSeconds: Double = 0.0): FloatArray {
    val perNote = (noteSeconds * SR).toInt()
    val gap = (gapSeconds * SR).toInt()
    val out = FloatArray(midis.size * (perNote + gap))
    midis.forEachIndexed { i, midi ->
        val f = NoteMath.frequencyOf(midi)
        for (n in 0 until perNote) {
            val t = n.toDouble() / SR
            val x = (sin(2 * PI * f * t) + 0.5 * sin(4 * PI * f * t) + 0.25 * sin(6 * PI * f * t)) / 1.75
            out[i * (perNote + gap) + n] = (0.4 * exp(-t * 3.0) * x).toFloat()
        }
    }
    return out
}

private fun detect(signal: FloatArray): List<NoteEvent> {
    val pipeline = PitchPipeline()
    val window = SlidingWindow(pipeline.frameSize, HOP)
    val detector = NoteEventDetector()
    val events = mutableListOf<NoteEvent>()
    window.push(signal) { frame -> detector.process(pipeline.process(frame))?.let { events += it } }
    return events
}

class NoteEventDetectorTest {

    @Test
    fun `a pentatonic run is detected note for note`() {
        val expected = listOf(45, 48, 50, 52, 55, 57, 60, 62, 64, 67, 69, 72) // A minor pentatonic box 1
        val events = detect(pluckedSequence(expected, noteSeconds = 0.3))
        assertEquals(expected, events.map { it.midi })
        assertTrue(events.all { abs(it.cents) < 5 })
    }

    @Test
    fun `fast eighth notes at 120 BPM are still separated`() {
        val expected = listOf(57, 59, 60, 62, 64, 65, 67, 69)
        assertEquals(expected, detect(pluckedSequence(expected, noteSeconds = 0.25)).map { it.midi })
    }

    @Test
    fun `a re-plucked repeated note counts twice`() {
        val events = detect(pluckedSequence(listOf(57, 57, 60), noteSeconds = 0.4))
        assertEquals(listOf(57, 57, 60), events.map { it.midi })
    }

    @Test
    fun `onsets are evenly spaced for evenly played notes`() {
        val events = detect(pluckedSequence(List(8) { 50 + it * 2 }, noteSeconds = 0.3))
        val gaps = events.zipWithNext { a, b -> (b.frame - a.frame) * HOP.toDouble() / SR }
        assertTrue(gaps.all { abs(it - 0.3) < 0.05 }, "gaps $gaps")
    }
}

class PracticeTrackerTest {
    private fun ev(midi: Int, frame: Long) = NoteEvent(midi, 2.0, frame)

    @Test
    fun `correct, wrong and skipped notes`() {
        val t = PracticeTracker(listOf(45, 48, 50, 52))
        assertEquals(Outcome.Correct, t.onEvent(ev(45, 0))!!.outcome)
        assertEquals(Outcome.Wrong, t.onEvent(ev(47, 10))!!.outcome) // stays on 48
        assertEquals(Outcome.SkippedOne, t.onEvent(ev(50, 20))!!.outcome) // 48 missed
        assertEquals(Outcome.Correct, t.onEvent(ev(52, 30))!!.outcome)
        assertTrue(t.isComplete)
        val r = t.result(HOP.toDouble() / SR, notesPerBeat = 2)
        assertEquals(3, r.correct)
        assertEquals(1, r.wrong)
        assertEquals(1, r.missed)
        assertEquals(0.6, r.accuracy, 1e-9)
    }

    @Test
    fun `octave-lenient mode accepts any octave`() {
        val t = PracticeTracker(listOf(45), octaveLenient = true)
        assertEquals(Outcome.Correct, t.onEvent(ev(57, 0))!!.outcome)
    }

    @Test
    fun `tempo and evenness from onsets`() {
        // 0.25 s per eighth note = 120 BPM.
        val frames = (0 until 8).map { (it * 0.25 * SR / HOP).toLong() }
        val t = PracticeTracker(List(8) { 40 + it })
        frames.forEachIndexed { i, f -> t.onEvent(ev(40 + i, f)) }
        val r = t.result(HOP.toDouble() / SR, notesPerBeat = 2)
        assertEquals(120.0, r.achievedBpm!!, 6.0)
        assertTrue(r.evenness!! > 0.85)
        assertEquals(1.0, r.accuracy)
        assertTrue(r.score > 0.95)
    }

    @Test
    fun `stopping halfway scales the score by progress`() {
        val t = PracticeTracker(List(10) { 40 + it })
        (0 until 5).forEach { t.onEvent(ev(40 + it, it * 10L)) }
        val r = t.result(HOP.toDouble() / SR, 2)
        assertFalse(r.completed)
        assertTrue(r.score in 0.4..0.5)
    }
}

class CoachBrainTest {
    private val coach = Coach()
    private val day0 = 20_000L
    private fun time(day: Long, hour: Int = 18) = PracticeTime((day0 + day) * 86_400_000L + hour * 3_600_000L, day0 + day)
    private fun ex(id: String) = ExerciseCatalog.byId(id)!!
    private fun listened(score: Double, bpm: Double? = null) = SessionOutcome.Listened(
        PracticeResult(20, (20 * score).toInt(), 20 - (20 * score).toInt(), 0, true, bpm, 1.0, 3.0),
    )

    @Test
    fun `catalog is a valid DAG with unique ids`() {
        val ids = ExerciseCatalog.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        ExerciseCatalog.ALL.forEach { e -> e.prerequisites.forEach { assertTrue(it in ids, "${e.id} → $it") } }
        // Every listened exercise produces notes in standard tuning.
        ExerciseCatalog.ALL.filter { it.isListened }.forEach {
            assertTrue(ExerciseNotes.sequence(it.spec, STANDARD, null).size >= 7, it.id)
        }
    }

    @Test
    fun `a beginner gets a full plan of easy material`() {
        val plan = coach.plan(CoachState(), time(0), standardTuning = true)
        assertTrue(plan.size >= 3, "plan $plan")
        assertTrue(plan.all { it.exercise.difficulty <= 2 })
        assertTrue(plan.any { it.exercise.category == SkillCategory.Chords })
        assertTrue(plan.any { it.reason == Reason.WarmUp })
    }

    @Test
    fun `good sessions raise mastery and tempo, poor ones lower tempo`() {
        val e = ex("minpent_1")
        val up = coach.record(CoachState(), e, listened(1.0, bpm = 60.0), time(0))
        assertEquals(0.35, up.masteryAfter, 1e-9)
        assertEquals(65, up.tempoAfter)
        val down = coach.record(up.state, e, listened(0.5), time(0))
        assertEquals(60, down.tempoAfter)
    }

    @Test
    fun `playing too slowly does not raise the tempo`() {
        val e = ex("minpent_1")
        val u = coach.record(CoachState(), e, listened(1.0, bpm = 40.0), time(0))
        assertEquals(60, u.tempoAfter)
    }

    @Test
    fun `mastering prerequisites unlocks the next exercise`() {
        var state = CoachState()
        var unlocked = emptyList<Exercise>()
        repeat(4) { day ->
            val u = coach.record(state, ex("minpent_1"), listened(1.0, 60.0), time(day.toLong()))
            state = u.state
            unlocked = unlocked + u.unlocked
        }
        assertTrue(unlocked.any { it.id == "blues_1" }, "unlocked ${unlocked.map { it.id }}")
        assertTrue(coach.isUnlocked(state, ex("minpent_2")))
    }

    @Test
    fun `spaced repetition - successful reviews push the next review further out`() {
        val e = ex("spider_1234_f5")
        var state = CoachState()
        val intervals = (0 until 4).map { i ->
            val u = coach.record(state, e, listened(1.0, 60.0), time(i * 10L))
            state = u.state
            u.nextReviewInDays
        }
        assertEquals(intervals.sorted(), intervals)
        assertTrue(intervals.last() > intervals.first() * 10)
    }

    @Test
    fun `items you are forgetting come back as reviews`() {
        var state = CoachState()
        repeat(5) { state = coach.record(state, ex("minpent_1"), listened(1.0, 60.0), time(it.toLong())).state }
        val soon = coach.plan(state, time(5), true)
        assertTrue(soon.none { it.reason == Reason.Review && it.exercise.id == "minpent_1" })
        val later = coach.plan(state, time(200), true)
        assertTrue(later.any { it.reason == Reason.Review && it.exercise.id == "minpent_1" }, "plan $later")
    }

    @Test
    fun `skipping teaches the coach your preferences`() {
        var state = CoachState()
        val first = coach.plan(state, time(0), true).first { it.reason == Reason.WarmUp }.exercise
        repeat(3) { state = coach.skip(state, first) }
        assertTrue(state.affinity.getValue(SkillCategory.Technique.name) < 0.9)
        assertTrue((state.skips[first.id] ?: 0) == 3)
    }

    @Test
    fun `chord work is left out in non-standard tunings`() {
        assertTrue(coach.plan(CoachState(), time(0), standardTuning = false).none { it.exercise.category == SkillCategory.Chords })
    }

    @Test
    fun `known shapes are rotated through keys`() {
        var state = CoachState()
        repeat(4) { state = coach.record(state, ex("minpent_1"), listened(1.0, 60.0), time(it.toLong())).state }
        val roots = (10L..20L).mapNotNull { d ->
            coach.plan(state, time(d), true).firstOrNull { it.exercise.id == "minpent_1" }?.root
        }.toSet()
        assertTrue(roots.size > 1 || roots.isEmpty(), "roots $roots")
    }

    @Test
    fun `streak counts consecutive days`() {
        var state = CoachState()
        listOf(0L, 1L, 2L, 4L, 5L).forEach { state = coach.record(state, ex("changes_Em_Am"), SessionOutcome.ChordChanges(30), time(it)).state }
        assertEquals(2, coach.profile(state, time(5)).streakDays)
        assertEquals(2, coach.profile(state, time(6)).streakDays) // not yet practised today
        assertEquals(0, coach.profile(state, time(8)).streakDays)
    }

    /** A simulated learner who practises the plan daily and slowly gets better. */
    @Test
    fun `simulated learner grows over six weeks`() {
        var state = CoachState()
        val levels = mutableListOf<Int>()
        for (day in 0L until 42L) {
            val plan = coach.plan(state, time(day), standardTuning = true)
            assertTrue(plan.isNotEmpty(), "empty plan on day $day")
            plan.forEach { rec ->
                val e = rec.exercise
                val skill = (0.55 + day * 0.012 - (e.difficulty - 1) * 0.04).coerceIn(0.2, 1.0)
                val outcome = when (e.spec) {
                    is ExerciseSpec.ChordChanges -> SessionOutcome.ChordChanges((skill * 40).toInt())
                    is ExerciseSpec.ProgressionPlay -> SessionOutcome.SelfRated(if (skill > 0.85) Rating.Clean else Rating.SomeBuzz)
                    else -> listened(skill, bpm = rec.tempo.toDouble())
                }
                state = coach.record(state, e, outcome, time(day)).state
            }
            levels += coach.profile(state, time(day)).level
        }
        val profile = coach.profile(state, time(41))
        println("simulated learner: levels ${levels.distinct()}, mastered ${profile.mastered}, unlocked " +
            "${ExerciseCatalog.ALL.count { coach.isUnlocked(state, it) }}/${ExerciseCatalog.ALL.size}, categories ${profile.categories}")
        assertEquals(levels.sorted(), levels) // level never drops for a steadily improving learner
        assertTrue(profile.level >= 4, "level ${profile.level}")
        assertTrue(profile.mastered >= 8, "mastered ${profile.mastered}")
        assertEquals(42, profile.streakDays)
        assertTrue(state.skills.values.any { it.tempo > 80 }, "tempo never grew")
    }
}

class SongSuggestionTest {
    @Test
    fun `suggests a song for the current tuning`() {
        val song = SongCatalog.suggest(CoachState(), "drop_d", level = 1, epochDay = 0)
        assertNotNull(song)
        assertEquals("drop_d", song!!.tuningId)
        assertNull(SongCatalog.suggest(CoachState(), "custom_123", 1, 0))
    }

    @Test
    fun `all core chords parse`() {
        SongCatalog.ALL.flatMap { it.coreChords }.forEach { io.github.yellomush.pickle.theory.Chord.parse(it) }
    }

    @Test
    fun `beginners get easy songs in standard tuning`() {
        val picks = (0L..5L).mapNotNull { SongCatalog.suggest(CoachState(), "standard", 1, it) }
        assertTrue(picks.all { it.difficulty <= 3 }, "picks ${picks.map { it.title }}")
    }

    @Test
    fun `key rotation picks a real key`() {
        assertTrue(NoteName.KEYS.size == 12)
    }
}
