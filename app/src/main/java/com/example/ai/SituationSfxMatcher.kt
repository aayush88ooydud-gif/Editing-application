package com.example.ai

import com.example.audio.SoundCatalog
import com.example.model.CaptionSegment
import com.example.model.PlacedSoundEffect
import com.example.model.SceneEmotion
import com.example.model.SceneSegment
import com.example.model.SoundEffectAsset
import com.example.model.VideoMetadata
import kotlin.math.abs

/**
 * Situation-aware sound design engine that analyzes video scenes, audio waveform peaks,
 * speech pauses, scene cuts, and multilingual caption cues (English, Hindi, Hinglish)
 * to automatically select and place the best-fitting real studio sound effects from
 * CreatorPackCatalog without repeating or clashing over dialogue.
 */
object SituationSfxMatcher {

    private data class SituationRule(
        val situationLabel: String,
        val keywords: List<String>,
        val preferredIds: List<String>,
        val baseVolume: Float = 0.78f
    )

    private val captionSituationRules: List<SituationRule> = listOf(
        SituationRule(
            situationLabel = "Money / Value cue",
            keywords = listOf(
                "money", "cash", "paisa", "paise", "rupee", "rupees", "rs", "₹", "$", "dollar",
                "lakh", "crore", "profit", "income", "earn", "kamai", "salary", "price", "rich",
                "business", "invest", "sale", "deal", "buy", "cost", "पैसा", "रुपये", "कमाई"
            ),
            preferredIds = listOf(
                "real_chaching", "real_cash_register_hd", "real_money_sfx",
                "real_cash_register_purchase", "real_cash_register_alt", "real_mario_coin"
            )
        ),
        SituationRule(
            situationLabel = "Fail / Wrong / Error cue",
            keywords = listOf(
                "wrong", "galat", "fail", "error", "mistake", "galti", "fake", "jhoot", "myth",
                "never", "broken", "crash", "bug", "worst", "bad", "गलत", "गलती"
            ),
            preferredIds = listOf(
                "real_windows_xp_error", "real_wrong_answer_buzzer", "real_wrong_answer_alt",
                "real_crumpled_paper"
            )
        ),
        SituationRule(
            situationLabel = "Idea / Correct / Pro Tip cue",
            keywords = listOf(
                "correct", "right", "sahi", "true", "sach", "idea", "tip", "trick", "hack",
                "solution", "smart", "genius", "important", "dhyan", "pro", "learn", "ध्यान", "सही"
            ),
            preferredIds = listOf(
                "real_good_idea", "real_correct_answer", "real_new_idea_notif",
                "real_correct_sfx", "real_bell_ding"
            )
        ),
        SituationRule(
            situationLabel = "Shock / Plot Twist cue",
            keywords = listOf(
                "shock", "twist", "omg", "crazy", "insane", "unbelievable", "hairan", "asli",
                "next level", "jabardast", "kamaal", "wow", "what", "kya", "जबरदस्त", "कमाल"
            ),
            preferredIds = listOf(
                "real_crowd_shocked", "real_cinematic_boom", "real_bass_drop",
                "real_reverse_riser", "real_easy_braaam"
            )
        ),
        SituationRule(
            situationLabel = "Suspense / Timer / Mystery cue",
            keywords = listOf(
                "suspense", "secret", "mystery", "raaz", "wait", "ruko", "time", "timer",
                "clock", "second", "minute", "hurry", "jaldi", "waqt", "danger", "scary",
                "horror", "tension", "dar", "आगे", "इंतजार"
            ),
            preferredIds = listOf(
                "real_suspense_riser", "real_clock_ticking", "real_clock_ticking_fast",
                "real_swell_braaam", "real_easy_braaam"
            )
        ),
        SituationRule(
            situationLabel = "Action / Punch / Impact cue",
            keywords = listOf(
                "punch", "fight", "hit", "slap", "boom", "blast", "versus", "vs",
                "challenge", "round", "knockout", "power", "action", "beat", "strong", "drop"
            ),
            preferredIds = listOf(
                "real_punch_hit", "real_heavy_thud", "real_boxing_bell",
                "real_cinematic_boom", "real_bass_drop"
            )
        ),
        SituationRule(
            situationLabel = "Emotional / Flashback cue",
            keywords = listOf(
                "sad", "cry", "rona", "heart", "dil", "emotional", "miss", "yaad", "remember",
                "flashback", "bachpan", "past", "story", "kahani", "sorry", "alone", "aww",
                "cute", "sweet", "love", "pyaar", "दिल", "याद"
            ),
            preferredIds = listOf(
                "real_muffled_piano_hit", "real_remembering_woosh", "real_awww"
            )
        ),
        SituationRule(
            situationLabel = "Celebration / Win cue",
            keywords = listOf(
                "win", "winner", "jeeta", "victory", "congrats", "party", "happy", "yay",
                "success", "milestone", "celebrate", "award", "champion"
            ),
            preferredIds = listOf(
                "real_party_horn", "real_kids_yeyy", "real_mario_coin", "real_ascending_chime"
            )
        ),
        SituationRule(
            situationLabel = "CTA / Social Alert cue",
            keywords = listOf(
                "subscribe", "follow", "like", "comment", "share", "bell", "dm", "message",
                "chat", "whatsapp", "link", "click", "tap", "save", "फॉलो", "कमेंट"
            ),
            preferredIds = listOf(
                "real_bell_ding", "real_message_sound", "real_hard_pop_click",
                "real_mouse_click_fast", "real_pop_bubble", "real_ping"
            )
        ),
        SituationRule(
            situationLabel = "Camera / Proof / Look cue",
            keywords = listOf(
                "camera", "photo", "pic", "picture", "screenshot", "proof", "snap",
                "selfie", "watch", "look", "dekho", "dekha", "dekhiye", "देखिए"
            ),
            preferredIds = listOf(
                "real_camera_shutter_fast", "real_shutter_click_1", "real_camera_click_1",
                "real_lens_flare"
            )
        ),
        SituationRule(
            situationLabel = "Tech / Typing / Data cue",
            keywords = listOf(
                "typing", "keyboard", "phone", "laptop", "code", "coding", "hack", "hacker",
                "ai", "tech", "app", "website", "data", "stats", "percent", "%", "number",
                "million", "followers", "views", "step", "search", "google"
            ),
            preferredIds = listOf(
                "real_ui_data_loading", "real_hacking_sound", "real_typing_phone",
                "real_digital_counting_short", "real_typing_keyboard_1", "real_display_digits_1",
                "real_sci_fi_ui", "real_glitch_cut"
            )
        ),
        SituationRule(
            situationLabel = "Paper / Study / Notes cue",
            keywords = listOf(
                "paper", "book", "note", "notes", "write", "writing", "study", "exam",
                "read", "news", "article", "quote", "highlight", "list", "fact", "facts", "script"
            ),
            preferredIds = listOf(
                "real_paper_flip", "real_highlighter", "real_writing_1",
                "real_paper_slide", "real_smooth_pencil"
            )
        ),
        SituationRule(
            situationLabel = "Curious / Funny Reaction cue",
            keywords = listOf(
                "hmm", "think", "socho", "why", "kyu", "kaise", "how", "question",
                "funny", "joke", "haha", "roast", "meme", "bhai", "yaar", "magic"
            ),
            preferredIds = listOf(
                "real_hmmm", "real_pop_short", "real_censor_beep",
                "real_suction_pop", "real_crowd_shocked"
            )
        )
    )

