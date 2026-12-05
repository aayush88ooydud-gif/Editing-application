package com.example.ai

import android.content.Context
import android.util.Log
import com.example.media.ExtractedAudioChunk
import com.example.model.CaptionMode
import com.example.model.CaptionSegment
import com.example.model.CaptionWord
import com.example.model.SceneEmotion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiCaptionEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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
    "deadline exceeded"
)

data class TranscriptionResult(
    val detectedPrimaryLanguage: String,
    val dominantEmotion: SceneEmotion,
    val suggestedPresetName: String,
    val segments: List<CaptionSegment>
)

/**
 * Real multimodal AI speech-to-text & context-aware multilingual translation engine
 * powered by Firebase AI Logic (gemini-4-hydrogen with ThinkingLevel.LOW + automatic
 * failover to gemini-3.5-flash-lite with ThinkingLevel.MINIMAL).
 */
class GeminiCaptionEngine(context: Context) {

    private val appContext: Context = context.applicationContext ?: context

    private val wordSchema = Schema.obj(
        properties = mapOf(
            "word" to Schema.string(description = "Single spoken or translated word with punctuation if any"),
            "startMs" to Schema.integer(description = "Word start offset in milliseconds relative to this audio chunk"),
            "endMs" to Schema.integer(description = "Word end offset in milliseconds relative to this audio chunk"),
            "isImportant" to Schema.boolean(description = "True only for key emphasis words (not every word)"),
            "isUnclear" to Schema.boolean(description = "True if audio for this word was muffled, noisy, or uncertain")
        ),
        optionalProperties = listOf("isImportant", "isUnclear")
    )

    private val segmentSchema = Schema.obj(
        properties = mapOf(
            "startMs" to Schema.integer(description = "Segment start in milliseconds relative to this audio chunk"),
            "endMs" to Schema.integer(description = "Segment end in milliseconds relative to this audio chunk"),
            "detectedLanguage" to Schema.string(description = "Detected spoken language(s), e.g. Hindi, Marathi, English, Hinglish, Marathi+English"),
            "originalText" to Schema.string(description = "Exact verbatim transcript in the speaker's spoken language(s), faithfully preserving every spoken word without paraphrasing"),
            "englishText" to Schema.string(description = "Natural, accurate English translation preserving exact meaning, context, and slang without adding extra sentences"),
            "hindiText" to Schema.string(description = "Natural Devanagari Hindi subtitle translation"),
            "marathiText" to Schema.string(description = "Natural Devanagari Marathi subtitle translation"),
            "hinglishText" to Schema.string(description = "Natural Romanized Hinglish subtitle text"),
            "emotion" to Schema.enumeration(
                values = listOf("funny", "suspense", "tension", "emotional", "exciting", "dramatic", "neutral"),
                description = "Dominant vocal emotion of this segment"
            ),
            "originalWords" to Schema.array(
                items = wordSchema,
                description = "Word-level timestamps for originalText"
            ),
            "englishWords" to Schema.array(
                items = wordSchema,
                description = "Word-level timestamps synchronized to audio for englishText"
            )
        ),
        optionalProperties = listOf("englishWords", "hindiText", "marathiText", "hinglishText")
    )

    private val transcriptionSchema = Schema.obj(
        properties = mapOf(
            "detectedPrimaryLanguage" to Schema.string(description = "Overall primary spoken language detected across the audio"),
            "dominantEmotion" to Schema.enumeration(
                values = listOf("funny", "suspense", "tension", "emotional", "exciting", "dramatic", "neutral"),
                description = "Overall mood of the speech"
            ),
            "suggestedPreset" to Schema.enumeration(
                values = listOf(
                    "Gaming Shorts", "Funny Videos", "Meme Captions", "Podcast Captions",
                    "Cinematic Captions", "Motivational Reels", "Storytelling", "Reaction Videos",
                    "Educational Videos", "Vlog Captions", "YouTube Shorts", "Instagram Reels", "TikTok Videos"
                ),
                description = "Best matching caption preset based on vocal energy and topic"
            ),
            "segments" to Schema.array(
                items = segmentSchema,
                description = "Chronological caption segments synced to actual spoken phrases"
            )
        )
    )

