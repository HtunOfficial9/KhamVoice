package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

private const val TAG = "VoiceRecorder"
private const val SAMPLE_RATE = 16000
private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT

class VoiceRecorder {
    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private var pcmBuffer = ByteArrayOutputStream()
    private val bufferLock = Any()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope): Boolean {
        if (_isRecording.value) return true

        val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (minBuffer == AudioRecord.ERROR || minBuffer == AudioRecord.ERROR_BAD_VALUE) {
            Log.e(TAG, "Invalid minBufferSize: $minBuffer")
            return false
        }

        val bufferSize = maxOf(minBuffer * 2, SAMPLE_RATE / 5 * 2)
        return try {
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "AudioRecord failed to initialize")
                recorder.release()
                return false
            }

            synchronized(bufferLock) {
                pcmBuffer.reset()
            }

            audioRecord = recorder
            recorder.startRecording()
            _isRecording.value = true

            recordingJob = scope.launch(Dispatchers.IO) {
                val readBuffer = ByteArray(minBuffer)
                while (isActive && _isRecording.value) {
                    val bytesRead = recorder.read(readBuffer, 0, readBuffer.size)
                    if (bytesRead > 0) {
                        synchronized(bufferLock) {
                            pcmBuffer.write(readBuffer, 0, bytesRead)
                        }
                        _amplitude.value = computeNormalizedRms(readBuffer, bytesRead)
                    }
                }
            }
            true
        } catch (e: SecurityException) {
            Log.e(TAG, "RECORD_AUDIO permission missing", e)
            cleanup()
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start AudioRecord", e)
            cleanup()
            false
        }
    }

    fun stopAndGetWavBytes(): ByteArray? {
        if (!_isRecording.value) return null
        _isRecording.value = false
        _amplitude.value = 0f

        try {
            recordingJob?.cancel()
            recordingJob = null
            audioRecord?.let { recorder ->
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
                recorder.release()
            }
            audioRecord = null
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping AudioRecord", e)
        }

        val rawPcm = synchronized(bufferLock) {
            val bytes = pcmBuffer.toByteArray()
            pcmBuffer.reset()
            bytes
        }

        // Require at least ~0.25s of audio (16000 * 2 * 0.25 = 8000 bytes)
        if (rawPcm.size < 8000) {
            Log.w(TAG, "Captured audio too short: ${rawPcm.size} bytes")
            return null
        }

        return wrapPcmAsWav(rawPcm, SAMPLE_RATE, channels = 1, bitsPerSample = 16)
    }

    fun cancel() {
        _isRecording.value = false
        _amplitude.value = 0f
        cleanup()
    }

    private fun cleanup() {
        try {
            recordingJob?.cancel()
            recordingJob = null
            audioRecord?.let { recorder ->
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
                recorder.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cleanup warning", e)
        } finally {
            audioRecord = null
            synchronized(bufferLock) {
                pcmBuffer.reset()
            }
        }
    }

    private fun computeNormalizedRms(bytes: ByteArray, length: Int): Float {
        if (length < 2) return 0f
        var sumSquares = 0.0
        val sampleCount = length / 2
        var i = 0
        while (i + 1 < length) {
            val sample = ((bytes[i + 1].toInt() shl 8) or (bytes[i].toInt() and 0xFF)).toShort()
            sumSquares += sample.toDouble() * sample.toDouble()
            i += 2
        }
        val rms = sqrt(sumSquares / sampleCount)
        return (rms / 8000.0).toFloat().coerceIn(0f, 1f)
    }

    private fun wrapPcmAsWav(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val totalDataLen = pcmData.size + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1.toShort()) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()

        return header + pcmData
    }
}
