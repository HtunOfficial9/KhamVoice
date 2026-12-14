package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.VoiceLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

private const val TAG = "VoicePlayer"

class VoicePlayer(private val context: Context) {
    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private var playbackJob: Job? = null
    private var androidTts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false
    private var ttsInitStarted = false

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playingItemId = MutableStateFlow<String?>(null)
    val playingItemId: StateFlow<String?> = _playingItemId.asStateFlow()

    private var ttsInitDeferred: kotlinx.coroutines.CompletableDeferred<Boolean>? = null

    fun warmupSystemTts() {
        if (ttsInitStarted) return
        ttsInitStarted = true
        val deferred = kotlinx.coroutines.CompletableDeferred<Boolean>()
        ttsInitDeferred = deferred
        try {
            androidTts = TextToSpeech(context.applicationContext) { status ->
                val ok = (status == TextToSpeech.SUCCESS)
                ttsReady = ok
                deferred.complete(ok)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Android TextToSpeech init skipped", e)
            deferred.complete(false)
        }
    }

    private suspend fun ensureSystemTtsReady(): Boolean {
        if (ttsReady && androidTts != null) return true
        withContext(Dispatchers.Main) {
            warmupSystemTts()
        }
        val deferred = ttsInitDeferred ?: return ttsReady
        return try {
            kotlinx.coroutines.withTimeoutOrNull(2500L) { deferred.await() } ?: ttsReady
        } catch (_: Exception) {
            ttsReady
        }
    }

    fun playGeneratedAudio(
        scope: CoroutineScope,
        itemId: String,
        audioBytes: ByteArray,
        mimeType: String,
        onComplete: () -> Unit = {}
    ) {
        stop()
        _isPlaying.value = true
        _playingItemId.value = itemId

        playbackJob = scope.launch(Dispatchers.IO) {
            try {
                val lowerMime = mimeType.lowercase(Locale.ROOT)
                val parsedWav = parsePcmWav(audioBytes)
                when {
                    parsedWav != null -> {
                        playPcm(
                            pcmBytes = parsedWav.pcmData,
                            sampleRate = parsedWav.sampleRate,
                            channels = parsedWav.channels
                        )
                    }
                    "l16" in lowerMime || "pcm" in lowerMime -> {
                        val sampleRate = parseSampleRate(lowerMime) ?: 24000
                        playPcm(audioBytes, sampleRate, channels = 1)
                    }
                    else -> {
                        playEncodedFile(audioBytes, lowerMime)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Audio playback failed for mimeType=$mimeType", e)
            } finally {
                withContext(Dispatchers.Main) {
                    _isPlaying.value = false
                    _playingItemId.value = null
                    onComplete()
                }
            }
        }
    }

    suspend fun speakWithSystemTts(
        itemId: String,
        text: String,
        language: VoiceLanguage,
        onComplete: () -> Unit = {}
    ): Boolean {
        if (text.isBlank()) return false
        if (!ensureSystemTtsReady()) return false
        val tts = androidTts ?: return false

        return withContext(Dispatchers.Main) {
            stop()
            val candidateLocales = when (language) {
                VoiceLanguage.THAI -> listOf(Locale("th", "TH"), Locale("th"))
                VoiceLanguage.BURMESE, VoiceLanguage.PAO, VoiceLanguage.SHAN ->
                    listOf(Locale("my", "MM"), Locale("my"))
                VoiceLanguage.AUTO -> listOf(Locale.getDefault())
            }

            val chosenLocale = candidateLocales.firstOrNull { locale ->
                tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
            }
            if (chosenLocale == null) {
                Log.w(TAG, "System TTS locale not available for ${language.englishName}")
                return@withContext false
            }

            tts.language = chosenLocale
            _isPlaying.value = true
            _playingItemId.value = itemId

            val utteranceId = UUID.randomUUID().toString()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    _isPlaying.value = false
                    _playingItemId.value = null
                    onComplete()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    _isPlaying.value = false
                    _playingItemId.value = null
                    onComplete()
                }
            })

            val res = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (res != TextToSpeech.SUCCESS) {
                _isPlaying.value = false
                _playingItemId.value = null
                return@withContext false
            }
            true
        }
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null

        try {
            audioTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing AudioTrack", e)
        } finally {
            audioTrack = null
        }

        try {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing MediaPlayer", e)
        } finally {
            mediaPlayer = null
        }

        try {
            androidTts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping TTS", e)
        }

        _isPlaying.value = false
        _playingItemId.value = null
    }

