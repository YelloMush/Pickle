package io.github.yellomush.pickle.dsp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NoiseGateTest {

    @Test
    fun `full-scale sine is about -3 dBFS`() {
        // RMS of a sine = peak / √2 → 20·log10(1/√2) = −3.01 dB
        assertEquals(-3.01, NoiseGate.rmsDbfs(Signals.sine(440.0, 44_100, peak = 1.0)), 0.01)
    }

    @Test
    fun `silence is floored, never -Infinity`() {
        assertEquals(NoiseGate.SILENCE_DB, NoiseGate.rmsDbfs(FloatArray(1024)))
        assertEquals(NoiseGate.SILENCE_DB, NoiseGate.rmsDbfs(FloatArray(0)))
    }

    @Test
    fun `hysteresis - opens above openDb, stays open until below closeDb`() {
        val gate = NoiseGate(openDb = -45.0, closeDb = -50.0)
        assertFalse(gate.update(-47.0)) // between thresholds while closed: stays closed
        assertTrue(gate.update(-44.0))  // crosses open threshold
        assertTrue(gate.update(-47.0))  // between thresholds while open: stays open
        assertTrue(gate.update(-50.0))  // exactly at close threshold: still open
        assertFalse(gate.update(-51.0)) // below close threshold
        assertFalse(gate.update(-46.0)) // must exceed openDb again
    }

    @Test
    fun `reset closes the gate`() {
        val gate = NoiseGate()
        gate.update(-10.0)
        gate.reset()
        assertFalse(gate.isOpen)
    }
}
