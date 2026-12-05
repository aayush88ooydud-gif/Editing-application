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

/**
 * Primary caption display & translation modes:
 * - Mode A: ORIGINAL (exact verbatim speech in detected language, never silently altered)
 * - Mode B: ENGLISH_TRANSLATION (default — translates Hindi/Marathi/Hinglish/English to natural English)
 * - Mode C: HINDI (natural Devanagari Hindi subtitles)
 * - Plus MARATHI (Devanagari Marathi) and HINGLISH (Romanized Hindi-English)
 */
enum class CaptionMode(val shortLabel: String, val displayName: String, val fileTag: String) {
    ORIGINAL("Original", "Original Language", "orig"),
    ENGLISH_TRANSLATION("English (Auto)", "English Translation (Default)", "en"),
    HINDI("Hindi", "Hindi (हिन्दी)", "hi"),
    MARATHI("Marathi", "Marathi (मराठी)", "mr"),
    HINGLISH("Hinglish", "Hinglish (Hi-En)", "hinglish")
}

enum class CaptionLanguage(val displayName: String, val code: String) {
    AUTO_DETECT("Auto Detect (Hi/Mr/En)", "auto"),
    ENGLISH("English", "en"),
    HINDI("Hindi (हिन्दी)", "hi"),
    MARATHI("Marathi (मराठी)", "mr"),
    HINGLISH("Hinglish (Hi-En)", "hi-en")
}

data class CaptionWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val isImportant: Boolean = false,
    val isUnclear: Boolean = false,
    val customHighlightHex: Long? = null
)

data class CaptionSegment(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val detectedLanguage: String = "English",
    val words: List<CaptionWord> = emptyList(),
    val originalText: String = text,
    val originalWords: List<CaptionWord> = words,
    val englishText: String = "",
    val englishWords: List<CaptionWord> = emptyList(),
    val hindiText: String = "",
    val marathiText: String = "",
    val hinglishText: String = "",
    val emotion: SceneEmotion = SceneEmotion.NEUTRAL,
    val isEdited: Boolean = false
) {
    val hasUnclearWords: Boolean
        get() = words.any { it.isUnclear } || originalWords.any { it.isUnclear }

    fun textForMode(mode: CaptionMode): String = when (mode) {
        CaptionMode.ORIGINAL -> originalText.ifBlank { text }
        CaptionMode.ENGLISH_TRANSLATION -> englishText.ifBlank { text }
        CaptionMode.HINDI -> hindiText.ifBlank { originalText.ifBlank { text } }
        CaptionMode.MARATHI -> marathiText.ifBlank { originalText.ifBlank { text } }
        CaptionMode.HINGLISH -> hinglishText.ifBlank { originalText.ifBlank { text } }
    }
}

enum class CaptionFontCategory(val label: String) {
    ALL("All"),
    GAMING_IMPACT("Gaming & Impact"),
    MODERN_SANS("Modern Sans"),
    CINEMATIC("Cinematic"),
    CREATOR_ROUNDED("Creator & Rounded"),
    EDITORIAL_HAND("Editorial & Script"),
    DEVANAGARI("Hindi / Marathi")
}

enum class CaptionFontOption(
    val label: String,
    val styleTag: String,
    val category: CaptionFontCategory,
    val supportsDevanagari: Boolean = false
) {
    ANTON("Anton", "Bold Impact", CaptionFontCategory.GAMING_IMPACT),
    BEBAS_NEUE("Bebas Neue", "Cinematic Tall", CaptionFontCategory.CINEMATIC),
    MONTSERRAT("Montserrat", "Creator Style", CaptionFontCategory.MODERN_SANS),
    POPPINS("Poppins", "Modern Sans", CaptionFontCategory.MODERN_SANS),
    OSWALD("Oswald", "Bold Condensed", CaptionFontCategory.CINEMATIC),
    INTER("Inter", "Minimal Clean", CaptionFontCategory.MODERN_SANS),
    ROBOTO("Roboto", "Standard Clean", CaptionFontCategory.MODERN_SANS),
    LEAGUE_SPARTAN("League Spartan", "Bold Gaming", CaptionFontCategory.GAMING_IMPACT),
    ARCHIVO_BLACK("Archivo Black", "Heavy Impact", CaptionFontCategory.GAMING_IMPACT),
    BARLOW_CONDENSED("Barlow Condensed", "Cinematic", CaptionFontCategory.CINEMATIC),
    TEKO("Teko", "Gaming & Hindi", CaptionFontCategory.DEVANAGARI, supportsDevanagari = true),
    PLUS_JAKARTA("Plus Jakarta Sans", "Minimal Pro", CaptionFontCategory.MODERN_SANS),
    SPACE_GROTESK("Space Grotesk", "Neon Tech", CaptionFontCategory.CREATOR_ROUNDED),
    BANGERS("Bangers", "Meme & Comic", CaptionFontCategory.GAMING_IMPACT),
    FREDOKA("Fredoka", "Rounded Playful", CaptionFontCategory.CREATOR_ROUNDED),
    PLAYFAIR_DISPLAY("Playfair Display", "Editorial Serif", CaptionFontCategory.EDITORIAL_HAND),
    CAVEAT("Caveat", "Handwritten", CaptionFontCategory.EDITORIAL_HAND),
    JETBRAINS_MONO("JetBrains Mono", "Tech Mono", CaptionFontCategory.CREATOR_ROUNDED),
    NOTO_SANS_DEVANAGARI("Noto Devanagari", "Hindi & Marathi", CaptionFontCategory.DEVANAGARI, supportsDevanagari = true)
}

