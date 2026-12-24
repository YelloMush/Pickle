package io.github.yellomush.pickle.domain

import io.github.yellomush.pickle.audio.AudioCapture
import io.github.yellomush.pickle.dsp.PitchPipeline
import io.github.yellomush.pickle.dsp.PitchResult
import io.github.yellomush.pickle.dsp.SlidingWindow
import io.github.yellomush.pickle.dsp.YinPitchDetector
import io.github.yellomush.pickle.dsp.toFloatSamples
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * Microphone → [PitchResult] stream, one result per hop (≈43 per second).
 *
 *   capture.chunks()   [Dispatchers.IO]       blocking AudioRecord reads
 *        ↓ channel (flowOn boundary)
 *   PCM → float → SlidingWindow → PitchPipeline   [Dispatchers.Default]   CPU-bound DSP
 *
 * Each collection gets its own pipeline (fresh gate and smoother state), so restarting after
 * an error or backgrounding never carries stale history over.
 */
class TunerEngine(
    private val capture: AudioCapture,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    fun results(): Flow<PitchResult> = flow {
        val pipeline = PitchPipeline(YinPitchDetector(sampleRate = capture.sampleRate))
        val window = SlidingWindow(pipeline.frameSize, HOP_SIZE)
        var floats = FloatArray(0)
        val pending = ArrayList<PitchResult>(4)

        capture.chunks().collect { chunk ->
            if (floats.size < chunk.size) floats = FloatArray(chunk.size)
            chunk.toFloatSamples(chunk.size, floats)
            // push()'s callback is not a suspend lambda, so collect results first, then emit.
            window.push(floats, chunk.size) { frame -> pending += pipeline.process(frame) }
            for (result in pending) emit(result)
            pending.clear()
        }
    }.flowOn(dispatcher)

    companion object {
        const val HOP_SIZE = 1024
    }
}
