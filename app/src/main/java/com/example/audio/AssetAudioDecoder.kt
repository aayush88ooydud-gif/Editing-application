package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.LruCache
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Decodes bundled real MP3/WAV audio assets from app/src/main/assets/ into normalized mono
 * 44.1 kHz FloatArray PCM using Android's native MediaExtractor + MediaCodec.
 * Uses a bounded LruCache (by sample count) so repeated previews, synced video playback,
 * and MP4 export mixes stay instantaneous and never cause OOM.
 */
class AssetAudioDecoder(private val context: Context) {

    companion object {
        private const val TARGET_SAMPLE_RATE = ProceduralSoundEngine.SAMPLE_RATE
        // Cap cache at ~6M floats (~24 MB max RAM) — plenty for dozens of active SFX + BGM loop
        private const val MAX_CACHE_SAMPLES = 6_000_000
    }

    private val cache = object : LruCache<String, FloatArray>(MAX_CACHE_SAMPLES) {
        override fun sizeOf(key: String, value: FloatArray): Int = value.size.coerceAtLeast(1)
    }

    /**
     * Decodes [assetPath] (e.g. "sfx/bell_ding_1.mp3" or "music/bgm_podcast_talk_real.mp3")
     * into mono 44.1 kHz normalized FloatArray, capped at [maxDurationMs].
     * Returns null if decoding fails so callers can safely fall back to DSP synthesis.
     */
    fun decodeAssetToMonoFloat(assetPath: String, maxDurationMs: Long = 8_000L): FloatArray? {
        val cacheKey = "$assetPath@$maxDurationMs"
        cache.get(cacheKey)?.let { return it }

        val decoded = decodeInternal(assetPath, maxDurationMs) ?: return null
        if (decoded.isEmpty()) return null
        cache.put(cacheKey, decoded)
        return decoded
    }

    private fun decodeInternal(assetPath: String, maxDurationMs: Long): FloatArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val afd = try {
            context.assets.openFd(assetPath)
        } catch (_: Exception) {
            return null
        }

        return try {
            extractor.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) return null

            extractor.selectTrack(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var srcSampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                TARGET_SAMPLE_RATE
            }
            var srcChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                1
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            val maxSrcFrames = ((maxDurationMs.coerceIn(250L, 45_000L) * srcSampleRate) / 1000L).toInt()
            var monoOut = FloatArray(minOf(maxSrcFrames, srcSampleRate * 2).coerceAtLeast(4096))
            var outFrames = 0

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            var emptyPolls = 0

            while (!sawOutputEos && outFrames < maxSrcFrames && emptyPolls < 400) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(8_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                sawInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 8_000L)
                when {
                    outIdx >= 0 -> {
                        emptyPolls = 0
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuf.remaining()
                            val channels = srcChannels.coerceAtLeast(1)
                            val frames = totalShorts / channels
                            val framesToCopy = minOf(frames, maxSrcFrames - outFrames)

                            if (outFrames + framesToCopy > monoOut.size) {
                                val nextCap = maxOf(monoOut.size * 2, outFrames + framesToCopy)
                                monoOut = monoOut.copyOf(minOf(nextCap, maxSrcFrames))
                            }

                            if (channels == 1) {
                                for (f in 0 until framesToCopy) {
                                    monoOut[outFrames++] = shortBuf.get(f) / 32768f
                                }
                            } else {
                                var idx = 0
                                for (f in 0 until framesToCopy) {
                                    var sum = 0f
                                    for (c in 0 until channels) {
                                        sum += shortBuf.get(idx++) / 32768f
                                    }
                                    monoOut[outFrames++] = sum / channels
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    else -> {
                        emptyPolls++
                    }
                }
            }

            if (outFrames == 0) return null
            val trimmed = monoOut.copyOf(outFrames)
            val resampled = if (srcSampleRate != TARGET_SAMPLE_RATE && srcSampleRate > 0) {
                resampleLinear(trimmed, srcSampleRate, TARGET_SAMPLE_RATE)
            } else {
                trimmed
            }
            normalizePeak(resampled)
            resampled
        } catch (_: Exception) {
            null
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
            try { afd.close() } catch (_: Exception) {}
        }
    }

    private fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val dstLen = (input.size / ratio).toInt().coerceAtLeast(1)
        val out = FloatArray(dstLen)
        val lastIdx = input.lastIndex
        for (i in 0 until dstLen) {
            val pos = i * ratio
            val idx0 = pos.toInt().coerceIn(0, lastIdx)
            val idx1 = (idx0 + 1).coerceIn(0, lastIdx)
            val frac = (pos - idx0).toFloat()
            out[i] = input[idx0] * (1f - frac) + input[idx1] * frac
        }
        return out
    }

    private fun normalizePeak(samples: FloatArray) {
        var peak = 0f
        for (v in samples) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        if (peak > 0.001f && peak < 0.85f) {
            val boost = (0.90f / peak).coerceAtMost(2.5f)
            for (i in samples.indices) {
                samples[i] = (samples[i] * boost).coerceIn(-1f, 1f)
            }
        }
    }
}
