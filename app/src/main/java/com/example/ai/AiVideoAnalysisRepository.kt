package com.example.ai

import com.example.audio.SoundCatalog
import com.example.model.AiEditPlan
import com.example.model.AnalysisProgress
import com.example.model.CaptionLanguage
import com.example.model.CaptionSegment
import com.example.model.CaptionWord
import com.example.model.ColorGradePreset
import com.example.model.ColorGradeSettings
import com.example.model.MusicMood
import com.example.model.MusicPlacement
import com.example.model.PlacedSoundEffect
import com.example.model.SceneEmotion
import com.example.model.SceneSegment
import com.example.model.SoundCategory
import com.example.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Single AI boundary for ClipGen AI Pro.
 * All cloud AI / Gemini multimodal video analysis calls route through this interface.
 */
interface AiVideoAnalysisRepository {
    val isCloudAiConnected: Boolean
    val statusNotice: String

    suspend fun analyzeVideo(
        metadata: VideoMetadata,
        preferredLanguage: CaptionLanguage,
        onProgress: (AnalysisProgress) -> Unit
    ): AiEditPlan

    suspend fun generateCaptions(
        metadata: VideoMetadata,
        language: CaptionLanguage
    ): List<CaptionSegment>

    suspend fun generateContextAwareSfx(
        metadata: VideoMetadata,
        scenes: List<SceneSegment>,
        captions: List<CaptionSegment>
    ): List<PlacedSoundEffect>
}

/**
 * Placeholder AI implementation used when Firebase AI Logic is not enabled.
 * Uses the video's REAL duration, REAL extracted audio waveform peaks, and REAL speech-activity gaps
 * to assemble clearly labeled sample AI results so users can test every editing, audio, caption,
 * color grading, timeline, and export tool immediately.
 */
class PlaceholderAiVideoAnalysisRepository : AiVideoAnalysisRepository {

    override val isCloudAiConnected: Boolean = false

    override val statusNotice: String =
        "Sample AI Preview — Enable Firebase to connect live Gemini multimodal video analysis & speech transcription."

    override suspend fun analyzeVideo(
        metadata: VideoMetadata,
        preferredLanguage: CaptionLanguage,
        onProgress: (AnalysisProgress) -> Unit
    ): AiEditPlan = withContext(Dispatchers.Default) {
        val duration = metadata.durationMs.coerceAtLeast(1500L)

        onProgress(
            AnalysisProgress(
                stepIndex = 2,
                stepTitle = "Analyzing Scenes & Emotions",
                detail = "Scanning audio dynamics and pacing across ${formatSec(duration)} (Sample AI mode)...",
                fraction = 0.30f
            )
        )
        val scenes = buildWaveformDrivenScenes(metadata)
        val dominantEmotion = scenes.maxByOrNull { it.highlightScore }?.emotion ?: SceneEmotion.ACTION_EXCITEMENT

        onProgress(
            AnalysisProgress(
                stepIndex = 3,
                stepTitle = "Generating Sample Auto Captions",
                detail = "Synchronizing word-by-word timing (${preferredLanguage.displayName})...",
                fraction = 0.52f
            )
        )
        val captions = generateCaptions(metadata, preferredLanguage)
        val detectedLang = captions.firstOrNull()?.detectedLanguage ?: "English (Sample)"

        onProgress(
            AnalysisProgress(
                stepIndex = 4,
                stepTitle = "Placing Context-Aware Sound Effects",
                detail = "Selecting non-repetitive SFX in dialogue gaps with automatic ducking...",
                fraction = 0.72f
            )
        )
        val placedSfx = generateContextAwareSfx(metadata, scenes, captions)

        onProgress(
            AnalysisProgress(
                stepIndex = 5,
                stepTitle = "Matching Background Music",
                detail = "Aligning adaptive music loop and speech ducking envelope...",
                fraction = 0.86f
            )
        )
        val musicPlacement = selectAdaptiveMusic(dominantEmotion, scenes)

        onProgress(
            AnalysisProgress(
                stepIndex = 6,
                stepTitle = "Applying Scene Color Grading",
                detail = "Calibrating contrast, skin-tone protection, and cinematic balance...",
                fraction = 1.0f
            )
        )
        val colorGrade = recommendColorGrade(dominantEmotion)

        AiEditPlan(
            detectedLanguage = detectedLang,
            overallMood = dominantEmotion,
            summary = "Sample AI plan aligned to your ${formatSec(duration)} video's real audio energy envelope " +
                "(${scenes.size} scenes, ${placedSfx.size} ducked SFX, ${captions.size} editable caption blocks). " +
                "Enable Firebase for live Gemini speech & scene understanding.",
            scenes = scenes,
            captions = captions,
            placedSfx = placedSfx,
            musicPlacement = musicPlacement,
            recommendedColorGrade = colorGrade,
            isPlaceholderAi = true,
            aiStatusNotice = statusNotice
        )
    }

