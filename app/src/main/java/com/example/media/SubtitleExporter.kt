package com.example.media

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.CaptionMode
import com.example.model.CaptionSegment
import com.example.model.SubtitleExportArtifact
import com.example.model.SubtitleFileFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exports synchronized subtitle files in standard SubRip (.srt) and WebVTT (.vtt) formats
 * for any caption language mode (Original, English, Hindi, Marathi, Hinglish).
 */
object SubtitleExporter {

    suspend fun exportSubtitleFile(
        context: Context,
        projectTitle: String,
        captions: List<CaptionSegment>,
        mode: CaptionMode,
        format: SubtitleFileFormat
    ): SubtitleExportArtifact = withContext(Dispatchers.IO) {
        if (captions.isEmpty()) {
            throw IllegalStateException("There are no captions to export yet.")
        }

        val sorted = captions.sortedBy { it.startMs }
        val content = when (format) {
            SubtitleFileFormat.SRT -> buildSrt(sorted, mode)
            SubtitleFileFormat.VTT -> buildVtt(sorted, mode)
        }

        val safeBase = projectTitle
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(28)
            .ifBlank { "ClipGen" }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "${safeBase}_${mode.fileTag}_$timestamp.${format.extension}"

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cacheFile = File(exportDir, fileName)
        cacheFile.writeText(content, Charsets.UTF_8)

        val savedDisplayPath = saveToDownloads(context, fileName, format.mimeType, content)
            ?: cacheFile.absolutePath

        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cacheFile
        )

        SubtitleExportArtifact(
            format = format,
            mode = mode,
            fileName = fileName,
            displayPath = savedDisplayPath,
            shareUri = shareUri
        )
    }

    fun buildSrt(captions: List<CaptionSegment>, mode: CaptionMode): String {
        val sb = StringBuilder()
        captions.forEachIndexed { idx, cap ->
            val line = cap.textForMode(mode).trim()
            if (line.isBlank()) return@forEachIndexed
            sb.append(idx + 1).append("\r\n")
            sb.append(formatTimestamp(cap.startMs, comma = true))
            sb.append(" --> ")
            sb.append(formatTimestamp(cap.endMs.coerceAtLeast(cap.startMs + 200L), comma = true))
            sb.append("\r\n")
            sb.append(line).append("\r\n\r\n")
        }
        return sb.toString()
    }

    fun buildVtt(captions: List<CaptionSegment>, mode: CaptionMode): String {
        val sb = StringBuilder("WEBVTT\n\n")
        captions.forEachIndexed { idx, cap ->
            val line = cap.textForMode(mode).trim()
            if (line.isBlank()) return@forEachIndexed
            sb.append(idx + 1).append('\n')
            sb.append(formatTimestamp(cap.startMs, comma = false))
            sb.append(" --> ")
            sb.append(formatTimestamp(cap.endMs.coerceAtLeast(cap.startMs + 200L), comma = false))
            sb.append('\n')
            sb.append(line).append("\n\n")
        }
        return sb.toString()
    }

    private fun formatTimestamp(ms: Long, comma: Boolean): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        val sep = if (comma) ',' else '.'
        return String.format(Locale.US, "%02d:%02d:%02d%c%03d", hours, minutes, seconds, sep, millis)
    }

    private fun saveToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ClipGenAIPro")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/ClipGenAIPro/$fileName"
        } catch (_: Exception) {
            null
        }
    }
}