    private val translationOnlySchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(),
                        "englishText" to Schema.string(),
                        "hindiText" to Schema.string(),
                        "marathiText" to Schema.string(),
                        "hinglishText" to Schema.string()
                    )
                )
            )
        )
    )

    private val transcriptionSystemInstruction = content {
        text(
            """
            You are an ultra-accurate multilingual video captioning and speech-to-text engine.
            STRICT RULES:
            1. Listen carefully to the ACTUAL audio provided. NEVER invent, hallucinate, or fabricate dialogue. If there is silence or music-only with no speech, return an empty segments array.
            2. FAITHFUL ORIGINAL TRANSCRIPT: In `originalText`, transcribe EVERY spoken word as faithfully as possible in the speaker's actual language(s) — supporting Hindi (Devanagari), Marathi (Devanagari), English, and Hinglish, including code-switching within the same sentence, slang, gaming commentary, fast/slow speech, background noise, and accents. Do NOT paraphrase, shorten, rewrite, or drop spoken words.
            3. UNCLEAR AUDIO: If any word is muffled, noisy, or uncertain, do NOT guess wildly — transcribe your closest phonetic match and set `isUnclear: true` on that word so the user can review it.
            4. ACCURATE TIMING: Provide tight phrase segments (typically 3–7 words per caption block for readability) with accurate `startMs` and `endMs` relative to the audio chunk, plus synchronized word-level timestamps in `originalWords` and `englishWords`.
            5. NATURAL TRANSLATIONS:
               - `englishText`: Natural, context-aware English translation preserving the exact original meaning, slang tone, and sentence timing without adding extra sentences. If already English, keep exact wording with clean punctuation.
               - `hindiText`: Natural Devanagari Hindi translation.
               - `marathiText`: Natural Devanagari Marathi translation.
               - `hinglishText`: Natural Romanized Hinglish version.
            6. SMART EMPHASIS: Mark `isImportant: true` ONLY on 1–2 genuinely impactful words per caption line so captions stay crisp and readable.
            """.trimIndent()
        )
    }

    private fun buildTranscriptionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = transcriptionSchema
        maxOutputTokens = 8192
        temperature = 0.1f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildTranslationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = translationOnlySchema
        maxOutputTokens = 8192
        temperature = 0.15f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTranscriber by lazy {
        val firebaseApp = FirebaseInitializer.requireInitialized(appContext)
        Firebase.ai(app = firebaseApp).generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTranscriptionConfig(ThinkingLevel.LOW),
            systemInstruction = transcriptionSystemInstruction
        )
    }

    private val fallbackTranscriber by lazy {
        val firebaseApp = FirebaseInitializer.requireInitialized(appContext)
        Firebase.ai(app = firebaseApp).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranscriptionConfig(ThinkingLevel.MINIMAL),
            systemInstruction = transcriptionSystemInstruction
        )
    }

    private val primaryTranslator by lazy {
        val firebaseApp = FirebaseInitializer.requireInitialized(appContext)
        Firebase.ai(app = firebaseApp).generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTranslationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTranslator by lazy {
        val firebaseApp = FirebaseInitializer.requireInitialized(appContext)
        Firebase.ai(app = firebaseApp).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTranslationConfig(ThinkingLevel.MINIMAL)
        )
    }

    /**
     * Ensures FirebaseApp is properly initialized before running any Gemini AI request.
     * Throws [FirebaseNotInitializedException] with a clear diagnostic message if unavailable.
     */
    fun verifyFirebaseReady() {
        FirebaseInitializer.requireInitialized(appContext)
    }

    /**
     * Transcribes all extracted WAV audio chunks from a video (supporting short & long videos),
     * preserving exact original speech alongside English, Hindi, Marathi, and Hinglish tracks.
     */
    suspend fun transcribeAudioChunks(
        chunks: List<ExtractedAudioChunk>,
        activeMode: CaptionMode,
        languageHint: String,
        onChunkProgress: (chunkIndex: Int, totalChunks: Int) -> Unit
    ): TranscriptionResult = withContext(Dispatchers.IO) {
        verifyFirebaseReady()
        val allSegments = mutableListOf<CaptionSegment>()
        var detectedPrimaryLang = "English"
        val emotionCounts = mutableMapOf<SceneEmotion, Int>()
        var suggestedPreset = "YouTube Shorts"

        chunks.forEachIndexed { idx, chunk ->
            currentCoroutineContext().ensureActive()
            onChunkProgress(idx + 1, chunks.size)

            val chunkDurMs = (chunk.endMs - chunk.startMs).coerceAtLeast(500L)
            val prompt = content {
                inlineData(chunk.wavBytes, "audio/wav")
                text(
                    "Transcribe all spoken words from this ${chunkDurMs}ms audio segment faithfully with " +
                        "word-level timestamps (0..${chunkDurMs}ms), detect language changes (Hindi, Marathi, English, Hinglish), " +
                        "flag any unclear words with isUnclear=true, and provide natural English, Hindi (Devanagari), " +
                        "Marathi (Devanagari), and Hinglish subtitles. Language preference hint: $languageHint."
                )
            }

            val rawJson = runWithFallback(primaryTranscriber, fallbackTranscriber) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { responseChunk ->
                    val delta = responseChunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                    }
                }
                sb.toString()
            }

            if (rawJson.isBlank()) {
                throw IllegalStateException("AI transcription returned an empty response for segment ${idx + 1}.")
            }

            val parsed = parseChunkResponse(
                rawJson = rawJson,
                chunkStartMs = chunk.startMs,
                chunkEndMs = chunk.endMs,
                activeMode = activeMode
            )
            if (idx == 0 && parsed.detectedPrimaryLanguage.isNotBlank()) {
                detectedPrimaryLang = parsed.detectedPrimaryLanguage
                suggestedPreset = parsed.suggestedPresetName
            }
            emotionCounts[parsed.dominantEmotion] = (emotionCounts[parsed.dominantEmotion] ?: 0) + 1
            allSegments.addAll(parsed.segments)
        }

        val sorted = allSegments.sortedBy { it.startMs }
        val dominantEmotion = emotionCounts.maxByOrNull { it.value }?.key ?: SceneEmotion.NEUTRAL
        TranscriptionResult(
            detectedPrimaryLanguage = detectedPrimaryLang,
            dominantEmotion = dominantEmotion,
            suggestedPresetName = suggestedPreset,
            segments = sorted
        )
    }

    /**
     * Re-translates edited or newly dictated caption segments contextually across
     * English, Hindi, Marathi, and Hinglish while keeping `originalText` untouched.
     */
    suspend fun syncTranslationsForSegments(
        segments: List<CaptionSegment>,
        activeMode: CaptionMode
    ): List<CaptionSegment> = withContext(Dispatchers.IO) {
        if (segments.isEmpty()) return@withContext emptyList()
        verifyFirebaseReady()

        val byId = mutableMapOf<String, JSONObject>()
        // Batch in groups of 15 so large transcripts stay well below maxOutputTokens
        for (batch in segments.chunked(15)) {
            currentCoroutineContext().ensureActive()
            val payload = JSONArray()
            batch.forEach { seg ->
                payload.put(
                    JSONObject().apply {
                        put("id", seg.id)
                        put("originalText", seg.originalText.ifBlank { seg.text })
                        put("detectedLanguage", seg.detectedLanguage)
                    }
                )
            }

            val prompt = """
                Translate each video subtitle line faithfully and naturally while preserving meaning, context, and slang.
                Do NOT add extra sentences or alter intended meaning.
                For each item, return `id`, `englishText` (natural English), `hindiText` (Devanagari Hindi),
                `marathiText` (Devanagari Marathi), and `hinglishText` (Romanized Hinglish).
                Input JSON:
                $payload
            """.trimIndent()

            val rawJson = runWithFallback(primaryTranslator, fallbackTranslator) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }

            if (rawJson.isBlank()) continue
            val root = try {
                JSONObject(rawJson)
            } catch (e: Exception) {
                Log.e(TAG, "Failed parsing translation JSON response", e)
                throw IllegalStateException("AI translation returned malformed output. Please retry.", e)
            }
            val items = root.optJSONArray("items") ?: continue
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                byId[obj.optString("id")] = obj
            }
        }

        segments.map { seg ->
            val t = byId[seg.id] ?: return@map seg
            val eng = t.optString("englishText", seg.englishText).trim().ifBlank { seg.originalText }
            val hi = t.optString("hindiText", seg.hindiText).trim()
            val mr = t.optString("marathiText", seg.marathiText).trim()
            val hing = t.optString("hinglishText", seg.hinglishText).trim()
            val engWords = EnglishCaptionProcessor.buildTimedCaptionWords(eng, seg.startMs, seg.endMs)
            val updated = seg.copy(
                englishText = eng,
                englishWords = engWords,
                hindiText = hi,
                marathiText = mr,
                hinglishText = hing
            )
            applyCaptionModeToSegment(updated, activeMode)
        }
    }

    internal fun parseChunkResponse(
        rawJson: String,
        chunkStartMs: Long,
        chunkEndMs: Long,
        activeMode: CaptionMode
    ): TranscriptionResult {
        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing Gemini transcription JSON", e)
            throw IllegalStateException("AI transcription returned incomplete JSON. Please retry.", e)
        }
        val detectedLang = root.optString("detectedPrimaryLanguage", "English").ifBlank { "English" }
        val dominantEmotion = mapEmotion(root.optString("dominantEmotion", "neutral"))
        val suggestedPreset = root.optString("suggestedPreset", "YouTube Shorts").ifBlank { "YouTube Shorts" }
        val segArray = root.optJSONArray("segments") ?: JSONArray()

        val chunkDurationMs = (chunkEndMs - chunkStartMs).coerceAtLeast(500L)
        val maxRelStart = (chunkDurationMs - 150L).coerceAtLeast(0L)
        val segments = mutableListOf<CaptionSegment>()

        for (i in 0 until segArray.length()) {
            val obj = segArray.optJSONObject(i) ?: continue
            val origText = obj.optString("originalText", "").trim()
            if (origText.isBlank()) continue

            val relStart = obj.optLong("startMs", 0L).coerceIn(0L, maxRelStart)
            val minRelEnd = (relStart + 150L).coerceAtMost(chunkDurationMs)
            val relEnd = obj.optLong("endMs", relStart + 1500L).coerceIn(minRelEnd, chunkDurationMs)
            val absStart = chunkStartMs + relStart
            val absEnd = (chunkStartMs + relEnd).coerceAtMost(chunkEndMs).coerceAtLeast(absStart + 180L)

            val engText = obj.optString("englishText", "").trim().ifBlank { origText }
            val hiText = obj.optString("hindiText", "").trim()
            val mrText = obj.optString("marathiText", "").trim()
            val hingText = obj.optString("hinglishText", "").trim()
            val segLang = obj.optString("detectedLanguage", detectedLang).ifBlank { detectedLang }
            val segEmotion = mapEmotion(obj.optString("emotion", "neutral"))

            val origWords = parseWordList(
                array = obj.optJSONArray("originalWords"),
                fallbackText = origText,
                chunkStartMs = chunkStartMs,
                segStartMs = absStart,
                segEndMs = absEnd
            )
            val engWords = parseWordList(
                array = obj.optJSONArray("englishWords"),
                fallbackText = engText,
                chunkStartMs = chunkStartMs,
                segStartMs = absStart,
                segEndMs = absEnd
            )

            val base = CaptionSegment(
                startMs = absStart,
                endMs = absEnd,
                text = origText,
                detectedLanguage = segLang,
                words = origWords,
                originalText = origText,
                originalWords = origWords,
                englishText = engText,
                englishWords = engWords,
                hindiText = hiText,
                marathiText = mrText,
                hinglishText = hingText,
                emotion = segEmotion
            )
            segments.add(applyCaptionModeToSegment(base, activeMode))
        }

        return TranscriptionResult(
            detectedPrimaryLanguage = detectedLang,
            dominantEmotion = dominantEmotion,
            suggestedPresetName = suggestedPreset,
            segments = segments
        )
    }

    private fun parseWordList(
        array: JSONArray?,
        fallbackText: String,
        chunkStartMs: Long,
        segStartMs: Long,
        segEndMs: Long
    ): List<CaptionWord> {
        val safeSegEnd = segEndMs.coerceAtLeast(segStartMs + 40L)
        if (array != null && array.length() > 0) {
            val parsed = mutableListOf<CaptionWord>()
            for (i in 0 until array.length()) {
                val wObj = array.optJSONObject(i) ?: continue
                val wordTxt = wObj.optString("word", "").trim()
                if (wordTxt.isEmpty()) continue
                val maxWStart = (safeSegEnd - 40L).coerceAtLeast(segStartMs)
                val wStart = (chunkStartMs + wObj.optLong("startMs", segStartMs - chunkStartMs))
                    .coerceIn(segStartMs, maxWStart)
                val minWEnd = (wStart + 40L).coerceAtMost(safeSegEnd)
                val wEnd = (chunkStartMs + wObj.optLong("endMs", wStart - chunkStartMs + 150L))
                    .coerceIn(minWEnd, safeSegEnd)
                parsed.add(
                    CaptionWord(
                        text = wordTxt,
                        startMs = wStart,
                        endMs = wEnd,
                        isImportant = wObj.optBoolean("isImportant", false),
                        isUnclear = wObj.optBoolean("isUnclear", false)
                    )
                )
            }
            if (parsed.isNotEmpty()) return parsed
        }
        return EnglishCaptionProcessor.buildTimedCaptionWords(fallbackText, segStartMs, safeSegEnd)
    }

    private fun mapEmotion(raw: String): SceneEmotion = when (raw.lowercase()) {
        "funny" -> SceneEmotion.FUNNY
        "suspense" -> SceneEmotion.SUSPENSE
        "tension" -> SceneEmotion.SCARY_TENSION
        "emotional" -> SceneEmotion.SAD_EMOTIONAL
        "exciting" -> SceneEmotion.ACTION_EXCITEMENT
        "dramatic" -> SceneEmotion.DRAMATIC
        else -> SceneEmotion.NEUTRAL
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is ResponseStoppedException) return true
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
        primary: GenerativeModel,
        fallback: GenerativeModel,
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
                Log.e(TAG, "Non-transient Firebase AI error", e)
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    companion object {
        /**
         * Switches the displayed `text` and `words` of a CaptionSegment to the requested CaptionMode
         * WITHOUT ever mutating `originalText` or `originalWords`.
         */
        fun applyCaptionModeToSegment(segment: CaptionSegment, mode: CaptionMode): CaptionSegment {
            val displayText = segment.textForMode(mode)
            val displayWords = when (mode) {
                CaptionMode.ORIGINAL -> segment.originalWords.ifEmpty {
                    EnglishCaptionProcessor.buildTimedCaptionWords(displayText, segment.startMs, segment.endMs)
                }
                CaptionMode.ENGLISH_TRANSLATION -> segment.englishWords.ifEmpty {
                    EnglishCaptionProcessor.buildTimedCaptionWords(displayText, segment.startMs, segment.endMs)
                }
                CaptionMode.HINDI, CaptionMode.MARATHI, CaptionMode.HINGLISH -> {
                    val timed = EnglishCaptionProcessor.buildTimedCaptionWords(displayText, segment.startMs, segment.endMs)
                    if (segment.originalWords.any { it.isUnclear } && timed.isNotEmpty()) {
                        timed
                    } else timed
                }
            }
            return segment.copy(text = displayText, words = displayWords)
        }
    }
}