    fun release() {
        stop()
        try {
            androidTts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error shutting down TTS", e)
        } finally {
            androidTts = null
        }
    }

    private fun parseSampleRate(mimeType: String): Int? {
        val match = Regex("rate=(\\d+)").find(mimeType) ?: return null
        return match.groupValues.getOrNull(1)?.toIntOrNull()
    }

    private data class ParsedPcmWav(
        val pcmData: ByteArray,
        val sampleRate: Int,
        val channels: Int
    )

    private fun parsePcmWav(bytes: ByteArray): ParsedPcmWav? {
        if (bytes.size < 44) return null
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
            bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) return null
        if (bytes[8] != 'W'.code.toByte() || bytes[9] != 'A'.code.toByte() ||
            bytes[10] != 'V'.code.toByte() || bytes[11] != 'E'.code.toByte()
        ) return null

        var offset = 12
        var audioFormat = 0
        var channels = 1
        var sampleRate = 24000
        var bitsPerSample = 16

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = readLeInt(bytes, offset + 4)
            val dataStart = offset + 8
            if (chunkSize < 0 || dataStart > bytes.size) break

            if (chunkId == "fmt " && chunkSize >= 16 && dataStart + 16 <= bytes.size) {
                audioFormat = readLeShort(bytes, dataStart)
                channels = readLeShort(bytes, dataStart + 2)
                sampleRate = readLeInt(bytes, dataStart + 4)
                bitsPerSample = readLeShort(bytes, dataStart + 14)
            } else if (chunkId == "data") {
                if (audioFormat != 1 || bitsPerSample != 16 || channels !in 1..2 || sampleRate <= 0) {
                    return null
                }
                val end = minOf(bytes.size, dataStart + chunkSize)
                if (end <= dataStart) return null
                return ParsedPcmWav(
                    pcmData = bytes.copyOfRange(dataStart, end),
                    sampleRate = sampleRate,
                    channels = channels
                )
            }
            val paddedSize = chunkSize + (chunkSize and 1)
            offset = dataStart + paddedSize
        }
        return null
    }

    private fun readLeShort(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun readLeInt(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun playPcm(pcmBytes: ByteArray, sampleRate: Int, channels: Int = 1) {
        val channelOut = if (channels == 2) {
            AudioFormat.CHANNEL_OUT_STEREO
        } else {
            AudioFormat.CHANNEL_OUT_MONO
        }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            channelOut,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = maxOf(minBuf, 4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelOut)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            Log.e(TAG, "AudioTrack failed to initialize (rate=$sampleRate, ch=$channels)")
            track.release()
            return
        }

        audioTrack = track
        try {
            track.play()
            var offset = 0
            while (offset < pcmBytes.size && _isPlaying.value) {
                val chunk = minOf(bufferSize, pcmBytes.size - offset)
                val written = track.write(pcmBytes, offset, chunk)
                if (written <= 0) break
                offset += written
            }
            if (_isPlaying.value) {
                track.stop()
            }
        } finally {
            try {
                track.release()
            } catch (_: Exception) {
            }
            if (audioTrack === track) {
                audioTrack = null
            }
        }
    }

    private suspend fun playEncodedFile(audioBytes: ByteArray, lowerMime: String) {
        val ext = when {
            "wav" in lowerMime -> "wav"
            "mpeg" in lowerMime || "mp3" in lowerMime -> "mp3"
            "ogg" in lowerMime -> "ogg"
            "mp4" in lowerMime || "m4a" in lowerMime || "aac" in lowerMime -> "m4a"
            else -> "wav"
        }
        val tempFile = File.createTempFile("khamvoice_tts_", ".$ext", context.cacheDir)
        try {
            tempFile.writeBytes(audioBytes)
            val completionLatch = kotlinx.coroutines.CompletableDeferred<Unit>()
            withContext(Dispatchers.Main) {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(tempFile.absolutePath)
                    setOnCompletionListener {
                        completionLatch.complete(Unit)
                    }
                    setOnErrorListener { _, _, _ ->
                        completionLatch.complete(Unit)
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = player
            }
            completionLatch.await()
        } finally {
            tempFile.delete()
        }
    }
}
