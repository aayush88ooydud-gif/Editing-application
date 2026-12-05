package com.example.audio

import com.example.model.CaptionAlignment
import com.example.model.CaptionAnimation
import com.example.model.CaptionFontOption
import com.example.model.CaptionPosition
import com.example.model.CaptionShadowStyle
import com.example.model.CaptionStyle
import com.example.model.CaptionVisualEffect
import com.example.model.SceneEmotion

/**
 * 13 ready-made professional caption presets plus Smart AI style recommendation rules.
 */
object CaptionPresetsCatalog {

    val presets: List<CaptionStyle> = listOf(
        // 1. Gaming Shorts
        CaptionStyle(
            presetName = "Gaming Shorts",
            font = CaptionFontOption.ANTON,
            textColorArgb = 0xFFFFFFFF,
            useGradientText = true,
            gradientEndColorArgb = 0xFF38BDF8,
            highlightColorArgb = 0xFFFACC15,
            backgroundColorArgb = 0xD80A0C14,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 10f,
            outlineEnabled = true,
            outlineColorArgb = 0xFF000000,
            outlineWidthDp = 3.2f,
            shadowStyle = CaptionShadowStyle.DEEP_3D,
            shadowColorArgb = 0xEE000000,
            fontSizeSp = 26f,
            letterSpacingSp = 0.6f,
            position = CaptionPosition.CENTER,
            uppercase = true,
            animation = CaptionAnimation.POP_UP,
            animationSpeed = 1.25f,
            animationIntensity = 1.2f,
            visualEffect = CaptionVisualEffect.RGB_SPLIT,
            effectDurationMs = 240L,
            effectIntensity = 0.72f
        ),
        // 2. Funny Videos
        CaptionStyle(
            presetName = "Funny Videos",
            font = CaptionFontOption.FREDOKA,
            textColorArgb = 0xFFFFFBEB,
            highlightColorArgb = 0xFFFB923C,
            backgroundColorArgb = 0xDC1C1917,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 18f,
            outlineEnabled = true,
            outlineColorArgb = 0xFF0C0A09,
            outlineWidthDp = 2.6f,
            shadowStyle = CaptionShadowStyle.HARD_CINEMA,
            fontSizeSp = 24f,
            position = CaptionPosition.BOTTOM,
            uppercase = false,
            animation = CaptionAnimation.BOUNCE,
            animationSpeed = 1.2f,
            animationIntensity = 1.15f,
            visualEffect = CaptionVisualEffect.HIGHLIGHT_BACKGROUND,
            effectDurationMs = 260L,
            effectIntensity = 0.65f
        ),
        // 3. Meme Captions
        CaptionStyle(
            presetName = "Meme Captions",
            font = CaptionFontOption.BANGERS,
            textColorArgb = 0xFFFFFFFF,
            highlightColorArgb = 0xFFFDE047,
            backgroundColorArgb = 0x00000000,
            showBackgroundPill = false,
            outlineEnabled = true,
            outlineColorArgb = 0xFF000000,
            outlineWidthDp = 3.8f,
            shadowStyle = CaptionShadowStyle.HARD_CINEMA,
            fontSizeSp = 28f,
            letterSpacingSp = 1.0f,
            position = CaptionPosition.TOP,
            uppercase = true,
            animation = CaptionAnimation.ELASTIC,
            animationSpeed = 1.15f,
            animationIntensity = 1.25f,
            visualEffect = CaptionVisualEffect.TEXT_SHAKE,
            effectDurationMs = 220L,
            effectIntensity = 0.55f
        ),
        // 4. Podcast Captions
        CaptionStyle(
            presetName = "Podcast Captions",
            font = CaptionFontOption.PLUS_JAKARTA,
            textColorArgb = 0xFF18181B,
            highlightColorArgb = 0xFFDC2626,
            backgroundColorArgb = 0xF5FFFFFF,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 14f,
            outlineEnabled = false,
            shadowStyle = CaptionShadowStyle.SOFT_DROP,
            shadowColorArgb = 0x44000000,
            fontSizeSp = 21f,
            letterSpacingSp = 0.1f,
            position = CaptionPosition.LOWER_THIRD,
            uppercase = false,
            animation = CaptionAnimation.KARAOKE_HIGHLIGHT,
            animationSpeed = 1.0f,
            animationIntensity = 0.85f,
            visualEffect = CaptionVisualEffect.NONE
        ),
        // 5. Cinematic Captions
        CaptionStyle(
            presetName = "Cinematic Captions",
            font = CaptionFontOption.BARLOW_CONDENSED,
            textColorArgb = 0xFFF8FAFC,
            highlightColorArgb = 0xFFFCA5A5,
            backgroundColorArgb = 0x66000000,
            showBackgroundPill = false,
            outlineEnabled = false,
            shadowStyle = CaptionShadowStyle.SOFT_DROP,
            shadowColorArgb = 0xDD000000,
            fontSizeSp = 22f,
            letterSpacingSp = 1.6f,
            position = CaptionPosition.BOTTOM,
            uppercase = true,
            animation = CaptionAnimation.FADE_IN,
            animationSpeed = 0.8f,
            animationIntensity = 0.8f,
            visualEffect = CaptionVisualEffect.CINEMATIC_LIGHT,
            effectDurationMs = 450L,
            effectIntensity = 0.6f
        ),
        // 6. Motivational Reels
        CaptionStyle(
            presetName = "Motivational Reels",
            font = CaptionFontOption.BEBAS_NEUE,
            textColorArgb = 0xFFFFFFFF,
            useGradientText = true,
            gradientEndColorArgb = 0xFFF59E0B,
            highlightColorArgb = 0xFFFACC15,
            backgroundColorArgb = 0xCC09090B,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 8f,
            outlineEnabled = true,
            outlineColorArgb = 0xFF000000,
            outlineWidthDp = 2.4f,
            shadowStyle = CaptionShadowStyle.DEEP_3D,
            fontSizeSp = 27f,
            letterSpacingSp = 1.2f,
            position = CaptionPosition.CENTER,
            uppercase = true,
            animation = CaptionAnimation.ZOOM_IN,
            animationSpeed = 1.05f,
            animationIntensity = 1.1f,
            visualEffect = CaptionVisualEffect.LIGHT_SWEEP,
            effectDurationMs = 360L,
            effectIntensity = 0.75f
        ),
        // 7. Storytelling
        CaptionStyle(
            presetName = "Storytelling",
            font = CaptionFontOption.PLAYFAIR_DISPLAY,
            textColorArgb = 0xFFFFFBF2,
            highlightColorArgb = 0xFFF59E0B,
            backgroundColorArgb = 0xA8141010,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 16f,
            outlineEnabled = false,
            shadowStyle = CaptionShadowStyle.SOFT_DROP,
            fontSizeSp = 21f,
            letterSpacingSp = 0.3f,
            lineHeightMultiplier = 1.25f,
            position = CaptionPosition.LOWER_THIRD,
            uppercase = false,
            animation = CaptionAnimation.WORD_REVEAL,
            animationSpeed = 0.9f,
            animationIntensity = 0.85f,
            visualEffect = CaptionVisualEffect.GLOW_PULSE,
            effectDurationMs = 400L,
            effectIntensity = 0.5f
        ),
        // 8. Reaction Videos
        CaptionStyle(
            presetName = "Reaction Videos",
            font = CaptionFontOption.ARCHIVO_BLACK,
            textColorArgb = 0xFFFFFFFF,
            highlightColorArgb = 0xFFEF4444,
            backgroundColorArgb = 0xE0111116,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 14f,
            outlineEnabled = true,
            outlineColorArgb = 0xFF000000,
            outlineWidthDp = 2.8f,
            shadowStyle = CaptionShadowStyle.HARD_CINEMA,
            fontSizeSp = 24f,
            position = CaptionPosition.BOTTOM,
            uppercase = true,
            animation = CaptionAnimation.SHAKE,
            animationSpeed = 1.2f,
            animationIntensity = 1.0f,
            visualEffect = CaptionVisualEffect.FLASH_TRANSITION,
            effectDurationMs = 200L,
            effectIntensity = 0.65f
        ),
        // 9. Educational Videos
        CaptionStyle(
            presetName = "Educational Videos",
            font = CaptionFontOption.INTER,
            textColorArgb = 0xFFF8FAFC,
            highlightColorArgb = 0xFF38BDF8,
            backgroundColorArgb = 0xE60F172A,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 10f,
            outlineEnabled = false,
            shadowStyle = CaptionShadowStyle.SOFT_DROP,
            fontSizeSp = 20f,
            letterSpacingSp = 0.15f,
            alignment = CaptionAlignment.LEFT,
            position = CaptionPosition.BOTTOM,
            uppercase = false,
            animation = CaptionAnimation.HIGHLIGHT_SWEEP,
            animationSpeed = 1.0f,
            animationIntensity = 0.85f,
            visualEffect = CaptionVisualEffect.HIGHLIGHT_BACKGROUND,
            effectDurationMs = 260L,
            effectIntensity = 0.6f
        ),
        // 10. Vlog Captions
        CaptionStyle(
            presetName = "Vlog Captions",
            font = CaptionFontOption.POPPINS,
            textColorArgb = 0xFFFFFFFF,
            highlightColorArgb = 0xFF34D399,
            backgroundColorArgb = 0xB818181B,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 20f,
            outlineEnabled = false,
            shadowStyle = CaptionShadowStyle.SOFT_DROP,
            fontSizeSp = 21f,
            position = CaptionPosition.BOTTOM,
            uppercase = false,
            animation = CaptionAnimation.SLIDE_UP,
            animationSpeed = 1.0f,
            animationIntensity = 0.9f,
            visualEffect = CaptionVisualEffect.NONE
        ),
        // 11. YouTube Shorts
        CaptionStyle(
            presetName = "YouTube Shorts",
            font = CaptionFontOption.MONTSERRAT,
            textColorArgb = 0xFFFFFFFF,
            highlightColorArgb = 0xFFEF4444,
            backgroundColorArgb = 0xDC121218,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 12f,
            outlineEnabled = true,
            outlineColorArgb = 0xFF000000,
            outlineWidthDp = 2.4f,
            shadowStyle = CaptionShadowStyle.SOFT_DROP,
            fontSizeSp = 23f,
            position = CaptionPosition.BOTTOM,
            uppercase = false,
            animation = CaptionAnimation.POP_UP,
            animationSpeed = 1.1f,
            animationIntensity = 1.05f,
            visualEffect = CaptionVisualEffect.OUTLINE_ANIMATION,
            effectDurationMs = 240L,
            effectIntensity = 0.6f
        ),
        // 12. Instagram Reels
        CaptionStyle(
            presetName = "Instagram Reels",
            font = CaptionFontOption.LEAGUE_SPARTAN,
            textColorArgb = 0xFFFFFFFF,
            useGradientText = true,
            gradientEndColorArgb = 0xFFF472B6,
            highlightColorArgb = 0xFFFACC15,
            backgroundColorArgb = 0xCC18181B,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 16f,
            outlineEnabled = true,
            outlineColorArgb = 0xFF0A0A0F,
            outlineWidthDp = 2.2f,
            shadowStyle = CaptionShadowStyle.NEON_BLOOM,
            shadowColorArgb = 0xCCEC4899,
            fontSizeSp = 23f,
            position = CaptionPosition.LOWER_THIRD,
            uppercase = false,
            animation = CaptionAnimation.SCALE_UP,
            animationSpeed = 1.05f,
            animationIntensity = 1.0f,
            visualEffect = CaptionVisualEffect.NEON_GLOW,
            effectDurationMs = 300L,
            effectIntensity = 0.65f
        ),
        // 13. TikTok Videos
        CaptionStyle(
            presetName = "TikTok Videos",
            font = CaptionFontOption.OSWALD,
            textColorArgb = 0xFFFFFFFF,
            highlightColorArgb = 0xFF22D3EE,
            backgroundColorArgb = 0xD809090B,
            showBackgroundPill = true,
            backgroundCornerRadiusDp = 10f,
            outlineEnabled = true,
            outlineColorArgb = 0xFF000000,
            outlineWidthDp = 2.6f,
            shadowStyle = CaptionShadowStyle.HARD_CINEMA,
            fontSizeSp = 24f,
            position = CaptionPosition.CENTER,
            uppercase = true,
            animation = CaptionAnimation.DYNAMIC_TRANSITION,
            animationSpeed = 1.15f,
            animationIntensity = 1.1f,
            visualEffect = CaptionVisualEffect.RGB_SPLIT,
            effectDurationMs = 220L,
            effectIntensity = 0.6f
        )
    )

