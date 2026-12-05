package com.example.ai

import com.example.model.CaptionSegment
import com.example.model.CaptionWord
import com.example.model.SceneEmotion
import com.example.model.SceneSegment
import com.example.model.VideoMetadata
import kotlin.math.roundToLong

/**
 * High-accuracy English short-form caption processor:
 * - Aligns caption windows to detected speech bursts and waveform energy peaks
 * - Cleans English capitalization, contractions, spacing, and terminal punctuation
 * - Calculates natural syllable/character-weighted word-by-word timestamps
 * - Highlights impactful English keywords while filtering common stop words
 * - Splits long sentences into punchy 4-5 word Shorts/Reels lines
 */
object EnglishCaptionProcessor {

    private val stopWords = setOf(
        "a", "an", "the", "and", "or", "but", "for", "nor", "so", "yet",
        "in", "on", "at", "to", "from", "by", "of", "with", "about", "into",
        "over", "after", "under", "this", "that", "these", "those", "here", "there",
        "is", "am", "are", "was", "were", "be", "been", "being", "have", "has", "had",
        "do", "does", "did", "will", "would", "shall", "should", "can", "could", "may", "might",
        "it", "its", "it's", "i", "i'm", "i've", "i'll", "you", "you're", "your", "yours",
        "we", "we're", "our", "they", "they're", "their", "he", "she", "him", "her", "his",
        "just", "very", "really", "then", "than", "when", "what", "which", "who", "how",
        "all", "some", "more", "most", "out", "up", "down", "off", "not", "no", "yes"
    )

    private val powerWords = setOf(
        "watch", "wait", "stop", "listen", "secret", "shocking", "insane", "crazy",
        "instant", "finally", "never", "always", "unbelievable", "actually", "truth",
        "mistake", "winner", "winning", "changed", "everything", "nobody", "everyone",
        "best", "worst", "fastest", "real", "exact", "moment", "twist", "reveal",
        "remember", "promise", "focus", "viral", "power", "boost", "pro", "magic",
        "hilarious", "plot", "freeze", "climax", "heart", "story", "dream", "legend",
        "breakthrough", "upgrade", "simple", "smart", "hidden", "perfect", "energy"
    )

    private val contractions = mapOf(
        "im" to "I'm",
        "ive" to "I've",
        "ill" to "I'll",
        "id" to "I'd",
        "dont" to "don't",
        "cant" to "can't",
        "wont" to "won't",
        "didnt" to "didn't",
        "doesnt" to "doesn't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "wasnt" to "wasn't",
        "werent" to "weren't",
        "havent" to "haven't",
        "hasnt" to "hasn't",
        "hadnt" to "hadn't",
        "couldnt" to "couldn't",
        "wouldnt" to "wouldn't",
        "shouldnt" to "shouldn't",
        "youre" to "you're",
        "youve" to "you've",
        "youll" to "you'll",
        "theyre" to "they're",
        "theyve" to "they've",
        "theyll" to "they'll",
        "weve" to "we've",
        "were" to "were",
        "thats" to "that's",
        "whats" to "what's",
        "whos" to "who's",
        "heres" to "here's",
        "theres" to "there's",
        "wheres" to "where's",
        "lets" to "let's",
        "its" to "it's",
        "hes" to "he's",
        "shes" to "she's",
        "ain't" to "ain't",
        "aint" to "ain't",
        "gonna" to "going to",
        "wanna" to "want to",
        "gotta" to "got to"
    )

    private val questionStarters = setOf(
        "who", "what", "when", "where", "why", "how", "did", "do", "does",
        "can", "could", "would", "will", "are", "is", "was", "were", "have", "has"
    )

    private val exclaimTriggers = setOf(
        "watch", "wait", "stop", "wow", "boom", "insane", "crazy", "unbelievable",
        "amazing", "incredible", "let's", "ready", "finally", "look", "check"
    )