    private val transitionPoolByEmotion: Map<SceneEmotion, List<String>> = mapOf(
        SceneEmotion.ACTION_EXCITEMENT to listOf(
            "real_fast_whoosh_2", "real_clean_fast_swoosh", "real_woosh_building",
            "real_jump_swish", "real_cutscene_swish"
        ),
        SceneEmotion.DRAMATIC to listOf(
            "real_wind_swoosh_trans", "real_deep_woosh", "real_reverse_riser",
            "real_riser_suction", "real_woosh_echo"
        ),
        SceneEmotion.SUSPENSE to listOf(
            "real_reverse_riser", "real_riser_suction", "real_deep_woosh",
            "real_glitch_cut", "real_long_whoosh"
        ),
        SceneEmotion.SCARY_TENSION to listOf(
            "real_glitch_cut", "real_deep_woosh", "real_reverse_riser", "real_long_whoosh"
        ),
        SceneEmotion.FUNNY to listOf(
            "real_pop_short", "real_jump_swish", "real_woosh_quick",
            "real_click_transition", "real_suction_pop"
        ),
        SceneEmotion.SAD_EMOTIONAL to listOf(
            "real_remembering_woosh", "real_wind_swoosh_air", "real_woosh_echo",
            "real_lens_flare", "real_paper_flip"
        ),
        SceneEmotion.NEUTRAL to listOf(
            "real_clean_fast_swoosh", "real_whoosh_classic", "real_paper_slide",
            "real_click_transition", "real_wind_swoosh_trans"
        )
    )

