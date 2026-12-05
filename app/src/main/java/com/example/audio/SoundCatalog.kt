package com.example.audio

import com.example.model.CaptionAnimation
import com.example.model.CaptionFontOption
import com.example.model.CaptionPosition
import com.example.model.CaptionStyle
import com.example.model.MusicMood
import com.example.model.MusicTrackAsset
import com.example.model.SoundCategory
import com.example.model.SoundEffectAsset

object SoundCatalog {

    val soundEffects: List<SoundEffectAsset> = listOf(
        // FUNNY
        SoundEffectAsset(
            id = "sfx_funny_boing",
            name = "Cartoon Spring Boing",
            category = SoundCategory.FUNNY,
            moodTag = "Comedy",
            durationMs = 520L,
            description = "Bouncy pitch-bent spring pop ideal for punchlines and slip-ups."
        ),
        SoundEffectAsset(
            id = "sfx_funny_pop",
            name = "Bubble Pop Blip",
            category = SoundCategory.FUNNY,
            moodTag = "Reaction",
            durationMs = 260L,
            description = "Crisp upward pop for text reveals and cheeky facial expressions."
        ),
        SoundEffectAsset(
            id = "sfx_funny_whistle",
            name = "Slide Whistle Up",
            category = SoundCategory.FUNNY,
            moodTag = "Cartoon",
            durationMs = 640L,
            description = "Classic rising slide whistle for comedic surprise moments."
        ),
        SoundEffectAsset(
            id = "sfx_funny_rimshot",
            name = "Comedy Rimshot",
            category = SoundCategory.FUNNY,
            moodTag = "Punchline",
            durationMs = 820L,
            description = "Snappy snare-tom-cymbal hit right after a witty joke."
        ),
        SoundEffectAsset(
            id = "sfx_funny_meme_bonk",
            name = "Meme Wood Bonk",
            category = SoundCategory.FUNNY,
            moodTag = "Meme",
            durationMs = 380L,
            description = "Hollow percussive knock tailored for meme cutaways."
        ),

        // SUSPENSE
        SoundEffectAsset(
            id = "sfx_suspense_riser",
            name = "Cinematic Riser Sweep",
            category = SoundCategory.SUSPENSE,
            moodTag = "Build-Up",
            durationMs = 1400L,
            description = "Ascending harmonic tension riser leading into a big reveal."
        ),
        SoundEffectAsset(
            id = "sfx_suspense_drone",
            name = "Mystery Sub Drone",
            category = SoundCategory.SUSPENSE,
            moodTag = "Mystery",
            durationMs = 1600L,
            description = "Dark detuned low-end atmosphere for investigative storytelling."
        ),
        SoundEffectAsset(
            id = "sfx_suspense_tick",
            name = "Countdown Clock Pulse",
            category = SoundCategory.SUSPENSE,
            moodTag = "Tension",
            durationMs = 1100L,
            description = "Tight rhythmic ticking pulse for high-stakes countdowns."
        ),
        SoundEffectAsset(
            id = "sfx_suspense_shimmer",
            name = "Eerie Glass Shimmer",
            category = SoundCategory.SUSPENSE,
            moodTag = "Atmospheric",
            durationMs = 1250L,
            description = "High metallic resonance for mysterious plot twists."
        ),
        SoundEffectAsset(
            id = "sfx_suspense_braam",
            name = "Dramatic Brass Braam",
            category = SoundCategory.SUSPENSE,
            moodTag = "Dramatic",
            durationMs = 1150L,
            description = "Deep trailer-style harmonic blast for dramatic cliffhangers."
        ),

        // SCARY & TENSION
        SoundEffectAsset(
            id = "sfx_scary_heartbeat",
            name = "Double Heartbeat Thump",
            category = SoundCategory.SCARY_TENSION,
            moodTag = "Heartbeat",
            durationMs = 980L,
            description = "Deep realistic lub-dub pulse to heighten suspense and fear."
        ),
        SoundEffectAsset(
            id = "sfx_scary_sting",
            name = "Horror String Sting",
            category = SoundCategory.SCARY_TENSION,
            moodTag = "Horror",
            durationMs = 780L,
            description = "Sharp dissonant screech accent for sudden shock beats."
        ),
        SoundEffectAsset(
            id = "sfx_scary_impact",
            name = "Sudden Dark Slam",
            category = SoundCategory.SCARY_TENSION,
            moodTag = "Impact",
            durationMs = 740L,
            description = "Heavy sub-impact hit with dark metallic decay."
        ),
        SoundEffectAsset(
            id = "sfx_scary_whisper",
            name = "Shadow Breath Sweep",
            category = SoundCategory.SCARY_TENSION,
            moodTag = "Atmosphere",
            durationMs = 1300L,
            description = "Filtered eerie air sweep for creepy transitions."
        ),
        SoundEffectAsset(
            id = "sfx_scary_rumble",
            name = "Deep Dread Rumble",
            category = SoundCategory.SCARY_TENSION,
            moodTag = "Tension",
            durationMs = 1500L,
            description = "Subterranean low-frequency pressure build."
        ),

        // SAD & EMOTIONAL
        SoundEffectAsset(
            id = "sfx_sad_piano",
            name = "Emotional Minor Piano",
            category = SoundCategory.SAD_EMOTIONAL,
            moodTag = "Piano",
            durationMs = 1650L,
            description = "Warm reverberant minor chord strike for heartfelt moments."
        ),
        SoundEffectAsset(
            id = "sfx_sad_swell",
            name = "Soft Cello Swell",
            category = SoundCategory.SAD_EMOTIONAL,
            moodTag = "Cinematic",
            durationMs = 1550L,
            description = "Gentle warm bowed pad rising softly underneath dialogue."
        ),
        SoundEffectAsset(
            id = "sfx_sad_harp",
            name = "Reflective Harp Arpeggio",
            category = SoundCategory.SAD_EMOTIONAL,
            moodTag = "Emotional",
            durationMs = 1200L,
            description = "Delicate descending harp notes for nostalgic transitions."
        ),
        SoundEffectAsset(
            id = "sfx_sad_ambience",
            name = "Rain & Warmth Air",
            category = SoundCategory.SAD_EMOTIONAL,
            moodTag = "Ambience",
            durationMs = 1500L,
            description = "Soft atmospheric wash for quiet reflective pauses."
        ),
        SoundEffectAsset(
            id = "sfx_sad_chime",
            name = "Memory Glass Bell",
            category = SoundCategory.SAD_EMOTIONAL,
            moodTag = "Transition",
            durationMs = 1100L,
            description = "Tender bell tone marking an emotional realization."
        ),

        // ACTION & GAMING
        SoundEffectAsset(
            id = "sfx_action_impact",
            name = "Cinematic Sub Impact",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "Impact",
            durationMs = 760L,
            description = "Punchy low-end hit with crisp transient crack for highlights."
        ),
        SoundEffectAsset(
            id = "sfx_action_explosion",
            name = "Synth Boom Blast",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "Explosion",
            durationMs = 950L,
            description = "Original synthesized kinetic blast for epic action climaxes."
        ),
        SoundEffectAsset(
            id = "sfx_action_victory",
            name = "Victory Fanfare Chime",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "Victory",
            durationMs = 880L,
            description = "Bright triumphant major chord flourish for wins & milestones."
        ),
        SoundEffectAsset(
            id = "sfx_action_powerup",
            name = "Gaming Level-Up",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "Gaming",
            durationMs = 580L,
            description = "Rapid arcade synth arpeggio for clutch plays and streaks."
        ),
        SoundEffectAsset(
            id = "sfx_action_laser",
            name = "Hyper Kinetic Zap",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "Sci-Fi",
            durationMs = 420L,
            description = "High-energy frequency zap for fast-paced gaming edits."
        ),

        // TRANSITIONS
        SoundEffectAsset(
            id = "sfx_trans_whoosh",
            name = "Pro Air Whoosh",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Whoosh",
            durationMs = 520L,
            description = "Smooth Doppler air pass for clean scene cuts and zoom-ins."
        ),
        SoundEffectAsset(
            id = "sfx_trans_swish",
            name = "Fast Whip Swish",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Swish",
            durationMs = 310L,
            description = "Snappy whip-pan swish for rapid Shorts/Reels jump cuts."
        ),
        SoundEffectAsset(
            id = "sfx_trans_glitch",
            name = "Digital Glitch Stutter",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Glitch",
            durationMs = 460L,
            description = "Crisp bit-crushed cyber stutter for tech & gaming cuts."
        ),
        SoundEffectAsset(
            id = "sfx_trans_bassdrop",
            name = "808 Sub Bass Drop",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Bass Drop",
            durationMs = 920L,
            description = "Pitch-diving sub drop that locks viewers into the beat."
        ),
        SoundEffectAsset(
            id = "sfx_trans_riser_hit",
            name = "Riser to Impact Cut",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Riser",
            durationMs = 850L,
            description = "Tight upward suction leading straight into a clean hit."
        )
    )

