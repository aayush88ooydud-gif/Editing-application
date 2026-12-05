package com.example.media

import android.content.Context
import android.media.AudioFormat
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
import kotlin.math.abs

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
 * reliably even for long videos while staying well within inline payload and output token limits.
 */
object VideoAudioExtractor {

    private const val TARGET_SAMPLE_RATE = 16_000
    // 25s chunks (~800 KB WAV) keep per-chunk word count comfortably inside Gemini's 8192 output token budget
    private const val CHUNK_DURATION_MS = 25_000L
    private const val MAX_CHUNKS = 24 // Supports up to ~10-minute videos reliably
    private const val MAX_DRAIN_RETRIES_AFTER_EOS = 60
    private const val MAX_CONSECUTIVE_EMPTY_POLLS = 250
    private const val MAX_DECODE_WALL_CLOCK_MS = 45_000L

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
            var srcSampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            } else {
                44_100
            }
            var srcChannelCount = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else {
                1
            }
            var pcmEncoding = if (audioFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                audioFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }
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

            var resampleStep = srcSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
            var resampleCursor = 0.0

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var drainRetriesAfterEos = 0
            var consecutiveEmptyPolls = 0
            val decodeDeadlineMs = System.currentTimeMillis() + MAX_DECODE_WALL_CLOCK_MS

            while (!outputDone) {
                coroutineContext.ensureActive()
                if (System.currentTimeMillis() > decodeDeadlineMs) {
                    break
                }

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
                        consecutiveEmptyPolls = 0
                        drainRetriesAfterEos = 0
                        val isCodecConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (!isCodecConfig && outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val slice = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN)
                            val channels = srcChannelCount.coerceAtLeast(1)

                            val frames: Int
                            val isFloatPcm = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
                            if (isFloatPcm) {
                                val floatBuf = slice.asFloatBuffer()
                                val totalFloats = floatBuf.remaining()
                                frames = totalFloats / channels
                                if (frames > 0) {
                                    val ptsMs = (bufferInfo.presentationTimeUs / 1000L).coerceAtLeast(0L)
                                    lastSampleMs = maxOf(lastSampleMs, ptsMs + ((frames * 1000L) / srcSampleRate))

                                    var frameIdx = resampleCursor.coerceAtLeast(0.0)
                                    while (frameIdx < frames) {
                                        val fi = frameIdx.toInt().coerceIn(0, frames - 1)
                                        var sum = 0f
                                        val base = fi * channels
                                        for (c in 0 until channels) {
                                            if (base + c < totalFloats) {
                                                sum += floatBuf.get(base + c)
                                            }
                                        }
                                        val monoFloat = (sum / channels).coerceIn(-1f, 1f)
                                        val mono = (monoFloat * 32767f).toInt()
                                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                        if (abs(mono) > 140) {
                                            hasNonSilentAudio = true
                                        }
                                        pcmBuffer.write(mono and 0xFF)
                                        pcmBuffer.write((mono shr 8) and 0xFF)
                                        frameIdx += resampleStep
                                    }
                                    resampleCursor = (frameIdx - frames).coerceAtLeast(0.0)
                                }
                            } else {
                                val shortBuf = slice.asShortBuffer()
                                val totalShorts = shortBuf.remaining()
                                frames = totalShorts / channels
                                if (frames > 0) {
                                    val ptsMs = (bufferInfo.presentationTimeUs / 1000L).coerceAtLeast(0L)
                                    lastSampleMs = maxOf(lastSampleMs, ptsMs + ((frames * 1000L) / srcSampleRate))

                                    var frameIdx = resampleCursor.coerceAtLeast(0.0)
                                    while (frameIdx < frames) {
                                        val fi = frameIdx.toInt().coerceIn(0, frames - 1)
                                        var sum = 0
                                        val base = fi * channels
                                        for (c in 0 until channels) {
                                            if (base + c < totalShorts) {
                                                sum += shortBuf.get(base + c).toInt()
                                            }
                                        }
                                        val mono = (sum / channels)
                                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                        if (abs(mono) > 140) {
                                            hasNonSilentAudio = true
                                        }
                                        pcmBuffer.write(mono and 0xFF)
                                        pcmBuffer.write((mono shr 8) and 0xFF)
                                        frameIdx += resampleStep
                                    }
                                    resampleCursor = (frameIdx - frames).coerceAtLeast(0.0)
                                }
                            }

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

                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        consecutiveEmptyPolls = 0
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                            resampleStep = srcSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannelCount = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = newFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }

                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        consecutiveEmptyPolls++
                        if (inputDone) {
                            drainRetriesAfterEos++
                            if (drainRetriesAfterEos >= MAX_DRAIN_RETRIES_AFTER_EOS) {
                                outputDone = true
                            }
                        } else if (consecutiveEmptyPolls >= MAX_CONSECUTIVE_EMPTY_POLLS) {
                            outputDone = true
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

    internal fun wrapPcmAsWav(pcmData: ByteArray, sampleRate: Int, channels: Int): ByteArray {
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