    private val emotionPool: Map<SceneEmotion, List<String>> = mapOf(
        SceneEmotion.FUNNY to listOf(
            "real_crowd_shocked", "real_hmmm", "real_pop_bubble", "real_windows_xp_error",
            "real_party_horn", "real_censor_beep", "real_wrong_answer_alt", "real_kids_yeyy"
        ),
        SceneEmotion.SUSPENSE to listOf(
            "real_suspense_riser", "real_clock_ticking", "real_easy_braaam",
            "real_reverse_riser", "real_swell_braaam", "real_hacking_sound"
        ),
        SceneEmotion.SCARY_TENSION to listOf(
            "real_cinematic_boom", "real_bass_drop", "real_clock_ticking_fast",
            "real_glitch_cut", "real_swell_braaam"
        ),
        SceneEmotion.SAD_EMOTIONAL to listOf(
            "real_muffled_piano_hit", "real_remembering_woosh", "real_awww",
            "real_wind_swoosh_air", "real_paper_flip"
        ),
        SceneEmotion.ACTION_EXCITEMENT to listOf(
            "real_punch_hit", "real_cinematic_boom", "real_heavy_thud",
            "real_mario_coin", "real_boxing_bell", "real_ascending_chime", "real_game_menu_select"
        ),
        SceneEmotion.DRAMATIC to listOf(
            "real_cinematic_boom", "real_easy_braaam", "real_bass_drop",
            "real_crowd_shocked", "real_swell_braaam", "real_lens_flare"
        ),
        SceneEmotion.NEUTRAL to listOf(
            "real_pop_short", "real_bell_ding", "real_good_idea", "real_ping",
            "real_mouse_click_fast", "real_camera_shutter_fast", "real_correct_sfx"
        )
    )

