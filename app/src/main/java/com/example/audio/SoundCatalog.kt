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
        // ================= FUNNY & MEME (12) =================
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
            id = "sfx_funny_whistle_down",
            name = "Slide Whistle Fail",
            category = SoundCategory.FUNNY,
            moodTag = "Fail",
            durationMs = 660L,
            description = "Descending cartoon slide whistle for awkward drops and bloopers."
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
        SoundEffectAsset(
            id = "sfx_funny_sad_trombone",
            name = "Sad Trombone Wah-Wah",
            category = SoundCategory.FUNNY,
            moodTag = "Fail",
            durationMs = 1350L,
            description = "Four-note descending comedy brass groan for hilarious fails."
        ),
        SoundEffectAsset(
            id = "sfx_funny_cartoon_slip",
            name = "Cartoon Slip & Thud",
            category = SoundCategory.FUNNY,
            moodTag = "Slapstick",
            durationMs = 740L,
            description = "Rapid upward banana-peel zip ending in a comic floor thud."
        ),
        SoundEffectAsset(
            id = "sfx_funny_record_scratch",
            name = "Record Scratch Freeze",
            category = SoundCategory.FUNNY,
            moodTag = "Plot Freeze",
            durationMs = 560L,
            description = "Sharp vinyl record halt for sudden freeze-frame storytelling."
        ),
        SoundEffectAsset(
            id = "sfx_funny_airhorn",
            name = "Hype Airhorn Burst",
            category = SoundCategory.FUNNY,
            moodTag = "Meme Hype",
            durationMs = 880L,
            description = "Triple-stutter celebratory horn blast for viral punchlines."
        ),
        SoundEffectAsset(
            id = "sfx_funny_clown_honk",
            name = "Double Clown Honk",
            category = SoundCategory.FUNNY,
            moodTag = "Silly",
            durationMs = 460L,
            description = "Playful double nasal honk for roasting or goofy mistakes."
        ),
        SoundEffectAsset(
            id = "sfx_funny_quack",
            name = "Comic Quack Bloop",
            category = SoundCategory.FUNNY,
            moodTag = "Censor",
            durationMs = 340L,
            description = "Punchy comic duck quack great for playful bleeps and reactions."
        ),

        // ================= SUSPENSE (8) =================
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
        SoundEffectAsset(
            id = "sfx_suspense_plot_twist",
            name = "Plot Twist Boom",
            category = SoundCategory.SUSPENSE,
            moodTag = "Reveal",
            durationMs = 960L,
            description = "Sub-drop combined with a dark bell chime for shocking reveals."
        ),
        SoundEffectAsset(
            id = "sfx_suspense_tension_build",
            name = "Accelerating Pulse Build",
            category = SoundCategory.SUSPENSE,
            moodTag = "Build-Up",
            durationMs = 1500L,
            description = "Speeding low-end throb that pulls viewers to the edge of their seat."
        ),
        SoundEffectAsset(
            id = "sfx_suspense_detective_pluck",
            name = "Mystery Bass Pluck",
            category = SoundCategory.SUSPENSE,
            moodTag = "Sleuth",
            durationMs = 1050L,
            description = "Stealthy four-note sneaking bass walk for secret reveals."
        ),

        // ================= SCARY & TENSION (8) =================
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
        SoundEffectAsset(
            id = "sfx_scary_creaky_door",
            name = "Creaky Door Groan",
            category = SoundCategory.SCARY_TENSION,
            moodTag = "Creepy",
            durationMs = 1220L,
            description = "Slow wooden hinge groan for eerie hallway or spooky story edits."
        ),
        SoundEffectAsset(
            id = "sfx_scary_radio_static",
            name = "Ghost Radio Static",
            category = SoundCategory.SCARY_TENSION,
            moodTag = "Glitch Horror",
            durationMs = 980L,
            description = "Crackling dead-channel radio hiss for found-footage tension."
        ),
        SoundEffectAsset(
            id = "sfx_scary_jumpscare",
            name = "Jump Scare Shriek",
            category = SoundCategory.SCARY_TENSION,
            moodTag = "Shock",
            durationMs = 860L,
            description = "Explosive dissonant sting + sub hit for sudden horror climaxes."
        ),

        // ================= SAD & EMOTIONAL (8) =================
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
        SoundEffectAsset(
            id = "sfx_sad_violin",
            name = "Lonely Violin Glide",
            category = SoundCategory.SAD_EMOTIONAL,
            moodTag = "Strings",
            durationMs = 1480L,
            description = "Expressive descending vibrato string note for poignant drama."
        ),
        SoundEffectAsset(
            id = "sfx_sad_thunder",
            name = "Distant Storm Rumble",
            category = SoundCategory.SAD_EMOTIONAL,
            moodTag = "Moody",
            durationMs = 1650L,
            description = "Soft rolling far-off thunder wash for melancholic cutaways."
        ),
        SoundEffectAsset(
            id = "sfx_sad_vinyl",
            name = "Warm Nostalgia Crackle",
            category = SoundCategory.SAD_EMOTIONAL,
            moodTag = "Flashback",
            durationMs = 1400L,
            description = "Lo-fi vinyl dust crackle with warm chords for flashback scenes."
        ),

        // ================= ACTION & GAMING (10) =================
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
        SoundEffectAsset(
            id = "sfx_action_sword_clash",
            name = "Blade Metal Clash",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "Combat",
            durationMs = 640L,
            description = "Sharp steel-on-steel metallic ring for anime and action edits."
        ),
        SoundEffectAsset(
            id = "sfx_action_coin",
            name = "Arcade Coin Collect",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "Arcade",
            durationMs = 360L,
            description = "Crisp two-tone retro pickup ding for points and bonuses."
        ),
        SoundEffectAsset(
            id = "sfx_action_gameover",
            name = "8-Bit Game Over",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "Retro Fail",
            durationMs = 980L,
            description = "Classic descending chiptune defeat melody for gaming fails."
        ),
        SoundEffectAsset(
            id = "sfx_action_shield_charge",
            name = "Power Shield Charge",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "Energy",
            durationMs = 820L,
            description = "Rising harmonic plasma charge for power-ups and ultimate moves."
        ),
        SoundEffectAsset(
            id = "sfx_action_headshot_ping",
            name = "Clutch Hitmarker Ping",
            category = SoundCategory.ACTION_GAMING,
            moodTag = "FPS",
            durationMs = 340L,
            description = "Snappy metallic hit-confirm ping for FPS montage highlights."
        ),

        // ================= TRANSITIONS (10) =================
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
        ),
        SoundEffectAsset(
            id = "sfx_trans_reverse_cymbal",
            name = "Reverse Cymbal Suck",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Sweep",
            durationMs = 920L,
            description = "Bright reversed metallic swell into a crisp cut point."
        ),
        SoundEffectAsset(
            id = "sfx_trans_tape_rewind",
            name = "Tape Rewind Zip",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Rewind",
            durationMs = 540L,
            description = "High-speed analog cassette rewind for flashbacks and recaps."
        ),
        SoundEffectAsset(
            id = "sfx_trans_camera_shutter",
            name = "DSLR Camera Shutter",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Freeze Frame",
            durationMs = 280L,
            description = "Crisp mechanical photo snap for screenshot overlays and stills."
        ),
        SoundEffectAsset(
            id = "sfx_trans_vinyl_down",
            name = "Turntable Power Down",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Slowdown",
            durationMs = 760L,
            description = "Pitch-slowing tape stop effect for abrupt comedic pauses."
        ),
        SoundEffectAsset(
            id = "sfx_trans_page_flip",
            name = "Quick Page Flip",
            category = SoundCategory.TRANSITIONS,
            moodTag = "Slide",
            durationMs = 340L,
            description = "Light paper flutter whoosh for listicles and chapter titles."
        ),

        // ================= ALERTS & SOCIAL UI (8) =================
        SoundEffectAsset(
            id = "sfx_social_bell_ping",
            name = "Notification Bell Ding",
            category = SoundCategory.SOCIAL_UI,
            moodTag = "Alert",
            durationMs = 560L,
            description = "Crystal-clear bell chime for call-to-action reminders."
        ),
        SoundEffectAsset(
            id = "sfx_social_subscribe_click",
            name = "Subscribe Pop Click",
            category = SoundCategory.SOCIAL_UI,
            moodTag = "CTA",
            durationMs = 320L,
            description = "Satisfying tactile click + chime for like/subscribe popups."
        ),
        SoundEffectAsset(
            id = "sfx_social_cash_register",
            name = "Cash Register Ka-Ching",
            category = SoundCategory.SOCIAL_UI,
            moodTag = "Money",
            durationMs = 680L,
            description = "Snappy mechanical clack + bright bell for finance & profit clips."
        ),
        SoundEffectAsset(
            id = "sfx_social_typewriter",
            name = "Typewriter Text Burst",
            category = SoundCategory.SOCIAL_UI,
            moodTag = "Text",
            durationMs = 520L,
            description = "Rapid vintage mechanical key clacks synced for on-screen text."
        ),
        SoundEffectAsset(
            id = "sfx_social_msg_bloop",
            name = "Chat Message Bloop",
            category = SoundCategory.SOCIAL_UI,
            moodTag = "Chat",
            durationMs = 280L,
            description = "Friendly rising two-note pop for DM bubbles and text overlays."
        ),
        SoundEffectAsset(
            id = "sfx_social_correct",
            name = "Quiz Correct Chime",
            category = SoundCategory.SOCIAL_UI,
            moodTag = "Success",
            durationMs = 540L,
            description = "Bright ascending triad for right answers and myth-busting tips."
        ),
        SoundEffectAsset(
            id = "sfx_social_wrong_buzzer",
            name = "Wrong Answer Buzzer",
            category = SoundCategory.SOCIAL_UI,
            moodTag = "Buzzer",
            durationMs = 560L,
            description = "Bold double game-show buzz for wrong guesses and debunked claims."
        ),
        SoundEffectAsset(
            id = "sfx_social_sparkle",
            name = "Magic Sparkle Twinkle",
            category = SoundCategory.SOCIAL_UI,
            moodTag = "Glow",
            durationMs = 680L,
            description = "Shimmering ascending harp-bell glissando for transformations."
        )
    )

    val musicTracks: List<MusicTrackAsset> = CreatorPackCatalog.realMusicTracks + listOf(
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
        ),
        MusicTrackAsset(
            id = "bgm_comedy_bounce",
            title = "Quirky Pizzicato Bounce",
            mood = MusicMood.COMEDY_QUIRKY,
            bpm = 116,
            keySignature = "C Major",
            description = "Playful bouncy staccato plucks tailor-made for comedy skits & memes."
        ),
        MusicTrackAsset(
            id = "bgm_trap_drift",
            title = "Midnight 808 Drift",
            mood = MusicMood.TRAP_PHONK,
            bpm = 136,
            keySignature = "G Minor",
            description = "Hard-hitting 808 bass bounce for car edits, gym clips & viral transitions."
        ),
        MusicTrackAsset(
            id = "bgm_skyline_vlog",
            title = "Skyline Sunny Vlog",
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
            title = "Haunted Sub Tension",
            mood = MusicMood.HORROR_AMBIENCE,
            bpm = 66,
            keySignature = "C# Minor",
            description = "Slow unsettling low drone and eerie high tones for horror & crime stories."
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
