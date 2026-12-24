package io.github.yellomush.pickle.dsp

/** 16-bit PCM → float in [−1, 1). Divides by 32768 so that Short.MIN_VALUE maps exactly to −1. */
fun ShortArray.toFloatSamples(length: Int = size, out: FloatArray = FloatArray(length)): FloatArray {
    require(length in 0..size && out.size >= length) { "bad length $length" }
    for (i in 0 until length) out[i] = this[i] / 32768f
    return out
}
