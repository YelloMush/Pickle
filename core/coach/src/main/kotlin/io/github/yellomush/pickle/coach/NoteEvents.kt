package io.github.yellomush.pickle.coach

import io.github.yellomush.pickle.dsp.NoteMath
import io.github.yellomush.pickle.dsp.PitchResult

/** A note the player started, detected from the audio stream. [frame] is the onset analysis frame. */
data class NoteEvent(val midi: Int, val cents: Double, val frame: Long)

/**
 * Turns per-frame pitch results into discrete note events ("the player just played E3").
 *
 *   new note:      nearest MIDI m̂ stays the same for ≥ [stableFrames] frames and differs from the last note
 *   repeated note: same m̂ again, but only after a re-pluck: level rises ≥ [onsetDb] above the
 *                  quietest level since the last event, or the gate closed in between
 *
 * Uses the raw (unsmoothed) YIN frequency: the tuner's smoother deliberately holds back note
 * changes for a frame or two, which would delay or merge fast notes.
 */
class NoteEventDetector(
    private val a4: Double = NoteMath.DEFAULT_A4,
    private val stableFrames: Int = 3,
    private val onsetDb: Double = 6.0,
    /** Frames after an event during which the attack's own level rise can't count as a re-pluck. */
    private val refractoryFrames: Int = 4,
) {
    private var frame = -1L
    private var candidate: Int? = null
    private var candidateCount = 0
    private var candidateCents = 0.0
    private var current: Int? = null
    private var rearmed = false
    private var rearmFrame = 0L
    private var troughDb = Double.MAX_VALUE
    private var lastEventFrame = Long.MIN_VALUE / 2

    fun process(result: PitchResult): NoteEvent? {
        frame++
        when (result) {
            is PitchResult.Silent -> {
                current = null
                candidate = null
                troughDb = result.levelDb
                return null
            }
            is PitchResult.Unpitched -> {
                candidate = null
                troughDb = minOf(troughDb, result.levelDb)
                return null
            }
            is PitchResult.Pitched -> {
                if (!rearmed && frame - lastEventFrame > refractoryFrames && result.levelDb - troughDb >= onsetDb) {
                    rearmed = true
                    rearmFrame = frame
                }
                troughDb = minOf(troughDb, result.levelDb)

                val midi = NoteMath.nearestMidi(result.rawFrequency, a4)
                val cents = NoteMath.cents(result.rawFrequency, NoteMath.frequencyOf(midi, a4))
                if (midi == candidate) candidateCount++ else {
                    candidate = midi
                    candidateCount = 1
                }
                // Latest frame only: earlier frames' windows still overlap the previous note.
                candidateCents = cents
                if (candidateCount >= stableFrames && (midi != current || rearmed)) {
                    // A re-plucked repeated note started at the level jump, not when the pitch first appeared.
                    val onset = if (midi == current) rearmFrame else frame - candidateCount + 1
                    current = midi
                    rearmed = false
                    lastEventFrame = frame
                    troughDb = Double.MAX_VALUE
                    return NoteEvent(midi, candidateCents, onset)
                }
                return null
            }
        }
    }
}

enum class Outcome { Correct, Wrong, SkippedOne }

data class Feedback(val event: NoteEvent, val outcome: Outcome, val expectedMidi: Int)

/** Summary of one practice run. */
data class PracticeResult(
    val notesExpected: Int,
    val correct: Int,
    val wrong: Int,
    val missed: Int,
    val completed: Boolean,
    /** Achieved tempo from the median gap between correct notes, or null with too few notes. */
    val achievedBpm: Double?,
    /** 1 − coefficient of variation of the gaps: 1 = perfectly even. */
    val evenness: Double?,
    val meanAbsCents: Double?,
) {
    val accuracy: Double get() = if (correct + wrong + missed == 0) 0.0 else correct.toDouble() / (correct + wrong + missed)

    /** Session score in [0, 1]: mostly accuracy, a little evenness. Incomplete runs are scaled by progress. */
    val score: Double
        get() {
            val progress = if (notesExpected == 0) 0.0 else (correct + missed).toDouble() / notesExpected
            return accuracy * (0.8 + 0.2 * (evenness ?: 1.0)) * progress.coerceAtMost(1.0)
        }
}

/**
 * Follows the player through an expected note sequence.
 *
 *   played == expected[k]        → correct, k + 1
 *   played == expected[k + 1]    → expected[k] missed, k + 2
 *   otherwise                    → wrong note, stay on k (the UI keeps showing the same target)
 *
 * [octaveLenient] accepts the right note in any octave (beginner mode).
 */
class PracticeTracker(
    val expected: List<Int>,
    private val octaveLenient: Boolean = false,
) {
    var index = 0
        private set
    private var correct = 0
    private var wrong = 0
    private var missed = 0
    private val correctOnsets = ArrayList<Long>()
    private val centsErrors = ArrayList<Double>()

    val isComplete: Boolean get() = index >= expected.size

    private fun matches(played: Int, target: Int) =
        if (octaveLenient) Math.floorMod(played - target, 12) == 0 else played == target

    fun onEvent(event: NoteEvent): Feedback? {
        if (isComplete) return null
        val target = expected[index]
        val outcome = when {
            matches(event.midi, target) -> {
                index++
                Outcome.Correct
            }
            index + 1 < expected.size && matches(event.midi, expected[index + 1]) -> {
                missed++
                index += 2
                Outcome.SkippedOne
            }
            else -> Outcome.Wrong
        }
        if (outcome == Outcome.Wrong) {
            wrong++
        } else {
            correct++
            correctOnsets += event.frame
            centsErrors += kotlin.math.abs(event.cents)
        }
        return Feedback(event, outcome, target)
    }

    /**
     * @param hopSeconds seconds per analysis frame (1024 / 44 100)
     * @param notesPerBeat 2 for eighth notes, 4 for sixteenths
     */
    fun result(hopSeconds: Double, notesPerBeat: Int): PracticeResult {
        val gaps = correctOnsets.zipWithNext { a, b -> (b - a) * hopSeconds }.filter { it > 0 }
        val (bpm, evenness) = if (gaps.size >= 2) {
            val median = gaps.sorted()[gaps.size / 2]
            val mean = gaps.average()
            val sd = kotlin.math.sqrt(gaps.sumOf { (it - mean) * (it - mean) } / gaps.size)
            (60.0 / (median * notesPerBeat)) to (1.0 - sd / mean).coerceIn(0.0, 1.0)
        } else {
            null to null
        }
        return PracticeResult(
            notesExpected = expected.size,
            correct = correct,
            wrong = wrong,
            missed = missed,
            completed = isComplete,
            achievedBpm = bpm,
            evenness = evenness,
            meanAbsCents = centsErrors.takeIf { it.isNotEmpty() }?.average(),
        )
    }
}