    override suspend fun generateCaptions(
        metadata: VideoMetadata,
        language: CaptionLanguage
    ): List<CaptionSegment> = withContext(Dispatchers.Default) {
        val duration = metadata.durationMs.coerceAtLeast(1500L)
        val (langLabel, sampleLines) = when (language) {
            CaptionLanguage.HINDI -> "Hindi (Sample)" to listOf(
                "[Sample] आज की यह क्लिप कमाल की है!" to setOf("कमाल"),
                "[Sample] ध्यान से देखिए आगे क्या होता है।" to setOf("ध्यान", "आगे"),
                "[Sample] यही वो सबसे जबरदस्त मोमेंट है!" to setOf("जबरदस्त", "मोमेंट"),
                "[Sample] ऐसी और वीडियो के लिए फॉलो करें।" to setOf("फॉलो")
            )
            CaptionLanguage.HINGLISH -> "Hinglish (Sample)" to listOf(
                "[Sample] Bhai ye moment bilkul next level hai!" to setOf("next", "level"),
                "[Sample] Wait karo, asli twist abhi aane wala hai." to setOf("asli", "twist"),
                "[Sample] Dekha? Timing aur sound design ka magic!" to setOf("Timing", "magic!"),
                "[Sample] Comment mein batao aapko kaisa laga." to setOf("Comment")
            )
            CaptionLanguage.SPANISH -> "Español (Sample)" to listOf(
                "[Sample] ¡Mira este momento increíble en acción!" to setOf("increíble"),
                "[Sample] Espera el giro dramático justo aquí." to setOf("dramático"),
                "[Sample] El ritmo y el sonido lo cambian todo." to setOf("sonido", "todo."),
                "[Sample] Guarda este clip y compártelo ahora." to setOf("compártelo")
            )
            CaptionLanguage.FRENCH -> "Français (Sample)" to listOf(
                "[Sample] Regardez ce moment fort incroyable !" to setOf("incroyable"),
                "[Sample] Attendez la montée de tension ici." to setOf("tension"),
                "[Sample] Le montage et le son font la différence." to setOf("différence."),
                "[Sample] Abonnez-vous pour plus de créations." to setOf("Abonnez-vous")
            )
            CaptionLanguage.JAPANESE -> "日本語 (Sample)" to listOf(
                "[Sample] このハイライトシーンに注目してください！" to setOf("ハイライト"),
                "[Sample] ここから一気に盛り上がります。" to setOf("盛り上がります"),
                "[Sample] 完璧なタイミングとサウンド演出！" to setOf("サウンド"),
                "[Sample] いいねとフォローをお願いします。" to setOf("フォロー")
            )
            CaptionLanguage.ENGLISH, CaptionLanguage.AUTO_DETECT -> "English (Sample)" to listOf(
                "[Sample] Watch closely — this hook grabs instant attention!" to setOf("hook", "attention!"),
                "[Sample] Notice how the energy builds right into the beat." to setOf("energy", "beat."),
                "[Sample] Here is the standout highlight moment of the clip!" to setOf("standout", "highlight"),
                "[Sample] Tap edit on any caption to customize your real script." to setOf("customize", "script.")
            )
        }

        val segmentCount = when {
            duration < 5_000L -> 2
            duration < 12_000L -> 3
            else -> 4
        }
        val activeLines = sampleLines.take(segmentCount)
        val slotMs = (duration - 400L).coerceAtLeast(1000L) / activeLines.size

        activeLines.mapIndexed { idx, (lineText, importantWords) ->
            val start = 200L + idx * slotMs
            val end = (start + slotMs - 140L).coerceAtMost(duration)
            val rawWords = lineText.split(" ").filter { it.isNotBlank() }
            val wordSlot = ((end - start) / rawWords.size.coerceAtLeast(1)).coerceAtLeast(90L)

            val words = rawWords.mapIndexed { wIdx, word ->
                val wStart = start + wIdx * wordSlot
                val wEnd = (wStart + wordSlot).coerceAtMost(end)
                val clean = word.trim(',', '.', '!', '?', '—')
                CaptionWord(
                    text = word,
                    startMs = wStart,
                    endMs = wEnd,
                    isImportant = importantWords.any { it.equals(clean, ignoreCase = true) || word.contains(it, ignoreCase = true) }
                )
            }

            CaptionSegment(
                startMs = start,
                endMs = end,
                text = lineText,
                detectedLanguage = langLabel,
                words = words
            )
        }
    }