    fun findByName(name: String): CaptionStyle? =
        presets.firstOrNull { it.presetName.equals(name, ignoreCase = true) }

    /**
     * Smart AI Caption Styling: maps detected video emotion & content style to a readable,
     * high-retention preset without over-cluttering normal dialogue.
     */
    fun smartRecommendStyle(emotion: SceneEmotion, suggestedPresetName: String? = null): Pair<CaptionStyle, String> {
        val byHint = suggestedPresetName?.let { hint ->
            presets.firstOrNull { it.presetName.contains(hint, ignoreCase = true) || hint.contains(it.presetName, ignoreCase = true) }
        }
        if (byHint != null) {
            return byHint.copy(smartAiStylingEnabled = true) to
                "Smart AI matched \"${byHint.presetName}\" for your video's speech tone & pacing."
        }
        val (presetName, reason) = when (emotion) {
            SceneEmotion.FUNNY -> "Funny Videos" to "Funny cadence detected — applied bouncy readable highlights."
            SceneEmotion.ACTION_EXCITEMENT -> "Gaming Shorts" to "High-energy action detected — applied bold dynamic pop-up style."
            SceneEmotion.SAD_EMOTIONAL -> "Cinematic Captions" to "Emotional tone detected — applied clean smooth fade subtitles."
            SceneEmotion.DRAMATIC -> "Motivational Reels" to "Dramatic highlight arc detected — applied bold focus zoom style."
            SceneEmotion.SUSPENSE, SceneEmotion.SCARY_TENSION -> "Storytelling" to "Suspenseful pacing detected — applied word-by-word storytelling reveal."
            SceneEmotion.NEUTRAL -> "Podcast Captions" to "Clear natural speech detected — applied clean minimal readable subtitles."
        }
        val chosen = findByName(presetName) ?: presets.first()
        return chosen.copy(smartAiStylingEnabled = true) to reason
    }
}
