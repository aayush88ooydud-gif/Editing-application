package com.example.ai

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

private const val TAG = "FirebaseInitializer"

/**
 * Thrown when Firebase could not be initialized before a Firebase AI operation is attempted.
 */
class FirebaseNotInitializedException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

/**
 * Thread-safe, idempotent FirebaseApp initializer for ClipGen AI Pro.
 *
 * Guarantees that:
 * 1. FirebaseApp is initialized once at application startup (and re-verified before AI calls).
 * 2. FirebaseApp is never initialized repeatedly.
 * 3. If default resource auto-discovery returns null (for example due to namespace vs applicationId
 *    resource package resolution differences), it explicitly reads the google-services.json-generated
 *    XML string resources via FirebaseOptions.Builder without hardcoding any credentials.
 * 4. Missing google-services.json configuration surfaces a clear diagnostic message instead of crashing.
 */
object FirebaseInitializer {

    @Volatile
    var lastInitError: String? = null
        private set

    fun isInitialized(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        return try {
            FirebaseApp.getApps(appContext).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Ensures the default [FirebaseApp] is initialized exactly once and returns it,
     * or returns null and records [lastInitError] if configuration resources are missing.
     */
    @Synchronized
    fun ensureInitialized(context: Context): FirebaseApp? {
        val appContext = context.applicationContext ?: context

        // 1. Return immediately if already initialized (prevents repeated initialization).
        val existingApps = try {
            FirebaseApp.getApps(appContext)
        } catch (e: Exception) {
            Log.e(TAG, "Failed checking existing FirebaseApp instances", e)
            emptyList()
        }
        if (existingApps.isNotEmpty()) {
            lastInitError = null
            return try {
                FirebaseApp.getInstance()
            } catch (_: Exception) {
                existingApps.firstOrNull()
            }
        }

        // 2. Primary initialization using standard google-services.json generated resources.
        try {
            val initialized = FirebaseApp.initializeApp(appContext)
            if (initialized != null) {
                lastInitError = null
                Log.d(TAG, "FirebaseApp initialized via default options for ${appContext.packageName}.")
                return initialized
            }
        } catch (e: Exception) {
            Log.w(TAG, "Default FirebaseApp.initializeApp(context) threw; attempting explicit resource resolution.", e)
        }

        // 3. Fallback: explicitly read the google-services.json-generated string resources
        //    across both applicationId (appContext.packageName) and library namespace ("com.example").
        val resolvedOptions = buildOptionsFromGeneratedResources(appContext)
        if (resolvedOptions != null) {
            return try {
                val app = FirebaseApp.initializeApp(appContext, resolvedOptions)
                lastInitError = null
                Log.d(TAG, "FirebaseApp initialized via explicit google-services resources.")
                app
            } catch (e: IllegalStateException) {
                // Another thread or provider initialized concurrently.
                if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                    lastInitError = null
                    FirebaseApp.getInstance()
                } else {
                    lastInitError = e.localizedMessage ?: "Failed to initialize FirebaseApp."
                    Log.e(TAG, "FirebaseApp initialization failed", e)
                    null
                }
            } catch (e: Exception) {
                lastInitError = e.localizedMessage ?: "Failed to initialize FirebaseApp."
                Log.e(TAG, "FirebaseApp initialization failed", e)
                null
            }
        }

        val diagnostic =
            "Firebase configuration is missing from this build (google_app_id / google_api_key not found for ${appContext.packageName}). " +
                "Verify app/google-services.json matches com.aistudio.clipgenpro.vxkmqr and rebuild the APK."
        lastInitError = diagnostic
        Log.e(TAG, diagnostic)
        return null
    }

    /**
     * Ensures Firebase is initialized or throws [FirebaseNotInitializedException] with a clear message.
     */
    fun requireInitialized(context: Context): FirebaseApp {
        return ensureInitialized(context)
            ?: throw FirebaseNotInitializedException(
                lastInitError
                    ?: "Firebase is not initialized in ${context.packageName}. Verify app/google-services.json and rebuild."
            )
    }

    private fun buildOptionsFromGeneratedResources(context: Context): FirebaseOptions? {
        val appId = resolveStringResource(context, "google_app_id")
        val apiKey = resolveStringResource(context, "google_api_key")
        if (appId.isNullOrBlank() || apiKey.isNullOrBlank()) {
            return null
        }
        val projectId = resolveStringResource(context, "project_id")
        val gcmSenderId = resolveStringResource(context, "gcm_defaultSenderId")
        val storageBucket = resolveStringResource(context, "google_storage_bucket")

        return FirebaseOptions.Builder()
            .setApplicationId(appId)
            .setApiKey(apiKey)
            .apply {
                if (!projectId.isNullOrBlank()) setProjectId(projectId)
                if (!gcmSenderId.isNullOrBlank()) setGcmSenderId(gcmSenderId)
                if (!storageBucket.isNullOrBlank()) setStorageBucket(storageBucket)
            }
            .build()
    }

    private fun resolveStringResource(context: Context, name: String): String? {
        val candidatePackages = listOf(context.packageName, "com.example").distinct()
        for (pkg in candidatePackages) {
            val id = context.resources.getIdentifier(name, "string", pkg)
            if (id != 0) {
                val value = runCatching { context.getString(id) }.getOrNull()
                if (!value.isNullOrBlank()) return value
            }
        }
        return null
    }
}
