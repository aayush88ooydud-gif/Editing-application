package com.example.data

import android.content.Context
import com.example.model.CaptionMode
import com.example.model.CaptionSegment
import com.example.model.CaptionWord
import com.example.model.RecentProjectRecord
import com.example.model.SceneEmotion
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedCaptionDraft(
    val captionMode: CaptionMode,
    val captions: List<CaptionSegment>
)

/**
 * Lightweight local JSON persistence for recent ClipGen editing projects and saved caption edits.
 */
class ProjectStore(context: Context) {

    private val storeFile = File(context.filesDir, "clipgen_recent_projects.json")
    private val captionDraftsDir = File(context.filesDir, "caption_drafts").apply { mkdirs() }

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

    fun saveCaptionDraft(uriString: String, mode: CaptionMode, captions: List<CaptionSegment>) {
        try {
            val draftFile = draftFileForUri(uriString)
            val root = JSONObject().apply {
                put("captionMode", mode.name)
                val arr = JSONArray()
                captions.forEach { seg ->
                    arr.put(serializeSegment(seg))
                }
                put("captions", arr)
            }
            draftFile.writeText(root.toString())
        } catch (_: Exception) {
        }
    }

    fun loadCaptionDraft(uriString: String): SavedCaptionDraft? {
        val draftFile = draftFileForUri(uriString)
        if (!draftFile.exists()) return null
        return try {
            val root = JSONObject(draftFile.readText())
            val mode = runCatching {
                CaptionMode.valueOf(root.optString("captionMode", CaptionMode.ENGLISH_TRANSLATION.name))
            }.getOrDefault(CaptionMode.ENGLISH_TRANSLATION)
            val arr = root.optJSONArray("captions") ?: return null
            val list = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                deserializeSegment(obj)
            }
            if (list.isEmpty()) null else SavedCaptionDraft(mode, list)
        } catch (_: Exception) {
            null
        }
    }

    private fun draftFileForUri(uriString: String): File {
        val hash = uriString.hashCode().toUInt().toString(16)
        return File(captionDraftsDir, "draft_$hash.json")
    }

    private fun serializeSegment(seg: CaptionSegment): JSONObject = JSONObject().apply {
        put("id", seg.id)
        put("startMs", seg.startMs)
        put("endMs", seg.endMs)
        put("text", seg.text)
        put("detectedLanguage", seg.detectedLanguage)
        put("originalText", seg.originalText)
        put("englishText", seg.englishText)
        put("hindiText", seg.hindiText)
        put("marathiText", seg.marathiText)
        put("hinglishText", seg.hinglishText)
        put("emotion", seg.emotion.name)
        put("isEdited", seg.isEdited)
        put("words", serializeWords(seg.words))
        put("originalWords", serializeWords(seg.originalWords))
        put("englishWords", serializeWords(seg.englishWords))
    }

    private fun serializeWords(words: List<CaptionWord>): JSONArray = JSONArray().apply {
        words.forEach { w ->
            put(
                JSONObject().apply {
                    put("text", w.text)
                    put("startMs", w.startMs)
                    put("endMs", w.endMs)
                    put("isImportant", w.isImportant)
                    put("isUnclear", w.isUnclear)
                    if (w.customHighlightHex != null) put("customHighlightHex", w.customHighlightHex)
                }
            )
        }
    }

    private fun deserializeSegment(obj: JSONObject): CaptionSegment {
        val text = obj.optString("text")
        val words = deserializeWords(obj.optJSONArray("words"))
        return CaptionSegment(
            id = obj.optString("id"),
            startMs = obj.optLong("startMs"),
            endMs = obj.optLong("endMs"),
            text = text,
            detectedLanguage = obj.optString("detectedLanguage", "English"),
            words = words,
            originalText = obj.optString("originalText", text),
            originalWords = deserializeWords(obj.optJSONArray("originalWords")).ifEmpty { words },
            englishText = obj.optString("englishText", ""),
            englishWords = deserializeWords(obj.optJSONArray("englishWords")),
            hindiText = obj.optString("hindiText", ""),
            marathiText = obj.optString("marathiText", ""),
            hinglishText = obj.optString("hinglishText", ""),
            emotion = runCatching { SceneEmotion.valueOf(obj.optString("emotion")) }.getOrDefault(SceneEmotion.NEUTRAL),
            isEdited = obj.optBoolean("isEdited", false)
        )
    }

    private fun deserializeWords(arr: JSONArray?): List<CaptionWord> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            CaptionWord(
                text = o.optString("text"),
                startMs = o.optLong("startMs"),
                endMs = o.optLong("endMs"),
                isImportant = o.optBoolean("isImportant", false),
                isUnclear = o.optBoolean("isUnclear", false),
                customHighlightHex = if (o.has("customHighlightHex")) o.optLong("customHighlightHex") else null
            )
        }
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
                        put("updatedAtEpochMs", rec.updatedAtEpochMs)
                    }
                )
            }
            storeFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
