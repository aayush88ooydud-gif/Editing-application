package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min

/**
 * Inspects real uploaded MP4/MOV/WebM videos on-device using MediaMetadataRetriever and MediaExtractor:
 * extracts accurate resolution, duration, rotation, filmstrip thumbnails, and audio amplitude waveform.
 */
object VideoInspector {

    suspend fun inspectVideo(
        context: Context,
        uri: Uri,
        onStatus: (String, Float) -> Unit = { _, _ -> }
    ): VideoMetadata = withContext(Dispatchers.IO) {
        onStatus("Reading video container metadata...", 0.15f)
        val (displayName, fileSize) = queryFileDetails(context, uri)
        val mimeType = context.contentResolver.getType(uri) ?: inferMimeFromName(displayName)

        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 1080
        var height = 1920
        var rotation = 0
        var hasAudio = false
        val thumbnails = mutableListOf<Bitmap>()

        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null

            onStatus("Extracting keyframe filmstrip...", 0.45f)
            if (durationMs > 0L) {
                val frameCount = 12
                for (i in 0 until frameCount) {
                    val timeUs = ((durationMs * 1000L) * i) / frameCount.coerceAtLeast(1)
                    val frame = try {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } catch (_: Exception) {
                        null
                    }
                    if (frame != null) {
                        val scaled = scaleThumbnail(frame, maxDim = 160)
                        if (scaled !== frame) frame.recycle()
                        thumbnails.add(scaled)
                    }
                }
            }
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        val safeDuration = durationMs.coerceAtLeast(1000L)

        onStatus("Analyzing audio waveform & dialogue envelope...", 0.78f)
        val peaks = if (hasAudio) {
            extractAudioWaveform(context, uri, safeDuration, bucketCount = 72)
        } else {
            List(72) { 0.08f }
        }

        val avgEnergy = peaks.average().toFloat().coerceAtLeast(0.08f)
        val speechThreshold = (avgEnergy * 0.85f).coerceIn(0.12f, 0.55f)
        val speechMask = peaks.map { it >= speechThreshold }

        onStatus("Video inspection complete", 1.0f)
        VideoMetadata(
            uri = uri,
            displayName = displayName,
            mimeType = mimeType,
            durationMs = safeDuration,
            width = width,
            height = height,
            rotationDegrees = rotation,
            fileSizeBytes = fileSize,
            hasAudio = hasAudio,
            thumbnails = thumbnails,
            waveformPeaks = peaks,
            speechActivity = speechMask
        )
    }

    private fun queryFileDetails(context: Context, uri: Uri): Pair<String, Long> {
        var name = "Imported Video.mp4"
        var size = 0L
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
        } catch (_: Exception) {
        }
        return name to size
    }

    private fun inferMimeFromName(name: String): String = when {
        name.endsWith(".mov", ignoreCase = true) -> "video/quicktime"
        name.endsWith(".webm", ignoreCase = true) -> "video/webm"
        else -> "video/mp4"
    }

    private fun scaleThumbnail(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(16)
        val h = (src.height * ratio).toInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    /**
     * Decodes sampled PCM windows across the video's audio track to build an authentic waveform envelope.
     * Uses fast time-seeking across buckets so even large 4K/long videos stay fast and memory-safe on mobile.
     */
    private fun extractAudioWaveform(
        context: Context,
        uri: Uri,
        durationMs: Long,
        bucketCount: Int
    ): List<Float> {
        val extractor = MediaExtractor()
        val buckets = FloatArray(bucketCount)
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) {
                return List(bucketCount) { 0.1f }
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return List(bucketCount) { 0.1f }
            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(audioFormat, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                val stepUs = (durationMs * 1000L) / bucketCount.coerceAtLeast(1)

                for (b in 0 until bucketCount) {
                    val seekUs = b * stepUs
                    extractor.seekTo(seekUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()

                    var peak = 0f
                    var decodedBuffers = 0
                    var attempts = 0

                    while (decodedBuffers < 2 && attempts < 8) {
                        attempts++
                        val inIdx = codec.dequeueInputBuffer(8_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val sampleSize = extractor.readSampleData(inBuf, 0)
                                if (sampleSize >= 0) {
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                    extractor.advance()
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                }
                            }
                        }

                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 8_000L)
                        if (outIdx >= 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                val sampleCount = min(shortBuf.remaining(), 1024)
                                var sumSq = 0.0
                                for (k in 0 until sampleCount) {
                                    val v = abs(shortBuf.get().toInt()) / 32768f
                                    sumSq += v * v
                                }
                                if (sampleCount > 0) {
                                    val rms = kotlin.math.sqrt(sumSq / sampleCount).toFloat()
                                    if (rms > peak) peak = rms
                                }
                                decodedBuffers++
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                        }
                    }
                    buckets[b] = peak
                }
            } finally {
                try {
                    codec.stop()
                    codec.release()
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
            return List(bucketCount) { 0.14f }
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }

        val maxVal = buckets.maxOrNull()?.coerceAtLeast(0.05f) ?: 1f
        return buckets.map { (it / maxVal).coerceIn(0.06f, 1.0f) }
    }
}
