package com.example.audio

import com.example.model.CaptionAnimation
import com.example.model.CaptionFontOption
import com.example.model.CaptionPosition
import com.example.model.CaptionStyle
import com.example.model.MusicMood
import com.example.model.MusicTrackAsset

object SoundCatalog {

    val musicTracks: List<MusicTrackAsset> = listOf(
        MusicTrackAsset(
            id = "bgm_podcast_talk_real",
            title = "Podcast & Talk Groove",
            mood = MusicMood.LOFI_CHILL,
            bpm = 96,
            keySignature = "C Major",
            description = "Warm real background track crafted to sit effortlessly behind English speech and interviews.",
            licenseLabel = "Bundled Real Audio • Royalty-Free",
            assetPath = "music/bgm_podcast_talk_real.mp3"
        ),
        MusicTrackAsset(
            id = "bgm_neon_pulse",
            title = "Studio Pulse Drive",
            mood = MusicMood.UPBEAT_REELS,
            bpm = 122,
            keySignature = "A Minor",
            description = "Energetic synth pulse crafted for high-retention Shorts & Reels."
        ),
        MusicTrackAsset(
            id = "bgm_horizon_epic",
            title = "Horizon Cinematic Rise",
            mood = MusicMood.CINEMATIC_EPIC,
            bpm = 96,
            keySignature = "D Minor",
            description = "Wide cinematic pads and rhythmic sub-pulses for dramatic storytelling."
        ),
        MusicTrackAsset(
            id = "bgm_rain_keys",
            title = "Velvet Emotional Keys",
            mood = MusicMood.EMOTIONAL_PIANO,
            bpm = 74,
            keySignature = "C Minor",
            description = "Warm gentle piano progression that stays clear beneath vocals."
        ),
        MusicTrackAsset(
            id = "bgm_shadow_corridor",
            title = "Shadow Suspense Pulse",
            mood = MusicMood.DARK_SUSPENSE,
            bpm = 88,
            keySignature = "F# Minor",
            description = "Tense rhythmic bass & atmospheric harmonics for mystery clips."
        ),
        MusicTrackAsset(
            id = "bgm_midnight_lofi",
            title = "Midnight Lo-Fi Flow",
            mood = MusicMood.LOFI_CHILL,
            bpm = 82,
            keySignature = "G Major",
            description = "Relaxed mellow Rhodes-style chords ideal for vlogs & tutorials."
        ),
        MusicTrackAsset(
            id = "bgm_cyber_arena",
            title = "Cyber Arena Hype",
            mood = MusicMood.GAMING_HYPE,
            bpm = 132,
            keySignature = "E Minor",
            description = "High-tempo electric synth bassline for gaming & action highlights."
        ),
        MusicTrackAsset(
            id = "bgm_comedy_bounce",
            title = "Quirky Pizzicato Bounce",
            mood = MusicMood.COMEDY_QUIRKY,
            bpm = 116,
            keySignature = "C Major",
            description = "Playful bouncy staccato plucks tailor-made for comedy skits & reels."
        ),
        MusicTrackAsset(
            id = "bgm_trap_drift",
            title = "Midnight 808 Drift",
            mood = MusicMood.TRAP_PHONK,
            bpm = 136,
            keySignature = "G Minor",
            description = "Hard-hitting 808 bass bounce for car edits, gym clips & viral cuts."
        ),
        MusicTrackAsset(
            id = "bgm_skyline_vlog",
            title = "Sunny Daylight Vlog",
            mood = MusicMood.TROPICAL_VLOG,
            bpm = 108,
            keySignature = "F Major",
            description = "Bright upbeat tropical synth chords for travel & lifestyle reels."
        ),
        MusicTrackAsset(
            id = "bgm_golden_acoustic",
            title = "Golden Hour Acoustic",
            mood = MusicMood.ACOUSTIC_WARM,
            bpm = 92,
            keySignature = "D Major",
            description = "Warm plucked harmonic arpeggios for storytelling and day-in-the-life clips."
        ),
        MusicTrackAsset(
            id = "bgm_future_tech",
            title = "Future Tech Pulse",
            mood = MusicMood.TECH_FUTURE,
            bpm = 118,
            keySignature = "B Minor",
            description = "Clean crisp arpeggiated synth groove for gadget reviews and explainers."
        ),
        MusicTrackAsset(
            id = "bgm_haunted_tension",
            title = "Deep Sub Tension",
            mood = MusicMood.HORROR_AMBIENCE,
            bpm = 66,
            keySignature = "C# Minor",
            description = "Slow unsettling low drone and eerie high tones for thrillers & crime stories."
        )
    )

    val captionStylePresets: List<CaptionStyle> = listOf(
        CaptionStyle(
            presetName = "Red Studio Pop",
            font = CaptionFontOption.MONTSERRAT,
            textColorArgb = 0xFFFFFFFF,
            highlightColorArgb = 0xFFEF4444,
            backgroundColorArgb = 0xDC121218,
            fontSizeSp = 22f,
            position = CaptionPosition.BOTTOM,
            animation = CaptionAnimation.POP,
            uppercase = false,
            showBackgroundPill = true
        ),
        CaptionStyle(
            presetName = "White & Red Pill",
            font = CaptionFontOption.SPACE_GROTESK,
            textColorArgb = 0xFF18181B,
            highlightColorArgb = 0xFFDC2626,
            backgroundColorArgb = 0xF5FFFFFF,
            fontSizeSp = 21f,
            position = CaptionPosition.BOTTOM,
            animation = CaptionAnimation.KARAOKE_GLOW,
            uppercase = false,
            showBackgroundPill = true
        ),
        CaptionStyle(
            presetName = "YouTube Punch",
            font = CaptionFontOption.BANGERS,
            textColorArgb = 0xFFFFFBEB,
            highlightColorArgb = 0xFFFACC15,
            backgroundColorArgb = 0xD414141A,
            fontSizeSp = 26f,
            position = CaptionPosition.CENTER,
            animation = CaptionAnimation.POP,
            uppercase = true,
            showBackgroundPill = true
        ),
        CaptionStyle(
            presetName = "Clean Cinema",
            font = CaptionFontOption.PLUS_JAKARTA,
            textColorArgb = 0xFFFFFFFF,
            highlightColorArgb = 0xFFF87171,
            backgroundColorArgb = 0x66000000,
            fontSizeSp = 20f,
            position = CaptionPosition.BOTTOM,
            animation = CaptionAnimation.SLIDE_UP,
            uppercase = false,
            showBackgroundPill = false
        ),
        CaptionStyle(
            presetName = "Typewriter Pro",
            font = CaptionFontOption.JETBRAINS_MONO,
            textColorArgb = 0xFFF8FAFC,
            highlightColorArgb = 0xFFEF4444,
            backgroundColorArgb = 0xD9111116,
            fontSizeSp = 18f,
            position = CaptionPosition.TOP,
            animation = CaptionAnimation.TYPEWRITER,
            uppercase = true,
            showBackgroundPill = true
        )
    )

    fun findMusicById(id: String?): MusicTrackAsset? = musicTracks.find { it.id == id }
}
