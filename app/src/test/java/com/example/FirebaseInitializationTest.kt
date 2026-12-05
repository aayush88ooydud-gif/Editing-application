package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.ai.FirebaseInitializer
import com.example.ai.GeminiAiVideoAnalysisRepository
import com.example.ai.GeminiCaptionEngine
import com.example.ai.configureAppCheck
import com.example.media.SubtitleExporter
import com.example.model.CaptionMode
import com.example.model.CaptionSegment
import com.example.model.CaptionWord
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = ClipGenApplication::class, sdk = [34])
class FirebaseInitializationTest {

    @Test
    fun `application startup initializes default FirebaseApp once with matching package config`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertTrue("Expected ClipGenApplication to be registered", context is ClipGenApplication)
        assertTrue("FirebaseApp should be initialized at startup", FirebaseInitializer.isInitialized(context))
        assertNull("No Firebase init error expected", FirebaseInitializer.lastInitError)

        val defaultApp = FirebaseApp.getInstance()
        assertNotNull(defaultApp)
        assertEquals("gen-lang-client-0253744866", defaultApp.options.projectId)
        assertEquals("1:586132089484:android:f3edc55fe8898ab43869a9", defaultApp.options.applicationId)

        // Calling ensureInitialized repeatedly must return the same instance without re-initializing
        val secondRef = FirebaseInitializer.ensureInitialized(context)
        assertSame(defaultApp, secondRef)
        assertEquals(1, FirebaseApp.getApps(context).size)
    }

    @Test
    fun `configureAppCheck and GeminiCaptionEngine verify Firebase readiness cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val launchIntent = Intent().apply {
            putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "test-debug-token-1234")
        }

        configureAppCheck(context, launchIntent)

        val engine = GeminiCaptionEngine(context)
        engine.verifyFirebaseReady()

        val repository = GeminiAiVideoAnalysisRepository(context, engine)
        assertTrue(repository.isCloudAiConnected)
        assertTrue(repository.statusNotice.contains("Hindi, Marathi, English, Hinglish"))
    }

    @Test
    fun `multilingual caption modes preserve original transcript and export SRT and VTT`() {
        val segment = CaptionSegment(
            startMs = 0L,
            endMs = 2400L,
            text = "आज का गेमप्ले बहुत crazy था!",
            detectedLanguage = "Hinglish",
            words = listOf(
                CaptionWord("आज", 0L, 400L),
                CaptionWord("का", 400L, 700L),
                CaptionWord("गेमप्ले", 700L, 1200L, isImportant = true),
                CaptionWord("बहुत", 1200L, 1600L),
                CaptionWord("crazy", 1600L, 2000L, isImportant = true),
                CaptionWord("था!", 2000L, 2400L)
            ),
            originalText = "आज का गेमप्ले बहुत crazy था!",
            englishText = "Today's gameplay was super crazy!",
            hindiText = "आज का गेमप्ले बहुत क्रेज़ी था!",
            marathiText = "आजचा गेमप्ले खूपच क्रेझी होता!",
            hinglishText = "Aaj ka gameplay bahut crazy tha!"
        )

        val en = GeminiCaptionEngine.applyCaptionModeToSegment(segment, CaptionMode.ENGLISH_TRANSLATION)
        assertEquals("Today's gameplay was super crazy!", en.text)
        assertEquals("आज का गेमप्ले बहुत crazy था!", en.originalText)

        val hi = GeminiCaptionEngine.applyCaptionModeToSegment(segment, CaptionMode.HINDI)
        assertEquals("आज का गेमप्ले बहुत क्रेज़ी था!", hi.text)

        val mr = GeminiCaptionEngine.applyCaptionModeToSegment(segment, CaptionMode.MARATHI)
        assertEquals("आजचा गेमप्ले खूपच क्रेझी होता!", mr.text)

        val hing = GeminiCaptionEngine.applyCaptionModeToSegment(segment, CaptionMode.HINGLISH)
        assertEquals("Aaj ka gameplay bahut crazy tha!", hing.text)

        val srt = SubtitleExporter.buildSrt(listOf(segment), CaptionMode.ENGLISH_TRANSLATION)
        assertTrue(srt.contains("00:00:00,000 --> 00:00:02,400"))
        assertTrue(srt.contains("Today's gameplay was super crazy!"))

        val vtt = SubtitleExporter.buildVtt(listOf(segment), CaptionMode.MARATHI)
        assertTrue(vtt.startsWith("WEBVTT"))
        assertTrue(vtt.contains("00:00:00.000 --> 00:00:02.400"))
        assertTrue(vtt.contains("आजचा गेमप्ले खूपच क्रेझी होता!"))
    }
}