    val musicTracks: List<MusicTrackAsset> = listOf(
        MusicTrackAsset(
            id = "bgm_neon_pulse",
            title = "Neon Pulse Drive",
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
        )
    )

    val captionStylePresets: List<CaptionStyle> = listOf(
        CaptionStyle(
            presetName = "Viral Neon",
            font = CaptionFontOption.MONTSERRAT,
            textColorArgb = 0xFFFFFFFF,
            highlightColorArgb = 0xFF22D3EE,
            backgroundColorArgb = 0xB8080A16,
            fontSizeSp = 22f,
            position = CaptionPosition.BOTTOM,
            animation = CaptionAnimation.KARAOKE_GLOW,
            uppercase = false,
            showBackgroundPill = true
        ),
        CaptionStyle(
            presetName = "Creator Pop",
            font = CaptionFontOption.BANGERS,
            textColorArgb = 0xFFFFFBEB,
            highlightColorArgb = 0xFFFACC15,
            backgroundColorArgb = 0xCC11111B,
            fontSizeSp = 26f,
            position = CaptionPosition.CENTER,
            animation = CaptionAnimation.POP,
            uppercase = true,
            showBackgroundPill = true
        ),
        CaptionStyle(
            presetName = "Cyber Violet",
            font = CaptionFontOption.SPACE_GROTESK,
            textColorArgb = 0xFFF5F3FF,
            highlightColorArgb = 0xFFC084FC,
            backgroundColorArgb = 0xC4150B2E,
            fontSizeSp = 21f,
            position = CaptionPosition.BOTTOM,
            animation = CaptionAnimation.SLIDE_UP,
            uppercase = false,
            showBackgroundPill = true
        ),
        CaptionStyle(
            presetName = "Minimal Cinema",
            font = CaptionFontOption.PLUS_JAKARTA,
            textColorArgb = 0xFFF8FAFC,
            highlightColorArgb = 0xFF38BDF8,
            backgroundColorArgb = 0x66000000,
            fontSizeSp = 19f,
            position = CaptionPosition.BOTTOM,
            animation = CaptionAnimation.NONE,
            uppercase = false,
            showBackgroundPill = false
        ),
        CaptionStyle(
            presetName = "Tech Mono",
            font = CaptionFontOption.JETBRAINS_MONO,
            textColorArgb = 0xFFE2E8F0,
            highlightColorArgb = 0xFF34D399,
            backgroundColorArgb = 0xD0060B12,
            fontSizeSp = 18f,
            position = CaptionPosition.TOP,
            animation = CaptionAnimation.TYPEWRITER,
            uppercase = true,
            showBackgroundPill = true
        )
    )

    fun findSfxById(id: String): SoundEffectAsset? = soundEffects.find { it.id == id }
    fun findMusicById(id: String?): MusicTrackAsset? = musicTracks.find { it.id == id }
}