    override suspend fun generateContextAwareSfx(
        metadata: VideoMetadata,
        scenes: List<SceneSegment>,
        captions: List<CaptionSegment>
    ): List<PlacedSoundEffect> = withContext(Dispatchers.Default) {
        val duration = metadata.durationMs.coerceAtLeast(1500L)
        val usedAssetIds = mutableSetOf<String>()
        val placements = mutableListOf<PlacedSoundEffect>()

        // Rule: Never overcrowd timeline; target 1 SFX every ~3.5-5 seconds, max 5 SFX
        val targetCount = (duration / 4200L).toInt().coerceIn(2, 5)
        val candidateScenes = scenes.take(targetCount)

        candidateScenes.forEachIndexed { idx, scene ->
            // Prefer scene boundaries or silence dips to avoid stepping on spoken dialogue
            val rawTime = if (idx == 0) {
                (scene.startMs + 220L).coerceAtMost(duration - 500L)
            } else {
                scene.startMs.coerceIn(300L, (duration - 650L).coerceAtLeast(300L))
            }
            val bestTime = nudgeTowardDialogueGap(rawTime, metadata, duration)

            val category = when {
                idx > 0 && idx % 2 == 1 -> SoundCategory.TRANSITIONS
                else -> mapEmotionToCategory(scene.emotion)
            }

            // Pick a non-repetitive SFX from the selected category
            val asset = SoundCatalog.soundEffects
                .filter { it.category == category && it.id !in usedAssetIds }
                .firstOrNull()
                ?: SoundCatalog.soundEffects.first { it.id !in usedAssetIds }

            usedAssetIds.add(asset.id)

            val overlapsSpeech = isSpeechActiveAt(bestTime, metadata)
            // Keep minimum 1.8s separation so sounds never clash
            val tooClose = placements.any { abs(it.timestampMs - bestTime) < 1800L }
            if (!tooClose) {
                placements.add(
                    PlacedSoundEffect(
                        assetId = asset.id,
                        assetName = asset.name,
                        category = asset.category,
                        timestampMs = bestTime,
                        durationMs = asset.durationMs,
                        volume = if (overlapsSpeech) 0.48f else 0.78f,
                        fadeInMs = 45L,
                        fadeOutMs = 140L,
                        duckedForDialogue = overlapsSpeech,
                        placementReason = if (overlapsSpeech) {
                            "${scene.emotion.label} accent (auto-ducked for speech)"
                        } else {
                            "${scene.emotion.label} beat in dialogue gap"
                        }
                    )
                )
            }
        }

        placements.sortedBy { it.timestampMs }
    }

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
                else -> SceneEmotion.SCARY_TENSION
            }
            val summary = when (emotion) {
                SceneEmotion.ACTION_EXCITEMENT -> "High-energy opening hook (peak ${(maxPeak * 100).toInt()}%)"
                SceneEmotion.DRAMATIC -> "Peak highlight beat detected from audio dynamics"
                SceneEmotion.SUSPENSE -> "Quieter build-up section ideal for tension riser"
                SceneEmotion.FUNNY -> "Lively expressive cadence suitable for comedy accent"
                SceneEmotion.SAD_EMOTIONAL -> "Reflective closing cadence with softer room tone"
                SceneEmotion.SCARY_TENSION -> "Sharp contrast transition with rising intensity"
                SceneEmotion.NEUTRAL -> "Balanced pacing segment"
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

    private fun mapEmotionToCategory(emotion: SceneEmotion): SoundCategory = when (emotion) {
        SceneEmotion.FUNNY -> SoundCategory.FUNNY
        SceneEmotion.SUSPENSE -> SoundCategory.SUSPENSE
        SceneEmotion.SCARY_TENSION -> SoundCategory.SCARY_TENSION
        SceneEmotion.SAD_EMOTIONAL -> SoundCategory.SAD_EMOTIONAL
        SceneEmotion.ACTION_EXCITEMENT -> SoundCategory.ACTION_GAMING
        SceneEmotion.DRAMATIC -> SoundCategory.TRANSITIONS
        SceneEmotion.NEUTRAL -> SoundCategory.TRANSITIONS
    }

    private fun selectAdaptiveMusic(
        emotion: SceneEmotion,
        scenes: List<SceneSegment>
    ): MusicPlacement {
        val mood = when (emotion) {
            SceneEmotion.FUNNY, SceneEmotion.ACTION_EXCITEMENT -> MusicMood.UPBEAT_REELS
            SceneEmotion.DRAMATIC -> MusicMood.CINEMATIC_EPIC
            SceneEmotion.SAD_EMOTIONAL -> MusicMood.EMOTIONAL_PIANO
            SceneEmotion.SUSPENSE, SceneEmotion.SCARY_TENSION -> MusicMood.DARK_SUSPENSE
            SceneEmotion.NEUTRAL -> MusicMood.LOFI_CHILL
        }
        val track = SoundCatalog.musicTracks.firstOrNull { it.mood == mood } ?: SoundCatalog.musicTracks.first()
        val swells = scenes.filter { it.isBestMoment || it.emotion == SceneEmotion.DRAMATIC }.map { it.startMs }
        return MusicPlacement(
            trackId = track.id,
            volume = 0.42f,
            autoDucking = true,
            duckingStrength = 0.68f,
            fadeInMs = 550L,
            fadeOutMs = 850L,
            swellTimestampsMs = swells
        )
    }

    private fun recommendColorGrade(emotion: SceneEmotion): ColorGradeSettings {
        val preset = when (emotion) {
            SceneEmotion.FUNNY, SceneEmotion.ACTION_EXCITEMENT -> ColorGradePreset.VIBRANT_SHORTS
            SceneEmotion.DRAMATIC -> ColorGradePreset.CINEMATIC_TEAL_ORANGE
            SceneEmotion.SAD_EMOTIONAL -> ColorGradePreset.WARM_GOLDEN
            SceneEmotion.SUSPENSE, SceneEmotion.SCARY_TENSION -> ColorGradePreset.MOODY_NOIR
            SceneEmotion.NEUTRAL -> ColorGradePreset.NATURAL
        }
        return ColorGradeSettings(
            preset = preset,
            exposure = preset.exposure,
            contrast = preset.contrast,
            saturation = preset.saturation,
            warmth = preset.warmth,
            preserveSkinTones = preset.preserveSkinTones,
            enabled = true
        )
    }

    private fun nudgeTowardDialogueGap(targetMs: Long, metadata: VideoMetadata, durationMs: Long): Long {
        if (metadata.speechActivity.isEmpty() || durationMs <= 0L) return targetMs
        val searchRadiusMs = 700L
        val step = 120L
        var best = targetMs
        var offset = 0L
        while (offset <= searchRadiusMs) {
            val plus = (targetMs + offset).coerceIn(150L, (durationMs - 500L).coerceAtLeast(150L))
            if (!isSpeechActiveAt(plus, metadata)) return plus
            val minus = (targetMs - offset).coerceIn(150L, (durationMs - 500L).coerceAtLeast(150L))
            if (!isSpeechActiveAt(minus, metadata)) return minus
            offset += step
        }
        return best
    }

    private fun isSpeechActiveAt(timeMs: Long, metadata: VideoMetadata): Boolean {
        val mask = metadata.speechActivity
        if (mask.isEmpty() || metadata.durationMs <= 0L) return false
        val idx = ((timeMs.toFloat() / metadata.durationMs.toFloat()) * mask.size)
            .toInt()
            .coerceIn(0, mask.lastIndex)
        return mask[idx]
    }

    private fun formatSec(ms: Long): String {
        val sec = ms / 1000.0
        return String.format("%.1fs", sec)
    }
}
