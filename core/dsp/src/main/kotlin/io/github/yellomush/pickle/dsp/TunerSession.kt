package io.github.yellomush.pickle.dsp

/** Everything the tuner screen needs from one analysis frame. */
data class TunerSnapshot(
    /** Latest reading. Kept through silence so the last note stays visible (dimmed). */
    val reading: NoteReading?,
    /** True while the reading comes from sound that is still ringing. */
    val isLive: Boolean,
    val inTune: Boolean,
    val lockCount: Int,
    val levelDb: Double,
)

/**
 * Turns the stream of [PitchResult]s into [TunerSnapshot]s for the current settings.
 * One instance per listening session; not thread-safe.
 */
class TunerSession(private val tracker: InTuneTracker = InTuneTracker()) {
    private var lastFrequency: Double? = null
    private var live = false

    fun update(result: PitchResult, tuning: Tuning, mode: TargetMode, a4: Double): TunerSnapshot {
        var reading: NoteReading? = null
        when (result) {
            is PitchResult.Silent -> {
                live = false
                tracker.clear()
            }
            // A noisy frame inside a ringing note: keep the previous state.
            is PitchResult.Unpitched -> Unit
            is PitchResult.Pitched -> {
                lastFrequency = result.frequency
                live = true
                reading = TuningAnalyzer.analyze(result.frequency, tuning, mode, a4)
                tracker.update(reading.cents, reading.targetMidi to reading.stringIndex)
            }
        }
        // Re-interpret the last pitch with the *current* settings, so changing the tuning or
        // A4 while silent updates the display immediately.
        if (reading == null) reading = lastFrequency?.let { TuningAnalyzer.analyze(it, tuning, mode, a4) }
        return TunerSnapshot(
            reading = reading,
            isLive = live,
            inTune = live && tracker.inTune,
            lockCount = tracker.lockCount,
            levelDb = result.levelDb,
        )
    }
}
