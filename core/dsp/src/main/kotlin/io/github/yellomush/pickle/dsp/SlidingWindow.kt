package io.github.yellomush.pickle.dsp

/**
 * Turns an arbitrary-sized stream of sample chunks into overlapping analysis frames.
 *
 *   frame = the last [frameSize] samples, emitted every [hopSize] new samples
 *   analysis rate = fs / hopSize (44 100 / 1024 ≈ 43 Hz)
 *
 * AudioRecord.read() returns chunks of whatever size the device delivers. This class removes
 * that variability, so the detector always sees fixed-size frames at a fixed rate.
 *
 * The frame passed to the callback is an internal buffer, overwritten on the next hop.
 * Process it synchronously and do not keep a reference to it.
 */
class SlidingWindow(val frameSize: Int, val hopSize: Int) {
    init {
        require(frameSize > 0 && hopSize in 1..frameSize) { "need 0 < hopSize <= frameSize" }
    }

    private val frame = FloatArray(frameSize)
    private var hopFill = 0
    private var filled = 0

    fun push(samples: FloatArray, length: Int = samples.size, onFrame: (FloatArray) -> Unit) {
        require(length in 0..samples.size) { "length $length out of bounds" }
        var i = 0
        while (i < length) {
            // Copy straight into the tail of the frame; shift the frame once per hop, not per sample.
            val n = minOf(hopSize - hopFill, length - i)
            System.arraycopy(samples, i, frame, frameSize - hopSize + hopFill, n)
            hopFill += n
            i += n
            if (hopFill == hopSize) {
                filled = minOf(frameSize, filled + hopSize)
                if (filled == frameSize) onFrame(frame)
                // Make room for the next hop: drop the oldest hopSize samples.
                System.arraycopy(frame, hopSize, frame, 0, frameSize - hopSize)
                hopFill = 0
            }
        }
    }

    fun reset() {
        frame.fill(0f)
        hopFill = 0
        filled = 0
    }
}
