package io.github.yellomush.pickle.dsp

import kotlin.math.abs

/**
 * Decides when a string counts as "in tune", with hysteresis and a hold time:
 *
 *   lock   when |c| ≤ [enterCents] for [holdFrames] consecutive frames
 *   unlock when |c| > [exitCents]
 *
 * Without the hold time, the needle crossing zero on its way past would trigger "in tune".
 * Without the wider exit band, a string sitting at ±5 cents would flicker and buzz repeatedly.
 * Time is counted in analysis frames (one per hop), not wall-clock time, so the class is
 * deterministic and trivially testable.
 */
class InTuneTracker(
    val enterCents: Double = NoteMath.IN_TUNE_CENTS,
    val exitCents: Double = 7.0,
    val holdFrames: Int = 11, // 11 × 1024 / 44 100 ≈ 255 ms
) {
    init {
        require(exitCents >= enterCents) { "exitCents must be >= enterCents" }
        require(holdFrames >= 1) { "holdFrames must be >= 1" }
    }

    var inTune: Boolean = false
        private set

    /** Increments on every new lock; the UI fires haptics when it changes. */
    var lockCount: Int = 0
        private set

    private var framesInBand = 0
    private var target: Any? = null

    /**
     * Feeds one reading. [targetKey] identifies the target note: switching strings restarts
     * the hold. Returns true on the frame where a new lock happens.
     */
    fun update(cents: Double, targetKey: Any): Boolean {
        if (targetKey != target) {
            clear()
            target = targetKey
        }
        val deviation = abs(cents)
        if (inTune) {
            if (deviation > exitCents) {
                inTune = false
                framesInBand = 0
            }
            return false
        }
        if (deviation <= enterCents) {
            framesInBand++
            if (framesInBand >= holdFrames) {
                inTune = true
                lockCount++
                return true
            }
        } else {
            framesInBand = 0
        }
        return false
    }

    /** Silence or target change: drop the lock (lockCount is kept so the UI can tell locks apart). */
    fun clear() {
        inTune = false
        framesInBand = 0
        target = null
    }
}
