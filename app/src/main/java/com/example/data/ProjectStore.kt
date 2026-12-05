package com.example.data

import android.content.Context
import com.example.model.RecentProjectRecord
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Lightweight local JSON persistence for recent ClipGen editing projects.
 */
class ProjectStore(context: Context) {

    private val storeFile = File(context.filesDir, "clipgen_recent_projects.json")

    fun loadRecentProjects(): List<RecentProjectRecord> {
        if (!storeFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(storeFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                RecentProjectRecord(
                    id = obj.optString("id"),
                    title = obj.optString("title", "Untitled Clip"),
                    uriString = obj.optString("uriString"),
                    durationMs = obj.optLong("durationMs", 0L),
                    aspectRatioLabel = obj.optString("aspectRatioLabel", "9:16 Vertical"),
                    captionCount = obj.optInt("captionCount", 0),
                    sfxCount = obj.optInt("sfxCount", 0),
                    updatedAtEpochMs = obj.optLong("updatedAtEpochMs", System.currentTimeMillis())
                )
            }.sortedByDescending { it.updatedAtEpochMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun upsertProject(record: RecentProjectRecord): List<RecentProjectRecord> {
        val current = loadRecentProjects().filterNot { it.uriString == record.uriString }
        val updated = (listOf(record) + current).take(12)
        saveAll(updated)
        return updated
    }

    fun deleteProject(id: String): List<RecentProjectRecord> {
        val updated = loadRecentProjects().filterNot { it.id == id }
        saveAll(updated)
        return updated
    }

    private fun saveAll(list: List<RecentProjectRecord>) {
        try {
            val arr = JSONArray()
            list.forEach { rec ->
                arr.put(
                    JSONObject().apply {
                        put("id", rec.id)
                        put("title", rec.title)
                        put("uriString", rec.uriString)
                        put("durationMs", rec.durationMs)
                        put("aspectRatioLabel", rec.aspectRatioLabel)
                        put("captionCount", rec.captionCount)
                        put("sfxCount", rec.sfxCount)
                        put("updatedAtEpochMs", rec.updatedAtEpochMs)
                    }
                )
            }
            storeFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
