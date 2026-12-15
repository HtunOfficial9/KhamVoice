package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VoiceTranslatorRepository
import com.example.audio.VoicePlayer
import com.example.audio.VoiceRecorder
import com.example.model.VoiceLanguage
import com.example.model.VoiceTranslationResult
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "VoiceTranslatorVM"
private const val PREFS_NAME = "khamvoice_prefs"
private const val KEY_SOURCE_LANG = "source_lang"
private const val KEY_TARGET_LANG = "target_lang"
private const val KEY_AUTO_SPEAK = "auto_speak"
private const val KEY_SHOW_ALL_FOUR = "show_all_four"
private const val KEY_THEME_MODE = "theme_mode"

sealed interface VoiceUiState {
    data object Idle : VoiceUiState
    data class Recording(val amplitude: Float, val elapsedSeconds: Int) : VoiceUiState
    data object Translating : VoiceUiState
    data class Success(val result: VoiceTranslationResult) : VoiceUiState
    data class Error(val message: String) : VoiceUiState
}

enum class ActiveMicTarget {
    MAIN,
    PERSON_A,
    PERSON_B
}

data class ConversationTurn(
    val id: String,
    val isPersonA: Boolean,
    val speakerLanguage: VoiceLanguage,
    val listenerLanguage: VoiceLanguage,
    val originalText: String,
    val translatedText: String,
    val translatedPhonetic: String
)

class VoiceTranslatorViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val repository = VoiceTranslatorRepository()
    private val recorder = VoiceRecorder()
    private val player = VoicePlayer(application)

    private val _uiState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val uiState: StateFlow<VoiceUiState> = _uiState.asStateFlow()

    private val _sourceLanguage = MutableStateFlow(
        VoiceLanguage.fromCode(prefs.getString(KEY_SOURCE_LANG, VoiceLanguage.AUTO.code))
    )
    val sourceLanguage: StateFlow<VoiceLanguage> = _sourceLanguage.asStateFlow()

    private val _targetLanguage = MutableStateFlow(
        VoiceLanguage.fromCode(prefs.getString(KEY_TARGET_LANG, VoiceLanguage.PAO.code))
            .let { if (it == VoiceLanguage.AUTO) VoiceLanguage.PAO else it }
    )
    val targetLanguage: StateFlow<VoiceLanguage> = _targetLanguage.asStateFlow()

    private val _autoSpeakEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SPEAK, true))
    val autoSpeakEnabled: StateFlow<Boolean> = _autoSpeakEnabled.asStateFlow()

    private val _showAllFourLanguages = MutableStateFlow(prefs.getBoolean(KEY_SHOW_ALL_FOUR, true))
    val showAllFourLanguages: StateFlow<Boolean> = _showAllFourLanguages.asStateFlow()

    private val _themeMode = MutableStateFlow(
        ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.key))
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _ttsErrorNotice = MutableStateFlow<String?>(null)
    val ttsErrorNotice: StateFlow<String?> = _ttsErrorNotice.asStateFlow()

    private val _history = MutableStateFlow<List<VoiceTranslationResult>>(emptyList())
    val history: StateFlow<List<VoiceTranslationResult>> = _history.asStateFlow()

    private val _personALanguage = MutableStateFlow(VoiceLanguage.BURMESE)
    val personALanguage: StateFlow<VoiceLanguage> = _personALanguage.asStateFlow()

    private val _personBLanguage = MutableStateFlow(VoiceLanguage.THAI)
    val personBLanguage: StateFlow<VoiceLanguage> = _personBLanguage.asStateFlow()

    private val _conversationTurns = MutableStateFlow<List<ConversationTurn>>(emptyList())
    val conversationTurns: StateFlow<List<ConversationTurn>> = _conversationTurns.asStateFlow()

    private val _activeMicTarget = MutableStateFlow<ActiveMicTarget?>(null)
    val activeMicTarget: StateFlow<ActiveMicTarget?> = _activeMicTarget.asStateFlow()

    private val _synthesizingItemId = MutableStateFlow<String?>(null)
    val synthesizingItemId: StateFlow<String?> = _synthesizingItemId.asStateFlow()

    val isPlayingAudio: StateFlow<Boolean> = player.isPlaying
    val playingItemId: StateFlow<String?> = player.playingItemId

    private var timerJob: Job? = null
    private var amplitudeJob: Job? = null
    private var activeSpeakJob: Job? = null

    fun setSourceLanguage(language: VoiceLanguage) {
        _sourceLanguage.value = language
        if (language != VoiceLanguage.AUTO && language == _targetLanguage.value) {
            val nextTarget = VoiceLanguage.selectableTargets.first { it != language }
            _targetLanguage.value = nextTarget
            prefs.edit().putString(KEY_TARGET_LANG, nextTarget.code).apply()
        }
        prefs.edit().putString(KEY_SOURCE_LANG, language.code).apply()
    }

    fun setTargetLanguage(language: VoiceLanguage) {
        if (language == VoiceLanguage.AUTO) return
        _targetLanguage.value = language
        prefs.edit().putString(KEY_TARGET_LANG, language.code).apply()

        val currentState = _uiState.value
        if (currentState is VoiceUiState.Success) {
            val updated = currentState.result.allTranslations[language]
            if (updated != null) {
                _uiState.value = VoiceUiState.Success(
                    currentState.result.copy(
                        targetLanguage = language,
                        targetTranslation = updated.text,
                        targetPhonetic = updated.phonetic
                    )
                )
            }
        }
    }

    fun swapLanguages() {
        val currentTarget = _targetLanguage.value
        val currentSource = _sourceLanguage.value
        if (currentSource == VoiceLanguage.AUTO) {
            val currentSuccess = (_uiState.value as? VoiceUiState.Success)?.result
            val detected = currentSuccess?.detectedSourceLanguage ?: VoiceLanguage.BURMESE
            _sourceLanguage.value = currentTarget
            _targetLanguage.value = detected
            prefs.edit()
                .putString(KEY_SOURCE_LANG, currentTarget.code)
                .putString(KEY_TARGET_LANG, detected.code)
                .apply()
        } else {
            _sourceLanguage.value = currentTarget
            _targetLanguage.value = currentSource
            prefs.edit()
                .putString(KEY_SOURCE_LANG, currentTarget.code)
                .putString(KEY_TARGET_LANG, currentSource.code)
                .apply()
        }
    }

    fun toggleAutoSpeak() {
        val next = !_autoSpeakEnabled.value
        _autoSpeakEnabled.value = next
        prefs.edit().putBoolean(KEY_AUTO_SPEAK, next).apply()
    }

    fun toggleShowAllFour() {
        val next = !_showAllFourLanguages.value
        _showAllFourLanguages.value = next
        prefs.edit().putBoolean(KEY_SHOW_ALL_FOUR, next).apply()
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
    }

    fun selectDedicatedLanguageMode(language: VoiceLanguage) {
        if (language == VoiceLanguage.AUTO) return
        setTargetLanguage(language)
        if (_sourceLanguage.value == language) {
            _sourceLanguage.value = VoiceLanguage.AUTO
            prefs.edit().putString(KEY_SOURCE_LANG, VoiceLanguage.AUTO.code).apply()
        }
        _showAllFourLanguages.value = false
        prefs.edit().putBoolean(KEY_SHOW_ALL_FOUR, false).apply()
    }

    fun selectAllFourLanguagesMode() {
        _showAllFourLanguages.value = true
        prefs.edit().putBoolean(KEY_SHOW_ALL_FOUR, true).apply()
    }

    fun clearTtsNotice() {
        _ttsErrorNotice.value = null
    }

    fun setPersonALanguage(language: VoiceLanguage) {
        if (language != VoiceLanguage.AUTO) {
            _personALanguage.value = language
        }
    }

    fun setPersonBLanguage(language: VoiceLanguage) {
        if (language != VoiceLanguage.AUTO) {
            _personBLanguage.value = language
        }
    }

    fun toggleRecording(micTarget: ActiveMicTarget = ActiveMicTarget.MAIN) {
        if (recorder.isRecording.value) {
            stopAndTranslate()
        } else {
            startRecording(micTarget)
        }
    }

    fun startRecording(micTarget: ActiveMicTarget = ActiveMicTarget.MAIN) {
        player.stop()
        if (!recorder.start(viewModelScope)) {
            _uiState.value = VoiceUiState.Error("မိုက်ခရိုဖုန်း စတင်၍မရပါ။ ခွင့်ပြုချက်ကို စစ်ဆေးပါ။")
            return
        }

        _activeMicTarget.value = micTarget
        _uiState.value = VoiceUiState.Recording(amplitude = 0f, elapsedSeconds = 0)

        var seconds = 0
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (recorder.isRecording.value) {
                delay(1000L)
                seconds += 1
                if (seconds >= 30) {
                    stopAndTranslate()
                    break
                }
            }
        }

        amplitudeJob?.cancel()
        amplitudeJob = viewModelScope.launch {
            recorder.amplitude.collect { amp ->
                if (recorder.isRecording.value) {
                    _uiState.value = VoiceUiState.Recording(amplitude = amp, elapsedSeconds = seconds)
                }
            }
        }
    }

    fun cancelRecording() {
        timerJob?.cancel()
        amplitudeJob?.cancel()
        recorder.cancel()
        _activeMicTarget.value = null
        if (_uiState.value is VoiceUiState.Recording) {
            _uiState.value = VoiceUiState.Idle
        }
    }

    fun stopAndTranslate() {
        timerJob?.cancel()
        amplitudeJob?.cancel()
        val micTarget = _activeMicTarget.value ?: ActiveMicTarget.MAIN
        _activeMicTarget.value = null

        val wavBytes = recorder.stopAndGetWavBytes()
        if (wavBytes == null) {
            _uiState.value = VoiceUiState.Error("အသံမဖမ်းမိပါ။ မိုက်ခလုတ်ကို နှိပ်ပြီး စကားပြောပါ။")
            return
        }

        val (effectiveSource, effectiveTarget) = when (micTarget) {
            ActiveMicTarget.MAIN -> _sourceLanguage.value to _targetLanguage.value
            ActiveMicTarget.PERSON_A -> _personALanguage.value to _personBLanguage.value
            ActiveMicTarget.PERSON_B -> _personBLanguage.value to _personALanguage.value
        }

        viewModelScope.launch {
            _uiState.value = VoiceUiState.Translating
            try {
                val result = repository.translateVoiceAudio(
                    wavBytes = wavBytes,
                    sourceHint = effectiveSource,
                    targetLanguage = effectiveTarget,
                    includeAllFour = (micTarget == ActiveMicTarget.MAIN)
                )

                _history.value = (listOf(result) + _history.value).take(25)
                _uiState.value = VoiceUiState.Success(result)

                if (micTarget == ActiveMicTarget.PERSON_A || micTarget == ActiveMicTarget.PERSON_B) {
                    val turn = ConversationTurn(
                        id = result.id,
                        isPersonA = micTarget == ActiveMicTarget.PERSON_A,
                        speakerLanguage = effectiveSource,
                        listenerLanguage = effectiveTarget,
                        originalText = result.sourceTranscript,
                        translatedText = result.targetTranslation,
                        translatedPhonetic = result.targetPhonetic
                    )
                    _conversationTurns.value = _conversationTurns.value + turn
                }

                if (_autoSpeakEnabled.value) {
                    speakText(
                        itemId = "result_${result.id}_${result.targetLanguage.code}",
                        text = result.targetTranslation,
                        language = result.targetLanguage,
                        phoneticHint = result.targetPhonetic
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voice translation timed out", e)
                _uiState.value = VoiceUiState.Error("ဘာသာပြန်ချိန် ကြာမြင့်နေပါသည်။ ထပ်မံကြိုးစားကြည့်ပါ။")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice translation failed", e)
                val rawMsg = e.localizedMessage.orEmpty()
                val friendlyMsg = if (rawMsg.contains("app check", ignoreCase = true)) {
                    "Firebase App Check လုံခြုံရေး အတည်ပြုချက် လိုအပ်နေပါသည်။ Firebase Console (App Check) တွင် Debug Token ကို ထည့်သွင်းပေးပါ သို့မဟုတ် App Check ကို စောင့်ကြည့်စစ်ဆေးမှု (Unenforced) အဖြစ် ပြောင်းပေးပါ။"
                } else {
                    rawMsg.ifBlank { "ဘာသာပြန်ရာတွင် အခက်အခဲရှိနေပါသည်။" }
                }
                _uiState.value = VoiceUiState.Error(friendlyMsg)
            }
        }
    }

    fun speakText(
        itemId: String,
        text: String,
        language: VoiceLanguage,
        phoneticHint: String = ""
    ) {
        if (text.isBlank()) return

        if (player.playingItemId.value == itemId && player.isPlaying.value) {
            player.stop()
            return
        }

        activeSpeakJob?.cancel()
        player.stop()

        activeSpeakJob = viewModelScope.launch {
            _synthesizingItemId.value = itemId
            try {
                val ttsAudio = repository.synthesizeSpeech(
                    text = text,
                    language = language,
                    phoneticHint = phoneticHint
                )
                if (ttsAudio != null) {
                    player.playGeneratedAudio(
                        scope = viewModelScope,
                        itemId = itemId,
                        audioBytes = ttsAudio.bytes,
                        mimeType = ttsAudio.mimeType
                    )
                } else {
                    val spokeWithSystem = player.speakWithSystemTts(
                        itemId = itemId,
                        text = text,
                        language = language
                    )
                    if (!spokeWithSystem) {
                        Log.w(TAG, "No TTS engine succeeded for ${language.englishName}")
                        _ttsErrorNotice.value = "ဤစက်တွင် အသံထွက်ဖတ်ပြမှု အခက်အခဲရှိနေပါသည်။ အင်တာနက်ချိတ်ဆက်မှုကို စစ်ဆေးပါ။"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to speak text", e)
                _ttsErrorNotice.value = e.localizedMessage ?: "အသံထွက်ဖတ်ပြ၍ မရပါ။"
            } finally {
                if (_synthesizingItemId.value == itemId) {
                    _synthesizingItemId.value = null
                }
            }
        }
    }

    fun stopSpeaking() {
        activeSpeakJob?.cancel()
        _synthesizingItemId.value = null
        player.stop()
    }

    fun selectHistoryResult(result: VoiceTranslationResult) {
        _uiState.value = VoiceUiState.Success(result)
        if (_autoSpeakEnabled.value) {
            speakText(
                itemId = "result_${result.id}_${result.targetLanguage.code}",
                text = result.targetTranslation,
                language = result.targetLanguage,
                phoneticHint = result.targetPhonetic
            )
        }
    }

    fun clearHistory() {
        _history.value = emptyList()
    }

    fun clearConversation() {
        _conversationTurns.value = emptyList()
    }

    fun dismissError() {
        if (_uiState.value is VoiceUiState.Error) {
            _uiState.value = VoiceUiState.Idle
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        amplitudeJob?.cancel()
        activeSpeakJob?.cancel()
        recorder.cancel()
        player.release()
    }
}
