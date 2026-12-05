package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.ai.EnglishCaptionProcessor
import com.example.ai.GeminiCaptionEngine
import com.example.media.VideoAudioExtractor
import com.example.model.CaptionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CaptionEngineRegressionTest {

    @Test
    fun parseChunkResponse_handlesBoundaryWordTimestampsWithoutCoerceCrash() {
        val context = ApplicationProvider.getApplicationContext<ClipGenApplication>()
        val engine = GeminiCaptionEngine(context)

        // Last word starts at/past segment endMs (previously crashed with IllegalArgumentException)
        val rawJson = """
            {
              "detectedPrimaryLanguage": "Hinglish",
              "dominantEmotion": "exciting",
              "suggestedPreset": "YouTube Shorts",
              "segments": [
                {
                  "startMs": 100,
                  "endMs": 600,
                  "detectedLanguage": "Hinglish",
                  "originalText": "Bhai ye crazy hai",
                  "englishText": "Bro this is crazy",
                  "emotion": "exciting",
                  "originalWords": [
                    {"word": "Bhai", "startMs": 100, "endMs": 250},
                    {"word": "ye", "startMs": 250, "endMs": 400},
                    {"word": "crazy", "startMs": 580, "endMs": 595},
                    {"word": "hai", "startMs": 600, "endMs": 620, "isUnclear": true}
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = engine.parseChunkResponse(
            rawJson = rawJson,
            chunkStartMs = 0L,
            chunkEndMs = 1000L,
            activeMode = CaptionMode.ENGLISH_TRANSLATION
        )

        assertEquals("Hinglish", result.detectedPrimaryLanguage)
        assertEquals(1, result.segments.size)
        val seg = result.segments.first()
        assertEquals("Bro this is crazy", seg.text)
        assertEquals("Bhai ye crazy hai", seg.originalText)
        assertEquals(4, seg.originalWords.size)
        assertTrue(seg.originalWords.last().isUnclear)
        seg.originalWords.forEach { w ->
            assertTrue("word endMs >= startMs", w.endMs >= w.startMs)
            assertTrue("word within segment bounds", w.startMs >= seg.startMs && w.endMs <= seg.endMs)
        }
    }

    @Test
    fun buildTimedCaptionWords_handlesDenseWordsInShortSegment() {
        // 12 words in a 180ms window (previously crashed when wStart + 40L > endMs)
        val words = EnglishCaptionProcessor.buildTimedCaptionWords(
            text = "one two three four five six seven eight nine ten eleven twelve",
            startMs = 1000L,
            endMs = 1180L
        )
        assertEquals(12, words.size)
        words.forEach { w ->
            assertTrue(w.startMs in 1000L..1180L)
            assertTrue(w.endMs in w.startMs..1180L)
        }
    }

    @Test
    fun wrapPcmAsWav_producesValidRiffWaveHeader() {
        val pcm = ByteArray(3200) { (it % 127).toByte() }
        val wav = VideoAudioExtractor.wrapPcmAsWav(pcm, sampleRate = 16_000, channels = 1)
        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
    }
}