enum class CaptionAnimation(val label: String) {
    POP_UP("Pop-Up"),
    WORD_REVEAL("Word Reveal"),
    BOUNCE("Bounce"),
    FADE_IN("Fade In"),
    FADE_OUT("Fade Out"),
    TYPEWRITER("Typewriter"),
    SCALE_UP("Scale Up"),
    ZOOM_IN("Zoom In"),
    SLIDE_UP("Slide Up"),
    SLIDE_DOWN("Slide Down"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    SHAKE("Shake"),
    ELASTIC("Elastic"),
    GLITCH("Glitch"),
    NEON_GLOW("Neon Glow"),
    HIGHLIGHT_SWEEP("Highlight Sweep"),
    KARAOKE_HIGHLIGHT("Karaoke Word"),
    DYNAMIC_TRANSITION("Dynamic Transition"),
    NONE("Static")
}

enum class CaptionVisualEffect(val label: String) {
    NONE("None"),
    FLASH_TRANSITION("Flash Transition"),
    WHITE_FLASH("White Flash"),
    RGB_SPLIT("RGB Split"),
    NEON_GLOW("Neon Glow"),
    LIGHT_SWEEP("Light Sweep"),
    MOTION_BLUR("Motion Blur"),
    GLITCH("Glitch"),
    TEXT_SHAKE("Text Shake"),
    GLOW_PULSE("Glow Pulse"),
    SHADOW_DEPTH("Shadow Depth"),
    GRADIENT_TEXT("Gradient Text"),
    OUTLINE_ANIMATION("Outline Pulse"),
    HIGHLIGHT_BACKGROUND("Highlight Box"),
    CINEMATIC_LIGHT("Cinematic Light")
}

enum class CaptionShadowStyle(val label: String) {
    NONE("None"),
    SOFT_DROP("Soft Drop"),
    HARD_CINEMA("Hard"),
    DEEP_3D("3D Depth"),
    NEON_BLOOM("Neon Glow")
}

enum class CaptionAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

enum class CaptionPosition(val label: String) {
    TOP("Top"),
    UPPER_MID("Upper"),
    CENTER("Center"),
    LOWER_THIRD("Lower"),
    BOTTOM("Bottom")
}

data class CaptionStyle(
    val presetName: String = "YouTube Shorts",
    val font: CaptionFontOption = CaptionFontOption.MONTSERRAT,
    val textColorArgb: Long = 0xFFFFFFFF,
    val useGradientText: Boolean = false,
    val gradientEndColorArgb: Long = 0xFFFACC15,
    val highlightColorArgb: Long = 0xFFEF4444,
    val backgroundColorArgb: Long = 0xD4121218,
    val showBackgroundPill: Boolean = true,
    val backgroundCornerRadiusDp: Float = 12f,
    val outlineEnabled: Boolean = true,
    val outlineColorArgb: Long = 0xFF0A0A0E,
    val outlineWidthDp: Float = 2.0f,
    val shadowStyle: CaptionShadowStyle = CaptionShadowStyle.SOFT_DROP,
    val shadowColorArgb: Long = 0xCC000000,
    val fontSizeSp: Float = 22f,
    val letterSpacingSp: Float = 0.2f,
    val lineHeightMultiplier: Float = 1.18f,
    val alignment: CaptionAlignment = CaptionAlignment.CENTER,
    val position: CaptionPosition = CaptionPosition.BOTTOM,
    val verticalOffsetRatio: Float = 0f,
    val respectSafeZone: Boolean = true,
    val uppercase: Boolean = false,
    val animation: CaptionAnimation = CaptionAnimation.POP_UP,
    val animationSpeed: Float = 1.0f,
    val animationIntensity: Float = 1.0f,
    val visualEffect: CaptionVisualEffect = CaptionVisualEffect.NONE,
    val effectDurationMs: Long = 280L,
    val effectIntensity: Float = 0.7f,
    val smartAiStylingEnabled: Boolean = true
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

data class SoftFilterSettings(
    val enabled: Boolean = true,
    val intensity: Float = 0.45f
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

enum class SubtitleFileFormat(val extension: String, val mimeType: String, val label: String) {
    SRT("srt", "application/x-subrip", "SRT (.srt)"),
    VTT("vtt", "text/vtt", "WebVTT (.vtt)")
}

data class SubtitleExportArtifact(
    val format: SubtitleFileFormat,
    val mode: CaptionMode,
    val fileName: String,
    val displayPath: String,
    val shareUri: Uri
)

data class ExportConfig(
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.VERTICAL_9_16,
    val resolution: ExportResolution = ExportResolution.HD_1080P,
    val quality: ExportQuality = ExportQuality.BALANCED,
    val platformPreset: ExportPlatformPreset = ExportPlatformPreset.YOUTUBE_SHORTS,
    val burnCaptions: Boolean = true,
    val includeAudioMix: Boolean = true,
    val exportCaptionMode: CaptionMode = CaptionMode.ENGLISH_TRANSLATION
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
    SOFT_FILTER("Soft Filter")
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
    val recommendedSoftFilter: SoftFilterSettings,
    val recommendedCaptionStyle: CaptionStyle? = null,
    val smartStyleReason: String = "",
    val isPlaceholderAi: Boolean,
    val aiStatusNotice: String
)

data class EditorSnapshot(
    val clips: List<ClipSegment>,
    val captions: List<CaptionSegment>,
    val captionMode: CaptionMode = CaptionMode.ENGLISH_TRANSLATION,
    val captionStyle: CaptionStyle,
    val musicPlacement: MusicPlacement,
    val softFilter: SoftFilterSettings,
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
