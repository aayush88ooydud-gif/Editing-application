package com.example.ai

import android.content.Context
import android.util.Log
import com.example.audio.CaptionPresetsCatalog
import com.example.audio.SoundCatalog
import com.example.media.NoAudioTrackException
import com.example.media.VideoAudioExtractor
import com.example.model.AiEditPlan
import com.example.model.AnalysisProgress
import com.example.model.CaptionLanguage
import com.example.model.CaptionMode
import com.example.model.CaptionSegment
import com.example.model.MusicMood
import com.example.model.MusicPlacement
import com.example.model.SceneEmotion
import com.example.model.SceneSegment
import com.example.model.SoftFilterSettings
import com.example.model.VideoMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext

private const val TAG = "AiVideoAnalysisRepo"

/**
 * Single AI boundary for ClipGen AI Pro.
 * Processes actual uploaded video audio via Firebase AI Logic (Gemini) for faithful multilingual
 * speech-to-text, context-aware translation, smart caption styling, and scene pacing.
 */
interface AiVideoAnalysisRepository {
    val isCloudAiConnected: Boolean
    val statusNotice: String

    suspend fun analyzeVideo(
        metadata: VideoMetadata,
        preferredLanguage: CaptionLanguage,
        captionMode: CaptionMode,
        onProgress: (AnalysisProgress) -> Unit
    ): AiEditPlan

    suspend fun transcribeVideoAudio(
        metadata: VideoMetadata,
        preferredLanguage: CaptionLanguage,
        captionMode: CaptionMode,
        onProgress: (String, Float) -> Unit = { _, _ -> }
    ): TranscriptionResult

    suspend fun syncTranslations(
        segments: List<CaptionSegment>,
        activeMode: CaptionMode
    ): List<CaptionSegment>
}

/**
 * Production Gemini multimodal implementation backed by Firebase AI Logic.
 * Never generates fake or random captions — extracts actual audio from the uploaded video,
 * transcribes every spoken word faithfully, translates contextually (English default),
 * and surfaces real errors if audio is missing or transcription fails.
 */
