package io.github.yellomush.pickle.domain

import io.github.yellomush.pickle.audio.AudioCapture
import io.github.yellomush.pickle.audio.MicrophoneException
import io.github.yellomush.pickle.dsp.NoteMath
import io.github.yellomush.pickle.dsp.PitchResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Fake microphone: plays a pre-computed signal in device-like chunks, then optionally fails. */
private class FakeCapture(
    private val signal: ShortArray,
    private val chunk: Int = 960,
    private val failAtEnd: Boolean = false,
) : AudioCapture {
    override val sampleRate = 44_100
    var released = false

    override fun chunks(): Flow<ShortArray> = flow {
        try {
            var i = 0
            while (i < signal.size) {
                val n = minOf(chunk, signal.size - i)
                emit(signal.copyOfRange(i, i + n))
                i += n
            }
            if (failAtEnd) throw MicrophoneException(MicrophoneException.Reason.ReadFailed, "unplugged")
        } finally {
            released = true
        }
    }
}

class TunerEngineTest {

    private fun pcmTone(hz: Double, seconds: Double, amplitude: Double = 0.3): ShortArray {
        val n = (44_100 * seconds).toInt()
        return ShortArray(n) { i ->
            val t = i / 44_100.0
            val x = amplitude * (sin(2 * PI * hz * t) + 0.5 * sin(4 * PI * hz * t)) / 1.5
            (x * 32767).toInt().toShort()
        }
    }

    @Test
    fun `16-bit mic stream is analysed end to end`() = runTest {
        val a2 = NoteMath.frequencyOf(45)
        val engine = TunerEngine(FakeCapture(pcmTone(a2, 1.0)), StandardTestDispatcher(testScheduler))
        val results = engine.results().toList()

        // (44100 − 2784) / 1024 + 1 ≈ 41 frames per second of audio
        assertTrue(results.size in 39..42, "got ${results.size} results")
        val pitched = results.filterIsInstance<PitchResult.Pitched>()
        assertEquals(results.size, pitched.size)
        assertTrue(pitched.all { abs(NoteMath.cents(it.frequency, a2)) <= 1.0 })
    }

    @Test
    fun `silence is reported as Silent`() = runTest {
        val engine = TunerEngine(FakeCapture(ShortArray(44_100)), StandardTestDispatcher(testScheduler))
        assertTrue(engine.results().toList().all { it is PitchResult.Silent })
    }

    @Test
    fun `capture failure propagates and the mic is released`() = runTest {
        val capture = FakeCapture(pcmTone(110.0, 0.2), failAtEnd = true)
        val engine = TunerEngine(capture, StandardTestDispatcher(testScheduler))
        val e = assertThrows<MicrophoneException> { engine.results().toList() }
        assertEquals(MicrophoneException.Reason.ReadFailed, e.reason)
        assertTrue(capture.released)
    }
}