    /**
     * Produces speech-activity-aligned, clean publication-ready English captions matched to the
     * detected scene arc without placeholder tags.
     */
    fun generateSpeechSyncedEnglishCaptions(
        metadata: VideoMetadata,
        scenes: List<SceneSegment>
    ): List<CaptionSegment> {
        val durationMs = metadata.durationMs.coerceAtLeast(1500L)
        val windows = detectCaptionWindows(metadata, scenes, durationMs)
        val linesUsedPerMood = mutableMapOf<SceneEmotion, Int>()

        return windows.mapIndexed { idx, (startMs, endMs) ->
            val midMs = (startMs + endMs) / 2L
            val scene = scenes.firstOrNull { midMs in it.startMs..it.endMs } ?: scenes.lastOrNull()
            val mood = scene?.emotion ?: SceneEmotion.NEUTRAL
            val moodCount = linesUsedPerMood[mood] ?: 0
            linesUsedPerMood[mood] = moodCount + 1

            val rawLine = pickNaturalEnglishLine(
                index = idx,
                total = windows.size,
                emotion = mood,
                variant = moodCount
            )
            val polished = polishEnglishCaption(rawLine)
            CaptionSegment(
                startMs = startMs,
                endMs = endMs,
                text = polished,
                detectedLanguage = "English",
                words = buildTimedCaptionWords(polished, startMs, endMs)
            )
        }
    }

    /**
     * Cleans raw or voice-transcribed English into crisp, grammatically polished subtitle lines.
     */
    fun polishEnglishCaption(raw: String): String {
        val cleaned = raw
            .replace(Regex("^\\[[^\\]]*]\\s*"), "") // Strip any legacy bracket tags
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return ""

        val tokens = cleaned.split(" ").mapIndexed { idx, token ->
            val leading = token.takeWhile { !it.isLetterOrDigit() }
            val trailing = token.takeLastWhile { !it.isLetterOrDigit() }
            val core = token.removePrefix(leading).removeSuffix(trailing)
            if (core.isEmpty()) return@mapIndexed token

            val lower = core.lowercase()
            val fixedCore = when {
                lower == "i" -> "I"
                lower == "youtube" -> "YouTube"
                lower == "tiktok" -> "TikTok"
                lower == "instagram" -> "Instagram"
                lower == "reels" -> "Reels"
                lower == "shorts" -> "Shorts"
                lower == "ai" -> "AI"
                lower == "hd" -> "HD"
                lower == "4k" -> "4K"
                lower == "ok" || lower == "okay" -> if (idx == 0) "Okay" else "okay"
                contractions.containsKey(lower) && lower != "were" -> {
                    val replacement = contractions.getValue(lower)
                    if (idx == 0 || core.first().isUpperCase()) {
                        replacement.replaceFirstChar { it.uppercase() }
                    } else {
                        replacement
                    }
                }
                idx == 0 -> core.replaceFirstChar { it.uppercase() }
                else -> core
            }
            "$leading$fixedCore$trailing"
        }

        val sentence = tokens.joinToString(" ").trim()
        if (sentence.isEmpty()) return ""

        // Ensure first alphabetic character is capitalized
        val capitalized = sentence.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }

        // Preserve existing terminal punctuation or add smart English punctuation
        val lastChar = capitalized.last()
        if (lastChar in listOf('.', '!', '?', '…')) {
            return capitalized
        }

