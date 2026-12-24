package io.github.yellomush.pickle.dsp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TuningAnalyzerTest {
    private val standard = Tunings.STANDARD

    @Test
    fun `auto mode measures against the closest string`() {
        val r = TuningAnalyzer.analyze(108.0, standard, TargetMode.Auto, 440.0)
        assertEquals(1, r.stringIndex)
        assertEquals(45, r.targetMidi)
        assertEquals(NoteMath.cents(108.0, 110.0), r.cents, 1e-9)
    }

    @Test
    fun `manual mode measures against the chosen string even when far off`() {
        // Low E string tuned down to D2, but the user is tuning the low E (index 0).
        val d2 = NoteMath.frequencyOf(38)
        val r = TuningAnalyzer.analyze(d2, standard, TargetMode.Manual(0), 440.0)
        assertEquals(40, r.targetMidi)
        assertEquals(-200.0, r.cents, 1e-6)
        assertEquals(38, r.detectedMidi)
    }

    @Test
    fun `manual index out of range is clamped`() {
        assertEquals(5, TuningAnalyzer.analyze(330.0, standard, TargetMode.Manual(9), 440.0).stringIndex)
    }

    @Test
    fun `cents follow A4 calibration`() {
        val r = TuningAnalyzer.analyze(110.0, standard, TargetMode.Auto, 442.0)
        assertEquals(NoteMath.cents(110.0, 110.5), r.cents, 1e-9)
    }
}

class InTuneTrackerTest {

    @Test
    fun `locks only after the hold time`() {
        val t = InTuneTracker(holdFrames = 3)
        assertFalse(t.update(2.0, "A"))
        assertFalse(t.update(1.0, "A"))
        assertTrue(t.update(0.5, "A"))
        assertTrue(t.inTune)
        assertEquals(1, t.lockCount)
    }

    @Test
    fun `passing through zero does not lock`() {
        val t = InTuneTracker(holdFrames = 3)
        listOf(-20.0, -4.0, 3.0, 15.0, 30.0).forEach { t.update(it, "A") }
        assertFalse(t.inTune)
    }

    @Test
    fun `hysteresis - stays locked between 5 and 7 cents, unlocks above 7`() {
        val t = InTuneTracker(holdFrames = 1)
        t.update(0.0, "A")
        t.update(6.5, "A")
        assertTrue(t.inTune)
        t.update(7.5, "A")
        assertFalse(t.inTune)
        t.update(6.0, "A") // between 5 and 7 but not locked: needs ≤ 5 to re-enter
        assertFalse(t.inTune)
    }

    @Test
    fun `changing target restarts the hold`() {
        val t = InTuneTracker(holdFrames = 2)
        t.update(0.0, "A")
        t.update(0.0, "D")
        assertFalse(t.inTune)
        t.update(0.0, "D")
        assertTrue(t.inTune)
    }

    @Test
    fun `lock count increments once per lock`() {
        val t = InTuneTracker(holdFrames = 1)
        repeat(10) { t.update(0.0, "A") }
        assertEquals(1, t.lockCount)
        t.update(20.0, "A")
        t.update(0.0, "A")
        assertEquals(2, t.lockCount)
    }
}

class TunerSessionTest {
    private val tuning = Tunings.STANDARD
    private fun pitched(f: Double) = PitchResult.Pitched(-20.0, f, f, 0.99)

    @Test
    fun `nothing played yet gives no reading`() {
        val s = TunerSession().update(PitchResult.Silent(-80.0), tuning, TargetMode.Auto, 440.0)
        assertNull(s.reading)
        assertFalse(s.isLive)
    }

    @Test
    fun `holding a tuned string locks, silence keeps the last note but not the lock`() {
        val session = TunerSession(InTuneTracker(holdFrames = 3))
        val snaps = List(3) { session.update(pitched(110.0), tuning, TargetMode.Auto, 440.0) }
        assertFalse(snaps[1].inTune)
        assertTrue(snaps[2].inTune)
        assertEquals(1, snaps[2].lockCount)

        val silent = session.update(PitchResult.Silent(-80.0), tuning, TargetMode.Auto, 440.0)
        assertFalse(silent.isLive)
        assertFalse(silent.inTune)
        assertEquals(45, silent.reading!!.targetMidi)
    }

    @Test
    fun `unpitched frame mid-note keeps the lock`() {
        val session = TunerSession(InTuneTracker(holdFrames = 1))
        session.update(pitched(110.0), tuning, TargetMode.Auto, 440.0)
        val s = session.update(PitchResult.Unpitched(-30.0), tuning, TargetMode.Auto, 440.0)
        assertTrue(s.isLive && s.inTune)
    }

    @Test
    fun `settings change while silent re-interprets the last pitch`() {
        val session = TunerSession()
        session.update(pitched(110.0), tuning, TargetMode.Auto, 440.0)
        session.update(PitchResult.Silent(-80.0), tuning, TargetMode.Auto, 440.0)
        val s = session.update(PitchResult.Silent(-80.0), tuning, TargetMode.Manual(0), 440.0)
        assertEquals(40, s.reading!!.targetMidi) // now measured against low E
    }
}
