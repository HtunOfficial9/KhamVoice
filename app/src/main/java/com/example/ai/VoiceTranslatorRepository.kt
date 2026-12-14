package com.example.ai

import android.util.Log
import com.example.model.LanguageTranslation
import com.example.model.VoiceLanguage
import com.example.model.VoiceTranslationResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "VoiceTranslatorRepo"
private const val PRIMARY_TIMEOUT_MS = 15_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L
private const val TTS_TIMEOUT_MS = 12_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class TtsAudioData(
    val bytes: ByteArray,
    val mimeType: String
)

class VoiceTranslatorRepository {

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.enumeration(
                values = listOf("thai", "pao", "burmese", "shan"),
                description = "Detected spoken language code from the audio"
            ),
            "sourceTranscript" to Schema.string(
                description = "Accurate verbatim transcription of what the speaker said in native script (Thai, Pa'O Myanmar script, Burmese script, or Shan Tai script)"
            ),
            "sourcePhonetic" to Schema.string(
                description = "Readable phonetic pronunciation of the spoken phrase"
            ),
            "thaiTranslation" to Schema.string(
                description = "Natural polite translation in Thai script (ภาษาไทย)"
            ),
            "thaiPhonetic" to Schema.string(
                description = "Readable phonetic pronunciation of the Thai translation"
            ),
            "paoTranslation" to Schema.string(
                description = "Natural polite translation in authentic Pa'O Unicode script (ပအိုဝ်ႏဘာႏသာႏ)"
            ),
            "paoPhonetic" to Schema.string(
                description = "Readable phonetic pronunciation of the Pa'O translation"
            ),
            "burmeseTranslation" to Schema.string(
                description = "Natural polite translation in Burmese script (မြန်မာဘာသာ)"
            ),
            "burmesePhonetic" to Schema.string(
                description = "Readable phonetic pronunciation of the Burmese translation"
            ),
            "shanTranslation" to Schema.string(
                description = "Natural polite translation in authentic Shan Tai Unicode script (ၵႂၢမ်းတႆး)"
            ),
            "shanPhonetic" to Schema.string(
                description = "Readable phonetic pronunciation of the Shan translation"
            ),
            "culturalNote" to Schema.string(
                description = "One short helpful note in Burmese about politeness, tone, or context"
            )
        ),
        optionalProperties = listOf("culturalNote", "sourcePhonetic")
    )

    private val compactTranslationSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.enumeration(
                values = listOf("thai", "pao", "burmese", "shan"),
                description = "Detected spoken language code"
            ),
            "sourceTranscript" to Schema.string(
                description = "Verbatim spoken text in native script"
            ),
            "targetTranslation" to Schema.string(
                description = "Natural polite translation in target script"
            ),
            "targetPhonetic" to Schema.string(
                description = "Short Latin phonetic pronunciation of target translation"
            ),
            "culturalNote" to Schema.string(
                description = "Very short 1-sentence politeness note in Burmese"
            )
        ),
        optionalProperties = listOf("culturalNote", "targetPhonetic")
    )

    private fun buildTranslationConfig(level: ThinkingLevel, schema: Schema = translationSchema) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        temperature = 0.2f
        maxOutputTokens = if (schema === compactTranslationSchema) 1024 else 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            """
            Fast, accurate voice translator for 4 languages:
            1. Thai (thai / ภาษาไทย)
            2. Pa'O (pao / ပအိုဝ်ႏဘာႏသာႏ - Myanmar Unicode with Pa'O tone marks ႏ, ꩻ, ဝ်, ဉ်, ဩ)
            3. Burmese (burmese / မြန်မာဘာသာ)
            4. Shan (shan / ၵႂၢမ်းတႆး - Tai Yai Unicode script with polite particle ၶႃႈ)

            Listen to the audio, transcribe verbatim in native script, translate naturally and politely, and give concise Latin phonetics. Keep any Burmese culturalNote under 12 words.
            """.trimIndent()
        )
    }

    // Ultra-fast primary model for latency-sensitive real-time voice translation
    private val fastPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranslationConfig(ThinkingLevel.MINIMAL, translationSchema),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackPrecisionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTranslationConfig(ThinkingLevel.LOW, translationSchema),
            systemInstruction = systemPrompt
        )
    }

    // Compact 1-target models for rapid face-to-face conversation turns
    private val fastCompactModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranslationConfig(ThinkingLevel.MINIMAL, compactTranslationSchema),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackCompactModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTranslationConfig(ThinkingLevel.LOW, compactTranslationSchema),
            systemInstruction = systemPrompt
        )
    }

    @OptIn(PublicPreviewAPI::class)
    private val ttsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice("Kore"))
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = fastPrimaryModel,
        fallback: GenerativeModel = fallbackPrecisionModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun translateVoiceAudio(
        wavBytes: ByteArray,
        sourceHint: VoiceLanguage,
        targetLanguage: VoiceLanguage,
        includeAllFour: Boolean = true
    ): VoiceTranslationResult {
        val hintText = if (sourceHint == VoiceLanguage.AUTO) {
            "Auto-detect spoken language (Thai, Pa'O, Burmese, or Shan)."
        } else {
            "Speaker language: ${sourceHint.englishName} (${sourceHint.nativeName})."
        }

        val resolvedTarget = if (targetLanguage == VoiceLanguage.AUTO) {
            if (sourceHint == VoiceLanguage.BURMESE) VoiceLanguage.THAI else VoiceLanguage.BURMESE
        } else {
            targetLanguage
        }

        val prompt = content {
            inlineData(wavBytes, "audio/wav")
            text(
                if (includeAllFour) {
                    "$hintText Primary target: ${resolvedTarget.englishName}. Transcribe and translate into Thai, Pa'O, Burmese, and Shan."
                } else {
                    "$hintText Translate spoken speech directly into ${resolvedTarget.englishName} (${resolvedTarget.nativeName})."
                }
            )
        }

        val primary = if (includeAllFour) fastPrimaryModel else fastCompactModel
        val fallback = if (includeAllFour) fallbackPrecisionModel else fallbackCompactModel

        val jsonString = runWithFallback(primary = primary, fallback = fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI မှ ဘာသာပြန်ရလဒ် မရရှိပါ။ ထပ်မံပြောကြည့်ပါ။")
        }

        val json = JSONObject(jsonString)
        val detected = VoiceLanguage.fromCode(json.optString("detectedLanguage", "burmese"))
        val sourceTranscript = json.optString("sourceTranscript").trim()

        if (sourceTranscript.isBlank()) {
            throw IllegalStateException("စကားသံကို ရှင်းလင်းစွာ မကြားရပါ။ ထပ်မံပြောကြည့်ပါ။")
        }

        if (!includeAllFour) {
            val finalTarget = if (targetLanguage == VoiceLanguage.AUTO) {
                if (detected == VoiceLanguage.BURMESE) VoiceLanguage.THAI else VoiceLanguage.BURMESE
            } else {
                targetLanguage
            }
            val translated = json.optString("targetTranslation").trim()
            val phonetic = json.optString("targetPhonetic").trim()
            return VoiceTranslationResult(
                id = UUID.randomUUID().toString(),
                timestampMillis = System.currentTimeMillis(),
                detectedSourceLanguage = detected,
                targetLanguage = finalTarget,
                sourceTranscript = sourceTranscript,
                sourcePhonetic = "",
                targetTranslation = translated,
                targetPhonetic = phonetic,
                culturalNote = json.optString("culturalNote").trim(),
                allTranslations = mapOf(
                    finalTarget to LanguageTranslation(finalTarget, translated, phonetic)
                )
            )
        }

        val sourcePhonetic = json.optString("sourcePhonetic").trim()
        val thai = LanguageTranslation(
            language = VoiceLanguage.THAI,
            text = json.optString("thaiTranslation").trim(),
            phonetic = json.optString("thaiPhonetic").trim()
        )
        val pao = LanguageTranslation(
            language = VoiceLanguage.PAO,
            text = json.optString("paoTranslation").trim(),
            phonetic = json.optString("paoPhonetic").trim()
        )
        val burmese = LanguageTranslation(
            language = VoiceLanguage.BURMESE,
            text = json.optString("burmeseTranslation").trim(),
            phonetic = json.optString("burmesePhonetic").trim()
        )
        val shan = LanguageTranslation(
            language = VoiceLanguage.SHAN,
            text = json.optString("shanTranslation").trim(),
            phonetic = json.optString("shanPhonetic").trim()
        )

        val allTranslations = mapOf(
            VoiceLanguage.THAI to thai,
            VoiceLanguage.PAO to pao,
            VoiceLanguage.BURMESE to burmese,
            VoiceLanguage.SHAN to shan
        )

        val finalTarget = if (targetLanguage == VoiceLanguage.AUTO) {
            if (detected == VoiceLanguage.BURMESE) VoiceLanguage.THAI else VoiceLanguage.BURMESE
        } else {
            targetLanguage
        }
        val targetEntry = allTranslations[finalTarget] ?: burmese

        return VoiceTranslationResult(
            id = UUID.randomUUID().toString(),
            timestampMillis = System.currentTimeMillis(),
            detectedSourceLanguage = detected,
            targetLanguage = finalTarget,
            sourceTranscript = sourceTranscript,
            sourcePhonetic = sourcePhonetic,
            targetTranslation = targetEntry.text,
            targetPhonetic = targetEntry.phonetic,
            culturalNote = json.optString("culturalNote").trim(),
            allTranslations = allTranslations
        )
    }

    suspend fun synthesizeSpeech(
        text: String,
        language: VoiceLanguage,
        phoneticHint: String = ""
    ): TtsAudioData? {
        if (text.isBlank()) return null
        return try {
            withTimeout(TTS_TIMEOUT_MS) {
                val hintClause = if (phoneticHint.isNotBlank()) {
                    " (pronunciation guide: $phoneticHint)"
                } else {
                    ""
                }
                val prompt = "Read aloud ONLY the following ${language.englishName} phrase clearly and naturally, with no extra words or explanation$hintClause:\n$text"
                val response = ttsModel.generateContent(prompt)
                val part = response.inlineDataParts.firstOrNull()
                if (part != null && part.inlineData.isNotEmpty()) {
                    TtsAudioData(
                        bytes = part.inlineData,
                        mimeType = part.mimeType
                    )
                } else {
                    Log.w(TAG, "TTS model returned no inline audio parts")
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini TTS failed for ${language.englishName}, will try system TTS fallback", e)
            null
        }
    }
}