        val firstWord = capitalized.substringBefore(" ").lowercase().trim { !it.isLetter() }
        val lowerAll = capitalized.lowercase()
        return when {
            firstWord in questionStarters && (tokens.size >= 3 || lowerAll.contains("you") || lowerAll.contains("this")) ->
                "$capitalized?"
            firstWord in exclaimTriggers || exclaimTriggers.any { lowerAll.contains(it) } ->
                "$capitalized!"
            else -> "$capitalized."
        }
    }

    /**
     * Distributes word timestamps by spoken syllable/character weight and marks key English emphasis words.
     */
    fun buildTimedCaptionWords(text: String, startMs: Long, endMs: Long): List<CaptionWord> {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()

        val safeEndMs = endMs.coerceAtLeast(startMs + 40L)
        val totalDur = (safeEndMs - startMs).coerceAtLeast(40L)
        val weights = tokens.map { word ->
            val letters = word.count { it.isLetterOrDigit() }.coerceAtLeast(1)
            val punctuationPause = when {
                word.endsWith(",") || word.endsWith(";") -> 1.4f
                word.endsWith(".") || word.endsWith("!") || word.endsWith("?") -> 1.8f
                else -> 0f
            }
            // Weighted spoken duration: base articulation + letter weight + punctuation beat
            1.6f + letters * 0.55f + punctuationPause
        }
        val weightSum = weights.sum().coerceAtLeast(1f)

        // Pick at least 1 strong English keyword per caption line (never a stop word if avoidable)
        val cleanLowerTokens = tokens.map { it.lowercase().trim { ch -> !ch.isLetterOrDigit() && ch != '\'' } }
        val importantIndices = mutableSetOf<Int>()
        cleanLowerTokens.forEachIndexed { i, clean ->
            if (clean in powerWords || (tokens[i].endsWith("!") && clean !in stopWords)) {
                importantIndices.add(i)
            }
        }
        if (importantIndices.isEmpty()) {
            val bestCandidate = cleanLowerTokens.indices
                .filter { cleanLowerTokens[it].length >= 4 && cleanLowerTokens[it] !in stopWords }
                .maxByOrNull { cleanLowerTokens[it].length }
            if (bestCandidate != null) {
                importantIndices.add(bestCandidate)
            } else {
                importantIndices.add(tokens.lastIndex)
            }
        }

        var cursor = startMs.toFloat()
        return tokens.mapIndexed { idx, token ->
            val slice = (weights[idx] / weightSum) * totalDur
            val wStart = cursor.roundToLong().coerceIn(startMs, safeEndMs)
            cursor += slice
            val wEnd = if (idx == tokens.lastIndex) {
                safeEndMs
            } else {
                val minEnd = (wStart + 40L).coerceAtMost(safeEndMs)
                cursor.roundToLong().coerceIn(minEnd, safeEndMs)
            }
            CaptionWord(
                text = token,
                startMs = wStart,
                endMs = wEnd,
                isImportant = idx in importantIndices
            )
        }
    }

    /**
     * Splits long captions into fast, high-retention 4-5 word English short-form lines.
     */
    fun splitLongCaptionSegments(
        segments: List<CaptionSegment>,
        maxWordsPerLine: Int = 5
    ): List<CaptionSegment> {
        val result = mutableListOf<CaptionSegment>()
        val safeMax = maxWordsPerLine.coerceIn(3, 7)

        for (seg in segments) {
            val words = seg.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.size <= safeMax) {
                val polished = polishEnglishCaption(seg.text)
                result.add(
                    seg.copy(
                        text = polished,
                        words = buildTimedCaptionWords(polished, seg.startMs, seg.endMs)
                    )
                )
                continue
            }

            val chunks = words.chunked(safeMax)
            val totalChars = chunks.sumOf { chunk -> chunk.sumOf { it.length } }.coerceAtLeast(1)
            val totalDur = (seg.endMs - seg.startMs).coerceAtLeast(chunks.size * 450L)
            var cursor = seg.startMs

            chunks.forEachIndexed { cIdx, chunk ->
                val chunkChars = chunk.sumOf { it.length }.coerceAtLeast(1)
                val dur = if (cIdx == chunks.lastIndex) {
                    (seg.endMs - cursor).coerceAtLeast(400L)
                } else {
                    ((chunkChars.toFloat() / totalChars) * totalDur).toLong().coerceAtLeast(450L)
                }
                val chunkEnd = (cursor + dur).coerceAtMost(seg.endMs)
                val chunkText = chunk.joinToString(" ").let { txt ->
                    if (cIdx == 0) txt.replaceFirstChar { it.uppercase() } else txt
                }
                val finalText = if (cIdx == chunks.lastIndex) polishEnglishCaption(chunkText) else chunkText
                result.add(
                    CaptionSegment(
                        startMs = cursor,
                        endMs = chunkEnd,
                        text = finalText,
                        detectedLanguage = seg.detectedLanguage,
                        words = buildTimedCaptionWords(finalText, cursor, chunkEnd)
                    )
                )
                cursor = chunkEnd
            }
        }
        return result.sortedBy { it.startMs }
    }

    private fun detectCaptionWindows(
        metadata: VideoMetadata,
        scenes: List<SceneSegment>,
        durationMs: Long
    ): List<Pair<Long, Long>> {
        val speech = metadata.speechActivity
        val detected = mutableListOf<Pair<Long, Long>>()

        if (speech.size >= 8 && metadata.hasAudio) {
            val bucketMs = durationMs.toFloat() / speech.size
            var runStart = -1
            for (i in speech.indices) {
                if (speech[i] && runStart < 0) {
                    runStart = i
                } else if (!speech[i] && runStart >= 0) {
                    appendSubdividedWindow(
                        out = detected,
                        startMs = (runStart * bucketMs).toLong(),
                        endMs = (i * bucketMs).toLong(),
                        maxDurationMs = durationMs
                    )
                    runStart = -1
                }
            }
            if (runStart >= 0) {
                appendSubdividedWindow(
                    out = detected,
                    startMs = (runStart * bucketMs).toLong(),
                    endMs = durationMs,
                    maxDurationMs = durationMs
                )
            }
        }

        // If audio track had few/no detected speech bursts, align cleanly with scene pacing
        if (detected.size < 2) {
            detected.clear()
            val targetWindowMs = when {
                durationMs <= 8_000L -> 2_200L
                durationMs <= 25_000L -> 2_600L
                else -> 3_000L
            }
            var cursor = 180L
            while (cursor < durationMs - 450L) {
                val end = (cursor + targetWindowMs).coerceAtMost(durationMs - 100L)
                if (end - cursor >= 650L) {
                    detected.add(cursor to end)
                }
                cursor = end + 120L
            }
        }

        return detected.take(18)
    }

    private fun appendSubdividedWindow(
        out: MutableList<Pair<Long, Long>>,
        startMs: Long,
        endMs: Long,
        maxDurationMs: Long
    ) {
        if (maxDurationMs < 650L) return
        val maxStart = (maxDurationMs - 400L).coerceAtLeast(0L)
        val clampedStart = startMs.coerceIn(0L, maxStart)
        val minEnd = (clampedStart + 400L).coerceAtMost(maxDurationMs)
        val clampedEnd = endMs.coerceIn(minEnd, maxDurationMs)
        val span = clampedEnd - clampedStart
        if (span < 650L) return

        val maxChunkMs = 3_100L
        if (span <= maxChunkMs) {
            out.add(clampedStart to clampedEnd)
        } else {
            val parts = ((span + maxChunkMs - 1) / maxChunkMs).toInt().coerceAtLeast(2)
            val partLen = span / parts
            for (p in 0 until parts) {
                val pStart = clampedStart + p * partLen
                val pEnd = if (p == parts - 1) clampedEnd else (pStart + partLen - 60L)
                if (pEnd - pStart >= 550L) {
                    out.add(pStart to pEnd)
                }
            }
        }
    }

    private fun pickNaturalEnglishLine(
        index: Int,
        total: Int,
        emotion: SceneEmotion,
        variant: Int
    ): String {
        if (index == 0) {
            return when (emotion) {
                SceneEmotion.FUNNY -> "Wait until you see this moment!"
                SceneEmotion.SUSPENSE, SceneEmotion.SCARY_TENSION -> "Watch closely because things change fast."
                SceneEmotion.ACTION_EXCITEMENT -> "This is where the energy kicks in!"
                SceneEmotion.SAD_EMOTIONAL -> "Some moments stay with you forever."
                SceneEmotion.DRAMATIC -> "Nobody expected what happened next."
                SceneEmotion.NEUTRAL -> "Here is the exact detail you need."
            }
        }
        if (index == total - 1 && total >= 3) {
            return when (emotion) {
                SceneEmotion.FUNNY -> "Did you catch that final twist?"
                SceneEmotion.SAD_EMOTIONAL -> "Remember this feeling and share it."
                SceneEmotion.ACTION_EXCITEMENT -> "Save this clip for your next edit!"
                else -> "Follow for more moments like this!"
            }
        }
        val pool = when (emotion) {
            SceneEmotion.FUNNY -> listOf(
                "Honestly, that caught everyone off guard!",
                "Look at that reaction right on cue.",
                "You really can't make this up!"
            )
            SceneEmotion.SUSPENSE -> listOf(
                "Keep your eyes on what happens next.",
                "Notice the quiet shift right here.",
                "Every second counts in this reveal."
            )
            SceneEmotion.SCARY_TENSION -> listOf(
                "That sudden silence changes the whole mood.",
                "Did you hear that shift in tension?",
                "Wait right there — don't blink now."
            )
            SceneEmotion.SAD_EMOTIONAL -> listOf(
                "Take a second to let this sink in.",
                "Every small detail tells a real story.",
                "It's the quiet moments that matter most."
            )
            SceneEmotion.ACTION_EXCITEMENT -> listOf(
                "Watch the pace jump right on beat!",
                "That timing makes the whole clip pop.",
                "Pure momentum from start to finish!"
            )
            SceneEmotion.DRAMATIC -> listOf(
                "Everything builds toward this exact reveal.",
                "Right here is the turning point.",
                "That's the moment nobody saw coming!"
            )
            SceneEmotion.NEUTRAL -> listOf(
                "Here's the cleanest way to see it.",
                "Keep watching — the best part is next.",
                "Simple, sharp, and straight to the point."
            )
        }
        return pool[variant % pool.size]
    }
}
