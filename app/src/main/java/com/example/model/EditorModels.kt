package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import java.util.UUID

enum class SceneEmotion(val label: String, val accentHex: Long) {
    FUNNY("Funny", 0xFFF59E0B),
    SUSPENSE("Suspense", 0xFF8B5CF6),
    SCARY_TENSION("Tension", 0xFFEF4444),
    SAD_EMOTIONAL("Emotional", 0xFF38BDF8),
    ACTION_EXCITEMENT("Excitement", 0xFF10B981),
    DRAMATIC("Dramatic", 0xFFEC4899),
    NEUTRAL("Balanced", 0xFF94A3B8)
}

data class VideoMetadata(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val fileSizeBytes: Long,
    val hasAudio: Boolean,
    val thumbnails: List<Bitmap> = emptyList(),
    val waveformPeaks: List<Float> = emptyList(),
    val speechActivity: List<Boolean> = emptyList()
) {
    val effectiveWidth: Int get() = if (rotationDegrees == 90 || rotationDegrees == 270) height else width
    val effectiveHeight: Int get() = if (rotationDegrees == 90 || rotationDegrees == 270) width else height
    val isPortrait: Boolean get() = effectiveHeight >= effectiveWidth
}

data class SceneSegment(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val emotion: SceneEmotion,
    val confidence: Float,
    val summary: String,
    val highlightScore: Float,
    val isBestMoment: Boolean
)

enum class CaptionLanguage(val displayName: String, val code: String) {
    AUTO_DETECT("Auto Detect", "auto"),
    ENGLISH("English", "en"),
    HINDI("Hindi (हिन्दी)", "hi"),
    HINGLISH("Hinglish (Hi-En)", "hi-en"),
    SPANISH("Español", "es"),
    FRENCH("Français", "fr"),
    JAPANESE("日本語", "ja")
}

data class CaptionWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val isImportant: Boolean = false
)

data class CaptionSegment(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val detectedLanguage: String = "English",
    val words: List<CaptionWord> = emptyList()
)

enum class CaptionFontOption(val label: String) {
    SPACE_GROTESK("Space Grotesk"),
    MONTSERRAT("Montserrat"),
    BANGERS("Bangers Impact"),
    PLUS_JAKARTA("Jakarta Clean"),
    JETBRAINS_MONO("Studio Mono")
}

enum class CaptionAnimation(val label: String) {
    POP("Pop Scale"),
    KARAOKE_GLOW("Karaoke Glow"),
    SLIDE_UP("Slide Up"),
    BOUNCE("Word Bounce"),
    TYPEWRITER("Typewriter"),
    NONE("Static")
}

enum class CaptionPosition(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom")
}

data class CaptionStyle(
    val presetName: String = "Red Studio Pop",
    val font: CaptionFontOption = CaptionFontOption.MONTSERRAT,
    val textColorArgb: Long = 0xFFFFFFFF,
    val highlightColorArgb: Long = 0xFFEF4444,
    val backgroundColorArgb: Long = 0xDC121218,
    val fontSizeSp: Float = 22f,
    val position: CaptionPosition = CaptionPosition.BOTTOM,
    val animation: CaptionAnimation = CaptionAnimation.POP,
    val uppercase: Boolean = false,
    val showBackgroundPill: Boolean = true
)

enum class MusicMood(val label: String, val accentHex: Long) {
    UPBEAT_REELS("Upbeat Reels", 0xFFDC2626),
    CINEMATIC_EPIC("Cinematic Epic", 0xFF991B1B),
    EMOTIONAL_PIANO("Emotional Piano", 0xFFE11D48),
    DARK_SUSPENSE("Dark Suspense", 0xFFB91C1C),
    LOFI_CHILL("Midnight Lo-Fi", 0xFF7F1D1D),
    GAMING_HYPE("Gaming Hype", 0xFF059669),
    COMEDY_QUIRKY("Comedy Quirky", 0xFFD97706),
    TRAP_PHONK("808 Drift Beat", 0xFF9333EA),
    TROPICAL_VLOG("Sunny Vlog", 0xFFEA580C),
    ACOUSTIC_WARM("Warm Acoustic", 0xFFD97706),
    TECH_FUTURE("Future Tech", 0xFFDC2626),
    HORROR_AMBIENCE("Horror Tension", 0xFF991B1B)
}

data class MusicTrackAsset(
    val id: String,
    val title: String,
    val mood: MusicMood,
    val bpm: Int,
    val keySignature: String,
    val description: String,
    val licenseLabel: String = "Original Synthesized • Royalty-Free",
    val assetPath: String? = null
) {
    val isRealAudio: Boolean get() = !assetPath.isNullOrBlank()
}

data class MusicPlacement(
    val trackId: String?,
    val volume: Float = 0.42f,
    val autoDucking: Boolean = true,
    val duckingStrength: Float = 0.65f,
    val fadeInMs: Long = 600L,
    val fadeOutMs: Long = 900L,
    val swellTimestampsMs: List<Long> = emptyList()
)

