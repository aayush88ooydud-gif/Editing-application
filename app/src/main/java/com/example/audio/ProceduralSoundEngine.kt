package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.MusicMood
import com.example.model.MusicPlacement
import com.example.model.MusicTrackAsset
import com.example.model.PlacedSoundEffect
import com.example.model.SoundEffectAsset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Unified real-audio + on-device DSP sound engine and timeline audio mixer.
 * Plays bundled real studio SFX and BGM assets via AssetAudioDecoder, falls back seamlessly
 * to SfxSynthesizer/procedural stems for synthesized presets, provides real-time AudioTrack
 * previewing, and renders timeline-synchronized WAV mixes with dialogue ducking for export.
 */
class ProceduralSoundEngine(context: Context? = null) {

    companion object {
        const val SAMPLE_RATE = 44100
        private const val TWO_PI = 2.0 * PI
    }

    private val assetDecoder: AssetAudioDecoder? = context?.let { AssetAudioDecoder(it.applicationContext) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val previewLock = Any()
    private var previewJob: Job? = null
    @Volatile
    private var activePreviewTrack: AudioTrack? = null
    private val oneShotLock = Any()
    private val activeOneShotJobs = mutableSetOf<Job>()

    fun stopPreview() {
        val jobToCancel: Job?
        val trackToStop: AudioTrack?
        synchronized(previewLock) {
            jobToCancel = previewJob
            previewJob = null
            trackToStop = activePreviewTrack
            activePreviewTrack = null
        }
        jobToCancel?.cancel()
        if (trackToStop != null) {
            // Unblock write() off the UI thread; owning coroutine's finally block handles release()
            scope.launch {
                try {
                    if (trackToStop.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        trackToStop.pause()
                    }
                    trackToStop.flush()
                    trackToStop.stop()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopAllOneShots() {
        val jobs: List<Job>
        synchronized(oneShotLock) {
            jobs = activeOneShotJobs.toList()
            activeOneShotJobs.clear()
        }
        jobs.forEach { it.cancel() }
    }

    fun previewSoundEffect(asset: SoundEffectAsset, volume: Float = 0.85f, onDone: () -> Unit = {}) {
        stopPreview()
        val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            val samples = loadSfxSamples(asset.id, asset.durationMs)
            if (!isActive) return@launch
            playPreviewPcmSamples(samples, volume.coerceIn(0f, 1f))
            if (isActive) {
                withContext(Dispatchers.Main) { onDone() }
            }
        }
        synchronized(previewLock) {
            previewJob = job
        }
        job.start()
    }

    fun previewMusicTrack(track: MusicTrackAsset, durationMs: Long = 7000L, volume: Float = 0.6f, onDone: () -> Unit = {}) {
        stopPreview()
        val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            val samples = loadMusicSamples(track, durationMs, seamlessLoop = false)
            if (!isActive) return@launch
            playPreviewPcmSamples(samples, volume.coerceIn(0f, 1f))
            if (isActive) {
                withContext(Dispatchers.Main) { onDone() }
            }
        }
        synchronized(previewLock) {
            previewJob = job
        }
        job.start()
    }

    /**
     * One-shot non-blocking SFX trigger for synchronized timeline playback preview.
     */
    fun triggerOneShotSfx(assetId: String, durationMs: Long, gain: Float) {
        lateinit var job: Job
        job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                val samples = loadSfxSamples(assetId, durationMs)
                if (!isActive) return@launch
                playOneShotStream(samples, gain.coerceIn(0f, 1f))
            } finally {
                synchronized(oneShotLock) {
                    activeOneShotJobs.remove(job)
                }
            }
        }
        synchronized(oneShotLock) {
            // Keep at most 4 overlapping one-shots so AudioFlinger tracks are never exhausted
            while (activeOneShotJobs.size >= 4) {
                val oldest = activeOneShotJobs.firstOrNull() ?: break
                activeOneShotJobs.remove(oldest)
                oldest.cancel()
            }
            activeOneShotJobs.add(job)
        }
        job.start()
    }

    private fun createStreamingTrack(contentType: Int): AudioTrack? {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return null
        val bufferSize = maxOf(minBuf * 2, 8192)
        return try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(contentType)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                try { track.release() } catch (_: Exception) {}
                null
            } else {
                track
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun playPreviewPcmSamples(samples: FloatArray, gain: Float) {
        val pcm = floatToPcm16(samples, gain)
        val track = createStreamingTrack(AudioAttributes.CONTENT_TYPE_MUSIC) ?: return

        val shouldPlay = synchronized(previewLock) {
            if (previewJob?.isActive == true) {
                activePreviewTrack = track
                true
            } else {
                false
            }
        }
        if (!shouldPlay) {
            try { track.release() } catch (_: Exception) {}
            return
        }

        try {
            track.play()
            var offset = 0
            val chunkSize = 2048
            while (offset < pcm.size && activePreviewTrack === track && kotlinx.coroutines.currentCoroutineContext().isActive) {
                val len = minOf(chunkSize, pcm.size - offset)
                val written = track.write(pcm, offset, len)
                if (written <= 0) break
                offset += written
            }
        } catch (_: Exception) {
        } finally {
            synchronized(previewLock) {
                if (activePreviewTrack === track) {
                    activePreviewTrack = null
                }
            }
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.flush()
                track.stop()
            } catch (_: Exception) {
            }
            try {
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun playOneShotStream(samples: FloatArray, gain: Float) {
        val pcm = floatToPcm16(samples, gain)
        val track = createStreamingTrack(AudioAttributes.CONTENT_TYPE_SONIFICATION) ?: return
        try {
            track.play()
            var offset = 0
            val chunkSize = 2048
            while (offset < pcm.size && kotlinx.coroutines.currentCoroutineContext().isActive) {
                val len = minOf(chunkSize, pcm.size - offset)
                val written = track.write(pcm, offset, len)
                if (written <= 0) break
                offset += written
            }
        } catch (_: Exception) {
        } finally {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.flush()
                track.stop()
            } catch (_: Exception) {
            }
            try {
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Renders the complete edited SFX + adaptive ducked Background Music timeline into a 16-bit WAV file
     * for Media3 Transformer multi-track audio composition export.
     */
    suspend fun renderTimelineAudioMixWav(
        outputFile: File,
        totalDurationMs: Long,
        placedSfx: List<PlacedSoundEffect>,
        musicPlacement: MusicPlacement,
        sfxMasterVolume: Float,
        musicMasterVolume: Float,
        speechActivity: List<Boolean>,
        sourceDurationMs: Long
    ): File = withContext(Dispatchers.IO) {
        val safeDurationMs = totalDurationMs.coerceIn(500L, 180_000L)
        val totalSamples = ((safeDurationMs * SAMPLE_RATE) / 1000L).toInt()
        val mixBuffer = FloatArray(totalSamples)

        // 1. Background music layer with dialogue ducking, dramatic swells, and smooth fades
        val musicAsset = SoundCatalog.findMusicById(musicPlacement.trackId)
        if (musicAsset != null && musicMasterVolume > 0.01f && musicPlacement.volume > 0.01f) {
            val bgmRaw = loadMusicSamples(musicAsset, safeDurationMs, seamlessLoop = false)
            val baseGain = (musicPlacement.volume * musicMasterVolume).coerceIn(0f, 1f)
            val fadeInSamples = ((musicPlacement.fadeInMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
            val fadeOutSamples = ((musicPlacement.fadeOutMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)

            var smoothDuck = 1f
            for (i in 0 until minOf(totalSamples, bgmRaw.size)) {
                val timeMs = (i * 1000L) / SAMPLE_RATE
                val speechBucket = if (speechActivity.isNotEmpty() && sourceDurationMs > 0L) {
                    ((timeMs.toFloat() / sourceDurationMs.toFloat()) * speechActivity.size)
                        .toInt()
                        .coerceIn(0, speechActivity.lastIndex)
                } else -1

                val isSpeaking = speechBucket >= 0 && speechActivity[speechBucket]
                val targetDuck = if (musicPlacement.autoDucking && isSpeaking) {
                    1f - (musicPlacement.duckingStrength * 0.65f)
                } else {
                    1f
                }
                // Smooth envelope follower (~80ms attack/release) to prevent abrupt volume steps
                smoothDuck += (targetDuck - smoothDuck) * 0.0008f

                // Subtle dramatic swell boost around key moments
                val swellBoost = if (musicPlacement.swellTimestampsMs.any { abs(it - timeMs) < 900L }) 1.22f else 1.0f

                val fadeIn = if (i < fadeInSamples) i.toFloat() / fadeInSamples else 1f
                val fadeOut = if (i > totalSamples - fadeOutSamples) {
                    (totalSamples - i).coerceAtLeast(0).toFloat() / fadeOutSamples
                } else 1f

                mixBuffer[i] += bgmRaw[i] * baseGain * smoothDuck * swellBoost * fadeIn * fadeOut
            }
        }

        // 2. Context-aware SFX layer with smooth fades and dialogue-aware gain
        if (sfxMasterVolume > 0.01f) {
            for (sfx in placedSfx) {
                if (!isActive) break
                val startSample = ((sfx.timestampMs * SAMPLE_RATE) / 1000L).toInt()
                if (startSample >= totalSamples) continue
                val sfxSamples = loadSfxSamples(sfx.assetId, sfx.durationMs)
                val fadeInSamples = ((sfx.fadeInMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
                val fadeOutSamples = ((sfx.fadeOutMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
                val dialogueFactor = if (sfx.duckedForDialogue) 0.58f else 1.0f
                val gain = (sfx.volume * sfxMasterVolume * dialogueFactor).coerceIn(0f, 1.15f)

                for (j in sfxSamples.indices) {
                    val dst = startSample + j
                    if (dst < 0 || dst >= totalSamples) continue
                    val fIn = if (j < fadeInSamples) j.toFloat() / fadeInSamples else 1f
                    val fOut = if (j > sfxSamples.size - fadeOutSamples) {
                        (sfxSamples.size - j).coerceAtLeast(0).toFloat() / fadeOutSamples
                    } else 1f
                    mixBuffer[dst] += sfxSamples[j] * gain * fIn * fOut
                }
            }
        }

        // 3. Soft limiter & write standard RIFF WAV file
        val pcm16 = floatToPcm16(mixBuffer, 1.0f)
        writeWavFile(outputFile, pcm16, SAMPLE_RATE)
        outputFile
    }

    fun loadSfxSamples(assetId: String, durationMs: Long): FloatArray {
        val asset = SoundCatalog.findSfxById(assetId)
        val path = asset?.assetPath
        if (!path.isNullOrBlank() && assetDecoder != null) {
            val decoded = assetDecoder.decodeAssetToMonoFloat(
                assetPath = path,
                maxDurationMs = maxOf(durationMs, 6_000L)
            )
            if (decoded != null && decoded.isNotEmpty()) {
                return decoded
            }
        }
        return synthesizeSfxSamples(assetId, durationMs)
    }

    fun loadMusicSamples(
        track: MusicTrackAsset,
        durationMs: Long,
        seamlessLoop: Boolean = false
    ): FloatArray {
        val path = track.assetPath
        if (!path.isNullOrBlank() && assetDecoder != null) {
            val decoded = assetDecoder.decodeAssetToMonoFloat(
                assetPath = path,
                maxDurationMs = 37_000L
            )
            if (decoded != null && decoded.isNotEmpty()) {
                if (seamlessLoop) {
                    return decoded
                }
                val targetSamples = ((durationMs.coerceIn(500L, 180_000L) * SAMPLE_RATE) / 1000L).toInt()
                if (decoded.size >= targetSamples) {
                    return decoded.copyOf(targetSamples)
                }
                val looped = FloatArray(targetSamples)
                var pos = 0
                while (pos < targetSamples) {
                    val copyLen = minOf(decoded.size, targetSamples - pos)
                    System.arraycopy(decoded, 0, looped, pos, copyLen)
                    pos += copyLen
                }
                return looped
            }
        }
        return synthesizeMusicLoop(track.mood, durationMs, seamlessLoop)
    }

    fun synthesizeSfxSamples(assetId: String, durationMs: Long): FloatArray =
        SfxSynthesizer.synthesize(assetId, durationMs, SAMPLE_RATE)

    fun synthesizeMusicLoop(mood: MusicMood, durationMs: Long, seamlessLoop: Boolean = false): FloatArray {
        val bpm = when (mood) {
            MusicMood.UPBEAT_REELS -> 122.0
            MusicMood.CINEMATIC_EPIC -> 96.0
            MusicMood.EMOTIONAL_PIANO -> 74.0
            MusicMood.DARK_SUSPENSE -> 88.0
            MusicMood.LOFI_CHILL -> 82.0
            MusicMood.GAMING_HYPE -> 132.0
            MusicMood.COMEDY_QUIRKY -> 116.0
            MusicMood.TRAP_PHONK -> 136.0
            MusicMood.TROPICAL_VLOG -> 108.0
            MusicMood.ACOUSTIC_WARM -> 92.0
            MusicMood.TECH_FUTURE -> 118.0
            MusicMood.HORROR_AMBIENCE -> 66.0
        }
        val beatDuration = 60.0 / bpm
        val effectiveDurationMs = if (seamlessLoop) {
            // Exact 4-bar cycle (16 beats) for seamless zero-pop looping
            (beatDuration * 16.0 * 1000.0).toLong().coerceIn(4000L, 16000L)
        } else {
            durationMs.coerceIn(500L, 180_000L)
        }
        val count = ((effectiveDurationMs * SAMPLE_RATE) / 1000L).toInt()
        val out = FloatArray(count)

        // Chord root frequencies (4-bar loop)
        val progression = when (mood) {
            MusicMood.UPBEAT_REELS -> doubleArrayOf(220.0, 174.61, 261.63, 196.0)
            MusicMood.CINEMATIC_EPIC -> doubleArrayOf(146.83, 116.54, 174.61, 130.81)
            MusicMood.EMOTIONAL_PIANO -> doubleArrayOf(130.81, 103.83, 155.56, 116.54)
            MusicMood.DARK_SUSPENSE -> doubleArrayOf(92.50, 98.00, 82.41, 87.31)
            MusicMood.LOFI_CHILL -> doubleArrayOf(196.0, 164.81, 130.81, 146.83)
            MusicMood.GAMING_HYPE -> doubleArrayOf(164.81, 130.81, 146.83, 196.0)
            MusicMood.COMEDY_QUIRKY -> doubleArrayOf(261.63, 196.0, 220.0, 174.61)
            MusicMood.TRAP_PHONK -> doubleArrayOf(98.00, 116.54, 87.31, 92.50)
            MusicMood.TROPICAL_VLOG -> doubleArrayOf(174.61, 220.0, 196.0, 261.63)
            MusicMood.ACOUSTIC_WARM -> doubleArrayOf(146.83, 196.0, 220.0, 164.81)
            MusicMood.TECH_FUTURE -> doubleArrayOf(123.47, 146.83, 164.81, 110.0)
            MusicMood.HORROR_AMBIENCE -> doubleArrayOf(69.30, 73.42, 65.41, 61.74)
        }

        val isMajor = mood == MusicMood.LOFI_CHILL ||
            mood == MusicMood.COMEDY_QUIRKY ||
            mood == MusicMood.TROPICAL_VLOG ||
            mood == MusicMood.ACOUSTIC_WARM
        val thirdRatio = if (isMajor) 1.2599 else 1.1892
        val edgeFadeSamples = if (seamlessLoop) (SAMPLE_RATE * 0.02).toInt() else 1

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val beatNum = (t / beatDuration).toInt()
            val beatFrac = (t / beatDuration) - beatNum
            val barIdx = (beatNum / 4) % progression.size
            val root = progression[barIdx]

            // Warm harmonic pad (or spooky detuned drone for horror)
            val pad = if (mood == MusicMood.HORROR_AMBIENCE) {
                (sin(TWO_PI * root * t) * 0.45 +
                    sin(TWO_PI * root * 1.045 * t) * 0.35 +
                    sin(TWO_PI * root * 1.414 * t) * 0.20) * (0.65 + 0.35 * sin(TWO_PI * 0.35 * t))
            } else {
                (sin(TWO_PI * root * t) * 0.32 +
                    sin(TWO_PI * root * thirdRatio * t) * 0.22 +
                    sin(TWO_PI * root * 1.4983 * t) * 0.22) * (0.72 + 0.28 * cos(TWO_PI * 0.25 * t))
            }

            // Rhythmic bass / pulse
            val pulseDecay = when (mood) {
                MusicMood.EMOTIONAL_PIANO, MusicMood.LOFI_CHILL, MusicMood.ACOUSTIC_WARM -> 3.2
                MusicMood.COMEDY_QUIRKY -> 11.5
                MusicMood.HORROR_AMBIENCE -> 1.8
                else -> 6.5
            }
            val pulseEnv = exp(-beatFrac * pulseDecay)
            val bass = sin(TWO_PI * (root * 0.5) * t) * pulseEnv * when (mood) {
                MusicMood.EMOTIONAL_PIANO -> 0.20
                MusicMood.DARK_SUSPENSE, MusicMood.TRAP_PHONK -> 0.48
                MusicMood.COMEDY_QUIRKY -> 0.32
                else -> 0.36
            }

            // Melodic arpeggio / top line
            val arpNote = when (beatNum % 4) {
                0 -> root * 2.0
                1 -> root * 2.0 * thirdRatio
                2 -> root * 2.0 * 1.4983
                else -> if (mood == MusicMood.COMEDY_QUIRKY) root * 3.0 else root * 2.0 * thirdRatio
            }
            val arpDecay = when (mood) {
                MusicMood.COMEDY_QUIRKY, MusicMood.TECH_FUTURE -> 9.5
                MusicMood.ACOUSTIC_WARM -> 5.5
                else -> 4.8
            }
            val arpEnv = exp(-beatFrac * arpDecay)
            val melody = sin(TWO_PI * arpNote * t) * arpEnv * when (mood) {
                MusicMood.DARK_SUSPENSE, MusicMood.HORROR_AMBIENCE -> 0.08
                MusicMood.EMOTIONAL_PIANO, MusicMood.ACOUSTIC_WARM -> 0.28
                MusicMood.COMEDY_QUIRKY -> 0.34
                MusicMood.UPBEAT_REELS, MusicMood.GAMING_HYPE, MusicMood.TROPICAL_VLOG, MusicMood.TECH_FUTURE -> 0.25
                else -> 0.18
            }

            // Kick / 808 transient for energetic moods
            val kick = when (mood) {
                MusicMood.UPBEAT_REELS, MusicMood.GAMING_HYPE, MusicMood.CINEMATIC_EPIC,
                MusicMood.TRAP_PHONK, MusicMood.TROPICAL_VLOG, MusicMood.TECH_FUTURE -> {
                    val kickLen = if (mood == MusicMood.TRAP_PHONK) 0.32 else 0.18
                    if (beatFrac < kickLen) {
                        val depth = if (mood == MusicMood.TRAP_PHONK) 14.0 else 22.0
                        val level = if (mood == MusicMood.TRAP_PHONK) 0.42 else 0.30
                        sin(TWO_PI * (95.0 * exp(-beatFrac * 24.0) + 40.0) * t) * exp(-beatFrac * depth) * level
                    } else 0.0
                }
                else -> 0.0
            }

            val loopEdgeEnv = if (seamlessLoop) {
                val fi = if (i < edgeFadeSamples) i.toDouble() / edgeFadeSamples else 1.0
                val fo = if (i >= count - edgeFadeSamples) (count - 1 - i).coerceAtLeast(0).toDouble() / edgeFadeSamples else 1.0
                fi * fo
            } else 1.0

            val padMix = if (mood == MusicMood.COMEDY_QUIRKY) 0.25 else 0.5
            out[i] = (tanh((pad * padMix + bass + melody + kick) * 0.65) * loopEdgeEnv).toFloat()
        }
        return out
    }

    private fun floatToPcm16(samples: FloatArray, gain: Float): ShortArray {
        val pcm = ShortArray(samples.size)
        for (i in samples.indices) {
            val v = tanh((samples[i] * gain).toDouble()).toFloat()
            pcm[i] = (v * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return pcm
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val byteRate = sampleRate * 2
        file.parentFile?.mkdirs()
        BufferedOutputStream(FileOutputStream(file)).use { out ->
            fun writeString(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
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

            writeString("RIFF")
            writeIntLE(36 + dataSize)
            writeString("WAVE")
            writeString("fmt ")
            writeIntLE(16) // PCM chunk size
            writeShortLE(1) // PCM audio format
            writeShortLE(1) // Mono
            writeIntLE(sampleRate)
            writeIntLE(byteRate)
            writeShortLE(2) // Block align
            writeShortLE(16) // Bits per sample
            writeString("data")
            writeIntLE(dataSize)

            for (sample in pcm) {
                writeShortLE(sample.toInt())
            }
        }
    }
}