    fun placeSituationalSfx(
        metadata: VideoMetadata,
        scenes: List<SceneSegment>,
        captions: List<CaptionSegment>
    ): List<PlacedSoundEffect> {
        val duration = metadata.durationMs.coerceAtLeast(1500L)
        val usedIds = mutableSetOf<String>()
        val placements = mutableListOf<PlacedSoundEffect>()
        val maxSfx = (duration / 2800L).toInt().coerceIn(3, 8)
        val minSpacingMs = if (duration < 9_000L) 1350L else 1650L

        fun pickAvailable(preferredIds: List<String>, fallbackEmotion: SceneEmotion): SoundEffectAsset {
            for (id in preferredIds) {
                if (id !in usedIds) {
                    val found = SoundCatalog.findSfxById(id)
                    if (found != null) return found
                }
            }
            val emotionFallback = emotionPool[fallbackEmotion].orEmpty()
            for (id in emotionFallback) {
                if (id !in usedIds) {
                    val found = SoundCatalog.findSfxById(id)
                    if (found != null) return found
                }
            }
            return SoundCatalog.soundEffects.firstOrNull { it.isRealAudio && it.id !in usedIds }
                ?: SoundCatalog.soundEffects.firstOrNull { it.id !in usedIds }
                ?: SoundCatalog.soundEffects.first()
        }

        fun tryAdd(
            asset: SoundEffectAsset,
            rawTimestampMs: Long,
            reason: String,
            nudgeToGap: Boolean = true,
            baseVol: Float = 0.78f
        ): Boolean {
            if (placements.size >= maxSfx) return false
            val clamped = rawTimestampMs.coerceIn(120L, (duration - 350L).coerceAtLeast(120L))
            val finalTime = if (nudgeToGap) nudgeTowardDialogueGap(clamped, metadata, duration) else clamped
            if (placements.any { abs(it.timestampMs - finalTime) < minSpacingMs }) return false

            usedIds.add(asset.id)
            val overlapsSpeech = isSpeechActiveAt(finalTime, metadata)
            // Keep transitions crisp; gently duck accents that land on speech
            val volume = if (overlapsSpeech) (baseVol * 0.66f).coerceIn(0.38f, 0.62f) else baseVol
            placements.add(
                PlacedSoundEffect(
                    assetId = asset.id,
                    assetName = asset.name,
                    category = asset.category,
                    timestampMs = finalTime,
                    durationMs = asset.durationMs.coerceAtMost((duration - finalTime).coerceAtLeast(300L)),
                    volume = volume,
                    fadeInMs = 30L,
                    fadeOutMs = 120L,
                    duckedForDialogue = overlapsSpeech,
                    placementReason = if (overlapsSpeech) "$reason • speech-ducked" else reason
                )
            )
            return true
        }

        // 1. Caption-Driven Situation Matching (highest intelligence — responds to real user scripts & voice captions!)
        val sortedCaptions = captions.sortedBy { it.startMs }
        for (caption in sortedCaptions) {
            if (placements.size >= maxSfx - 1) break
            val lower = caption.text.lowercase()
            val matchedRule = captionSituationRules.firstOrNull { rule ->
                rule.keywords.any { kw -> lower.contains(kw) }
            }
            if (matchedRule != null) {
                val sceneEmotion = scenes.firstOrNull { caption.startMs in it.startMs..it.endMs }?.emotion
                    ?: SceneEmotion.NEUTRAL
                val asset = pickAvailable(matchedRule.preferredIds, sceneEmotion)
                // Place at the exact caption punch point (or important word if found)
                val keywordWord = caption.words.firstOrNull { w ->
                    val wl = w.text.lowercase()
                    matchedRule.keywords.any { kw -> wl.contains(kw) }
                }
                val cueTime = keywordWord?.startMs ?: caption.startMs
                tryAdd(
                    asset = asset,
                    rawTimestampMs = cueTime,
                    reason = "${matchedRule.situationLabel} • ${asset.moodTag}",
                    nudgeToGap = false,
                    baseVol = matchedRule.baseVolume
                )
            }
        }

        // 2. Opening Hook Situation (first 0.25s–0.6s grabs retention on Shorts/Reels)
        val openingScene = scenes.firstOrNull()
        val openingEmotion = openingScene?.emotion ?: SceneEmotion.ACTION_EXCITEMENT
        val hookCandidates = when (openingEmotion) {
            SceneEmotion.ACTION_EXCITEMENT, SceneEmotion.DRAMATIC ->
                listOf("real_woosh_building", "real_cinematic_boom", "real_fast_whoosh_2")
            SceneEmotion.SUSPENSE, SceneEmotion.SCARY_TENSION ->
                listOf("real_reverse_riser", "real_suspense_riser", "real_deep_woosh")
            SceneEmotion.FUNNY ->
                listOf("real_pop_short", "real_suction_pop", "real_jump_swish")
            SceneEmotion.SAD_EMOTIONAL ->
                listOf("real_muffled_piano_hit", "real_remembering_woosh")
            SceneEmotion.NEUTRAL ->
                listOf("real_clean_fast_swoosh", "real_pop_short", "real_bell_ding")
        }
        val hookAsset = pickAvailable(hookCandidates, openingEmotion)
        tryAdd(
            asset = hookAsset,
            rawTimestampMs = 220L,
            reason = "Opening hook (${openingEmotion.label})",
            nudgeToGap = true,
            baseVol = 0.76f
        )

        // 3. Peak Highlight / Climax Moment from real waveform dynamics
        val bestScene = scenes.firstOrNull { it.isBestMoment }
        if (bestScene != null) {
            val peakTime = findPeakTimestampInScene(bestScene, metadata)
            val climaxCandidates = when (bestScene.emotion) {
                SceneEmotion.FUNNY -> listOf("real_crowd_shocked", "real_party_horn", "real_hmmm")
                SceneEmotion.SUSPENSE -> listOf("real_easy_braaam", "real_swell_braaam", "real_suspense_riser")
                SceneEmotion.SCARY_TENSION -> listOf("real_cinematic_boom", "real_bass_drop", "real_glitch_cut")
                SceneEmotion.SAD_EMOTIONAL -> listOf("real_muffled_piano_hit", "real_awww", "real_remembering_woosh")
                SceneEmotion.ACTION_EXCITEMENT -> listOf("real_punch_hit", "real_cinematic_boom", "real_heavy_thud")
                SceneEmotion.DRAMATIC -> listOf("real_cinematic_boom", "real_bass_drop", "real_easy_braaam")
                SceneEmotion.NEUTRAL -> listOf("real_good_idea", "real_bell_ding", "real_lens_flare")
            }
            val climaxAsset = pickAvailable(climaxCandidates, bestScene.emotion)
            tryAdd(
                asset = climaxAsset,
                rawTimestampMs = peakTime,
                reason = "Peak ${bestScene.emotion.label} climax",
                nudgeToGap = false,
                baseVol = 0.84f
            )
        }

        // 4. Scene-Cut Transitions (clean whooshes / swishes / risers between scenes)
        scenes.drop(1).forEach { scene ->
            if (placements.size >= maxSfx) return@forEach
            val transPool = transitionPoolByEmotion[scene.emotion].orEmpty()
            val transAsset = pickAvailable(transPool, scene.emotion)
            // Start slightly ahead of the scene cut so the whoosh peaks right on the cut
            val cutTime = (scene.startMs - 140L).coerceAtLeast(350L)
            tryAdd(
                asset = transAsset,
                rawTimestampMs = cutTime,
                reason = "Scene cut → ${scene.emotion.label} (${transAsset.moodTag})",
                nudgeToGap = false,
                baseVol = 0.74f
            )
        }

        // 5. Fill any remaining emotion accent slots in quiet dialogue gaps
        scenes.forEach { scene ->
            if (placements.size >= maxSfx) return@forEach
            val midTime = (scene.startMs + scene.endMs) / 2L
            val pool = emotionPool[scene.emotion].orEmpty()
            val asset = pickAvailable(pool, scene.emotion)
            tryAdd(
                asset = asset,
                rawTimestampMs = midTime,
                reason = "${scene.emotion.label} situation accent",
                nudgeToGap = true,
                baseVol = 0.72f
            )
        }

        return placements.sortedBy { it.timestampMs }
    }

