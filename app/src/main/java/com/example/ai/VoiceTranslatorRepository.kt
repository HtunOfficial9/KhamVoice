package com.example.ai

import android.util.Log
import com.example.model.LanguageTranslation
import com.example.model.VoiceLanguage
import com.example.model.VoiceTranslationResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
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
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L
private const val PAO_TIMEOUT_MS = 14_000L
private const val PAO_FALLBACK_TIMEOUT_MS = 14_000L
private const val TTS_TIMEOUT_MS = 20_000L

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
                description = "Accurate verbatim transcription of what the speaker actually said in native script"
            ),
            "meaningInEnglish" to Schema.string(
                description = "Exact literal semantic meaning of sourceTranscript in clear English before translating"
            ),
            "sourcePhonetic" to Schema.string(
                description = "Readable Latin phonetic pronunciation of sourceTranscript"
            ),
            "burmeseTranslation" to Schema.string(
                description = "Accurate natural polite translation in standard Burmese script (မြန်မာဘာသာ)"
            ),
            "burmesePhonetic" to Schema.string(
                description = "Readable Latin phonetic pronunciation of burmeseTranslation"
            ),
            "thaiTranslation" to Schema.string(
                description = "Accurate natural polite translation in standard Thai script (ภาษาไทย)"
            ),
            "thaiPhonetic" to Schema.string(
                description = "Readable Latin phonetic pronunciation of thaiTranslation"
            ),
            "shanTranslation" to Schema.string(
                description = "Accurate natural polite translation in pure Tai Yai Shan Unicode script (ၵႂၢမ်းတႆး)"
            ),
            "shanPhonetic" to Schema.string(
                description = "Readable Latin phonetic pronunciation of shanTranslation"
            ),
            "paoTranslation" to Schema.string(
                description = "Accurate natural polite translation in authentic Taunggyi Pa'O Unicode script (ပအိုဝ်ႏဘာႏသာႏ)"
            ),
            "paoPhonetic" to Schema.string(
                description = "Readable Latin phonetic pronunciation of paoTranslation"
            ),
            "culturalNote" to Schema.string(
                description = "Optional short 1-sentence note in Burmese about politeness or context"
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
                description = "Accurate verbatim spoken text in native script"
            ),
            "meaningInEnglish" to Schema.string(
                description = "Exact literal semantic meaning in English"
            ),
            "targetTranslation" to Schema.string(
                description = "Accurate natural polite translation in target native script"
            ),
            "targetPhonetic" to Schema.string(
                description = "Short Latin phonetic pronunciation of targetTranslation"
            ),
            "culturalNote" to Schema.string(
                description = "Optional short 1-sentence note in Burmese"
            )
        ),
        optionalProperties = listOf("culturalNote", "targetPhonetic")
    )

    private val paoSpecialistSchema = Schema.obj(
        properties = mapOf(
            "paoTranslation" to Schema.string(
                description = "Accurate, natural Southern Taunggyi Pa'O translation in authentic Pa'O Unicode script (ပအိုဝ်ႏဘာႏသာႏ)"
            ),
            "paoPhonetic" to Schema.string(
                description = "Readable Latin phonetic pronunciation of paoTranslation"
            ),
            "paoNote" to Schema.string(
                description = "Optional very short note in Burmese if helpful"
            )
        ),
        optionalProperties = listOf("paoNote")
    )

    private fun buildTranslationConfig(
        level: ThinkingLevel,
        schema: Schema = translationSchema,
        temp: Float = 0.1f,
        maxTokens: Int = if (schema === compactTranslationSchema) 2048 else 4096
    ) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        temperature = temp
        maxOutputTokens = maxTokens
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            """
            You are an expert Southeast Asian linguist and voice translator specializing in 4 languages:
            1. Burmese (burmese / မြန်မာဘာသာ)
            2. Thai (thai / ภาษาไทย)
            3. Shan / Tai Yai (shan / ၵႂၢမ်းတႆး)
            4. Pa'O (pao / ပအိုဝ်ႏဘာႏသာႏ - Southern Taunggyi standard)

            CRITICAL ACCURACY RULES:
            - Listen carefully to the exact words spoken in the audio. Transcribe verbatim in native script without guessing or hallucinating words the speaker did not say.
            - Always determine the exact meaning (`meaningInEnglish`) first, then translate that exact meaning faithfully and naturally into each target language.
            - Never invent fake words, garbled syllables, or stray punctuation (never put '.' inside Shan or Pa'O words).

            ${PaoLexicon.GRAMMAR_AND_GLOSSARY_GUIDE}

            AUTHENTIC SHAN / TAI YAI (ၵႂၢမ်းတႆး) REFERENCE:
            - Use pure Tai Yai Shan Unicode consonants (ၵ ၶ င ၸ သ ၺ တ ထ ၼ ပ ၽ ၾ မ ယ ရ လ ဝ ႁ ဢ) and Shan tone marks (ႇ ႈ း ႉ ႊ). Never substitute Burmese letters like က/စ/န/ဘ/အ for Shan letters ၵ/ၸ/ၼ/ၽ/ဢ.
            - Pronouns & particles: I/we = ၶႃႈ / ႁဝ်းၶႃႈ, you = ၸဝ်ႈ / သူ, everyone = ၵူႈၵေႃႉ, polite ending = ၶႃႈ, question = ႁႃႉ / ၶႃႈႁႃႉ, negation = ဢမ်ႇ (e.g., don't understand = ဢမ်ႇပွင်ႇၸႂ်ၶႃႈ).
            - Verified examples:
              * Hello / Hello everyone = မႂ်ႇသုင်ၶႃႈ / မႂ်ႇသုင် ၵူႈၵေႃႉၶႃႈ
              * How are you? = ယူႇလီယူႇၶႃႈႁႃႉ (I am fine = ယူႇလီယူႇၶႃႈ)
              * Thank you very much = ယိၼ်းၸူမ်းၼမ်ၼမ်ၶႃႈ
              * Sorry / Excuse me = ၶႂၢင်းပၼ်ၶႃႈ
              * Have you eaten? = ၵိၼ်ၶဝ်ႈယဝ်ႉၶႃႈႁႃႉ
              * How much is this? = ဢၼ်ၼႆႉ ၵႃႈႁိုဝ်ၶႃႈ
              * Where are you going? = တေၵႂႃႇတီႈလႂ်ၶႃႈ
            """.trimIndent()
        )
    }

    private val paoSystemPrompt = content {
        text(
            """
            You are a native Southern Taunggyi Pa'O (ပအိုဝ်ႏ) linguist and translator.
            Your ONLY task is to produce an accurate, natural, grammatically valid Pa'O translation from the provided verified Burmese/Thai/English meaning.

            ${PaoLexicon.GRAMMAR_AND_GLOSSARY_GUIDE}

            STRICT VERIFICATION CHECKLIST BEFORE WRITING OUTPUT:
            1. Match the exact meaning of the English and Burmese source — do NOT add words that weren't said and do NOT drop subjects/objects/negation/questions.
            2. Check every single Pa'O word against authentic Taunggyi Pa'O vocabulary and orthography. Never fabricate nonsense syllables.
            3. Follow Pa'O SOV grammar, negation (`တ...တဝ်း`), future (`အီႏ`), past (`ထွူလဲဉ်း`), question (`ဟောင်း`/`နဲ့`), and polite endings (`ဒျာႏဩ` / `သွော့ဩ`).
            4. If an earlier draft Pa'O translation contains errors or gibberish, discard it completely and write the true Pa'O sentence from scratch.
            """.trimIndent()
        )
    }

    // High-accuracy primary model for minority Southeast Asian languages (Pa'O, Shan, Burmese, Thai)
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranslationConfig(ThinkingLevel.LOW, translationSchema),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranslationConfig(ThinkingLevel.MINIMAL, translationSchema),
            systemInstruction = systemPrompt
        )
    }

    // Compact 1-target models for rapid face-to-face conversation turns
    private val primaryCompactModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranslationConfig(ThinkingLevel.LOW, compactTranslationSchema),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackCompactModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranslationConfig(ThinkingLevel.MINIMAL, compactTranslationSchema),
            systemInstruction = systemPrompt
        )
    }

    // Dedicated Pa'O specialist models (MEDIUM thinking + ultra-low temperature)
    private val paoSpecialistModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranslationConfig(
                level = ThinkingLevel.LOW,
                schema = paoSpecialistSchema,
                temp = 0.05f,
                maxTokens = 2048
            ),
            systemInstruction = paoSystemPrompt
        )
    }

    private val paoFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranslationConfig(
                level = ThinkingLevel.MINIMAL,
                schema = paoSpecialistSchema,
                temp = 0.05f,
                maxTokens = 2048
            ),
            systemInstruction = paoSystemPrompt
        )
    }

    @OptIn(PublicPreviewAPI::class)
    private val ttsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash-tts",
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
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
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
            "Auto-detect spoken language carefully (distinguishing Thai, Pa'O, Burmese, and Shan by pronunciation and tone)."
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
                    "$hintText Primary target: ${resolvedTarget.englishName}. Transcribe accurately, determine exact meaning, and translate faithfully into Burmese, Thai, Shan, and Pa'O."
                } else {
                    "$hintText Transcribe accurately, determine exact meaning, and translate faithfully into ${resolvedTarget.englishName} (${resolvedTarget.nativeName})."
                }
            )
        }

        val primary = if (includeAllFour) primaryModel else primaryCompactModel
        val fallback = if (includeAllFour) fallbackModel else fallbackCompactModel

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
        val sourceTranscript = cleanScriptText(json.optString("sourceTranscript"))
        val meaningInEnglish = json.optString("meaningInEnglish").trim()

        if (sourceTranscript.isBlank()) {
            throw IllegalStateException("စကားသံကို ရှင်းလင်းစွာ မကြားရပါ။ ထပ်မံပြောကြည့်ပါ။")
        }

        if (!includeAllFour) {
            val finalTarget = if (targetLanguage == VoiceLanguage.AUTO) {
                if (detected == VoiceLanguage.BURMESE) VoiceLanguage.THAI else VoiceLanguage.BURMESE
            } else {
                targetLanguage
            }
            val draftTranslated = cleanScriptText(json.optString("targetTranslation"))
            val draftPhonetic = json.optString("targetPhonetic").trim()
            val (finalTranslated, finalPhonetic) = if (finalTarget == VoiceLanguage.PAO) {
                val verified = resolveAccuratePaoTranslation(
                    sourceTranscript = sourceTranscript,
                    meaningInEnglish = meaningInEnglish,
                    burmeseRef = if (detected == VoiceLanguage.BURMESE) sourceTranscript else "",
                    thaiRef = if (detected == VoiceLanguage.THAI) sourceTranscript else "",
                    draftPao = LanguageTranslation(VoiceLanguage.PAO, draftTranslated, draftPhonetic)
                )
                verified.text to verified.phonetic
            } else {
                draftTranslated to draftPhonetic
            }
            return VoiceTranslationResult(
                id = UUID.randomUUID().toString(),
                timestampMillis = System.currentTimeMillis(),
                detectedSourceLanguage = detected,
                targetLanguage = finalTarget,
                sourceTranscript = sourceTranscript,
                sourcePhonetic = "",
                targetTranslation = finalTranslated,
                targetPhonetic = finalPhonetic,
                culturalNote = json.optString("culturalNote").trim(),
                allTranslations = mapOf(
                    finalTarget to LanguageTranslation(finalTarget, finalTranslated, finalPhonetic)
                )
            )
        }

        val sourcePhonetic = json.optString("sourcePhonetic").trim()
        val thai = LanguageTranslation(
            language = VoiceLanguage.THAI,
            text = cleanScriptText(json.optString("thaiTranslation")),
            phonetic = json.optString("thaiPhonetic").trim()
        )
        val burmese = LanguageTranslation(
            language = VoiceLanguage.BURMESE,
            text = cleanScriptText(json.optString("burmeseTranslation")),
            phonetic = json.optString("burmesePhonetic").trim()
        )
        val shan = LanguageTranslation(
            language = VoiceLanguage.SHAN,
            text = cleanScriptText(json.optString("shanTranslation")),
            phonetic = json.optString("shanPhonetic").trim()
        )
        val draftPao = LanguageTranslation(
            language = VoiceLanguage.PAO,
            text = cleanScriptText(json.optString("paoTranslation")),
            phonetic = json.optString("paoPhonetic").trim()
        )

        val verifiedPao = if (detected == VoiceLanguage.PAO) {
            // Speaker already spoke Pa'O; keep exact transcription when draft is blank or match
            if (draftPao.text.isNotBlank()) draftPao else LanguageTranslation(VoiceLanguage.PAO, sourceTranscript, sourcePhonetic)
        } else {
            resolveAccuratePaoTranslation(
                sourceTranscript = sourceTranscript,
                meaningInEnglish = meaningInEnglish,
                burmeseRef = burmese.text,
                thaiRef = thai.text,
                draftPao = draftPao
            )
        }

        val allTranslations = mapOf(
            VoiceLanguage.THAI to thai,
            VoiceLanguage.PAO to verifiedPao,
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

    private suspend fun resolveAccuratePaoTranslation(
        sourceTranscript: String,
        meaningInEnglish: String,
        burmeseRef: String,
        thaiRef: String,
        draftPao: LanguageTranslation
    ): LanguageTranslation {
        // 1. Instant exact-match lookup against verified Pa'O phrase bank
        PaoLexicon.findVerifiedMatch(
            sourceTranscript = sourceTranscript,
            burmeseTranslation = burmeseRef,
            meaningInEnglish = meaningInEnglish
        )?.let { verified ->
            return verified
        }

        // 2. Dedicated Pa'O specialist refinement pass (gemini-4-hydrogen MEDIUM thinking)
        val paoPrompt = content {
            text(
                buildString {
                    appendLine("Translate the following spoken message into accurate, natural Southern Taunggyi Pa'O (ပအိုဝ်ႏ).")
                    appendLine("Original spoken text: $sourceTranscript")
                    if (meaningInEnglish.isNotBlank()) {
                        appendLine("Exact English meaning: $meaningInEnglish")
                    }
                    if (burmeseRef.isNotBlank()) {
                        appendLine("Burmese meaning: $burmeseRef")
                    }
                    if (thaiRef.isNotBlank()) {
                        appendLine("Thai meaning: $thaiRef")
                    }
                    if (draftPao.text.isNotBlank()) {
                        appendLine("Unverified draft (fix any errors or rewrite completely if unnatural): ${draftPao.text}")
                    }
                }.trim()
            )
        }

        return try {
            val refinedJson = try {
                withTimeout(PAO_TIMEOUT_MS) {
                    val buffer = StringBuilder()
                    paoSpecialistModel.generateContentStream(paoPrompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Pa'O specialist timed out; trying fallback", e)
                withTimeout(PAO_FALLBACK_TIMEOUT_MS) {
                    val buffer = StringBuilder()
                    paoFallbackModel.generateContentStream(paoPrompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) {
                    throw e
                }
                Log.w(TAG, "Pa'O specialist hit transient error; trying fallback", e)
                withTimeout(PAO_FALLBACK_TIMEOUT_MS) {
                    val buffer = StringBuilder()
                    paoFallbackModel.generateContentStream(paoPrompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
            }

            if (refinedJson.isBlank()) {
                return draftPao
            }

            val obj = JSONObject(refinedJson)
            val text = cleanScriptText(obj.optString("paoTranslation"))
            val phonetic = obj.optString("paoPhonetic").trim()
            if (text.isNotBlank()) {
                LanguageTranslation(
                    language = VoiceLanguage.PAO,
                    text = text,
                    phonetic = phonetic.ifBlank { draftPao.phonetic }
                )
            } else {
                draftPao
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Pa'O specialist refinement failed; keeping Stage 1 result", e)
            draftPao
        }
    }

    private fun cleanScriptText(raw: String): String {
        return raw.trim()
            // Remove stray ASCII periods accidentally inserted inside Myanmar/Shan/Pa'O syllables
            .replace(Regex("(?<=[\\u1000-\\u109F\\uAA60-\\uAA7F])\\.(?=[\\u1000-\\u109F\\uAA60-\\uAA7F])"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    suspend fun synthesizeSpeech(
        text: String,
        language: VoiceLanguage,
        phoneticHint: String = ""
    ): TtsAudioData? {
        val cleanedText = text.trim()
        val cleanedPhonetic = phoneticHint.trim()
        if (cleanedText.isBlank() && cleanedPhonetic.isBlank()) return null

        // gemini-3.8-flash-tts recites input verbatim; try native script first, then phonetic fallback for Pa'O/Shan
        val candidates = buildList {
            if (cleanedText.isNotBlank()) add(cleanedText)
            if (cleanedPhonetic.isNotBlank() && cleanedPhonetic != cleanedText) {
                add(cleanedPhonetic)
            }
        }

        for (candidate in candidates) {
            try {
                val audio = withTimeout(TTS_TIMEOUT_MS) {
                    val prompt = content {
                        text(candidate)
                    }
                    val response = ttsModel.generateContent(prompt)
                    val part = response.inlineDataParts.firstOrNull()
                        ?: response.candidates.firstOrNull()
                            ?.content
                            ?.parts
                            ?.filterIsInstance<InlineDataPart>()
                            ?.firstOrNull()

                    if (part != null && part.inlineData.isNotEmpty()) {
                        TtsAudioData(
                            bytes = part.inlineData,
                            mimeType = part.mimeType
                        )
                    } else {
                        Log.w(TAG, "TTS model returned no inline audio parts for ${language.englishName}")
                        null
                    }
                }
                if (audio != null) return audio
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS failed for ${language.englishName} candidate", e)
            }
        }
        return null
    }
}
