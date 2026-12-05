package com.example.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

data class ExtractedAudioChunk(
    val chunkIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val wavBytes: ByteArray
)

class NoAudioTrackException(message: String) : Exception(message)

/**
 * Decodes the actual audio track from an uploaded MP4/MOV/WebM video into compact 16kHz mono
 * 16-bit PCM WAV chunks so Gemini multimodal speech recognition processes real spoken audio
 * even for long videos while staying far below the 20MB inline payload limit.
 */
object VideoAudioExtractor {

    private const val TARGET_SAMPLE_RATE = 16_000
    private const val CHUNK_DURATION_MS = 55_000L // ~1.76 MB WAV per chunk (well under 20MB cap)
    private const val MAX_CHUNKS = 12 // Supports up to ~11-minute videos reliably

    suspend fun extractWavChunks(
        context: Context,
        uri: Uri,
        onProgress: (detail: String, fraction: Float) -> Unit = { _, _ -> }
    ): List<ExtractedAudioChunk> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) {
                throw NoAudioTrackException("This video does not contain an audio track to transcribe.")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME)
                ?: throw NoAudioTrackException("Unsupported audio stream format.")
            val srcSampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            val srcChannelCount = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            val totalDurationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1_000_000L)
            } else {
                30_000_000L
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val chunks = mutableListOf<ExtractedAudioChunk>()
            val pcmBuffer = ByteArrayOutputStream(256 * 1024)
            var currentChunkStartMs = 0L
            var lastSampleMs = 0L
            var hasNonSilentAudio = false

            val resampleStep = srcSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
            var resampleCursor = 0.0

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                coroutineContext.ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuf.remaining()
                            val frames = totalShorts / srcChannelCount
                            val ptsMs = (bufferInfo.presentationTimeUs / 1000L).coerceAtLeast(0L)
                            lastSampleMs = ptsMs + ((frames * 1000L) / srcSampleRate)

                            var frameIdx = resampleCursor
                            while (frameIdx < frames) {
                                val fi = frameIdx.toInt().coerceIn(0, frames - 1)
                                var sum = 0
                                val base = fi * srcChannelCount
                                for (c in 0 until srcChannelCount) {
                                    sum += shortBuf.get(base + c).toInt()
                                }
                                val mono = (sum / srcChannelCount).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                if (kotlin.math.abs(mono) > 140) {
                                    hasNonSilentAudio = true
                                }
                                pcmBuffer.write(mono and 0xFF)
                                pcmBuffer.write((mono shr 8) and 0xFF)
                                frameIdx += resampleStep
                            }
                            resampleCursor = frameIdx - frames

                            val chunkEndTarget = currentChunkStartMs + CHUNK_DURATION_MS
                            if (lastSampleMs >= chunkEndTarget && pcmBuffer.size() > 3200) {
                                val wav = wrapPcmAsWav(pcmBuffer.toByteArray(), TARGET_SAMPLE_RATE, 1)
                                chunks.add(
                                    ExtractedAudioChunk(
                                        chunkIndex = chunks.size,
                                        startMs = currentChunkStartMs,
                                        endMs = lastSampleMs,
                                        wavBytes = wav
                                    )
                                )
                                pcmBuffer.reset()
                                currentChunkStartMs = lastSampleMs
                                if (chunks.size >= MAX_CHUNKS) {
                                    outputDone = true
                                }
                            }

                            val frac = (bufferInfo.presentationTimeUs.toFloat() / totalDurationUs.toFloat())
                                .coerceIn(0f, 1f)
                            onProgress(
                                "Extracting real speech audio (${(frac * 100).toInt()}%)...",
                                frac
                            )
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (inputDone) {
                            // Wait briefly for remaining decoded frames
                        }
                    }
                }
            }

            if (pcmBuffer.size() > 1600 && chunks.size < MAX_CHUNKS) {
                val endMs = lastSampleMs.coerceAtLeast(currentChunkStartMs + 500L)
                chunks.add(
                    ExtractedAudioChunk(
                        chunkIndex = chunks.size,
                        startMs = currentChunkStartMs,
                        endMs = endMs,
                        wavBytes = wrapPcmAsWav(pcmBuffer.toByteArray(), TARGET_SAMPLE_RATE, 1)
                    )
                )
            }

            if (chunks.isEmpty() || !hasNonSilentAudio) {
                throw NoAudioTrackException(
                    "No audible speech was detected in this video's audio track."
                )
            }
            chunks
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            try {
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun wrapPcmAsWav(pcmData: ByteArray, sampleRate: Int, channels: Int): ByteArray {
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        val out = ByteArrayOutputStream(44 + dataSize)
        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeIntLE(chunkSize)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16)
        writeShortLE(1) // PCM
        writeShortLE(channels)
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(blockAlign)
        writeShortLE(bitsPerSample)
        writeAscii("data")
        writeIntLE(dataSize)
        out.write(pcmData)
        return out.toByteArray()
    }
}