    private fun findPeakTimestampInScene(scene: SceneSegment, metadata: VideoMetadata): Long {
        val peaks = metadata.waveformPeaks
        val duration = metadata.durationMs
        if (peaks.isEmpty() || duration <= 0L) {
            return (scene.startMs + (scene.endMs - scene.startMs) / 3L)
        }
        val startIdx = ((scene.startMs.toFloat() / duration) * peaks.size).toInt().coerceIn(0, peaks.lastIndex)
        val endIdx = ((scene.endMs.toFloat() / duration) * peaks.size).toInt().coerceIn(startIdx, peaks.lastIndex)
        var bestIdx = startIdx
        var bestVal = -1f
        for (i in startIdx..endIdx) {
            if (peaks[i] > bestVal) {
                bestVal = peaks[i]
                bestIdx = i
            }
        }
        return ((bestIdx.toFloat() / peaks.size) * duration).toLong()
            .coerceIn(scene.startMs, (scene.endMs - 250L).coerceAtLeast(scene.startMs))
    }

    private fun nudgeTowardDialogueGap(targetMs: Long, metadata: VideoMetadata, durationMs: Long): Long {
        if (metadata.speechActivity.isEmpty() || durationMs <= 0L) return targetMs
        val searchRadiusMs = 650L
        val step = 120L
        var offset = 0L
        while (offset <= searchRadiusMs) {
            val plus = (targetMs + offset).coerceIn(140L, (durationMs - 400L).coerceAtLeast(140L))
            if (!isSpeechActiveAt(plus, metadata)) return plus
            val minus = (targetMs - offset).coerceIn(140L, (durationMs - 400L).coerceAtLeast(140L))
            if (!isSpeechActiveAt(minus, metadata)) return minus
            offset += step
        }
        return targetMs
    }

    private fun isSpeechActiveAt(timeMs: Long, metadata: VideoMetadata): Boolean {
        val mask = metadata.speechActivity
        if (mask.isEmpty() || metadata.durationMs <= 0L) return false
        val idx = ((timeMs.toFloat() / metadata.durationMs.toFloat()) * mask.size)
            .toInt()
            .coerceIn(0, mask.lastIndex)
        return mask[idx]
    }
}