enum class ColorGradePreset(
    val label: String,
    val exposure: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,
    val preserveSkinTones: Boolean
) {
    NATURAL("Natural Clean", 0.0f, 0.04f, 0.03f, 0.0f, true),
    CINEMATIC_TEAL_ORANGE("Teal & Orange", 0.03f, 0.16f, 0.12f, 0.14f, true),
    WARM_GOLDEN("Warm Golden", 0.06f, 0.10f, 0.14f, 0.28f, true),
    COOL_CYBER("Electric Cool", 0.02f, 0.18f, 0.18f, -0.24f, true),
    MOODY_NOIR("Moody Noir", -0.08f, 0.26f, -0.35f, -0.06f, true),
    VIBRANT_SHORTS("Vibrant Reels", 0.07f, 0.14f, 0.26f, 0.08f, true),
    VINTAGE_FILM("Vintage 35mm", -0.02f, 0.12f, -0.10f, 0.20f, true)
}

data class ColorGradeSettings(
    val preset: ColorGradePreset = ColorGradePreset.CINEMATIC_TEAL_ORANGE,
    val exposure: Float = ColorGradePreset.CINEMATIC_TEAL_ORANGE.exposure,
    val contrast: Float = ColorGradePreset.CINEMATIC_TEAL_ORANGE.contrast,
    val saturation: Float = ColorGradePreset.CINEMATIC_TEAL_ORANGE.saturation,
    val warmth: Float = ColorGradePreset.CINEMATIC_TEAL_ORANGE.warmth,
    val preserveSkinTones: Boolean = true,
    val enabled: Boolean = true
)

data class ClipSegment(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val label: String = "Clip 1"
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

enum class AspectRatioPreset(val label: String, val ratio: Float, val tag: String) {
    VERTICAL_9_16("9:16 Vertical", 9f / 16f, "Shorts • Reels • TikTok"),
    LANDSCAPE_16_9("16:9 Landscape", 16f / 9f, "YouTube • Widescreen"),
    SQUARE_1_1("1:1 Square", 1f, "Feed • Carousel")
}

enum class ExportResolution(val label: String, val shortSidePx: Int) {
    HD_1080P("1080p Full HD", 1080),
    HD_720P("720p HD", 720),
    SD_480P("480p Fast", 480)
}

enum class ExportQuality(val label: String, val bitrateMbps: Int) {
    HIGH("Pro High (12 Mbps)", 12),
    BALANCED("Balanced (8 Mbps)", 8),
    COMPACT("Fast Compact (4 Mbps)", 4)
}

enum class ExportPlatformPreset(
    val label: String,
    val aspectRatio: AspectRatioPreset,
    val resolution: ExportResolution,
    val quality: ExportQuality
) {
    YOUTUBE_SHORTS("YouTube Shorts", AspectRatioPreset.VERTICAL_9_16, ExportResolution.HD_1080P, ExportQuality.HIGH),
    INSTAGRAM_REELS("Instagram Reels", AspectRatioPreset.VERTICAL_9_16, ExportResolution.HD_1080P, ExportQuality.BALANCED),
    TIKTOK("TikTok HD", AspectRatioPreset.VERTICAL_9_16, ExportResolution.HD_1080P, ExportQuality.BALANCED),
    YOUTUBE_HD("YouTube 16:9", AspectRatioPreset.LANDSCAPE_16_9, ExportResolution.HD_1080P, ExportQuality.HIGH)
}

data class ExportConfig(
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.VERTICAL_9_16,
    val resolution: ExportResolution = ExportResolution.HD_1080P,
    val quality: ExportQuality = ExportQuality.BALANCED,
    val platformPreset: ExportPlatformPreset = ExportPlatformPreset.YOUTUBE_SHORTS,
    val burnCaptions: Boolean = true,
    val includeAudioMix: Boolean = true
)

sealed interface ExportState {
    data object Idle : ExportState
    data class Running(val stage: String, val progressFraction: Float) : ExportState
    data class Completed(
        val outputPath: String,
        val shareUri: Uri,
        val galleryDisplayPath: String,
        val fileSizeBytes: Long,
        val durationMs: Long
    ) : ExportState
    data class Error(val message: String) : ExportState
}

enum class AppScreen {
    HOME,
    ANALYZING,
    STUDIO,
    EXPORT
}

enum class EditorToolTab(val label: String) {
    AI_INSIGHTS("AI Plan"),
    CAPTIONS("Captions"),
    MUSIC_MIX("Music"),
    COLOR("Color")
}

data class AnalysisProgress(
    val stepIndex: Int,
    val totalSteps: Int = 5,
    val stepTitle: String,
    val detail: String,
    val fraction: Float
)

data class AiEditPlan(
    val detectedLanguage: String,
    val overallMood: SceneEmotion,
    val summary: String,
    val scenes: List<SceneSegment>,
    val captions: List<CaptionSegment>,
    val musicPlacement: MusicPlacement,
    val recommendedColorGrade: ColorGradeSettings,
    val isPlaceholderAi: Boolean,
    val aiStatusNotice: String
)

data class EditorSnapshot(
    val clips: List<ClipSegment>,
    val captions: List<CaptionSegment>,
    val captionStyle: CaptionStyle,
    val musicPlacement: MusicPlacement,
    val colorGrade: ColorGradeSettings,
    val dialogueVolume: Float = 1.0f,
    val musicMasterVolume: Float = 0.55f,
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.VERTICAL_9_16
)

data class RecentProjectRecord(
    val id: String,
    val title: String,
    val uriString: String,
    val durationMs: Long,
    val aspectRatioLabel: String,
    val captionCount: Int,
    val updatedAtEpochMs: Long
)
