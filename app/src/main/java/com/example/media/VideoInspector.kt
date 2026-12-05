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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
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
        // Verify URI is readable and non-empty before invoking native MediaMetadataRetriever
        try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length == 0L) {
                    throw IllegalStateException("Selected video file is empty (0 bytes).")
                }
            }
        } catch (se: SecurityException) {
            throw se
        } catch (ise: IllegalStateException) {
            throw ise
        } catch (_: Exception) {
            // Some content providers don't support AssetFileDescriptor; let retriever validate
        }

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
                val frameCount = 10
                for (i in 0 until frameCount) {
                    if (!currentCoroutineContext().isActive) {
                        break
                    }
                    val timeUs = ((durationMs * 1000L) * i) / frameCount.coerceAtLeast(1)
                    val frame = try {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } catch (_: Exception) {
                        null
                    }
                    if (frame != null) {
                        val scaled = scaleThumbnail(frame, maxDim = 140)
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

        if (durationMs <= 0L && thumbnails.isEmpty()) {
            throw IllegalArgumentException("Could not decode video track. Please pick a valid MP4, MOV, or WebM file.")
        }

        val safeDuration = durationMs.coerceAtLeast(1000L)
        // Fallback audio-track check via MediaExtractor for MOV/WebM files where METADATA_KEY_HAS_AUDIO is null
        if (!hasAudio) {
            hasAudio = probeHasAudioTrack(context, uri)
        }

        onStatus("Analyzing audio waveform & dialogue envelope...", 0.78f)
        val peaks = if (hasAudio) {
            extractAudioWaveform(context, uri, safeDuration, bucketCount = 40)
        } else {
            List(40) { 0.08f }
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

    private fun probeHasAudioTrack(context: Context, uri: Uri): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) return true
            }
            false
        } catch (_: Exception) {
            false
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Decodes sampled PCM windows across the video's audio track to build an authentic waveform envelope.
     * Enforces a strict wall-clock budget so slow hardware audio decoders never stall video import.
     */
    private fun extractAudioWaveform(
        context: Context,
        uri: Uri,
        durationMs: Long,
        bucketCount: Int
    ): List<Float> {
        val extractor = MediaExtractor()
        val buckets = FloatArray(bucketCount)
        var lastComputedBucket = -1
        val deadlineMs = System.currentTimeMillis() + 2_500L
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
                    if (System.currentTimeMillis() > deadlineMs) break
                    val seekUs = b * stepUs
                    extractor.seekTo(seekUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()

                    var peak = 0f
                    var decodedBuffers = 0
                    var attempts = 0

                    while (decodedBuffers < 1 && attempts < 6) {
                        attempts++
                        val inIdx = codec.dequeueInputBuffer(5_000L)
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

                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5_000L)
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
                    lastComputedBucket = b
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

        // If the wall-clock guard ended early on a slow device, fill remaining buckets cleanly
        if (lastComputedBucket in 0 until bucketCount - 1) {
            val fill = buckets[lastComputedBucket].coerceAtLeast(0.12f)
            for (b in (lastComputedBucket + 1) until bucketCount) {
                buckets[b] = fill
            }
        }

        val maxVal = buckets.maxOrNull()?.coerceAtLeast(0.05f) ?: 1f
        return buckets.map { (it / maxVal).coerceIn(0.06f, 1.0f) }
    }
}
