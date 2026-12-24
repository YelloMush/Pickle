package io.github.yellomush.pickle.audio

import kotlinx.coroutines.flow.Flow

/**
 * Source of raw mono PCM audio. Abstracted so the engine can be unit-tested with synthetic
 * signals instead of a real microphone.
 */
interface AudioCapture {
    val sampleRate: Int

    /**
     * Cold flow of 16-bit PCM chunks. The microphone is opened when collection starts and released
     * when collection stops (cancelled or failed). Fails with [MicrophoneException].
     */
    fun chunks(): Flow<ShortArray>
}

class MicrophoneException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    enum class Reason {
        /** RECORD_AUDIO not granted (e.g. revoked while the app was running). */
        PermissionMissing,

        /** AudioRecord could not be created: unsupported format or no microphone. */
        InitFailed,

        /** Started but not recording: usually another app holds the microphone. */
        InUse,

        /** read() returned an error code mid-stream. */
        ReadFailed,
    }
}