class GeminiAiVideoAnalysisRepository(
    private val context: Context,
    private val captionEngine: GeminiCaptionEngine = GeminiCaptionEngine(context)
) : AiVideoAnalysisRepository {

    override val isCloudAiConnected: Boolean
        get() = FirebaseInitializer.ensureInitialized(context) != null

    override val statusNotice: String
        get() = if (isCloudAiConnected) {
            "Gemini AI Audio Captions Active — Transcribes real speech (Hindi, Marathi, English, Hinglish) with word-level timing & auto English translation."
        } else {
            FirebaseInitializer.lastInitError
                ?: "Firebase is not initialized yet. Verify app/google-services.json and restart ClipGen AI Pro."
        }

    override suspend fun analyzeVideo(
        metadata: VideoMetadata,
        preferredLanguage: CaptionLanguage,
        captionMode: CaptionMode,
        onProgress: (AnalysisProgress) -> Unit
    ): AiEditPlan = withContext(Dispatchers.Default) {
        val duration = metadata.durationMs.coerceAtLeast(1500L)

        onProgress(
            AnalysisProgress(
                stepIndex = 2,
                totalSteps = 5,
                stepTitle = "Analyzing Audio & Extracting Speech",
                detail = "Decoding real audio track across ${formatSec(duration)}...",
                fraction = 0.28f
            )
        )
        val scenes = buildWaveformDrivenScenes(metadata)

        // Step 3: Real Audio Extraction + Gemini Multimodal Speech Recognition & Translation
        var transcriptionResult: TranscriptionResult? = null
        var transcriptionWarning: String? = null

        try {
            transcriptionResult = transcribeVideoAudio(
                metadata = metadata,
                preferredLanguage = preferredLanguage,
                captionMode = captionMode
            ) { detail, subFrac ->
                onProgress(
                    AnalysisProgress(
                        stepIndex = 3,
                        totalSteps = 5,
                        stepTitle = "AI Speech Recognition & Translation",
                        detail = detail,
                        fraction = (0.34f + subFrac * 0.42f).coerceIn(0.34f, 0.76f)
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (firebaseErr: FirebaseNotInitializedException) {
            Log.e(TAG, "Firebase was not initialized before AI transcription", firebaseErr)
            throw firebaseErr
        } catch (noAudio: NoAudioTrackException) {
            Log.w(TAG, "No audible speech track in video", noAudio)
            transcriptionWarning = noAudio.message
                ?: "No audible speech was found in this video's audio track."
        } catch (timeout: TimeoutCancellationException) {
            Log.e(TAG, "Gemini audio transcription timed out", timeout)
            throw IllegalStateException(
                "AI speech transcription timed out. Check your internet connection and retry."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gemini audio transcription failed", e)
            throw IllegalStateException(
                "AI caption transcription failed: ${e.localizedMessage ?: "Please check connection and retry."}"
            )
        }

        val captions = transcriptionResult?.segments ?: emptyList()
        val detectedLang = transcriptionResult?.detectedPrimaryLanguage
            ?: if (transcriptionWarning != null) "No Speech Detected" else "English"
        val dominantEmotion = transcriptionResult?.dominantEmotion
            ?: scenes.maxByOrNull { it.highlightScore }?.emotion
            ?: SceneEmotion.NEUTRAL

        onProgress(
            AnalysisProgress(
                stepIndex = 4,
                totalSteps = 5,
                stepTitle = "Smart AI Caption Styling & Music",
                detail = "Applying content-matched caption preset & adaptive speech ducking...",
                fraction = 0.86f
            )
        )
        val (recommendedStyle, styleReason) = CaptionPresetsCatalog.smartRecommendStyle(
            emotion = dominantEmotion,
            suggestedPresetName = transcriptionResult?.suggestedPresetName
        )
        val musicPlacement = selectAdaptiveMusic(dominantEmotion, scenes, metadata)

        onProgress(
            AnalysisProgress(
                stepIndex = 5,
                totalSteps = 5,
                stepTitle = "Applying Soft Filter",
                detail = "Finalizing studio timeline with soft finish...",
                fraction = 1.0f
            )
        )
        val softFilter = recommendSoftFilter(dominantEmotion)

        val unclearCount = captions.sumOf { seg -> seg.originalWords.count { it.isUnclear } }
        val statusMsg = when {
            transcriptionWarning != null -> transcriptionWarning
            captions.isEmpty() -> "Audio analyzed — no spoken words were detected. Use Voice Dictation or Add Caption to insert subtitles manually."
            unclearCount > 0 -> "Transcribed ${captions.size} lines ($detectedLang -> ${captionMode.shortLabel}). $unclearCount unclear word(s) flagged in amber for review."
            else -> "Transcribed ${captions.size} accurate lines ($detectedLang -> ${captionMode.shortLabel}) with word-level sync."
        }

        AiEditPlan(
            detectedLanguage = detectedLang,
            overallMood = dominantEmotion,
            summary = if (captions.isNotEmpty()) {
                "Analyzed ${formatSec(duration)} clip: detected $detectedLang speech (${captions.size} timed caption blocks, ${dominantEmotion.label} tone). $styleReason"
            } else {
                statusMsg
            },
            scenes = scenes,
            captions = captions,
            musicPlacement = musicPlacement,
            recommendedSoftFilter = softFilter,
            recommendedCaptionStyle = recommendedStyle,
            smartStyleReason = styleReason,
            isPlaceholderAi = false,
            aiStatusNotice = statusMsg
        )
    }

    override suspend fun transcribeVideoAudio(
        metadata: VideoMetadata,
        preferredLanguage: CaptionLanguage,
        captionMode: CaptionMode,
        onProgress: (String, Float) -> Unit
    ): TranscriptionResult {
        captionEngine.verifyFirebaseReady()
        if (!metadata.hasAudio) {
            throw NoAudioTrackException("This video has no audio track. Add captions manually or use Voice Dictation.")
        }
        onProgress("Decoding uploaded video audio into 16kHz speech stream...", 0.12f)
        val chunks = VideoAudioExtractor.extractWavChunks(
            context = context,
            uri = metadata.uri
        ) { detail, frac ->
            onProgress(detail, (0.12f + frac * 0.28f).coerceIn(0.12f, 0.40f))
        }

        val hint = when (preferredLanguage) {
            CaptionLanguage.AUTO_DETECT -> "Auto-detect Hindi, Marathi, English, and Hinglish (preserve code-switching)"
            CaptionLanguage.ENGLISH -> "Primary English (still detect Hindi/Marathi/Hinglish code-switching if spoken)"
            CaptionLanguage.HINDI -> "Primary Hindi / Hinglish"
            CaptionLanguage.MARATHI -> "Primary Marathi / Hindi / English"
            CaptionLanguage.HINGLISH -> "Primary Hinglish (Hindi-English mixed speech)"
        }

        return captionEngine.transcribeAudioChunks(
            chunks = chunks,
            activeMode = captionMode,
            languageHint = hint
        ) { chunkNum, totalChunks ->
            val frac = 0.42f + (chunkNum.toFloat() / totalChunks.coerceAtLeast(1).toFloat()) * 0.56f
            onProgress(
                "Gemini AI transcribing & translating audio chunk $chunkNum/$totalChunks...",
                frac.coerceIn(0.42f, 0.98f)
            )
        }
    }

    override suspend fun syncTranslations(
        segments: List<CaptionSegment>,
        activeMode: CaptionMode
    ): List<CaptionSegment> = captionEngine.syncTranslationsForSegments(segments, activeMode)

    private fun buildWaveformDrivenScenes(metadata: VideoMetadata): List<SceneSegment> {
        val duration = metadata.durationMs.coerceAtLeast(1500L)
        val peaks = metadata.waveformPeaks.ifEmpty { List(24) { 0.35f } }
        val sceneCount = when {
            duration < 6_000L -> 2
            duration < 15_000L -> 3
            else -> 4
        }
        val segMs = duration / sceneCount
        val bucketPerScene = (peaks.size / sceneCount).coerceAtLeast(1)

        val rawStats = (0 until sceneCount).map { idx ->
            val from = (idx * bucketPerScene).coerceAtMost(peaks.lastIndex)
            val to = ((idx + 1) * bucketPerScene).coerceAtMost(peaks.size)
            val slice = peaks.subList(from, to.coerceAtLeast(from + 1))
            val avg = slice.average().toFloat()
            val maxPeak = slice.maxOrNull() ?: avg
            Triple(idx, avg, maxPeak)
        }

        val bestIdx = rawStats.maxByOrNull { it.third }?.first ?: 0

        return rawStats.map { (idx, avg, maxPeak) ->
            val start = idx * segMs
            val end = if (idx == sceneCount - 1) duration else (idx + 1) * segMs
            val emotion = when {
                idx == 0 && maxPeak > 0.65f -> SceneEmotion.ACTION_EXCITEMENT
                idx == bestIdx -> SceneEmotion.DRAMATIC
                avg < 0.28f -> SceneEmotion.SUSPENSE
                avg > 0.58f -> SceneEmotion.FUNNY
                idx == sceneCount - 1 -> SceneEmotion.SAD_EMOTIONAL
                else -> SceneEmotion.NEUTRAL
            }
            val summary = when (emotion) {
                SceneEmotion.ACTION_EXCITEMENT -> "High-energy opening hook (peak ${(maxPeak * 100).toInt()}%)"
                SceneEmotion.DRAMATIC -> "Peak vocal highlight beat detected"
                SceneEmotion.SUSPENSE -> "Quieter build-up section with focused dialogue"
                SceneEmotion.FUNNY -> "Expressive lively speech cadence"
                SceneEmotion.SAD_EMOTIONAL -> "Reflective closing cadence"
                SceneEmotion.SCARY_TENSION -> "Sharp contrast transition with rising intensity"
                SceneEmotion.NEUTRAL -> "Balanced speech segment"
            }
            SceneSegment(
                startMs = start,
                endMs = end,
                emotion = emotion,
                confidence = (0.72f + (maxPeak * 0.22f)).coerceIn(0.65f, 0.96f),
                summary = summary,
                highlightScore = (avg * 0.45f + maxPeak * 0.55f).coerceIn(0.2f, 1.0f),
                isBestMoment = idx == bestIdx
            )
        }
    }

    private fun selectAdaptiveMusic(
        emotion: SceneEmotion,
        scenes: List<SceneSegment>,
        metadata: VideoMetadata
    ): MusicPlacement {
        val speechRatio = if (metadata.speechActivity.isNotEmpty()) {
            metadata.speechActivity.count { it }.toFloat() / metadata.speechActivity.size.toFloat()
        } else 0f
        val mood = when (emotion) {
            SceneEmotion.FUNNY -> MusicMood.COMEDY_QUIRKY
            SceneEmotion.ACTION_EXCITEMENT -> MusicMood.UPBEAT_REELS
            SceneEmotion.DRAMATIC -> MusicMood.CINEMATIC_EPIC
            SceneEmotion.SAD_EMOTIONAL -> MusicMood.EMOTIONAL_PIANO
            SceneEmotion.SUSPENSE, SceneEmotion.SCARY_TENSION -> MusicMood.DARK_SUSPENSE
            SceneEmotion.NEUTRAL -> MusicMood.LOFI_CHILL
        }
        val track = if (speechRatio >= 0.45f || emotion == SceneEmotion.NEUTRAL) {
            SoundCatalog.findMusicById("bgm_podcast_talk_real")
                ?: SoundCatalog.musicTracks.firstOrNull { it.mood == mood }
                ?: SoundCatalog.musicTracks.first()
        } else {
            SoundCatalog.musicTracks.firstOrNull { it.mood == mood } ?: SoundCatalog.musicTracks.first()
        }
        val swells = scenes.filter { it.isBestMoment || it.emotion == SceneEmotion.DRAMATIC }.map { it.startMs }
        return MusicPlacement(
            trackId = track.id,
            volume = if (track.isRealAudio) 0.36f else 0.42f,
            autoDucking = true,
            duckingStrength = 0.68f,
            fadeInMs = 550L,
            fadeOutMs = 850L,
            swellTimestampsMs = swells
        )
    }

    private fun recommendSoftFilter(emotion: SceneEmotion): SoftFilterSettings {
        val defaultStrength = when (emotion) {
            SceneEmotion.SAD_EMOTIONAL -> 0.55f
            SceneEmotion.DRAMATIC, SceneEmotion.SUSPENSE -> 0.48f
            else -> 0.40f
        }
        return SoftFilterSettings(
            enabled = true,
            intensity = defaultStrength
        )
    }

    private fun formatSec(ms: Long): String = String.format("%.1fs", ms / 1000.0)
}
