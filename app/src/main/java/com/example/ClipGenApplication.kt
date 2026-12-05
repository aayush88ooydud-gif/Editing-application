package com.example

import android.app.Application
import com.example.ai.FirebaseInitializer

/**
 * Custom Application entry point for ClipGen AI Pro.
 *
 * Initializes the default FirebaseApp once at process startup before any Activity,
 * ViewModel, or Firebase AI Logic service is accessed.
 *
 * Note: Firebase App Check is intentionally configured in [MainActivity.onCreate] so it can
 * read launch Intent extras (FIREBASE_APPCHECK_DEBUG_TOKEN) in debug and emulator builds.
 */
class ClipGenApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseInitializer.ensureInitialized(this)
    }
}
