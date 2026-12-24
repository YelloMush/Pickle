package io.github.yellomush.pickle.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * [AudioCapture] backed by [AudioRecord]: mono, 44.1 kHz, 16-bit PCM.
 *
 * Lifecycle is tied to flow collection: the `finally` block releases the microphone whenever
 * the collector goes away (app backgrounded, screen left, error), so the mic can't leak.
 */
class AudioRecordCapture(private val context: Context) : AudioCapture {

    override val sampleRate: Int = 44_100

    @SuppressLint("MissingPermission") // checked explicitly below; failure maps to PermissionMissing
    override fun chunks(): Flow<ShortArray> = flow {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            throw MicrophoneException(MicrophoneException.Reason.PermissionMissing, "RECORD_AUDIO not granted")
        }

        val minBytes = AudioRecord.getMinBufferSize(sampleRate, CHANNEL, ENCODING)
        if (minBytes <= 0) {
            throw MicrophoneException(MicrophoneException.Reason.InitFailed, "getMinBufferSize returned $minBytes")
        }
        // Internal ring buffer: several chunks deep, so a brief GC pause doesn't drop audio.
        val bufferBytes = maxOf(minBytes, CHUNK_SAMPLES * BYTES_PER_SAMPLE * 4)

        val record = try {
            AudioRecord(audioSource(), sampleRate, CHANNEL, ENCODING, bufferBytes)
        } catch (e: IllegalArgumentException) {
            throw MicrophoneException(MicrophoneException.Reason.InitFailed, "AudioRecord rejected the format", e)
        } catch (e: SecurityException) {
            throw MicrophoneException(MicrophoneException.Reason.PermissionMissing, "permission revoked", e)
        }

        try {
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                throw MicrophoneException(MicrophoneException.Reason.InitFailed, "AudioRecord not initialised")
            }
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw MicrophoneException(MicrophoneException.Reason.InUse, "recording did not start")
            }
            val buffer = ShortArray(CHUNK_SAMPLES)
            while (true) {
                currentCoroutineContext().ensureActive() // read() blocks ~23 ms, so cancellation is prompt
                val read = record.read(buffer, 0, buffer.size)
                when {
                    read > 0 -> emit(buffer.copyOf(read)) // copy: downstream runs on another thread
                    read == 0 -> Unit
                    else -> throw MicrophoneException(
                        MicrophoneException.Reason.ReadFailed, "AudioRecord.read returned $read",
                    )
                }
            }
        } finally {
            if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                try {
                    record.stop()
                } catch (_: IllegalStateException) {
                    // Already stopped by the system; release() below is what matters.
                }
            }
            record.release()
        }
    }.flowOn(Dispatchers.IO) // AudioRecord.read() is blocking I/O

    /**
     * UNPROCESSED skips the platform's automatic gain control, noise suppression and echo
     * cancellation, all of which distort a sustained guitar note. Fall back to VOICE_RECOGNITION,
     * which on most devices is also tuned for minimal processing.
     */
    private fun audioSource(): Int {
        val audioManager = context.getSystemService(AudioManager::class.java)
        val unprocessed = audioManager
            ?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED)
            .toBoolean()
        return if (unprocessed) MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.VOICE_RECOGNITION
    }

    private companion object {
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        const val BYTES_PER_SAMPLE = 2
        const val CHUNK_SAMPLES = 1024
    }
}
